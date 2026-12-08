package de.chc.kontor.verwaltung

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SyncAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import de.chc.kontor.desktop.changes.ChangeSession
import de.chc.kontor.desktop.changes.TabletSimulator
import de.chc.kontor.desktop.ui.Card
import de.chc.kontor.desktop.ui.HelpLine
import de.chc.kontor.desktop.ui.K
import de.chc.kontor.desktop.ui.KontorLockup
import de.chc.kontor.desktop.ui.KontorTheme
import de.chc.kontor.desktop.ui.ListRow
import de.chc.kontor.desktop.ui.Status
import de.chc.kontor.desktop.ui.StatusLabel
import de.chc.kontor.desktop.ui.TwoLines
import java.time.format.DateTimeFormatter

@Composable
fun VerwaltungApp(state: VState, platform: VPlatform) {
    KontorTheme(legible = state.legible) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            if (state.stand == null) Welcome(state, platform) else Main(state, platform)
            state.pendingFile?.takeIf { it.encrypted }?.let { PasswordDialog(state) }
            if (state.stand != null) {
                CustomerDialog(state)
                BulkEditDialog(state)
                MergeDialog(state)
                ImportDialog(state)
                ProductDialog(state)
                DecisionDialog(state, platform)
                LockedDialog(state)
                state.simRun?.let { SimulatorDialog(state, it) }
            }
            state.message?.let { m ->
                AlertDialog(onDismissRequest = { state.message = null }, confirmButton = { TextButton({ state.message = null }) { Text("OK") } },
                    text = { Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) { Text(m) } })
            }
        }
    }
}

@Composable
fun ScreenHelp(state: VState, text: String) { if (state.showHelp) HelpLine(text) }

