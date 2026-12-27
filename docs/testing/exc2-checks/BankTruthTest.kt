package de.chc.rechnung.belege.bank

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.random.Random

/**
 * For app/src/test/java/de/chc/rechnung/belege/bank. Random bank days whose real payments are known, written as CSV and as CAMT the way banks do, read in any order, again and again, compared with the
 * truth after every file: number and sum for each day and amount. Few payers, amounts and texts, so nearly everything looks alike. Every file holds whole days up to a moment. Invented TEST data.
 */
@RunWith(AndroidJUnit4::class) @Config(sdk = [34])
class BankTruthTest {
    private val app = ApplicationProvider.getApplicationContext<RechnungApp>()
    /** [group] > 0: part of that collective booking. [time] = day * 10 + hour slot. */
    private data class Pay(val n: Int, val time: Int, val cents: Int, val who: Int, val text: String, val group: Int = 0) { val day get() = time / 10 }

    private val names = listOf("TEST Bernd Müller", "TEST Maria Weiß", "TEST Müller und Söhne Brennholzhandel GmbH", "TEST Müller und Söhne Brennholzhandel KG", "TEST Bernd", "")
    private val ibans = listOf("DE00TEST0000000001", "DE00TEST0000000002", "DE00TEST0000000003", "DE00TEST0000000004", "", "")
    private val texts = listOf("Brennholz", "Brennholz Dezember", "RE 2026-1", "RE 2026-12", "Rechnung 2026-1 für Tür", "RE 2026-1 Rest", "Miete", "Anzahlung RE 2026-12")

    /** How this bank words its CSV. */
    private class Style(val marks: Boolean, val cutName: Boolean, val ascii: Boolean, val iban: Boolean, val breaks: Boolean, val cutText: Boolean)
    private fun ascii(s: String) = s.replace("ü", "ue").replace("ö", "oe").replace("ß", "ss")
    private fun money(c: Int, sep: Char) = "${if (c < 0) "-" else ""}${kotlin.math.abs(c) / 100}$sep${"%02d".format(kotlin.math.abs(c) % 100)}"
    private fun csv(p: List<Pay>, s: Style): ByteArray {
        fun line(day: Int, text: String, name: String, iban: String, cents: Int) = "%02d.12.26;%s;%s;%s;%s;Umsatz gebucht\n".format(day, text, name, iban, money(cents, ','))
        val out = StringBuilder("Buchungstag;Verwendungszweck;Beguenstigter/Zahlungspflichtiger;Kontonummer/IBAN;Betrag;Info\n")
        for ((g, l) in p.groupBy { if (it.group > 0) "g${it.group}" else "p${it.n}" }) {
            val f = l.first()
            if (g.startsWith("g")) { out.append(line(f.day, "Sammelgutschrift TEST ${l.size} Posten", "", "", l.sumOf { it.cents })); continue }
            var t = f.text; if (s.ascii) t = ascii(t); if (s.marks) t = "EREF+NOTPROVIDED SVWZ+$t"; if (s.breaks) t = t.chunked(9).joinToString(" "); if (s.cutText) t = t.take(12)
            var n = names[f.who]; if (s.ascii) n = ascii(n).uppercase(); if (s.cutName) n = n.take(27)
            out.append(line(f.day, t, n, if (s.iban) ibans[f.who] else "", f.cents))
        }
        return out.toString().toByteArray()
    }
    private fun camt(p: List<Pay>, refs: Boolean): ByteArray {
        fun tx(x: Pay) = "<TxDtls><Amt Ccy=\"EUR\">${money(kotlin.math.abs(x.cents), '.')}</Amt><RltdPties>" + (if (x.cents < 0) "Cdtr" else "Dbtr").let { t -> (if (names[x.who].isEmpty()) "" else "<$t><Nm>${names[x.who]}</Nm></$t>") +
            (if (ibans[x.who].isEmpty()) "" else "<${t}Acct><Id><IBAN>${ibans[x.who]}</IBAN></Id></${t}Acct>") } + "</RltdPties><RmtInf><Ustrd>${x.text}</Ustrd></RmtInf></TxDtls>"
        val body = p.groupBy { if (it.group > 0) "g${it.group}" else "p${it.n}" }.map { (g, l) -> val c = l.sumOf { it.cents }
            "<Ntry><Amt Ccy=\"EUR\">${money(kotlin.math.abs(c), '.')}</Amt><CdtDbtInd>${if (c < 0) "DBIT" else "CRDT"}</CdtDbtInd><Sts><Cd>BOOK</Cd></Sts><BookgDt><Dt>2026-12-%02d</Dt></BookgDt>".format(l.first().day) +
                (if (refs) "<AcctSvcrRef>R$g</AcctSvcrRef>" else "") + "<NtryDtls>${l.joinToString("", transform = ::tx)}</NtryDtls></Ntry>" }.joinToString("")
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?><Document xmlns=\"urn:iso:std:iso:20022:tech:xsd:camt.053.001.08\"><BkToCstmrStmt><Stmt>$body</Stmt></BkToCstmrStmt></Document>".toByteArray()
    }
    private suspend fun read(csv: Boolean, bytes: ByteArray) {
        if (csv) BankImport.parseCsv(bytes).let { BankImport.importCsv(app, it, BankImport.guessMapping(it.header)!!) } else BankImport.importCamt(app, bytes)
    }

