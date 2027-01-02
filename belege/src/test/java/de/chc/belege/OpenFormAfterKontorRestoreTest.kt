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
 * Finding of 03.01.2027 (C7): the form of a receipt stays open in the Belege app while Kontor restores a backup in which the
 * same number belongs to another receipt. The kept file on disk is guarded by the record's creation time, the open form is not:
 * saving writes what was typed into the other receipt. These tests say what happens today; when it is mended, turn them round.
 * TEST data only.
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
        Unfinished.clearAll(app)
        kontor = FakeKontor(app).install(); KontorStatus.probe = { KontorConnection.State.CONNECTED }
        store(first)
        KontorConnection.retry(); compose.activityRule.scenario.recreate()
        compose.waitUntil(30_000) { there("TEST Baumarkt") }
        compose.onAllNodesWithText("TEST Baumarkt", substring = true)[0].performClick()
        compose.waitUntil(30_000) { there("Lieferant / Geschäft") }
        idle()
    }
    @After fun reset() { KontorStatus.probe = KontorStatus::check; KontorConnection.retry(); Unfinished.clearAll(app) }

    private fun store(e: Expense) = runBlocking { kontor.db.expenseDao().upsert(e) }
    private fun now() = runBlocking { kontor.db.expenseDao().getById(7)!! }
    private fun idle() { repeat(8) { Thread.sleep(50); compose.waitForIdle() } }
    private fun there(t: String) = compose.onAllNodesWithText(t, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun type(label: String, t: String) { compose.onNode(hasSetTextAction() and hasText(label)).performScrollTo().performTextReplacement(t); compose.waitForIdle() }
    private fun save() { compose.onAllNodesWithText("Beleg speichern")[0].performScrollTo().performClick(); idle() }

    /** Nothing asks: the other receipt gets the note of the first one. */
    @Test fun aNoteTypedForOneReceiptLandsOnTheOther() {
        type("Notiz (optional)", "TEST Schrauben für Kunde Nord")
        store(other)
        save()
        assertEquals(false, there("Inzwischen geändert"))
        assertEquals("TEST Tankstelle", now().supplier)
        assertEquals("TEST Schrauben für Kunde Nord", now().note)
    }

    /** With the amount changed the app asks, but shows only amounts, not whose receipt it is. */
    @Test fun anAmountIsAskedWithoutSayingForWhichReceipt() {
        type("Betrag brutto (€)", "11,90")
        store(other)
        save()
        assertEquals(true, there("Inzwischen geändert"))
        assertEquals("the question does not name the other supplier", false, there("TEST Tankstelle"))
        assertEquals(55.0, now().gross, 0.001)
    }
}