// ================================================================================================ welcome
@Composable
private fun Welcome(state: VState, platform: VPlatform) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        KontorLockup(64)
        Spacer(Modifier.height(24.dp))
        Text("Willkommen bei Kontor ${BuildInfo.APP}", style = MaterialTheme.typography.headlineMedium)
        Text("Hier prüfen und pflegen Sie Kunden, Artikel und Firmeneinstellungen vom Tablet – auch viele auf einmal. " +
            "Was Sie ändern, geht als Änderungsdatei ans Tablet; das Tablet bleibt das Hauptgerät.",
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 900.dp))
        Spacer(Modifier.height(24.dp))
        Button(onClick = { platform.pickStandFile()?.let { state.pick(it) } }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 28.dp, vertical = 16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = K.colors.accentFill, contentColor = K.colors.onAccent)) {
            Icon(Icons.Outlined.FolderOpen, null); Spacer(Modifier.width(10.dp)); Text("Stand vom Tablet öffnen", style = MaterialTheme.typography.titleMedium)
        }
        if (state.recent.isNotEmpty()) {
            Spacer(Modifier.height(32.dp))
            Card(Modifier.widthIn(max = 980.dp), title = "Letzte Stände auf diesem PC (auch aus Kontor Büro)") {
                for (e in state.recent) ListRow(false, { state.pick(e.file) }) {
                    Icon(Icons.Outlined.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    TwoLines("Stand vom " + (e.createdAt?.format(DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm")) ?: "?") + " – " + e.deviceLabel,
                        "${e.customers} Kunden · ${e.invoices} Rechnungen")
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        Text("Kontor ${BuildInfo.APP} ${BuildInfo.VERSION} für ${de.chc.kontor.desktop.platform.Os.displayName} · Vorabversion · Ihre Daten bleiben auf Ihren Geräten.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PasswordDialog(state: VState) {
    var pw by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { state.cancelPending() },
        title = { Text("Passwort der Datensicherung") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Die Datei „${state.pendingFile?.name}“ ist verschlüsselt. Bitte geben Sie das Passwort ein, das Sie am Tablet für die Datensicherung festgelegt haben.")
                OutlinedTextField(pw, { pw = it }, Modifier.fillMaxWidth(), label = { Text("Passwort") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), isError = state.error != null)
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { Button({ state.open(pw) }) { Text("Öffnen") } },
        dismissButton = { TextButton({ state.cancelPending() }) { Text("Abbrechen") } },
    )
}

// ================================================================================================ main
private fun icon(a: VArea): ImageVector = when (a) {
    VArea.CHECK -> Icons.Outlined.Checklist; VArea.CUSTOMERS -> Icons.Outlined.People; VArea.PRODUCTS -> Icons.Outlined.Inventory2
    VArea.SETTINGS -> Icons.Outlined.Settings; VArea.DEVICES -> Icons.Outlined.Devices; VArea.CHANGES -> Icons.Outlined.SyncAlt
}

@Composable
private fun Main(state: VState, platform: VPlatform) {
    @Suppress("UNUSED_VARIABLE") val t = state.tick
    val stand = state.stand ?: return
    Column(Modifier.fillMaxSize()) {
        Surface(color = if (stand.isOld(state.now)) K.colors.warning.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stand.bandText() + (if (stand.isOld(state.now)) " – älter als ${de.chc.kontor.desktop.stand.Stand.OLD_AFTER_DAYS} Tage" else ""), Modifier.weight(1f))
                val n = state.session?.pending?.unsent ?: 0
                if (n > 0) TextButton({ state.area = VArea.CHANGES }) { Text("$n ${if (n == 1) "Änderung wartet" else "Änderungen warten"} aufs Tablet") }
                TextButton({ platform.pickStandFile()?.let(state::pick) }) { Text("Anderen Stand öffnen") }
                TextButton({ state.close() }) { Text("Schließen") }
            }
        }
        Row(Modifier.fillMaxSize()) {
            NavigationRail(Modifier.fillMaxHeight()) {
                Spacer(Modifier.height(8.dp))
                for (a in VArea.entries) {
                    val badge = when (a) {
                        VArea.CHECK -> state.checks.count { it.level == de.chc.kontor.desktop.domain.DataCheck.Level.WARNING }
                        VArea.CHANGES -> state.session?.pending?.count ?: 0
                        else -> 0
                    }
                    NavigationRailItem(selected = state.area == a, onClick = { state.area = a },
                        icon = { if (badge > 0) BadgedBox(badge = { Badge { Text("$badge") } }) { Icon(icon(a), a.label) } else Icon(icon(a), a.label) },
                        label = { Text(a.label) })
                }
            }
            Box(Modifier.weight(1f).fillMaxHeight().padding(24.dp)) {
                when (state.area) {
                    VArea.CHECK -> CheckScreen(state)
                    VArea.CUSTOMERS -> CustomersScreen(state, platform)
                    VArea.PRODUCTS -> ProductsScreen(state)
                    VArea.SETTINGS -> SettingsScreen(state)
                    VArea.DEVICES -> DevicesScreen(state)
                    VArea.CHANGES -> ChangesScreen(state, platform)
                }
            }
        }
    }
}

// ================================================================================================ shared dialogs
@Composable
private fun LockedDialog(state: VState) {
    if (!state.pendingLocked) return
    var pw by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    var confirmWipe by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = {},
        title = { Text(if (confirmWipe) "Offene Änderungen wirklich verwerfen?" else "Offene Änderungen mit altem Passwort gesichert") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (confirmWipe) Text("Die Änderungen, die Sie am PC gemacht und noch nicht ans Tablet gegeben haben, gehen verloren.")
                else {
                    Text("Am Tablet wurde das Passwort der Datensicherung geändert. Ihre noch nicht gesendeten Änderungen am PC sind mit dem " +
                        "bisherigen Passwort gesichert. Geben Sie das bisherige Passwort ein, dann übernimmt Kontor sie.")
                    OutlinedTextField(pw, { pw = it; wrong = false }, Modifier.fillMaxWidth(), label = { Text("Bisheriges Passwort") }, singleLine = true,
                        isError = wrong, visualTransformation = PasswordVisualTransformation())
                    if (wrong) Text("Dieses Passwort passt nicht.", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            if (confirmWipe) Button({ state.wipePending() }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text("Verwerfen") }
            else Button({ wrong = !state.unlockPending(pw) }) { Text("Übernehmen") }
        },
        dismissButton = { TextButton({ confirmWipe = !confirmWipe }) { Text(if (confirmWipe) "Zurück" else "Passwort unbekannt – verwerfen…") } },
    )
}

@Composable
private fun DecisionDialog(state: VState, platform: VPlatform) {
    if (!state.decisionDue) return
    val s = state.session ?: return
    var confirmDrop by remember { mutableStateOf(false) }
    val base = runCatching { java.time.LocalDateTime.parse(s.pending.base.createdAt).format(DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm")) }
        .getOrDefault(s.pending.base.createdAt)
    AlertDialog(
        onDismissRequest = {},
        title = { Text(if (confirmDrop) "Änderungen wirklich verwerfen?" else "Neuer Stand – Ihre Änderungen sind noch nicht am Tablet") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (confirmDrop) Text("${s.pending.unsent} Änderungen vom PC gehen verloren. Das lässt sich nicht rückgängig machen.")
                else {
                    Text("Sie haben am PC ${s.pending.unsent} ${if (s.pending.unsent == 1) "Änderung" else "Änderungen"} auf Basis des Stands vom $base gemacht. " +
                        "Jetzt ist ein neuerer Stand geöffnet. Was soll damit passieren?")
                    for (r in s.pending.records.filter { it.sentIn == null }.take(8)) Text("• " + s.describe(r), style = MaterialTheme.typography.bodySmall)
                    Text("Senden: Änderungsdatei jetzt speichern und ans Tablet bringen.\nBehalten: auf den neuen Stand übertragen und später senden.\nVerwerfen: Änderungen löschen.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = {
            if (confirmDrop) Button({ state.change { it.dropAll() }; state.decisionDue = false }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text("Verwerfen") }
            else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({
                    var dropped = emptyList<String>()
                    state.change { dropped = it.rebase() }
                    state.decisionDue = false
                    if (dropped.isNotEmpty()) state.message = "Am Tablet inzwischen gelöscht, daher nicht übernommen:\n" + dropped.joinToString("\n") { "• $it" }
                }) { Text("Behalten") }
                Button({ if (state.saveChangeFile(platform)) state.decisionDue = false }) { Text("Senden…") }
            }
        },
        dismissButton = { TextButton({ confirmDrop = !confirmDrop }) { Text(if (confirmDrop) "Zurück" else "Verwerfen…") } },
    )
}

@Composable
private fun SimulatorDialog(state: VState, run: SimRun) {
    val takePc = remember(run) { mutableStateMapOf<String, Boolean>() }
    AlertDialog(
        onDismissRequest = { state.simRun = null }, properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.padding(24.dp).widthIn(min = 720.dp, max = 960.dp),
        title = { Text("TEST-Tablet: Änderungen vom PC übernehmen") },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("So würde das Tablet die Datei einspielen (Format ${run.content.formatVersion}). Bei einem Konflikt entscheiden Sie pro Feld.",
                    style = MaterialTheme.typography.bodySmall)
                for (st in run.steps) {
                    val what = when (st.kind) {
                        TabletSimulator.Kind.APPLY -> "wird übernommen"; TabletSimulator.Kind.SAME -> "schon gleich"
                        TabletSimulator.Kind.CONFLICT -> "Konflikt"; TabletSimulator.Kind.DELETED -> "am Tablet gelöscht – verworfen"
                        TabletSimulator.Kind.CREATE -> "wird neu angelegt"; TabletSimulator.Kind.EXPORTED -> "Sperre wie exportiert"
                        TabletSimulator.Kind.LOG -> "ins Protokoll"; TabletSimulator.Kind.MERGE -> "wird zusammengeführt"
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(st.title + (st.field?.let { " · " + ChangeSession.label(it) } ?: ""), Modifier.weight(1f))
                        StatusLabel(if (st.kind == TabletSimulator.Kind.CONFLICT) Status.OVERDUE else Status.INFO, what)
                    }
                    if (st.kind == TabletSimulator.Kind.CONFLICT) {
                        val k = "${st.seq}:${st.field}"
                        Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(takePc[k] != true, { takePc[k] = false }); Text("Tablet behalten: „${st.tabletValue ?: ""}“", Modifier.weight(1f))
                            RadioButton(takePc[k] == true, { takePc[k] = true }); Text("PC übernehmen: „${st.pcValue ?: ""}“", Modifier.weight(1f))
                        }
                    }
                }
            }
        },
        confirmButton = { Button({ state.finishSim(run, takePc.filterValues { it }.keys) }) { Text("Einspielen und neuen Stand öffnen") } },
        dismissButton = { TextButton({ state.simRun = null }) { Text("Abbrechen") } },
    )
}