    private fun truth(r: Random, groups: Boolean): List<Pay> {
        var g = 0; val out = mutableListOf<Pay>()
        repeat(r.nextInt(3, 12)) {
            val time = r.nextInt(1, 4) * 10 + r.nextInt(0, 3)
            if (groups && r.nextInt(5) == 0) { g++; repeat(r.nextInt(2, 4)) { out += Pay(out.size, time, listOf(1000, 2250)[r.nextInt(2)], r.nextInt(5), texts[r.nextInt(texts.size)], g) } }
            else out += Pay(out.size, time, (if (groups) listOf(1000, 2250, 2250, 490) else listOf(1000, 2250, 2250, -490))[r.nextInt(4)], // with collective bookings only the sum counts: money going out twice would look like money missing
                r.nextInt(names.size), texts[r.nextInt(texts.size)])
        }
        return out
    }

    /** Payer (as far as banks print it) and text without the bank's wording: which payment is it, not only how many. */
    private fun who(name: String, text: String, cut: Boolean): String {
        fun bare(x: String) = ascii(x.lowercase()).filter { it.isLetterOrDigit() }
        return bare(name).take(20) + "|" + bare(text).removePrefix("erefnotprovidedsvwz").let { if (cut) it.take(9) else it }
    }
    private fun run(name: String, rounds: Int, seed: Int, groups: Boolean, refs: Boolean, style: (Random) -> Style): Pair<Int, Int> = runBlocking(Dispatchers.IO) {
        var lost = 0; var doubled = 0; var other = 0; var files = 0; var badLost = 0; var hidden = 0; val examples = mutableListOf<String>()
        for (round in 0 until rounds) {
            val r = Random(seed * 100_000 + round); app.database.clearAllTables()
            val all = truth(r, groups); val s = style(r); val read = HashSet<Pay>(); val log = mutableListOf<String>()
            val made = List(r.nextInt(2, 5)) { val from = r.nextInt(1, 4); val until = r.nextInt(from * 10, 33); Triple(r.nextBoolean(), from * 10, until) }
            for ((isCsv, from, until) in made + made.shuffled(r).take(2)) {
                val part = all.filter { it.time in from..until }
                if (part.isEmpty()) continue
                read(isCsv, if (isCsv) csv(part, s) else camt(part, refs)); read += part; files++; log += "${if (isCsv) "CSV" else "CAMT"} $from-$until"
                val there = app.database.bankLineDao().getAll()
                // A collective booking may be there as one line or in parts: then only the sum of the day counts.
                val want = read.groupBy { it.day }.mapValues { (_, l) -> l.sumOf { it.cents } }; val have = there.groupBy { it.bookingDate.dayOfMonth }.mapValues { (_, l) -> l.sumOf { Math.round(it.amount * 100).toInt() } }
                var bad = false
                if (read.none { it.group > 0 }) {
                    val w = read.groupingBy { it.day to it.cents }.eachCount(); val h = there.groupingBy { it.bookingDate.dayOfMonth to Math.round(it.amount * 100).toInt() }.eachCount()
                    // A payment there twice must not hide another one that is missing.
                    val wi = read.groupingBy { Triple(it.day, it.cents, who(names[it.who], it.text, s.cutText)) }.eachCount(); val hi = there.groupingBy { Triple(it.bookingDate.dayOfMonth, Math.round(it.amount * 100).toInt(), who(it.counterparty, it.reference, s.cutText)) }.eachCount()
                    for ((k, n) in wi) if ((hi[k] ?: 0) < n) { hidden++; badLost++; bad = true }
                    for (k in w.keys + h.keys) { val d = (h[k] ?: 0) - (w[k] ?: 0); if (d < 0) { lost -= d; bad = true; badLost++ }; if (d > 0) { doubled += d; if (examples.size < 3) bad = true } }
                } else for (k in want.keys + have.keys) { val d = (have[k] ?: 0) - (want[k] ?: 0); if (d != 0) { if (d < 0) badLost++; other++; bad = true } }
                if (bad) { if (badLost in 1..4) examples += "round $round $log\n   real ${read.sortedBy { it.time }.map { "${it.day}: ${it.cents} ${names[it.who]} „${it.text}“ g${it.group}" }}\n   there ${there.sortedBy { it.bookingDate }.map { "${it.bookingDate.dayOfMonth}: ${Math.round(it.amount * 100)} ${it.counterparty} „${it.reference}“ ${it.dedupeKey.take(10)}" }}"; break }
            }
        }
        println("TRUTH $name: $rounds rounds, $files files: missing $lost, missing behind a double $hidden, too many $doubled, days with another sum $other (too low $badLost)"); examples.take(8).forEach { println("TRUTHEX $name $it") }
        lost + hidden + badLost to doubled + other
    }
    private val any = { r: Random -> Style(r.nextBoolean(), r.nextBoolean(), r.nextBoolean(), r.nextBoolean(), r.nextInt(4) == 0, false) }

