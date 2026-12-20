package de.chc.rechnung.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.Text
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.verbund.KontorKontakteHandlers
import de.chc.verbund.KontorKontakteContract as K
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Claas 20.12.2026: while a NEW customer is typed, the record matching quietly looks for one that may already exist.
 * Only a hint – saving is never blocked; „Nein, ist neu“ hides it for this form.
 */
@Composable
internal fun DuplicateHint(app: RechnungApp, form: CustomerForm, onOpen: (Long) -> Unit, pauseMs: Long = 600) {
    var dismissed by remember { mutableStateOf(false) }
    var hits by remember { mutableStateOf<List<K.Candidate>>(emptyList()) }
    val query = K.Query(
        name = form.name.trim(), street = form.street.trim(), houseNumber = form.houseNumber.trim(), postalCode = form.postalCode.trim(),
        city = form.city.trim(), phone = form.phone.trim(), email = form.email.trim(), vatId = form.vatId.trim(), iban = form.iban.trim(),
    )
    LaunchedEffect(query, dismissed) {
        if (dismissed) return@LaunchedEffect
        val enough = query.name.length >= 3 || query.email.isNotBlank() || query.vatId.isNotBlank() || query.iban.length >= 15
        if (!enough) { hits = emptyList(); return@LaunchedEffect }
        delay(pauseMs) // typing: ask once the user pauses
        hits = withContext(Dispatchers.IO) { runCatching { KontorKontakteHandlers.match(app, query) }.getOrDefault(emptyList()) }
    }
    if (dismissed || hits.isEmpty()) return
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(if (hits.size == 1) "Gibt es diesen Kontakt vielleicht schon?" else "Gibt es einen dieser Kontakte vielleicht schon?",
                style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
            hits.forEach { c ->
                Column(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    Text(listOfNotNull(c.name, c.number.ifBlank { null }?.let { "Nr. $it" }).joinToString(" · "), style = MaterialTheme.typography.bodyLarge)
                    if (c.address.isNotBlank()) Text(c.address, style = MaterialTheme.typography.bodySmall)
                    Text(c.reasons.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = { onOpen(c.id) }) { Text("Ansehen") }
                }
            }
            TextButton(onClick = { dismissed = true }) { Text("Nein, ist neu") }
        }
    }
}
