package pl.portfel.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import pl.portfel.data.backup.BackupRepositoryImpl
import pl.portfel.data.local.PortfelDatabase
import pl.portfel.data.repository.BudgetRepositoryImpl
import pl.portfel.data.repository.CategoryRepositoryImpl
import pl.portfel.data.repository.TransactionRepositoryImpl
import pl.portfel.domain.model.AppError
import pl.portfel.domain.model.Budget
import pl.portfel.domain.model.Category
import pl.portfel.domain.model.Outcome
import pl.portfel.domain.model.Transaction
import pl.portfel.domain.model.TransactionFilter
import pl.portfel.domain.model.TransactionType
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.YearMonth

/** Testy integracyjne warstwy danych na bazie Room w pamięci. */
@RunWith(AndroidJUnit4::class)
class DatabaseTest {
    private lateinit var db: PortfelDatabase
    private lateinit var categories: CategoryRepositoryImpl
    private lateinit var transactions: TransactionRepositoryImpl
    private lateinit var budgets: BudgetRepositoryImpl
    private val month = YearMonth.of(2026, 12)
    private var food = 0L
    private var salary = 0L

    @Before
    fun setUp() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, PortfelDatabase::class.java).build()
        categories = CategoryRepositoryImpl(db.categoryDao(), Dispatchers.IO)
        transactions = TransactionRepositoryImpl(db.transactionDao(), Dispatchers.IO)
        budgets = BudgetRepositoryImpl(db.budgetDao(), Dispatchers.IO)
        food = (categories.save(Category(0, "Jedzenie", TransactionType.EXPENSE, 1)) as Outcome.Success).value
        salary = (categories.save(Category(0, "Pensja", TransactionType.INCOME, 2)) as Outcome.Success).value
    }

    @After
    fun tearDown() = db.close()

    private suspend fun add(type: TransactionType, amount: Long, cat: Long, date: LocalDate, note: String = "") =
        (transactions.save(Transaction(0, type, amount, cat, date, note)) as Outcome.Success).value

    @Test
    fun filterByMonthTypeAndQuery() = runTest {
        add(TransactionType.EXPENSE, 1000, food, month.atDay(3), "pizza 50%")
        add(TransactionType.EXPENSE, 2000, food, month.atDay(5), "obiad")
        add(TransactionType.INCOME, 500000, salary, month.atDay(1))
        add(TransactionType.EXPENSE, 3000, food, month.minusMonths(1).atDay(5))

        assertEquals(3, transactions.observeTransactions(TransactionFilter(month = month)).first().size)
        assertEquals(2, transactions.observeTransactions(TransactionFilter(month = month, type = TransactionType.EXPENSE)).first().size)
        // Znak % w zapytaniu jest traktowany dosłownie.
        assertEquals(listOf("pizza 50%"), transactions.observeTransactions(TransactionFilter(month = month, query = "50%")).first().map { it.transaction.note })
        // Wyszukiwanie po nazwie kategorii.
        assertEquals(1, transactions.observeTransactions(TransactionFilter(month = month, query = "pens")).first().size)
        // Sortowanie malejąco po dacie.
        assertEquals("obiad", transactions.observeTransactions(TransactionFilter(month = month)).first().first().transaction.note)
    }

    @Test
    fun updateExistingTransaction() = runTest {
        val id = add(TransactionType.EXPENSE, 1000, food, month.atDay(3))
        val saved = transactions.save(transactions.getById(id)!!.copy(amountMinor = 1500))
        assertEquals(Outcome.Success(id), saved)
        assertEquals(1500L, transactions.getById(id)!!.amountMinor)
    }

    @Test
    fun categoryTotalsAndBudgetProgress() = runTest {
        add(TransactionType.EXPENSE, 6000, food, month.atDay(3))
        add(TransactionType.EXPENSE, 3000, food, month.atDay(4))
        budgets.save(Budget(0, food, month, 10000))
        val totals = transactions.observeCategoryTotals(month, TransactionType.EXPENSE).first()
        assertEquals(9000L, totals.single().totalMinor)
        val progress = budgets.observeProgress(month).first().single()
        assertEquals(9000L, progress.spentMinor)
        assertTrue(progress.isWarning)
    }

    @Test
    fun duplicateCategoryNameIsRejected() = runTest {
        assertEquals(Outcome.Failure(AppError.Duplicate), categories.save(Category(0, "Jedzenie", TransactionType.EXPENSE, 3)))
    }

    @Test
    fun categoryWithTransactionsCannotBeDeleted() = runTest {
        add(TransactionType.EXPENSE, 1000, food, month.atDay(3))
        assertEquals(Outcome.Failure(AppError.CategoryInUse), categories.delete(food))
        assertEquals(Outcome.Success(Unit), categories.delete(salary))
    }

    @Test
    fun backupRoundTripRestoresData() = runTest {
        add(TransactionType.EXPENSE, 1234, food, month.atDay(3), "test")
        budgets.save(Budget(0, food, month, 50000))
        val backup = BackupRepositoryImpl(db.categoryDao(), db.transactionDao(), db.budgetDao(), db.backupDao(), Dispatchers.IO)
        val out = ByteArrayOutputStream()
        assertEquals(Outcome.Success(1), backup.exportBackup(out))

        transactions.delete(transactions.getAll().single().transaction.id)
        assertEquals(Outcome.Success(1), backup.importBackup(ByteArrayInputStream(out.toByteArray())))
        assertEquals("test", transactions.getAll().single().transaction.note)
        assertEquals(1, budgets.observeProgress(month).first().size)
    }

    @Test
    fun corruptedBackupIsRejectedAndDataKept() = runTest {
        add(TransactionType.EXPENSE, 1234, food, month.atDay(3))
        val backup = BackupRepositoryImpl(db.categoryDao(), db.transactionDao(), db.budgetDao(), db.backupDao(), Dispatchers.IO)
        val result = backup.importBackup(ByteArrayInputStream("{\"broken\":".toByteArray()))
        assertEquals(Outcome.Failure(AppError.InvalidFile), result)
        assertEquals(1, transactions.getAll().size)
    }
}
