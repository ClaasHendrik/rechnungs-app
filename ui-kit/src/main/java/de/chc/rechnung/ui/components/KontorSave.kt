package de.chc.rechnung.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import de.chc.verbund.KontorConnection
import de.chc.verbund.SaveKey
import kotlinx.coroutines.withContext

/**
 * „Saving“ of a form that keeps its input with `rememberSaveable` and stores in Kontor. For a new record the form owns the
 * key of its save and keeps it together with „saving“: a page rebuilt meanwhile (phone turned, app ended by Android, even
 * after Kontor has answered) asks again with the same key, gets the first answer and closes. Another form has another key,
 * so the same typed again on purpose is a new record. Kontor silent or refusing: the form is there as typed.
 *
 * An existing record is not read again yet at that moment, so its form just comes back; so does every form with a Kontor
 * that knows no keys, since asking again would store twice there.
 */
class KontorSave internal constructor(running: Boolean, private val key: SaveKey, private var since: Long) : MutableState<Boolean> {
    private var on by mutableStateOf(running)
    override var value: Boolean
        get() = on
        set(v) { if (v && !on) since = clock(); if (!v) key.value = null; on = v }
    override fun component1() = value
    override fun component2(): (Boolean) -> Unit = { value = it }

    /** The one question to Kontor that stores the form. */
    suspend fun <T> ask(save: suspend () -> T): T = withContext(key) { save() }

    internal fun kept() = if (on) "$since|${key.value.orEmpty()}" else ""

    companion object {
        /** Replaced in tests. */
        @Volatile var clock: () -> Long = System::currentTimeMillis
        /** Kontor keeps its answers for seven days; a page that comes back later than this does not save by itself. */
        private const val KEEP_MS = 6L * 24 * 3_600_000
        internal fun of(kept: String, now: Long, knowsKeys: () -> Boolean): KontorSave {
            val since = kept.substringBefore('|').toLongOrNull()
            val key = kept.substringAfter('|', "")
            return if (since != null && key.isNotEmpty() && now - since in 0 until KEEP_MS && knowsKeys()) KontorSave(true, SaveKey(key), since)
                else KontorSave(false, SaveKey(), 0)
        }
    }
}

@Composable
fun rememberKontorSave(isNew: Boolean): KontorSave {
    if (!isNew) return remember { KontorSave(false, SaveKey(), 0) }
    val context = LocalContext.current.applicationContext
    return rememberSaveable(saver = Saver(
        save = { it.kept() },
        restore = { kept: String -> KontorSave.of(kept, KontorSave.clock()) { KontorConnection.knowsRequestKeys(context) } },
    )) { KontorSave(false, SaveKey(), 0) }
}
