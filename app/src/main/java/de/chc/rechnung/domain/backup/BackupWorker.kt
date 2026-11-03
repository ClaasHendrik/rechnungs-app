package de.chc.rechnung.domain.backup

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import de.chc.rechnung.RechnungApp
import java.util.concurrent.TimeUnit

/** The daily automatic backup: runs once a day in the background, writes only if data changed. */
class BackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as RechnungApp
        BackupService.run(app, force = false)
        // Errors are recorded in BackupConfig and shown under Optionen → Datensicherung;
        // the next daily run tries again.
        return Result.success()
    }
}

object BackupScheduler {
    private const val WORK_NAME = "daily-backup"

    /** Safe to call on every app start (KEEP leaves an existing schedule alone). */
    fun ensureScheduled(context: Context) {
        runCatching {
            val request = PeriodicWorkRequestBuilder<BackupWorker>(1, TimeUnit.DAYS)
                .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
