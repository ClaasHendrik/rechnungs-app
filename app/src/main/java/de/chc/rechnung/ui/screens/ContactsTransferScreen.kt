package de.chc.rechnung.ui.screens
import de.chc.rechnung.data.FileLimits
import de.chc.rechnung.ui.components.actionButton
import de.chc.rechnung.ui.components.InfoNote
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.IconButton
import de.chc.rechnung.ui.components.Checkbox

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import de.chc.rechnung.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.chc.rechnung.domain.VCard
import de.chc.rechnung.ui.ShareHelper
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

private data class ImportRow(val contact: VCard.Contact, val duplicate: Boolean, val selected: Boolean)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactsTransferScreen(onBack: () -> Unit) {
    val app = rechnungApp()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val customers by app.database.customerDao().observeAll().collectAsState(initial = emptyList())
    var message by remember { mutableStateOf<String?>(null) }
    var rows by remember { mutableStateOf<List<ImportRow>?>(null) }

    val fileName = "Kunden_${LocalDate.now()}.vcf"

    suspend fun writeVcf(): java.io.File = withContext(Dispatchers.IO) {
        val list = app.database.customerDao().observeAll().first()
        ShareHelper.cacheFile(context, fileName).apply { writeText(VCard.export(list)) }
    }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/x-vcard")) { uri: Uri? ->
        if (uri != null) scope.launch {
            message = runCatching { val f = writeVcf(); withContext(Dispatchers.IO) { ShareHelper.copyTo(context, f, uri) }; "Gespeichert: ${de.chc.rechnung.ui.components.counted(customers.size, "Kontakt", "Kontakte")}." }
                .getOrElse { de.chc.rechnung.ui.components.failureText(it, "Speichern fehlgeschlagen", "Nicht gespeichert. Bitte versuchen Sie es noch einmal oder wählen Sie einen anderen Speicherort.") }
        }
    }
    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val text = withContext(Dispatchers.IO) { runCatching { context.contentResolver.openInputStream(uri)?.use { s -> FileLimits.readCapped(s, FileLimits.DOCUMENT)?.let { String(it, Charsets.UTF_8) } } }.getOrNull() }
            val parsed = text?.let { VCard.parse(it) }.orEmpty()
            if (parsed.isEmpty()) { message = "In der Datei wurden keine Kontakte gefunden."; rows = null }
            else {
                val existing = app.database.customerDao().observeAll().first()
                rows = parsed.map { c -> val dup = VCard.isDuplicate(c, existing); ImportRow(c, dup, selected = !dup) }
                message = null
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Kontakte") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } }
            )
        }
    ) { padding ->
        val current = rows
        if (current == null) {
            Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Übertragen werden nur Kontaktdaten: Name, Adresse, Telefon, E-Mail. Rechnungen, Beträge, Steuerstatus und Notizen bleiben in der App.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text("Exportieren (${de.chc.rechnung.ui.components.counted(customers.size, "Kunde", "Kunden")})", fontWeight = FontWeight.Bold)
                Text(
                    "Format vCard (.vcf) – lässt sich in Google Kontakte, Outlook und Apple Kontakte (iPhone/Mac) importieren.",
                    style = MaterialTheme.typography.bodySmall
                )
                de.chc.rechnung.ui.components.MissingLine(de.chc.rechnung.ui.components.openPoints((customers.isEmpty()) to de.chc.rechnung.ui.components.OpenPoint("mindestens ein Kunde")))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { saveLauncher.launch(fileName) }, enabled = customers.isNotEmpty(), modifier = Modifier.weight(1f)) { Text("Als Datei speichern") }
                    OutlinedButton(
                        onClick = { scope.launch { runCatching { ShareHelper.share(context, writeVcf(), "text/x-vcard", "Kundenkontakte") }.onFailure { message = de.chc.rechnung.ui.components.ownReason(it) ?: "Die Datei konnte nicht geteilt werden. Bitte versuchen Sie es noch einmal." } } },
                        enabled = customers.isNotEmpty(), modifier = Modifier.weight(1f)
                    ) { Text("Teilen / E-Mail") }
                }
                HorizontalDivider()
                Text("Importieren", fontWeight = FontWeight.Bold)
                InfoNote(de.chc.rechnung.ui.legal.LegalTexts.NOTE_CUSTOMERS)
                Text(
                    "Eine .vcf-Datei wählen (z. B. aus Google Kontakte → Exportieren, Outlook oder vom iPhone). Sie sehen vorher eine Liste " +
                        "und entscheiden, wer übernommen wird. Wer schon unter „Kunden“ steht (gleicher Name, E-Mail oder Telefon), ist nicht angehakt.",
                    style = MaterialTheme.typography.bodySmall
                )
                Button(onClick = { openLauncher.launch(arrayOf("text/x-vcard", "text/vcard", "text/directory", "*/*")) }, modifier = Modifier.actionButton()) {
                    Text("vCard-Datei auswählen …")
                }
                Text(
                    "Einzelne Kontakte direkt aus den Telefonkontakten des Geräts: beim Anlegen eines Kunden „Aus Telefonkontakten übernehmen“ tippen.",
                    style = MaterialTheme.typography.bodySmall
                )
                message?.let { Text(it) }
            }
        } else {
            Column(Modifier.fillMaxSize().padding(padding)) {
                val selectedCount = current.count { it.selected }
                Text(
                    "${de.chc.rechnung.ui.components.counted(current.size, "Kontakt", "Kontakte")} gefunden · ${current.count { it.duplicate }} schon vorhanden · $selectedCount ausgewählt",
                    modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium
                )
                LazyColumn(Modifier.weight(1f)) {
                    itemsIndexed(current) { index, row ->
                        ListItem(
                            leadingContent = {
                                Checkbox(checked = row.selected, onCheckedChange = { on ->
                                    rows = current.toMutableList().also { it[index] = row.copy(selected = on) }
                                })
                            },
                            headlineContent = { Text(row.contact.name) },
                            supportingContent = {
                                Column {
                                    val addr = listOf(row.contact.street, "${row.contact.postalCode} ${row.contact.city}".trim()).filter { it.isNotBlank() }.joinToString(", ")
                                    if (addr.isNotBlank()) Text(addr)
                                    val contact = listOf(row.contact.phone, row.contact.email).filter { it.isNotBlank() }.joinToString(" · ")
                                    if (contact.isNotBlank()) Text(contact, style = MaterialTheme.typography.bodySmall)
                                    if (row.duplicate) Text("schon unter „Kunden“", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                                }
                            },
                            modifier = Modifier.clickable { rows = current.toMutableList().also { it[index] = row.copy(selected = !row.selected) } }
                        )
                        HorizontalDivider()
                    }
                }
                de.chc.rechnung.ui.components.MissingLine(de.chc.rechnung.ui.components.openPoints((selectedCount == 0) to de.chc.rechnung.ui.components.OpenPoint("mindestens ein ausgewählter Kontakt")), modifier = Modifier.padding(horizontal = 16.dp))
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { rows = null }, modifier = Modifier.weight(1f)) { Text("Abbrechen") }
                    Button(
                        onClick = {
                            scope.launch {
                                // 747 (module session): free version – as many as are still free, the rest calmly explained.
                                val all = current.filter { it.selected }
                                val free = de.chc.rechnung.domain.Kostenlos.freieKunden(app)
                                val chosen = all.take(free)
                                withContext(Dispatchers.IO) { chosen.forEach { app.database.customerDao().upsert(VCard.toCustomer(it.contact)) } }
                                message = "${de.chc.rechnung.ui.components.counted(chosen.size, "Kunde", "Kunden")} übernommen." + if (all.size > chosen.size)
                                    " Weitere ${all.size - chosen.size} mit dem Kontor-Abo – kostenlos sind ${de.chc.rechnung.domain.Kostenlos.KUNDEN} Kunden." else ""
                                rows = null
                            }
                        },
                        enabled = selectedCount > 0,
                        modifier = Modifier.weight(1f)
                    ) { Text("$selectedCount übernehmen") }
                }
            }
        }
    }
}
