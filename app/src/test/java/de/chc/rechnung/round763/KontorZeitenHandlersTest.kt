package de.chc.rechnung.round763

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.Customer
import de.chc.rechnung.verbund.KontorZeitenHandlers
import de.chc.rechnung.verbund.ZeitenMirror
import de.chc.rechnung.verbund.ZeitenMoved
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.ZeitenJson
import de.chc.rechnung.zeiten.ZeitenTransfer
import de.chc.verbund.KontorZeitenContract as C
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.time.LocalDate

private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

/** M #41.1/2: the Zeiten app's DAO calls run on Kontor's tables; hand-back once per batch, new ids, unknown links dropped. */
@RunWith(AndroidJUnit4::class)
class KontorZeitenHandlersTest {
    private fun call(method: String, arg: String?) = KontorZeitenHandlers.call(app, method, arg)
    private fun json(method: String, arg: String?) = JSONObject(C.json(call(method, arg))!!)
    private fun dao(op: String, f: JSONObject.() -> Unit = {}) = json(C.DAO, JSONObject().put("op", op).apply(f).toString())

    /** The database lives as long as the test process: each case starts empty. */
    @org.junit.Before fun empty() = runBlocking(kotlinx.coroutines.Dispatchers.IO) { app.database.clearAllTables() }

    @After fun reset() {
        ZeitenMoved.reset(app)
        ZeitenMirror.zeitenApp = { de.chc.verbund.Verbund.findSibling(it, de.chc.verbund.Verbund.ZEITEN_PACKAGES) }
        ZeitenMirror.openPart = { ctx, pkg -> ctx.contentResolver.openInputStream(de.chc.verbund.Verbund.providerUri(pkg).buildUpon().appendEncodedPath(de.chc.rechnung.zeiten.ZeitenHandoverContract.PATH_PART).build()) }
    }

    @Test fun daoCallsUseKontorTables() {
        val cid = runBlocking { app.database.customerDao().upsert(Customer(name = "TEST Anna")) }
        val pid = dao(C.PROJECT_UPSERT) { put("row", ZeitenJson.project(Project(name = "TEST Dach", customerId = cid))) }.getLong("ok")
        assertEquals("TEST Dach", runBlocking { app.database.projectDao().getById(pid)!!.name })
        // An update answers the same id (Room's @Upsert gives -1 there).
        assertEquals(pid, dao(C.PROJECT_UPSERT) { put("row", ZeitenJson.project(Project(id = pid, name = "TEST Dach neu", customerId = cid))) }.getLong("ok"))
        assertEquals(1, dao(C.PROJECTS_COUNT_FOR_CUSTOMER) { put("customerId", cid) }.getInt("ok"))
        val eid = dao(C.ENTRY_UPSERT) { put("row", ZeitenJson.entry(TimeEntry(projectId = pid, date = LocalDate.of(2026, 12, 2), minutes = 90, worker = "TEST Klaus"))) }.getLong("ok")
        assertEquals(listOf("TEST Klaus"), dao(C.RECENT_WORKERS).getJSONArray("ok").let { a -> (0 until a.length()).map { a.getString(it) } })
        assertEquals(90, ZeitenJson.entry(dao(C.ENTRY_BY_ID) { put("id", eid) }.getJSONObject("ok")).minutes)
        assertEquals(1, dao(C.ENTRIES_FOR_PROJECT) { put("projectId", pid) }.getJSONArray("ok").length())
        assertTrue(dao(C.PROJECT_BY_ID) { put("id", 999) }.isNull("ok"))
        assertEquals("unknown op → calm German error", true, dao("project.kaputt").has("error"))
        // A save Kontor cannot do (unknown customer, foreign key) answers a German message, it never crashes Kontor.
        assertTrue(dao(C.PROJECT_UPSERT) { put("row", ZeitenJson.project(Project(name = "TEST X", customerId = 4711))) }.has("error"))
        dao(C.ENTRY_DELETE) { put("id", eid) }; dao(C.PROJECT_DELETE) { put("id", pid) }
        assertNull(runBlocking { app.database.projectDao().getById(pid) })
    }

