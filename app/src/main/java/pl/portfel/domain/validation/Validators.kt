package pl.portfel.domain.validation

import pl.portfel.domain.util.Money
import java.time.LocalDate

/** Błędy walidacji pól formularzy – mapowane w UI na teksty z zasobów. */
enum class FieldError {
    REQUIRED,
    INVALID_AMOUNT,
    AMOUNT_NOT_POSITIVE,
    AMOUNT_TOO_LARGE,
    TOO_LONG,
    DATE_IN_FUTURE,
    PIN_FORMAT,
    PIN_MISMATCH,
    MISSING_RATE,
}

data class TransactionInput(
    val amountText: String,
    val categoryId: Long?,
    val date: LocalDate,
    val note: String,
    val currency: String,
    val rate: Double?,
)

data class TransactionValidationResult(
    val amountError: FieldError? = null,
    val categoryError: FieldError? = null,
    val dateError: FieldError? = null,
    val noteError: FieldError? = null,
    val currencyError: FieldError? = null,
    val amountMinor: Long? = null,
) {
    val isValid: Boolean
        get() = listOf(amountError, categoryError, dateError, noteError, currencyError).all { it == null }
}

/** Walidacja formularza transakcji – czysta logika, w pełni testowalna jednostkowo. */
class TransactionValidator(private val today: () -> LocalDate = { LocalDate.now() }) {

    fun validate(input: TransactionInput): TransactionValidationResult {
        val amount = Money.parseToMinor(input.amountText)
        val amountError = when {
            input.amountText.isBlank() -> FieldError.REQUIRED
            amount == null -> FieldError.INVALID_AMOUNT
            amount <= 0 -> FieldError.AMOUNT_NOT_POSITIVE
            amount > Money.MAX_MINOR -> FieldError.AMOUNT_TOO_LARGE
            else -> null
        }
        return TransactionValidationResult(
            amountError = amountError,
            categoryError = if (input.categoryId == null) FieldError.REQUIRED else null,
            dateError = if (input.date.isAfter(today().plusYears(1))) FieldError.DATE_IN_FUTURE else null,
            noteError = if (input.note.length > MAX_NOTE_LENGTH) FieldError.TOO_LONG else null,
            currencyError = if (input.currency != "PLN" && (input.rate == null || input.rate <= 0.0)) FieldError.MISSING_RATE else null,
            amountMinor = amount,
        )
    }

    companion object {
        const val MAX_NOTE_LENGTH = 200
    }
}

object CategoryValidator {
    const val MAX_NAME_LENGTH = 30

    fun validateName(name: String): FieldError? = when {
        name.isBlank() -> FieldError.REQUIRED
        name.trim().length > MAX_NAME_LENGTH -> FieldError.TOO_LONG
        else -> null
    }
}

object BudgetValidator {
    fun validateLimit(text: String): Pair<Long?, FieldError?> {
        if (text.isBlank()) return null to FieldError.REQUIRED
        val minor = Money.parseToMinor(text) ?: return null to FieldError.INVALID_AMOUNT
        return when {
            minor <= 0 -> null to FieldError.AMOUNT_NOT_POSITIVE
            minor > Money.MAX_MINOR -> null to FieldError.AMOUNT_TOO_LARGE
            else -> minor to null
        }
    }
}

object PinValidator {
    private val PIN_REGEX = Regex("""^\d{4,6}$""")

    fun validate(pin: String, confirmation: String): FieldError? = when {
        !PIN_REGEX.matches(pin) -> FieldError.PIN_FORMAT
        pin != confirmation -> FieldError.PIN_MISMATCH
        else -> null
    }
}
