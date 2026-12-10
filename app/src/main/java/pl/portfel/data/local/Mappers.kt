package pl.portfel.data.local

import pl.portfel.domain.model.Budget
import pl.portfel.domain.model.BudgetProgress
import pl.portfel.domain.model.Category
import pl.portfel.domain.model.CategoryTotal
import pl.portfel.domain.model.ExchangeRate
import pl.portfel.domain.model.Transaction
import pl.portfel.domain.model.TransactionWithCategory
import java.time.LocalDate
import java.time.YearMonth

fun CategoryEntity.toDomain() = Category(id, name, type, color)
fun Category.toEntity() = CategoryEntity(id, name.trim(), type, colorArgb)

fun TransactionEntity.toDomain() = Transaction(
    id = id,
    type = type,
    amountMinor = amount,
    categoryId = categoryId,
    date = LocalDate.ofEpochDay(date),
    note = note,
    currency = currency,
    originalAmountMinor = originalAmount,
    exchangeRate = exchangeRate,
)

fun Transaction.toEntity() = TransactionEntity(
    id = id,
    type = type,
    amount = amountMinor,
    categoryId = categoryId,
    date = date.toEpochDay(),
    note = note.trim(),
    currency = currency,
    originalAmount = originalAmountMinor,
    exchangeRate = exchangeRate,
)

fun TransactionWithCategoryRow.toDomain() = TransactionWithCategory(transaction.toDomain(), categoryName, categoryColor)

fun CategoryTotalRow.toDomain() = CategoryTotal(categoryId, categoryName, categoryColor, total)

fun BudgetEntity.toDomain() = Budget(id, categoryId, YearMonth.of(year, month), limitAmount)
fun Budget.toEntity() = BudgetEntity(id, categoryId, month.year, month.monthValue, limitMinor)

fun BudgetProgressRow.toDomain() = BudgetProgress(budget.toDomain(), categoryName, categoryColor, spent)

fun ExchangeRateEntity.toDomain() = ExchangeRate(code, currencyName, mid, LocalDate.ofEpochDay(effectiveDate))
