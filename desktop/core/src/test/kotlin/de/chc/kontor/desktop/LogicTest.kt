package de.chc.kontor.desktop

import de.chc.kontor.desktop.domain.StandLogic
import de.chc.kontor.desktop.stand.Stand
import de.chc.kontor.desktop.stand.StandFile
import de.chc.rechnung.domain.InvoiceListView
import de.chc.rechnung.domain.TaxAdvisorExport
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.nio.file.Files
import java.time.LocalDate
import java.util.zip.ZipInputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LogicTest {
    private val logic by lazy { StandLogic(stand, TestStand.TODAY) }

    @Test fun homeShowsWhatTheTabletShows() {
        val h = logic.home
        // 2026-002: 245,00 € (Kleinunternehmer, no VAT) minus 100 € paid, due 19.11. → overdue, reminder ran until 05.12.
        assertEquals(1, h.overdue.size)
        assertEquals("2026-002 · TEST Gasthaus Linde GmbH", h.overdue[0].title)
        assertTrue(h.overdue[0].detail.contains("145,00"), h.overdue[0].detail)
        assertTrue(h.overdue[0].detail.contains("Zahlungserinnerung läuft bis 05.12.2026"), h.overdue[0].detail)
        assertEquals(1, h.drafts.size)
        assertEquals(1, h.ordersToDeliver.size)
        assertEquals(1, h.offersExpiring.size)
        assertEquals(listOf("TEST Neukunde Entwurf"), h.draftCustomers.map { it.title })
        // 2026: 285 + 245 + 95 - 95 + 420 (imported)
        assertEquals(BigDecimal("950.00"), h.revenueThisYear)
    }

    @Test fun invoiceListUsesSharedViews() {
        val rows = logic.invoiceRows
        assertEquals(listOf("2026-002"), InvoiceListView.apply(rows, InvoiceListView.View.OVERDUE, InvoiceListView.Sort.DATE, true).map { it.invoice.invoiceNumber })
        assertEquals(1, InvoiceListView.apply(rows, InvoiceListView.View.DRAFTS, InvoiceListView.Sort.DATE, true).size)
        assertEquals(2, InvoiceListView.apply(rows, InvoiceListView.View.CANCELLED, InvoiceListView.Sort.DATE, true).size)
    }

    @Test fun limitCountsNetTurnover() {
        assertEquals(BigDecimal("950.00"), logic.limit.thisYear)
    }

    @Test fun exportZipHasTheTabletsLayout() {
        val period = TaxAdvisorExport.Period(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), "11-2026")
        val out = ByteArrayOutputStream()
        TaxAdvisorExport.writeZip(logic.exportSource, period, TaxAdvisorExport.Options(), out)
        val entries = linkedMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(out.toByteArray())).use { z -> while (true) { val e = z.nextEntry ?: break; entries[e.name] = z.readBytes() } }
        for (n in listOf("Rechnungen.csv", "Positionen.csv", "Zahlungen.csv", "Zusammenfassung.csv", "Liesmich.txt", "Belege.csv",
            "PDF/Rechnung_2026-001.pdf", "PDF/Rechnung_2026-002.pdf", "PDF/Rechnung_2026-003_STORNIERT.pdf", "PDF/Rechnung_2026-004_STORNORECHNUNG.pdf",
            "Eingangsrechnungen.csv", "Eingangsrechnungen/1_TEST-RE-4711.xml", "DATEV/Liesmich_DATEV.txt")) assertTrue(n in entries, "$n missing: ${entries.keys}")
        assertTrue(entries.keys.any { it.startsWith("Kontoauszuege/2026-11_") })
        assertTrue(entries.keys.any { it.startsWith("Belege/2026-11-08_TEST_Tankstelle_1") })
        assertTrue(entries.keys.any { it.startsWith("DATEV/EXTF_Buchungsstapel") }, entries.keys.toString())
        val invoices = String(entries.getValue("Rechnungen.csv"), Charsets.UTF_8)
        assertTrue(invoices.contains("2026-002;05.11.2026;05.11.2026;Abgeschlossen;TEST Gasthaus Linde GmbH"), invoices)
        val positions = String(entries.getValue("Positionen.csv"), Charsets.UTF_8)
        assertTrue(positions.contains("Brennholz Buche"), positions) // attribute summary from the frozen/live catalogue
        // D-W13 (tablet 722): readable PDF next to the XML original, with the tablet's header and the check result.
        val lf = entries["Eingangsrechnungen/1_TEST-RE-4711_Lesefassung.pdf"]
        assertTrue(lf != null, "Lesefassung missing: ${entries.keys}")
        System.getProperty("kontor.shotsDir")?.let { java.io.File(it).apply { mkdirs() }.resolve("lesefassung-test.pdf").writeBytes(lf!!) }
        val text = org.apache.pdfbox.Loader.loadPDF(lf).use { org.apache.pdfbox.text.PDFTextStripper().getText(it) }
        assertTrue(text.contains("Maßgeblich ist die Originaldatei"), text)
        assertTrue(text.contains("Plausibilitätsprüfung durch Kontor"), text)
        assertTrue(text.contains("Original: TEST-RE-4711.xml"), text)
        assertTrue(String(entries.getValue("Liesmich.txt"), Charsets.UTF_8).contains("_Lesefassung.pdf"))
    }

    @Test fun completenessCheck() {
        val period = TaxAdvisorExport.Period(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), "11-2026")
        val texts = logic.handoverCheck(period).map { it.text }
        assertTrue(texts.any { it.startsWith("Rechnung 2026-002 (TEST Gasthaus Linde GmbH) ist überfällig") }, texts.toString())
        assertTrue(texts.any { it.contains("Eingangsrechnung TEST-RE-4711") })
        assertTrue(texts.any { it.contains("1 Beleg(e) im Zeitraum ohne Foto") })
        val noPc = StandLogic(Stand.open(StandFile.read(TestStand.standFile(encrypted = false, withPc = false), null), Files.createTempDirectory("k").toFile()), TestStand.TODAY)
        assertTrue(noPc.handoverCheck(period).first().text.contains("keine Rechnungs-PDFs"))
    }

    companion object {
        val stand: Stand by lazy { Stand.open(StandFile.read(TestStand.standFile(encrypted = false), null), Files.createTempDirectory("k").toFile()) }
    }
}
