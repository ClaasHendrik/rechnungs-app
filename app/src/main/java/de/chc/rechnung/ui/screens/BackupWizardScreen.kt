package de.chc.rechnung.ui.screens

import de.chc.rechnung.ui.components.actionButton
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import de.chc.rechnung.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.chc.rechnung.domain.backup.BackupConfig
import de.chc.rechnung.domain.backup.BackupScheduler
import de.chc.rechnung.domain.backup.BackupService
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.IconButton
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.launch

/**
 * Where a backup can go, with the route that works for it (test findings #9/#10, 07.12.2026):
 * Google Drive and Dropbox offer no folder choice in the Android picker, only "save a file";
 * OneDrive, Nextcloud and the device / SD card / USB stick offer folders (at least the last 10 backups stay there).
 */
enum class BackupProvider(val label: String, val packageName: String?, val kind: BackupConfig.TargetKind, val pickerName: String) {
    GOOGLE_DRIVE("Google Drive", "com.google.android.apps.docs", BackupConfig.TargetKind.FILE, "Drive"),
    ONEDRIVE("Microsoft OneDrive", "com.microsoft.skydrive", BackupConfig.TargetKind.FOLDER, "OneDrive"),
    DROPBOX("Dropbox", "com.dropbox.android", BackupConfig.TargetKind.FILE, "Dropbox"),
    NEXTCLOUD("Nextcloud", "com.nextcloud.client", BackupConfig.TargetKind.FOLDER, "Nextcloud"),
    DEVICE("SD-Karte, USB-Stick oder Gerätespeicher", null, BackupConfig.TargetKind.FOLDER, "SD-Karte / USB-Stick"),
    OTHER("Andere Cloud-App", null, BackupConfig.TargetKind.FILE, "Ihre Cloud-App");

    val isCloud: Boolean get() = this != DEVICE

    companion object {
        fun byName(name: String?) = entries.firstOrNull { it.name == name }

        fun isInstalled(context: Context, p: BackupProvider): Boolean? {
            val pkg = p.packageName ?: return null
            return runCatching { context.packageManager.getApplicationInfo(pkg, 0); true }.getOrDefault(false)
        }

        fun launchIntent(context: Context, p: BackupProvider): Intent? =
            p.packageName?.let { context.packageManager.getLaunchIntentForPackage(it) }
    }
}

private enum class WizardStep { PROVIDER, APP_CHECK, PASSWORD, ROUTE, TEST, CHECK, DONE }

/**
 * Backup setup wizard (build 722, test finding #11, decision D-9; opened from Mehr → Datensicherung and from the
 * "nicht eingerichtet" hint on Home – option 2a, Claas 07.12.2026). Steps: provider → is its app installed →
 * password yes/no → guided choice of the target → test backup → "Sehen Sie die Datei in Ihrer Cloud?".
 * Kontor never goes online itself (D-8): the cloud app on the device does the upload.
 */
