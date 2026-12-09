/* One test per class: the app keeps database and settings store per process (forkEvery = 1 gives each class a fresh one). */
package de.chc.rechnung.levelb

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.Belege
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.domain.TaxAdvisorExport
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.util.zip.ZipFile

/** Level B item 3: receipts lock after the tax-advisor export; changes become documented corrections. TEST data only. */
@RunWith(AndroidJUnit4::class)
class ReceiptLockTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val period = TaxAdvisorExport.Period(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), "2026-11")

    private suspend fun export(): File = File(app.cacheDir, "tax.zip").also {
        TaxAdvisorExport.writeZip(app, period, TaxAdvisorExport.Options(includePdfs = false), it) { null }
    }

    @Test fun exportedReceiptNeedsReasonAndCannotBeDeleted(): Unit = runBlocking {
        GuideSeed.base(app)
        val dao = app.database.expenseDao()
        val id = Belege.saveExpense(app, Expense(date = LocalDate.of(2026, 11, 5), supplier = "TEST Tankstelle", gross = 80.5, category = "FUEL"), null)
        // Before export: free to change, nothing logged.
        Belege.saveExpense(app, dao.getById(id)!!.copy(gross = 81.0), null)
        assertNull(dao.getById(id)!!.exportedAt)
        export()
        val e = dao.getById(id)!!
        assertNotNull(e.exportedAt)
        // Note only: no reason needed.
        Belege.saveExpense(app, e.copy(note = "TEST Notiz"), null)
        // Booking field without reason: refused, with the change listed.
        try { Belege.saveExpense(app, dao.getById(id)!!.copy(gross = 18.0), null); fail() } catch (r: Belege.ReasonRequired) {
            assertEquals(listOf("gross"), r.changes.map { it.field })
        }
        assertEquals(81.0, dao.getById(id)!!.gross, 0.0)
        // With reason: saved and logged; a stale copy cannot clear the export mark.
        Belege.saveExpense(app, dao.getById(id)!!.copy(gross = 18.0, exportedAt = null), null, "TEST Zahlendreher")
        assertEquals(18.0, dao.getById(id)!!.gross, 0.0)
        assertNotNull(dao.getById(id)!!.exportedAt)
        val c = dao.corrections(id).single()
        assertEquals("81,00 €", c.oldValue); assertEquals("18,00 €", c.newValue); assertEquals("TEST Zahlendreher", c.reason)
        // Delete refused; practice-data delete still works.
        try { Belege.deleteExpense(app, id); fail() } catch (_: Belege.Locked) {}
        // The next export tells the tax advisor what changed.
        ZipFile(export()).use { z ->
            val csv = z.getInputStream(z.getEntry("Belege_Korrekturen.csv")).readBytes().toString(Charsets.UTF_8)
            assertTrue(csv, csv.contains("Betrag;81,00 €;18,00 €;TEST Zahlendreher"))
        }
        Belege.deleteExpense(app, id, force = true)
        assertNull(dao.getById(id)); assertTrue(dao.corrections(id).isEmpty())
    }
}
