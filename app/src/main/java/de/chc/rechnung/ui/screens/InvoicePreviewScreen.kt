package de.chc.rechnung.ui.screens
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.components.AlertDialog
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.IconButton

import android.content.Intent
import de.chc.rechnung.ui.components.OutlinedTextField
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.*
import de.chc.rechnung.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.asImageBitmap
import de.chc.rechnung.data.BusinessSettings
import de.chc.rechnung.data.Payment
import de.chc.rechnung.domain.PaymentEvaluator
import de.chc.rechnung.domain.TaxCalculator
import de.chc.rechnung.print.InvoicePdfRenderer
import de.chc.rechnung.print.InvoicePrinting
import de.chc.rechnung.print.InvoiceRenderData
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import de.chc.rechnung.ui.components.Card

private val eurFmt2 = NumberFormat.getCurrencyInstance(Locale.GERMANY)
private val dateFmt2 = DateTimeFormatter.ofPattern("dd.MM.yyyy")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoicePreviewScreen(
    invoiceId: Long,
    onBack: () -> Unit,
    onDuplicated: (Long) -> Unit = {},
    /** Opens another invoice's preview (the new Stornorechnung, or the original from a Stornorechnung). */
    onOpenInvoice: (Long) -> Unit = {},
    /** Finalized invoices open here directly (D11); the read-only details are one tap away. Null = no such button. */
    onOpenDetails: (() -> Unit)? = null
) {
    val app = rechnungApp()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var renderData by remember { mutableStateOf<InvoiceRenderData?>(null) }
    var templateName by remember { mutableStateOf("") }
    var loadedTemplate by remember { mutableStateOf<de.chc.rechnung.data.InvoiceTemplate?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var showEmailDialog by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showAddPaymentDialog by remember { mutableStateOf(false) }
    var showStornoDialog by remember { mutableStateOf(false) }
    var showRecurringDialog by remember { mutableStateOf(false) }
    var relatedNumber by remember { mutableStateOf<Pair<Long, String>?>(null) }
    var loadedInvoice by remember { mutableStateOf<de.chc.rechnung.data.Invoice?>(null) }
    val payments by app.invoiceRepository.observePayments(invoiceId).collectAsState(initial = emptyList())

    suspend fun buildRenderData(): Pair<de.chc.rechnung.data.InvoiceTemplate, InvoiceRenderData>? {
        val pair = de.chc.rechnung.print.InvoiceRenderDataLoader.load(app, invoiceId) ?: return null
        val inv = app.invoiceRepository.getInvoiceWithLineItems(invoiceId)?.invoice
        loadedInvoice = inv
        // Link between an invoice and its Stornorechnung, shown in both directions.
        relatedNumber = when {
            inv == null -> null
            inv.cancelsInvoiceId != null -> app.database.invoiceDao().getById(inv.cancelsInvoiceId)?.let { it.id to (it.invoiceNumber ?: "") }
            inv.status == de.chc.rechnung.data.InvoiceStatus.CANCELLED -> app.database.invoiceDao().getStornoFor(inv.id)?.let { it.id to (it.invoiceNumber ?: "") }
            else -> null
        }
        return pair
    }

    LaunchedEffect(invoiceId) {
        val pair = buildRenderData()
        if (pair == null) {
            errorText = "Rechnung konnte nicht geladen werden."
        } else {
            templateName = pair.first.name
            loadedTemplate = pair.first
            renderData = pair.second
        }
    }

    val totals = remember(renderData) {
        renderData?.let { TaxCalculator.calculateInvoiceTotals(it.lineItems, it.kleinunternehmer, it.discountPercent) }
    }
    val paymentStatus = remember(totals, payments, loadedInvoice) {
        val inv = loadedInvoice
        if (totals == null || inv == null) null
        else PaymentEvaluator.evaluateInvoice(inv, totals.grossTotal, payments.map { p -> p.amount })
    }

    fun print() {
        scope.launch {
            de.chc.rechnung.ui.pdfOrSay({ snackbarHostState.showSnackbar(it) }) {
                val (template, data) = buildRenderData() ?: return@launch
                // 727 (review H1): an issued invoice on plain paper is printed from its archived copy. Printing onto a
                // pre-printed paper form (overlay) can only place the fields, so that mode keeps drawing them.
                if (!data.isDraft && template.mode != de.chc.rechnung.data.TemplateMode.OVERLAY_ON_BLANK) {
                    val result = de.chc.rechnung.einvoice.EInvoiceExport.pdfFor(app, invoiceId)
                    if (result != null) {
                        result.archiveProblem?.let { snackbarHostState.showSnackbar(it) }
                        InvoicePrinting.printBytes(context, data.fileBaseName, result.bytes)
                        return@launch
                    }
                }
                InvoicePrinting.print(context, data.fileBaseName, template) {
                    InvoicePdfRenderer.render(template, data)
                }
            }
        }
    }

    /** PDF for saving/sharing/e-mail: always the complete invoice, never the bare overlay (D16). */
    suspend fun pdfFor(): Pair<InvoiceRenderData, ByteArray>? {
        buildRenderData() ?: return null
        // 0.9.0: issued invoices leave the device as ZUGFeRD e-invoices (setting in Optionen → Betrieb).
        val result = de.chc.rechnung.einvoice.EInvoiceExport.pdfFor(app, invoiceId) ?: return null
        result.eInvoiceError?.let { snackbarHostState.showSnackbar("E-Rechnung konnte nicht erzeugt werden, es wird ein normales PDF verwendet ($it).") }
        result.archiveProblem?.let { snackbarHostState.showSnackbar(it) }
        return result.data to result.bytes
    }
    de.chc.rechnung.ui.input.OnShortcut(de.chc.rechnung.ui.input.Shortcut.PRINT) { print() }

    // 743 (rule 10): the recurring setup is a page in place of the preview (detail pane on a tablet).
    if (showRecurringDialog) {
        RecurringSetupPage(
            invoiceId = invoiceId,
            onDismiss = { showRecurringDialog = false },
            onCreated = { msg -> showRecurringDialog = false; scope.launch { snackbarHostState.showSnackbar(msg) } }
        )
        return
    }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { de.chc.rechnung.ui.components.FitText(renderData?.let { if (it.isDraft) "Entwurf – Vorschau" else "${it.title} ${it.invoiceNumberOrDraftLabel}" } ?: "Vorschau", wrap = false) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } },
                actions = {
                    // 0.7.1: a labelled button instead of a bare icon (Steven: "more direct print option").
                    de.chc.rechnung.ui.components.TopBarAction(Icons.Filled.Print, "Drucken", { print() })
                    IconButton(onClick = {
                        scope.launch {
                            de.chc.rechnung.ui.pdfOrSay({ snackbarHostState.showSnackbar(it) }) {
                                val (data, document) = pdfFor() ?: return@launch
                                val uri = InvoicePrinting.exportBytesToUri(context, data.fileBaseName, document)
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/pdf"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(intent, "Rechnung teilen"))
                            }
                        }
                    }) { Icon(Icons.Filled.Share, contentDescription = "Teilen/Exportieren") }
                    Box {
                        IconButton(onClick = { showMenu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "Weitere Aktionen") }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Als PDF speichern") },
                            leadingIcon = { Icon(Icons.Filled.Save, contentDescription = null) },
                            onClick = {
                                showMenu = false

                        scope.launch {
                            runCatching {
                                val (data, document) = pdfFor() ?: return@launch
                                InvoicePrinting.saveBytesToDownloads(context, data.fileBaseName, document)
                                data.fileBaseName
                            }.onSuccess { name ->
                                snackbarHostState.showSnackbar("Als PDF im Downloads-Ordner gespeichert: $name.pdf")
                            }.onFailure { e ->
                                snackbarHostState.showSnackbar(de.chc.rechnung.ui.components.failureText(e, "Speichern fehlgeschlagen", "Nicht gespeichert. Bitte versuchen Sie es noch einmal oder wählen Sie einen anderen Speicherort."))
                            }
                        }
                                                }
                        )
                        DropdownMenuItem(
                            text = { Text("Per E-Mail senden") },
                            leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                            onClick = { showMenu = false; showEmailDialog = true }
                        )
                        // 0.9.1: the e-invoice as pure XML — public-authority portals often accept only this.
                        val inv1 = loadedInvoice
                        if (inv1 != null && inv1.invoiceNumber != null && !inv1.isImported && inv1.status != de.chc.rechnung.data.InvoiceStatus.DRAFT) {
                            val xr = renderData?.customer?.buyerReference?.isNotBlank() == true
                            val what = if (xr) "XRechnung (XML)" else "E-Rechnung (XML)"
                            DropdownMenuItem(
                                text = { Text("$what teilen") },
                                leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    scope.launch {
                                        de.chc.rechnung.ui.pdfOrSay({ snackbarHostState.showSnackbar(it) }, "Datei") {
                                            val r = de.chc.rechnung.einvoice.EInvoiceExport.xmlFor(app, invoiceId) ?: return@launch
                                            r.archiveProblem?.let { snackbarHostState.showSnackbar(it) }
                                            val uri = InvoicePrinting.exportXmlToUri(context, r.fileBaseName, r.xml)
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = "application/xml"
                                                putExtra(Intent.EXTRA_STREAM, uri)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(intent, "$what teilen"))
                                        }
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("$what speichern") },
                                leadingIcon = { Icon(Icons.Filled.Save, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    scope.launch {
                                        runCatching {
                                            val r = de.chc.rechnung.einvoice.EInvoiceExport.xmlFor(app, invoiceId) ?: return@launch
                                            r.archiveProblem?.let { snackbarHostState.showSnackbar(it) }
                                            InvoicePrinting.saveXmlToDownloads(context, r.fileBaseName, r.xml)
                                            r.fileBaseName
                                        }
                                            .onSuccess { name -> snackbarHostState.showSnackbar("Im Downloads-Ordner gespeichert: $name.xml") }
                                            .onFailure { e -> snackbarHostState.showSnackbar(de.chc.rechnung.ui.components.failureText(e, "Speichern fehlgeschlagen", "Nicht gespeichert. Bitte versuchen Sie es noch einmal oder wählen Sie einen anderen Speicherort.")) }
                                    }
                                }
                            )
                        }
                        if (loadedInvoice?.status == de.chc.rechnung.data.InvoiceStatus.FINALIZED && loadedInvoice?.isImported == false) {
                            DropdownMenuItem(
                                text = { Text("Stornieren …") },
                                leadingIcon = { Icon(Icons.Filled.Block, contentDescription = null) },
                                onClick = { showMenu = false; showStornoDialog = true }
                            )
                        }
                        if (onOpenDetails != null) {
                            DropdownMenuItem(
                                text = { Text("Rechnungsdetails ansehen") },
                                leadingIcon = { Icon(Icons.Filled.Info, contentDescription = null) },
                                onClick = { showMenu = false; onOpenDetails() }
                            )
                        }
                        if (loadedInvoice?.isStornoInvoice != true && loadedInvoice?.isImported != true) DropdownMenuItem(
                            text = { Text("Als wiederkehrend einrichten …") },
                            leadingIcon = { Icon(Icons.Filled.Repeat, contentDescription = null) },
                            onClick = { showMenu = false; showRecurringDialog = true }
                        )
                        if (loadedInvoice?.isStornoInvoice != true) DropdownMenuItem(
                            text = { Text("Als neue Rechnung duplizieren") },
                            leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                            onClick = {
                                showMenu = false

                        scope.launch {
                            val newId = app.invoiceRepository.duplicateAsDraft(invoiceId)
                            if (newId != null) {
                                onDuplicated(newId)
                            } else {
                                snackbarHostState.showSnackbar("Duplizieren fehlgeschlagen.")
                            }
                        }
                                                }
                        )
                        }
                    }
                }
            )
        }
    ) { padding ->
        when {
            errorText != null -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { Text(errorText!!) }
            renderData == null -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            else -> {
                val screenshotMode = de.chc.rechnung.ui.components.LocalScreenshotMode.current
                // The document itself, drawn with the same code as the PDF (always the complete layout).
                val pageImage = rememberInvoicePage(loadedTemplate, renderData)
                @Composable
                fun Info() {
                    renderData?.let { data -> DocumentStatusCard(data, loadedInvoice, relatedNumber, onOpenInvoice) }
                    renderData?.let { data ->
                        if (!data.taxRelevant) {
                            Text("Nicht steuerlich relevant", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                        }
                        if (data.deliveryAddressEnabled) {
                            Text(
                                "Abweichende Lieferadresse: ${listOf(data.deliveryName, de.chc.rechnung.domain.Address.streetLine(data.deliveryStreet, data.deliveryHouseNumber), "${data.deliveryPostalCode} ${data.deliveryCity}".trim()).filter { it.isNotBlank() }.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    if (loadedInvoice?.status == de.chc.rechnung.data.InvoiceStatus.FINALIZED || payments.isNotEmpty()) {
                        PaymentsCard(
                            totals = totals,
                            status = paymentStatus,
                            payments = payments,
                            onAddPayment = { showAddPaymentDialog = true },
                            onReversePayment = { p, reason -> scope.launch { runCatching { app.invoiceRepository.reversePayment(p, reason) }.onFailure { e -> snackbarHostState.showSnackbar(de.chc.rechnung.ui.components.ownReason(e) ?: "Storno nicht möglich. Bitte versuchen Sie es noch einmal.") } } },
                            onCashReceived = if (loadedInvoice?.paymentTerms == de.chc.rechnung.data.PaymentTerms.CASH_DUE && loadedInvoice?.isImported == false) ({
                                scope.launch {
                                    runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { app.invoiceRepository.cashReceived(invoiceId) } }
                                        .onSuccess { got -> if (got != null) snackbarHostState.showSnackbar("Zahlung über ${eurFmt2.format(got)} gespeichert.") }
                                        .onFailure { snackbarHostState.showSnackbar("Die Zahlung konnte nicht gespeichert werden. Bitte versuchen Sie es noch einmal.") }
                                }
                            }) else null,
                            canAdd = loadedInvoice?.status == de.chc.rechnung.data.InvoiceStatus.FINALIZED
                        )
                    }
                    if (loadedInvoice?.status == de.chc.rechnung.data.InvoiceStatus.FINALIZED && loadedInvoice?.isImported == false && loadedInvoice?.isStornoInvoice != true) {
                        ReminderCard(
                            invoiceId = invoiceId,
                            invoiceNumber = loadedInvoice?.invoiceNumber,
                            isOpen = paymentStatus?.isFullyPaid == false,
                            isOverdue = paymentStatus?.isOverdue == true,
                            onMessage = { m -> scope.launch { snackbarHostState.showSnackbar(m) } },
                            status = paymentStatus
                        )
                    }
                    val eInvoiceOn by app.settingsRepository.settingsFlow.collectAsState(initial = null)
                    val inv0 = loadedInvoice
                    if (eInvoiceOn?.eInvoice == true && inv0 != null && inv0.invoiceNumber != null && !inv0.isImported && inv0.status != de.chc.rechnung.data.InvoiceStatus.DRAFT) {
                        de.chc.rechnung.ui.components.StatusLabel(
                            if (renderData?.customer?.buyerReference?.isNotBlank() == true) "Wird als E-Rechnung ausgegeben (XRechnung in ZUGFeRD)" else "Wird als E-Rechnung ausgegeben (ZUGFeRD, EN 16931)",
                            de.chc.rechnung.ui.components.StatusKind.SUCCESS
                        )
                        renderData?.let { d ->
                            val hints = remember(d) { de.chc.rechnung.einvoice.EInvoiceCheck.problems(d) }
                            hints.forEach { h -> de.chc.rechnung.ui.components.StatusLabel(h, de.chc.rechnung.ui.components.StatusKind.WARNING) }
                        }
                    }
                    de.chc.rechnung.ui.components.InternalNoteCard(
                        key = invoiceId,
                        load = { app.database.invoiceDao().getById(invoiceId)?.internalNote.orEmpty() },
                        save = { app.database.invoiceDao().setInternalNote(invoiceId, it) }
                    )
                    if (!screenshotMode) {
                        Text(
                            "Layout: $templateName · Weitergeben: ⋮ → „Als PDF speichern“ oder Teilen-Symbol oben.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
                    if (maxWidth >= 760.dp) {
                        // Tablet: page on the left, status and payments on the right.
                        Row(Modifier.fillMaxSize().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Box(Modifier.weight(0.56f).fillMaxHeight().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
                                InvoicePageView(pageImage)
                            }
                            Column(Modifier.weight(0.44f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Info()
                            }
                        }
                    } else {
                        Column(
                            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Info()
                            InvoicePageView(pageImage)
                        }
                    }
                }
            }
        }
    }

    if (showStornoDialog) {
        // Module "Zeiten & Projekte": hours billed on this invoice become billable again after the Storno.
        var stornoHoursNote by remember { mutableStateOf("") }
        LaunchedEffect(invoiceId) {
            val minutes = de.chc.rechnung.zeiten.Zeiten.minutesOnInvoice(app, invoiceId)
            stornoHoursNote = if (minutes > 0) "\n\n${de.chc.rechnung.zeiten.Zeiten.hoursLabel(minutes)} aus „Zeiten & Projekte“ stehen auf dieser Rechnung. Sie werden wieder abrechenbar." else ""
        }
        // 743 (rule 7): loud warning – a Storno can't be undone.
        de.chc.rechnung.ui.components.LoudConfirmDialog(
            title = "Rechnung stornieren?",
            confirmLabel = "Stornorechnung erstellen",
            onDismiss = { showStornoDialog = false },
            onConfirm = {
                showStornoDialog = false
                scope.launch {
                    val storno = runCatching { app.invoiceRepository.cancelWithStornoInvoice(invoiceId) }
                    storno.getOrNull()?.let { onOpenInvoice(it) }
                        ?: snackbarHostState.showSnackbar(de.chc.rechnung.ui.components.ownReason(storno.exceptionOrNull()) ?: "Stornieren fehlgeschlagen.")
                }
            }
        ) {
            de.chc.rechnung.ui.components.CannotBeUndone()
            Text("• Es entsteht eine Stornorechnung mit eigener Nummer. Sie hebt die Rechnung ${renderData?.invoiceNumberOrDraftLabel} auf.")
            Text("• Beide bleiben gespeichert und zählen nicht mehr zu den offenen Beträgen.")
            Text("Geben Sie die Stornorechnung dem Kunden. Für eine korrigierte Rechnung danach ⋮ → „Als neue Rechnung duplizieren“." + stornoHoursNote,
                style = MaterialTheme.typography.bodySmall)
        }
    }

    if (showAddPaymentDialog) {
        AddPaymentDialog(
            openAmount = paymentStatus?.amountDue,
            invoiceDate = loadedInvoice?.invoiceDate,
            firstPayment = paymentStatus?.amountPaid?.signum() != 1,
            onDismiss = { showAddPaymentDialog = false },
            onSave = { amount, date, note, key -> app.invoiceRepository.addPayment(invoiceId, amount, date, note, key) }
        )
    }

    if (showEmailDialog) {
        EmailInvoiceDialog(
            defaultRecipient = renderData?.customer?.email.orEmpty(),
            defaultSubject = renderData?.let { if (it.isDraft) "Rechnungsentwurf zur Kontrolle" else "${it.title} ${it.invoiceNumberOrDraftLabel}" }.orEmpty(),
            onDismiss = { showEmailDialog = false },
            onSend = { recipients, subject, body ->
                showEmailDialog = false
                scope.launch {
                    de.chc.rechnung.ui.pdfOrSay({ snackbarHostState.showSnackbar(it) }) {
                        val (data, document) = pdfFor() ?: return@launch
                        val uri = InvoicePrinting.exportBytesToUri(context, data.fileBaseName, document)
                        val intent = InvoicePrinting.buildEmailIntent(recipients, subject, body, uri)
                        context.startActivity(Intent.createChooser(intent, "Rechnung per E-Mail senden"))
                    }
                }
            }
        )
    }
}

/**
 * Lets the user confirm/edit the recipient address(es) before an invoice is
 * emailed. Defaults to the customer's stored email (if any), but a customer
 * has no obligation to have one on file, and one invoice may need to go to
 * more than one person (e.g. a CC to a bookkeeper) — hence a free-text,
 * comma-separated field rather than always assuming a single fixed address.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EmailInvoiceDialog(
    defaultRecipient: String,
    defaultSubject: String,
    onDismiss: () -> Unit,
    onSend: (recipients: List<String>, subject: String, body: String) -> Unit
) {
    var recipientText by remember { mutableStateOf(defaultRecipient) }
    var subject by remember { mutableStateOf(defaultSubject) }
    var body by remember {
        mutableStateOf("Guten Tag,\n\nanbei die Rechnung als PDF.\n\nMit freundlichen Grüßen")
    }
    val recipients = remember(recipientText) {
        recipientText.split(",", ";").map { it.trim() }.filter { it.isNotEmpty() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Per E-Mail senden") },
        text = {
            Column(Modifier.scrollBelowLabel(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = recipientText,
                    onValueChange = { recipientText = it },
                    label = { Text("Empfänger (mehrere mit Komma trennen)") },
                    placeholder = { Text("kunde@example.de, buero@example.de") },
                    isError = recipients.isEmpty(),
                    supportingText = { if (recipients.isEmpty()) Text("Mindestens eine E-Mail-Adresse angeben.") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Betreff") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("Nachricht") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Öffnet Ihre E-Mail-App mit der Rechnung als PDF-Anhang, fertig ausgefüllt zum Absenden.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSend(recipients, subject, body) }, enabled = recipients.isNotEmpty()) { Text("Senden") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } }
    )
}

/**
 * [verticalScroll] for a column that starts with a field: with larger text its label has two lines and stands above the
 * column, where a scrolling column would cut it. So the scrolling part begins a little higher; nothing moves.
 */
private fun Modifier.scrollBelowLabel(state: androidx.compose.foundation.ScrollState, above: androidx.compose.ui.unit.Dp = 16.dp) = layout { content, limits ->
    val up = above.roundToPx()
    val p = content.measure(if (limits.hasBoundedHeight) limits.copy(maxHeight = limits.maxHeight + up) else limits)
    layout(p.width, (p.height - up).coerceAtLeast(limits.minHeight)) { p.place(0, -up) }
}.verticalScroll(state).padding(top = above)

/**
 * Shows the running payment log for one invoice plus the derived paid/due/
 * overdue status (see [PaymentEvaluator]) — nothing here is stored directly,
 * it is always recomputed from the invoice total and the logged payments.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PaymentsCard(
    totals: de.chc.rechnung.domain.InvoiceTotals?,
    status: de.chc.rechnung.domain.PaymentStatus?,
    payments: List<Payment>,
    onAddPayment: () -> Unit,
    onReversePayment: (Payment, String) -> Unit,
    /** 773: set for an invoice paid in cash at the delivery; stores what is open in one tap. */
    onCashReceived: (() -> Unit)? = null,
    canAdd: Boolean = true
) {
    // 727 (review H2): a payment is never deleted, only reversed with a reason (negative counter-entry).
    var reverseCandidate by remember { mutableStateOf<Payment?>(null) }
    reverseCandidate?.let { p ->
        var reason by remember(p.id) { mutableStateOf("") }
        // 743 (rule 7): loud warning – the counter-booking stays for good (GoBD).
        de.chc.rechnung.ui.components.LoudConfirmDialog(
            title = "Zahlung stornieren?",
            confirmLabel = "Zahlung stornieren",
            confirmEnabled = reason.isNotBlank(),
            onDismiss = { reverseCandidate = null },
            onConfirm = { onReversePayment(p, reason); reverseCandidate = null }
        ) {
            de.chc.rechnung.ui.components.CannotBeUndone()
            Text("${eurFmt2.format(p.amount)} vom ${p.date.format(dateFmt2)}")
            Text("Die Zahlung bleibt sichtbar und wird durch eine Gegenbuchung mit gleichem Betrag aufgehoben. " +
                "So bleibt nachvollziehbar, was geändert wurde (GoBD).", style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Grund (z. B. doppelt erfasst)") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
        }
    }
    de.chc.rechnung.ui.components.AlignedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Zahlungen", fontWeight = FontWeight.Bold)
                if (canAdd) TextButton(onClick = onAddPayment) { Text("+ Zahlung erfassen") }
            }
            if (totals != null && status != null) {
                Text("Rechnungsbetrag: ${eurFmt2.format(totals.grossTotal)}")
                Text("Bezahlt: ${eurFmt2.format(status.amountPaid)}")
                if (status.isFullyPaid) {
                    de.chc.rechnung.ui.components.StatusLabel("Vollständig bezahlt", de.chc.rechnung.ui.components.StatusKind.SUCCESS)
                    if (status.overpaid.signum() > 0) Text("Überzahlt: ${eurFmt2.format(status.overpaid)}")
                } else {
                    val label = if (status.isOverdue)
                        "Offen: ${eurFmt2.format(status.amountDue)} — davon überfällig ${eurFmt2.format(status.overdueAmount)}"
                    else "Offen: ${eurFmt2.format(status.amountDue)} (nächste Fälligkeit ${status.dueDate.format(dateFmt2)})"
                    Text(label, color = if (status.isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary)
                    if (canAdd && onCashReceived != null && status.amountDue.signum() > 0) androidx.compose.material3.Button(onClick = onCashReceived, modifier = Modifier.fillMaxWidth()) {
                        Text("${eurFmt2.format(status.amountDue)} bar erhalten")
                    }
                }
                if (status.installments.size > 1) {
                    HorizontalDivider()
                    Text("Raten", style = MaterialTheme.typography.labelLarge)
                    status.installments.forEach { st ->
                        val inst = st.installment
                        // 772: what is still missing of each one; these amounts add up to „Offen“ and „davon überfällig“ above.
                        val missing = "noch ${eurFmt2.format(inst.amount - st.paid)}" + if (st.paid.signum() > 0) " von ${eurFmt2.format(inst.amount)}" else ""
                        val (stateText, stateColor) = when {
                            st.isPaid -> "${eurFmt2.format(inst.amount)} · bezahlt" to de.chc.rechnung.ui.theme.AppColors.current.success
                            st.isOverdue -> "$missing · überfällig" to MaterialTheme.colorScheme.error
                            else -> "$missing · offen" to MaterialTheme.colorScheme.secondary
                        }
                        // Too long for one line (part paid, large text): the amount goes below the date.
                        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${inst.number}. Rate · ${inst.dueDate.format(dateFmt2)}", style = MaterialTheme.typography.bodySmall)
                            Text(stateText, style = MaterialTheme.typography.bodySmall, color = stateColor)
                        }
                    }
                    if (status.amountPaid.signum() > 0) Text("Zahlungen werden zuerst auf die älteste Rate angerechnet.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (payments.isNotEmpty()) {
                HorizontalDivider()
                val reversedIds = payments.mapNotNull { it.reversesPaymentId }.toSet()
                payments.forEach { p ->
                    val reversed = p.id in reversedIds
                    val isReversal = p.reversesPaymentId != null
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(eurFmt2.format(p.amount) + when { reversed -> " · storniert"; isReversal -> " · Stornobuchung"; else -> "" },
                                color = if (reversed || isReversal) MaterialTheme.colorScheme.onSurfaceVariant else androidx.compose.ui.graphics.Color.Unspecified)
                            Text("${p.date.format(dateFmt2)}${if (p.note.isNotBlank()) " · ${p.note}" else ""}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (!reversed && !isReversal) TextButton(onClick = { reverseCandidate = p }) { Text("Stornieren") }
                    }
                }
            }
        }
    }
}

/**
 * Logs one payment received: amount, date (defaults to today) and an optional
 * note. Shows the amount still open and offers it as the amount (D39); an
 * amount above it asks for confirmation before saving.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddPaymentDialog(
    onDismiss: () -> Unit,
    /** Stores the payment. It finishes even if the page is left; the key belongs to this opened dialog. */
    onSave: suspend (amount: Double, date: LocalDate, note: String, formKey: String) -> Unit,
    openAmount: java.math.BigDecimal? = null,
    /** Invoice date: a payment is not suggested before it (relevant for invoices dated ahead). */
    invoiceDate: LocalDate? = null,
    /** 768 (Claas): only the first payment gets the open amount pre-filled; later ones start empty with an „Offen“ chip. */
    firstPayment: Boolean = true,
    onSaved: () -> Unit = onDismiss
) {
    val context = LocalContext.current
    val saving = de.chc.rechnung.ui.components.rememberDialogSave<Unit>(onSaved = { onSaved() },
        onError = { toastOnMain(context, de.chc.rechnung.ui.components.ownReason(it) ?: "Die Zahlung konnte nicht gespeichert werden. Bitte versuchen Sie es noch einmal.", long = true) })
    // The payment being stored lowers the open amount at once; the dialog keeps what it showed until it closes.
    val before = remember { arrayOf<Any?>(null, null) }
    if (!saving.running) { before[0] = openAmount; before[1] = firstPayment }
    @Suppress("NAME_SHADOWING") val openAmount = before[0] as java.math.BigDecimal?
    @Suppress("NAME_SHADOWING") val firstPayment = before[1] as Boolean
    // Open amount (0 when already fully paid); a payment above it needs a confirmation.
    val open = openAmount?.max(java.math.BigDecimal.ZERO)
    val openText = open?.takeIf { it.signum() > 0 }?.let { String.format(Locale.GERMANY, "%.2f", it) }
    var amountText by remember { mutableStateOf(if (firstPayment) openText ?: "" else "") }
    var date by remember { mutableStateOf(maxOf(LocalDate.now(), invoiceDate ?: LocalDate.MIN)) }
    var note by remember { mutableStateOf("") }
    var confirmOverpay by remember { mutableStateOf(false) }
    val amount = de.chc.rechnung.domain.Amounts.parse(amountText)
    val tooHigh = open != null && amount != null && java.math.BigDecimal.valueOf(amount) > open

    AlertDialog(
        onDismissRequest = { if (!saving.running) onDismiss() },
        title = { Text("Zahlung erfassen") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (open != null && (firstPayment || openText == null)) {
                    Text("Offen: ${eurFmt2.format(open)}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                } else if (open != null && openText != null) {
                    androidx.compose.material3.AssistChip(
                        onClick = { amountText = openText; confirmOverpay = false },
                        label = { Text("Offen: ${eurFmt2.format(open)} – übernehmen") }
                    )
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; confirmOverpay = false },
                    label = { Text("Betrag (€)") },
                    isError = (amountText.isNotBlank() && amount == null) || tooHigh,
                    supportingText = {
                        when {
                            de.chc.rechnung.domain.Amounts.isAbsurdInput(amountText) -> Text(de.chc.rechnung.domain.Amounts.absurdMessage("Der Betrag"))
                            amountText.isNotBlank() && amount == null -> Text("Bitte einen Betrag eingeben, z. B. 110,00")
                            tooHigh -> Text("Betrag höher als der offene Betrag (${eurFmt2.format(open)})")
                            else -> de.chc.rechnung.domain.Amounts.recognisedHint(amountText, asEuro = true)?.let { Text(it) }
                                ?: if (open != null && open.signum() > 0 && firstPayment) Text("Vorschlag: der offene Betrag. Für eine Teilzahlung einfach überschreiben.") else Unit
                        }
                    },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = date.format(dateFmt2),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Datum") },
                    trailingIcon = {
                        IconButton(onClick = {
                            android.app.DatePickerDialog(
                                context,
                                { _, y, m, d -> date = LocalDate.of(y, m + 1, d) },
                                date.year, date.monthValue - 1, date.dayOfMonth
                            ).show()
                        }) { Icon(Icons.Filled.DateRange, contentDescription = "Datum wählen") }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    // Short label + example as placeholder: a label that wraps to two lines at phone
                    // width made OutlinedTextField re-measure endlessly (Compose never got idle).
                    label = { Text("Notiz (optional)") },
                    placeholder = { Text("z. B. „1. Rate“, „bar“") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (confirmOverpay) {
                    Text(
                        "Betrag höher als offener Betrag – trotzdem speichern? Dann ist die Rechnung überzahlt.",
                        color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val a = amount ?: return@TextButton
                    if (tooHigh && !confirmOverpay) confirmOverpay = true else saving.start { onSave(a, date, note, saving.key) }
                },
                enabled = amount != null && amount > 0 && !saving.running
            ) { Text(if (confirmOverpay) "Trotzdem speichern" else "Speichern") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving.running) { Text("Abbrechen") } }
    )
}

/** What this document is: draft (not an invoice yet), cancelled, or a Stornorechnung — with a link to the related one. */
@Composable
private fun DocumentStatusCard(
    data: InvoiceRenderData,
    invoice: de.chc.rechnung.data.Invoice?,
    related: Pair<Long, String>?,
    onOpenInvoice: (Long) -> Unit
) {
    val (text, warn) = when {
        data.isDraft -> "Entwurf – noch keine Rechnung. Das PDF trägt groß „ENTWURF“ und den Hinweis „keine gültige Rechnung“. " +
            "So können Sie es dem Kunden zur Kontrolle zeigen. Die Rechnungsnummer wird erst beim Abschließen vergeben." to false
        invoice?.isStornoInvoice == true -> "Stornorechnung: hebt die Rechnung ${related?.second.orEmpty()} auf." to true
        invoice?.status == de.chc.rechnung.data.InvoiceStatus.CANCELLED -> "Storniert" + (related?.let { " durch Stornorechnung ${it.second}" } ?: "") + ". Zählt nicht mehr zu den offenen Beträgen." to true
        else -> return
    }
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = if (warn) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(text, style = MaterialTheme.typography.bodyMedium)
            if (related != null) {
                TextButton(onClick = { onOpenInvoice(related.first) }) {
                    Text(if (invoice?.isStornoInvoice == true) "Ursprüngliche Rechnung ${related.second} öffnen" else "Stornorechnung ${related.second} öffnen")
                }
            }
        }
    }
}


/** The invoice page as an image (same drawing code as the PDF, complete layout), rendered off the main thread. */
@Composable
private fun rememberInvoicePage(template: de.chc.rechnung.data.InvoiceTemplate?, data: InvoiceRenderData?): List<androidx.compose.ui.graphics.ImageBitmap>? {
    val app = rechnungApp()
    var images by remember { mutableStateOf<List<androidx.compose.ui.graphics.ImageBitmap>?>(null) }
    LaunchedEffect(template, data) {
        if (template == null || data == null) return@LaunchedEffect
        val pageTemplate = de.chc.rechnung.print.InvoiceRenderDataLoader.pdfTemplate(app, template)
        images = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            runCatching {
                // 0.9.4: every page of the document, same drawing code as the PDF.
                (0 until InvoicePdfRenderer.pageCount(pageTemplate, data)).map { index ->
                    val scale = 2f
                    val bmp = android.graphics.Bitmap.createBitmap((pageTemplate.pageWidthMm / 25.4f * 72f * scale).toInt(), (pageTemplate.pageHeightMm / 25.4f * 72f * scale).toInt(), android.graphics.Bitmap.Config.ARGB_8888)
                    android.graphics.Canvas(bmp).apply { drawColor(android.graphics.Color.WHITE); scale(scale, scale) }
                        .let { InvoicePdfRenderer.drawPage(it, pageTemplate, data, index) }
                    bmp.asImageBitmap()
                }
            }.getOrNull()
        }
    }
    return images
}

@Composable
private fun InvoicePageView(images: List<androidx.compose.ui.graphics.ImageBitmap>?) {
    val ratio = 210f / 297f
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        (images ?: listOf(null)).forEachIndexed { i, image ->
            Surface(
                shadowElevation = 3.dp,
                modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().aspectRatio(ratio)
            ) {
                // 0.7.1: pinch to zoom, double tap for 2.5×.
                if (image != null) de.chc.rechnung.ui.components.ZoomableBox(Modifier.fillMaxSize()) {
                    androidx.compose.foundation.Image(image, contentDescription = if (images!!.size > 1) "Rechnung, Seite ${i + 1} von ${images.size}" else "Rechnung als Seite", modifier = Modifier.fillMaxSize())
                }
                else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
        }
    }
}