@Composable
fun BackupWizardScreen(onDone: () -> Unit) {
    val app = rechnungApp()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val config = remember { BackupConfig(app) }

    var stepName by rememberSaveable { mutableStateOf(WizardStep.PROVIDER.name) }
    val step = WizardStep.valueOf(stepName)
    fun go(s: WizardStep) { stepName = s.name }
    var providerName by rememberSaveable { mutableStateOf(config.provider ?: BackupProvider.GOOGLE_DRIVE.name) }
    val provider = BackupProvider.byName(providerName) ?: BackupProvider.GOOGLE_DRIVE
    /** The user chose the other picker (folder instead of file or the other way round) because the app did not show up. */
    var alternativeRoute by rememberSaveable { mutableStateOf(false) }
    val kind = if (alternativeRoute) (if (provider.kind == BackupConfig.TargetKind.FILE) BackupConfig.TargetKind.FOLDER else BackupConfig.TargetKind.FILE) else provider.kind
    var refresh by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var testResult by rememberSaveable { mutableStateOf<String?>(null) }
    var testOk by rememberSaveable { mutableStateOf(false) }
    var showPasswordSetup by remember { mutableStateOf(false) }
    var confirmNoPassword by remember { mutableStateOf(false) }
    var notSeen by rememberSaveable { mutableStateOf(false) }

    fun targetChosen(k: BackupConfig.TargetKind, uri: Uri) {
        runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
        config.setTarget(k, uri, BackupService.describeTarget(context, k, uri))
        config.provider = provider.name
        testResult = null; testOk = false
        go(WizardStep.TEST)
    }
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri -> if (uri != null) targetChosen(BackupConfig.TargetKind.FILE, uri) }
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri -> if (uri != null) targetChosen(BackupConfig.TargetKind.FOLDER, uri) }

    fun runTest() {
        scope.launch {
            busy = true
            when (val r = BackupService.run(app, force = true, manual = true)) {
                is BackupService.RunResult.Done -> { testOk = r.target != null; testResult = if (r.target != null) "Test-Sicherung geschrieben: ${r.fileName} → ${r.target}" else "Die Sicherung liegt nur auf diesem Gerät – das Ziel wurde nicht erreicht." }
                is BackupService.RunResult.Failed -> { testOk = false; testResult = r.message }
                BackupService.RunResult.Unchanged -> { testOk = true; testResult = "Gesichert." }
            }
            busy = false; refresh++
        }
    }

    val steps = WizardStep.entries.size - 1
    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Datensicherung einrichten") },
            navigationIcon = {
                IconButton(onClick = {
                    when (step) {
                        WizardStep.PROVIDER, WizardStep.DONE -> onDone()
                        WizardStep.APP_CHECK -> go(WizardStep.PROVIDER)
                        WizardStep.PASSWORD -> go(if (provider.packageName != null) WizardStep.APP_CHECK else WizardStep.PROVIDER)
                        WizardStep.ROUTE -> go(WizardStep.PASSWORD)
                        WizardStep.TEST -> go(WizardStep.ROUTE)
                        WizardStep.CHECK -> go(WizardStep.TEST)
                    }
                }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück") }
            }
        )
    }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            @Suppress("UNUSED_VARIABLE") val redraw = refresh
            if (step != WizardStep.DONE) {
                Text("Schritt ${step.ordinal + 1} von $steps", style = MaterialTheme.typography.labelLarge)
                LinearProgressIndicator(progress = { (step.ordinal + 1f) / steps }, modifier = Modifier.fillMaxWidth())
            }
            when (step) {
                WizardStep.PROVIDER -> {
                    StepTitle("Wo soll die Sicherung liegen?")
                    Text("Am sichersten ist ein Ort außerhalb dieses Geräts: eine Cloud oder eine SD-Karte bzw. ein USB-Stick, den Sie danach entnehmen. Kontor selbst geht dafür nie ins Internet – das übernimmt die App Ihrer Cloud.")
                    BackupProvider.entries.forEach { p ->
                        Row(
                            Modifier.fillMaxWidth().clickable { providerName = p.name },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = provider == p, onClick = { providerName = p.name })
                            Text(p.label)
                        }
                    }
                    Button(onClick = {
                        alternativeRoute = false
                        go(if (provider.packageName != null) WizardStep.APP_CHECK else WizardStep.PASSWORD)
                    }, modifier = Modifier.actionButton()) { de.chc.rechnung.ui.components.FitText("Weiter") }
                }

                WizardStep.APP_CHECK -> {
                    StepTitle("Ist die App „${provider.label}“ installiert?")
                    val installed = BackupProvider.isInstalled(context, provider) == true
                    if (installed) {
                        Text("✓ „${provider.label}“ ist auf diesem Gerät installiert. Bitte prüfen Sie kurz, dass Sie in der App angemeldet sind – sonst kann sie nichts hochladen.")
                        Button(onClick = { go(WizardStep.PASSWORD) }, modifier = Modifier.actionButton()) { de.chc.rechnung.ui.components.FitText("Weiter") }
                    } else {
                        Text(
                            "„${provider.label}“ ist auf diesem Gerät nicht installiert. Bitte installieren Sie die App aus dem Play Store, " +
                                "melden Sie sich darin an und kommen Sie dann hierher zurück.",
                            color = MaterialTheme.colorScheme.error
                        )
                        Button(onClick = { openStore(context, provider.packageName!!) }, modifier = Modifier.actionButton()) { de.chc.rechnung.ui.components.FitText("Im Play Store öffnen") }
                        OutlinedButton(onClick = { refresh++ }, modifier = Modifier.actionButton()) { de.chc.rechnung.ui.components.FitText("Erneut prüfen") }
                        TextButton(onClick = { go(WizardStep.PASSWORD) }) { Text("Sie ist installiert – trotzdem weiter") }
                    }
                }

                WizardStep.PASSWORD -> {
                    StepTitle("Mit Passwort schützen?")
                    Text(
                        "Freiwillig. " + (if (provider.isCloud) "Empfohlen, weil die Sicherung in einer Cloud liegt: " else "Empfohlen, wenn der Datenträger verloren gehen kann: ") +
                            "darin stehen Namen und Adressen Ihrer Kunden. Mit Passwort kann niemand ohne das Passwort die Sicherung öffnen – auch Sie nicht."
                    )
                    Text(if (config.password != null) "Zurzeit: mit Passwort." else "Zurzeit: ohne Passwort.", fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { if (config.password == null) showPasswordSetup = true else go(WizardStep.ROUTE) }, modifier = Modifier.weight(1f)) { Text("Mit Passwort") }
                        OutlinedButton(onClick = {
                            // Claas 10.12.2026: the user decides, but a cloud target without a password gets a warning first.
                            if (provider.isCloud) confirmNoPassword = true else { config.password = null; go(WizardStep.ROUTE) }
                        }, modifier = Modifier.weight(1f)) { Text("Ohne Passwort") }
                    }
                }

                WizardStep.ROUTE -> {
                    StepTitle(if (kind == BackupConfig.TargetKind.FILE) "Speicherort für die Sicherungsdatei wählen" else "Ordner für die Sicherungen wählen")
                    Text("Gleich öffnet sich das Auswahlfenster von Android. Dort:", fontWeight = FontWeight.Bold)
                    routeSteps(provider, kind).forEachIndexed { i, s -> Text("${i + 1}. $s") }
                    Button(onClick = {
                        if (kind == BackupConfig.TargetKind.FILE) pickFile.launch(if (config.password != null) "Kontor_Backup.rabk" else "Kontor_Backup.zip")
                        else pickFolder.launch(null)
                    }, modifier = Modifier.actionButton()) { de.chc.rechnung.ui.components.FitText("Auswahlfenster öffnen") }
                    InfoCard(
                        "„${provider.pickerName}“ erscheint dort nicht?",
                        if (!alternativeRoute)
                            "Manche Apps bieten nur eine der beiden Arten an. Versuchen Sie es mit " +
                                (if (kind == BackupConfig.TargetKind.FILE) "einer Ordnerauswahl." else "einer einzelnen Datei.")
                        else "Dann bietet die App keine automatische Sicherung an. Sie können trotzdem jederzeit von Hand sichern: " +
                            "Mehr → Datensicherung → „Einmalig sichern über Teilen“. Oder wählen Sie einen anderen Speicherort."
                    ) {
                        if (!alternativeRoute) TextButton(onClick = { alternativeRoute = true }) {
                            Text(if (kind == BackupConfig.TargetKind.FILE) "Ordner wählen statt Datei" else "Datei wählen statt Ordner")
                        } else TextButton(onClick = { alternativeRoute = false; go(WizardStep.PROVIDER) }) { Text("Anderen Speicherort wählen") }
                    }
                }

                WizardStep.TEST -> {
                    StepTitle("Test-Sicherung")
                    Text("Ziel: ${config.targetLabel.ifBlank { "–" }}")
                    Text("Jetzt einmal sichern und prüfen, ob es klappt.")
                    Button(onClick = { runTest() }, enabled = !busy, modifier = Modifier.actionButton()) { Text(if (testResult == null) "Test-Sicherung starten" else "Noch einmal sichern") }
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    testResult?.let { msg ->
                        Text(msg, color = if (testOk) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error)
                        if (testOk) Button(onClick = { notSeen = false; go(WizardStep.CHECK) }, modifier = Modifier.actionButton()) { de.chc.rechnung.ui.components.FitText("Weiter") }
                        else OutlinedButton(onClick = { go(WizardStep.ROUTE) }, modifier = Modifier.actionButton()) { de.chc.rechnung.ui.components.FitText("Anderen Speicherort wählen") }
                    }
                }

                WizardStep.CHECK -> {
                    // What counts is the place picked in Android's window, not the cloud chosen before.
                    val inCloud = provider.isCloud && !config.onThisDevice
                    StepTitle(if (inCloud) "Sehen Sie die Datei in Ihrer Cloud?" else "Sehen Sie die Datei auf dem Datenträger?")
                    val begins = if (config.targetKind == BackupConfig.TargetKind.FOLDER) BackupService.FILE_PREFIX.trimEnd('_') else "Kontor_Backup"
                    Text(
                        if (inCloud) "Öffnen Sie „${provider.pickerName}“ und schauen Sie in den gewählten Ordner. Dort sollte eine Datei liegen, die mit „$begins“ beginnt. " +
                            "Die Cloud-App braucht dafür Internet und manchmal ein bis zwei Minuten."
                        else "Öffnen Sie z. B. die App „Dateien“ und schauen Sie in den gewählten Ordner. Dort sollte eine Datei liegen, die mit „$begins“ beginnt."
                    )
                    if (inCloud) Text("Noch nicht da? Manche Cloud-Apps laden nur über WLAN hoch. Dann kommt die Sicherung an, sobald Ihr Handy im WLAN ist.")
                    if (inCloud) BackupProvider.launchIntent(context, provider)?.let { intent ->
                        OutlinedButton(onClick = { runCatching { context.startActivity(intent) } }, modifier = Modifier.actionButton()) { de.chc.rechnung.ui.components.FitText("„${provider.pickerName}“ öffnen") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(onClick = {
                            config.setupConfirmedAt = System.currentTimeMillis()
                            BackupScheduler.reschedule(context)
                            go(WizardStep.DONE)
                        }, modifier = Modifier.weight(1f)) { Text("Ja, ich sehe sie") }
                        OutlinedButton(onClick = { notSeen = true }, modifier = Modifier.weight(1f)) { Text("Nein") }
                    }
                    if (notSeen) InfoCard(
                        "Was Sie prüfen können",
                        (if (inCloud) "• Eine Minute warten und in der Cloud-App nach unten ziehen (aktualisieren).\n" +
                            "• Hat das Gerät Internet? Sind Sie in der Cloud-App angemeldet?\n" else "") +
                            "• Stimmt der Ordner? Im Ziel oben steht, wohin gesichert wurde.\n" +
                            "• Hilft nichts: anderen Speicherort wählen."
                    ) {
                        TextButton(onClick = { go(WizardStep.ROUTE) }) { Text("Anderen Speicherort wählen") }
                    }
                }

                WizardStep.DONE -> {
                    StepTitle("✓ Fertig eingerichtet")
                    Text("Ziel: ${config.targetLabel}")
                    Text("Automatische Sicherung: ${BackupScheduler.describe(config)}. Gesichert wird nur, wenn sich etwas geändert hat, spätestens alle 30 Tage.")
                    Text("Uhrzeit und Häufigkeit ändern Sie unter Mehr → Datensicherung. Fällt eine Sicherung aus, sehen Sie dort und auf der Startseite einen Hinweis.", style = MaterialTheme.typography.bodySmall)
                    Button(onClick = onDone, modifier = Modifier.actionButton()) { de.chc.rechnung.ui.components.FitText("Fertig") }
                }
            }
        }
    }
    if (confirmNoPassword) {
        de.chc.rechnung.ui.components.AlertDialog(
            onDismissRequest = { confirmNoPassword = false },
            title = { Text("Ohne Passwort in die Cloud?") },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) { Text(NO_PASSWORD_CLOUD_WARNING) } },
            confirmButton = {
                TextButton(onClick = { confirmNoPassword = false; showPasswordSetup = true }) { Text("Passwort festlegen") }
            },
            dismissButton = {
                TextButton(onClick = { confirmNoPassword = false; config.password = null; go(WizardStep.ROUTE) }) { Text("Trotzdem ohne") }
            },
            ownWidth = false,
        )
    }
    if (showPasswordSetup) {
        PasswordSetupDialog(
            onDismiss = { showPasswordSetup = false },
            onSet = { pw -> runCatching { config.password = pw }; showPasswordSetup = false; refresh++; go(WizardStep.ROUTE) }
        )
    }
}

