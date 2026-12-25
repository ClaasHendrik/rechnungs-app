package de.chc.termine

import android.provider.CalendarContract
import android.provider.CalendarContract.Events
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId
import de.chc.verbund.KontorTermineContract as C

/** The entry handed to / written into the phone's calendar. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PhoneCalendarEntryTest {
    private val berlin = ZoneId.of("Europe/Berlin")

    @Test fun timedAppointmentInLocalTime() {
        val e = PhoneCalendar.entry(C.Termin(1, "TEST Liefern", "LIEFERUNG", "2026-12-22", startMinute = 8 * 60, endMinute = 10 * 60 + 30,
            customerName = "TEST Kunde", place = "TEST-Weg 1, 00000 TEST-Dorf", workers = listOf("TEST Anna")), zone = berlin)
        assertEquals(java.time.ZonedDateTime.of(2026, 12, 22, 8, 0, 0, 0, berlin).toInstant().toEpochMilli(), e.startMillis)
        assertEquals(150 * 60_000L, e.endMillis - e.startMillis)
        assertEquals("TEST-Weg 1, 00000 TEST-Dorf", e.location)
        assertEquals("Lieferung\nTEST Kunde\nMitarbeiter: TEST Anna", e.description)
        assertNull(e.rrule); assertNull(e.durationText)
        // No end: one hour.
        val noEnd = PhoneCalendar.entry(C.Termin(1, "TEST", date = "2026-12-22", startMinute = 9 * 60), zone = berlin)
        assertEquals(60 * 60_000L, noEnd.endMillis - noEnd.startMillis)
    }

    @Test fun wholeDaysOverSeveralDays() {
        val e = PhoneCalendar.entry(C.Termin(1, "TEST Dach", date = "2026-12-21", endDate = "2026-12-23"), zone = berlin)
        assertTrue(e.allDay)
        assertEquals(LocalDate.of(2026, 12, 21).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli(), e.startMillis)
        assertEquals(3 * 86_400_000L, e.endMillis - e.startMillis)
        assertEquals("UTC", PhoneCalendar.values(e, 7, berlin).getAsString(Events.EVENT_TIMEZONE))
    }

    @Test fun seriesWithEndAndCancelledDates() {
        val t = C.Termin(3, "TEST Wartung", date = "2026-12-07", startMinute = 13 * 60, repeatRule = "BIWEEKLY", repeatUntil = "2027-03-01")
        val e = PhoneCalendar.entry(t, listOf(LocalDate.of(2026, 12, 21)), berlin)
        assertEquals("FREQ=WEEKLY;INTERVAL=2;UNTIL=20270301T225959Z", e.rrule)
        assertEquals("20261221T120000Z", e.exdate)
        assertEquals("PT60M", e.durationText)
        val v = PhoneCalendar.values(e, 7, berlin)
        assertNull(v.getAsLong(Events.DTEND)); assertEquals("PT60M", v.getAsString(Events.DURATION))
        assertEquals("FREQ=MONTHLY", PhoneCalendar.entry(t.copy(repeatRule = "MONTHLY", repeatUntil = null), zone = berlin).rrule)
        val wholeDay = PhoneCalendar.entry(t.copy(startMinute = null, repeatRule = "WEEKLY", repeatUntil = null), listOf(LocalDate.of(2026, 12, 14)), berlin)
        assertEquals("20261214", wholeDay.exdate); assertEquals("P1D", wholeDay.durationText)
    }

    @Test fun handOverIntentNeedsNoPermission() {
        val i = PhoneCalendar.insertIntent(PhoneCalendar.entry(C.Termin(1, "TEST Liefern", date = "2026-12-22", startMinute = 480), zone = berlin))
        assertEquals(android.content.Intent.ACTION_INSERT, i.action)
        assertEquals(Events.CONTENT_URI, i.data)
        assertEquals("TEST Liefern", i.getStringExtra(Events.TITLE))
        assertEquals(false, i.getBooleanExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true))
    }
}

/** Remembers what would go into the phone's calendar. */
class FakeCalendarStore(var calendar: Long? = 7) : CalendarStore {
    val events: MutableMap<Long, android.content.ContentValues> = java.util.Collections.synchronizedMap(linkedMapOf())
    private var next = 100L
    override fun calendarId() = calendar
    override fun upsert(eventId: Long?, values: android.content.ContentValues): Long {
        val id = eventId?.takeIf { it in events } ?: next++
        events[id] = values; return id
    }
    override fun read(eventId: Long) = events[eventId]?.let { Seen(true, it.getAsString(Events.TITLE), it.getAsLong(Events.DTSTART), it.getAsString(Events.CUSTOM_APP_PACKAGE), it.getAsString(Events.CUSTOM_APP_URI)) } ?: Seen(false)
    override fun delete(eventId: Long): Boolean { events.remove(eventId); return true }
}

