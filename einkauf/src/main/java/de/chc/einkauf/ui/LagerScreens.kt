package de.chc.einkauf.ui

import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import de.chc.rechnung.ui.components.OpenPoint
import de.chc.rechnung.ui.components.openPoints
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import de.chc.einkauf.Money
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.Card
import de.chc.rechnung.ui.components.ExtendedFloatingActionButton
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.Switch
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.components.actionButton
import java.math.BigDecimal
import de.chc.verbund.KontorLagerContract as L

/*
 * Lager (Part D of the hand-over): stock per article, movements, keep-stock switch + minimum, correction to a counted
 * quantity, reorder from the preferred source. Kontor books every document itself; this app only shows and corrects.
 * No stocktake list yet (waits for the expert check, F4).
 */

internal val MOVEMENT_LABEL = mapOf(
    "WARENEINGANG" to "Wareneingang", "LIEFERUNG" to "Lieferung", "RECHNUNG" to "Rechnung", "KORREKTUR" to "Korrektur",
)

/** "7 Festmeter" – German decimal comma, no trailing zeros. */
internal fun qty(q: String?, unit: String) = (Money.qtyField(q).ifBlank { "0" } + " " + unit).trim()

/** Signed for the movement list: "+12" / "−5" (typographic minus, reads better than a hyphen). */
internal fun signedQty(q: String, unit: String): String {
    val b = Money.parse(q) ?: BigDecimal.ZERO
    val n = Money.qtyField(b.abs().toPlainString())
    return (if (b.signum() < 0) "−" else "+") + n + " " + unit
}

@Composable
private fun BackBar(title: String, onBack: () -> Unit) =
    TopAppBar(title = { Text(title) }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück") } })

/** Tab „Lager“: articles with stock kept, a calm reorder card when some are below their minimum. */
@Composable
fun LagerList(reload: Int, onOpen: (Long) -> Unit, onAdd: () -> Unit, onReorder: () -> Unit) {
    val app = einkaufApp()
    var stock by remember { mutableStateOf<List<L.Stock>?>(null) }
    /** How many are below their minimum; null = Kontor did not say (never shown as „none“). */
    var reorder by remember { mutableStateOf<Int?>(0) }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(reload) {
        stock = app.source.stock()
        reorder = app.source.reorderSuggestion()?.size
        loaded = true
    }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (loaded && stock == null) item { Hint("Ihr Lagerbestand erscheint hier, sobald Kontor antwortet.") }
            if (stock != null && reorder == null) item { Hint("Ob etwas nachzubestellen ist, sehen Sie, sobald Kontor antwortet.") }
            val below = reorder ?: 0
            if (below > 0) item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (below == 1) "1 Artikel ist unter dem Mindestbestand." else "$below Artikel sind unter dem Mindestbestand.",
                            style = MaterialTheme.typography.bodyMedium)
                        Button(onClick = onReorder, modifier = Modifier.actionButton()) { Text("Nachbestellen") }
                    }
                }
            }
            val list = stock.orEmpty()
            if (loaded && stock != null && list.isEmpty()) item {
                Hint("Noch kein Bestand geführt. Für welche Artikel möchten Sie sehen, wie viel da ist? Tippen Sie auf „Artikel hinzufügen“.")
            }
            items(list, key = { it.productId }) { s -> StockCard(s) { onOpen(s.productId) } }
        }
        ExtendedFloatingActionButton(text = { Text("Artikel hinzufügen") }, icon = { Icon(Icons.Filled.Add, "Artikel hinzufügen") }, onClick = onAdd,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp))
    }
}

@Composable
private fun StockCard(s: L.Stock, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClickLabel = "öffnen", onClick = onClick)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(s.name, style = MaterialTheme.typography.titleMedium)
            Text("Bestand: " + qty(s.quantity, s.unit) + (s.minStock?.let { " · mindestens " + qty(it, s.unit) } ?: ""),
                style = MaterialTheme.typography.bodyMedium)
            if (s.below) Text("Unter dem Mindestbestand", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

/** Choose an article to keep stock for: every article Kontor knows that has no stock kept yet. */
@Composable
fun LagerAddScreen(onBack: () -> Unit, onOpen: (Long) -> Unit) {
    val app = einkaufApp()
    var list by remember { mutableStateOf<List<L.Stock>?>(null) }
    var loaded by remember { mutableStateOf(false) }
    val retries = kontorRetries()
    LaunchedEffect(retries) {
        app.source.stock(all = true)?.let { all -> list = all.filter { !it.tracked } }
        loaded = true
    }
    Scaffold(topBar = { BackBar("Bestand führen für …", onBack) }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (loaded && list == null) item { Hint("Ihre Artikel erscheinen hier, sobald Kontor antwortet.") }
            if (list?.isEmpty() == true) item { Hint("Sie führen schon für alle Artikel einen Bestand.") }
            items(list.orEmpty(), key = { it.productId }) { s ->
                Card(Modifier.fillMaxWidth().clickable(onClickLabel = "öffnen") { onOpen(s.productId) }) {
                    Text(s.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(16.dp))
                }
            }
        }
    }
}

