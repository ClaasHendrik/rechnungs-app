package de.chc.rechnung.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.chc.rechnung.domain.Amounts
import de.chc.rechnung.ui.screens.absurdHint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** Heading above the line items of the invoice, offer and order editors, with „Aus Katalog“ and „Frei“. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PositionsHeader(canAdd: Boolean, hasCatalog: Boolean, onFromCatalog: () -> Unit, onFree: () -> Unit) {
    // Wraps: with large text the buttons move below the heading, and below each other, instead of losing „Frei“.
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Positionen", modifier = Modifier.align(Alignment.CenterVertically), fontWeight = FontWeight.Bold)
        if (canAdd) {
            FlowRow {
                if (hasCatalog) {
                    TextButton(onClick = onFromCatalog) {
                        Icon(Icons.Filled.Add, contentDescription = null); Spacer(Modifier.width(4.dp)); Text("Aus Katalog")
                    }
                }
                TextButton(onClick = onFree, contentPadding = PaddingValues(start = 12.dp, end = 0.dp, top = 8.dp, bottom = 8.dp)) {
                    Icon(Icons.Filled.Add, contentDescription = null); Spacer(Modifier.width(4.dp)); Text("Frei")
                }
            }
        }
    }
}

/** A line item's chosen „Merkmale“ in one sentence, with the button that opens and closes their editor. */
@Composable
fun AttributeSummaryRow(summary: String, editing: Boolean, canEdit: Boolean, onToggle: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(
            summary.ifBlank { "Keine Merkmale gewählt" },
            // The button is measured first; a long summary wraps beside it.
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary
        )
        if (canEdit) {
            TextButton(onClick = onToggle, contentPadding = PaddingValues(start = 12.dp, end = 0.dp, top = 8.dp, bottom = 8.dp)) {
                Text(if (editing) "Fertig" else "Merkmale")
            }
        }
    }
}

/**
 * Where a position from the catalogue lands: its card comes into view and its amount gets the cursor with the 1 selected, so that
 * typing overwrites it. Without this the page went back to the field typed in last, the amount of another position (TF 09).
 */
class NewPosition {
    private var key by mutableStateOf<Long?>(null)
    fun added(uiKey: Long) { key = uiKey }
    fun isNew(uiKey: Long) = key == uiKey
    fun arrived(uiKey: Long) { if (key == uiKey) key = null }
}

/** The field „Menge“ of a position. [new]: just added, see [NewPosition]; then [card] is shown first and [onArrived] is called once. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun QuantityField(quantity: String, onChange: (String) -> Unit, new: Boolean, card: BringIntoViewRequester, onArrived: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val focus = remember { FocusRequester() }
    val field = remember { BringIntoViewRequester() }
    val window = LocalWindowInfo.current
    if (new) LaunchedEffect(Unit) {
        // The list of articles closes first: when its window goes, the page gets back the field it had before.
        withTimeoutOrNull(500) { snapshotFlow { window.isWindowFocused }.first { it } }
        withFrameNanos { }
        // A number field selects its content on entry.
        runCatching { focus.requestFocus() }
        card.bringIntoView()
        // With large type the card is taller than the page; the amount counts then.
        field.bringIntoView()
        onArrived()
    }
    OutlinedTextField(
        value = quantity, onValueChange = onChange,
        label = { Text("Menge") }, enabled = enabled,
        isError = quantity.isNotBlank() && Amounts.parse(quantity) == null,
        supportingText = (absurdHint(quantity, "Die Menge") ?: Amounts.recognisedHint(quantity, asEuro = false))?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier.bringIntoViewRequester(field).focusRequester(focus)
    )
}
