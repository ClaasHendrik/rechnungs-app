package de.chc.rechnung.ui.components

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult

/**
 * ui-rules 7: what can be taken back gets a „Rückgängig“ message instead of a question. A newer message replaces an
 * older one (that step then stays done). [onUndo] runs only when „Rückgängig“ is tapped.
 */
suspend fun SnackbarHostState.showUndo(message: String, onUndo: suspend () -> Unit) {
    currentSnackbarData?.dismiss()
    if (showSnackbar(message, "Rückgängig", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) onUndo()
}

/** Removes a line at once; „Rückgängig“ puts the very same object (all its fields and links) back at its place. */
suspend fun <T> SnackbarHostState.removeWithUndo(lines: MutableList<T>, index: Int, message: String = "Position entfernt") {
    if (index !in lines.indices) return
    val removed = lines.removeAt(index)
    showUndo(message) { lines.add(index.coerceAtMost(lines.size), removed) }
}
