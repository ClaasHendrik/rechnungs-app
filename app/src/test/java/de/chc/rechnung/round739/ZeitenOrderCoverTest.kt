/* 739: module "Zeiten & Projekte" – the order bills its own hours, the project only the extra hours. TEST data only. */
package de.chc.rechnung.round739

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
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

class ZeitenOrderCoverRulesTest {
    private fun line(qty: Double, unit: String = "Stunde", product: Long? = 7) =
        OrderLineItem(orderId = 1, position = 0, description = "TEST Montage", quantity = qty, unit = unit, unitPriceNet = 60.0, taxRateType = TaxRateType.STANDARD, sourceProductId = product)
    private fun e(id: Long, day: Int, minutes: Int, product: Long? = 7, invoice: Long? = null, billable: Boolean = true) =
        TimeEntry(id = id, projectId = 1, date = LocalDate.of(2026, 12, day), minutes = minutes, productId = product, invoiceId = invoice, billable = billable, hourlyRateNet = 60.0)

    @Test fun noInvoiceNoCover() {
        assertTrue(Zeiten.orderCover(listOf(e(1, 1, 240)), listOf(line(6.0)), null).isEmpty)
    }

    @Test fun oldestFirstAndSplit() {
        // 6 h ordered: 4 h (03.) fully, then 2 of the 4 h (04.); the 05. stays open; other item and internal time untouched.
        val plan = Zeiten.orderCover(listOf(e(2, 4, 240), e(1, 3, 240), e(3, 5, 60), e(4, 3, 120, product = 8), e(5, 2, 60, billable = false)),
            listOf(line(6.0), line(1.0, unit = "Stück")), orderInvoiceId = 99)
        assertEquals(listOf(1L), plan.link)
        assertEquals(listOf(2L to 120), plan.split)
    }

    @Test fun alreadyCoveredCounts() {
        val plan = Zeiten.orderCover(listOf(e(1, 3, 360, invoice = 99), e(2, 4, 60)), listOf(line(6.0)), 99)
        assertTrue("6 h already covered – nothing more", plan.isEmpty)
        assertEquals(360, Zeiten.coveredByOrder(listOf(e(1, 3, 360, invoice = 99), e(2, 4, 60)), 99))
    }
}

private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

