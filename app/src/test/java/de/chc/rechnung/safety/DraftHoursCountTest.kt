package de.chc.rechnung.safety

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Customer
import de.chc.rechnung.verbund.KontorZeitenHandlers
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.verbund.KontorZeitenContract as C
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** 770: a draft from the Zeiten app is made with all its hours or not at all. */
@RunWith(AndroidJUnit4::class)
class DraftHoursCountTest {
    @Test fun missingHourMeansNoDraft(): Unit = runBlocking {
        val app = ApplicationProvider.getApplicationContext<RechnungApp>()
        de.chc.rechnung.round742.ensureTestTemplate(app.database)
        val cid = app.database.customerDao().upsert(Customer(name = "TEST Anna", city = "TEST-Dorf"))
        val pid = app.database.projectDao().upsert(Project(name = "TEST Baustelle", customerId = cid))
        val id = app.database.timeEntryDao().upsert(TimeEntry(projectId = pid, date = LocalDate.of(2026, 12, 2), minutes = 90, hourlyRateNet = 45.0))
        val line = C.Line(1, "TEST Arbeitszeit", "3", "Std.", "45.00", "STANDARD", null)
        // The second hour was deleted in the meantime.
        val result = KontorZeitenHandlers.draft(app, C.DraftRequest(pid, "TEST Baustelle", cid, "2026-12-02", "2026-12-02", 0, listOf(line), entryIds = listOf(id, id + 1)))
        assertEquals(false, result.ok)
        assertEquals(0, app.database.invoiceDao().getAll().size)
        assertNull(app.database.timeEntryDao().getById(id)!!.invoiceId)
    }
}
