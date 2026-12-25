package de.chc.termine

import android.app.AlarmManager
import android.app.NotificationManager
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.runBlocking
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
import java.time.ZonedDateTime
import de.chc.verbund.KontorTermineContract as C

private val BERLIN = ZoneId.of("Europe/Berlin")
private fun at(d: Int, h: Int, m: Int = 0) = ZonedDateTime.of(2026, 12, d, h, m, 0, 0, BERLIN).toInstant().toEpochMilli()

/** When a reminder comes (inexact alarms, Claas 19.12.). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RemindersDueTest {
    private fun t(id: Long, date: String, start: Int? = null, lead: Int? = null, vararg more: Pair<String, Any?>) =
        C.Termin(id, "TEST $id", date = date, startMinute = start, reminderMinutes = lead)
    private fun due(list: List<C.Termin>, mode: String, skips: List<C.Skip> = emptyList(), default: Int = 60) =
        Reminders.due(C.Week(list, skips), mode, default, at(21, 0), at(28, 0), BERLIN).map { it.termin.id to it.at }

    @Test fun timedWholeDayAndTheDayBefore() {
        val list = listOf(t(1, "2026-12-22", 8 * 60), t(2, "2026-12-23"), t(3, "2026-12-24", lead = 1440))
        assertEquals(listOf(1L to at(22, 7), 2L to at(23, 7), 3L to at(23, 18)), due(list, Reminders.ALWAYS))
    }

    @Test fun askOnlyWithOwnReminderAndNoneForDoneOrCancelled() {
        val list = listOf(t(1, "2026-12-22", 8 * 60), t(2, "2026-12-22", 9 * 60, lead = 15),
            t(3, "2026-12-22", 10 * 60, lead = 0), t(4, "2026-12-22", 11 * 60).copy(status = "ERLEDIGT"),
            t(5, "2026-12-21", 13 * 60).copy(repeatRule = "WEEKLY"), t(6, "2026-12-21").copy(endDate = "2026-12-23"))
        assertEquals(listOf(2L to at(22, 8, 45)), due(list, Reminders.ASK))
        val always = due(list, Reminders.ALWAYS, listOf(C.Skip(5, "2026-12-21")))
        assertEquals(listOf(6L to at(21, 7), 1L to at(22, 7), 2L to at(22, 8, 45), 5L to at(28, 12) /* next week's date, out of range */).filter { it.second <= at(28, 0) }, always)
        assertTrue(due(list, Reminders.OFF).isEmpty())
    }
}

/** One run of the alarm: shows what is due, sets the next alarm (inexact), and nothing when switched off. TEST data only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RemindersRunTest {
    private lateinit var app: TermineApp
    @Before fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.source = FakeTermineSource()
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone(BERLIN))
    }

    @Test fun showsTheDueReminderAndSetsTheNext() = runBlocking {
        app.reminderMode = Reminders.ALWAYS; app.reminderLead = 60
        app.reminderShownUpTo = at(22, 6)
        Reminders.run(app, now = at(22, 7, 1)) // „TEST Brennholz liefern“ 08:00 → 07:00
        val nm = shadowOf(app.getSystemService(NotificationManager::class.java))
        // Two are due at 07:00: the delivery at 08:00 (1 hour before) and the whole-day appointment (07:00 on the day).
        assertEquals(2, nm.allNotifications.size)
        val n = nm.allNotifications.single { it.extras.getString(android.app.Notification.EXTRA_TITLE) == "TEST Brennholz liefern" }
        assertEquals("22.12. 08:00 Uhr · TEST-Weg 1, 00000 TEST-Dorf", n.extras.getCharSequence(android.app.Notification.EXTRA_TEXT).toString())
        // Next: the weekly series on 28.12. 12:00 – but at the latest after 6 hours, to pick up new appointments.
        val alarm = shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms.single()
        assertEquals(at(22, 13, 1), alarm.triggerAtTime)
        // Running again does not show it twice.
        Reminders.run(app, now = at(22, 7, 2))
        assertEquals(2, nm.allNotifications.size)
    }

    @Test fun switchedOffNoAlarm() = runBlocking {
        app.reminderMode = Reminders.OFF
        Reminders.run(app, now = at(22, 7, 1))
        assertNull(shadowOf(app.getSystemService(AlarmManager::class.java)).nextScheduledAlarm)
        assertTrue(shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.isEmpty())
    }
}

/** „Bei jedem Termin fragen“: the form asks for the reminder and Kontor stores it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class RemindersFormTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    @Test fun formOffersTheReminder() {
        val app: TermineApp = ApplicationProvider.getApplicationContext()
        val fake = FakeTermineSource()
        app.source = fake; app.kontor = { KontorState.CONNECTED }; app.view = null
        app.changes = { kotlinx.coroutines.flow.flowOf(Unit) }
        var rescheduled = 0
        app.rescheduleReminders = { rescheduled++ }
        app.reminderMode = Reminders.ASK
        rule.setContent { RechnungTheme { TermineRoot(onExit = {}, today = LocalDate.of(2026, 12, 21)) } }
        rule.waitForIdle()
        rule.onNodeWithText("Neuer Termin", useUnmergedTree = true).performClick(); rule.waitForIdle()
        rule.onNode(hasSetTextAction() and hasText("Titel", substring = true)).performTextInput("TEST Ofen abnehmen")
        rule.onNodeWithText("1 Std. vorher").performScrollTo().performClick()
        rule.onNodeWithText("Speichern").performScrollTo().performClick(); rule.waitForIdle()
        assertEquals(60, fake.termine.last().reminderMinutes)
        assertTrue(rescheduled > 0)
        rule.onNodeWithText("Erinnerung").assertExists()
        app.reminderMode = Reminders.OFF
    }
}
