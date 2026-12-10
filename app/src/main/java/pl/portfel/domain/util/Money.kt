package pl.portfel.domain.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/** Konwersje kwot między tekstem wprowadzonym przez użytkownika a groszami. */
object Money {
    /** Maksymalna kwota pojedynczej transakcji: 10 mln. */
    const val MAX_MINOR: Long = 10_000_000_00L

    /**
     * Parsuje kwotę wpisaną przez użytkownika („12,50”, „12.5”, „1 200”).
     * @return kwota w groszach lub null, gdy tekst nie jest poprawną kwotą
     *         (więcej niż 2 miejsca po przecinku, litery, wartość ujemna itp.).
     */
    fun parseToMinor(input: String): Long? {
        val normalized = input.trim()
            .replace(" ", "")
            .replace(" ", "")
            .replace(',', '.')
        if (normalized.isEmpty()) return null
        if (!AMOUNT_REGEX.matches(normalized)) return null
        return try {
            BigDecimal(normalized).movePointRight(2).longValueExact()
        } catch (_: ArithmeticException) {
            null
        } catch (_: NumberFormatException) {
            null
        }
    }

    /** Zamienia grosze na tekst do pola edycji („1234.5” -> „1234,50”). */
    fun minorToInput(minor: Long): String =
        BigDecimal.valueOf(minor, 2).toPlainString().replace('.', ',')

    /** Formatuje kwotę z symbolem waluty, np. „1 234,56 zł”. */
    fun format(minor: Long, currency: String = "PLN", locale: Locale = Locale.forLanguageTag("pl-PL")): String {
        val format = NumberFormat.getCurrencyInstance(locale)
        runCatching { format.currency = Currency.getInstance(currency) }
        return format.format(BigDecimal.valueOf(minor, 2))
    }

    /** Przelicza kwotę w walucie obcej na PLN według kursu (zaokrąglenie bankierskie). */
    fun convertToPln(originalMinor: Long, rate: Double): Long =
        BigDecimal.valueOf(originalMinor)
            .multiply(BigDecimal.valueOf(rate))
            .setScale(0, RoundingMode.HALF_EVEN)
            .longValueExact()

    private val AMOUNT_REGEX = Regex("""^\d{1,10}(\.\d{1,2})?$""")
}
