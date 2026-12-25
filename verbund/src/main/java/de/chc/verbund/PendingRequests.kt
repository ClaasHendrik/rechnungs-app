package de.chc.verbund

import android.content.Context
import android.os.Bundle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.UUID
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

/**
 * A save that creates something in Kontor carries a key. It stays until Kontor answers: the same save again after a lost
 * answer sends the same key, and Kontor gives the first answer instead of creating a second record. After an answer the
 * key is dropped, so saving equal content later is a new record. No answer for an hour: forgotten.
 *
 * A form uses [ask] with its own [SaveKey]: a page rebuilt while saving asks again with the key it had, whatever has
 * happened meanwhile, and never makes a second record.
 */
object PendingRequests {
    const val EXTRA = "requestKey"
    private const val PREFS = "verbund_requests"
    private const val KEEP_MS = 3_600_000L
    /** Stamped at the moment of saving, so they differ between two attempts of the same save. */
    private val VOLATILE = Regex("\"createdAt\":\\d+|\"addedAt\":\\d+|_\\d{13}(?=\\.)")

    /**
     * [form]: the key of the form this save comes from ([FormKey]). Then the same content saved from the same form again has the same
     * key however late, also after the hour, and other content another one: nothing twice, and nothing typed later is swallowed.
     */
    fun send(context: Context, what: String, extras: Bundle = Bundle(), now: Long = System.currentTimeMillis(), form: String? = null, call: (Bundle) -> Bundle?): Bundle? {
        val id = idOf(what)
        val key = keyFor(context, id, now) { if (form == null) UUID.randomUUID() else UUID.nameUUIDFromBytes("$form|$id".toByteArray()) }
        extras.putString(EXTRA, key)
        return call(extras)?.also { drop(context, id, key) }
    }

    /**
     * As [send], for a page: [call] runs off the main thread. The key is the one of the [SaveKey] in the coroutine context
     * (the form's own). A form asking for the first time gets it here, before anything is sent, so that it can keep it.
     */
    suspend fun ask(context: Context, what: String, extras: Bundle = Bundle(), now: Long = System.currentTimeMillis(), call: (Bundle) -> Bundle?): Bundle? {
        val own = currentCoroutineContext()[SaveKey] ?: SaveKey()
        val id = idOf(what)
        val key = own.value ?: (pending(context, id, now) ?: UUID.randomUUID().toString()).also { own.value = it }
        return withContext(Dispatchers.IO) {
            // Noted for the case that no answer comes: the same typed or sent again within the hour is then the same record.
            note(context, id, key, now)
            extras.putString(EXTRA, key)
            call(extras)?.also { drop(context, id, key) }
        }
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun idOf(what: String) =
        MessageDigest.getInstance("SHA-256").digest(what.replace(VOLATILE, "").toByteArray()).joinToString("") { "%02x".format(it) }

    private fun pending(context: Context, id: String, now: Long): String? =
        prefs(context).getString(id, null)?.split('|')?.takeIf { now - it[1].toLong() < KEEP_MS }?.get(0)

    private fun note(context: Context, id: String, key: String, now: Long) = prefs(context).edit().putString(id, "$key|$now").commit()

    private fun keyFor(context: Context, id: String, now: Long, new: () -> UUID): String = synchronized(this) {
        pending(context, id, now) ?: new().toString().also { note(context, id, it, now) }
    }

    /** Only its own key: another save of the same content may have begun with a new one. */
    private fun drop(context: Context, id: String, key: String) = synchronized(this) {
        if (prefs(context).getString(id, null)?.startsWith("$key|") == true) prefs(context).edit().remove(id).apply()
    }
}

/** The key of one save of one form, null until it is sent. Goes with the coroutine, so the app's sources need no extra parameter. */
class SaveKey(@Volatile var value: String? = null) : AbstractCoroutineContextElement(SaveKey) {
    companion object Key : CoroutineContext.Key<SaveKey>
}

/** The key of the opened form a save comes from. Goes with the coroutine; one save may make several calls, each gets its own key from it. */
class FormKey(val value: String) : AbstractCoroutineContextElement(FormKey) {
    companion object Key : CoroutineContext.Key<FormKey>
}
