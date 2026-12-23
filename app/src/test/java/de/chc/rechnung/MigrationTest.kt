package de.chc.rechnung

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.MIGRATION_10_11
import de.chc.rechnung.data.MIGRATION_11_12
import de.chc.rechnung.data.MIGRATION_12_13
import de.chc.rechnung.data.MIGRATION_13_14
import de.chc.rechnung.data.MIGRATION_14_15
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
            execSQL("INSERT INTO customers (id, name, street, postalCode, city, country, email, phone, vatId, taxStatus, taxRelevant, notes) VALUES (1, 'TEST Müller', 'Beispielstr. 9a', '12345', 'Musterstadt', 'Deutschland', '', '', '', 'DOMESTIC_PRIVATE', 1, '')")
            execSQL("INSERT INTO customers (id, name, street, postalCode, city, country, email, phone, vatId, taxStatus, taxRelevant, notes) VALUES (2, 'TEST Meier', 'Haus Muster', '12345', 'Musterstadt', 'Deutschland', '', '', '', 'DOMESTIC_PRIVATE', 1, '')")
            close()
        }
        val db = helper.runMigrationsAndValidate("m.db", 10, true, MIGRATION_9_10)
        db.query("SELECT street, houseNumber, customerNumber FROM customers ORDER BY id").use { c ->
            c.moveToFirst(); assertEquals("Beispielstr.", c.getString(0)); assertEquals("9a", c.getString(1)); assertEquals(true, c.isNull(2))
            c.moveToNext(); assertEquals("Haus Muster", c.getString(0)); assertEquals("", c.getString(1))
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

    /** "Angebote" module: new `offers`/`offer_line_items` tables, no existing data touched. */
    @Test fun migrate11To12() {
        helper.createDatabase("m3.db", 11).apply {
            execSQL("INSERT INTO customers (id, name, street, houseNumber, postalCode, city, country, email, phone, vatId, taxStatus, taxRelevant, notes, customerNumber) VALUES (1, 'TEST Maria Beispiel', 'Hauptstraße', '1', '67471', 'Elmstein', 'Deutschland', '', '', '', 'DOMESTIC_PRIVATE', 1, '', '10007')")
            close()
        }
        val db = helper.runMigrationsAndValidate("m3.db", 12, true, MIGRATION_11_12)
        db.query("SELECT COUNT(*) FROM customers").use { c -> c.moveToFirst(); assertEquals(1, c.getInt(0)) }
        db.execSQL("INSERT INTO offers (customerId, offerDate, validUntil, introText, closingText, notes, deliveryAddressEnabled, deliveryName, deliveryStreet, deliveryHouseNumber, deliveryPostalCode, deliveryCity, numberSeries) VALUES (1, 0, 30, '', '', '', 0, '', '', '', '', '', '')")
        db.query("SELECT COUNT(*) FROM offers").use { c -> c.moveToFirst(); assertEquals(1, c.getInt(0)) }
    }

    /** 0.7 F5: `units` table seeded, `products.unitId` backfilled by matching the existing free-text label; an unmatched label becomes a new custom unit. */
    @Test fun migrate12To13() {
        helper.createDatabase("m4.db", 12).apply {
            execSQL("INSERT INTO products (id, name, description, unit, defaultUnitPriceNet, defaultTaxRate, attributeValuesJson) VALUES (1, 'Buche, ofenfertig, Lieferung', '', 'Ster', 110.0, 'REDUCED', '{}')")
            execSQL("INSERT INTO products (id, name, description, unit, defaultUnitPriceNet, defaultTaxRate, attributeValuesJson) VALUES (2, 'Anfahrt', '', 'SRM', 20.0, 'STANDARD', '{}')")
            close()
        }
        val db = helper.runMigrationsAndValidate("m4.db", 13, true, MIGRATION_12_13)
        // Seeded units present, including "Ster".
        db.query("SELECT COUNT(*) FROM units WHERE label = 'Ster' AND type = 'VOLUME' AND isCustom = 0").use { c -> c.moveToFirst(); assertEquals(1, c.getInt(0)) }
        // Product 1's free-text "Ster" label resolves to the seeded unit, not a new custom one.
        db.query("SELECT u.label, u.isCustom FROM products p JOIN units u ON u.id = p.unitId WHERE p.id = 1").use { c ->
            c.moveToFirst(); assertEquals("Ster", c.getString(0)); assertEquals(0, c.getInt(1))
        }
        // Product 2's unmatched "SRM" label becomes its own new custom unit, not left pointing at nothing.
        db.query("SELECT u.label, u.isCustom, u.type FROM products p JOIN units u ON u.id = p.unitId WHERE p.id = 2").use { c ->
            c.moveToFirst(); assertEquals("SRM", c.getString(0)); assertEquals(1, c.getInt(1)); assertEquals("COUNT", c.getString(2))
        }
    }

    /** 0.7 F1: Steven's existing Holzart/Trocknungsgrad/Lieferart categories become one "Brennholz" price-matrix group; the existing product/price is untouched. */
    @Test fun migrate13To14() {
        helper.createDatabase("m5.db", 13).apply {
            execSQL("INSERT INTO attribute_categories (id, name, valueType, unit, sortOrder) VALUES (1, 'Holzart', 'SINGLE_SELECT', '', 0)")
            execSQL("INSERT INTO attribute_categories (id, name, valueType, unit, sortOrder) VALUES (2, 'Trocknungsgrad', 'SINGLE_SELECT', '', 1)")
            execSQL("INSERT INTO attribute_categories (id, name, valueType, unit, sortOrder) VALUES (3, 'Lieferart', 'SINGLE_SELECT', '', 2)")
            execSQL("INSERT INTO attribute_options (id, categoryId, label, sortOrder) VALUES (10, 1, 'Buche', 0)")
            execSQL("INSERT INTO attribute_options (id, categoryId, label, sortOrder) VALUES (20, 2, 'ofenfertig', 0)")
            execSQL("INSERT INTO attribute_options (id, categoryId, label, sortOrder) VALUES (30, 3, 'Abholung', 0)")
            execSQL("INSERT INTO units (id, label, type, isCustom, sortOrder) VALUES (1, 'Ster', 'VOLUME', 0, 0)")
            execSQL(
                "INSERT INTO products (id, name, description, unit, defaultUnitPriceNet, defaultTaxRate, attributeValuesJson, unitId) VALUES " +
                    "(1, 'Buche · ofenfertig · Abholung', '', 'Ster', 110.0, 'REDUCED', " +
                    "'{\"1\":{\"type\":\"option\",\"optionId\":10},\"2\":{\"type\":\"option\",\"optionId\":20},\"3\":{\"type\":\"option\",\"optionId\":30}}', 1)"
            )
            close()
        }
        val db = helper.runMigrationsAndValidate("m5.db", 14, true, MIGRATION_13_14)
        db.query("SELECT COUNT(*) FROM price_matrix_groups WHERE name = 'Brennholz' AND axis0CategoryId = 1 AND axis1CategoryId = 2 AND axis2CategoryId = 3 AND unitId = 1").use { c ->
            c.moveToFirst(); assertEquals(1, c.getInt(0))
        }
        db.query("SELECT defaultUnitPriceNet FROM products WHERE id = 1").use { c -> c.moveToFirst(); assertEquals(110.0, c.getDouble(0), 0.001) }
    }

    /** 0.7 H1: new nullable snapshot columns on `invoices`, existing rows untouched. */
    @Test fun migrate14To15() {
        helper.createDatabase("m6.db", 14).apply {
            execSQL(
                "INSERT INTO invoices (id, invoiceNumber, customerId, templateId, invoiceDate, performanceDate, paymentTermsDays, status, " +
                    "kleinunternehmerAtIssue, discountPercent, taxRelevant, deliveryAddressEnabled, deliveryName, deliveryStreet, deliveryHouseNumber, " +
                    "deliveryPostalCode, deliveryCity, notes, isImported, importedGrossTotal, attachmentPath, paymentType, installmentCount, " +
                    "installmentInterval, firstDueDate, invoiceYear, invoiceSeq, numberSeries, customerNumber, cancelsInvoiceId) VALUES " +
                    "(1, '2027-001', 1, 1, 0, NULL, 14, 'FINALIZED', 1, 0, 1, 0, '', '', '', '', '', '', 0, NULL, NULL, 'TRANSFER', 1, 'MONTHLY', NULL, 2027, 1, '', '10007', NULL)"
            )
            close()
        }
        val db = helper.runMigrationsAndValidate("m6.db", 15, true, MIGRATION_14_15)
        db.query("SELECT customerSnapshotJson, issuerSnapshotJson, invoiceNumber FROM invoices WHERE id = 1").use { c ->
            c.moveToFirst(); assertEquals(true, c.isNull(0)); assertEquals(true, c.isNull(1)); assertEquals("2027-001", c.getString(2))
        }
    }

    /** 29.11.2026: nullable `attributeSnapshotJson` on `invoices`, existing rows untouched. */
    @Test fun migrate15To16() {
        helper.createDatabase("m7.db", 15).apply {
            execSQL(
                "INSERT INTO invoices (id, invoiceNumber, customerId, templateId, invoiceDate, performanceDate, paymentTermsDays, status, " +
                    "kleinunternehmerAtIssue, discountPercent, taxRelevant, deliveryAddressEnabled, deliveryName, deliveryStreet, deliveryHouseNumber, " +
                    "deliveryPostalCode, deliveryCity, notes, isImported, importedGrossTotal, attachmentPath, paymentType, installmentCount, " +
                    "installmentInterval, firstDueDate, invoiceYear, invoiceSeq, numberSeries, customerNumber, cancelsInvoiceId, customerSnapshotJson, issuerSnapshotJson) VALUES " +
                    "(1, '2027-001', 1, 1, 0, NULL, 14, 'FINALIZED', 1, 0, 1, 0, '', '', '', '', '', '', 0, NULL, NULL, 'TRANSFER', 1, 'MONTHLY', NULL, 2027, 1, '', '10007', NULL, NULL, NULL)"
            )
            close()
        }
        val db = helper.runMigrationsAndValidate("m7.db", 16, true, de.chc.rechnung.data.MIGRATION_15_16)
        db.query("SELECT attributeSnapshotJson, invoiceNumber FROM invoices WHERE id = 1").use { c ->
            c.moveToFirst(); assertEquals(true, c.isNull(0)); assertEquals("2027-001", c.getString(1))
        }
    }

    /** 0.7.1: `invoices.paymentTerms` with default DAYS. */
    @Test fun migrate16To17() {
        helper.createDatabase("m8.db", 16).apply {
            execSQL(
                "INSERT INTO invoices (id, invoiceNumber, customerId, templateId, invoiceDate, performanceDate, paymentTermsDays, status, " +
                    "kleinunternehmerAtIssue, discountPercent, taxRelevant, deliveryAddressEnabled, deliveryName, deliveryStreet, deliveryHouseNumber, " +
                    "deliveryPostalCode, deliveryCity, notes, isImported, importedGrossTotal, attachmentPath, paymentType, installmentCount, " +
                    "installmentInterval, firstDueDate, invoiceYear, invoiceSeq, numberSeries, customerNumber, cancelsInvoiceId, customerSnapshotJson, issuerSnapshotJson, attributeSnapshotJson) VALUES " +
                    "(1, '2027-001', 1, 1, 0, NULL, 14, 'FINALIZED', 1, 0, 1, 0, '', '', '', '', '', '', 0, NULL, NULL, 'TRANSFER', 1, 'MONTHLY', NULL, 2027, 1, '', '10007', NULL, NULL, NULL, NULL)"
            )
            close()
        }
        val db = helper.runMigrationsAndValidate("m8.db", 17, true, de.chc.rechnung.data.MIGRATION_16_17)
        db.query("SELECT paymentTerms FROM invoices WHERE id = 1").use { c -> c.moveToFirst(); assertEquals("DAYS", c.getString(0)) }
    }

    @Test fun migrate17To18() {
        helper.createDatabase("m9.db", 17).close()
        val db = helper.runMigrationsAndValidate("m9.db", 18, true, de.chc.rechnung.data.MIGRATION_17_18)
        db.query("SELECT COUNT(*) FROM reminders").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
    }

    @Test fun migrate18To19() {
        helper.createDatabase("m10.db", 18).apply {
            execSQL("INSERT INTO customers (id, name, street, houseNumber, postalCode, city, country, email, phone, vatId, taxStatus, taxRelevant, notes, customerNumber) VALUES (1, 'TEST Amt', '', '', '', '', 'Deutschland', '', '', '', 'DOMESTIC_BUSINESS', 1, '', NULL)")
            close()
        }
        val db = helper.runMigrationsAndValidate("m10.db", 19, true, de.chc.rechnung.data.MIGRATION_18_19)
        db.query("SELECT buyerReference FROM customers WHERE id = 1").use { c -> c.moveToFirst(); assertEquals("", c.getString(0)) }
    }

    @Test fun migrate19To20() {
        helper.createDatabase("m11.db", 19).close()
        val db = helper.runMigrationsAndValidate("m11.db", 20, true, de.chc.rechnung.data.MIGRATION_19_20)
        db.query("SELECT COUNT(*) FROM received_invoices").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
    }

    @Test fun migrate20To21() {
        helper.createDatabase("m12.db", 20).close()
        val db = helper.runMigrationsAndValidate("m12.db", 21, true, de.chc.rechnung.data.MIGRATION_20_21)
        db.query("SELECT COUNT(*) FROM orders WHERE deliveryNoteNumber IS NOT NULL").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
    }

    @Test fun migrate21To22() {
        helper.createDatabase("m13.db", 21).apply {
            execSQL("INSERT INTO customers (id, name, street, houseNumber, postalCode, city, country, email, phone, vatId, taxStatus, taxRelevant, notes, customerNumber, buyerReference) VALUES (1, 'TEST Hof', 'Am Sportplatz', '', '12345', 'Musterstadt', 'Deutschland', '', '', '', 'DOMESTIC_PRIVATE', 1, '', NULL, '')")
            close()
        }
        val db = helper.runMigrationsAndValidate("m13.db", 22, true, de.chc.rechnung.data.MIGRATION_21_22)
        db.query("SELECT noHouseNumber FROM customers WHERE id = 1").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
    }

    @Test fun migrate22To23() {
        helper.createDatabase("m14.db", 22).close()
        val db = helper.runMigrationsAndValidate("m14.db", 23, true, de.chc.rechnung.data.MIGRATION_22_23)
        db.query("SELECT COUNT(*) FROM customers WHERE isDraft = 1").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
    }

    @Test fun migrate23To24() {
        helper.createDatabase("m15.db", 23).close()
        val db = helper.runMigrationsAndValidate("m15.db", 24, true, de.chc.rechnung.data.MIGRATION_23_24)
        db.execSQL("INSERT INTO expenses (date, supplier, receiptNumber, gross, taxRate, category, paidWith, note, fileName, inputTaxDeductible, createdAt) VALUES (20500, 'TEST Tankstelle', '', 80.5, 'STANDARD', 'FUEL', 'CASH', '', NULL, 0, 0)")
        db.query("SELECT COUNT(*) FROM expenses").use { c -> c.moveToFirst(); assertEquals(1, c.getInt(0)) }
        db.query("SELECT COUNT(*) FROM bank_statements").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
    }

    @Test fun migrate24To25() {
        helper.createDatabase("m16.db", 24).apply {
            execSQL("INSERT INTO customers (name, street, houseNumber, postalCode, city, country, email, phone, vatId, taxStatus, taxRelevant, notes, customerNumber, buyerReference, noHouseNumber, isDraft) VALUES ('TEST Alt', '', '', '', '', 'DE', '', '', '', 'DOMESTIC_PRIVATE', 1, '', '10001', '', 0, 0)")
            close()
        }
        val db = helper.runMigrationsAndValidate("m16.db", 25, true, de.chc.rechnung.data.MIGRATION_24_25)
        // Existing rows start at rev 0; the triggers exist and stamp the first change.
        db.query("SELECT rev FROM customers").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
        db.execSQL("INSERT INTO device_info (id, deviceId) VALUES (1, 'android-test')")
        db.execSQL("UPDATE customers SET phone = '+49 1' WHERE name = 'TEST Alt'")
        db.query("SELECT rev, changedBy, changedAt > 0 FROM customers").use { c ->
            c.moveToFirst(); assertEquals(1, c.getInt(0)); assertEquals("android-test", c.getString(1)); assertEquals(1, c.getInt(2))
        }
    }

    @Test fun migrate25To26() {
        helper.createDatabase("m17.db", 25).apply {
            execSQL("INSERT INTO customers (name, street, houseNumber, postalCode, city, country, email, phone, vatId, taxStatus, taxRelevant, notes, customerNumber, buyerReference, noHouseNumber, isDraft) VALUES ('TEST Alt', '', '', '12345', 'TEST Ort', 'DE', '', '', '', 'DOMESTIC_PRIVATE', 1, '', '10001', '', 0, 0)")
            close()
        }
        val db = helper.runMigrationsAndValidate("m17.db", 26, true, de.chc.rechnung.data.MIGRATION_25_26)
        db.query("SELECT postalConfirmed FROM customers").use { c -> c.moveToFirst(); assertEquals("", c.getString(0)) }
        for (t in listOf("invoices", "orders", "offers")) db.query("SELECT COUNT(deliveryPostalConfirmed) FROM $t").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
    }

    @Test fun migrate26To27() {
        helper.createDatabase("m18.db", 26).apply {
            execSQL("INSERT INTO products (name, description, unit, defaultUnitPriceNet, defaultTaxRate, attributeValuesJson, unitId) VALUES ('Lieferung bis 25 km', '', 'pauschal', 0.0, 'REDUCED', '{}', 0)")
            execSQL("INSERT INTO products (name, description, unit, defaultUnitPriceNet, defaultTaxRate, attributeValuesJson, unitId) VALUES ('TEST Anzünder', '', 'Stück', 2.5, 'STANDARD', '{}', 0)")
            close()
        }
        val db = helper.runMigrationsAndValidate("m18.db", 27, true, de.chc.rechnung.data.MIGRATION_26_27)
        db.query("SELECT name, catalogGroup FROM products ORDER BY name").use { c ->
            c.moveToFirst(); assertEquals("Lieferung bis 25 km", c.getString(0)); assertEquals("Lieferung", c.getString(1))
            c.moveToNext(); assertEquals("", c.getString(1))
        }
    }

    @Test fun migrate27To28() {
        helper.createDatabase("m19.db", 27).apply { close() }
        val db = helper.runMigrationsAndValidate("m19.db", 28, true, de.chc.rechnung.data.MIGRATION_27_28)
        db.query("SELECT COUNT(issuedPdfSha256), COUNT(reversesPaymentId) FROM invoices, payments").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
    }

    @Test fun migrate28To29() {
        helper.createDatabase("m20.db", 28).apply { close() }
        val db = helper.runMigrationsAndValidate("m20.db", 29, true, de.chc.rechnung.data.MIGRATION_28_29)
        db.query("SELECT COUNT(performanceEndDate), COUNT(recurringId) FROM invoices").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
        db.query("SELECT COUNT(*) FROM recurring_invoices, recurring_invoice_lines").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
    }

    @Test fun migrate29To30() {
        helper.createDatabase("m21.db", 29).apply { close() }
        val db = helper.runMigrationsAndValidate("m21.db", 30, true, de.chc.rechnung.data.MIGRATION_29_30)
        db.query("SELECT COUNT(introText) FROM invoices").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
        db.query("SELECT COUNT(introText) FROM recurring_invoices").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
    }

    @Test fun migrate30To31() {
        helper.createDatabase("m22.db", 30).apply { close() }
        val db = helper.runMigrationsAndValidate("m22.db", 31, true, de.chc.rechnung.data.MIGRATION_30_31)
        db.query("SELECT COUNT(*) FROM invoices WHERE invoiceKind <> 'NORMAL' OR advanceLabel <> ''").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
        db.query("SELECT COUNT(deductsInvoiceId) FROM invoice_line_items").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
    }

    @Test fun migrate31To32() {
        helper.createDatabase("m23.db", 31).apply { close() }
        val db = helper.runMigrationsAndValidate("m23.db", 32, true, de.chc.rechnung.data.MIGRATION_31_32)
        db.query("SELECT COUNT(*) FROM invoices WHERE deductionsCombined <> 0").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
    }
}
