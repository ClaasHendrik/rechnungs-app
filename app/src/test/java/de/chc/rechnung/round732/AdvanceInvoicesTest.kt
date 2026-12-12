/* 732: Abschlags- und Schlussrechnungen. TEST data only. One concern per class (shared DB singleton). */
package de.chc.rechnung.round732

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceKind
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.Offer
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.AdvanceInvoices
import de.chc.rechnung.domain.IssuedArchive
import de.chc.rechnung.domain.TaxCalculator
import de.chc.rechnung.einvoice.EInvoiceExport
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.print.InvoicePdfRenderer
import de.chc.rechnung.print.InvoiceRenderDataLoader
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.math.BigDecimal
import java.time.LocalDate

private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
private val day = LocalDate.of(2027, 3, 1)

private suspend fun setup(ku: Boolean): Long {
    IssuedArchive.pdfRenderer = { a, id -> EInvoiceExport.Result(InvoiceRenderDataLoader.load(a, id)!!.second, "%PDF-TEST".toByteArray(), false) }
    GuideSeed.base(app)
    val s = app.settingsRepository
    s.save(s.settingsFlow.first().copy(isKleinunternehmer = ku, vatId = if (ku) s.settingsFlow.first().vatId else "DE123456789"))
    return GuideSeed.addCustomer(app, Customer(customerNumber = "10732", name = "TEST Bauherr Muster", street = "Testweg", houseNumber = "1", postalCode = "67471", city = "Elmstein"))
}

private suspend fun template() = app.database.invoiceTemplateDao().getDefault() ?: app.database.invoiceTemplateDao().observeAll().first().first()

private fun line(desc: String, net: Double, rate: TaxRateType = TaxRateType.STANDARD) =
    InvoiceLineItem(invoiceId = 0, position = 0, description = desc, quantity = 1.0, unit = "pauschal", unitPriceNet = net, taxRateType = rate)

private suspend fun draft(c: Long, kind: InvoiceKind, lines: List<InvoiceLineItem>, groupId: Long? = null, label: String = "TEST Badsanierung", discount: Int = 0): Long =
    app.invoiceRepository.saveDraft(
        Invoice(customerId = c, templateId = template().id, kleinunternehmerAtIssue = true, invoiceKind = kind, advanceGroupId = groupId,
            advanceLabel = if (kind == InvoiceKind.NORMAL) "" else label, discountPercent = discount, performanceDate = day),
        lines.mapIndexed { i, l -> l.copy(position = i) }
    )

private suspend fun issue(id: Long) = app.invoiceRepository.finalize(id, day)

/** Expects finalize() to refuse with [part]; the draft is deleted afterwards unless [keep]. */
private suspend fun refused(id: Long, part: String, keep: Boolean = false) {
    try { issue(id); fail("must refuse: $part") } catch (e: IllegalStateException) { assertTrue(e.message, e.message!!.contains(part)) }
    if (!keep) app.invoiceRepository.deleteDraft(app.database.invoiceDao().getById(id)!!)
}

/** Currency text with a plain space (NumberFormat uses a no-break space before „€“). */
private fun String.plain() = replace('\u00a0', ' ').replace('\u202f', ' ')

/** Partial invoices of one job are numbered 1, 2, 3; a cancelled one keeps its number and is not reused. */
@RunWith(AndroidJUnit4::class)
class AdvanceNumberingTest {
    @Test fun numbers(): Unit = runBlocking {
        val c = setup(ku = true)
        val p1 = issue(draft(c, InvoiceKind.PARTIAL, listOf(line("Abschlag Rohbau", 1000.0))))
        assertEquals(1, p1.partialNo); assertEquals(p1.id, p1.advanceGroupId)
        val p2 = issue(draft(c, InvoiceKind.PARTIAL, listOf(line("Abschlag Fliesen", 500.0)), groupId = p1.id))
        assertEquals(2, p2.partialNo)
        app.invoiceRepository.cancelWithStornoInvoice(p2.id, day)
        val p3 = issue(draft(c, InvoiceKind.PARTIAL, listOf(line("Abschlag Fliesen neu", 600.0)), groupId = p1.id))
        assertEquals(3, p3.partialNo)
        // The storno invoice itself is a normal document, not part of the job.
        val job = AdvanceInvoices.job(app.database, c, p1.id)!!
        assertEquals(listOf(1, 2, 3), job.issued.map { it.partialNo })
        assertEquals("TEST Badsanierung", job.label)
        // Title and file name.
        val (_, data) = InvoiceRenderDataLoader.load(app, p3.id)!!
        assertEquals("3. Abschlagsrechnung", data.title)
        assertTrue(data.fileBaseName, data.fileBaseName.startsWith("Abschlagsrechnung_"))
        // A second, independent job of the same customer starts at 1 again.
        val other = issue(draft(c, InvoiceKind.PARTIAL, listOf(line("Abschlag Carport", 300.0)), label = "TEST Carport"))
        assertEquals(1, other.partialNo)
        assertEquals(2, AdvanceInvoices.jobsFor(app.database, c).size)
    }
}

