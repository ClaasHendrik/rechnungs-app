package de.chc.rechnung.belege.bank

import de.chc.rechnung.ui.components.showUndo
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import de.chc.rechnung.ui.components.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.chc.rechnung.belege.BankLine
import de.chc.rechnung.domain.OpenInvoiceList
import de.chc.rechnung.ui.rechnungApp
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.Card
import de.chc.rechnung.ui.components.IconButton
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.SelectField
import de.chc.rechnung.ui.components.TextButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.util.Locale

private val eur = NumberFormat.getCurrencyInstance(Locale.GERMANY)
private val dmy = DateTimeFormatter.ofPattern("dd.MM.yyyy")

private fun resultText(r: BankImport.Result) =
    (if (r.added == 1) "1 neue Buchung eingelesen" else "${r.added} neue Buchungen eingelesen") +
        (if (r.skipped == 1) ", 1 war schon da" else if (r.skipped > 1) ", ${r.skipped} waren schon da" else "") + "." +
        BankImport.leftOut(r.pending, r.info).let { if (it.isEmpty()) "" else " $it" }

private fun failure(e: Throwable): String =
    (e as? BankImport.NotReadable)?.message ?: de.chc.rechnung.belege.BelegeHost.refusal(e) ?: "Die Datei konnte nicht gelesen werden."

/**
 * Entry point for a statement file handed over from outside (Android „Teilen“, called by the shared file receiver):
 * imports [uri], asks for the CSV columns once if the bank is new, then shows the review page. [onClose] when done.
 */
@Composable
fun BankStatementImport(uri: android.net.Uri, onClose: () -> Unit) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<BankImport.Result?>(null) }
    var question by remember { mutableStateOf<ColumnQuestion?>(null) }
    var review by remember { mutableStateOf(false) }
    LaunchedEffect(uri) {
        runCatching { BankImport.openFrom(app, uri) }
            .onSuccess { when (it) {
                is BankImport.Opened.Imported -> { result = it.result; message = resultText(it.result); review = true }
                is BankImport.Opened.NeedsMapping -> question = firstQuestion(it)
            } }
            .onFailure { message = failure(it) }
    }
    question?.let { q ->
        androidx.compose.runtime.key(q) {
            CsvMappingDialog(q, onDismiss = { question = null; onClose() }) { m ->
                question = null
                scope.launch {
                    runCatching { BankImport.importCsv(app, q.csv, m) }
                        .onSuccess { r -> if (r == null) question = ColumnQuestion(q.csv, Why.NOTHING_READ, m) else { result = r; message = resultText(r); review = true } }
                        .onFailure { message = failure(it) }
                }
            }
        }
    }
    if (review) BankLinesReview(onClose = onClose, notice = message, imported = result)
    else if (message != null && question == null) AlertDialog(
        onDismissRequest = onClose, title = { Text("Kontoauszug") }, text = { Text(message!!) },
        confirmButton = { TextButton(onClick = onClose) { Text("OK") } },
    )
}

