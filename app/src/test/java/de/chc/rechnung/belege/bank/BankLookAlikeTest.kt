package de.chc.rechnung.belege.bank

import android.net.Uri
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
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

/** One payment in a CSV and one in a CAMT file that nearly match: both stay, and the page asks the user to look. TEST data only. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class BankLookAlike(private val device: String) {
    @get:Rule val compose = createMainThreadComposeRule()
    protected val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    @Before fun nothingStored() = runBlocking(Dispatchers.IO) { app.database.clearAllTables() }

    protected class P(val name: String, val iban: String, val text: String, val ref: String = "R1", val day: Int = 5, val amount: String = "22.50", val status: String = "BOOK")
    private fun file(text: String, end: String) = Uri.fromFile(File(app.cacheDir, "TEST-${System.nanoTime()}.$end").apply { writeText(text) })
    protected fun csv(vararg p: P) = file("Auftragskonto;Buchungstag;Verwendungszweck;Beguenstigter/Zahlungspflichtiger;Kontonummer/IBAN;Betrag;Info\n" +
        p.joinToString("") { "DE00TEST;%02d.12.26;%s;%s;%s;%s;Umsatz gebucht\n".format(it.day, it.text, it.name, it.iban, it.amount.replace('.', ',')) }, "csv")
    protected fun camt(vararg p: P) = file("<?xml version=\"1.0\" encoding=\"UTF-8\"?><Document xmlns=\"urn:iso:std:iso:20022:tech:xsd:camt.053.001.08\"><BkToCstmrStmt><Stmt>" + p.joinToString("") {
        "<Ntry><Amt Ccy=\"EUR\">${it.amount}</Amt><CdtDbtInd>CRDT</CdtDbtInd><Sts><Cd>${it.status}</Cd></Sts><BookgDt><Dt>2026-12-%02d</Dt></BookgDt><AcctSvcrRef>TEST${it.ref}</AcctSvcrRef><NtryDtls><TxDtls><RltdPties>".format(it.day) +
            (if (it.name.isEmpty()) "" else "<Dbtr><Nm>${it.name}</Nm></Dbtr>") + (if (it.iban.isEmpty()) "" else "<DbtrAcct><Id><IBAN>${it.iban}</IBAN></Id></DbtrAcct>") +
            "</RltdPties><RmtInf><Ustrd>${it.text}</Ustrd></RmtInf></TxDtls></NtryDtls></Ntry>" } + "</Stmt></BkToCstmrStmt></Document>", "xml")
    protected fun read(uri: Uri): BankImport.Result = runBlocking {
        when (val o = BankImport.openFrom(app, uri)) { is BankImport.Opened.Imported -> o.result; is BankImport.Opened.NeedsMapping -> BankImport.importCsv(app, o.csv, BankImport.guessMapping(o.csv.header)!!)!! }
    }
    protected val a = "DE00TEST0000000001"; protected val b = "DE00TEST0000000002"
    protected val hint = "Diese beiden Zahlungen sehen gleich aus. Bitte prüfen Sie, ob es dieselbe ist."

    protected fun show(uri: Uri) = compose.setContent { RechnungTheme { Surface(Modifier.fillMaxSize()) { BankStatementImport(uri, onClose = {}) } } }
    protected fun count(t: String) = compose.onAllNodes(hasText(t, substring = true), useUnmergedTree = true).fetchSemanticsNodes().size
    protected fun waitFor(t: String) = compose.waitUntil(60_000) { compose.waitForIdle(); count(t) > 0 }
    protected fun picture(name: String) { compose.waitForIdle(); compose.onNode(isDialog()).captureRoboImage("build/outputs/bankalike/$name-$device.png") }

    /** One pair with another payment of the same day between the two: the pair stands together under one hint, and the hint goes when one of the two is dealt with. */
    protected fun page() {
        read(csv(P("TEST Bernd", a, "RE 2026-002"), P("TEST Maria", b, "RE 2026-005", amount = "80.00")))
        show(camt(P("TEST Maria", b, "RE 2026-005", "R2", amount = "80.00"), P("TEST Bernd", a, "Rechnung vom 1.12.", "R1")))
        waitFor(hint); waitFor("1 neue Buchung eingelesen, 1 war schon da."); assertEquals(1, count(hint))
        fun top(t: String) = compose.onAllNodesWithText(t, useUnmergedTree = true).fetchSemanticsNodes().first().boundsInRoot.top
        val order = listOf(hint, "Rechnung vom 1.12.", "RE 2026-002").map(::top)
        assertEquals("the hint, then the two", order.sorted(), order)
        assertTrue("nothing between them", top("RE 2026-005").let { it < order.first() || it > order.last() })
        picture("pair")
        compose.onAllNodesWithText("Ignorieren", useUnmergedTree = true).fetchSemanticsNodes().size.let { assertEquals(3, it) }
        val ignore = compose.onAllNodesWithText("Ignorieren"); val tops = ignore.fetchSemanticsNodes().map { it.boundsInRoot.top }
        ignore[tops.indexOfFirst { it > order[1] }].performClick()
        compose.waitUntil(30_000) { compose.waitForIdle(); count(hint) == 0 }
        assertEquals("the other one is still there", 1, count("RE 2026-002")); assertEquals(0, count("Rechnung vom 1.12."))
    }
}

