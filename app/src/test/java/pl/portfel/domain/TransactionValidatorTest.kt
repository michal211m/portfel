package pl.portfel.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.portfel.domain.validation.FieldError
import pl.portfel.domain.validation.TransactionInput
import pl.portfel.domain.validation.TransactionValidator
import java.time.LocalDate

class TransactionValidatorTest {
    private val today = LocalDate.of(2026, 12, 10)
    private val validator = TransactionValidator { today }
    private val valid = TransactionInput("25,99", 1L, today, "Zakupy", "PLN", 1.0)

    @Test
    fun `valid input passes and returns parsed amount`() {
        val result = validator.validate(valid)
        assertTrue(result.isValid)
        assertEquals(2599L, result.amountMinor)
    }

    @Test
    fun `empty amount is required`() {
        assertEquals(FieldError.REQUIRED, validator.validate(valid.copy(amountText = " ")).amountError)
    }

    @Test
    fun `malformed amount is rejected`() {
        assertEquals(FieldError.INVALID_AMOUNT, validator.validate(valid.copy(amountText = "12,345")).amountError)
    }

    @Test
    fun `zero amount is rejected`() {
        assertEquals(FieldError.AMOUNT_NOT_POSITIVE, validator.validate(valid.copy(amountText = "0")).amountError)
    }

    @Test
    fun `too large amount is rejected`() {
        assertEquals(FieldError.AMOUNT_TOO_LARGE, validator.validate(valid.copy(amountText = "10000000,01")).amountError)
    }

    @Test
    fun `category is required`() {
        val result = validator.validate(valid.copy(categoryId = null))
        assertFalse(result.isValid)
        assertEquals(FieldError.REQUIRED, result.categoryError)
    }

    @Test
    fun `date more than a year ahead is rejected`() {
        assertEquals(FieldError.DATE_IN_FUTURE, validator.validate(valid.copy(date = today.plusYears(1).plusDays(1))).dateError)
        assertNull(validator.validate(valid.copy(date = today.plusDays(30))).dateError)
    }

    @Test
    fun `note longer than limit is rejected`() {
        val note = "a".repeat(TransactionValidator.MAX_NOTE_LENGTH + 1)
        assertEquals(FieldError.TOO_LONG, validator.validate(valid.copy(note = note)).noteError)
    }

    @Test
    fun `foreign currency requires exchange rate`() {
        assertEquals(FieldError.MISSING_RATE, validator.validate(valid.copy(currency = "EUR", rate = null)).currencyError)
        assertTrue(validator.validate(valid.copy(currency = "EUR", rate = 4.25)).isValid)
    }
}
