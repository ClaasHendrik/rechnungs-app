package de.chc.einkauf.ui

import de.chc.rechnung.ui.components.OpenPoint
import de.chc.rechnung.ui.components.openPoints
import de.chc.rechnung.ui.components.halfWidth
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.unit.dp
import de.chc.einkauf.Money
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.Card
import de.chc.rechnung.ui.components.DatePickerField
import de.chc.rechnung.ui.components.ExtendedFloatingActionButton
import de.chc.rechnung.ui.components.FilterChip
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.SelectField
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.components.actionButton
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import de.chc.verbund.KontorEinkaufContract as C

internal val STATUS_LABEL = mapOf(
    "BESTELLT" to "bestellt", "TEILWEISE_GELIEFERT" to "teilweise geliefert", "GELIEFERT" to "geliefert", "STORNIERT" to "storniert",
)
private val DE_DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy")
internal fun deDate(iso: String?): String = iso?.let { runCatching { LocalDate.parse(it).format(DE_DATE) }.getOrNull() } ?: ""

/** Net total of an order (quantity × unit price, per line). */
internal fun orderNet(o: C.Order): BigDecimal =
    o.lines.fold(BigDecimal.ZERO) { sum, l -> sum + (Money.parse(l.quantity) ?: BigDecimal.ZERO) * (Money.parse(l.unitPriceNet) ?: BigDecimal.ZERO) }

/** Bestellungen: open first (bestellt, teilweise geliefert), then delivered and cancelled. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun OrdersList(reload: Int, onOpen: (Long) -> Unit, onNew: () -> Unit) {
    val app = einkaufApp()
    var list by remember { mutableStateOf<List<C.Order>?>(emptyList()) }
    var suppliers by remember { mutableStateOf<Map<Long, String>>(emptyMap()) }
    var loaded by remember { mutableStateOf(false) }
    var filter by rememberSaveable { mutableStateOf("offen") }
    LaunchedEffect(reload) {
        list = app.source.orders()
        app.source.suppliers()?.let { s -> suppliers = s.associate { it.id to it.name } }
        loaded = true
    }
    Box(Modifier.fillMaxSize()) {
        val shown = list.orEmpty().filter {
            when (filter) {
                "offen" -> it.status == "BESTELLT" || it.status == "TEILWEISE_GELIEFERT"
                "geliefert" -> it.status == "GELIEFERT"
                else -> true
            }
        }
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("offen" to "Offen", "geliefert" to "Geliefert", "alle" to "Alle").forEach { (k, label) ->
                        FilterChip(selected = filter == k, onClick = { filter = k }, label = { Text(label) })
                    }
                }
            }
            when {
                !loaded -> Unit
                list == null -> item { Hint("Ihre Bestellungen erscheinen hier, sobald Kontor antwortet.") }
                list!!.isEmpty() -> item { Hint("Noch keine Bestellungen. Mit „Neue Bestellung“ bestellen Sie bei einem Lieferanten.") }
                shown.isEmpty() && filter == "offen" -> item { Hint("Keine offenen Bestellungen – alles ist da.") }
                shown.isEmpty() -> item { Hint("Hier ist noch nichts.") }
            }
            items(shown, key = { it.id }) { o -> OrderCard(o, suppliers[o.supplierId]) { onOpen(o.id) } }
        }
        ExtendedFloatingActionButton(
            text = { Text("Neue Bestellung") }, icon = { Icon(Icons.Filled.Add, "Neue Bestellung") }, onClick = onNew,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
}

@Composable
private fun OrderCard(o: C.Order, supplier: String?, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClickLabel = "öffnen", onClick = onClick)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val status = STATUS_LABEL[o.status] ?: o.status
            SideBySide(Side(o.number, MaterialTheme.typography.titleMedium, whole = true), Side(status, MaterialTheme.typography.labelLarge, whole = true),
                secondWeight = 0f, align = Alignment.CenterVertically) {
                Text(o.number, style = MaterialTheme.typography.titleMedium)
                Text(status, style = MaterialTheme.typography.labelLarge)
            }
            Text(supplier ?: "Lieferant", style = MaterialTheme.typography.bodyMedium)
            val facts = listOfNotNull(
                "vom ${deDate(o.orderDate)}",
                o.expectedDate?.let { "erwartet ${deDate(it)}" }?.takeIf { o.status == "BESTELLT" || o.status == "TEILWEISE_GELIEFERT" },
                "${Money.euro(Money.wire(orderNet(o)))} netto",
            )
            Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** One line while editing: texts as typed, turned into the contract line on save. */
