package de.chc.belege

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
import de.chc.verbund.KontorMark
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * Found 03.01.2027 (C7): the form of a receipt stayed open while Kontor restored a backup in which the same number belongs to
 * another receipt, and saving wrote the typed input into that one. With the restore mark nothing is written: the pages are
 * dropped, the app says so, and the input stays kept where it cannot reach the other receipt. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class OpenFormAfterKontorRestoreTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<MainActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private lateinit var kontor: FakeKontor
    private val first = Expense(id = 7, date = LocalDate.of(2026, 12, 20), supplier = "TEST Baumarkt", gross = 10.0, createdAt = 1000)
    private val other = Expense(id = 7, date = LocalDate.of(2026, 12, 1), supplier = "TEST Tankstelle", gross = 55.0, createdAt = 500)

    @Before fun setUp() {
        KontorMark.reset()
        Unfinished.clearAll(app)
        kontor = FakeKontor(app).install(); kontor.mark = "A"; KontorStatus.probe = { KontorConnection.State.CONNECTED }
        store(first)
        KontorConnection.retry(); compose.activityRule.scenario.recreate()
        compose.waitUntil(30_000) { there("TEST Baumarkt") }
        compose.onAllNodesWithText("TEST Baumarkt", substring = true)[0].performClick()
        compose.waitUntil(30_000) { there("Lieferant / Geschäft") }
        idle()
    }
    @After fun reset() { KontorStatus.probe = KontorStatus::check; KontorConnection.retry(); Unfinished.clearAll(app); KontorMark.reset() }

    private fun store(e: Expense) = runBlocking { kontor.db.expenseDao().upsert(e) }
    private fun now() = runBlocking { kontor.db.expenseDao().getById(7)!! }
    private fun idle() { repeat(8) { Thread.sleep(50); compose.waitForIdle() } }
    private fun there(t: String) = compose.onAllNodesWithText(t, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun type(label: String, t: String) { compose.onNode(hasSetTextAction() and hasText(label)).performScrollTo().performTextReplacement(t); compose.waitForIdle() }
    private fun save() { compose.onAllNodesWithText("Beleg speichern")[0].performScrollTo().performClick(); idle() }

    private fun restore() { kontor.mark = "B"; store(other) }
    private fun saveRefused() {
        save()
        compose.waitUntil(30_000) { there("Sicherung wiederhergestellt") }
        idle()
        assertEquals(other.supplier to other.note, now().supplier to now().note)
        assertEquals(55.0, now().gross, 0.001)
        compose.onAllNodesWithText("OK")[0].performClick(); idle()
        compose.waitUntil(30_000) { there("TEST Tankstelle") }
        assertEquals("the input is kept", 1, Unfinished.list(app, "expense", 7).size)
        // … and not offered for the other receipt.
        compose.onAllNodesWithText("TEST Tankstelle", substring = true)[0].performClick()
        compose.waitUntil(30_000) { there("Lieferant / Geschäft") }
        idle()
        assertEquals(false, there("Weiter bearbeiten"))
    }

    @Test fun aNoteTypedForOneReceiptDoesNotLandOnTheOther() {
        type("Notiz (optional)", "TEST Schrauben für Kunde Nord")
        restore()
        saveRefused()
    }

    @Test fun anAmountTypedForOneReceiptDoesNotLandOnTheOther() {
        type("Betrag brutto (€)", "11,90")
        restore()
        saveRefused()
    }
}
