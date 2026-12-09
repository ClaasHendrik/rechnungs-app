package de.chc.rechnung.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * Sort button for list screens (0.8.0): pick the field, then the direction. The same component on
 * every list, so sorting works the same everywhere.
 */
@Composable
fun <T> SortMenu(options: List<T>, selected: T, descending: Boolean, label: (T) -> String, onChange: (T, Boolean) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sortieren: ${label(selected)}") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { o ->
                DropdownMenuItem(
                    text = { Text(label(o)) },
                    leadingIcon = { if (o == selected) Icon(Icons.Filled.Check, contentDescription = null) },
                    onClick = { onChange(o, descending); open = false }
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(if (descending) "Absteigend (größte/neueste zuerst)" else "Aufsteigend (kleinste/älteste zuerst)") },
                leadingIcon = { Icon(if (descending) Icons.Filled.ArrowDownward else Icons.Filled.ArrowUpward, contentDescription = null) },
                onClick = { onChange(selected, !descending); open = false }
            )
        }
    }
}
