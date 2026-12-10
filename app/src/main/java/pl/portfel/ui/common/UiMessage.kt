package pl.portfel.ui.common

import androidx.annotation.StringRes
import pl.portfel.R
import pl.portfel.domain.model.AppError
import pl.portfel.domain.validation.FieldError

/** Komunikat jednorazowy (snackbar) – identyfikator zasobu i argumenty formatowania. */
data class UiMessage(
    @StringRes val text: Int,
    val args: List<Any> = emptyList(),
    @StringRes val actionLabel: Int? = null,
    val action: (() -> Unit)? = null,
)

@StringRes
fun AppError.messageRes(): Int = when (this) {
    AppError.Network -> R.string.error_network
    is AppError.Server -> R.string.error_server
    AppError.Database -> R.string.error_database
    AppError.Duplicate -> R.string.error_duplicate
    AppError.CategoryInUse -> R.string.error_category_in_use
    AppError.NotFound -> R.string.error_not_found
    AppError.InvalidFile -> R.string.error_invalid_file
    AppError.FileIo -> R.string.error_file_io
    is AppError.Unknown -> R.string.error_unknown
}

fun AppError.toUiMessage(): UiMessage = when (this) {
    is AppError.Server -> UiMessage(R.string.error_server, listOf(code))
    else -> UiMessage(messageRes())
}

@StringRes
fun FieldError.messageRes(): Int = when (this) {
    FieldError.REQUIRED -> R.string.field_required
    FieldError.INVALID_AMOUNT -> R.string.field_invalid_amount
    FieldError.AMOUNT_NOT_POSITIVE -> R.string.field_amount_positive
    FieldError.AMOUNT_TOO_LARGE -> R.string.field_amount_too_large
    FieldError.TOO_LONG -> R.string.field_too_long
    FieldError.DATE_IN_FUTURE -> R.string.field_date_future
    FieldError.PIN_FORMAT -> R.string.field_pin_format
    FieldError.PIN_MISMATCH -> R.string.field_pin_mismatch
    FieldError.MISSING_RATE -> R.string.field_missing_rate
}