data class LineForm(val productId: Long?, val description: String, val quantity: String, val unit: String, val price: String, val taxRate: String, val itemNo: String = "",
    /** Kontor's id of a stored line, so it stays the same line (0 = new). */
    val id: Long = 0) : java.io.Serializable

private fun C.OrderLine.toForm() = LineForm(productId, description, Money.qtyField(quantity), unit, Money.field(unitPriceNet), taxRate, supplierItemNumber, id)
private fun qty(s: String?) = Money.parse(s) ?: BigDecimal.ZERO

/** Lines of the [stored] order from which goods have arrived, but which are missing in what the user wanted to save ([sent]). */
internal fun linesToPutBack(stored: C.Order?, sent: C.Order): List<C.OrderLine> =
    if (stored == null || stored.status == "STORNIERT") emptyList()
    else stored.lines.filter { l -> qty(l.receivedQuantity).signum() > 0 && sent.lines.none { it.id == l.id } }.sortedBy { it.position }

/** The form with the lines [back] at their old place, with Kontor's values; everything else the user typed stays. */
internal fun putBack(form: List<LineForm>, back: List<C.OrderLine>): List<LineForm> {
    val out = form.filter { l -> back.none { it.id == l.id } }.toMutableList()
    back.forEach { out.add(it.position.coerceIn(0, out.size), it.toForm()) }
    return out
}

/** Why the lines are there again, and the way out while something is still missing. */
internal fun putBackMessage(back: List<C.OrderLine>): String {
    fun came(l: C.OrderLine) = "${Money.qtyField(l.receivedQuantity)} ${l.unit}".trim()
    val partly = back.filter { qty(it.receivedQuantity) < qty(it.quantity) }
    val one = back.singleOrNull()
        ?: return "Aus diesen Positionen ist schon Ware angekommen, deshalb stehen sie wieder in der Bestellung: " +
            back.joinToString(", ") { "„${it.description}“ (${came(it)})" } + "." +
            if (partly.isEmpty()) "" else " Wenn der Rest nicht mehr kommt, setzen Sie die Menge auf das, was angekommen ist."
    return "Von „${one.description}“ sind schon ${came(one)} angekommen, deshalb steht die Position wieder in der Bestellung." +
        if (partly.isEmpty()) "" else " Wenn der Rest nicht mehr kommt, setzen Sie die Menge auf ${Money.qtyField(one.receivedQuantity)}."
}

/**
 * New order (or a change to an open one): pick the supplier, add articles – prefilled from that supplier's source
 * (pack unit and price) – or free lines. Kontor gives the number when it is saved.
 */
