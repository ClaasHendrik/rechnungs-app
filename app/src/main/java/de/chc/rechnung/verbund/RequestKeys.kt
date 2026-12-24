package de.chc.rechnung.verbund

import androidx.room.withTransaction
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.RequestKey
import org.json.JSONObject

/**
 * Kontor's side of [de.chc.verbund.PendingRequests]: the answer to a keyed save is stored in the same transaction as the
 * record; the same key again gets that answer and nothing is created. A refusal is not stored. Without a key (older
 * apps) nothing changes. The table's text column holds the answer, its number column is unused.
 */
object RequestKeys {
    private const val KEEP_MS = 7L * 24 * 3_600_000

    suspend fun once(db: AppDatabase, key: String?, answer: suspend () -> String): String {
        if (key.isNullOrBlank()) return answer()
        return db.withTransaction {
            db.requestKeyDao().get(key)?.kind ?: answer().also {
                if (!refused(it)) {
                    db.requestKeyDao().deleteBefore(System.currentTimeMillis() - KEEP_MS)
                    db.requestKeyDao().insert(RequestKey(key, it, 0))
                }
            }
        }
    }

    private fun refused(json: String): Boolean = runCatching { JSONObject(json) }.getOrNull()
        ?.let { !it.isNull("error") || !it.optBoolean("ok", true) } ?: false
}
