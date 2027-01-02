package de.chc.rechnung.safety

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.BusinessSettings
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.Offer
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.einkauf.PurchaseOrder
import de.chc.rechnung.einkauf.PurchaseOrderLine
import de.chc.rechnung.einkauf.Einkauf
import de.chc.rechnung.ui.components.Refusal
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** 773: the settings are lost (defaults and „to confirm“). Nothing is numbered before the confirmation, and numbers go on. TEST data only. */
@RunWith(AndroidJUnit4::class)
class SettingsLostTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val company = BusinessSettings(businessName = "TEST Holzhof", ownerName = "TEST Inhaber", street = "Testweg", houseNumber = "1",
        postalCode = "67471", city = "Teststadt", taxNumber = "12/345/67890", numberSeriesCode = "B")

    /** The state CheckedPreferences leaves when neither file could be read. */
    private fun loseSettings() = runBlocking {
        app.settingsRepository.importRaw(JSONObject("""{"check_to_confirm":{"t":"b","v":true}}"""))
    }

    private fun refused(what: suspend () -> Unit) {
        val e = assertThrows(Refusal::class.java) { runBlocking { what() } }
        assertEquals(BusinessSettings.CONFIRM_FIRST, e.message)
    }

    @Test fun nothing_is_numbered_until_confirmed_and_every_series_goes_on_above_the_database(): Unit = runBlocking {
        val db = app.database
        app.settingsRepository.save(company)
        val customer = db.customerDao().upsert(Customer(customerNumber = "10001", name = "TEST Familie Kern", street = "Testweg", houseNumber = "2",
            postalCode = "67471", city = "Teststadt"))
        val supplier = db.customerDao().upsert(Customer(name = "TEST Lieferant"))
        val template = db.invoiceTemplateDao().upsert(de.chc.rechnung.data.InvoiceTemplate(name = "TEST Vordruck", mode = de.chc.rechnung.data.TemplateMode.FULL_LAYOUT))
        suspend fun draft() = app.invoiceRepository.saveDraft(Invoice(customerId = customer, templateId = template, performanceDate = LocalDate.now()),
            listOf(InvoiceLineItem(invoiceId = 0, position = 0, description = "TEST Brennholz", quantity = 1.0, unit = "Ster", unitPriceNet = 100.0, taxRateType = de.chc.rechnung.data.TaxRateType.STANDARD)))
        suspend fun offer() = app.offerRepository.saveDraft(Offer(customerId = customer),
            listOf(OfferLineItem(offerId = 0, position = 0, description = "TEST Brennholz", quantity = 1.0, unit = "Ster", unitPriceNet = 100.0, taxRateType = de.chc.rechnung.data.TaxRateType.STANDARD)))
        suspend fun order(): Long = app.orderRepository.save(Order(customerId = customer),
            listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Brennholz", quantity = 1.0, unit = "Ster", unitPriceNet = 100.0, taxRateType = de.chc.rechnung.data.TaxRateType.STANDARD)))
        suspend fun lieferschein(id: Long) = app.orderRepository.deliveryNoteNumber(id,
            app.settingsRepository.settingsFlow.first().numberSeriesCode, LocalDate.now())
        fun purchase(confirmNeeded: Boolean) = runBlocking {
            Einkauf.saveOrder(db, PurchaseOrder(number = "", year = 0, seq = 0, supplierId = supplier, orderDate = LocalDate.now()),
                listOf(PurchaseOrderLine(orderId = 0, position = 0, description = "TEST Paletten", quantity = 1.0, unit = "Stk", unitPriceNet = 1.0)), toConfirm = confirmNeeded)
        }

        val invoices = (1..3).map { app.invoiceRepository.finalize(draft()) }
        val firstOffer = app.offerRepository.finalize(offer())
        val firstOrder = order(); val firstNote = lieferschein(firstOrder)

        loseSettings()
        assertTrue(app.settingsRepository.settingsFlow.first().toConfirm)
        val waiting = draft()
        refused { app.invoiceRepository.finalize(waiting) }
        refused { app.invoiceRepository.cancelWithStornoInvoice(invoices[0].id) }
        val waitingOffer = offer()
        refused { app.offerRepository.finalize(waitingOffer) }
        val waitingOrder = order()
        refused { lieferschein(waitingOrder) }
        assertEquals("a note that has its number can be printed again", firstNote, lieferschein(firstOrder))
        assertThrows(Einkauf.NotPossible::class.java) { purchase(true) }
        assertTrue(db.invoiceDao().getById(waiting)!!.invoiceNumber == null)

        // Done when „Firmendaten & Steuer“ opens: the series is back on the page.
        app.invoiceRepository.recoverSeries()
        assertEquals("B", app.settingsRepository.settingsFlow.first().numberSeriesCode)
        // The user saves that page: save, then confirm, as the screen does.
        app.settingsRepository.save(company)
        assertTrue("saving alone is not the confirmation", app.settingsRepository.settingsFlow.first().toConfirm)
        app.settingsRepository.confirmBusinessData()
        val settings = app.settingsRepository.settingsFlow.first()
        assertEquals(false, settings.toConfirm)
        assertEquals("B", settings.numberSeriesCode)
        assertEquals(invoices.last().invoiceSeq!! + 1, app.invoiceRepository.finalize(waiting).invoiceSeq)
        assertEquals(firstOffer.offerSeq!! + 1, app.offerRepository.finalize(waitingOffer).offerSeq)
        assertTrue(lieferschein(waitingOrder) > firstNote)
        assertEquals(1, purchase(false).seq)
    }
}
