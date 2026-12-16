package de.chc.rechnung.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import de.chc.rechnung.ui.input.OnShortcut
import de.chc.rechnung.ui.input.Shortcut

/** An extra entry at the top of a [SelectField] list, e.g. "+ Neuer Kunde". */
class SelectAction(val label: String, val onClick: () -> Unit)

/**
 * Selection field (drop-down) that works fully with the keyboard (D31):
 *
 * - Enter (or Space) opens the list, ↑ ↓ move the highlight,
 *   Enter takes the highlighted entry and **stays in the field**,
 * - only ↓ / Tab (list closed) go on to the next field, ↑ / Shift+Tab back,
 * - typing a letter jumps to the next entry starting with it,
 * - Esc closes the list without changing anything.
 *
 * Touch works as before: tap the field, tap an entry.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> SelectField(
    label: String,
    options: List<T>,
    selected: T?,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    placeholder: String = "Bitte wählen",
    action: SelectAction? = null,
    emptyText: String? = null,
    optionDescription: ((T) -> String?)? = null,
    supportingText: String? = null,
    isError: Boolean = false
) {
    val focus = LocalFocusManager.current
    var expanded by remember { mutableStateOf(false) }
    // Entry index in the open list: -1 = the action (if any), 0.. = options.
    var highlight by remember { mutableIntStateOf(0) }
    val first = if (action != null) -1 else 0
    // Closing the list can drop the keyboard focus; after a keyboard choice it is put back here.
    val fieldFocus = remember { FocusRequester() }
    var refocus by remember { mutableIntStateOf(0) }
    LaunchedEffect(refocus) {
        if (refocus > 0) { kotlinx.coroutines.delay(30); runCatching { fieldFocus.requestFocus() } }
    }
    val last = options.lastIndex

    fun open() {
        if (!enabled) return
        highlight = options.indexOf(selected).takeIf { it >= 0 } ?: if (options.isEmpty()) first else 0
        expanded = true
    }
    fun choose(index: Int) {
        expanded = false
        if (index == -1) action?.onClick?.invoke() else options.getOrNull(index)?.let(onSelect)
    }
    fun jumpTo(ch: Char) {
        if (options.isEmpty()) return
        val start = if (expanded) highlight + 1 else 0
        val order = (start..last) + (0 until start.coerceAtMost(options.size))
        order.firstOrNull { optionLabel(options[it]).trim().startsWith(ch, ignoreCase = true) }?.let {
            highlight = it
            if (!expanded) expanded = true
        }
    }

    OnShortcut(Shortcut.ESCAPE, enabled = expanded) { expanded = false; refocus++ }

    ExposedDropdownMenuBox(expanded = expanded && enabled, onExpandedChange = { if (enabled) { if (it) open() else expanded = false } }, modifier = modifier) {
        androidx.compose.material3.OutlinedTextField(
            value = selected?.let(optionLabel) ?: placeholder,
            onValueChange = {}, readOnly = true, enabled = enabled, singleLine = true,
            label = { Text(label) },
            isError = isError,
            supportingText = supportingText?.let { { Text(it) } },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                // Non-focusable list: the keys stay with this field (handled below).
                .menuAnchor(MenuAnchorType.PrimaryEditable, enabled)
                .focusRequester(fieldFocus)
                .fillMaxWidth()
                .onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown || !enabled) return@onPreviewKeyEvent false
                    val enter = e.key == Key.Enter || e.key == Key.NumPadEnter
                    if (!expanded) when {
                        enter || e.key == Key.Spacebar -> { open(); true }
                        e.key == Key.Tab -> { focus.moveFocus(if (e.isShiftPressed) FocusDirection.Previous else FocusDirection.Next); true }
                        e.key == Key.DirectionDown -> { focus.moveFocus(FocusDirection.Next); true }
                        e.key == Key.DirectionUp -> { focus.moveFocus(FocusDirection.Previous); true }
                        else -> {
                            val ch = e.utf16CodePoint.toChar()
                            if (ch.isLetterOrDigit()) { jumpTo(ch); true } else false
                        }
                    } else when {
                        enter -> { choose(highlight); refocus++; true }
                        e.key == Key.DirectionDown -> { highlight = (highlight + 1).coerceAtMost(maxOf(last, first)); true }
                        e.key == Key.DirectionUp -> { highlight = (highlight - 1).coerceAtLeast(first); true }
                        e.key == Key.Tab -> { expanded = false; focus.moveFocus(if (e.isShiftPressed) FocusDirection.Previous else FocusDirection.Next); true }
                        else -> {
                            val ch = e.utf16CodePoint.toChar()
                            if (ch.isLetterOrDigit()) { jumpTo(ch); true } else false
                        }
                    }
                }
        )
        ExposedDropdownMenu(expanded = expanded && enabled, onDismissRequest = { expanded = false }) {
            if (action != null) {
                MenuEntry(highlighted = highlight == -1, onClick = { choose(-1) }) {
                    Text(action.label, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
                if (options.isNotEmpty()) HorizontalDivider()
            }
            if (options.isEmpty() && emptyText != null) {
                DropdownMenuItem(text = { Text(emptyText) }, onClick = {}, enabled = false)
            }
            options.forEachIndexed { i, option ->
                val description = optionDescription?.invoke(option)
                // 724 (tester): options with a description were hard to tell apart - title in bold,
                // a little air around each entry and a divider between them.
                if (optionDescription != null && i > 0) HorizontalDivider()
                MenuEntry(highlighted = highlight == i, onClick = { choose(i) }) {
                    if (description.isNullOrBlank()) {
                        Text(optionLabel(option), fontWeight = if (option == selected) FontWeight.Bold else FontWeight.Normal)
                    } else Column(Modifier.padding(vertical = 6.dp)) {
                        Text(optionLabel(option), fontWeight = FontWeight.Bold)
                        Text(description, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MenuEntry(highlighted: Boolean, onClick: () -> Unit, text: @Composable () -> Unit) {
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(highlighted) { if (highlighted) runCatching { requester.bringIntoView() } }
    DropdownMenuItem(
        text = text,
        onClick = onClick,
        modifier = Modifier
            .bringIntoViewRequester(requester)
            .then(if (highlighted) Modifier.background(MaterialTheme.colorScheme.primaryContainer) else Modifier)
    )
}
