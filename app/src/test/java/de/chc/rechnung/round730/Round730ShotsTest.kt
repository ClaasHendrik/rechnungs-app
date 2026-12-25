package de.chc.rechnung.round730

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.RecurringInterval
import de.chc.rechnung.domain.RecurringInvoices
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.guide.MARKETING_PHONE
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Visual checks for build 730 at phone size: set-up dialog, list with drafts to check, edit screen. TEST data only. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = MARKETING_PHONE)
class Round730ShotsTest {
    @get:Rule val compose = createMainThreadComposeRule()
    private val dir = "build/guide-shots/730"

    @Test fun recurringScreens() {
        val app: RechnungApp = ApplicationProvider.getApplicationContext()
        val (source, planId) = runBlocking {
            GuideSeed.base(app)
            val cust = GuideSeed.addCustomer(app, Customer(customerNumber = "10730", name = "TEST Hausverwaltung Muster", street = "Testweg", houseNumber = "1", postalCode = "67471", city = "Elmstein"))
            val src = GuideSeed.draft(app, cust)
            val start = LocalDate.now().withDayOfMonth(1).minusMonths(2)
            src to RecurringInvoices.createFromInvoice(app, src, "TEST Brennholz-Abo Winter", RecurringInterval.MONTHLY, start, 0b111000000111, null)
        }
        var screen by androidx.compose.runtime.mutableStateOf("setup")
        compose.setContent {
            de.chc.rechnung.ui.theme.RechnungTheme {
                when (screen) {
                    "setup" -> de.chc.rechnung.ui.screens.RecurringSetupPage(source, onDismiss = {}, onCreated = {})
                    "list" -> de.chc.rechnung.ui.screens.RecurringListScreen(onBack = {}, onOpenPlan = {}, onOpenDraft = {})
                    else -> de.chc.rechnung.ui.screens.RecurringEditScreen(planId, onBack = {})
                }
            }
        }
        compose.waitUntil(de.chc.rechnung.UI_WAIT_MS) { compose.onAllNodesWithText("Wie oft?").fetchSemanticsNodes().isNotEmpty() }
        captureScreenRoboImage("$dir/recurring_1_setup.png")
        screen = "list"
        // Opening the list catches up October and November (both in season) as drafts to check.
        compose.waitUntil(de.chc.rechnung.UI_WAIT_MS) { compose.onAllNodesWithText("Zu prüfen (2)").fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        captureScreenRoboImage("$dir/recurring_2_list.png")
        screen = "edit"
        compose.waitUntil(de.chc.rechnung.UI_WAIT_MS) { compose.onAllNodesWithText("Positionen", substring = true).fetchSemanticsNodes().isNotEmpty() }
        captureScreenRoboImage("$dir/recurring_3_edit.png")
        compose.onNodeWithText("Speichern").performClick()
        compose.waitForIdle()
    }
}
