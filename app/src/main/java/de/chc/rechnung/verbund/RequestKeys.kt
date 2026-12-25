package de.chc.rechnung.verbund

import androidx.room.withTransaction
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.RequestKey
import org.json.JSONObject

/**
 * Kontor's side of [de.chc.verbund.PendingRequests]: the answer to a keyed save is stored in the same transaction as the
 * record; the same key again gets that answer and nothing is created. A refusal is not stored. Without a key (older
 * apps) nothing changes. The table's text column holds the answer, its number column is unused.
 *
 * An answer is only worth something while its record exists: when the user has deleted everything it names, the same save
 * is stored anew. As long as one of several is there, nothing is brought back.
 */
object RequestKeys {
    private const val KEEP_MS = 7L * 24 * 3_600_000

    /**
     * [made]: the ids of the new records an answer names; empty when it names none or the save changed a stored one, then the answer
     * always counts. [exists]: is this record still there?
     */
    suspend fun once(db: AppDatabase, key: String?, made: (JSONObject) -> List<Long>, exists: suspend (Long) -> Boolean, answer: suspend () -> String): String {
        if (key.isNullOrBlank()) return answer()
        return db.withTransaction {
            db.requestKeyDao().get(key)?.kind?.takeUnless { gone(it, made, exists) } ?: answer().also {
                if (!refused(it)) {
                    db.requestKeyDao().deleteBefore(System.currentTimeMillis() - KEEP_MS)
                    db.requestKeyDao().put(RequestKey(key, it, 0))
                }
            }
        }
    }

    private suspend fun gone(json: String, made: (JSONObject) -> List<Long>, exists: suspend (Long) -> Boolean): Boolean {
        val ids = runCatching { made(JSONObject(json)) }.getOrDefault(emptyList()).filter { it > 0 }
        return ids.isNotEmpty() && ids.none { exists(it) }
    }

    private fun refused(json: String): Boolean = runCatching { JSONObject(json) }.getOrNull()
        ?.let { !it.isNull("error") || !it.optBoolean("ok", true) } ?: false
}