/** The final invoice deducts every issued, not cancelled partial invoice, per tax rate, with net and VAT. */
@RunWith(AndroidJUnit4::class)
class AdvanceFinalDeductsTest {
    @Test fun deducts(): Unit = runBlocking {
        val c = setup(ku = false)
        val p1 = issue(draft(c, InvoiceKind.PARTIAL, listOf(line("Abschlag 1", 1000.0))))
        val p2 = issue(draft(c, InvoiceKind.PARTIAL, listOf(line("Abschlag 2a", 400.0), line("Abschlag 2b", 100.0, TaxRateType.REDUCED)), groupId = p1.id))
        val cancelled = issue(draft(c, InvoiceKind.PARTIAL, listOf(line("Abschlag falsch", 999.0)), groupId = p1.id))
        app.invoiceRepository.cancelWithStornoInvoice(cancelled.id, day)

        val job = AdvanceInvoices.job(app.database, c, p1.id)!!
        val ded = AdvanceInvoices.deductionLines(app.database, job, 2)
        assertEquals(3, ded.size)
        assertEquals(listOf(p1.id, p2.id, p2.id), ded.map { it.deductsInvoiceId })
        assertEquals(listOf(-1000.0, -400.0, -100.0), ded.map { it.unitPriceNet * it.quantity })
        assertEquals(listOf(2, 3, 4), ded.map { it.position })
        assertTrue(ded[0].description, ded[0].description.startsWith("abzüglich 1. Abschlagsrechnung ${p1.invoiceNumber} vom 01.03.2027"))
        assertTrue(ded[0].description, ded[0].description.plain().contains("netto 1.000,00 €, darin USt 19 %: 190,00 €"))
        assertTrue(ded[2].description, ded[2].description.plain().contains("darin USt 7 %: 7,00 €"))

        val all = listOf(line("Badsanierung gesamt", 3000.0), line("Material ermäßigt", 200.0, TaxRateType.REDUCED))
        val fin = issue(draft(c, InvoiceKind.FINAL, all + ded, groupId = p1.id))
        val t = TaxCalculator.totalsFor(fin, app.database.invoiceLineItemDao().getForInvoice(fin.id))
        // 3000 − 1000 − 400 = 1600 @19 % ; 200 − 100 = 100 @7 % → 1700 net, 304 + 7 VAT.
        assertEquals(0, BigDecimal("1700.00").compareTo(t.netSubtotal))
        assertEquals(0, BigDecimal("311.00").compareTo(t.taxTotal))
        assertEquals("Schlussrechnung", InvoiceRenderDataLoader.load(app, fin.id)!!.second.title)
        assertTrue(AdvanceInvoices.job(app.database, c, p1.id)!!.settled)
        // A settled job takes no further partial invoice.
        refused(draft(c, InvoiceKind.PARTIAL, listOf(line("zu spät", 10.0)), groupId = p1.id), "schon eine Schlussrechnung")
    }
}

/** What finalize() refuses for partial and final invoices. */
@RunWith(AndroidJUnit4::class)
class AdvanceRefusalsTest {
    @Test fun refusals(): Unit = runBlocking {
        val c = setup(ku = true)
        refused(draft(c, InvoiceKind.PARTIAL, listOf(line("ohne Vorhaben", 100.0)), label = " "), "Vorhaben benennen")
        val p1 = issue(draft(c, InvoiceKind.PARTIAL, listOf(line("Abschlag 1", 1000.0))))
        val job = AdvanceInvoices.job(app.database, c, p1.id)!!
        val ded = AdvanceInvoices.deductionLines(app.database, job, 1)
        // Under § 19 no VAT detail is printed.
        assertEquals("abzüglich 1. Abschlagsrechnung ${p1.invoiceNumber} vom 01.03.2027", ded.single().description)

        refused(draft(c, InvoiceKind.FINAL, listOf(line("gesamt", 2000.0))), "Vorhaben wählen")
        refused(draft(c, InvoiceKind.FINAL, listOf(line("gesamt", 2000.0)), groupId = p1.id), "passen nicht mehr")
        refused(draft(c, InvoiceKind.FINAL, listOf(line("gesamt", 2000.0)) + ded, groupId = p1.id, discount = 5), "Rabatt")
        refused(draft(c, InvoiceKind.FINAL, listOf(line("gesamt", 500.0)) + ded, groupId = p1.id), "höher als die Gesamtleistung")
        refused(draft(c, InvoiceKind.NORMAL, listOf(line("gesamt", 2000.0)) + ded), "nur in einer Schlussrechnung")
        refused(draft(c, InvoiceKind.PARTIAL, listOf(line("x", 2000.0)) + ded, groupId = p1.id), "keine Abschläge abziehen")

        // An open draft partial invoice blocks the final invoice …
        val openDraft = draft(c, InvoiceKind.PARTIAL, listOf(line("Abschlag 2", 300.0)), groupId = p1.id)
        val fin = draft(c, InvoiceKind.FINAL, listOf(line("gesamt", 2000.0)) + ded, groupId = p1.id)
        refused(fin, "Entwurf einer Abschlagsrechnung", keep = true)
        // … and once it is issued, the old deductions are stale until recalculated.
        issue(openDraft)
        refused(fin, "passen nicht mehr")
        val ded2 = AdvanceInvoices.deductionLines(app.database, AdvanceInvoices.job(app.database, c, p1.id)!!, 1)
        val ok = issue(draft(c, InvoiceKind.FINAL, listOf(line("gesamt", 2000.0)) + ded2, groupId = p1.id))
        assertEquals(InvoiceStatus.FINALIZED, ok.status)
    }
}

