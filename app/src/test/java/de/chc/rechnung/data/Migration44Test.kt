package de.chc.rechnung.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Schema 44: offers and bank lines keep their data, the new links are empty; request keys are unique. TEST data only. */
@RunWith(AndroidJUnit4::class)
class Migration44Test {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test fun migrates43to44() {
        helper.createDatabase("m44.db", 43).use {
            it.execSQL("INSERT INTO bank_lines (id, bookingDate, amount, counterparty, iban, reference, dedupeKey, source, status, importedAt) " +
                "VALUES (4, '2026-12-01', -25.5, 'TEST Baumarkt', '', 'TEST', 'k1', 'CSV', 'NEW', 0)")
        }
        helper.runMigrationsAndValidate("m44.db", 44, true, MIGRATION_43_44).use { db ->
            db.query("SELECT amount FROM bank_lines WHERE id = 4").use { c -> c.moveToFirst(); assertEquals(-25.5, c.getDouble(0), 0.001) }
            db.execSQL("PRAGMA foreign_keys = ON")
            db.execSQL("INSERT INTO received_invoices (id, storedName, originalName, receivedAt, sellerName, number, currency, syntax, sourceKind, isCreditNote, paid) " +
                "VALUES (3, 'x.xml', 'x.xml', 0, 'TEST Lieferant', '1', 'EUR', 'CII', 'XML', 0, 0)")
            val link = "INSERT INTO bank_line_links (bankLineId, receivedInvoiceId, amount, createdAt) VALUES (4, 3, 25.5, 0)"
            db.execSQL(link)
            assertTrue("same link twice", runCatching { db.execSQL(link) }.isFailure)
            db.execSQL("DELETE FROM received_invoices WHERE id = 3")
            db.query("SELECT COUNT(*) FROM bank_line_links").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
            db.query("SELECT COUNT(*) FROM offers WHERE orderId IS NOT NULL").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
            db.execSQL("INSERT INTO request_keys (requestKey, kind, recordId, createdAt) VALUES ('a', 'timeEntry', 1, 0)")
            assertTrue(runCatching { db.execSQL("INSERT INTO request_keys (requestKey, kind, recordId, createdAt) VALUES ('a', 'timeEntry', 2, 0)") }.isFailure)
        }
    }
}
