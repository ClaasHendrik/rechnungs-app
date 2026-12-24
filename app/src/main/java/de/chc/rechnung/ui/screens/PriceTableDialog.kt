package de.chc.rechnung.ui.screens

import de.chc.rechnung.ui.components.AlertDialog
import de.chc.rechnung.ui.components.OutlinedTextField
import de.chc.rechnung.ui.components.SelectField
import de.chc.rechnung.ui.components.TextButton
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import de.chc.rechnung.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.chc.rechnung.data.AttributeCategory
import de.chc.rechnung.data.PriceMatrixGroup
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.data.UnitEntity
import de.chc.rechnung.domain.PriceTables
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Create a price table, or edit name/unit/tax rate of an existing one (0.8.0). With [prefill] a new
 * table starts from an existing one's name, unit and tax rate ("Neue Tabelle aus dieser"); the
 * characteristics are chosen anew, since each one belongs to only one table.
 */
@Composable
fun PriceTableDialog(existing: PriceMatrixGroup? = null, prefill: PriceMatrixGroup? = null, onDismiss: () -> Unit, onDone: () -> Unit) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    val units by app.database.unitDao().observeAll().collectAsState(initial = emptyList())
    val settings by app.settingsRepository.settingsFlow.collectAsState(initial = null)
    val base = existing ?: prefill
    var name by remember { mutableStateOf(existing?.name ?: prefill?.let { it.name + " (neu)" } ?: "") }
    var unitId by remember { mutableLongStateOf(base?.unitId ?: 0L) }
    var tax by remember { mutableStateOf(base?.defaultTaxRate ?: TaxRateType.STANDARD) }
    var available by remember { mutableStateOf<List<AttributeCategory>>(emptyList()) }
    val chosen = remember { mutableStateListOf<Long?>(null, null, null) }
    var newCategory by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    LaunchedEffect(refresh) { available = PriceTables.availableCategories(app.database, existing?.id) }
    LaunchedEffect(units) { if (unitId == 0L) unitId = (units.firstOrNull { it.label == "Stück" } ?: units.firstOrNull())?.id ?: 0L }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing != null) "Preistabelle bearbeiten" else "Neue Preistabelle") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Eine Preistabelle bildet aus 1 bis 3 Merkmalen alle Kombinationen – z. B. Sorte × Größe. Jede Kombination wird ein Artikel, Sie tragen nur noch den Preis ein.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(value = name, onValueChange = { name = it; problem = null }, label = { Text("Name der Tabelle") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                SelectField(
                    label = "Einheit", options = units, selected = units.firstOrNull { it.id == unitId },
                    optionLabel = { u: UnitEntity? -> u?.label ?: "" }, onSelect = { u -> if (u != null) unitId = u.id }, modifier = Modifier.fillMaxWidth()
                )
                if (settings?.isKleinunternehmer == false) SelectField(
                    label = "Steuersatz", options = TaxRateType.values().toList(), selected = tax,
                    optionLabel = { it.label }, onSelect = { tax = it }, modifier = Modifier.fillMaxWidth()
                )
                if (existing == null) {
                    Text("Merkmale (1 bis 3)", style = MaterialTheme.typography.titleSmall)
                    for (i in 0..2) {
                        val others = chosen.filterIndexed { j, v -> j != i && v != null }.toSet()
                        val opts = listOf<AttributeCategory?>(null) + available.filter { it.id !in others }
                        SelectField(
                            label = listOf("1. Merkmal (Karten)", "2. Merkmal (Zeilen)", "3. Merkmal (Spalten)")[i],
                            options = opts, selected = opts.firstOrNull { it?.id == chosen[i] },
                            optionLabel = { c -> c?.name ?: "– keins –" }, onSelect = { c -> chosen[i] = c?.id; problem = null },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = newCategory, onValueChange = { newCategory = it }, label = { Text("Neues Merkmal, z. B. Größe") }, singleLine = true, modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            scope.launch {
                                runCatching { PriceTables.newCategory(app.database, newCategory) }
                                    .onSuccess { c -> newCategory = ""; refresh++; val free = chosen.indexOfFirst { it == null }; if (free >= 0) chosen[free] = c.id }
                                    .onFailure { problem = de.chc.rechnung.ui.components.ownReason(it) ?: "Nicht angelegt. Bitte versuchen Sie es noch einmal." }
                            }
                        }) { Text("Anlegen") }
                    }
                    Text(
                        "Die Einträge eines Merkmals (z. B. Buche, Eiche) pflegen Sie danach unter Artikel & Leistungen → Merkmale. Ein Merkmal gehört immer nur zu einer Preistabelle.",
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    Text(
                        "Die Merkmale einer Tabelle lassen sich nicht nachträglich ändern, damit keine Preise verloren gehen. Dafür: „Neue Tabelle aus dieser“ und danach die alte löschen.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                problem?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                scope.launch {
                    runCatching {
                        if (existing != null) PriceTables.update(app.database, existing, name, unitId, tax)
                        else PriceTables.create(app.database, name, unitId, tax, chosen.filterNotNull())
                    }.onSuccess { onDone() }.onFailure { problem = de.chc.rechnung.ui.components.ownReason(it) ?: "Nicht gespeichert. Bitte versuchen Sie es noch einmal." }
                }
            }) { Text(if (existing != null) "Speichern" else "Anlegen") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } }
    )
}
