/* 761: Kontor's Lager answers through S's contract JSON. TEST data only. */
package de.chc.rechnung.round761

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.ProductUse
import de.chc.rechnung.einkauf.Einkauf
import de.chc.rechnung.einkauf.ProductSource
import de.chc.rechnung.einkauf.PurchaseOrder
import de.chc.rechnung.einkauf.PurchaseOrderLine
import de.chc.rechnung.verbund.KontorLagerHandlers as H
import de.chc.verbund.KontorEinkaufContract as E
import de.chc.verbund.KontorLagerContract as C
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

@RunWith(AndroidJUnit4::class)
class LagerProviderTest {
    private fun call(method: String, arg: String? = null) = E.json(H.call(app, method, arg))

    @Test fun stockMovementsReorderAndCorrection() {
        val db = app.database
        val (oel, holz) = runBlocking {
            val holz = Einkauf.saveSupplier(db, Customer(name = "TEST Forstbedarf", street = "", postalCode = "", city = ""), null)
            val oel = db.productDao().upsert(Product(name = "TEST Kettenöl", unit = "Liter", defaultUnitPriceNet = 0.0, productUse = ProductUse.EINKAUF))
            Einkauf.saveSource(db, ProductSource(productId = oel, supplierId = holz, supplierItemNumber = "KO-5", purchasePriceNet = 19.5,
                packUnit = "Kanister", packQuantity = 5.0, preferred = true))
            oel to holz
        }
        // Not tracked yet: only under "all".
        assertTrue(C.stocks(call(C.STOCK)).none { it.productId == oel })
        assertFalse(C.stocks(call(C.STOCK, "all")).first { it.productId == oel }.tracked)

        val on = E.answer(call(C.SET_TRACKED, C.trackingJson(C.Tracking(oel, true, "20")))) { C.stock(it) }.value!!
        assertTrue(on.tracked); assertEquals("20", on.minStock); assertTrue(on.below); assertEquals(LocalDate.now().toString(), on.trackedSince)
        assertEquals("Der Mindestbestand ist keine Zahl.", E.answer(call(C.SET_TRACKED, C.trackingJson(C.Tracking(oel, true, "viel")))) { C.stock(it) }.error)

        // Goods received today → movement with a readable label.
        runBlocking {
            val po = Einkauf.saveOrder(db, PurchaseOrder(number = "", year = 0, seq = 0, supplierId = holz, orderDate = LocalDate.now()),
                listOf(PurchaseOrderLine(orderId = 0, position = 0, productId = oel, description = "TEST Kettenöl", quantity = 10.0, unit = "Liter", unitPriceNet = 3.9)))
            Einkauf.receive(db, po.id, mapOf(db.einkaufDao().lines(po.id).single().id to 10.0))
        }
        assertEquals("10", C.stocks(call(C.STOCK)).first { it.productId == oel }.quantity)
        val mv = C.movements(call(C.MOVEMENTS, oel.toString())).single()
        assertEquals("WARENEINGANG", mv.kind); assertTrue(mv.documentLabel.startsWith("Bestellung B-"))

        // Reorder: 20 − 10 = 10 Liter missing → 2 Kanister à 5.
        val r = C.reorder(call(C.REORDER_SUGGESTION)).single { it.productId == oel }
        assertEquals("10", r.missing); assertEquals("2", r.packs); assertEquals("Kanister", r.packUnit); assertEquals(holz, r.supplierId); assertEquals("19.50", r.purchasePriceNet)

        // Correction needs a reason; then the counted quantity becomes the stock.
        assertEquals("Bitte geben Sie einen Grund für die Korrektur an.", E.answer(call(C.CORRECT, C.correctionJson(C.Correction(oel, "25")))) { C.stock(it) }.error)
        val c = E.answer(call(C.CORRECT, C.correctionJson(C.Correction(oel, "25", "TEST gezählt")))) { C.stock(it) }.value!!
        assertEquals("25", c.quantity); assertFalse(c.below)
        assertTrue(C.reorder(call(C.REORDER_SUGGESTION)).none { it.productId == oel })
        assertEquals("KORREKTUR", C.movements(call(C.MOVEMENTS, oel.toString())).first().kind)
        assertNull(H.call(app, "lager.unbekannt", null))
    }
}
