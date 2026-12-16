package de.chc.rechnung.domain.backup

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import de.chc.rechnung.RechnungApp
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.concurrent.TimeUnit

/** One automatic backup run; writes only if data changed. Schedules the next run when done. */
class BackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as RechnungApp
        BackupService.run(app, force = false, manual = false)
        // Errors are recorded in BackupConfig and shown under Optionen → Datensicherung and on Home.
        // Last statement on purpose: REPLACE also ends this (already finished) job.
        if (tags.contains(BackupScheduler.TAG_SCHEDULED)) BackupScheduler.scheduleNext(app, replace = true)
        return Result.success()
    }
}

/**
 * Automatic backup timing (build 721, Claas 07.12.2026, option "a"): daily or weekly *around* a chosen local hour,
 * optionally also right after every finished invoice.
 *
 * Each run is a one-time job that schedules the next one, so the time stays anchored to the chosen hour (a periodic
 * job drifts). Android (Doze, battery saver) may still run it later than the hour – the app therefore says
 * "gegen 21 Uhr" and warns ([isOverdue]) when a run was missed, with "Jetzt sichern" right there.
 * An exact time would need the "Wecker und Erinnerungen" permission, which Google only allows for alarm/calendar apps.
 */
object BackupScheduler {
    private const val WORK_SCHEDULED = "scheduled-backup"
    private const val WORK_AFTER_INVOICE = "after-invoice-backup"
    /** Name of the periodic job used up to build 720 – cancelled on the first start of 721. */
    private const val LEGACY_WORK = "daily-backup"
    const val TAG_SCHEDULED = "backup-scheduled"

    /** Safe to call on every app start: keeps an already planned run. */
    fun ensureScheduled(context: Context) {
        runCatching {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(LEGACY_WORK)
            scheduleNext(context, replace = false)
        }
    }

    /** After the user changed frequency / hour / weekday. */
    fun reschedule(context: Context) { runCatching { scheduleNext(context, replace = true) } }

    internal fun scheduleNext(context: Context, replace: Boolean) {
        val config = BackupConfig(context)
        val next = nextRun(config, LocalDateTime.now())
        val delay = java.time.Duration.between(LocalDateTime.now(), next).toMillis().coerceAtLeast(0)
        val request = OneTimeWorkRequestBuilder<BackupWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .addTag(TAG_SCHEDULED)
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            WORK_SCHEDULED, if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP, request
        )
    }

    /** Frequency "after every finished invoice": a backup about a minute after finalizing (several in a row = one). */
    fun afterInvoiceFinalized(context: Context) {
        runCatching {
            if (BackupConfig(context).frequency != BackupConfig.Frequency.AFTER_INVOICE) return
            val request = OneTimeWorkRequestBuilder<BackupWorker>().setInitialDelay(1, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(WORK_AFTER_INVOICE, ExistingWorkPolicy.REPLACE, request)
        }
    }

    /** The next planned run after [now] (local time). */
    fun nextRun(config: BackupConfig, now: LocalDateTime): LocalDateTime =
        nextRun(config.frequency, config.hour, config.weekday, now)

    fun nextRun(frequency: BackupConfig.Frequency, hour: Int, weekday: Int, now: LocalDateTime): LocalDateTime {
        val todayAt = now.toLocalDate().atTime(hour, 0)
        return when (frequency) {
            BackupConfig.Frequency.WEEKLY -> {
                val day = now.toLocalDate().with(TemporalAdjusters.nextOrSame(DayOfWeek.of(weekday))).atTime(hour, 0)
                if (day.isAfter(now)) day else day.plusWeeks(1)
            }
            else -> if (todayAt.isAfter(now)) todayAt else todayAt.plusDays(1)
        }
    }

    /** Hours a run may be late before the app warns (Android may delay background work). */
    const val GRACE_HOURS = 12L

    /**
     * True when the automatic backup should have run but did not: no run without error since the last planned time
     * plus [GRACE_HOURS]. Time before the schedule was set does not count.
     */
    fun isOverdue(config: BackupConfig, nowMillis: Long = System.currentTimeMillis()): Boolean =
        isOverdue(config.frequency, config.hour, config.weekday, config.lastOkAt, config.scheduleSince, nowMillis)

    fun isOverdue(frequency: BackupConfig.Frequency, hour: Int, weekday: Int, lastOkAt: Long, since: Long, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean {
        val now = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(nowMillis), zone)
        // The most recent planned time that is at least GRACE_HOURS in the past.
        val period = if (frequency == BackupConfig.Frequency.WEEKLY) 7L else 1L
        val due = nextRun(frequency, hour, weekday, now.minusHours(GRACE_HOURS)).minusDays(period)
        val dueMillis = due.atZone(zone).toInstant().toEpochMilli()
        if (dueMillis < since) return false
        return lastOkAt < dueMillis
    }

    /** "täglich gegen 21 Uhr" / "jeden Freitag gegen 21 Uhr" – for the screen. */
    fun describe(config: BackupConfig): String {
        val at = "gegen ${config.hour} Uhr"
        return when (config.frequency) {
            BackupConfig.Frequency.DAILY -> "täglich $at"
            BackupConfig.Frequency.WEEKLY -> "jeden ${WEEKDAYS[config.weekday - 1]} $at"
            BackupConfig.Frequency.AFTER_INVOICE -> "täglich $at und kurz nach jeder abgeschlossenen Rechnung"
        }
    }

    val WEEKDAYS = listOf("Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag")
}
