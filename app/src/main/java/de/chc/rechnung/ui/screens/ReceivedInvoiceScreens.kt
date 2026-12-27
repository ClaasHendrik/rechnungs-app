package de.chc.rechnung.ui.screens

import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.components.InfoNote
import de.chc.rechnung.ui.components.TopBarAction
import de.chc.rechnung.ui.components.AlertDialog
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.IconButton
import de.chc.rechnung.ui.components.FloatingActionButton
import de.chc.rechnung.ui.components.Checkbox
import de.chc.rechnung.ui.components.StatusKind
import de.chc.rechnung.ui.components.StatusLabel
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.*
import de.chc.rechnung.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.chc.rechnung.data.ReceivedInvoice
import de.chc.rechnung.domain.ReceivedInvoices
import de.chc.rechnung.einvoice.EInvoiceReader
import de.chc.rechnung.ui.ShareHelper
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Currency
import java.util.Locale
import de.chc.rechnung.ui.components.Card

private val rDate = DateTimeFormatter.ofPattern("dd.MM.yyyy")
private fun money(v: BigDecimal?, currency: String): String = if (v == null) "–" else
    NumberFormat.getCurrencyInstance(Locale.GERMANY).apply { runCatching { this.currency = Currency.getInstance(currency.ifBlank { "EUR" }) } }.format(v)
private fun money(v: Double?, currency: String) = money(v?.toBigDecimal(), currency)

/** Plain-German explanation, shown above the list and in the guide. */
const val RECEIVED_INTRO =
    "Seit 2025 müssen alle Betriebe E-Rechnungen von Geschäftskunden und Lieferanten empfangen können – auch Kleinunternehmer. " +
        "Eine E-Rechnung ist eine XML-Datei (XRechnung) oder eine PDF mit eingebetteten Daten (ZUGFeRD). " +
        "Hier öffnen Sie solche Dateien, lesen sie in Klarschrift und bewahren das Original auf."

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceivedInvoicesScreen(onBack: () -> Unit, onOpen: (Long) -> Unit) {
    val app = rechnungApp()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val list by app.database.receivedInvoiceDao().observeAll().collectAsState(initial = null)
    var message by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val (bytes, name) = withContext(Dispatchers.IO) {
                // 729 (review L6): same 20 MB cap as files opened from other apps.
                val b = runCatching { context.contentResolver.openInputStream(uri)?.use { de.chc.rechnung.IncomingFiles.readCapped(it) } }.getOrNull()
                val n = runCatching {
                    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                }.getOrNull().orEmpty()
                b to n
            }
            if (bytes == null) { message = "Die Datei konnte nicht gelesen werden (oder ist größer als 20 MB)."; return@launch }
            when (val r = withContext(Dispatchers.IO) { ReceivedInvoices.add(app, bytes, name) }) {
                is ReceivedInvoices.AddResult.Added -> onOpen(r.id)
                is ReceivedInvoices.AddResult.Duplicate -> { message = "Diese Rechnung ist schon gespeichert."; onOpen(r.existingId) }
                is ReceivedInvoices.AddResult.NotAnEInvoice -> message = r.reason
            }
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Empfangene E-Rechnungen") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { picker.launch(arrayOf("application/pdf", "application/xml", "text/xml", "application/octet-stream")) }) {
                Icon(Icons.Filled.Add, contentDescription = "E-Rechnung öffnen")
            }
        }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { InfoNote(RECEIVED_INTRO) }
            message?.let { m -> item { InfoNote(m, warning = true) } }
            val rows = list
            if (rows != null && rows.isEmpty()) item {
                Text(
                    "Noch keine E-Rechnung gespeichert. Tippen Sie auf „+“ und wählen Sie die Datei aus (z. B. aus dem Download-Ordner " +
                        "oder einem E-Mail-Anhang, den Sie vorher gespeichert haben).",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            items(rows.orEmpty(), key = { it.id }) { r -> ReceivedRow(r) { onOpen(r.id) } }
        }
    }
}

