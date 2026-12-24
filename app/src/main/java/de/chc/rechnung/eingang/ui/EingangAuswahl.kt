package de.chc.rechnung.eingang.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import de.chc.rechnung.ui.components.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.chc.rechnung.belege.BelegeEntry
import de.chc.rechnung.eingang.Eingang
import de.chc.rechnung.einvoice.EInvoiceReader

/** [Eingang.erkenne] with the app's readers. 770: a refused e-invoice brings the reader's reason along, an ordinary PDF does not. */
internal fun eingangLesen(uri: android.net.Uri, name: String, bytes: ByteArray): Eingang.Datei {
    var grund: String? = null
    val art = Eingang.erkenne(bytes, name,
        isEInvoice = { b ->
            runCatching { EInvoiceReader.read(b) }
                .onFailure { e -> grund = (e as? EInvoiceReader.NotAnEInvoice)?.takeUnless { it.plainPdf }?.message }.isSuccess
        },
        isCamt = { b -> BelegeEntry.isCamt(b) })
    return Eingang.Datei(uri, name, bytes, art, grund)
}

/**
 * 749 (Z): the one small chooser after a file arrives through „Teilen“ / „Öffnen mit“. The likely target is preselected;
 * nothing happens before „Weiter“, and the target screen shows its own preview before anything is saved.
 */
@Composable
fun EingangAuswahl(datei: Eingang.Datei, belege: Boolean, onDismiss: () -> Unit, onChoose: (Eingang.Ziel) -> Unit) {
    val ziele = remember(datei, belege) { Eingang.ziele(datei.art, belege) }
    var gewaehlt by remember(datei, belege) { mutableStateOf(ziele.firstOrNull()) }
    val name = datei.name.ifBlank { "ohne Namen" }
    if (ziele.isEmpty()) {
        de.chc.rechnung.ui.components.AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Datei übernehmen") },
            text = { Text(listOfNotNull("„$name“", datei.grund, Eingang.keinZiel(datei.art)).joinToString("\n\n")) },
            confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } }
        )
        return
    }
    de.chc.rechnung.ui.components.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Datei übernehmen") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("„$name“", fontWeight = FontWeight.Bold)
                datei.grund?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                Text(Eingang.beschreibung(datei.art) + (if (ziele.size > 1) " Wo soll die Datei hin?" else ""), style = MaterialTheme.typography.bodyMedium)
                Column(Modifier.selectableGroup()) {
                    for (z in ziele) {
                        Row(
                            Modifier.fillMaxWidth()
                                .selectable(selected = gewaehlt == z, onClick = { gewaehlt = z }, role = Role.RadioButton)
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = gewaehlt == z, onClick = null)
                            Column(Modifier.padding(start = 8.dp)) {
                                Text(z.label, style = MaterialTheme.typography.bodyLarge)
                                Text(z.hint, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                Text("Vor dem Speichern sehen Sie alles noch einmal.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { gewaehlt?.let(onChoose) }, enabled = gewaehlt != null) { Text("Weiter") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } }
    )
}
