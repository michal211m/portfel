package pl.portfel.ui.transactions

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.portfel.R
import pl.portfel.domain.model.Category
import pl.portfel.domain.model.Outcome
import pl.portfel.domain.model.TransactionFilter
import pl.portfel.domain.model.TransactionType
import pl.portfel.domain.model.TransactionWithCategory
import pl.portfel.domain.repository.CategoryRepository
import pl.portfel.domain.repository.TransactionRepository
import pl.portfel.ui.common.UiMessage
import pl.portfel.ui.common.container
import pl.portfel.ui.common.toUiMessage
import java.time.YearMonth

data class TransactionsUiState(
    val filter: TransactionFilter = TransactionFilter(),
    val items: List<TransactionWithCategory> = emptyList(),
    val categories: List<Category> = emptyList(),
    val isLoading: Boolean = true,
) {
    val totalIncome: Long get() = items.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amountMinor }
    val totalExpense: Long get() = items.filter { it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amountMinor }
}

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class TransactionsViewModel(
    private val transactions: TransactionRepository,
    categories: CategoryRepository,
    private val savedState: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {

    // Filtr przechowywany w SavedStateHandle – przetrwa zmianę konfiguracji i śmierć procesu.
    private val filter = MutableStateFlow(
        TransactionFilter(
            month = savedState.get<String>(KEY_MONTH)?.let(YearMonth::parse) ?: YearMonth.now(),
            type = savedState.get<String>(KEY_TYPE)?.let(TransactionType::valueOf),
            categoryId = savedState.get<Long>(KEY_CATEGORY),
            query = savedState.get<String>(KEY_QUERY).orEmpty(),
        ),
    )

    private val messageChannel = Channel<UiMessage>(Channel.BUFFERED)
    val messages: Flow<UiMessage> = messageChannel.receiveAsFlow()

    private val results = filter
        .debounce(150) // ogranicza liczbę zapytań podczas wpisywania frazy
        .flatMapLatest { transactions.observeTransactions(it) }

    val uiState: StateFlow<TransactionsUiState> = combine(filter, results, categories.observeCategories()) { f, items, cats ->
        TransactionsUiState(filter = f, items = items, categories = cats, isLoading = false)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TransactionsUiState(filter = filter.value))


    fun setMonth(month: YearMonth) = updateFilter { it.copy(month = month) }
    fun setType(type: TransactionType?) = updateFilter { it.copy(type = type, categoryId = null) }
    fun setCategory(id: Long?) = updateFilter { it.copy(categoryId = id) }
    fun setQuery(query: String) = updateFilter { it.copy(query = query.take(50)) }

    /** Usuwa transakcję i oferuje cofnięcie operacji w snackbarze. */
    fun delete(item: TransactionWithCategory) {
        viewModelScope.launch {
            when (val result = transactions.delete(item.transaction.id)) {
                is Outcome.Success -> messageChannel.send(
                    UiMessage(R.string.msg_transaction_deleted, actionLabel = R.string.undo, action = { restore(item) }),
                )
                is Outcome.Failure -> messageChannel.send(result.error.toUiMessage())
            }
        }
    }

    private fun restore(item: TransactionWithCategory) {
        viewModelScope.launch {
            val result = transactions.save(item.transaction)
            if (result is Outcome.Failure) messageChannel.send(result.error.toUiMessage())
        }
    }

    private fun updateFilter(block: (TransactionFilter) -> TransactionFilter) {
        filter.update(block)
        val f = filter.value
        savedState[KEY_MONTH] = f.month?.toString()
        savedState[KEY_TYPE] = f.type?.name
        savedState[KEY_CATEGORY] = f.categoryId
        savedState[KEY_QUERY] = f.query
    }

    companion object {
        private const val KEY_MONTH = "month"
        private const val KEY_TYPE = "type"
        private const val KEY_CATEGORY = "category"
        private const val KEY_QUERY = "query"

        val Factory = viewModelFactory {
            initializer {
                TransactionsViewModel(container.transactionRepository, container.categoryRepository, createSavedStateHandle())
            }
        }
    }
}
