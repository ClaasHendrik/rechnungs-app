package de.chc.rechnung.ui.screens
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
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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

private val eurFmt = NumberFormat.getCurrencyInstance(Locale.GERMANY)

/** Whether the product's price field represents net (as stored) or a target gross/customer-facing price that net gets back-calculated from. UI-only — [Product] always stores net. */
private enum class ProductPriceEntryMode { NET, GROSS }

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

    // Still specifically the "Brennholz" group for this card-per-wood-type layout (3 fixed axes:
    // wood=cards, quality=rows, delivery=columns) — generalizing this to any group/axis count is 0.7's F2.
    val axes = remember(categories, allOptions, units, groups) {
        val wood = CatalogCategories.find(categories, CatalogCategories.WOOD_TYPE) ?: return@remember null
        val group = groups.firstOrNull { it.axis0CategoryId == wood.id } ?: return@remember null
        val unit = units.firstOrNull { it.id == group.unitId } ?: return@remember null
        val axisList = listOfNotNull(group.axis0CategoryId, group.axis1CategoryId, group.axis2CategoryId).map { id ->
            val cat = categories.firstOrNull { it.id == id } ?: return@remember null
            PriceMatrix.Axis(cat, optionsByCategory[id].orEmpty())
        }
        if (axisList.size < 3) null else PriceMatrix.Axes(group, unit, axisList)
    }
    val matrixProducts = remember(products, axes) {
        if (axes == null) emptyMap() else products.mapNotNull { p -> PriceMatrix.keyOf(p, axes)?.let { it to p } }.toMap()
    }
    val otherProducts = remember(products, axes) {
        if (axes == null) products else products.filter { PriceMatrix.keyOf(it, axes) == null }
    }
    val matrixReady = axes != null && axes.combinations > 0
    val kleinunternehmer = settings.isKleinunternehmer
    val missing = matrixProducts.values.count { it.defaultUnitPriceNet <= 0.0 }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Produkte") },
                navigationIcon = { if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } },
                actions = {
                    IconButton(onClick = onOpenCategories) { Icon(Icons.Filled.Tune, contentDescription = "Merkmale/Kategorien verwalten") }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { onOpenProduct(0L) }) { Icon(Icons.Filled.Add, contentDescription = "Weitere Position anlegen") }
        }
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(bottom = 96.dp)) {
            item {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Preismatrix", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    if (!matrixReady) {
                        Text(
                            "Legen Sie unter Basisdaten Holzarten, Qualitäten und Lieferarten an – jede Kombination erscheint dann hier automatisch, und Sie tragen nur noch den Preis ein.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedButton(onClick = onOpenBasisdaten) { Text("Zu den Basisdaten") }
                    } else {
                        Text(
                            if (kleinunternehmer) "Preis je Einheit eintippen — wird sofort gespeichert. (Kleinunternehmer: ohne Umsatzsteuer.)"
                            else "Preis je Einheit eintippen — wird sofort gespeichert.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (!kleinunternehmer) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Preise als:", style = MaterialTheme.typography.bodySmall)
                                FilterChip(selected = priceMode == ProductPriceEntryMode.GROSS, onClick = { priceMode = ProductPriceEntryMode.GROSS }, label = { Text("Brutto (Endpreis)") })
                                FilterChip(selected = priceMode == ProductPriceEntryMode.NET, onClick = { priceMode = ProductPriceEntryMode.NET }, label = { Text("Netto") })
                            }
                        }
                        if (missing > 0) {
                            Text("Noch ohne Preis: $missing", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            if (matrixReady && axes != null) {
                // One eager block, not lazy items: keyboard Tab/Enter navigation (below) needs every
                // cell's FocusRequester already composed, including cells not currently on screen.
                // Steven-scale matrices (a handful of wood types × qualities × delivery options) make
                // this cheap; a market-version matrix with hundreds of cells would need to revisit this.
                item {
                    val cellFocus = remember(axes) {
                        val woods = axes.axes[0].options.size; val qualities = axes.axes[1].options.size; val deliveries = axes.axes[2].options.size
                        val map = HashMap<Triple<Int, Int, Int>, FocusRequester>()
                        for (wi in 0 until woods) for (qi in 0 until qualities) for (di in 0 until deliveries) map[Triple(wi, qi, di)] = FocusRequester()
                        map
                    }
                    Column {
                        axes.axes[0].options.forEachIndexed { wi, wood ->
                            PriceMatrixCard(
                                wood = wood, woodIndex = wi, axes = axes, products = matrixProducts, cellFocus = cellFocus,
                                mode = if (kleinunternehmer) ProductPriceEntryMode.NET else priceMode,
                                kleinunternehmer = kleinunternehmer,
                                onPriceChange = { product, net -> app.database.productDao().upsert(product.copy(defaultUnitPriceNet = net)) }
                            )
                        }
                    }
                }
                item {
                    TextButton(onClick = { showMatrixAsList = !showMatrixAsList }, modifier = Modifier.padding(horizontal = 8.dp)) {
                        Text(if (showMatrixAsList) "Einzelansicht der Matrix ausblenden" else "Matrix-Einträge einzeln bearbeiten (Einheit, Steuersatz)")
                    }
                }
                if (showMatrixAsList) {
                    items(matrixProducts.values.sortedBy { it.name.lowercase() }, key = { "m-${it.id}" }) { product ->
                        ProductListRow(product, categories, optionsByCategory, product.id == selectedId, onClick = { onOpenProduct(product.id) }, onDuplicate = { onOpenProduct(-product.id) })
                    }
                }
            }
            item {
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Weitere Positionen", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Alles außerhalb der Matrix, z. B. Anfahrt, Anzündholz, Sägen vor Ort — mit + anlegen.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            if (otherProducts.isEmpty()) {
                item { Text("Noch keine weiteren Positionen.", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium) }
            } else {
                items(otherProducts, key = { "o-${it.id}" }) { product ->
                    ProductListRow(product, categories, optionsByCategory, product.id == selectedId, onClick = { onOpenProduct(product.id) }, onDuplicate = { onOpenProduct(-product.id) })
                }
            }
        }
    }
}

