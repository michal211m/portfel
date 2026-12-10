package pl.portfel.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pl.portfel.MainActivity
import pl.portfel.R

/** Test end-to-end: uruchomienie aplikacji i przejścia między głównymi ekranami. */
@RunWith(AndroidJUnit4::class)
class NavigationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private fun str(id: Int) = compose.activity.getString(id)

    @Test
    fun navigatesBetweenTopLevelScreens() {
        compose.waitUntil(20_000) { compose.onAllNodes(hasText(str(R.string.nav_transactions))).fetchSemanticsNodes().isNotEmpty() }

        compose.onAllNodesWithText(str(R.string.nav_transactions)).onFirst().performClick()
        compose.onNodeWithText(str(R.string.search_hint)).assertIsDisplayed()

        compose.onAllNodesWithText(str(R.string.nav_budgets)).onFirst().performClick()
        compose.onNodeWithText(str(R.string.title_budgets)).assertIsDisplayed()

        compose.onAllNodesWithText(str(R.string.nav_reports)).onFirst().performClick()
        compose.onNodeWithText(str(R.string.report_stats)).assertIsDisplayed()

        compose.onAllNodesWithText(str(R.string.nav_settings)).onFirst().performClick()
        compose.onNodeWithText(str(R.string.title_categories)).performClick()
        compose.onNodeWithText("Jedzenie").assertIsDisplayed()
        compose.onNodeWithContentDescription(str(R.string.cd_back)).performClick()
        compose.onNodeWithText(str(R.string.settings_security)).assertIsDisplayed()
    }

    @Test
    fun addTransactionScreenOpensFromDashboard() {
        compose.waitUntil(20_000) {
            compose.onAllNodes(hasText(str(R.string.action_add_transaction)), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(str(R.string.action_add_transaction), useUnmergedTree = true).performClick()
        compose.onNodeWithText(str(R.string.title_new_transaction)).assertIsDisplayed()
        compose.onNodeWithText(str(R.string.save)).performClick()
        // Pusta kwota i brak kategorii -> komunikaty walidacji, ekran pozostaje otwarty.
        compose.onAllNodesWithText(str(R.string.field_required)).onFirst().assertIsDisplayed()
    }
}
