package de.chc.kontor.desktop

import de.chc.kontor.desktop.documents.Documents
import de.chc.kontor.desktop.domain.CsvLists
import de.chc.kontor.desktop.domain.PaymentsView
import de.chc.kontor.desktop.domain.PcExportLog
import de.chc.kontor.desktop.domain.PriceTableView
import de.chc.kontor.desktop.domain.StandLogic
import de.chc.kontor.desktop.stand.Stand
import de.chc.kontor.desktop.stand.StandFile
import java.io.File
import java.math.BigDecimal
import java.nio.file.Files
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Level A additions: payments view, price tables, Excel lists, e-invoice XML, PC export log. */
class LevelATest {
    private val stand: Stand by lazy { Stand.open(StandFile.read(TestStand.standFile(encrypted = false), null), Files.createTempDirectory("k").toFile()) }
    private val logic by lazy { StandLogic(stand, TestStand.TODAY) }

    @Test fun paymentsView() {
        val v = PaymentsView(logic)
        // Payments: 285 (2026-001), 100 (2026-002), 420 (Alt 2026-17) – newest first.
        assertEquals(listOf(BigDecimal("100.0"), BigDecimal("285.0"), BigDecimal("420.0")), v.received.map { BigDecimal.valueOf(it.payment.amount) })
        assertEquals(listOf("2026-002"), v.open.map { it.invoice.invoiceNumber })
        assertEquals(listOf("2026-002"), v.overdue.map { it.invoice.invoiceNumber })
        assertEquals(BigDecimal("145.00"), v.openTotal.setScale(2))
        assertEquals(16, v.daysOverdue(v.overdue.single()))
        assertEquals(BigDecimal("805.0"), v.receivedThisYear)
        assertEquals(BigDecimal.ZERO, v.receivedThisMonth.stripTrailingZeros().let { if (it.signum() == 0) BigDecimal.ZERO else it })
    }

    @Test fun priceTableGrid() {
        val t = PriceTableView.all(logic).single()
        assertEquals("Brennholz", t.name)
        assertEquals(listOf("Buche", "Eiche"), t.rows.map { it.label })
        assertEquals(listOf("Abholung", "Lieferung"), t.columns!!.map { it.label })
        assertEquals(95.0, t.cell(t.rows[0], t.columns!![1], null)!!.defaultUnitPriceNet)
        assertEquals(0.0, t.cell(t.rows[1], t.columns!![1], null)!!.defaultUnitPriceNet)
        // Products with only one of the two characteristics are not part of the table.
        assertEquals(setOf(10L, 11L, 12L, 13L), t.productIds)
    }

    @Test fun excelListsUseExportFormat() {
        val inv = CsvLists.invoices(logic)
        assertTrue(inv.startsWith("﻿Rechnungsnummer;Rechnungsdatum;"))
        assertTrue(inv.contains("\r\n"))
        // Drafts are not in the list; issued, cancelled, Storno and imported are.
        assertEquals(5, inv.trimEnd().split("\r\n").size - 1)
        val cust = CsvLists.customers(logic)
        assertTrue(cust.lines()[0].startsWith("﻿Kundennummer;Name;"))
        assertTrue(cust.contains("10002;TEST Gasthaus Linde GmbH;Marktplatz;7;69469;Weinheim"), cust)
        assertEquals(3, cust.trimEnd().split("\r\n").size - 1)
        val pay = CsvLists.payments(logic)
        assertEquals(3, pay.trimEnd().split("\r\n").size - 1)
        assertTrue(pay.contains("20.11.2026;2026-002;05.11.2026;TEST Gasthaus Linde GmbH;100,00"), pay)
        assertTrue(CsvLists.receipts(logic).contains("TEST Tankstelle"))
    }

    @Test fun embeddedXmlFromInvoicePdf() {
        val pdf = logic.invoicePdf(stand.data.invoiceById.getValue(1))!!
        val (name, xml) = assertNotNull(Documents.embeddedXml(pdf))
        assertEquals("factur-x.xml", name)
        assertTrue(String(xml).contains("TEST 2026-001"))
        assertNull(Documents.embeddedXml(TestStand.samplePdf("TEST ohne XML")))
    }

    @Test fun exportLogChainsLikeTheTablet() {
        val home = Files.createTempDirectory("kh").toFile()
        val log = PcExportLog(home)
        log.record("Datei gespeichert (PC)", "TEST.pdf", byteArrayOf(1, 2, 3), LocalDateTime.of(2026, 12, 6, 10, 0))
        log.record("Gedruckt (PC)", "TEST2.pdf | mit Trenner", null, LocalDateTime.of(2026, 12, 6, 10, 1))
        assertEquals(2, log.entries().size)
        assertEquals("TEST2.pdf / mit Trenner", log.entries()[1].detail)
        assertEquals("-", log.entries()[1].fileHash)
        assertNull(log.verify())
        val f = File(home, "protokoll/export-protokoll.txt")
        f.writeText(f.readText().replace("TEST.pdf", "FAKE.pdf"))
        assertEquals(1, log.verify())
    }

    @Test fun receivedEInvoiceIsReadable() {
        val r = stand.data.received.single()
        val inv = de.chc.rechnung.einvoice.EInvoiceReader.read(stand.file("received/${r.storedName}")!!)
        assertEquals("TEST-RE-4711", inv.number)
        assertEquals("TEST Sägewerk Beispiel GmbH", inv.seller.name)
        assertEquals(BigDecimal("416.50"), inv.grandTotal)
        assertTrue(inv.lines.isNotEmpty())
        assertTrue(inv.iban.isNotBlank())
    }

    @Test fun arrowKeysMoveTheSelection() {
        val st = de.chc.kontor.desktop.ui.AppState(de.chc.kontor.desktop.stand.StandStore(Files.createTempDirectory("kh").toFile()))
        var sel: Long? = null
        fun reg() { st.listNav = de.chc.kontor.desktop.ui.AppState.ListNav(listOf(5L, 3L, 9L), sel) { sel = it } }
        reg(); assertTrue(st.moveSelection(1)); assertEquals(5L, sel)
        reg(); st.moveSelection(1); assertEquals(3L, sel)
        reg(); st.moveSelection(1); reg(); st.moveSelection(1); assertEquals(9L, sel) // stops at the end
        reg(); st.moveSelection(-1); assertEquals(3L, sel)
        st.listNav = null; assertEquals(false, st.moveSelection(1))
    }

    @Test fun pcPreferencesPersist() {
        val home = Files.createTempDirectory("kh").toFile()
        val a = de.chc.kontor.desktop.ui.AppState(de.chc.kontor.desktop.stand.StandStore(home))
        assertEquals(null, a.legibleOverride); assertTrue(a.showHelp)
        a.setLegible(true); a.setHelp(false)
        val b = de.chc.kontor.desktop.ui.AppState(de.chc.kontor.desktop.stand.StandStore(home))
        assertEquals(true, b.legibleOverride); assertEquals(false, b.showHelp)
        b.setLegible(null)
        assertEquals(null, de.chc.kontor.desktop.ui.AppState(de.chc.kontor.desktop.stand.StandStore(home)).legibleOverride)
    }
}