@Composable
private fun ProductListRow(
    product: Product,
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
            Text(
                listOf("${eurFmt.format(product.defaultUnitPriceNet)} netto / ${product.unit}", product.defaultTaxRate.label, summary)
                    .filter { it.isNotBlank() }.joinToString(" · ")
            )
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
 * The whole matrix's keyboard order: Tab goes right, wrapping from the last
 * delivery column into the next quality row, and from a card's last cell
 * into the next wood card's first cell (spec §4.5). [delta] is +1 for Tab,
 * -1 for Shift+Tab.
 */
internal fun tabTarget(axes: PriceMatrix.Axes, wi: Int, qi: Int, di: Int, delta: Int): Triple<Int, Int, Int> {
    val qualities = axes.axes[1].options.size
    val deliveries = axes.axes[2].options.size
    val total = axes.axes[0].options.size * qualities * deliveries
    var flat = (wi * qualities + qi) * deliveries + di + delta
    flat = ((flat % total) + total) % total
    return Triple(flat / (deliveries * qualities), (flat / deliveries) % qualities, flat % deliveries)
}

/** Enter goes to the cell below (same delivery column); past a card's last row, into the next card's first row. */
internal fun enterTarget(axes: PriceMatrix.Axes, wi: Int, qi: Int, di: Int): Triple<Int, Int, Int> {
    val qualities = axes.axes[1].options.size
    return if (qi + 1 < qualities) Triple(wi, qi + 1, di) else Triple((wi + 1) % axes.axes[0].options.size, 0, di)
}

/** One card per wood type: rows = qualities, columns = delivery options, each cell an editable price. */
@Composable
private fun PriceMatrixCard(
    wood: de.chc.rechnung.data.AttributeOption,
    woodIndex: Int,
    axes: PriceMatrix.Axes,
    products: Map<PriceMatrix.Key, Product>,
    cellFocus: Map<Triple<Int, Int, Int>, FocusRequester>,
    mode: ProductPriceEntryMode,
    kleinunternehmer: Boolean,
    onPriceChange: suspend (Product, Double) -> Unit
) {
    val qualities = axes.axes[1].options
    val deliveries = axes.axes[2].options
    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("${wood.label} · € je ${axes.unit.label}", fontWeight = FontWeight.Bold)
            // Column headings may wrap onto up to 3 lines (D25), e.g. "Lieferung bis 10 km";
            // all headings share the height of the longest so the price rows stay aligned.
            val headerLines = deliveries.maxOfOrNull { d -> ((d.label.length + 11) / 12).coerceIn(1, 3) } ?: 1
            val headerHeight = (headerLines * 18 + 4).dp
            Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.Top) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.height(headerHeight))
                    qualities.forEach { q ->
                        Box(Modifier.height(56.dp).width(92.dp), contentAlignment = Alignment.CenterStart) {
                            Text(q.label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                deliveries.forEachIndexed { di, d ->
                    Column(Modifier.padding(start = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.height(headerHeight).width(104.dp), contentAlignment = Alignment.BottomStart) {
                            Text(d.label, style = MaterialTheme.typography.labelMedium, maxLines = 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        }
                        qualities.forEachIndexed { qi, q ->
                            val product = products[PriceMatrix.Key(listOf(wood.id, q.id, d.id))]
                            if (product == null) {
                                Box(
                                    Modifier.height(56.dp).width(104.dp)
                                        .border(1.dp, Color(0xFFE65100), androidx.compose.foundation.shape.RoundedCornerShape(4.dp)),
                                    contentAlignment = Alignment.Center
                                ) { Text("– fehlt –", style = MaterialTheme.typography.labelSmall, color = Color(0xFFE65100)) }
                            } else {
                                PriceCell(
                                    product = product, mode = mode, kleinunternehmer = kleinunternehmer, onPriceChange = onPriceChange,
                                    focusRequester = cellFocus[Triple(woodIndex, qi, di)],
                                    onTab = { delta -> cellFocus[tabTarget(axes, woodIndex, qi, di, delta)] },
                                    onEnter = { cellFocus[enterTarget(axes, woodIndex, qi, di)] }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PriceCell(
    product: Product,
    mode: ProductPriceEntryMode,
    kleinunternehmer: Boolean,
    onPriceChange: suspend (Product, Double) -> Unit,
    focusRequester: FocusRequester?,
    onTab: (delta: Int) -> FocusRequester?,
    onEnter: () -> FocusRequester?
) {
    val scope = rememberCoroutineScope()
    fun display(net: Double): String {
        if (net <= 0.0) return ""
        val value = if (mode == ProductPriceEntryMode.GROSS) TaxCalculator.grossFromNet(BigDecimal.valueOf(net), product.defaultTaxRate, kleinunternehmer) else BigDecimal.valueOf(net)
        return String.format(Locale.GERMANY, "%.2f", value)
    }
    // Local text, keyed by product + mode only: typing isn't overwritten by the database echoing the saved value back.
    var text by remember(product.id, mode) { mutableStateOf(display(product.defaultUnitPriceNet)) }
    var modifier = Modifier.width(104.dp).height(56.dp)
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
            text = input
            val entered = de.chc.rechnung.domain.Amounts.parse(input) ?: if (input.isBlank()) 0.0 else return@OutlinedTextField
            val net = if (mode == ProductPriceEntryMode.GROSS) TaxCalculator.netFromGross(BigDecimal.valueOf(entered), product.defaultTaxRate, kleinunternehmer).toDouble() else entered
            scope.launch { onPriceChange(product, net) }
        },
        placeholder = { Text("Preis") },
        singleLine = true,
        isError = text.isBlank(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier
    )
}
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProductEditorScreen(productId: Long, onDone: () -> Unit) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    var loaded by remember { mutableStateOf(false) }

    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("Stück") }
    var unitId by remember { mutableStateOf(0L) }
    var unitTypeFilter by remember { mutableStateOf(UnitType.COUNT) }
    var priceText by remember { mutableStateOf("0,00") }
    var priceEntryMode by remember { mutableStateOf(ProductPriceEntryMode.NET) }
    var grossPriceText by remember { mutableStateOf("0,00") }
    var taxRate by remember { mutableStateOf(TaxRateType.STANDARD) }
    var attributeValues by remember { mutableStateOf<Map<Long, AttributeValue>>(emptyMap()) }
    // productId < 0 means "new product, prefilled as a duplicate of -productId" (F3) — nothing
    // is saved under that source id; Speichern always inserts a fresh row (see saveProduct below).
    var isDuplicate by remember { mutableStateOf(false) }
    var duplicateSourceName by remember { mutableStateOf("") }
    val nameFocus = remember { FocusRequester() }

    val categories by app.database.attributeCategoryDao().observeAll().collectAsState(initial = emptyList())
    val optionsByCategory by app.database.attributeOptionDao().observeAll()
        .map { list -> list.groupBy { it.categoryId } }
        .collectAsState(initial = emptyMap())
    val units by app.database.unitDao().observeAll().collectAsState(initial = emptyList())
    val settings by app.settingsRepository.settingsFlow.collectAsState(initial = BusinessSettings())

    fun selectUnit(u: UnitEntity) {
        unitId = u.id; unit = u.label; unitTypeFilter = u.type
    }

    fun saveProduct() {
        if (name.isBlank()) return
        val price = de.chc.rechnung.domain.Amounts.parseOrZero(priceText)
        scope.launch {
            app.database.productDao().upsert(
                Product(
                    id = if (productId > 0L) productId else 0L,
                    name = name, description = description, unit = unit, unitId = unitId,
                    defaultUnitPriceNet = price, defaultTaxRate = taxRate,
                    attributeValuesJson = AttributeJson.encode(attributeValues)
                )
            )
            onDone()
        }
    }
    de.chc.rechnung.ui.input.OnShortcut(de.chc.rechnung.ui.input.Shortcut.SAVE, enabled = loaded) { saveProduct() }

    LaunchedEffect(productId) {
        de.chc.rechnung.domain.UnitSeeds.ensureSeeded(app.database)
        when {
            productId > 0L -> app.database.productDao().getById(productId)?.let { p ->
                name = p.name; description = p.description; unit = p.unit
                priceText = String.format(Locale.GERMANY, "%.2f", p.defaultUnitPriceNet)
                taxRate = p.defaultTaxRate
                attributeValues = AttributeJson.decode(p.attributeValuesJson)
                unitId = p.unitId
                app.database.unitDao().getById(p.unitId)?.let { unitTypeFilter = it.type }
            }
            productId < 0L -> app.database.productDao().getById(-productId)?.let { source ->
                name = "${source.name} (Kopie)"; description = source.description
                priceText = String.format(Locale.GERMANY, "%.2f", source.defaultUnitPriceNet)
                taxRate = source.defaultTaxRate
                attributeValues = de.chc.rechnung.domain.ProductDuplication.freeStandingAttributeValues(app.database, source)
                unitId = source.unitId
                app.database.unitDao().getById(source.unitId)?.let { unit = it.label; unitTypeFilter = it.type }
                isDuplicate = true; duplicateSourceName = source.name
            }
            else -> // New product: default to whatever unit is already selected (first load: the seeded "Stück").
                app.database.unitDao().findByLabel(unit)?.let { unitId = it.id; unitTypeFilter = it.type }
        }
        loaded = true
        if (isDuplicate) { kotlinx.coroutines.delay(30); runCatching { nameFocus.requestFocus() } }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (productId > 0L) "Produkt bearbeiten" else "Neues Produkt") },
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

            Text("Einheit", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UnitType.values().forEach { type ->
                    FilterChip(selected = unitTypeFilter == type, onClick = { unitTypeFilter = type }, label = { Text(type.label) })
                }
            }
            UnitPicker(units = units.filter { it.type == unitTypeFilter }, selectedId = unitId, onSelect = { selectUnit(it) }, onAddCustom = { label ->
                scope.launch {
                    val newUnit = UnitEntity(label = label, type = unitTypeFilter, isCustom = true, sortOrder = app.database.unitDao().nextSortOrder(unitTypeFilter))
                    val id = app.database.unitDao().upsert(newUnit)
                    selectUnit(newUnit.copy(id = id))
                }
            })

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Preis eingeben als:", style = MaterialTheme.typography.bodySmall)
                FilterChip(
                    selected = priceEntryMode == ProductPriceEntryMode.NET,
                    onClick = { priceEntryMode = ProductPriceEntryMode.NET },
                    label = { Text("Netto") }
                )
                FilterChip(
                    selected = priceEntryMode == ProductPriceEntryMode.GROSS,
                    onClick = {
                        val netVal = de.chc.rechnung.domain.Amounts.parseOrZero(priceText)
                        val gross = TaxCalculator.grossFromNet(BigDecimal.valueOf(netVal), taxRate, kleinunternehmer = false)
                        grossPriceText = String.format(Locale.GERMANY, "%.2f", gross)
                        priceEntryMode = ProductPriceEntryMode.GROSS
                    },
                    label = { Text("Brutto") }
                )
            }
            if (priceEntryMode == ProductPriceEntryMode.NET) {
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text("Preis netto (€)") },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                OutlinedTextField(
                    value = grossPriceText,
                    onValueChange = { input ->
                        grossPriceText = input
                        val grossVal = de.chc.rechnung.domain.Amounts.parseOrZero(input)
                        val net = TaxCalculator.netFromGross(BigDecimal.valueOf(grossVal), taxRate, kleinunternehmer = false)
                        priceText = String.format(Locale.GERMANY, "%.2f", net)
                    },
                    label = { Text("Preis brutto (inkl. USt.), z. B. Verkaufspreis") },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    supportingText = {
                        val netVal = de.chc.rechnung.domain.Amounts.parseOrZero(priceText)
                        Text("→ Netto: ${eurFmt.format(netVal)}")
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
                    if (priceEntryMode == ProductPriceEntryMode.GROSS) {
                        val grossVal = de.chc.rechnung.domain.Amounts.parseOrZero(grossPriceText)
                        val net = TaxCalculator.netFromGross(BigDecimal.valueOf(grossVal), rate, kleinunternehmer = false)
                        priceText = String.format(Locale.GERMANY, "%.2f", net)
                    }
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
                    "Noch keine Merkmale/Kategorien angelegt (z. B. Holzart, Stücklänge) — über das Regler-Symbol oben rechts auf der Produktliste erreichbar.",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { saveProduct() },
                enabled = name.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Speichern") }

            if (productId > 0L) {
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            app.database.productDao().getById(productId)?.let { app.database.productDao().delete(it) }
                            onDone()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Produkt löschen")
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
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        units.forEach { u ->
            FilterChip(selected = u.id == selectedId, onClick = { onSelect(u) }, label = { Text(u.label) })
        }
        FilterChip(selected = false, onClick = { showAddDialog = true }, label = { Text("+ eigene") })
    }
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
