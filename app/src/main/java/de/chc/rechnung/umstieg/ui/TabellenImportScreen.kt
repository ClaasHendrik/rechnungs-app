package de.chc.rechnung.umstieg.ui

import de.chc.rechnung.data.FileLimits
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import de.chc.rechnung.ui.components.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.chc.rechnung.ui.rechnungApp
import de.chc.rechnung.ui.components.SelectField
import de.chc.rechnung.ui.components.SectionCard
import de.chc.rechnung.ui.components.actionButton
import de.chc.rechnung.umstieg.Tabelle
import de.chc.rechnung.umstieg.TabellenImport
import de.chc.rechnung.umstieg.TabellenImport.Art
import de.chc.rechnung.umstieg.TabellenLeser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Tests hand in a file here instead of the system file picker (Robolectric has none). */
object TabellenImportTestHook { var nextFile: Pair<String, ByteArray>? = null }

private enum class Schritt { DATEI, SPALTEN, VORSCHAU, FERTIG }

/** Example header row shown before picking, so the user knows what the list should look like. */
private fun beispiel(art: Art) = when (art) {
    Art.KUNDEN -> "Name · Straße · PLZ · Ort · E-Mail · Telefon · Kundennummer"
    Art.ARTIKEL -> "Bezeichnung · Einheit · Preis netto · MwSt. · Warengruppe"
    Art.RECHNUNGEN -> "Rechnungsnummer · Datum · Kunde · Betrag brutto · bezahlt"
}