/** One article's stock: switch + minimum, correction, and every movement Kontor booked. */
@Composable
fun StockScreen(productId: Long, reload: Int, onBack: () -> Unit, onCorrect: () -> Unit, onChanged: () -> Unit) {
    val app = einkaufApp()
    var stock by remember { mutableStateOf<L.Stock?>(null) }
    var movements by remember { mutableStateOf<List<L.Movement>?>(null) }
    var gone by remember { mutableStateOf(false) }
    var tracked by rememberSaveable { mutableStateOf(false) }
    var min by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }
    /** Changed by hand and not saved yet: a new read from Kontor must not overwrite it. */
    var edited by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(productId, reload) {
        app.source.stock(all = true)?.let { all ->
            stock = all.firstOrNull { it.productId == productId }
            gone = stock == null
        }
        stock?.let { if (!edited) { tracked = it.tracked; min = Money.qtyField(it.minStock) } }
        app.source.movements(productId)?.let { movements = it }
        loaded = true
    }
    val s = stock
    val minWire = Money.wireQty(Money.parse(min))
    val changed = s != null && (tracked != s.tracked || (tracked && minWire != Money.wireQty(Money.parse(s.minStock))))
    LaunchedEffect(saving) {
        if (!saving) return@LaunchedEffect
        val a = app.source.setTracked(L.Tracking(productId, tracked, if (tracked) minWire else s?.minStock))
        saving = false
        if (a.ok) { edited = false; stock = a.value; onChanged() } else error = a.error
    }
    Scaffold(topBar = { BackBar(s?.name ?: "Bestand", onBack) }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (s == null) {
                if (loaded) item { Hint(if (gone) "Dieser Artikel ist in Kontor gerade nicht zu finden." else "Der Bestand erscheint hier, sobald Kontor antwortet.") }
                return@LazyColumn
            }
            if (s.tracked) item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(qty(s.quantity, s.unit), style = MaterialTheme.typography.headlineSmall)
                    s.trackedSince?.let { Text("Bestand geführt seit ${deDate(it)}", style = MaterialTheme.typography.bodySmall) }
                    if (s.below) Text("Unter dem Mindestbestand", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
            }
            item {
                Row(Modifier.fillMaxWidth().toggleable(tracked, role = Role.Switch) { tracked = it; edited = true }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Bestand führen", style = MaterialTheme.typography.bodyLarge)
                        Text(if (s.tracked) "Kontor zählt Wareneingänge, Lieferungen und Rechnungen mit."
                            else "Ab heute zählt Kontor Wareneingänge, Lieferungen und Rechnungen mit. Ihren jetzigen Bestand geben Sie danach einmal an.",
                            style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(tracked, null)
                }
            }
            if (tracked) item { Field("Mindestbestand (${s.unit}, freiwillig)", min, number = true) { min = it; edited = true } }
            error?.let { item { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) } }
            if (changed) item { Button(onClick = { error = null; saving = true }, enabled = !saving, modifier = Modifier.actionButton()) { Text("Übernehmen") } }
            if (s.tracked) {
                item { OutlinedButton(onClick = onCorrect, modifier = Modifier.actionButton()) { Text("Bestand korrigieren") } }
                item { Section("Bewegungen") }
                val booked = movements
                if (booked == null) item { Hint("Die Bewegungen erscheinen hier, sobald Kontor antwortet.") }
                else if (booked.isEmpty()) item { Hint("Noch keine Bewegungen.") }
                items(booked.orEmpty(), key = { it.id }) { m -> MovementRow(m, s.unit) }
            }
        }
    }
}