@Config(qualifiers = "w411dp-h891dp-mdpi") class BankLookAlikePhoneTest : BankLookAlike("phone") {
    @Test fun thePage() = page()

    /** Several could be meant: the one whose text fits best is named, whatever comes first in the file. New | stored, the right one first. */
    @Test fun theClosestOne() {
        val cases = listOf(
            "Rechnung 2026-2 vom 1.12." to listOf("Rechnung 2026-2 Brennholz", "RE 2026-7"),
            "RE 2026-2" to listOf("Rechnung 2026-2 Brennholz Danke", "RE 2026-7"),
            "Rechnung 2026-12 vom 1.11." to listOf("RE 2026-12 Holz", "RE 2026-1 Holz"),
            "Rechnung 2026-002 Danke" to listOf("RE 2026-2 Holz", "RE 2026-7 Holz"),
            "Brennholz Lieferung Dezember" to listOf("Brennholz Dezember", "Danke", ""))
        val wrong = mutableListOf<String>()
        for ((new, stored) in cases) for (turned in listOf(false, true)) for (csvFirst in listOf(true, false)) {
            nothingStored(); val old = (if (turned) stored.reversed() else stored).mapIndexed { i, t -> P("TEST Bernd", a, t, "R$i") }.toTypedArray(); val one = P("TEST Bernd", a, new, "R9")
            read(if (csvFirst) csv(*old) else camt(*old)); val got = named(read(if (csvFirst) camt(one) else csv(one))); if (got != listOf(new to stored[0])) wrong += "turned $turned, CSV first $csvFirst: $got"
            // The other way round: several new ones, one stored.
            nothingStored(); read(if (csvFirst) csv(one) else camt(one)); val back = named(read(if (csvFirst) camt(*old) else csv(*old))); if (back != listOf(stored[0] to new)) wrong += "several new, turned $turned, CSV first $csvFirst: $back"
        }
        assertEquals("", wrong.joinToString("\n"))
    }
    /** Two new and two stored ones: each gets its own. */
    @Test fun eachItsOwn() {
        for (turned in listOf(false, true)) {
            nothingStored(); val numbers = listOf(7, 2)
            read(csv(*(if (turned) numbers.reversed() else numbers).map { P("TEST Bernd", a, "RE 2026-$it") }.toTypedArray()))
            assertEquals("turned $turned", numbers.map { "Rechnung 2026-$it Holz" to "RE 2026-$it" }.toSet(),
                named(read(camt(*numbers.map { P("TEST Bernd", a, "Rechnung 2026-$it Holz", "R$it") }.toTypedArray()))).toSet())
        }
    }
    private fun named(r: BankImport.Result) = runBlocking(Dispatchers.IO) { app.database.bankLineDao().getAll() }.associate { it.id to it.reference }.let { t -> r.alike.map { (new, old) -> t.getValue(new) to t.getValue(old) } }

    /** Which ones are pointed out: only in the CSV | only in the CAMT file | expected. Always both stored. */
    @Test fun whichOnes() {
        val cases = listOf(
            Triple("same account, other text", P("TEST Bernd", a, "RE 2026-002") to P("TEST Bernd", a, "RE 2026-003"), true),
            Triple("same account, no text in one", P("TEST Bernd", a, "") to P("TEST Bernd", a, "RE TEST-3"), true),
            Triple("one name inside the other", P("TEST Bernd", "", "Brennholz") to P("TEST Bernd Maria", "", "Brennholz"), true),
            Triple("no name in one, text a part", P("", "", "Rechnung") to P("TEST Maria", b, "Rechnung TEST-3"), true),
            Triple("no names, a word in common", P("", "", "Einzahlung TEST Markt") to P("", "", "Einzahlung TEST Laden"), true),
            Triple("no names, nothing in common", P("", "", "Zinsen") to P("", "", "Einzahlung"), false),
            Triple("other account, text nearly the same", P("TEST Bernd", a, "Brennholz") to P("TEST Bernd", b, "SVWZ+Brennholz"), false),
            Triple("other name, same text", P("TEST Bernd", "", "Brennholz") to P("TEST Maria", "", "Brennholz"), false),
            Triple("other day", P("TEST Bernd", a, "RE 2026-002") to P("TEST Bernd", a, "RE 2026-003", day = 6), false),
            Triple("other amount", P("TEST Bernd", a, "RE 2026-002") to P("TEST Bernd", a, "RE 2026-003", amount = "22.60"), false))
        val wrong = mutableListOf<String>()
        for ((name, pair, want) in cases) for (csvFirst in listOf(true, false)) {
            nothingStored(); val files = listOf(csv(pair.first), camt(pair.second)).let { if (csvFirst) it else it.reversed() }
            val r = files.map(::read).last(); val ids = runBlocking(Dispatchers.IO) { app.database.bankLineDao().getAll() }.map { it.id }.toSet()
            if (ids.size != 2 || r.alike.size != (if (want) 1 else 0) || r.alike.any { setOf(it.first, it.second) != ids }) wrong += "$name, csvFirst $csvFirst: ${ids.size} there, alike ${r.alike}"
        }
        assertEquals(emptyList<String>(), wrong)
    }

