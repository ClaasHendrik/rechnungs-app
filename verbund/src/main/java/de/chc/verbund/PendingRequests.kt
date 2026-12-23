package de.chc.verbund

import android.content.Context
import android.os.Bundle
import java.security.MessageDigest
import java.util.UUID

/**
 * A save that creates something in Kontor carries a key. It stays until Kontor answers: the same save again after a lost
 * answer sends the same key, and Kontor gives the first answer instead of creating a second record. After an answer the
 * key is dropped, so saving equal content later is a new record. No answer for an hour: forgotten.
 */
object PendingRequests {
    const val EXTRA = "requestKey"
    private const val PREFS = "verbund_requests"
    private const val KEEP_MS = 3_600_000L
    /** Stamped at the moment of saving, so they differ between two attempts of the same save. */
    private val VOLATILE = Regex("\"createdAt\":\\d+|\"addedAt\":\\d+|_\\d{13}(?=\\.)")

    fun send(context: Context, what: String, extras: Bundle = Bundle(), now: Long = System.currentTimeMillis(), call: (Bundle) -> Bundle?): Bundle? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val id = MessageDigest.getInstance("SHA-256").digest(what.replace(VOLATILE, "").toByteArray()).joinToString("") { "%02x".format(it) }
        val key = synchronized(this) {
            val pending = prefs.getString(id, null)?.split('|')?.takeIf { now - it[1].toLong() < KEEP_MS }?.get(0)
            pending ?: UUID.randomUUID().toString().also { prefs.edit().putString(id, "$it|$now").commit() }
        }
        extras.putString(EXTRA, key)
        return call(extras)?.also { prefs.edit().remove(id).apply() }
    }
}
