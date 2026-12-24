package de.chc.termine

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Intent
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneId
import java.util.TimeZone
import de.chc.verbund.KontorTermineContract as C

private val BERLIN = ZoneId.of("Europe/Berlin")
private val LONDON = ZoneId.of("Europe/London")
private fun utc(s: String) = Instant.parse(s + "Z").toEpochMilli()
private fun termin(id: Long, date: String, start: Int?, lead: Int? = null) =
    C.Termin(id, "TEST Termin $id", date = date, startMinute = start, reminderMinutes = lead)

/** Summer time: Germany changes on 28.03.2027 (02:00 → 03:00) and on 31.10.2027 (03:00 → 02:00). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReminderSummerTimeTest {
    private fun due(vararg t: C.Termin, from: String, to: String) =
        Reminders.due(C.Week(t.toList(), emptyList()), Reminders.ALWAYS, 60, utc(from), utc(to), BERLIN)
            .associate { it.termin.id to Instant.ofEpochMilli(it.at).toString().removeSuffix("Z") }

    @Test fun nightIntoSummerTime() {
        val d = due(
            termin(1, "2027-03-28", 2 * 60 + 30),              // 02:30 does not exist: it is 03:30 summer time
            termin(2, "2027-03-28", 3 * 60 + 30),
            termin(3, "2027-03-28", 8 * 60),
            termin(4, "2027-03-28", 8 * 60, lead = 1440),
            termin(5, "2027-03-28", null),
            termin(6, "2027-03-28", 2 * 60 + 30, lead = 15),
            from = "2027-03-26T00:00:00", to = "2027-03-30T00:00:00",
        )
        assertEquals("2027-03-28T00:30:00", d[1])              // one real hour before 03:30 summer time (= 01:30 UTC)
        assertEquals("2027-03-28T00:30:00", d[2])              // not at the appointment itself, one hour before
        assertEquals("2027-03-28T05:00:00", d[3])              // 07:00 summer time
        assertEquals("2027-03-27T07:00:00", d[4])              // the day before at 08:00, as the appointment
        assertEquals("2027-03-28T05:00:00", d[5])              // whole day: 07:00 in the morning
        assertEquals("2027-03-28T01:15:00", d[6])
    }

    @Test fun nightBackToWinterTime() {
        val d = due(
            termin(1, "2027-10-31", 2 * 60 + 30),              // 02:30 exists twice: the first one (summer time)
            termin(2, "2027-10-31", 3 * 60 + 30),
            termin(3, "2027-10-31", 8 * 60, lead = 1440),
            from = "2027-10-29T00:00:00", to = "2027-11-02T00:00:00",
        )
        assertEquals("2027-10-30T23:30:00", d[1])
        assertEquals("2027-10-31T01:30:00", d[2])              // one hour before 02:30 UTC, not two
        assertEquals("2027-10-30T06:00:00", d[3])              // Saturday 08:00, still summer time
    }
}

/** A change of clock or time zone: nothing shown twice, nothing lost, the alarm moves along. TEST data only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReminderClockChangeTest {
    private lateinit var app: TermineApp
    private lateinit var fake: FakeTermineSource
    private val zoneBefore = TimeZone.getDefault()

    @Before fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        fake = FakeTermineSource()
        app.source = fake
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        zone(BERLIN)
        app.reminderMode = Reminders.ALWAYS; app.reminderLead = 60
        app.reminderShownUpTo = utc("2026-12-01T00:00:00") // switched on long ago
    }

    @After fun tearDown() = TimeZone.setDefault(zoneBefore)

    private fun zone(z: ZoneId) = TimeZone.setDefault(TimeZone.getTimeZone(z))
    private fun appointment(date: String, start: Int) { fake.termine.clear(); fake.termine += termin(1, date, start) }
    private fun run(at: String) = runBlocking { Reminders.run(app, utc(at)) }
    private val notifications get() = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.size
    private fun swipeAway() = app.getSystemService(NotificationManager::class.java).cancelAll()
    private val alarmAt get() = Instant.ofEpochMilli(shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms.single().triggerAtTime)
        .toString().removeSuffix("Z")

    @Test fun flyingWestDoesNotRemindAgain() {
        appointment("2027-01-12", 8 * 60)                      // 08:00: reminder 07:00 Berlin = 06:00 UTC
        run("2027-01-12T06:00:30")
        assertEquals(1, notifications); swipeAway()
        zone(LONDON)                                           // now 07:00 London is still to come
        run("2027-01-12T06:05:00")
        assertEquals("2027-01-12T12:05:00", alarmAt)           // not set again for the one already shown
        run("2027-01-12T07:00:30")
        assertEquals(0, notifications)
    }

    @Test fun flyingEastDoesNotSwallowTheReminder() {
        appointment("2027-01-12", 8 * 60)
        zone(LONDON)
        run("2027-01-12T06:20:00")                             // 06:20 in London: not yet due
        assertEquals(0, notifications)
        assertEquals("2027-01-12T07:00:00", alarmAt)
        zone(BERLIN)                                           // it is 07:30: the reminder of 07:00 has passed
        run("2027-01-12T06:30:00")
        assertEquals(1, notifications)
    }

    /** 771: Kontor gives no answer for a while (an update): asked again soon, then ever less often; nothing lost, nothing twice. */
    @Test fun kontorSilent_asksAgainSoon() {
        appointment("2027-01-12", 9 * 60)                      // reminder at 08:00 Berlin = 07:00 UTC
        fake.answering = false
        run("2027-01-12T07:00:00")
        assertEquals("2027-01-12T07:10:00", alarmAt)
        run("2027-01-12T07:10:00")
        assertEquals("2027-01-12T07:20:00", alarmAt)
        run("2027-01-12T07:20:00")
        assertEquals("2027-01-12T07:40:00", alarmAt)
        fake.answering = true
        run("2027-01-12T07:40:00")
        assertEquals(1, shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.size)
        assertEquals("2027-01-12T13:40:00", alarmAt)           // back to six hours
        fake.answering = false
        repeat(6) { run("2027-01-12T08:00:00") }
        assertEquals("2027-01-12T09:00:00", alarmAt)
        run("2027-01-12T08:00:00")                             // Kontor gone for good: no more frequent tries
        assertEquals("2027-01-12T14:00:00", alarmAt)
    }

    @Test fun theAlarmMovesWithTheTimeZone() {
        appointment("2027-01-12", 14 * 60)
        run("2027-01-12T07:00:00")
        assertEquals("2027-01-12T12:00:00", alarmAt)           // 13:00 Berlin
        zone(LONDON)
        run("2027-01-12T07:01:00")
        assertEquals("2027-01-12T13:00:00", alarmAt)           // 13:00 London
    }

    @Test fun clockWasADayAheadAndIsPutRight() {
        appointment("2027-01-13", 8 * 60)
        run("2027-01-13T06:00:30")                             // the wrong clock: shown a day early
        assertEquals(1, notifications); swipeAway()
        run("2027-01-12T06:00:30")                             // put right
        assertEquals(0, notifications)
        assertEquals("2027-01-12T12:00:30", alarmAt)           // within six hours, not on the wrong day
        run("2027-01-13T06:00:30")                             // the real moment
        assertEquals(1, notifications)
    }

    @Test fun switchedOnWhileTheClockWasFarAhead() {
        appointment("2027-01-12", 8 * 60)
        app.reminderShownUpTo = utc("2028-05-01T00:00:00")
        run("2027-01-12T05:00:00")
        assertEquals("2027-01-12T06:00:00", alarmAt)
        run("2027-01-12T06:00:30")
        assertEquals(1, notifications)
    }

    @Test fun clockSetForwardShowsWhatWasSkipped() {
        appointment("2027-01-12", 8 * 60)
        run("2027-01-12T05:00:00")
        assertEquals(0, notifications)
        run("2027-01-12T09:00:00")                             // jumped past 06:00 UTC
        assertEquals(1, notifications)
    }

    @Test fun aSmallCorrectionOfTheClockDoesNotRemindTwice() {
        appointment("2027-01-12", 8 * 60)
        run("2027-01-12T06:00:30")
        swipeAway()
        run("2027-01-12T05:58:30")                             // two minutes back (network time)
        run("2027-01-12T06:00:40")
        assertEquals(0, notifications)
    }

    @Test fun aMovedAppointmentRemindsAgain() {
        appointment("2027-01-12", 8 * 60)
        run("2027-01-12T06:00:30")
        swipeAway()
        appointment("2027-01-12", 10 * 60)                     // reminder now 09:00 Berlin
        run("2027-01-12T08:00:30")
        assertEquals(1, notifications)
    }

    @Test fun nothingFromBeforeItWasSwitchedOn() {
        appointment("2027-01-12", 8 * 60)
        app.reminderShownUpTo = utc("2027-01-12T06:30:00")
        run("2027-01-12T06:31:00")
        assertEquals(0, notifications)
    }

    @Test fun switchedOffForgetsAndCancels() {
        appointment("2027-01-12", 14 * 60)
        run("2027-01-12T07:00:00")
        app.reminderMode = Reminders.OFF
        run("2027-01-12T07:01:00")
        assertNull(shadowOf(app.getSystemService(AlarmManager::class.java)).nextScheduledAlarm)
    }
}

