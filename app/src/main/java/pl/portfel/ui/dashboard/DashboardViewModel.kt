package pl.portfel.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import pl.portfel.domain.model.BudgetProgress
import pl.portfel.domain.model.CategoryTotal
import pl.portfel.domain.model.MonthSummary
import pl.portfel.domain.model.TransactionType
import pl.portfel.domain.model.TransactionWithCategory
import pl.portfel.domain.repository.BudgetRepository
import pl.portfel.domain.repository.TransactionRepository
import pl.portfel.domain.usecase.FinanceCalculator
import pl.portfel.ui.common.container
import java.time.YearMonth

data class DashboardUiState(
    val isLoading: Boolean = true,
    val summary: MonthSummary = MonthSummary(YearMonth.now(), 0, 0),
    val expenseByCategory: List<CategoryTotal> = emptyList(),
    val recent: List<TransactionWithCategory> = emptyList(),
    val budgetAlerts: List<BudgetProgress> = emptyList(),
)

class DashboardViewModel(
    transactions: TransactionRepository,
    budgets: BudgetRepository,
    month: YearMonth = YearMonth.now(),
) : ViewModel() {

    val uiState: StateFlow<DashboardUiState> = combine(
        transactions.observeInRange(month.atDay(1), month.atEndOfMonth()),
        budgets.observeProgress(month),
    ) { items, progress ->
        DashboardUiState(
            isLoading = false,
            summary = FinanceCalculator.monthSummary(month, items),
            expenseByCategory = FinanceCalculator.categoryTotals(items, TransactionType.EXPENSE),
            recent = items.take(RECENT_COUNT),
            budgetAlerts = progress.filter { it.isExceeded || it.isWarning },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardUiState())

    companion object {
        const val RECENT_COUNT = 5
        val Factory = viewModelFactory {
            initializer { DashboardViewModel(container.transactionRepository, container.budgetRepository) }
        }
    }
}
