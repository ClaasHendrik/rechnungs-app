package de.chc.rechnung.safety

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.CustomerBilling
import de.chc.rechnung.domain.InvoiceListView
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** 771: a draft's amount in lists and on the customer page is the one the editor and the PDF show. */
@RunWith(AndroidJUnit4::class)
class DraftAmountTest {
    @Test fun draftsFollowTodaysSetting(): Unit = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Context>() as RechnungApp
        GuideSeed.base(app)
        val db = app.database
        val cid = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        suspend fun setting(ku: Boolean) = app.settingsRepository.save(GuideSeed.COMPANY.copy(isKleinunternehmer = ku, endPrices = false))
        suspend fun inList(id: Long, ku: Boolean) = InvoiceListView.rows(db.invoiceDao().observeAll().first(),
            db.invoiceLineItemDao().observeAll().first(), emptyList(), emptyMap(), ku).first { it.invoice.id == id }.gross.toPlainString()
        suspend fun onCustomerPage(id: Long, ku: Boolean) =
            CustomerBilling.summarize(db, cid, ku).entries.first { it.invoice.id == id }.totals.grossTotal.toPlainString()

        setting(false)
        val line = OfferLineItem(offerId = 0, position = 0, description = "TEST", quantity = 1.0, unitPriceNet = 100.0, taxRateType = TaxRateType.STANDARD)
        val offer = app.offerRepository.saveDraft(app.offerRepository.newDraft(cid), listOf(line))
        app.offerRepository.finalize(offer)
        val draft = app.offerRepository.convertToInvoice(offer)
        assertEquals("a converted draft starts with today's setting", false, db.invoiceDao().getById(draft)!!.kleinunternehmerAtIssue)

        // A draft stored before this fix carries the old default.
        db.invoiceDao().upsert(db.invoiceDao().getById(draft)!!.copy(kleinunternehmerAtIssue = true))
        assertEquals("119.00", inList(draft, false))
        assertEquals("119.00", onCustomerPage(draft, false))
        assertEquals("100.00", inList(draft, true))

        val issued = app.invoiceRepository.finalize(draft).id
        setting(true)
        assertEquals("an issued invoice stays", "119.00", inList(issued, true))
        assertEquals("119.00", onCustomerPage(issued, true))
    }
}
