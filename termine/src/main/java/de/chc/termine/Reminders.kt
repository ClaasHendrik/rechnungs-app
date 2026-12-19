package de.chc.termine

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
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
 * phone [BootReceiver] sets it again.
 */
object Reminders {
    const val OFF = "AUS"
    const val ASK = "FRAGEN"
    const val ALWAYS = "IMMER"
    /** Lead times offered: 15 minutes, 1 hour, 1 day. */
    val LEADS = listOf(15, 60, 1440)
    const val DEFAULT_LEAD = 60
    private const val CHECK_HOURS = 6L
    private const val CHANNEL = "erinnerungen"
    const val EXTRA_ID = "de.chc.termine.extra.ID"
    const val EXTRA_DAY = "de.chc.termine.extra.DAY"

    fun leadLabel(m: Int): String = when (m) { 15 -> "15 Min. vorher"; 60 -> "1 Std. vorher"; 1440 -> "1 Tag vorher"; else -> "$m Min. vorher" }

    /** One reminder: [at] the moment to show it, for the occurrence starting on [day]. */
    data class Due(val termin: C.Termin, val day: LocalDate, val at: Long) {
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
        return C.occurrences(week.termine, fromDay, toDay, week.skips).filter { it.isFirstDay && it.termin.status != "ERLEDIGT" }.mapNotNull { o ->
            val lead = o.termin.reminderMinutes ?: if (mode == ALWAYS) defaultLead else return@mapNotNull null
            if (lead <= 0) return@mapNotNull null
            val at = when (val s = o.termin.startMinute) {
                null -> if (lead >= 1440) o.day.minusDays(1).atTime(18, 0) else o.day.atTime(7, 0)
                else -> LocalDateTime.of(o.day, java.time.LocalTime.MIDNIGHT).plusMinutes(s.toLong() - lead)
            }.atZone(zone).toInstant().toEpochMilli()
            if (at in from..to) Due(o.termin, o.day, at) else null
        }.sortedBy { it.at }
    }

    fun mayNotify(context: Context) = Build.VERSION.SDK_INT < 33 ||
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun alarmIntent(context: Context) = PendingIntent.getBroadcast(context, 0,
        Intent(context, ReminderReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    /**
     * Shows what is due since the last run and sets the next alarm. [now] for tests. Nothing to do when switched off.
     * Reminders missed while the phone was off are still shown if they are less than 12 hours old.
     */
    suspend fun run(app: TermineApp, now: Long = System.currentTimeMillis()) {
        val am = app.getSystemService(AlarmManager::class.java)
        val mode = app.reminderMode
        if (mode == OFF) { am.cancel(alarmIntent(app)); return }
        val shownUpTo = app.reminderShownUpTo.takeIf { it > 0 } ?: now
        val today = java.time.Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
        val week = app.source.week(today.minusDays(1), today.plusDays(9))
        if (week != null) {
            due(week, mode, app.reminderLead, maxOf(shownUpTo + 1, now - 12 * 3_600_000L), now + 60_000).forEach { show(app, it) }
            app.reminderShownUpTo = now + 60_000
        }
        val next = week?.let { due(it, mode, app.reminderLead, now + 60_001, now + 8 * 86_400_000L).firstOrNull()?.at }
        val at = minOf(next ?: Long.MAX_VALUE, now + CHECK_HOURS * 3_600_000L)
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarmIntent(app)) // inexact on purpose (Claas)
    }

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

/** The one alarm: show what is due, set the next. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as TermineApp
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { runCatching { Reminders.run(app) } } finally { pending.finish() }
        }
    }
}

/** After the phone restarts (or the app is updated) the alarm is set again. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            ReminderReceiver().onReceive(context, intent)
        }
    }
}
