package de.chc.rechnung.ui.screens

import de.chc.rechnung.domain.OrderParts
import de.chc.rechnung.domain.OrderRecord
import de.chc.rechnung.ui.components.valuesOf
import de.chc.rechnung.ui.components.NewPosition
import de.chc.rechnung.ui.components.PositionsHeader
import de.chc.rechnung.ui.components.rememberPositionPlace
import de.chc.rechnung.ui.components.QuantityField
import de.chc.rechnung.ui.components.AttributeSummaryRow
import de.chc.rechnung.ui.components.removeWithUndo
import de.chc.rechnung.ui.components.showUndo
import androidx.compose.foundation.layout.offset
import de.chc.rechnung.ui.components.DatePickerField
import de.chc.rechnung.ui.components.actionButton
import de.chc.rechnung.ui.components.retain
import androidx.compose.material.icons.filled.Description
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
import de.chc.rechnung.ui.components.SelectField
import de.chc.rechnung.ui.components.AttributeValuesEditor
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

private val eurFmtOrder = NumberFormat.getCurrencyInstance(Locale.GERMANY)
private val orderLineKeyCounter = AtomicLong(System.currentTimeMillis() * 1000) // 744: never repeats keys of lines restored from a slot

internal data class EditableOrderLine(
    val uiKey: Long = orderLineKeyCounter.incrementAndGet(),
    val description: String = "",
    val quantity: String = "1",
    val unit: String = "Stück",
    val unitPriceNet: String = "0,00",
    val taxRateType: TaxRateType = TaxRateType.STANDARD,
    val attributeValues: Map<Long, AttributeValue> = emptyMap(),
    val sourceProductId: Long? = null
) : java.io.Serializable {
    fun toOrderLineItem(orderId: Long, position: Int) = OrderLineItem(
        orderId = orderId,
        position = position,
        description = description,
        quantity = Amounts.parseOrZero(quantity),
        unit = unit,
        unitPriceNet = Amounts.parseOrZero(unitPriceNet),
        taxRateType = taxRateType,
        attributeValuesJson = AttributeJson.encode(attributeValues),
        sourceProductId = sourceProductId
    )

    /** Only used to reuse [TaxCalculator.calculateInvoiceTotals] — never saved. */
    fun toInvoiceLineItemShape() = InvoiceLineItem(
        invoiceId = 0, position = 0, description = description,
        quantity = Amounts.parseOrZero(quantity), unit = unit,
        unitPriceNet = Amounts.parseOrZero(unitPriceNet), taxRateType = taxRateType,
        attributeValuesJson = AttributeJson.encode(attributeValues), sourceProductId = sourceProductId
    )

    companion object {
        fun fromProduct(product: Product): EditableOrderLine = EditableOrderLine(
            description = product.name, quantity = "1", unit = product.unit,
            unitPriceNet = String.format(Locale.GERMANY, "%.2f", product.defaultUnitPriceNet),
            taxRateType = product.defaultTaxRate,
            attributeValues = AttributeJson.decode(product.attributeValuesJson),
            sourceProductId = product.id
        )
    }
}

private fun OrderLineItem.toEditable() = EditableOrderLine(
    description = description,
    quantity = if (quantity == quantity.toLong().toDouble()) quantity.toLong().toString() else quantity.toString().replace(".", ","),
    unit = unit, unitPriceNet = formatUnitPrice(unitPriceNet),
    taxRateType = taxRateType, attributeValues = AttributeJson.decode(attributeValuesJson),
    sourceProductId = sourceProductId
)

