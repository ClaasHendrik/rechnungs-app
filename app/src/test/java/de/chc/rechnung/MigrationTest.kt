package de.chc.rechnung

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.MIGRATION_10_11
import de.chc.rechnung.data.MIGRATION_11_12
import de.chc.rechnung.data.MIGRATION_9_10
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 0.6.0 → 0.6.1 database update keeps all data and splits street + house number (checked against schema 10). */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test fun migrate9To10() {
        helper.createDatabase("m.db", 9).apply {
            execSQL("INSERT INTO customers (id, name, street, postalCode, city, country, email, phone, vatId, taxStatus, taxRelevant, notes) VALUES (1, 'Schmitt', 'Totenkopfstr. 9a', '67487', 'St. Martin', 'Deutschland', '', '', '', 'DOMESTIC_PRIVATE', 1, '')")
            execSQL("INSERT INTO customers (id, name, street, postalCode, city, country, email, phone, vatId, taxStatus, taxRelevant, notes) VALUES (2, 'Mader', 'Haus Mittel', '67471', 'Iggelbach', 'Deutschland', '', '', '', 'DOMESTIC_PRIVATE', 1, '')")
            close()
        }
        val db = helper.runMigrationsAndValidate("m.db", 10, true, MIGRATION_9_10)
        db.query("SELECT street, houseNumber, customerNumber FROM customers ORDER BY id").use { c ->
            c.moveToFirst(); assertEquals("Totenkopfstr.", c.getString(0)); assertEquals("9a", c.getString(1)); assertEquals(true, c.isNull(2))
            c.moveToNext(); assertEquals("Haus Mittel", c.getString(0)); assertEquals("", c.getString(1))
        }
    }

    /** 0.6.1 → "Aufträge & Lieferungen" pilot (D5): new `orders`/`order_line_items` tables, no existing data touched. */
    @Test fun migrate10To11() {
        helper.createDatabase("m2.db", 10).apply {
            execSQL("INSERT INTO customers (id, name, street, houseNumber, postalCode, city, country, email, phone, vatId, taxStatus, taxRelevant, notes, customerNumber) VALUES (1, 'TEST Maria Beispiel', 'Hauptstraße', '1', '67471', 'Elmstein', 'Deutschland', '', '', '', 'DOMESTIC_PRIVATE', 1, '', '10007')")
            close()
        }
        val db = helper.runMigrationsAndValidate("m2.db", 11, true, MIGRATION_10_11)
        db.query("SELECT COUNT(*) FROM customers").use { c -> c.moveToFirst(); assertEquals(1, c.getInt(0)) }
        db.execSQL("INSERT INTO orders (customerId, orderDate, notes, deliveryAddressEnabled, deliveryName, deliveryStreet, deliveryHouseNumber, deliveryPostalCode, deliveryCity, bestaetigtAt, unterwegsAt, geliefertAt, cancelledAt, invoiceId) VALUES (1, 0, '', 0, '', '', '', '', '', NULL, NULL, NULL, NULL, NULL)")
        db.query("SELECT COUNT(*) FROM orders").use { c -> c.moveToFirst(); assertEquals(1, c.getInt(0)) }
    }

    /** Orders get the customer's own order reference; existing orders keep all data and start with an empty one. */
    @Test fun migrate11To12() {
        helper.createDatabase("m3.db", 11).apply {
            execSQL("INSERT INTO customers (id, name, street, houseNumber, postalCode, city, country, email, phone, vatId, taxStatus, taxRelevant, notes, customerNumber) VALUES (1, 'TEST Maria Beispiel', 'Hauptstraße', '1', '67471', 'Elmstein', 'Deutschland', '', '', '', 'DOMESTIC_PRIVATE', 1, '', '10007')")
            execSQL("INSERT INTO orders (id, customerId, orderDate, notes, deliveryAddressEnabled, deliveryName, deliveryStreet, deliveryHouseNumber, deliveryPostalCode, deliveryCity, bestaetigtAt, unterwegsAt, geliefertAt, cancelledAt, invoiceId) VALUES (7, 1, 0, 'Hund im Hof', 0, '', '', '', '', '', NULL, NULL, NULL, NULL, NULL)")
            close()
        }
        val db = helper.runMigrationsAndValidate("m3.db", 12, true, MIGRATION_11_12)
        db.query("SELECT notes, customerReference FROM orders WHERE id = 7").use { c ->
            c.moveToFirst(); assertEquals("Hund im Hof", c.getString(0)); assertEquals("", c.getString(1))
        }
    }
}
