package de.chc.rechnung.ui.screens

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import de.chc.rechnung.ui.components.actionButton
import de.chc.rechnung.ui.components.retain
import de.chc.rechnung.ui.components.valuesOf
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.components.AlertDialog
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.IconButton
import de.chc.rechnung.ui.components.FilterChip
import de.chc.rechnung.ui.components.FloatingActionButton

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import de.chc.rechnung.ui.components.OutlinedTextField
import de.chc.rechnung.domain.PriceMatrix
import de.chc.rechnung.domain.CatalogCategories
import de.chc.rechnung.domain.CatalogGroups
import de.chc.rechnung.data.BusinessSettings
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import de.chc.rechnung.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.chc.rechnung.data.AttributeJson
import de.chc.rechnung.data.AttributeValue
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.data.UnitEntity
import de.chc.rechnung.data.UnitType
import de.chc.rechnung.domain.AttributeFormatter
import de.chc.rechnung.domain.TaxCalculator
import de.chc.rechnung.ui.components.AttributeValuesEditor
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale
import de.chc.rechnung.ui.components.Card

private val eurFmt = NumberFormat.getCurrencyInstance(Locale.GERMANY)

/** Whether the product's price field represents net (as stored) or a target gross/customer-facing price that net gets back-calculated from. UI-only — [Product] always stores net. */
internal enum class ProductPriceEntryMode { NET, GROSS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductsScreen(
    onOpenProduct: (Long) -> Unit,
    onOpenCategories: () -> Unit,
    onOpenBasisdaten: () -> Unit = {},
    selectedId: Long? = null,
    /** Set when the list was opened from another screen (e.g. Optionen → Basisdaten): shows ← in the title bar (D26). */
    onBack: (() -> Unit)? = null
) {
    val app = rechnungApp()
    val products by app.database.productDao().observeAll().collectAsState(initial = emptyList())
    val categories by app.database.attributeCategoryDao().observeAll().collectAsState(initial = emptyList())
    val allOptions by app.database.attributeOptionDao().observeAll().collectAsState(initial = emptyList())
    val optionsByCategory = remember(allOptions) { allOptions.groupBy { it.categoryId } }
    val units by app.database.unitDao().observeAll().collectAsState(initial = emptyList())
    val groups by app.database.priceMatrixGroupDao().observeAll().collectAsState(initial = emptyList())
    val settings by app.settingsRepository.settingsFlow.collectAsState(initial = BusinessSettings())
    var priceMode by remember { mutableStateOf(ProductPriceEntryMode.GROSS) }
    var showMatrixAsList by remember { mutableStateOf(false) }

    // The price list follows the catalogs automatically (see PriceMatrix.sync).
    LaunchedEffect(allOptions, categories) {
        de.chc.rechnung.domain.PriceMatrixGroups.ensureBrennholz(app.database)
        PriceMatrix.syncAll(app.database)
    }

    // 0.8.0: every price table (any name, 1–3 characteristics) - no longer only a 3-axis "Brennholz" table.
    val tables = remember(categories, allOptions, units, groups) {
        groups.mapNotNull { group ->
            val unit = units.firstOrNull { it.id == group.unitId } ?: return@mapNotNull null
            val axisList = listOfNotNull(group.axis0CategoryId, group.axis1CategoryId, group.axis2CategoryId).map { id ->
                val cat = categories.firstOrNull { it.id == id } ?: return@mapNotNull null
                PriceMatrix.Axis(cat, optionsByCategory[id].orEmpty())
            }
            if (axisList.isEmpty()) null else PriceMatrix.Axes(group, unit, axisList)
        }
    }
    val productsByTable = remember(products, tables) {
        tables.associate { t -> t.group.id to products.mapNotNull { p -> PriceMatrix.keyOf(p, t)?.let { it to p } }.toMap() }
    }
    val matrixProducts = remember(productsByTable) { productsByTable.values.fold(emptyMap<PriceMatrix.Key, Product>()) { a, m -> a + m } }
    val inAnyTable = remember(productsByTable) { productsByTable.values.flatMap { it.values }.map { it.id }.toSet() }
    var tableDialog by remember { mutableStateOf<Pair<de.chc.rechnung.data.PriceMatrixGroup?, de.chc.rechnung.data.PriceMatrixGroup?>?>(null) }
    var deleting by remember { mutableStateOf<de.chc.rechnung.data.PriceMatrixGroup?>(null) }
    val scope2 = rememberCoroutineScope()
    // 0.8.0: the free product list is sortable by name or price, remembered.
    val sortScope = rememberCoroutineScope()
    val prodSort by app.settingsRepository.uiChoice("products_sort", "NAME").collectAsState(initial = "NAME")
    val prodDesc by app.settingsRepository.uiChoice("products_desc", "false").collectAsState(initial = "false")
    val otherProducts = remember(products, inAnyTable, prodSort, prodDesc) {
        val list = products.filter { it.id !in inAnyTable }
        val cmp: Comparator<de.chc.rechnung.data.Product> =
            if (prodSort == "PRICE") compareBy({ it.defaultUnitPriceNet }, { it.name.lowercase() }) else compareBy { it.name.lowercase() }
        list.sortedWith(if (prodDesc == "true") cmp.reversed() else cmp)
    }
    val matrixReady = tables.any { it.combinations > 0 }
    val kleinunternehmer = settings.isKleinunternehmer
    var showBulkPrice by remember { mutableStateOf(false) }
    // F14 (0.9.10): non-Kleinunternehmer confirm the 7 % preset for firewood and delivery once.
    var vatQuestion by remember { mutableStateOf(false) }
    var vatTick by remember { mutableStateOf(0) }
    LaunchedEffect(products, groups, kleinunternehmer, vatTick) { vatQuestion = de.chc.rechnung.domain.FirewoodVat.needsConfirmation(app) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Artikel & Leistungen") },
                navigationIcon = { if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } },
                actions = {
                    de.chc.rechnung.ui.components.SortMenu(
                        options = listOf("NAME", "PRICE"), selected = prodSort, descending = prodDesc == "true",
                        label = { if (it == "PRICE") "Preis" else "Name" },
                        onChange = { s, d -> sortScope.launch { app.settingsRepository.setUiChoice("products_sort", s); app.settingsRepository.setUiChoice("products_desc", d.toString()) } }
                    )
                    IconButton(onClick = onOpenCategories) { Icon(Icons.Filled.Tune, contentDescription = "Merkmale/Kategorien verwalten") }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { onOpenProduct(0L) }) { Icon(Icons.Filled.Add, contentDescription = "Neuen Artikel anlegen") }
        }
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(bottom = 96.dp)) {
            if (vatQuestion) item(key = "vat") {
                FirewoodVatCard(onDone = { vatTick++ })
            }
            item {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Preistabellen", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    if (!matrixReady) {
                        Text(
                            "Eine Preistabelle bildet aus 1 bis 3 Merkmalen alle Kombinationen – z. B. Sorte × Größe oder Holzart × Qualität. Jede Kombination wird ein Artikel, Sie tragen nur noch den Preis ein.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        Text(
                            if (kleinunternehmer) "Preis je Einheit eintippen — wird sofort gespeichert. (Kleinunternehmer: ohne Umsatzsteuer.)"
                            else "Preis je Einheit eintippen — wird sofort gespeichert.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (!kleinunternehmer) {
                            de.chc.rechnung.ui.components.SmallLabel("Preise als")
                            de.chc.rechnung.ui.components.ChoiceRow(listOf(ProductPriceEntryMode.GROSS, ProductPriceEntryMode.NET), priceMode, { if (it == ProductPriceEntryMode.GROSS) "Brutto (Endpreis)" else "Netto" }, { priceMode = it })
                        }
                    }
                }
            }
            tables.forEach { table ->
                val tableProducts = productsByTable[table.group.id].orEmpty()
                val missing = tableProducts.values.count { it.defaultUnitPriceNet <= 0.0 }
                item(key = "t-${table.group.id}") {
                    var menu by remember { mutableStateOf(false) }
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(table.group.name, fontWeight = FontWeight.Bold)
                            Text(
                                table.axes.joinToString(" × ") { it.category.name } + " · € je ${table.unit.label}" +
                                    (if (missing > 0) " · noch ohne Preis: $missing" else ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (missing > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "Preistabelle ${table.group.name}: Aktionen") }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(text = { Text("Name, Einheit, Steuersatz ändern") }, onClick = { menu = false; tableDialog = table.group to null })
                                DropdownMenuItem(text = { Text("Neue Tabelle aus dieser") }, onClick = { menu = false; tableDialog = null to table.group })
                                DropdownMenuItem(text = { Text("Tabelle löschen …") }, onClick = { menu = false; deleting = table.group })
                            }
                        }
                    }
                    if (table.combinations == 0) {
                        Text(
                            "Noch keine Einträge: Legen Sie unter Merkmale (Schieberegler oben) für ${table.axes.joinToString(", ") { "„" + it.category.name + "“" }} die Einträge an.",
                            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
                // One eager block per table, not lazy items: keyboard Tab/Enter navigation needs every
                // cell's FocusRequester already composed, including cells not currently on screen.
                if (table.combinations > 0) item(key = "m-${table.group.id}") {
                    val layout = remember(table) { MatrixLayout(table) }
                    val cellFocus = remember(table) {
                        val map = HashMap<Triple<Int, Int, Int>, FocusRequester>()
                        for (ci in 0 until layout.cards) for (ri in 0 until layout.rows) for (co in 0 until layout.cols) map[Triple(ci, ri, co)] = FocusRequester()
                        map
                    }
                    Column {
                        for (ci in 0 until layout.cards) {
                            PriceMatrixCard(
                                layout = layout, cardIndex = ci, products = tableProducts, cellFocus = cellFocus,
                                mode = if (kleinunternehmer) ProductPriceEntryMode.NET else priceMode,
                                kleinunternehmer = kleinunternehmer,
                                onPriceChange = { product, net -> ProductParts.savePrice(app.database, product.id, net) }
                            )
                        }
                    }
                }
            }
            item {
                de.chc.rechnung.ui.components.ButtonRow(Modifier.padding(horizontal = 8.dp)) {
                    OutlinedButton(onClick = { tableDialog = null to null }) { Icon(Icons.Filled.Add, contentDescription = null); Spacer(Modifier.width(4.dp)); Text("Neue Preistabelle") }
                    if (products.any { it.defaultUnitPriceNet > 0.0 }) OutlinedButton(onClick = { showBulkPrice = true }) { Text("Alle Preise ändern") }
                }
                Row(Modifier.padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (matrixReady) TextButton(onClick = { showMatrixAsList = !showMatrixAsList }) {
                        Text(if (showMatrixAsList) "Einzelansicht ausblenden" else "Tabellen-Einträge einzeln bearbeiten")
                    }
                }
            }
            if (showMatrixAsList) {
                items(matrixProducts.values.sortedBy { it.name.lowercase() }, key = { "ml-${it.id}" }) { product ->
                    ProductListRow(product, kleinunternehmer, categories, optionsByCategory, product.id == selectedId, onClick = { onOpenProduct(product.id) }, onDuplicate = { onOpenProduct(-product.id) })
                }
            }
            item {
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Leistungen & Zusatzkosten (z. B. Lieferung, Anfahrt)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Alles, was Sie regelmäßig berechnen und nicht in einer Preistabelle steht – auch Lieferung, Anfahrt, Arbeitszeit, Entsorgung oder Pfand. Einmal mit + anlegen, dann mit einem Tipp auf jede Rechnung, immer zum gleichen Preis.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            if (otherProducts.isEmpty()) {
                item { Text("Noch keine Leistungen angelegt. Tipp: Legen Sie Lieferung, Anfahrt & Co. hier an, statt sie jedes Mal als freie Zeile zu tippen – so vergessen Sie nichts und der Preis stimmt immer.", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium) }
            } else {
                // F2: grouped by Warengruppe once at least one product has one; ungrouped last.
                val sections = CatalogGroups.sections(otherProducts)
                sections.forEach { (group, list) ->
                    if (sections.size > 1 || group.isNotEmpty()) item(key = "g-$group") {
                        Text(
                            group.ifEmpty { "Ohne Warengruppe" },
                            Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 2.dp),
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary
                        )
                    }
                    items(list, key = { "o-${it.id}" }) { product ->
                        ProductListRow(product, kleinunternehmer, categories, optionsByCategory, product.id == selectedId, onClick = { onOpenProduct(product.id) }, onDuplicate = { onOpenProduct(-product.id) })
                    }
                }
            }
        }
    }
    if (showBulkPrice) BulkPriceDialog(
        products = products, tables = tables.map { it.group.id to it.group.name },
        tableOf = productsByTable.flatMap { (gid, m) -> m.values.map { it.id to gid } }.toMap(),
        kleinunternehmer = kleinunternehmer, onDismiss = { showBulkPrice = false }
    )
    tableDialog?.let { (existing, prefill) ->
        PriceTableDialog(existing = existing, prefill = prefill, onDismiss = { tableDialog = null }, onDone = { tableDialog = null })
    }
    deleting?.let { g ->
        de.chc.rechnung.ui.components.LoudConfirmDialog(
            title = "Preistabelle „${g.name}“ löschen?",
            confirmLabel = "Preistabelle löschen",
            onConfirm = { val gg = g; deleting = null; scope2.launch { de.chc.rechnung.domain.PriceTables.delete(app.database, gg) } },
            onDismiss = { deleting = null }
        ) {
            de.chc.rechnung.ui.components.CannotBeUndone()
            Text("Alle Einträge dieser Tabelle verschwinden aus der Preisliste. Rechnungen, Angebote und Aufträge bleiben unverändert – jede Position hat ihre eigene Kopie. Die Merkmale selbst bleiben erhalten.")
        }
    }
}

