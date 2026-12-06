/* One test per class: the app keeps database and settings store per process (forkEvery = 1 gives each class a fresh one). */
package de.chc.rechnung

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.belege.BankStatement
import de.chc.rechnung.belege.Belege
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.data.DatevSettings
import de.chc.rechnung.domain.HandoverCheck
import de.chc.rechnung.domain.TaxAdvisorExport
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.util.zip.ZipFile

/** 0.9.6 "Belege & Ausgaben": receipts and bank statements travel in the tax-advisor ZIP, with DATEV bookings and a checklist. TEST data only. */
@RunWith(AndroidJUnit4::class)
class BelegeExportTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun receiptsAndStatementsInExport(): Unit = runBlocking {
        GuideSeed.base(app)
        app.settingsRepository.saveDatev(DatevSettings(beraterNr = "29098", mandantNr = "55003"))
        val from = LocalDate.of(2026, 1, 1); val to = LocalDate.of(2026, 3, 31)
        // Receipt with a photo file, one without.
        val withPhoto = Belege.saveExpense(app, Expense(date = LocalDate.of(2026, 2, 5), supplier = "TEST Tankstelle", gross = 80.5, category = "FUEL"), null)
        Belege.file(app, "beleg_test.jpg").writeBytes(byteArrayOf(1, 2, 3))
        app.database.expenseDao().let { it.upsert(it.getById(withPhoto)!!.copy(fileName = "beleg_test.jpg")) }
        Belege.saveExpense(app, Expense(date = LocalDate.of(2026, 3, 1), supplier = "TEST Baumarkt", gross = 19.99, category = "TOOLS", paidWith = "BANK"), null)
        // Statement for January only.
        Belege.file(app, "ka_test.pdf").writeBytes("%PDF-1.4 TEST".toByteArray())
        app.database.bankStatementDao().upsert(BankStatement(year = 2026, month = 1, fileName = "ka_test.pdf"))

        val out = File(app.cacheDir, "export.zip")
        TaxAdvisorExport.writeZip(app, TaxAdvisorExport.Period(from, to, "Q1-2026"), TaxAdvisorExport.Options(includePdfs = false), out) { null }
        ZipFile(out).use { z ->
            val names = z.entries().toList().map { it.name }
            assertTrue(names.toString(), "Belege.csv" in names)
            assertTrue(names.toString(), names.any { it.startsWith("Belege/2026-02-05_TEST_Tankstelle_") && it.endsWith(".jpg") })
            assertTrue(names.toString(), names.any { it.startsWith("Kontoauszuege/2026-01_") && it.endsWith(".pdf") })
            assertTrue(names.toString(), "DATEV/EXTF_Buchungsstapel_Ausgaben_2026-02.csv" in names)
            val readme = z.getInputStream(z.getEntry("Liesmich.txt")).readBytes().toString(Charsets.UTF_8)
            assertTrue(readme, readme.contains("[x] Belege/Ausgaben: 2 (davon 1 ohne Foto)"))
            assertTrue(readme, readme.contains("[ ] Kontoauszüge: 1 – fehlen für 02/2026, 03/2026"))
        }
        val f = HandoverCheck.check(app, TaxAdvisorExport.Period(from, to, "Q1-2026"), LocalDate.of(2026, 4, 15))
        assertTrue(f.joinToString { it.text }, f.any { it.aboutBelege && it.text.contains("Kontoauszug fehlt für 02/2026, 03/2026") })
        assertTrue(f.any { it.aboutBelege && it.text.contains("1 Beleg(e) im Zeitraum ohne Foto") })
        // Deleting removes the file. Level B: the receipt was exported, so only a practice-data delete (force) may remove it.
        assertTrue(runCatching { Belege.deleteExpense(app, withPhoto) }.exceptionOrNull() is Belege.Locked)
        Belege.deleteExpense(app, withPhoto, force = true)
        assertTrue(!Belege.file(app, "beleg_test.jpg").exists())
    }
}
