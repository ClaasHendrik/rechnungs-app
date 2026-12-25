package de.chc.zeiten

import android.os.Bundle
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.Zeiten
import de.chc.rechnung.zeiten.ui.OpenHoursScreen
import de.chc.rechnung.zeiten.ui.ProjectScreen
import de.chc.verbund.KontorZeitenContract as C
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

private const val REFUSED = "Kontor kennt diese Anfrage nicht. Bitte aktualisieren Sie Kontor."

/**
 * H4 „all or nothing“ in the Zeiten app: every call into Kontor is whole in itself, the steps together are not. An entry of which
 * the order covers only a part is split, and no recorded hour may get lost or doubled, wherever the app is closed or an answer is
 * missing. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class StoppedHalfwayZeitenTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val day = LocalDate.of(2026, 12, 2)
    private lateinit var kontor: FakeKontor
    private var project = 0L
    private var ops = mutableListOf<String>()

    /** Kontor with one order over 8 hours of article 9 and 3 hours of article 10; its invoice (77) is a draft. */
    private fun others(method: String, arg: String?): Bundle? = when (method) {
        C.ORDERS -> C.Doc(3, "LS-1", 5, "2026-12-01", "BESTAETIGT", invoiceId = 77, lines = listOf(
            C.Line(0, "TEST Arbeitszeit", "8", "Std.", "45.00", "STANDARD", 9), C.Line(1, "TEST Meister", "3", "Std.", "70.00", "STANDARD", 10)))
            .let { if (arg == null) C.bundle(C.docsJson(listOf(it))) else C.bundle(C.docJson(it).toString()) }
        C.INVOICES -> C.bundle(C.invoicesJson(listOf(C.Invoice(77, "", "DRAFT", "2026-12-01", 5))))
        C.CUSTOMERS -> C.bundle(C.customersJson(listOf(C.Customer(5, "K-1", "TEST Familie Kern", "TEST-Dorf", "TEST-Weg", "1", "12345"))))
        C.PRODUCTS_HOURLY, C.OFFERS -> C.bundle("[]")
        else -> null
    }

    @Before fun setUp() {
        kontor = FakeKontor(app, ::others).install()
        project = runBlocking { kontor.db.projectDao().upsert(Project(name = "TEST Dach", customerId = 5, orderId = 3)) }
    }
    @After fun reset() = kontor.uninstall()

    private fun entry(minutes: Int, product: Long = 9) = TimeEntry(projectId = project, date = day, minutes = minutes, productId = product, hourlyRateNet = 45.0)
    private fun record(vararg entries: TimeEntry) = runBlocking { entries.forEach { kontor.db.timeEntryDao().upsert(it) } }
    private fun minutes(onOrder: Boolean): List<Int> = runBlocking { kontor.db.timeEntryDao().forProject(project).filter { (it.invoiceId == 77L) == onOrder }.map { it.minutes }.sorted() }

    /** Kontor as [answer] says for the writes of the cover; it gets the call and may run it with `real()`. */
    private fun <T> kontorAnswers(answer: (op: String, real: () -> Bundle?) -> Bundle?, action: suspend () -> T): T {
        val real = app.database.call
        ops.clear()
        app.database.call = { m, a, e ->
            val op = if (m == C.DAO) JSONObject(a!!).getString("op") else ""
            if (op == C.ENTRY_UPSERT || op == C.ENTRIES_UPSERT_ALL || op == C.ENTRIES_MARK_BILLED) { ops += op; answer(op) { real(m, a, e) } } else real(m, a, e)
        }
        try { return runBlocking { action() } } finally { app.database.call = real }
    }

    /** Ten hours, eight of them ordered. */
    @Test fun splitIsOneCall() {
        record(entry(600))
        kontorAnswers({ _, real -> real() }) { Zeiten.applyOrderCover(app, project) }
        assertEquals("one call for both parts", listOf(C.ENTRIES_UPSERT_ALL), ops)
        assertEquals("on the order's invoice", listOf(480), minutes(onOrder = true))
        assertEquals("still to bill", listOf(120), minutes(onOrder = false))
    }

    @Test fun severalSplitsAreOneCallToo() {
        record(entry(300), entry(600), entry(240, product = 10))
        kontorAnswers({ _, real -> real() }) { Zeiten.applyOrderCover(app, project) }
        assertEquals(listOf(C.ENTRIES_MARK_BILLED, C.ENTRIES_UPSERT_ALL), ops)
        assertEquals("8 h and 3 h", listOf(180, 180, 300), minutes(onOrder = true))
        assertEquals(listOf(60, 420), minutes(onOrder = false))
    }

    /** Closed before each of the writes in turn: all hours are still there, and the next time finishes the work. */
    @Test fun closedAtAnyStepNothingIsLost() {
        for (step in 1..3) { // the third write was the one that lost hours; there are only two now
            runBlocking { kontor.db.timeEntryDao().forProject(project).forEach { kontor.db.timeEntryDao().delete(it.id) } }
            record(entry(300), entry(600))
            val e = runCatching { kontorAnswers({ _, real -> if (ops.size >= step) throw Error("TEST stop") else real() }) { Zeiten.applyOrderCover(app, project) } }.exceptionOrNull()
            if (step <= 2) assertEquals("TEST stop", generateSequence<Throwable>(e) { it.cause }.last().message)
            assertEquals("step $step: all 15 hours are there", 900, (minutes(true) + minutes(false)).sum())
            runBlocking { Zeiten.applyOrderCover(app, project) }
            assertEquals("step $step, repeated", listOf(180, 300), minutes(onOrder = true))
            assertEquals("step $step, repeated", listOf(420), minutes(onOrder = false))
        }
    }

    /** No answer from Kontor: calm, nothing lost, done the next time. */
    @Test fun noAnswerIsCalmAndDoneLater() {
        record(entry(600))
        kontorAnswers({ _, _ -> null }) { Zeiten.coverIfPossible(app, project) }
        assertEquals(listOf(600), minutes(onOrder = false))
        runBlocking { Zeiten.coverIfPossible(app, project) }
        assertEquals(listOf(480) to listOf(120), minutes(true) to minutes(false))
    }

    /** Kontor did it, only its answer got lost: the next time does not split again. */
    @Test fun lostAnswerDoublesNothing() {
        record(entry(600))
        kontorAnswers({ _, real -> real(); null }) { Zeiten.coverIfPossible(app, project) }
        runBlocking { Zeiten.coverIfPossible(app, project) }
        assertEquals(listOf(480) to listOf(120), minutes(true) to minutes(false))
    }

    /** The hours are saved, only the order's part had no answer: saving must not look failed, or the user enters them twice. */
    @Test fun savingHoursDoesNotLookFailed() {
        val ids = kontorAnswers({ _, real -> if (ops.size > 1) null else real() }) { Zeiten.saveEntries(app, entry(600), listOf("TEST Ali")) }
        assertEquals(1, ids.size)
        assertEquals(listOf(600), minutes(onOrder = false))
    }

    /** A refusal with a reason: nothing changes, the project page stays open and says why. */
    @Test fun projectPageShowsKontorsReason() {
        record(entry(600))
        val real = app.database.call
        app.database.call = { m, a, e -> if (m == C.DAO && JSONObject(a!!).getString("op").let { it == C.ENTRIES_UPSERT_ALL || it == C.ENTRY_UPSERT }) C.bundle(JSONObject().put("error", REFUSED).toString()) else real(m, a, e) }
        compose.setContent { RechnungTheme { ProjectScreen(project, {}, {}, {}, {}, {}, {}, {}) } }
        compose.waitUntil(30_000) { compose.onAllNodes(hasText(REFUSED)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("TEST Dach").assertExists()
        assertEquals(listOf(600), minutes(onOrder = false))
    }

    @Test fun openHoursShowKontorsReason() {
        record(entry(600))
        val real = app.database.call
        app.database.call = { m, a, e -> if (m == C.DAO && JSONObject(a!!).getString("op").let { it == C.ENTRIES_UPSERT_ALL || it == C.ENTRY_UPSERT }) C.bundle(JSONObject().put("error", REFUSED).toString()) else real(m, a, e) }
        compose.setContent { RechnungTheme { OpenHoursScreen({}, {}, {}) } }
        compose.waitUntil(30_000) { compose.onAllNodes(hasText(REFUSED)).fetchSemanticsNodes().isNotEmpty() }
    }

    /** „Rechnung erstellen“ stops with the reason instead of billing hours the order bills already. */
    @Test fun invoiceIsNotMadeWithoutTheOrdersPart() {
        record(entry(600))
        val e = runCatching { kontorAnswers({ _, _ -> C.bundle(JSONObject().put("error", REFUSED).toString()) }) { Zeiten.createInvoice(app, project, Zeiten.InvoiceMode.GROUPED) } }.exceptionOrNull()
        assertEquals("the dialog shows only this kind: $e", Zeiten.Locked::class.java, e?.javaClass)
        assertEquals(REFUSED, e?.message)
        assertNull(runBlocking { kontor.db.timeEntryDao().forProject(project).single().invoiceId })
    }

    /** Deleting one covered entry of several, while Kontor stops answering after the deletion: gone is gone, the rest stays whole. */
    @Test fun deletingACoveredEntryIsCalm() {
        record(entry(300), entry(600))
        runBlocking { Zeiten.applyOrderCover(app, project) }
        val covered = runBlocking { kontor.db.timeEntryDao().forProject(project).first { it.minutes == 300 } }
        kontorAnswers({ _, _ -> null }) { Zeiten.deleteEntry(app, covered.id) }
        assertEquals(600, (minutes(true) + minutes(false)).sum())
        runBlocking { Zeiten.coverIfPossible(app, project) }
        assertEquals("the order covers its 8 hours again", 480, minutes(onOrder = true).sum())
        assertEquals(120, minutes(onOrder = false).sum())
    }
}
