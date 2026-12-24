package de.chc.rechnung.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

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
