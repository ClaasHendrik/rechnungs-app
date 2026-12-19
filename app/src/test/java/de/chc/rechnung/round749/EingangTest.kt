package de.chc.rechnung.round749

import de.chc.rechnung.belege.bank.BankImport
import de.chc.rechnung.eingang.Eingang
import de.chc.rechnung.eingang.Eingang.Art
import de.chc.rechnung.eingang.Eingang.Ziel
import de.chc.rechnung.einvoice.EInvoiceReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4

/** 749 (Z, M #12): what Kontor guesses for a shared file, and which targets it offers. TEST data only. */
@RunWith(AndroidJUnit4::class)
class EingangTest {
    private fun res(name: String) = javaClass.classLoader!!.getResourceAsStream(name)!!.readBytes()
    private fun art(bytes: ByteArray, name: String) = Eingang.erkenne(bytes, name,
        isEInvoice = { runCatching { EInvoiceReader.read(it) }.isSuccess }, isCamt = { BankImport.isCamt(it) })

    @Test fun recognisesEachKind() {
        assertEquals(Art.E_RECHNUNG, art(res("einvoice/ubl-xrechnung-sample.xml"), "rechnung.xml"))
        assertEquals(Art.PDF, art(res("einvoice/skia-sample.pdf"), "quittung.pdf"))
        assertEquals(Art.KONTOAUSZUG, art(Testdateien.camt(), "auszug.xml"))
        assertEquals(Art.KONTOAUSZUG, art(Testdateien.bankCsv(), "umsaetze.csv"))
        assertEquals(Art.TABELLE, art(Testdateien.kundenCsv(), "kunden.csv"))
        assertEquals(Art.TABELLE, art(Testdateien.kundenCsv(), "")) // no name: the content decides
        assertEquals(Art.TABELLE, art(de.chc.rechnung.round747.TestXlsx.build(listOf(listOf("Name", "Ort"), listOf("TEST A", "TEST B"))), "liste.xlsx"))
        assertEquals(Art.TABELLE, art(byteArrayOf(0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte()), "alt.xls"))
        assertEquals(Art.UNBEKANNT, art("<html><body>TEST</body></html>".toByteArray(), "seite.xml"))
        assertEquals(Art.UNBEKANNT, art(byteArrayOf(1, 2, 3, 4, 5), "bild.bin"))
    }

    @Test fun zugferdPdfCountsAsEInvoice() {
        assertEquals(Art.E_RECHNUNG, Eingang.erkenne("%PDF-1.7 TEST".toByteArray(), "re.pdf", isEInvoice = { true }, isCamt = { false }))
        // A reader that throws must not stop the guess.
        assertEquals(Art.PDF, Eingang.erkenne("%PDF-1.7 TEST".toByteArray(), "re.pdf", isEInvoice = { error("kaputt") }, isCamt = { false }))
    }

    @Test fun targetsFollowTheBelegeSwitch() {
        assertEquals(listOf(Ziel.BELEG, Ziel.ALTE_RECHNUNG_PDF), Eingang.ziele(Art.PDF, belege = true))
        assertEquals(listOf(Ziel.ALTE_RECHNUNG_PDF), Eingang.ziele(Art.PDF, belege = false))
        assertEquals(listOf(Ziel.KONTOAUSZUG), Eingang.ziele(Art.KONTOAUSZUG, belege = true))
        assertTrue(Eingang.ziele(Art.KONTOAUSZUG, belege = false).isEmpty())
        assertTrue(Eingang.keinZiel(Art.KONTOAUSZUG).contains("Zusatzbereiche"))
        assertEquals(Ziel.KUNDEN, Eingang.ziele(Art.TABELLE, belege = false).first())
        assertTrue(Ziel.KONTOAUSZUG !in Eingang.ziele(Art.TABELLE, belege = false))
        assertEquals(listOf(Ziel.E_RECHNUNG), Eingang.ziele(Art.E_RECHNUNG, belege = false))
    }

    @Test fun handOverIsTakenOnceAndOnlyByItsTarget() {
        val u = Eingang.Uebergabe(Ziel.KUNDEN, android.net.Uri.EMPTY, "TEST.csv", byteArrayOf(1))
        Eingang.uebergeben(u)
        assertNull(Eingang.abholen(Ziel.BELEG))
        assertEquals(u, Eingang.abholen(Ziel.KUNDEN))
        assertNull(Eingang.abholen(Ziel.KUNDEN))
    }
}

/** TEST files shared by the 749 tests. */
object Testdateien {
    fun kundenCsv() = ("Firma;Straße;PLZ;Ort\n" +
        "TEST Bäckerei Korn;Mühlweg 3;12345;TEST Dorf\n" +
        "TEST Hof Linde;Am Hang 7;54321;TEST Stadt\n").toByteArray(Charsets.UTF_8)

    fun bankCsv() = ("\"Kontonummer\";\"DE00 TEST\"\n\n" +
        "\"Buchungstag\";\"Valutadatum\";\"Buchungstext\";\"Verwendungszweck\";\"Beguenstigter/Zahlungspflichtiger\";\"IBAN\";\"Betrag\";\"Waehrung\"\n" +
        "\"05.12.26\";\"05.12.26\";\"GUTSCHRIFT\";\"RE TEST-1\";\"TEST Maria Beispiel\";\"DE00TEST0000000001\";\"120,00\";\"EUR\"\n").toByteArray(Charsets.UTF_8)

    fun camt() = """<?xml version="1.0" encoding="UTF-8"?>
<Document xmlns="urn:iso:std:iso:20022:tech:xsd:camt.053.001.08">
 <BkToCstmrStmt><Stmt><Id>TEST-1</Id>
  <Ntry><Amt Ccy="EUR">120.00</Amt><CdtDbtInd>CRDT</CdtDbtInd><BookgDt><Dt>2026-12-05</Dt></BookgDt><AcctSvcrRef>TEST-749-1</AcctSvcrRef>
   <NtryDtls><TxDtls><RltdPties><Dbtr><Pty><Nm>TEST Maria Beispiel</Nm></Pty></Dbtr></RltdPties>
    <RmtInf><Ustrd>Rechnung TEST-1</Ustrd></RmtInf></TxDtls></NtryDtls></Ntry>
 </Stmt></BkToCstmrStmt></Document>""".toByteArray()
}
