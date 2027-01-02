package de.chc.rechnung.ui.screens
import de.chc.rechnung.ui.components.counted
import de.chc.rechnung.ui.components.actionButton
import de.chc.rechnung.ui.components.InfoNote
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.components.AlertDialog
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.IconButton
import de.chc.rechnung.ui.components.Switch

import android.content.Intent
import de.chc.rechnung.ui.components.OutlinedTextField
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import de.chc.rechnung.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import de.chc.rechnung.domain.backup.BackupConfig
import de.chc.rechnung.domain.backup.BackupContents
import de.chc.rechnung.domain.backup.BackupManifest
import de.chc.rechnung.domain.backup.BackupService
import de.chc.rechnung.ui.RestartActivity
import de.chc.rechnung.ui.ShareHelper
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private const val MIN_PASSWORD_LENGTH = 10
private val dtFmt = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
private fun millisText(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(dtFmt)
private fun isoText(iso: String) = runCatching { LocalDateTime.parse(iso).format(dtFmt) }.getOrDefault(iso)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(onBack: () -> Unit, onOpenLog: () -> Unit = {}, onSetUp: () -> Unit = {}) {
    val app = rechnungApp()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val config = remember { BackupConfig(app) }

    var refresh by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var showPasswordSetup by remember { mutableStateOf(false) }
    var showPasswordOff by remember { mutableStateOf(false) }

    // Restore flow state
    var pendingFile by remember { mutableStateOf<File?>(null) }
    var askPassword by remember { mutableStateOf(false) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf<Pair<BackupContents, BackupManifest>?>(null) }

    val localBackups = remember(refresh) { BackupService.listLocalBackups(app) }
    var showPasswordChoice by remember { mutableStateOf(false) }

    fun backupNow() {
        scope.launch {
            busy = true
            message = when (val r = BackupService.run(app, force = true, manual = true)) {
                is BackupService.RunResult.Done -> if (r.target != null) savedAtTarget(config, r) else "Gesichert auf diesem Gerät: ${r.fileName}"
                is BackupService.RunResult.Failed -> r.message
                BackupService.RunResult.Unchanged -> "Keine Änderungen seit der letzten Sicherung."
            }
            busy = false; refresh++
        }
    }

    fun inspectAndConfirm(file: File, password: String?) {
        scope.launch {
            busy = true
            val result = withContext(Dispatchers.IO) { BackupService.inspect(app, file, password) }
            busy = false
            when (result) {
                BackupService.Inspection.NeedsPassword -> { pendingFile = file; passwordError = null; askPassword = true }
                BackupService.Inspection.WrongPassword -> { pendingFile = file; passwordError = "Passwort falsch."; askPassword = true }
                is BackupService.Inspection.Invalid -> { askPassword = false; pendingFile = null; BackupService.discard(app, file); message = result.message }
                is BackupService.Inspection.Ok -> {
                    askPassword = false; pendingFile = null; BackupService.discard(app, file)
                    confirm = result.contents to BackupService.currentManifest(app)
                }
            }
        }
    }

    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            }
            config.setTarget(BackupConfig.TargetKind.FOLDER, uri, BackupService.describeTarget(context, BackupConfig.TargetKind.FOLDER, uri))
            config.provider = null // which cloud this is, is not known here; the assistant knows it
            refresh++
            // M1/M2 (pre-launch audit): encryption is the default once a target is picked -
            // ask for a password right away instead of requiring a separate step to turn it on.
            if (config.password == null) showPasswordChoice = true
            else message = "Ordner gespeichert. Tipp: einmal „Jetzt sichern“ tippen, um es zu testen."
        }
    }
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            }
            config.setTarget(BackupConfig.TargetKind.FILE, uri, BackupService.describeTarget(context, BackupConfig.TargetKind.FILE, uri))
            config.provider = null // which cloud this is, is not known here; the assistant knows it
            refresh++
            if (config.password == null) showPasswordChoice = true
            else message = "Datei gespeichert. Tipp: einmal „Jetzt sichern“ tippen, um es zu testen."
        }
    }
    val pickRestoreFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                busy = true
                val file = runCatching { BackupService.receive(app) { context.contentResolver.openInputStream(uri) } }
                busy = false
                val f = file.getOrNull()
                if (f != null) inspectAndConfirm(f, null)
                else message = (file.exceptionOrNull() as? IllegalStateException)?.message ?: "Datei konnte nicht gelesen werden."
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Datensicherung") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } }
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Config lives in SharedPreferences; reading the counter makes this block redraw after changes.
            @Suppress("UNUSED_VARIABLE") val redraw = refresh
            InfoNote(de.chc.rechnung.ui.legal.LegalTexts.NOTE_BACKUP)
            // ---------------------------------------------------- setup wizard (722, D-9)
            if (config.targetKind == null) {
                de.chc.rechnung.ui.components.AlignedCard(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Datensicherung einrichten", fontWeight = FontWeight.Bold)
                        Text("Schritt für Schritt: Cloud oder SD-Karte wählen, Test-Sicherung, fertig. Dauert etwa 3 Minuten.", style = MaterialTheme.typography.bodySmall)
                        Button(onClick = onSetUp, modifier = Modifier.actionButton()) { de.chc.rechnung.ui.components.FitText("Einrichtung starten") }
                    }
                }
            }
            if (config.targetKind != null && config.password == null) {
                InfoNote(de.chc.rechnung.ui.legal.LegalTexts.WARN_UNENCRYPTED, warning = true)
            }
            // ---------------------------------------------------- missed run (721, Claas 07.12.2026)
            val overdue = de.chc.rechnung.domain.backup.BackupScheduler.isOverdue(config)
            if (overdue || config.lastError != null) {
                de.chc.rechnung.ui.components.AlignedCard(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(if (config.lastError != null) "Die letzte Sicherung hat nicht geklappt" else "Die geplante Sicherung ist ausgefallen", fontWeight = FontWeight.Bold)
                        Text(
                            config.lastError ?: ("Geplant war: ${de.chc.rechnung.domain.backup.BackupScheduler.describe(config)}. " +
                                "Android hat sie nicht ausgeführt – z. B. weil das Gerät aus war oder im Energiesparmodus. Sichern Sie am besten jetzt."),
                            style = MaterialTheme.typography.bodySmall
                        )
                        Button(onClick = { backupNow() }, enabled = !busy, modifier = Modifier.actionButton()) { de.chc.rechnung.ui.components.FitText("Jetzt sichern") }
                    }
                }
            }
            // ---------------------------------------------------- status + schedule
            de.chc.rechnung.ui.components.AlignedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Automatische Sicherung", fontWeight = FontWeight.Bold)
                    Text(
                        if (de.chc.rechnung.ui.components.LocalScreenshotMode.current) "Kunden, Rechnungen, Zahlungen, Preise und Einstellungen." else
                        "Gesichert wird immer alles: Kunden, Rechnungen, Zahlungen, Preise, Vordrucke, Einstellungen und die Scans " +
                            "alter Rechnungen – aber nur, wenn sich seit der letzten Sicherung etwas geändert hat, spätestens alle 30 Tage.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    // 0 also while nothing lies at the target: a date would make believe that there is a copy.
                    val last = if (config.nothingAtTarget) 0L else config.lastSuccessAt
                    Text(
                        if (config.nothingAtTarget) "Am neuen Speicherort liegt noch keine Sicherung." else if (last > 0) "Letzte Sicherung: ${millisText(last)}" else "Noch keine Sicherung erstellt.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (last > 0 && config.lastOkAt > last && config.lastError == null) Text(
                        "Zuletzt geprüft: ${millisText(config.lastOkAt)}. Bis dahin hatte sich nichts geändert.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (last > 0 && isKnownCloud(config)) Text("Ob die Datei schon hochgeladen ist, zeigt Ihre Cloud-App.", style = MaterialTheme.typography.bodySmall)
                    // The warning above already offers it.
                    if (!overdue && config.lastError == null) Button(onClick = { backupNow() }, enabled = !busy, modifier = Modifier.actionButton()) { de.chc.rechnung.ui.components.FitText("Jetzt sichern") }
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    Text("Wann?", fontWeight = FontWeight.Bold)
                    de.chc.rechnung.ui.components.SelectField(
                        label = "Wie oft", options = BackupConfig.Frequency.entries.toList(), selected = config.frequency,
                        optionLabel = { it.label },
                        onSelect = { config.frequency = it; de.chc.rechnung.domain.backup.BackupScheduler.reschedule(context); refresh++ },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (config.frequency == BackupConfig.Frequency.WEEKLY) de.chc.rechnung.ui.components.SelectField(
                        label = "Wochentag", options = (1..7).toList(), selected = config.weekday,
                        optionLabel = { de.chc.rechnung.domain.backup.BackupScheduler.WEEKDAYS[it - 1] },
                        onSelect = { config.weekday = it; de.chc.rechnung.domain.backup.BackupScheduler.reschedule(context); refresh++ },
                        modifier = Modifier.fillMaxWidth()
                    )
                    de.chc.rechnung.ui.components.SelectField(
                        label = "Uhrzeit (ungefähr)", options = (0..23).toList(), selected = config.hour,
                        optionLabel = { "gegen $it Uhr" },
                        onSelect = { config.hour = it; de.chc.rechnung.domain.backup.BackupScheduler.reschedule(context); refresh++ },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "Geplant: ${de.chc.rechnung.domain.backup.BackupScheduler.describe(config)}. Android startet die Sicherung " +
                            "ungefähr zu dieser Zeit, manchmal etwas später (z. B. im Energiesparmodus). Fällt sie aus, sehen Sie hier " +
                            "und auf der Startseite einen Hinweis.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            // ---------------------------------------------------- target
            de.chc.rechnung.ui.components.AlignedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Wohin? (Backup-Ziel)", fontWeight = FontWeight.Bold)
                    when (config.targetKind) {
                        BackupConfig.TargetKind.FOLDER -> Text("Ordner: ${config.targetLabel} – mindestens die letzten ${BackupService.TARGET_KEEP} Sicherungen bleiben dort.")
                        BackupConfig.TargetKind.FILE -> Text("Datei: ${config.targetLabel} – wird bei jeder Sicherung überschrieben.")
                        null -> Text(
                            "Kein Ziel gewählt. Sicherungen liegen nur auf diesem Gerät und helfen nicht, wenn es verloren geht oder kaputt ist.",
                            color = de.chc.rechnung.ui.theme.AppColors.current.danger
                        )
                    }
                    if (!de.chc.rechnung.ui.components.LocalScreenshotMode.current) Text(
                        "Cloud (Google Drive, OneDrive, Dropbox …): Die App der Cloud muss auf diesem Gerät installiert sein – Kontor " +
                            "selbst geht nie ins Internet. Tippen Sie auf „Als Datei speichern“ und wählen Sie im Auswahlfenster " +
                            "(Menü ☰ oben links) Ihre Cloud-App. Google Drive bewahrt ältere Versionen der Datei auf.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(
                        onClick = { pickFile.launch(if (config.password != null) "Kontor_Backup.rabk" else "Kontor_Backup.zip") },
                        modifier = Modifier.actionButton()
                    ) { de.chc.rechnung.ui.components.FitText("Als Datei speichern (auch Cloud) …") }
                    OutlinedButton(onClick = { pickFolder.launch(null) }, modifier = Modifier.actionButton()) { de.chc.rechnung.ui.components.FitText("In einem Ordner speichern …") }
                    if (!de.chc.rechnung.ui.components.LocalScreenshotMode.current) Text(
                        "Ordner: z. B. Gerätespeicher, SD-Karte, Nextcloud oder OneDrive – dort bleiben mindestens die letzten ${BackupService.TARGET_KEEP} " +
                            "Sicherungen. Google Drive und Dropbox bieten meist keine Ordnerauswahl an. Erscheint Ihre Cloud-App " +
                            "nirgends, nutzen Sie unten „Einmalig sichern über Teilen“.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (config.targetKind != null) {
                        de.chc.rechnung.ui.components.ButtonRow(gap = 0.dp) {
                            TextButton(onClick = onSetUp) { Text("Mit Assistent neu einrichten") }
                            TextButton(onClick = { config.clearTarget(); refresh++ }) { Text("Ziel entfernen") }
                        }
                    }
                }
            }

            // ---------------------------------------------------- password
            de.chc.rechnung.ui.components.AlignedCard(Modifier.fillMaxWidth()) {
                if (backupCloudWithoutPassword(config)) Text(
                    "⚠ Ihre Sicherung geht ohne Passwort in die Cloud. " + NO_PASSWORD_CLOUD_WARNING,
                    color = de.chc.rechnung.ui.theme.AppColors.current.danger,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(start = de.chc.rechnung.ui.components.Gap.cardBleed, end = de.chc.rechnung.ui.components.Gap.cardBleed, top = 12.dp)
                )
                Row(Modifier.fillMaxWidth().padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Mit Passwort verschlüsseln", fontWeight = FontWeight.Bold)
                        Text(
                            if (de.chc.rechnung.ui.components.LocalScreenshotMode.current) "Niemand ohne Passwort kann die Sicherung öffnen." else
                            "Freiwillig. Empfohlen, wenn die Sicherung in einer Cloud liegt: dort stehen Namen und Adressen Ihrer Kunden. " +
                                "Ohne das Passwort kann niemand die Sicherung öffnen – auch Sie nicht. Gut aufbewahren!",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(
                        checked = config.password != null,
                        onCheckedChange = { on -> if (on) showPasswordSetup = true else showPasswordOff = true }
                    )
                }
            }

            // ---------------------------------------------------- share (always shows every installed cloud app)
            de.chc.rechnung.ui.components.AlignedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Einmalig sichern über Teilen", fontWeight = FontWeight.Bold)
                    Text(
                        "Erstellt jetzt eine Sicherung und öffnet das Teilen-Fenster: dort erscheinen alle installierten Apps – " +
                            "z. B. „In Drive speichern“, Dropbox, OneDrive oder E-Mail. Nur von Hand, nicht automatisch.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                busy = true
                                runCatching {
                                    val password = config.password
                                    val name = BackupService.fileName(encrypted = password != null, manual = true)
                                    val file = withContext(Dispatchers.IO) {
                                        ShareHelper.cacheFile(context, name).also { f -> BackupService.collect(app).use { BackupService.writeChecked(it, f, password) } }
                                    }
                                    ShareHelper.share(context, file, BackupService.mimeType(name), "Kontor-Sicherung", "Vollständige Sicherung von Kontor im Anhang.")
                                }.onFailure { message = de.chc.rechnung.ui.components.failureText(it, "Backup fehlgeschlagen", "Die Sicherung hat nicht geklappt. Bitte versuchen Sie es noch einmal oder wählen Sie einen anderen Speicherort.") }
                                busy = false
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Sichern und teilen …") }
                }
            }

            HorizontalDivider()

            // ---------------------------------------------------- restore
            Text("Wiederherstellen", fontWeight = FontWeight.Bold)
            if (!de.chc.rechnung.ui.components.LocalScreenshotMode.current) Text(
                "Ersetzt ALLE Daten in der App durch den Stand des Backups (kein Zusammenführen). Vorher wird automatisch " +
                    "eine Sicherheitskopie auf diesem Gerät gespeichert. Der Rechnungszähler wird nie zurückgesetzt.",
                style = MaterialTheme.typography.bodySmall
            )
            Button(onClick = { pickRestoreFile.launch(arrayOf("*/*")) }, enabled = !busy, modifier = Modifier.actionButton()) {
                Text("Backup-Datei auswählen …")
            }
            if (localBackups.isNotEmpty()) {
                Text("Sicherungen auf diesem Gerät", style = MaterialTheme.typography.titleSmall)
                localBackups.forEach { f -> LocalBackupRow(f, enabled = !busy) {
                    scope.launch {
                        inspectAndConfirm(f, null)
                    }
                } }
            }

            HorizontalDivider()
            // ---------------------------------------------------- support copy (0.7.2)
            de.chc.rechnung.ui.components.AlignedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Geschwärzte Kopie für den Support", fontWeight = FontWeight.Bold)
                    Text(
                        "Für die Fehlersuche: eine Kopie Ihrer Daten, in der Namen, Anschriften, Telefon, E-Mail, Bankdaten, Steuer- und " +
                            "DATEV-Nummern, Lieferanten, freie Texte, Notizen und Fotos ersetzt bzw. entfernt sind. Beträge, Daten, Rechnungsnummern " +
                            "und Artikel bleiben erhalten – ganz anonym ist die Kopie damit nicht. Senden Sie sie nur an den Support.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                busy = true
                                message = runCatching {
                                    val file = de.chc.rechnung.domain.backup.SupportExport.create(app)
                                    de.chc.rechnung.ui.ShareHelper.share(context, file, "application/zip", "Geschwärzte Daten für den Support")
                                    "Geschwärzte Kopie erstellt: ${file.name}"
                                }.getOrElse { de.chc.rechnung.ui.components.failureText(it, "Geschwärzte Kopie fehlgeschlagen", "Die geschwärzte Kopie konnte nicht erstellt werden. Bitte versuchen Sie es noch einmal.") }
                                busy = false
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Erstellen und teilen") }
                }
            }

            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            // 0.9.2: deliberately low-key — an emergency/forensic tool, not for everyday use.
            HorizontalDivider(Modifier.padding(top = 24.dp))
            TextButton(onClick = onOpenLog) { Text("Export-Protokoll (für Notfälle)", style = MaterialTheme.typography.bodySmall) }
        }
    }

    // 721 (test finding #6, Claas): the password is optional – two equal choices instead of a dialog that looks mandatory.
    if (showPasswordChoice) {
        AlertDialog(
            onDismissRequest = { showPasswordChoice = false },
            title = { Text("Sicherung mit Passwort schützen?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) { Text("Ziel gespeichert. Mit Passwort kann niemand ohne das Passwort die Sicherung öffnen – auch Sie nicht. " +
                    "Ohne Passwort ist die Sicherung eine normale ZIP-Datei, die jeder öffnen kann, der Zugriff auf das Ziel hat. " +
                    "Sie können das später jederzeit ändern.") }
            },
            confirmButton = { OutlinedButton(onClick = { showPasswordChoice = false; showPasswordSetup = true }) { Text("Mit Passwort") } },
            dismissButton = {
                OutlinedButton(onClick = {
                    showPasswordChoice = false
                    message = "Ziel gespeichert, ohne Passwort. Tipp: einmal „Jetzt sichern“ tippen, um es zu testen."
                }) { Text("Ohne Passwort") }
            }
        )
    }
    if (showPasswordSetup) {
        PasswordSetupDialog(
            onDismiss = { showPasswordSetup = false },
            onSet = { pw ->
                runCatching { config.password = pw }
                    .onSuccess {
                        message = "Passwort gesetzt. Neue Sicherungen werden verschlüsselt (.rabk)." +
                            if (config.targetKind == BackupConfig.TargetKind.FILE) " Hinweis: die gewählte Zieldatei behält ihren Namen." else ""
                    }
                    .onFailure { message = de.chc.rechnung.ui.components.failureText(it, "Passwort konnte nicht sicher gespeichert werden", "Das Passwort konnte nicht sicher gespeichert werden. Bitte versuchen Sie es noch einmal.") }
                showPasswordSetup = false; refresh++
            }
        )
    }
    if (showPasswordOff) {
        AlertDialog(
            onDismissRequest = { showPasswordOff = false },
            title = { Text("Verschlüsselung ausschalten?") },
            text = { Text("Neue Sicherungen werden dann als normale ZIP-Datei gespeichert, die jeder öffnen kann. Bisherige verschlüsselte Sicherungen brauchen weiterhin das alte Passwort.") },
            confirmButton = { TextButton(onClick = { config.password = null; showPasswordOff = false; refresh++ }) { Text("Ausschalten") } },
            dismissButton = { TextButton(onClick = { showPasswordOff = false }) { Text("Abbrechen") } }
        )
    }
    if (askPassword && pendingFile != null) {
        var pw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { askPassword = false; pendingFile?.let { BackupService.discard(app, it) }; pendingFile = null },
            title = { Text("Passwort des Backups") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Diese Sicherung ist verschlüsselt.")
                    OutlinedTextField(
                        value = pw, onValueChange = { pw = it }, label = { Text("Passwort") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                    )
                    passwordError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    de.chc.rechnung.ui.components.MissingLine(de.chc.rechnung.ui.components.openPoints((pw.isEmpty()) to de.chc.rechnung.ui.components.OpenPoint("Passwort")))
                }
            },
            confirmButton = { de.chc.rechnung.ui.components.GreyTextButton("Öffnen", de.chc.rechnung.ui.components.openPoints((pw.isEmpty()) to de.chc.rechnung.ui.components.OpenPoint("Passwort")), { pendingFile?.let { inspectAndConfirm(it, pw) } }, enabled = !busy) },
            dismissButton = { TextButton(onClick = { askPassword = false; pendingFile?.let { BackupService.discard(app, it) }; pendingFile = null }) { Text("Abbrechen") } }
        )
    }
    confirm?.let { (contents, current) ->
        RestoreConfirmDialog(
            backup = contents.manifest,
            current = current,
            compatible = BackupService.isCompatible(app, contents.manifest),
            nextNumberAfter = run {
                val s = remember { mutableStateOf("") }
                LaunchedEffect(contents) {
                    val settings = app.settingsRepository.settingsFlow.first()
                    val a = current.nextInvoiceYear to current.nextInvoiceSequence
                    val b = contents.manifest.nextInvoiceYear to contents.manifest.nextInvoiceSequence
                    val (y, n) = if (b.first > a.first || (b.first == a.first && b.second > a.second)) b else a
                    s.value = settings.copy(numberSequenceYear = y, nextInvoiceSequence = n).previewNextInvoiceNumber()
                }
                s.value
            },
            busy = busy,
            onDismiss = { contents.close(); confirm = null },
            onConfirm = {
                scope.launch {
                    busy = true
                    try {
                        BackupService.restore(app, contents)
                        RestartActivity.restartApp(context)
                    } catch (e: Exception) {
                        contents.close(); busy = false; confirm = null
                        message = "Wiederherstellen fehlgeschlagen. " + (de.chc.rechnung.ui.components.ownReason(e)?.let { "$it " } ?: "") + "Die Sicherheitskopie liegt unter „Sicherungen auf diesem Gerät“."
                    }
                }
            }
        )
    }
}

