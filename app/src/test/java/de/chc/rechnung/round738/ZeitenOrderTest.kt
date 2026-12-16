/* 738: module "Zeiten & Projekte" – a project for an order, and the database update 34 → 35. TEST data only. */
package de.chc.rechnung.round738

import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.zeiten.MIGRATION_34_35
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.Zeiten
import de.chc.rechnung.zeiten.ZeitenSource
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Pure rules for order hours. */
class ZeitenOrderRulesTest {
    private fun line(pos: Int, desc: String, qty: Double, unit: String, product: Long? = null) =
        OrderLineItem(orderId = 1, position = pos, description = desc, quantity = qty, unit = unit, unitPriceNet = 50.0, taxRateType = TaxRateType.STANDARD, sourceProductId = product)

    @Test fun orderedAndBilled() {
        val lines = listOf(line(0, "TEST Montage", 6.0, "Stunde", 7), line(1, "TEST Ofen", 1.0, "Stück"))
        val entries = listOf(TimeEntry(projectId = 1, date = LocalDate.of(2026, 12, 3), minutes = 240, productId = 7, hourlyRateNet = 50.0))
        val ordered = Zeiten.orderedHours(lines, entries)
        assertEquals(1, ordered.size)
        assertEquals(6.0, ordered[0].offeredHours, 0.0)
        assertEquals(240, ordered[0].recordedMinutes)
        assertEquals("not confirmed: no invoice yet", 0.0, Zeiten.orderBillsHours(false, lines), 0.0)
        assertEquals(6.0, Zeiten.orderBillsHours(true, lines), 0.0)
        assertEquals("Auftrag vom 03.12.2026 – TEST Kunde", Zeiten.projectNameFromOrder(LocalDate.of(2026, 12, 3), "TEST Kunde"))
    }
}

private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

@RunWith(AndroidJUnit4::class)
class ZeitenOrderFlowTest {
    @Test fun orderToProject() = runBlocking {
        GuideSeed.base(app)
        val db = app.database
        GuideSeed.addCustomer(app, Customer(customerNumber = "10738", name = "TEST Familie Kern", street = "Hauptstraße", houseNumber = "9", postalCode = "67471", city = "Elmstein"))
        val customerId = db.customerDao().getAll().first { it.customerNumber == "10738" }.id
        val montage = db.productDao().getById(db.productDao().upsert(Product(name = "TEST Montage", unit = "Stunde", defaultUnitPriceNet = 60.0)))!!
        val orderId = app.orderRepository.save(
            Order(customerId = customerId, orderDate = LocalDate.of(2026, 12, 3), notes = "TEST Ofen setzen",
                deliveryAddressEnabled = true, deliveryStreet = "Am Hang", deliveryHouseNumber = "2", deliveryPostalCode = "67471", deliveryCity = "Elmstein"),
            listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Montage", quantity = 6.0, unit = "Stunde", unitPriceNet = 60.0,
                taxRateType = TaxRateType.STANDARD, sourceProductId = montage.id))
        )

        // Project from the order: customer, site address, notes and the link are taken over; a second tap opens the same project.
        val projectId = Zeiten.projectFromOrder(app, orderId)
        val p = db.projectDao().getById(projectId)!!
        assertEquals(customerId, p.customerId)
        assertEquals(orderId, p.orderId)
        assertNull(p.offerId)
        assertEquals("Am Hang 2, 67471 Elmstein", p.siteLine)
        assertEquals("TEST Ofen setzen", p.notes)
        assertEquals("Auftrag vom 03.12.2026 – TEST Familie Kern", p.name)
        assertEquals(projectId, Zeiten.projectFromOrder(app, orderId))
        assertEquals(projectId, ZeitenSource.projectForOrder(app, orderId)?.id)

        // Confirming the order creates its own draft invoice with the hour line – that is what the warning is about.
        val confirmed = app.orderRepository.markStages(orderId, bestaetigtAt = LocalDate.now())
        assertTrue(confirmed.invoiceId != null)
        val withLines = db.orderDao().getWithLineItems(orderId)!!
        assertEquals(6.0, Zeiten.orderBillsHours(withLines.order.invoiceId != null, withLines.lineItems), 0.0)
    }
}

@RunWith(AndroidJUnit4::class)
class ZeitenMigration35Test {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test fun migrate34To35() {
        helper.createDatabase("z35.db", 34).apply {
            execSQL("INSERT INTO customers (id, name, street, houseNumber, postalCode, city, country, email, phone, vatId, taxStatus, taxRelevant, notes, customerNumber) VALUES (1, 'TEST Maria Beispiel', 'Hauptstraße', '1', '67471', 'Elmstein', 'Deutschland', '', '', '', 'DOMESTIC_PRIVATE', 1, '', '10007')")
            execSQL("INSERT INTO projects (id, name, customerId, offerId, siteAddressEnabled, siteStreet, siteHouseNumber, sitePostalCode, siteCity, notes, closedAt, createdAt) VALUES (1, 'TEST Projekt', 1, NULL, 0, '', '', '', '', '', NULL, 0)")
            close()
        }
        val db = helper.runMigrationsAndValidate("z35.db", 35, true, MIGRATION_34_35)
        db.query("SELECT name, orderId FROM projects").use { c ->
            c.moveToFirst(); assertEquals("TEST Projekt", c.getString(0)); assertTrue("existing projects have no order", c.isNull(1))
        }
    }
}
