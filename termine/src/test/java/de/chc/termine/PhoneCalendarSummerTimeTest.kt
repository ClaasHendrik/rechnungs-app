package de.chc.termine

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import de.chc.verbund.KontorTermineContract as C

/** The phone calendar entry around the two changes of summer time: 28.03.2027 and 31.10.2027 in Germany. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PhoneCalendarSummerTimeTest {
    private fun entry(date: String, start: Int, end: Int, repeat: String? = null, skips: List<String> = emptyList()) =
        PhoneCalendar.entry(C.Termin(1, "TEST", date = date, startMinute = start, endMinute = end, repeatRule = repeat),
            skips.map(LocalDate::parse), ZoneId.of("Europe/Berlin"))

    private fun utc(millis: Long) = Instant.ofEpochMilli(millis).toString()
    private fun assertTimes(start: String, end: String, e: PhoneCalendar.Entry) {
        assertEquals(start, utc(e.startMillis)); assertEquals(end, utc(e.endMillis))
    }

    @Test fun eightOClockStaysEightOClockOnTheSpringSunday() =
        assertTimes("2027-03-28T06:00:00Z", "2027-03-28T07:00:00Z", entry("2027-03-28", 8 * 60, 9 * 60))

    @Test fun eightOClockStaysEightOClockOnTheAutumnSunday() =
        assertTimes("2027-10-31T07:00:00Z", "2027-10-31T08:00:00Z", entry("2027-10-31", 8 * 60, 9 * 60))

    /** 01:00 to 04:00 by the clock: two real hours in spring, four in autumn. */
    @Test fun anAppointmentAcrossTheChangeEndsAtItsClockTime() {
        assertTimes("2027-03-28T00:00:00Z", "2027-03-28T02:00:00Z", entry("2027-03-28", 60, 4 * 60))
        assertTimes("2027-10-30T23:00:00Z", "2027-10-31T03:00:00Z", entry("2027-10-31", 60, 4 * 60))
    }

    @Test fun cancelledDatesOfASeriesMatchOnBothSundays() {
        val e = entry("2027-03-21", 8 * 60, 9 * 60, "WEEKLY", listOf("2027-03-28", "2027-10-31"))
        assertEquals("20270328T060000Z,20271031T070000Z", e.exdate)
    }

    @Test fun aSeriesStartingOnSuchANightKeepsItsLength() {
        assertEquals("PT180M", entry("2027-03-28", 60, 4 * 60, "WEEKLY").durationText)
        assertEquals("PT180M", entry("2027-10-31", 60, 4 * 60, "WEEKLY").durationText)
    }
}
