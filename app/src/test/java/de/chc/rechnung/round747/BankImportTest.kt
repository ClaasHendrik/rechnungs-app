/* One test per class: the app keeps database and settings store per process (forkEvery = 1 gives each class a fresh one). */
package de.chc.rechnung.round747

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BankLineStatus
import de.chc.rechnung.belege.bank.BankImport
import de.chc.rechnung.domain.OpenInvoiceList
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Belege item 4: CSV statements – header search, German numbers, guessed mapping. TEST data only. */
class BankCsvTest {
    @Test fun sparkasseLikeCsv() {
        val csv = """
            "Kontonummer";"DE00 TEST"
            "Zeitraum";"01.12.2026 - 18.12.2026"

            "Buchungstag";"Valutadatum";"Buchungstext";"Verwendungszweck";"Beguenstigter/Zahlungspflichtiger";"IBAN";"Betrag";"Waehrung"
            "05.12.26";"05.12.26";"GUTSCHRIFT";"RE 2026-001 Brennholz";"TEST Maria Beispiel";"DE00TEST0000000001";"1.234,56";"EUR"
            "06.12.26";"06.12.26";"LASTSCHRIFT";"Strom Dezember";"TEST Stadtwerke";"DE00TEST0000000002";"-80,00";"EUR"
        """.trimIndent().toByteArray(Charsets.UTF_8)
        val parsed = BankImport.parseCsv(csv)
        val m = BankImport.guessMapping(parsed.header)!!
        assertEquals(0, m.date); assertEquals(6, m.amount); assertEquals(4, m.counterparty); assertEquals(3, m.reference)
        val rows = BankImport.rows(parsed, m)
        assertEquals(2, rows.size)
        assertEquals(LocalDate.of(2026, 12, 5), rows[0].date)
        assertEquals(1234.56, rows[0].amount, 0.001)
        assertEquals("TEST Maria Beispiel", rows[0].counterparty)
        assertEquals(-80.0, rows[1].amount, 0.001)
    }

    @Test fun noHeaderIsReported() {
        val r = runCatching { BankImport.parseCsv("a;b;c\n1;2;3".toByteArray()) }.exceptionOrNull()
        assertTrue(r is BankImport.NotReadable)
    }
}

/** Belege item 4: CAMT.053 import, no duplicates, suggestion by invoice number, booking through the invoice side. */
@RunWith(AndroidJUnit4::class)
class BankCamtImportTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    private fun camt(amount: String, number: String = "2026-001") = """<?xml version="1.0" encoding="UTF-8"?>
<Document xmlns="urn:iso:std:iso:20022:tech:xsd:camt.053.001.08">
 <BkToCstmrStmt><Stmt><Id>TEST-1</Id>
  <Ntry><Amt Ccy="EUR">$amount</Amt><CdtDbtInd>CRDT</CdtDbtInd><BookgDt><Dt>2026-12-05</Dt></BookgDt><AcctSvcrRef>TEST-REF-1</AcctSvcrRef>
   <NtryDtls><TxDtls><RltdPties><Dbtr><Pty><Nm>TEST Maria Beispiel</Nm></Pty></Dbtr><DbtrAcct><Id><IBAN>DE00TEST0000000001</IBAN></Id></DbtrAcct></RltdPties>
    <RmtInf><Ustrd>Rechnung $number</Ustrd><Ustrd>vielen Dank</Ustrd></RmtInf></TxDtls></NtryDtls></Ntry>
  <Ntry><Amt Ccy="EUR">80.00</Amt><CdtDbtInd>DBIT</CdtDbtInd><BookgDt><Dt>2026-12-06</Dt></BookgDt><AcctSvcrRef>TEST-REF-2</AcctSvcrRef>
   <NtryDtls><TxDtls><RltdPties><Cdtr><Nm>TEST Stadtwerke</Nm></Cdtr></RltdPties><RmtInf><Ustrd>Strom</Ustrd></RmtInf></TxDtls></NtryDtls></Ntry>
 </Stmt></BkToCstmrStmt></Document>""".toByteArray()

    @Test fun importSuggestBook(): Unit = runBlocking {
        GuideSeed.base(app)
        val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val id = GuideSeed.draft(app, c)
        val number = app.invoiceRepository.finalize(id).invoiceNumber!!
        val open = OpenInvoiceList.load(app)
        val inv = open.single { it.invoiceId == id }
        val bytes = camt("%.2f".format(java.util.Locale.ROOT, inv.open), number)
        assertTrue(BankImport.isCamt(bytes))
        val parsed = BankImport.parseCamt(bytes)
        assertEquals(2, parsed.size)
        assertEquals("TEST Maria Beispiel", parsed[0].counterparty)
        assertEquals("Rechnung $number vielen Dank", parsed[0].reference)
        assertEquals(-80.0, parsed[1].amount, 0.001)

        assertEquals(BankImport.Result(2, 0, "CAMT"), BankImport.importCamt(app, bytes))
        assertEquals(BankImport.Result(0, 2, "CAMT"), BankImport.importCamt(app, bytes)) // overlapping statement: nothing twice

        val incoming = app.database.bankLineDao().observeOpenIncoming().first()
        assertEquals(1, incoming.size)
        val match = BankImport.suggest(incoming[0], open)
        assertNotNull(match); assertEquals(inv.invoiceId, match!!.entry.invoiceId); assertTrue(match.exact)
        assertNull(BankImport.suggest(app.database.bankLineDao().open().single { it.amount < 0 }, open)) // outgoing: no suggestion

        BankImport.book(app, incoming[0], inv.invoiceId)
        assertTrue(OpenInvoiceList.load(app).none { it.invoiceId == inv.invoiceId })
        assertEquals(BankLineStatus.BOOKED, app.database.bankLineDao().getById(incoming[0].id)!!.statusEnum)
        assertTrue(app.database.bankLineDao().observeOpenIncoming().first().isEmpty())
    }
}

/** Belege: a statement file from „Teilen“ or the picker goes through [BankImport.openFrom]; a confirmed CSV layout is kept in the DB (backup). */
@RunWith(AndroidJUnit4::class)
class BankOpenFromTest {
    private val app get() = ApplicationProvider.getApplicationContext<RechnungApp>()

    @Test fun csvAskedOnceThenRemembered(): Unit = runBlocking {
        val csv = """
            "Buchungstag";"Verwendungszweck";"Beguenstigter/Zahlungspflichtiger";"Betrag"
            "05.12.26";"RE TEST-1";"TEST Maria Beispiel";"120,00"
        """.trimIndent()
        val file = java.io.File(app.cacheDir, "TEST-umsaetze.csv").apply { writeText(csv) }
        val uri = android.net.Uri.fromFile(file)

        val first = BankImport.openFrom(app, uri)
        assertTrue(first is BankImport.Opened.NeedsMapping)
        val parsed = (first as BankImport.Opened.NeedsMapping).csv
        BankImport.rememberMapping(app, parsed, BankImport.guessMapping(parsed.header)!!)
        assertNotNull(app.database.bankCsvMappingDao().get(parsed.signature))

        val second = BankImport.openFrom(app, uri) // same bank layout: no question, nothing twice
        assertEquals(BankImport.Opened.Imported(BankImport.Result(1, 0, "CSV")), second)
        assertEquals(BankImport.Opened.Imported(BankImport.Result(0, 1, "CSV")), BankImport.openFrom(app, uri))
    }
}