@Composable
/** [reorderFor]: a supplier id – a new order prefilled with that supplier's lines from the Lager reorder suggestion. */
fun OrderEditorScreen(id: Long, onBack: () -> Unit, onSaved: (Long) -> Unit, reorderFor: Long? = null) {
    val app = einkaufApp()
    /** null = not read (yet): never the same as „there are none“. */
    var suppliers by remember { mutableStateOf<List<C.Supplier>?>(null) }
    var articles by remember { mutableStateOf<List<C.Article>?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var gone by remember { mutableStateOf(false) }
    var base by remember { mutableStateOf<C.Order?>(null) }
    var nextNumber by remember { mutableStateOf<String?>(null) }
    var supplierId by rememberSaveable { mutableStateOf<Long?>(null) }
    var orderDate by rememberSaveable { mutableStateOf(LocalDate.now()) }
    var expected by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var lines by rememberSaveable { mutableStateOf(listOf<LineForm>()) }
    var notes by rememberSaveable { mutableStateOf("") }
    var picking by remember { mutableStateOf(false) }
    /** The fields are filled once; a rebuilt screen (rotation, background) keeps what was typed. */
    var filled by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val form = de.chc.rechnung.ui.components.rememberKontorSave(id == 0L)
    var saving by form
    val retries = kontorRetries()
    LaunchedEffect(id, retries) {
        app.source.suppliers()?.let { suppliers = it }
        app.source.articles()?.let { articles = it }
        if (id == 0L) app.source.nextOrderNumber()?.let { nextNumber = it.number }
        if (id == 0L && reorderFor != null && !filled) {
            val sup = suppliers
            val arts = articles
            val suggestion = app.source.reorderSuggestion()
            // A reorder never opens without its lines: it needs the suggestion, the tax rates and the delivery time.
            if (sup != null && arts != null && suggestion != null) {
                supplierId = reorderFor
                sup.firstOrNull { it.id == reorderFor }?.details?.deliveryDays?.let { expected = orderDate.plusDays(it.toLong()) }
                // Packs of the preferred source when it sells in packs, else the missing quantity in the article's unit.
                lines = suggestion.filter { it.supplierId == reorderFor }.map { l ->
                    val tax = arts.firstOrNull { it.id == l.productId }?.taxRate ?: "STANDARD"
                    LineForm(l.productId, l.name, Money.qtyField(l.packs ?: l.missing), l.packUnit.ifBlank { l.unit },
                        Money.field(l.purchasePriceNet), tax, l.supplierItemNumber)
                }
                filled = true
            }
        }
        else if (id != 0L) app.source.orders()?.let { all ->
            val o = all.firstOrNull { it.id == id }
            gone = o == null
            if (o == null) return@let
            base = o
            if (filled) return@let
            filled = true
            supplierId = o.supplierId; notes = o.notes
            orderDate = runCatching { LocalDate.parse(o.orderDate) }.getOrDefault(LocalDate.now())
            expected = o.expectedDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            lines = o.lines.map { it.toForm() }
        }
        loaded = true
    }
    val supplier = suppliers?.firstOrNull { it.id == supplierId }
    LaunchedEffect(saving) {
        if (!saving) return@LaunchedEffect
        val o = (base ?: C.Order(0, supplierId = 0, orderDate = "")).copy(
            supplierId = supplierId ?: 0, orderDate = orderDate.toString(), expectedDate = expected?.toString(), notes = notes.trim(),
            lines = lines.filter { it.description.isNotBlank() }.mapIndexed { i, l ->
                C.OrderLine(l.id, i, l.productId, l.description.trim(), Money.wireQty(Money.parse(l.quantity)) ?: "0", l.unit.trim(),
                    Money.wire(Money.parse(l.price)) ?: "0.00", l.taxRate, supplierItemNumber = l.itemNo.trim())
            },
        )
        val a = form.ask { app.source.saveOrder(o) }
        if (a.ok) { saving = false; onSaved(a.value!!.id); return@LaunchedEffect }
        // Refused: a removed line from which goods have arrived comes back by itself (also when the delivery is newer than this form).
        val back = if (id == 0L) emptyList() else linesToPutBack(app.source.orders()?.firstOrNull { it.id == id }, o)
        if (back.isNotEmpty()) lines = putBack(lines, back)
        error = if (back.isNotEmpty()) putBackMessage(back) else a.error
        saving = false
    }
    val ready = !saving && (id == 0L || base != null)
    val open = openPoints(
        (supplierId == null) to OpenPoint("Lieferant"),
        lines.none { it.description.isNotBlank() && (Money.parse(it.quantity)?.signum() ?: 0) > 0 } to OpenPoint("eine Position mit Bezeichnung und Menge"),
    )
    val title = if (id == 0L) "Neue Bestellung" else "Bestellung ${base?.number.orEmpty()}"
    // Changing an order or reordering: no form before its content is there.
    if (!filled && (id != 0L || reorderFor != null)) {
        WaitingScreen(title, onBack, when {
            !loaded -> null
            gone -> "Diese Bestellung ist in Kontor gerade nicht zu finden."
            id != 0L -> "Die Bestellung erscheint hier, sobald Kontor antwortet."
            else -> "Der Bestellvorschlag erscheint hier, sobald Kontor antwortet."
        })
        return
    }
    FormScreen(title, onBack, saveEnabled = ready, onSave = { error = null; saving = true }, error = error, open = open) {
        if (id == 0L && nextNumber != null) Text("Erhält die Nummer $nextNumber", style = MaterialTheme.typography.bodyMedium)
        SelectField("Lieferant *", suppliers.orEmpty(), supplier, { it.name }, { s ->
            supplierId = s.id
            if (expected == null) s.details?.deliveryDays?.let { expected = orderDate.plusDays(it.toLong()) }
        }, placeholder = if (suppliers == null && supplierId != null) "Gewählt – der Name folgt" else "Bitte wählen",
            emptyText = if (suppliers == null) "Kontor hat noch nicht geantwortet" else null)
        supplier?.details?.minOrderNet?.let { min ->
            val net = lines.fold(BigDecimal.ZERO) { sum, l -> sum + (Money.parse(l.quantity) ?: BigDecimal.ZERO) * (Money.parse(l.price) ?: BigDecimal.ZERO) }
            val below = (Money.parse(min) ?: BigDecimal.ZERO) > net
            Text("Mindestbestellwert ${Money.euro(min)} · bisher ${Money.euro(Money.wire(net))}" + if (below && lines.isNotEmpty()) " – noch etwas darunter" else "",
                style = MaterialTheme.typography.bodySmall)
        }
        de.chc.rechnung.ui.components.FieldPair {
            DatePickerField("Bestelldatum", orderDate, true, Modifier.fillMaxWidth()) { orderDate = it }
            if (expected != null) DatePickerField("Gewünscht bis", expected!!, true, Modifier.fillMaxWidth()) { expected = it }
            else TextButton(onClick = { expected = orderDate.plusDays(7) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Liefertermin angeben") }
        }
        Section("Positionen")
        lines.forEachIndexed { i, l ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Long names wrap instead of being cut; Enter adds no line break.
                        Field("Bezeichnung", l.description, Modifier.weight(1f), singleLine = false) { v ->
                            lines = lines.toMutableList().also { it[i] = l.copy(description = v.replace("\n", "")) }
                        }
                        IconButton(onClick = { lines = lines.toMutableList().also { it.removeAt(i) } }) { Icon(Icons.Filled.Close, "Position ${i + 1} entfernen") }
                    }
                    if (l.itemNo.isNotBlank() || l.productId == null) Field("Artikelnr. des Lieferanten", l.itemNo) { v -> lines = lines.toMutableList().also { it[i] = l.copy(itemNo = v) } }
                    // Three in one row left no room for „Festmeter“.
                    de.chc.rechnung.ui.components.FieldPair {
                        Field("Menge", l.quantity, number = true) { v -> lines = lines.toMutableList().also { it[i] = l.copy(quantity = v) } }
                        Field("Einheit", l.unit) { v -> lines = lines.toMutableList().also { it[i] = l.copy(unit = v) } }
                    }
                    Field("Preis netto €", l.price, Modifier.halfWidth(), number = true) { v -> lines = lines.toMutableList().also { it[i] = l.copy(price = v) } }
                }
            }
        }
        SideBySide(buttonSide("Artikel hinzufügen"), buttonSide("Freie Position")) {
            OutlinedButton(onClick = { picking = true }, enabled = supplierId != null) { Text("Artikel hinzufügen") }
            OutlinedButton(onClick = { lines = lines + LineForm(null, "", "1", "Stück", "", "STANDARD") }) { Text("Freie Position") }
        }
        if (supplierId == null) Text("Wählen Sie zuerst den Lieferanten – dann stehen seine Preise schon drin.", style = MaterialTheme.typography.bodySmall)
        Field("Notiz für den Lieferanten", notes, singleLine = false) { notes = it }
    }
    if (picking) {
        // This supplier's articles first (with his price), then all others.
        val sid = supplierId
        val withSource = articles.orEmpty().filter { a -> a.sources.any { it.supplierId == sid } }
        val others = articles.orEmpty() - withSource.toSet()
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text("Artikel hinzufügen") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (articles == null) item { Text("Ihre Artikel erscheinen hier, sobald Kontor antwortet.") }
                    else if (articles.orEmpty().isEmpty()) item { Text("Noch keine Einkaufsartikel – legen Sie sie unter „Artikel“ an.") }
                    items(withSource + others, key = { it.id }) { a ->
                        val src = a.sources.firstOrNull { it.supplierId == sid }
                        TextButton(onClick = {
                            picking = false
                            lines = lines + LineForm(a.id, a.name, "1", src?.packUnit?.ifBlank { null } ?: a.unit, Money.field(src?.purchasePriceNet ?: a.purchasePriceNet), a.taxRate,
                                src?.supplierItemNumber.orEmpty())
                        }, modifier = Modifier.fillMaxWidth()) {
                            Text(a.name + (src?.let { " · ${Money.euro(it.purchasePriceNet)} je ${it.packUnit.ifBlank { a.unit }}" } ?: ""), Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { picking = false }) { Text("Schließen") } },
        )
    }
}

