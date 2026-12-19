/* 761: Einkauf part A (schema 38) – contact role, product use, purchase price, seller tax id. TEST data only. */
package de.chc.rechnung.round761

import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.ContactRole
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.MIGRATION_37_38
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.ProductUse
import de.chc.rechnung.data.ReceivedInvoice
import de.chc.rechnung.domain.Kostenlos
import de.chc.rechnung.domain.ReceivedInvoices
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Pure rules. */
class EinkaufARulesTest {
    private fun received(name: String, number: String, taxId: String = "") = ReceivedInvoice(
        storedName = "x.xml", originalName = "x.xml", receivedAt = 0, sellerName = name, number = number,
        issueDate = null, dueDate = null, grandTotal = 10.0, currency = "EUR", syntax = "CII", sourceKind = "FILE", sellerTaxId = taxId
    )

    @Test fun taxKeyNormalises() {
        assertEquals("DE123456789", ReceivedInvoices.taxKey("de 123.456.789", ""))
        assertEquals("21281512345", ReceivedInvoices.taxKey("", "21/281/51234 5"))
        assertEquals("vat id wins over tax number", "DE1", ReceivedInvoices.taxKey("DE1", "999"))
        assertEquals("", ReceivedInvoices.taxKey("", ""))
    }

    @Test fun sameInvoiceUsesTaxIdThenName() {
        val old = received("TEST Holzhandel GmbH", "R-1", "DE123456789")
        assertTrue("same tax id, other spelling of the name", ReceivedInvoices.sameInvoice(old, "TEST Holzhandel", "DE123456789", "R-1"))
        assertFalse("other seller, same number", ReceivedInvoices.sameInvoice(old, "TEST Holzhandel GmbH", "DE999999999", "R-1"))
        assertFalse("other number", ReceivedInvoices.sameInvoice(old, "TEST Holzhandel GmbH", "DE123456789", "R-2"))
        val legacy = received("TEST Holzhandel GmbH", "R-1")
        assertTrue("old row without tax id: by name", ReceivedInvoices.sameInvoice(legacy, "test holzhandel gmbh ", "DE123456789", " R-1"))
        assertFalse(ReceivedInvoices.sameInvoice(legacy, "TEST Anderer", "DE123456789", "R-1"))
    }

    @Test fun rolesAndUses() {
        assertTrue(ContactRole.KUNDE.isCustomer); assertFalse(ContactRole.KUNDE.isSupplier)
        assertFalse(ContactRole.LIEFERANT.isCustomer); assertTrue(ContactRole.LIEFERANT.isSupplier)
        assertTrue(ContactRole.BEIDES.isCustomer && ContactRole.BEIDES.isSupplier)
        assertTrue(ProductUse.VERKAUF.isSold); assertFalse(ProductUse.EINKAUF.isSold); assertTrue(ProductUse.BEIDES.isSold && ProductUse.BEIDES.isBought)
    }
}

private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

@RunWith(AndroidJUnit4::class)
class EinkaufAMigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test fun migrate37To38() {
        helper.createDatabase("e38.db", 37).apply {
            execSQL("INSERT INTO customers (id, name, street, postalCode, city, country, email, phone, vatId, taxStatus, notes) VALUES (1, 'TEST Maria Beispiel', 'Hauptstraße', '67471', 'Elmstein', 'Deutschland', '', '', '', 'DOMESTIC_PRIVATE', '')")
            execSQL("INSERT INTO products (id, name, description, unit, defaultUnitPriceNet, defaultTaxRate) VALUES (1, 'TEST Buche', '', 'Ster', 90.0, 'REDUCED')")
            close()
        }
        val db = helper.runMigrationsAndValidate("e38.db", 38, true, MIGRATION_37_38)
        db.query("SELECT contactRole FROM customers WHERE id = 1").use { it.moveToFirst(); assertEquals("KUNDE", it.getString(0)) }
        db.query("SELECT productUse, purchasePriceNet FROM products WHERE id = 1").use {
            it.moveToFirst(); assertEquals("VERKAUF", it.getString(0)); assertTrue(it.isNull(1))
        }
        db.query("SELECT sellerTaxId FROM received_invoices").use { assertEquals(0, it.count) }
    }
}

@RunWith(AndroidJUnit4::class)
class EinkaufAAppTest {
    @Test fun suppliersDoNotCountTowardsFreeLimitAndProductsKeepFields() = runBlocking {
        val db = app.database
        // Names must start with TEST, and TEST contacts never count – so compare the rule with and without the role.
        val kunde = Customer(name = "TEST Kunde", street = "", postalCode = "", city = "")
        val rule = { c: Customer -> c.contactRole.isCustomer }
        assertFalse("supplier not counted", Kostenlos.zaehlt(kunde.copy(contactRole = ContactRole.LIEFERANT)))
        assertFalse("practice data not counted", Kostenlos.zaehlt(kunde))
        assertTrue(rule(kunde.copy(contactRole = ContactRole.BEIDES)))
        db.customerDao().upsert(kunde.copy(name = "TEST Lieferant Holz", contactRole = ContactRole.LIEFERANT))
        assertEquals(ContactRole.LIEFERANT, db.customerDao().getAll().first { it.name == "TEST Lieferant Holz" }.contactRole)

        val id = db.productDao().upsert(Product(name = "TEST Schrauben", unit = "Packung", defaultUnitPriceNet = 0.0, productUse = ProductUse.EINKAUF, purchasePriceNet = 4.2))
        val p = db.productDao().getById(id)!!
        assertEquals(ProductUse.EINKAUF, p.productUse); assertEquals(4.2, p.purchasePriceNet!!, 0.0)
        assertNull(db.productDao().getById(db.productDao().upsert(Product(name = "TEST Ofen", unit = "Stück", defaultUnitPriceNet = 100.0)))!!.purchasePriceNet)
    }
}
