package de.chc.rechnung.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Schema 43: customers keep their data (iban empty, Rechnungsadresse = delivery); extra addresses and log cascade; a confirmed e-invoice sender is set to null. */
@RunWith(AndroidJUnit4::class)
class Migration43Test {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test fun migrates42to43() {
        helper.createDatabase("m43.db", 42).use {
            it.execSQL("INSERT INTO customers (id, name, street, postalCode, city, country, email, phone, vatId, taxStatus, notes) " +
                "VALUES (7, 'TEST Kunde', 'TEST Weg', '12345', 'TEST Ort', 'Deutschland', '', '', '', 'DOMESTIC_PRIVATE', '')")
        }
        helper.runMigrationsAndValidate("m43.db", 43, true, MIGRATION_42_43).use { db ->
            db.query("SELECT name, iban, mainIsDelivery, rev FROM customers WHERE id = 7").use { c ->
                c.moveToFirst(); assertEquals("TEST Kunde", c.getString(0)); assertEquals("", c.getString(1)); assertEquals(1, c.getInt(2))
                val rev = c.getInt(3)
                db.execSQL("UPDATE customers SET iban = 'DE89370400440532013000' WHERE id = 7")
                db.query("SELECT rev FROM customers WHERE id = 7").use { r -> r.moveToFirst(); assertEquals(rev + 1, r.getInt(0)) } // stamps watch iban
            }
            db.execSQL("PRAGMA foreign_keys = ON")
            db.execSQL("INSERT INTO customer_addresses (customerId, label, street, postalCode, city) VALUES (7, 'TEST Lager', 'TEST Gasse', '12345', 'TEST Ort')")
            db.execSQL("INSERT INTO customer_address_log (customerId, changedAt, oldAddress, newAddress, source) VALUES (7, 1, 'a', 'b', 'EDIT')")
            db.query("SELECT isDelivery, country FROM customer_addresses").use { c -> c.moveToFirst(); assertEquals(1, c.getInt(0)); assertEquals("Deutschland", c.getString(1)) }
            db.execSQL("INSERT INTO received_invoices (id, storedName, originalName, receivedAt, sellerName, number, currency, syntax, sourceKind, isCreditNote, paid, supplierId) " +
                "VALUES (3, 'x.xml', 'x.xml', 0, 'TEST Lieferant', '1', 'EUR', 'CII', 'XML', 0, 0, 7)")
            db.execSQL("DELETE FROM customers WHERE id = 7")
            db.query("SELECT supplierId FROM received_invoices WHERE id = 3").use { c -> c.moveToFirst(); assertEquals(true, c.isNull(0)) } // SET NULL
            db.query("SELECT (SELECT COUNT(*) FROM customer_addresses) + (SELECT COUNT(*) FROM customer_address_log)").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
        }
    }
}
