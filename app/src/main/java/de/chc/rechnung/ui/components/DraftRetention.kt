package de.chc.rechnung.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.currentCompositeKeyHash
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel

/**
 * Unsaved input survives leaving an editor (build 721, Claas decision D-1, 07.12.2026).
 *
 * What was typed into an editor is kept while the user switches tabs or puts the app in the background, and is only
 * dropped when the editor is closed (saved, cancelled, back) or the app is really closed (the process ends).
 *
 * Mechanism: [DraftScope] puts a [DraftStore] ViewModel around a full-screen editor route. The ViewModel belongs to the
 * navigation back stack entry; the bottom bar saves a tab's entries ([de.chc.rechnung.ui.navigation.TabNavigation]),
 * and Navigation keeps their ViewModels until the entry is popped for good. [retain] replaces `remember` for the
 * editor's form state and returns the same state object when the editor is shown again.
 *
 * Outside a [DraftScope] (e.g. an editor inside the tablet two-pane layout) [retain] is a plain `remember`.
 * Known limit: when Android ends the app in the background to free memory, the drafts are gone as well.
 */
class DraftStore : ViewModel() {
    internal val values = HashMap<String, Any?>()
}

val LocalDraftStore = staticCompositionLocalOf<DraftStore?> { null }

@Composable
fun DraftScope(content: @Composable () -> Unit) {
    val store: DraftStore = viewModel()
    CompositionLocalProvider(LocalDraftStore provides store) { content() }
}

/**
 * Like `remember(keys) { init() }`, but inside a [DraftScope] the value outlives the composition. Identified by its
 * position in the composition plus [keys], like `rememberSaveable` – use it only for top-level editor state, not
 * inside loops.
 */
@Composable
fun <T> retain(vararg keys: Any?, init: () -> T): T {
    val store = LocalDraftStore.current
    val position = currentCompositeKeyHash
    return remember(*keys) {
        if (store == null) init()
        else {
            val id = "$position:${keys.contentHashCode()}"
            @Suppress("UNCHECKED_CAST")
            (if (store.values.containsKey(id)) store.values[id] else init().also { store.values[id] = it }) as T
        }
    }
}
