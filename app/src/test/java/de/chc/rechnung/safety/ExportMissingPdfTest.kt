package de.chc.rechnung.safety

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.domain.ImportedInvoices
import de.chc.rechnung.domain.TaxAdvisorExport
import de.chc.rechnung.guide.GuideSeed
import java.io.File
import java.time.LocalDate
import java.util.zip.ZipFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The export for the tax adviser says which invoice has no PDF in it, and its lists stay complete. TEST data. */
@RunWith(AndroidJUnit4::class) @Config(sdk = [34])
class ExportMissingPdfTest {
    private val app = ApplicationProvider.getApplicationContext<RechnungApp>()
    private val zip = File(app.cacheDir, "missing.zip")
    private fun period(month: Int) = TaxAdvisorExport.Period(LocalDate.of(2026, month, 1), LocalDate.of(2026, month, 28), "TEST-$month")
    private fun files() = ZipFile(zip).use { z -> z.entries().asSequence().associate { it.name to z.getInputStream(it).readBytes().toString(Charsets.UTF_8) } }
    private fun marks(f: Map<String, String>) = f.getValue("Liesmich.txt").lines().map { it.trim() }.filter { "Ausgangsrechnungen:" in it || "fehlt die PDF" in it || "fehlen die PDF" in it }

    @Test fun theMissingOnesAreNamed(): Unit = runBlocking {
        GuideSeed.base(app); val customer = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val ids = (1..3).map { d -> GuideSeed.draft(app, customer).also { app.invoiceRepository.finalize(it, LocalDate.of(2026, 5, d)) } }
        suspend fun old(number: String) = ImportedInvoices.create(app, customer, number, LocalDate.of(2026, 5, 9), 50.0, 14, ImportedInvoices.PaidState.OPEN, 0.0, LocalDate.of(2026, 5, 9), null)
        old("TEST-ohne") // Never had a file: nothing is missing.
        val scans = listOf("TEST-da", "TEST-weg").map { n ->
            val id = old(n); val f = File(app.filesDir, "$n.pdf").apply { writeText("TEST scan") }
            app.database.openHelper.writableDatabase.execSQL("UPDATE invoices SET attachmentPath = '${f.path}' WHERE id = $id"); f }
        val numbers = ids.map { app.database.invoiceDao().getById(it)!!.invoiceNumber!! }
        suspend fun write(options: TaxAdvisorExport.Options = TaxAdvisorExport.Options(), pdf: suspend (Long) -> ByteArray?) = TaxAdvisorExport.writeZip(app, period(5), options, zip, pdf)

        assertEquals("all there", emptyList<String>(), write { "TEST".toByteArray() })
        val whole = files(); assertEquals(listOf("[x] Ausgangsrechnungen: 6 (Liste, Positionen, PDF)"), marks(whole))
        assertEquals(5, whole.keys.count { it.startsWith("PDF/") })

        // One cannot be drawn, one draws nothing, the scan of an old one is gone.
        scans[1].delete()
        val missing = write { id -> when (id) { ids[0] -> error("TEST"); ids[1] -> null; else -> "TEST".toByteArray() } }
        assertEquals(listOf(numbers[0], numbers[1], "Alt TEST-weg"), missing)
        val f = files()
        assertEquals(listOf("[ ] Ausgangsrechnungen: 6 (Liste, Positionen, PDF)", "Bei 3 Rechnungen fehlt die PDF-Datei: ${numbers[0]}, ${numbers[1]}, Alt TEST-weg. Die Listen und Summen sind vollständig."), marks(f))
        for (list in listOf("Rechnungen.csv", "Positionen.csv", "Zahlungen.csv", "Zusammenfassung.csv")) assertEquals(list, whole[list], f[list])
        assertEquals(2, f.keys.count { it.startsWith("PDF/") })

        // Too little memory for one drawing: named, not the end of the export.
        assertEquals(listOf(numbers[2], "Alt TEST-weg"), write { id -> if (id == ids[2]) throw OutOfMemoryError("TEST") else "TEST".toByteArray() })
        // Without PDFs nothing is missing.
        assertEquals(emptyList<String>(), write(TaxAdvisorExport.Options(includePdfs = false)) { null })
        assertEquals(listOf("[x] Ausgangsrechnungen: 6 (Liste, Positionen, PDF)"), marks(files()))
        // Leaving the page is not a missing PDF.
        assertThrows(CancellationException::class.java) { runBlocking { write { throw CancellationException("TEST") } } }
    }

    @Test fun theSentence() {
        assertEquals(null, TaxAdvisorExport.missingFiles(emptyList()))
        assertEquals("Bei 1 Rechnung fehlt die PDF-Datei: 2026-014. Die Listen und Summen sind vollständig.", TaxAdvisorExport.missingFiles(listOf("2026-014")))
        assertEquals("Bei 2 Rechnungen fehlt die PDF-Datei: 2026-014, 2026-031. Die Listen und Summen sind vollständig.", TaxAdvisorExport.missingFiles(listOf("2026-014", "2026-031")))
        val many = (1..15).map { "2026-%03d".format(it) }
        assertEquals("Bei 10 Rechnungen fehlt die PDF-Datei: ${many.take(10).joinToString(", ")}. Die Listen und Summen sind vollständig.", TaxAdvisorExport.missingFiles(many.take(10)))
        assertEquals("Bei 15 Rechnungen fehlt die PDF-Datei: ${many.take(10).joinToString(", ")} und 5 weitere. Die Listen und Summen sind vollständig.", TaxAdvisorExport.missingFiles(many))
    }
}
