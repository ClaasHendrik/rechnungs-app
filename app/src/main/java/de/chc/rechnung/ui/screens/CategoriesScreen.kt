package de.chc.rechnung.ui.screens
import de.chc.rechnung.ui.components.counted
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.components.AlertDialog
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.IconButton
import de.chc.rechnung.ui.components.FilterChip
import de.chc.rechnung.ui.components.FloatingActionButton

import androidx.compose.foundation.layout.*
import de.chc.rechnung.ui.components.OutlinedTextField
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import de.chc.rechnung.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.chc.rechnung.data.AttributeCategory
import de.chc.rechnung.data.AttributeOption
import de.chc.rechnung.data.CategoryValueType
import de.chc.rechnung.data.PriceMatrixGroup
import de.chc.rechnung.domain.AttributeUsage
import de.chc.rechnung.domain.seedFirewoodCategories
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.launch
import de.chc.rechnung.ui.components.Card

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(onBack: () -> Unit) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    val categories by app.database.attributeCategoryDao().observeAll().collectAsState(initial = emptyList())
    var editingCategory by remember { mutableStateOf<AttributeCategory?>(null) }
    var showNewDialog by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<AttributeCategory?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Merkmale / Kategorien") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showNewDialog = true }) { Icon(Icons.Filled.Add, contentDescription = "Neue Kategorie") }
        }
    ) { padding ->
        if (categories.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(padding).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Spacer(Modifier.weight(1f))
                Text(
                    "Noch keine Merkmale/Kategorien angelegt. Kategorien beschreiben, wodurch sich Ihre Artikel unterscheiden — z. B. \"Holzart\", \"Trocknungsgrad\" oder \"Stücklänge\". Sie sind jederzeit änderbar.",
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium
                )
                Button(onClick = {
                    scope.launch { seedFirewoodCategories(app.database) }
                }) { Text("Beispielkategorien für Brennholz laden") }
                Spacer(Modifier.weight(1f))
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(bottom = 96.dp)) {
                items(categories, key = { it.id }) { category ->
                    CategoryCard(
                        category = category,
                        onEdit = { editingCategory = category },
                        onDelete = { deleteCandidate = category }
                    )
                }
            }
        }
    }

    if (showNewDialog) {
        CategoryEditDialog(
            initial = null,
            onDismiss = { showNewDialog = false },
            onSave = { name, type, unit ->
                scope.launch {
                    val order = app.database.attributeCategoryDao().nextSortOrder()
                    app.database.attributeCategoryDao().upsert(AttributeCategory(name = name, valueType = type, unit = unit, sortOrder = order))
                    showNewDialog = false
                }
            }
        )
    }

    editingCategory?.let { category ->
        CategoryEditDialog(
            initial = category,
            onDismiss = { editingCategory = null },
            onSave = { name, type, unit ->
                scope.launch {
                    app.database.attributeCategoryDao().upsert(category.copy(name = name, valueType = type, unit = unit))
                    editingCategory = null
                }
            }
        )
    }

    // Bug fix (found answering the KAL team's questionnaire, 23.11.2026): a category still
    // used as a price-matrix axis is refused at the database level (ON DELETE RESTRICT) - this
    // used to surface as an uncaught crash instead of a message. Checked up front so the dialog
    // can explain it properly, and the delete call itself is still wrapped defensively below.
    deleteCandidate?.let { category ->
        var usage by remember(category.id) { mutableStateOf<AttributeUsage.Counts?>(null) }
        var blockingGroups by remember(category.id) { mutableStateOf<List<PriceMatrixGroup>?>(null) }
        LaunchedEffect(category.id) {
            blockingGroups = AttributeUsage.groupsUsing(app.database.priceMatrixGroupDao().getAll(), category.id)
            usage = AttributeUsage.forCategory(app.database, category.id)
        }
        val groups = blockingGroups
        when {
            groups != null && groups.isNotEmpty() -> AlertDialog(
                onDismissRequest = { deleteCandidate = null },
                title = { Text("\"${category.name}\" wird noch verwendet") },
                text = {
                    Text(
                        "Diese Kategorie ist Teil der Preismatrix " +
                            groups.joinToString(", ") { "„${it.name}“" } +
                            ". Bitte zuerst dort entfernen — danach lässt sich die Kategorie löschen."
                    )
                },
                confirmButton = { TextButton(onClick = { deleteCandidate = null }) { Text("Verstanden") } }
            )
            else -> de.chc.rechnung.ui.components.LoudConfirmDialog( // Sweep 747 (module session, M #11 yes): deleting cannot be undone
                title = "\"${category.name}\" löschen?",
                confirmLabel = "Kategorie löschen",
                confirmEnabled = groups != null,
                onConfirm = {
                    scope.launch {
                        runCatching { app.database.attributeCategoryDao().delete(category) }
                        deleteCandidate = null
                    }
                },
                onDismiss = { deleteCandidate = null }
            ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Die Kategorie und ihre Optionen verschwinden aus der Auswahl.")
                        when {
                            groups == null -> Text("Wird geprüft …", style = MaterialTheme.typography.bodySmall)
                            usage == null -> Text("Wird gezählt …", style = MaterialTheme.typography.bodySmall)
                            usage!!.total > 0 -> Text(
                                "Wird noch verwendet von ${counted(usage!!.products, "Artikel", "Artikeln")}" +
                                    (if (usage!!.invoiceLines > 0) " und ${counted(usage!!.invoiceLines, "Rechnungsposition", "Rechnungspositionen")}" else "") +
                                    " — dort verschwindet der gespeicherte Wert danach ersatzlos aus der Anzeige.",
                                color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                de.chc.rechnung.ui.components.CannotBeUndone()
            }
        }
    }
}

@Composable
private fun CategoryCard(category: AttributeCategory, onEdit: () -> Unit, onDelete: () -> Unit) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    var expanded by remember { mutableStateOf(false) }
    val options by app.database.attributeOptionDao().observeForCategory(category.id).collectAsState(initial = emptyList())
    var newOptionLabel by remember { mutableStateOf("") }
    var deleteOptionCandidate by remember { mutableStateOf<AttributeOption?>(null) }

    Card(Modifier.fillMaxWidth().padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 6.dp)) {
        Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(category.name, fontWeight = FontWeight.Bold)
                    Text(
                        when (category.valueType) {
                            CategoryValueType.SINGLE_SELECT -> "Auswahlliste · ${counted(options.size, "Option", "Optionen")}"
                            CategoryValueType.NUMBER -> "Zahl" + if (category.unit.isNotBlank()) " (${category.unit})" else ""
                            CategoryValueType.TEXT -> "Text"
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = "Bearbeiten") }
                IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = "Löschen") }
                if (category.valueType == CategoryValueType.SINGLE_SELECT) {
                    IconButton(onClick = { expanded = !expanded }) {
                        Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = if (expanded) "Zuklappen" else "Aufklappen") // Sweep 747 (module session, M #11 yes): TalkBack reads it
                    }
                }
            }

            if (expanded && category.valueType == CategoryValueType.SINGLE_SELECT) {
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                options.forEach { option ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(option.label)
                        IconButton(onClick = { deleteOptionCandidate = option }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Option löschen")
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newOptionLabel,
                        onValueChange = { newOptionLabel = it },
                        label = { Text("Neue Option") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    TextButton(
                        onClick = {
                            val label = newOptionLabel.trim()
                            if (label.isNotBlank()) {
                                scope.launch {
                                    val order = app.database.attributeOptionDao().nextSortOrder(category.id)
                                    app.database.attributeOptionDao().upsert(AttributeOption(categoryId = category.id, label = label, sortOrder = order))
                                    newOptionLabel = ""
                                }
                            }
                        },
                        enabled = newOptionLabel.isNotBlank()
                    ) { Text("Hinzufügen") }
                }
            }
        }
    }

    // Bug fix (found answering the KAL team's questionnaire, 23.11.2026): deleting an option
    // used to happen on a single tap, with no confirmation and no warning that a product or
    // invoice line already using it would silently lose that value afterward.
    deleteOptionCandidate?.let { option ->
        var usage by remember(option.id) { mutableStateOf<AttributeUsage.Counts?>(null) }
        LaunchedEffect(option.id) { usage = AttributeUsage.forOption(app.database, category.id, option.id) }
        de.chc.rechnung.ui.components.LoudConfirmDialog( // Sweep 747 (module session, M #11 yes): deleting cannot be undone
            title = "\"${option.label}\" löschen?",
            confirmLabel = "Option löschen",
            onConfirm = {
                scope.launch {
                    app.database.attributeOptionDao().delete(option)
                    deleteOptionCandidate = null
                }
            },
            onDismiss = { deleteOptionCandidate = null }
        ) {
                val u = usage
                when {
                    u == null -> Text("Wird gezählt …", style = MaterialTheme.typography.bodySmall)
                    u.total > 0 -> Text(
                        "Wird noch verwendet von ${counted(u.products, "Artikel", "Artikeln")}" +
                            (if (u.invoiceLines > 0) " und ${counted(u.invoiceLines, "Rechnungsposition", "Rechnungspositionen")}" else "") +
                            " — dort verschwindet der gespeicherte Wert danach ersatzlos aus der Anzeige.",
                        color = MaterialTheme.colorScheme.error
                    )
                    else -> Text("Verschwindet aus der Auswahl.")
                }
            de.chc.rechnung.ui.components.CannotBeUndone()
        }
    }
}

