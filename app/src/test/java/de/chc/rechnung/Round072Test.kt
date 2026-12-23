/* One test per class: the app keeps database and settings store per process (forkEvery = 1 gives each class a fresh one). */
package de.chc.rechnung

import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.domain.HomeSummary
import de.chc.rechnung.domain.KleinunternehmerLimit
import de.chc.rechnung.domain.backup.BackupArchive
import de.chc.rechnung.domain.backup.SupportExport
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.math.BigDecimal
import java.time.LocalDate

/** The support copy holds no names, addresses or business data, but keeps the amounts. */
@RunWith(AndroidJUnit4::class)
class SupportExportTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun nothingPersonalSurvives() = runBlocking {
        GuideSeed.base(app)
        val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA.copy(buyerReference = "TEST-991-LEITWEG"))
        val draftId = GuideSeed.draft(app, c, qty = 2.0)
        // 729 (review M3): a free line text, DATEV numbers, an offer text and a received e-invoice must not survive.
        val db0 = app.database
        db0.openHelper.writableDatabase.execSQL("INSERT INTO invoice_line_items (invoiceId, position, description, quantity, unit, unitPriceNet, taxRateType, attributeValuesJson) " +
            "VALUES ($draftId, 1, 'TEST Frei Gartenhaus Familie Zwiebelmann', 0, 'Stück', 0, 'REDUCED', '{}')")
        app.invoiceRepository.finalize(draftId)
        app.settingsRepository.saveDatev(de.chc.rechnung.data.DatevSettings(beraterNr = "1234567", mandantNr = "98765"))
        app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(introText = "TEST Hallo Frau Zwiebelmann"))
        app.database.openHelper.writableDatabase.execSQL("INSERT INTO received_invoices (storedName, originalName, receivedAt, sellerName, number, currency, syntax, sourceKind, isCreditNote, paid) " +
            "VALUES ('x.xml', 'TEST_Zwiebelmann_Rechnung.xml', 0, 'TEST Zwiebelmann Holz GmbH', 'ZW-4711', 'EUR', 'CII', 'XML', 0, 0)")
        // 764 (Termine): an appointment's title, notes, address and people must not survive either.
        app.database.openHelper.writableDatabase.execSQL("INSERT INTO appointments (id, title, kind, date, addressMode, street, houseNumber, postalCode, city, notes, status, phoneCalendar, createdAt) " +
            "VALUES (901, 'TEST Aufmaß Zwiebelmann', 'TERMIN', 0, 'OWN', 'TEST Zwiebelweg', '8', '12345', 'TEST Zwiebelstadt', 'TEST Schlüssel bei Zwiebelmann', 'PLANNED', 0, 0)")
        app.database.openHelper.writableDatabase.execSQL("INSERT INTO appointment_workers (appointmentId, worker) VALUES (901, 'TEST Zwiebelmann jun.')")
        // Schema 43: IBAN, an extra address and the address log must not survive.
        app.database.openHelper.writableDatabase.execSQL("UPDATE customers SET iban = 'DE89370400440532013000' WHERE id = $c")
        app.database.openHelper.writableDatabase.execSQL("INSERT INTO customer_addresses (customerId, label, street, houseNumber, postalCode, city) VALUES ($c, 'TEST Lager Zwiebelmann', 'TEST Zwiebelgasse', '3', '12345', 'TEST Zwiebelstadt')")
        app.database.openHelper.writableDatabase.execSQL("INSERT INTO customer_address_log (customerId, changedAt, oldAddress, newAddress, source) VALUES ($c, 1, 'TEST Alter Zwiebelweg 1', 'TEST Neuer Zwiebelweg 2', 'EDIT')")
        val file = SupportExport.create(app)
        val contents = BackupArchive.read(file.readBytes())
        assertFalse(contents.settingsJson.contains("Mustermann"))
        assertFalse(contents.settingsJson.contains("DE02"))
        val db = File(app.cacheDir, "check.db").apply { writeBytes(contents.database.bytes()) }
        SQLiteDatabase.openDatabase(db.path, null, SQLiteDatabase.OPEN_READONLY).use { d ->
            d.rawQuery("SELECT name, street, phone FROM customers", null).use { cur ->
                while (cur.moveToNext()) {
                    assertTrue(cur.getString(0).startsWith("Kunde "))
                    assertEquals("Musterstraße", cur.getString(1))
                    assertEquals("", cur.getString(2))
                }
            }
            d.rawQuery("SELECT customerSnapshotJson, issuerSnapshotJson FROM invoices WHERE invoiceNumber IS NOT NULL", null).use { cur ->
                assertTrue(cur.moveToFirst()); assertTrue(cur.isNull(0)); assertTrue(cur.isNull(1))
            }
            d.rawQuery("SELECT SUM(quantity * unitPriceNet) FROM invoice_line_items", null).use { cur ->
                cur.moveToFirst(); assertEquals(220.0, cur.getDouble(0), 0.001)
            }
        }
        val raw = String(contents.database.bytes(), Charsets.ISO_8859_1)
        assertFalse(raw.contains("Maria Beispiel"))
        for (secret in listOf("Zwiebelmann", "Zwiebelgasse", "Zwiebelweg", "TEST-991", "ZW-4711", "DE89370400440532013000")) assertFalse(secret, raw.contains(secret))
        for (secret in listOf("1234567", "98765", "Zwiebelmann")) assertFalse(secret, contents.settingsJson.contains(secret))
    }
}

/** Projection = turnover so far spread over the days gone by, extended to the year. */
@RunWith(AndroidJUnit4::class)
class LimitProjectionTest {
    @Test fun projection() {
        val s = KleinunternehmerLimit.Status(2026, BigDecimal("10000"), BigDecimal.ZERO)
        // 1 July 2026 = day 182 of 365 -> 10000 * 365 / 182 = 20055
        assertEquals(0, BigDecimal("20055").compareTo(KleinunternehmerLimit.projection(s, LocalDate.of(2026, 7, 1))))
        assertNull(KleinunternehmerLimit.projection(s, LocalDate.of(2026, 1, 5)))
    }
}
