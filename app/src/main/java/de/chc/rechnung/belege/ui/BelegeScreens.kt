package de.chc.rechnung.belege.ui

import de.chc.rechnung.belege.ExpenseParts
import de.chc.rechnung.belege.ReceiptRecord
import de.chc.rechnung.ui.components.valuesOf
import de.chc.rechnung.data.FileLimits
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import de.chc.rechnung.ui.components.retain

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.chc.rechnung.belege.BankStatement
import de.chc.rechnung.belege.Belege
import de.chc.rechnung.belege.BelegeDaoCalls
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.belege.ExpenseCategory
import de.chc.rechnung.belege.ExpenseLine
import de.chc.rechnung.belege.PaidWith
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.belege.BelegeHost
import de.chc.rechnung.ui.components.AlertDialog
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.IconButton
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.OutlinedTextField
import de.chc.rechnung.ui.components.RadioButton
import de.chc.rechnung.ui.components.SelectField
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.rechnungApp
import de.chc.rechnung.ui.components.DatePickerField
import de.chc.rechnung.ui.components.InfoNote
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import de.chc.rechnung.ui.components.Card
import de.chc.rechnung.ui.components.ExtendedFloatingActionButton

private val eur = NumberFormat.getCurrencyInstance(Locale.GERMANY)
private val dFmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")
private const val MAX_PX = 2400