/**
 * Editor for the Aufträge & Lieferungen pilot module (D5). Mirrors
 * [InvoiceEditorScreen]'s shape (same customer picker, delivery-address
 * block and line-item editing pattern) but with no number/finalize step —
 * an order's only one-way actions are its delivery stages, handled by
 * [de.chc.rechnung.domain.OrderRepository.markStages].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderEditorScreen(orderId: Long, onDone: () -> Unit, onOpenInvoice: (Long) -> Unit = {}, onOpenOrder: (Long) -> Unit = {}, onOpenProject: (Long) -> Unit = {}) {
    val app = rechnungApp()
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var loaded by retain(id = "OrderEditorScreen.OrderEditorScreen.loaded") { mutableStateOf(false) }
    var savedId by retain(orderId, id = "OrderEditorScreen.OrderEditorScreen.savedId") { mutableLongStateOf(orderId) }

    var customerId by retain(id = "OrderEditorScreen.OrderEditorScreen.customerId") { mutableStateOf<Long?>(null) }
    var orderDate by retain(id = "OrderEditorScreen.OrderEditorScreen.orderDate") { mutableStateOf(LocalDate.now()) }
    var notes by retain(id = "OrderEditorScreen.OrderEditorScreen.notes") { mutableStateOf("") }
    var deliveryAddressEnabled by retain(id = "OrderEditorScreen.OrderEditorScreen.deliveryAddressEnabled") { mutableStateOf(false) }
    var deliveryName by retain(id = "OrderEditorScreen.OrderEditorScreen.deliveryName") { mutableStateOf("") }
    var deliveryStreet by retain(id = "OrderEditorScreen.OrderEditorScreen.deliveryStreet") { mutableStateOf("") }
    var deliveryHouseNumber by retain(id = "OrderEditorScreen.OrderEditorScreen.deliveryHouseNumber") { mutableStateOf("") }
    var deliveryPostalCode by retain(id = "OrderEditorScreen.OrderEditorScreen.deliveryPostalCode") { mutableStateOf("") }
    var deliveryCity by retain(id = "OrderEditorScreen.OrderEditorScreen.deliveryCity") { mutableStateOf("") }
    var deliveryPostalConfirmed by retain(id = "OrderEditorScreen.OrderEditorScreen.deliveryPostalConfirmed") { mutableStateOf("") }
    var bestaetigtAt by retain(id = "OrderEditorScreen.OrderEditorScreen.bestaetigtAt") { mutableStateOf<LocalDate?>(null) }
    var unterwegsAt by retain(id = "OrderEditorScreen.OrderEditorScreen.unterwegsAt") { mutableStateOf<LocalDate?>(null) }
    var geliefertAt by retain(id = "OrderEditorScreen.OrderEditorScreen.geliefertAt") { mutableStateOf<LocalDate?>(null) }
    var invoiceId by retain(id = "OrderEditorScreen.OrderEditorScreen.invoiceId") { mutableStateOf<Long?>(null) }
    var deliveryNoteNumber by retain(id = "OrderEditorScreen.OrderEditorScreen.deliveryNoteNumber") { mutableStateOf<String?>(null) }
    var cancelledAt by retain(id = "OrderEditorScreen.OrderEditorScreen.cancelledAt") { mutableStateOf<LocalDate?>(null) }
    var showFixDialog by retain(id = "OrderEditorScreen.OrderEditorScreen.showFixDialog") { mutableStateOf(false) }
    // 724 (decision B): "Unterwegs"/"Geliefert" on an unconfirmed order first asks to confirm it.
    var pendingStage by retain(id = "OrderEditorScreen.OrderEditorScreen.pendingStage") { mutableStateOf<String?>(null) }
    var showCancelDialog by retain(id = "OrderEditorScreen.OrderEditorScreen.showCancelDialog") { mutableStateOf(false) }
    // 0.9.4: confirmed, delivery note printed or cancelled → content can no longer change (see Order.isFixed).
    val fixed = bestaetigtAt != null || deliveryNoteNumber != null || cancelledAt != null
    val lines = retain(id = "OrderEditorScreen.OrderEditorScreen.lines") { mutableStateListOf<EditableOrderLine>() }
    var showDeleteDialog by retain(id = "OrderEditorScreen.OrderEditorScreen.showDeleteDialog") { mutableStateOf(false) }
    var showProductPicker by retain(id = "OrderEditorScreen.OrderEditorScreen.showProductPicker") { mutableStateOf(false) }
    val newPosition = remember { NewPosition() }
    var showQuickCustomer by retain(id = "OrderEditorScreen.OrderEditorScreen.showQuickCustomer") { mutableStateOf(false) }

    val customers by app.database.customerDao().observeAll().collectAsState(initial = emptyList())
    val allProducts by app.database.productDao().observeAll().collectAsState(initial = emptyList())
    // Einkauf A2: purchase-only articles never appear in the item picker.
    val products = remember(allProducts) { allProducts.filter { it.productUse.isSold } }
    val categories by app.database.attributeCategoryDao().observeAll().collectAsState(initial = emptyList())
    val optionsByCategory by androidx.compose.runtime.remember(app.database) { app.database.attributeOptionDao().observeAll().map { list -> list.groupBy { it.categoryId } } }
        .collectAsState(initial = emptyMap())
    val businessSettings by app.settingsRepository.settingsFlow.collectAsState(initial = BusinessSettings())

    val draftLoaded = retain(id = "OrderEditorScreen.OrderEditorScreen.draftLoaded") { booleanArrayOf(false) }
    // 773: what the form started from, as plain text; only what differs from it is saved (see ChangedMeanwhile.kt).
    val changes = de.chc.rechnung.ui.components.rememberFormChanges("OrderEditorScreen.OrderEditorScreen")
    fun values(o: Order, items: List<OrderLineItem>): Map<String, String> = OrderParts.all(businessSettings.isKleinunternehmer).valuesOf(OrderRecord(o, items))

    fun show(order: Order, items: List<OrderLineItem>) {
        customerId = order.customerId
        orderDate = order.orderDate
        notes = order.notes
        deliveryAddressEnabled = order.deliveryAddressEnabled
        deliveryName = order.deliveryName
        deliveryStreet = order.deliveryStreet
        deliveryHouseNumber = order.deliveryHouseNumber
        deliveryPostalCode = order.deliveryPostalCode
        deliveryCity = order.deliveryCity
        deliveryPostalConfirmed = order.deliveryPostalConfirmed
        bestaetigtAt = order.bestaetigtAt
        unterwegsAt = order.unterwegsAt
        geliefertAt = order.geliefertAt
        invoiceId = order.invoiceId
        deliveryNoteNumber = order.deliveryNoteNumber
        cancelledAt = order.cancelledAt
        lines.clear()
        lines.addAll(items.map { it.toEditable() })
    }
    /** The order as the form holds it now. */
    fun entered(customer: Long) = Order(
        id = savedId, customerId = customer, orderDate = orderDate, notes = notes,
        deliveryAddressEnabled = deliveryAddressEnabled, deliveryName = deliveryName,
        deliveryStreet = deliveryStreet, deliveryHouseNumber = deliveryHouseNumber,
        deliveryPostalCode = deliveryPostalCode, deliveryCity = deliveryCity,
        deliveryPostalConfirmed = de.chc.rechnung.ui.components.PostalCheck.toStore("Deutschland", deliveryPostalCode, deliveryCity, deliveryPostalConfirmed),
        bestaetigtAt = bestaetigtAt, unterwegsAt = unterwegsAt, geliefertAt = geliefertAt,
        invoiceId = invoiceId
    )
    fun enteredLines() = lines.mapIndexed { i, l -> l.toOrderLineItem(0, i) }
    /** To call right after [show]. */
    fun startFrom(order: Order, items: List<OrderLineItem>) = changes.begin(values(order, items), values(entered(order.customerId), enteredLines()), asRead = "lines")

    LaunchedEffect(orderId) {
        if (draftLoaded[0]) return@LaunchedEffect // 721: kept draft – do not reload over it
        if (orderId != 0L) {
            app.orderRepository.getOrderWithLineItems(orderId)?.let { (order, items) -> show(order, items); startFrom(order, items) }
        }
        loaded = true
        draftLoaded[0] = true
    }
    // 744 (rule 3): unfinished input is kept on disk once it differs from what was loaded; saving ends that.
    de.chc.rechnung.ui.components.DraftBaseline(loaded)
    val discardUnfinished = de.chc.rechnung.ui.components.rememberDraftDiscard()

    val totals = remember(lines.toList(), businessSettings.isKleinunternehmer) {
        TaxCalculator.calculateInvoiceTotals(lines.map { it.toInvoiceLineItemShape() }, businessSettings.isKleinunternehmer, 0)
    }

    // Why nothing was saved, when the order can't be changed any more or is gone.
    var messageFixed by retain(id = "OrderEditorScreen.OrderEditorScreen.messageFixed") { mutableStateOf<String?>(null) }
    var saves by remember { mutableStateOf(0) }
    val saving = de.chc.rechnung.ui.components.rememberOneSave<Long>("OrderEditorScreen.OrderEditorScreen", onSaved = { saves++; onDone() },
        onError = { if (it is de.chc.rechnung.domain.OrderRepository.NotChanged) messageFixed = it.message else toastOnMain(context, de.chc.rechnung.ui.components.ownReason(it) ?: "Der Auftrag konnte nicht gespeichert werden. Bitte versuchen Sie es noch einmal.", long = true) }, onBack = onDone)

    // Still here a moment after a save: the same order can be saved again. While the page goes, nothing can be tapped.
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
        // 770: a number that cannot be right is never stored as 0. A fixed order keeps its stored positions anyway.
        if (!fixed) positionsProblem(lines.map { it.quantity to it.unitPriceNet })?.let { toastOnMain(context, it, long = true); return null }
        val order = entered(cust)
        val items = enteredLines()
        val edit = de.chc.rechnung.domain.FormEdit(changes.start, changes.answers, businessSettings.isKleinunternehmer)
        val id = app.orderRepository.save(order, items, saving.key, editing = !fixed, edit = edit)
        savedId = id
        discardUnfinished()
        unseen = false
        // The page may stay: from now on this is where it starts, and it shows what came from elsewhere, unless the user has typed on.
        if (!fixed) app.orderRepository.getOrderWithLineItems(id)?.let { (stored, storedItems) ->
            val was = values(order, items)
            unseen = changes.saved(was, values(stored, storedItems), customerId == cust && values(entered(cust), enteredLines()) == was) { show(stored, storedItems); startFrom(stored, storedItems) }
        }
        return id
    }

    /**
     * For the buttons. Null: not saved, and the user knows why. After a question ([changes]) [again] runs, by default only this save:
     * the user sees the result before anything final.
     */
    suspend fun persistOrSay(again: (() -> Unit)? = null): Long? = try { persist() }
        catch (e: de.chc.rechnung.domain.OrderRepository.NotChanged) { messageFixed = e.message; null }
        catch (e: de.chc.rechnung.ui.components.NeedsAnswer) {
            changes.ask(e, again ?: { scope.launch { if (persistOrSay() != null) toastOnMain(context, de.chc.rechnung.ui.components.FormChanges.savedText("Auftrag gespeichert", unseen), long = unseen) }; Unit })
            null
        }
    fun saveAndLeave() {
        // Everything else goes to onError: the page may be gone by then.
        saving.start { try { persist() } catch (e: de.chc.rechnung.ui.components.NeedsAnswer) { changes.ask(e, ::saveAndLeave); null } }
    }

    /** Before something that goes out or is final: never with content the user has not seen. */
    suspend fun persistSeen(): Long? {
        val id = persistOrSay() ?: return null
        if (unseen) { toastOnMain(context, de.chc.rechnung.ui.components.FormChanges.LOOK_FIRST, long = true); return null }
        return id
    }

    val snackbar = remember { androidx.compose.material3.SnackbarHostState() }

    fun showStages(o: Order) { bestaetigtAt = o.bestaetigtAt; unterwegsAt = o.unterwegsAt; geliefertAt = o.geliefertAt; invoiceId = o.invoiceId }

    /**
     * Sets today for the named steps only: this form can be older than what is stored. Afterwards it shows the stored dates.
     * [undoMessage] only for the direct steps on a confirmed order; confirming itself stays final.
     */
    fun markStage(undoMessage: String? = null, confirmed: Boolean = false, onWay: Boolean = false, delivered: Boolean = false) {
        scope.launch {
            // 724: a refusal (e.g. no default Vordruck) shows a message instead of closing the app.
            val step = runCatching {
                val id = persistSeen() ?: return@launch
                val today = LocalDate.now()
                app.orderRepository.step(id, today.takeIf { confirmed }, today.takeIf { onWay }, today.takeIf { delivered }).also { showStages(it.after); discardUnfinished() }
            }.getOrElse { e ->
                if (e is kotlin.coroutines.cancellation.CancellationException) throw e
                if (e is de.chc.rechnung.domain.OrderRepository.NotChanged) { messageFixed = e.message; return@launch }
                android.widget.Toast.makeText(context, de.chc.rechnung.ui.components.failureText(e, "Status nicht gesetzt", "Status nicht gesetzt. Bitte versuchen Sie es noch einmal."), android.widget.Toast.LENGTH_LONG).show()
                return@launch
            }
            // Outside the block above: leaving the page while the message shows is no failed status. A date that was there already: nothing to take back.
            if (undoMessage != null && step.after != step.before) snackbar.showUndo(undoMessage, onFailed = {
                android.widget.Toast.makeText(context, "Rückgängig machen hat nicht geklappt", android.widget.Toast.LENGTH_LONG).show()
            }) { try { app.orderRepository.undo(step)?.let(::showStages) } catch (e: de.chc.rechnung.domain.OrderRepository.NotChanged) { messageFixed = e.message } }
        }
    }

    de.chc.rechnung.ui.input.OnShortcut(de.chc.rechnung.ui.input.Shortcut.SAVE, enabled = loaded) {
        scope.launch {
            if (persistOrSay() != null) toastOnMain(context, de.chc.rechnung.ui.components.FormChanges.savedText("Auftrag gespeichert", unseen), long = unseen)
            else if (customerId == null) toastOnMain(context, "Bitte zuerst einen Kunden wählen")
        }
    }

    // A message from before must not offer to change a document that has just been fixed.
    LaunchedEffect(fixed) { if (fixed) snackbar.currentSnackbarData?.dismiss() }
    Scaffold(
        snackbarHost = { androidx.compose.material3.SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    val customerName = customers.find { it.id == customerId }?.name
                    Text((if (savedId == 0L) "Neuer Auftrag" else "Auftrag") + (customerName?.let { " · $it" } ?: ""), maxLines = 1)
                },
                navigationIcon = { IconButton(onClick = { saving.leave(); onDone() }) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } },
                actions = {
                    // 0.8.0: Lieferschein for the customer (quantities, no prices, signature line).
                    if (customerId != null && lines.isNotEmpty()) {
                        de.chc.rechnung.ui.components.TopBarAction(androidx.compose.material.icons.Icons.Filled.Description, "Lieferschein", {
                            scope.launch {
                                de.chc.rechnung.ui.pdfOrSay({ android.widget.Toast.makeText(context, it, android.widget.Toast.LENGTH_LONG).show() }) {
                                    val id = persistSeen() ?: return@launch
                                    val data = de.chc.rechnung.print.DeliveryNotePdfRenderer.load(app, id) ?: return@launch
                                    if (deliveryNoteNumber == null) {
                                        deliveryNoteNumber = data.number
                                        discardUnfinished()
                                        android.widget.Toast.makeText(context, "Lieferschein ${data.number} erstellt – der Auftrag ist jetzt festgeschrieben.", android.widget.Toast.LENGTH_LONG).show()
                                    }
                                    val uri = de.chc.rechnung.print.InvoicePrinting.exportToUri(context, data.fileBaseName, de.chc.rechnung.print.DeliveryNotePdfRenderer.render(data))
                                    val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                        type = "application/pdf"
                                        putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(android.content.Intent.createChooser(intent, "Lieferschein drucken oder teilen"))
                                }
                            }
                        })
                    }
                }
            )
        }
    ) { padding ->
        if (!loaded) return@Scaffold
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {

            if (fixed) FixedOrderCard(
                cancelledAt = cancelledAt, confirmedAt = bestaetigtAt, deliveryNoteNumber = deliveryNoteNumber,
                onCancelAndCopy = { showCancelDialog = true }
            )
            CustomerPicker(customers, customerId, enabled = !fixed, onCreateNew = { showQuickCustomer = true }) { customerId = it }
            DatePickerField("Auftragsdatum", orderDate, enabled = !fixed) { orderDate = it }

            de.chc.rechnung.ui.components.AlignedCard {
                Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Abweichende Lieferadresse")
                        Switch(checked = deliveryAddressEnabled, enabled = !fixed, onCheckedChange = { deliveryAddressEnabled = it })
                    }
                    // Schema 43: the customer's saved delivery addresses, one tap fills the fields.
                    val saved by produceState(emptyList<de.chc.rechnung.data.CustomerAddress>(), customerId) {
                        value = customerId?.let { id -> app.database.customerAddressDao().addresses(id).filter { it.isDelivery && it.street.isNotBlank() } }.orEmpty()
                    }
                    if (!fixed && saved.isNotEmpty()) {
                        Text("Gespeicherte Lieferadressen", style = MaterialTheme.typography.labelMedium)
                        saved.forEach { a ->
                            OutlinedButton(onClick = {
                                deliveryAddressEnabled = true
                                deliveryName = customers.find { it.id == customerId }?.name.orEmpty().let { n -> if (a.label.isBlank()) n else "$n – ${a.label}" }
                                deliveryStreet = a.street; deliveryHouseNumber = a.houseNumber; deliveryPostalCode = a.postalCode; deliveryCity = a.city
                                deliveryPostalConfirmed = ""
                            }, modifier = Modifier.fillMaxWidth()) {
                                Text(listOf(a.label, CustomerAddressesStore.oneLine(a.street, a.houseNumber, a.postalCode, a.city)).filter { it.isNotBlank() }.joinToString(": "))
                            }
                        }
                    }
                    if (deliveryAddressEnabled) {
                        OutlinedTextField(value = deliveryName, onValueChange = { deliveryName = it }, enabled = !fixed, label = { Text("Name (Lieferadresse)") }, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = deliveryStreet, onValueChange = { deliveryStreet = it }, enabled = !fixed, label = { Text("Straße") }, modifier = Modifier.weight(2f))
                            OutlinedTextField(value = deliveryHouseNumber, onValueChange = { deliveryHouseNumber = it }, enabled = !fixed, label = { Text("Hausnr.") }, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = deliveryPostalCode, onValueChange = { deliveryPostalCode = it }, enabled = !fixed, label = { Text("PLZ") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                            OutlinedTextField(value = deliveryCity, onValueChange = { deliveryCity = it }, enabled = !fixed, label = { Text("Ort") }, modifier = Modifier.weight(2f),
                                selectAllOnFocus = de.chc.rechnung.ui.components.PostalCheck.selectCityOnFocus("Deutschland", deliveryPostalCode, deliveryCity))
                        }
                        // 722: PLZ ↔ Ort check, as in every address form (delivery addresses are German addresses here).
                        de.chc.rechnung.ui.components.PostalCityHint(
                            country = "Deutschland", postalCode = deliveryPostalCode, city = deliveryCity, confirmed = deliveryPostalConfirmed,
                            onCity = { deliveryCity = it }, onConfirmed = { deliveryPostalConfirmed = it }, enabled = !fixed
                        )
                    }
                }
            }

            HorizontalDivider()
            PositionsHeader(
                canAdd = !fixed, hasCatalog = products.isNotEmpty(), onFromCatalog = { showProductPicker = true },
                onFree = { lines.add(EditableOrderLine()); newPosition.added(lines.last().uiKey, NewPosition.Cursor.DESCRIPTION) }
            )
            lines.forEachIndexed { index, line -> key(line.uiKey) {
                if (fixed) FixedOrderLine(line)
                else OrderLineItemEditor(
                    line = line, categories = categories, optionsByCategory = optionsByCategory, newPosition = newPosition,
                    onChange = { lines[index] = it }, onRemove = { scope.launch { snackbar.removeWithUndo(lines, index, canUndo = { bestaetigtAt == null && deliveryNoteNumber == null && cancelledAt == null }) } }
                )
            } }
            HorizontalDivider()
            Text("Gesamt: ${eurFmtOrder.format(totals.grossTotal)}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.End)

            OutlinedTextField(value = notes, onValueChange = { notes = it }, enabled = !fixed, label = { Text("Notizen") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            if (savedId != 0L) de.chc.rechnung.ui.components.InternalNoteCard(
                key = savedId,
                load = { app.database.orderDao().getById(savedId)?.internalNote.orEmpty() },
                save = { app.database.orderDao().setInternalNote(savedId, it) }
            )

            if (savedId != 0L) {
                HorizontalDivider()
                Text("Status", fontWeight = FontWeight.Bold)
                if (cancelledAt == null) Text("Die Bestätigung lässt sich nicht zurücknehmen. „Unterwegs“ und „Geliefert“ können Sie direkt nach dem Setzen rückgängig machen.", style = MaterialTheme.typography.bodySmall)
                StageRow("Bestätigt (festschreiben)", bestaetigtAt, cancelledAt == null) { pendingStage = null; showFixDialog = true }
                StageRow("Unterwegs", unterwegsAt, cancelledAt == null) {
                    if (bestaetigtAt == null) { pendingStage = "Unterwegs"; showFixDialog = true } else markStage("Als unterwegs markiert", onWay = true)
                }
                StageRow("Geliefert", geliefertAt, cancelledAt == null) {
                    if (bestaetigtAt == null) { pendingStage = "Geliefert"; showFixDialog = true } else markStage("Als geliefert markiert", delivered = true)
                }
                if (invoiceId != null) {
                    Text(
                        "Entwurfsrechnung wurde erstellt (Nr. folgt beim Abschließen unter Rechnungen). Sie enthält genau die Positionen dieses Auftrags.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary
                    )
                    TextButton(onClick = { invoiceId?.let(onOpenInvoice) }) { Text("Rechnung öffnen") }
                }
                // Termine „D“ (Claas 20.12.2026): the appointment for this order is planned in the Termine app.
                if (cancelledAt == null) PlanAppointmentButton(customerId = customerId, orderId = savedId)
                // 738: hours for this order are recorded in "Zeiten & Projekte" – the project takes customer and address from here.
                if (de.chc.rechnung.Modules.zeiten && cancelledAt == null) {
                    var projectId by remember(savedId) { mutableStateOf<Long?>(null) }
                    LaunchedEffect(savedId) { projectId = de.chc.rechnung.zeiten.ZeitenSource.projectForOrder(app, savedId)?.id }
                    // After the move to the Zeiten app (S, Z #39): a new project is made there, never in Kontor's read-only copy.
                    val zCtx = androidx.compose.ui.platform.LocalContext.current
                    val zeitenMoved = de.chc.rechnung.verbund.ZeitenMoved.movedAt(zCtx) > 0L
                    OutlinedButton(
                        onClick = {
                            if (zeitenMoved && projectId == null) de.chc.rechnung.verbund.ZeitenMoved.openZeitenApp(zCtx, orderId = savedId)
                            else scope.launch {
                                val pid = projectId ?: try { app.orderRepository.from(savedId) { de.chc.rechnung.zeiten.Zeiten.projectFromOrder(app, savedId) } }
                                    catch (e: de.chc.rechnung.domain.OrderRepository.NotChanged) { messageFixed = e.message; return@launch }
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { onOpenProject(pid) }
                            }
                        },
                        modifier = Modifier.actionButton()
                    ) { de.chc.rechnung.ui.components.FitText(if (projectId != null) "Projekt öffnen (Zeiten)" else if (zeitenMoved) "In Zeiten & Projekte erfassen" else "Zeiten erfassen – Projekt anlegen") }
                }
            }

            Spacer(Modifier.height(8.dp))
            if (!fixed) de.chc.rechnung.ui.components.KeptSave(customerId != null && !saving.running, ::saveAndLeave)
            if (!fixed) Button(
                onClick = ::saveAndLeave,
                enabled = customerId != null && !saving.running,
                modifier = Modifier.actionButton()
            ) { de.chc.rechnung.ui.components.FitText("Speichern", fontWeight = FontWeight.Bold) }

            if (savedId != 0L && !fixed) {
                TextButton(
                    onClick = { showDeleteDialog = true },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth()
                ) { Icon(Icons.Filled.Delete, contentDescription = null); Spacer(Modifier.width(6.dp)); Text("Auftrag löschen") }
            }
            de.chc.rechnung.ui.components.UndoSpace(snackbar)
        }
    }

    messageFixed?.let { de.chc.rechnung.ui.components.NotSavedDialog(it) { messageFixed = null } }
    changes.Question()

    if (showFixDialog) {
        AlertDialog(
            onDismissRequest = { showFixDialog = false; pendingStage = null },
            title = { Text("Auftrag bestätigen und festschreiben?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) { Text(
                    (pendingStage?.let { "Bevor der Auftrag auf „$it“ gesetzt wird, muss er bestätigt und festgeschrieben werden.\n\n" } ?: "") +
                    "Danach lässt sich der Auftrag nicht mehr ändern. So zeigen Rechnung und Lieferschein immer genau das, " +
                        "was Sie hier sehen. Es wird eine Entwurfsrechnung mit diesen Positionen angelegt.\n\n" +
                        "Muss später doch etwas geändert werden: „Stornieren und als neuen Auftrag kopieren“."
                ) }
            },
            confirmButton = {
                val stage = pendingStage
                TextButton(onClick = {
                    showFixDialog = false; pendingStage = null
                    markStage(confirmed = true, onWay = stage == "Unterwegs", delivered = stage == "Geliefert")
                }) { Text(if (stage == null) "Festschreiben" else "Festschreiben und „$stage“") }
            },
            dismissButton = { TextButton(onClick = { showFixDialog = false; pendingStage = null }) { Text("Abbrechen") } }
        )
    }

    if (showCancelDialog) {
        de.chc.rechnung.ui.components.LoudConfirmDialog(
            title = "Stornieren und als neuen Auftrag kopieren?",
            confirmLabel = "Stornieren und kopieren",
            onConfirm = {
                // The second of two quick taps comes before the page is drawn again.
                if (showCancelDialog) scope.launch {
                    val r = try { app.orderRepository.cancelAndCopy(savedId) } catch (e: de.chc.rechnung.domain.OrderRepository.NotChanged) { messageFixed = e.message; return@launch }
                    discardUnfinished()
                    if (r.issuedInvoiceId != null) android.widget.Toast.makeText(context, "Die Rechnung zu diesem Auftrag ist schon abgeschlossen. Bitte unter Rechnungen stornieren.", android.widget.Toast.LENGTH_LONG).show()
                    onOpenOrder(r.newOrderId)
                }
                showCancelDialog = false
            },
            onDismiss = { showCancelDialog = false }
        ) {
            de.chc.rechnung.ui.components.CannotBeUndone()
            Text("Dieser Auftrag wird storniert und bleibt zur Nachverfolgung erhalten. Sie erhalten einen neuen, änderbaren Auftrag mit denselben Angaben.")
            Text("Eine noch nicht abgeschlossene Rechnung zu diesem Auftrag (ohne Nummer) wird gelöscht. Eine bereits abgeschlossene Rechnung bleibt bestehen – stornieren Sie sie dann unter Rechnungen.")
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

    if (showDeleteDialog) {
        de.chc.rechnung.ui.components.LoudConfirmDialog(
            title = "Auftrag löschen?",
            confirmLabel = "Auftrag löschen",
            onConfirm = {
                showDeleteDialog = false
                scope.launch {
                    app.orderRepository.getOrderWithLineItems(savedId)?.order?.let { app.orderRepository.delete(it) }
                    discardUnfinished()
                    onDone()
                }
            },
            onDismiss = { showDeleteDialog = false }
        ) {
            de.chc.rechnung.ui.components.CannotBeUndone()
            Text("Der Auftrag wird gelöscht.")
        }
    }
}

/** Shown on top of a fixed order: why it cannot be edited, and the one way to change it. */
@Composable
private fun FixedOrderCard(cancelledAt: LocalDate?, confirmedAt: LocalDate?, deliveryNoteNumber: String?, onCancelAndCopy: () -> Unit) {
    val df = java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")
    de.chc.rechnung.ui.components.AlignedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (cancelledAt != null) {
                de.chc.rechnung.ui.components.StatusLabel("Storniert am ${cancelledAt.format(df)}", de.chc.rechnung.ui.components.StatusKind.DANGER)
                Text("Dieser Auftrag ist storniert und bleibt nur zur Nachverfolgung erhalten.", style = MaterialTheme.typography.bodySmall)
            } else {
                de.chc.rechnung.ui.components.StatusLabel(
                    "Festgeschrieben" + (confirmedAt?.let { " am ${it.format(df)}" } ?: "") + (deliveryNoteNumber?.let { " · Lieferschein $it" } ?: ""),
                    de.chc.rechnung.ui.components.StatusKind.INFO
                )
                Text(
                    "Der Inhalt kann nicht mehr geändert werden – Rechnung und Lieferschein zeigen genau diesen Stand. " +
                        "Lieferstufen können Sie weiter setzen.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedButton(onClick = onCancelAndCopy) { Text("Stornieren und als neuen Auftrag kopieren") }
            }
        }
    }
}

/** A line of a fixed order, read-only. */
@Composable
private fun FixedOrderLine(line: EditableOrderLine) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("${line.quantity} ${line.unit}".trim(), modifier = Modifier.width(110.dp))
        Text(line.description, modifier = Modifier.weight(1f))
    }
}