@Composable
private fun ProductListRow(
    product: Product,
    kleinunternehmer: Boolean,
    categories: List<de.chc.rechnung.data.AttributeCategory>,
    optionsByCategory: Map<Long, List<de.chc.rechnung.data.AttributeOption>>,
    selected: Boolean = false,
    onClick: () -> Unit,
    onDuplicate: () -> Unit
) {
    val values = remember(product.attributeValuesJson) { AttributeJson.decode(product.attributeValuesJson) }
    val summary = AttributeFormatter.compactSummary(values, categories, optionsByCategory)
        .takeUnless { AttributeFormatter.isCoveredBy(product.name, it) }.orEmpty()
    var showMenu by remember { mutableStateOf(false) }
    ListItem(
        headlineContent = { Text(product.name) },
        supportingContent = {
            Column {
                Text(
                    (if (kleinunternehmer) listOf("${eurFmt.format(product.defaultUnitPriceNet)} / ${product.unit}", summary)
                    else listOf("${eurFmt.format(product.defaultUnitPriceNet)} netto / ${product.unit}", product.defaultTaxRate.label, summary))
                        .filter { it.isNotBlank() }.joinToString(" · ")
                )
                if (de.chc.rechnung.domain.PriceHints.missingPrice(product)) {
                    Text("Preis noch nicht eingetragen", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                }
            }
        },
        trailingContent = {
            Box {
                IconButton(onClick = { showMenu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "Weitere Aktionen") }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(text = { Text("Duplizieren") }, onClick = { showMenu = false; onDuplicate() })
                }
            }
        },
        colors = if (selected) ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.secondaryContainer) else ListItemDefaults.colors(),
        modifier = Modifier.clickable(onClick = onClick)
    )
    HorizontalDivider()
}

