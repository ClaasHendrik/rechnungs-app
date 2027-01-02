package de.chc.scanner.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.chc.verbund.KontorMark
import de.chc.scanner.core.Matching
import de.chc.verbund.KontorKontakteContract as K
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * „Passt zu …“ (M #48.2, Claas 20.12.2026): the best 1–3 Kontor contacts for what was scanned, with plain reasons.
 * Nothing happens by itself: the user picks one („Das ist es“), then ticks what to take over („Ergänzen“). For a
 * different address Kontor asks every time whether it has changed or is an additional one (Claas). Without Kontor the
 * card is not shown.
 */
@Composable
fun MatchCard(query: K.Query, matching: Matching, chosenId: Long?, onChoose: (Long?) -> Unit) {
    var candidates by remember { mutableStateOf<List<K.Candidate>?>(null) }
    var dismissed by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf<String?>(null) }
    // Kontor restored a backup: the chosen contact's number may now be another's. Nothing was written; choose again.
    var chooseAgain by remember { mutableStateOf(false) }
    val stale by KontorMark.stale.collectAsState()
    LaunchedEffect(stale) {
        if (!stale) return@LaunchedEffect
        // One call per action here, nothing reads and then writes: served again at once.
        KontorMark.startAnew(); KontorMark.confirm()
        if (chosenId != null) chooseAgain = true
        candidates = null; dismissed = false; done = null
        onChoose(null)
    }
    val restarts by KontorMark.restarts.collectAsState()
    if (chooseAgain && chosenId == null) Text("In Kontor wurde eine Sicherung wiederhergestellt. Bitte wählen Sie den Kontakt neu aus.",
        style = MaterialTheme.typography.bodyMedium)
    LaunchedEffect(query, restarts) {
        delay(400) // typing: ask once the user pauses
        candidates = withContext(Dispatchers.IO) { runCatching { matching.match(query) }.getOrNull() }
    }
    val list = candidates ?: return
    if (dismissed || list.isEmpty()) return
    val chosen = list.firstOrNull { it.id == chosenId }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (chosen == null) {
                Text(if (list.size == 1) "Passt vielleicht zu diesem Kontakt in Kontor" else "Passt vielleicht zu einem dieser Kontakte in Kontor",
                    style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
                list.forEach { c ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(listOfNotNull(c.name, c.number.ifBlank { null }?.let { "Nr. $it" }).joinToString(" · "), style = MaterialTheme.typography.bodyLarge)
                        if (c.address.isNotBlank()) Text(c.address, style = MaterialTheme.typography.bodySmall)
                        Text(c.reasons.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedButton(onClick = { onChoose(c.id) }) { Text("Das ist es") }
                    }
                }
                TextButton(onClick = { dismissed = true; onChoose(null) }) { Text("Keiner davon") }
            } else Chosen(chosen, query, matching, done, onDone = { done = it }, onUndo = { onChoose(null) })
        }
    }
}

@Composable
private fun Chosen(c: K.Candidate, q: K.Query, matching: Matching, done: String?, onDone: (String) -> Unit, onUndo: () -> Unit) {
    val scope = rememberCoroutineScope()
    Text("Zugeordnet: ${c.name}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
    Text("Kontor übernimmt den Scan für diesen Kontakt.", style = MaterialTheme.typography.bodySmall)
    if (done != null) { Text(done, style = MaterialTheme.typography.bodyMedium); return }
    val diffs = c.differences
    val ticked = remember(c.id) { mutableStateOf(diffs.filter { it.field != "ADDRESS" && it.saved.isBlank() }.map { it.field }.toSet()) }
    /** For a different address: CHANGED · ADDITIONAL · NONE – the user decides every time (Claas). */
    var addressMode by remember(c.id) { mutableStateOf("NONE") }
    var error by remember { mutableStateOf<String?>(null) }
    if (diffs.isNotEmpty()) {
        Text("Im Scan steht etwas anderes als in Kontor:", style = MaterialTheme.typography.bodyMedium)
        diffs.forEach { d ->
            if (d.field == "ADDRESS") {
                Text("Adresse in Kontor: ${d.saved.ifBlank { "–" }}\nIm Scan: ${d.scanned}", style = MaterialTheme.typography.bodySmall)
                listOf("CHANGED" to "Adresse hat sich geändert", "ADDITIONAL" to "Zusätzliche Adresse", "NONE" to "Adresse nicht übernehmen").forEach { (m, label) ->
                    Row(Modifier.fillMaxWidth().selectable(addressMode == m, role = Role.RadioButton) { addressMode = m }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(addressMode == m, null); Text(label, Modifier.padding(start = 8.dp))
                    }
                }
            } else {
                val on = d.field in ticked.value
                Row(Modifier.fillMaxWidth().toggleable(on, role = Role.Checkbox) { ticked.value = if (it) ticked.value + d.field else ticked.value - d.field },
                    verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(on, null)
                    Text("${d.label}: ${d.scanned}" + if (d.saved.isBlank()) " (fehlt in Kontor)" else " (in Kontor: ${d.saved})",
                        Modifier.padding(start = 8.dp), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        val anything = ticked.value.isNotEmpty() || addressMode != "NONE"
        Button(enabled = anything, onClick = {
            fun v(f: String) = diffs.firstOrNull { it.field == f && f in ticked.value }?.scanned
            scope.launch {
                // The address goes as the form has it; Kontor splits street and house number itself.
                val s = K.Supplement(c.id, addressMode, q.street, q.houseNumber, q.postalCode, q.city,
                    phone = v("PHONE"), email = v("EMAIL"), vatId = v("VAT_ID"), iban = v("IBAN"))
                val r = withContext(Dispatchers.IO) { matching.supplement(s) }
                if (r.ok) onDone("In Kontor ergänzt.") else error = r.error
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("In Kontor ergänzen") }
    }
    TextButton(onClick = onUndo) { Text("Doch nicht zuordnen") }
}