@Composable
private fun CategoryEditDialog(
    initial: AttributeCategory?,
    onDismiss: () -> Unit,
    onSave: (name: String, type: CategoryValueType, unit: String) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var type by remember { mutableStateOf(initial?.valueType ?: CategoryValueType.SINGLE_SELECT) }
    var unit by remember { mutableStateOf(initial?.unit ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Neue Kategorie" else "Kategorie bearbeiten") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name (z. B. Holzart)") }, modifier = Modifier.fillMaxWidth())
                de.chc.rechnung.ui.components.MissingLine(de.chc.rechnung.ui.components.openPoints((name.isBlank()) to de.chc.rechnung.ui.components.OpenPoint("Name")))
                de.chc.rechnung.ui.components.SmallLabel("Werttyp")
                de.chc.rechnung.ui.components.ChoiceRow(CategoryValueType.values().toList(), type, { it.label }, { type = it })
                if (type == CategoryValueType.NUMBER) {
                    OutlinedTextField(
                        value = unit, onValueChange = { unit = it },
                        label = { Text("Einheit (optional, z. B. cm)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (initial != null && initial.valueType != type) {
                    Text(
                        "Hinweis: Der Werttyp einer bestehenden Kategorie zu ändern kann dazu führen, dass bereits gespeicherte Werte nicht mehr korrekt angezeigt werden.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            de.chc.rechnung.ui.components.GreyTextButton("Speichern", de.chc.rechnung.ui.components.openPoints((name.isBlank()) to de.chc.rechnung.ui.components.OpenPoint("Name")), { onSave(name.trim(), type, unit.trim()) })
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } }
    )
}
