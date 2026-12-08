package de.chc.kontor.desktop.ui

import androidx.compose.runtime.Composable

/** A8: screen help (PC wording) – shown unless switched off in the "Ansicht" menu. */
@Composable
fun ScreenHelp(state: AppState, text: String) { if (state.showHelp) HelpLine(text) }

/**
 * A8: registers the visible list for ↑/↓ and keeps the selected row in view. Returns the list state for [LazyList].
 * [offset] = number of non-row items before the rows (headers).
 */
@Composable
fun rememberNavList(state: AppState, ids: List<Long>, selected: Long?, offset: Int = 0, select: (Long) -> Unit): androidx.compose.foundation.lazy.LazyListState {
    val ls = androidx.compose.foundation.lazy.rememberLazyListState()
    state.listNav = AppState.ListNav(ids, selected, select)
    androidx.compose.runtime.LaunchedEffect(selected) {
        val i = ids.indexOf(selected)
        if (i >= 0) {
            val visible = ls.layoutInfo.visibleItemsInfo.map { it.index }
            if ((i + offset) !in visible) ls.animateScrollToItem((i + offset - 2).coerceAtLeast(0))
        }
    }
    return ls
}