/** Duplicating keeps a partial invoice in its job (without number); a final invoice becomes a normal draft without deductions. */
@RunWith(AndroidJUnit4::class)
class AdvanceDuplicateStornoTest {
    @Test fun duplicates(): Unit = runBlocking {
        val c = setup(ku = true)
        val p1 = issue(draft(c, InvoiceKind.PARTIAL, listOf(line("Abschlag 1", 1000.0))))
        val dup = app.database.invoiceDao().getById(app.invoiceRepository.duplicateAsDraft(p1.id, day)!!)!!
        assertEquals(InvoiceKind.PARTIAL, dup.invoiceKind); assertEquals(p1.id, dup.advanceGroupId); assertNull(dup.partialNo)
        app.invoiceRepository.deleteDraft(dup)

        val ded = AdvanceInvoices.deductionLines(app.database, AdvanceInvoices.job(app.database, c, p1.id)!!, 1)
        val fin = issue(draft(c, InvoiceKind.FINAL, listOf(line("gesamt", 2000.0)) + ded, groupId = p1.id))
        val copy = app.database.invoiceDao().getById(app.invoiceRepository.duplicateAsDraft(fin.id, day)!!)!!
        assertEquals(InvoiceKind.NORMAL, copy.invoiceKind)
        assertTrue(app.database.invoiceLineItemDao().getForInvoice(copy.id).none { it.deductsInvoiceId != null })

        val storno = app.database.invoiceDao().getById(app.invoiceRepository.cancelWithStornoInvoice(fin.id, day))!!
        assertEquals(InvoiceKind.NORMAL, storno.invoiceKind); assertNull(storno.partialNo)
        // After the final invoice is cancelled, the job is open again.
        assertTrue(!AdvanceInvoices.job(app.database, c, p1.id)!!.settled)
    }
}

/** „Betrag aus Angebot“: one line per tax rate, percentage of the offer's net sum, rounded to cents. */
@RunWith(AndroidJUnit4::class)
class AdvanceFromOfferTest {
    @Test fun fromOffer(): Unit = runBlocking {
        val c = setup(ku = false)
        val db = app.database
        val offerId = db.offerDao().upsert(Offer(customerId = c, offerDate = LocalDate.of(2027, 2, 2), offerNumber = "A-2027-004", offerYear = 2027, offerSeq = 4))
        db.offerLineItemDao().upsertAll(listOf(
            OfferLineItem(offerId = offerId, position = 0, description = "Fliesen", quantity = 3.0, unitPriceNet = 3333.33, taxRateType = TaxRateType.STANDARD),
            OfferLineItem(offerId = offerId, position = 1, description = "Fachbuch", quantity = 1.0, unitPriceNet = 100.0, taxRateType = TaxRateType.REDUCED)
        ))
        assertEquals(listOf(offerId), AdvanceInvoices.offersFor(db, c).map { it.id })
        val ls = AdvanceInvoices.linesFromOffer(db, offerId, BigDecimal("30"))
        assertEquals(2, ls.size)
        assertEquals(3000.0, ls[0].unitPriceNet, 0.0) // 9999,99 × 30 % = 2999,997 → 3000,00
        assertEquals(30.0, ls[1].unitPriceNet, 0.0)
        assertEquals("Abschlag 30 % von Angebot A-2027-004 vom 02.02.2027 (Angebotssumme netto 9.999,99 €, Anteil 19 % USt)", ls[0].description.plain())
        assertTrue(AdvanceInvoices.linesFromOffer(db, offerId, BigDecimal("12.5"))[1].description.startsWith("Abschlag 12,5 %"))
    }
}
