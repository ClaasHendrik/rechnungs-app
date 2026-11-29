package de.chc.rechnung.ui.screens
import de.chc.rechnung.ui.components.AlertDialog
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.IconButton

import androidx.compose.foundation.clickable
import de.chc.rechnung.ui.components.OutlinedTextField
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.chc.rechnung.data.AttributeCategory
import de.chc.rechnung.data.AttributeJson
import de.chc.rechnung.data.AttributeOption
import de.chc.rechnung.data.AttributeValue
import de.chc.rechnung.data.Product
import de.chc.rechnung.domain.CatalogCategories
import de.chc.rechnung.domain.PriceMatrix
import de.chc.rechnung.domain.PriceMatrixGroups
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/**
 * "Basisdaten ändern" — one hub for the master data the rest of the app is
 * built from: Vordrucke (with photo/PDF import), the three price-matrix axes
 * (Holzarten, Qualitäten, Lieferarten), and generating price-list entries
 * from them. Reached from Einstellungen rather than as a 6th bottom tab.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BasisdatenScreen(
    onBack: () -> Unit,
    onOpenTemplates: () -> Unit,
    onOpenCatalog: (catalogName: String) -> Unit,
    onOpenProducts: () -> Unit
) {
    val app = rechnungApp()
    val categories by app.database.attributeCategoryDao().observeAll().collectAsState(initial = emptyList())
    val allOptions by app.database.attributeOptionDao().observeAll().collectAsState(initial = emptyList())
    val products by app.database.productDao().observeAll().collectAsState(initial = emptyList())
    // Keep the price list in step whenever the catalogs change (also when they were edited elsewhere, e.g. under Merkmale).
    // 0.7.1: whether the price table still has Lieferart as an axis (only before the Lieferzonen conversion).
    var usesDelivery by remember { mutableStateOf(false) }
    LaunchedEffect(allOptions, categories) {
        PriceMatrixGroups.ensureBrennholz(app.database)
        PriceMatrix.syncAll(app.database)
        val delivery = CatalogCategories.find(categories, CatalogCategories.DELIVERY_OPTION)
        usesDelivery = delivery != null && app.database.priceMatrixGroupDao().getAll().any { it.axis2CategoryId == delivery.id || it.axis1CategoryId == delivery.id }
    }

    fun countFor(name: String): Int {
        val cat = CatalogCategories.find(categories, name) ?: return 0
        return allOptions.count { it.categoryId == cat.id }
    }

    val woodCount = countFor(CatalogCategories.WOOD_TYPE)
    val qualityCount = countFor(CatalogCategories.QUALITY)
    val deliveryCount = countFor(CatalogCategories.DELIVERY_OPTION)
    val combinations = woodCount * qualityCount * (if (usesDelivery) deliveryCount else 1)
    val missingPrices = remember(products, categories, allOptions, usesDelivery) {
        val wood = CatalogCategories.find(categories, CatalogCategories.WOOD_TYPE)
        val quality = CatalogCategories.find(categories, CatalogCategories.QUALITY)
        val delivery = CatalogCategories.find(categories, CatalogCategories.DELIVERY_OPTION)
        if (wood == null || quality == null) 0 else {
            fun hasAllThree(p: Product): Boolean {
                val values = AttributeJson.decode(p.attributeValuesJson)
                return values[wood.id] is AttributeValue.SelectOption &&
                    values[quality.id] is AttributeValue.SelectOption &&
                    (!usesDelivery || delivery == null || values[delivery.id] is AttributeValue.SelectOption)
            }
            products.count { hasAllThree(it) && it.defaultUnitPriceNet <= 0.0 }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Basisdaten ändern") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } }
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Vordruck", fontWeight = FontWeight.Bold)
            HubCard(
                title = "Vordrucke",
                subtitle = "Formular fotografieren oder als PDF/JPG importieren und Feldpositionen kalibrieren",
                onClick = onOpenTemplates
            )

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("Preismatrix", fontWeight = FontWeight.Bold)
            Text(
                if (usesDelivery) "Jede Kombination aus Holzart × Qualität × Lieferart wird zu einem eigenen Eintrag in der Preisliste (Produkte), dem Sie dort einen Preis geben."
                else "Jede Kombination aus Holzart × Qualität wird zu einem eigenen Eintrag in der Preisliste (Produkte). Die Lieferung berechnen Sie als eigene Position nach Entfernung (Produkte: „Lieferung bis … km“).",
                style = MaterialTheme.typography.bodySmall
            )
            HubCard("Holzarten", entriesLabel(woodCount)) { onOpenCatalog(CatalogCategories.WOOD_TYPE) }
            HubCard("Qualitäten", entriesLabel(qualityCount)) { onOpenCatalog(CatalogCategories.QUALITY) }
            if (usesDelivery) HubCard("Lieferarten", entriesLabel(deliveryCount)) { onOpenCatalog(CatalogCategories.DELIVERY_OPTION) }

            Card {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (combinations > 0) (if (usesDelivery) "$woodCount × $qualityCount × $deliveryCount" else "$woodCount × $qualityCount") + " = $combinations Kombinationen"
                        else "Für die Preismatrix braucht jede der drei Listen mindestens einen Eintrag.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (combinations > 0 && missingPrices > 0) {
                        Text(
                            "Noch ohne Preis: $missingPrices",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Text(
                        "Die Preisliste unter \"Produkte\" passt sich automatisch an: neue Einträge erscheinen dort sofort, umbenannte werden umbenannt, gelöschte verschwinden. Bereits eingetragene Preise bleiben erhalten.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(onClick = onOpenProducts, enabled = combinations > 0, modifier = Modifier.fillMaxWidth()) { Text("Preise unter Produkte eintragen") }
                }
            }
        }
    }
}

private fun entriesLabel(n: Int) = when (n) {
    0 -> "Noch keine Einträge"
    1 -> "1 Eintrag"
    else -> "$n Einträge"
}

@Composable
private fun HubCard(title: String, subtitle: String, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null)
        }
    }
}

/**
 * Simple add / rename / delete list for one catalog (Holzarten, Qualitäten or
 * Lieferarten). Backed by the normal category/option tables, so entries made
 * here also show up under Produkte → Merkmale, and vice versa.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogOptionsScreen(catalogName: String, onBack: () -> Unit) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    var category by remember { mutableStateOf<AttributeCategory?>(null) }
    LaunchedEffect(catalogName) { category = CatalogCategories.ensureCategory(app.database, catalogName) }

    val options by remember(category?.id) {
        category?.let { app.database.attributeOptionDao().observeForCategory(it.id) } ?: flowOf(emptyList())
    }.collectAsState(initial = emptyList())

    var newLabel by remember { mutableStateOf("") }
    var renaming by remember { mutableStateOf<AttributeOption?>(null) }
    var deleting by remember { mutableStateOf<AttributeOption?>(null) }

    val (title, example) = when (catalogName) {
        CatalogCategories.WOOD_TYPE -> "Holzarten" to "z. B. Buche"
        CatalogCategories.QUALITY -> "Qualitäten" to "z. B. ofenfertig (trocken)"
        CatalogCategories.DELIVERY_OPTION -> "Lieferarten" to "z. B. Lieferung bis 20 km"
        else -> catalogName to ""
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            category?.let { c ->
                if (!c.name.equals(catalogName, ignoreCase = true)) {
                    Text(
                        "Verwendet Ihre bestehende Kategorie \"${c.name}\".",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newLabel,
                    onValueChange = { newLabel = it },
                    label = { Text("Neuer Eintrag ($example)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        val c = category ?: return@TextButton
                        val label = newLabel.trim()
                        if (label.isBlank() || options.any { it.label.equals(label, ignoreCase = true) }) return@TextButton
                        scope.launch {
                            val order = app.database.attributeOptionDao().nextSortOrder(c.id)
                            app.database.attributeOptionDao().upsert(AttributeOption(categoryId = c.id, label = label, sortOrder = order))
                            PriceMatrix.syncAll(app.database)
                            newLabel = ""
                        }
                    },
                    enabled = category != null && newLabel.isNotBlank() &&
                        options.none { it.label.equals(newLabel.trim(), ignoreCase = true) }
                ) { Text("Hinzufügen") }
            }
            HorizontalDivider()
            if (options.isEmpty()) {
                Text("Noch keine Einträge.", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(options, key = { it.id }) { option ->
                        ListItem(
                            headlineContent = { Text(option.label) },
                            trailingContent = {
                                Row {
                                    IconButton(onClick = { renaming = option }) { Icon(Icons.Filled.Edit, contentDescription = "Umbenennen") }
                                    IconButton(onClick = { deleting = option }) { Icon(Icons.Filled.Delete, contentDescription = "Löschen") }
                                }
                            }
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    renaming?.let { option ->
        var text by remember(option.id) { mutableStateOf(option.label) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("Umbenennen") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text(
                        "Die passenden Einträge unter Produkte werden automatisch mit umbenannt; ihre Preise bleiben erhalten.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            app.database.attributeOptionDao().upsert(option.copy(label = text.trim()))
                            PriceMatrix.syncAll(app.database)
                            renaming = null
                        }
                    },
                    enabled = text.isNotBlank()
                ) { Text("Speichern") }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("Abbrechen") } }
        )
    }

    deleting?.let { option ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("\"${option.label}\" löschen?") },
            text = {
                Text("Verschwindet aus der Auswahl, und die zugehörigen Einträge der Preisliste werden entfernt. Bereits geschriebene Rechnungen bleiben unverändert.")
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        app.database.attributeOptionDao().delete(option)
                        PriceMatrix.syncAll(app.database)
                        deleting = null
                    }
                }) { Text("Löschen") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Abbrechen") } }
        )
    }
}
