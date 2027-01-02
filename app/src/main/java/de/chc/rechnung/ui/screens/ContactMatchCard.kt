package de.chc.rechnung.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.verbund.KontorKontakteHandlers
import de.chc.verbund.KontorKontakteContract as K
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Kontor's own „Passt zu …“ (M #48.2, Claas 20.12.2026: e-invoices use the same matching as the Scanner): the best
 * 1–3 contacts with plain reasons; „Das ist es“, then tick what to take over. Nothing changes by itself.
 */
@Composable
fun ContactMatchCard(
    app: RechnungApp, query: K.Query, title: String = "Absender in Kontor",
    /** Schema 43: a contact the user already confirmed for this record (e.g. `received_invoices.supplierId`). */
    confirmedId: Long? = null,
    /** Called with the confirmed contact id, or null for „Doch nicht zuordnen“. */
    onConfirm: ((Long?) -> Unit)? = null,
) {
    var candidates by remember(query) { mutableStateOf<List<K.Candidate>?>(null) }
    var chosen by remember(query) { mutableStateOf<K.Candidate?>(null) }
    var dismissed by remember(query) { mutableStateOf(false) }
    var message by remember(query) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(query) {
        val found = withContext(Dispatchers.IO) { runCatching { KontorKontakteHandlers.match(app, query) }.getOrDefault(emptyList()) }
        // An earlier confirmation wins, even if the contact no longer scores high enough to be suggested.
        chosen = confirmedId?.let { id -> found.firstOrNull { it.id == id } ?: withContext(Dispatchers.IO) {
            app.database.customerDao().getById(id)?.let { c -> K.Candidate(c.id, c.customerNumber.orEmpty(), c.name) }
        } }
        candidates = if (chosen != null && found.none { it.id == chosen!!.id }) found + chosen!! else found
    }
    val list = candidates ?: return
    if (dismissed || list.isEmpty()) return
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
            val c = chosen
            if (c == null) {
                Text(if (list.size == 1) "Passt vielleicht zu diesem Kontakt:" else "Passt vielleicht zu einem dieser Kontakte:", style = MaterialTheme.typography.bodyMedium)
                list.forEach { x ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(listOfNotNull(x.name, x.number.ifBlank { null }?.let { "Nr. $it" }, x.roleLabel.ifBlank { null }).joinToString(" · "), style = MaterialTheme.typography.bodyLarge)
                        if (x.address.isNotBlank()) Text(x.address, style = MaterialTheme.typography.bodySmall)
                        Text(x.reasons.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedButton(onClick = { chosen = x; onConfirm?.invoke(x.id) }) { Text("Das ist es") }
                    }
                }
                TextButton(onClick = { dismissed = true }) { Text("Keiner davon") }
                return@Column
            }
            Text("Zugeordnet: ${c.name}", style = MaterialTheme.typography.bodyLarge)
            message?.let { Text(it, style = MaterialTheme.typography.bodyMedium); return@Column }
            val diffs = c.differences
            if (diffs.isNotEmpty()) {
                var ticked by remember(c.id) { mutableStateOf(diffs.filter { it.field != "ADDRESS" && it.saved.isBlank() }.map { it.field }.toSet()) }
                /** A different address: the user decides every time (Claas) – changed, additional, or not at all. */
                var addressMode by remember(c.id) { mutableStateOf("NONE") }
                Text("Hier steht etwas anderes als in Kontor:", style = MaterialTheme.typography.bodyMedium)
                diffs.filter { it.field == "ADDRESS" }.forEach { d ->
                    Text("Adresse in Kontor: ${d.saved.ifBlank { "–" }}\nHier: ${d.scanned}", style = MaterialTheme.typography.bodySmall)
                    listOf("CHANGED" to "Adresse hat sich geändert", "ADDITIONAL" to "Zusätzliche Adresse", "NONE" to "Adresse nicht übernehmen").forEach { (m, label) ->
                        Row(Modifier.fillMaxWidth().selectable(addressMode == m, role = Role.RadioButton) { addressMode = m }, verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(addressMode == m, null); Text(label, Modifier.padding(start = 8.dp))
                        }
                    }
                }
                diffs.filter { it.field != "ADDRESS" }.forEach { d ->
                    val on = d.field in ticked
                    Row(Modifier.fillMaxWidth().toggleable(on, role = Role.Checkbox) { ticked = if (it) ticked + d.field else ticked - d.field },
                        verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(on, null)
                        Text("${d.label}: ${d.scanned}" + if (d.saved.isBlank()) " (fehlt in Kontor)" else " (in Kontor: ${d.saved})",
                            Modifier.padding(start = 8.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }
                de.chc.rechnung.ui.components.GreyButton("Im Kontakt ergänzen", de.chc.rechnung.ui.components.openPoints((ticked.isEmpty() && addressMode == "NONE") to de.chc.rechnung.ui.components.OpenPoint("Wählen Sie oben, was übernommen werden soll")), {
                    fun v(f: String) = diffs.firstOrNull { it.field == f && f in ticked }?.scanned
                    scope.launch {
                        val r = withContext(Dispatchers.IO) {
                            KontorKontakteHandlers.supplementAnswer(app, K.Supplement(c.id, addressMode, query.street, query.houseNumber, query.postalCode, query.city,
                                phone = v("PHONE"), email = v("EMAIL"), vatId = v("VAT_ID"), iban = v("IBAN")))
                        }
                        message = if (r.ok) "Im Kontakt ergänzt." else r.error
                    }
                }, Modifier.fillMaxWidth())
            }
            TextButton(onClick = { chosen = null; onConfirm?.invoke(null) }) { Text("Doch nicht zuordnen") }
        }
    }
}
