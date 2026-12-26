package de.chc.rechnung.safety

import de.chc.rechnung.domain.backup.BackupTidy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.random.Random

/** 772: which copies stay (docs/testing/backup-261225/plan.md, section 1). Names only, no files. */
class BackupTidyTest {
    private val prefix = "RechnungsApp_Backup_"
    private val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmm")
    private fun evening(day: String, year: Int = 2026) = "$prefix$year-${day}_2100_auto.zip"
    private fun hand(day: String, time: String, year: Int = 2026) = "$prefix$year-${day}_${time}_manuell.zip"

    private fun left(copies: List<String>, written: String, newest: Int = 5, days: Int = 5, budget: Long? = null, size: (String) -> Long? = { 100 }): List<String> {
        val gone = BackupTidy.toDelete(copies.shuffled(Random(1)), written, prefix, newest, days, budget, { it }, size)
        assertEquals("nothing twice", gone.distinct(), gone)
        return copies - gone.toSet()
    }
    private fun check(stay: List<String>, copies: List<String>, written: String, budget: Long? = null, size: (String) -> Long? = { 100 }) = assertEquals(stay, left(copies, written, budget = budget, size = size))

    @Test fun severalADay() {
        val all = listOf("12-22", "12-23", "12-24").map { evening(it) } + (10..14).map { hand("12-25", "${it}00") }
        check(all, all, all.last())
        val more = all + hand("12-25", "1500") + hand("12-25", "1600")
        check(more.take(3) + more.takeLast(5), more, more.last())
    }

    @Test fun aWeeksGap() {
        val all = listOf("12-11", "12-12", "12-15", "12-16", "12-25").map { evening(it) }
        check(all, all, all.last())
        check(all.drop(1) + evening("12-26"), all + evening("12-26"), evening("12-26"))
    }

    @Test fun nineAtMostAndTheDaysCountFromTheLastOneWithABackup() {
        val days = listOf("12-01", "12-05", "12-06", "12-10", "12-20", "12-21").flatMap { d -> listOf(hand(d, "0900"), hand(d, "1200"), evening(d)) }
        check(listOf("12-05", "12-06", "12-10").map { evening(it) } + days.takeLast(5), days, days.last())
        val sameDay = listOf("12-21", "12-22", "12-23", "12-24").map { evening(it) } + (10..14).map { hand("12-25", "${it}00") }
        assertEquals(9, left(sameDay + hand("12-20", "0900"), sameDay.last()).size)
    }

    /** The clock was ahead: these go first, one each evening, and the evenings since stay. */
    @Test fun clockWasAhead() {
        var there = (1..5).map { evening("01-0$it", 2027) }
        for (d in 24..29) { val new = evening("12-$d"); there = left(there + new, new); assertTrue("$d: $there", new in there) }
        assertEquals((25..29).map { evening("12-$it") }, there)
    }

    @Test fun clockSetBackTooFar() {
        val good = (21..25).map { evening("12-$it") }; val new = evening("01-01", 2020)
        check(good.drop(1) + new, good + new, new)
        val right = evening("12-26")
        check(good.drop(1) + right, good.drop(1) + new + right, right)
    }

    /** Two phones, one folder, both every evening five minutes apart: neither deletes the other's new copy. */
    @Test fun twoDevices() {
        var there = emptyList<String>()
        for (d in 1..28) {
            val b = "${prefix}2026-12-%02d_2105_auto.zip".format(d); val a = "${prefix}2026-12-%02d_2100_auto.zip".format(d)
            there = left(there + b, b, newest = 10); there = left(there + a, a, newest = 10)
            assertTrue("$d", a in there && b in there)
        }
        assertTrue("${there.size}", there.size <= 14)
    }

    /** The day of margin: up to exactly one day later is no wrong clock. */
    @Test fun margin() {
        val new = hand("12-25", "1200"); val old = (1..5).map { evening("12-1$it") }
        val within = hand("12-26", "1200"); val beyond = hand("12-26", "1201")
        check(old.drop(2) + within + new, old + within + new, new)
        check(old.drop(1) + new, old + beyond + new, new)
    }

    @Test fun sameMinuteAndNamesOfTheStorage() {
        val m = "${prefix}2026-12-25_2104_manuell"
        val all = listOf("$m.zip", "$m (1).zip", "$m(2).zip") + (2..12).map { "${m}_$it.zip" } + "${m}_12 (1).rabk"
        check(listOf("${m}_9.zip", "${m}_10.zip", "${m}_11.zip", "${m}_12.zip", "${m}_12 (1).rabk"), all, all.last())
    }

