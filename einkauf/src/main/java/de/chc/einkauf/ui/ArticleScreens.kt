package de.chc.einkauf.ui

import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import de.chc.rechnung.ui.components.OpenPoint
import de.chc.rechnung.ui.components.openPoints
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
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
import androidx.compose.material.icons.filled.Search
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
import de.chc.rechnung.ui.components.Card
import de.chc.rechnung.ui.components.ChoiceRow
import de.chc.rechnung.ui.components.ExtendedFloatingActionButton
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.OutlinedTextField
import de.chc.rechnung.ui.components.SelectField
import de.chc.rechnung.ui.components.Switch
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.components.actionButton
import java.time.LocalDate
import de.chc.verbund.KontorEinkaufContract as C

/** Tax rates by Kontor's names, as the user sees them. */
internal val TAX_RATES = listOf("STANDARD" to "19 %", "REDUCED" to "7 %", "ZERO" to "0 %")
internal fun taxLabel(name: String) = TAX_RATES.firstOrNull { it.first == name }?.second ?: name

/** The cheapest source by price per unit of the article (pack price / pack quantity). */
internal fun cheapest(sources: List<C.Source>): C.Source? =
    sources.minByOrNull { s -> unitPrice(s) ?: java.math.BigDecimal(Long.MAX_VALUE) }
internal fun unitPrice(s: C.Source): java.math.BigDecimal? {
    val p = Money.parse(s.purchasePriceNet) ?: return null
    val q = Money.parse(s.packQuantity)?.takeIf { it.signum() > 0 } ?: java.math.BigDecimal.ONE
    return p.divide(q, 4, java.math.RoundingMode.HALF_UP)
}

/** Artikel: what you buy, from whom, and for how much (Kontor's articles with use Einkauf or Beides). */
@Composable
fun ArticlesList(reload: Int, onOpen: (Long) -> Unit, onNew: () -> Unit) {
    val app = einkaufApp()
    var list by remember { mutableStateOf<List<C.Article>?>(emptyList()) }
    var suppliers by remember { mutableStateOf<Map<Long, String>>(emptyMap()) }
    var loaded by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(reload) {
        list = app.source.articles()
        app.source.suppliers()?.let { s -> suppliers = s.associate { it.id to it.name } }
        loaded = true
    }
    Box(Modifier.fillMaxSize()) {
        val shown = list.orEmpty().filter { query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) }
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Suchen") },
                    leadingIcon = { Icon(Icons.Filled.Search, null) })
            }
            when {
                !loaded -> Unit
                list == null -> item { Hint("Ihre Artikel erscheinen hier, sobald Kontor antwortet.") }
                shown.isEmpty() && query.isBlank() -> item { Hint("Noch keine Einkaufsartikel. Legen Sie einen mit „Neuer Artikel“ an.") }
                shown.isEmpty() -> item { Hint("Kein Artikel passt zu „$query“.") }
            }
            items(shown, key = { it.id }) { a -> ArticleCard(a, suppliers) { onOpen(a.id) } }
        }
        ExtendedFloatingActionButton(
            text = { Text("Neuer Artikel") }, icon = { Icon(Icons.Filled.Add, "Neuer Artikel") }, onClick = onNew,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
}

