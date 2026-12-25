package de.chc.rechnung.belege.bank

import android.net.Uri
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Payments the bank has only noted down („vorgemerkt“) are left out and said; once booked they come in, once. TEST data only. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class BankPendingTest {
    @get:Rule val compose = createMainThreadComposeRule()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    @Before fun nothingStored() = runBlocking(Dispatchers.IO) { app.database.clearAllTables() }

    private fun file(text: String, end: String = "csv") = Uri.fromFile(File(app.cacheDir, "TEST-${System.nanoTime()}.$end").apply { writeText(text) })
    private fun read(uri: Uri): BankImport.Result = runBlocking {
        when (val o = BankImport.openFrom(app, uri)) {
            is BankImport.Opened.Imported -> o.result
            is BankImport.Opened.NeedsMapping -> BankImport.importCsv(app, o.csv, BankImport.guessMapping(o.csv.header)!!)!!
        }
    }
    private fun BankImport.Result.counts() = listOf(added, skipped, pending)
    private fun amounts() = runBlocking { app.database.bankLineDao().getAll() }.map { it.amount }.sorted()

    private val sparkasse = "Auftragskonto;Buchungstag;Verwendungszweck;Beguenstigter/Zahlungspflichtiger;Kontonummer/IBAN;Betrag;Info\n"
    private val dkb = "Buchungsdatum;Wertstellung;Status;Zahlungspflichtige*r;Zahlungsempfänger*in;Verwendungszweck;Umsatztyp;IBAN;Betrag (€)\n"

    /** Day and text change until the payment is booked: stored early, it would come in twice. */
    @Test fun notedDownFirstThenBookedIsOnePayment() {
        val booked = "DE00TEST;04.12.26;RE TEST-1;TEST Maria;DE00TEST01;11,50;Umsatz gebucht\n"
        assertEquals(listOf(1, 0, 2), read(file(sparkasse + "DE00TEST;06.12.26;TEST-2 vorläufig;TEST Bernd;;22,50;Umsatz vorgemerkt\nDE00TEST;06.12.26;TEST-3;TEST Bernd;;5,00;Umsatz vorgemerkt\n" + booked)).counts())
        val later = file(sparkasse + "DE00TEST;07.12.26;RE TEST-2;TEST Bernd;DE00TEST02;22,50;Umsatz gebucht\nDE00TEST;07.12.26;RE TEST-3;TEST Bernd;DE00TEST02;5,00;Umsatz gebucht\n" + booked)
        assertEquals(listOf(2, 1, 0), read(later).counts())
        assertEquals(listOf(0, 3, 0), read(later).counts())
        assertEquals(listOf(5.0, 11.5, 22.5), amounts())
    }

    @Test fun dkbNamesItInTheStatusColumn() {
        assertEquals(listOf(1, 0, 1), read(file(dkb + "06.12.26;;Vorgemerkt;TEST Bernd;TEST Betrieb;TEST-2;Eingang;;22,50\n05.12.26;05.12.26;Gebucht;TEST Maria;TEST Betrieb;RE TEST-1;Eingang;DE00TEST01;11,50\n")).counts())
        assertEquals(listOf(11.5), amounts())
    }

    /** The word in a text the payer wrote says nothing about the booking. */
    @Test fun theWordInThePurposeMeansNothing() {
        assertEquals(listOf(1, 0, 0), read(file(sparkasse + "DE00TEST;04.12.26;Termin vorgemerkt;TEST Maria;;11,50;Umsatz gebucht\n")).counts())
        assertEquals(listOf(11.5), amounts())
    }

    /** Stored while it was only noted down, by a version before: the booked one with the same content is known. */
    @Test fun storedEarlyByAnOlderVersion() {
        val csv = file(sparkasse + "DE00TEST;04.12.26;RE TEST-1;TEST Maria;DE00TEST01;11,50;Umsatz gebucht\n")
        runBlocking { BankImport.store(app, listOf(BankImport.Parsed(java.time.LocalDate.of(2026, 12, 4), 11.5, "TEST Maria", "DE00TEST01", "RE TEST-1")), "CSV") }
        assertEquals(listOf(0, 1, 0), read(csv).counts())
    }

    private fun entry(amount: String, status: String, ref: String) = "<Ntry><Amt Ccy=\"EUR\">$amount</Amt><CdtDbtInd>CRDT</CdtDbtInd><Sts>$status</Sts><BookgDt><Dt>2026-12-05</Dt></BookgDt><AcctSvcrRef>$ref</AcctSvcrRef>" +
        "<NtryDtls><TxDtls><RltdPties><Dbtr><Nm>TEST Maria</Nm></Dbtr></RltdPties><RmtInf><Ustrd>RE TEST $ref</Ustrd></RmtInf></TxDtls></NtryDtls></Ntry>"
    private fun camt(version: String, vararg entries: String) =
        file("<?xml version=\"1.0\" encoding=\"UTF-8\"?><Document xmlns=\"urn:iso:std:iso:20022:tech:xsd:camt.053.001.$version\"><BkToCstmrStmt><Stmt>${entries.joinToString("")}</Stmt></BkToCstmrStmt></Document>", "xml")

    @Test fun camtOldAndNewVersion() {
        assertEquals(listOf(1, 0, 1), read(camt("02", entry("22.50", "PDNG", "TESTREF2"), entry("11.50", "BOOK", "TESTREF1"))).counts())
        assertEquals(listOf(1, 1, 1), read(camt("08", entry("22.50", "<Cd>BOOK</Cd>", "TESTREF3"), entry("11.50", "<Cd>BOOK</Cd>", "TESTREF1"), entry("7.00", "<Cd>PDNG</Cd>", "TESTREF4"))).counts())
        assertEquals(listOf(11.5, 22.5), amounts())
    }

    // ---- what the user sees
    private fun show(uri: Uri) = compose.setContent { RechnungTheme { Surface(Modifier.fillMaxSize()) { BankStatementImport(uri, onClose = {}) } } }
    private fun there(t: String) = compose.onAllNodes(hasText(t, substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun waitFor(t: String) = compose.waitUntil(60_000) { compose.waitForIdle(); there(t) }

    @Test fun onlyNotedDownIsSaidCalmlyWithoutAQuestion() {
        show(file(sparkasse + "DE00TEST;06.12.26;TEST-2;TEST Bernd;;22,50;Umsatz vorgemerkt\n"))
        waitFor("In dieser Datei steht keine gebuchte Zahlung. 1 Zahlung ist bei der Bank noch nicht gebucht. Sie kommt mit einem späteren Auszug.")
        assertTrue("no question about columns", !there("Spalten der CSV-Datei"))
        assertEquals(emptyList<Double>(), amounts())
    }

    @Test fun theResultSaysHowMany() {
        show(camt("08", entry("22.50", "PDNG", "TESTREF2"), entry("5.00", "PDNG", "TESTREF3"), entry("11.50", "BOOK", "TESTREF1")))
        waitFor("1 neue Buchung eingelesen. 2 Zahlungen sind bei der Bank noch nicht gebucht. Sie kommen mit einem späteren Auszug.")
        assertEquals(listOf(11.5), amounts())
    }
}
