package pl.portfel.data.repository

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import pl.portfel.data.local.BudgetDao
import pl.portfel.data.local.CategoryDao
import pl.portfel.data.local.TransactionDao
import pl.portfel.data.local.toDomain
import pl.portfel.data.local.toEntity
import pl.portfel.domain.model.AppError
import pl.portfel.domain.model.Budget
import pl.portfel.domain.model.BudgetProgress
import pl.portfel.domain.model.Category
import pl.portfel.domain.model.CategoryTotal
import pl.portfel.domain.model.Outcome
import pl.portfel.domain.model.Transaction
import pl.portfel.domain.model.TransactionFilter
import pl.portfel.domain.model.TransactionType
import pl.portfel.domain.model.TransactionWithCategory
import pl.portfel.domain.repository.BudgetRepository
import pl.portfel.domain.repository.CategoryRepository
import pl.portfel.domain.repository.TransactionRepository
import java.time.LocalDate
import java.time.YearMonth

class TransactionRepositoryImpl(
    private val dao: TransactionDao,
    private val io: CoroutineDispatcher,
) : TransactionRepository {

    override fun observeTransactions(filter: TransactionFilter): Flow<List<TransactionWithCategory>> {
        val from = filter.month?.atDay(1)?.toEpochDay() ?: Long.MIN_VALUE
        val to = filter.month?.atEndOfMonth()?.toEpochDay() ?: Long.MAX_VALUE
        return dao.observeFiltered(from, to, filter.type, filter.categoryId, escapeLike(filter.query.trim()))
            .map { rows -> rows.map { it.toDomain() } }
            .flowOn(io)
    }

    override fun observeInRange(from: LocalDate, to: LocalDate): Flow<List<TransactionWithCategory>> =
        dao.observeFiltered(from.toEpochDay(), to.toEpochDay(), null, null, "")
            .map { rows -> rows.map { it.toDomain() } }
            .flowOn(io)

    override fun observeCategoryTotals(month: YearMonth, type: TransactionType): Flow<List<CategoryTotal>> =
        dao.observeCategoryTotals(month.atDay(1).toEpochDay(), month.atEndOfMonth().toEpochDay(), type)
            .map { rows -> rows.map { it.toDomain() } }
            .flowOn(io)

    override suspend fun getById(id: Long): Transaction? = withContext(io) { dao.getById(id)?.toDomain() }

    override suspend fun getAll(): List<TransactionWithCategory> = withContext(io) {
        dao.getAllWithCategory().map { it.toDomain() }
    }

    override suspend fun save(transaction: Transaction): Outcome<Long> = withContext(io) {
        safeCall {
            val id = dao.upsert(transaction.toEntity())
            // @Upsert zwraca -1 przy aktualizacji istniejącego wiersza.
            if (id == -1L) transaction.id else id
        }
    }

    override suspend fun delete(id: Long): Outcome<Unit> = withContext(io) {
        safeCall { dao.deleteById(id) }.let { result ->
            when {
                result is Outcome.Success && result.value == 0 -> Outcome.Failure(AppError.NotFound)
                result is Outcome.Success -> Outcome.Success(Unit)
                else -> result as Outcome.Failure
            }
        }
    }

    /** Escapuje znaki specjalne LIKE, by wyszukiwanie „50%” działało dosłownie. */
    private fun escapeLike(q: String) = q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
}

class CategoryRepositoryImpl(
    private val dao: CategoryDao,
    private val io: CoroutineDispatcher,
) : CategoryRepository {

    override fun observeCategories(): Flow<List<Category>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }.flowOn(io)

    override fun observeCategories(type: TransactionType): Flow<List<Category>> =
        dao.observeByType(type).map { list -> list.map { it.toDomain() } }.flowOn(io)

    override suspend fun save(category: Category): Outcome<Long> = withContext(io) {
        safeCall {
            if (category.id == 0L) {
                dao.insert(category.toEntity())
            } else {
                dao.update(category.toEntity())
                category.id
            }
        }
    }

    override suspend fun delete(id: Long): Outcome<Unit> = withContext(io) {
        if (dao.countTransactions(id) > 0) return@withContext Outcome.Failure(AppError.CategoryInUse)
        when (val r = safeCall { dao.deleteById(id) }) {
            is Outcome.Success -> if (r.value == 0) Outcome.Failure(AppError.NotFound) else Outcome.Success(Unit)
            is Outcome.Failure -> if (r.error == AppError.Duplicate) Outcome.Failure(AppError.CategoryInUse) else r
        }
    }
}

class BudgetRepositoryImpl(
    private val dao: BudgetDao,
    private val io: CoroutineDispatcher,
) : BudgetRepository {

    override fun observeProgress(month: YearMonth): Flow<List<BudgetProgress>> =
        dao.observeProgress(
            year = month.year,
            month = month.monthValue,
            fromDay = month.atDay(1).toEpochDay(),
            toDay = month.atEndOfMonth().toEpochDay(),
        ).map { rows -> rows.map { it.toDomain() } }.flowOn(io)

    override suspend fun save(budget: Budget): Outcome<Long> = withContext(io) {
        safeCall {
            val id = dao.upsert(budget.toEntity())
            if (id == -1L) budget.id else id
        }
    }

    override suspend fun delete(id: Long): Outcome<Unit> = withContext(io) {
        safeCall { dao.deleteById(id); Unit }
    }
}
