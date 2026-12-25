package de.chc.zeiten

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import de.chc.verbund.PendingRequests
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

/**
 * Kontor has stored the hours, but its answer never came: the app was ended, or Kontor was too slow. Whenever the user comes back
 * and saves the kept input again, the hours are there once. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class HoursAfterALostAnswerTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val day = LocalDate.of(2026, 12, 2)
    private var project = 0L
    private lateinit var kontor: FakeKontor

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
        // Kontor as it is: a key it knows gets the first answer again.
        app.database.call = { m, a, e ->
            val key = e?.getString(PendingRequests.EXTRA)
            if (key == null) real(m, a, e) else {
                val answer = synchronized(answers) { answers.getOrPut(key) { real(m, a, e)!!.also { calls += JSONObject(a!!).getString("op") } } }
                if (--lose == 0) null else answer
            }
        }
    }
    private val answers = HashMap<String, Bundle>()
    private val calls = mutableListOf<String>()
    /** 1: the answer to the next creating call gets lost. */
    @Volatile private var lose = 0
    @After fun reset() { kontor.uninstall(); Unfinished.clearAll(app) }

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
    private fun type(hours: String) {
        waitForText("Nur Dauer")
        compose.onNodeWithText("Nur Dauer").performScrollTo().performClick()
        field("Dauer").performTextInput(hours)
        field("Stundensatz netto *").performTextReplacement("45")
    }

    private fun hoursLater(hours: Int) {
        val prefs = app.getSharedPreferences("verbund_requests", android.content.Context.MODE_PRIVATE)
        prefs.edit().apply { prefs.all.forEach { (id, v) -> (v as? String)?.split('|')?.let { putString(id, "${it[0]}|${it[1].toLong() - hours * 3_600_000L}") } } }.commit()
    }

    /** [typed] hours; the answer is lost; the app is ended and the kept input saved again [later] hours after. */
    private fun again(typed: String, later: Int, minutes: Int) {
        openEntry(); type(typed)
        lose = 1; save(); settle()
        if (closed == 0) {
            compose.mainClock.advanceTimeBy(3_000); compose.waitForIdle() // written to disk
            shown = false; compose.waitForIdle()
            hoursLater(later); lose = 0
            openEntry(); waitForText("Weiter bearbeiten")
            compose.onNodeWithText("Weiter bearbeiten").performClick(); waitForText("Dauer")
            save(); compose.waitUntil(30_000) { compose.waitForIdle(); closed > 0 }
        }
        settle()
        println("HOURS typed $typed, answer lost, $later h later: ${total()} minutes, creating calls stored $calls")
        assertEquals(minutes, total())
    }
    @Test fun soonAgain() = again("2", 0, 120)
    @Test fun hoursLaterAgain() = again("2", 3, 120)
    @Test fun theOrdersPartHoursLater() = again("10", 3, 600)

    /** Another form is another record, also with the same content. */
    @Test fun typedAgainOnPurpose() {
        openEntry(); type("2"); save(); compose.waitUntil(30_000) { compose.waitForIdle(); closed > 0 }
        openEntry(); type("2"); save(); compose.waitUntil(30_000) { compose.waitForIdle(); closed > 1 }
        settle(); assertEquals(240, total())
    }

    /** Changed after the lost answer: what is typed last is not swallowed. */
    @Test fun changedAfterTheLostAnswer() {
        openEntry(); type("2"); lose = 1; save(); settle(); assertEquals(0, closed)
        field("Dauer").performTextReplacement("3"); save(); compose.waitUntil(30_000) { compose.waitForIdle(); closed > 0 }
        settle(); assertTrue("the 3 h are there", entries().any { it.minutes == 180 })
    }
}
