package de.chc.rechnung.ui.screens

import androidx.compose.foundation.clickable
import de.chc.rechnung.ui.components.InfoNote
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import de.chc.rechnung.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.chc.rechnung.domain.testing.TestLog
import de.chc.rechnung.domain.testing.TestMode
import de.chc.rechnung.ui.ShareHelper
import de.chc.rechnung.ui.components.AlertDialog
import de.chc.rechnung.ui.components.IconButton
import de.chc.rechnung.ui.components.Switch
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.components.TopBarAction
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Optionen → App → "Testbereich (für Tester)" (0.9.5, Claas 05.12.2026). Switches how the app checks input and
 * presents problems, and shows the test log. Removed for the release (last entry in Optionen on purpose).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TestAreaScreen(onBack: () -> Unit) {
    val app = rechnungApp()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val config by remember { TestMode.flow(app.settingsRepository) }.collectAsState(initial = null)
    var entries by remember { mutableStateOf<List<TestLog.Entry>>(emptyList()) }
    var refresh by remember { mutableIntStateOf(0) }
    var onlyOverrides by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    LaunchedEffect(refresh) { entries = withContext(Dispatchers.IO) { TestLog.entries(context).asReversed() } }
    fun update(c: TestMode.Config) { scope.launch { TestMode.save(app.settingsRepository, c) } }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Testbereich") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } },
            actions = {
                TopBarAction(Icons.Filled.Share, "Test-Protokoll teilen", {
                    val f = TestLog.file(context)
                    if (f.exists()) de.chc.rechnung.ui.pdfOrSay({ toastOnMain(context, it, long = true) }, "Datei") {
                        val copy = ShareHelper.cacheFile(context, "Kontor-Test-Protokoll.csv").apply { writeBytes(f.readBytes()) }
                        ShareHelper.share(context, copy, "text/csv", "Test-Protokoll")
                    }
                }, enabled = entries.isNotEmpty())
            }
        )
    }) { padding ->
        val c = config ?: return@Scaffold
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                InfoNote(
                    "Für Tester: Hier stellen Sie ein, wie streng die App Eingaben prüft und wie sie auf Fehlendes hinweist. " +
                        "Die App merkt sich, welche Hinweise erschienen sind und was Sie damit gemacht haben (nur Feldnamen, keine Inhalte). " +
                        "Das hilft uns, die Hinweise in der fertigen App so zu gestalten, dass sie unterstützen statt bevormunden. " +
                        "Die gesetzlichen Pflichtangaben beim Abschließen einer Rechnung gelten immer."
                )
            }
            // 747 block 2 (module session): subscription state for testing, until Play Billing is in.
            item {
                Text("Abo (zum Testen)", fontWeight = FontWeight.Bold)
                Text("Stellt ein, ob Kontor als kostenlose Version (mit Grenzen) oder mit Abo läuft. Ohne Abo-Kauf in dieser Testversion.",
                    style = MaterialTheme.typography.bodySmall)
            }
            items(de.chc.rechnung.domain.Entitlement.Stand.entries) { st ->
                Choice(st.label, st.explanation, de.chc.rechnung.domain.Abo.stand == st) { de.chc.rechnung.domain.Abo.setDebug(context, st) }
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Testmodus", fontWeight = FontWeight.Bold)
                        Text(if (c.enabled) "An – die Einstellungen unten gelten." else "Aus – die App verhält sich wie für alle Nutzer.", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = c.enabled, onCheckedChange = { update(c.copy(enabled = it)) })
                }
            }
            if (c.enabled) {
                item { Text("Darstellung der Hinweise", fontWeight = FontWeight.Bold) }
                items(TestMode.Style.entries) { s -> Choice(s.label, s.explanation, c.style == s) { update(c.copy(style = s)) } }
                item { Text("Strenge", fontWeight = FontWeight.Bold) }
                items(TestMode.Strictness.entries) { s -> Choice(s.label, s.explanation, c.strictness == s) { update(c.copy(strictness = s)) } }
                item { Text("Knopf „Speichern“, solange etwas fehlt", fontWeight = FontWeight.Bold) }
                items(TestMode.ButtonMode.entries) { b -> Choice(b.label, b.explanation, c.button == b) { update(c.copy(button = b)) } }
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Zeile „Noch offen: …“ unter Speichern")
                            Text("Zählt laufend auf, was noch fehlt; „✓ Datensatz ist vollständig.“ wenn alles da ist.", style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(checked = c.counter, onCheckedChange = { update(c.copy(counter = it)) })
                    }
                }
                item {
                    Text("Experimente", fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Adresse frei eingeben anbieten")
                            Text("Im Kunden-Formular erscheint „Adresse frei eingeben (Test)“: ein Textfeld statt Straße/PLZ/Ort.", style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(checked = c.freeAddress, onCheckedChange = { update(c.copy(freeAddress = it)) })
                    }
                }
            }
            item {
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                val overrides = entries.count { it.isOverride }
                Text("Test-Protokoll (${entries.size} Einträge, davon $overrides × ⚑ trotzdem)", fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = onlyOverrides, onCheckedChange = { onlyOverrides = it })
                    Spacer(Modifier.width(8.dp))
                    Text("Nur ⚑ „trotzdem“ zeigen", style = MaterialTheme.typography.bodyMedium)
                }
                TextButton(onClick = { refresh++ }) { Text("Aktualisieren") }
            }
            val shown = if (onlyOverrides) entries.filter { it.isOverride } else entries
            if (shown.isEmpty()) item { Text("Noch keine Einträge.", style = MaterialTheme.typography.bodySmall) }
            items(shown.take(300)) { e ->
                Column(Modifier.fillMaxWidth()) {
                    Text(
                        e.time + "  ·  " + e.screen + "  ·  " + e.field,
                        fontWeight = if (e.isOverride) FontWeight.Bold else FontWeight.Normal, style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        TestLog.outcomeLabel(e.outcome) + "  (" + e.style.lowercase() + ", " + e.strictness.lowercase() + ")",
                        color = if (e.isOverride) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            if (entries.isNotEmpty()) item { TextButton(onClick = { confirmClear = true }) { Text("Test-Protokoll leeren") } }
        }
    }
    if (confirmClear) de.chc.rechnung.ui.components.LoudConfirmDialog(
        title = "Test-Protokoll leeren?",
        confirmLabel = "Test-Protokoll leeren",
        onConfirm = { TestLog.clear(context); confirmClear = false; refresh++ },
        onDismiss = { confirmClear = false }
    ) {
        de.chc.rechnung.ui.components.CannotBeUndone()
        Text("Alle Einträge werden gelöscht. Vorher am besten oben über „Teilen“ verschicken.")
    }
}

@Composable
private fun Choice(title: String, explanation: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(title)
            Text(explanation, style = MaterialTheme.typography.bodySmall)
        }
    }
}
