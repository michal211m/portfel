package pl.portfel.domain.usecase

import pl.portfel.domain.model.TransactionType
import pl.portfel.domain.model.TransactionWithCategory
import java.math.BigDecimal

/** Generuje plik CSV (RFC 4180, separator „;” – zgodny z polskim Excelem). */
object CsvFormatter {
    const val SEPARATOR = ';'
    val HEADER = listOf("id", "data", "typ", "kategoria", "kwota_pln", "waluta", "kwota_oryginalna", "kurs", "opis")

    fun format(items: List<TransactionWithCategory>): String = buildString {
        appendLine(HEADER.joinToString(SEPARATOR.toString()))
        items.forEach { item ->
            val t = item.transaction
            val row = listOf(
                t.id.toString(),
                t.date.toString(),
                if (t.type == TransactionType.INCOME) "przychod" else "wydatek",
                item.categoryName,
                BigDecimal.valueOf(t.amountMinor, 2).toPlainString(),
                t.currency,
                BigDecimal.valueOf(t.originalAmountMinor, 2).toPlainString(),
                t.exchangeRate.toString(),
                t.note,
            )
            appendLine(row.joinToString(SEPARATOR.toString()) { escape(it) })
        }
    }

    /**
     * Ujmuje pole w cudzysłowy, gdy zawiera separator, cudzysłów lub znak nowej linii.
     * Dodatkowo neutralizuje „CSV injection” (pola zaczynające się od =, +, -, @).
     */
    fun escape(value: String): String {
        val safe = if (value.isNotEmpty() && value[0] in "=+-@" && value.toBigDecimalOrNull() == null) "'$value" else value
        val needsQuotes = safe.any { it == SEPARATOR || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuotes) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }
}
