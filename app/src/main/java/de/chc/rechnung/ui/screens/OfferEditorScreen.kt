package de.chc.rechnung.ui.screens

import de.chc.rechnung.domain.FormEdit
import de.chc.rechnung.domain.OfferParts
import de.chc.rechnung.domain.OfferRecord
import de.chc.rechnung.ui.components.valuesOf
import de.chc.rechnung.ui.components.PositionsHeader
import de.chc.rechnung.ui.components.removeWithUndo
import androidx.compose.foundation.layout.offset
import de.chc.rechnung.ui.components.DatePickerField
import de.chc.rechnung.ui.components.NewPosition
import de.chc.rechnung.ui.components.actionButton
import de.chc.rechnung.ui.components.retain
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.components.AlertDialog
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.IconButton
import de.chc.rechnung.ui.components.Switch

import androidx.compose.foundation.clickable
import de.chc.rechnung.ui.components.OutlinedTextField
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import de.chc.rechnung.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.chc.rechnung.data.*
import de.chc.rechnung.domain.AttributeFormatter
import de.chc.rechnung.domain.Amounts
import de.chc.rechnung.domain.TaxCalculator
import de.chc.rechnung.print.InvoicePrinting
import de.chc.rechnung.print.OfferPdfRenderer
import de.chc.rechnung.print.OfferRenderData
import de.chc.rechnung.print.OfferRenderDataLoader
import de.chc.rechnung.ui.components.AttributeValuesEditor
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val eurFmtOffer = NumberFormat.getCurrencyInstance(Locale.GERMANY)
private val offerEditorDateFmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")

private fun EditableOrderLine.toOfferLineItem(position: Int) = OfferLineItem(
    offerId = 0,
    position = position,
    description = description,
    quantity = Amounts.parseOrZero(quantity),
    unit = unit,
    unitPriceNet = Amounts.parseOrZero(unitPriceNet),
    taxRateType = taxRateType,
    attributeValuesJson = AttributeJson.encode(attributeValues),
    sourceProductId = sourceProductId
)

private fun OfferLineItem.toEditableLine() = EditableOrderLine(
    description = description,
    quantity = if (quantity == quantity.toLong().toDouble()) quantity.toLong().toString() else quantity.toString().replace(".", ","),
    unit = unit, unitPriceNet = formatUnitPrice(unitPriceNet),
    taxRateType = taxRateType, attributeValues = AttributeJson.decode(attributeValuesJson),
    sourceProductId = sourceProductId
)

