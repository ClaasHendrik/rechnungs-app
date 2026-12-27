package de.chc.belege

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.components.Unfinished
import de.chc.verbund.KontorConnection
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * Kontor was restored from a backup: a receipt number can now belong to another receipt, but the unfinished input lies in this
 * app and did not go back. It must not end up on the other receipt, and it must not be thrown away. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class KeptInputAfterKontorRestoreTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<MainActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private lateinit var kontor: FakeKontor
    private val first = Expense(id = 7, date = LocalDate.of(2026, 12, 20), supplier = "TEST Baumarkt", gross = 10.0, createdAt = 1000)

    @Before fun setUp() {
        Unfinished.clearAll(app)
        kontor = FakeKontor(app).install(); KontorStatus.probe = { KontorConnection.State.CONNECTED }
        store(first)
        KontorConnection.retry(); compose.activityRule.scenario.recreate()
        open("TEST Baumarkt")
        compose.onNode(hasSetTextAction() and hasText("Lieferant / Geschäft")).performScrollTo().performTextReplacement("TEST Baumarkt Nord")
        compose.onNode(hasContentDescription("Zurück")).performClick(); compose.waitForIdle()
        assertEquals(1, Unfinished.list(app, "expense", 7).size)
    }
    @After fun reset() { KontorStatus.probe = KontorStatus::check; KontorConnection.retry(); Unfinished.clearAll(app) }

    private fun store(e: Expense) = runBlocking { kontor.db.expenseDao().upsert(e) }
    private fun there(t: String) = compose.onAllNodesWithText(t, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun open(supplier: String) {
        compose.waitUntil(30_000) { there(supplier) }
        compose.onAllNodesWithText(supplier, substring = true)[0].performClick()
        compose.waitUntil(30_000) { there("Weiter bearbeiten") || there("Lieferant / Geschäft") }
    }

    @Test fun anotherReceiptWithTheSameNumberDoesNotGetIt() {
        store(Expense(id = 7, date = LocalDate.of(2026, 12, 1), supplier = "TEST Tankstelle", gross = 55.0, createdAt = 500))
        compose.activityRule.scenario.recreate()
        open("TEST Tankstelle")
        assertTrue("offered for another receipt", !there("Weiter bearbeiten"))
        assertEquals("kept", 1, Unfinished.list(app, "expense", 7).size)
    }

    @Test fun theSameReceiptGetsItAlsoWhenItWasChanged() {
        store(first.copy(gross = 12.0, note = "TEST"))
        compose.activityRule.scenario.recreate()
        open("TEST Baumarkt")
        assertTrue(there("Weiter bearbeiten"))
    }
}
