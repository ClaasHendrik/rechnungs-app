package de.chc.rechnung.ui.screens
import de.chc.rechnung.ui.components.actionButton
import de.chc.rechnung.ui.components.DatePickerField
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.components.AlertDialog
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.IconButton
import de.chc.rechnung.ui.components.RadioButton

import de.chc.rechnung.ui.components.OutlinedTextField
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import de.chc.rechnung.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.domain.ImportedInvoices
import de.chc.rechnung.domain.PaymentEvaluator
import de.chc.rechnung.domain.TaxCalculator
import de.chc.rechnung.print.VordruckBackgroundImport
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val importEur = NumberFormat.getCurrencyInstance(Locale.GERMANY)
private val importDate = DateTimeFormatter.ofPattern("dd.MM.yyyy")

/** Max. long side of a photographed invoice: sharp enough to read small print later, small enough to keep storage modest. */
private const val IMPORT_IMAGE_MAX_PX = 2400

private fun parseAmount(text: String): Double? = de.chc.rechnung.domain.Amounts.parse(text)

/**
 * "Alte Rechnung importieren": attach a photo/scan/PDF of an invoice written
 * before the app was used, enter its key facts, and it joins the customer's
 * billing history (amount, paid/open/overdue). No text recognition — the
 * facts are typed, the scan is kept for reference.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportInvoiceScreen(presetCustomerId: Long, onDone: () -> Unit) {
    val app = rechnungApp()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val customers by app.database.customerDao().observeAll().collectAsState(initial = emptyList())

    var customerId by remember { mutableStateOf(presetCustomerId.takeIf { it != 0L }) }
    var originalNumber by remember { mutableStateOf("") }
    var invoiceDate by remember { mutableStateOf(LocalDate.now()) }
    var amountText by remember { mutableStateOf("") }
    var termsText by remember { mutableStateOf("14") }
    var paidState by remember { mutableStateOf(ImportedInvoices.PaidState.OPEN) }
    var partialText by remember { mutableStateOf("") }
    var paidDate by remember { mutableStateOf(LocalDate.now()) }
    var paidDateTouched by remember { mutableStateOf(false) }
    var attachment by remember { mutableStateOf<ImportedInvoices.Attachment?>(null) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var pendingCameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var showQuickCustomer by remember { mutableStateOf(false) }
    var savedInSeries by remember { mutableStateOf(0) }
    var seriesNote by remember { mutableStateOf<String?>(null) }
    val formScroll = rememberScrollState()

    val amount = parseAmount(amountText)
    val partial = parseAmount(partialText)
    val open = de.chc.rechnung.ui.components.openPoints((customerId == null) to de.chc.rechnung.ui.components.OpenPoint("Kunde"), (amount == null || amount <= 0) to de.chc.rechnung.ui.components.OpenPoint("Gesamtbetrag"), (paidState == ImportedInvoices.PaidState.PARTIAL && (partial == null || partial <= 0 || (amount != null && partial >= amount))) to de.chc.rechnung.ui.components.OpenPoint("Bisher bezahlt (weniger als der Gesamtbetrag)"))

    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingCameraUri
        if (ok && uri != null) scope.launch {
            val bmp = withContext(Dispatchers.IO) { VordruckBackgroundImport.loadBitmap(context, uri, isPdf = false, maxDimension = IMPORT_IMAGE_MAX_PX) }
            if (bmp == null) message = "Foto konnte nicht geladen werden." else { attachment = ImportedInvoices.Attachment.Image(bmp); preview = bmp; message = null }
        }
    }
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val isPdf = context.contentResolver.getType(uri) == "application/pdf"
            // A PDF is kept as it is: too large is said now, not only when saving (as for receipts).
            if (isPdf && withContext(Dispatchers.IO) { de.chc.rechnung.data.FileLimits.exceeds(context, uri, de.chc.rechnung.data.FileLimits.ATTACHMENT) }) {
                message = de.chc.rechnung.data.FileLimits.tooLarge(de.chc.rechnung.data.FileLimits.ATTACHMENT); return@launch
            }
            val bmp = withContext(Dispatchers.IO) { VordruckBackgroundImport.loadBitmap(context, uri, isPdf, maxDimension = IMPORT_IMAGE_MAX_PX) }
            when {
                bmp == null -> message = "Datei konnte nicht gelesen werden."
                isPdf -> { attachment = ImportedInvoices.Attachment.Pdf(uri); preview = bmp; message = null }
                else -> { attachment = ImportedInvoices.Attachment.Image(bmp); preview = bmp; message = null }
            }
        }
    }

    // 749: a PDF shared to Kontor („Teilen“ → „Als alte Rechnung übernehmen“) comes in already attached.
    LaunchedEffect(Unit) {
        val u = de.chc.rechnung.eingang.Eingang.abholen(de.chc.rechnung.eingang.Eingang.Ziel.ALTE_RECHNUNG_PDF) ?: return@LaunchedEffect
        val bmp = withContext(Dispatchers.IO) { VordruckBackgroundImport.loadBitmap(context, u.uri, true, maxDimension = IMPORT_IMAGE_MAX_PX) }
        if (bmp == null) message = "Datei konnte nicht gelesen werden."
        else { attachment = ImportedInvoices.Attachment.Pdf(u.uri); preview = bmp; message = null }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Alte Rechnung importieren") },
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } }
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(formScroll).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            seriesNote?.let { Text(it, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium) }
            Text(
                "Für Rechnungen, die vor der App geschrieben wurden: Original fotografieren oder als PDF/Bild wählen und die wichtigsten Angaben eintragen. Die Rechnung erscheint danach in der Rechnungshistorie und in den offenen Beträgen. Ihre Originalnummer bleibt erhalten und zählt nicht zur Nummernfolge der App.",
                style = MaterialTheme.typography.bodySmall
            )

            de.chc.rechnung.ui.components.AlignedCard {
                Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Original (optional)", fontWeight = FontWeight.Bold)
                    de.chc.rechnung.ui.components.ButtonRow {
                        OutlinedButton(onClick = {
                            val uri = VordruckBackgroundImport.createCameraCaptureUri(context)
                            pendingCameraUri = uri
                            takePicture.launch(uri)
                        }) { Text("Foto aufnehmen") }
                        OutlinedButton(onClick = { pickFile.launch(arrayOf("image/*", "application/pdf")) }) { Text("Datei wählen") }
                    }
                    preview?.let { bmp ->
                        val img = remember(bmp) { bmp.asImageBitmap() }
                        Image(
                            bitmap = img, contentDescription = "Vorschau des Originals", contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp).border(1.dp, Color.LightGray)
                        )
                        TextButton(onClick = { attachment = null; preview = null }) { Text("Original entfernen") }
                    }
                    message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            }

            CustomerPicker(customers, customerId, enabled = true, onCreateNew = { showQuickCustomer = true }) { customerId = it }
            OutlinedTextField(
                value = originalNumber, onValueChange = { originalNumber = it },
                label = { Text("Rechnungsnummer auf dem Original") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                supportingText = { Text("Wird als \"Alt ${originalNumber.ifBlank { "…" }}\" gespeichert") }
            )
            de.chc.rechnung.ui.components.FieldPair {
                DatePickerField("Rechnungsdatum", invoiceDate, enabled = true, modifier = Modifier.fillMaxWidth()) {
                    invoiceDate = it
                    if (!paidDateTouched) paidDate = it
                }
                OutlinedTextField(
                    value = termsText, onValueChange = { termsText = it.filter(Char::isDigit) },
                    label = { Text("Zahlungsziel (Tage)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth()
                )
            }
            OutlinedTextField(
                value = amountText, onValueChange = { amountText = it },
                label = { Text("Gesamtbetrag brutto (€)") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(),
                isError = amountText.isNotBlank() && (amount == null || amount <= 0)
            )

            Text("Bezahlstatus", fontWeight = FontWeight.Bold)
            Column {
                listOf(
                    ImportedInvoices.PaidState.OPEN to "Noch offen",
                    ImportedInvoices.PaidState.PAID to "Vollständig bezahlt",
                    ImportedInvoices.PaidState.PARTIAL to "Teilweise bezahlt"
                ).forEach { (state, label) ->
                    Row(
                        Modifier.fillMaxWidth().selectable(selected = paidState == state, onClick = { paidState = state }),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = paidState == state, onClick = { paidState = state })
                        Text(label)
                    }
                }
            }
            if (paidState == ImportedInvoices.PaidState.PARTIAL) {
                OutlinedTextField(
                    value = partialText, onValueChange = { partialText = it },
                    label = { Text("Bisher bezahlt (€)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth()
                )
            }
            if (paidState != ImportedInvoices.PaidState.OPEN) {
                DatePickerField("Bezahlt am", paidDate, enabled = true) { paidDate = it; paidDateTouched = true }
            }

            // 745 (Umstieg auf Kontor): "Speichern und nächste" keeps the screen open for a pile of old invoices.
            // Date and payment term stay (usually the same for a batch); everything specific to one invoice is cleared.
            fun save(andNext: Boolean) {
                if (saving) return // two quick taps
                val cid = customerId ?: return
                val gross = amount ?: return
                saving = true
                scope.launch {
                    runCatching {
                        ImportedInvoices.create(
                            app, cid, originalNumber, invoiceDate, gross, termsText.toIntOrNull() ?: 14,
                            paidState, partial ?: 0.0, paidDate, attachment
                        )
                    }.onSuccess {
                        if (!andNext) onDone() else {
                            savedInSeries += 1
                            customerId = presetCustomerId.takeIf { it != 0L }
                            originalNumber = ""; amountText = ""; partialText = ""
                            paidState = ImportedInvoices.PaidState.OPEN; paidDateTouched = false
                            attachment = null; preview = null; saving = false
                            message = null
                            seriesNote = if (savedInSeries == 1) "1 alte Rechnung übernommen – jetzt die nächste eingeben."
                                else "$savedInSeries alte Rechnungen übernommen – jetzt die nächste eingeben."
                            formScroll.animateScrollTo(0)
                        }
                    }.onFailure { e -> message = de.chc.rechnung.ui.components.failureText(e, "Speichern fehlgeschlagen", "Nicht gespeichert. Falls die Datei verschoben oder gelöscht wurde, wählen Sie sie bitte neu aus. Ihre Eingaben stehen noch da."); saving = false }
                }
            }
            de.chc.rechnung.ui.components.GreyButton(if (savedInSeries > 0) "Speichern und fertig" else "Importierte Rechnung speichern", open, { save(andNext = false) }, Modifier.fillMaxWidth(), enabled = !saving)
            OutlinedButton(onClick = { save(andNext = true) }, enabled = open.isEmpty() && !saving, modifier = Modifier.fillMaxWidth()) {
                Text("Speichern und nächste")
            }
        }
    }

    if (showQuickCustomer) {
        QuickCustomerDialog(onDismiss = { showQuickCustomer = false }, onCreated = { id, _ -> showQuickCustomer = false; customerId = id })
    }
}

/** Detail view of an imported invoice: its facts, the stored original, payments — and deleting it again. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportedInvoiceScreen(invoiceId: Long, onBack: () -> Unit) {
    val app = rechnungApp()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var invoice by remember { mutableStateOf<Invoice?>(null) }
    var customerName by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var showAddPayment by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    val payments by app.invoiceRepository.observePayments(invoiceId).collectAsState(initial = emptyList())

    LaunchedEffect(invoiceId) {
        val inv = app.database.invoiceDao().getById(invoiceId)
        invoice = inv
        customerName = inv?.let { app.database.customerDao().getById(it.customerId)?.name }.orEmpty()
        preview = inv?.attachmentPath?.let { path -> withContext(Dispatchers.IO) { ImportedInvoices.loadPreview(path) } }
    }

    val inv = invoice
    val totals = remember(inv) { inv?.let { TaxCalculator.totalsFor(it, emptyList()) } }
    val status = remember(totals, payments) {
        if (inv == null || totals == null) null
        else PaymentEvaluator.evaluateInvoice(inv, totals.grossTotal, payments.map { it.amount })
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(inv?.invoiceNumber ?: "Importierte Rechnung") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } },
                actions = { IconButton(onClick = { showDelete = true }, enabled = inv != null) { Icon(Icons.Filled.Delete, contentDescription = "Import löschen") } }
            )
        }
    ) { padding ->
        if (inv == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            de.chc.rechnung.ui.components.AlignedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Importierte Rechnung", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text(customerName, fontWeight = FontWeight.Bold)
                    Text("Rechnungsdatum ${inv.invoiceDate.format(importDate)} · Zahlungsziel ${de.chc.rechnung.ui.components.counted(inv.paymentTermsDays, "Tag", "Tage")}")
                    Text("Betrag ${importEur.format(inv.importedGrossTotal ?: 0.0)} (brutto)")
                }
            }
            val path = inv.attachmentPath
            if (path != null) {
                preview?.let { bmp ->
                    val img = remember(bmp) { bmp.asImageBitmap() }
                    de.chc.rechnung.ui.components.ZoomableBox(Modifier.fillMaxWidth().border(1.dp, Color.LightGray)) {
                        Image(bitmap = img, contentDescription = "Original", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth())
                    }
                }
                OutlinedButton(onClick = {
                    val uri = ImportedInvoices.shareUri(context, path)
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, if (ImportedInvoices.isPdf(path)) "application/pdf" else "image/jpeg")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching { context.startActivity(Intent.createChooser(intent, "Original öffnen")) }
                }, modifier = Modifier.actionButton()) { de.chc.rechnung.ui.components.FitText("Original in voller Größe öffnen") }
            } else {
                Text("Kein Original hinterlegt.", style = MaterialTheme.typography.bodySmall)
            }
            PaymentsCard(
                totals = totals, status = status, payments = payments,
                onAddPayment = { showAddPayment = true },
                onReversePayment = { p, reason -> scope.launch { runCatching { app.invoiceRepository.reversePayment(p, reason) } } }
            )
        }
    }

    if (showAddPayment) {
        AddPaymentDialog(
            openAmount = status?.amountDue,
            firstPayment = status?.amountPaid?.signum() != 1,
            onDismiss = { showAddPayment = false },
            onSave = { amount, date, note, key -> app.invoiceRepository.addPayment(invoiceId, amount, date, note, key) }
        )
    }
    if (showDelete && inv != null) {
        // M4 (pre-launch audit): still within the statutory retention period for business
        // records - require an explicit acknowledgement instead of a single tap, since this
        // deletes the only digital record of it kept in the app (scan + payment status).
        val withinRetention = ImportedInvoices.isWithinRetentionPeriod(inv)
        var acknowledged by remember(inv.id) { mutableStateOf(false) }
        de.chc.rechnung.ui.components.LoudConfirmDialog(
            title = "Import löschen?",
            confirmLabel = "Import löschen",
            missing = "Häkchen zur Aufbewahrungsfrist".takeIf { withinRetention && !acknowledged },
            onConfirm = {
                showDelete = false
                scope.launch { ImportedInvoices.delete(app, inv); onBack() }
            },
            onDismiss = { showDelete = false }
        ) {
                de.chc.rechnung.ui.components.CannotBeUndone()
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Entfernt diese importierte Rechnung samt erfasster Zahlungen und gespeichertem Original aus der App. Das Papier-Original ist davon nicht betroffen.")
                    if (withinRetention) {
                        Text(
                            "Für Geschäftsunterlagen gilt in Deutschland in der Regel eine gesetzliche Aufbewahrungspflicht von " +
                                "8 Jahren. Diese Rechnung fällt noch in diesen Zeitraum - das in der App gespeicherte Original " +
                                "und die erfassten Zahlungen sind danach nicht mehr vorhanden.",
                            color = de.chc.rechnung.ui.theme.AppColors.current.danger, style = MaterialTheme.typography.bodySmall
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = acknowledged, onCheckedChange = { acknowledged = it })
                            Text("Mir ist bewusst, dass diese Rechnung noch aufbewahrt werden muss.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
        }
    }
}
