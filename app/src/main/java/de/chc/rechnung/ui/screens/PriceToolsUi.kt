package de.chc.rechnung.ui.screens

import de.chc.rechnung.ui.components.counted
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import de.chc.rechnung.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.chc.rechnung.data.Product
import de.chc.rechnung.domain.BulkPriceChange
import de.chc.rechnung.domain.CatalogGroups
import de.chc.rechnung.domain.FirewoodVat
import de.chc.rechnung.ui.components.AlertDialog
import de.chc.rechnung.ui.components.FilterChip
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.OutlinedTextField
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale
import de.chc.rechnung.ui.components.Card

private val eur = NumberFormat.getCurrencyInstance(Locale.GERMANY)

/**
 * F14 (0.9.10, option b): shown on "Artikel & Leistungen" to a user who charges VAT while the
 * firewood table or the delivery zones are still at the 7 % preset. Confirm once, or switch to 19 %.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FirewoodVatCard(onDone: () -> Unit) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    var askSwitch by remember { mutableStateOf(false) }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Steuersatz für Brennholz prüfen", fontWeight = FontWeight.Bold)
            Text(
                "Brennholz und die Lieferzonen sind mit 7 % Umsatzsteuer angelegt (ermäßigter Satz). " +
                    "Bitte prüfen Sie, ob das für Ihre Ware gilt – im Zweifel mit Ihrer Steuerberatung.",
                style = MaterialTheme.typography.bodyMedium
            )
            de.chc.rechnung.ui.components.EqualRow {
                de.chc.rechnung.ui.components.Button(onClick = { scope.launch { FirewoodVat.confirmReduced(app); onDone() } }, modifier = Modifier.weight(1f)) { Text("7 % bestätigen") }
                OutlinedButton(onClick = { askSwitch = true }, modifier = Modifier.weight(1f)) { Text("Auf 19 % ändern") }
            }
        }
    }
    if (askSwitch) AlertDialog(
        onDismissRequest = { askSwitch = false },
        title = { Text("Auf 19 % ändern?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) { Text(
                "Die Preistabelle „Brennholz“, alle ihre Einträge und die vier Lieferzonen bekommen 19 %. " +
                    "Ihre Nettopreise bleiben gleich, die Endpreise steigen also. Bei Bedarf passen Sie sie danach mit „Alle Preise ändern“ an.\n\n" +
                    "Bereits geschriebene Rechnungen, Angebote und Aufträge ändern sich nicht."
            ) }
        },
        confirmButton = { TextButton(onClick = { askSwitch = false; scope.launch { FirewoodVat.switchToStandard(app); onDone() } }) { Text("Auf 19 % ändern") } },
        dismissButton = { TextButton(onClick = { askSwitch = false }) { Text("Abbrechen") } }
    )
}

/** F12 (0.9.10): "Alle Preise ändern" with a scope, + % or + € per unit, and a preview old → new. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BulkPriceDialog(
    products: List<Product>,
    tables: List<Pair<Long, String>>,
    tableOf: Map<Long, Long>,
    kleinunternehmer: Boolean,
    onDismiss: () -> Unit
) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    val scopes = remember(products, tables, tableOf) {
        val free = products.filter { it.id !in tableOf }
        buildList {
            add(BulkPriceChange.Scope.All)
            tables.forEach { (id, name) -> if (tableOf.values.contains(id)) add(BulkPriceChange.Scope.Table(id, name)) }
            CatalogGroups.inUse(free).forEach { add(BulkPriceChange.Scope.Group(it)) }
            if (free.any { it.catalogGroup.isBlank() } && size > 1) add(BulkPriceChange.Scope.NoGroup)
        }
    }
    var selected by remember { mutableStateOf<BulkPriceChange.Scope>(BulkPriceChange.Scope.All) }
    var mode by remember { mutableStateOf(BulkPriceChange.Mode.PERCENT) }
    var valueText by remember { mutableStateOf("") }
    var running by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf<String?>(null) }

    val value = remember(valueText) { valueText.trim().replace(".", "").replace(',', '.').toBigDecimalOrNull() }
    val changes = remember(products, selected, mode, value, kleinunternehmer) {
        if (value == null || value.signum() == 0) emptyList()
        else BulkPriceChange.compute(BulkPriceChange.select(products, selected, tableOf), mode, value, kleinunternehmer)
    }
    val effective = changes.count { it.changes }
    // 730 (R9): recurring invoices using a changed product; the user ticks which take over the new price.
    var impacts by remember { mutableStateOf<List<BulkPriceChange.PlanImpact>>(emptyList()) }
    val ticked = remember { mutableStateMapOf<Long, Boolean>() }
    LaunchedEffect(changes) {
        impacts = BulkPriceChange.recurringImpact(app, changes)
        impacts.forEach { if (it.plan.id !in ticked) ticked[it.plan.id] = !it.ownPrice }
    }
    // 773 (A5): only said, nothing is stopped.
    var typed by remember { mutableStateOf(0) }
    LaunchedEffect(changes) { typed = BulkPriceChange.typedButNotSaved(app, changes.map { it.product }) }
    val basis = if (kleinunternehmer) "den Nettopreis" else "den Endpreis inkl. USt."

    AlertDialog(
        onDismissRequest = { if (!running) onDismiss() },
        title = { Text("Alle Preise ändern") },
        text = {
            val d = done
            if (d != null) Text(d)
            else Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Welche Preise?", style = MaterialTheme.typography.labelLarge)
                de.chc.rechnung.ui.components.ChoiceRow(scopes, selected, { it.label }, { selected = it }, maxPerRow = 2)
                de.chc.rechnung.ui.components.ChoiceRow(
                    listOf(BulkPriceChange.Mode.PERCENT, BulkPriceChange.Mode.AMOUNT), mode,
                    { if (it == BulkPriceChange.Mode.PERCENT) "um %" else "um € je Einheit" }, { mode = it }, maxPerRow = 2
                )
                OutlinedTextField(
                    value = valueText, onValueChange = { valueText = it },
                    label = { Text(if (mode == BulkPriceChange.Mode.PERCENT) "Änderung in % (z. B. 5 oder -3)" else "Änderung in € (z. B. 2,50 oder -1)") },
                    supportingText = { Text("Gerechnet auf $basis, auf Cent gerundet.") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                de.chc.rechnung.ui.components.MissingLine(de.chc.rechnung.ui.components.openPoints((done == null && effective == 0) to de.chc.rechnung.ui.components.OpenPoint("eine Änderung, die mindestens einen Preis trifft")))
                if (changes.isNotEmpty()) {
                    Text("Vorschau: $effective von ${changes.size} Preisen ändern sich", style = MaterialTheme.typography.labelLarge)
                    LazyColumn(Modifier.heightIn(max = 260.dp)) {
                        items(changes, key = { it.product.id }) { c ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(c.product.name, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                Text(
                                    if (c.skipped) "${eur.format(c.oldShown)} bleibt" else "${eur.format(c.oldShown)} → ${eur.format(c.newShown)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (c.skipped) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                    if (typed > 0) Text("Bei ${counted(typed, "Artikel", "Artikeln")} haben Sie einen Preis eingegeben und noch nicht gespeichert.", style = MaterialTheme.typography.bodySmall)
                    if (changes.any { it.skipped }) Text(
                        "Preise von 0,00 € (z. B. freie Lieferung) und Preise, die auf 0,00 € oder darunter fallen würden, bleiben unverändert.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (impacts.isNotEmpty()) {
                        Text("Wiederkehrende Rechnungen mit diesen Artikeln", style = MaterialTheme.typography.labelLarge)
                        impacts.forEach { im ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Checkbox(checked = ticked[im.plan.id] == true, onCheckedChange = { ticked[im.plan.id] = it })
                                Column(Modifier.weight(1f)) {
                                    Text(im.plan.name, style = MaterialTheme.typography.bodySmall)
                                    if (im.ownPrice) Text("hat einen eigenen (vereinbarten) Preis", style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        Text("Angehakte übernehmen den neuen Preis für die nächsten Entwürfe.", style = MaterialTheme.typography.bodySmall)
                    }
                    Text("Bereits geschriebene Rechnungen, Angebote und Aufträge ändern sich nicht – jede Position hat ihren eigenen Preis.", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            if (done != null) TextButton(onClick = onDismiss) { Text("Fertig") }
            else TextButton(enabled = effective > 0 && !running, onClick = {
                running = true
                val description = "${selected.label}, " + (if (mode == BulkPriceChange.Mode.PERCENT) "${valueText.trim()} %" else "${valueText.trim()} € je Einheit")
                scope.launch {
                    val chosen = impacts.filter { ticked[it.plan.id] == true }
                    val n = BulkPriceChange.apply(app, changes, description, chosen)
                    done = "Erledigt: ${counted(n, "Preis", "Preise")} geändert." + (if (chosen.isNotEmpty()) " ${counted(chosen.size, "wiederkehrende Rechnung", "wiederkehrende Rechnungen")} angepasst." else "")
                    running = false
                }
            }) { Text(if (effective > 0) counted(effective, "Preis ändern", "Preise ändern") else "Preise ändern") }
        },
        dismissButton = { if (done == null) TextButton(onClick = onDismiss, enabled = !running) { Text("Abbrechen") } }
    )
}
