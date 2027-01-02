package de.chc.rechnung.ausgang

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.ausgang.OutgoingMatch.Doc
import de.chc.rechnung.ausgang.OutgoingMatch.Kind
import de.chc.rechnung.ausgang.OutgoingMatch.Result
import de.chc.rechnung.ausgang.OutgoingMatch.Rule
import de.chc.rechnung.ausgang.OutgoingPayments.Entry
import de.chc.rechnung.ausgang.OutgoingPayments.Share
import de.chc.rechnung.belege.BelegePaymentSource
import de.chc.rechnung.ui.components.AlertDialog
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.Card
import de.chc.rechnung.ui.components.Checkbox
import de.chc.rechnung.ui.components.IconButton
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.OutlinedTextField
import de.chc.rechnung.ui.components.Text
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.showUndo
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

private val dmy = DateTimeFormatter.ofPattern("dd.MM.yyyy")
private fun eur(cents: Long): String = NumberFormat.getCurrencyInstance(Locale.GERMANY).format(cents / 100.0)

private fun Doc.label(): String =
    (if (kind == Kind.EXPENSE) "Beleg" else "Rechnung") + (if (number.isNotBlank()) " $number" else "") + " · " + party.ifBlank { "Ohne Lieferant" } +
        (date?.let { " · " + it.format(dmy) } ?: "")

private val Doc.key get() = "$kind$id"

private const val FAILED = "Das hat nicht geklappt. Bitte versuchen Sie es noch einmal."
private fun Throwable.text() = (this as? OutgoingPayments.Refused)?.message ?: FAILED

/** Everything the review shows, computed off the main thread and again after every change. */
private data class State(val entries: List<Entry>, val docs: List<Doc>, val results: Map<Long, Result>) {
    val open = entries.filter { it.isOpen }
    val suggested = open.filter { results[it.line.id].let { r -> r is Result.Suggestion || (r is Result.Several && r.docs.size > 1) } }
    val others = open - suggested.toSet()
    val done = entries.filter { !it.isOpen }
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@Composable
private fun outgoingState(app: RechnungApp): State? {
    val state by produceState<State?>(null, app) {
        val db = app.database
        withContext(Dispatchers.Default) {
            combine(BelegePaymentSource.observePayments(app), db.outgoingDao().observeLinks(), BelegePaymentSource.observeReceipts(app), db.receivedInvoiceDao().observeAll()) { lines, links, receipts, invoices ->
                { val entries = OutgoingPayments.entries(lines, links)
                    val docs = OutgoingPayments.docs(receipts, invoices, lines, links)
                    State(entries, docs, OutgoingMatch.suggestAll(entries.filter { it.isOpen }.map { it.asPayment() }, docs)) }
            }.mapLatest { it() }.collect { value = it }
        }
    }
    return state
}

/**
 * „Kontoauszüge“ tab: the way to the review. Outgoing lines were stored without being shown before, so there is no big
 * number of open tasks: the button counts only payments with a suggestion.
 */
@Composable
fun OutgoingCard() {
    val app = rechnungApp()
    if (!OutgoingPayments.available(app)) return
    val state = outgoingState(app) ?: return
    if (state.entries.isEmpty()) return
    var review by rememberSaveable { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Ausgaben aus dem Kontoauszug", fontWeight = FontWeight.Bold)
            Text("Die App schlägt vor, welche Zahlung zu welchem Beleg oder welcher Lieferantenrechnung gehört. Sie bestätigen jede Zuordnung.",
                style = MaterialTheme.typography.bodySmall)
            val n = state.suggested.size
            if (n > 0) Button(onClick = { review = true }) { Text(if (n == 1) "1 Ausgabe zuordnen" else "$n Ausgaben zuordnen") }
            else OutlinedButton(onClick = { review = true }) { Text("Ausgaben ansehen") }
        }
    }
    if (review) Review(state, onClose = { review = false })
}

/** A match the user is about to confirm that leaves a rest on a supplier invoice: paid (Skonto) or still open? */
private data class RestQuestion(val lineId: Long, val shares: List<Share>, val rest: Long) : java.io.Serializable

