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
        val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        app.invoiceRepository.finalize(GuideSeed.draft(app, c, qty = 2.0))
        val file = SupportExport.create(app)
        val contents = BackupArchive.read(file.readBytes())
        assertFalse(contents.settingsJson.contains("Mustermann"))
        assertFalse(contents.settingsJson.contains("DE02"))
        val db = File(app.cacheDir, "check.db").apply { writeBytes(contents.database) }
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
        val raw = String(contents.database, Charsets.ISO_8859_1)
        assertFalse(raw.contains("Maria Beispiel"))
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
