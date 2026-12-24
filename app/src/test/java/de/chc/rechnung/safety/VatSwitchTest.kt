package de.chc.rechnung.safety

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.InvoiceKind
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.TaxCalculator
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.print.InvoiceRenderDataLoader
import de.chc.rechnung.print.OfferRenderDataLoader
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** 771: switching the Kleinunternehmer setting. Issued documents keep their amounts. */
@RunWith(AndroidJUnit4::class)
class VatSwitchTest {
    @Test fun switching(): Unit = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Context>() as RechnungApp
        GuideSeed.base(app)
        val db = app.database
        val cid = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val templ = db.invoiceTemplateDao().getDefault()!!.id
        suspend fun setting(ku: Boolean) = app.settingsRepository.save(GuideSeed.COMPANY.copy(isKleinunternehmer = ku, endPrices = false))
        fun gross(l: List<InvoiceLineItem>, ku: Boolean) = TaxCalculator.calculateInvoiceTotals(l, ku, 0).grossTotal.toPlainString()
        suspend fun listGross(id: Long) = db.invoiceDao().getById(id)!!.let { TaxCalculator.totalsFor(it, db.invoiceLineItemDao().getForInvoice(id)).grossTotal.toPlainString() }
        suspend fun pdfGross(id: Long) = InvoiceRenderDataLoader.load(app, id)!!.second.let { gross(it.lineItems, it.kleinunternehmer) }

        for (before in listOf(true, false)) {
            setting(before)
            val line = OfferLineItem(offerId = 0, position = 0, description = "TEST", quantity = 1.0, unitPriceNet = 100.0, taxRateType = TaxRateType.STANDARD)
            suspend fun offer(): Long = app.offerRepository.saveDraft(app.offerRepository.newDraft(cid), listOf(line)).also { app.offerRepository.finalize(it) }
            val o1 = offer()
            val invoiceId = app.offerRepository.convertToInvoice(o1)
            val issued = app.invoiceRepository.finalize(invoiceId).id
            val partial = app.invoiceRepository.saveDraft(
                db.invoiceDao().getById(invoiceId)!!.copy(id = 0, invoiceNumber = null, invoiceYear = null, invoiceSeq = null, status = de.chc.rechnung.data.InvoiceStatus.DRAFT,
                    invoiceKind = InvoiceKind.PARTIAL, advanceLabel = "TEST Vorhaben $before", customerSnapshotJson = null, issuerSnapshotJson = null, attributeSnapshotJson = null),
                listOf(InvoiceLineItem(invoiceId = 0, position = 0, description = "TEST Abschlag", unitPriceNet = 100.0, taxRateType = TaxRateType.STANDARD)))
                .let { app.invoiceRepository.finalize(it) }
            val issuedBefore = listOf(listGross(issued), pdfGross(issued), listGross(partial.id))
            val offerBefore = OfferRenderDataLoader.load(app, o1)!!.let { gross(it.lineItems, it.kleinunternehmer) }

            setting(!before)
            assertEquals("issued invoices keep their amount", issuedBefore, listOf(listGross(issued), pdfGross(issued), listGross(partial.id)))
            assertEquals("the issued offer's PDF keeps its amount", offerBefore, OfferRenderDataLoader.load(app, o1)!!.let { gross(it.lineItems, it.kleinunternehmer) })

        }
    }
}
