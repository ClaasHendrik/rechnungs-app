package de.chc.rechnung.ui.screens

import de.chc.rechnung.ui.components.counted
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import de.chc.rechnung.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.chc.rechnung.domain.backup.BackupConfig
import de.chc.rechnung.domain.backup.BackupService
import de.chc.rechnung.domain.backup.PcExport
import de.chc.rechnung.ui.ShareHelper
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.IconButton
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.launch

/** Optionen → App → PC: "Für den PC bereitstellen" (build 720). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PcExportScreen(onBack: () -> Unit, onOpenBackup: () -> Unit = {}) {
    val context = LocalContext.current
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    val config = remember { BackupConfig(app) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("PC") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } }
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Für den PC bereitstellen", fontWeight = FontWeight.Bold)
            Text(
                "Erstellt eine Datei mit allen Daten und den fertigen Dokumenten (Rechnungen, Stornorechnungen, Angebote, " +
                    "Lieferscheine, Mahnungen) als PDF. Diese Datei öffnen Sie am PC mit Kontor für Windows – dort können Sie " +
                    "nachsehen, suchen und drucken. Entwürfe sind nicht enthalten.",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                if (config.password != null) "Die Datei ist mit Ihrem Backup-Passwort geschützt. Am PC brauchen Sie dasselbe Passwort."
                else "Achtung: Sie haben kein Backup-Passwort festgelegt. Die Datei ist dann nicht verschlüsselt – " +
                    "bitte nur über sichere Wege (z. B. USB-Kabel) auf den PC bringen, oder vorher ein Passwort festlegen.",
                style = MaterialTheme.typography.bodySmall
            )
            if (config.password == null) TextButton(onClick = onOpenBackup) { Text("Backup-Passwort festlegen …") }
            Text(
                "Die Datei ist zugleich eine vollständige Datensicherung. Beim Wiederherstellen werden die PDFs einfach übersprungen.",
                style = MaterialTheme.typography.bodySmall
            )
            Button(
                onClick = {
                    scope.launch {
                        busy = true; message = null
                        runCatching {
                            val r = PcExport.create(app, config.password)
                            if (r.missing.isNotEmpty()) message = "Hinweis: ${counted(r.missing.size, "Dokument konnte", "Dokumente konnten")} nicht als PDF erzeugt werden (${r.missing.joinToString()})."
                            ShareHelper.share(context, r.file, BackupService.mimeType(r.file.name), "Kontor – Daten für den PC",
                                "Daten und ${r.documents} Dokumente für Kontor am PC.")
                        }.onFailure { message = de.chc.rechnung.ui.components.failureText(it, "Datei konnte nicht erstellt werden", "Die Datei konnte nicht erstellt werden. Bitte versuchen Sie es noch einmal oder wählen Sie einen anderen Speicherort.") }
                        busy = false
                    }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (busy) "Wird erstellt …" else "Für den PC bereitstellen") }
            if (busy) Text("Beim ersten Mal kann das etwas dauern – alle Dokumente werden einmal als PDF erzeugt.", style = MaterialTheme.typography.bodySmall)
            message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}