/** Shown when a cloud target is chosen without a password (wizard) and on the backup screen while that is the case. */
const val NO_PASSWORD_CLOUD_WARNING =
    "Ohne Passwort liegen Namen, Adressen und Rechnungen Ihrer Kunden lesbar beim Cloud-Anbieter. Wer Zugang zu Ihrem " +
        "Cloud-Konto bekommt, kann alles öffnen. Als Unternehmer sind Sie für den Schutz dieser Daten verantwortlich (DSGVO). " +
        "Wir empfehlen ein Passwort – Sie entscheiden."

/** True when backups go to a cloud app without a password (provider unknown counts as cloud: we cannot tell). */
fun backupCloudWithoutPassword(config: BackupConfig): Boolean =
    config.targetKind != null && config.password == null && !config.passwordUnreadable &&
        !config.onThisDevice && BackupProvider.byName(config.provider ?: "")?.isCloud != false

/**
 * The user chose a cloud in the assistant and did not pick a place on the device after all. With a target picked on the page itself
 * we cannot tell.
 */
internal fun isKnownCloud(config: BackupConfig): Boolean = config.targetKind != null && !config.onThisDevice && BackupProvider.byName(config.provider)?.isCloud == true

/** The steps in the Android picker for this provider and kind of target. */
internal fun routeSteps(p: BackupProvider, kind: BackupConfig.TargetKind): List<String> {
    val open = if (p == BackupProvider.DEVICE) "Oben links auf ☰ (drei Striche) tippen und die SD-Karte, den USB-Stick oder den Gerätespeicher wählen."
    else "Oben links auf ☰ (drei Striche) tippen und „${p.pickerName}“ wählen."
    return if (kind == BackupConfig.TargetKind.FILE) listOf(
        open,
        if (p == BackupProvider.GOOGLE_DRIVE) "Einen Ordner öffnen, z. B. „Meine Ablage“ oder einen neuen Ordner „Kontor“." else "Einen Ordner öffnen, z. B. einen neuen Ordner „Kontor“.",
        "Den Dateinamen so lassen und unten auf „Speichern“ tippen.",
        "Kontor überschreibt diese eine Datei bei jeder Sicherung." + if (p == BackupProvider.GOOGLE_DRIVE) " Google Drive bewahrt ältere Versionen auf." else ""
    ) else listOf(
        open,
        "Einen Ordner öffnen oder neu anlegen, z. B. „Kontor-Sicherung“.",
        "Unten auf „Diesen Ordner verwenden“ und dann auf „Zulassen“ tippen.",
        "Dort bleiben mindestens die letzten ${BackupService.TARGET_KEEP} Sicherungen."
    )
}

private fun openStore(context: Context, pkg: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .recoverCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

@Composable
private fun StepTitle(text: String) = Text(text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

@Composable
private fun InfoCard(title: String, body: String, actions: @Composable () -> Unit = {}) {
    de.chc.rechnung.ui.components.AlignedCard(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontWeight = FontWeight.Bold)
            Text(body, style = MaterialTheme.typography.bodySmall)
            actions()
        }
    }
}