/** Kontoauszüge tab: read a CAMT/CSV file from online banking and open the review. */
@Composable
fun BankImportCard() {
    val app = rechnungApp()
    var uri by remember { mutableStateOf<android.net.Uri?>(null) }
    var review by remember { mutableStateOf(false) }
    val open by app.database.bankLineDao().observeOpenIncoming().collectAsState(initial = emptyList())
    val byHand by app.database.bankLineDao().observeAdded().collectAsState(initial = emptyList())
    var added by rememberSaveable { mutableStateOf(false) }
    val removed: RemovedPayments = androidx.lifecycle.viewmodel.compose.viewModel(key = "RemovedPayments")
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { if (it != null) uri = it }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Zahlungseingänge aus dem Kontoauszug", fontWeight = FontWeight.Bold)
            Text("Speichern Sie im Online-Banking die Umsätze als CAMT- oder CSV-Datei und lesen Sie sie hier ein. Die App schlägt vor, " +
                "welche Zahlung zu welcher Rechnung gehört – Sie bestätigen jede Buchung.", style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { pick.launch(arrayOf("text/xml", "application/xml", "text/csv", "text/comma-separated-values", "text/plain", "application/octet-stream")) }) {
                Text("Umsatz-Datei einlesen")
            }
            if (open.isNotEmpty()) Button(onClick = { review = true }) { Text(if (open.size == 1) "1 Zahlungseingang prüfen" else "${open.size} Zahlungseingänge prüfen") }
            // Also when all are removed but „Rückgängig“ still waits for Kontor's answer.
            if (byHand.isNotEmpty() || removed.removed != null) TextButton(onClick = { added = true }) { Text("Selbst hinzugefügte Zahlungen (${byHand.size})") }
        }
    }
    if (added) AddedPayments(onClose = { added = false })
    uri?.let { BankStatementImport(it, onClose = { uri = null }) }
    if (review) BankLinesReview(onClose = { review = false })
}

/** For the page „Offene Posten“ (M's screen, marked block): shown only when imported payments wait for a decision. */
@Composable
fun BankPaymentsCard() {
    val app = rechnungApp()
    val open by app.database.bankLineDao().observeOpenIncoming().collectAsState(initial = emptyList())
    var review by remember { mutableStateOf(false) }
    if (open.isEmpty()) return
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(if (open.size == 1) "Kontoauszug: 1 Zahlung erkannt" else "Kontoauszug: ${open.size} Zahlungen erkannt", fontWeight = FontWeight.Bold)
            Text("Prüfen Sie, zu welcher Rechnung sie gehören, und buchen Sie sie mit einem Tipp.", style = MaterialTheme.typography.bodySmall)
            Button(onClick = { review = true }) { Text("Zahlungen prüfen") }
        }
    }
    if (review) BankLinesReview(onClose = { review = false })
}

/** Why the app asks which column of a CSV file holds what. */
private enum class Why(val text: String) {
    NEW_BANK("Diese Bank kennt die App noch nicht. Bitte prüfen Sie, welche Spalte was enthält – beim nächsten Mal merkt sie es sich."),
    NOTHING_READ("Mit dieser Auswahl konnte die App keine Buchung lesen. Bitte prüfen Sie vor allem die Spalten für Datum und Betrag."),
    WRONG_BEFORE("Für diese Bank hat sich die App eine Spalte gemerkt, die wohl nicht stimmt. Bitte prüfen Sie die Auswahl noch einmal."),
}
/** One question; a new object = asked anew, with [proposal] filled in. */
private class ColumnQuestion(val csv: BankImport.Csv, val why: Why, val proposal: BankImport.CsvMapping?)

/** A new bank: today's proposal. A choice that is wrong: that choice with only the wrong column changed, or as it was when nothing can be read that way either. */
private fun firstQuestion(n: BankImport.Opened.NeedsMapping): ColumnQuestion {
    val last = n.last ?: return ColumnQuestion(n.csv, Why.NEW_BANK, BankImport.guessMapping(n.csv.header))
    return BankImport.repaired(n.csv, last)?.let { ColumnQuestion(n.csv, Why.WRONG_BEFORE, it) } ?: ColumnQuestion(n.csv, Why.NOTHING_READ, last)
}

