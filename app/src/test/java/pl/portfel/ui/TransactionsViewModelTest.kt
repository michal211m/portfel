package pl.portfel.ui

import app.cash.turbine.test
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import pl.portfel.R
import pl.portfel.domain.model.Transaction
import pl.portfel.domain.model.TransactionType
import pl.portfel.testutil.FakeCategoryRepository
import pl.portfel.testutil.FakeTransactionRepository
import pl.portfel.testutil.MainDispatcherRule
import pl.portfel.ui.transactions.TransactionsViewModel
import java.time.LocalDate
import java.time.YearMonth

class TransactionsViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()
    private val categories = FakeCategoryRepository()
    private val repo = FakeTransactionRepository(categories)

    private suspend fun seed() {
        val now = LocalDate.now()
        repo.save(Transaction(0, TransactionType.EXPENSE, 1000, 1, now, "pizza"))
        repo.save(Transaction(0, TransactionType.INCOME, 500000, 2, now, "grudzień"))
        repo.save(Transaction(0, TransactionType.EXPENSE, 2000, 1, now.minusMonths(1), "stare"))
    }

    @Test
    fun `filters by month, type and query`() = runTest {
        seed()
        val vm = TransactionsViewModel(repo, categories)
        vm.uiState.test {
            advanceTimeBy(500)
            assertEquals(2, expectMostRecentItem().items.size)
            vm.setType(TransactionType.EXPENSE)
            advanceTimeBy(500)
            assertEquals(listOf("pizza"), expectMostRecentItem().items.map { it.transaction.note })
            vm.setType(null)
            vm.setQuery("grud")
            advanceTimeBy(500)
            assertEquals(listOf("grudzień"), expectMostRecentItem().items.map { it.transaction.note })
            vm.setQuery("")
            vm.setMonth(YearMonth.now().minusMonths(1))
            advanceTimeBy(500)
            val s = expectMostRecentItem()
            assertEquals(listOf("stare"), s.items.map { it.transaction.note })
            assertEquals(2000L, s.totalExpense)
        }
    }

    @Test
    fun `delete offers undo that restores transaction`() = runTest {
        seed()
        val vm = TransactionsViewModel(repo, categories)
        val item = repo.getAll().first { it.transaction.note == "pizza" }
        vm.messages.test {
            vm.delete(item)
            val msg = awaitItem()
            assertEquals(R.string.msg_transaction_deleted, msg.text)
            assertEquals(2, repo.items.value.size)
            msg.action!!.invoke()
            assertEquals(3, repo.items.value.size)
        }
    }
}
