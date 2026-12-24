package de.chc.einkauf.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.chc.einkauf.Money
import de.chc.einkauf.Splits
import de.chc.rechnung.ui.components.Card
import de.chc.rechnung.ui.components.ChoiceRow
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.SelectField
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.actionButton
import de.chc.verbund.KontorEinkaufContract as C

/**
 * Lieferantenrechnungen (Part E): supplier invoices from Kontor's inbox. Invoices of Einkauf's suppliers that still
 * need a decision come first; invoices of other senders stay with the Belege and are only listed (no question).
 */
@Composable
fun InvoicesList(reload: Int, onOpen: (Long) -> Unit, onChanged: () -> Unit) {
    val app = einkaufApp()
    var list by remember { mutableStateOf<List<C.ReceivedInvoice>?>(emptyList()) }
    var suppliers by remember { mutableStateOf<List<C.Supplier>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var showOthers by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var picked by remember { mutableStateOf<android.net.Uri?>(null) }
    var round by remember { mutableIntStateOf(0) }
    LaunchedEffect(reload, round) {
        val invoices = app.source.receivedInvoices()
        val known = app.source.suppliers()
        // Without the suppliers every invoice would look like a stranger's and „Alles geprüft“: then there is no list.
        list = if (known == null) null else invoices
        suppliers = known.orEmpty()
        loaded = true
    }
    LaunchedEffect(picked) {
        val uri = picked ?: return@LaunchedEffect
        val a = app.source.addReceivedFile(uri)
        picked = null
        message = if (a.ok) "Die Rechnung ist jetzt in Kontor gespeichert." else a.error
        if (a.ok) { round++; onChanged() }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) picked = uri }

    val all = list.orEmpty()
    val mine = all.filter { Splits.isKnownSupplier(it, suppliers) }
    val open = mine.filter { !Splits.done(it) }
    val done = mine.filter { Splits.done(it) }
    val others = all - mine.toSet()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            OutlinedButton(onClick = { message = null; pick.launch(arrayOf("application/pdf", "application/xml", "text/xml")) }, modifier = Modifier.fillMaxWidth()) {
                Text("Rechnung aus Datei hinzufügen")
            }
        }
        message?.let { m -> item { Text(m, style = MaterialTheme.typography.bodyMedium) } }
        when {
            !loaded -> Unit
            list == null -> item { Hint("Kontor hat gerade nicht geantwortet. Ihre Lieferantenrechnungen erscheinen hier, sobald Kontor erreichbar ist.") }
            all.isEmpty() -> item { Hint("Noch keine Lieferantenrechnungen. E-Rechnungen, die Sie in Kontor empfangen, erscheinen hier.") }
        }
        if (open.isNotEmpty()) item { Section("Zu prüfen") }
        items(open, key = { "o" + it.id }) { InvoiceCard(it, "Bitte kurz prüfen", onOpen) }
        if (loaded && list != null && all.isNotEmpty() && open.isEmpty()) item { Hint("Alles geprüft.") }
        if (done.isNotEmpty()) item { Section("Erledigt") }
        items(done, key = { "d" + it.id }) { inv ->
            val ware = inv.splits.count { it.kind == Splits.WARE }
            InvoiceCard(inv, if (ware == 0) "alles Betriebsausgabe" else "$ware von ${Splits.indexes(inv).size} ${if (Splits.indexes(inv).size == 1) "Position" else "Positionen"} Ware/Material", onOpen)
        }
        if (others.isNotEmpty()) item {
            TextButton(onClick = { showOthers = !showOthers }, modifier = Modifier.fillMaxWidth()) {
                Text(if (showOthers) "Andere Absender ausblenden" else "Andere Absender (${others.size}) – bleiben bei den Belegen")
            }
        }
        if (showOthers) items(others, key = { "x" + it.id }) { inv ->
            InvoiceCard(inv, if (inv.splits.any { it.kind == Splits.WARE }) "als Wareneingang übernommen" else "Betriebsausgabe", onOpen)
        }
    }
}

