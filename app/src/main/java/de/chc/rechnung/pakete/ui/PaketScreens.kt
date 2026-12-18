package de.chc.rechnung.pakete.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import de.chc.rechnung.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.chc.rechnung.domain.PracticeData
import de.chc.rechnung.pakete.Antworten
import de.chc.rechnung.pakete.has
import de.chc.rechnung.pakete.Branchenpaket
import de.chc.rechnung.pakete.PaketEntwurf
import de.chc.rechnung.pakete.PaketInstaller
import de.chc.rechnung.pakete.PaketKatalog
import de.chc.rechnung.pakete.PaketSuche
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.IconButton
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.OutlinedTextField
import de.chc.rechnung.ui.components.Checkbox
import de.chc.rechnung.ui.components.RadioButton
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.rechnungApp
import de.chc.rechnung.ui.components.InfoNote
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import de.chc.rechnung.ui.components.Card

/**
 * Stream B, C22: choose an industry package. Free text („Ihr Beruf“) → the best 1–3 packages; „Passt nicht? Alle
 * Pakete ansehen“; „Ohne Paket starten“. The typed text lives only in this screen's state, it is never stored.
 * Used from Optionen now and from the first start (stream D) later, which passes its own [onSkip].
 */
@Composable
fun PaketWahlScreen(onBack: (() -> Unit)?, onChoose: (String) -> Unit, onSkip: () -> Unit, skipLabel: String = "Ohne Paket starten") {
    val app = rechnungApp()
    val current by app.database.paketInstallationDao().observeCurrent().collectAsState(initial = null)
    var text by rememberSaveable { mutableStateOf("") }
    var showAll by rememberSaveable { mutableStateOf(false) }
    val hits = remember(text) { PaketSuche.suggest(text) }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Branchenpaket") },
            navigationIcon = { onBack?.let { b -> IconButton(onClick = b) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } } }
        )
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            current?.let { c ->
                val p = PaketKatalog.byId(c.packageId)
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Ihr Paket", style = MaterialTheme.typography.bodySmall)
                        Text(p?.name ?: c.packageId, fontWeight = FontWeight.Bold)
                        Text("Version ${c.packageVersion} · " + rechtsstandLabel(p), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Text("Welche Branche passt zu Ihnen?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("Ein Branchenpaket bringt passende Texte, Warengruppen, typische Artikel (ohne Preise) und Einstellungen mit. " +
                "Es ändert nichts, was Sie selbst eingetragen haben, und Sie können es später wechseln.", style = MaterialTheme.typography.bodyMedium)
            OutlinedTextField(value = text, onValueChange = { text = it }, modifier = Modifier.fillMaxWidth(),
                label = { Text("Ihr Beruf oder Ihre Branche") }, placeholder = { Text("z. B. Malermeister, Elektriker, Fliesenleger") })
            if (text.isNotBlank()) {
                if (hits.isEmpty()) InfoNote("Kein passendes Paket gefunden. Sehen Sie sich alle Pakete an oder starten Sie ohne Paket.")
                hits.forEach { h -> PaketCard(h.paket, highlight = h == hits.first()) { onChoose(h.paket.id) } }
            }
            TextButton(onClick = { showAll = !showAll }) { Text(if (showAll) "Alle Pakete ausblenden" else "Passt nicht? Alle Pakete ansehen") }
            if (showAll) PaketKatalog.ALL.forEach { p -> PaketCard(p, highlight = false) { onChoose(p.id) } }
            OutlinedButton(onClick = onSkip, modifier = Modifier.fillMaxWidth()) { Text(skipLabel) }
        }
    }
}

private fun rechtsstandLabel(p: Branchenpaket?): String = when {
    p == null -> ""
    p.checks.isEmpty() -> "ohne rechtliche Vorgaben"
    p.rechtsstand != null && p.fullyChecked -> "Rechtsstand ${p.rechtsstand}"
    else -> "fachliche Prüfung ausstehend"
}

