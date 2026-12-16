package de.chc.rechnung.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Level B item 2: internal note on an invoice / offer / order. Never printed, never exported; editable even on
 * finalised documents. [load] reads the stored note, [save] writes it (DAO setInternalNote – stamps follow by trigger).
 */
@Composable
fun InternalNoteCard(key: Any, load: suspend () -> String, save: suspend (String) -> Unit, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    var stored by remember(key) { mutableStateOf<String?>(null) }
    var text by remember(key) { mutableStateOf("") }
    LaunchedEffect(key) { load().let { stored = it; text = it } }
    if (stored == null) return
    de.chc.rechnung.ui.components.AlignedCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Interne Notiz", fontWeight = FontWeight.Bold)
            Text("Nur für Sie – erscheint nie auf dem Dokument, im PDF oder im Export.", style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Notiz") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            if (text.trim() != stored) TextButton(onClick = {
                val v = text.trim()
                scope.launch { save(v); stored = v; text = v }
            }) { Text("Notiz speichern") }
        }
    }
}
