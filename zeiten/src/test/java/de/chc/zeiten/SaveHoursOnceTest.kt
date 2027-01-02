package de.chc.zeiten

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.components.DraftScope
import de.chc.rechnung.ui.components.Unfinished
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.Zeiten
import de.chc.rechnung.zeiten.ui.ProjectEditorScreen
import de.chc.rechnung.zeiten.ui.TimeEntryEditorScreen
import de.chc.verbund.KontorZeitenContract as C
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.json.JSONObject
import java.time.LocalDate
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * The hours are in Kontor once, whatever happens while the form is open: the order takes a part of the entry, the phone is turned or
 * the page is left while the save is on its way. Always checked with the total of all minutes. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class SaveHoursOnceTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val day = LocalDate.of(2026, 12, 2)
    private var project = 0L
    private lateinit var kontor: FakeKontor
    @Volatile private var holding = false
    @Volatile private var refuse = false
    private val reached = CountDownLatch(1)
    private val answer = CountDownLatch(1)

    private fun others(method: String, arg: String?): Bundle? = when (method) {
        C.ORDERS -> C.Doc(3, "LS-1", 5, "2026-12-01", "BESTAETIGT", invoiceId = 77, lines = listOf(C.Line(0, "TEST Arbeitszeit", "8", "Std.", "45.00", "STANDARD", 9)))
            .let { if (arg == null) C.bundle(C.docsJson(listOf(it))) else C.bundle(C.docJson(it).toString()) }
        C.INVOICES -> C.bundle(C.invoicesJson(listOf(C.Invoice(77, "", "DRAFT", "2026-12-01", 5))))
        C.CUSTOMERS -> C.bundle(C.customersJson(listOf(C.Customer(5, "K-1", "TEST Familie Kern", "TEST-Dorf", "TEST-Weg", "1", "12345"))))
        C.PRODUCTS_HOURLY, C.OFFERS -> C.bundle("[]")
        else -> null
    }
    @Before fun setUp() {
        Unfinished.clearAll(app)
        kontor = FakeKontor(app, ::others).install()
        project = runBlocking { kontor.db.projectDao().upsert(Project(name = "TEST Dach", customerId = 5, orderId = 3)) }
        val real = app.database.call
        app.database.call = { m, a, e ->
            val op = if (m == C.DAO) JSONObject(a!!).getString("op") else ""
            if (holding && (op == C.ENTRIES_UPSERT_ALL || op == C.PROJECT_UPSERT)) { holding = false; reached.countDown(); answer.await(60, TimeUnit.SECONDS) }
            if (refuse && op == C.ENTRIES_UPSERT_ALL) null else real(m, a, e)
        }
    }
    @After fun reset() { answer.countDown(); kontor.uninstall(); Unfinished.clearAll(app) }

    /** The next save waits in Kontor until [release]. */
    private fun hold() { holding = true }
    private fun awaitSave() = compose.waitUntil(30_000) { compose.waitForIdle(); reached.count == 0L } // the save asks Kontor for the project first
    private fun release() = answer.countDown()
    private fun record(minutes: Int) = runBlocking { kontor.db.timeEntryDao().upsert(TimeEntry(projectId = project, date = day, minutes = minutes, productId = 9, hourlyRateNet = 45.0)) }
    private fun entries() = runBlocking { kontor.db.timeEntryDao().forProject(project) }
    private fun projects() = runBlocking { kontor.db.projectDao().getAll() }
    private fun total() = entries().sumOf { it.minutes }
    private fun match() = runBlocking { Zeiten.applyOrderCover(app, project) }

    // ---- the form as both apps show it: unfinished input is kept, „Zurück“ closes the page
    private var shown by mutableStateOf(true)
    private var visit by mutableIntStateOf(0)
    private var closed = 0
    private var contentSet = false
    private fun open(form: @Composable (() -> Unit) -> Unit, type: String, id: Long) {
        if (contentSet) { visit++; shown = true; compose.waitForIdle(); return }
        contentSet = true
        val leave = { closed++; shown = false }
        compose.setContent { RechnungTheme { if (shown) key(visit) {
            BackHandler { leave() }
            DraftScope(persistAs = type, recordId = id, onBack = leave, storeKey = "visit$visit") { form(leave) }
        } } }
    }
    private fun openEntry(id: Long = 0) = open({ leave -> TimeEntryEditorScreen(id, project, leave, {}) }, "timeentry", id)
    /** Like turning the phone: the page is built anew, what was typed and what is under way stays. */
    private fun turn() { shown = false; compose.waitForIdle(); shown = true; compose.waitForIdle() }

    private fun there(t: String) = compose.onAllNodes(hasText(t)).fetchSemanticsNodes().isNotEmpty()
    private fun waitForText(t: String) = compose.waitUntil(30_000) { there(t) }
    private fun field(label: String) = compose.onNode(hasText(label) and hasSetTextAction()).performScrollTo()
    private fun save() = compose.onNodeWithText("Speichern").performScrollTo().performClick()
    private fun settle() = repeat(15) { Thread.sleep(100); compose.waitForIdle() }
    private fun typeTwoHours() {
        waitForText("Nur Dauer")
        compose.onNodeWithText("Nur Dauer").performScrollTo().performClick()
        field("Dauer").performTextInput("2")
        field("Stundensatz netto *").performTextReplacement("45")
    }

    /** The form shows 10 h; meanwhile the order takes 8 of them. Only the note is changed: the new length stays. */
    @Test fun aNoteSavedAfterTheSplitKeepsTheTotal() {
        val id = record(600)
        openEntry(id)
        waitForText("Was wurde gemacht? (optional)")
        match()
        field("Was wurde gemacht? (optional)").performTextInput("TEST Notiz")
        save()
        compose.waitUntil(30_000) { compose.waitForIdle(); closed > 0 }
        assertEquals("all hours, once", 600, total())
        assertEquals("TEST Notiz", entries().first { it.id == id }.description)
        assertEquals(480, entries().first { it.id == id }.minutes)
    }

    /** The same, but the time itself was changed: nothing is saved, the form says why and shows what is stored now. */
    @Test fun aNewLengthTypedAfterTheSplitIsAskedAgain() {
        val id = record(600)
        openEntry(id)
        waitForText("Dauer")
        match()
        field("Dauer").performTextReplacement("11")
        save()
        compose.waitUntil(30_000) { compose.onAllNodes(hasText("Die Zeit dieses Eintrags hat sich inzwischen geändert", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        assertEquals("all hours, once", 600, total())
        assertEquals(0, closed)
        field("Dauer").assert(hasText("8:00"))
        // Seen and saved again: now it is what the user wants.
        field("Dauer").performTextReplacement("9")
        save()
        compose.waitUntil(30_000) { compose.waitForIdle(); closed > 0 }
        assertEquals("9 h and the 2 h beside them", 660, total())
    }

    @Test fun turnedWhileSavingSavesOnce() {
        openEntry(); typeTwoHours()
        hold(); save(); awaitSave()
        turn()
        compose.onNodeWithText("Speichern").performScrollTo().assertIsNotEnabled().performClick()
        release()
        compose.waitUntil(30_000) { compose.waitForIdle(); closed > 0 }
        settle()
        assertEquals(120, total())
        assertEquals("the page closes once", 1, closed)
        assertEquals(null, Unfinished.read(app, "timeentry"))
    }

    private fun leftWhileSaving(leave: () -> Unit) {
        openEntry(); typeTwoHours()
        hold(); save(); awaitSave()
        leave()
        compose.waitUntil(30_000) { compose.waitForIdle(); closed > 0 }
        // Opened again while the save is still on its way: an empty form, not the same input once more.
        openEntry()
        waitForText("Nur Dauer")
        assertFalse(there("Weiter bearbeiten"))
        release(); settle()
        assertEquals(120, total())
        assertEquals("the new page stays open", 1, closed)
        assertEquals(null, Unfinished.read(app, "timeentry"))
    }
    @Test fun leftWithTheArrowWhileSavingSavesOnce() = leftWhileSaving { compose.onNodeWithContentDescription("Zurück").performClick() }
    @Test fun leftWithTheBackKeyWhileSavingSavesOnce() = leftWhileSaving { compose.waitForIdle(); compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() } }

    @Test fun projectTurnedWhileSavingIsSavedOnce() {
        open({ leave -> ProjectEditorScreen(0, { leave() }, {}) }, "project", 0)
        waitForText("Name des Projekts *")
        field("Name des Projekts *").performTextInput("TEST Neu")
        hold(); save(); awaitSave()
        turn()
        compose.onNodeWithText("Speichern").performScrollTo().assertIsNotEnabled()
        release()
        compose.waitUntil(30_000) { compose.waitForIdle(); closed > 0 }
        settle()
        assertEquals(1, projects().count { it.name == "TEST Neu" })
        assertEquals(1, closed)
    }

    /** Left while saving, and then Kontor does not save it: what was typed is offered again. */
    @Test fun leftAndNotSavedKeepsTheInput() {
        openEntry(); typeTwoHours()
        hold(); refuse = true; save(); awaitSave()
        compose.onNodeWithContentDescription("Zurück").performClick()
        compose.waitUntil(30_000) { compose.waitForIdle(); closed > 0 }
        release(); settle()
        assertEquals(0, total())
        refuse = false
        openEntry()
        waitForText("Weiter bearbeiten")
        compose.onNodeWithText("Weiter bearbeiten").performClick()
        waitForText("Dauer")
        field("Dauer").assert(hasText("2"))
        save()
        compose.waitUntil(30_000) { compose.waitForIdle(); closed > 1 }
        assertEquals(120, total())
    }

    private fun toast() = org.robolectric.shadows.ShadowToast.getTextOfLatestToast()

    /**
     * 2 h are refused after the page was left; meanwhile a new form was opened and 3 h are stored there. The user is told at once,
     * and the 2 h are offered again.
     */
    @Test fun aRefusedSaveIsNotLostInANewerForm() {
        openEntry(); typeTwoHours()
        hold(); refuse = true; save(); awaitSave()
        compose.onNodeWithContentDescription("Zurück").performClick()
        compose.waitUntil(30_000) { compose.waitForIdle(); closed == 1 }
        openEntry(); waitForText("Nur Dauer")
        compose.onNodeWithText("Nur Dauer").performScrollTo().performClick()
        release(); settle()
        assertEquals("Nicht gespeichert: Zeiteintrag. Ihre Eingaben sind noch da, wenn Sie das Formular wieder öffnen.", toast())
        refuse = false
        field("Dauer").performTextInput("3"); field("Stundensatz netto *").performTextReplacement("45")
        save(); compose.waitUntil(30_000) { compose.waitForIdle(); closed == 2 }
        assertEquals(180, total())
        openEntry(); waitForText("Weiter bearbeiten")
        compose.onNodeWithText("Weiter bearbeiten").performClick()
        waitForText("Dauer"); field("Dauer").assert(hasText("2"))
        save(); compose.waitUntil(30_000) { compose.waitForIdle(); closed == 3 }
        assertEquals("both entries", 300, total())
        openEntry(); waitForText("Nur Dauer")
        assertFalse("nothing is left to offer", there("Weiter bearbeiten"))
    }

    /** The page goes in another way than „Zurück“ (another tab): stored once, and not offered again. */
    @Test fun goneWithoutBackWhileSavingIsNotOfferedAgain() {
        openEntry(); typeTwoHours()
        hold(); save(); awaitSave()
        compose.runOnUiThread { shown = false }; compose.waitForIdle()
        release(); settle()
        openEntry(); waitForText("Nur Dauer")
        assertFalse(there("Weiter bearbeiten"))
        assertEquals(120, total())
    }

    /** The back key right after the tap, before the page is drawn again. */
    @Test fun backKeyInTheSameMomentAsTheTap() {
        openEntry(); typeTwoHours(); hold()
        val tap = compose.onNodeWithText("Speichern").performScrollTo().fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsActions.OnClick].action!!
        compose.runOnUiThread { tap(); compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitUntil(30_000) { compose.waitForIdle(); closed == 1 }
        awaitSave()
        openEntry(); waitForText("Nur Dauer")
        assertFalse("not offered again while it is being stored", there("Weiter bearbeiten"))
        release(); settle()
        assertEquals(120, total())
        assertEquals(null, Unfinished.read(app, "timeentry"))
    }
}
