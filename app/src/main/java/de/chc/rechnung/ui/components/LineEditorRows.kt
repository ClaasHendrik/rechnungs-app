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
import androidx.compose.ui.platform.LocalFocusManager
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
 * Where a position just added lands: its card comes into view and takes the cursor away from the field typed in last. Without this
 * typing on changed the amount of another position (TF 09).
 */
class NewPosition {
    /** From the catalogue: the amount, its 1 selected so that typing overwrites it. „Frei“: the empty description. [NONE]: complete already. */
    enum class Cursor { AMOUNT, DESCRIPTION, NONE }
    private var key by mutableStateOf<Long?>(null)
    private var cursor = Cursor.AMOUNT
    fun added(uiKey: Long, cursor: Cursor) { this.cursor = cursor; key = uiKey }
    fun cursorOf(uiKey: Long): Cursor? = if (key == uiKey) cursor else null
    fun arrived(uiKey: Long) { if (key == uiKey) key = null }
}

/** What [NewPosition] needs to reach a position: these go to its card, its „Beschreibung“ and its „Menge“. */
class PositionPlace(val card: Modifier, val description: Modifier, val amount: Modifier)

/**
 * Used inside key(uiKey), so that the cursor stays with its position when another one goes or comes back. The key goes directly
 * into the loop: inside an if there, every card after the removed one is built anew and the cursor is lost.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun rememberPositionPlace(uiKey: Long, newPosition: NewPosition): PositionPlace {
    val card = remember { BringIntoViewRequester() }
    val description = remember { FocusRequester() }
    val amount = remember { FocusRequester() }
    val descriptionView = remember { BringIntoViewRequester() }
    val amountView = remember { BringIntoViewRequester() }
    val window = LocalWindowInfo.current
    val focus = LocalFocusManager.current
    newPosition.cursorOf(uiKey)?.let { cursor ->
        LaunchedEffect(Unit) {
            // The list of articles closes first: when its window goes, the page gets back the field it had before.
            withTimeoutOrNull(500) { snapshotFlow { window.isWindowFocused }.first { it } }
            withFrameNanos { }
            when (cursor) {
                // A number field selects its content on entry.
                NewPosition.Cursor.AMOUNT -> runCatching { amount.requestFocus() }
                NewPosition.Cursor.DESCRIPTION -> runCatching { description.requestFocus() }
                NewPosition.Cursor.NONE -> focus.clearFocus()
            }
            card.bringIntoView()
            // With large type the card is taller than the page; the field counts then.
            (if (cursor == NewPosition.Cursor.AMOUNT) amountView else descriptionView).bringIntoView()
            newPosition.arrived(uiKey)
        }
    }
    return remember {
        PositionPlace(
            Modifier.bringIntoViewRequester(card),
            Modifier.bringIntoViewRequester(descriptionView).focusRequester(description),
            Modifier.bringIntoViewRequester(amountView).focusRequester(amount)
        )
    }
}

/** The field „Menge“ of a position. */
@Composable
fun QuantityField(quantity: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    OutlinedTextField(
        value = quantity, onValueChange = onChange,
        label = { Text("Menge") }, enabled = enabled,
        isError = quantity.isNotBlank() && Amounts.parse(quantity) == null,
        supportingText = (absurdHint(quantity, "Die Menge") ?: Amounts.recognisedHint(quantity, asEuro = false))?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier
    )
}