/** One order: lines with what arrived, „Ware ist da“, edit while open, cancel / reopen. */
@Composable
fun OrderScreen(id: Long, reload: Int, onBack: () -> Unit, onEdit: () -> Unit, onChanged: () -> Unit) {
    val app = einkaufApp()
    var order by remember { mutableStateOf<C.Order?>(null) }
    var supplier by remember { mutableStateOf<C.Supplier?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var gone by remember { mutableStateOf(false) }
    var receiving by rememberSaveable { mutableStateOf<Map<Long, String>?>(null) }
    var askCancel by remember { mutableStateOf(false) }
    var action by remember { mutableStateOf<(suspend () -> C.Answer<C.Order>)?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var round by remember { mutableStateOf(0) }
    var pdf by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(pdf) {
        if (!pdf) return@LaunchedEffect
        val a = app.source.orderPdf(id)
        pdf = false
        if (a.ok) sharePdf(context, a.value!!) else error = a.error
    }
    LaunchedEffect(id, reload, round) {
        app.source.orders()?.let { all ->
            order = all.firstOrNull { it.id == id }
            gone = order == null
        }
        app.source.suppliers()?.let { all -> supplier = all.firstOrNull { it.id == order?.supplierId } }
        loaded = true
    }
    LaunchedEffect(action) {
        val run = action ?: return@LaunchedEffect
        val a = run()
        action = null
        if (a.ok) { error = null; order = a.value; onChanged(); round++ } else { error = a.error; round++ } // show the order as it is now
    }
    receiving?.let { values ->
        val o = order
        if (o != null) {
            // „Ware ist da“ as its own page (many lines fit; text fields in a dialog misbehave). Back returns to the order.
            androidx.activity.compose.BackHandler { receiving = null }
            FormScreen("Ware ist da · ${o.number}", onBack = { receiving = null }, saveEnabled = true, error = error, onSave = {
                val r = C.Receipt(o.id, values.mapValues { (_, v) -> Money.wireQty(Money.parse(v)?.max(BigDecimal.ZERO)) ?: "0" })
                receiving = null
                action = { app.source.receive(r) }
            }) {
                Text("Vorgeschlagen ist alles. Ändern Sie nur, was fehlt.", style = MaterialTheme.typography.bodyMedium)
                o.lines.forEach { l ->
                    Text("${l.description} – bestellt ${Money.qtyField(l.quantity)} ${l.unit}", style = MaterialTheme.typography.bodyLarge)
                    Field("Angekommen (${l.unit})", values[l.id].orEmpty(), number = true) { v -> receiving = values + (l.id to v) }
                }
            }
            return
        }
    }
    Scaffold(topBar = {
        TopAppBar(title = { Text(order?.number ?: "Bestellung") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück") } })
    }) { pad ->
        val o = order
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (o == null) {
                if (loaded) item { Hint(if (gone) "Diese Bestellung ist in Kontor gerade nicht zu finden." else "Die Bestellung erscheint hier, sobald Kontor antwortet.") }
                return@LazyColumn
            }
            val open = o.status == "BESTELLT" || o.status == "TEILWEISE_GELIEFERT"
            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(supplier?.name ?: "Lieferant", style = MaterialTheme.typography.titleMedium)
                    Text("Status: ${STATUS_LABEL[o.status] ?: o.status}", style = MaterialTheme.typography.bodyMedium)
                    Text(listOfNotNull("bestellt am ${deDate(o.orderDate)}", o.expectedDate?.let { "gewünscht bis ${deDate(it)}" }).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium)
                    if (o.notes.isNotBlank()) Text("Notiz: ${o.notes}", style = MaterialTheme.typography.bodySmall)
                }
            }
            item { Section("Positionen") }
            items(o.lines, key = { it.id }) { l ->
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(l.description, style = MaterialTheme.typography.bodyLarge)
                    if (l.supplierItemNumber.isNotBlank()) Text("Art.-Nr. ${l.supplierItemNumber}", style = MaterialTheme.typography.bodySmall)
                    val got = Money.parse(l.receivedQuantity) ?: BigDecimal.ZERO
                    val want = Money.parse(l.quantity) ?: BigDecimal.ZERO
                    Text("${Money.qtyField(l.quantity)} ${l.unit} × ${Money.euro(l.unitPriceNet)} = ${Money.euro(Money.wire(want * (Money.parse(l.unitPriceNet) ?: BigDecimal.ZERO)))}",
                        style = MaterialTheme.typography.bodyMedium)
                    Text(when {
                        got.signum() == 0 -> "noch nichts geliefert"
                        got >= want -> "vollständig geliefert"
                        else -> "geliefert: ${Money.qtyField(l.receivedQuantity)} von ${Money.qtyField(l.quantity)} ${l.unit}"
                    }, style = MaterialTheme.typography.bodySmall)
                    HorizontalDivider(Modifier.padding(top = 6.dp))
                }
            }
            item { Text("Summe netto: ${Money.euro(Money.wire(orderNet(o)))}", style = MaterialTheme.typography.titleSmall) }
            error?.let { e -> item { Text(e, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) } }
            if (open) {
                item {
                    Button(onClick = { receiving = o.lines.associate { it.id to Money.qtyField(it.quantity) } }, modifier = Modifier.actionButton()) {
                        Text("Ware ist da")
                    }
                }
                item { OutlinedButton(onClick = onEdit, modifier = Modifier.actionButton()) { Text("Bestellung ändern") } }
                item { OutlinedButton(onClick = { error = null; pdf = true }, enabled = !pdf, modifier = Modifier.actionButton()) { Text("Als PDF teilen") } }
                item { TextButton(onClick = { askCancel = true }, modifier = Modifier.fillMaxWidth()) { Text("Bestellung stornieren") } }
            } else if (o.status == "STORNIERT") {
                item { OutlinedButton(onClick = { action = { app.source.setOrderStatus(C.StatusChange(o.id, "BESTELLT")) } }, modifier = Modifier.actionButton()) { Text("Wieder öffnen") } }
            } else {
                item { OutlinedButton(onClick = { receiving = o.lines.associate { it.id to Money.qtyField(it.receivedQuantity) } }, modifier = Modifier.actionButton()) { Text("Gelieferte Mengen korrigieren") } }
                item { OutlinedButton(onClick = { error = null; pdf = true }, enabled = !pdf, modifier = Modifier.actionButton()) { Text("Als PDF teilen") } }
            }
        }
    }
    if (askCancel) de.chc.rechnung.ui.components.AlertDialog(
        onDismissRequest = { askCancel = false },
        title = { Text("Bestellung stornieren?") },
        text = { Text("Die Bestellung behält ihre Nummer und bleibt in der Liste. Sie können sie später wieder öffnen.") },
        confirmButton = { TextButton(onClick = { askCancel = false; val oid = id; action = { app.source.setOrderStatus(C.StatusChange(oid, "STORNIERT")) } }) { Text("Bestellung stornieren") } },
        dismissButton = { TextButton(onClick = { askCancel = false }) { Text("Nicht stornieren") } },
        ownWidth = false,
    )
}

/** Share sheet for the order PDF (mail, messenger, print …), through this app's FileProvider. */
internal fun sharePdf(context: android.content.Context, file: java.io.File) {
    val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("application/pdf")
        .putExtra(android.content.Intent.EXTRA_STREAM, uri).putExtra(android.content.Intent.EXTRA_SUBJECT, file.nameWithoutExtension.replace('-', ' '))
        .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(android.content.Intent.createChooser(send, "Bestellung teilen"))
}
