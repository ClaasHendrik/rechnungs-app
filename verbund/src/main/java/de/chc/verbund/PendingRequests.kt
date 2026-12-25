package de.chc.verbund

import android.content.Context
import android.os.Bundle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.UUID

/**
 * A save that creates something in Kontor carries a key. It stays until Kontor answers: the same save again after a lost
 * answer sends the same key, and Kontor gives the first answer instead of creating a second record. After an answer the
 * key is dropped, so saving equal content later is a new record. No answer for an hour: forgotten.
 *
 * A form uses [ask]: there the key stays until the page has really got the answer. The phone turned while saving: Kontor
 * answers a page that is gone, the rebuilt form offers „Speichern“ again, and that must not make a second record.
 */
object PendingRequests {
    const val EXTRA = "requestKey"
    private const val PREFS = "verbund_requests"
    private const val KEEP_MS = 3_600_000L
    /** Stamped at the moment of saving, so they differ between two attempts of the same save. */
    private val VOLATILE = Regex("\"createdAt\":\\d+|\"addedAt\":\\d+|_\\d{13}(?=\\.)")

    fun send(context: Context, what: String, extras: Bundle = Bundle(), now: Long = System.currentTimeMillis(), call: (Bundle) -> Bundle?): Bundle? {
        val id = idOf(what)
        val key = keyFor(context, id, now)
        extras.putString(EXTRA, key)
        return call(extras)?.also { drop(context, id, key) }
    }

    /**
     * As [send], for a page: [call] runs off the main thread, and the key is dropped only when the asking page is still
     * there to take the answer. The caller must tell its page the answer without waiting for anything else in between.
     */
    suspend fun ask(context: Context, what: String, extras: Bundle = Bundle(), now: Long = System.currentTimeMillis(), call: (Bundle) -> Bundle?): Bundle? {
        val id = idOf(what)
        var key = ""
        val answer = withContext(Dispatchers.IO) {
            key = keyFor(context, id, now)
            extras.putString(EXTRA, key)
            call(extras)?.also { answered(context, id, key, now) }
        }
        // A page that is gone never gets here: withContext then throws instead of returning.
        if (answer != null) drop(context, id, key)
        return answer
    }

    /**
     * A new, empty form was opened (not one rebuilt after a turn): what an earlier page stored without hearing of it is
     * done, so equal content typed now is a new record. Saves without any answer keep their key.
     */
    fun formOpened(context: Context, now: Long = System.currentTimeMillis()) = synchronized(this) {
        val prefs = prefs(context)
        val done = prefs.all.filterValues { (it as? String)?.endsWith(ANSWERED) == true }.keys
        prefs.edit().apply { done.forEach(::remove) }.putLong(OPENED, now).apply()
    }

    private const val OPENED = "formOpened"
    private const val ANSWERED = "|answered"
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun idOf(what: String) =
        MessageDigest.getInstance("SHA-256").digest(what.replace(VOLATILE, "").toByteArray()).joinToString("") { "%02x".format(it) }

    private fun keyFor(context: Context, id: String, now: Long): String = synchronized(this) {
        val pending = prefs(context).getString(id, null)?.split('|')?.takeIf { now - it[1].toLong() < KEEP_MS }?.get(0)
        pending ?: UUID.randomUUID().toString().also { prefs(context).edit().putString(id, "$it|$now").commit() }
    }

    /** Kontor has answered; whether the page hears of it is not known yet. A new form opened since [asked]: nobody waits any more. */
    private fun answered(context: Context, id: String, key: String, asked: Long) = synchronized(this) {
        val entry = prefs(context).getString(id, null)?.takeIf { it.startsWith("$key|") } ?: return@synchronized
        if (prefs(context).getLong(OPENED, 0) > asked) prefs(context).edit().remove(id).commit()
        else if (!entry.endsWith(ANSWERED)) prefs(context).edit().putString(id, entry + ANSWERED).commit()
    }

    /** Only its own key: another save of the same content may have begun with a new one. */
    private fun drop(context: Context, id: String, key: String) = synchronized(this) {
        if (prefs(context).getString(id, null)?.startsWith("$key|") == true) prefs(context).edit().remove(id).apply()
    }
}
