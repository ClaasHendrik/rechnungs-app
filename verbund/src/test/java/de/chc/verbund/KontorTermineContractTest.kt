package de.chc.verbund

import de.chc.verbund.KontorTermineContract as C
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

/** Termine contract: JSON round trips and the shared rules (series, several days, order within a day). TEST data only. */
@RunWith(RobolectricTestRunner::class)
class KontorTermineContractTest {
    private fun d(day: Int, month: Int = 12) = LocalDate.of(2026, month, day)
    private fun t(id: Long, date: LocalDate, title: String = "TEST $id", start: Int? = null, end: Int? = null,
                  endDate: LocalDate? = null, rule: String? = null, until: LocalDate? = null) =
        C.Termin(id = id, title = title, date = date.toString(), startMinute = start, endMinute = end, endDate = endDate?.toString(),
            repeatRule = rule, repeatUntil = until?.toString())

    @Test fun roundTrips() {
        val full = C.Termin(7, "TEST Lieferung", "LIEFERUNG", "2026-12-14", "2026-12-15", 480, 600, 3, 4, 5, 6, "OTHER",
            "TEST-Weg", "1", "12345", "TEST-Dorf", "Hof hinten", "ERLEDIGT", "2026-12-15", "WEEKLY", "2027-01-31",
            true, 99, 60, listOf("Anna", "Klaus"), "TEST Kunde", "TEST-Weg 1, 12345 TEST-Dorf", "AU-2026-001")
        assertEquals(full, C.termin(C.terminJson(full)))
        val bare = C.Termin(title = "TEST", date = "2026-12-14")
        assertEquals(bare, C.termin(C.terminJson(bare)))
        val w = C.Week(listOf(full, bare), listOf(C.Skip(7, "2026-12-21")))
        assertEquals(w, C.week(C.weekJson(w)))
        val done = C.Done(7, true, "2026-12-15", orderDelivered = true, takeDateForInvoice = true)
        assertEquals(done, C.done(C.doneJson(done)))
        val links = C.Links(listOf(C.Link(1, "AU-2026-001 vom 01.12.2026", "TEST-Weg 1")), emptyList(), listOf(C.Link(2, "TEST Projekt")))
        assertEquals(links, C.links(C.linksJson(links)))
        assertEquals(listOf("Anna", "Klaus"), C.workers(C.workersJson(listOf("Anna", "Klaus"))))
        assertEquals(full, C.answer(C.okJson(C.terminJson(full)), C::termin).value)
        assertEquals("Nein", C.answer(C.errorJson("Nein"), C::termin).error)
        assertEquals(C.NO_ANSWER, C.answer(null, C::termin).error)
    }

    @Test fun weeklySeriesAndSkips() {
        val s = t(1, d(1), rule = "WEEKLY")
        assertEquals(listOf(d(8), d(15), d(22)), C.starts(s, d(7), d(22)))
        assertEquals(listOf(d(8), d(22)), C.starts(s, d(7), d(22), setOf(d(15))))
        assertEquals(listOf(d(8), d(15)), C.starts(s.copy(repeatUntil = d(15).toString()), d(7), d(31)))
        assertEquals(listOf(d(15), d(29)), C.starts(s.copy(repeatRule = "BIWEEKLY"), d(7), d(31)))
        val occ = C.occurrences(listOf(s), d(7), d(22), listOf(C.Skip(1, d(15).toString()), C.Skip(1, d(22).toString(), skipped = false)))
        assertEquals(listOf(d(8), d(22)), occ.map { it.day })
    }

    @Test fun monthlyKeepsTheDayAndClampsShortMonths() {
        val m = t(1, LocalDate.of(2026, 1, 31), rule = "MONTHLY")
        assertEquals(listOf(LocalDate.of(2026, 2, 28), LocalDate.of(2026, 3, 31)), C.starts(m, LocalDate.of(2026, 2, 1), LocalDate.of(2026, 3, 31)))
    }

    @Test fun jobOverSeveralDaysShowsOnEachDay() {
        val job = t(1, d(14), start = 7 * 60, endDate = d(16))
        val o = C.occurrences(listOf(job), d(15), d(20))
        assertEquals(listOf(d(15), d(16)), o.map { it.day })
        assertEquals("Fortsetzung", C.timeLabel(o[0]))
        assertEquals(0, C.starts(job, d(17), d(18)).size)
    }

    @Test fun withinADayWholeDayFirstThenByTime() {
        val o = C.occurrences(listOf(t(1, d(14), "TEST spät", start = 14 * 60), t(2, d(14), "TEST früh", start = 8 * 60, end = 9 * 60 + 30),
            t(3, d(14), "TEST ganzer Tag")), d(14), d(14))
        assertEquals(listOf(3L, 2L, 1L), o.map { it.termin.id })
        assertEquals(listOf("ganztägig", "08:00–09:30", "14:00"), o.map(C::timeLabel))
    }

    @Test fun clockParsing() {
        assertEquals(480, C.parseClock("8")); assertEquals(510, C.parseClock("08:30")); assertEquals(510, C.parseClock("8.30"))
        assertNull(C.parseClock("25:00")); assertNull(C.parseClock("acht"))
    }
}
