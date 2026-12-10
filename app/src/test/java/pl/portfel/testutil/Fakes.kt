package pl.portfel.testutil

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import pl.portfel.domain.model.AppError
import pl.portfel.domain.model.Category
import pl.portfel.domain.model.CategoryTotal
import pl.portfel.domain.model.ExchangeRate
import pl.portfel.domain.model.Outcome
import pl.portfel.domain.model.Transaction
import pl.portfel.domain.model.TransactionFilter
import pl.portfel.domain.model.TransactionType
import pl.portfel.domain.model.TransactionWithCategory
import pl.portfel.domain.repository.CategoryRepository
import pl.portfel.domain.repository.ExchangeRateRepository
import pl.portfel.domain.repository.TransactionRepository
import pl.portfel.domain.usecase.FinanceCalculator
import java.time.LocalDate
import java.time.YearMonth

class FakeCategoryRepository(initial: List<Category> = DEFAULT) : CategoryRepository {
    val items = MutableStateFlow(initial)
    var usedIds: Set<Long> = emptySet()
    var failNextSave: AppError? = null

    override fun observeCategories(): Flow<List<Category>> = items
    override fun observeCategories(type: TransactionType): Flow<List<Category>> = items.map { l -> l.filter { it.type == type } }

    override suspend fun save(category: Category): Outcome<Long> {
        failNextSave?.let { failNextSave = null; return Outcome.Failure(it) }
        if (items.value.any { it.name.equals(category.name, true) && it.type == category.type && it.id != category.id }) {
            return Outcome.Failure(AppError.Duplicate)
        }
        val id = if (category.id == 0L) (items.value.maxOfOrNull { it.id } ?: 0) + 1 else category.id
        items.update { list -> list.filter { it.id != id } + category.copy(id = id) }
        return Outcome.Success(id)
    }

    override suspend fun delete(id: Long): Outcome<Unit> {
        if (id in usedIds) return Outcome.Failure(AppError.CategoryInUse)
        items.update { list -> list.filter { it.id != id } }
        return Outcome.Success(Unit)
    }

    companion object {
        val FOOD = Category(1, "Jedzenie", TransactionType.EXPENSE, 0xFFE57373.toInt())
        val SALARY = Category(2, "Wynagrodzenie", TransactionType.INCOME, 0xFF81C784.toInt())
        val DEFAULT = listOf(FOOD, SALARY)
    }
}

class FakeTransactionRepository(private val categories: FakeCategoryRepository = FakeCategoryRepository()) : TransactionRepository {
    val items = MutableStateFlow<List<Transaction>>(emptyList())
    var failNextSave: AppError? = null

    private fun withCategory(t: Transaction): TransactionWithCategory {
        val c = categories.items.value.first { it.id == t.categoryId }
        return TransactionWithCategory(t, c.name, c.colorArgb)
    }

    override fun observeTransactions(filter: TransactionFilter): Flow<List<TransactionWithCategory>> = items.map { list ->
        list.filter { t ->
            (filter.month == null || YearMonth.from(t.date) == filter.month) &&
                (filter.type == null || t.type == filter.type) &&
                (filter.categoryId == null || t.categoryId == filter.categoryId)
        }.map(::withCategory).filter { filter.query.isBlank() || it.transaction.note.contains(filter.query, true) || it.categoryName.contains(filter.query, true) }
    }

    override fun observeInRange(from: LocalDate, to: LocalDate) = items.map { list ->
        list.filter { !it.date.isBefore(from) && !it.date.isAfter(to) }.map(::withCategory)
    }

    override fun observeCategoryTotals(month: YearMonth, type: TransactionType): Flow<List<CategoryTotal>> =
        observeTransactions(TransactionFilter(month = month)).map { FinanceCalculator.categoryTotals(it, type) }

    override suspend fun getById(id: Long) = items.value.firstOrNull { it.id == id }
    override suspend fun getAll() = items.value.map(::withCategory)

    override suspend fun save(transaction: Transaction): Outcome<Long> {
        failNextSave?.let { failNextSave = null; return Outcome.Failure(it) }
        val id = if (transaction.id == 0L) (items.value.maxOfOrNull { it.id } ?: 0) + 1 else transaction.id
        items.update { list -> list.filter { it.id != id } + transaction.copy(id = id) }
        return Outcome.Success(id)
    }

    override suspend fun delete(id: Long): Outcome<Unit> {
        if (items.value.none { it.id == id }) return Outcome.Failure(AppError.NotFound)
        items.update { list -> list.filter { it.id != id } }
        return Outcome.Success(Unit)
    }
}

class FakeExchangeRateRepository(initial: List<ExchangeRate> = listOf(EUR)) : ExchangeRateRepository {
    val rates = MutableStateFlow(initial)
    var refreshResult: Outcome<Unit> = Outcome.Success(Unit)
    override fun observeRates(): Flow<List<ExchangeRate>> = rates
    override suspend fun refresh(): Outcome<Unit> = refreshResult

    companion object {
        val EUR = ExchangeRate("EUR", "euro", 4.25, LocalDate.of(2026, 12, 9))
    }
}
