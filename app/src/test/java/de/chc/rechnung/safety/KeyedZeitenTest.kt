package de.chc.rechnung.safety

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Customer
import de.chc.rechnung.verbund.KontorZeitenHandlers
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.ZeitenJson
import de.chc.verbund.KontorZeitenContract as C
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** 770: a repeated save of hours, or a repeated invoice draft from them, creates nothing new. */
@RunWith(AndroidJUnit4::class)
class KeyedZeitenTest {
    @Test fun oneKeyOneRecord(): Unit = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Context>() as RechnungApp
        de.chc.rechnung.round742.ensureTestTemplate(app.database)
        val cid = app.database.customerDao().upsert(Customer(name = "TEST Anna", city = "TEST-Dorf"))
        val pid = app.database.projectDao().upsert(Project(name = "TEST Baustelle", customerId = cid))
        val entry = ZeitenJson.entry(TimeEntry(projectId = pid, date = LocalDate.of(2026, 12, 2), minutes = 60, hourlyRateNet = 45.0))
        val crew = JSONObject().put("op", C.ENTRIES_UPSERT_ALL).put("rows", JSONArray().put(entry)).toString()
        fun send(method: String, arg: String, key: String?) = C.json(KontorZeitenHandlers.call(app, method, arg, key?.let { k -> android.os.Bundle().apply { putString(de.chc.verbund.PendingRequests.EXTRA, k) } }))
        suspend fun hours() = app.database.timeEntryDao().getAll()

        val first = send(C.DAO, crew, "TEST-a")
        assertEquals(first, send(C.DAO, crew, "TEST-a"))
        assertEquals(1, hours().size)
        send(C.DAO, crew, "TEST-b"); send(C.DAO, crew, null); send(C.DAO, crew, null)
        assertEquals(4, hours().size)

        val ids = hours().map { it.id }
        val draft = C.draftRequestJson(C.DraftRequest(pid, "TEST Baustelle", cid, "2026-12-02", "2026-12-02", 0,
            listOf(C.Line(1, "TEST Arbeitszeit", "4", "Std.", "45.00", "STANDARD", null)), entryIds = ids))
        val made = send(C.DRAFT_FROM_PROJECT, draft, "TEST-d")
        assertEquals("the answer got lost, the same request again", made, send(C.DRAFT_FROM_PROJECT, draft, "TEST-d"))
        assertEquals(1, app.database.invoiceDao().getAll().size)
    }
}
