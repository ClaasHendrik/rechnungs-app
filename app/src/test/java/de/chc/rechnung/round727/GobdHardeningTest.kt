/* 727 "GoBD-Härtung" (external code review of build 726). TEST data only. One concern per class (forkEvery = 1). */
package de.chc.rechnung.round727

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.Payment
import de.chc.rechnung.domain.ExportLog
import de.chc.rechnung.domain.IssuedArchive
import de.chc.rechnung.domain.TaxAdvisorExport
import de.chc.rechnung.einvoice.EInvoiceExport
import de.chc.rechnung.einvoice.EInvoiceReader
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

/**
 * Robolectric's PdfDocument cannot write real files, so the archive gets a stand-in renderer: its bytes contain the
 * current template geometry, so a template change would show up in a re-rendered PDF (the real renderer runs on a device).
 */
private fun fakePdfRenderer() {
    IssuedArchive.pdfRenderer = { a, id ->
        val (template, data) = de.chc.rechnung.print.InvoiceRenderDataLoader.load(a, id)!!
        EInvoiceExport.Result(data, "%PDF-TEST ${data.invoiceNumberOrDraftLabel} start=${template.lineItemsStartYMm}".toByteArray(), false)
    }
}

private suspend fun issued(number: String = "10970", date: LocalDate = LocalDate.of(2026, 12, 3)): Long {
    fakePdfRenderer()
    GuideSeed.base(app)
    val cust = GuideSeed.addCustomer(app, Customer(customerNumber = number, name = "TEST GoBD $number", street = "Testweg", houseNumber = "1", postalCode = "67471", city = "Elmstein"))
    return app.invoiceRepository.finalize(GuideSeed.draft(app, cust), date).id
}

private fun rejected(what: String, block: () -> Unit) {
    try { block(); fail("$what should have been rejected") } catch (e: Exception) {
        assertTrue("$what: ${e.message}", generateSequence<Throwable>(e) { it.cause }.any { it.message.orEmpty().contains("GoBD") })
    }
}

/** H5: the database itself rejects changes to an issued invoice, its lines and payments. */
@RunWith(AndroidJUnit4::class) @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class GobdTriggersTest {
    @Test fun issuedInvoiceIsFrozenInTheDatabase(): Unit = runBlocking {
        val id = issued()
        val db = app.database
        val inv = db.invoiceDao().getById(id)!!
        val sql = db.openHelper.writableDatabase
        rejected("changing the number") { runBlocking { db.invoiceDao().upsert(inv.copy(invoiceNumber = "2026-999")) } }
        rejected("changing the notes by raw SQL") { sql.execSQL("UPDATE invoices SET notes = 'x' WHERE id = $id") }
        rejected("back to draft") { sql.execSQL("UPDATE invoices SET status = 'DRAFT' WHERE id = $id") }
        rejected("deleting the invoice") { runBlocking { db.invoiceDao().delete(inv) } }
        rejected("changing a line") { sql.execSQL("UPDATE invoice_line_items SET unitPriceNet = 1 WHERE invoiceId = $id") }
        rejected("adding a line") { sql.execSQL("INSERT INTO invoice_line_items (invoiceId, position, description, quantity, unit, unitPriceNet, taxRateType, attributeValuesJson) VALUES ($id, 9, 'x', 1, 'Stück', 1, 'REDUCED', '{}')") }
        rejected("deleting lines") { runBlocking { db.invoiceLineItemDao().deleteForInvoice(id) } }
        // The archive hashes are write-once.
        rejected("changing the archive hash") { sql.execSQL("UPDATE invoices SET issuedPdfSha256 = 'x' WHERE id = $id") }

        // A draft made before the product is deleted below: drafts stay fully editable and deletable.
        val draft = GuideSeed.draft(app, inv.customerId)

        // Allowed: internal note, product deleted (line keeps its text, reference set to NULL), Storno.
        db.invoiceDao().setInternalNote(id, "TEST intern")
        val productId = db.invoiceLineItemDao().getForInvoice(id).first().sourceProductId!!
        db.productDao().delete(db.productDao().getById(productId)!!)
        assertNull(db.invoiceLineItemDao().getForInvoice(id).first().sourceProductId)
        val storno = app.invoiceRepository.cancelWithStornoInvoice(id, LocalDate.of(2026, 12, 4))
        assertEquals(InvoiceStatus.CANCELLED, db.invoiceDao().getById(id)!!.status)
        assertEquals(InvoiceStatus.CANCELLED, db.invoiceDao().getById(storno)!!.status)
        assertTrue(db.invoiceLineItemDao().getForInvoice(storno).all { it.quantity < 0 })
        rejected("re-opening a cancelled invoice") { sql.execSQL("UPDATE invoices SET status = 'FINALIZED' WHERE id = $id") }

        app.invoiceRepository.saveDraft(db.invoiceDao().getById(draft)!!.copy(notes = "TEST geändert"), db.invoiceLineItemDao().getForInvoice(draft))
        app.invoiceRepository.deleteDraft(db.invoiceDao().getById(draft)!!)
        assertNull(db.invoiceDao().getById(draft))
    }

    /** Review M1: a trigger that is not ours (e.g. from a tampered backup) is gone after the next open. */
    @Test fun foreignTriggersAreDropped(): Unit = runBlocking {
        GuideSeed.base(app)
        val sql = app.database.openHelper.writableDatabase
        sql.execSQL("CREATE TRIGGER evil AFTER INSERT ON customers BEGIN UPDATE customers SET notes = 'x'; END")
        de.chc.rechnung.data.AppDatabase.closeAndReset()
        app.database.openHelper.writableDatabase.query("SELECT COUNT(*) FROM sqlite_master WHERE type = 'trigger' AND name = 'evil'").use { c ->
            c.moveToFirst(); assertEquals(0, c.getInt(0))
        }
        app.database.openHelper.writableDatabase.query("SELECT COUNT(*) FROM sqlite_master WHERE type = 'trigger' AND name LIKE 'gobd_%'").use { c ->
            c.moveToFirst(); assertEquals(7, c.getInt(0))
        }
    }
}

