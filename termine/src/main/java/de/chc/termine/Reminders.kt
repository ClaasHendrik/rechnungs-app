package de.chc.termine

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.ZoneId
import de.chc.verbund.KontorTermineContract as C

/**
 * Reminders (Claas Q7, decided 19.12.2026): aus · bei jedem Termin fragen · immer, with a lead time; **inexact** (no
 * exact-alarm permission – a reminder can come a few minutes late). „Fragen“: only appointments with their own
 * reminder (set in the form, stored in Kontor as [C.Termin.reminderMinutes]); „immer“: every appointment, with its own
 * lead time or the one set here.
 *
 * One alarm at a time: it fires for the next reminder (or at the latest after [CHECK_HOURS], to pick up appointments
 * made in Kontor meanwhile), reads Kontor afresh, shows what is due and sets the next one. After a restart of the
 * phone, and when the clock or the time zone changes, [BootReceiver] works it out again.
 *
 * Appointment times are times of day where the phone is. So what was already shown is remembered per reminder
 * (appointment, day, start, lead), not as „everything up to a moment“: a flight to another time zone neither repeats
 * a reminder nor swallows one. [TermineApp.reminderShownUpTo] only holds back what is older than the moment reminders
 * were switched on.
 */
object Reminders {
    const val OFF = "AUS"
    const val ASK = "FRAGEN"
    const val ALWAYS = "IMMER"
    /** Lead times offered: 15 minutes, 1 hour, 1 day. */
    val LEADS = listOf(15, 60, 1440)
    const val DEFAULT_LEAD = 60
    private const val CHECK_HOURS = 6L
    /** Minutes to the next try while Kontor gives no answer (an update, a restart), then [CHECK_HOURS]: soon, but easy on the battery. */
    private val RETRY_MINUTES = listOf(10L, 10L, 20L, 30L, 60L, 60L)
    private const val KEY_FAILED = "failed"
    private const val CHANNEL = "erinnerungen"
    const val EXTRA_ID = "de.chc.termine.extra.ID"
    const val EXTRA_DAY = "de.chc.termine.extra.DAY"
    /** The reminders shown lately, in their own file (see the class comment). */
    private const val STORE = "termine_reminders"
    private const val KEY_SHOWN = "shown"
    /** A network time sync moves the clock by seconds; only a bigger step back counts as „the clock was set back“. */
    private const val CLOCK_SLACK = 5 * 60_000L
    /** Reminders missed while the phone was off are still shown when they are younger than this. */
    private const val MISSED_WINDOW = 12 * 3_600_000L
    /** Well over [MISSED_WINDOW] plus the widest step between two time zones. */
    private const val KEEP_SHOWN = 3 * 86_400_000L
    private val lock = Mutex()

    fun leadLabel(m: Int): String = when (m) { 15 -> "15 Min. vorher"; 60 -> "1 Std. vorher"; 1440 -> "1 Tag vorher"; else -> "$m Min. vorher" }

    /** One reminder: [at] the moment to show it, for the occurrence starting on [day], [lead] minutes before. */
    data class Due(val termin: C.Termin, val day: LocalDate, val at: Long, val lead: Int = 0) {
        /** Local values only, so it is the same reminder in every time zone; a new time or lead makes a new one. */
        val key: String get() = "${termin.id}|${day.toEpochDay()}|${termin.startMinute ?: -1}|$lead"

        val text: String get() {
            val time = termin.startMinute?.let { C.clock(it) + " Uhr" } ?: "ganztägig"
            val dayText = "%02d.%02d.".format(day.dayOfMonth, day.monthValue)
            return listOfNotNull("$dayText $time", termin.place.ifBlank { null }).joinToString(" · ")
        }
    }

    /**
     * Every reminder of [week] whose moment lies in [from]..[to] (millis). Timed appointments: start minus the lead time.
     * Whole-day ones: with „1 Tag vorher“ the evening before at 18:00, otherwise the morning of the day at 07:00.
     * Done appointments and cancelled dates are left out; a job over several days only on its first day.
     */
    fun due(week: C.Week, mode: String, defaultLead: Int, from: Long, to: Long, zone: ZoneId = ZoneId.systemDefault()): List<Due> {
        if (mode == OFF) return emptyList()
        val fromDay = java.time.Instant.ofEpochMilli(from).atZone(zone).toLocalDate().minusDays(1)
        val toDay = java.time.Instant.ofEpochMilli(to).atZone(zone).toLocalDate().plusDays(2)
        return C.occurrences(week.termine, fromDay, toDay, week.skips).filter { it.isFirstDay && !it.isDone }.mapNotNull { o ->
            val lead = o.termin.reminderMinutes ?: if (mode == ALWAYS) defaultLead else return@mapNotNull null
            if (lead <= 0) return@mapNotNull null
            val at = when (val s = o.termin.startMinute) {
                null -> (if (lead >= 1440) o.day.minusDays(1).atTime(18, 0) else o.day.atTime(7, 0)).atZone(zone).toInstant()
                // Whole days count on the calendar, the rest in real time: across the change to or from summer time
                // „1 Tag vorher“ keeps the time of day and „1 Std. vorher“ stays one hour. A start time that does not
                // exist on that night (02:30 in spring) moves forward one hour, one that exists twice is the first.
                else -> o.day.atStartOfDay().plusMinutes(s.toLong()).minusDays(lead / 1440L)
                    .atZone(zone).toInstant().minusSeconds(60L * (lead % 1440))
            }.toEpochMilli()
            if (at in from..to) Due(o.termin, o.day, at, lead) else null
        }.sortedBy { it.at }
    }

