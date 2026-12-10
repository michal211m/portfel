package pl.portfel.domain.model

import java.time.LocalDate
import java.time.YearMonth

/** Rodzaj transakcji – przychód lub wydatek. */
enum class TransactionType { INCOME, EXPENSE }

/** Kategoria transakcji (np. „Jedzenie”, „Wynagrodzenie”). */
data class Category(
    val id: Long = 0,
    val name: String,
    val type: TransactionType,
    val colorArgb: Int,
)

/**
 * Transakcja finansowa. Kwoty przechowywane są w groszach (Long), co eliminuje
 * błędy zaokrągleń typowe dla typów zmiennoprzecinkowych.
 *
 * @property amountMinor kwota w PLN (grosze) – po przeliczeniu kursem NBP
 * @property originalAmountMinor kwota w walucie oryginalnej (jednostki setne)
 * @property currency kod ISO 4217 waluty oryginalnej
 * @property exchangeRate kurs średni NBP użyty do przeliczenia (1.0 dla PLN)
 */
data class Transaction(
    val id: Long = 0,
    val type: TransactionType,
    val amountMinor: Long,
    val categoryId: Long,
    val date: LocalDate,
    val note: String,
    val currency: String = PLN,
    val originalAmountMinor: Long = amountMinor,
    val exchangeRate: Double = 1.0,
) {
    companion object {
        const val PLN = "PLN"
    }
}

/** Transakcja wraz z danymi kategorii – model do prezentacji na listach. */
data class TransactionWithCategory(
    val transaction: Transaction,
    val categoryName: String,
    val categoryColor: Int,
)

/** Miesięczny limit wydatków dla kategorii. */
data class Budget(
    val id: Long = 0,
    val categoryId: Long,
    val month: YearMonth,
    val limitMinor: Long,
)

/** Budżet z wyliczonym stopniem wykorzystania. */
data class BudgetProgress(
    val budget: Budget,
    val categoryName: String,
    val categoryColor: Int,
    val spentMinor: Long,
) {
    val ratio: Float get() = if (budget.limitMinor == 0L) 0f else spentMinor.toFloat() / budget.limitMinor
    val remainingMinor: Long get() = budget.limitMinor - spentMinor
    val isExceeded: Boolean get() = spentMinor > budget.limitMinor
    val isWarning: Boolean get() = !isExceeded && ratio >= WARNING_THRESHOLD

    companion object {
        const val WARNING_THRESHOLD = 0.8f
    }
}

/** Kurs średni waluty z tabeli A NBP. */
data class ExchangeRate(
    val code: String,
    val currencyName: String,
    val mid: Double,
    val effectiveDate: LocalDate,
)

/** Kryteria filtrowania listy transakcji. */
data class TransactionFilter(
    val month: YearMonth? = YearMonth.now(),
    val type: TransactionType? = null,
    val categoryId: Long? = null,
    val query: String = "",
)

/** Suma kwot w danej kategorii (np. do wykresu kołowego). */
data class CategoryTotal(
    val categoryId: Long,
    val categoryName: String,
    val colorArgb: Int,
    val totalMinor: Long,
)

/** Podsumowanie przychodów i wydatków w miesiącu. */
data class MonthSummary(
    val month: YearMonth,
    val incomeMinor: Long,
    val expenseMinor: Long,
) {
    val balanceMinor: Long get() = incomeMinor - expenseMinor
}

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Ustawienia użytkownika przechowywane w DataStore. */
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val pinEnabled: Boolean = false,
    val secureScreen: Boolean = false,
)