/** H2: payments are reversed, never deleted. */
@RunWith(AndroidJUnit4::class) @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class PaymentReversalTest {
    @Test fun reversalKeepsBothEntries(): Unit = runBlocking {
        val id = issued("10971")
        val repo = app.invoiceRepository
        repo.addPayment(id, 50.0, LocalDate.of(2026, 12, 5), "TEST bar")
        val p = app.database.paymentDao().getForInvoice(id).single()
        rejected("deleting a payment") { runBlocking { app.database.paymentDao().delete(p) } }
        repo.reversePayment(p, "doppelt erfasst", LocalDate.of(2026, 12, 6))
        val all = app.database.paymentDao().getForInvoice(id)
        assertEquals(2, all.size)
        val rev = all.single { it.reversesPaymentId == p.id }
        assertEquals(-50.0, rev.amount, 0.0)
        assertTrue(rev.note, rev.note.contains("doppelt erfasst"))
        assertEquals(0.0, all.sumOf { it.amount }, 0.0)
        // No second reversal, no reversal of the reversal.
        assertTrue(runCatching { repo.reversePayment(p, "nochmal") }.isFailure)
        assertTrue(runCatching { repo.reversePayment(rev, "zurück") }.isFailure)
        // Logged.
        assertTrue(ExportLog.entries(app).any { it.action == "Zahlung storniert" && it.detail.contains("doppelt erfasst") })
        assertTrue(ExportLog.entries(app).any { it.action == "Rechnung abgeschlossen" })
        // Both appear in the tax-advisor payments list.
        val bundles = TaxAdvisorExport.loadAll(app)
        val csv = TaxAdvisorExport.paymentsCsv(bundles, TaxAdvisorExport.Period(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), "2026-12"))
        assertTrue(csv, csv.contains("-50,00"))
    }
}