/** [possible]: a cancelled order takes no step any more. */
@Composable
private fun StageRow(label: String, at: LocalDate?, possible: Boolean, onMark: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column {
            Text(label)
            at?.let { Text(it.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")), style = MaterialTheme.typography.bodySmall) }
        }
        Switch(checked = at != null, enabled = possible && at == null, onCheckedChange = { if (it) onMark() })
    }
}

@Composable
internal fun OrderLineItemEditor(
    line: EditableOrderLine,
    categories: List<AttributeCategory>,
    optionsByCategory: Map<Long, List<AttributeOption>>,
    newPosition: NewPosition,
    onChange: (EditableOrderLine) -> Unit,
    onRemove: () -> Unit
) {
    var showAttributeEditor by remember { mutableStateOf(false) }
    // 0.7.1 (Steven): under § 19 say so instead of offering tax rates (offers and orders share this card).
    val settingsNow by de.chc.rechnung.ui.rechnungApp().settingsRepository.settingsFlow.collectAsState(initial = null)
    val kleinunternehmer = settingsNow?.isKleinunternehmer ?: true
    // 0.7.2: Netto/Brutto entry per line as in invoices; starts in Brutto when the setting says so.
    // The saved value stays the net price (4 decimals behind a gross entry, see TaxCalculator.unitNetFromGross).
    var grossMode by remember(line.uiKey, settingsNow == null) { mutableStateOf(settingsNow?.pricesIncludeVat == true) }
    var grossText by remember(line.uiKey) { mutableStateOf("") }
    fun grossFromLine(l: EditableOrderLine) = grossTextFromNet(l.unitPriceNet, l.taxRateType, false)
    LaunchedEffect(grossMode, line.uiKey) { if (grossMode && grossText.isEmpty()) grossText = grossFromLine(line) }
    val attributeSummary = remember(line.attributeValues, categories, optionsByCategory) {
        AttributeFormatter.compactSummary(line.attributeValues, categories, optionsByCategory)
    }
    val place = rememberPositionPlace(line.uiKey, newPosition)
    de.chc.rechnung.ui.components.AlignedCard(place.card) {
        Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = line.description, onValueChange = { onChange(line.copy(description = it)) }, label = { Text("Beschreibung") }, maxLines = 3, modifier = place.description.fillMaxWidth())
            if (categories.isNotEmpty()) {
                AttributeSummaryRow(attributeSummary, editing = showAttributeEditor, canEdit = true, onToggle = { showAttributeEditor = !showAttributeEditor })
                if (showAttributeEditor) {
                    AttributeValuesEditor(categories = categories, optionsByCategory = optionsByCategory, values = line.attributeValues, onValuesChange = { onChange(line.copy(attributeValues = it)) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuantityField(line.quantity, { onChange(line.copy(quantity = it)) }, place.amount.weight(1f))
                OutlinedTextField(value = line.unit, onValueChange = { onChange(line.copy(unit = it)) }, label = { Text("Einheit") }, modifier = Modifier.weight(1f))
            }
            if (!kleinunternehmer) {
                de.chc.rechnung.ui.components.SmallLabel("Preis eingeben als")
                de.chc.rechnung.ui.components.ChoiceRow(listOf(false, true), grossMode, { if (it) "Brutto" else "Netto" }, { g -> if (g) { grossText = grossFromLine(line); grossMode = true } else grossMode = false })
            }
            if (!kleinunternehmer && grossMode) OutlinedTextField(
                value = grossText,
                onValueChange = { input ->
                    grossText = input
                    onChange(line.copy(unitPriceNet = netTextFromGross(input, line.taxRateType, false)))
                },
                label = { Text("Preis brutto – enthält ${(line.taxRateType.rate * 100).toInt()} % USt") },
                isError = grossText.isNotBlank() && Amounts.parse(grossText) == null,
                supportingText = { Text(absurdHint(line.unitPriceNet, "Der Preis") ?: "→ Netto: ${formatUnitPrice(Amounts.parseOrZero(line.unitPriceNet))} €") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth()
            ) else OutlinedTextField(
                value = line.unitPriceNet, onValueChange = { onChange(line.copy(unitPriceNet = it)) }, label = { Text(if (kleinunternehmer) "Preis je Einheit (€) – ohne USt (§ 19 UStG)" else "Preis netto (€) – zzgl. ${(line.taxRateType.rate * 100).toInt()} % USt") },
                isError = line.unitPriceNet.isNotBlank() && Amounts.parse(line.unitPriceNet) == null,
                supportingText = (absurdHint(line.unitPriceNet, "Der Preis") ?: Amounts.recognisedHint(line.unitPriceNet, asEuro = true))?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth()
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (kleinunternehmer) Text(
                    "Keine Umsatzsteuer – Kleinunternehmer nach § 19 UStG",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f)
                ) else SelectField(
                    label = "Steuersatz", options = TaxRateType.values().toList(), selected = line.taxRateType,
                    optionLabel = { it.label },
                    onSelect = { rate ->
                        if (grossMode) onChange(line.copy(taxRateType = rate, unitPriceNet = netTextFromGross(grossText, rate, false)))
                        else onChange(line.copy(taxRateType = rate))
                    },
                    modifier = Modifier.weight(1f)
                )
                val net = Amounts.parseOrZero(line.quantity) * Amounts.parseOrZero(line.unitPriceNet)
                Text(eurFmtOrder.format(net), fontWeight = FontWeight.Bold)
                IconButton(onClick = onRemove, modifier = Modifier.offset(x = 12.dp)) { Icon(Icons.Filled.Delete, contentDescription = "Position entfernen") }
            }
        }
    }
}