    /** Two real payments of one customer that both files have, or that stand in one file: nobody is asked. */
    @Test fun notWhenTheFileHasBoth() {
        val x = P("TEST Bernd", a, "RE 2026-002"); val y = P("TEST Bernd", a, "RE 2026-003", "R2")
        read(csv(x)); val r = read(camt(x, y)); assertEquals(1, r.added); assertEquals(emptyList<Any>(), r.alike)
        assertEquals(emptyList<Any>(), read(csv(x, y)).alike)
        nothingStored(); assertEquals(emptyList<Any>(), read(camt(x, y)).alike)
    }

    /** The bank's hints are counted apart from what is not booked yet, one and several. */
    @Test fun whatWasLeftOut() {
        val one = "1 Zahlung ist bei der Bank noch nicht gebucht. Sie kommt mit einem späteren Auszug."
        val two = "2 Zahlungen sind bei der Bank noch nicht gebucht. Sie kommen mit einem späteren Auszug."
        val hintOne = "1 Zeile ist nur ein Hinweis der Bank und keine Zahlung. Kontor lässt sie weg."
        val hints = "3 Zeilen sind nur Hinweise der Bank und keine Zahlungen. Kontor lässt sie weg."
        fun of(vararg s: String) = camt(*s.mapIndexed { i, st -> P("TEST Maria", b, "RE TEST-$i", "R$i", amount = "1$i.00", status = st) }.toTypedArray())
        for ((states, text) in listOf(arrayOf("BOOK") to "", arrayOf("BOOK", "FUTR") to one, arrayOf("BOOK", "FUTR", "PDNG") to two, arrayOf("BOOK", "INFO") to hintOne, arrayOf("INFO", "PDNG", "INFO", "BOOK", "FUTR", "INFO") to "$two $hints")) {
            nothingStored(); val r = read(of(*states)); assertEquals(1, r.added); assertEquals(states.joinToString(), text, BankImport.leftOut(r.pending, r.info))
        }
        nothingStored()
        assertEquals("In dieser Datei steht keine gebuchte Zahlung. $one $hintOne", runCatching { read(of("INFO", "FUTR")) }.exceptionOrNull()?.message)
        assertEquals("In dieser Datei steht keine gebuchte Zahlung. $hintOne", runCatching { read(of("INFO")) }.exceptionOrNull()?.message)
    }

    @Test fun theResultSaysBoth() {
        show(camt(P("TEST Maria", b, "RE TEST-1"), P("TEST Bernd", a, "RE TEST-2", "R2", status = "FUTR"), P("TEST Bernd", a, "RE TEST-3", "R3", status = "INFO")))
        waitFor("1 neue Buchung eingelesen. 1 Zahlung ist bei der Bank noch nicht gebucht. Sie kommt mit einem späteren Auszug. 1 Zeile ist nur ein Hinweis der Bank und keine Zahlung. Kontor lässt sie weg.")
        picture("left-out")
    }
}
@Config(qualifiers = "w1280dp-h800dp-mdpi") class BankLookAlikeTabletTest : BankLookAlike("tablet") { @Test fun thePage() = page() }
@Config(qualifiers = "w411dp-h1600dp-mdpi", fontScale = 2f) class BankLookAlikeLargeTest : BankLookAlike("phone-2x") { @Test fun thePage() = page() }
@Config(qualifiers = "w1280dp-h1600dp-mdpi", fontScale = 2f) class BankLookAlikeTabletLargeTest : BankLookAlike("tablet-2x") { @Test fun thePage() = page() }