/** H1: the issued PDF/XML are archived once and served unchanged, whatever happens to the template later. */
@RunWith(AndroidJUnit4::class) @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class IssuedArchiveTest {
    @Test fun reprintComesFromTheArchive(): Unit = runBlocking {
        val id = issued("10972")
        val inv = app.database.invoiceDao().getById(id)!!
        assertNotNull(inv.issuedPdfSha256)
        assertNotNull(inv.issuedXmlSha256)
        val archived = IssuedArchive.pdfFile(app, id).readBytes()
        assertEquals(inv.issuedPdfSha256, ExportLog.sha256(archived))
        assertTrue(ExportLog.entries(app).any { it.action == "Rechnung archiviert" && it.detail.contains(inv.invoiceNumber!!) })

        // The template changes – the issued invoice does not.
        val tpl = app.database.invoiceTemplateDao().getById(inv.templateId)!!
        app.database.invoiceTemplateDao().upsert(tpl.copy(lineItemsStartYMm = tpl.lineItemsStartYMm + 40f))
        val served = EInvoiceExport.pdfFor(app, id)!!
        assertArrayEquals(archived, served.bytes)
        assertNull(served.archiveProblem)
        assertEquals(String(IssuedArchive.xmlFile(app, id).readBytes()), EInvoiceExport.xmlFor(app, id)!!.xml)

        // An altered archive file is noticed, not served.
        IssuedArchive.pdfFile(app, id).writeBytes(archived.copyOf(archived.size - 10))
        assertNotNull(EInvoiceExport.pdfFor(app, id)!!.archiveProblem)
        assertTrue(ExportLog.entries(app).any { it.action == "Archivkopie fehlt" })

        // A Stornorechnung is archived too.
        val storno = app.invoiceRepository.cancelWithStornoInvoice(id, LocalDate.of(2026, 12, 8))
        assertNotNull(app.database.invoiceDao().getById(storno)!!.issuedPdfSha256)

        // Invoices issued before 727 (no hash) are archived later.
        val legacy = issued("10973")
        app.database.openHelper.writableDatabase.execSQL("DROP TRIGGER gobd_invoice_update")
        app.database.openHelper.writableDatabase.execSQL("UPDATE invoices SET issuedPdfSha256 = NULL, issuedXmlSha256 = NULL WHERE id = $legacy")
        de.chc.rechnung.data.GobdGuards.create(app.database.openHelper.writableDatabase)
        IssuedArchive.pdfFile(app, legacy).delete()
        IssuedArchive.archiveMissing(app)
        assertNotNull(app.database.invoiceDao().getById(legacy)!!.issuedPdfSha256)
        assertTrue(ExportLog.entries(app).any { it.action == "Rechnung nachträglich archiviert" })
        // The archive is part of a backup.
        val contents = de.chc.rechnung.domain.backup.BackupService.collect(app)
        assertTrue(contents.files.keys.toString(), contents.files.keys.any { it == "issued/$id.pdf" })
    }
}

/** H3: one cancellation rule – original in its own period, Storno negative in its period (Storno across the year end). */
@RunWith(AndroidJUnit4::class) @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class StornoAcrossYearsTest {
    @Test fun reportedPeriodStaysUnchanged(): Unit = runBlocking {
        val id = issued("10974", LocalDate.of(2026, 12, 15))
        val dec = TaxAdvisorExport.Period(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), "2026-12")
        val jan = TaxAdvisorExport.Period(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 31), "2027-01")
        val settings = app.settingsRepository.settingsFlow.first()
        fun gross(csv: String) = csv.lines().first { it.startsWith("Brutto gesamt") }.substringAfter(";").trim()
        fun summary(p: TaxAdvisorExport.Period) = runBlocking {
            val all = TaxAdvisorExport.loadAll(app)
            val (chosen, excluded) = TaxAdvisorExport.select(all, p, TaxAdvisorExport.Options())
            TaxAdvisorExport.summaryCsv(chosen, all, p, settings, excluded)
        }
        val before = gross(summary(dec))
        app.invoiceRepository.cancelWithStornoInvoice(id, LocalDate.of(2027, 1, 10))
        assertEquals("December must not change after a January Storno", before, gross(summary(dec)))
        assertEquals("-$before", gross(summary(jan)))
        assertTrue(summary(jan).contains("Stornorechnungen (negativ mitgezählt);1"))
    }
}