@Composable
private fun ArticleCard(a: C.Article, suppliers: Map<Long, String>, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClickLabel = "öffnen", onClick = onClick)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(a.name, style = MaterialTheme.typography.titleMedium)
            val pref = a.sources.firstOrNull { it.preferred }
            Text(
                when {
                    pref != null -> "Einkauf ${Money.euro(pref.purchasePriceNet)} je ${pref.packUnit.ifBlank { a.unit }} bei ${suppliers[pref.supplierId] ?: "Lieferant"}"
                    a.sources.isNotEmpty() -> if (a.sources.size == 1) "1 Bezugsquelle, nicht bevorzugt" else "${a.sources.size} Bezugsquellen, keine bevorzugt"
                    else -> "Noch keine Bezugsquelle"
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            Money.margin(a.salesPriceNet, a.purchasePriceNet)?.takeIf { a.use != "EINKAUF" }?.let { (m, pct) ->
                Text("Verkauf ${Money.euro(a.salesPriceNet)} · Spanne ${Money.euro(Money.wire(m))} ($pct %)", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** One article: its sources side by side (price comparison), preferred and cheapest marked, margin hint. */
@Composable
fun ArticleScreen(id: Long, reload: Int, onBack: () -> Unit, onOpenSource: (Long) -> Unit, onNewSource: () -> Unit) {
    val app = einkaufApp()
    var article by remember { mutableStateOf<C.Article?>(null) }
    var suppliers by remember { mutableStateOf<Map<Long, String>>(emptyMap()) }
    var loaded by remember { mutableStateOf(false) }
    var gone by remember { mutableStateOf(false) }
    LaunchedEffect(id, reload) {
        app.source.articles(all = true)?.let { all ->
            article = all.firstOrNull { it.id == id }
            gone = article == null
        }
        app.source.suppliers()?.let { s -> suppliers = s.associate { it.id to it.name } }
        loaded = true
    }
    Scaffold(topBar = {
        TopAppBar(title = { Text(article?.name ?: "Artikel") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück") } })
    }) { pad ->
        val a = article
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (a == null) {
                if (loaded) item { Hint(if (gone) "Dieser Artikel ist in Kontor gerade nicht zu finden." else "Der Artikel erscheint hier, sobald Kontor antwortet.") }
                return@LazyColumn
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Einheit: ${a.unit} · Steuersatz ${taxLabel(a.taxRate)}", style = MaterialTheme.typography.bodyMedium)
                    if (a.use != "EINKAUF") Text("Verkaufspreis netto: ${Money.euro(a.salesPriceNet)}", style = MaterialTheme.typography.bodyMedium)
                    Money.margin(a.salesPriceNet, a.purchasePriceNet)?.takeIf { a.use != "EINKAUF" }?.let { (m, pct) ->
                        Text("Spanne mit der bevorzugten Quelle: ${Money.euro(Money.wire(m))} ($pct %)", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            item { Section("Bezugsquellen") }
            if (a.sources.isEmpty()) item { Hint("Noch keine Bezugsquelle. Wo kaufen Sie diesen Artikel?") }
            val best = cheapest(a.sources)?.takeIf { a.sources.size > 1 }
            items(a.sources.sortedBy { unitPrice(it) }, key = { it.id }) { s ->
                Card(Modifier.fillMaxWidth().clickable(onClickLabel = "öffnen") { onOpenSource(s.id) }) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(suppliers[s.supplierId] ?: "Lieferant", style = MaterialTheme.typography.titleMedium)
                        val pack = if (Money.parse(s.packQuantity)?.compareTo(java.math.BigDecimal.ONE) == 0) s.packUnit.ifBlank { a.unit }
                            else "${s.packUnit.ifBlank { "Pack" }} à ${Money.qtyField(s.packQuantity)} ${a.unit}"
                        Text("${Money.euro(s.purchasePriceNet)} je $pack", style = MaterialTheme.typography.bodyMedium)
                        val marks = listOfNotNull(
                            if (s.preferred) "bevorzugt" else null,
                            if (s.id == best?.id) "günstigste" else null,
                            s.supplierItemNumber.takeIf { it.isNotBlank() }?.let { "Art.-Nr. $it" },
                            s.leadTimeDays?.let { if (it == 1) "Lieferzeit 1 Tag" else "Lieferzeit $it Tage" },
                            s.priceDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }?.let { "Preis vom ${it.dayOfMonth}.${it.monthValue}.${it.year}" },
                        )
                        if (marks.isNotEmpty()) Text(marks.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                        s.lastPaidNet?.let { Text("Zuletzt bezahlt: ${Money.euro(it)}" + (s.lastPaidDate?.let { d -> " am ${deDate(d)}" } ?: ""), style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
            item { OutlinedButton(onClick = onNewSource, modifier = Modifier.actionButton()) { Text("Bezugsquelle hinzufügen") } }
        }
    }
}

/** A new article that is only bought (e.g. Kettenöl, Kaffee). Sales price and catalogue stay in Kontor. */
@Composable
fun NewArticleScreen(onBack: () -> Unit, onSaved: (Long) -> Unit) {
    val app = einkaufApp()
    var name by rememberSaveable { mutableStateOf("") }
    var unit by rememberSaveable { mutableStateOf("Stück") }
    var tax by rememberSaveable { mutableStateOf("STANDARD") }
    var error by remember { mutableStateOf<String?>(null) }
    val form = de.chc.rechnung.ui.components.rememberKontorSave(true)
    var saving by form
    LaunchedEffect(saving) {
        if (!saving) return@LaunchedEffect
        val a = form.ask { app.source.saveArticle(C.ArticleUse(0, name.trim(), unit.trim().ifBlank { "Stück" }, tax)) }
        saving = false
        if (a.ok) onSaved(a.value!!.id) else error = a.error
    }
    val nameFocus = remember { FocusRequester() }
    FormScreen("Neuer Artikel", onBack, saveEnabled = !saving, open = openPoints(name.isBlank() to OpenPoint("Bezeichnung", nameFocus)), onSave = { error = null; saving = true }, error = error) {
        Text("Für Artikel, die Sie nur einkaufen. Was Sie auch verkaufen, legen Sie in Kontor an – es erscheint dann hier, sobald Sie eine Bezugsquelle eintragen.",
            style = MaterialTheme.typography.bodyMedium)
        Field("Bezeichnung *", name, Modifier.fillMaxWidth().focusRequester(nameFocus)) { name = it }
        Field("Einheit", unit, supporting = "z. B. Stück, Liter, Festmeter, Packung") { unit = it }
        Section("Steuersatz")
        ChoiceRow(TAX_RATES.map { it.first }, tax, ::taxLabel, { tax = it })
    }
}

/** A source: supplier, price, pack; „bevorzugt“ sets the article's purchase price in Kontor. */
@Composable
fun SourceEditorScreen(id: Long, articleId: Long, onBack: () -> Unit, onSaved: () -> Unit) {
    val app = einkaufApp()
    /** null = not read (yet). */
    var suppliers by remember { mutableStateOf<List<C.Supplier>?>(null) }
    var article by remember { mutableStateOf<C.Article?>(null) }
    var base by remember { mutableStateOf<C.Source?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var gone by remember { mutableStateOf(false) }
    var supplierId by rememberSaveable { mutableStateOf<Long?>(null) }
    var itemNo by rememberSaveable { mutableStateOf("") }
    var price by rememberSaveable { mutableStateOf("") }
    var packUnit by rememberSaveable { mutableStateOf("") }
    var packQty by rememberSaveable { mutableStateOf("1") }
    var preferred by rememberSaveable { mutableStateOf(false) }
    var notes by rememberSaveable { mutableStateOf("") }
    var leadTime by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val form = de.chc.rechnung.ui.components.rememberKontorSave(id == 0L)
    var saving by form
    var deleting by remember { mutableStateOf(false) }
    var askDelete by remember { mutableStateOf(false) }
    /** The fields are filled once; a rebuilt screen (rotation, background) keeps what was typed. */
    var filled by rememberSaveable { mutableStateOf(false) }
    val retries = kontorRetries()
    LaunchedEffect(id, articleId, retries) {
        app.source.suppliers()?.let { suppliers = it }
        app.source.articles(all = true)?.let { all ->
            article = all.firstOrNull { it.id == articleId }
            gone = article == null || (id != 0L && article?.sources?.none { it.id == id } == true)
        }
        val s = article?.sources?.firstOrNull { it.id == id }
        if (s != null) base = s
        if (!filled && s != null) {
            filled = true
            supplierId = s.supplierId; itemNo = s.supplierItemNumber; price = Money.field(s.purchasePriceNet)
            packUnit = s.packUnit; packQty = Money.qtyField(s.packQuantity).ifBlank { "1" }; preferred = s.preferred; notes = s.notes
            leadTime = s.leadTimeDays?.toString().orEmpty()
        } else if (!filled && id == 0L && article != null) {
            filled = true
            preferred = preferred || article?.sources.isNullOrEmpty() // the first source is the preferred one
        }
        loaded = true
    }
    LaunchedEffect(saving) {
        if (!saving) return@LaunchedEffect
        val s = (base ?: C.Source(0, articleId, 0, purchasePriceNet = "0")).copy(
            supplierId = supplierId ?: 0, supplierItemNumber = itemNo.trim(), purchasePriceNet = Money.wire(Money.parse(price)) ?: "0.00",
            packUnit = packUnit.trim(), packQuantity = Money.wireQty(Money.parse(packQty)?.takeIf { it.signum() > 0 }) ?: "1",
            preferred = preferred, priceDate = LocalDate.now().toString().takeIf { base?.purchasePriceNet != Money.wire(Money.parse(price)) } ?: base?.priceDate,
            notes = notes.trim(), leadTimeDays = leadTime.trim().toIntOrNull(),
        )
        val a = form.ask { app.source.saveSource(s) }
        saving = false
        if (a.ok) onSaved() else error = a.error
    }
    LaunchedEffect(deleting) {
        if (!deleting) return@LaunchedEffect
        val a = app.source.deleteSource(id)
        deleting = false
        if (a.ok) onSaved() else error = a.error
    }
    val ready = !saving && !deleting && (if (id == 0L) article != null else base != null)
    val priceFocus = remember { FocusRequester() }
    if (id != 0L && !filled) {
        WaitingScreen("Bezugsquelle", onBack, when {
            !loaded -> null
            gone -> "Diese Bezugsquelle ist in Kontor gerade nicht zu finden."
            else -> "Die Bezugsquelle erscheint hier, sobald Kontor antwortet."
        })
        return
    }
    FormScreen(if (id == 0L) "Neue Bezugsquelle" else "Bezugsquelle", onBack, saveEnabled = ready, onSave = { error = null; saving = true }, error = error,
        open = openPoints((supplierId == null) to OpenPoint("Lieferant"), (Money.parse(price) == null) to OpenPoint("Einkaufspreis", priceFocus)),
        extra = { if (id != 0L) TextButton(onClick = { askDelete = true }, modifier = Modifier.fillMaxWidth()) { Text("Bezugsquelle entfernen") } }) {
        article?.let { Text(it.name, style = MaterialTheme.typography.titleMedium) }
        if (article == null && loaded) Text("Speichern können Sie, sobald Kontor antwortet.", style = MaterialTheme.typography.bodyMedium)
        if (suppliers?.isEmpty() == true) Text("Legen Sie zuerst unter „Lieferanten“ an, bei wem Sie kaufen.", style = MaterialTheme.typography.bodyMedium)
        if (suppliers == null && loaded) Text("Ihre Lieferanten erscheinen hier, sobald Kontor antwortet.", style = MaterialTheme.typography.bodyMedium)
        SelectField("Lieferant *", suppliers.orEmpty(), suppliers?.firstOrNull { it.id == supplierId }, { it.name }, { supplierId = it.id },
            placeholder = if (suppliers == null && supplierId != null) "Gewählt – der Name folgt" else "Bitte wählen",
            emptyText = if (suppliers == null) "Kontor hat noch nicht geantwortet" else null)
        Field("Einkaufspreis netto (€) *", price, Modifier.fillMaxWidth().focusRequester(priceFocus), number = true) { price = it }
        SideBySide(fieldSide("Packeinheit", "z. B. Kanister"), fieldSide("Menge je Pack", article?.unit)) {
            Field("Packeinheit", packUnit, supporting = "z. B. Kanister") { packUnit = it }
            Field("Menge je Pack", packQty, number = true, supporting = article?.unit) { packQty = it }
        }
        SideBySide(fieldSide("Artikelnummer beim Lieferanten"), fieldSide("Lieferzeit (Tage)"), firstWeight = 2f) {
            Field("Artikelnummer beim Lieferanten", itemNo) { itemNo = it }
            Field("Lieferzeit (Tage)", leadTime, number = true) { leadTime = it }
        }
        base?.lastPaidNet?.let { Text("Zuletzt bezahlt: ${Money.euro(it)}" + (base?.lastPaidDate?.let { d -> " am ${deDate(d)}" } ?: ""), style = MaterialTheme.typography.bodySmall) }
        // The whole row toggles (bigger target, one TalkBack element: label + state).
        Row(verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().toggleable(preferred, role = Role.Switch) { preferred = it }.padding(vertical = 4.dp)) {
            Column(Modifier.weight(1f)) {
                Text("Bevorzugte Bezugsquelle", style = MaterialTheme.typography.bodyLarge)
                Text("Ihr Einkaufspreis in Kontor kommt von hier.", style = MaterialTheme.typography.bodySmall)
            }
            Switch(preferred, null)
        }
        Field("Notizen", notes, singleLine = false) { notes = it }
    }
    // ui-rules 6 and 7: the prices of this source are gone for good, and the button names the action.
    if (askDelete) de.chc.rechnung.ui.components.LoudConfirmDialog(
        title = "Bezugsquelle entfernen?",
        confirmLabel = "Bezugsquelle entfernen",
        onConfirm = { askDelete = false; deleting = true },
        onDismiss = { askDelete = false },
    ) { Text("Preis und Angaben dieser Bezugsquelle werden gelöscht. Der Lieferant und der Artikel bleiben erhalten.") }
}