/**
 * How a price table is laid out (0.8.0, 1–3 characteristics): 3 → one card per entry of the first,
 * rows = second, columns = third (as before); 2 → one grid, rows = first, columns = second;
 * 1 → one card with a row per entry. Keys keep the table's axis order.
 */
internal class MatrixLayout(val table: PriceMatrix.Axes) {
    val cardAxis = if (table.axes.size == 3) table.axes[0] else null
    val rowAxis = if (table.axes.size == 3) table.axes[1] else table.axes[0]
    val colAxis = when (table.axes.size) { 3 -> table.axes[2]; 2 -> table.axes[1]; else -> null }
    val cards get() = cardAxis?.options?.size ?: 1
    val rows get() = rowAxis.options.size
    val cols get() = colAxis?.options?.size ?: 1
    fun key(ci: Int, ri: Int, co: Int) = PriceMatrix.Key(listOfNotNull(cardAxis?.options?.get(ci)?.id, rowAxis.options[ri].id, colAxis?.options?.get(co)?.id))
}

/**
 * The whole table's keyboard order: Tab goes right, wrapping from the last column into the next
 * row, and from a card's last cell into the next card's first cell (spec §4.5). [delta] is +1 for
 * Tab, -1 for Shift+Tab.
 */
internal fun tabTarget(axes: PriceMatrix.Axes, wi: Int, qi: Int, di: Int, delta: Int): Triple<Int, Int, Int> {
    val l = MatrixLayout(axes)
    val total = l.cards * l.rows * l.cols
    var flat = (wi * l.rows + qi) * l.cols + di + delta
    flat = ((flat % total) + total) % total
    return Triple(flat / (l.cols * l.rows), (flat / l.cols) % l.rows, flat % l.cols)
}

