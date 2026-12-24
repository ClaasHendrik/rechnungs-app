package de.chc.zeiten

import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.KontorData
import de.chc.rechnung.data.Order
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.Zeiten
import de.chc.verbund.KontorConnection
import de.chc.verbund.StrictReads
import de.chc.verbund.VerbundPaging
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import de.chc.verbund.KontorZeitenContract as C

/** The recorded hours come from Kontor in pages ([VerbundPaging]): whole, in the same order, or not at all. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ZeitenPagingTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private lateinit var kontor: FakeKontor
    private lateinit var inner: (String, String?, Bundle?) -> Bundle?
    private var calls = 0
    private var project = 0L

    @Before fun install() {
        kontor = FakeKontor(app).install()
        inner = app.database.call
        intercept { m, a, e -> inner(m, a, e) }
        KontorConnection.retry()
        project = runBlocking { kontor.db.projectDao().upsert(Project(name = "TEST Projekt")) }
    }
    @After fun close() { KontorConnection.retry(); kontor.db.close() }

    private fun intercept(call: (String, String?, Bundle?) -> Bundle?) {
        app.database.call = { m, a, e -> calls++; call(m, a, e) }
    }

    private fun entry(i: Int) = TimeEntry(
        projectId = project, date = LocalDate.of(2026, 1, 1).plusDays((i * 7 % 90).toLong()), minutes = 15 + i % 4,
        startMinute = if (i % 3 == 0) null else (i * 11 % 600), worker = "TEST", description = "TEST Arbeit $i",
    )
    private fun add(count: Int) = runBlocking { repeat(count) { kontor.db.timeEntryDao().upsert(entry(it)) } }
    private val dao get() = app.database.timeEntryDao()

    @Test fun moreThanOnePageComesWholeAndInTheSameOrder() = runBlocking {
        add(901)
        assertEquals(kontor.db.timeEntryDao().getAll(), dao.getAll())
        assertEquals(5, calls)
        assertEquals(kontor.db.timeEntryDao().forProject(project), dao.forProject(project))
    }

    @Test fun exactlyOnePageAndNoRows() = runBlocking {
        assertEquals(emptyList<TimeEntry>(), dao.getAll())
        assertEquals(1, calls)
        add(VerbundPaging.ROWS)
        calls = 0
        assertEquals(VerbundPaging.ROWS, dao.getAll().size)
        assertEquals(1, calls)
    }

    @Test fun rowsAddedAndDeletedBetweenPagesNeitherDoubleNorHideOthers() = runBlocking {
        add(450)
        val before = kontor.db.timeEntryDao().getAll().map { it.id }.sorted()
        var changed = false
        intercept { m, a, e ->
            inner(m, a, e).also {
                if (!changed) { changed = true; runBlocking {
                    kontor.db.timeEntryDao().delete(before[10]); kontor.db.timeEntryDao().delete(before[320])
                    kontor.db.timeEntryDao().upsert(entry(9_000))
                } }
            }
        }
        val got = dao.getAll().map { it.id }
        assertEquals("no row twice", got.size, got.toSet().size)
        assertTrue("all that stayed are there", got.containsAll(before - before[10] - before[320]))
        assertTrue(before[320] !in got)
        assertEquals("the new row came once", 1, got.count { it > before.last() })
    }

    @Test fun projectsKeepTheirOrder() = runBlocking {
        repeat(450) { kontor.db.projectDao().upsert(Project(name = "TEST ${if (it % 2 == 0) "a" else "B"} ${450 - it}", closedAt = if (it % 5 == 0) LocalDate.of(2026, 1, 1) else null)) }
        assertEquals(kontor.db.projectDao().getAll().map { it.id }, app.database.projectDao().getAll().map { it.id })
        assertEquals(3, calls)
    }

    @Test fun aFailedPageShowsNoPartOfTheList() = runBlocking {
        add(450)
        intercept { m, a, e -> if (VerbundPaging.request(e)!!.after > 0) null else inner(m, a, e) }
        assertEquals(emptyList<TimeEntry>(), dao.getAll())
        assertTrue(KontorConnection.readFailed.value)
        val strict = runCatching { withContext(StrictReads) { dao.forProject(project) } }
        assertTrue(strict.exceptionOrNull() is Zeiten.Locked)
    }

    /** A stand-in for Kontor's order list: pages by id, as Kontor's handler does. */
    private fun orders(count: Int, answers: (Long) -> Boolean = { true }) {
        val rows = (1..count).map { C.Doc(it.toLong(), "AU-TEST-$it", 1L, LocalDate.of(2026, 1, 1).plusDays((it * 7 % 90).toLong()).toString(), "OFFEN",
            false, "", "", "", "", null, emptyList(), "", null, null, null, null, null) }
        KontorData.call = { _, _, _, extras ->
            calls++
            val p = VerbundPaging.request(extras)
            if (p == null) C.bundle(C.docsJson(rows))
            else if (!answers(p.after)) null
            else VerbundPaging.page(p, rows.filter { it.id > p.after }.take(p.limit + 1), { it.id }, C::docJson)
        }
    }

    @Test fun ordersComeWholeNewestFirstOrNotAtAll() = runBlocking {
        orders(450)
        val got = app.database.kontor.orders.getAll()
        assertEquals(450, got.size)
        assertEquals(got.sortedWith(compareByDescending<Order> { it.orderDate }.thenByDescending { it.id }), got)
        assertEquals(3, calls)
        orders(450) { after -> after == 0L }
        assertEquals(emptyList<Order>(), app.database.kontor.orders.getAll())
        assertTrue(KontorConnection.readFailed.value)
        assertTrue(runCatching { withContext(StrictReads) { app.database.kontor.orders.getAll() } }.exceptionOrNull() is Zeiten.Locked)
    }

    @Test fun olderKontorAndOlderAppKeepWorking() = runBlocking {
        add(450)
        // Older Kontor: ignores the extras, answers everything at once.
        intercept { m, a, _ -> inner(m, a, null) }
        assertEquals(kontor.db.timeEntryDao().getAll(), dao.getAll())
        assertEquals(1, calls)
        // Older app: sends no extras, gets everything at once.
        val answer = inner(C.DAO, JSONObject().put("op", C.ENTRIES_ALL).toString(), null)!!
        assertEquals(450, JSONObject(C.json(answer)!!).getJSONArray("ok").length())
        assertNull(VerbundPaging.next(answer))
    }
}