/** The two modes in the app: „fragen“ offers the hand-over, „immer“ keeps the calendar in step. TEST data only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class PhoneCalendarUiTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val fake = FakeTermineSource()
    private val store = FakeCalendarStore()
    private lateinit var app: TermineApp

    @Before fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.source = fake; app.kontor = { KontorState.CONNECTED }; app.view = null
        app.changes = { kotlinx.coroutines.flow.flowOf(Unit) }
        app.calendarStore = store; app.calendarAllowed = { true }; app.calendarThread = kotlinx.coroutines.Dispatchers.Unconfined
        app.clock = { LocalDate.of(2026, 12, 21) }
        app.calendarMode = PhoneCalendar.OFF
        (1L..20L).forEach { kotlinx.coroutines.runBlocking { app.removeFromCalendar(it) } }
    }
    private fun start() { rule.setContent { RechnungTheme { TermineRoot(onExit = {}, today = LocalDate.of(2026, 12, 21)) } }; rule.waitForIdle() }
    private fun click(t: String) { rule.onNodeWithText(t).performScrollTo().performClick(); rule.waitForIdle() }
    private fun newTermin(title: String) {
        rule.onNodeWithText("Neuer Termin", useUnmergedTree = true).performClick(); rule.waitForIdle()
        rule.onNode(hasSetTextAction() and hasText("Titel", substring = true)).performTextInput(title)
        click("Speichern")
    }

    @Test fun askModeOffersTheCalendarAfterANewAppointment() {
        app.calendarMode = PhoneCalendar.ASK
        start()
        newTermin("TEST Ofen abnehmen")
        rule.onNodeWithText("Auch in den Handy-Kalender?").assertExists()
        rule.onNodeWithText("In den Kalender").performClick(); rule.waitForIdle()
        val i = shadowOf(app).nextStartedActivity
        assertEquals(android.content.Intent.ACTION_INSERT, i.action)
        assertEquals("TEST Ofen abnehmen", i.getStringExtra(Events.TITLE))
        rule.onNodeWithText("In den Handy-Kalender").assertExists() // and on the page any time
        assertTrue(store.events.isEmpty()) // nothing written by the app itself
    }

    @Test fun alwaysModeWritesUpdatesAndRemoves() {
        start()
        rule.onNodeWithContentDescription("Einstellungen").performClick(); rule.waitForIdle()
        rule.onAllNodes(hasText("immer"))[0].performScrollTo().performClick(); rule.waitForIdle() // the calendar one (reminders below)
        // The three appointments from today on are in the calendar at once.
        rule.onNodeWithText("3 Termine stehen jetzt im Kalender; neue und geänderte kommen von selbst dazu.").assertExists()
        assertEquals(PhoneCalendar.ALWAYS, app.calendarMode)
        assertEquals(3, store.events.size)
        rule.onNodeWithContentDescription("Zurück").performClick(); rule.waitForIdle()
        // A new one follows; no question.
        newTermin("TEST Ofen abnehmen")
        rule.onNodeWithText("Auch in den Handy-Kalender?").assertDoesNotExist()
        assertTrue(store.events.values.any { it.getAsString(Events.TITLE) == "TEST Ofen abnehmen" })
        rule.onNodeWithContentDescription("Zurück").performClick(); rule.waitForIdle()
        // A cancelled date of the series becomes an exception in the calendar.
        rule.onNodeWithText("TEST Kaminholz stapeln").performClick(); rule.waitForIdle()
        click("Fällt an diesem Tag aus"); rule.onNodeWithText("Fällt aus").performClick(); rule.waitForIdle()
        assertTrue(store.events.getValue(app.eventId(3)!!).getAsString(Events.EXDATE)!!.startsWith("20261221T"))
        // Deleting removes the entry.
        val before = app.eventId(2)!!
        rule.onNodeWithText("TEST Betriebsurlaub Büro").performClick(); rule.waitForIdle()
        click("Termin löschen")
        rule.onAllNodes(hasText("Termin löschen") and androidx.compose.ui.test.hasClickAction() and androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.isDialog()))[0].performClick()
        rule.waitForIdle()
        assertTrue(before !in store.events); assertNull(app.eventId(2))
    }

    @Test fun alwaysWithoutACalendarStaysCalm() {
        store.calendar = null
        start()
        rule.onNodeWithContentDescription("Einstellungen").performClick(); rule.waitForIdle()
        rule.onAllNodes(hasText("immer"))[0].performScrollTo().performClick(); rule.waitForIdle() // the calendar one (reminders below)
        rule.onNodeWithText("Auf diesem Telefon gibt es keinen Kalender, in den „Termine“ schreiben darf. Mit „bei jedem Termin fragen“ geht es trotzdem.").assertExists()
        assertEquals(PhoneCalendar.OFF, app.calendarMode)
    }
}
