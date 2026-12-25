package de.chc.termine

import android.provider.CalendarContract.Events
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.verbund.KontorConnection
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import de.chc.verbund.KontorTermineContract as C

/** No answer from Kontor never removes or replaces anything in the phone's calendar, and is caught up later. TEST data. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class CalendarNoAnswerTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val fake = FakeTermineSource()
    private val store = FakeCalendarStore()
    private lateinit var app: TermineApp

    @Before fun setUp() {
        KontorConnection.retry()
        app = ApplicationProvider.getApplicationContext()
        app.source = fake; app.kontor = { KontorState.CONNECTED }; app.view = null
        app.changes = { kotlinx.coroutines.flow.flowOf(Unit) }
        app.calendarStore = store; app.calendarAllowed = { true }; app.calendarThread = kotlinx.coroutines.Dispatchers.Unconfined
        app.clock = { LocalDate.of(2026, 12, 21) }
        app.calendarMode = PhoneCalendar.ALWAYS
    }
    @After fun tearDown() = KontorConnection.retry()

    private fun sync(id: Long) = runBlocking { app.syncCalendar(id) }
    private fun entry(id: Long) = app.eventId(id)?.let { store.events[it] }
    private fun start() { rule.setContent { RechnungTheme { TermineRoot(onExit = {}, today = LocalDate.of(2026, 12, 21)) } }; rule.waitForIdle() }
    private fun retry() { rule.onNodeWithText("Noch einmal versuchen").performClick(); rule.waitForIdle() }

    @Test fun noAnswerKeepsTheEntry() {
        sync(1)
        assertEquals("TEST Brennholz liefern", entry(1)!!.getAsString(Events.TITLE))
        fake.silent += "get"
        sync(1)
        assertEquals("TEST Brennholz liefern", entry(1)!!.getAsString(Events.TITLE))
        assertEquals(1, store.events.size)
    }

    @Test fun aClearlyGoneAppointmentLeavesTheCalendar() {
        sync(1)
        fake.termine.removeAll { it.id == 1L }
        sync(1)
        assertNull(app.eventId(1))
        assertEquals(0, store.events.size)
    }

    @Test fun unreadCancelledDatesDoNotOverwriteTheSeries() {
        fake.skips += C.Skip(3, "2026-12-28")
        sync(3)
        val exdate = entry(3)!!.getAsString(Events.EXDATE)
        fake.silent += "week"
        fake.termine.replaceAll { if (it.id == 3L) it.copy(title = "TEST neuer Titel") else it }
        sync(3)
        assertEquals(exdate, entry(3)!!.getAsString(Events.EXDATE))
        assertEquals("TEST Kaminholz stapeln", entry(3)!!.getAsString(Events.TITLE))
        fake.silent.clear()
        runBlocking { app.catchUpCalendar() }
        assertEquals("TEST neuer Titel", entry(3)!!.getAsString(Events.TITLE))
        assertEquals(exdate, entry(3)!!.getAsString(Events.EXDATE))
    }

    @Test fun whatHadNoAnswerIsCaughtUpAtTheNextStart() {
        fake.silent += "get"
        sync(1)
        assertEquals(0, store.events.size)
        fake.silent.clear(); KontorConnection.retry()
        start()
        assertEquals("TEST Brennholz liefern", entry(1)!!.getAsString(Events.TITLE))
    }

    @Test fun whatHadNoAnswerIsCaughtUpOnRetry() {
        start()
        assertEquals(3, store.events.size) // „immer“: what is coming is there from the start
        fake.silent += "get"
        fake.termine.replaceAll { if (it.id == 1L) it.copy(title = "TEST neuer Titel") else it }
        sync(1); rule.waitForIdle()
        assertEquals("TEST Brennholz liefern", entry(1)!!.getAsString(Events.TITLE))
        fake.silent.clear()
        retry()
        assertEquals("TEST neuer Titel", entry(1)!!.getAsString(Events.TITLE))
        assertEquals(3, store.events.size)
    }

    @Test fun switchingToImmerWithoutAnAnswerSaysSoAndFollows() {
        app.calendarMode = PhoneCalendar.OFF
        start()
        fake.silent += "week"
        rule.onNodeWithContentDescription("Einstellungen").performClick(); rule.waitForIdle()
        rule.onAllNodes(hasText("immer"))[0].performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Die Termine kommen in den Kalender, sobald Kontor antwortet.").assertExists()
        assertEquals(0, rule.onAllNodesWithText("von selbst", substring = true).fetchSemanticsNodes().size)
        assertEquals(0, store.events.size)
        fake.silent.clear()
        retry()
        rule.onNodeWithText("3 Termine stehen jetzt im Kalender; neue und geänderte kommen von selbst dazu.").assertExists()
        assertEquals(3, store.events.size)
    }
}
