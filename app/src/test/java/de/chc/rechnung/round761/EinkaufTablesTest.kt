/* 761: Einkauf tables in Kontor (schema 39) – numbers, roles, sources, delivery status, migration. TEST data only. */
package de.chc.rechnung.round761

import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.ContactRole
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.ProductUse
import de.chc.rechnung.einkauf.Einkauf
import de.chc.rechnung.einkauf.MIGRATION_38_39
import de.chc.rechnung.einkauf.ProductSource
import de.chc.rechnung.einkauf.PurchaseOrder
import de.chc.rechnung.einkauf.PurchaseOrderLine
import de.chc.rechnung.einkauf.PurchaseOrderStatus
import de.chc.rechnung.einkauf.SupplierDetails
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

class EinkaufRulesTest {
    private fun line(q: Double, r: Double) = PurchaseOrderLine(orderId = 1, position = 0, description = "TEST Kettenöl", quantity = q, unit = "Liter", unitPriceNet = 4.0, receivedQuantity = r)

    @Test fun numbersAndStatus() {
        assertEquals("B-2026-001", Einkauf.orderNumber(2026, 1))
        assertEquals("B-2027-120", Einkauf.orderNumber(2027, 120))
        val s = PurchaseOrderStatus.BESTELLT
        assertEquals(PurchaseOrderStatus.BESTELLT, Einkauf.statusAfterReceipt(s, listOf(line(10.0, 0.0))))
        assertEquals(PurchaseOrderStatus.TEILWEISE_GELIEFERT, Einkauf.statusAfterReceipt(s, listOf(line(10.0, 4.0), line(2.0, 0.0))))
        assertEquals(PurchaseOrderStatus.GELIEFERT, Einkauf.statusAfterReceipt(s, listOf(line(10.0, 10.0), line(2.0, 3.0))))
        assertEquals("cancelled stays", PurchaseOrderStatus.STORNIERT, Einkauf.statusAfterReceipt(PurchaseOrderStatus.STORNIERT, listOf(line(1.0, 1.0))))
        assertEquals(ContactRole.BEIDES, Einkauf.asSupplier(ContactRole.KUNDE))
        assertEquals(ContactRole.LIEFERANT, Einkauf.asSupplier(ContactRole.LIEFERANT))
        assertEquals(25.0, Einkauf.margin(80.0, 60.0)!!.second, 1e-9)
        assertNull(Einkauf.margin(80.0, null))
    }
}

private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

@RunWith(AndroidJUnit4::class)
class EinkaufFlowTest {
    @Test fun supplierSourcesAndOrders() = runBlocking {
        val db = app.database
        // New supplier → LIEFERANT; an existing customer who also supplies → BEIDES.
        val holz = Einkauf.saveSupplier(db, Customer(name = "TEST Sägewerk Kern", street = "", postalCode = "", city = ""),
            SupplierDetails(contactId = 0, ourCustomerNumber = "K-77", deliveryDays = 3))
        assertEquals(ContactRole.LIEFERANT, db.customerDao().getById(holz)!!.contactRole)
        assertEquals("K-77", db.einkaufDao().supplierDetails(holz)!!.ourCustomerNumber)
        val kundeId = db.customerDao().upsert(Customer(name = "TEST Hof Weber", street = "", postalCode = "", city = ""))
        Einkauf.saveSupplier(db, db.customerDao().getById(kundeId)!!, null)
        assertEquals(ContactRole.BEIDES, db.customerDao().getById(kundeId)!!.contactRole)

        // Preferred source sets the purchase price; only one preferred.
        val oel = db.productDao().upsert(Product(name = "TEST Kettenöl", unit = "Liter", defaultUnitPriceNet = 0.0, productUse = ProductUse.EINKAUF))
        val a = Einkauf.saveSource(db, ProductSource(productId = oel, supplierId = holz, purchasePriceNet = 4.5, preferred = true))
        Einkauf.saveSource(db, ProductSource(productId = oel, supplierId = kundeId, purchasePriceNet = 3.9, preferred = true))
        assertEquals(3.9, db.productDao().getById(oel)!!.purchasePriceNet!!, 0.0)
        assertEquals(1, db.einkaufDao().sourcesFor(oel).count { it.preferred })
        assertEquals(false, db.einkaufDao().sourcesFor(oel).first { it.id == a }.preferred)

        // Numbers per year, restart in a new year, never change on edit.
        val o1 = Einkauf.saveOrder(db, PurchaseOrder(number = "", year = 0, seq = 0, supplierId = holz, orderDate = LocalDate.of(2026, 12, 19)),
            listOf(PurchaseOrderLine(orderId = 0, position = 0, productId = oel, description = "TEST Kettenöl", quantity = 20.0, unit = "Liter", unitPriceNet = 4.5),
                PurchaseOrderLine(orderId = 0, position = 1, description = "TEST Rundholz Fichte", quantity = 12.0, unit = "Festmeter", unitPriceNet = 70.0)))
        val o2 = Einkauf.saveOrder(db, PurchaseOrder(number = "", year = 0, seq = 0, supplierId = holz, orderDate = LocalDate.of(2026, 12, 20)), emptyList())
        val o3 = Einkauf.saveOrder(db, PurchaseOrder(number = "", year = 0, seq = 0, supplierId = holz, orderDate = LocalDate.of(2027, 1, 2)), emptyList())
        assertEquals(listOf("B-2026-001", "B-2026-002", "B-2027-001"), listOf(o1.number, o2.number, o3.number))
        val edited = Einkauf.saveOrder(db, o1.copy(number = "X", notes = "TEST geändert"), db.einkaufDao().lines(o1.id))
        assertEquals("B-2026-001", edited.number)

        // Delivery: part, then all.
        val lines = db.einkaufDao().lines(o1.id)
        assertEquals(2, lines.size)
        assertEquals(PurchaseOrderStatus.TEILWEISE_GELIEFERT, Einkauf.receive(db, o1.id, mapOf(lines[0].id to 20.0)).status)
        assertEquals(PurchaseOrderStatus.GELIEFERT, Einkauf.receive(db, o1.id, mapOf(lines[1].id to 12.0)).status)
        Einkauf.cancel(db, o2.id)
        assertEquals(PurchaseOrderStatus.STORNIERT, db.einkaufDao().order(o2.id)!!.status)
    }
}

@RunWith(AndroidJUnit4::class)
class EinkaufTablesMigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test fun migrate38To39() {
        helper.createDatabase("e39.db", 38).apply {
            execSQL("INSERT INTO customers (id, name, street, postalCode, city, country, email, phone, vatId, taxStatus, notes) VALUES (1, 'TEST Sägewerk', '', '', '', 'Deutschland', '', '', '', 'DOMESTIC_PRIVATE', '')")
            close()
        }
        val db = helper.runMigrationsAndValidate("e39.db", 39, true, MIGRATION_38_39)
        db.execSQL("INSERT INTO purchase_orders (number, year, seq, supplierId, orderDate, status, notes, createdAt, updatedAt) VALUES ('B-2026-001', 2026, 1, 1, 20806, 'BESTELLT', '', 0, 0)")
        db.query("SELECT COUNT(*) FROM purchase_orders").use { it.moveToFirst(); assertEquals(1, it.getInt(0)) }
    }
}