    @Test fun otherNamesStay() {
        val foreign = listOf("Kontor_fuer_PC_2026-01-01_2100.zip", "$prefix.zip", "${prefix}2026-02-30_2100_auto.zip", "${prefix}2026-01-01_2560.zip",
            "${prefix}2026-01-01_2100_auto.zip.part", "${prefix}2026-01-01_2100_auto Kopie.zip", "${prefix}2026-01-01_2100_wichtig.zip",
            "x${prefix}2026-01-01_2100.zip", "Sicherheitskopie_vor_Wiederherstellung_2026-01-01_210000.zip", "Urlaub.zip", "")
        val ours = (1..7).map { evening("12-0$it") }
        check(foreign + ours.takeLast(5), foreign + ours, ours.last())
    }

    /** Without the new copy in the list, or with a name for it that is not ours, nothing goes. */
    @Test fun inDoubtNothingGoes() {
        val ours = (1..9).map { evening("12-0$it") }
        check(ours, ours, evening("12-10"))
        check(ours + "neu.zip", ours + "neu.zip", "neu.zip")
    }

    @Test fun emptyCopiesTakeNoPlace() {
        val all = (10..19).map { evening("12-$it") }
        val empty = setOf(all[3], all[8])
        val size = { n: String -> if (n in empty) 0L else 100L }
        // The eighth is newer than what stays: it takes no place, but is left. The third is older than all that stay.
        check(listOf(4, 5, 6, 7, 8, 9).map { all[it] }, all, all.last(), size = size)
        check(all.takeLast(5), all, all.last()) { null }
        check(all.takeLast(5), all, all.last()) { 0 }
        check(all.takeLast(5), all, all.last(), budget = 1) { 0 }
        assertEquals("mixed: the full ones and what would stay anyway", listOf(0, 1, 2, 5, 6, 7, 8, 9), left(all, all.last()) { if (it in all.subList(3, 9)) 0 else 100 }.map { all.indexOf(it) })
        assertEquals("the new one counts, whatever size is named", all.takeLast(5), left(all, all.last()) { if (it == all.last()) 0 else null })
    }

    @Test fun budget() {
        val all = listOf(evening("12-22"), evening("12-23"), evening("12-24"), hand("12-25", "1000"), hand("12-25", "1100"), hand("12-25", "1200"))
        check(all, all, all.last(), 600)
        check(all - all[3], all, all.last(), 599)
        check(all - all[3] - all[4], all, all.last(), 400)
        check(listOf(all[1], all[2], all[5]), all, all.last(), 399)
        check(listOf(all[2], all[5]), all, all.last(), 1)
        check(all.takeLast(2), all.takeLast(3), all.last(), 1)
    }

    /** The rule is broken and wants to delete everything, also the new one: only three go, the oldest. */
    @Test fun theNetUnderABrokenRule() {
        val all = (10..25).map { evening("12-$it") }; val new = all.last(); val foreign = "Urlaub.zip"
        fun gone(wanted: List<String>, there: List<String> = all) = BackupTidy.net(wanted, there + foreign, new, prefix, 10) { it }
        assertEquals(all.take(3), gone(all.reversed() + foreign).sorted())
        assertEquals("only the new one, yesterday's and a foreign file", emptyList<String>(), gone(listOf(all[14], new, foreign)))
        assertEquals("at least ten stay", all.drop(4).take(2), gone(all.reversed(), all.drop(4)).sorted())
        assertEquals(emptyList<String>(), gone(all.reversed(), all.takeLast(10)))
        repeat(1_000) { val g = gone(all.shuffled(Random(it))); assertEquals("$g", 3, g.size); assertTrue("$g", new !in g && all[14] !in g) }
    }

    /** Any list: never the new one, never more than nine and fourteen, always the newest and one per day, foreign names untouched. */
    @Test fun anyList() {
        val r = Random(772); var most = 0; var mostInFolder = 0
        repeat(20_000) { round ->
            val now = LocalDateTime.of(2026, 12, 25, 21, 4)
            val span = listOf(3_000L, 20_000L).random(r) // some lists with many on one day
            val copies = List(r.nextInt(40)) { now.minusMinutes(r.nextLong(1, 1_000) + if (r.nextBoolean()) r.nextLong(span) else 0) }.distinct().sorted().map { "$prefix${it.format(fmt)}_auto.zip" }
            val new = "$prefix${now.format(fmt)}_auto.zip"; val folder = r.nextBoolean(); val newest = if (folder) 10 else 5
            val stay = left(copies + new, new, newest)
            if (folder) mostInFolder = maxOf(mostInFolder, stay.size) else most = maxOf(most, stay.size)
            val wanted = (copies + new).takeLast(newest) + (copies + new).groupBy { it.substring(prefix.length, prefix.length + 10) }.values.toList().takeLast(5).map { it.last() }
            assertEquals("round $round", wanted.distinct().sorted(), stay)
        }
        assertEquals(9, most); assertEquals(14, mostInFolder)
    }
}
