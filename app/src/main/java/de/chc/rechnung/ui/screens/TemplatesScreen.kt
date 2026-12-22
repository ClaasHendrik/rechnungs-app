package de.chc.rechnung.ui.screens
import de.chc.rechnung.ui.onMain
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.components.IconButton
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import de.chc.rechnung.ui.components.FloatingActionButton

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.*
import de.chc.rechnung.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.chc.rechnung.data.InvoiceTemplate
import de.chc.rechnung.data.TemplateJson
import de.chc.rechnung.data.TemplateMode
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplatesScreen(onOpenTemplate: (Long) -> Unit, onBack: (() -> Unit)? = null) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    val templates by app.database.invoiceTemplateDao().observeAll().collectAsState(initial = emptyList())
    var deleteError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Vordrucke & Layouts") },
                navigationIcon = { if (onBack != null) IconButton(onClick = onBack) { Icon(androidx.compose.material.icons.Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück") } }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                scope.launch {
                    val id = app.database.invoiceTemplateDao().upsert(
                        InvoiceTemplate(
                            name = "Neuer Vordruck",
                            fieldPositionsJson = TemplateJson.encodeFieldPositions(TemplateJson.defaultOverlayFieldPositions()),
                            lineItemColumnsJson = TemplateJson.encodeColumns(TemplateJson.defaultColumns())
                        )
                    )
                    onMain { onOpenTemplate(id) }
                }
            }) { Icon(Icons.Filled.Add, contentDescription = "Neuer Vordruck") }
        }
    ) { padding ->
        if (templates.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Noch kein Vordruck angelegt. Mit + einen neuen anlegen — entweder als Überdruck auf Ihr vorhandenes Formular, oder als eigenes Layout.")
            }
        } else {
            Column(Modifier.fillMaxSize().padding(padding)) {
                deleteError?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                }
                LazyColumn(Modifier.fillMaxSize()) {
                    items(templates, key = { it.id }) { template ->
                        ListItem(
                            headlineContent = { Text(template.name) },
                            supportingContent = { Text(template.mode.label) },
                            trailingContent = {
                                Row {
                                    IconButton(onClick = { scope.launch { app.database.invoiceTemplateDao().setDefault(template.id) } }) {
                                        if (template.isDefault) Icon(Icons.Filled.CheckCircle, contentDescription = "Standard-Vordruck")
                                        else Icon(Icons.Filled.RadioButtonUnchecked, contentDescription = "Als Standard festlegen")
                                    }
                                    IconButton(onClick = {
                                        scope.launch {
                                            try {
                                                app.database.invoiceTemplateDao().delete(template)
                                                deleteError = null
                                            } catch (e: Exception) {
                                                deleteError = "\"${template.name}\" kann nicht gelöscht werden, solange Rechnungen ihn verwenden."
                                            }
                                        }
                                    }) { Icon(Icons.Filled.Delete, contentDescription = "Vordruck löschen") }
                                }
                            },
                            modifier = Modifier.clickable { onOpenTemplate(template.id) }
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}