/** After a backup by hand. Kontor hands the file to the cloud app and does not see when it is uploaded. */
private fun savedAtTarget(config: BackupConfig, r: BackupService.RunResult.Done) =
    if (isKnownCloud(config)) "Gesichert und an Ihre Cloud-App übergeben. Sie lädt die Datei hoch, sobald Internet da ist, oft nur im WLAN."
    else "Gesichert: ${r.fileName} → ${r.target}"

@Composable
private fun LocalBackupRow(file: File, enabled: Boolean, onRestore: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(BackupService.label(file.name), style = MaterialTheme.typography.bodyMedium)
            Text("${millisText(file.lastModified())} · ${BackupService.sizeText(file.length())}", style = MaterialTheme.typography.bodySmall)
        }
        TextButton(onClick = onRestore, enabled = enabled) { Text("Wiederherstellen") }
    }
}

@Composable
internal fun PasswordSetupDialog(onDismiss: () -> Unit, onSet: (String) -> Unit) {
    var a by remember { mutableStateOf("") }
    var b by remember { mutableStateOf("") }
    // M1 (pre-launch audit): raised from 6 - long enough to resist offline guessing even
    // against the raised PBKDF2 iteration count (BackupArchive.ITERATIONS).
    val error = when {
        a.isNotEmpty() && a.length < MIN_PASSWORD_LENGTH -> "Mindestens $MIN_PASSWORD_LENGTH Zeichen."
        b.isNotEmpty() && a != b -> "Die Eingaben stimmen nicht überein."
        else -> null
    }
    val open = de.chc.rechnung.ui.components.openPoints((a.length < MIN_PASSWORD_LENGTH) to de.chc.rechnung.ui.components.OpenPoint("Passwort (mindestens $MIN_PASSWORD_LENGTH Zeichen)"), (b.isEmpty() || a != b) to de.chc.rechnung.ui.components.OpenPoint("gleiche Wiederholung"))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Backup-Passwort festlegen") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = a, onValueChange = { a = it }, label = { Text("Passwort") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                OutlinedTextField(value = b, onValueChange = { b = it }, label = { Text("Wiederholen") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                de.chc.rechnung.ui.components.MissingLine(open)
                Text("Ohne dieses Passwort lässt sich eine verschlüsselte Sicherung nicht wiederherstellen. Bitte z. B. aufschreiben und sicher aufbewahren.",
                    style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { de.chc.rechnung.ui.components.GreyTextButton("Festlegen", open, { onSet(a) }) },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } }
    )
}