@Composable
private fun ReceivedRow(r: ReceivedInvoice, onClick: () -> Unit) {
    val today = LocalDate.now()
    de.chc.rechnung.ui.components.AlignedCard(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(r.sellerName.ifBlank { "Unbekannter Absender" }, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(money(r.grandTotal, r.currency), fontWeight = FontWeight.Bold)
            }
            Text(
                (if (r.isCreditNote) "Gutschrift " else "Rechnung ") + r.number + (r.issueDate?.let { " vom " + it.format(rDate) } ?: ""),
                style = MaterialTheme.typography.bodySmall
            )
            when {
                r.paid -> StatusLabel("Bezahlt", StatusKind.SUCCESS)
                r.isCreditNote -> StatusLabel("Gutschrift", StatusKind.NEUTRAL)
                r.dueDate != null && r.dueDate.isBefore(today) -> StatusLabel("Fällig seit " + r.dueDate.format(rDate), StatusKind.DANGER)
                r.dueDate != null -> StatusLabel("Zahlen bis " + r.dueDate.format(rDate), StatusKind.WARNING)
                else -> StatusLabel("Offen", StatusKind.NEUTRAL)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceivedInvoiceScreen(id: Long, onBack: () -> Unit) {
    val app = rechnungApp()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val row by app.database.receivedInvoiceDao().observeById(id).collectAsState(initial = null)
    var parsed by remember { mutableStateOf<Result<EInvoiceReader.Invoice>?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var findings by remember { mutableStateOf<List<de.chc.rechnung.einvoice.EInvoicePlausibility.Finding>?>(null) }
    LaunchedEffect(row?.storedName) {
        val r = row ?: return@LaunchedEffect
        parsed = withContext(Dispatchers.IO) { runCatching { ReceivedInvoices.read(app, r) } }
        parsed?.getOrNull()?.let { inv -> findings = withContext(Dispatchers.IO) { ReceivedInvoices.findings(app, inv) } }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(parsed?.getOrNull()?.title ?: "E-Rechnung") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } },
                actions = {
                    val r = row
                    if (r != null) {
                        // 722: print view of the e-invoice (an XRechnung is XML nobody can read).
                        TopBarAction(Icons.Filled.Print, "Lesefassung (PDF)", {
                            scope.launch {
                                de.chc.rechnung.ui.pdfOrSay({ toastOnMain(context, it, long = true) }) {
                                    val bytes = withContext(Dispatchers.IO) { ReceivedInvoices.printView(app, r) } ?: error("no print view")
                                    val f = ShareHelper.cacheFile(context, de.chc.rechnung.print.ReceivedInvoicePdfRenderer.fileName(r.storedName)).apply { writeBytes(bytes) }
                                    ShareHelper.share(context, f, "application/pdf", "Lesefassung Rechnung ${r.number} – ${r.sellerName}")
                                }
                            }
                        })
                        TopBarAction(Icons.Filled.Share, "Original teilen", {
                            val mime = if (r.sourceKind == "PDF") "application/pdf" else "application/xml"
                            ShareHelper.share(context, ReceivedInvoices.file(app, r), mime, "Rechnung ${r.number} – ${r.sellerName}")
                        })
                        IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, contentDescription = "Löschen") }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val r = row
            val p = parsed
            when {
                r == null || p == null -> Text("Wird geladen …")
                p.isFailure -> InfoNote(de.chc.rechnung.ui.components.failureText(p.exceptionOrNull(), "Die gespeicherte Datei konnte nicht gelesen werden", "Die gespeicherte Datei konnte nicht gelesen werden. Sie bleibt aufbewahrt."), warning = true)
                else -> {
                    findings?.let { PlausibilityCard(it) }
                    // M #48.2: which supplier in Kontor sent this (same matching as the Scanner).
                    val inv = p.getOrThrow()
                    val q = remember(inv) {
                        de.chc.verbund.KontorKontakteContract.Query(name = inv.seller.name, street = inv.seller.street, postalCode = inv.seller.postalCode,
                            city = inv.seller.city, email = inv.seller.email, vatId = inv.seller.vatId.ifBlank { inv.seller.taxNumber }, iban = inv.iban, role = "SUPPLIER")
                    }
                    ContactMatchCard(app, q, title = "Lieferant in Kontor", confirmedId = r.supplierId,
                        onConfirm = { id -> scope.launch { app.database.receivedInvoiceDao().setSupplier(r.id, id) } })
                    ReceivedInvoiceBody(inv)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = r.paid, onCheckedChange = { v -> scope.launch { de.chc.rechnung.ausgang.OutgoingPayments.setPaidByHand(app, r, v) } })
                        Text("Habe ich bezahlt (nur als Merkhilfe für Sie)")
                    }
                    de.chc.rechnung.ausgang.LinkedPaymentsCard(de.chc.rechnung.ausgang.OutgoingMatch.Kind.RECEIVED_INVOICE, r.id)
                    Text(
                        "Original: ${r.originalName} · empfangen am " +
                            java.time.Instant.ofEpochMilli(r.receivedAt).atZone(java.time.ZoneId.systemDefault()).format(rDate) +
                            " · aufbewahren bis ${ReceivedInvoices.keepUntil(r).format(rDate)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
    if (confirmDelete) {
        val r = row
        val stillKeep = r != null && LocalDate.now() <= ReceivedInvoices.keepUntil(r)
        de.chc.rechnung.ui.components.LoudConfirmDialog(
            title = "E-Rechnung löschen?",
            confirmLabel = "E-Rechnung löschen",
            onConfirm = {
                confirmDelete = false
                if (r != null) scope.launch { ReceivedInvoices.delete(app, r); onBack() }
            },
            onDismiss = { confirmDelete = false }
        ) {
                de.chc.rechnung.ui.components.CannotBeUndone()
                Text(
                    if (stillKeep) "Achtung: Rechnungen müssen 8 Jahre aufbewahrt werden – diese bis ${ReceivedInvoices.keepUntil(r!!).format(rDate)}. " +
                        "Löschen Sie sie nur, wenn sie doppelt ist, falsch war oder Sie das Original woanders aufbewahren."
                    else "Die Datei wird aus der App gelöscht."
                )
        }
    }
}

/** 722: result of the plausibility check – warnings only, never blocks. */
@Composable
fun PlausibilityCard(findings: List<de.chc.rechnung.einvoice.EInvoicePlausibility.Finding>) {
    val warnings = findings.count { it.level == de.chc.rechnung.einvoice.EInvoicePlausibility.Level.WARNING }
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = if (warnings > 0) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                when {
                    findings.isEmpty() -> "✓ Beträge und Pflichtangaben sind plausibel."
                    warnings == 0 -> "Beträge und Pflichtangaben sind plausibel – mit Hinweisen:"
                    warnings == 1 -> "Bitte prüfen – 1 Auffälligkeit:"
                    else -> "Bitte prüfen – $warnings Auffälligkeiten:"
                },
                fontWeight = FontWeight.Bold
            )
            findings.forEach { f ->
                Text((if (f.level == de.chc.rechnung.einvoice.EInvoicePlausibility.Level.WARNING) "⚠ " else "• ") + f.text, style = MaterialTheme.typography.bodySmall)
            }
            Text(
                "Kontor rechnet nach und prüft die Pflichtangaben nach § 14 UStG. Das ist keine formale Prüfung der E-Rechnung; " +
                    "bei Zweifeln fragen Sie den Absender oder Ihre Steuerberatung.",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

/** Readable view of an e-invoice: who, what, how much, how to pay. */
@Composable
fun ReceivedInvoiceBody(inv: EInvoiceReader.Invoice) {
    val cur = inv.currency
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Section("Von") { PartyText(inv.seller) }
        Section("An") { PartyText(inv.buyer) }
        Section("Rechnung") {
            KeyValue("Nummer", inv.number)
            inv.issueDate?.let { KeyValue("Datum", it.format(rDate)) }
            inv.deliveryDate?.let { KeyValue("Lieferung/Leistung", it.format(rDate)) }
            inv.dueDate?.let { KeyValue("Fällig am", it.format(rDate)) }
            if (inv.buyerReference.isNotBlank()) KeyValue("Ihre Referenz", inv.buyerReference)
            KeyValue("Format", "${if (inv.profile.contains("xrechnung", true)) "XRechnung" else "EN 16931"} · ${inv.syntax} · ${inv.sourceKind}")
        }
        if (inv.lines.isNotEmpty()) Section("Positionen") {
            inv.lines.forEach { l ->
                Column(Modifier.padding(vertical = 4.dp)) {
                    Row {
                        Text(l.name.ifBlank { "Position ${l.position}" }, modifier = Modifier.weight(1f))
                        Text(money(l.lineTotal, cur))
                    }
                    val qty = l.quantity?.stripTrailingZeros()?.toPlainString()?.replace('.', ',')
                    Text(
                        listOfNotNull(
                            qty?.let { "$it ${unitWord(l.unitCode)}".trim() },
                            l.netPrice?.let { "je " + money(it, cur) + " netto" },
                            l.vatPercent?.let { "USt " + it.stripTrailingZeros().toPlainString().replace('.', ',') + " %" }
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
        Section("Beträge") {
            KeyValue("Summe netto", money(inv.taxBasisTotal ?: inv.lineTotal, cur))
            inv.taxes.forEach { t ->
                val label = when {
                    t.category == "E" -> "Steuerfrei" + (t.reason.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: "")
                    t.category == "AE" -> "Steuerschuldnerschaft des Leistungsempfängers"
                    t.category == "Z" -> "Nullsatz"
                    else -> "USt " + (t.percent?.stripTrailingZeros()?.toPlainString()?.replace('.', ',') ?: "?") + " %"
                }
                KeyValue(label, money(t.amount, cur))
            }
            KeyValue("Gesamt", money(inv.grandTotal, cur), bold = true)
            if (inv.prepaid != null && inv.prepaid.signum() != 0) KeyValue("Bereits bezahlt", money(inv.prepaid, cur))
            if (inv.duePayable != null && inv.duePayable != inv.grandTotal) KeyValue("Zu zahlen", money(inv.duePayable, cur), bold = true)
        }
        if (inv.iban.isNotBlank() || inv.paymentTerms.isNotBlank()) Section("Bezahlen") {
            if (inv.iban.isNotBlank()) KeyValue("IBAN", inv.iban.chunked(4).joinToString(" "))
            if (inv.bic.isNotBlank()) KeyValue("BIC", inv.bic)
            if (inv.accountName.isNotBlank()) KeyValue("Kontoinhaber", inv.accountName)
            if (inv.paymentReference.isNotBlank()) KeyValue("Verwendungszweck", inv.paymentReference)
            if (inv.paymentTerms.isNotBlank()) Text(inv.paymentTerms, style = MaterialTheme.typography.bodySmall)
        }
        if (inv.notes.isNotEmpty()) Section("Hinweise") { inv.notes.forEach { Text(it, style = MaterialTheme.typography.bodySmall) } }
    }
}

private fun unitWord(code: String) = when (code) {
    "H87", "C62", "XPP" -> "Stück"; "HUR" -> "Std."; "DAY" -> "Tag(e)"; "KGM" -> "kg"; "MTR" -> "m"; "MTK" -> "m²"
    "MTQ" -> "m³"; "LTR" -> "l"; "KMT" -> "km"; "TNE" -> "t"; "LS" -> "pauschal"; "MON" -> "Monat(e)"
    else -> code
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    de.chc.rechnung.ui.components.AlignedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun KeyValue(k: String, v: String, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth()) {
        Text(k, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(v, style = MaterialTheme.typography.bodyMedium, fontWeight = if (bold) FontWeight.Bold else null)
    }
}

@Composable
private fun PartyText(p: EInvoiceReader.Party) {
    Text(p.name.ifBlank { "–" }, fontWeight = FontWeight.Bold)
    if (p.street.isNotBlank()) Text(p.street)
    val city = listOf(p.postalCode, p.city).filter { it.isNotBlank() }.joinToString(" ")
    if (city.isNotBlank()) Text(city + if (p.country.isNotBlank() && p.country != "DE") " (${p.country})" else "")
    if (p.vatId.isNotBlank()) Text("USt-IdNr. ${p.vatId}", style = MaterialTheme.typography.bodySmall)
    if (p.taxNumber.isNotBlank()) Text("Steuernummer ${p.taxNumber}", style = MaterialTheme.typography.bodySmall)
    if (p.email.isNotBlank()) Text(p.email, style = MaterialTheme.typography.bodySmall)
}