@Composable
private fun MovementRow(m: L.Movement, unit: String) {
    val title = m.documentLabel.ifBlank { MOVEMENT_LABEL[m.kind] ?: m.kind }
    val quantity = signedQty(m.quantity, unit)
    SideBySide(Side(title, MaterialTheme.typography.bodyMedium), Side(quantity, MaterialTheme.typography.bodyMedium, whole = true),
        secondWeight = 0f, gap = 0.dp, align = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
        Column {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(listOf(deDate(m.date), if (m.documentLabel.isNotBlank()) MOVEMENT_LABEL[m.kind] else null, m.note.ifBlank { null })
                .filterNotNull().filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
        }
        Text(quantity, style = MaterialTheme.typography.bodyMedium)
    }
}

/** „Bestand korrigieren“: the user enters what is really there; Kontor books the difference with the reason. */
@Composable
fun CorrectStockScreen(productId: Long, onBack: () -> Unit, onSaved: () -> Unit) {
    val app = einkaufApp()
    var stock by remember { mutableStateOf<L.Stock?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var counted by rememberSaveable { mutableStateOf("") }
    // Kontor keeps a reason with every correction; „Gezählt“ is the usual one, so it is already filled in.
    var note by rememberSaveable { mutableStateOf("Gezählt") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val retries = kontorRetries()
    LaunchedEffect(productId, retries) {
        app.source.stock(all = true)?.let { all -> stock = all.firstOrNull { it.productId == productId } }
        loaded = true
    }
    LaunchedEffect(saving) {
        if (!saving) return@LaunchedEffect
        val a = app.source.correct(L.Correction(productId, Money.wireQty(Money.parse(counted)) ?: "0", note.trim()))
        saving = false
        if (a.ok) onSaved() else error = a.error
    }
    val s = stock
    val countedFocus = remember { FocusRequester() }
    val noteFocus = remember { FocusRequester() }
    FormScreen("Bestand korrigieren", onBack, saveEnabled = s != null && !saving,
        onSave = { error = null; saving = true }, error = error,
        open = openPoints((Money.parse(counted) == null) to OpenPoint("Tatsächlich vorhanden", countedFocus), note.isBlank() to OpenPoint("Grund", noteFocus))) {
        if (s == null && loaded) Hint("Der Bestand erscheint hier, sobald Kontor antwortet.")
        if (s != null) {
            Text(s.name, style = MaterialTheme.typography.titleMedium)
            Text("Laut Kontor: " + qty(s.quantity, s.unit), style = MaterialTheme.typography.bodyMedium)
            Field("Tatsächlich vorhanden (${s.unit})", counted, Modifier.fillMaxWidth().focusRequester(countedFocus), number = true) { counted = it }
            Field("Grund * (z. B. gezählt, Bruch, Schwund)", note, Modifier.fillMaxWidth().focusRequester(noteFocus)) { note = it }
            Money.parse(counted)?.let { c ->
                val diff = c - (Money.parse(s.quantity) ?: BigDecimal.ZERO)
                if (diff.signum() != 0) Text("Kontor bucht " + signedQty(diff.toPlainString(), s.unit) + " als Korrektur.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** Reorder: what is below the minimum, grouped by the preferred source's supplier – one new order per supplier. */
@Composable
fun ReorderScreen(reload: Int, onBack: () -> Unit, onOrder: (Long) -> Unit, onOpenArticle: (Long) -> Unit) {
    val app = einkaufApp()
    var lines by remember { mutableStateOf<List<L.ReorderLine>?>(null) }
    var suppliers by remember { mutableStateOf<Map<Long, String>>(emptyMap()) }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(reload) {
        lines = app.source.reorderSuggestion()
        app.source.suppliers()?.let { s -> suppliers = s.associate { it.id to it.name } }
        loaded = true
    }
    Scaffold(topBar = { BackBar("Nachbestellen", onBack) }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (loaded && lines == null) item { Hint("Was nachzubestellen ist, erscheint hier, sobald Kontor antwortet.") }
            if (lines?.isEmpty() == true) item { Hint("Alles da – kein Artikel ist unter dem Mindestbestand.") }
            val groups = lines.orEmpty().groupBy { it.supplierId }
            groups.filterKeys { it != null }.forEach { (supplierId, group) ->
                item(key = "s$supplierId") {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(suppliers[supplierId] ?: "Lieferant", style = MaterialTheme.typography.titleMedium)
                            group.forEach { l -> Text("${l.name}: fehlen ${qty(l.missing, l.unit)}" + orderHint(l), style = MaterialTheme.typography.bodyMedium) }
                            Button(onClick = { onOrder(supplierId!!) }, modifier = Modifier.actionButton()) { Text("Bestellung anlegen") }
                        }
                    }
                }
            }
            groups[null]?.let { group ->
                item { Section("Ohne Bezugsquelle") }
                item { Text("Legen Sie im Artikel eine Bezugsquelle an, dann schlägt die App Lieferant und Menge vor.", style = MaterialTheme.typography.bodySmall) }
                items(group, key = { "n" + it.productId }) { l ->
                    Card(Modifier.fillMaxWidth().clickable(onClickLabel = "öffnen") { onOpenArticle(l.productId) }) {
                        Text("${l.name}: fehlen ${qty(l.missing, l.unit)}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
                    }
                }
            }
        }
    }
}

/** " → 3 Kanister" when the source sells in packs different from the article's unit. */
private fun orderHint(l: L.ReorderLine): String {
    val packs = l.packs ?: return ""
    val unit = l.packUnit.ifBlank { l.unit }
    return if (unit == l.unit && Money.parse(l.packQuantity)?.compareTo(BigDecimal.ONE) == 0) "" else " → ${Money.qtyField(packs)} $unit"
}
