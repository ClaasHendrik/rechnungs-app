package de.chc.rechnung.safety

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.verbund.KontorZeitenHandlers
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.ZeitenJson
import de.chc.verbund.KontorZeitenContract as C
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Kontor's side of [C.SEEN]: an entry is changed only if it still is what the Zeiten app has read. TEST data only. */
@RunWith(AndroidJUnit4::class)
class SeenEntryKontorTest {
    private val app = ApplicationProvider.getApplicationContext<RechnungApp>()
    private val dao get() = app.database.timeEntryDao()
    private val project by lazy { runBlocking { app.database.projectDao().upsert(Project(name = "TEST Dach")) } }
    private fun stored(minutes: Int) = runBlocking { TimeEntry(projectId = project, date = LocalDate.of(2026, 12, 2), minutes = minutes, hourlyRateNet = 45.0).let { it.copy(id = dao.upsert(it)) } }
    private fun row(e: TimeEntry, seen: Int?) = ZeitenJson.entry(e).apply { seen?.let { put(C.SEEN, JSONObject().put("minutes", it).put("invoiceId", JSONObject.NULL)) } }
    private fun send(r: JSONObject) = JSONObject(C.json(KontorZeitenHandlers.call(app, C.DAO, r.toString()))!!)
    private fun one(e: TimeEntry, seen: Int?) = send(JSONObject().put("op", C.ENTRY_UPSERT).put("row", row(e, seen)))
    private fun minutes() = runBlocking { dao.forProject(project) }.map { it.minutes }

    @Test fun onlyWhatWasSeenIsChanged() {
        val e = stored(480)
        val refused = one(e.copy(minutes = 600), seen = 600)
        assertTrue("says so: $refused", refused.getBoolean(C.CHANGED)); assertEquals(C.NOT_SAVED, refused.getString("error")); assertEquals(listOf(480), minutes())
        val done = one(e.copy(minutes = 500), seen = 480)
        assertEquals(e.id, done.getLong("ok")); assertFalse(done.has(C.CHANGED)); assertEquals(listOf(500), minutes())
        one(e.copy(minutes = 510), seen = null); assertEquals("an older app sends nothing", listOf(510), minutes())
    }

    /** Several rows: one outdated, nothing is stored, also not the new one. */
    @Test fun allOrNothing() {
        val a = stored(300); val b = stored(480)
        val r = send(JSONObject().put("op", C.ENTRIES_UPSERT_ALL).put("rows", JSONArray().put(row(a.copy(minutes = 310), 300)).put(row(b.copy(minutes = 100), 600)).put(row(b.copy(id = 0, minutes = 500), null))))
        assertTrue(r.getBoolean(C.CHANGED)); assertEquals(listOf(300, 480), minutes())
    }

    @Test fun billedOrDeletedMeanwhile() {
        val e = stored(480); runBlocking { dao.delete(e.id) }
        assertTrue(one(e, seen = 480).getBoolean(C.CHANGED)); assertEquals("not brought back", emptyList<Int>(), minutes())
    }

    /** 773: the app sends the whole entry it has read; another note is another entry. */
    @Test fun theWholeEntryCounts() {
        val e = stored(480)
        fun withRow(new: TimeEntry, seen: TimeEntry) = send(JSONObject().put("op", C.ENTRY_UPSERT).put("row", ZeitenJson.entry(new)
            .put(C.SEEN, JSONObject().put("minutes", seen.minutes).put("invoiceId", JSONObject.NULL).put("row", ZeitenJson.entry(seen)))))
        runBlocking { dao.upsert(e.copy(description = "TEST dort")) }
        assertTrue(withRow(e.copy(minutes = 500), e).getBoolean(C.CHANGED)); assertEquals(listOf(480), minutes())
        assertFalse(withRow(e.copy(minutes = 500, description = "TEST dort"), e.copy(description = "TEST dort")).has(C.CHANGED)); assertEquals(listOf(500), minutes())
    }
    @Test fun projectsToo() = runBlocking {
        val p = app.database.projectDao().getById(project)!!
        fun sent(new: Project, seen: Project?) = send(JSONObject().put("op", C.PROJECT_UPSERT).put("row", ZeitenJson.project(new).apply { seen?.let { put(C.SEEN, JSONObject().put("row", ZeitenJson.project(it))) } }))
        app.database.projectDao().upsert(p.copy(notes = "TEST dort"))
        assertTrue(sent(p.copy(name = "TEST neu"), p).getBoolean(C.CHANGED)); assertEquals("TEST Dach", app.database.projectDao().getById(project)!!.name)
        assertFalse(sent(p.copy(name = "TEST neu", notes = "TEST dort"), p.copy(notes = "TEST dort")).has(C.CHANGED))
        assertEquals("TEST neu", app.database.projectDao().getById(project)!!.name)
        sent(p.copy(name = "TEST alt"), null); assertEquals("an older app sends nothing", "TEST alt", app.database.projectDao().getById(project)!!.name)
    }
}
