package pl.portfel.domain.usecase

import pl.portfel.domain.model.CategoryTotal
import pl.portfel.domain.model.MonthSummary
import pl.portfel.domain.model.TransactionType
import pl.portfel.domain.model.TransactionWithCategory
import java.time.YearMonth

/**
 * Obliczenia statystyczne na listach transakcji. Bezstanowe funkcje czyste –
 * wykorzystywane przez ViewModele pulpitu i raportów oraz testowane jednostkowo.
 */
object FinanceCalculator {

    fun monthSummary(month: YearMonth, items: List<TransactionWithCategory>): MonthSummary {
        val inMonth = items.filter { YearMonth.from(it.transaction.date) == month }
        return MonthSummary(
            month = month,
            incomeMinor = inMonth.sumOf(TransactionType.INCOME),
            expenseMinor = inMonth.sumOf(TransactionType.EXPENSE),
        )
    }

    /** Podsumowania dla `count` kolejnych miesięcy kończących się na `lastMonth` (rosnąco). */
    fun monthlySummaries(lastMonth: YearMonth, count: Int, items: List<TransactionWithCategory>): List<MonthSummary> {
        val grouped = items.groupBy { YearMonth.from(it.transaction.date) }
        return (count - 1 downTo 0).map { offset ->
            val month = lastMonth.minusMonths(offset.toLong())
            val list = grouped[month].orEmpty()
            MonthSummary(month, list.sumOf(TransactionType.INCOME), list.sumOf(TransactionType.EXPENSE))
        }
    }

    fun categoryTotals(items: List<TransactionWithCategory>, type: TransactionType): List<CategoryTotal> =
        items.filter { it.transaction.type == type }
            .groupBy { it.transaction.categoryId }
            .map { (id, list) ->
                CategoryTotal(id, list.first().categoryName, list.first().categoryColor, list.sumOf { it.transaction.amountMinor })
            }
            .sortedByDescending { it.totalMinor }

    /** Średni dzienny wydatek w miesiącu (dla bieżącego miesiąca liczony do dzisiaj). */
    fun averageDailyExpense(summary: MonthSummary, daysElapsed: Int): Long =
        if (daysElapsed <= 0) 0 else summary.expenseMinor / daysElapsed

    private fun List<TransactionWithCategory>.sumOf(type: TransactionType): Long =
        filter { it.transaction.type == type }.sumOf { it.transaction.amountMinor }
}
