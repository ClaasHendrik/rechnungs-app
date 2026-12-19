package de.chc.rechnung.termine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** Termine rules without a database: series, days over several days, order within a day, labels. */
class TermineRulesTest {
    private fun d(day: Int, month: Int = 12) = LocalDate.of(2026, month, day)
    private fun a(id: Long, date: LocalDate, title: String = "TEST $id", start: Int? = null, end: Int? = null,
                  endDate: LocalDate? = null, rule: String? = null, until: LocalDate? = null) =
        Appointment(id = id, title = title, date = date, startMinute = start, endMinute = end, endDate = endDate, repeatRule = rule, repeatUntil = until)

    @Test fun weeklySeriesInAWeekAndSkips() {
        val s = a(1, d(1), rule = TerminRepeat.WEEKLY)
        assertEquals(listOf(d(8), d(15), d(22)), Termine.starts(s, d(7), d(22)))
        assertEquals(listOf(d(8), d(22)), Termine.starts(s, d(7), d(22), setOf(d(15))))
        val until = s.copy(repeatUntil = d(15))
        assertEquals(listOf(d(8), d(15)), Termine.starts(until, d(7), d(31)))
        val bi = s.copy(repeatRule = TerminRepeat.BIWEEKLY)
        assertEquals(listOf(d(15), d(29)), Termine.starts(bi, d(7), d(31)))
    }

    @Test fun monthlyKeepsTheDayAndClampsShortMonths() {
        val m = a(1, LocalDate.of(2026, 1, 31), rule = TerminRepeat.MONTHLY)
        assertEquals(listOf(LocalDate.of(2026, 2, 28), LocalDate.of(2026, 3, 31)),
            Termine.starts(m, LocalDate.of(2026, 2, 1), LocalDate.of(2026, 3, 31)))
    }

    @Test fun jobOverSeveralDaysShowsOnEachDay() {
        val job = a(1, d(14), start = 7 * 60, endDate = d(16))
        val o = Termine.occurrences(listOf(job), d(15), d(20))
        assertEquals(listOf(d(15), d(16)), o.map { it.day })
        assertEquals("Fortsetzung", Termine.timeLabel(o[0]))
        // Starts before the range: still found by its last day.
        assertEquals(1, Termine.starts(job, d(16), d(16)).size)
        assertEquals(0, Termine.starts(job, d(17), d(18)).size)
    }

    @Test fun withinADayWholeDayFirstThenByTime() {
        val list = listOf(a(1, d(14), "TEST spät", start = 14 * 60), a(2, d(14), "TEST früh", start = 8 * 60, end = 9 * 60 + 30), a(3, d(14), "TEST ganzer Tag"))
        val o = Termine.occurrences(list, d(14), d(14))
        assertEquals(listOf(3L, 2L, 1L), o.map { it.appointment.id })
        assertEquals("ganztägig", Termine.timeLabel(o[0]))
        assertEquals("08:00–09:30", Termine.timeLabel(o[1]))
        assertEquals("14:00", Termine.timeLabel(o[2]))
    }

    @Test fun clockParsing() {
        assertEquals(8 * 60, Termine.parseClock("8"))
        assertEquals(8 * 60 + 30, Termine.parseClock("08:30"))
        assertEquals(8 * 60 + 30, Termine.parseClock("8.30"))
        assertNull(Termine.parseClock("25:00"))
        assertNull(Termine.parseClock("acht"))
    }
}
