package de.chc.termine

import org.junit.Assert.assertEquals
import org.junit.Ignore
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneId
import de.chc.verbund.KontorTermineContract as C

/** The phone calendar entry on the night of the change to summer time (PhoneCalendar.kt, not C7's file). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PhoneCalendarSummerTimeTest {
    @Ignore("Bug, reported to M: PhoneCalendar.entry adds the minutes to midnight in real time, so on 28.03.2027 an " +
        "08:00 appointment goes into the calendar at 09:00.")
    @Test fun eightOClockStaysEightOClockOnTheSpringSunday() {
        val e = PhoneCalendar.entry(C.Termin(1, "TEST", date = "2027-03-28", startMinute = 8 * 60, endMinute = 9 * 60),
            zone = ZoneId.of("Europe/Berlin"))
        assertEquals("2027-03-28T06:00:00Z", Instant.ofEpochMilli(e.startMillis).toString())
        assertEquals("2027-03-28T07:00:00Z", Instant.ofEpochMilli(e.endMillis).toString())
    }
}
