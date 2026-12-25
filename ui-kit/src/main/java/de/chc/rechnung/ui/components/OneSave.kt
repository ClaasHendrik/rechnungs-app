package de.chc.rechnung.ui.components

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * One save of a form, from the tap to the end, never two at a time. It finishes even when the page goes, and the form still knows
 * about it after the phone was turned: otherwise the button would be there again, or the same input be offered again, and the record
 * stored twice. Whether a save is on its way is asked at the moment of the tap, not when the page is drawn.
 *
 * [key] belongs to the opened form until its save has ended. It is kept with unfinished input, so a storing function can recognise the same form again
 * even after the app was closed in the middle of a save.
 */
class OneSave<R : Any> internal constructor(
    private val state: MutableState<Boolean>, private val result: MutableState<R?>, private val left: Array<ByteArray?>, private val formKey: MutableState<String>,
    private val pages: IntArray, pageScope: CoroutineScope, private val context: Context, private val store: DraftStore?,
    private val onError: (Exception) -> Unit, private val discard: () -> Unit
) {
    val running: Boolean get() = state.value
    val key: String get() = formKey.value

    /** Does not end with the page. */
    val scope = CoroutineScope(pageScope.coroutineContext.minusKey(Job))

    /** Starts at once: a page left in the same moment has saved or not saved, never something in between. */
    fun start(save: suspend () -> R?) { if (!running) scope.launch(start = CoroutineStart.UNDISPATCHED) { run(save) } }

    /** [save] returns null when nothing was saved and the user already knows why. Does nothing while another save is on its way. */
    suspend fun run(save: suspend () -> R?) {
        if (running) return
        state.value = true
        val input = store?.snapshot()
        val saved = try { save() } catch (e: Exception) {
            withContext(Dispatchers.Main) { notSaved(); onError(e) }
            return
        }
        withContext(Dispatchers.Main) {
            if (saved == null) notSaved()
            else {
                // A page that went in another way than „Zurück“ (another tab) has put its input aside; it is stored now.
                store?.type?.let { type -> input?.let { Unfinished.clearSaved(context, type, it) } }
                result.value = saved
            }
        }
    }

    /** For a page that stays open after a save and saves the same record again. */
    fun ready() { state.value = false }

    private fun notSaved() {
        state.value = false
        // The page is gone and nobody reads its message: say it wherever the user is, and offer the input again when the form is opened.
        val type = store?.type ?: return
        val input = left[0]
        left[0] = null
        if (input != null) Unfinished.keepRefused(context, Unfinished.Slot(type, store.recordId, System.currentTimeMillis(), input))
        if (input != null || pages[0] == 0) Toast.makeText(context, "Nicht gespeichert: ${Unfinished.TYPES[type] ?: "Eingabe"}. " +
            "Ihre Eingaben sind noch da, wenn Sie das Formular wieder öffnen.", Toast.LENGTH_LONG).show()
    }

    /** To call before the page is left. While saving, the input counts as handed over and is not offered again. */
    fun leave() { if (running) { left[0] = store?.snapshot(); discard() } }
}

/**
 * @param form "File.function", unique like the ids of [retain].
 * @param onSaved called once, on whichever page is there when the save ends: after a turn that is not the one that was tapped.
 *   The page closes now; [OneSave.running] stays true, so that nothing can be tapped while it goes.
 * @param onError an exception from the save; the input stays.
 * @param onBack for forms whose back key may leave during a save; null = the page handles „Zurück“ itself.
 */
@Composable
fun <R : Any> rememberOneSave(form: String, onSaved: (R) -> Unit, onError: (Exception) -> Unit, onBack: (() -> Unit)? = null): OneSave<R> {
    // Names with „saving“ are kept while the page is rebuilt, but never written to disk. The key is.
    val state = retain(id = "$form.saving") { mutableStateOf(false) }
    val result = retain(id = "$form.savingResult") { mutableStateOf<R?>(null) }
    val left = retain(id = "$form.savingLeft") { arrayOfNulls<ByteArray>(1) }
    val pages = retain(id = "$form.savingPages") { IntArray(1) }
    DisposableEffect(pages) { pages[0]++; onDispose { pages[0]-- } }
    val key = retain(id = "$form.formKey") { mutableStateOf(UUID.randomUUID().toString()) }
    val discard = rememberDraftDiscard()
    val save = OneSave(state, result, left, key, pages, rememberCoroutineScope(), LocalContext.current.applicationContext, LocalDraftStore.current, onError, discard)
    LaunchedEffect(result.value) { result.value?.let { result.value = null; key.value = UUID.randomUUID().toString(); discard(); onSaved(it) } }
    // Always on: whether a save is on its way is asked at the moment of the key, not when the page was drawn.
    if (onBack != null) BackHandler { save.leave(); onBack() }
    return save
}

/**
 * The same for a small dialog that is opened again and again: every opened dialog is a new record, also inside a page that keeps
 * its input. The dialog stays until [onSaved] closes it; it must not be closed while [OneSave.running]. If the page goes, the save still ends.
 *
 * @param record what is stored for which record, „payment 7“; null = every opened dialog for itself. Opened again while that save is still on its way (its page was rebuilt),
 *   the dialog shows this save and closes with it, instead of storing a second time. After it, a second one on purpose is possible.
 */
@Composable
fun <R : Any> rememberDialogSave(onSaved: (R) -> Unit, onError: (Exception) -> Unit, record: String? = null): OneSave<R> {
    @Suppress("UNCHECKED_CAST") val shared = remember(record) { (record?.let { onTheWay[it] } ?: OnTheWay<R>(record)) as OnTheWay<R> }
    val state = shared.running; val result = shared.result
    val left = remember { arrayOfNulls<ByteArray>(1) }
    val key = remember { mutableStateOf(UUID.randomUUID().toString()) }
    val save = OneSave(state, result, left, key, IntArray(1), rememberCoroutineScope(), LocalContext.current.applicationContext, null, onError) {}
    LaunchedEffect(result.value) { result.value?.let { result.value = null; onSaved(it) } }
    return save
}

/** The saves of dialogs that have not ended yet, by record. Only used on the main thread. */
private val onTheWay = mutableMapOf<String, OnTheWay<*>>()

private class OnTheWay<R : Any>(private val record: String?) {
    private val on = mutableStateOf(false)
    private val answer = mutableStateOf<R?>(null)
    private fun ended() { if (record != null && onTheWay[record] === this) onTheWay.remove(record) }
    val running = object : MutableState<Boolean> by on {
        override var value: Boolean
            get() = on.value
            set(v) { on.value = v; if (!v) ended() else if (record != null) onTheWay[record] = this@OnTheWay }
    }
    val result = object : MutableState<R?> by answer {
        override var value: R?
            get() = answer.value
            set(v) { answer.value = v; if (v != null) ended() }
    }
}
