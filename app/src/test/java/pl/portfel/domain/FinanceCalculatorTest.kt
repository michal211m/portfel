package pl.portfel.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import pl.portfel.domain.model.Budget
import pl.portfel.domain.model.BudgetProgress
import pl.portfel.domain.model.Transaction
import pl.portfel.domain.model.TransactionType
import pl.portfel.domain.model.TransactionType.EXPENSE
import pl.portfel.domain.model.TransactionType.INCOME
import pl.portfel.domain.model.TransactionWithCategory
import pl.portfel.domain.usecase.FinanceCalculator
import java.time.LocalDate
import java.time.YearMonth

class FinanceCalculatorTest {
    private fun tx(id: Long, type: TransactionType, amount: Long, date: String, cat: Long = 1, name: String = "Jedzenie") =
        TransactionWithCategory(Transaction(id, type, amount, cat, LocalDate.parse(date), ""), name, 0)

    private val items = listOf(
        tx(1, INCOME, 500000, "2026-12-01", 2, "Wynagrodzenie"),
        tx(2, EXPENSE, 12000, "2026-12-03"),
        tx(3, EXPENSE, 8000, "2026-12-05", 3, "Transport"),
        tx(4, EXPENSE, 30000, "2026-12-07"),
        tx(5, EXPENSE, 9999, "2026-11-28"),
    )

    @Test
    fun `month summary counts only given month`() {
        val s = FinanceCalculator.monthSummary(YearMonth.of(2026, 12), items)
        assertEquals(500000L, s.incomeMinor)
        assertEquals(50000L, s.expenseMinor)
        assertEquals(450000L, s.balanceMinor)
    }

    @Test
    fun `category totals are grouped and sorted descending`() {
        val totals = FinanceCalculator.categoryTotals(items.filter { it.transaction.date.monthValue == 12 }, EXPENSE)
        assertEquals(listOf("Jedzenie" to 42000L, "Transport" to 8000L), totals.map { it.categoryName to it.totalMinor })
    }

    @Test
    fun `monthly summaries include empty months in ascending order`() {
        val list = FinanceCalculator.monthlySummaries(YearMonth.of(2026, 12), 3, items)
        assertEquals(listOf(YearMonth.of(2026, 10), YearMonth.of(2026, 11), YearMonth.of(2026, 12)), list.map { it.month })
        assertEquals(0L, list[0].expenseMinor)
        assertEquals(9999L, list[1].expenseMinor)
    }

    @Test
    fun `average daily expense`() {
        val s = FinanceCalculator.monthSummary(YearMonth.of(2026, 12), items)
        assertEquals(5000L, FinanceCalculator.averageDailyExpense(s, 10))
        assertEquals(0L, FinanceCalculator.averageDailyExpense(s, 0))
    }

    @Test
    fun `budget progress flags`() {
        val budget = Budget(1, 1, YearMonth.of(2026, 12), 10000)
        assertEquals(false, BudgetProgress(budget, "", 0, 7000).isWarning)
        assertEquals(true, BudgetProgress(budget, "", 0, 8500).isWarning)
        assertEquals(true, BudgetProgress(budget, "", 0, 10001).isExceeded)
        assertEquals(-1L, BudgetProgress(budget, "", 0, 10001).remainingMinor)
    }
}