/** The receivers: after restart and update (no crash), and on a change of clock or time zone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReminderReceiverTest {
    private lateinit var app: TermineApp
    @Before fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.source = FakeTermineSource()
        app.reminderMode = Reminders.ALWAYS
    }

    /** Runs [send], waits for the background work and fails on anything it threw. */
    private fun expectAnAlarm(send: () -> Unit) {
        val alarms = shadowOf(app.getSystemService(AlarmManager::class.java))
        app.getSystemService(AlarmManager::class.java).cancel(
            android.app.PendingIntent.getBroadcast(app, 0, Intent(app, ReminderReceiver::class.java), android.app.PendingIntent.FLAG_IMMUTABLE))
        var crash: Throwable? = null
        val handler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, e -> crash = e }
        try {
            send()
            shadowOf(Looper.getMainLooper()).idle()
            val end = System.currentTimeMillis() + 10_000
            while (alarms.scheduledAlarms.isEmpty() && System.currentTimeMillis() < end) Thread.sleep(50)
            Thread.sleep(500) // what runs after the alarm is set (finishing the broadcast)
        } finally { Thread.setDefaultUncaughtExceptionHandler(handler) }
        assertNull(crash)
        assertEquals(1, alarms.scheduledAlarms.size)
    }

    @Test fun afterRestartAndUpdateWithoutCrash() {
        expectAnAlarm { BootReceiver().onReceive(app, Intent(Intent.ACTION_BOOT_COMPLETED)) }
        expectAnAlarm { BootReceiver().onReceive(app, Intent(Intent.ACTION_MY_PACKAGE_REPLACED)) }
        expectAnAlarm { ReminderReceiver().onReceive(app, Intent()) }
    }

    /** Declared in the manifest (Android starts the app for them) and handled by the receiver. */
    @Test fun clockAndTimeZoneBroadcastsArrive() {
        for (action in listOf(Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED)) {
            val declared = app.packageManager.queryBroadcastReceivers(Intent(action).setPackage(app.packageName), 0)
            assertEquals(action, listOf(BootReceiver::class.java.name), declared.map { it.activityInfo.name })
            expectAnAlarm { BootReceiver().onReceive(app, Intent(action)) }
        }
    }
}
