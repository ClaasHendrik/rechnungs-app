package de.chc.verbund

import android.os.Bundle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Which state of Kontor's data an extra app's pages were made with.
 *
 * Kontor writes a new random mark when a backup is restored, and stamps it on every answer. The app sends the mark of its
 * pages with every call. A write under another mark is refused by Kontor: after a restore the same number can belong to
 * another record. The app then drops its pages ([stale], [startAnew]) and says so once.
 *
 * An app that sends no mark (older) is served as before; a Kontor that stamps none (older) changes nothing here.
 */
object KontorMark {
    /** In the extras of a call and in every answer. */
    const val KEY_MARK = "restoreMark"
    /** An answer of its own: nothing was written, the pages are older than the last restore. */
    const val KEY_REFUSED = "restoredSince"

    private var mine: String? = null
    private var latest: String? = null
    /** The mark the pages were last dropped for; [mine] follows it when the user has seen the notice ([confirm]). */
    private var handled: String? = null
    /** The marks of the page sets dropped so far, so input kept from them still knows where it came from. */
    private val dropped = ArrayList<String?>()
    private val outdated = MutableStateFlow(false)
    private val count = MutableStateFlow(0)

    /** True when Kontor has answered under another mark than the pages were made with. */
    val stale: StateFlow<Boolean> = outdated.asStateFlow()
    /** How often the pages have been dropped since the app started. */
    val restarts: StateFlow<Int> = count.asStateFlow()

    /** The mark of the pages now on screen, null if Kontor has not said one yet. */
    @Synchronized fun current(): String? = mine
    /** The mark of the pages that were on screen after [restart] restarts. */
    @Synchronized fun of(restart: Int): String? = if (restart in dropped.indices) dropped[restart] else mine

    /** The extras of a call to Kontor, with the mark added to a copy. */
    @Synchronized fun carry(extras: Bundle?): Bundle? =
        mine?.let { m -> Bundle(extras ?: Bundle()).apply { putString(KEY_MARK, m) } } ?: extras

    /** Reads the mark of an answer from Kontor. A refusal counts as no answer: null. */
    @Synchronized fun receive(answer: Bundle): Bundle? {
        answer.getString(KEY_MARK)?.let { theirs ->
            if (mine == null) mine = theirs
            latest = theirs
            if (theirs != mine && theirs != handled) outdated.value = true
        }
        return if (answer.getBoolean(KEY_REFUSED)) null else answer
    }

    /**
     * The app drops its pages. Calls still carry their mark until [confirm]: a save under way from a dropped page reads and
     * then writes, and must stay refused even if it has just learnt of the restore.
     */
    @Synchronized fun startAnew() {
        dropped += mine
        handled = latest
        outdated.value = false
        count.value = dropped.size
    }

    /** The user has seen the notice (or nothing was under way): writes are served again. */
    @Synchronized fun confirm() { handled?.let { mine = it } }

    /** The app starts with no saved pages: there is nothing on screen that an older mark would protect. */
    @Synchronized fun forget() {
        mine = null; latest = null; handled = null
        outdated.value = false
    }

    /** Pages (or kept input) made under [mark] are on screen again, e.g. brought back by Android. */
    @Synchronized fun resume(mark: String?) {
        if (mark == null) return
        val seen = latest
        mine = mark
        outdated.value = seen != null && seen != mark && seen != handled
    }

    /** Tests only: as in a freshly started app. */
    @Synchronized fun reset() {
        forget(); dropped.clear(); count.value = 0
    }
}
