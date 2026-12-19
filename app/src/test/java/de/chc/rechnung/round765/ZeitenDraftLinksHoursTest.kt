package de.chc.rechnung.round765

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.verbund.KontorVerbundProvider
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.ZeitenDaoCalls
import de.chc.verbund.KontorZeitenContract as C
import de.chc.verbund.Verbund
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import java.time.LocalDate

/**
 * Claas 19.12.2026 (only complete records are stored), Kontor's side: the Zeiten app's draft invoice links its hours
 * in the same step, a refused draft links none; a crew entry (upsertAll) is stored for everyone in one call.
 */
@RunWith(AndroidJUnit4::class)
class ZeitenDraftLinksHoursTest {
    @Test fun draftAndHoursInOneStep() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<RechnungApp>()
        de.chc.rechnung.round742.ensureTestTemplate(app.database)
        val cid = app.database.customerDao().upsert(de.chc.rechnung.data.Customer(name = "TEST Anna", city = "TEST-Dorf"))
        val pid = app.database.projectDao().upsert(Project(name = "TEST Baustelle", customerId = cid))

        // Crew entry over the DAO call: one call, all rows.
        val row = { w: String -> de.chc.rechnung.zeiten.ZeitenJson.entry(TimeEntry(projectId = pid, date = LocalDate.of(2026, 12, 2), minutes = 90, worker = w, hourlyRateNet = 45.0)) }
        val answer = ZeitenDaoCalls.run(app.database.projectDao(), app.database.timeEntryDao(),
            JSONObject().put("op", C.ENTRIES_UPSERT_ALL).put("rows", JSONArray(listOf(row("TEST Ali"), row("TEST Bea")))))
        val ids = answer.getJSONArray("ok").let { a -> (0 until a.length()).map { a.getLong(it) } }
        assertEquals(2, ids.size)
        assertEquals(setOf("TEST Ali", "TEST Bea"), app.database.timeEntryDao().forProject(pid).map { it.worker }.toSet())

        val p = Robolectric.setupContentProvider(KontorVerbundProvider::class.java, Verbund.authority(app.packageName))
        val line = C.Line(1, "TEST Arbeitszeit", "3", "Std.", "45.00", "STANDARD", null)
        // Refused (bad line): no draft, no hours billed.
        val bad = C.draftResult(C.json(p.call(C.DRAFT_FROM_PROJECT, C.draftRequestJson(
            C.DraftRequest(pid, "TEST Baustelle", cid, "2026-12-02", "2026-12-02", 0, listOf(line.copy(quantity = "0")), entryIds = ids)), null)))
        assertEquals(false, bad.ok)
        assertTrue(app.database.timeEntryDao().forProject(pid).all { it.invoiceId == null })
        // Accepted: the draft and its hours together.
        val ok = C.draftResult(C.json(p.call(C.DRAFT_FROM_PROJECT, C.draftRequestJson(
            C.DraftRequest(pid, "TEST Baustelle", cid, "2026-12-02", "2026-12-02", 0, listOf(line), entryIds = ids)), null)))
        assertTrue(ok.error ?: "", ok.ok)
        assertEquals(listOf(ok.invoiceId, ok.invoiceId), app.database.timeEntryDao().forProject(pid).map { it.invoiceId })
    }
}
