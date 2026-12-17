package de.chc.rechnung.belege.bank

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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

/** Kontoauszüge tab: read a CAMT/CSV file from online banking and open the review. */
@Composable
fun BankImportCard() {
    val app = rechnungApp()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var pendingCsv by remember { mutableStateOf<BankImport.Csv?>(null) }
    var review by remember { mutableStateOf(false) }
    val open by app.database.bankLineDao().observeOpenIncoming().collectAsState(initial = emptyList())

    fun result(r: BankImport.Result) {
        message = "${r.added} neue Buchung(en) eingelesen" + (if (r.skipped > 0) ", ${r.skipped} waren schon da" else "") + "."
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            message = null
            runCatching {
                val bytes = withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)!!.use { it.readBytes() } }
                if (BankImport.isCamt(bytes)) result(BankImport.importCamt(app, bytes))
                else {
                    val csv = BankImport.parseCsv(bytes)
                    val known = BankImport.rememberedMapping(context, csv)
                    if (known != null) result(BankImport.store(app, BankImport.rows(csv, known), "CSV")) else pendingCsv = csv
                }
            }.onFailure { message = (it as? BankImport.NotReadable)?.message ?: "Die Datei konnte nicht gelesen werden." }
        }
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Zahlungseingänge aus dem Kontoauszug", fontWeight = FontWeight.Bold)
            Text("Speichern Sie im Online-Banking die Umsätze als CAMT- oder CSV-Datei und lesen Sie sie hier ein. Die App schlägt vor, " +
                "welche Zahlung zu welcher Rechnung gehört – Sie bestätigen jede Buchung.", style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { pick.launch(arrayOf("text/xml", "application/xml", "text/csv", "text/comma-separated-values", "text/plain", "application/octet-stream")) }) {
                Text("Umsatz-Datei einlesen")
            }
            if (open.isNotEmpty()) Button(onClick = { review = true }) { Text("${open.size} Zahlungseingang/-eingänge prüfen") }
            message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
    pendingCsv?.let { csv ->
        CsvMappingDialog(csv, onDismiss = { pendingCsv = null }) { m ->
            pendingCsv = null
            BankImport.rememberMapping(context, csv, m)
            scope.launch { result(BankImport.store(app, BankImport.rows(csv, m), "CSV")) }
        }
    }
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
            Text("Kontoauszug: ${open.size} Zahlung(en) erkannt", fontWeight = FontWeight.Bold)
            Text("Prüfen Sie, zu welcher Rechnung sie gehören, und buchen Sie sie mit einem Tipp.", style = MaterialTheme.typography.bodySmall)
            Button(onClick = { review = true }) { Text("Zahlungen prüfen") }
        }
    }
    if (review) BankLinesReview(onClose = { review = false })
}

@Composable
private fun CsvMappingDialog(csv: BankImport.Csv, onDismiss: () -> Unit, onOk: (BankImport.CsvMapping) -> Unit) {
    val guess = BankImport.guessMapping(csv.header)
    val cols = listOf(-1) + csv.header.indices.toList()
    fun label(i: Int) = if (i < 0) "– keine –" else csv.header[i].ifBlank { "Spalte ${i + 1}" }
    var date by remember { mutableStateOf(guess?.date ?: 0) }
    var amount by remember { mutableStateOf(guess?.amount ?: 0) }
    var party by remember { mutableStateOf(guess?.counterparty ?: -1) }
    var reference by remember { mutableStateOf(guess?.reference ?: -1) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Spalten der CSV-Datei") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Diese Bank kennt die App noch. Bitte prüfen Sie, welche Spalte was enthält – beim nächsten Mal merkt sie es sich.",
                    style = MaterialTheme.typography.bodySmall)
                SelectField(label = "Datum", options = csv.header.indices.toList(), selected = date, optionLabel = ::label, onSelect = { date = it }, modifier = Modifier.fillMaxWidth())
                SelectField(label = "Betrag", options = csv.header.indices.toList(), selected = amount, optionLabel = ::label, onSelect = { amount = it }, modifier = Modifier.fillMaxWidth())
                SelectField(label = "Name (Zahler)", options = cols, selected = party, optionLabel = ::label, onSelect = { party = it }, modifier = Modifier.fillMaxWidth())
                SelectField(label = "Verwendungszweck", options = cols, selected = reference, optionLabel = ::label, onSelect = { reference = it }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = { onOk(BankImport.CsvMapping(date, amount, party, guess?.iban ?: -1, reference)) }) { Text("Einlesen") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

/** S's review page: every imported incoming payment that still waits, with the suggested invoice. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BankLinesReview(onClose: () -> Unit) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    val lines by app.database.bankLineDao().observeOpenIncoming().collectAsState(initial = emptyList())
    var openInvoices by remember { mutableStateOf<List<OpenInvoiceList.Entry>>(emptyList()) }
    var reload by remember { mutableStateOf(0) }
    var choose by remember { mutableStateOf<BankLine?>(null) }
    LaunchedEffect(reload, lines.size) { openInvoices = withContext(Dispatchers.IO) { OpenInvoiceList.load(app) } }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(topBar = {
            TopAppBar(
                title = { Text("Zahlungseingänge prüfen") },
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } },
            )
        }) { padding ->
            LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (lines.isEmpty()) item { Text("Alle eingelesenen Zahlungen sind erledigt.") }
                items(lines, key = { it.id }) { line ->
                    val match = BankImport.suggest(line, openInvoices)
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
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (match != null) Button(onClick = { scope.launch { BankImport.book(app, line, match.entry.invoiceId); reload++ } }) { Text("Buchen") }
                                OutlinedButton(onClick = { choose = line }) { Text(if (match != null) "Andere" else "Rechnung wählen") }
                                TextButton(onClick = { scope.launch { BankImport.ignore(app, line) } }) { Text("Ignorieren") }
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
                        TextButton(onClick = { choose = null; scope.launch { BankImport.book(app, line, e.invoiceId); reload++ } }, modifier = Modifier.fillMaxWidth()) {
                            Text("${e.number} · ${e.customerName} · offen ${eur.format(e.open)}")
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choose = null }) { Text("Abbrechen") } },
        )
    }
}
