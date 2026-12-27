package de.chc.rechnung.belege.bank

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config
import kotlin.random.Random

/**
 * Several payments of one customer with the same day and amount: the hint names the closest one, or none. Whoever follows a wrong
 * hint ignores a real payment. TEST data only.
 */
@Config(qualifiers = "w411dp-h891dp-mdpi")
class BankClosestPairTest : BankLookAlike("closest") {
    private fun p(text: String, name: String = "TEST Bernd", iban: String = a) = P(name, iban, text, "R" + text.hashCode() + name.hashCode())
    /** The texts of the pairs, stored first, when [stored] is read first and then [new]. */
    private fun pairs(stored: List<P>, new: List<P>, csvFirst: Boolean): Set<Pair<String, String>> {
        nothingStored(); read(if (csvFirst) csv(*stored.toTypedArray()) else camt(*stored.toTypedArray()))
        val r = read(if (csvFirst) camt(*new.toTypedArray()) else csv(*new.toTypedArray()))
        val m = runBlocking(Dispatchers.IO) { app.database.bankLineDao().getAll() }.associateBy { it.id }
        assertEquals("each in one pair at most", 2 * r.alike.size, r.alike.flatMap { it.toList() }.toSet().size)
        return r.alike.map { (n, o) -> m.getValue(o).reference to m.getValue(n).reference }.toSet()
    }
    /** The same in every order of the lines, with either file first. */
    private fun check(stored: List<P>, new: List<P>, vararg want: Pair<String, String>) {
        for (csvFirst in listOf(true, false)) for (s in listOf(stored, stored.reversed())) for (n in listOf(new, new.reversed()))
            assertEquals("csvFirst $csvFirst, stored ${s.map { it.text }}, new ${n.map { it.text }}", want.toSet(), pairs(s, n, csvFirst))
    }

    @Test fun theClosestOfSeveralStored() = check(listOf(p("RE 2026-7"), p("Rechnung 2026-2 Brennholz")), listOf(p("Rechnung 2026-2 vom 1.12.")), "Rechnung 2026-2 Brennholz" to "Rechnung 2026-2 vom 1.12.")
    @Test fun theCloserOfTwoNewOnes() = check(listOf(p("Rechnung 2026-2 Brennholz")), listOf(p("RE 2026-7"), p("Rechnung 2026-2 vom 1.12.")), "Rechnung 2026-2 Brennholz" to "Rechnung 2026-2 vom 1.12.")
    @Test fun twoAndTwo() = check(listOf(p("RE 2026-2 Holz"), p("RE 2026-7 Holz")), listOf(p("Rechnung 2026-7 Danke"), p("Rechnung 2026-2 Danke")),
        "RE 2026-2 Holz" to "Rechnung 2026-2 Danke", "RE 2026-7 Holz" to "Rechnung 2026-7 Danke")
    @Test fun zerosBeforeANumberMeanNothing() = check(listOf(p("RE 2026-002"), p("RE 2026-007")), listOf(p("Rechnung 2026-2")), "RE 2026-002" to "Rechnung 2026-2")
    /** The words speak for one, the number for the other. */
    @Test fun undecidedNamesNone() = check(listOf(p("Rechnung Brennholz Lieferung 7"), p("RE 2")), listOf(p("Rechnung Brennholz 2")))
    @Test fun equallyCloseNamesNone() {
        check(listOf(p("RE 2026-7"), p("RE 2026-8")), listOf(p("RE 2026-9")))
        check(listOf(p("RE 2026-9")), listOf(p("RE 2026-7"), p("RE 2026-8")))
        check(listOf(p("RE 2026-7"), p("RE 2026-8")), listOf(p("")))
        check(listOf(p("RE 2026-7"), p("Rechnung 2026-8 vom Dezember")), listOf(p(""))) // a similar length is no reason
        check(listOf(p("RE 2026-7 Holz"), p("RE 2026-8")), listOf(p("RE 2026-9")))
        check(listOf(p("")), listOf(p("RE 2026-7"), p("RE 2026-8")))
    }
    /** Two that nobody can tell apart: either is right. */
    @Test fun twoEqualStoredOnes() = check(listOf(p("RE 2026-7"), p("RE 2026-7")), listOf(p("RE 2026-9")), "RE 2026-7" to "RE 2026-9")
    @Test fun twoEqualNewOnes() = check(listOf(p("RE 2026-9")), listOf(p("RE 2026-7"), p("RE 2026-7").let { P(it.name, it.iban, it.text, "R2") }), "RE 2026-9" to "RE 2026-7")
    @Test fun theNameDecidesWhenTheTextsDoNot() {
        val s = listOf(p("Holz", "TEST Bernd Maria", ""), p("Holz und Kohle", "TEST Bernd Maria Anna", ""))
        check(s, listOf(p("Danke", "TEST Bernd Maria Anna", "")), "Holz und Kohle" to "Danke")
    }

    /** Random files: the same pairs in whatever order the lines come and whichever file is first. */
    @Test fun theOrderNeverMatters() {
        var named = 0
        repeat(250) { n ->
            val r = Random(n); val words = listOf("RE", "Rechnung", "2026", "7", "8", "9", "Holz", "Danke")
            fun some() = List(r.nextInt(1, 4)) { p(List(r.nextInt(1, 5)) { words.random(r) }.joinToString(" "), listOf("TEST Bernd", "TEST Bernd Maria", "").random(r), listOf(a, a, "").random(r)) }.distinctBy { it.text }
            val x = some(); val y = some(); val want = pairs(x, y, true); named += want.size
            assertEquals("run $n shuffled", want, pairs(x.shuffled(r), y.shuffled(r), true))
            assertEquals("run $n the other file first", want, pairs(y, x, false).map { (s, w) -> w to s }.toSet())
        }
        assertTrue("$named pairs", named > 50)
    }
}
