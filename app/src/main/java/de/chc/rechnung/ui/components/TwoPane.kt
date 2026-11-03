package de.chc.rechnung.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Tablet = smallest screen width ≥ 600 dp. Deliberately the *smallest* width
 * (not the current one): it does not change when the device is rotated, so a
 * tablet keeps its two-column layout in both orientations and nothing that is
 * being typed is thrown away by a layout switch. Phones keep their layout.
 */
@Composable
fun isTablet(): Boolean = LocalConfiguration.current.smallestScreenWidthDp >= 600

@Composable
fun isLandscape(): Boolean = LocalConfiguration.current.screenWidthDp > LocalConfiguration.current.screenHeightDp

/**
 * What the right-hand pane shows, as a small back stack of entries like
 * "editor:12" or "preview:12". Kept as one string so it survives in saved state.
 */
class DetailStack(private val state: MutableState<String>) {
    val entries: List<String> get() = state.value.split('|').filter { it.isNotEmpty() }
    val top: String? get() = entries.lastOrNull()
    val isEmpty: Boolean get() = entries.isEmpty()

    /** Id of the bottom entry (the item selected in the list), for highlighting. */
    val selectedId: Long? get() = entries.firstOrNull()?.substringAfter(':')?.toLongOrNull()

    fun reset(entry: String) { state.value = entry }
    fun push(entry: String) { state.value = (entries + entry).joinToString("|") }
    fun replaceTop(entry: String) { state.value = (entries.dropLast(1) + entry).joinToString("|") }
    fun pop() { state.value = entries.dropLast(1).joinToString("|") }
    fun clear() { state.value = "" }

    companion object {
        fun kindOf(entry: String) = entry.substringBefore(':')
        fun idOf(entry: String) = entry.substringAfter(':').toLongOrNull() ?: 0L
    }
}

@Composable
fun rememberDetailStack(key: String): DetailStack {
    val state = rememberSaveable(key) { mutableStateOf("") }
    return DetailStack(state)
}

/**
 * List on the left, details on the right. [listWidth] null = both halves equal.
 */
@Composable
fun ListDetailLayout(
    listWidth: Dp?,
    list: @Composable () -> Unit,
    detail: (@Composable () -> Unit)?,
    emptyText: String
) {
    Row(Modifier.fillMaxSize()) {
        val listModifier = if (listWidth != null) Modifier.width(listWidth).fillMaxHeight() else Modifier.weight(1f).fillMaxHeight()
        Box(listModifier) { list() }
        VerticalDivider()
        Box(Modifier.weight(1f).fillMaxHeight()) {
            if (detail != null) detail()
            else Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(emptyText, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
