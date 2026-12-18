package de.chc.rechnung.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import java.time.LocalDate

// Moved here from LegalScreens.kt and InvoiceEditorScreen.kt (M #33, 18.12.2026) so other apps of the family
// (Belege) can share them with the UI kit. Unchanged.

/** Small grey info line used next to the places where a responsibility arises. */
@Composable
fun InfoNote(text: String, modifier: Modifier = Modifier, warning: Boolean = false) {
    if (de.chc.rechnung.ui.components.LocalScreenshotMode.current) return
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall,
        color = if (warning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
internal fun DatePickerField(label: String, date: LocalDate, enabled: Boolean, modifier: Modifier = Modifier.halfWidth(), onChange: (LocalDate) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    OutlinedTextField(
        value = date.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")),
        onValueChange = {},
        readOnly = true,
        enabled = enabled,
        label = { Text(label) },
        modifier = modifier,
        trailingIcon = {
            IconButton(onClick = {
                if (!enabled) return@IconButton
                android.app.DatePickerDialog(
                    context,
                    { _, y, m, d -> onChange(LocalDate.of(y, m + 1, d)) },
                    date.year, date.monthValue - 1, date.dayOfMonth
                ).show()
            }, enabled = enabled) { Icon(Icons.Filled.DateRange, contentDescription = "Datum wählen") }
        }
    )
}
