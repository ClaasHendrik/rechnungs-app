/* One test per class: the app keeps database and settings store per process (forkEvery = 1 gives each class a fresh one). */
package de.chc.rechnung.levelb

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Customer
import de.chc.rechnung.domain.TaxAdvisorExport
import de.chc.rechnung.domain.backup.SupportExport
import de.chc.rechnung.einvoice.EInvoiceExport
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.util.zip.ZipFile

/** Level B item 2: internal notes – editable on finalised invoices, stamped, never copied, never exported. TEST data only. */
@RunWith(AndroidJUnit4::class)
class InternalNoteTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val NOTE = "TEST-INTERN Kunde zahlt immer spät"

    @Test fun internalNoteStaysInternal(): Unit = runBlocking {
        GuideSeed.base(app)
        val db = app.database
        val cust = GuideSeed.addCustomer(app, Customer(customerNumber = "10950", name = "TEST Notizkunde", street = "Testweg", houseNumber = "1", postalCode = "67471", city = "Elmstein"))
        val draft = GuideSeed.draft(app, cust)
        // On a draft: set, then a save from the (stale) editor keeps it.
        db.invoiceDao().setInternalNote(draft, NOTE)
        val stale = db.invoiceDao().getById(draft)!!.copy(internalNote = "")
        app.invoiceRepository.saveDraft(stale, db.invoiceLineItemDao().getAll().filter { it.invoiceId == draft })
        assertEquals(NOTE, db.invoiceDao().getById(draft)!!.internalNote)
        // Finalised: still editable, stamped.
        val id = app.invoiceRepository.finalize(draft, LocalDate.of(2026, 11, 3)).id
        db.invoiceDao().setInternalNote(id, NOTE + " (2)")
        db.invoiceDao().getById(id)!!.let { assertEquals(NOTE + " (2)", it.internalNote); assertEquals(2, it.internalNoteRev); assertTrue(it.internalNoteChangedBy.startsWith("android-")) }
        // Never copied.
        val copy = app.invoiceRepository.duplicateAsDraft(id)!!
        assertEquals("", db.invoiceDao().getById(copy)!!.internalNote)
        val storno = app.invoiceRepository.cancelWithStornoInvoice(id, LocalDate.of(2026, 11, 4))
        assertEquals("", db.invoiceDao().getById(storno)!!.internalNote)
        // Never in e-invoice XML or the tax-advisor export.
        assertFalse(EInvoiceExport.xmlFor(app, id)!!.xml.contains("TEST-INTERN"))
        val out = File(app.cacheDir, "tax.zip")
        TaxAdvisorExport.writeZip(app, TaxAdvisorExport.Period(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), "2026-11"), TaxAdvisorExport.Options(includePdfs = false), out) { null }
        ZipFile(out).use { z -> z.entries().toList().forEach { e -> assertFalse(e.name, z.getInputStream(e).readBytes().toString(Charsets.UTF_8).contains("TEST-INTERN")) } }
        // Offers and orders have the same note.
        val offer = app.offerRepository.saveDraft(app.offerRepository.newDraft(cust), emptyList())
        db.offerDao().setInternalNote(offer, NOTE)
        assertEquals(1, db.offerDao().getById(offer)!!.internalNoteRev)
        // The support copy drops it.
        val anon = File(app.cacheDir, "anon.db").apply { writeBytes(de.chc.rechnung.domain.backup.BackupService.collect(app).database.bytes()) }
        android.database.sqlite.SQLiteDatabase.openDatabase(anon.path, null, android.database.sqlite.SQLiteDatabase.OPEN_READWRITE).use { sdb ->
            SupportExport.anonymize(sdb)
            sdb.rawQuery("SELECT COUNT(*) FROM invoices WHERE internalNote <> ''", null).use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
        }
    }
}
