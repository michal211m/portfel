package pl.portfel.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import pl.portfel.domain.model.TransactionType

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY type, name COLLATE NOCASE")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE type = :type ORDER BY name COLLATE NOCASE")
    fun observeByType(type: TransactionType): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories")
    suspend fun getAll(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(category: CategoryEntity): Long

    @Update(onConflict = OnConflictStrategy.ABORT)
    suspend fun update(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("SELECT COUNT(*) FROM transactions WHERE categoryId = :id")
    suspend fun countTransactions(id: Long): Int
}

@Dao
interface TransactionDao {
    @Query(
        """
        SELECT t.*, c.name AS categoryName, c.color AS categoryColor
        FROM transactions t INNER JOIN categories c ON c.id = t.categoryId
        WHERE t.date BETWEEN :fromDay AND :toDay
          AND (:type IS NULL OR t.type = :type)
          AND (:categoryId IS NULL OR t.categoryId = :categoryId)
          AND (:query = '' OR t.note LIKE '%' || :query || '%' ESCAPE '\' OR c.name LIKE '%' || :query || '%' ESCAPE '\')
        ORDER BY t.date DESC, t.id DESC
        """,
    )
    fun observeFiltered(
        fromDay: Long,
        toDay: Long,
        type: TransactionType?,
        categoryId: Long?,
        query: String,
    ): Flow<List<TransactionWithCategoryRow>>

    @Query(
        """
        SELECT c.id AS categoryId, c.name AS categoryName, c.color AS categoryColor, SUM(t.amount) AS total
        FROM transactions t INNER JOIN categories c ON c.id = t.categoryId
        WHERE t.date BETWEEN :fromDay AND :toDay AND t.type = :type
        GROUP BY c.id ORDER BY total DESC
        """,
    )
    fun observeCategoryTotals(fromDay: Long, toDay: Long, type: TransactionType): Flow<List<CategoryTotalRow>>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: Long): TransactionEntity?

    @Query(
        """
        SELECT t.*, c.name AS categoryName, c.color AS categoryColor
        FROM transactions t INNER JOIN categories c ON c.id = t.categoryId
        ORDER BY t.date DESC, t.id DESC
        """,
    )
    suspend fun getAllWithCategory(): List<TransactionWithCategoryRow>

    @Query("SELECT * FROM transactions")
    suspend fun getAll(): List<TransactionEntity>

    @Upsert
    suspend fun upsert(transaction: TransactionEntity): Long

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long): Int
}

@Dao
interface BudgetDao {
    @Query(
        """
        SELECT b.*, c.name AS categoryName, c.color AS categoryColor,
            COALESCE((SELECT SUM(t.amount) FROM transactions t
                      WHERE t.categoryId = b.categoryId AND t.type = 'EXPENSE'
                        AND t.date BETWEEN :fromDay AND :toDay), 0) AS spent
        FROM budgets b INNER JOIN categories c ON c.id = b.categoryId
        WHERE b.year = :year AND b.month = :month
        ORDER BY c.name COLLATE NOCASE
        """,
    )
    fun observeProgress(year: Int, month: Int, fromDay: Long, toDay: Long): Flow<List<BudgetProgressRow>>

    @Query("SELECT * FROM budgets")
    suspend fun getAll(): List<BudgetEntity>

    @Upsert
    suspend fun upsert(budget: BudgetEntity): Long

    @Query("DELETE FROM budgets WHERE id = :id")
    suspend fun deleteById(id: Long): Int
}

@Dao
interface ExchangeRateDao {
    @Query("SELECT * FROM exchange_rates ORDER BY code")
    fun observeAll(): Flow<List<ExchangeRateEntity>>

    @Query("DELETE FROM exchange_rates")
    suspend fun clear()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(rates: List<ExchangeRateEntity>)

    /** Atomowa podmiana całej tabeli kursów. */
    @Transaction
    suspend fun replaceAll(rates: List<ExchangeRateEntity>) {
        clear()
        insertAll(rates)
    }
}

/** Operacje na całej bazie – używane przy przywracaniu kopii zapasowej. */
@Dao
interface BackupDao {
    @Query("DELETE FROM transactions") suspend fun clearTransactions()
    @Query("DELETE FROM budgets") suspend fun clearBudgets()
    @Query("DELETE FROM categories") suspend fun clearCategories()
    @Insert suspend fun insertCategories(items: List<CategoryEntity>)
    @Insert suspend fun insertTransactions(items: List<TransactionEntity>)
    @Insert suspend fun insertBudgets(items: List<BudgetEntity>)

    @Transaction
    suspend fun replaceAll(
        categories: List<CategoryEntity>,
        transactions: List<TransactionEntity>,
        budgets: List<BudgetEntity>,
    ) {
        clearTransactions()
        clearBudgets()
        clearCategories()
        insertCategories(categories)
        insertTransactions(transactions)
        insertBudgets(budgets)
    }
}
