/* 761: Lager in Kontor – stock = sum of movements, documents book only their difference. TEST data only. */
package de.chc.rechnung.round761

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.ProductUse
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.einkauf.Einkauf
import de.chc.rechnung.einkauf.Lager
import de.chc.rechnung.einkauf.PurchaseOrder
import de.chc.rechnung.einkauf.PurchaseOrderLine
import de.chc.rechnung.einkauf.StockKind
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

@RunWith(AndroidJUnit4::class)
class LagerTest {
    private val day = LocalDate.of(2026, 12, 19)

    @Test fun documentsBookOnlyTheirDifference() = runBlocking {
        GuideSeed.base(app)
        val db = app.database
        val holz = Einkauf.saveSupplier(db, Customer(name = "TEST Sägewerk", street = "", postalCode = "", city = ""), null)
        val kunde = db.customerDao().upsert(Customer(customerNumber = "17612", name = "TEST Familie Kern", street = "", postalCode = "", city = ""))
        val scheit = db.productDao().upsert(Product(name = "TEST Buche Scheitholz", unit = "Ster", defaultUnitPriceNet = 95.0, productUse = ProductUse.BEIDES))
        val other = db.productDao().upsert(Product(name = "TEST Anfahrt", unit = "Pauschale", defaultUnitPriceNet = 30.0))
        Lager.setTracked(db, scheit, true, minStock = 5.0, today = day)

        // Goods received: +10, then corrected up to 12 (difference only).
        val po = Einkauf.saveOrder(db, PurchaseOrder(number = "", year = 0, seq = 0, supplierId = holz, orderDate = day),
            listOf(PurchaseOrderLine(orderId = 0, position = 0, productId = scheit, description = "TEST Buche", quantity = 12.0, unit = "Ster", unitPriceNet = 60.0)))
        val line = db.einkaufDao().lines(po.id).single()
        Einkauf.receive(db, po.id, mapOf(line.id to 10.0)); Lager.sync(db)
        assertEquals(10.0, db.lagerDao().stock(scheit), 1e-9)
        Einkauf.receive(db, po.id, mapOf(line.id to 12.0)); Lager.sync(db); Lager.sync(db)
        assertEquals("repeat sync books nothing twice", 12.0, db.lagerDao().stock(scheit), 1e-9)

        // A delivered Kontor order takes stock out; un-delivering gives it back.
        val orderId = app.orderRepository.save(Order(customerId = kunde, orderDate = day, geliefertAt = day),
            listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Buche", quantity = 4.0, unit = "Ster", unitPriceNet = 95.0, taxRateType = TaxRateType.REDUCED, sourceProductId = scheit),
                OrderLineItem(orderId = 0, position = 1, description = "TEST Anfahrt", quantity = 1.0, unit = "Pauschale", unitPriceNet = 30.0, taxRateType = TaxRateType.STANDARD, sourceProductId = other)))
        Lager.sync(db)
        assertEquals(8.0, db.lagerDao().stock(scheit), 1e-9)
        assertTrue("untracked article has no movements", db.lagerDao().movements(other).isEmpty())
        db.orderDao().upsert(db.orderDao().getById(orderId)!!.copy(geliefertAt = null)); Lager.sync(db)
        assertEquals(12.0, db.lagerDao().stock(scheit), 1e-9)

        // A finalized invoice without an order takes stock out; cancelling gives it back. Drafts do nothing.
        val template = db.invoiceTemplateDao().getDefault()!!.id
        val invId = db.invoiceDao().upsert(Invoice(customerId = kunde, templateId = template, invoiceDate = day, status = InvoiceStatus.DRAFT))
        db.invoiceLineItemDao().upsertAll(listOf(InvoiceLineItem(invoiceId = invId, position = 0, description = "TEST Buche", quantity = 3.0, unit = "Ster",
            unitPriceNet = 95.0, taxRateType = TaxRateType.REDUCED, sourceProductId = scheit)))
        Lager.sync(db); assertEquals(12.0, db.lagerDao().stock(scheit), 1e-9)
        db.invoiceDao().upsert(db.invoiceDao().getById(invId)!!.copy(status = InvoiceStatus.FINALIZED, invoiceNumber = "TEST-1")); Lager.sync(db)
        assertEquals(9.0, db.lagerDao().stock(scheit), 1e-9)
        db.invoiceDao().upsert(db.invoiceDao().getById(invId)!!.copy(status = InvoiceStatus.CANCELLED)); Lager.sync(db)
        assertEquals(12.0, db.lagerDao().stock(scheit), 1e-9)

        // Correction to a counted quantity; below minimum.
        assertEquals(3.0, Lager.correct(db, scheit, 3.0, "TEST gezählt", today = day), 1e-9)
        val kinds = db.lagerDao().movements(scheit).map { it.kind }.toSet()
        assertTrue(kinds.containsAll(listOf(StockKind.WARENEINGANG, StockKind.LIEFERUNG, StockKind.RECHNUNG, StockKind.KORREKTUR)))
        assertTrue(Lager.below(3.0, 5.0)); assertFalse(Lager.below(6.0, 5.0)); assertFalse(Lager.below(1.0, null))
    }

    @Test fun documentsBeforeTrackingAreNotBooked() = runBlocking {
        GuideSeed.base(app)
        val db = app.database
        val kunde = db.customerDao().upsert(Customer(customerNumber = "17613", name = "TEST Hof", street = "", postalCode = "", city = ""))
        val p = db.productDao().upsert(Product(name = "TEST Kettenöl", unit = "Liter", defaultUnitPriceNet = 9.0, productUse = ProductUse.BEIDES))
        app.orderRepository.save(Order(customerId = kunde, orderDate = day.minusDays(3), geliefertAt = day.minusDays(2)),
            listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Kettenöl", quantity = 5.0, unit = "Liter", unitPriceNet = 9.0, taxRateType = TaxRateType.STANDARD, sourceProductId = p)))
        Lager.setTracked(db, p, true, null, today = day)
        Lager.sync(db)
        assertEquals(0.0, db.lagerDao().stock(p), 1e-9)
    }
}
