package de.chc.rechnung.ui.screens
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.TopAppBar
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
import de.chc.rechnung.ui.components.Text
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
    val groups by app.database.priceMatrixGroupDao().observeAll().collectAsState(initial = emptyList())
    val units by app.database.unitDao().observeAll().collectAsState(initial = emptyList())
    var newTable by remember { mutableStateOf(false) }
    // Keep the price list in step whenever the catalogs change (also when they were edited elsewhere, e.g. under Merkmale).
    LaunchedEffect(allOptions, categories) {
        PriceMatrixGroups.ensureBrennholz(app.database)
        PriceMatrix.syncAll(app.database)
    }
    fun countFor(id: Long?) = if (id == null) 1 else allOptions.count { it.categoryId == id }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Preistabellen, Merkmale & Vordrucke") },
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
            Text("Preistabellen", fontWeight = FontWeight.Bold)
            Text(
                "Eine Preistabelle bildet aus 1 bis 3 Merkmalen alle Kombinationen – z. B. Holzart × Qualität oder Sorte × Größe. " +
                    "Jede Kombination wird ein Eintrag in der Preisliste (Artikel & Leistungen), dem Sie dort einen Preis geben.",
                style = MaterialTheme.typography.bodySmall
            )
            if (groups.isEmpty()) Text("Noch keine Preistabelle.", style = MaterialTheme.typography.bodyMedium)
            groups.forEach { g ->
                val ids = listOfNotNull(g.axis0CategoryId, g.axis1CategoryId, g.axis2CategoryId)
                val combos = ids.fold(1) { acc, id -> acc * countFor(id) }
                de.chc.rechnung.ui.components.AlignedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(g.name, fontWeight = FontWeight.Bold)
                        Text(
                            ids.joinToString(" × ") { id -> "${categories.firstOrNull { it.id == id }?.name ?: "?"} (${countFor(id)})" } +
                                " = $combos Kombinationen · € je ${units.firstOrNull { it.id == g.unitId }?.label ?: "?"}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        ids.forEach { id ->
                            val cat = categories.firstOrNull { it.id == id } ?: return@forEach
                            HubCard(cat.name, entriesLabel(countFor(id))) { onOpenCatalog(cat.name) }
                        }
                    }
                }
            }
            de.chc.rechnung.ui.components.ButtonRow {
                OutlinedButton(materialDefaults = true, onClick = { newTable = true }) { Text("Neue Preistabelle") }
                Button(onClick = onOpenProducts, enabled = groups.isNotEmpty(), materialDefaults = true) { Text("Preise unter Artikel & Leistungen eintragen") }
            }
            if (groups.isEmpty()) de.chc.rechnung.ui.components.MissingLine(de.chc.rechnung.ui.components.openPoints((true) to de.chc.rechnung.ui.components.OpenPoint("eine Preistabelle mit Einträgen")))
            Text(
                "Die Preisliste unter „Artikel & Leistungen“ passt sich automatisch an: neue Einträge erscheinen dort sofort, umbenannte werden umbenannt, gelöschte verschwinden. Bereits eingetragene Preise bleiben erhalten.",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
    if (newTable) PriceTableDialog(onDismiss = { newTable = false }, onDone = { newTable = false })
}

private fun entriesLabel(n: Int) = when (n) {
    0 -> "Noch keine Einträge"
    1 -> "1 Eintrag"
    else -> "$n Einträge"
}

@Composable
private fun HubCard(title: String, subtitle: String, onClick: () -> Unit) {
    de.chc.rechnung.ui.components.AlignedCard(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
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

    // Firewood examples for the template's characteristics; any other characteristic shows its own name (0.8.0).
    val (title, example) = when (catalogName) {
        CatalogCategories.WOOD_TYPE -> "Holzarten" to "z. B. Buche"
        CatalogCategories.QUALITY -> "Qualitäten" to "z. B. ofenfertig (trocken)"
        CatalogCategories.DELIVERY_OPTION -> "Lieferarten" to "z. B. Lieferung bis 20 km"
        else -> catalogName to "z. B. ein neuer Eintrag"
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
            if (newLabel.isNotBlank() && options.any { it.label.equals(newLabel.trim(), ignoreCase = true) }) {
                Text("Diesen Eintrag gibt es schon.", Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodyMedium)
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
                    OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Neuer Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    de.chc.rechnung.ui.components.MissingLine(de.chc.rechnung.ui.components.openPoints((text.isBlank()) to de.chc.rechnung.ui.components.OpenPoint("Neuer Name")))
                    Text(
                        "Die passenden Einträge unter Artikel & Leistungen werden automatisch mit umbenannt; ihre Preise bleiben erhalten.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                de.chc.rechnung.ui.components.GreyTextButton("Speichern", de.chc.rechnung.ui.components.openPoints((text.isBlank()) to de.chc.rechnung.ui.components.OpenPoint("Neuer Name")), onClick = {
                        scope.launch {
                            app.database.attributeOptionDao().upsert(option.copy(label = text.trim()))
                            PriceMatrix.syncAll(app.database)
                            renaming = null
                        }
                    })
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("Abbrechen") } }
        )
    }

    deleting?.let { option ->
        de.chc.rechnung.ui.components.LoudConfirmDialog( // Sweep 747 (module session, M #11 yes): deleting cannot be undone
            title = "\"${option.label}\" löschen?",
            confirmLabel = "Eintrag löschen",
            onConfirm = {
                scope.launch {
                    app.database.attributeOptionDao().delete(option)
                    PriceMatrix.syncAll(app.database)
                    deleting = null
                }
            },
            onDismiss = { deleting = null }
        ) {
            Text("Verschwindet aus der Auswahl, und die zugehörigen Einträge der Preisliste werden entfernt. Bereits geschriebene Rechnungen bleiben unverändert.")
            de.chc.rechnung.ui.components.CannotBeUndone()
        }
    }
}
