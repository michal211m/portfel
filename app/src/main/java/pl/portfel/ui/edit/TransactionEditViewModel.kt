package pl.portfel.ui.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.toRoute
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.portfel.domain.model.Category
import pl.portfel.domain.model.ExchangeRate
import pl.portfel.domain.model.Outcome
import pl.portfel.domain.model.Transaction
import pl.portfel.domain.model.TransactionType
import pl.portfel.domain.repository.CategoryRepository
import pl.portfel.domain.repository.ExchangeRateRepository
import pl.portfel.domain.repository.TransactionRepository
import pl.portfel.domain.util.Money
import pl.portfel.domain.validation.TransactionInput
import pl.portfel.domain.validation.TransactionValidationResult
import pl.portfel.domain.validation.TransactionValidator
import pl.portfel.ui.common.UiMessage
import pl.portfel.ui.common.container
import pl.portfel.ui.common.toUiMessage
import pl.portfel.ui.navigation.TransactionEditDestination
import java.time.LocalDate

data class TransactionEditUiState(
    val transactionId: Long = 0,
    val isLoading: Boolean = false,
    val type: TransactionType = TransactionType.EXPENSE,
    val amountText: String = "",
    val currency: String = Transaction.PLN,
    val categoryId: Long? = null,
    val date: LocalDate = LocalDate.now(),
    val note: String = "",
    val categories: List<Category> = emptyList(),
    val rates: List<ExchangeRate> = emptyList(),
    /** Kurs zapisany w edytowanej transakcji – używany, dopóki użytkownik nie zmieni waluty. */
    val storedRate: Double? = null,
    val validation: TransactionValidationResult = TransactionValidationResult(),
    val isSaving: Boolean = false,
    val isFinished: Boolean = false,
) {
    val isEdit: Boolean get() = transactionId != 0L
    val availableCurrencies: List<String> get() = listOf(Transaction.PLN) + rates.map { it.code }

    val rate: Double?
        get() = when (currency) {
            Transaction.PLN -> 1.0
            else -> storedRate ?: rates.firstOrNull { it.code == currency }?.mid
        }

    /** Podgląd kwoty po przeliczeniu na PLN (null dla PLN lub niepoprawnej kwoty). */
    val convertedPreview: Long?
        get() {
            if (currency == Transaction.PLN) return null
            val amount = Money.parseToMinor(amountText) ?: return null
            val r = rate ?: return null
            return Money.convertToPln(amount, r)
        }
}

@OptIn(ExperimentalCoroutinesApi::class)
class TransactionEditViewModel(
    private val transactionId: Long,
    initialType: TransactionType?,
    private val transactions: TransactionRepository,
    categories: CategoryRepository,
    rates: ExchangeRateRepository,
    private val validator: TransactionValidator = TransactionValidator(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        TransactionEditUiState(
            transactionId = transactionId,
            isLoading = transactionId != 0L,
            type = initialType ?: TransactionType.EXPENSE,
        ),
    )
    val uiState: StateFlow<TransactionEditUiState> = _uiState.asStateFlow()

    private val messageChannel = Channel<UiMessage>(Channel.BUFFERED)
    val messages: Flow<UiMessage> = messageChannel.receiveAsFlow()

    /** Po pierwszej próbie zapisu błędy walidacji aktualizują się na bieżąco. */
    private var showErrors = false

    init {
        // Lista kategorii zależy od wybranego typu transakcji.
        viewModelScope.launch {
            _uiState.map { it.type }.distinctUntilChanged()
                .flatMapLatest { categories.observeCategories(it) }
                .collect { list ->
                    _uiState.update { s ->
                        val keep = s.categoryId?.takeIf { id -> list.any { it.id == id } }
                        s.copy(categories = list, categoryId = keep)
                    }
                }
        }
        viewModelScope.launch {
            rates.observeRates().collect { list -> _uiState.update { it.copy(rates = list) } }
        }
        if (transactionId != 0L) load()
    }

    private fun load() = viewModelScope.launch {
        val t = transactions.getById(transactionId)
        if (t == null) {
            messageChannel.send(pl.portfel.domain.model.AppError.NotFound.toUiMessage())
            _uiState.update { it.copy(isLoading = false, isFinished = true) }
            return@launch
        }
        _uiState.update {
            it.copy(
                isLoading = false,
                type = t.type,
                amountText = Money.minorToInput(t.originalAmountMinor),
                currency = t.currency,
                categoryId = t.categoryId,
                date = t.date,
                note = t.note,
                storedRate = if (t.currency == Transaction.PLN) null else t.exchangeRate,
            )
        }
    }

    fun onTypeChange(type: TransactionType) = edit { it.copy(type = type, categoryId = null) }
    fun onAmountChange(text: String) = edit { it.copy(amountText = text.take(16)) }
    fun onCurrencyChange(code: String) = edit { it.copy(currency = code, storedRate = null) }
    fun onCategoryChange(id: Long) = edit { it.copy(categoryId = id) }
    fun onDateChange(date: LocalDate) = edit { it.copy(date = date) }
    fun onNoteChange(note: String) = edit { it.copy(note = note.take(TransactionValidator.MAX_NOTE_LENGTH + 20)) }

    fun save() {
        val s = _uiState.value
        if (s.isSaving) return
        showErrors = true
        val result = validate(s)
        _uiState.update { it.copy(validation = result) }
        if (!result.isValid) return
        val original = result.amountMinor ?: return
        val rate = s.rate ?: return
        val transaction = Transaction(
            id = s.transactionId,
            type = s.type,
            amountMinor = if (s.currency == Transaction.PLN) original else Money.convertToPln(original, rate),
            categoryId = s.categoryId ?: return,
            date = s.date,
            note = s.note.trim(),
            currency = s.currency,
            originalAmountMinor = original,
            exchangeRate = rate,
        )
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            when (val r = transactions.save(transaction)) {
                is Outcome.Success -> _uiState.update { it.copy(isSaving = false, isFinished = true) }
                is Outcome.Failure -> {
                    _uiState.update { it.copy(isSaving = false) }
                    messageChannel.send(r.error.toUiMessage())
                }
            }
        }
    }

    fun delete() {
        if (transactionId == 0L) return
        viewModelScope.launch {
            when (val r = transactions.delete(transactionId)) {
                is Outcome.Success -> _uiState.update { it.copy(isFinished = true) }
                is Outcome.Failure -> messageChannel.send(r.error.toUiMessage())
            }
        }
    }

    private fun edit(block: (TransactionEditUiState) -> TransactionEditUiState) {
        _uiState.update { s ->
            val next = block(s)
            if (showErrors) next.copy(validation = validate(next)) else next
        }
    }

    private fun validate(s: TransactionEditUiState) = validator.validate(
        TransactionInput(s.amountText, s.categoryId, s.date, s.note, s.currency, s.rate),
    )

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val route = createSavedStateHandle().toRoute<TransactionEditDestination>()
                TransactionEditViewModel(
                    transactionId = route.id,
                    initialType = route.type?.let { TransactionType.valueOf(it) },
                    transactions = container.transactionRepository,
                    categories = container.categoryRepository,
                    rates = container.exchangeRateRepository,
                )
            }
        }
    }
}