@Composable
private fun PaketCard(p: Branchenpaket, highlight: Boolean, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = if (highlight) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer) else CardDefaults.cardColors()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(p.name, fontWeight = FontWeight.Bold)
            Text(p.shortText, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/**
 * Stream B: the setup questions of one package, then a preview of every change, then „Übernehmen“. After applying,
 * the practice customers can be added (only before the real start). [onDone] is called with nothing to pass on.
 */
@Composable
fun PaketEinrichtungScreen(packageId: String, onBack: () -> Unit, onDone: () -> Unit) {
    val app = rechnungApp()
    val paket = PaketKatalog.byId(packageId) ?: run { LaunchedEffect(Unit) { onBack() }; return }
    val scope = rememberCoroutineScope()
    var answers by remember { mutableStateOf<Antworten>(PaketInstaller.withDefaults(paket, emptyMap())) }
    // Rule 3: answers from an unfinished setup come back – the user chooses „Weiter bearbeiten“ or „Neu beginnen“.
    val saved = remember { PaketEntwurf.load(app, paket.id) }
    var resumeOpen by remember { mutableStateOf(saved != null) }
    var confirmRestart by remember { mutableStateOf(false) }
    var plan by remember { mutableStateOf<PaketInstaller.Plan?>(null) }
    var applied by remember { mutableStateOf<PaketInstaller.Plan?>(null) }
    var practiceAdded by remember { mutableStateOf<PaketInstaller.Uebung?>(null) }
    var canPractice by remember { mutableStateOf(false) }
    val missing = PaketInstaller.missing(paket, answers)
    LaunchedEffect(answers) { plan = if (missing.isEmpty()) PaketInstaller.plan(app, paket, answers) else null }
    LaunchedEffect(applied) { canPractice = !app.settingsRepository.isMarked(PracticeData.ECHTSTART_FLAG) }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Branchenpaket") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } }
        )
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            applied?.let { done ->
                Text("Übernommen: ${paket.name}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (done.changes.isEmpty() && done.newItems.isEmpty()) Text("Es war schon alles so eingestellt.")
                done.changes.forEach { c -> Line(c.title, c.detail) }
                done.newTables.forEach { Line("Preistabelle „${it.name}“ angelegt", "Die Preise tragen Sie unter „Preistabellen & Merkmale“ ein.") }
                if (done.newItems.isNotEmpty()) Line("${done.newItems.size} typische Artikel und Leistungen angelegt", "Ohne Preis – die Preise tragen Sie unter „Artikel & Leistungen“ ein.")
                if (done.waitingForCheck.isNotEmpty()) Line("Kommt nach der fachlichen Prüfung", "${done.waitingForCheck.size} Hinweise und Artikel")
                if (paket.practice.customers.isNotEmpty() && canPractice) {
                    val added = practiceAdded
                    if (added == null) {
                        Text("Zum Ausprobieren: Übungskunden mit „TEST“ im Namen" +
                            (if (paket.practice.documents.isNotEmpty()) ", dazu eine Beispielrechnung und ein Beispielangebot ohne Nummer" else "") +
                            ". „Übungsdaten löschen“ entfernt alles vor dem echten Start.", style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = { scope.launch { practiceAdded = PaketInstaller.loadPractice(app, paket, done.answers) } }) {
                            Text("Übungsdaten anlegen")
                        }
                    } else Text(practiceText(added))
                }
                Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Fertig") }
                return@Column
            }
            Text(paket.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(paket.shortText)
            Text("Version ${paket.version} · " + rechtsstandLabel(paket), style = MaterialTheme.typography.bodySmall)
            if (resumeOpen && saved != null) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Unfertige Eingabe", fontWeight = FontWeight.Bold)
                        Text("Sie haben die Einrichtung dieses Pakets schon begonnen. Ihre Antworten sind gespeichert.")
                        Button(onClick = { answers = PaketInstaller.withDefaults(paket, saved); resumeOpen = false }, modifier = Modifier.fillMaxWidth()) { Text("Weiter bearbeiten") }
                        OutlinedButton(onClick = { confirmRestart = true }, modifier = Modifier.fillMaxWidth()) { Text("Neu beginnen") }
                    }
                }
                if (confirmRestart) de.chc.rechnung.ui.components.LoudConfirmDialog(
                    title = "Antworten verwerfen?",
                    confirmLabel = "Antworten verwerfen",
                    onConfirm = { PaketEntwurf.clear(app, paket.id); confirmRestart = false; resumeOpen = false },
                    onDismiss = { confirmRestart = false }
                ) {
                    de.chc.rechnung.ui.components.CannotBeUndone()
                    Text("Ihre bisherigen Antworten zu diesem Paket gehen verloren.")
                }
                return@Column
            }

            paket.questions.filter { it.showIf(answers) }.forEach { q ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(q.text, fontWeight = FontWeight.Bold)
                        if (q.help.isNotEmpty()) Text(q.help, style = MaterialTheme.typography.bodySmall)
                        if (q.multi) q.options.forEach { o ->
                            // Several answers: stored as "a,b" in option order, "" = none ticked.
                            val ticked = answers.has(q.id, o.id)
                            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = ticked, role = Role.Checkbox, onValueChange = { on ->
                                val now = q.options.map { it.id }.filter { if (it == o.id) on else answers.has(q.id, it) }
                                answers = PaketInstaller.withDefaults(paket, answers + (q.id to now.joinToString(",")))
                                PaketEntwurf.save(app, paket.id, answers)
                            }), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = ticked, onCheckedChange = null)
                                Spacer(Modifier.width(8.dp))
                                Text(o.label)
                            }
                        } else q.options.forEach { o ->
                            val selected = answers[q.id] == o.id
                            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected = selected, onClick = {
                                answers = PaketInstaller.withDefaults(paket, answers + (q.id to o.id))
                                PaketEntwurf.save(app, paket.id, answers)
                            }), verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = selected, onClick = null)
                                Spacer(Modifier.width(8.dp))
                                Text(o.label)
                            }
                        }
                    }
                }
            }

            if (missing.isNotEmpty()) {
                InfoNote("Bitte beantworten Sie noch: " + missing.joinToString(" · ") { it.text })
            }
            plan?.let { p ->
                Text("Das ändert sich", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (p.changes.isEmpty() && p.newItems.isEmpty() && p.newUnits.isEmpty() && p.newTables.isEmpty()) Text("Nichts – alles ist schon so eingestellt.")
                p.changes.forEach { c -> Line(c.title, c.detail) }
                if (p.newUnits.isNotEmpty()) Line("Neue Einheiten", p.newUnits.joinToString())
                p.newTables.forEach { t ->
                    Line("Preistabelle „${t.name}“ mit ${t.entries} Einträgen, ohne Preis", t.axes.joinToString("\n") { (axis, options) -> "$axis: " + options.joinToString() })
                }
                if (p.newItems.isNotEmpty()) {
                    Line("${p.newItems.size} typische Artikel und Leistungen, ohne Preis", p.newItems.groupBy { it.group }.entries.joinToString("\n") { (g, l) -> "$g: " + l.joinToString { it.name } })
                    Text("Die Preise tragen Sie unter „Artikel & Leistungen“ selbst ein.", style = MaterialTheme.typography.bodySmall)
                }
                if (p.kept.isNotEmpty()) {
                    Text("Das bleibt, wie Sie es eingestellt haben", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    p.kept.forEach { c -> Line(c.title, c.detail) }
                }
                if (p.waitingForCheck.isNotEmpty() || paket.limits.isNotEmpty()) {
                    Text("Kommt später", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (p.waitingForCheck.isNotEmpty()) Text("Nach der fachlichen Prüfung durch Steuerberater und Anwalt: " + p.waitingForCheck.joinToString("; "), style = MaterialTheme.typography.bodySmall)
                    paket.limits.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                }
                Button(onClick = {
                    scope.launch {
                        PaketInstaller.apply(app, p)
                        PaketEntwurf.clear(app, paket.id)
                        withContext(Dispatchers.Main) { applied = p }
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("Paket übernehmen") }
            }
        }
    }
}

private fun practiceText(u: PaketInstaller.Uebung): String {
    val parts = listOfNotNull(
        u.customers.takeIf { it > 0 }?.let { "$it Übungskunden" },
        u.invoices.takeIf { it > 0 }?.let { if (it == 1) "1 Rechnung zum Prüfen" else "$it Rechnungen zum Prüfen" },
        u.offers.takeIf { it > 0 }?.let { if (it == 1) "1 Angebot" else "$it Angebote" }
    )
    return if (parts.isEmpty()) "Die Übungsdaten gibt es schon." else "Angelegt: " + parts.joinToString(", ") + "."
}

@Composable
private fun Line(title: String, detail: String) {
    Column(Modifier.fillMaxWidth()) {
        Text(title, fontWeight = FontWeight.SemiBold)
        Text(detail, style = MaterialTheme.typography.bodySmall)
    }
}
