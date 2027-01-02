package de.chc.rechnung.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/** 773: what a form started from, kept with unfinished input, and the question when something was changed here and elsewhere. */
class FormChanges internal constructor(private val stored: MutableState<Map<String, String>?>, private val inForm: MutableState<Map<String, String>?>, private val discard: () -> Unit = {}) {
    private var asked by mutableStateOf<List<Clash>?>(null)
    private var again: () -> Unit = {}
    var answers by mutableStateOf<Map<String, ClashAnswer>>(emptyMap())
        private set
    val start get() = FormStart(stored.value, inForm.value)

    /**
     * The form shows a record as it was just read: its parts as stored, and as the form would save them now. [asRead]: positions are stored
     * as the user reads them; shown differently (rounded, other tax setting) they count as entered, or the total would not fit what was shown.
     */
    fun begin(storedNow: Map<String, String>, shown: Map<String, String>, asRead: String? = null) {
        stored.value = storedNow; inForm.value = if (asRead != null && storedNow[asRead] != shown[asRead]) shown - asRead else shown
    }

    /** Input that 772 or older left on the disk, in a form that kept the record it had read: that is what it started from. */
    fun beginIfUnknown(readThen: Map<String, String>) { if (stored.value == null) begin(readThen, readThen) }

    /** The form shows one part anew, as it is stored now ([value]); the user has seen it. */
    fun seen(key: String, value: String) { stored.value = stored.value?.plus(key to value); inForm.value = inForm.value?.plus(key to value) }

    /** [again] saves once more, with the [answers]. */
    fun ask(e: NeedsAnswer, again: () -> Unit) { this.again = again; asked = e.clashes }

    /**
     * After a save, for a page that may stay. [show] shows the stored record and calls [begin]; not while the user has typed on.
     * True: something came from elsewhere that the user has not seen. Nothing final may follow then ([LOOK_FIRST]).
     */
    fun saved(entered: Map<String, String>, storedNow: Map<String, String>, untouchedSince: Boolean, show: () -> Unit): Boolean {
        answers = emptyMap()
        // A field left alone may show a value differently from how it is stored (more decimals than the form has): nothing new then.
        val before = start
        var unseen = storedNow.filter { (k, now) -> entered[k] != now && !(before.stored?.get(k) == now && before.inForm?.get(k) == entered[k]) }.keys
        if (unseen.isNotEmpty() && untouchedSince) {
            show()
            // What looks the same as before the save was only stored differently from how the form shows it.
            unseen = unseen.filter { inForm.value?.get(it) != entered[it] }.toSet()
        } else before.afterSave(entered, storedNow).let { stored.value = it.stored; inForm.value = it.inForm }
        // The new start is no input of the user: without this, the saved record would be offered again as unfinished.
        if (untouchedSince) discard()
        return unseen.isNotEmpty()
    }

    @Composable
    fun Question() {
        asked?.let { open -> ChangedMeanwhileDialog(open, onBack = { asked = null }) { asked = null; answers = answers + it; again() } }
    }

    companion object {
        /** The message after a save that stays on the page; [unseen] as [saved] returned it. Only who was told may go on to something final. */
        fun savedText(text: String, unseen: Boolean) = if (unseen) "Gespeichert. Hier wurde inzwischen auch an anderer Stelle etwas geändert. Bitte sehen Sie kurz nach." else text
        const val LOOK_FIRST = "Hier wurde inzwischen auch an anderer Stelle etwas geändert. Bitte sehen Sie kurz nach und tippen Sie dann noch einmal."
    }
}

/** @param form "File.function", unique like the ids of [retain]. */
@Composable
fun rememberFormChanges(form: String): FormChanges {
    val stored = retain(id = "$form.startStored") { mutableStateOf<Map<String, String>?>(null) }
    val inForm = retain(id = "$form.startInForm") { mutableStateOf<Map<String, String>?>(null) }
    val discard = rememberDraftDiscard()
    return remember(stored, inForm, discard) { FormChanges(stored, inForm, discard) }
}