    @Test fun handbackImportsOnceWithNewIdsAndDropsUnknownLinks() {
        val cid = runBlocking { app.database.customerDao().upsert(Customer(name = "TEST Anna")) }
        runBlocking { app.database.projectDao().upsert(Project(id = 4, name = "Kontors eigenes Projekt", createdAt = 1L)) }
        val req = JSONObject().put("batchId", "zb-1").put("mode", "rows")
            .put("projects", JSONArray().put(ZeitenJson.project(Project(id = 4, name = "TEST Altbau", customerId = cid, offerId = 77)))
                .put(ZeitenJson.project(Project(id = 5, name = "TEST Fremd", customerId = 4711))))
            .put("entries", JSONArray().put(ZeitenJson.entry(TimeEntry(id = 9, projectId = 4, date = LocalDate.of(2026, 12, 2), minutes = 150, invoiceId = 88, productId = 66)))
                .put(ZeitenJson.entry(TimeEntry(id = 10, projectId = 5, date = LocalDate.of(2026, 12, 3), minutes = 60))))
        val r1 = json(C.HANDBACK, req.toString()).getJSONObject("ok")
        val r2 = json(C.HANDBACK, req.toString()).getJSONObject("ok")
        assertEquals(r1.toString(), r2.toString())
        assertEquals(2, r1.getInt("projects")); assertEquals(2, r1.getInt("entries")); assertEquals(210L, r1.getLong("minutes"))
        val projects = runBlocking { app.database.projectDao().getAll() }
        assertEquals("imported once", 1, projects.count { it.name == "TEST Altbau" })
        assertTrue("next to Kontor's own project 4", projects.any { it.id == 4L && it.name == "Kontors eigenes Projekt" })
        val altbau = projects.single { it.name == "TEST Altbau" }
        assertNotEquals(4L, altbau.id)
        assertEquals(cid, altbau.customerId)
        assertNull("offer 77 is not in Kontor", altbau.offerId)
        assertNull("customer 4711 is not in Kontor", projects.single { it.name == "TEST Fremd" }.customerId)
        val e = runBlocking { app.database.timeEntryDao().forProject(altbau.id) }.single()
        assertEquals(150, e.minutes); assertNull(e.invoiceId); assertNull(e.productId)
    }

    @Test fun handbackWithoutBatchIdIsRefused() {
        assertTrue(json(C.HANDBACK, "{}").has("error"))
    }

    /** Data from an earlier take-over: Kontor refreshes its copy once more from that app and becomes normal again. */
    @Test fun movedBackRefreshesCopyAndEndsTheMove() {
        // The Zeiten app's old database, as it is after a take-over plus one more hour recorded there.
        val zeitenDb = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).allowMainThreadQueries().build()
        runBlocking {
            val pid = zeitenDb.projectDao().upsert(Project(name = "TEST Altbau"))
            zeitenDb.timeEntryDao().upsert(TimeEntry(projectId = pid, date = LocalDate.of(2026, 12, 2), minutes = 150))
            zeitenDb.timeEntryDao().upsert(TimeEntry(projectId = pid, date = LocalDate.of(2026, 12, 4), minutes = 45))
        }
        ZeitenMoved.confirm(app, 4242L)
        val part = ByteArrayOutputStream().also { ZeitenTransfer.write(zeitenDb.openHelper.readableDatabase, it, tookOverAt = 4242L) }.toByteArray()
        ZeitenMirror.zeitenApp = { "de.chc.zeiten" }
        ZeitenMirror.openPart = { _, _ -> part.inputStream() }
        val other = json(C.HANDBACK, JSONObject().put("batchId", "zb-m0").put("mode", "moved").put("tookOverAt", 1L).toString())
        assertTrue("another take-over is refused", other.has("error"))
        val r = json(C.HANDBACK, JSONObject().put("batchId", "zb-m").put("mode", "moved").put("tookOverAt", 4242L).toString()).getJSONObject("ok")
        val s = ZeitenTransfer.Summary.fromJson(r)
        assertEquals(1, s.projects); assertEquals(2, s.entries); assertEquals(195L, s.minutes)
        assertEquals("the move is over: Kontor's Zeiten are normal again", 0L, ZeitenMoved.movedAt(app))
        // Retry with the same batch: the stored answer, no second refresh.
        ZeitenMirror.openPart = { _, _ -> error("must not be asked") }
        assertEquals(r.toString(), json(C.HANDBACK, JSONObject().put("batchId", "zb-m").put("mode", "moved").put("tookOverAt", 4242L).toString()).getJSONObject("ok").toString())
        zeitenDb.close()
    }
}
