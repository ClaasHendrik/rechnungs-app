package de.chc.termine

import android.content.ContentValues
import android.content.Context
import android.provider.CalendarContract.Events
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import de.chc.verbund.KontorTermineContract as C

/**
 * The remembered number of a calendar entry can belong to something else by now: the calendar was emptied and counts anew, or the app's
 * settings came to a new phone. What is not recognisably ours is never changed or deleted. TEST data only.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CalendarOwnEntryTest {
    private val app: TermineApp = ApplicationProvider.getApplicationContext()
    private val fake = FakeTermineSource()
    private val store = FakeCalendarStore()
    private val prefs = app.getSharedPreferences("termine_calendar", Context.MODE_PRIVATE)

    @Before fun setUp() {
        fake.termine.clear(); app.source = fake; app.clock = { LocalDate.of(2026, 12, 21) }; app.calendarAllowed = { true }
        app.calendarMode = PhoneCalendar.ALWAYS; app.calendarStore = store; app.calendarThread = Dispatchers.Unconfined
    }
    private fun termin(id: Long, title: String = "TEST $id", date: String = "2026-12-28") = C.Termin(id, title, "EINSATZ", date, startMinute = 600, endMinute = 660)
    private fun change(id: Long, f: (C.Termin) -> C.Termin) = fake.termine.replaceAll { if (it.id == id) f(it) else it }
    private fun catchUp() = runBlocking { app.catchUpCalendar() }
    private fun titles() = store.events.values.map { it.getAsString(Events.TITLE) }.sorted()
    private fun foreign() = ContentValues().apply { put(Events.CALENDAR_ID, 7L); put(Events.TITLE, "TEST Zahnarzt"); put(Events.DTSTART, 1_800_000_000_000L) }
    /** As a version before the mark left it: the entry and its number, nothing else. */
    private fun oldEntry(t: C.Termin): Long = store.upsert(null, PhoneCalendar.values(PhoneCalendar.entry(t), 7)).also { prefs.edit().putLong("e${t.id}", it).commit() }

    @Test fun aForeignEntryIsNeitherChangedNorDeleted() {
        fake.termine += listOf(termin(50), termin(51)); catchUp()
        val numbers = listOf(app.eventId(50)!!, app.eventId(51)!!)
        store.events.clear(); numbers.forEach { store.events[it] = foreign() }
        change(50) { it.copy(title = "TEST neu") }; fake.termine.removeAll { it.id == 51L }; repeat(2) { catchUp() }
        assertEquals(listOf("TEST Zahnarzt", "TEST Zahnarzt", "TEST neu"), titles())
        assertEquals(foreign(), store.events[numbers[0]]); assertEquals(foreign(), store.events[numbers[1]])
        assertNull(app.eventId(51))
        change(50) { it.copy(date = "2026-12-30") }; catchUp()
        assertEquals("from then on its own entry follows", 3, store.events.size)
    }

    /** First start after the update, the numbers of the old version are foreign entries. */
    @Test fun foreignFromTheOldVersion() {
        fake.termine += termin(50)
        store.events[5] = foreign(); prefs.edit().putLong("e50", 5).commit()
        repeat(2) { catchUp() }
        assertEquals(foreign(), store.events[5]); assertEquals(listOf("TEST 50", "TEST Zahnarzt"), titles())
    }

    /** The emptied calendar counts anew: the number belongs to another appointment of ours. */
    @Test fun theNumberOfAnotherAppointment() {
        fake.termine += listOf(termin(50), termin(51)); catchUp()
        val other = app.eventId(51)!!
        prefs.edit().putLong("e50", other).commit()
        change(50) { it.copy(title = "TEST neu") }; repeat(2) { catchUp() }
        assertEquals("nothing of 51 is overwritten", "TEST 51", store.events[other]!!.getAsString(Events.TITLE))
        assertEquals("TEST neu", store.events[app.eventId(50)]!!.getAsString(Events.TITLE))
        prefs.edit().putLong("e50", other).commit(); fake.termine.removeAll { it.id == 50L }; catchUp()
        assertEquals("TEST 51", store.events[other]!!.getAsString(Events.TITLE))
    }

    /** Written by the released version, changed in Kontor since: how many entries after the first start, and it stays so. */
    private fun fromTheOldVersion(now: (C.Termin) -> C.Termin): Int {
        val event = oldEntry(termin(50)); fake.termine += now(termin(50))
        catchUp(); val n = store.events.size
        if (n == 1) assertEquals("the same entry", event, app.eventId(50))
        change(50) { it.copy(title = "TEST später", date = "2027-01-05") }; repeat(2) { catchUp() }
        assertEquals("it carries the mark now: changed completely, still the same entry", n, store.events.size)
        assertEquals("TEST später", store.events[app.eventId(50)]!!.getAsString(Events.TITLE))
        return n
    }
    @Test fun oldUnchanged() = assertEquals(1, fromTheOldVersion { it })
    @Test fun oldMoved() = assertEquals(1, fromTheOldVersion { it.copy(date = "2026-12-30") })
    @Test fun oldRenamed() = assertEquals(1, fromTheOldVersion { it.copy(title = "TEST anders") })
    /** Known limit: nothing says any more that it is ours. */
    @Test fun oldMovedAndRenamed() = assertEquals(2, fromTheOldVersion { it.copy(title = "TEST anders", date = "2026-12-30") })

    /** Without a mark but written since the app remembers what it wrote: deleted in Kontor, the entry goes. */
    @Test fun deletedWithoutAMark() {
        fake.termine += listOf(termin(50), termin(51)); catchUp()
        for (id in listOf(50L, 51L)) store.events[app.eventId(id)]!!.apply { remove(Events.CUSTOM_APP_PACKAGE); remove(Events.CUSTOM_APP_URI) }
        store.events[app.eventId(51)]!!.apply { put(Events.TITLE, "TEST Zahnarzt"); put(Events.DTSTART, 1L) }
        fake.termine.clear(); catchUp()
        assertEquals(listOf("TEST Zahnarzt"), titles())
    }
    /** Nothing to compare with: rather an old entry too many than a foreign one gone. */
    @Test fun deletedFromTheOldVersionStays() {
        oldEntry(termin(50)); catchUp()
        assertEquals(listOf("TEST 50"), titles()); assertNull(app.eventId(50))
    }

    /** Ours is ours, also when the user has changed it in the calendar; one the user has deleted there comes back with the next change only. */
    @Test fun changedByHand() {
        fake.termine += termin(50); catchUp()
        store.events[app.eventId(50)]!!.apply { put(Events.TITLE, "TEST von Hand"); put(Events.DTSTART, 1L) }
        change(50) { it.copy(date = "2026-12-29") }; catchUp()
        assertEquals(listOf("TEST 50"), titles())
        fake.termine.clear(); catchUp(); assertEquals(0, store.events.size)
    }
}
