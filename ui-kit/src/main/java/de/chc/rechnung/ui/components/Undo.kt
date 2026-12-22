package de.chc.rechnung.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.coroutines.cancellation.CancellationException

/**
 * ui-rules 7: what can be taken back gets a „Rückgängig“ message instead of a question. A newer message replaces an
 * older one (that step then stays done). [onUndo] runs only when „Rückgängig“ is tapped.
 */
suspend fun SnackbarHostState.showUndo(message: String, onFailed: () -> Unit = {}, onUndo: suspend () -> Unit) {
    currentSnackbarData?.dismiss()
    if (showSnackbar(message, "Rückgängig", duration = SnackbarDuration.Long) != SnackbarResult.ActionPerformed) return
    try {
        onUndo()
    } catch (e: CancellationException) {
        throw e // leaving the page is not a failure
    } catch (e: Exception) {
        onFailed()
    }
}

/** Room below the last button while a message shows, so it can be scrolled above the message. */
@Composable
fun UndoSpace(host: SnackbarHostState) {
    if (host.currentSnackbarData != null) Spacer(Modifier.height(88.dp))
}

/**
 * Removes a line at once; „Rückgängig“ puts the very same object (all its fields and links) back at its place.
 * [canUndo] is asked at the moment of the tap: a document that got fixed meanwhile is not changed any more.
 */
suspend fun <T> SnackbarHostState.removeWithUndo(lines: MutableList<T>, index: Int, message: String = "Position entfernt", canUndo: () -> Boolean = { true }) {
    if (index !in lines.indices) return
    val removed = lines.removeAt(index)
    showUndo(message) { if (canUndo()) lines.add(index.coerceAtMost(lines.size), removed) }
}
