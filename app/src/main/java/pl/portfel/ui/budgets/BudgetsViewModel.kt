package pl.portfel.ui.budgets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.portfel.R
import pl.portfel.domain.model.Budget
import pl.portfel.domain.model.BudgetProgress
import pl.portfel.domain.model.Category
import pl.portfel.domain.model.Outcome
import pl.portfel.domain.model.TransactionType
import pl.portfel.domain.repository.BudgetRepository
import pl.portfel.domain.repository.CategoryRepository
import pl.portfel.domain.util.Money
import pl.portfel.domain.validation.BudgetValidator
import pl.portfel.domain.validation.FieldError
import pl.portfel.ui.common.UiMessage
import pl.portfel.ui.common.container
import pl.portfel.ui.common.toUiMessage
import java.time.YearMonth

/** Stan dialogu dodawania / edycji budżetu. */
data class BudgetDialogState(
    val budgetId: Long = 0,
    val categoryId: Long? = null,
    val limitText: String = "",
    val categoryError: FieldError? = null,
    val limitError: FieldError? = null,
)

data class BudgetsUiState(
    val month: YearMonth = YearMonth.now(),
    val items: List<BudgetProgress> = emptyList(),
    val expenseCategories: List<Category> = emptyList(),
    val dialog: BudgetDialogState? = null,
    val isLoading: Boolean = true,
) {
    val totalLimit: Long get() = items.sumOf { it.budget.limitMinor }
    val totalSpent: Long get() = items.sumOf { it.spentMinor }
}

@OptIn(ExperimentalCoroutinesApi::class)
class BudgetsViewModel(
    private val budgets: BudgetRepository,
    categories: CategoryRepository,
) : ViewModel() {

    private val month = MutableStateFlow(YearMonth.now())
    private val dialog = MutableStateFlow<BudgetDialogState?>(null)
    private val messageChannel = Channel<UiMessage>(Channel.BUFFERED)
    val messages: Flow<UiMessage> = messageChannel.receiveAsFlow()

    val uiState: StateFlow<BudgetsUiState> = combine(
        month,
        month.flatMapLatest { budgets.observeProgress(it) },
        categories.observeCategories(TransactionType.EXPENSE),
        dialog,
    ) { m, items, cats, d ->
        BudgetsUiState(m, items, cats, d, isLoading = false)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BudgetsUiState())

    fun setMonth(value: YearMonth) { month.value = value }

    fun openNew() { dialog.value = BudgetDialogState() }

    fun openEdit(item: BudgetProgress) {
        dialog.value = BudgetDialogState(item.budget.id, item.budget.categoryId, Money.minorToInput(item.budget.limitMinor))
    }

    fun dismissDialog() { dialog.value = null }
    fun onDialogCategory(id: Long) = dialog.update { it?.copy(categoryId = id, categoryError = null) }
    fun onDialogLimit(text: String) = dialog.update { it?.copy(limitText = text.take(14), limitError = null) }

    fun saveDialog() {
        val d = dialog.value ?: return
        val (limit, limitError) = BudgetValidator.validateLimit(d.limitText)
        val categoryError = if (d.categoryId == null) FieldError.REQUIRED else null
        if (limitError != null || categoryError != null) {
            dialog.value = d.copy(limitError = limitError, categoryError = categoryError)
            return
        }
        val m = month.value
        // Jedna kategoria może mieć tylko jeden budżet w miesiącu.
        val duplicate = uiState.value.items.any { it.budget.categoryId == d.categoryId && it.budget.id != d.budgetId }
        if (duplicate) {
            viewModelScope.launch { messageChannel.send(UiMessage(R.string.error_budget_exists)) }
            return
        }
        viewModelScope.launch {
            when (val r = budgets.save(Budget(d.budgetId, d.categoryId!!, m, limit!!))) {
                is Outcome.Success -> dialog.value = null
                is Outcome.Failure -> messageChannel.send(r.error.toUiMessage())
            }
        }
    }

    fun deleteFromDialog() {
        val id = dialog.value?.budgetId?.takeIf { it != 0L } ?: return
        viewModelScope.launch {
            when (val r = budgets.delete(id)) {
                is Outcome.Success -> dialog.value = null
                is Outcome.Failure -> messageChannel.send(r.error.toUiMessage())
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { BudgetsViewModel(container.budgetRepository, container.categoryRepository) }
        }
    }
}
