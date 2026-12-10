package pl.portfel.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import pl.portfel.domain.model.TransactionType

@Entity(
    tableName = "categories",
    indices = [Index(value = ["name", "type"], unique = true)],
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: TransactionType,
    val color: Int,
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("categoryId"), Index("date")],
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: TransactionType,
    /** Kwota w groszach (PLN). */
    val amount: Long,
    val categoryId: Long,
    /** Data jako liczba dni od 1970-01-01 (LocalDate.toEpochDay) – ułatwia zapytania zakresowe. */
    val date: Long,
    val note: String,
    @ColumnInfo(defaultValue = "PLN") val currency: String,
    val originalAmount: Long,
    @ColumnInfo(defaultValue = "1.0") val exchangeRate: Double,
)

@Entity(
    tableName = "budgets",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["categoryId", "year", "month"], unique = true)],
)
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long,
    val year: Int,
    val month: Int,
    val limitAmount: Long,
)

@Entity(tableName = "exchange_rates")
data class ExchangeRateEntity(
    @PrimaryKey val code: String,
    val currencyName: String,
    val mid: Double,
    val effectiveDate: Long,
)

/** Wynik zapytania łączącego transakcję z kategorią. */
data class TransactionWithCategoryRow(
    @Embedded val transaction: TransactionEntity,
    val categoryName: String,
    val categoryColor: Int,
)

data class CategoryTotalRow(
    val categoryId: Long,
    val categoryName: String,
    val categoryColor: Int,
    val total: Long,
)

data class BudgetProgressRow(
    @Embedded val budget: BudgetEntity,
    val categoryName: String,
    val categoryColor: Int,
    val spent: Long,
)