@Composable
private fun InvoiceCard(inv: C.ReceivedInvoice, state: String, onOpen: (Long) -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClickLabel = "öffnen") { onOpen(inv.id) }) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(inv.sellerName, style = MaterialTheme.typography.titleMedium)
            Text(listOfNotNull("Nr. ${inv.number}", inv.issueDate?.let { "vom ${deDate(it)}" }, inv.grandTotal?.let { Money.euro(it) }).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium)
            Text(state, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/**
 * One supplier invoice: „Zur Bestellung zuordnen“ and per line „Ware/Material“ or „Betriebsausgabe“, prefilled with
 * a suggestion. Invoices of other senders are not asked about; „Als Wareneingang übernehmen“ opens the same form.
 */
@Composable
fun InvoiceScreen(id: Long, onBack: () -> Unit, onSaved: () -> Unit) {
    val app = einkaufApp()
    var inv by remember { mutableStateOf<C.ReceivedInvoice?>(null) }
    var gone by remember { mutableStateOf(false) }
    /** null = not read (yet). The form needs all three: without them it would suggest wrongly or call the sender unknown. */
    var supplierList by remember { mutableStateOf<List<C.Supplier>?>(null) }
    var articleList by remember { mutableStateOf<List<C.Article>?>(null) }
    var orderList by remember { mutableStateOf<List<C.Order>?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var orderId by rememberSaveable { mutableStateOf<Long?>(null) }
    var kinds by rememberSaveable { mutableStateOf<Map<Int, String>>(emptyMap()) }
    var suggested by rememberSaveable { mutableStateOf<Map<Int, String>>(emptyMap()) }
    var takeOver by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    /** The fields are filled once; a rebuilt screen (rotation, background) keeps what was typed. */
    var filled by rememberSaveable { mutableStateOf(false) }
    val suppliers = supplierList.orEmpty()
    val articles = articleList.orEmpty()
    val orders = orderList.orEmpty()
    val retries = kontorRetries()
    LaunchedEffect(id, retries) {
        app.source.suppliers()?.let { supplierList = it }
        app.source.articles(all = true)?.let { articleList = it }
        app.source.orders()?.let { orderList = it }
        app.source.receivedInvoices()?.let { all ->
            inv = all.firstOrNull { it.id == id }
            gone = inv == null
        }
        val i = inv
        val sup = supplierList
        val arts = articleList
        val ords = orderList
        if (i != null && sup != null && arts != null && ords != null && !filled) {
            filled = true
            orderId = i.purchaseOrderId
            val s = Splits.suggest(i, sup, arts, ords)
            suggested = s.mapValues { it.value.kind }
            // Decided lines keep their decision; open ones start with the suggestion.
            kinds = Splits.indexes(i).associateWith { idx -> i.splits.firstOrNull { it.lineIndex == idx }?.kind ?: s[idx]?.kind ?: Splits.BETRIEBSAUSGABE }
            takeOver = i.splits.any { it.kind == Splits.WARE }
        }
        loaded = true
    }
    val i = inv
    val known = i != null && Splits.isKnownSupplier(i, suppliers)
    // A different order changes the suggestion for lines the user has not touched yet.
    LaunchedEffect(orderId) {
        val cur = inv ?: return@LaunchedEffect
        if (cur.purchaseOrderId == orderId && suggested.isNotEmpty()) return@LaunchedEffect
        val s = Splits.suggest(cur.copy(purchaseOrderId = orderId), supplierList ?: return@LaunchedEffect,
            articleList ?: return@LaunchedEffect, orderList ?: return@LaunchedEffect)
        val untouched = kinds.filter { (idx, k) -> suggested[idx] == k && cur.splits.none { it.lineIndex == idx } }.keys
        kinds = kinds + untouched.associateWith { s[it]?.kind ?: Splits.BETRIEBSAUSGABE }
        suggested = s.mapValues { it.value.kind }
    }
    LaunchedEffect(saving) {
        if (!saving) return@LaunchedEffect
        val cur = inv!!
        if (orderId != cur.purchaseOrderId) {
            val a = app.source.assignInvoice(C.Assignment(cur.id, orderId))
            if (!a.ok) { error = a.error; saving = false; return@LaunchedEffect }
        }
        val splits = kinds.map { (idx, k) ->
            C.Split(idx, k, if (k == Splits.WARE) orderId else null, suggested = suggested[idx] == k)
        }
        val a = app.source.saveSplits(C.Splits(cur.id, splits))
        saving = false
        if (a.ok) onSaved() else error = a.error
    }
    val title = i?.let { "Rechnung ${it.number}" } ?: "Lieferantenrechnung"
    if (i == null || supplierList == null || articleList == null || orderList == null) {
        WaitingScreen(title, onBack, when {
            !loaded -> null
            gone -> "Diese Rechnung ist in Kontor gerade nicht zu finden."
            else -> "Die Rechnung erscheint hier, sobald Kontor antwortet."
        })
        return
    }
    val asking = known || takeOver
    FormScreen(title, onBack, saveEnabled = asking && !saving, onSave = { error = null; saving = true }, error = error) {
        Text(i.sellerName, style = MaterialTheme.typography.titleMedium)
        Text(listOfNotNull(i.issueDate?.let { "vom ${deDate(it)}" }, i.grandTotal?.let { "Summe ${Money.euro(it)}" + if (i.isCreditNote) " (Gutschrift)" else "" })
            .joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
        // Storyboard proposal 5 (Claas 19.12.2026): the Beleg itself lives in Kontor; Back returns here.
        val context = androidx.compose.ui.platform.LocalContext.current
        TextButton(onClick = { de.chc.verbund.KontorClient.openInKontor(context, de.chc.verbund.KontorZeitenContract.KIND_RECEIVED_INVOICE, i.id) }) {
            Text("In Kontor öffnen")
        }
        if (!asking) {
            Text("Dieser Absender ist kein Lieferant in Einkauf & Lager. Die Rechnung bleibt bei den Belegen als Betriebsausgabe – Sie müssen nichts tun.",
                style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = { takeOver = true; kinds = kinds.mapValues { Splits.WARE } }, modifier = Modifier.actionButton()) {
                Text("Als Wareneingang übernehmen")
            }
            return@FormScreen
        }
        val supplierOrders = orders.filter { it.supplierId == i.supplierId }
            .sortedWith(compareBy<C.Order> { it.status != "BESTELLT" && it.status != "TEILWEISE_GELIEFERT" }.thenByDescending { it.number })
        // C4.3 (Claas 20.12.2026): Kontor suggests the open order; nothing is assigned until „Übernehmen“ + „Speichern“.
        val sug = i.suggestion
        if (known && sug != null && i.purchaseOrderId == null) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val label = sug.orderNumber.ifBlank { "eine offene Bestellung" }
                    if (orderId == sug.orderId) {
                        Text("Bestellung $label übernommen – mit „Speichern“ zuordnen.", style = MaterialTheme.typography.titleSmall)
                    } else {
                        Text("Vorschlag: passt zu Bestellung $label", style = MaterialTheme.typography.titleSmall)
                    }
                    Text(sug.reason, style = MaterialTheme.typography.bodyMedium)
                    if (sug.notes.isNotEmpty()) {
                        Text("Abweichungen zur Bestellung:", style = MaterialTheme.typography.bodyMedium)
                        sug.notes.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                    }
                    if (orderId != sug.orderId) {
                        OutlinedButton(onClick = { orderId = sug.orderId }, modifier = Modifier.actionButton()) { Text("Übernehmen") }
                    }
                }
            }
        }
        if (known) {
            val options: List<C.Order?> = listOf(null) + supplierOrders
            SelectField("Zur Bestellung zuordnen", options, orders.firstOrNull { it.id == orderId },
                { o -> o?.let { "${it.number} vom ${deDate(it.orderDate)} (${STATUS_LABEL[it.status] ?: it.status})" } ?: "Keiner Bestellung" },
                { orderId = it?.id }, emptyText = "Keine Bestellungen bei diesem Lieferanten")
        }
        Section(if (i.lines.isEmpty()) "Die ganze Rechnung" else "Positionen")
        Text("Vorgeschlagen ist, was zu Ihren Artikeln oder zur Bestellung passt. Ein Tippen ändert es.", style = MaterialTheme.typography.bodySmall)
        Splits.indexes(i).forEach { idx ->
            val line = i.lines.firstOrNull { it.index == idx }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(line?.description?.ifBlank { "Position ${idx + 1}" } ?: "Gesamtbetrag", style = MaterialTheme.typography.bodyLarge)
                    Text(listOfNotNull(
                        line?.quantity?.takeIf { it.isNotBlank() }?.let { "${Money.qtyField(it)} ${line.unit}".trim() },
                        (line?.netAmount ?: i.grandTotal)?.let { Money.euro(it) + if (line != null) " netto" else "" },
                    ).joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                    ChoiceRow(listOf(Splits.WARE, Splits.BETRIEBSAUSGABE), kinds[idx],
                        { if (it == Splits.WARE) "Ware/Material" else "Betriebsausgabe" }, { kinds = kinds + (idx to it) }, maxPerRow = 2)
                    if (suggested[idx] == kinds[idx]) Text("Vorschlag", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        Text("Jede Lieferantenrechnung bleibt auch bei den Belegen (für Steuer und Buchhaltung). Hier geht es nur darum, was davon Ware ist.",
            style = MaterialTheme.typography.bodySmall)
    }
}
