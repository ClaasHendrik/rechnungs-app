/* One test per class: the app keeps database and settings store per process (forkEvery = 1 gives each class a fresh one). */
package de.chc.rechnung.round747

import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.Belege
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.belege.ExpenseLine
import de.chc.rechnung.belege.MIGRATION_36_37
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.DatevSettings
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.TaxAdvisorExport
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.util.zip.ZipFile

/** Schema 37: one receipt over two VAT rates is exported as two parts (CSV rows + DATEV bookings). TEST data only. */
@RunWith(AndroidJUnit4::class)
class BelegeSplitExportTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun splitReceiptBooksPerRate(): Unit = runBlocking {
        GuideSeed.base(app)
        app.settingsRepository.saveDatev(DatevSettings(beraterNr = "29098", mandantNr = "55003"))
        val receipt = Expense(date = LocalDate.of(2026, 2, 5), supplier = "TEST Baumarkt", gross = 50.70, inputTaxDeductible = true)
        val lines = listOf(
            ExpenseLine(expenseId = 0, taxRate = TaxRateType.STANDARD, gross = 40.0, category = "TOOLS"),
            ExpenseLine(expenseId = 0, taxRate = TaxRateType.REDUCED, gross = 10.70, category = "MATERIAL"),
        )
        val id = Belege.saveExpense(app, receipt, null, lines = lines)
        assertEquals(2, app.database.expenseLineDao().forExpense(id).size)
        // Parts that do not add up are refused.
        assertTrue(runCatching { Belege.saveExpense(app, receipt.copy(id = id, gross = 60.0), null, lines = lines) }.isFailure)

        val out = File(app.cacheDir, "export.zip")
        val from = LocalDate.of(2026, 1, 1); val to = LocalDate.of(2026, 3, 31)
        TaxAdvisorExport.writeZip(app, TaxAdvisorExport.Period(from, to, "Q1-2026"), TaxAdvisorExport.Options(includePdfs = false), out) { null }
        ZipFile(out).use { z ->
            val csv = z.getInputStream(z.getEntry("Belege.csv")).readBytes().toString(Charsets.UTF_8)
            val rows = csv.lines().filter { it.contains("TEST Baumarkt") }
            assertEquals(csv, 2, rows.size)
            assertTrue(csv, rows[0].contains("19 %") && rows[0].contains("40,00") && rows[0].contains("33,61") && rows[0].endsWith("Teil 1 von 2"))
            assertTrue(csv, rows[1].contains("7 %") && rows[1].contains("10,70") && rows[1].contains("10,00") && rows[1].endsWith("Teil 2 von 2"))
            val datev = z.getInputStream(z.getEntry("DATEV/EXTF_Buchungsstapel_Ausgaben_2026-02.csv")).readBytes().toString(Charsets.ISO_8859_1)
            val bookings = datev.lines().filter { it.contains("Baumarkt") }
            assertEquals(datev, 2, bookings.size)
            assertTrue(datev, bookings.any { it.startsWith("40,00;") } && bookings.any { it.startsWith("10,70;") })
            assertTrue(datev, bookings.any { it.contains(";4985;") } && bookings.any { it.contains(";3200;") })
        }
    }
}

/** Schema 37, Level B: changing the split of an exported receipt needs a reason and is logged. */
@RunWith(AndroidJUnit4::class)
class BelegeSplitCorrectionTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun changedSplitOfExportedReceiptIsLogged(): Unit = runBlocking {
        val id = Belege.saveExpense(app, Expense(date = LocalDate.of(2026, 2, 5), supplier = "TEST Markt", gross = 30.0, inputTaxDeductible = true), null)
        app.database.expenseDao().markExported(listOf(id), System.currentTimeMillis())
        val e = app.database.expenseDao().getById(id)!!
        val lines = listOf(
            ExpenseLine(expenseId = id, taxRate = TaxRateType.STANDARD, gross = 20.0, category = "OFFICE"),
            ExpenseLine(expenseId = id, taxRate = TaxRateType.REDUCED, gross = 10.0, category = "OTHER"),
        )
        val refused = runCatching { Belege.saveExpense(app, e, null, lines = lines) }.exceptionOrNull()
        assertTrue(refused is Belege.ReasonRequired && refused.changes.any { it.field == "lines" })
        Belege.saveExpense(app, e, null, "TEST zwei Steuersätze übersehen", lines = lines)
        val c = app.database.expenseDao().corrections(id).single { it.field == "lines" }
        assertEquals("keine", c.oldValue)
        assertTrue(c.newValue, c.newValue.startsWith("19 % Bürobedarf 20,00 € + 7 % Sonstiges 10,00 €"))
        // Saving again with the same split changes nothing.
        Belege.saveExpense(app, app.database.expenseDao().getById(id)!!, null, lines = lines)
        assertEquals(1, app.database.expenseDao().corrections(id).count { it.field == "lines" })
    }
}

@RunWith(AndroidJUnit4::class)
class BelegeMigration37Test {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test fun migrate36To37KeepsReceipts() {
        helper.createDatabase("b37.db", 36).apply {
            execSQL("INSERT INTO expenses (id, date, supplier, receiptNumber, gross, taxRate, category, paidWith, note, fileName, inputTaxDeductible, createdAt) " +
                "VALUES (1, 20490, 'TEST Tankstelle', '', 80.5, 'STANDARD', 'FUEL', 'CASH', '', NULL, 1, 0)")
            close()
        }
        val db = helper.runMigrationsAndValidate("b37.db", 37, true, MIGRATION_36_37)
        db.query("SELECT supplier, gross, taxRate FROM expenses").use { c ->
            c.moveToFirst(); assertEquals("TEST Tankstelle", c.getString(0)); assertEquals(80.5, c.getDouble(1), 0.0); assertEquals("STANDARD", c.getString(2))
        }
        db.query("SELECT COUNT(*) FROM expense_lines").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
        db.query("SELECT COUNT(*) FROM bank_lines").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
    }
}