@RunWith(AndroidJUnit4::class)
class ZeitenOrderCoverFlowTest {
    @Test fun onlyExtraHoursAreBilled() = runBlocking {
        GuideSeed.base(app)
        val db = app.database
        GuideSeed.addCustomer(app, Customer(customerNumber = "10739", name = "TEST Familie Roth", street = "Hauptstraße", houseNumber = "3", postalCode = "67471", city = "Elmstein"))
        val customerId = db.customerDao().getAll().first { it.customerNumber == "10739" }.id
        val montage = db.productDao().getById(db.productDao().upsert(Product(name = "TEST Montage", unit = "Stunde", defaultUnitPriceNet = 60.0)))!!
        val meister = db.productDao().getById(db.productDao().upsert(Product(name = "TEST Meister", unit = "Stunde", defaultUnitPriceNet = 70.0)))!!
        val orderId = app.orderRepository.save(Order(customerId = customerId),
            listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Montage", quantity = 6.0, unit = "Stunde", unitPriceNet = 60.0, taxRateType = TaxRateType.STANDARD, sourceProductId = montage.id)))
        val projectId = Zeiten.projectFromOrder(app, orderId)
        fun entry(day: Int, minutes: Int, p: Product) = TimeEntry(projectId = projectId, date = LocalDate.of(2026, 12, day), minutes = minutes,
            productId = p.id, activity = p.name, hourlyRateNet = p.defaultUnitPriceNet)

        // Before the order is confirmed nothing is covered.
        Zeiten.saveEntries(app, entry(3, 240, montage), listOf("TEST Klaus"))
        assertEquals(240, db.timeEntryDao().forProject(projectId).filter { !it.isBilled }.sumOf { it.minutes })

        // Confirming creates the order's draft invoice; the next save covers the oldest hours, splitting one entry.
        val orderInvoice = app.orderRepository.markStages(orderId, bestaetigtAt = LocalDate.now()).invoiceId!!
        Zeiten.saveEntries(app, entry(4, 240, montage), listOf("TEST Klaus"))
        Zeiten.saveEntries(app, entry(4, 120, meister), listOf("TEST Meister Roth"))
        val all = db.timeEntryDao().forProject(projectId)
        assertEquals("6 h on the order's invoice", 360, all.filter { it.invoiceId == orderInvoice }.sumOf { it.minutes })
        assertEquals("2 h Montage beyond the order + 2 h Meister open", 240, all.filter { !it.isBilled }.sumOf { it.minutes })
        assertEquals(4, all.size)

        // A covered entry can still be changed while the order's invoice is a draft; the cover is worked out again.
        val first = all.first { it.date == LocalDate.of(2026, 12, 3) }
        assertTrue(Zeiten.coveredByOrderDraft(app, first))
        Zeiten.saveEntries(app, first.copy(minutes = 120), listOf("TEST Klaus"))
        assertEquals(360, db.timeEntryDao().forProject(projectId).filter { it.invoiceId == orderInvoice }.sumOf { it.minutes })

        // „Rechnung erstellen“ bills only what is beyond the order.
        val invoiceId = Zeiten.createInvoice(app, projectId, Zeiten.InvoiceMode.GROUPED)
        val lines = db.invoiceDao().getWithLineItems(invoiceId)!!.lineItems
        assertEquals("Montage beyond the order (0 h after the change) is gone; only the Meister", 1, lines.size)
        assertEquals(2.0, lines[0].quantity, 0.0)
        assertEquals(70.0, lines[0].unitPriceNet, 0.0)
    }
}

@RunWith(AndroidJUnit4::class)
class ZeitenOrderCoverHomeTest {
    // The hidden module answers 0 open hours (upkeep 747); these tests count them, so the module is on here.
    @org.junit.Before fun moduleOn() { de.chc.rechnung.Modules.zeiten = true }
    @org.junit.After fun moduleBack() { de.chc.rechnung.Modules.zeiten = de.chc.rechnung.BuildConfig.MODULE_ZEITEN }

    /** Home counts open hours without writing; an order confirmed after time was recorded is already taken into account. */
    @Test fun homeCountsWithoutSaving() = runBlocking {
        GuideSeed.base(app)
        val db = app.database
        GuideSeed.addCustomer(app, Customer(customerNumber = "10740", name = "TEST Familie Lenz", street = "Hauptstraße", houseNumber = "4", postalCode = "67471", city = "Elmstein"))
        val customerId = db.customerDao().getAll().first { it.customerNumber == "10740" }.id
        val montage = db.productDao().getById(db.productDao().upsert(Product(name = "TEST Montage", unit = "Stunde", defaultUnitPriceNet = 60.0)))!!
        val orderId = app.orderRepository.save(Order(customerId = customerId),
            listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Montage", quantity = 3.0, unit = "Stunde", unitPriceNet = 60.0, taxRateType = TaxRateType.STANDARD, sourceProductId = montage.id)))
        val projectId = Zeiten.projectFromOrder(app, orderId)
        Zeiten.saveEntries(app, TimeEntry(projectId = projectId, date = LocalDate.of(2026, 12, 3), minutes = 300, productId = montage.id, hourlyRateNet = 60.0), listOf("TEST Klaus"))
        val before = de.chc.rechnung.zeiten.ZeitenSource.openBillableMinutes(app)
        app.orderRepository.markStages(orderId, bestaetigtAt = LocalDate.now())
        assertEquals("3 of the 5 h are now billed by the order", before - 180, de.chc.rechnung.zeiten.ZeitenSource.openBillableMinutes(app))
        assertTrue("nothing was saved", db.timeEntryDao().forProject(projectId).none { it.isBilled })
    }
}