@Composable
fun OutgoingReview(onClose: () -> Unit) = Review(outgoingState(rechnungApp()), onClose)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Review(state: State?, onClose: () -> Unit) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var error by remember { mutableStateOf<String?>(null) }
    var choosing by rememberSaveable { mutableStateOf<Long?>(null) }
    var question by rememberSaveable { mutableStateOf<RestQuestion?>(null) }
    var showOthers by rememberSaveable { mutableStateOf(false) }
    var showDone by rememberSaveable { mutableStateOf(false) }

    fun undoable(message: String, action: suspend () -> (suspend () -> Unit)) {
        scope.launch {
            error = null
            runCatching { action() }
                .onSuccess { undo -> snackbar.showUndo(message, onFailed = { error = FAILED }) { undo() } }
                .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; error = it.text() }
        }
    }
    fun link(lineId: Long, shares: List<Share>) = undoable("Zahlung zugeordnet") {
        val ids = OutgoingPayments.link(app, lineId, shares);
        { OutgoingPayments.unlink(app, ids) }
    }
    fun confirm(lineId: Long, picked: List<Doc>, available: Long) {
        val shares = split(picked, available)
        val short = shares.firstNotNullOfOrNull { s ->
            picked.single { it.kind == s.kind && it.id == s.docId }.takeIf { it.kind == Kind.RECEIVED_INVOICE && it.openCents > s.cents }?.let { it.openCents - s.cents }
        }
        if (short != null) question = RestQuestion(lineId, shares, short) else link(lineId, shares)
    }
    fun finish(e: Entry) = undoable("Ohne Beleg erledigt") {
        OutgoingPayments.finishWithoutDocument(app, e.line.id);
        { OutgoingPayments.reopen(app, e.line.id) }
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(snackbarHost = { SnackbarHost(snackbar) }, topBar = {
            TopAppBar(title = { Text("Ausgaben zuordnen") },
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } })
        }) { padding ->
            LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 104.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                error?.let { item(key = "error") { Text(it, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold) } }
                if (state == null) { item(key = "loading") { Text("Wird geladen …") }; return@LazyColumn }
                if (state.suggested.isEmpty()) item(key = "none") { Text("Zurzeit gibt es keine Vorschläge.") }
                items(state.suggested, key = { it.line.id }) { e ->
                    PaymentCard(e, state.results[e.line.id], onLink = { confirm(e.line.id, listOf(it), e.restCents) }, onChoose = { choosing = e.line.id }, onFinish = { finish(e) })
                }
                if (state.others.isNotEmpty()) {
                    item(key = "others") { Fold("Ohne Vorschlag (${state.others.size})", showOthers) { showOthers = !showOthers } }
                    if (showOthers) items(state.others, key = { it.line.id }) { e ->
                        PaymentCard(e, null, onLink = {}, onChoose = { choosing = e.line.id }, onFinish = { finish(e) })
                    }
                }
                if (state.done.isNotEmpty()) {
                    item(key = "done") { Fold("Erledigt (${state.done.size})", showDone) { showDone = !showDone } }
                    if (showDone) items(state.done, key = { it.line.id }) { e ->
                        DoneCard(e, state.docs,
                            onUnlink = { undoable("Zuordnung gelöst") { OutgoingPayments.unlinkWithUndo(app, e.links) } },
                            onReopen = { undoable("Zahlung ist wieder offen") { OutgoingPayments.reopen(app, e.line.id); { OutgoingPayments.finishWithoutDocument(app, e.line.id) } } })
                    }
                }
            }
        }
        val chosen = choosing?.let { id -> state?.open?.firstOrNull { it.line.id == id } }
        if (chosen != null) DocChooser(chosen, state!!, onClose = { choosing = null }) { picked -> choosing = null; confirm(chosen.line.id, picked, chosen.restCents) }
        question?.let { q ->
            AlertDialog(
                onDismissRequest = { question = null },
                title = { Text("${eur(q.rest)} weniger bezahlt") },
                text = { Text("Die Zahlung ist kleiner als der offene Betrag der Rechnung. Ist die Rechnung damit bezahlt, zum Beispiel wegen Skonto?") },
                confirmButton = { TextButton(onClick = { question = null; link(q.lineId, q.shares.map { it.copy(settled = it.kind == Kind.RECEIVED_INVOICE) }) }) { Text("Rechnung ist bezahlt") } },
                dismissButton = { TextButton(onClick = { question = null; link(q.lineId, q.shares) }) { Text("Rest ist noch offen") } },
                ownWidth = false,
            )
        }
    }
}