/** Enter goes to the cell below (same column); past a card's last row, into the next card's first row. */
internal fun enterTarget(axes: PriceMatrix.Axes, wi: Int, qi: Int, di: Int): Triple<Int, Int, Int> {
    val l = MatrixLayout(axes)
    return if (qi + 1 < l.rows) Triple(wi, qi + 1, di) else Triple((wi + 1) % l.cards, 0, di)
}

/** One card per entry of the first characteristic (or one card for the whole table): rows × columns of prices. */
@Composable
private fun PriceMatrixCard(
    layout: MatrixLayout,
    cardIndex: Int,
    products: Map<PriceMatrix.Key, Product>,
    cellFocus: Map<Triple<Int, Int, Int>, FocusRequester>,
    mode: ProductPriceEntryMode,
    kleinunternehmer: Boolean,
    onPriceChange: suspend (Product, Double) -> Unit
) {
    val table = layout.table
    val rowsOpts = layout.rowAxis.options
    val colLabels = layout.colAxis?.options?.map { it.label } ?: listOf("Preis")
    Card(Modifier.fillMaxWidth().padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 6.dp)) {
        Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text((layout.cardAxis?.options?.get(cardIndex)?.label ?: table.group.name) + " · € je ${table.unit.label}", fontWeight = FontWeight.Bold)
            BoxWithConstraints {
                // Cells grow with the phone's text size; at normal size they are 104 × 56 dp as before.
                val density = LocalDensity.current
                val scale = density.fontScale.coerceAtLeast(1f)
                val cellWidth = maxOf(104.dp, 32.dp + 60.dp * scale) // „1.250,00“ fits; the next column still peeks in
                val cellHeight = 32.dp + 24.dp * scale
                // The row names give way where that makes every price column fit (two on a 360 dp phone).
                // With large text on a phone the table scrolls sideways, with one whole column beside the names.
                val room = maxWidth - (cellWidth + 8.dp) * colLabels.size
                val nameWidth = when {
                    room >= 96.dp -> minOf(room, 140.dp)
                    scale <= 1.15f -> 140.dp
                    else -> (maxWidth - cellWidth - 8.dp).coerceIn(96.dp, 140.dp)
                }
                val measurer = rememberTextMeasurer()
                fun textHeight(text: String, style: TextStyle, width: Dp, maxLines: Int): Dp = with(density) {
                    measurer.measure(text = text, style = style, maxLines = maxLines, constraints = Constraints(maxWidth = width.roundToPx())).size.height.toDp()
                }
                // Column headings may wrap onto up to 3 lines (D25); all share the height of the longest.
                val headerLines = colLabels.maxOfOrNull { d -> ((d.length + 11) / 12).coerceIn(1, 3) } ?: 1
                val headerStyle = MaterialTheme.typography.labelMedium
                val headerHeight = maxOf((headerLines * 18 + 4).dp, (colLabels.maxOfOrNull { textHeight(it, headerStyle, cellWidth, 3) } ?: 0.dp) + 4.dp)
                // Each row is as high as its field, or as its name where that needs more lines.
                val nameStyle = MaterialTheme.typography.bodyMedium
                val rowHeights = rowsOpts.map { maxOf(cellHeight, textHeight(it.label, nameStyle, nameWidth, Int.MAX_VALUE)) }
                Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.Top) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.height(headerHeight))
                        rowsOpts.forEachIndexed { ri, q ->
                            Box(Modifier.height(rowHeights[ri]).width(nameWidth), contentAlignment = Alignment.CenterStart) {
                                Text(q.label, style = nameStyle)
                            }
                        }
                    }
                    colLabels.forEachIndexed { co, label ->
                        Column(Modifier.padding(start = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.height(headerHeight).width(cellWidth), contentAlignment = Alignment.BottomStart) {
                                Text(label, style = headerStyle, maxLines = 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            }
                            rowsOpts.indices.forEach { ri ->
                                val product = products[layout.key(cardIndex, ri, co)]
                                if (product == null) {
                                    Box(
                                        Modifier.height(rowHeights[ri]).width(cellWidth)
                                            .border(1.dp, de.chc.rechnung.ui.theme.AppColors.current.warning, androidx.compose.foundation.shape.RoundedCornerShape(4.dp)),
                                        contentAlignment = Alignment.Center
                                    ) { Text("– fehlt –", style = MaterialTheme.typography.labelSmall, color = de.chc.rechnung.ui.theme.AppColors.current.warning) }
                                } else {
                                    PriceCell(
                                        product = product, width = cellWidth, height = rowHeights[ri], mode = mode, kleinunternehmer = kleinunternehmer, onPriceChange = onPriceChange,
                                        focusRequester = cellFocus[Triple(cardIndex, ri, co)],
                                        onTab = { delta -> cellFocus[tabTarget(table, cardIndex, ri, co, delta)] },
                                        onEnter = { cellFocus[enterTarget(table, cardIndex, ri, co)] }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PriceCell(
    product: Product,
    mode: ProductPriceEntryMode,
    kleinunternehmer: Boolean,
    onPriceChange: suspend (Product, Double) -> Unit,
    focusRequester: FocusRequester?,
    onTab: (delta: Int) -> FocusRequester?,
    onEnter: () -> FocusRequester?,
    width: Dp = 104.dp,
    height: Dp = 56.dp
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    fun display(net: Double): String {
        if (net <= 0.0) return ""
        val value = if (mode == ProductPriceEntryMode.GROSS) TaxCalculator.grossFromNet(BigDecimal.valueOf(net), product.defaultTaxRate, kleinunternehmer) else BigDecimal.valueOf(net)
        return String.format(Locale.GERMANY, "%.2f", value)
    }
    // Local text, keyed by product + mode only: typing isn't overwritten by the database echoing the saved value back.
    var text by remember(product.id, mode) { mutableStateOf(display(product.defaultUnitPriceNet)) }
    // The price as it was before this typing began (the cell got the focus): what comes back if the typed number turns out impossible.
    var priceBefore by remember(product.id, mode) { mutableStateOf(product.defaultUnitPriceNet) }
    var focused by remember(product.id, mode) { mutableStateOf(false) }
    var modifier = Modifier.width(width).height(height).onFocusChanged {
        if (it.isFocused && !focused) priceBefore = product.defaultUnitPriceNet
        focused = it.isFocused
    }
    if (focusRequester != null) modifier = modifier.focusRequester(focusRequester)
    // Tab/Shift+Tab/Enter are intercepted here, before AppTextField's own onPreviewKeyEvent (which would
    // otherwise send Enter to the next field in declaration order, not "the cell below" - spec §5.4).
    modifier = modifier.onPreviewKeyEvent { e ->
        if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        when {
            e.key == Key.Tab && e.isShiftPressed -> { runCatching { onTab(-1)?.requestFocus() }; true }
            e.key == Key.Tab -> { runCatching { onTab(1)?.requestFocus() }; true }
            e.key == Key.Enter || e.key == Key.NumPadEnter -> { runCatching { onEnter()?.requestFocus() }; true }
            else -> false
        }
    }
    OutlinedTextField(
        value = text,
        onValueChange = { input ->
            // 771: a number that cannot be right is not stored – say so once, the red frame stays until it is corrected.
            if (!de.chc.rechnung.domain.Amounts.isAbsurdInput(text)) absurdHint(input, "Der Preis")?.let { toastOnMain(context, it, long = true) }
            text = input
            // The beginnings of an impossible number were plausible and are already stored: put the old price back.
            if (de.chc.rechnung.domain.Amounts.isAbsurdInput(input)) {
                scope.launch { onPriceChange(product, priceBefore) }
                return@OutlinedTextField
            }
            val entered = de.chc.rechnung.domain.Amounts.parse(input) ?: if (input.isBlank()) 0.0 else return@OutlinedTextField
            val net = if (mode == ProductPriceEntryMode.GROSS) TaxCalculator.netFromGross(BigDecimal.valueOf(entered), product.defaultTaxRate, kleinunternehmer).toDouble() else entered
            scope.launch { onPriceChange(product, net) }
        },
        placeholder = { Text("Preis") },
        singleLine = true,
        isError = de.chc.rechnung.domain.Amounts.parse(text) == null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier
    )
}
/** The article's net price (cents) behind a typed gross price; a number that cannot be right stays as typed ([netTextFromGross]). */
private fun articleNetText(grossText: String, rate: TaxRateType): String {
    if (de.chc.rechnung.domain.Amounts.isAbsurdInput(grossText)) return grossText
    val gross = BigDecimal.valueOf(de.chc.rechnung.domain.Amounts.parseOrZero(grossText))
    return String.format(Locale.GERMANY, "%.2f", TaxCalculator.netFromGross(gross, rate, kleinunternehmer = false))
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProductEditorScreen(productId: Long, onDone: () -> Unit) {
    val app = rechnungApp()
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var loaded by retain(id = "ProductsScreen.ProductEditorScreen.loaded") { mutableStateOf(false) }

    var name by retain(id = "ProductsScreen.ProductEditorScreen.name") { mutableStateOf("") }
    var description by retain(id = "ProductsScreen.ProductEditorScreen.description") { mutableStateOf("") }
    var unit by retain(id = "ProductsScreen.ProductEditorScreen.unit") { mutableStateOf("Stück") }
    var unitId by retain(id = "ProductsScreen.ProductEditorScreen.unitId") { mutableStateOf(0L) }
    var unitTypeFilter by retain(id = "ProductsScreen.ProductEditorScreen.unitTypeFilter") { mutableStateOf(UnitType.COUNT) }
    var priceText by retain(id = "ProductsScreen.ProductEditorScreen.priceText") { mutableStateOf("0,00") }
    var priceEntryMode by retain(id = "ProductsScreen.ProductEditorScreen.priceEntryMode") { mutableStateOf(ProductPriceEntryMode.NET) }
    var grossPriceText by retain(id = "ProductsScreen.ProductEditorScreen.grossPriceText") { mutableStateOf("0,00") }
    var taxRate by retain(id = "ProductsScreen.ProductEditorScreen.taxRate") { mutableStateOf(TaxRateType.STANDARD) }
    var attributeValues by retain(id = "ProductsScreen.ProductEditorScreen.attributeValues") { mutableStateOf<Map<Long, AttributeValue>>(emptyMap()) }
    var catalogGroup by retain(id = "ProductsScreen.ProductEditorScreen.catalogGroup") { mutableStateOf("") }
    // Einkauf A2/A3 (schema 38): what the article is for, and an optional net purchase price.
    var productUse by retain(id = "ProductsScreen.ProductEditorScreen.productUse") { mutableStateOf(de.chc.rechnung.data.ProductUse.VERKAUF) }
    var purchasePriceText by retain(id = "ProductsScreen.ProductEditorScreen.purchasePriceText") { mutableStateOf("") }
    // productId < 0 means "new product, prefilled as a duplicate of -productId" (F3) — nothing
    // is saved under that source id; Speichern always inserts a fresh row (see saveProduct below).
    var isDuplicate by retain(id = "ProductsScreen.ProductEditorScreen.isDuplicate") { mutableStateOf(false) }
    var duplicateSourceName by retain(id = "ProductsScreen.ProductEditorScreen.duplicateSourceName") { mutableStateOf("") }
    val nameFocus = remember { FocusRequester() }

    val categories by app.database.attributeCategoryDao().observeAll().collectAsState(initial = emptyList())
    val optionsByCategory by androidx.compose.runtime.remember(app.database) { app.database.attributeOptionDao().observeAll().map { list -> list.groupBy { it.categoryId } } }
        .collectAsState(initial = emptyMap())
    val units by app.database.unitDao().observeAll().collectAsState(initial = emptyList())
    val settings by app.settingsRepository.settingsFlow.collectAsState(initial = BusinessSettings())
    val allProducts by app.database.productDao().observeAll().collectAsState(initial = emptyList())
    val groupSuggestions = remember(allProducts) { CatalogGroups.suggestions(allProducts) }

    fun selectUnit(u: UnitEntity) {
        unitId = u.id; unit = u.label; unitTypeFilter = u.type
    }

    // 773: what the form started from, as plain text; only what differs from it is saved (see ChangedMeanwhile.kt).
    var startStored by retain(id = "ProductsScreen.ProductEditorScreen.startStored") { mutableStateOf<Map<String, String>?>(null) }
    var startInForm by retain(id = "ProductsScreen.ProductEditorScreen.startInForm") { mutableStateOf<Map<String, String>?>(null) }
    var clashes by remember { mutableStateOf<List<de.chc.rechnung.ui.components.Clash>>(emptyList()) }

    fun entered() = Product(
        id = if (productId > 0L) productId else 0L,
        name = name, description = description, unit = unit, unitId = unitId,
        defaultUnitPriceNet = de.chc.rechnung.domain.Amounts.parseOrZero(priceText), defaultTaxRate = taxRate,
        attributeValuesJson = AttributeJson.encode(attributeValues),
        catalogGroup = catalogGroup.trim(),
        productUse = productUse,
        purchasePriceNet = if (productUse.isBought) purchasePriceText.trim().takeIf { it.isNotEmpty() }?.let { de.chc.rechnung.domain.Amounts.parseOrZero(it) } else null
    )

    // Answers to an earlier question of the same save.
    var given by remember { mutableStateOf<Map<String, de.chc.rechnung.ui.components.ClashAnswer>>(emptyMap()) }
    // One save at a time: two quick taps stored a new article twice.
    val saving = de.chc.rechnung.ui.components.rememberOneSave<Boolean>("ProductsScreen.ProductEditorScreen", onSaved = { onDone() },
        onError = { toastOnMain(context, de.chc.rechnung.ui.components.ownReason(it) ?: "Der Artikel konnte nicht gespeichert werden. Bitte versuchen Sie es noch einmal.", long = true) })
    fun saveProduct(answers: Map<String, de.chc.rechnung.ui.components.ClashAnswer> = emptyMap()) {
        if (name.isBlank()) return
        // 770: a number that cannot be right is never stored as 0.
        val problem = absurdHint(priceText, "Der Preis") ?: if (productUse.isBought) absurdHint(purchasePriceText, "Der Einkaufspreis") else null
        if (problem != null) { toastOnMain(context, problem, long = true); return }
        val entered = entered()
        val parts = ProductParts.all(settings.isKleinunternehmer) { AttributeFormatter.compactSummary(AttributeJson.decode(it.attributeValuesJson), categories, optionsByCategory) }
        val start = de.chc.rechnung.ui.components.FormStart(startStored, startInForm)
        saving.start {
            val open = ProductParts.save(app.database, entered, parts, start, answers)
            clashes = open
            given = if (open.isEmpty()) emptyMap() else answers
            if (open.isEmpty()) true else null
        }
    }
    if (clashes.isNotEmpty()) de.chc.rechnung.ui.components.ChangedMeanwhileDialog(clashes, onBack = { clashes = emptyList() }) { clashes = emptyList(); saveProduct(given + it) }
    de.chc.rechnung.ui.input.OnShortcut(de.chc.rechnung.ui.input.Shortcut.SAVE, enabled = loaded) { saveProduct() }

    val draftLoaded = retain(id = "ProductsScreen.ProductEditorScreen.draftLoaded") { booleanArrayOf(false) }
    LaunchedEffect(productId) {
        if (draftLoaded[0]) return@LaunchedEffect // 721: kept draft – do not reload over it
        de.chc.rechnung.domain.UnitSeeds.ensureSeeded(app.database)
        when {
            productId > 0L -> app.database.productDao().getById(productId)?.let { p ->
                name = p.name; description = p.description; unit = p.unit
                priceText = String.format(Locale.GERMANY, "%.2f", p.defaultUnitPriceNet)
                taxRate = p.defaultTaxRate
                attributeValues = AttributeJson.decode(p.attributeValuesJson)
                catalogGroup = p.catalogGroup
                productUse = p.productUse
                purchasePriceText = p.purchasePriceNet?.let { String.format(Locale.GERMANY, "%.2f", it) } ?: ""
                unitId = p.unitId
                app.database.unitDao().getById(p.unitId)?.let { unitTypeFilter = it.type }
                val parts = ProductParts.all(false) { "" }
                startStored = parts.valuesOf(p); startInForm = parts.valuesOf(entered())
            }
            productId < 0L -> app.database.productDao().getById(-productId)?.let { source ->
                name = "${source.name} (Kopie)"; description = source.description
                priceText = String.format(Locale.GERMANY, "%.2f", source.defaultUnitPriceNet)
                taxRate = source.defaultTaxRate
                attributeValues = de.chc.rechnung.domain.ProductDuplication.freeStandingAttributeValues(app.database, source)
                unitId = source.unitId
                app.database.unitDao().getById(source.unitId)?.let { unit = it.label; unitTypeFilter = it.type }
                catalogGroup = source.catalogGroup
                productUse = source.productUse
                purchasePriceText = source.purchasePriceNet?.let { String.format(Locale.GERMANY, "%.2f", it) } ?: ""
                isDuplicate = true; duplicateSourceName = source.name
            }
            else -> // New product: default to whatever unit is already selected (first load: the seeded "Stück").
                app.database.unitDao().findByLabel(unit)?.let { unitId = it.id; unitTypeFilter = it.type }
        }
        loaded = true
        if (isDuplicate) { kotlinx.coroutines.delay(30); runCatching { nameFocus.requestFocus() } }
        draftLoaded[0] = true
    }
    // 744 (rule 3): unfinished input comes back; saving ends it.
    de.chc.rechnung.ui.components.DraftBaseline(loaded)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (productId > 0L) "Artikel bearbeiten" else "Neuer Artikel") },
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } }
            )
        }
    ) { padding ->
        if (!loaded) return@Scaffold
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isDuplicate) {
                Card {
                    Text(
                        "Kopie von „$duplicateSourceName“. Alles ist übernommen – nur ändern, was anders ist.",
                        Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            OutlinedTextField(
                value = name, onValueChange = { name = it }, label = { Text("Bezeichnung") },
                selectAllOnFocus = isDuplicate,
                modifier = Modifier.fillMaxWidth().focusRequester(nameFocus)
            )
            OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Beschreibung (optional)") }, modifier = Modifier.fillMaxWidth(), minLines = 2)

            // F2 (0.9.10): Warengruppe - groups the list and is a scope for "Alle Preise ändern".
            OutlinedTextField(
                value = catalogGroup, onValueChange = { catalogGroup = it },
                label = { Text("Warengruppe (optional)") },
                supportingText = { Text("Zum Ordnen der Liste und für „Alle Preise ändern“, z. B. Lieferung oder Dienstleistung.") },
                singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            val chips = groupSuggestions.filter { !it.equals(catalogGroup.trim(), ignoreCase = true) }
            if (chips.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                chips.forEach { g -> FilterChip(selected = false, onClick = { catalogGroup = g }, label = { Text(g) }) }
            }

            Text("Einheit", style = MaterialTheme.typography.titleSmall)
            de.chc.rechnung.ui.components.ChoiceRow(UnitType.values().toList(), unitTypeFilter, { it.label }, { unitTypeFilter = it })
            Spacer(Modifier.height(de.chc.rechnung.ui.components.Gap.s))
            UnitPicker(units = units.filter { it.type == unitTypeFilter }, selectedId = unitId, onSelect = { selectUnit(it) }, onAddCustom = { label ->
                scope.launch {
                    val newUnit = UnitEntity(label = label, type = unitTypeFilter, isCustom = true, sortOrder = app.database.unitDao().nextSortOrder(unitTypeFilter))
                    val id = app.database.unitDao().upsert(newUnit)
                    selectUnit(newUnit.copy(id = id))
                }
            })

            de.chc.rechnung.ui.components.SmallLabel("Dieser Artikel ist für")
            de.chc.rechnung.ui.components.ChoiceRow(de.chc.rechnung.data.ProductUse.values().toList(), productUse,
                { if (it == de.chc.rechnung.data.ProductUse.BEIDES) "beides" else it.label }, { productUse = it })
            if (productUse == de.chc.rechnung.data.ProductUse.EINKAUF) Text(
                "Nur Einkauf: erscheint nicht in der Artikelauswahl von Rechnungen, Angeboten und Aufträgen.",
                style = MaterialTheme.typography.bodySmall
            )
            if (productUse.isBought) OutlinedTextField(
                value = purchasePriceText,
                onValueChange = { purchasePriceText = it },
                label = { Text("Einkaufspreis netto (€, optional)") },
                isError = de.chc.rechnung.domain.Amounts.isAbsurdInput(purchasePriceText),
                supportingText = { Text(absurdHint(purchasePriceText, "Der Einkaufspreis") ?: "Pro $unit, ohne Umsatzsteuer") },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )

            // Under § 19 net and gross are the same, as in invoices (D35). Until 772 "Brutto" took the VAT of the hidden rate out of the price.
            if (!settings.isKleinunternehmer) {
                de.chc.rechnung.ui.components.SmallLabel("Preis eingeben als")
                de.chc.rechnung.ui.components.ChoiceRow(listOf(ProductPriceEntryMode.NET, ProductPriceEntryMode.GROSS), priceEntryMode, { if (it == ProductPriceEntryMode.NET) "Netto" else "Brutto" }, { m ->
                    if (m == ProductPriceEntryMode.GROSS) grossPriceText = grossTextFromNet(priceText, taxRate, false)
                    priceEntryMode = m
                })
            }
            if (settings.isKleinunternehmer || priceEntryMode == ProductPriceEntryMode.NET) {
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text(if (settings.isKleinunternehmer) "Preis je Einheit (€) – ohne USt (§ 19 UStG)" else "Preis netto (€)") },
                    isError = de.chc.rechnung.domain.Amounts.isAbsurdInput(priceText),
                    supportingText = absurdHint(priceText, "Der Preis")?.let { { Text(it) } },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                OutlinedTextField(
                    value = grossPriceText,
                    onValueChange = { input ->
                        grossPriceText = input
                        priceText = articleNetText(input, taxRate)
                    },
                    label = { Text("Preis brutto (inkl. USt.), z. B. Verkaufspreis") },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = de.chc.rechnung.domain.Amounts.isAbsurdInput(priceText),
                    supportingText = {
                        Text(absurdHint(priceText, "Der Preis") ?: "→ Netto: ${eurFmt.format(de.chc.rechnung.domain.Amounts.parseOrZero(priceText))}")
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (settings.isKleinunternehmer) {
                Text(
                    "Kleinunternehmer (§ 19 UStG): keine Umsatzsteuer – die Steuersatz-Wahl ist ausgeblendet.",
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                TaxRateDropdown(taxRate) { rate ->
                    // Keep the customer-facing gross price fixed when the rate
                    // changes in Brutto mode; only its net/tax split shifts.
                    if (priceEntryMode == ProductPriceEntryMode.GROSS) priceText = articleNetText(grossPriceText, rate)
                    taxRate = rate
                }
            }

            if (categories.isNotEmpty()) {
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                Text("Merkmale", style = MaterialTheme.typography.titleSmall)
                AttributeValuesEditor(
                    categories = categories,
                    optionsByCategory = optionsByCategory,
                    values = attributeValues,
                    onValuesChange = { attributeValues = it }
                )
            } else {
                Text(
                    "Noch keine Merkmale/Kategorien angelegt (z. B. Holzart, Stücklänge) — über das Regler-Symbol oben rechts auf der Artikelliste erreichbar.",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { saveProduct() },
                enabled = name.isNotBlank(),
                modifier = Modifier.actionButton()
            ) { de.chc.rechnung.ui.components.FitText("Speichern") }

            if (productId > 0L) {
                // ui-rules 7: loud warning first. Invoices, offers, orders and recurring plans copy their lines and
                // only lose the link; supply sources and stock history of the article go with it (database cascade).
                var askDelete by remember { mutableStateOf(false) }
                var einkaufToo by remember { mutableStateOf(false) }
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            einkaufToo = app.database.einkaufDao().sourcesFor(productId).isNotEmpty() ||
                                app.database.lagerDao().item(productId) != null
                            askDelete = true
                        }
                    },
                    modifier = Modifier.actionButton()
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Artikel löschen")
                }
                if (askDelete) de.chc.rechnung.ui.components.LoudConfirmDialog(
                    title = "Artikel löschen?",
                    confirmLabel = "Artikel löschen",
                    onConfirm = {
                        askDelete = false
                        scope.launch {
                            app.database.productDao().getById(productId)?.let { app.database.productDao().delete(it) }
                            onDone()
                        }
                    },
                    onDismiss = { askDelete = false }
                ) {
                    Text("Vorhandene Rechnungen, Angebote und Aufträge behalten ihre Positionen." +
                        if (einkaufToo) " Bezugsquellen und Lagerbestand dieses Artikels werden mit gelöscht." else "")
                    de.chc.rechnung.ui.components.CannotBeUndone()
                }
            }
        }
    }
}

/** Chip row of units of one type, plus "+ eigene" to add a new custom unit of that type (spec §4.3). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnitPicker(units: List<UnitEntity>, selectedId: Long, onSelect: (UnitEntity) -> Unit, onAddCustom: (String) -> Unit) {
    var showAddDialog by remember { mutableStateOf(false) }
    de.chc.rechnung.ui.components.ChoiceRow(units, units.firstOrNull { it.id == selectedId }, { it.label }, onSelect, extraLabel = "+ eigene", onExtra = { showAddDialog = true })
    if (showAddDialog) {
        var label by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Eigene Einheit") },
            text = { OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Bezeichnung") }, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                Button(onClick = { if (label.isNotBlank()) { onAddCustom(label.trim()); showAddDialog = false } }, enabled = label.isNotBlank()) { Text("Hinzufügen") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Abbrechen") } }
        )
    }
}

@Composable
fun TaxRateDropdown(selected: TaxRateType, onSelected: (TaxRateType) -> Unit) {
    de.chc.rechnung.ui.components.SelectField(
        label = "Steuersatz",
        options = TaxRateType.values().toList(),
        selected = selected,
        optionLabel = { it.label },
        onSelect = onSelected,
        modifier = Modifier.fillMaxWidth()
    )
}

/** Second line in the "Artikel wählen" pickers: attributes, net price, and a warning for a missing price (0.8.1). */
@Composable
fun ProductPickerSupporting(product: Product, summary: String) {
    Column {
        Text(listOf(summary, "${eurFmt.format(product.defaultUnitPriceNet)} / ${product.unit}").filter { it.isNotBlank() }.joinToString(" · "))
        if (de.chc.rechnung.domain.PriceHints.missingPrice(product)) {
            Text("Preis noch nicht eingetragen", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
        }
    }
}
