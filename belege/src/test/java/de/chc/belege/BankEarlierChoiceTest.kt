package de.chc.belege

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.bank.BankImport
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import kotlin.random.Random
import de.chc.verbund.KontorBelegeContract as C

/** A bank whose columns were chosen anew: every payment is there once, also when Kontor misses an answer on the way. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class BankEarlierChoiceTest {
    private val app: RechnungApp = ApplicationProvider.getApplicationContext()
    private val header = "Buchungstag;Name;Notiz;Betrag;Verwendungszweck"
    private val first = BankImport.CsvMapping(0, 3, 1, -1, 2)
    private val second = BankImport.CsvMapping(0, 3, 1, -1, 4)
    private val rows = (1..3).map { "0$it.12.2026;TEST Name $it;TEST Notiz $it;$it,00;TEST-RE $it" }
    private fun csv(rows: List<String>) = BankImport.parseCsv((listOf(header) + rows).joinToString("\n").toByteArray())
    private fun lines() = runBlocking { app.database.bankLineDao().getAll() }

    @Before fun setUp() { FakeKontor(app).install() }

    private fun missing(n: Int, op: String, block: () -> Unit): Boolean {
        val real = app.database.call; var seen = 0
        app.database.call = { m, a, e -> if (a != null && a.startsWith("{") && JSONObject(a).optString("op") == op && ++seen == n) null else real(m, a, e) }
        try { block() } finally { app.database.call = real }
        return seen >= n
    }

    @Test fun missedAnswerWhileChoosingAnew() {
        val faults = mutableListOf<String>()
        for (n in 1..2) {
            FakeKontor(app).install()
            runBlocking { BankImport.importCsv(app, csv(rows), first) }
            assertEquals(3, lines().size)
            val r = missing(n, C.MAPPING_GET) { runBlocking { runCatching { BankImport.importCsv(app, csv(rows), second) } } }
            println("BANK choose anew, answer $n missed ($r): ${lines().size} lines")
            if (lines().size != 3) faults += "choosing anew, answer $n: ${lines().size}"
            runBlocking { runCatching { BankImport.importCsv(app, csv(rows), second) } }
            if (lines().size != 3) faults += "choosing anew, answer $n, asked again: ${lines().size}"
        }
        for (n in 1..2) {
            FakeKontor(app).install()
            runBlocking { BankImport.importCsv(app, csv(rows), first); BankImport.importCsv(app, csv(rows), second) }
            assertEquals(3, lines().size)
            val f = File(app.cacheDir, "t$n.csv").apply { writeText((listOf(header) + rows).joinToString("\n")) }
            val r = missing(n, C.MAPPING_GET) { runBlocking { runCatching { BankImport.openFrom(app, android.net.Uri.fromFile(f)) } } }
            println("BANK same file later, answer $n missed ($r): ${lines().size} lines")
            if (lines().size != 3) faults += "same file later, answer $n: ${lines().size}"
        }
        assertEquals(emptyList<String>(), faults)
    }

    /** Whole days in every file, equal payments, any order, any choice of columns: the right number per day and amount. */
    @Test fun manyFilesAndChoices() {
        val faults = mutableListOf<String>()
        for (seed in 1..400) {
            val r = Random(seed); FakeKontor(app).install()
            val all = List(r.nextInt(3, 14)) { val d = r.nextInt(1, 6); d to "0$d.12.2026;TEST ${r.nextInt(2)};N${r.nextInt(2)};${r.nextInt(1, 3)},00;R${r.nextInt(3)}" }
            val seen = mutableSetOf<Int>(); val steps = StringBuilder()
            repeat(r.nextInt(2, 6)) {
                val from = r.nextInt(1, 6); val to = r.nextInt(from, 6)
                val part = all.filter { it.first in from..to }.shuffled(r); if (part.isEmpty()) return@repeat
                val m = BankImport.CsvMapping(0, 3, listOf(-1, 1).random(r), -1, listOf(-1, 2, 4).random(r))
                runBlocking { BankImport.importCsv(app, csv(part.map { it.second }), m) }
                seen += from..to; steps.append("$from-$to $m; ")
                fun key(s: String) = s.split(";").let { it[0].take(2) + "/" + it[3].substringBefore(',') }
                val want = all.filter { it.first in seen }.groupingBy { key(it.second) }.eachCount()
                val have = lines().groupingBy { "%02d/%d".format(it.bookingDate.dayOfMonth, it.amount.toInt()) }.eachCount()
                if (want != have) { faults += "seed $seed: $steps want $want have $have"; return@repeat }
            }
        }
        println("BANK random: ${faults.size} of 400 wrong"); faults.take(3).forEach(::println)
        assertEquals(0, faults.size)
    }

    /** Two payments of one payer, same day, same amount: the older one is stored with a choice that does not hold the text. */
    @Test fun theNewOneOfTwoAlikeIsTheOneAdded() {
        runBlocking {
            BankImport.importCsv(app, csv(listOf("01.12.2026;TEST A;N;50,00;TEST-RE 1")), BankImport.CsvMapping(0, 3, 1, -1, -1))
            BankImport.importCsv(app, csv(listOf("01.12.2026;TEST A;N;50,00;TEST-RE 2", "01.12.2026;TEST A;N;50,00;TEST-RE 1")), second)
        }
        println("BANK alike: " + lines().map { it.reference })
        assertEquals(2, lines().size)
    }

    private fun stored() = runBlocking { listOf(app.database.bankCsvMappingDao().get(csv(rows).signature), app.database.bankCsvMappingDao().get(csv(rows).signature + "|#earlier")) }

    /** Any of the answers missing, in both ways in: the import stops with the known sentence and changes nothing; tried again, everything is right. */
    @Test fun aMissedAnswerStopsTheImportAndTheSecondTryIsRight() {
        val file = android.net.Uri.fromFile(File(app.cacheDir, "TEST-again.csv").apply { writeText((listOf(header) + rows).joinToString("\n")) })
        for (anew in listOf(true, false)) for (n in 1..2) {
            val way = "${if (anew) "choosing anew" else "same file later"}, answer $n"
            FakeKontor(app).install()
            runBlocking { BankImport.importCsv(app, csv(rows), first); if (!anew) BankImport.importCsv(app, csv(rows), second) }
            val before = stored()
            suspend fun go() = if (anew) BankImport.importCsv(app, csv(rows), second)!! else (BankImport.openFrom(app, file) as BankImport.Opened.Imported).result
            var said: String? = "nothing"
            assertEquals(way, true, missing(n, C.MAPPING_GET) { said = runBlocking { runCatching { go() } }.exceptionOrNull()?.message })
            assertEquals(way, C.NO_KONTOR, said)
            assertEquals(way, before to 3, stored() to lines().size)
            assertEquals(way, BankImport.Result(0, 3, "CSV"), runBlocking { go() })
            assertEquals(way, 3, lines().size)
            assertEquals("$way: both choices are kept", listOf(second.encode(), first.encode()), stored())
        }
    }
}