/** Gives each document its open amount, in the chosen order, until the payment is used up. */
internal fun split(picked: List<Doc>, available: Long): List<Share> {
    var left = available
    return picked.mapNotNull { d -> minOf(d.openCents, left).takeIf { it > 0 }?.let { left -= it; Share(d.kind, d.id, it) } }
}

@Composable
private fun Fold(title: String, open: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick) { Text((if (open) "▾ " else "▸ ") + title, fontWeight = FontWeight.Bold) }
}

@Composable
private fun PaymentHead(e: Entry) {
    Text("${e.line.date.format(dmy)} · ${eur(e.cents)}", fontWeight = FontWeight.Bold)
    if (e.line.payee.isNotBlank()) Text(e.line.payee)
    if (e.line.reference.isNotBlank()) Text(e.line.reference, style = MaterialTheme.typography.bodySmall)
    if (e.links.isNotEmpty() && e.restCents > 0) Text("Davon noch nicht zugeordnet: ${eur(e.restCents)}", style = MaterialTheme.typography.bodySmall)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaymentCard(e: Entry, result: Result?, onLink: (Doc) -> Unit, onChoose: () -> Unit, onFinish: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            PaymentHead(e)
            val s = result as? Result.Suggestion
            if (s != null) {
                val unsure = s.rule == Rule.AMOUNT_AND_DATE
                Text((if (unsure) "Könnte passen: " else "Vorschlag: ") + s.doc.label() + " · offen " + eur(s.doc.openCents), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                Text("Warum: " + why(s), style = MaterialTheme.typography.bodySmall)
                val less = s.doc.openCents - e.restCents
                if (less > 0) Text("Der Betrag weicht ab: ${eur(less)} weniger." +
                    if (s.doc.kind == Kind.EXPENSE) " Bei Skonto prüfen Sie bitte den Betrag auf dem Beleg." else "", style = MaterialTheme.typography.bodySmall)
                if (less < 0) Text("Der Betrag weicht ab: ${eur(-less)} mehr. Den Rest können Sie danach zuordnen.", style = MaterialTheme.typography.bodySmall)
            } else if (result is Result.Several && result.docs.size > 1) Text("Mehrere Belege passen. Bitte wählen Sie.", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (s != null) Button(onClick = { onLink(s.doc) }) { Text("Zuordnen") }
                OutlinedButton(onClick = onChoose) { Text(if (s != null) "Andere" else "Beleg wählen") }
                TextButton(onClick = onFinish) { Text("Ohne Beleg erledigt") }
            }
        }
    }
}

private fun why(s: Result.Suggestion) = when (s.rule) {
    Rule.NUMBER_AND_AMOUNT -> "Nummer ${s.doc.number} im Verwendungszweck, gleicher Betrag"
    Rule.NUMBER_ONLY -> "Nummer ${s.doc.number} im Verwendungszweck"
    Rule.AMOUNT_AND_PARTY -> "gleicher Betrag, Empfänger passt"
    Rule.AMOUNT_AND_DATE -> "gleicher Betrag, Datum passt"
}

@Composable
private fun DoneCard(e: Entry, docs: List<Doc>, onUnlink: () -> Unit, onReopen: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            PaymentHead(e)
            e.links.forEach { l ->
                val d = docs.firstOrNull { if (l.expenseId != null) it.kind == Kind.EXPENSE && it.id == l.expenseId else it.kind == Kind.RECEIVED_INVOICE && it.id == l.receivedInvoiceId }
                Text("Zugeordnet: ${eur(OutgoingMatch.cents(l.amount))}" + (d?.let { " · " + it.label() } ?: ""), style = MaterialTheme.typography.bodySmall)
            }
            if (e.line.finished) {
                Text("Ohne Beleg erledigt", style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = onReopen) { Text("Wieder öffnen") }
            } else if (e.links.isNotEmpty()) TextButton(onClick = onUnlink) { Text("Zuordnung lösen") }
        }
    }
}

