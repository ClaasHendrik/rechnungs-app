package de.chc.zeiten

import android.os.Bundle
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.Zeiten
import de.chc.rechnung.zeiten.ui.ProjectEditorScreen
import de.chc.rechnung.zeiten.ui.TimeEntryEditorScreen
import de.chc.rechnung.zeiten.ui.ZeitenScreen
import de.chc.verbund.KontorZeitenContract as C
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Two changes in the Zeiten app at almost the same time, e.g. the open hours and the project page both matching hours with the
 * order. The second one reads only after the first one has saved, or the hours beyond the order would be there twice. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class TwoChangesAtOnceTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val day = LocalDate.of(2026, 12, 2)
    private lateinit var kontor: FakeKontor
    private var project = 0L
    private val background = CoroutineScope(Dispatchers.Default)
    private val ops = CopyOnWriteArrayList<String>()
    /** The first save of hours waits here until [answer] is opened. */
    private val reached = CountDownLatch(1)
    private val answer = CountDownLatch(1)
    private val usualWait = app.database.changeWaitMs

    private fun others(method: String, arg: String?): Bundle? = when (method) {
        C.ORDERS -> C.Doc(3, "LS-1", 5, "2026-12-01", "BESTAETIGT", invoiceId = 77, lines = listOf(C.Line(0, "TEST Arbeitszeit", "8", "Std.", "45.00", "STANDARD", 9)))
            .let { if (arg == null) C.bundle(C.docsJson(listOf(it))) else C.bundle(C.docJson(it).toString()) }
        C.INVOICES -> C.bundle(C.invoicesJson(listOf(C.Invoice(77, "", "DRAFT", "2026-12-01", 5))))
        C.CUSTOMERS -> C.bundle(C.customersJson(listOf(C.Customer(5, "K-1", "TEST Familie Kern", "TEST-Dorf", "TEST-Weg", "1", "12345"))))
        C.PRODUCTS_HOURLY, C.OFFERS -> C.bundle("[]")
        else -> null
    }

    @Before fun setUp() {
        kontor = FakeKontor(app, ::others).install()
        project = runBlocking { kontor.db.projectDao().upsert(Project(name = "TEST Dach", customerId = 5, orderId = 3)) }
        val real = app.database.call
        app.database.call = { m, a, e ->
            val op = if (m == C.DAO) JSONObject(a!!).getString("op") else ""
            if (op.isNotEmpty()) ops += op
            if (op == C.ENTRIES_UPSERT_ALL && ops.count { it == op } == 1) { reached.countDown(); answer.await(60, TimeUnit.SECONDS) }
            real(m, a, e)
        }
    }
    @After fun reset() { answer.countDown(); app.database.changeWaitMs = usualWait; kontor.uninstall() }

    private fun entry(minutes: Int) = TimeEntry(projectId = project, date = day, minutes = minutes, productId = 9, hourlyRateNet = 45.0)
    private fun record(minutes: Int) = runBlocking { kontor.db.timeEntryDao().upsert(entry(minutes)) }
    private fun entries() = runBlocking { kontor.db.timeEntryDao().forProject(project) }
    private fun assertMatchedOnce() {
        assertEquals("on the order's invoice", listOf(480), entries().filter { it.invoiceId == 77L }.map { it.minutes })
        assertEquals("still to bill, once", listOf(120), entries().filter { it.invoiceId == null }.map { it.minutes })
    }
    /** A first matching, held while Kontor saves. */
    private fun firstMatching(): Job = background.launch { Zeiten.coverIfPossible(app, project) }.also { assertTrue(reached.await(30, TimeUnit.SECONDS)) }
    /** Long enough for a second change to read and save, if nothing holds it back. */
    private suspend fun aMoment() = delay(1_500)

    @Test fun twoMatchingsAtOnceDoubleNothing() = runBlocking {
        record(600)
        val first = firstMatching()
        val second = background.launch { Zeiten.applyAllOrderCovers(app) }
        aMoment()
        answer.countDown()
        withTimeout(30_000) { joinAll(first, second) }
        assertMatchedOnce()
    }

    /** The first page is left while its call is on the way to Kontor: the next matching waits until that call is over. */
    @Test fun leavingThePageDoesNotLetTheNextOneInTooEarly() = runBlocking {
        record(600)
        val first = firstMatching()
        first.cancel()
        ops.clear()
        val second = background.launch { Zeiten.coverIfPossible(app, project) }
        aMoment()
        assertEquals("nothing is read while the call is on its way", emptyList<String>(), ops.toList())
        ops += C.ENTRIES_UPSERT_ALL // only the first save is held
        answer.countDown()
        withTimeout(30_000) { joinAll(first, second) }
        assertMatchedOnce()
    }

    /** An entry corrected while a matching runs: the matching must not put its older copy back over it. */
    @Test fun aChangeMeanwhileIsKept() = runBlocking {
        val id = record(600)
        val first = firstMatching()
        val second = background.launch { Zeiten.saveEntries(app, entry(600).copy(id = id, description = "TEST korrigiert"), listOf(""), opened = entry(600).copy(id = id)) }
        aMoment()
        answer.countDown()
        withTimeout(30_000) { joinAll(first, second) }
        assertEquals("TEST korrigiert", entries().first { it.id == id }.description)
        assertEquals("all hours, once", 600, entries().sumOf { it.minutes })
        assertEquals(480, entries().filter { it.invoiceId == 77L }.sumOf { it.minutes })
    }

    /** Deleting an entry the order covers matches again inside its own change: it must not wait for itself. */
    @Test fun deletingACoveredEntryEnds() = runBlocking {
        answer.countDown()
        record(300); record(600)
        Zeiten.coverIfPossible(app, project)
        val covered = entries().first { it.minutes == 300 }
        withTimeout(30_000) { Zeiten.deleteEntry(app, covered.id) }
        assertEquals(600, entries().sumOf { it.minutes })
        assertEquals(480, entries().filter { it.invoiceId == 77L }.sumOf { it.minutes })
    }

    /** Kontor does not come back: nobody waits for ever, a page can be left, and nothing is half saved. */
    @Test fun nobodyWaitsForEver() = runBlocking {
        record(600)
        app.database.changeWaitMs = 60_000
        val first = firstMatching()
        val left = background.launch { Zeiten.coverIfPossible(app, project) }
        delay(300)
        withTimeout(5_000) { left.cancelAndJoin() }

        app.database.changeWaitMs = 500
        val saving = background.async { runCatching { Zeiten.saveEntries(app, entry(60), listOf("TEST Ali")) }.exceptionOrNull() }
        val e = withTimeout(10_000) { saving.await() }
        assertEquals("the form shows this kind: $e", Zeiten.Locked::class.java, e?.javaClass)
        assertEquals(C.NOT_SAVED, e?.message)
        assertNull("a matching waits calmly for the next time", withTimeout(10_000) { background.async { Zeiten.coverIfPossible(app, project) }.await() })
        assertEquals("not saved, as the form says", listOf(600), entries().map { it.minutes })

        app.database.changeWaitMs = usualWait
        answer.countDown()
        withTimeout(30_000) { first.join(); Zeiten.saveEntries(app, entry(60), listOf("TEST Ali")) }
        assertEquals("free again after the answer", 660, entries().sumOf { it.minutes })
    }

    /** Two quick taps on „Speichern“ while Kontor is slow: the hours are saved once. */
    @Test fun twoTapsSaveTheHoursOnce() {
        var done = 0
        compose.setContent { RechnungTheme { TimeEntryEditorScreen(0, project, { done++ }, {}) } }
        fun click(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()
        compose.waitUntil(30_000) { compose.onAllNodes(hasText("Nur Dauer")).fetchSemanticsNodes().isNotEmpty() }
        click("Nur Dauer")
        compose.onNode(hasText("Dauer") and hasSetTextAction()).performScrollTo().performTextInput("2")
        compose.onNode(hasText("Stundensatz netto *") and hasSetTextAction()).performScrollTo().performTextInput("45")
        click("Speichern")
        compose.waitUntil(30_000) { compose.waitForIdle(); reached.count == 0L }
        compose.onNodeWithText("Speichern").performClick()
        answer.countDown()
        compose.waitUntil(30_000) { compose.waitForIdle(); done > 0 }
        repeat(15) { Thread.sleep(100); compose.waitForIdle() }
        assertEquals(listOf(120), entries().map { it.minutes })
        assertEquals(1, done)
    }

    /** „Projekt anlegen“ on an order card without an answer: the card says so and the app stays open. */
    @Test fun projectFromAnOrderWithoutAnAnswerIsCalm() {
        runBlocking { kontor.db.projectDao().delete(project) }
        compose.setContent { RechnungTheme { ZeitenScreen({}, { opened = it }, {}, {}) } }
        compose.waitUntil(30_000) { compose.onAllNodes(hasText("Projekt anlegen")).fetchSemanticsNodes().isNotEmpty() }
        val real = app.database.call
        app.database.call = { m, a, e -> if (m == C.DAO) null else real(m, a, e) }
        compose.onNodeWithText("Projekt anlegen").performClick()
        compose.waitUntil(30_000) { compose.onAllNodes(hasText(C.NO_KONTOR)).fetchSemanticsNodes().isNotEmpty() }
        app.database.call = real
        compose.onNodeWithText("Projekt anlegen").performClick()
        compose.waitUntil(30_000) { compose.waitForIdle(); opened != 0L }
        assertEquals(1, runBlocking { kontor.db.projectDao().getAll() }.count { it.orderId == 3L })
    }
    private var opened = 0L

    @Test fun twoTapsSaveAProjectOnce() {
        val real = app.database.call
        val sent = CountDownLatch(1)
        app.database.call = { m, a, e ->
            if (m == C.DAO && JSONObject(a!!).getString("op") == C.PROJECT_UPSERT && sent.count == 1L) { sent.countDown(); answer.await(60, TimeUnit.SECONDS) }
            real(m, a, e)
        }
        var done = 0
        compose.setContent { RechnungTheme { ProjectEditorScreen(0, { done++ }, {}) } }
        compose.waitUntil(30_000) { compose.onAllNodes(hasText("Name des Projekts *")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasText("Name des Projekts *") and hasSetTextAction()).performTextInput("TEST Neu")
        compose.onNodeWithText("Speichern").performScrollTo().performClick()
        assertTrue(sent.await(30, TimeUnit.SECONDS))
        compose.onNodeWithText("Speichern").performClick()
        answer.countDown()
        compose.waitUntil(30_000) { compose.waitForIdle(); done > 0 }
        repeat(15) { Thread.sleep(100); compose.waitForIdle() }
        assertEquals(1, runBlocking { kontor.db.projectDao().getAll() }.count { it.name == "TEST Neu" })
        assertFalse(done > 1)
    }
}