/**
 * Editor for the Angebote module. A draft is fully editable; "Angebot abschließen"
 * assigns the AN-number and locks it. A finalized offer can then be accepted,
 * rejected or converted into a draft invoice ([OfferRepository.convertToInvoice]).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfferEditorScreen(offerId: Long, onDone: () -> Unit, onOpenInvoice: (Long) -> Unit, onOpenOffer: (Long) -> Unit, onOpenProject: (Long) -> Unit = {}, onOpenOrder: (Long) -> Unit = {}) {
    val app = rechnungApp()
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var loaded by retain(id = "OfferEditorScreen.OfferEditorScreen.loaded") { mutableStateOf(false) }
    var savedId by retain(offerId, id = "OfferEditorScreen.OfferEditorScreen.savedId") { mutableLongStateOf(offerId) }
    var current by retain(id = "OfferEditorScreen.OfferEditorScreen.current") { mutableStateOf<Offer?>(null) }

    var customerId by retain(id = "OfferEditorScreen.OfferEditorScreen.customerId") { mutableStateOf<Long?>(null) }
    var offerDate by retain(id = "OfferEditorScreen.OfferEditorScreen.offerDate") { mutableStateOf(LocalDate.now()) }
    var validUntil by retain(id = "OfferEditorScreen.OfferEditorScreen.validUntil") { mutableStateOf(LocalDate.now()) }
    var introText by retain(id = "OfferEditorScreen.OfferEditorScreen.introText") { mutableStateOf("") }
    var closingText by retain(id = "OfferEditorScreen.OfferEditorScreen.closingText") { mutableStateOf("") }
    var notes by retain(id = "OfferEditorScreen.OfferEditorScreen.notes") { mutableStateOf("") }
    var deliveryAddressEnabled by retain(id = "OfferEditorScreen.OfferEditorScreen.deliveryAddressEnabled") { mutableStateOf(false) }
    var deliveryName by retain(id = "OfferEditorScreen.OfferEditorScreen.deliveryName") { mutableStateOf("") }
    var deliveryStreet by retain(id = "OfferEditorScreen.OfferEditorScreen.deliveryStreet") { mutableStateOf("") }
    var deliveryHouseNumber by retain(id = "OfferEditorScreen.OfferEditorScreen.deliveryHouseNumber") { mutableStateOf("") }
    var deliveryPostalCode by retain(id = "OfferEditorScreen.OfferEditorScreen.deliveryPostalCode") { mutableStateOf("") }
    var deliveryCity by retain(id = "OfferEditorScreen.OfferEditorScreen.deliveryCity") { mutableStateOf("") }
    var deliveryPostalConfirmed by retain(id = "OfferEditorScreen.OfferEditorScreen.deliveryPostalConfirmed") { mutableStateOf("") }
    val lines = retain(id = "OfferEditorScreen.OfferEditorScreen.lines") { mutableStateListOf<EditableOrderLine>() }
    var showDeleteDialog by retain(id = "OfferEditorScreen.OfferEditorScreen.showDeleteDialog") { mutableStateOf(false) }
    var showFinalizeDialog by retain(id = "OfferEditorScreen.OfferEditorScreen.showFinalizeDialog") { mutableStateOf(false) }
    var showProductPicker by retain(id = "OfferEditorScreen.OfferEditorScreen.showProductPicker") { mutableStateOf(false) }
    val newPosition = remember { NewPosition() }
    var showQuickCustomer by retain(id = "OfferEditorScreen.OfferEditorScreen.showQuickCustomer") { mutableStateOf(false) }

    val customers by app.database.customerDao().observeAll().collectAsState(initial = emptyList())
    val allProducts by app.database.productDao().observeAll().collectAsState(initial = emptyList())
    // Einkauf A2: purchase-only articles never appear in the item picker.
    val products = remember(allProducts) { allProducts.filter { it.productUse.isSold } }
    val categories by app.database.attributeCategoryDao().observeAll().collectAsState(initial = emptyList())
    val optionsByCategory by androidx.compose.runtime.remember(app.database) { app.database.attributeOptionDao().observeAll().map { list -> list.groupBy { it.categoryId } } }
        .collectAsState(initial = emptyMap())
    val businessSettings by app.settingsRepository.settingsFlow.collectAsState(initial = BusinessSettings())

    fun apply(offer: Offer, items: List<OfferLineItem>) {
        current = offer
        customerId = offer.customerId.takeIf { it != 0L }
        offerDate = offer.offerDate
        validUntil = offer.validUntil
        introText = offer.introText
        closingText = offer.closingText
        notes = offer.notes
        deliveryAddressEnabled = offer.deliveryAddressEnabled
        deliveryName = offer.deliveryName
        deliveryStreet = offer.deliveryStreet
        deliveryHouseNumber = offer.deliveryHouseNumber
        deliveryPostalCode = offer.deliveryPostalCode
        deliveryCity = offer.deliveryCity
        deliveryPostalConfirmed = offer.deliveryPostalConfirmed
        lines.clear()
        lines.addAll(items.map { it.toEditableLine() })
    }

    // 773: only what differs from what the form started with is saved (see FormChanges.kt).
    val changes = de.chc.rechnung.ui.components.rememberFormChanges("OfferEditorScreen.OfferEditorScreen")
    fun values(o: Offer, items: List<OfferLineItem>): Map<String, String> = OfferParts.all(businessSettings.isKleinunternehmer).valuesOf(OfferRecord(o, items))
    /** The offer as the form holds it now. */
    fun entered(customer: Long) = (current ?: Offer(customerId = customer)).copy(
        id = savedId, customerId = customer, offerDate = offerDate, validUntil = validUntil,
        introText = introText, closingText = closingText, notes = notes,
        deliveryAddressEnabled = deliveryAddressEnabled, deliveryName = deliveryName,
        deliveryStreet = deliveryStreet, deliveryHouseNumber = deliveryHouseNumber,
        deliveryPostalCode = deliveryPostalCode, deliveryCity = deliveryCity,
        deliveryPostalConfirmed = de.chc.rechnung.ui.components.PostalCheck.toStore("Deutschland", deliveryPostalCode, deliveryCity, deliveryPostalConfirmed)
    )
    fun enteredLines() = lines.mapIndexed { i, l -> l.toOfferLineItem(i) }
    fun show(offer: Offer, items: List<OfferLineItem>) { apply(offer, items); changes.begin(values(offer, items), values(entered(offer.customerId), enteredLines()), asRead = "lines") }

    suspend fun reload(id: Long) {
        savedId = id
        app.offerRepository.getOfferWithLineItems(id)?.let { show(it.offer, it.lineItems.sortedBy { l -> l.position }) }
    }

    val draftLoaded = retain(id = "OfferEditorScreen.OfferEditorScreen.draftLoaded") { booleanArrayOf(false) }
    LaunchedEffect(offerId) {
        if (draftLoaded[0]) return@LaunchedEffect // 721: kept draft – do not reload over it
        if (offerId != 0L) reload(offerId)
        else apply(app.offerRepository.newDraft(customerId = 0L), emptyList())
        loaded = true
        draftLoaded[0] = true
    }
    // 744 (rule 3): unfinished input is kept on disk once it differs from what was loaded; saving ends that.
    de.chc.rechnung.ui.components.DraftBaseline(loaded)
    val discardUnfinished = de.chc.rechnung.ui.components.rememberDraftDiscard()

    val locked = current?.isDraft == false
    // Read live: the order may have been deleted while this screen was kept in the background.
    val orderId by remember(savedId) { app.offerRepository.observeOfferWithLineItems(savedId).map { it?.offer?.orderId } }
        .collectAsState(initial = current?.orderId)
    // One flag for every button of the offer block: while one of them works, none of the others starts.
    var converting by remember { mutableStateOf(false) }
    // The question to confirm before converting, and what happens on "Umwandeln".
    var confirm by remember { mutableStateOf<Triple<String, String, () -> Unit>?>(null) }
    // An issued offer keeps the tax state it was issued with (as its PDF does); offers without one follow today's.
    val kleinunternehmer = current?.takeIf { !it.isDraft }?.kleinunternehmerAtIssue ?: businessSettings.isKleinunternehmer
    val totals = remember(lines.toList(), kleinunternehmer) {
        TaxCalculator.calculateInvoiceTotals(lines.map { it.toInvoiceLineItemShape() }, kleinunternehmer, 0)
    }

    /** 770: says which number cannot be right (true then); such a number is never stored as 0. */
    fun absurdNumber(): Boolean {
        val problem = positionsProblem(lines.map { it.quantity to it.unitPriceNet }) ?: return false
        toastOnMain(context, problem, long = true)
        return true
    }

    // Why nothing was saved, when the offer is gone or finished.
    var messageNotSaved by retain(id = "OfferEditorScreen.OfferEditorScreen.messageNotSaved") { mutableStateOf<String?>(null) }
    var saves by remember { mutableStateOf(0) }
    // One „Abschließen“ or „Änderungen speichern“ at a time; true: the page is left now. Every save of this form carries its key.
    val saving = de.chc.rechnung.ui.components.rememberOneSave<Boolean>("OfferEditorScreen.OfferEditorScreen", onSaved = { saves++; if (it) onDone() }, onError = {
        toastOnMain(context, de.chc.rechnung.ui.components.ownReason(it) ?: "Das hat nicht geklappt. Bitte versuchen Sie es noch einmal.", long = true)
    })

    // Still here a moment after a save: the form can be saved again. While the page goes, nothing can be tapped.
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(saves) {
        if (saves == 0) return@LaunchedEffect
        kotlinx.coroutines.delay(500)
        if (lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) saving.ready()
    }

    // The last save brought something from elsewhere that the user has not seen yet.
    var unseen by remember { mutableStateOf(false) }
    suspend fun persist(): Long? {
        val cust = customerId ?: return null
        if (absurdNumber()) return null
        val offer = entered(cust)
        val items = enteredLines()
        val id = app.offerRepository.saveDraft(offer, items, saving.key, FormEdit(changes.start, changes.answers, businessSettings.isKleinunternehmer))
        savedId = id
        discardUnfinished()
        unseen = false
        app.offerRepository.getOfferWithLineItems(id)?.takeIf { it.offer.isDraft }?.let { r ->
            val storedItems = r.lineItems.sortedBy { it.position }
            val was = values(offer, items)
            unseen = changes.saved(was, values(r.offer, storedItems), customerId == cust && values(entered(cust), enteredLines()) == was) { show(r.offer, storedItems) }
        }
        return id
    }

    /**
     * For the buttons. Finished elsewhere and nothing changed here: the page shows the offer as it is now. Null: not saved, and the user knows why.
     * After a question ([changes]) [again] runs, by default only this save: the user sees the result before anything final.
     */
    suspend fun persistOrSay(again: (() -> Unit)? = null): Long? = try {
        persist()?.also { id -> if (app.offerRepository.getOfferWithLineItems(id)?.offer?.isDraft == false) reload(id) }
    } catch (e: de.chc.rechnung.domain.OfferRepository.NotChanged) { messageNotSaved = e.message; null }
    catch (e: de.chc.rechnung.ui.components.NeedsAnswer) {
        changes.ask(e, again ?: { scope.launch { if (persistOrSay() != null) toastOnMain(context, de.chc.rechnung.ui.components.FormChanges.savedText("Änderungen gespeichert", unseen), long = unseen) }; Unit })
        null
    }

    fun saveAndLeave() { saving.start { persistOrSay(again = ::saveAndLeave)?.let { true } } }

    /** Before something that goes out or is final: never with content the user has not seen. */
    suspend fun persistSeen(): Long? {
        val id = persistOrSay() ?: return null
        if (unseen) { toastOnMain(context, de.chc.rechnung.ui.components.FormChanges.LOOK_FIRST, long = true); return null }
        return id
    }

    var actionProblem by remember { mutableStateOf<String?>(null) }

    /**
     * Runs one action of the offer block. If it is refused because the offer changed meanwhile, the reloaded screen is
     * the answer; if the offer is as before, say why nothing happened.
     */
    fun act(action: suspend () -> Unit) {
        if (converting) return
        converting = true
        actionProblem = null
        fun state(o: Offer?) = listOf(o?.invoiceId, o?.orderId, o?.acceptedAt, o?.rejectedAt)
        // What the screen shows now: a change made elsewhere meanwhile counts as the answer to a refusal.
        val before = state(current)
        scope.launch {
            var refused = false
            try { action() } catch (e: IllegalStateException) {
                android.util.Log.w("OfferEditor", "refused", e)
                refused = true
            }
            reload(savedId)
            if (refused && state(current) == before) {
                actionProblem = if (app.database.invoiceTemplateDao().getDefault() == null)
                    "Es ist kein Vordruck als Standard festgelegt. Bitte wählen Sie einen unter „Vordrucke“."
                else "Das hat nicht geklappt. Bitte versuchen Sie es noch einmal."
            }
            converting = false
        }
    }

    fun billedHint(project: String) = "Aus dem Projekt „$project“ sind schon Stunden abgerechnet."

    fun convertToInvoice() = act {
        val id = app.offerRepository.convertToInvoice(savedId)
        withContext(Dispatchers.Main) { onOpenInvoice(id) }
    }

    fun convertToOrder() = act {
        val id = app.offerRepository.convertToOrder(savedId)
        withContext(Dispatchers.Main) { onOpenOrder(id) }
    }

    fun toast(text: String) = android.widget.Toast.makeText(context, text, android.widget.Toast.LENGTH_SHORT).show()

    /** The stored offer; a draft is saved first so the PDF shows what is on screen. */
    suspend fun offerData(): OfferRenderData? {
        if (!locked) persistSeen() ?: return null
        return OfferRenderDataLoader.load(app, savedId)
    }

    /** The offer as PDF. The caller hands the document on to [InvoicePrinting], which closes it. */
    suspend fun renderOffer(): Pair<OfferRenderData, android.graphics.pdf.PdfDocument>? = offerData()?.let { it to OfferPdfRenderer.render(it) }

    de.chc.rechnung.ui.input.OnShortcut(de.chc.rechnung.ui.input.Shortcut.SAVE, enabled = loaded && !locked && savedId != 0L) {
        scope.launch {
            if (persistOrSay() != null) { if (current?.isDraft != false) toastOnMain(context, de.chc.rechnung.ui.components.FormChanges.savedText("Änderungen gespeichert", unseen), long = unseen) }
            else if (customerId == null) toast("Bitte zuerst einen Kunden wählen")
        }
    }

    val snackbar = remember { androidx.compose.material3.SnackbarHostState() }
    // A message from before must not offer to change a document that has just been fixed.
    LaunchedEffect(locked) { if (locked) snackbar.currentSnackbarData?.dismiss() }
    Scaffold(
        snackbarHost = { androidx.compose.material3.SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    val customerName = customers.find { it.id == customerId }?.name
                    Text((current?.offerNumber ?: if (savedId == 0L) "Neues Angebot" else "Angebot ohne Nummer") + (customerName?.let { " · $it" } ?: ""), maxLines = 1)
                },
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } }
            )
        }
    ) { padding ->
        if (!loaded) return@Scaffold
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {

            current?.let { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Text("Status:", style = MaterialTheme.typography.bodyLarge); OfferStatusChip(it.status, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)) } }

            CustomerPicker(customers, customerId, enabled = !locked, onCreateNew = { showQuickCustomer = true }) { customerId = it }
            de.chc.rechnung.ui.components.FieldPair(gap = 12.dp) {
                DatePickerField("Angebotsdatum", offerDate, enabled = !locked, modifier = Modifier.fillMaxWidth()) { offerDate = it }
                DatePickerField("Gültig bis", validUntil, enabled = !locked, modifier = Modifier.fillMaxWidth()) { validUntil = it }
            }
            OutlinedTextField(value = introText, onValueChange = { introText = it }, label = { Text("Einleitung") }, enabled = !locked, modifier = Modifier.fillMaxWidth(), minLines = 2)

            de.chc.rechnung.ui.components.AlignedCard {
                Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Abweichende Lieferadresse")
                        Switch(checked = deliveryAddressEnabled, enabled = !locked, onCheckedChange = { deliveryAddressEnabled = it })
                    }
                    if (deliveryAddressEnabled) {
                        OutlinedTextField(value = deliveryName, onValueChange = { deliveryName = it }, enabled = !locked, label = { Text("Name (Lieferadresse)") }, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = deliveryStreet, onValueChange = { deliveryStreet = it }, enabled = !locked, label = { Text("Straße") }, modifier = Modifier.weight(2f))
                            OutlinedTextField(value = deliveryHouseNumber, onValueChange = { deliveryHouseNumber = it }, enabled = !locked, label = { Text("Hausnr.") }, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = deliveryPostalCode, onValueChange = { deliveryPostalCode = it }, enabled = !locked, label = { Text("PLZ") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                            OutlinedTextField(value = deliveryCity, onValueChange = { deliveryCity = it }, enabled = !locked, label = { Text("Ort") }, modifier = Modifier.weight(2f),
                                selectAllOnFocus = de.chc.rechnung.ui.components.PostalCheck.selectCityOnFocus("Deutschland", deliveryPostalCode, deliveryCity))
                        }
                        // 722: PLZ ↔ Ort check, as in every address form (delivery addresses are German addresses here).
                        de.chc.rechnung.ui.components.PostalCityHint(
                            country = "Deutschland", postalCode = deliveryPostalCode, city = deliveryCity, confirmed = deliveryPostalConfirmed,
                            onCity = { deliveryCity = it }, onConfirmed = { deliveryPostalConfirmed = it }, enabled = !locked
                        )
                    }
                }
            }

            HorizontalDivider()
            PositionsHeader(
                canAdd = !locked, hasCatalog = products.isNotEmpty(), onFromCatalog = { showProductPicker = true },
                onFree = { lines.add(EditableOrderLine()); newPosition.added(lines.last().uiKey, NewPosition.Cursor.DESCRIPTION) }
            )
            lines.forEachIndexed { index, line -> key(line.uiKey) {
                if (locked) {
                    de.chc.rechnung.ui.components.AlignedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp)) {
                            Text(line.description)
                            val net = Amounts.parseOrZero(line.quantity) * Amounts.parseOrZero(line.unitPriceNet)
                            Text("${line.quantity} ${line.unit} × ${line.unitPriceNet} € = ${eurFmtOffer.format(net)}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                } else {
                    OrderLineItemEditor(
                        line = line, categories = categories, optionsByCategory = optionsByCategory, newPosition = newPosition,
                        onChange = { lines[index] = it }, onRemove = { scope.launch { snackbar.removeWithUndo(lines, index, canUndo = { current?.isDraft != false }) } }
                    )
                }
            } }
            HorizontalDivider()
            Text("Gesamt: ${eurFmtOffer.format(totals.grossTotal)}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.End)

            OutlinedTextField(value = notes, onValueChange = { notes = it }, enabled = !locked, label = { Text("Bedingungen / Hinweise") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            if (savedId != 0L) de.chc.rechnung.ui.components.InternalNoteCard(
                key = savedId,
                load = { app.database.offerDao().getById(savedId)?.internalNote.orEmpty() },
                save = { app.database.offerDao().setInternalNote(savedId, it) }
            )
            OutlinedTextField(value = closingText, onValueChange = { closingText = it }, enabled = !locked, label = { Text("Schlusstext") }, modifier = Modifier.fillMaxWidth(), minLines = 2)

            Spacer(Modifier.height(8.dp))
            if (!locked) {
                // 744 (rule 3): a new offer is kept automatically until it is finished; a stored one saves changes.
                if (savedId == 0L) Text(
                    "Ihre Eingaben werden automatisch gemerkt – auch wenn Sie die Seite verlassen. Eine Nummer bekommt das Angebot erst beim Abschließen.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                ) else OutlinedButton(
                    onClick = ::saveAndLeave,
                    enabled = customerId != null && !saving.running,
                    modifier = Modifier.actionButton()
                ) { de.chc.rechnung.ui.components.FitText("Änderungen speichern (noch keine Nummer)", fontWeight = FontWeight.Bold) }
                Button(
                    onClick = { if (!absurdNumber()) showFinalizeDialog = true },
                    enabled = customerId != null && lines.isNotEmpty(),
                    modifier = Modifier.actionButton()
                ) { de.chc.rechnung.ui.components.FitText("Angebot abschließen", fontWeight = FontWeight.Bold) }
                TextButton(
                    onClick = { showDeleteDialog = true },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth()
                ) { Icon(Icons.Filled.Delete, contentDescription = null); Spacer(Modifier.width(6.dp)); Text(if (savedId != 0L) "Angebot löschen" else "Eingaben verwerfen") }
            } else {
                val offer = current!!
                val status = offer.status
                if (orderId != null) {
                    Button(onClick = { onOpenOrder(orderId!!) }, modifier = Modifier.actionButton()) { de.chc.rechnung.ui.components.FitText("Auftrag öffnen", fontWeight = FontWeight.Bold) }
                    Text("Aus diesem Angebot wurde ein Auftrag erstellt. Änderungen am Angebot werden nicht übernommen.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                } else if (offer.invoiceId != null) {
                    Button(onClick = { onOpenInvoice(offer.invoiceId!!) }, modifier = Modifier.actionButton()) { de.chc.rechnung.ui.components.FitText("Rechnung zum Prüfen öffnen", fontWeight = FontWeight.Bold) }
                    Text("Aus diesem Angebot wurde ein Rechnungsentwurf erstellt. Änderungen am Angebot werden nicht übernommen.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                } else {
                    if (status != OfferStatus.ABGELEHNT) {
                        Button(
                            enabled = !converting,
                            onClick = {
                                act {
                                    val billed = app.offerRepository.projectWithBilledHours(savedId)
                                    if (billed == null) {
                                        val id = app.offerRepository.convertToInvoice(savedId)
                                        withContext(Dispatchers.Main) { onOpenInvoice(id) }
                                    } else confirm = Triple("In Rechnung umwandeln?", billedHint(billed) + " Bitte prüfen Sie die Rechnung.", ::convertToInvoice)
                                }
                            },
                            modifier = Modifier.actionButton()
                        ) { de.chc.rechnung.ui.components.FitText("In Rechnung umwandeln", fontWeight = FontWeight.Bold) }
                        OutlinedButton(
                            enabled = !converting,
                            onClick = {
                                act {
                                    val billed = app.offerRepository.projectWithBilledHours(savedId)
                                    val moving = app.offerRepository.projectMovingToOrder(savedId)
                                    // Ask first only when there is something to know about the offer's project.
                                    val text = when {
                                        billed != null -> billedHint(billed) + " Bitte prüfen Sie die Rechnung des Auftrags."
                                        moving != null -> "Das Projekt „$moving“ gehört danach zum Auftrag."
                                        else -> null
                                    }
                                    if (text == null) {
                                        val id = app.offerRepository.convertToOrder(savedId)
                                        withContext(Dispatchers.Main) { onOpenOrder(id) }
                                    } else confirm = Triple("In Auftrag umwandeln?", text, ::convertToOrder)
                                }
                            },
                            modifier = Modifier.actionButton()
                        ) { de.chc.rechnung.ui.components.FitText("In Auftrag umwandeln") }
                    }
                    if (offer.acceptedAt == null && offer.rejectedAt == null) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { act { app.offerRepository.markAccepted(savedId) } }, enabled = !converting, modifier = Modifier.weight(1f)) { Text("Angenommen") }
                            OutlinedButton(onClick = { act { app.offerRepository.markRejected(savedId) } }, enabled = !converting, modifier = Modifier.weight(1f)) { Text("Abgelehnt") }
                        }
                    } else {
                        TextButton(onClick = { act { app.offerRepository.reopen(savedId) } }, enabled = !converting, modifier = Modifier.actionButton()) {
                            Text("Entscheidung zurücknehmen (${offer.acceptedAt?.let { "angenommen am " + it.format(offerEditorDateFmt) } ?: "abgelehnt am " + offer.rejectedAt!!.format(offerEditorDateFmt)})")
                        }
                    }
                }
            }

            actionProblem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }

            // 736: hours for this offer are recorded in "Zeiten & Projekte" – the project takes customer and address from here.
            if (de.chc.rechnung.Modules.zeiten && locked && current?.status != OfferStatus.ABGELEHNT) {
                var projectId by remember(savedId) { mutableStateOf<Long?>(null) }
                LaunchedEffect(savedId) { projectId = de.chc.rechnung.zeiten.ZeitenSource.projectForOffer(app, savedId)?.id }
                // After the move to the Zeiten app (S, Z #39): a new project is made there, never in Kontor's read-only copy.
                val zCtx = androidx.compose.ui.platform.LocalContext.current
                val zeitenMoved = de.chc.rechnung.verbund.ZeitenMoved.movedAt(zCtx) > 0L
                // Once there is an order, a new project belongs there (order screen), or its hours would be billed twice.
                if (orderId == null || projectId != null) OutlinedButton(
                    onClick = {
                        if (zeitenMoved && projectId == null) de.chc.rechnung.verbund.ZeitenMoved.openZeitenApp(zCtx, offerId = savedId)
                        else scope.launch { val pid = projectId ?: de.chc.rechnung.zeiten.Zeiten.projectFromOffer(app, savedId); withContext(Dispatchers.Main) { onOpenProject(pid) } }
                    },
                    modifier = Modifier.actionButton()
                ) { de.chc.rechnung.ui.components.FitText(if (projectId != null) "Projekt öffnen (Zeiten)" else if (zeitenMoved) "In Zeiten & Projekte erfassen" else "Zeiten erfassen – Projekt anlegen") }
            }
            if (locked) {
                TextButton(
                    onClick = { scope.launch { val copyId = app.offerRepository.duplicateAsDraft(savedId); withContext(Dispatchers.Main) { onOpenOffer(copyId) } } },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Als neues Angebot duplizieren") }
            }
            if (customerId != null && lines.isNotEmpty()) {
                HorizontalDivider()
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        scope.launch {
                            de.chc.rechnung.ui.pdfOrSay({ toast(it) }) {
                                val data = offerData() ?: return@launch
                                InvoicePrinting.print(context, data.fileBaseName, InvoiceTemplate(name = "Angebot", mode = TemplateMode.FORM_LAYOUT)) {
                                    OfferPdfRenderer.render(data)
                                }
                            }
                        }
                    }, modifier = Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)) { de.chc.rechnung.ui.components.FitText("Drucken") }
                    OutlinedButton(onClick = {
                        scope.launch {
                            de.chc.rechnung.ui.pdfOrSay({ toast(it) }) {
                                val (data, document) = renderOffer() ?: return@launch
                                val uri = InvoicePrinting.exportToUri(context, data.fileBaseName, document)
                                val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                    type = "application/pdf"
                                    putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                    putExtra(android.content.Intent.EXTRA_SUBJECT, "${data.title} ${data.offerNumberOrDraftLabel}".trim())
                                    data.customer.email.takeIf { it.isNotBlank() }?.let { putExtra(android.content.Intent.EXTRA_EMAIL, arrayOf(it)) }
                                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(android.content.Intent.createChooser(intent, "Angebot teilen"))
                            }
                        }
                    }, modifier = Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)) { de.chc.rechnung.ui.components.FitText("Teilen") }
                    OutlinedButton(onClick = {
                        scope.launch {
                            runCatching {
                                val (data, document) = renderOffer() ?: return@launch
                                InvoicePrinting.saveToDownloads(context, data.fileBaseName, document)
                                data.fileBaseName
                            }
                                .onSuccess { toast("Als PDF im Downloads-Ordner gespeichert: $it.pdf") }
                                .onFailure { if (it is kotlin.coroutines.cancellation.CancellationException) throw it; toast(de.chc.rechnung.ui.components.failureText(it, "Speichern fehlgeschlagen", "Nicht gespeichert. Bitte versuchen Sie es noch einmal.")) }
                        }
                    }, modifier = Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)) { de.chc.rechnung.ui.components.FitText("PDF speichern") }
                }
            }
            de.chc.rechnung.ui.components.UndoSpace(snackbar)
        }
    }

    if (showQuickCustomer) {
        QuickCustomerDialog(onDismiss = { showQuickCustomer = false }, onCreated = { newId, _ -> showQuickCustomer = false; customerId = newId })
    }

    if (showProductPicker) {
        AlertDialog(
            onDismissRequest = { showProductPicker = false },
            title = { Text("Artikel wählen") },
            text = {
                val priceGroups by app.database.priceMatrixGroupDao().observeAll().collectAsState(initial = emptyList())
                val emptyTables = remember(priceGroups, optionsByCategory) { de.chc.rechnung.domain.PriceTableHints.withoutItems(priceGroups, optionsByCategory) }
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    emptyTables.forEach { name ->
                        Text(de.chc.rechnung.domain.PriceTableHints.text(name), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 6.dp))
                    }
                    products.forEach { product ->
                        val values = remember(product.attributeValuesJson) { AttributeJson.decode(product.attributeValuesJson) }
                        val summary = AttributeFormatter.compactSummary(values, categories, optionsByCategory)
                            .takeUnless { AttributeFormatter.isCoveredBy(product.name, it) }.orEmpty()
                        ListItem(
                            headlineContent = { Text(product.name) },
                            supportingContent = { ProductPickerSupporting(product, summary) },
                            modifier = Modifier.clickable { lines.add(EditableOrderLine.fromProduct(product)); newPosition.added(lines.last().uiKey, NewPosition.Cursor.AMOUNT); showProductPicker = false }
                        )
                        HorizontalDivider()
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showProductPicker = false }) { Text("Abbrechen") } }
        )
    }

    if (showFinalizeDialog) {
        AlertDialog(
            onDismissRequest = { showFinalizeDialog = false },
            title = { Text("Angebot abschließen?") },
            text = { Text("Das Angebot erhält seine Nummer (AN-…) und kann danach nicht mehr geändert werden. Das Angebotsdatum wird auf heute gesetzt, „Gültig bis“ behält seinen Abstand.") },
            confirmButton = {
                TextButton(onClick = {
                    showFinalizeDialog = false
                    saving.start {
                        val id = persistSeen() ?: return@start null
                        if (current?.isDraft == false) return@start false
                        val problem = runCatching { app.offerRepository.finalize(id) }.exceptionOrNull()?.let { de.chc.rechnung.ui.components.ownReason(it) ?: "Das Angebot konnte nicht abgeschlossen werden. Bitte versuchen Sie es noch einmal." }
                        if (problem != null) android.widget.Toast.makeText(context, problem, android.widget.Toast.LENGTH_LONG).show()
                        reload(id)
                        discardUnfinished()
                        if (problem == null) false else null
                    }
                }) { Text("Abschließen") }
            },
            dismissButton = { TextButton(onClick = { showFinalizeDialog = false }) { Text("Abbrechen") } }
        )
    }

    confirm?.let { (title, text, onConfirm) ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(title) },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) { Text(text) } },
            confirmButton = { TextButton(onClick = { confirm = null; onConfirm() }) { Text("Umwandeln") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Abbrechen") } }
        )
    }

    changes.Question()
    messageNotSaved?.let { de.chc.rechnung.ui.components.NotSavedDialog(it) { messageNotSaved = null } }

    if (showDeleteDialog) {
        de.chc.rechnung.ui.components.LoudConfirmDialog(
            title = if (savedId != 0L) "Angebot löschen?" else "Eingaben verwerfen?",
            confirmLabel = if (savedId != 0L) "Angebot löschen" else "Eingaben verwerfen",
            onConfirm = {
                showDeleteDialog = false
                scope.launch {
                    try { if (savedId != 0L) app.offerRepository.deleteDraft(savedId) } catch (e: de.chc.rechnung.domain.OfferRepository.NotChanged) { messageNotSaved = e.message; return@launch }
                    discardUnfinished(); onDone()
                }
            },
            onDismiss = { showDeleteDialog = false }
        ) {
            de.chc.rechnung.ui.components.CannotBeUndone()
            Text(if (savedId != 0L) "Das Angebot hat noch keine Nummer und wird gelöscht." else "Alles, was Sie hier eingegeben haben, wird gelöscht.")
        }
    }
}
