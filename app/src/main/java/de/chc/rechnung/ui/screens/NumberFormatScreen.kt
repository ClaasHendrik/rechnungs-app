package de.chc.rechnung.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import de.chc.rechnung.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.chc.rechnung.domain.NumberFormat
import de.chc.rechnung.domain.NumberFormats
import de.chc.rechnung.ui.components.AlertDialog
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.IconButton
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.OutlinedTextField
import de.chc.rechnung.ui.components.SelectField
import de.chc.rechnung.ui.components.Switch
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.launch

/**
 * Optionen → Mehr → „Nummernformat …“ (Claas "Go" 06.12.2026). One card per kind (invoices incl. Storno, offers,
 * delivery notes). A format is locked once a document of that kind has a number; changing it then needs three
 * separate confirmations, each explaining one consequence. Rules and logging: [NumberFormats.change].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NumberFormatScreen(onBack: () -> Unit) {
    val app = rechnungApp()
    val settings by app.settingsRepository.settingsFlow.collectAsState(initial = null)
    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Nummernformat") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } }
        )
    }) { padding ->
        val s = settings ?: return@Scaffold
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Hier legen Sie fest, wie Ihre Nummern aussehen. Sie müssen nichts ändern – die Vorgabe ist üblich und passt. " +
                    "Nummern werden erst beim Abschließen vergeben und nie doppelt. Arbeiten Sie mit mehreren Geräten, " +
                    "fügt die App den Buchstaben des Geräts automatisch ein.",
                style = MaterialTheme.typography.bodyMedium
            )
            NumberFormats.Kind.entries.forEach { kind -> FormatCard(kind, NumberFormats.of(s, kind), s.numberSeriesCode) }
        }
    }
}

@Composable
private fun FormatCard(kind: NumberFormats.Kind, current: NumberFormat, series: String) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    val year = java.time.LocalDate.now().year
    var locked by remember(kind) { mutableStateOf<Boolean?>(null) }
    var unlocked by remember(kind) { mutableStateOf(false) }
    var step by remember(kind) { mutableIntStateOf(0) }
    var draft by remember(kind, current) { mutableStateOf(current) }
    var next by remember(kind) { mutableStateOf("") }
    var message by remember(kind) { mutableStateOf<String?>(null) }
    var saved by remember(kind) { mutableStateOf(false) }
    LaunchedEffect(kind, current) {
        locked = NumberFormats.isLocked(app, kind)
        next = NumberFormats.previewNext(app, kind, current)
    }
    val editable = locked == false || unlocked

    de.chc.rechnung.ui.components.AlignedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(kind.label, fontWeight = FontWeight.Bold)
            Text(
                "Aktuell: ${current.format(year, 1, series)} · " +
                    (if (current.restartsYearly) "beginnt jedes Jahr neu bei 1" else "zählt über die Jahre weiter") +
                    (if (next.isNotEmpty()) " · nächste Nummer: $next" else ""),
                style = MaterialTheme.typography.bodySmall
            )
            if (locked == true && !unlocked) {
                Text("Festgelegt, weil schon Nummern in diesem Format vergeben sind.", style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { step = 1 }) { Text("Format ändern …") }
            }
            if (editable) {
                OutlinedTextField(
                    value = draft.prefix,
                    onValueChange = { v -> draft = draft.copy(prefix = v.filter { it.isLetterOrDigit() }.take(NumberFormat.MAX_PREFIX)) },
                    label = { Text("Präfix (optional, z. B. RE)") },
                    modifier = Modifier.fillMaxWidth()
                )
                SelectField(label = "Jahr", options = NumberFormat.YearStyle.entries.toList(), selected = draft.year,
                    optionLabel = { it.label }, onSelect = { draft = draft.copy(year = it) }, modifier = Modifier.fillMaxWidth())
                SelectField(label = "Trennzeichen", options = NumberFormat.SEPARATORS, selected = draft.separator,
                    optionLabel = { if (it.isEmpty()) "keines" else "„$it“" }, onSelect = { draft = draft.copy(separator = it) }, modifier = Modifier.fillMaxWidth())
                SelectField(label = "Stellen der laufenden Nummer (mindestens)", options = (2..6).toList(), selected = draft.digits,
                    optionLabel = { "$it (${"1".padStart(it, '0')})" }, onSelect = { draft = draft.copy(digits = it) }, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Jedes Jahr neu bei 1 beginnen")
                        Text(
                            if (draft.year == NumberFormat.YearStyle.NONE) "Ohne Jahr zählt die App immer weiter – sonst gäbe es Nummern doppelt."
                            else "Aus: Die Nummern zählen über den Jahreswechsel weiter.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(checked = draft.restartsYearly, enabled = draft.year != NumberFormat.YearStyle.NONE,
                        onCheckedChange = { draft = draft.copy(yearlyRestart = it) })
                }
                Text("Vorschau: ${draft.format(year, 1, series)}, ${draft.format(year, 2, series)} …", fontWeight = FontWeight.Bold)
                draft.problem()?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                if (saved) Text("Gespeichert.", style = MaterialTheme.typography.bodySmall)
                else if (draft == current) Text("Noch nichts geändert.", style = MaterialTheme.typography.bodySmall)
                de.chc.rechnung.ui.components.ButtonRow {
                    Button(enabled = draft != current && draft.problem() == null, onClick = {
                        scope.launch {
                            message = NumberFormats.change(app, kind, draft)
                            saved = message == null
                            if (saved) unlocked = false
                        }
                    }) { Text("Speichern") }
                    if (draft != NumberFormats.default(kind)) TextButton(onClick = { draft = NumberFormats.default(kind) }) { Text("Vorgabe") }
                }
            }
        }
    }

    // Three separate confirmations, each with one consequence (plan 05.12.2026).
    val steps = listOf(
        "Bereits vergebene Nummern bleiben genau so, wie sie sind. Nur Dokumente, die Sie ab jetzt abschließen, bekommen das neue Format.",
        "Die Zählung läuft weiter und beginnt nicht wieder bei 1 – außer zum Jahreswechsel, wenn das Format das so vorsieht. Es entstehen keine Lücken und keine doppelten Nummern.",
        "Ändern Sie das Format am besten zum Jahresanfang und sprechen Sie vorher mit Ihrem Steuerberater. Die Änderung wird im Protokoll der App festgehalten."
    )
    if (step in 1..3) AlertDialog(
        onDismissRequest = { step = 0 },
        title = { Text("Format ändern – Schritt $step von 3") },
        text = { Text(steps[step - 1]) },
        confirmButton = {
            TextButton(onClick = { if (step < 3) step++ else { step = 0; unlocked = true; saved = false; message = null } }) {
                Text(if (step < 3) "Verstanden – weiter" else "Verstanden – Format ändern")
            }
        },
        dismissButton = { TextButton(onClick = { step = 0 }) { Text("Abbrechen") } },
    )
}
