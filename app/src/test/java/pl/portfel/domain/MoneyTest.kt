package pl.portfel.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pl.portfel.domain.util.Money

class MoneyTest {

    @Test
    fun `parses amounts with comma, dot and spaces`() {
        assertEquals(1250L, Money.parseToMinor("12,50"))
        assertEquals(1250L, Money.parseToMinor("12.5"))
        assertEquals(120000L, Money.parseToMinor("1 200"))
        assertEquals(7L, Money.parseToMinor("0,07"))
        assertEquals(100L, Money.parseToMinor(" 1 "))
    }

    @Test
    fun `rejects invalid amounts`() {
        listOf("", "abc", "12,345", "-5", "1,2,3", "12.", ",5", "1e5", "12345678901").forEach {
            assertNull("'$it' should be rejected", Money.parseToMinor(it))
        }
    }

    @Test
    fun `converts minor units back to input text`() {
        assertEquals("12,50", Money.minorToInput(1250))
        assertEquals("0,05", Money.minorToInput(5))
    }

    @Test
    fun `formats amount in polish locale`() {
        val formatted = Money.format(123456).replace(' ', ' ').replace(' ', ' ')
        assertEquals("1 234,56 zł", formatted)
    }

    @Test
    fun `converts foreign currency with bankers rounding`() {
        assertEquals(42500L, Money.convertToPln(10000, 4.25))       // 100 EUR * 4.25
        assertEquals(410L, Money.convertToPln(100, 4.0958))          // 1 USD -> 4.0958 -> 4.10
        assertEquals(0L, Money.convertToPln(0, 4.0))
    }
}