/** Choose one or several documents (collective transfer, credit card bill): best fits first, then the nearest dates. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DocChooser(e: Entry, state: State, onClose: () -> Unit, onOk: (List<Doc>) -> Unit) {
    var search by rememberSaveable { mutableStateOf("") }
    // Kept as keys, so the choice survives turning the device.
    var pickedKeys by rememberSaveable { mutableStateOf(listOf<String>()) }
    val picked = pickedKeys.mapNotNull { k -> state.docs.firstOrNull { it.key == k } }
    val first = when (val r = state.results[e.line.id]) { is Result.Several -> r.docs; is Result.Suggestion -> listOf(r.doc); else -> emptyList() }
    val open = remember(state.docs, e.line.id) {
        val rest = state.docs.filter { it.openCents > 0 && it !in first }
            .sortedWith(compareBy({ it.openCents != e.restCents }, { d -> d.date?.let { abs(ChronoUnit.DAYS.between(it, e.line.date)) } ?: Long.MAX_VALUE }))
        first + rest
    }
    val shown = open.filter { d -> search.isBlank() || (d.label() + " " + eur(d.openCents)).contains(search.trim(), ignoreCase = true) }
    val used = split(picked, e.restCents).sumOf { it.cents }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(topBar = {
            TopAppBar(title = { Text("Beleg wählen") },
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } })
        }, bottomBar = {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Ausgewählt: ${eur(used)} von ${eur(e.restCents)}", fontWeight = FontWeight.Bold)
                de.chc.rechnung.ui.components.GreyButton("Zuordnen", de.chc.rechnung.ui.components.openPoints((picked.isEmpty()) to de.chc.rechnung.ui.components.OpenPoint("mindestens ein Beleg (antippen)")), { onOk(picked) }, Modifier.fillMaxWidth())
            }
        }) { padding ->
            LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                item { Text("${e.line.date.format(dmy)} · ${e.line.payee}\nSie können mehrere wählen, zum Beispiel bei einer Kreditkartenabrechnung.", style = MaterialTheme.typography.bodySmall) }
                item { OutlinedTextField(value = search, onValueChange = { search = it }, label = { Text("Suchen (Name, Nummer, Betrag)") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                if (shown.isEmpty()) item { Text(if (open.isEmpty()) "Es gibt keinen offenen Beleg. Erfassen Sie ihn zuerst unter „Belege“." else "Nichts gefunden.") }
                if (picked.isNotEmpty() && used >= e.restCents) item { Text("Der Betrag ist voll zugeordnet. Für einen anderen Beleg zuerst einen abwählen.", style = MaterialTheme.typography.bodySmall) }
                items(shown, key = { it.key }) { d ->
                    val on = d in picked
                    val enabled = on || used < e.restCents
                    Row(Modifier.fillMaxWidth().toggleable(value = on, enabled = enabled, role = Role.Checkbox) { pickedKeys = if (on) pickedKeys - d.key else pickedKeys + d.key }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = on, onCheckedChange = null, enabled = enabled)
                        Column(Modifier.padding(start = 12.dp)) {
                            Text(d.label())
                            Text("offen ${eur(d.openCents)}" + if (d.kind == Kind.EXPENSE && !d.suggestable) " · nicht als Bankzahlung erfasst, bitte „Bezahlt mit“ prüfen" else "",
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

/** On the receipt and the supplier invoice: which bank payments belong to it. Shows nothing when there are none. */
@Composable
fun LinkedPaymentsCard(kind: Kind, docId: Long) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    val dao = app.database.outgoingDao()
    val lines by remember { BelegePaymentSource.observePayments(app) }.collectAsState(initial = emptyList())
    val links by remember { dao.observeLinks() }.collectAsState(initial = emptyList())
    var undo by remember { mutableStateOf<(suspend () -> Unit)?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val mine = links.filter { if (kind == Kind.EXPENSE) it.expenseId == docId else it.receivedInvoiceId == docId }
    if (docId == 0L || (mine.isEmpty() && undo == null && error == null)) return
    fun run(action: suspend () -> Unit) = scope.launch { error = runCatching { action() }.exceptionOrNull()?.text() }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (mine.isNotEmpty()) Text("Bezahlt laut Kontoauszug", fontWeight = FontWeight.Bold)
            mine.forEach { l ->
                val line = lines.firstOrNull { it.id == l.bankLineId }
                Text(listOfNotNull(line?.date?.format(dmy), eur(OutgoingMatch.cents(l.amount)), line?.payee?.takeIf { it.isNotBlank() }).joinToString(" · "))
                if (OutgoingPayments.available(app)) TextButton(onClick = { run { undo = OutgoingPayments.unlinkWithUndo(app, listOf(l)) } }) { Text("Zuordnung lösen") }
            }
            undo?.let { u ->
                Text("Zuordnung gelöst. Die Zahlung ist wieder offen.")
                TextButton(onClick = { run { u(); undo = null } }) { Text("Rückgängig") }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}
