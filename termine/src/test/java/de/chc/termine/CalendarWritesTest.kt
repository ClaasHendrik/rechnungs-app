package de.chc.termine

import android.content.ContentValues
import android.content.Context
import android.os.Looper
import android.provider.CalendarContract.Events
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.util.concurrent.CountDownLatch
import de.chc.verbund.KontorTermineContract as C

/** What is really written to the phone's calendar, when, and on which thread. TEST data only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CalendarWritesTest {
    private val app: TermineApp = ApplicationProvider.getApplicationContext()
    private val fake = FakeTermineSource()
    private val store = FakeCalendarStore()
    private val today = LocalDate.of(2026, 12, 21)
    @Volatile private var calls = 0
    @Volatile private var onMain = 0
    @Volatile private var slow = 0L
    @Volatile private var refuse = false
    @Volatile private var hold: CountDownLatch? = null
    private val inside = CompletableDeferred<Unit>()
    private fun <T> counted(block: () -> T): T {
        synchronized(this) { calls++; if (Looper.myLooper() == Looper.getMainLooper()) onMain++ }
        if (slow > 0) Thread.sleep(slow)
        return block()
    }

    @Before fun setUp() {
        fake.termine.clear()
        app.source = fake; app.clock = { today }; app.calendarAllowed = { true }; app.calendarMode = PhoneCalendar.ALWAYS
        app.calendarStore = object : CalendarStore {
            override fun calendarId() = counted { store.calendarId() }
            override fun upsert(eventId: Long?, values: ContentValues): Long? = counted {
                if (refuse) null else store.upsert(eventId, values).also { inside.complete(Unit); hold?.await() }
            }
            override fun read(eventId: Long) = counted { if (refuse) null else store.read(eventId) }
            override fun delete(eventId: Long) = counted { if (refuse) false else store.delete(eventId) }
        }
    }

    private fun termin(id: Long, title: String = "TEST $id", date: String = "2026-12-28") = C.Termin(id, title, "EINSATZ", date, startMinute = 600, endMinute = 660)
    private fun change(id: Long, f: (C.Termin) -> C.Termin) = fake.termine.replaceAll { if (it.id == id) f(it) else it }
    private fun catchUp() = runBlocking { app.catchUpCalendar() }
    private fun titles() = store.events.values.map { it.getAsString(Events.TITLE) }.sorted()

    @Test fun aChangeTheCalendarDidNotTakeFollowsLater() {
        fake.termine += termin(50); catchUp()
        val event = app.eventId(50)
        store.calendar = null // the account was taken off the phone
        change(50) { it.copy(title = "TEST neu") }; catchUp()
        assertEquals(listOf("TEST 50"), titles())
        store.calendar = 7; catchUp()
        assertEquals(listOf("TEST neu"), titles())
        refuse = true; change(50) { it.copy(title = "TEST noch neuer") }; catchUp()
        refuse = false; catchUp()
        assertEquals(listOf("TEST noch neuer"), titles())
        assertEquals("still the same entry", event, app.eventId(50))
    }

    @Test fun offAndAskWriteNothing() {
        fake.termine += termin(50)
        for (mode in listOf(PhoneCalendar.OFF, PhoneCalendar.ASK)) {
            app.calendarMode = mode
            catchUp(); change(50) { it.copy(title = "TEST neu $mode") }; catchUp()
            runBlocking { app.syncCalendar(50) }
        }
        assertEquals("nothing asked, nothing written", 0, calls)
    }

    /** Before this version only the entry's number was remembered. */
    @Test fun entriesOfTheOldVersionAreRecognised() {
        fake.termine += listOf(termin(50), termin(51, date = "2026-12-01"), termin(3).copy(date = "2026-12-07", repeatRule = "WEEKLY"))
        val prefs = app.getSharedPreferences("termine_calendar", Context.MODE_PRIVATE).edit()
        val old = fake.termine.associate { t ->
            val event = store.upsert(null, PhoneCalendar.values(PhoneCalendar.entry(t), 7)); prefs.putLong("e${t.id}", event); t.id to event
        }
        prefs.commit()
        repeat(2) { catchUp() }
        assertEquals("one entry each", 3, store.events.size)
        assertEquals(old, old.mapValues { app.eventId(it.key) })
        val before = calls; catchUp()
        assertEquals("and then it is quiet", before, calls)
    }

    @Test fun oneDateOfASeriesCancelledAndMoved() {
        fake.termine += listOf(termin(3, "TEST Reihe", "2026-12-07").copy(repeatRule = "WEEKLY"), termin(4, "TEST andere Reihe", "2026-12-08").copy(repeatRule = "WEEKLY"))
        catchUp()
        val other = ContentValues(store.events[app.eventId(4)])
        val start = store.events[app.eventId(3)]!!.getAsLong(Events.DTSTART)
        fake.skips += C.Skip(3, "2026-12-28"); fake.termine += termin(60, "TEST verlegt", "2026-12-29"); catchUp()
        val series = store.events[app.eventId(3)]!!
        assertTrue(series.getAsString(Events.EXDATE).startsWith("20261228T")); assertEquals(1, series.getAsString(Events.EXDATE).split(",").size)
        assertEquals("the series itself stays where it is", start, series.getAsLong(Events.DTSTART))
        assertEquals(other, store.events[app.eventId(4)])
        assertEquals(listOf("TEST Reihe", "TEST andere Reihe", "TEST verlegt"), titles())
    }

    @Test fun emptyListAndSilenceRemoveNothing() {
        fake.termine += listOf(termin(50), termin(51)); catchUp()
        val kept = fake.termine.toList()
        fake.termine.clear(); fake.silent += "get"; catchUp()
        assertEquals(2, store.events.size)
        fake.termine += kept; fake.silent.clear(); catchUp()
        assertEquals(listOf("TEST 50", "TEST 51"), titles())
    }

    @Test fun permissionTakenAwayAndGivenBack() {
        fake.termine += listOf(termin(50), termin(51)); catchUp()
        app.calendarAllowed = { false }; val before = calls
        change(50) { it.copy(title = "TEST neu") }; fake.termine.removeAll { it.id == 51L }
        catchUp(); runBlocking { app.removeFromCalendar(51) }
        assertEquals(before, calls)
        app.calendarAllowed = { true }; catchUp()
        assertEquals("changed one new, deleted one gone", listOf("TEST neu"), titles())
        assertNull(app.eventId(51))
    }

    /** Deleted in Kontor or here, coming or past: the entry stays known until the calendar has really let it go. */
    @Test fun aRefusedDeleteIsDoneLater() {
        fake.termine += listOf(termin(50), termin(51), termin(52, date = "2026-12-21")); catchUp()
        refuse = true
        fake.termine.clear(); catchUp()
        runBlocking { app.removeFromCalendar(51) }
        assertEquals(3, store.events.size)
        app.clock = { today.plusDays(3) }
        catchUp(); assertEquals(3, store.events.size)
        refuse = false; catchUp()
        assertEquals(0, store.events.size)
        assertEquals(listOf(null, null, null), listOf(50L, 51L, 52L).map(app::eventId))
        val before = calls; catchUp()
        assertEquals("and then it is quiet", before, calls)
    }

    /** What the real calendar access makes of the phone's answers. */
    class Calendar : android.content.ContentProvider() {
        override fun onCreate() = true
        override fun delete(uri: android.net.Uri, w: String?, a: Array<String>?): Int { if (refusing) throw SecurityException("TEST"); return rows }
        override fun query(u: android.net.Uri, p: Array<String>?, s: String?, a: Array<String>?, o: String?): android.database.Cursor? =
            row?.let { r -> android.database.MatrixCursor(p!!).apply { if (r.isNotEmpty()) addRow(p.map { r[it] }) } }
        override fun getType(u: android.net.Uri) = null
        override fun insert(u: android.net.Uri, v: ContentValues?) = null
        override fun update(u: android.net.Uri, v: ContentValues?, s: String?, a: Array<String>?) = 0
        companion object { var refusing = false; var rows = 1; var row: Map<String, Any?>? = null }
    }
    @Test fun theAnswerToADelete() {
        val real = AndroidCalendarStore(app)
        assertEquals("no calendar on the phone", false, real.delete(5))
        org.robolectric.Robolectric.buildContentProvider(Calendar::class.java).create("com.android.calendar")
        assertEquals("removed", true, real.delete(5))
        Calendar.rows = 0; assertEquals("somebody had deleted it", true, real.delete(5))
        Calendar.refusing = true; assertEquals("refused", false, real.delete(5))
    }

    @Test fun whatIsReadFromTheCalendar() {
        val real = AndroidCalendarStore(app)
        assertNull("no calendar on the phone: unknown, not gone", real.read(5))
        org.robolectric.Robolectric.buildContentProvider(Calendar::class.java).create("com.android.calendar")
        Calendar.row = null; assertNull("no answer", real.read(5))
        Calendar.row = emptyMap(); assertEquals("gone", false, real.read(5)!!.there)
        val entry = mapOf(Events.TITLE to "TEST A", Events.DTSTART to 5L, Events.CUSTOM_APP_PACKAGE to "TEST.app", Events.CUSTOM_APP_URI to "termin:5", Events.DELETED to 0)
        Calendar.row = entry; real.read(5)!!.let { assertEquals(listOf(true, "TEST A", 5L, "TEST.app", "termin:5"), listOf(it.there, it.title, it.start, it.app, it.mark)) }
        Calendar.row = mapOf(Events.TITLE to "TEST A", Events.DELETED to 0); real.read(5)!!.let { assertEquals(listOf(true, "TEST A", null, null, null), listOf(it.there, it.title, it.start, it.app, it.mark)) }
        Calendar.row = entry + (Events.DELETED to 1); assertEquals("deleted by the user", false, real.read(5)!!.there)
    }

    @Test fun manyReportsAndASaveAtOnceAreOneEntry() {
        slow = 5; fake.termine += termin(50)
        runBlocking(Dispatchers.Default) { (List(6) { async { app.catchUpCalendar() } } + List(3) { async { app.syncCalendar(50); Unit } }).awaitAll() }
        assertEquals(1, store.events.size)
    }

    /** The phone is turned in the middle of writing: what was written is remembered, or it would come a second time. */
    @Test fun stoppedWhileWritingIsStillOneEntry() {
        fake.termine += termin(50); hold = CountDownLatch(1)
        runBlocking {
            val page = launch(Dispatchers.Default) { app.catchUpCalendar() }
            inside.await(); page.cancel(); hold!!.countDown(); page.join()
        }
        catchUp()
        assertEquals(1, store.events.size)
    }

    /** First start after the update with 500 coming and 500 past entries of the old version; each call to the calendar takes 3 ms here. */
    @Test fun aThousandEntriesNotOnTheMainThread() {
        fake.termine += (1L..500L).map { termin(it) } + (501L..1000L).map { termin(it, date = "2026-11-02") }
        val prefs = app.getSharedPreferences("termine_calendar", Context.MODE_PRIVATE).edit()
        fake.termine.forEach { t -> prefs.putLong("e${t.id}", store.upsert(null, PhoneCalendar.values(PhoneCalendar.entry(t), 7))) }
        prefs.commit(); slow = 3
        fun pass(what: String) { val at = System.nanoTime(); calls = 0; catchUp(); println("CALENDAR $what: ${(System.nanoTime() - at) / 1_000_000} ms, $calls calls") }
        pass("first start"); pass("second start")
        assertEquals("nothing left to write", 0, calls)
        assertEquals(1000, store.events.size)
        assertEquals("on the main thread", 0, onMain)
    }
}
