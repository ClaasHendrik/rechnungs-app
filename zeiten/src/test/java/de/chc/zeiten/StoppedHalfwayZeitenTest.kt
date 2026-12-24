package de.chc.zeiten

import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.KontorRefused
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.Zeiten
import de.chc.verbund.KontorZeitenContract as C
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * H4 „all or nothing“: what is left when the Zeiten app is closed between two calls into Kontor (each call is whole in
 * itself, the steps together are not). The tests say what happens TODAY and is not wanted („GAP“): they are green now
 * and must be turned round with the fix (docs/testing/CHC-KON-Ganz-oder-gar-nicht-261224-v1.md). TEST data only.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class StoppedHalfwayZeitenTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val day = LocalDate.of(2026, 12, 2)
    private lateinit var kontor: FakeKontor

    /** Kontor with one order over 8 hours whose invoice is a draft. */
    private fun others(method: String, arg: String?): Bundle? = when (method) {
        C.ORDERS -> C.Doc(3, "LS-1", 5, "2026-12-01", "BESTAETIGT", invoiceId = 77,
            lines = listOf(C.Line(0, "TEST Arbeitszeit", "8", "Std.", "45.00", "STANDARD", 9))).let { if (arg == null) C.bundle(C.docsJson(listOf(it))) else C.bundle(C.docJson(it).toString()) }
        C.INVOICES -> C.bundle(C.invoicesJson(listOf(C.Invoice(77, "", "DRAFT", "2026-12-01", 5))))
        C.CUSTOMERS, C.PRODUCTS_HOURLY, C.OFFERS -> C.bundle("[]")
        else -> null
    }

    @After fun reset() { if (::kontor.isInitialized) kontor.uninstall() }

    /** Runs [action]; the call number [n] of [op] never reaches Kontor, as if the app had been closed just before it. */
    private suspend fun closedBefore(op: String, n: Int, action: suspend () -> Unit) {
        val real = app.database.call
        var seen = 0
        app.database.call = { m, a, e -> if (m == C.DAO && JSONObject(a!!).getString("op") == op && ++seen >= n) throw Error("TEST stop") else real(m, a, e) }
        val e = runCatching { action() }.exceptionOrNull()
        app.database.call = real
        assertEquals("TEST stop", generateSequence<Throwable>(e) { it.cause }.last().message)
    }

    @Test fun hoursBeyondTheOrderDisappear(): Unit = runBlocking {
        kontor = FakeKontor(app, ::others).install()
        val project = kontor.db.projectDao().upsert(Project(name = "TEST Dach", customerId = 5, orderId = 3))
        // Ten hours, eight of them belong to the order: the entry is split in 8 (order) and 2 (still to bill).
        kontor.db.timeEntryDao().upsert(TimeEntry(projectId = project, date = day, minutes = 600, productId = 9, hourlyRateNet = 45.0))
        closedBefore(C.ENTRY_UPSERT, 2) { Zeiten.applyOrderCover(app, project) }
        assertEquals("GAP: only the eight hours are left", listOf(480), kontor.db.timeEntryDao().forProject(project).map { it.minutes })
        Zeiten.applyOrderCover(app, project)
        assertEquals("GAP: nothing brings the two hours back", 480, kontor.db.timeEntryDao().forProject(project).sumOf { it.minutes })
    }

    /** The app need not be closed: one missing answer from Kontor at that moment is enough. */
    @Test fun oneMissingAnswerIsEnough(): Unit = runBlocking {
        kontor = FakeKontor(app, ::others).install()
        val project = kontor.db.projectDao().upsert(Project(name = "TEST Dach", customerId = 5, orderId = 3))
        kontor.db.timeEntryDao().upsert(TimeEntry(projectId = project, date = day, minutes = 600, productId = 9, hourlyRateNet = 45.0))
        val real = app.database.call
        var seen = 0
        app.database.call = { m, a, e -> if (m == C.DAO && JSONObject(a!!).getString("op") == C.ENTRY_UPSERT && ++seen >= 2) null else real(m, a, e) }
        val e = runCatching { Zeiten.coverIfPossible(app, project) }.exceptionOrNull()
        app.database.call = real
        assertEquals("GAP: this path only expects Zeiten.Locked", KontorRefused::class.java, e?.javaClass)
        Zeiten.coverIfPossible(app, project)
        assertEquals("GAP: the two hours are gone here too", 480, kontor.db.timeEntryDao().forProject(project).sumOf { it.minutes })
    }

    @Test fun withoutTheStopNothingIsLost(): Unit = runBlocking {
        kontor = FakeKontor(app, ::others).install()
        val project = kontor.db.projectDao().upsert(Project(name = "TEST Dach", customerId = 5, orderId = 3))
        kontor.db.timeEntryDao().upsert(TimeEntry(projectId = project, date = day, minutes = 600, productId = 9, hourlyRateNet = 45.0))
        Zeiten.applyOrderCover(app, project)
        val entries = kontor.db.timeEntryDao().forProject(project).sortedBy { it.minutes }
        assertEquals(listOf(120, 480), entries.map { it.minutes })
        assertNull("the two extra hours are still to bill", entries.first().invoiceId)
        assertEquals(77L, entries.last().invoiceId)
    }
}