/** H4: an unreadable backup password never leads to an unencrypted copy on the target. */
@RunWith(AndroidJUnit4::class) @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class BackupFailClosedTest {
    @Test fun unreadablePasswordStopsTheTarget(): Unit = runBlocking {
        GuideSeed.base(app)
        val config = de.chc.rechnung.domain.backup.BackupConfig(app)
        config.password = "TEST-Passwort-123"
        assertFalse(config.passwordUnreadable)
        // Simulate a lost Keystore key: the stored value can no longer be decrypted.
        app.getSharedPreferences(de.chc.rechnung.domain.backup.BackupConfig.PREFS_NAME, 0).edit().putString("password_enc", "AAAAAAAAAAAAAAAAAAAAAAAAAAAA").commit()
        assertTrue(config.passwordUnreadable)
        val r = de.chc.rechnung.domain.backup.BackupService.run(app, force = true)
        assertTrue(r.toString(), r is de.chc.rechnung.domain.backup.BackupService.RunResult.Failed)
        assertTrue((r as de.chc.rechnung.domain.backup.BackupService.RunResult.Failed).message.contains("Lokale Kopie"))
        assertTrue(ExportLog.entries(app).any { it.action == "Datensicherung angehalten" })
    }
}

/** M2: the number series stays on the device when another device's backup is restored. */
@RunWith(AndroidJUnit4::class) @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class RestoreKeepsSeriesTest {
    @Test fun seriesIsDeviceOnly(): Unit = runBlocking {
        GuideSeed.base(app)
        val repo = app.settingsRepository
        repo.setNumberSeries("")
        val mainBackup = de.chc.rechnung.domain.backup.BackupService.collect(app) // "main device" state
        repo.setNumberSeries("B")
        de.chc.rechnung.domain.backup.BackupService.restore(app, mainBackup)
        assertEquals("B", repo.settingsFlow.first().numberSeriesCode)
        assertTrue(ExportLog.entries(app).any { it.action == "Nummernkreis beibehalten" })
    }
}

/** M5: DOCTYPE / ENTITY declarations are refused before parsing. */
@RunWith(AndroidJUnit4::class) @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class DoctypeRejectedTest {
    @Test fun billionLaughsIsRefused() {
        val xml = """<?xml version="1.0"?><!DOCTYPE lolz [<!ENTITY lol "lol"><!ENTITY lol2 "&lol;&lol;">]>
            <rsm:CrossIndustryInvoice xmlns:rsm="urn:un:unece:uncefact:data:standard:CrossIndustryInvoice:100">&lol2;</rsm:CrossIndustryInvoice>""".toByteArray()
        assertTrue(EInvoiceReader.hasDoctype(xml))
        val e = runCatching { EInvoiceReader.read(xml) }.exceptionOrNull()
        assertTrue(e.toString(), e is EInvoiceReader.NotAnEInvoice && e.message!!.contains("DOCTYPE"))
        assertFalse(EInvoiceReader.hasDoctype("<?xml version=\"1.0\"?><Invoice/>".toByteArray()))
    }
}

/** H5: cutting off the end of the export log is noticed. */
@RunWith(AndroidJUnit4::class) @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class ExportLogTailTest {
    @Test fun truncationIsDetected() {
        ExportLog.record(app, "TEST eins", "a")
        ExportLog.record(app, "TEST zwei", "b")
        assertFalse(ExportLog.missingTail(app))
        val f = ExportLog.file(app)
        f.writeText(f.readLines().first() + "\n")
        assertNull(ExportLog.verify(app)) // the remaining chain is still consistent ...
        assertTrue(ExportLog.missingTail(app)) // ... but the cut is noticed
    }
}

/** M9: an invoice made from an order carries the delivery day as date of supply. */
@RunWith(AndroidJUnit4::class) @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class PerformanceDateFromOrderTest {
    @Test fun deliveryDayBecomesPerformanceDate(): Unit = runBlocking {
        GuideSeed.base(app)
        val cust = GuideSeed.addCustomer(app, Customer(customerNumber = "10975", name = "TEST Lieferkunde", street = "Testweg", houseNumber = "2", postalCode = "67471", city = "Elmstein"))
        val tpl = app.database.invoiceTemplateDao().getDefault() ?: app.database.invoiceTemplateDao().observeAll().first().first()
        val order = de.chc.rechnung.data.Order(customerId = cust, geliefertAt = LocalDate.of(2026, 12, 1))
        val draftId = de.chc.rechnung.domain.InvoiceFromOrderCreator(app.invoiceRepository).create(order, emptyList(), app.database.customerDao().getById(cust)!!, tpl.id)
        assertEquals(LocalDate.of(2026, 12, 1), app.database.invoiceDao().getById(draftId)!!.performanceDate)
    }
}
