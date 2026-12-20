package de.chc.rechnung.verbund

import android.content.Context
import androidx.room.InvalidationTracker
import de.chc.rechnung.data.AppDatabase
import de.chc.verbund.VerbundChanges

/**
 * Kontor side of [VerbundChanges]: whenever a module's tables change – through a module app or Kontor's own
 * screens – tell the module apps, which reload what they show.
 */
object ModuleChanges {
    private val TABLES = mapOf(
        VerbundChanges.BELEGE to de.chc.rechnung.belege.BelegeBackupPart.TABLES,
        VerbundChanges.ZEITEN to de.chc.rechnung.zeiten.ZeitenTransfer.TABLES,
        VerbundChanges.TERMINE to listOf("appointments", "appointment_workers", "appointment_skips", "appointment_dones")
    )
    /** Databases already observed (one per process normally; tests build a fresh one per test). */
    private val installed = java.util.Collections.newSetFromMap(java.util.WeakHashMap<AppDatabase, Boolean>())

    fun install(context: Context, db: AppDatabase) {
        synchronized(installed) { if (!installed.add(db)) return }
        val app = context.applicationContext
        for ((module, tables) in TABLES) {
            db.invalidationTracker.addObserver(object : InvalidationTracker.Observer(tables.toTypedArray()) {
                override fun onInvalidated(tables: Set<String>) = notify(app, module)
            })
        }
    }

    fun notify(context: Context, module: String) {
        runCatching { context.contentResolver.notifyChange(VerbundChanges.changedUri(context.packageName, module), null) }
    }
}
