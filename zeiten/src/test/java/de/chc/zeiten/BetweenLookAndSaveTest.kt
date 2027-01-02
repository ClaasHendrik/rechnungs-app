package de.chc.zeiten

import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.ui.components.FormEntry
import de.chc.rechnung.ui.components.FormStart
import de.chc.rechnung.ui.components.valuesOf
import de.chc.rechnung.zeiten.EntryParts
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.ProjectParts
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.Zeiten
import de.chc.verbund.KontorZeitenContract as C
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * The Zeiten app reads hours and stores them with a second call. Between the two, Kontor may change the same hours (its own pages match them with the order, too, or bill them). The app must not
 * write its older copy over that: the hours split off would count twice. Tried before every single call of a change. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class BetweenLookAndSaveTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val day = LocalDate.of(2026, 12, 2)
    private lateinit var kontor: FakeKontor
    private var project = 0L
    private var calls = 0
    /** An older Kontor does not know what the app has seen. */
    private var olderKontor = false

    private fun others(method: String, arg: String?): Bundle? = when (method) {
        C.ORDERS -> C.Doc(3, "LS-1", 5, "2026-12-01", "BESTAETIGT", invoiceId = 77, lines = listOf(C.Line(0, "TEST Arbeitszeit", "8", "Std.", "45.00", "STANDARD", 9)))
            .let { if (arg == null) C.bundle(C.docsJson(listOf(it))) else C.bundle(C.docJson(it).toString()) }
        C.INVOICES -> C.bundle(C.invoicesJson(listOf(C.Invoice(77, "", "DRAFT", "2026-12-01", 5), C.Invoice(88, "", "DRAFT", "2026-12-01", 5))))
        C.CUSTOMERS -> C.bundle(C.customersJson(listOf(C.Customer(5, "K-1", "TEST Familie Kern", "TEST-Dorf", "TEST-Weg", "1", "12345"))))
        C.PRODUCTS_HOURLY, C.OFFERS -> C.bundle("[]")
        else -> null
    }
    @After fun reset() = kontor.uninstall()

    private fun entry(minutes: Int, id: Long = 0) = TimeEntry(id = id, projectId = project, date = day, minutes = minutes, productId = 9, hourlyRateNet = 45.0, description = "TEST", createdAt = 1000)
    private val dao get() = kontor.db.timeEntryDao()
    private fun entries() = runBlocking { dao.forProject(project) }
    private fun total() = entries().sumOf { it.minutes }

    /** Kontor's own matching, as its pages do it: 480 minutes on the order's invoice, the rest an entry of its own. */
    private suspend fun kontorMatches() {
        val e = dao.forProject(project).firstOrNull { it.invoiceId == null && it.minutes > 480 } ?: return
        if (dao.forProject(project).any { it.invoiceId == 77L }) return
        dao.upsertAll(listOf(e.copy(minutes = 480, invoiceId = 77), e.copy(id = 0, minutes = e.minutes - 480)))
    }

    /** One entry of 600 minutes; [meanwhile] happens in Kontor right before call number [at] of [change]. Returns whether the change made that many calls, and what it was refused with. */
    private fun forced(at: Int, meanwhile: suspend () -> Unit, change: suspend (Long) -> Unit): Pair<Boolean, Throwable?> = runBlocking {
        kontor = FakeKontor(app, ::others).install()
        project = kontor.db.projectDao().upsert(Project(name = "TEST Dach", customerId = 5, orderId = 3, createdAt = 1000))
        val id = dao.upsert(entry(600))
        val real = app.database.call; calls = 0
        app.database.call = { m, a, e ->
            if (m == C.DAO && ++calls == at) runBlocking { meanwhile() }
            real(m, if (olderKontor && m == C.DAO) JSONObject(a!!).apply { optJSONObject("row")?.remove("seen"); optJSONArray("rows")?.let { r -> (0 until r.length()).forEach { r.getJSONObject(it).remove("seen") } } }.toString() else a, e)
        }
        val refused = runCatching { change(id) }.exceptionOrNull()
        app.database.call = real
        (calls >= at) to refused
    }
    private fun atEveryCall(meanwhile: suspend () -> Unit, change: suspend (Long) -> Unit, check: (Int, Throwable?) -> Unit) {
        var at = 1
        while (true) { val (reached, refused) = forced(at, meanwhile, change); if (!reached) break; check(at, refused); kontor.uninstall(); at++ }
        assertTrue("moments tried: ${at - 1}", at - 1 >= 2); println("MOMENTS ${at - 1}")
    }

    @Test fun aNoteChangedWhileTheOrderTakesItsHours() = atEveryCall(::kontorMatches, { id ->
        Zeiten.saveEntries(app, entry(600, id).copy(description = "TEST neu"), listOf(""), opened = entry(600, id))
    }) { at, refused ->
        assertEquals("call $at", null, refused)
        assertEquals("before call $at: all hours, once", 600, total())
        assertEquals("before call $at: with the order", 480, entries().filter { it.invoiceId == 77L }.sumOf { it.minutes })
        assertTrue("before call $at: the new note is there", entries().any { it.description == "TEST neu" })
    }

    /** A length typed anew is stored for the whole entry, or asked again; never on top of the hours split off. */
    @Test fun aNewLengthWhileTheOrderTakesItsHours() = atEveryCall(::kontorMatches, { id ->
        Zeiten.saveEntries(app, entry(660, id), listOf(""), opened = entry(600, id))
    }) { at, refused ->
        if (refused == null) assertEquals("before call $at: stored", 660, total())
        else { assertTrue("before call $at: $refused", refused is Zeiten.TimeChanged); assertEquals("before call $at: asked again, nothing changed", 600, total()) }
    }

    @Test fun bothMatchAtTheSameTime() = atEveryCall(::kontorMatches, { Zeiten.coverIfPossible(app, project) }) { at, _ ->
        assertEquals("before call $at", listOf(120, 480), entries().map { it.minutes }.sorted())
        assertEquals("before call $at", 480, entries().filter { it.invoiceId == 77L }.sumOf { it.minutes })
    }

    /** Billed by Kontor in between: the hours must not become open again. */
    @Test fun billedInBetweenStaysBilled() = atEveryCall({ entries().filter { it.invoiceId == null }.let { dao.markBilled(it.map { e -> e.id }, 88) } }, { id ->
        Zeiten.saveEntries(app, entry(600, id).copy(description = "TEST neu"), listOf(""), opened = entry(600, id))
    }) { at, _ ->
        assertEquals("before call $at: all hours, once", 600, total())
        assertTrue("before call $at: billed on 88 what was open then: ${entries()}", entries().any { it.invoiceId == 88L })
        assertEquals("before call $at: nothing open again", 0, entries().filter { it.invoiceId == null }.sumOf { it.minutes })
    }

    /** Something changes before each attempt: the app gives up calmly, nothing is doubled. */
    @Test fun neverQuietGivesUpCalmly() {
        var n = 0
        val (_, refused) = forced(-1, {}, { id ->
            val real = app.database.call
            app.database.call = { m, a, e ->
                if (m == C.DAO && JSONObject(a!!).getString("op") == C.ENTRY_UPSERT) runBlocking { dao.upsert(dao.getById(id)!!.copy(minutes = 500 + ++n)) }
                real(m, a, e)
            }
            Zeiten.saveEntries(app, entry(600, id).copy(description = "TEST neu"), listOf(""), opened = entry(600, id))
        })
        assertEquals(C.NOT_SAVED, refused?.message); assertTrue(refused is Zeiten.Locked)
        assertEquals("tried three times", 3, n); assertEquals(listOf(503), entries().map { it.minutes }); assertEquals("TEST", entries().single().description)
    }

    /** With an older Kontor saving works as before, only without this protection. */
    @Test fun anOlderKontorStillStores() {
        olderKontor = true
        val (_, refused) = forced(0, {}, { id -> Zeiten.saveEntries(app, entry(660, id), listOf(""), opened = entry(600, id)) })
        assertEquals(null, refused); assertEquals(660, total())
    }

    /** 773: a note written in Kontor in between stays, whenever it comes; the app's own change is there, too. */
    @Test fun anotherFieldChangedInKontor() = atEveryCall({ dao.forProject(project).firstOrNull()?.let { dao.upsert(it.copy(worker = "TEST Petra")) } }, { id ->
        val v = EntryParts.all().valuesOf(entry(600, id))
        Zeiten.saveEntries(app, entry(600, id).copy(description = "TEST neu"), listOf(""), edit = FormEntry(FormStart(v, v)))
    }) { at, refused ->
        assertEquals("call $at", null, refused)
        assertTrue("before call $at: both", entries().any { it.worker == "TEST Petra" && it.description == "TEST neu" })
    }
    @Test fun aProjectChangedInKontor() = atEveryCall({ kontor.db.projectDao().let { it.upsert(it.getById(project)!!.copy(notes = "TEST dort")) } }, {
        val p = Project(id = project, name = "TEST Dach", customerId = 5, orderId = 3, createdAt = 1000)
        val v = ProjectParts.all().valuesOf(p)
        Zeiten.saveProject(app, p.copy(name = "TEST Keller"), edit = FormEntry(FormStart(v, v)))
    }) { at, refused ->
        assertEquals("call $at", null, refused)
        assertEquals("before call $at: both", "TEST Keller" to "TEST dort", runBlocking { kontor.db.projectDao().getById(project)!! }.let { it.name to it.notes })
    }

    /** „Projekt abschließen“ writes the closing date only: a note written in Kontor in between stays. */
    @Test fun closingAProjectKeepsTheRest() = atEveryCall({ kontor.db.projectDao().let { it.upsert(it.getById(project)!!.copy(notes = "TEST dort")) } }, {
        Zeiten.setClosed(app, project, day)
    }) { at, refused ->
        val p = runBlocking { kontor.db.projectDao().getById(project)!! }
        assertEquals("call $at", null, refused); assertEquals("before call $at: both", day to "TEST dort", p.closedAt to p.notes)
    }

    /** Kontor restored a backup while a form stayed open: the same numbers, other records. Nothing may land on them. */
    @Test fun theNumbersBelongToOthersNow() {
        val p = Project(id = 7, name = "TEST Dach", createdAt = 1000); val e = entry(60).copy(id = 8, projectId = 7)
        runBlocking {
            kontor = FakeKontor(app, ::others).install()
            kontor.db.projectDao().upsert(p.copy(name = "TEST Keller", createdAt = 500)); dao.upsert(e.copy(description = "TEST Putz", createdAt = 500))
            val pv = ProjectParts.all().valuesOf(p); val ev = EntryParts.all().valuesOf(e)
            val tries = listOf<suspend () -> Unit>(
                { Zeiten.saveProject(app, p.copy(notes = "TEST neu"), edit = FormEntry(FormStart(pv, pv))) },
                { Zeiten.saveEntries(app, e.copy(minutes = 180), listOf(""), edit = FormEntry(FormStart(ev, ev))) },
                { Zeiten.saveEntries(app, e.copy(id = 0), listOf(""), edit = FormEntry(FormStart(null, emptyMap())), projectMade = 1000) },
                { Zeiten.deleteEntry(app, 8, made = 1000) })
            tries.forEachIndexed { i, t -> val r = runCatching { t() }.exceptionOrNull(); assertTrue("$i: $r", r is Zeiten.Locked && "Hier steht inzwischen" in r.message!!) }
            kontor.db.projectDao().getById(7)!!.let { assertEquals("TEST Keller" to "", it.name to it.notes) }
            assertEquals(listOf("TEST Putz" to 60), dao.forProject(7).map { it.description to it.minutes })
        }
    }
}
