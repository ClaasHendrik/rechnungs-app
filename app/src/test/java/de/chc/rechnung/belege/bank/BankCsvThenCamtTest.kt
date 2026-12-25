package de.chc.rechnung.belege.bank

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The same payments first as CSV and then as CAMT file, or the other way round: each is there once, although banks write name and
 * text a little differently in the two. And what only looks alike stays two payments. All data invented.
 *
 * Known limit: two real payments of the same payer, on the same day, with the same amount and a fitting text, of which each file has
 * only one, are taken for one. The later of two files of a day normally has both; the one taken for known is shown under
 * „Schon vorhanden“ and can be added.
 */
@RunWith(AndroidJUnit4::class) @Config(sdk = [34])
class BankCsvThenCamtTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    @Before fun nothingStored() = runBlocking(Dispatchers.IO) { app.database.clearAllTables() }

    /** One payment as a bank writes it; [cents] < 0 = money going out. */
    private class P(val cents: Int, val name: String, val iban: String, val text: String, val ref: String = "", val day: Int = 5, val status: String = "BOOK")

    private fun file(text: String, end: String) = Uri.fromFile(File(app.cacheDir, "TEST-${System.nanoTime()}.$end").apply { writeText(text) })
    private fun money(c: Int, comma: Char) = "${c / 100}$comma${"%02d".format(c % 100)}"
    private fun csv(vararg p: P) = file("Auftragskonto;Buchungstag;Verwendungszweck;Beguenstigter/Zahlungspflichtiger;Kontonummer/IBAN;Betrag;Info\n" +
        p.joinToString("") { "DE00TEST;%02d.12.26;%s;%s;%s;%s;Umsatz gebucht\n".format(it.day, it.text, it.name, it.iban, (if (it.cents < 0) "-" else "") + money(kotlin.math.abs(it.cents), ',')) }, "csv")
    private fun esc(s: String) = s.replace("&", "&amp;")
    private fun party(p: P, tag: String) = "<$tag><Nm>${esc(p.name)}</Nm></$tag>".takeIf { p.name.isNotEmpty() }.orEmpty() + "<${tag}Acct><Id><IBAN>${p.iban}</IBAN></Id></${tag}Acct>".takeIf { p.iban.isNotEmpty() }.orEmpty()
    private fun tx(p: P, amount: Boolean) = "<TxDtls>" + (if (amount) "<Amt Ccy=\"EUR\">${money(kotlin.math.abs(p.cents), '.')}</Amt>" else "") +
        "<RltdPties>${party(p, if (p.cents < 0) "Cdtr" else "Dbtr")}</RltdPties><RmtInf><Ustrd>${esc(p.text)}</Ustrd></RmtInf></TxDtls>"
    private fun ntry(cents: Int, ref: String, day: Int, status: String, details: String) = "<Ntry><Amt Ccy=\"EUR\">${money(kotlin.math.abs(cents), '.')}</Amt><CdtDbtInd>${if (cents < 0) "DBIT" else "CRDT"}</CdtDbtInd>" +
        "<Sts><Cd>$status</Cd></Sts><BookgDt><Dt>2026-12-%02d</Dt></BookgDt>".format(day) + (if (ref.isEmpty()) "" else "<AcctSvcrRef>$ref</AcctSvcrRef>") + "<NtryDtls>$details</NtryDtls></Ntry>"
    private fun doc(entries: String) = file("<?xml version=\"1.0\" encoding=\"UTF-8\"?><Document xmlns=\"urn:iso:std:iso:20022:tech:xsd:camt.053.001.08\"><BkToCstmrStmt><Stmt>$entries</Stmt></BkToCstmrStmt></Document>", "xml")
    private fun camt(vararg p: P) = doc(p.joinToString("") { ntry(it.cents, it.ref, it.day, it.status, tx(it, false)) })

    private fun read(uri: Uri): BankImport.Result = runBlocking {
        when (val o = BankImport.openFrom(app, uri)) {
            is BankImport.Opened.Imported -> o.result
            is BankImport.Opened.NeedsMapping -> BankImport.importCsv(app, o.csv, BankImport.guessMapping(o.csv.header)!!)!!
        }
    }
    private fun stored() = runBlocking(Dispatchers.IO) { app.database.bankLineDao().getAll() }.map { Math.round(it.amount * 100).toInt() }.sorted()
    private val A = "DE00TEST0000000001"; private val B = "DE00TEST0000000002"

    /** What the two files say about one and the same payment. */
    private val same = listOf(
        Triple("same words", P(2250, "TEST Bernd", A, "RE TEST-2"), P(2250, "TEST Bernd", A, "RE TEST-2", "R1")),
        Triple("spaces", P(2250, "TEST Bernd", A, "RE  TEST-2 vom 1.12."), P(2250, "TEST Bernd", A, "RE TEST-2 vom 1.12.", "R1")),
        Triple("text cut into lines", P(2250, "TEST Bernd", A, "Rechnung TEST-2 vom 01.12.20 26"), P(2250, "TEST Bernd", A, "Rechnung TEST-2 vom 01.12.2026", "R1")),
        Triple("text with the marks of the bank", P(2250, "TEST Bernd", A, "EREF+NOTPROVIDED SVWZ+RE TEST-2"), P(2250, "TEST Bernd", A, "RE TEST-2", "R1")),
        Triple("name cut off", P(2250, "TEST BERND BEISPIEL UND SOEH", A, "RE TEST-2"), P(2250, "Test Bernd Beispiel und Soehne GmbH", A, "RE TEST-2", "R1")),
        Triple("no IBAN in the CSV", P(2250, "TEST Bernd", "", "RE TEST-2"), P(2250, "TEST Bernd", A, "RE TEST-2", "R1")),
        Triple("no IBAN, text a little different", P(2250, "TEST Bernd", "", "SVWZ+RE TEST-2"), P(2250, "TEST Bernd", A, "RE TEST-2", "R1")),
        Triple("umlauts", P(2250, "TEST Mueller", A, "Tuer TEST-2"), P(2250, "TEST Müller", A, "Tür TEST-2", "R1")),
        Triple("IBAN written with spaces", P(2250, "TEST Bernd B.", "DE00 TEST 0000 0000 01", "RE TEST-2"), P(2250, "TEST Bernd", A, "TEST-2", "R1")),
        Triple("fee without a name", P(-490, "", "", "Entgelt TEST Kontofuehrung 12/2026"), P(-490, "", "", "Entgelt TEST Kontofuehrung 12/2026", "R1")),
        Triple("no reference from the bank", P(2250, "TEST Bernd", A, "SVWZ+RE TEST-2"), P(2250, "TEST Bernd", A, "RE TEST-2")),
        Triple("money going out", P(-3300, "TEST Tankstelle", A, "TEST Karte 1234 05.12."), P(-3300, "TEST Tankstelle", A, "TEST Karte 1234", "R1")),
    )

    @Test fun onePaymentInBothFilesIsThereOnce() {
        val wrong = mutableListOf<String>()
        for ((name, c, x) in same) for ((order, files) in listOf("CSV then CAMT" to listOf(csv(c), camt(x), csv(c), camt(x)), "CAMT then CSV" to listOf(camt(x), csv(c), camt(x), csv(c)))) {
            nothingStored(); val r = files.map(::read)
            if (stored() != listOf(c.cents)) wrong += "$name, $order: ${stored().size} times"
            else if (r.drop(1).any { it.known.size != 1 }) wrong += "$name, $order: not said"
        }
        println("BANK same: ${wrong.size} of ${same.size * 2} wrong\n" + wrong.joinToString("\n"))
        assertEquals(emptyList<String>(), wrong)
    }

    /** Only alike: the CSV has the first, the CAMT file the second. Both stay. */
    private val different = listOf(
        Triple("other payer", P(2250, "TEST Bernd", A, "RE TEST-2"), P(2250, "TEST Maria", B, "RE TEST-3", "R1")),
        Triple("other payer, same text", P(2250, "TEST Bernd", A, "Brennholz"), P(2250, "TEST Maria", B, "Brennholz", "R1")),
        Triple("other payer, no IBAN", P(2250, "TEST Bernd", "", "Brennholz"), P(2250, "TEST Maria", "", "Brennholz", "R1")),
        Triple("same name, other account and text", P(2250, "TEST Bernd", A, "RE TEST-2"), P(2250, "TEST Bernd", B, "RE TEST-3", "R1")),
        Triple("two paying in cash, no name", P(2250, "", "", "Einzahlung TEST Markt"), P(2250, "", "", "Einzahlung TEST Laden", "R1")),
        Triple("same payer, two invoices", P(2250, "TEST Bernd", A, "RE 2026-002"), P(2250, "TEST Bernd", A, "RE 2026-003", "R1")),
        Triple("same payer, one invoice number inside the other", P(2250, "TEST Bernd", A, "RE 2026-1"), P(2250, "TEST Bernd", A, "RE 2026-12", "R1")),
        Triple("other day", P(2250, "TEST Bernd", A, "RE TEST-2"), P(2250, "TEST Bernd", A, "RE TEST-2", "R1", day = 6)),
        Triple("no text in one file", P(2250, "TEST Bernd", A, ""), P(2250, "TEST Bernd", A, "RE TEST-3", "R1")),
        Triple("no name in one file, text only a part", P(2250, "", "", "Rechnung"), P(2250, "TEST Maria", B, "Rechnung TEST-3", "R1")),
        Triple("one name inside the other", P(2250, "TEST Bernd", "", "Brennholz"), P(2250, "TEST Bernd Maria", "", "Brennholz", "R1")),
        Triple("only a letter differs", P(2250, "TEST Bernd", A, "RE TEST-2a"), P(2250, "TEST Bernd", A, "RE TEST-2b", "R1")),
        Triple("in and out", P(2250, "TEST Bernd", A, "RE TEST-2"), P(-2250, "TEST Bernd", A, "RE TEST-2", "R1")),
    )

    @Test fun whatOnlyLooksAlikeStaysTwo() {
        val wrong = mutableListOf<String>()
        for ((name, c, x) in different) for ((order, files) in listOf("CSV then CAMT" to listOf(csv(c), camt(x)), "CAMT then CSV" to listOf(camt(x), csv(c)))) {
            nothingStored(); files.map(::read); if (stored().size != 2) wrong += "$name, $order: ${stored().size}"
        }
        println("BANK different: ${wrong.size} of ${different.size * 2} wrong\n" + wrong.joinToString("\n"))
        assertEquals(emptyList<String>(), wrong)
    }

    /** Two equal payments of one day, and a later statement with a third: counted, in both formats. */
    @Test fun equalPaymentsAreCounted() {
        val c = P(2250, "TEST Bernd", A, "SVWZ+Brennholz"); fun x(ref: String) = P(2250, "TEST Bernd", A, "Brennholz", ref)
        read(csv(c, c)); assertEquals(2, stored().size)
        assertEquals(1, read(camt(x("R1"), x("R2"), x("R3"))).added)
        assertEquals(0, read(csv(c, c, c)).added); assertEquals(3, stored().size)
    }

    /** One payment in the file from noon, two in the one from the evening, one of them with a longer text: the second comes in, in any order. */
    @Test fun theSecondOneOfTheDayComesInLater() {
        val short = P(2250, "TEST Bernd", A, "Brennholz", "R1"); val long = P(2250, "TEST Bernd", A, "Brennholz TEST Dezember", "R2")
        val wrong = mutableListOf<String>()
        for ((noon, name) in listOf(short to "short", long to "long")) for (evening in listOf(arrayOf(short, long), arrayOf(long, short))) for (csvFirst in listOf(true, false)) {
            nothingStored()
            read(if (csvFirst) csv(noon) else camt(noon)); val r = read(if (csvFirst) camt(*evening) else csv(*evening))
            val case = "$name at noon, ${evening.first().text} first in the evening, ${if (csvFirst) "CSV then CAMT" else "CAMT then CSV"}"
            if (r.added != 1 || r.known.size != 1 || stored() != listOf(2250, 2250)) wrong += "$case: ${r.added} new, ${stored().size} there"
            // The one that came in is the one that was missing at noon.
            val texts = runBlocking(Dispatchers.IO) { app.database.bankLineDao().getAll() }.map { it.reference }.toSet()
            if (texts != setOf(short.text, long.text)) wrong += "$case: $texts"
        }
        assertEquals(emptyList<String>(), wrong)
    }

    /** The same, but the noon file words it like neither of the two: the closest one is the known one. */
    @Test fun theClosestTextIsTheKnownOne() {
        val short = P(2250, "TEST Bernd", A, "Brennholz", "R1"); val long = P(2250, "TEST Bernd", A, "Brennholz TEST Dezember Lieferung", "R2")
        val wrong = mutableListOf<String>()
        for ((text, same) in listOf("SVWZ+Brennholz TEST Dezember Lieferung" to long, "SVWZ+Brennholz" to short)) for (evening in listOf(arrayOf(short, long), arrayOf(long, short))) for (csvFirst in listOf(true, false)) {
            nothingStored(); val noon = P(2250, "TEST Bernd", A, text)
            read(if (csvFirst) csv(noon) else camt(noon)); val r = read(if (csvFirst) camt(*evening) else csv(*evening))
            if (r.added != 1 || r.known.map { it.reference } != listOf(same.text)) wrong += "$text, ${evening.first().text} first, CSV first $csvFirst: known ${r.known.map { it.reference }}"
        }
        assertEquals(emptyList<String>(), wrong)
    }

    /** One amount in the CSV, its single payments in the CAMT file. */
    @Test fun collectiveBooking() {
        val parts = listOf(P(-1000, "TEST Jonas", A, "Lohn"), P(-4000, "TEST Maria", B, "Lohn"))
        val whole = doc(ntry(-5000, "R1", 5, "BOOK", parts.joinToString("") { tx(it, true) }))
        read(csv(P(-5000, "", "", "Sammelueberweisung TEST 2 Posten"))); read(whole)
        assertEquals("CSV first", -5000, stored().sum())
        // The same total, but nothing says it is the collective booking: both stay.
        nothingStored(); read(csv(P(-5000, "", "", "Barauszahlung TEST"))); read(whole)
        assertEquals("cash, not the booking", -10000, stored().sum())
        nothingStored(); read(whole); read(csv(P(-5000, "", "", "Sammelueberweisung TEST 2 Posten")))
        assertEquals("CAMT first", -5000, stored().sum())
        // Once only: a second such line is one more booking. And without the word it stays, too.
        read(csv(P(-5000, "", "", "Sammelueberweisung TEST 2 Posten"), P(-5000, "", "", "Sammelueberweisung TEST 2 Posten")))
        assertEquals("a second one", -10000, stored().sum())
        nothingStored(); read(whole); read(csv(P(-5000, "", "", "Barauszahlung TEST")))
        assertEquals("CAMT first, cash", -10000, stored().sum())
        nothingStored(); read(whole); read(csv(P(-5100, "", "", "Sammelueberweisung TEST 2 Posten")))
        assertEquals("CAMT first, other total", -10100, stored().sum())
        // Parts without a reference of the bank cannot be told from single payments: both stay (known limit).
        nothingStored(); read(doc(ntry(-5000, "", 5, "BOOK", parts.joinToString("") { tx(it, true) }))); read(csv(P(-5000, "", "", "Sammelueberweisung TEST 2 Posten")))
        assertEquals("no reference", -10000, stored().sum())
    }

    /** Only booked entries are payments. */
    @Test fun onlyBookedEntriesCount() {
        val wrong = mutableListOf<String>()
        for (s in listOf("BOOK", "PDNG", "INFO", "FUTR")) {
            nothingStored()
            read(camt(P(1150, "TEST Maria", B, "RE TEST-1", "R1"), P(2250, "TEST Bernd", A, "RE TEST-2", "R2", status = s)))
            val want = if (s == "BOOK") listOf(1150, 2250) else listOf(1150)
            if (stored() != want) wrong += "$s: ${stored()}"
            // Booked later, with another day: once.
            read(camt(P(2250, "TEST Bernd", A, "RE TEST-2", if (s == "BOOK") "R2" else "R3", day = if (s == "BOOK") 5 else 7)))
            if (stored() != listOf(1150, 2250)) wrong += "$s, booked later: ${stored()}"
        }
        println("BANK status: $wrong"); assertEquals(emptyList<String>(), wrong)
    }
}
