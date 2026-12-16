/* One test per class: the app keeps database and settings store per process (forkEvery = 1 gives each class a fresh one). */
package de.chc.rechnung.pc

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.domain.TaxAdvisorExport
import de.chc.rechnung.domain.backup.PcExport
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * R2 step 1 (desktop request 06.12.2026): writes the TEST "Stand" for the desktop session to
 * app/build/pc-fixture/ — the PC file (.rabk, password [PcFixtureSeed.PASSWORD]) and the tax-advisor
 * ZIP for 01.11.–30.11.2026 with DATEV on. The committed copy lives in
 * app/src/test/resources/pc-fixture/ (copy it over by hand after a schema/format change; see its README).
 * PDFs are placeholders (Robolectric has no android.graphics.pdf); invoice PDFs are the same bytes in both files.
 */
@RunWith(AndroidJUnit4::class)
class PcFixtureGenerator {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun writeFixture(): Unit = runBlocking {
        PcFixtureSeed.seed(app)
        val out = File("build/pc-fixture").apply { deleteRecursively(); mkdirs() }
        val pc = PcExport.create(app, PcFixtureSeed.PASSWORD, PcFixtureSeed.PlaceholderRenderer, LocalDateTime.of(2026, 12, 1, 10, 0))
        pc.file.copyTo(File(out, "Kontor_fuer_PC_TEST.rabk"), overwrite = true)

        val numbers = app.database.invoiceDao().getAll().associate { it.id to it }
        val tax = File(out, "Steuerberater_TEST_2026-11.zip")
        TaxAdvisorExport.writeZip(app, TaxAdvisorExport.Period(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), "2026-11"),
            TaxAdvisorExport.Options(includePdfs = true), tax) { id ->
            val inv = numbers[id] ?: return@writeZip null
            val type = if (inv.isStornoInvoice) PcExport.DocType.STORNO else PcExport.DocType.INVOICE
            PcFixtureSeed.PlaceholderRenderer.render(app, PcExport.DocRef(type, id, inv.invoiceNumber ?: return@writeZip null))?.bytes
        }
        assertTrue(tax.length() > 0)
        println("PC fixture: ${out.absolutePath} (${pc.documents} documents)")
    }
}