@Composable
private fun CsvMappingDialog(question: ColumnQuestion, onDismiss: () -> Unit, onOk: (BankImport.CsvMapping) -> Unit) {
    val csv = question.csv
    val guess = question.proposal
    val cols = listOf(-1) + csv.header.indices.toList()
    fun label(i: Int) = if (i < 0) "– keine –" else csv.header[i].ifBlank { "Spalte ${i + 1}" }
    var date by remember { mutableStateOf(guess?.date ?: 0) }
    var amount by remember { mutableStateOf(guess?.amount ?: 0) }
    var party by remember { mutableStateOf(guess?.counterparty ?: -1) }
    var reference by remember { mutableStateOf(guess?.reference ?: -1) }
    // The shared dialog, not Material's: it sets its own width. Without that a dialog with fields freezes on a phone.
    de.chc.rechnung.ui.components.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Spalten der CSV-Datei") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(question.why.text, style = MaterialTheme.typography.bodySmall)
                SelectField(label = "Datum", options = csv.header.indices.toList(), selected = date, optionLabel = ::label, onSelect = { date = it }, modifier = Modifier.fillMaxWidth())
                SelectField(label = "Betrag", options = csv.header.indices.toList(), selected = amount, optionLabel = { if (it < 0) "bitte wählen" else label(it) }, onSelect = { amount = it }, modifier = Modifier.fillMaxWidth())
                SelectField(label = "Name (Zahler)", options = cols, selected = party, optionLabel = ::label, onSelect = { party = it }, modifier = Modifier.fillMaxWidth())
                SelectField(label = "Verwendungszweck", options = cols, selected = reference, optionLabel = ::label, onSelect = { reference = it }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = { onOk(BankImport.CsvMapping(date, amount, party, guess?.iban ?: -1, reference)) }) { Text("Einlesen") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

/** The payments the user added with „Trotzdem hinzufügen“: one added by mistake can be removed here. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddedPayments(onClose: () -> Unit) {
    val app = rechnungApp()
    // The main thread named on purpose: a phone uses it anyway, but the compose test rule hands results over on the database's
    // thread, also while the page is being measured, and crashed after many rounds (BankRemoveManyRoundsTest).
    val lines by app.database.bankLineDao().observeAdded().collectAsState(initial = null, context = Dispatchers.Main)
    val snackbar = remember { androidx.compose.material3.SnackbarHostState() }
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    // No question first: „Rückgängig“ brings back what was removed while the message shows (ui-rules 7, Claas 24.12.2026).
    val state: RemovedPayments = androidx.lifecycle.viewmodel.compose.viewModel(key = "RemovedPayments")
    val close = { state.close(); onClose() }
    LaunchedEffect(state.removed) {
        val shown = state.removed ?: return@LaunchedEffect
        val message = shown.lines.singleOrNull()?.let { l -> "Entfernt: " + listOf(l.counterparty.trim().take(40), eur.format(l.amount)).filter { it.isNotEmpty() }.joinToString(", ") }
            ?: "${shown.lines.size} Zahlungen entfernt"
        val tapped = snackbar.showSnackbar(message, "Rückgängig", withDismissAction = shown.again,
            duration = if (shown.again) androidx.compose.material3.SnackbarDuration.Indefinite else androidx.compose.material3.SnackbarDuration.Long)
        if (tapped == androidx.compose.material3.SnackbarResult.ActionPerformed) state.undo(app) else state.done(shown)
    }
    LaunchedEffect(state.notice) { if (state.notice?.lineId == null && state.notice != null) list.animateScrollToItem(0) }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(snackbarHost = { androidx.compose.material3.SnackbarHost(snackbar) }, topBar = {
            TopAppBar(
                title = { Text("Selbst hinzugefügt") },
                navigationIcon = { IconButton(onClick = close) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } },
            )
        }) { padding ->
            LazyColumn(Modifier.fillMaxSize().padding(padding), state = list, contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Text("Diese Zahlungen haben Sie mit „Trotzdem hinzufügen“ ergänzt. War eine doppelt? Dann entfernen Sie sie hier.", style = MaterialTheme.typography.bodySmall) }
                state.notice?.takeIf { n -> lines.orEmpty().none { it.id == n.lineId } }?.let { n -> item { Text(n.text, color = if (n.calm) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold) } }
                if (lines?.isEmpty() == true) item { Text("Zurzeit gibt es keine selbst hinzugefügten Zahlungen.") }
                items(lines.orEmpty(), key = { it.id }) { line ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${line.bookingDate.format(dmy)} · ${eur.format(line.amount)}", fontWeight = FontWeight.Bold)
                            if (line.counterparty.isNotBlank()) Text(line.counterparty)
                            if (line.reference.isNotBlank()) Text(line.reference, style = MaterialTheme.typography.bodySmall)
                            state.notice?.takeIf { it.lineId == line.id }?.let { Text(it.text, color = MaterialTheme.colorScheme.error) }
                            TextButton(onClick = { state.remove(app, line) }) { Text("Entfernen") }
                        }
                    }
                }
                item { de.chc.rechnung.ui.components.UndoSpace(snackbar) }
            }
        }
    }
}

/**
 * S's review page: every imported incoming payment that still waits, with the suggested invoice. Right after an import
 * also, folded, the payments of the file that were already there ([imported]).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BankLinesReview(onClose: () -> Unit, notice: String? = null, imported: BankImport.Result? = null) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    val lines by app.database.bankLineDao().observeOpenIncoming().collectAsState(initial = emptyList())
    var openInvoices by remember { mutableStateOf<List<OpenInvoiceList.Entry>>(emptyList()) }
    var reload by remember { mutableStateOf(0) }
    var choose by remember { mutableStateOf<BankLine?>(null) }
    // Step 5: in the Belege app the payment is booked by Kontor, which can refuse or not answer – shown, never a crash.
    var bookError by remember { mutableStateOf<String?>(null) }
    val snackbar = remember { androidx.compose.material3.SnackbarHostState() }
    val known = imported?.known.orEmpty()
    // Two that look alike stand below each other, as long as both are open.
    val alike = remember(imported, lines) { imported?.alike.orEmpty().filter { (new, old) -> lines.any { it.id == new } && lines.any { it.id == old } } }
    val shown = remember(alike, lines) { lines.filter { l -> alike.none { it.second == l.id } }.flatMap { l -> listOf(l) + alike.filter { it.first == l.id }.mapNotNull { p -> lines.find { it.id == p.second } } } }
    var showKnown by remember { mutableStateOf(false) }
    var addedAnyway by remember(imported) { mutableStateOf(setOf<Int>()) }
    fun addAnyway(i: Int) {
        if (i in addedAnyway) return
        addedAnyway = addedAnyway + i // at once: a double tap adds it once
        scope.launch {
            val r = runCatching { BankImport.addAnyway(app, known[i], imported!!.format) }
            val line = r.getOrNull()
            if (line != null) snackbar.showUndo("Zahlung hinzugefügt") {
                val problem = BankImport.remove(app, line)
                if (problem == null) addedAnyway = addedAnyway - i else bookError = problem
            }
            else { addedAnyway = addedAnyway - i; bookError = de.chc.rechnung.belege.BelegeHost.refusal(r.exceptionOrNull()) ?: "Die Zahlung konnte nicht hinzugefügt werden." }
        }
    }
    fun bookLine(line: BankLine, invoiceId: Long) = scope.launch {
        bookError = runCatching { BankImport.book(app, line, invoiceId) }.exceptionOrNull()?.let { de.chc.rechnung.ui.components.ownReason(it) ?: "Die Zahlung konnte nicht gebucht werden. Bitte versuchen Sie es noch einmal." }
        reload++
    }
    LaunchedEffect(reload, lines.size) { openInvoices = withContext(Dispatchers.IO) { OpenInvoiceList.load(app) } }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(snackbarHost = { androidx.compose.material3.SnackbarHost(snackbar) }, topBar = {
            TopAppBar(
                title = { Text("Zahlungseingänge prüfen") },
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } },
            )
        }) { padding ->
            LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                notice?.let { item { Text(it, style = MaterialTheme.typography.bodySmall) } }
                bookError?.let { item { Text(it, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold) } }
                // Next to the sentence that says so; below 25 waiting payments nobody found it.
                val stillKnown = known.indices.filter { it !in addedAnyway }
                if (stillKnown.isNotEmpty()) {
                    item(key = "known") {
                        TextButton(onClick = { showKnown = !showKnown }) { Text((if (showKnown) "▾ " else "▸ ") + "Schon vorhanden (${stillKnown.size})", fontWeight = FontWeight.Bold) }
                    }
                    if (showKnown) {
                        item(key = "knownInfo") { Text("Diese Zahlungen sind schon gespeichert. War es wirklich noch eine weitere Zahlung? Dann fügen Sie sie hinzu.", style = MaterialTheme.typography.bodySmall) }
                        items(stillKnown, key = { "known$it" }) { i ->
                            val p = known[i]
                            Card(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("${p.date.format(dmy)} · ${eur.format(p.amount)}", fontWeight = FontWeight.Bold)
                                    if (p.counterparty.isNotBlank()) Text(p.counterparty)
                                    if (p.reference.isNotBlank()) Text(p.reference, style = MaterialTheme.typography.bodySmall)
                                    TextButton(onClick = { addAnyway(i) }) { Text("Trotzdem hinzufügen") }
                                }
                            }
                        }
                    }
                }
                if (lines.isEmpty()) item { Text("Alle eingelesenen Zahlungen sind erledigt.") }
                items(shown, key = { it.id }) { line ->
                    val match = BankImport.suggest(line, openInvoices)
                    if (alike.any { it.first == line.id }) Text("Diese beiden Zahlungen sehen gleich aus. Bitte prüfen Sie, ob es dieselbe ist.",
                        Modifier.padding(top = 8.dp, bottom = 4.dp), style = MaterialTheme.typography.bodySmall)
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${line.bookingDate.format(dmy)} · ${eur.format(line.amount)}", fontWeight = FontWeight.Bold)
                            if (line.counterparty.isNotBlank()) Text(line.counterparty)
                            if (line.reference.isNotBlank()) Text(line.reference, style = MaterialTheme.typography.bodySmall)
                            if (match != null) {
                                Text("Vorschlag: Rechnung ${match.entry.number} · ${match.entry.customerName} · offen ${eur.format(match.entry.open)}",
                                    fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                Text("Warum: ${match.why}" + if (!match.exact) " – Betrag weicht ab (Teilzahlung?)" else "", style = MaterialTheme.typography.bodySmall)
                            } else Text("Keine passende offene Rechnung gefunden.", style = MaterialTheme.typography.bodySmall)
                            de.chc.rechnung.ui.components.ButtonRow {
                                if (match != null) Button(onClick = { bookLine(line, match.entry.invoiceId) }) { Text("Buchen") }
                                OutlinedButton(onClick = { choose = line }) { Text(if (match != null) "Andere" else "Rechnung wählen") }
                                TextButton(onClick = {
                                    scope.launch {
                                        // Kontor may not answer: the payment stays in the list, and the app stays open.
                                        try { BankImport.ignore(app, line) } catch (c: kotlinx.coroutines.CancellationException) { throw c }
                                        catch (e: Exception) { bookError = de.chc.rechnung.ui.components.ownReason(e) ?: "Nicht ignoriert. Bitte versuchen Sie es noch einmal."; return@launch }
                                        snackbar.showUndo("Zahlung ignoriert", onFailed = { bookError = "Rückgängig machen hat nicht geklappt." }) { BankImport.restore(app, line) }
                                    }
                                }) { Text("Ignorieren") }
                            }
                        }
                    }
                }
            }
        }
    }
    choose?.let { line ->
        AlertDialog(
            onDismissRequest = { choose = null },
            title = { Text("Zu welcher Rechnung gehört ${eur.format(line.amount)}?") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (openInvoices.isEmpty()) item { Text("Keine offenen Rechnungen.") }
                    items(openInvoices, key = { it.invoiceId }) { e ->
                        TextButton(onClick = { choose = null; bookLine(line, e.invoiceId) }, modifier = Modifier.fillMaxWidth()) {
                            Text("${e.number} · ${e.customerName} · offen ${eur.format(e.open)}")
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choose = null }) { Text("Abbrechen") } },
        )
    }
}
