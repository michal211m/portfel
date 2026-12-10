package pl.portfel.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pl.portfel.domain.validation.BudgetValidator
import pl.portfel.domain.validation.CategoryValidator
import pl.portfel.domain.validation.FieldError
import pl.portfel.domain.validation.PinValidator

class OtherValidatorsTest {
    @Test
    fun `category name validation`() {
        assertEquals(FieldError.REQUIRED, CategoryValidator.validateName("  "))
        assertEquals(FieldError.TOO_LONG, CategoryValidator.validateName("x".repeat(31)))
        assertNull(CategoryValidator.validateName("Paliwo"))
    }

    @Test
    fun `budget limit validation`() {
        assertEquals(null to FieldError.REQUIRED, BudgetValidator.validateLimit(""))
        assertEquals(null to FieldError.INVALID_AMOUNT, BudgetValidator.validateLimit("abc"))
        assertEquals(null to FieldError.AMOUNT_NOT_POSITIVE, BudgetValidator.validateLimit("0"))
        assertEquals(150000L to null, BudgetValidator.validateLimit("1500"))
    }

    @Test
    fun `pin validation`() {
        assertEquals(FieldError.PIN_FORMAT, PinValidator.validate("12", "12"))
        assertEquals(FieldError.PIN_FORMAT, PinValidator.validate("12ab", "12ab"))
        assertEquals(FieldError.PIN_FORMAT, PinValidator.validate("1234567", "1234567"))
        assertEquals(FieldError.PIN_MISMATCH, PinValidator.validate("1234", "1235"))
        assertNull(PinValidator.validate("123456", "123456"))
    }
}
