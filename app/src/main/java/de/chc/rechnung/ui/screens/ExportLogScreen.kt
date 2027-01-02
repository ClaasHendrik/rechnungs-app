package de.chc.rechnung.ui.screens

import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.components.InfoNote
import de.chc.rechnung.ui.components.TopBarAction
import de.chc.rechnung.ui.components.IconButton
import de.chc.rechnung.ui.components.StatusKind
import de.chc.rechnung.ui.components.StatusLabel
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import de.chc.rechnung.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.chc.rechnung.domain.ExportLog
import de.chc.rechnung.ui.ShareHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Optionen → App → Datensicherung → "Export-Protokoll (für Notfälle)" (0.9.2). Read-only. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportLogScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var entries by remember { mutableStateOf<List<ExportLog.Entry>?>(null) }
    var broken by remember { mutableStateOf<Int?>(null) }
    var tailMissing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            broken = ExportLog.verify(context)
            tailMissing = ExportLog.missingTail(context)
            entries = ExportLog.entries(context).asReversed()
        }
    }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Export-Protokoll") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } },
            actions = {
                TopBarAction(Icons.Filled.Share, "Protokoll teilen", {
                    val f = ExportLog.file(context)
                    if (f.exists()) de.chc.rechnung.ui.pdfOrSay({ toastOnMain(context, it, long = true) }, "Datei") {
                        val copy = ShareHelper.cacheFile(context, "Kontor-Export-Protokoll.txt").apply { writeBytes(f.readBytes()) }
                        ShareHelper.share(context, copy, "text/plain", "Export-Protokoll")
                    }
                }, enabled = !entries.isNullOrEmpty())
            }
        )
    }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                InfoNote(
                    "Hier steht, wann die App welche Datei herausgegeben hat (Rechnungen, E-Rechnungen, Exporte, Sicherungen) und welche " +
                        "E-Rechnungen empfangen oder gelöscht wurden. Sie brauchen das im Alltag nicht – es hilft im Notfall, z. B. bei Rückfragen " +
                        "vom Finanzamt oder wenn unklar ist, welche Fassung einer Rechnung verschickt wurde. Die Zeichenfolge je Datei " +
                        "(Prüfsumme) erkennt, ob eine Datei später verändert wurde."
                )
            }
            item {
                val e = entries
                when {
                    e == null -> Text("Wird geladen …")
                    broken == null && tailMissing -> StatusLabel("Achtung: Die letzten Einträge fehlen – das Protokoll wurde am Ende gekürzt oder ersetzt.", StatusKind.DANGER)
                    e.isEmpty() -> Text("Noch keine Einträge.")
                    broken == null -> StatusLabel("Protokoll vollständig und unverändert (${de.chc.rechnung.ui.components.counted(e.size, "Eintrag", "Einträge")})", StatusKind.SUCCESS)
                    else -> StatusLabel("Achtung: Ab Eintrag $broken passt das Protokoll nicht mehr zusammen – es wurde verändert oder ist beschädigt.", StatusKind.DANGER)
                }
            }
            items(entries.orEmpty()) { e ->
                Column(Modifier.fillMaxWidth()) {
                    Text(e.time + "  ·  " + e.action, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                    Text(e.detail, style = MaterialTheme.typography.bodySmall)
                    if (e.fileHash != "-") Text("Prüfsumme " + e.fileHash.take(16) + "…", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
