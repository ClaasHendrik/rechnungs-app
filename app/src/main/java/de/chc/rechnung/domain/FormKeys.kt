package de.chc.rechnung.domain

import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.RequestKey

/**
 * Keys of opened forms ([de.chc.rechnung.ui.components.OneSave]) in `request_keys`, beside those of the extra apps and kept as long.
 * A key names the record its form has stored, so that the same form never stores a second one. Contents are never compared:
 * two forms with the same input are two records. Call both functions inside the transaction that writes the record.
 */
internal object FormKeys {
    private const val PREFIX = "form:"
    private const val KEEP_MS = 7L * 24 * 3_600_000

    /** The id of the record [formKey] has stored, or null. */
    suspend fun stored(db: AppDatabase, formKey: String?): Long? = formKey?.let { db.requestKeyDao().get(PREFIX + it)?.recordId }

    suspend fun remember(db: AppDatabase, formKey: String?, kind: String, id: Long) {
        if (formKey == null) return
        db.requestKeyDao().deleteBefore(System.currentTimeMillis() - KEEP_MS)
        db.requestKeyDao().put(RequestKey(PREFIX + formKey, kind, id))
    }
}
