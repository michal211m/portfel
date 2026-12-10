package pl.portfel.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pl.portfel.R
import pl.portfel.domain.model.Category
import pl.portfel.domain.model.TransactionType
import pl.portfel.domain.validation.FieldError
import pl.portfel.domain.validation.TransactionValidationResult
import pl.portfel.ui.edit.TransactionEditActions
import pl.portfel.ui.edit.TransactionEditScreen
import pl.portfel.ui.edit.TransactionEditUiState
import pl.portfel.ui.lock.LockScreen
import pl.portfel.ui.lock.LockUiState
import pl.portfel.ui.theme.PortfelTheme

/** Testy interfejsu (Compose) dla bezstanowych ekranów. */
@RunWith(AndroidJUnit4::class)
class TransactionEditScreenTest {
    @get:Rule val compose = createComposeRule()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val food = Category(1, "Jedzenie", TransactionType.EXPENSE, 0xFFE57373.toInt())

    @Test
    fun showsValidationErrors() {
        val state = TransactionEditUiState(
            categories = listOf(food),
            validation = TransactionValidationResult(amountError = FieldError.REQUIRED, categoryError = FieldError.REQUIRED),
        )
        compose.setContent {
            PortfelTheme(darkTheme = false, dynamicColor = false) {
                TransactionEditScreen(state, SnackbarHostState(), TransactionEditActions())
            }
        }
        compose.onNodeWithText(context.getString(R.string.title_new_transaction)).assertIsDisplayed()
        compose.onAllNodesWithTextCount(context.getString(R.string.field_required), 2)
    }

    @Test
    fun forwardsUserInputToCallbacks() {
        var saved = false
        val state = mutableStateOf(TransactionEditUiState(categories = listOf(food)))
        compose.setContent {
            PortfelTheme(darkTheme = false, dynamicColor = false) {
                TransactionEditScreen(
                    state.value,
                    SnackbarHostState(),
                    TransactionEditActions(
                        onAmountChange = { state.value = state.value.copy(amountText = it) },
                        onCategoryChange = { state.value = state.value.copy(categoryId = it) },
                        onSave = { saved = true },
                    ),
                )
            }
        }
        compose.onNodeWithTag("amount").performTextInput("42,50")
        compose.onNodeWithTag("category").performClick()
        compose.onNodeWithText("Jedzenie").performClick()
        compose.onNodeWithTag("save").performClick()
        compose.runOnIdle {
            assertEquals("42,50", state.value.amountText)
            assertEquals(1L, state.value.categoryId)
            assertEquals(true, saved)
        }
    }

    @Test
    fun showsCurrencyConversionPreview() {
        val state = TransactionEditUiState(
            amountText = "100",
            currency = "EUR",
            rates = listOf(pl.portfel.domain.model.ExchangeRate("EUR", "euro", 4.25, java.time.LocalDate.now())),
        )
        compose.setContent {
            PortfelTheme(darkTheme = false, dynamicColor = false) {
                TransactionEditScreen(state, SnackbarHostState(), TransactionEditActions())
            }
        }
        compose.onNodeWithText("425,00", substring = true).assertIsDisplayed()
    }

    @Test
    fun lockScreenShowsWrongPinAndSubmits() {
        var submitted = ""
        compose.setContent {
            PortfelTheme(darkTheme = false, dynamicColor = false) {
                LockScreen(LockUiState(error = true, failedAttempts = 2)) { submitted = it }
            }
        }
        compose.onNodeWithText(context.getString(R.string.lock_wrong_pin, 2)).assertIsDisplayed()
        compose.onNodeWithTag("pin").performTextInput("1234")
        compose.onNodeWithText(context.getString(R.string.unlock)).performClick()
        assertEquals("1234", submitted)
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTextCount(text: String, count: Int) {
        assertEquals(count, onAllNodes(androidx.compose.ui.test.hasText(text)).fetchSemanticsNodes().size)
    }
}
