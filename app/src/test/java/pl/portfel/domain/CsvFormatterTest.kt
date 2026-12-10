package pl.portfel.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import pl.portfel.domain.model.Transaction
import pl.portfel.domain.model.TransactionType
import pl.portfel.domain.model.TransactionWithCategory
import pl.portfel.domain.usecase.CsvFormatter
import java.time.LocalDate

class CsvFormatterTest {
    @Test
    fun `escapes separators quotes and newlines`() {
        assertEquals("abc", CsvFormatter.escape("abc"))
        assertEquals("\"a;b\"", CsvFormatter.escape("a;b"))
        assertEquals("\"say \"\"hi\"\"\"", CsvFormatter.escape("say \"hi\""))
        assertEquals("\"line1\nline2\"", CsvFormatter.escape("line1\nline2"))
    }

    @Test
    fun `neutralizes formula injection`() {
        assertEquals("'=SUM(A1:A2)", CsvFormatter.escape("=SUM(A1:A2)"))
        assertEquals("'@cmd", CsvFormatter.escape("@cmd"))
        assertEquals("-12.50", CsvFormatter.escape("-12.50"))
    }

    @Test
    fun `formats header and rows`() {
        val t = Transaction(7, TransactionType.EXPENSE, 4250, 1, LocalDate.of(2026, 12, 1), "Obiad; deser", "EUR", 1000, 4.25)
        val lines = CsvFormatter.format(listOf(TransactionWithCategory(t, "Jedzenie", 0))).trim().lines()
        assertEquals(CsvFormatter.HEADER.joinToString(";"), lines[0])
        assertEquals("7;2026-12-01;wydatek;Jedzenie;42.50;EUR;10.00;4.25;\"Obiad; deser\"", lines[1])
    }
}
