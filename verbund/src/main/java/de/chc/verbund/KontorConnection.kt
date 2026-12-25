package de.chc.verbund

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

/**
 * Is Kontor there for an extra app, new enough and answering? One check for all of them (770, suite map gaps 2 and 3).
 * An empty list must never stand for „Kontor did not answer“: a failed read is reported here ([reportFailedRead]), the
 * app then shows the shared notice with „Noch einmal versuchen“ ([retry]).
 */
object KontorConnection {
    enum class State {
        CONNECTED,
        /** Our Kontor, but older than [NEEDS_KONTOR]: „Kontor aktualisieren“. */
        TOO_OLD,
        /** Our Kontor, new enough, gives no answer right now (e.g. while it is being updated): „Noch einmal versuchen“. */
        SILENT,
        /** A Kontor signed with another key. */
        OTHER_KEY,
        MISSING,
    }

    /**
     * The oldest Kontor (versionCode) that answers everything the extra apps ask for. Raise it only when an app really
     * cannot work with an older Kontor – not for additions with a fallback, so nobody has to update without need.
     */
    const val NEEDS_KONTOR = 768L

    /** From this Kontor on a repeated save with the same key gets the first answer ([PendingRequests]). */
    private const val KNOWS_REQUEST_KEYS = 770L

    /** False also when Kontor is not there: then nothing may be asked again without the user. */
    fun knowsRequestKeys(context: Context): Boolean =
        Verbund.findSibling(context, Verbund.KONTOR_PACKAGES)?.let { version(context, it) }?.let { it >= KNOWS_REQUEST_KEYS } ?: false

    private fun version(context: Context, pkg: String): Long? = runCatching { context.packageManager.getPackageInfo(pkg, 0) }.getOrNull()?.let {
        if (android.os.Build.VERSION.SDK_INT >= 28) it.longVersionCode else @Suppress("DEPRECATION") it.versionCode.toLong()
    }

    fun check(context: Context, needs: Long = NEEDS_KONTOR): State {
        val pkg = Verbund.findSibling(context, Verbund.KONTOR_PACKAGES)
            ?: return if (Verbund.KONTOR_PACKAGES.any { Verbund.isInstalled(context, it) }) State.OTHER_KEY else State.MISSING
        val installed = version(context, pkg)
        if (installed != null && installed < needs) return State.TOO_OLD
        return if (Verbund.call(context, pkg, Verbund.METHOD_CONTRACT) != null) State.CONNECTED else State.SILENT
    }

    private val failed = MutableStateFlow(false)
    /** True after a read got no usable answer, until [retry]. */
    val readFailed: StateFlow<Boolean> = failed.asStateFlow()
    private val counter = MutableStateFlow(0)
    /** Counts up with every [retry]; what is on screen reads Kontor again. */
    val retries: StateFlow<Int> = counter.asStateFlow()

    fun reportFailedRead() { failed.value = true }
    fun retry() { failed.value = false; counter.update { it + 1 } }
}

/**
 * In the coroutine context of a save or delete: a read that gets no answer stops the whole action instead of counting as
 * „nothing there“. Otherwise a lock (billed hours, receipts already with the tax advisor) could be missed.
 */
object StrictReads : AbstractCoroutineContextElement(StrictReadsKey)
object StrictReadsKey : CoroutineContext.Key<StrictReads>