/**
 * 747 (Umstieg level B): take customers, articles & services or open old invoices over from an Excel or CSV list.
 * File → check columns → preview with problems → „n übernehmen“. Nothing existing is changed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabellenImportScreen(art: Art, onBack: () -> Unit, onOpenList: () -> Unit) {
    val app = rechnungApp()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var schritt by remember { mutableStateOf(Schritt.DATEI) }
    var fileName by remember { mutableStateOf("") }
    var table by remember { mutableStateOf<Tabelle?>(null) }
    var mapping by remember { mutableStateOf<Map<String, Int?>>(emptyMap()) }
    var vorschau by remember { mutableStateOf<TabellenImport.Vorschau?>(null) }
    var takeDuplicates by remember { mutableStateOf(setOf<Int>()) }
    var ergebnis by remember { mutableStateOf<TabellenImport.Ergebnis?>(null) }
    var messageText by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    /** Taken over by earlier taps that stopped half way: lines and new customers. */
    var before by remember { mutableStateOf(0 to 0) }

    fun load(name: String, bytes: ByteArray) {
        runCatching { TabellenLeser.read(bytes, name) }
            .onSuccess { t ->
                if (t.rows.isEmpty()) { messageText = "In „$name“ steht nur die Kopfzeile – keine Einträge zum Übernehmen."; return }
                fileName = name; table = t; mapping = TabellenImport.guess(art, t.header); messageText = null; before = 0 to 0; schritt = Schritt.SPALTEN
            }
            .onFailure { e -> messageText = (e as? TabellenLeser.NichtLesbar)?.message ?: "Die Datei ließ sich nicht lesen." }
    }

    // 749: a table shared to Kontor („Teilen“) arrives here with the chosen kind – straight to the column step.
    LaunchedEffect(art) {
        val ziel = when (art) {
            Art.KUNDEN -> de.chc.rechnung.eingang.Eingang.Ziel.KUNDEN
            Art.ARTIKEL -> de.chc.rechnung.eingang.Eingang.Ziel.ARTIKEL
            Art.RECHNUNGEN -> de.chc.rechnung.eingang.Eingang.Ziel.ALTE_RECHNUNGEN_TABELLE
        }
        de.chc.rechnung.eingang.Eingang.abholen(ziel)?.let { load(it.name.ifBlank { "Tabelle" }, it.bytes) }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val read = withContext(Dispatchers.IO) {
                runCatching {
                    val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) c.getString(0) else null
                    } ?: "Datei"
                    if ((FileLimits.statedSize(context, uri) ?: 0) > FileLimits.DOCUMENT) return@runCatching name to null
                    val stream = context.contentResolver.openInputStream(uri) ?: return@runCatching name to ByteArray(0)
                    name to stream.use { FileLimits.readCapped(it, FileLimits.DOCUMENT) }
                }
            }
            read.onSuccess { (n, b) -> if (b == null) messageText = FileLimits.tooLarge(FileLimits.DOCUMENT) else load(n, b) }.onFailure { messageText = "Die Datei ließ sich nicht öffnen." }
        }
    }

    fun back() = when (schritt) {
        Schritt.SPALTEN -> schritt = Schritt.DATEI
        Schritt.VORSCHAU -> schritt = Schritt.SPALTEN
        else -> onBack()
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(art.title + " übernehmen") },
            navigationIcon = { IconButton(onClick = ::back) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } }
        )
    }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp).widthIn(max = 840.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (schritt) {
                Schritt.DATEI -> {
                    Text("Aus Excel oder CSV übernehmen", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Wählen Sie eine Excel-Datei (.xlsx) oder eine CSV-Datei. In der ersten Zeile sollten die Spaltennamen stehen, " +
                            "darunter ein Eintrag je Zeile, zum Beispiel:"
                    )
                    Text(beispiel(art), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Im nächsten Schritt prüfen Sie, welche Spalte was enthält. Bevor etwas gespeichert wird, sehen Sie jede Zeile. " +
                            "Was es schon gibt, wird nicht überschrieben.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(onClick = {
                        val test = TabellenImportTestHook.nextFile
                        if (test != null) { TabellenImportTestHook.nextFile = null; load(test.first, test.second) }
                        else picker.launch(arrayOf("text/*", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "application/vnd.ms-excel", "application/octet-stream"))
                    }, modifier = Modifier.actionButton()) { Text("Datei wählen") }
                    messageText?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }

                Schritt.SPALTEN -> {
                    val t = table ?: return@Column
                    val sample = t.rows.first()
                    Text("Welche Spalte enthält was?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Aus „$fileName“: ${t.rows.size} Zeilen. Kontor hat die Spalten nach ihren Namen vorgeschlagen – bitte prüfen.", style = MaterialTheme.typography.bodySmall)
                    val choices: List<Int?> = listOf<Int?>(null) + t.header.indices.toList()
                    for (f in TabellenImport.felder(art)) {
                        val col = mapping[f.key]
                        SelectField(
                            label = f.label + if (f.required) " *" else "",
                            options = choices,
                            selected = col,
                            optionLabel = { c -> if (c == null) "– nicht in der Datei –" else t.header[c] },
                            onSelect = { c -> mapping = mapping + (f.key to c) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (col != null) Text("Erste Zeile: " + t.cell(sample, col).ifBlank { "(leer)" }, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    val missing = TabellenImport.felder(art).filter { it.required && mapping[it.key] == null }
                    if (missing.isNotEmpty()) Text("Bitte noch zuordnen: " + missing.joinToString { it.label }, color = MaterialTheme.colorScheme.error)
                    Button(onClick = {
                        scope.launch {
                            vorschau = TabellenImport.preview(app, art, t, mapping)
                            takeDuplicates = emptySet()
                            schritt = Schritt.VORSCHAU
                        }
                    }, enabled = missing.isEmpty(), modifier = Modifier.actionButton()) { Text("Weiter zur Vorschau") }
                }

                Schritt.VORSCHAU -> {
                    val v = vorschau ?: return@Column
                    val take = v.rows.count { it.importable && (it.duplicateOf == null || it.line in takeDuplicates) }
                    val blocked = v.rows.count { !it.importable }
                    val dups = v.rows.count { it.importable && it.duplicateOf != null }
                    Text("Vorschau", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        listOfNotNull(
                            "$take werden übernommen",
                            if (dups > 0) "$dups gibt es schon (werden übersprungen, außer Sie wählen sie an)" else null,
                            if (blocked > 0) "$blocked mit Fehlern (werden nicht übernommen)" else null
                        ).joinToString(" · ")
                    )
                    for (z in v.rows) {
                        SectionCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Zeile ${z.line}: ${z.title.ifBlank { "(ohne Namen)" }}", fontWeight = FontWeight.Bold)
                                if (z.detail.isNotBlank()) Text(z.detail, style = MaterialTheme.typography.bodySmall)
                                z.problems.forEach { Text("✕ $it", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                                z.notes.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                                if (z.importable && z.duplicateOf != null) {
                                    Text("Doppelt: ${z.duplicateOf}", style = MaterialTheme.typography.bodySmall)
                                    val on = z.line in takeDuplicates
                                    Row(
                                        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(on, role = Role.Checkbox) {
                                            takeDuplicates = if (it) takeDuplicates + z.line else takeDuplicates - z.line
                                        },
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(checked = on, onCheckedChange = null, modifier = Modifier.padding(end = 8.dp))
                                        Text("Trotzdem als neuen Eintrag übernehmen")
                                    }
                                }
                            }
                        }
                    }
                    if (take == 0) de.chc.rechnung.ui.components.MissingLine(de.chc.rechnung.ui.components.openPoints((true) to de.chc.rechnung.ui.components.OpenPoint("mindestens eine Zeile, die übernommen werden kann")))
                    Button(onClick = {
                        if (saving) return@Button
                        saving = true; messageText = null
                        scope.launch {
                            runCatching { TabellenImport.apply(app, v, takeDuplicates) }
                                .onSuccess {
                                    ergebnis = TabellenImport.Ergebnis(it.created + before.first, it.skipped - before.first, it.newCustomers + before.second)
                                    schritt = Schritt.FERTIG
                                }
                                .onFailure { e ->
                                    val stored = (e as? TabellenImport.Abgebrochen)?.stored.orEmpty()
                                    if (stored.isEmpty()) messageText = de.chc.rechnung.ui.components.failureText(e.cause.takeIf { e is TabellenImport.Abgebrochen } ?: e, "Übernehmen fehlgeschlagen", "Das Übernehmen hat nicht geklappt. Bitte versuchen Sie es noch einmal.")
                                    else {
                                        // What is in is marked: the same button now takes only the rest, nothing comes in twice.
                                        vorschau = TabellenImport.rest(v, stored); takeDuplicates = takeDuplicates - stored
                                        before = before.first + stored.size to before.second + (e as TabellenImport.Abgebrochen).newCustomers
                                        messageText = "Das hat nur zum Teil geklappt: ${stored.size} von $take sind übernommen. " +
                                            "Bitte versuchen Sie es noch einmal, dann ${if (take - stored.size == 1) "kommt der fehlende Eintrag" else "kommen die fehlenden ${take - stored.size}"} dazu. Es wird nichts doppelt übernommen."
                                    }
                                }
                            saving = false
                        }
                    }, enabled = take > 0 && !saving, modifier = Modifier.actionButton()) {
                        Text(if (take == 1) "1 übernehmen" else "$take übernehmen")
                    }
                    messageText?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }

                Schritt.FERTIG -> {
                    val e = ergebnis ?: return@Column
                    Text("Übernommen", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        listOfNotNull(
                            "${e.created} ${art.plural} übernommen.",
                            if (e.skipped > 0) "${e.skipped} übersprungen." else null,
                            if (e.newCustomers > 0) "${de.chc.rechnung.ui.components.counted(e.newCustomers, "Kunde neu angelegt – er steht", "Kunden neu angelegt – sie stehen")} als „Unvollständig“ in Ihren Kunden; " +
                                "bitte die Adresse ergänzen." else null
                        ).joinToString(" ")
                    )
                    if (art == Art.RECHNUNGEN) Text("Die offenen sehen Sie unter Geld › Offene Posten.", style = MaterialTheme.typography.bodySmall)
                    Button(onClick = onOpenList, modifier = Modifier.actionButton()) {
                        Text(when (art) { Art.KUNDEN -> "Kunden ansehen"; Art.ARTIKEL -> "Artikel & Leistungen ansehen"; Art.RECHNUNGEN -> "Offene Posten ansehen" })
                    }
                    OutlinedButton(onClick = onBack, modifier = Modifier.actionButton()) { Text("Zurück zum Umstieg") }
                }
            }
        }
    }
}