    fun mayNotify(context: Context) = Build.VERSION.SDK_INT < 33 ||
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun alarmIntent(context: Context) = PendingIntent.getBroadcast(context, 0,
        Intent(context, ReminderReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    /**
     * Shows what is due and not shown yet, and sets the next alarm. [now] for tests. Nothing to do when switched off.
     * Reminders missed while the phone was off are still shown if they are less than 12 hours old.
     */
    suspend fun run(app: TermineApp, now: Long = System.currentTimeMillis()) = lock.withLock {
        val am = app.getSystemService(AlarmManager::class.java)
        val store = app.getSharedPreferences(STORE, Context.MODE_PRIVATE)
        val mode = app.reminderMode
        if (mode == OFF) { am.cancel(alarmIntent(app)); store.edit().clear().apply(); return@withLock }
        var since = app.reminderShownUpTo
        // Never set, or „in the future“ because the clock was set back past it: it counts from now.
        if (since <= 0 || since > now + CLOCK_SLACK) { since = now; app.reminderShownUpTo = now }
        // Forget old ones, and those of a clock that was ahead: their real moment is still to come.
        val shown = readShown(store).filterValues { it in (now - KEEP_SHOWN)..(now + CLOCK_SLACK) }.toMutableMap()
        val zone = ZoneId.systemDefault()
        val today = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val week = runCatching { app.source.week(today.minusDays(1), today.plusDays(9)) }.getOrNull()
        if (week != null) {
            due(week, mode, app.reminderLead, maxOf(since + 1, now - MISSED_WINDOW), now + 60_000, zone)
                .filter { it.key !in shown }
                .forEach { show(app, it); shown[it.key] = it.at }
            store.edit().putStringSet(KEY_SHOWN, shown.map { (k, at) -> "$k@$at" }.toSet()).apply()
        }
        val next = week?.let { w -> due(w, mode, app.reminderLead, now + 60_001, now + 8 * 86_400_000L, zone).firstOrNull { it.key !in shown }?.at }
        // 771: without an answer a reminder may be due right now, so ask again soon instead of in [CHECK_HOURS].
        val failed = if (week == null) store.getInt(KEY_FAILED, 0) else 0
        store.edit().putInt(KEY_FAILED, if (week == null) failed + 1 else 0).apply()
        val wait = (if (week == null) RETRY_MINUTES.getOrNull(failed) else null) ?: (CHECK_HOURS * 60)
        val at = minOf(next ?: Long.MAX_VALUE, now + wait * 60_000L)
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarmIntent(app)) // inexact on purpose (Claas)
    }

    /** Reminder key → the moment it was due when it was shown. */
    private fun readShown(store: SharedPreferences): Map<String, Long> = store.getStringSet(KEY_SHOWN, null).orEmpty()
        .mapNotNull { e -> e.substringAfterLast('@').toLongOrNull()?.let { e.substringBeforeLast('@') to it } }.toMap()

    fun show(context: Context, d: Due) {
        if (!mayNotify(context)) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Erinnerungen an Termine", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(context, d.termin.id.toInt(),
            Intent(context, MainActivity::class.java).putExtra(EXTRA_ID, d.termin.id).putExtra(EXTRA_DAY, d.day.toEpochDay())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_reminder)
            .setContentTitle(d.termin.title)
            .setContentText(d.text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify((d.termin.id * 1000 + d.day.toEpochDay() % 1000).toInt(), n) }
    }

    /** After a change (a save, a setting, the app opened): set the alarm anew, off the main thread. */
    fun reschedule(app: TermineApp) { CoroutineScope(Dispatchers.IO).launch { runCatching { run(app) } } }
}

/** Runs [Reminders.run] from a receiver and keeps the process alive until it is done. */
private fun BroadcastReceiver.runReminders(context: Context) {
    val app = context.applicationContext as TermineApp
    // goAsync() only works on the receiver the system called; it is null on one called by hand (tests).
    val pending: BroadcastReceiver.PendingResult? = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
        try { runCatching { Reminders.run(app) } } finally { pending?.finish() }
    }
}

/** The one alarm: show what is due, set the next. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = runReminders(context)
}

/**
 * After a restart of the phone, an update of the app, or a change of clock or time zone the next reminder is worked out
 * again (the alarm is a fixed moment, the appointments are times of day).
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action in ACTIONS) runReminders(context)
    }

    companion object {
        /** Also listed in the manifest; all of them may be declared there. */
        val ACTIONS = setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED)
    }
}
