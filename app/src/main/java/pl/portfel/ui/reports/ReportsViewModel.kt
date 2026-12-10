package pl.portfel.ui.reports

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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pl.portfel.R
import pl.portfel.domain.model.CategoryTotal
import pl.portfel.domain.model.MonthSummary
import pl.portfel.domain.model.Outcome
import pl.portfel.domain.model.TransactionType
import pl.portfel.domain.repository.BackupRepository
import pl.portfel.domain.repository.TransactionRepository
import pl.portfel.domain.usecase.FinanceCalculator
import pl.portfel.ui.common.UiMessage
import pl.portfel.ui.common.container
import pl.portfel.ui.common.toUiMessage
import java.io.OutputStream
import java.time.LocalDate
import java.time.YearMonth

data class ReportsUiState(
    val month: YearMonth = YearMonth.now(),
    val history: List<MonthSummary> = emptyList(),
    val current: MonthSummary = MonthSummary(YearMonth.now(), 0, 0),
    val expenseTotals: List<CategoryTotal> = emptyList(),
    val incomeTotals: List<CategoryTotal> = emptyList(),
    val averageDailyExpense: Long = 0,
    val isLoading: Boolean = true,
)

@OptIn(ExperimentalCoroutinesApi::class)
class ReportsViewModel(
    private val transactions: TransactionRepository,
    private val backup: BackupRepository,
    private val today: () -> LocalDate = { LocalDate.now() },
) : ViewModel() {

    private val month = MutableStateFlow(YearMonth.now())
    private val messageChannel = Channel<UiMessage>(Channel.BUFFERED)
    val messages: Flow<UiMessage> = messageChannel.receiveAsFlow()

    val uiState: StateFlow<ReportsUiState> = month.flatMapLatest { m ->
        val first = m.minusMonths(HISTORY_MONTHS - 1L)
        transactions.observeInRange(first.atDay(1), m.atEndOfMonth()).map { items ->
            val current = FinanceCalculator.monthSummary(m, items)
            val inMonth = items.filter { YearMonth.from(it.transaction.date) == m }
            val days = when {
                m == YearMonth.from(today()) -> today().dayOfMonth
                m.isAfter(YearMonth.from(today())) -> 0
                else -> m.lengthOfMonth()
            }
            ReportsUiState(
                month = m,
                history = FinanceCalculator.monthlySummaries(m, HISTORY_MONTHS, items),
                current = current,
                expenseTotals = FinanceCalculator.categoryTotals(inMonth, TransactionType.EXPENSE),
                incomeTotals = FinanceCalculator.categoryTotals(inMonth, TransactionType.INCOME),
                averageDailyExpense = FinanceCalculator.averageDailyExpense(current, days),
                isLoading = false,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReportsUiState())

    fun setMonth(value: YearMonth) { month.value = value }

    /** Eksport do pliku wskazanego przez użytkownika (Storage Access Framework). */
    fun exportCsv(openStream: () -> OutputStream?) {
        viewModelScope.launch {
            val stream = runCatching { openStream() }.getOrNull()
            if (stream == null) {
                messageChannel.send(UiMessage(R.string.error_file_io))
                return@launch
            }
            when (val r = backup.exportCsv(stream)) {
                is Outcome.Success -> messageChannel.send(UiMessage(R.string.msg_csv_exported, listOf(r.value)))
                is Outcome.Failure -> messageChannel.send(r.error.toUiMessage())
            }
        }
    }

    companion object {
        const val HISTORY_MONTHS = 6
        val Factory = viewModelFactory {
            initializer { ReportsViewModel(container.transactionRepository, container.backupRepository) }
        }
    }
}