/** List of receipts and bank statements (tabs), entry point of the module "Belege & Ausgaben". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BelegeScreen(onBack: () -> Unit, onOpenExpense: (Long) -> Unit, onOpenStatement: (Long) -> Unit, initialTab: Int = 0) {
    val app = rechnungApp()
    val expenses by app.database.expenseDao().observeAll().collectAsState(initial = emptyList())
    val statements by app.database.bankStatementDao().observeAll().collectAsState(initial = emptyList())
    var tab by rememberSaveable { mutableIntStateOf(initialTab) }
    val readOnlyNotice = de.chc.rechnung.belege.BelegeEntry.LocalReadOnlyNotice.current
    val overviewFooter = de.chc.rechnung.belege.BelegeEntry.LocalOverviewFooter.current

    val startGroup = de.chc.rechnung.ui.components.LocalStartGroup.current // 773 (A3): only set in the Belege app
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Belege & Ausgaben") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } },
            )
        },
        floatingActionButton = {
            if (readOnlyNotice == null) ExtendedFloatingActionButton(
                onClick = { if (tab == 0) onOpenExpense(0) else onOpenStatement(0) },
                icon = { Icon(Icons.Filled.Add, contentDescription = if (tab == 0) "Beleg erfassen" else "Kontoauszug hinzufügen") },
                text = { Text(if (tab == 0) "Beleg erfassen" else "Kontoauszug hinzufügen") },
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Belege (${expenses.size})") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Kontoauszüge (${statements.size})") })
            }
            LazyColumn(contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                readOnlyNotice?.let { notice -> item { notice() } }
                startGroup?.let { group -> item { group() } }
                if (tab == 0) {
                    item {
                        InfoNote("Kassenbons, Tankquittungen, Rechnungen für Material: fotografieren, Betrag eintragen – fertig. " +
                            "Alles geht mit dem „Export für Steuerberater“ mit. Das Papieroriginal bitte trotzdem aufbewahren.")
                    }
                    if (expenses.isNotEmpty()) {
                        val year = LocalDate.now().year
                        val sum = expenses.filter { it.date.year == year }.sumOf { it.gross }
                        item { Text("Ausgaben $year bisher: ${eur.format(sum)}", fontWeight = FontWeight.Bold) }
                    }
                    items(expenses, key = { it.id }) { e ->
                        Card(Modifier.fillMaxWidth().clickable { onOpenExpense(e.id) }) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(e.supplier.ifBlank { "Ohne Lieferant" }, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${e.date.format(dFmt)} · ${e.categoryEnum.label} · ${e.paidWithEnum.label}" + if (e.fileName == null) " · ohne Foto" else "",
                                        style = MaterialTheme.typography.bodySmall)
                                }
                                Text(eur.format(e.gross), style = de.chc.rechnung.ui.theme.figures(androidx.compose.material3.LocalTextStyle.current), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    overviewFooter?.let { footer -> item(key = "overview-footer") { footer() } }
                } else {
                    item {
                        InfoNote("Den Kontoauszug jedes Monats als PDF aus dem Online-Banking speichern (oder den Papierauszug fotografieren) " +
                            "und hier hinzufügen. Der Steuerberater bekommt ihn mit dem Export – ohne Zusatzprogramm.")
                    }
                    // Item 4: payments from the bank's CAMT/CSV file, matched to open invoices.
                    if (readOnlyNotice == null) item { de.chc.rechnung.belege.bank.BankImportCard() }
                    if (readOnlyNotice == null) item { BelegeHost.OutgoingCard() }
                    items(statements, key = { it.id }) { s ->
                        Card(Modifier.fillMaxWidth().clickable { onOpenStatement(s.id) }) {
                            Column(Modifier.padding(12.dp)) {
                                Text(Belege.monthLabel(YearMonth.of(s.year, s.month)) + " · " + s.accountLabel, fontWeight = FontWeight.Bold)
                                Text(if (s.fileName.endsWith(".pdf", true)) "PDF" else "Foto", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Shared photo / file picker card. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AttachmentCard(
    title: String, preview: Bitmap?, message: String?,
    onAttachment: (Belege.Attachment, Bitmap) -> Unit, onError: (String) -> Unit, onRemove: (() -> Unit)?,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingCameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingCameraUri
        if (ok && uri != null) scope.launch {
            val bmp = withContext(Dispatchers.IO) { BelegeHost.loadBitmap(context, uri, isPdf = false, maxDimension = MAX_PX) }
            if (bmp == null) onError("Foto konnte nicht geladen werden.") else onAttachment(Belege.Attachment.Image(bmp), bmp)
        }
    }
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val isPdf = context.contentResolver.getType(uri) == "application/pdf"
            // Only a PDF is kept as it is (a picture is stored again, smaller): refused here, what was typed stays.
            if (isPdf && withContext(Dispatchers.IO) { FileLimits.exceeds(context, uri, FileLimits.ATTACHMENT) }) {
                onError(FileLimits.tooLarge(FileLimits.ATTACHMENT)); return@launch
            }
            val bmp = withContext(Dispatchers.IO) { BelegeHost.loadBitmap(context, uri, isPdf, maxDimension = MAX_PX) }
            when {
                bmp == null -> onError("Datei konnte nicht gelesen werden.")
                isPdf -> onAttachment(Belege.Attachment.FileUri(uri, "pdf"), bmp)
                else -> onAttachment(Belege.Attachment.Image(bmp), bmp)
            }
        }
    }
    Card {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontWeight = FontWeight.Bold)
            // The second button moves below the first when both no longer fit side by side.
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    val uri = BelegeHost.cameraCaptureUri(context)
                    pendingCameraUri = uri
                    takePicture.launch(uri)
                }) { Text("Foto aufnehmen") }
                OutlinedButton(onClick = { pickFile.launch(arrayOf("image/*", "application/pdf")) }) { Text("Datei wählen") }
            }
            preview?.let { bmp ->
                val img = remember(bmp) { bmp.asImageBitmap() }
                Image(img, contentDescription = "Vorschau", contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp).border(1.dp, Color.LightGray))
                onRemove?.let { TextButton(onClick = it) { Text("Foto/Datei entfernen") } }
            }
            message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

/** Capture or edit one receipt. [id] 0 = new. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExpenseEditorScreen(id: Long, onDone: () -> Unit) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    // Also a new receipt is loaded only once the settings are read: what they set is not the user's input.
    var loaded by retain(id = "BelegeScreens.ExpenseEditorScreen.loaded") { mutableStateOf(false) }
    var existing by retain(id = "BelegeScreens.ExpenseEditorScreen.existing") { mutableStateOf<Expense?>(null) }
    var date by retain(id = "BelegeScreens.ExpenseEditorScreen.date") { mutableStateOf(LocalDate.now()) }
    var supplier by retain(id = "BelegeScreens.ExpenseEditorScreen.supplier") { mutableStateOf("") }
    var receiptNumber by retain(id = "BelegeScreens.ExpenseEditorScreen.receiptNumber") { mutableStateOf("") }
    var amountText by retain(id = "BelegeScreens.ExpenseEditorScreen.amountText") { mutableStateOf("") }
    var rate by retain(id = "BelegeScreens.ExpenseEditorScreen.rate") { mutableStateOf(TaxRateType.STANDARD) }
    var category by retain(id = "BelegeScreens.ExpenseEditorScreen.category") { mutableStateOf(ExpenseCategory.FUEL) }
    var paidWith by retain(id = "BelegeScreens.ExpenseEditorScreen.paidWith") { mutableStateOf(PaidWith.CASH) }
    var note by retain(id = "BelegeScreens.ExpenseEditorScreen.note") { mutableStateOf("") }
    var attachment by retain(id = "BelegeScreens.ExpenseEditorScreen.attachment") { mutableStateOf<Belege.Attachment?>(null) }
    var preview by retain(id = "BelegeScreens.ExpenseEditorScreen.preview") { mutableStateOf<Bitmap?>(null) }
    var message by retain(id = "BelegeScreens.ExpenseEditorScreen.message") { mutableStateOf<String?>(null) }
    var saving by retain(id = "BelegeScreens.ExpenseEditorScreen.saving") { mutableStateOf(false) }
    // Deleted in the other app meanwhile: said over the page, the message above stands far away from the button.
    var messageDeleted by retain(id = "BelegeScreens.ExpenseEditorScreen.messageDeleted") { mutableStateOf<String?>(null) }
    fun notSaved(e: Throwable) {
        if (e.message == BelegeDaoCalls.DELETED) messageDeleted = e.message
        else message = de.chc.rechnung.ui.components.failureText(e, "Speichern fehlgeschlagen", "Nicht gespeichert. Falls die Datei verschoben oder gelöscht wurde, wählen Sie sie bitte neu aus. Ihre Eingaben stehen noch da.")
    }
    var confirmDelete by retain(id = "BelegeScreens.ExpenseEditorScreen.confirmDelete") { mutableStateOf(false) }
    var kleinunternehmer by retain(id = "BelegeScreens.ExpenseEditorScreen.kleinunternehmer") { mutableStateOf(true) }
    // Level B item 3: exported receipts – corrections with a reason.
    var corrections by retain(id = "BelegeScreens.ExpenseEditorScreen.corrections") { mutableStateOf<List<de.chc.rechnung.belege.ExpenseCorrection>>(emptyList()) }
    var reasonFor by retain(id = "BelegeScreens.ExpenseEditorScreen.reasonFor") { mutableStateOf<List<Belege.Change>?>(null) }
    var reason by retain(id = "BelegeScreens.ExpenseEditorScreen.reason") { mutableStateOf("") }
    // 37: one receipt over several VAT rates / accounts (empty = plain receipt).
    var splitRows by retain(id = "BelegeScreens.ExpenseEditorScreen.splitRows") { mutableStateOf<List<SplitRow>>(emptyList()) }
    // Item 3: what a PDF receipt suggests; shown until taken over or dismissed (never saved by itself).
    var suggestion by retain(id = "BelegeScreens.ExpenseEditorScreen.suggestion") { mutableStateOf<de.chc.rechnung.belege.text.DocumentTextSuggestions.Suggestion?>(null) }
    val context = LocalContext.current

    // 773: only what differs from what the form started with is saved (see FormChanges.kt).
    val changes = de.chc.rechnung.ui.components.rememberFormChanges("BelegeScreens.ExpenseEditorScreen")
    fun amounts() = splitRows.map { BelegeHost.parseAmount(it.amountText) }
    fun total(): Double? = if (splitRows.size >= 2) amounts().takeIf { a -> a.all { it != null && it > 0 } }?.sumOf { it!! } else BelegeHost.parseAmount(amountText)
    // What is saved: the receipt (rate/category of the first part when split) and its parts.
    fun built(stored: Expense?): Expense = (stored ?: Expense(date = date, supplier = "", gross = 0.0, inputTaxDeductible = !kleinunternehmer)).copy(
        date = date, supplier = supplier.trim(), receiptNumber = receiptNumber.trim(), gross = total() ?: 0.0,
        taxRate = if (splitRows.size >= 2) splitRows.first().rate else rate, category = (if (splitRows.size >= 2) splitRows.first().category else category).name,
        paidWith = paidWith.name, note = note.trim())
    fun builtLines() = if (splitRows.size < 2) emptyList() else splitRows.zip(amounts()).map { (r, a) -> ExpenseLine(expenseId = 0, taxRate = r.rate, gross = a ?: 0.0, category = r.category.name) }

    val draftLoaded = retain(id = "BelegeScreens.ExpenseEditorScreen.draftLoaded") { booleanArrayOf(false) }
    // 770: an existing record that can't be read must not open as an empty form – saving would create a second one.
    var missing by remember { mutableStateOf(false) }
    val retries by de.chc.verbund.KontorConnection.retries.collectAsState()
    LaunchedEffect(id, retries) {
        if (draftLoaded[0]) return@LaunchedEffect // 721: kept draft – do not reload over it
        kleinunternehmer = app.settingsRepository.settingsFlow.first().isKleinunternehmer
        if (id != 0L) {
            // All or nothing: without its parts a split receipt looked like a plain one, and saving removed the split.
            val (e, logged, parts) = try {
                withContext(de.chc.verbund.StrictReads) {
                    val e = app.database.expenseDao().getById(id)
                    Triple(e, e?.let { app.database.expenseDao().corrections(id) }.orEmpty(), e?.let { app.database.expenseLineDao().forExpense(id) }.orEmpty())
                }
            } catch (c: kotlinx.coroutines.CancellationException) { throw c } catch (_: Exception) {
                de.chc.verbund.KontorConnection.reportFailedRead()
                Triple(null, emptyList(), emptyList())
            }
            missing = e == null
            if (missing) return@LaunchedEffect
            if (e != null) {
                existing = e; date = e.date; supplier = e.supplier; receiptNumber = e.receiptNumber
                corrections = logged
                amountText = "%.2f".format(Locale.GERMANY, e.gross); rate = e.taxRate; category = e.categoryEnum
                paidWith = e.paidWithEnum; note = e.note
                splitRows = parts.takeIf { it.size >= 2 }.orEmpty()
                    .map { SplitRow("%.2f".format(Locale.GERMANY, it.gross), it.taxRate, it.categoryEnum) }
                changes.begin(ExpenseParts.all.valuesOf(ReceiptRecord(e, parts)), ExpenseParts.all.valuesOf(ReceiptRecord(built(e), builtLines())))
                preview = e.fileName?.let { name ->
                    withContext(Dispatchers.IO) { BelegeHost.loadPreview(Belege.file(app, name).path) }
                }
            }
        }
        draftLoaded[0] = true
        loaded = true
    }
    // The split as it was read is not known then: it is asked if it differs.
    LaunchedEffect(loaded) { if (loaded) existing?.let { changes.beginIfUnknown(ExpenseParts.all.valuesOf(ReceiptRecord(it, emptyList())) - "amount") } }
    // 744: after coming back from a stored slot the picture is not part of it – load the stored one again.
    LaunchedEffect(existing?.fileName) {
        val name = existing?.fileName ?: return@LaunchedEffect
        if (preview == null && attachment == null) preview = withContext(Dispatchers.IO) { BelegeHost.loadPreview(Belege.file(app, name).path) }
    }
    // 744 (rule 3): unfinished input comes back; saving or deleting ends it.
    de.chc.rechnung.ui.components.DraftBaseline(loaded)
    val discardUnfinished = de.chc.rechnung.ui.components.rememberDraftDiscard()
    val split = splitRows.size >= 2
    val splitAmounts = amounts()
    val amount = total()
    val canSave = loaded && !saving && amount != null && amount > 0 && supplier.isNotBlank()
    fun save(reason: String? = null, reasonIsFor: List<Belege.Change>? = null) {
        // The second of two quick taps comes before the button is grey: a new receipt would be stored twice.
        if (saving) return
        saving = true
        scope.launch {
            runCatching { Belege.saveExpense(app, built(existing), attachment, reason, lines = builtLines(), edit = de.chc.rechnung.ui.components.FormEntry(changes.start, changes.answers), reasonIsFor = reasonIsFor) }
                .onSuccess { discardUnfinished(); onDone() }
                .onFailure {
                    when (it) {
                        is Belege.ReasonRequired -> reasonFor = it.changes
                        is de.chc.rechnung.ui.components.NeedsAnswer -> changes.ask(it) { save() }
                        else -> notSaved(it)
                    }
                    saving = false
                }
        }
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(if (id == 0L) "Beleg erfassen" else "Beleg") },
            navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } },
            actions = { if (id != 0L && existing?.exportedAt == null && de.chc.rechnung.belege.BelegeEntry.LocalReadOnlyNotice.current == null) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, contentDescription = "Beleg löschen") } },
        )
    }) { padding ->
        if (missing) {
            InfoNote("Diesen Beleg gibt es nicht mehr – oder Kontor hat gerade nicht geantwortet. Bitte gehen Sie zurück und versuchen Sie es noch einmal.", Modifier.padding(padding).padding(16.dp))
            return@Scaffold
        }
        if (!loaded) return@Scaffold
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            existing?.exportedAt?.let { at ->
                val day = java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Schon an den Steuerberater gegeben (${day.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy"))})", fontWeight = FontWeight.Bold)
                        Text("Sie können den Beleg noch ändern. Jede Änderung an Datum, Lieferant, Betrag, MwSt., Kategorie, Zahlart, " +
                            "Belegnummer oder Foto wird mit einer kurzen Begründung festgehalten – der alte Wert bleibt sichtbar. " +
                            "Löschen ist nicht mehr möglich. Die Notiz können Sie frei ändern.", style = MaterialTheme.typography.bodySmall)
                        if (corrections.isNotEmpty()) {
                            Text("Bisherige Korrekturen:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                            val fmt = java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
                            corrections.forEach { c ->
                                val whenText = java.time.Instant.ofEpochMilli(c.at).atZone(java.time.ZoneId.systemDefault()).format(fmt)
                                val label = Belege.fieldLabel(c.field)
                                val values = if (c.field == "fileName") "neues Foto/neue Datei" else "${c.oldValue} → ${c.newValue}"
                                Text("$whenText · $label: $values · „${c.reason}“", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
            val attach: (Belege.Attachment, Bitmap, de.chc.rechnung.belege.ScannedReceipt?) -> Unit = { a, bmp, confirmed ->
                    attachment = a; preview = bmp; message = null; suggestion = null
                    if (a is Belege.Attachment.FileUri) scope.launch {
                        suggestion = withContext(Dispatchers.IO) {
                            runCatching {
                                val tmp = java.io.File(context.cacheDir, "beleg_vorschlag.${a.extension}")
                                context.contentResolver.openInputStream(a.uri)!!.use { input -> tmp.outputStream().use { input.copyTo(it) } }
                                de.chc.rechnung.belege.text.DocumentTextSuggestions.suggest(context, tmp).also { tmp.delete() }
                            }.getOrNull()?.let { reading -> if (confirmed == null) reading else confirmed.rest(reading) }
                        }
                    }
                }
            // Z 749: a PDF shared to Kontor („Teilen“ → „Als Beleg erfassen“) comes in already attached, with the suggestion.
            LaunchedEffect(Unit) {
                val u = de.chc.rechnung.eingang.Eingang.abholen(de.chc.rechnung.eingang.Eingang.Ziel.BELEG) ?: return@LaunchedEffect
                val bmp = withContext(Dispatchers.IO) { BelegeHost.loadBitmap(context, u.uri, true, maxDimension = MAX_PX) }
                // Values confirmed in the Scanner go straight into the form (nothing is saved); the reading fills the gaps.
                val confirmed = de.chc.rechnung.belege.ScannedReceipt.take(u.bytes)?.also { c ->
                    c.supplier?.let { supplier = it }; c.date?.let { date = it }; c.receiptNumber?.let { receiptNumber = it }
                    c.rate?.let { rate = it }
                    if (c.perRate.size >= 2 && !kleinunternehmer) {
                        splitRows = c.perRate.entries.map { (r, v) -> SplitRow("%.2f".format(Locale.GERMANY, v), r, category) }
                    } else c.gross?.let { amountText = "%.2f".format(Locale.GERMANY, it); splitRows = emptyList() }
                }
                if (bmp == null) message = "Datei konnte nicht gelesen werden." else attach(Belege.Attachment.FileUri(u.uri, "pdf"), bmp, confirmed)
            }
            AttachmentCard(
                "Foto oder PDF des Belegs", preview, message,
                onAttachment = { a, bmp -> attach(a, bmp, null) },
                onError = { message = it },
                onRemove = if (attachment != null) ({ attachment = null; preview = null }) else null,
            )
            suggestion?.let { sg ->
                SuggestionCard(sg, onTake = {
                    sg.supplier?.let { supplier = it }; sg.date?.let { date = it }; sg.receiptNumber?.let { receiptNumber = it }
                    if (sg.perRate.size >= 2 && !kleinunternehmer) {
                        splitRows = sg.perRate.entries.map { (r, v) -> SplitRow("%.2f".format(Locale.GERMANY, v), r, category) }
                    } else sg.gross?.let { amountText = "%.2f".format(Locale.GERMANY, it); splitRows = emptyList() }
                    suggestion = null
                }, onDismiss = { suggestion = null })
            }
            DatePickerField("Datum auf dem Beleg", date, enabled = true) { date = it }
            OutlinedTextField(value = supplier, onValueChange = { supplier = it }, label = { Text("Lieferant / Geschäft") },
                modifier = Modifier.fillMaxWidth(), isError = supplier.isBlank() && amountText.isNotBlank(),
                supportingText = { Text("z. B. Tankstelle, Baumarkt") })
            if (!split) {
            OutlinedTextField(value = amountText, onValueChange = { amountText = it }, label = { Text("Betrag brutto (€)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(),
                isError = amountText.isNotBlank() && (amount == null || amount <= 0),
                supportingText = { Text("Der Endbetrag auf dem Beleg, inkl. MwSt.") })
            Text("MwSt. auf dem Beleg", fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Belege.RATES.forEach { r ->
                    Row(Modifier.selectable(selected = rate == r, role = Role.RadioButton, onClick = { rate = r }), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = rate == r, onClick = null)
                        Text("${(r.rate * 100).toInt()} %")
                    }
                }
            }
            if (kleinunternehmer) Text("Als Kleinunternehmer ziehen Sie keine Vorsteuer ab – der Satz wird nur notiert.", style = MaterialTheme.typography.bodySmall)
            SelectField(label = "Kategorie", options = ExpenseCategory.entries.toList(), selected = category, optionLabel = { it.label },
                onSelect = { category = it }, modifier = Modifier.fillMaxWidth())
            // 37: Kleinunternehmer keep the simple form (no input tax, so no split needed).
            if (!kleinunternehmer) TextButton(onClick = {
                splitRows = listOf(SplitRow(amountText, rate, category), SplitRow("", if (rate == TaxRateType.REDUCED) TaxRateType.STANDARD else TaxRateType.REDUCED, category))
            }) { Text("Mehrere Steuersätze auf dem Beleg?") }
            } else {
                Text("Beträge je Steuersatz", fontWeight = FontWeight.Bold)
                Text("Tragen Sie für jeden Steuersatz auf dem Beleg den Bruttobetrag ein – so steht er auch unten auf dem Kassenbon.", style = MaterialTheme.typography.bodySmall)
                splitRows.forEachIndexed { i, row ->
                    fun update(r: SplitRow) { splitRows = splitRows.toMutableList().also { it[i] = r } }
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Teil ${i + 1}", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                if (splitRows.size > 2) IconButton(onClick = { splitRows = splitRows.filterIndexed { j, _ -> j != i } }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Teil ${i + 1} entfernen")
                                }
                            }
                            OutlinedTextField(value = row.amountText, onValueChange = { update(row.copy(amountText = it)) }, label = { Text("Betrag brutto (€)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(),
                                isError = row.amountText.isNotBlank() && splitAmounts[i].let { it == null || it <= 0 })
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                Belege.RATES.forEach { r ->
                                    Row(Modifier.selectable(selected = row.rate == r, role = Role.RadioButton, onClick = { update(row.copy(rate = r)) }), verticalAlignment = Alignment.CenterVertically) {
                                        RadioButton(selected = row.rate == r, onClick = null)
                                        Text("${(r.rate * 100).toInt()} %")
                                    }
                                }
                            }
                            SelectField(label = "Kategorie", options = ExpenseCategory.entries.toList(), selected = row.category, optionLabel = { it.label },
                                onSelect = { update(row.copy(category = it)) }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
                TextButton(onClick = { splitRows = splitRows + SplitRow("", TaxRateType.STANDARD, splitRows.last().category) }) { Text("Weiteren Teil hinzufügen") }
                Text("Summe: " + (amount?.let { "%.2f €".format(Locale.GERMANY, it) } ?: "–"), fontWeight = FontWeight.Bold)
                TextButton(onClick = {
                    amountText = amount?.let { "%.2f".format(Locale.GERMANY, it) } ?: splitRows.first().amountText
                    rate = splitRows.first().rate; category = splitRows.first().category; splitRows = emptyList()
                }) { Text("Doch nur ein Steuersatz") }
            }
            SelectField(label = "Bezahlt mit", options = PaidWith.entries.toList(), selected = paidWith, optionLabel = { it.label },
                onSelect = { paidWith = it }, modifier = Modifier.fillMaxWidth())
            BelegeHost.ReceiptPayments(id)
            OutlinedTextField(value = receiptNumber, onValueChange = { receiptNumber = it }, label = { Text("Belegnummer (optional)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Notiz (optional)") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            if (de.chc.rechnung.belege.BelegeEntry.LocalReadOnlyNotice.current != null) InfoNote("Nur ansehen – hier lässt sich nichts ändern (siehe Hinweis auf der Übersicht).")
            else {
                val saveReceipt: () -> Unit = { reason = ""; save() }
                de.chc.rechnung.ui.components.KeptSave(canSave, saveReceipt)
                Button(onClick = saveReceipt, enabled = canSave, modifier = Modifier.fillMaxWidth()) { Text("Beleg speichern") }
            }
            if (preview == null) Text("Tipp: Mit Foto sieht der Steuerberater den Beleg direkt – sonst fragt er nach.", style = MaterialTheme.typography.bodySmall)
        }
    }
    messageDeleted?.let { de.chc.rechnung.ui.components.NotSavedDialog(it) { messageDeleted = null } }
    changes.Question()
    reasonFor?.let { changed ->
        AlertDialog(
            onDismissRequest = { reasonFor = null },
            title = { Text("Korrektur begründen") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Dieser Beleg ist schon beim Steuerberater. Die Änderung wird mit Begründung festgehalten:", style = MaterialTheme.typography.bodySmall)
                    changed.forEach { c -> Text("${c.label}: ${c.old} → ${c.new}", style = MaterialTheme.typography.bodySmall) }
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Grund (z. B. Tippfehler beim Betrag)") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(enabled = reason.isNotBlank(), onClick = {
                    reasonFor = null; save(reason, changed)
                }) { Text("Korrektur speichern") }
            },
            dismissButton = { TextButton(onClick = { reasonFor = null }) { Text("Abbrechen") } },
        )
    }
    if (confirmDelete) de.chc.rechnung.ui.components.LoudConfirmDialog(
        title = "Beleg löschen?",
        confirmLabel = "Beleg löschen",
        onConfirm = { confirmDelete = false; scope.launch { runCatching { Belege.deleteExpense(app, id, made = existing?.createdAt) }.onSuccess { discardUnfinished(); onDone() }.onFailure { message = de.chc.rechnung.ui.components.ownReason(it) ?: "Nicht gelöscht. Bitte versuchen Sie es noch einmal." } } },
        onDismiss = { confirmDelete = false },
    ) {
        de.chc.rechnung.ui.components.CannotBeUndone()
        Text("Der Beleg und sein Foto werden aus der App entfernt. Das Papieroriginal bleibt davon unberührt.")
    }
}

/** Add or replace one bank statement. [id] 0 = new. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatementEditorScreen(id: Long, onDone: () -> Unit) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    val last = YearMonth.now().minusMonths(1)
    var existing by retain(id = "BelegeScreens.StatementEditorScreen.existing") { mutableStateOf<BankStatement?>(null) }
    var yearText by retain(id = "BelegeScreens.StatementEditorScreen.yearText") { mutableStateOf(last.year.toString()) }
    var month by retain(id = "BelegeScreens.StatementEditorScreen.month") { mutableIntStateOf(last.monthValue) }
    var account by retain(id = "BelegeScreens.StatementEditorScreen.account") { mutableStateOf("Geschäftskonto") }
    var attachment by retain(id = "BelegeScreens.StatementEditorScreen.attachment") { mutableStateOf<Belege.Attachment?>(null) }
    var preview by retain(id = "BelegeScreens.StatementEditorScreen.preview") { mutableStateOf<Bitmap?>(null) }
    var message by retain(id = "BelegeScreens.StatementEditorScreen.message") { mutableStateOf<String?>(null) }
    var saving by retain(id = "BelegeScreens.StatementEditorScreen.saving") { mutableStateOf(false) }
    var confirmDelete by retain(id = "BelegeScreens.StatementEditorScreen.confirmDelete") { mutableStateOf(false) }

    val draftLoaded = retain(id = "BelegeScreens.StatementEditorScreen.draftLoaded") { booleanArrayOf(false) }
    // 770: an existing record that can't be read must not open as an empty form – saving would create a second one.
    var missing by remember { mutableStateOf(false) }
    val retries by de.chc.verbund.KontorConnection.retries.collectAsState()
    LaunchedEffect(id, retries) {
        if (draftLoaded[0]) return@LaunchedEffect // 721: kept draft – do not reload over it
        val stored = if (id != 0L) app.database.bankStatementDao().getById(id) else null
        missing = id != 0L && stored == null
        if (missing) return@LaunchedEffect
        stored?.let { s ->
            existing = s; yearText = s.year.toString(); month = s.month; account = s.accountLabel
            preview = withContext(Dispatchers.IO) { BelegeHost.loadPreview(Belege.file(app, s.fileName).path) }
        }
        draftLoaded[0] = true
    }
    val year = yearText.toIntOrNull()?.takeIf { it in 2000..2100 }
    val canSave = !saving && year != null && account.isNotBlank() && (attachment != null || existing != null)
    val months = (1..12).toList()

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(if (id == 0L) "Kontoauszug hinzufügen" else "Kontoauszug") },
            navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } },
            actions = { if (id != 0L && de.chc.rechnung.belege.BelegeEntry.LocalReadOnlyNotice.current == null) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, contentDescription = "Kontoauszug löschen") } },
        )
    }) { padding ->
        if (missing) {
            InfoNote("Diesen Kontoauszug gibt es nicht mehr – oder Kontor hat gerade nicht geantwortet. Bitte gehen Sie zurück und versuchen Sie es noch einmal.", Modifier.padding(padding).padding(16.dp))
            return@Scaffold
        }
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AttachmentCard(
                "PDF aus dem Online-Banking oder Foto", preview, message,
                onAttachment = { a, bmp -> attachment = a; preview = bmp; message = null },
                onError = { message = it }, onRemove = null,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectField(label = "Monat", options = months, selected = month,
                    optionLabel = { java.time.Month.of(it).getDisplayName(java.time.format.TextStyle.FULL, Locale.GERMANY) },
                    onSelect = { month = it }, modifier = Modifier.weight(1f))
                OutlinedTextField(value = yearText, onValueChange = { yearText = it.filter(Char::isDigit).take(4) }, label = { Text("Jahr") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), isError = year == null)
            }
            OutlinedTextField(value = account, onValueChange = { account = it }, label = { Text("Konto") }, modifier = Modifier.fillMaxWidth(),
                supportingText = { Text("Nur nötig, wenn Sie mehrere Konten haben, z. B. „Sparkasse“") })
            if (de.chc.rechnung.belege.BelegeEntry.LocalReadOnlyNotice.current != null) InfoNote("Nur ansehen – hier lässt sich nichts ändern (siehe Hinweis auf der Übersicht).")
            else Button(
                onClick = onClick@{
                    if (saving) return@onClick // two quick taps
                    saving = true
                    scope.launch {
                        val s = (existing ?: BankStatement(year = year!!, month = month, fileName = "")).copy(year = year!!, month = month, accountLabel = account.trim())
                        runCatching { Belege.saveStatement(app, s, attachment) }
                            .onSuccess { onDone() }
                            .onFailure { message = de.chc.rechnung.ui.components.failureText(it, "Speichern fehlgeschlagen", "Nicht gespeichert. Falls die Datei verschoben oder gelöscht wurde, wählen Sie sie bitte neu aus. Ihre Eingaben stehen noch da."); saving = false }
                    }
                },
                enabled = canSave, modifier = Modifier.fillMaxWidth()
            ) { Text("Kontoauszug speichern") }
        }
    }
    if (confirmDelete) de.chc.rechnung.ui.components.LoudConfirmDialog(
        title = "Kontoauszug löschen?",
        confirmLabel = "Kontoauszug löschen",
        onConfirm = { confirmDelete = false; scope.launch { runCatching { Belege.deleteStatement(app, id, made = existing?.addedAt) }.onSuccess { onDone() }.onFailure { message = de.chc.rechnung.ui.components.ownReason(it) ?: "Nicht gelöscht. Bitte versuchen Sie es noch einmal." } } },
        onDismiss = { confirmDelete = false },
    ) {
        de.chc.rechnung.ui.components.CannotBeUndone()
        Text("Die Datei wird aus der App entfernt.")
    }
}

/** 37: one part of a split receipt while it is being edited. */
private data class SplitRow(val amountText: String, val rate: TaxRateType, val category: ExpenseCategory) : java.io.Serializable

/** Item 3: what a PDF receipt suggests; nothing is taken over until the user taps „Übernehmen“. */
@Composable
internal fun SuggestionCard(sg: de.chc.rechnung.belege.text.DocumentTextSuggestions.Suggestion, onTake: () -> Unit, onDismiss: () -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (sg.isEmpty) {
                Text("In dieser PDF war kein lesbarer Text. Bitte tragen Sie die Angaben selbst ein.", style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = onDismiss) { Text("Selbst eintragen") }
            } else {
                Text("Vorschlag " + sg.source.label, fontWeight = FontWeight.Bold)
                Text(de.chc.rechnung.belege.text.DocumentTextSuggestions.describe(sg), style = MaterialTheme.typography.bodySmall)
                de.chc.rechnung.ui.components.ButtonRow {
                    Button(onClick = onTake) { Text("Übernehmen") }
                    TextButton(onClick = onDismiss) { Text("Verwerfen") }
                }
                Text("Bitte prüfen Sie die Angaben vor dem Speichern.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