@Composable
private fun RestoreConfirmDialog(
    backup: BackupManifest,
    current: BackupManifest,
    compatible: Boolean,
    nextNumberAfter: String,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    // 744 (rule 7): replaces every record on the device – loud, even though a safety copy is kept.
    de.chc.rechnung.ui.components.LoudConfirmDialog(
        title = "Backup wiederherstellen?",
        confirmLabel = "Ersetzen & neu starten",
        confirmEnabled = compatible && !busy,
        onConfirm = onConfirm,
        onDismiss = { if (!busy) onDismiss() }
    ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Backup vom ${isoText(backup.createdAt)} (App ${backup.appVersion})", fontWeight = FontWeight.Bold)
                Text("${de.chc.rechnung.ui.components.counted(backup.customers, "Kunde", "Kunden")} · ${de.chc.rechnung.ui.components.counted(backup.invoices, "Rechnung", "Rechnungen")} · letzte Nr. ${backup.lastInvoiceNumber ?: "–"}")
                Text("Jetzt auf diesem Gerät", fontWeight = FontWeight.Bold)
                Text("${de.chc.rechnung.ui.components.counted(current.customers, "Kunde", "Kunden")} · ${de.chc.rechnung.ui.components.counted(current.invoices, "Rechnung", "Rechnungen")} · letzte Nr. ${current.lastInvoiceNumber ?: "–"}")
                if (!compatible) {
                    Text("Dieses Backup stammt aus einer neueren App-Version. Bitte zuerst die App aktualisieren.", color = MaterialTheme.colorScheme.error)
                } else {
                    if (current.finalizedInvoices > backup.finalizedInvoices) {
                        Text(
                            "Achtung: Das Gerät hat ${counted(current.finalizedInvoices - backup.finalizedInvoices, "abgeschlossene Rechnung", "abgeschlossene Rechnungen")} mehr als das Backup. " +
                                "Sie fehlen nach dem Wiederherstellen (sie bleiben in der Sicherheitskopie).",
                            color = de.chc.rechnung.ui.theme.AppColors.current.danger
                        )
                    }
                    Text("Nächste Rechnungsnummer danach: $nextNumberAfter – bereits vergebene Nummern werden nie erneut verwendet.")
                    Text("Alle aktuellen Daten werden ersetzt. Vorher wird automatisch eine Sicherheitskopie gespeichert. Die App startet danach neu.")
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
    }
}

/**
 * Warning on Home and in the Rechnungen list (721, Claas 07.12.2026): the last backup failed, or a planned automatic
 * backup was missed ([de.chc.rechnung.domain.backup.BackupScheduler.isOverdue]) – with "Jetzt sichern" right there.
 * [showNotSetUp]: also remind when no backup target is chosen yet (Home only).
 */
@Composable
fun BackupAlert(onOpenBackup: () -> Unit, showNotSetUp: Boolean, modifier: Modifier = Modifier.fillMaxWidth(), onSetUp: (() -> Unit)? = null) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    val config = remember(refresh) { BackupConfig(app) }
    val notSetUp = config.targetKind == null
    val overdue = de.chc.rechnung.domain.backup.BackupScheduler.isOverdue(config)
    val error = config.lastError
    if (result == null && error == null && !overdue && !(showNotSetUp && notSetUp)) return
    val onClick = if (result == null && error == null && !overdue && notSetUp && onSetUp != null) onSetUp else onOpenBackup
    de.chc.rechnung.ui.components.AlignedCard(modifier.clickable(onClick = onClick), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                result ?: when {
                    error != null -> "Datensicherung: $error"
                    overdue -> "Datensicherung: Die geplante Sicherung (${de.chc.rechnung.domain.backup.BackupScheduler.describe(config)}) ist ausgefallen."
                    else -> "Datensicherung ist noch nicht eingerichtet. Tippen zum Einrichten."
                },
                style = MaterialTheme.typography.bodyMedium
            )
            if (result == null && (error != null || overdue)) de.chc.rechnung.ui.components.ButtonRow {
                Button(enabled = !busy, onClick = {
                    scope.launch {
                        busy = true
                        result = when (val r = BackupService.run(app, force = true, manual = true)) {
                            is BackupService.RunResult.Done -> if (r.target != null) savedAtTarget(config, r) else "Gesichert: ${r.fileName} (nur auf diesem Gerät)"
                            is BackupService.RunResult.Failed -> r.message
                            BackupService.RunResult.Unchanged -> "Keine Änderungen seit der letzten Sicherung."
                        }
                        busy = false; refresh++
                    }
                }) { Text("Jetzt sichern") }
                TextButton(onClick = onOpenBackup) { Text("Einstellungen") }
            }
        }
    }
}
