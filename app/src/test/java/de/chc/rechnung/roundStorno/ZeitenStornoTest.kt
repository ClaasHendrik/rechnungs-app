package de.chc.rechnung.roundStorno

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.Zeiten
import de.chc.rechnung.zeiten.ZeitenSource
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

/**
 * Review finding a (main session, 17.12.): hours on an invoice that is later cancelled (Storno) become billable again –
 * billed from the project, or covered by the order's invoice. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
class ZeitenStornoTest {

    // The hidden module answers 0 open hours (upkeep 747); these tests count them, so the module is on here.
    @org.junit.Before fun moduleOn() { de.chc.rechnung.Modules.zeiten = true }
    @org.junit.After fun moduleBack() { de.chc.rechnung.Modules.zeiten = de.chc.rechnung.BuildConfig.MODULE_ZEITEN }

    @Test fun projectInvoiceStornoReleasesHours() = runBlocking {
        GuideSeed.base(app)
        val db = app.database
        GuideSeed.addCustomer(app, Customer(customerNumber = "10801", name = "TEST Familie Sommer", street = "Hauptstraße", houseNumber = "8", postalCode = "67471", city = "Elmstein"))
        val customerId = db.customerDao().getAll().first { it.customerNumber == "10801" }.id
        val geselle = db.productDao().getById(db.productDao().upsert(Product(name = "TEST Geselle", unit = "Stunde", defaultUnitPriceNet = 55.0)))!!
        val projectId = Zeiten.saveProject(app, de.chc.rechnung.zeiten.Project(name = "TEST Bad Sommer", customerId = customerId))
        Zeiten.saveEntries(app, TimeEntry(projectId = projectId, date = LocalDate.of(2026, 12, 7), minutes = 360,
            productId = geselle.id, activity = geselle.name, hourlyRateNet = 55.0), listOf("TEST Klaus"))
        val before = ZeitenSource.openBillableMinutes(app)

        val invoiceId = Zeiten.createInvoice(app, projectId, Zeiten.InvoiceMode.GROUPED)
        app.invoiceRepository.finalize(invoiceId)
        assertEquals(360, Zeiten.minutesOnInvoice(app, invoiceId))
        assertEquals(before - 360, ZeitenSource.openBillableMinutes(app))

        app.invoiceRepository.cancelWithStornoInvoice(invoiceId)
        assertTrue("released", db.timeEntryDao().forProject(projectId).none { it.isBilled })
        assertEquals(0, Zeiten.minutesOnInvoice(app, invoiceId))
        assertEquals("open again", before, ZeitenSource.openBillableMinutes(app))

        // They can be billed again on a new invoice.
        val second = Zeiten.createInvoice(app, projectId, Zeiten.InvoiceMode.GROUPED)
        assertEquals(6.0, db.invoiceDao().getWithLineItems(second)!!.lineItems.single().quantity, 0.0)
    }

    @Test fun orderInvoiceStornoNoLongerCoversHours() = runBlocking {
        GuideSeed.base(app)
        val db = app.database
        GuideSeed.addCustomer(app, Customer(customerNumber = "10802", name = "TEST Familie Winter", street = "Hauptstraße", houseNumber = "9", postalCode = "67471", city = "Elmstein"))
        val customerId = db.customerDao().getAll().first { it.customerNumber == "10802" }.id
        val montage = db.productDao().getById(db.productDao().upsert(Product(name = "TEST Montage", unit = "Stunde", defaultUnitPriceNet = 60.0)))!!
        val orderId = app.orderRepository.save(Order(customerId = customerId),
            listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Montage", quantity = 4.0, unit = "Stunde", unitPriceNet = 60.0, taxRateType = TaxRateType.STANDARD, sourceProductId = montage.id)))
        val projectId = Zeiten.projectFromOrder(app, orderId)
        val orderInvoice = app.orderRepository.markStages(orderId, bestaetigtAt = LocalDate.now()).invoiceId!!
        Zeiten.saveEntries(app, TimeEntry(projectId = projectId, date = LocalDate.of(2026, 12, 8), minutes = 240,
            productId = montage.id, activity = montage.name, hourlyRateNet = 60.0), listOf("TEST Klaus"))
        assertEquals("covered by the order", 240, Zeiten.minutesOnInvoice(app, orderInvoice))

        app.invoiceRepository.finalize(orderInvoice)
        app.invoiceRepository.cancelWithStornoInvoice(orderInvoice)
        Zeiten.applyOrderCover(app, projectId)
        assertTrue("not covered by the cancelled order invoice again", db.timeEntryDao().forProject(projectId).none { it.isBilled })
        assertEquals(240, db.timeEntryDao().forProject(projectId).sumOf { it.minutes })
    }
}
