package de.chc.zeiten

import androidx.compose.ui.semantics.SemanticsActions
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
class HoursFormTurnedTest {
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
        C.PRODUCTS_HOURLY -> C.bundle(C.productsJson(listOf(C.Product(9, "TEST Arbeitszeit", "Std.", "45.00", "STANDARD")))); C.OFFERS -> C.bundle("[]")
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


    private fun crew(vararg names: String) = names.forEach { field("Name hinzufügen").performTextReplacement(it); compose.onNodeWithText("Hinzufügen").performScrollTo().performClick(); compose.waitForIdle() }
    private fun saveButton() = compose.onNode(hasText("Speichern") or hasText("Einträge speichern", substring = true)).performScrollTo()

    /** 3 people, 5 h each, the order covers 8 h: 15 h in all, saved with two taps in the same moment, then turned. */
    @Test fun aCrewOverAnOrder() {
        runBlocking { app.database.projectDao().getAll().forEach { if (it.id != project) app.database.projectDao().delete(it.id) } }
        record(1); openEntry(); typeTwoHours(); field("Dauer").performTextReplacement("5"); crew("TEST Anna", "TEST Ben", "TEST Carla")
        val tap = saveButton().fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        compose.runOnUiThread { tap(); tap() }
        turn(); compose.waitUntil(30_000) { compose.waitForIdle(); closed > 0 }; settle()
        assertEquals(901, total()); assertEquals(480, entries().filter { it.invoiceId != null }.sumOf { it.minutes })
        listOf("TEST Anna", "TEST Ben", "TEST Carla").forEach { n -> assertEquals(n, 300, entries().filter { it.worker == n }.sumOf { it.minutes }) }
        match(); match(); assertEquals(901, total())
    }

    /** Unfinished input kept on disk, then the order takes a part, then „Weiter bearbeiten“. */
    @Test fun keptInputFromBeforeTheSplit() {
        val id = record(600)
        openEntry(id); waitForText("Was wurde gemacht? (optional)")
        field("Was wurde gemacht? (optional)").performTextInput("TEST Notiz")
        shown = false; compose.waitForIdle()
        match(); runBlocking { app.database.timeEntryDao().getById(id)!!.let { app.database.timeEntryDao().upsert(it.copy(invoiceId = null)) } }
        openEntry(id); waitForText("Weiter bearbeiten"); compose.onNodeWithText("Weiter bearbeiten").performClick()
        waitForText("Was wurde gemacht? (optional)"); save()
        compose.waitUntil(30_000) { compose.waitForIdle(); closed > 0 }
        assertEquals(600, total()); assertEquals("TEST Notiz", entries().first { it.id == id }.description)
    }

    /** From 7 to 18 with 60 min break = 10 h; the order takes 8; only the note is changed. */
    @Test fun fromToWithABreak() {
        val id = record(600); runBlocking { app.database.timeEntryDao().getById(id)!!.let { app.database.timeEntryDao().upsert(it.copy(startMinute = 420, endMinute = 1080, breakMinutes = 60)) } }
        openEntry(id); waitForText("Was wurde gemacht? (optional)"); match()
        field("Was wurde gemacht? (optional)").performTextInput("TEST Notiz"); save()
        compose.waitUntil(30_000) { compose.waitForIdle(); closed > 0 }
        assertEquals(600, total())
    }

    /** Left with the arrow, or turned, at many moments: 2 h stored once, or not stored and offered again. */
    @Test fun manyMoments() {
        val seen = HashMap<String, Int>()
        repeat(120) { i ->
            val before = total(); val closedBefore = closed; var turned = ""
            openEntry(); compose.waitUntil(30_000) { compose.waitForIdle(); there("Nur Dauer") }; typeTwoHours()
            val tap = saveButton().fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
            compose.runOnUiThread { tap() }; Thread.sleep((i / 2 % 30).toLong())
            if (i % 2 == 0) compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() } else {
                compose.runOnUiThread { turned = if (closed == closedBefore) "turned while open" else "already closed"; shown = false }; compose.waitForIdle()
                compose.runOnUiThread { if (turned == "turned while open" && closed == closedBefore) shown = true }; compose.waitForIdle()
            }
            compose.waitUntil(30_000) { compose.waitForIdle(); closed > closedBefore }; repeat(3) { Thread.sleep(50); compose.waitForIdle() }
            val more = total() - before; val kept = Unfinished.read(app, "timeentry") != null
            seen.merge(turned + " $more min, kept $kept, closed ${closed - closedBefore}", 1, Int::plus); Unfinished.clearAll(app); visit++
        }
        assertEquals(emptyList<String>(), seen.keys.filter { "120 min, kept true" in it || "240" in it || "0 min, kept false" in it && "120" !in it })
    }

    // ---- the other direction: what was typed is never lost
    private val note = "Was wurde gemacht? (optional)"
    private fun offered() = Unfinished.read(app, "timeentry") != null
    private fun back() { compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }; compose.waitForIdle() }
    private fun goOn(text: String) { waitForText("Weiter bearbeiten"); compose.onNodeWithText("Weiter bearbeiten").performClick(); waitForText(text) }
    private fun storeOne() { openEntry(); typeTwoHours(); save(); compose.waitUntil(30_000) { compose.waitForIdle(); closed > 0 }; settle(); assertFalse(offered()) }
    /** Android ends the app: only the file on disk is left, in memory everything is gone. */
    private fun killed() { compose.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED); assertTrue("kept on disk", offered()); shown = false; visit++
        compose.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED) }

    @Test fun storedThenTypedAndTheAppEnds() {
        storeOne(); openEntry(); waitForText(note); field(note).performTextInput("TEST getippt")
        killed(); openEntry(); goOn("TEST getippt"); assertEquals(120, total())
    }
    @Test fun leftThenTypedAndLeft() {
        openEntry(); typeTwoHours(); back(); assertTrue(offered())
        openEntry(); goOn(note); field(note).performTextInput("TEST getippt"); back()
        openEntry(); goOn("TEST getippt"); assertEquals(0, total())
    }
    @Test fun twoFormsOneAfterAnother() {
        storeOne(); val before = closed; openEntry(); typeTwoHours(); field(note).performTextInput("TEST zweiter"); turn(); waitForText("TEST zweiter"); save()
        compose.waitUntil(30_000) { compose.waitForIdle(); closed > before }; settle()
        assertEquals(240, total()); assertFalse(offered()); assertEquals(1, entries().count { it.description == "TEST zweiter" })
    }
    @Test fun refusedThenTypedOn() {
        openEntry(); typeTwoHours(); refuse = true; save(); settle(); refuse = false
        field(note).performTextInput("TEST danach"); turn(); waitForText("TEST danach"); back()
        openEntry(); goOn("TEST danach"); save(); compose.waitUntil(30_000) { compose.waitForIdle(); closed > 1 }; settle()
        assertEquals(120, total()); assertFalse(offered())
    }
    /** Nothing was typed: a page that is only opened, turned and left offers nothing. */
    @Test fun onlyLookedAt() { openEntry(); waitForText("Nur Dauer"); settle(); turn(); settle(); back(); settle(); assertFalse(offered()) }

    /** The page goes in another way than „Zurück“ (navigation) while the save is on its way. */
    @Test fun leftByOtherNavigation() {
        openEntry(); typeTwoHours(); hold(); save(); awaitSave()
        shown = false; compose.waitForIdle(); release(); settle()
        assertEquals(120, total()); assertEquals("not offered again", null, Unfinished.read(app, "timeentry"))
    }
}