    @Test fun nothingIsEverMissing() {
        val a = run("single payments", 500, 1, groups = false, refs = true, style = any)
        val b = run("no reference of the bank", 300, 2, groups = false, refs = false, style = any)
        val c = run("text cut to 12", 300, 3, groups = false, refs = true) { r -> Style(false, r.nextBoolean(), false, true, false, true) }
        val d = run("same words", 200, 4, groups = false, refs = true) { Style(false, false, false, true, false, false) }
        val e = run("collective bookings", 400, 5, groups = true, refs = true, style = any)
        val f = run("collective bookings, same words", 400, 6, groups = true, refs = true) { Style(false, false, false, true, false, false) }
        assertEquals("missing", listOf(0, 0, 0, 0, 0, 0), listOf(a, b, c, d, e, f).map { it.first })
    }

    /** Added by hand although it looked known: both files again bring nothing more. And the known limit: a file with only the new payment. */
    @Test fun addedAnywayStaysAndTheKnownLimit(): Unit = runBlocking(Dispatchers.IO) {
        val s = Style(true, false, true, true, false, false); val one = Pay(1, 11, 2250, 0, "Miete"); val two = Pay(2, 12, 2250, 0, "Miete")
        for (csvFirst in listOf(true, false)) {
            app.database.clearAllTables()
            suspend fun first(p: List<Pay>) = read(csvFirst, if (csvFirst) csv(p, s) else camt(p, true))
            fun other(p: List<Pay>) = if (csvFirst) camt(p, true) else csv(p, s)
            first(listOf(one))
            val r = if (csvFirst) BankImport.importCamt(app, other(listOf(two))) else BankImport.parseCsv(other(listOf(two))).let { BankImport.importCsv(app, it, BankImport.guessMapping(it.header)!!)!! }
            assertEquals("known limit: taken for the first one, but shown", listOf(0, 1), listOf(r.added, r.known.size))
            BankImport.addAnyway(app, r.known.single(), r.format); assertEquals(2, app.database.bankLineDao().getAll().size)
            repeat(2) { first(listOf(one, two)); read(!csvFirst, other(listOf(one, two))) }
            assertEquals("still two, CSV first $csvFirst", 2, app.database.bankLineDao().getAll().size)
        }
    }
}
