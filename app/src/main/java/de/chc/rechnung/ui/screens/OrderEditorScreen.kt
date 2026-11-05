package de.chc.rechnung.ui.screens
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.IconButton
import de.chc.rechnung.ui.components.Switch

import android.content.Intent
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
import de.chc.rechnung.print.DeliveryNoteNumbers
import de.chc.rechnung.print.DeliveryNotePdfRenderer
import de.chc.rechnung.print.DeliveryNoteRenderDataLoader
import de.chc.rechnung.print.DeliveryNoteVariant
import de.chc.rechnung.print.InvoicePrinting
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
private val orderLineKeyCounter = AtomicLong(1)

private data class EditableOrderLine(
    val uiKey: Long = orderLineKeyCounter.incrementAndGet(),
    val description: String = "",
    val quantity: String = "1",
    val unit: String = "Stück",
    val unitPriceNet: String = "0,00",
    val taxRateType: TaxRateType = TaxRateType.STANDARD,
    val attributeValues: Map<Long, AttributeValue> = emptyMap(),
    val sourceProductId: Long? = null
) {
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
    unit = unit, unitPriceNet = String.format(Locale.GERMANY, "%.2f", unitPriceNet),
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
fun OrderEditorScreen(orderId: Long, onDone: () -> Unit, onOpenInvoice: (Long) -> Unit = {}) {
    val app = rechnungApp()
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var loaded by remember { mutableStateOf(false) }
    var savedId by remember(orderId) { mutableLongStateOf(orderId) }

    var customerId by remember { mutableStateOf<Long?>(null) }
    var orderDate by remember { mutableStateOf(LocalDate.now()) }
    var notes by remember { mutableStateOf("") }
    var customerReference by remember { mutableStateOf("") }
    var deliveryAddressEnabled by remember { mutableStateOf(false) }
    var deliveryName by remember { mutableStateOf("") }
    var deliveryStreet by remember { mutableStateOf("") }
    var deliveryHouseNumber by remember { mutableStateOf("") }
    var deliveryPostalCode by remember { mutableStateOf("") }
    var deliveryCity by remember { mutableStateOf("") }
    var bestaetigtAt by remember { mutableStateOf<LocalDate?>(null) }
    var unterwegsAt by remember { mutableStateOf<LocalDate?>(null) }
    var geliefertAt by remember { mutableStateOf<LocalDate?>(null) }
    var invoiceId by remember { mutableStateOf<Long?>(null) }
    val lines = remember { mutableStateListOf<EditableOrderLine>() }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showProductPicker by remember { mutableStateOf(false) }
    var showQuickCustomer by remember { mutableStateOf(false) }

    val customers by app.database.customerDao().observeAll().collectAsState(initial = emptyList())
    val products by app.database.productDao().observeAll().collectAsState(initial = emptyList())
    val categories by app.database.attributeCategoryDao().observeAll().collectAsState(initial = emptyList())
    val optionsByCategory by app.database.attributeOptionDao().observeAll()
        .map { list -> list.groupBy { it.categoryId } }
        .collectAsState(initial = emptyMap())
    val businessSettings by app.settingsRepository.settingsFlow.collectAsState(initial = BusinessSettings())

    LaunchedEffect(orderId) {
        if (orderId != 0L) {
            app.orderRepository.getOrderWithLineItems(orderId)?.let { (order, items) ->
                customerId = order.customerId
                orderDate = order.orderDate
                notes = order.notes
                customerReference = order.customerReference
                deliveryAddressEnabled = order.deliveryAddressEnabled
                deliveryName = order.deliveryName
                deliveryStreet = order.deliveryStreet
                deliveryHouseNumber = order.deliveryHouseNumber
                deliveryPostalCode = order.deliveryPostalCode
                deliveryCity = order.deliveryCity
                bestaetigtAt = order.bestaetigtAt
                unterwegsAt = order.unterwegsAt
                geliefertAt = order.geliefertAt
                invoiceId = order.invoiceId
                lines.clear()
                lines.addAll(items.map { it.toEditable() })
            }
        }
        loaded = true
    }

    val totals = remember(lines.toList(), businessSettings.isKleinunternehmer) {
        TaxCalculator.calculateInvoiceTotals(lines.map { it.toInvoiceLineItemShape() }, businessSettings.isKleinunternehmer, 0)
    }

    // A confirmed order has become an invoice and is final: nothing on it can change any more (new wishes = new order).
    val locked = bestaetigtAt != null

    suspend fun persist(): Long? {
        if (locked) return savedId.takeIf { it != 0L }
        val cust = customerId ?: return null
        val order = Order(
            id = savedId, customerId = cust, orderDate = orderDate, notes = notes, customerReference = customerReference.trim(),
            deliveryAddressEnabled = deliveryAddressEnabled, deliveryName = deliveryName,
            deliveryStreet = deliveryStreet, deliveryHouseNumber = deliveryHouseNumber,
            deliveryPostalCode = deliveryPostalCode, deliveryCity = deliveryCity,
            bestaetigtAt = bestaetigtAt, unterwegsAt = unterwegsAt, geliefertAt = geliefertAt,
            invoiceId = invoiceId
        )
        return app.orderRepository.save(order, lines.mapIndexed { i, l -> l.toOrderLineItem(0, i) }).also { savedId = it }
    }

    fun markStage(set: (LocalDate) -> Unit) {
        scope.launch {
            val id = persist() ?: return@launch
            val today = LocalDate.now()
            set(today)
            val updated = app.orderRepository.markStages(
                id,
                bestaetigtAt = bestaetigtAt, unterwegsAt = unterwegsAt, geliefertAt = geliefertAt
            )
            invoiceId = updated.invoiceId
        }
    }

    /** Saves the order first so the PDF always matches what is on screen, then hands it to the share sheet or the print dialog. */
    fun deliveryNote(variant: DeliveryNoteVariant, print: Boolean) {
        scope.launch {
            val id = persist() ?: return@launch
            val data = DeliveryNoteRenderDataLoader.load(app, id) ?: return@launch
            if (print) {
                InvoicePrinting.print(
                    context, data.fileBaseName(variant), InvoiceTemplate(name = variant.title),
                    pageCount = DeliveryNotePdfRenderer.pageCount(data, variant)
                ) { DeliveryNotePdfRenderer.render(data, variant) }
            } else {
                val uri = InvoicePrinting.exportToUri(context, data.fileBaseName(variant), DeliveryNotePdfRenderer.render(data, variant))
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "${variant.title} teilen"))
            }
        }
    }

    de.chc.rechnung.ui.input.OnShortcut(de.chc.rechnung.ui.input.Shortcut.SAVE, enabled = loaded) {
        scope.launch {
            val ok = persist() != null
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                android.widget.Toast.makeText(context, if (ok) "Auftrag gespeichert" else "Bitte zuerst einen Kunden wählen", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val customerName = customers.find { it.id == customerId }?.name
                    val number = if (savedId == 0L) "" else " " + DeliveryNoteNumbers.forOrder(savedId)
                    Text((if (savedId == 0L) "Neuer Auftrag" else "Auftrag$number") + (customerName?.let { " · $it" } ?: ""), maxLines = 1)
                },
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } }
            )
        }
    ) { padding ->
        if (!loaded) return@Scaffold
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {

            if (locked) {
                OrderReadOnlySummary(
                    customerName = customers.find { it.id == customerId }?.name.orEmpty(),
                    orderDate = orderDate, customerReference = customerReference,
                    deliveryLines = if (deliveryAddressEnabled) listOfNotNull(
                        deliveryName.ifBlank { null },
                        de.chc.rechnung.domain.Address.streetLine(deliveryStreet, deliveryHouseNumber).ifBlank { null },
                        "$deliveryPostalCode $deliveryCity".trim().ifBlank { null }
                    ) else emptyList(),
                    lines = lines, categories = categories, optionsByCategory = optionsByCategory,
                    totalText = eurFmtOrder.format(totals.grossTotal), notes = notes
                )
            } else {
                CustomerPicker(customers, customerId, enabled = true, onCreateNew = { showQuickCustomer = true }) { customerId = it }
                DatePickerField("Auftragsdatum", orderDate, enabled = true) { orderDate = it }
                OutlinedTextField(
                    value = customerReference, onValueChange = { customerReference = it },
                    label = { Text("Bestell-Nr. des Kunden (optional)") },
                    supportingText = { Text("Nur ein Verweis für die Absprache mit dem Kunden: steht auf dem Lieferschein, nicht auf der Rechnung.") },
                    modifier = Modifier.fillMaxWidth()
                )

                Card {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Abweichende Lieferadresse")
                            Switch(checked = deliveryAddressEnabled, onCheckedChange = { deliveryAddressEnabled = it })
                        }
                        if (deliveryAddressEnabled) {
                            OutlinedTextField(value = deliveryName, onValueChange = { deliveryName = it }, label = { Text("Name (Lieferadresse)") }, modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = deliveryStreet, onValueChange = { deliveryStreet = it }, label = { Text("Straße") }, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = deliveryHouseNumber, onValueChange = { deliveryHouseNumber = it }, label = { Text("Hausnr.") }, modifier = Modifier.width(110.dp))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = deliveryPostalCode, onValueChange = { deliveryPostalCode = it }, label = { Text("PLZ") }, modifier = Modifier.width(150.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                                OutlinedTextField(value = deliveryCity, onValueChange = { deliveryCity = it }, label = { Text("Ort") }, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                HorizontalDivider()
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Positionen", fontWeight = FontWeight.Bold)
                    Row {
                        if (products.isNotEmpty()) {
                            TextButton(onClick = { showProductPicker = true }) { Icon(Icons.Filled.Add, contentDescription = null); Spacer(Modifier.width(4.dp)); Text("Aus Katalog") }
                        }
                        TextButton(onClick = { lines.add(EditableOrderLine()) }) { Icon(Icons.Filled.Add, contentDescription = null); Spacer(Modifier.width(4.dp)); Text("Frei") }
                    }
                }
                lines.forEachIndexed { index, line ->
                    OrderLineItemEditor(
                        line = line, categories = categories, optionsByCategory = optionsByCategory,
                        onChange = { lines[index] = it }, onRemove = { lines.removeAt(index) }
                    )
                }
                HorizontalDivider()
                Text("Gesamt: ${eurFmtOrder.format(totals.grossTotal)}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.End)

                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notizen") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            }

            if (savedId != 0L) {
                HorizontalDivider()
                Text("Status", fontWeight = FontWeight.Bold)
                Text("Einmal gesetzt, lässt sich eine Stufe hier nicht mehr zurücknehmen.", style = MaterialTheme.typography.bodySmall)
                StageRow("Bestätigt", bestaetigtAt) { markStage { bestaetigtAt = it } }
                StageRow("Unterwegs", unterwegsAt) { markStage { unterwegsAt = it } }
                StageRow("Geliefert", geliefertAt) { markStage { geliefertAt = it } }
                if (invoiceId != null) {
                    Text(
                        "Der Auftrag ist bestätigt und damit abgeschlossen: Eine Entwurfsrechnung wurde erstellt (Nr. folgt beim Abschließen unter Rechnungen). Änderungen bitte als neuen Auftrag anlegen.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary
                    )
                    TextButton(onClick = { invoiceId?.let(onOpenInvoice) }) { Text("Rechnung öffnen") }
                }
            }

            if (savedId != 0L) {
                HorizontalDivider()
                Text("Lieferschein · Liefer-Nr. ${DeliveryNoteNumbers.forOrder(savedId)}", fontWeight = FontWeight.Bold)
                Text(
                    "Der Lieferschein für den Kunden zeigt keine Preise und keine Notizen.",
                    style = MaterialTheme.typography.bodySmall
                )
                DeliveryNoteRow("Lieferschein für den Kunden", enabled = customerId != null,
                    onPrint = { deliveryNote(DeliveryNoteVariant.CUSTOMER, print = true) },
                    onShare = { deliveryNote(DeliveryNoteVariant.CUSTOMER, print = false) })
                DeliveryNoteRow("Fahrerliste (intern)", enabled = customerId != null,
                    onPrint = { deliveryNote(DeliveryNoteVariant.INTERNAL, print = true) },
                    onShare = { deliveryNote(DeliveryNoteVariant.INTERNAL, print = false) })
            }

            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { scope.launch { if (persist() != null) onDone() } },
                enabled = customerId != null,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text(if (locked) "Schließen" else "Speichern", fontWeight = FontWeight.Bold) }

            if (savedId != 0L && bestaetigtAt == null) {
                TextButton(
                    onClick = { showDeleteDialog = true },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth()
                ) { Icon(Icons.Filled.Delete, contentDescription = null); Spacer(Modifier.width(6.dp)); Text("Auftrag löschen") }
            }
        }
    }

    if (showQuickCustomer) {
        QuickCustomerDialog(onDismiss = { showQuickCustomer = false }, onCreated = { newId, _ -> showQuickCustomer = false; customerId = newId })
    }

    if (showProductPicker) {
        AlertDialog(
            onDismissRequest = { showProductPicker = false },
            title = { Text("Produkt wählen") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    products.forEach { product ->
                        val values = remember(product.attributeValuesJson) { AttributeJson.decode(product.attributeValuesJson) }
                        val summary = AttributeFormatter.compactSummary(values, categories, optionsByCategory)
                            .takeUnless { AttributeFormatter.isCoveredBy(product.name, it) }.orEmpty()
                        ListItem(
                            headlineContent = { Text(product.name) },
                            supportingContent = if (summary.isNotBlank()) ({ Text(summary) }) else null,
                            modifier = Modifier.clickable { lines.add(EditableOrderLine.fromProduct(product)); showProductPicker = false }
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
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Auftrag löschen?") },
            text = { Text("Der Auftrag wird endgültig gelöscht.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        scope.launch {
                            app.orderRepository.getOrderWithLineItems(savedId)?.order?.let { app.orderRepository.delete(it) }
                            onDone()
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Löschen") }
            },
            dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text("Abbrechen") } }
        )
    }
}

/** What a confirmed (final) order looks like: the same facts as the form, but not editable. */
@Composable
private fun OrderReadOnlySummary(
    customerName: String,
    orderDate: LocalDate,
    customerReference: String,
    deliveryLines: List<String>,
    lines: List<EditableOrderLine>,
    categories: List<AttributeCategory>,
    optionsByCategory: Map<Long, List<AttributeOption>>,
    totalText: String,
    notes: String
) {
    Card {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(customerName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Text("Auftragsdatum: " + orderDate.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")))
            if (customerReference.isNotBlank()) Text("Bestell-Nr. des Kunden: $customerReference")
            if (deliveryLines.isNotEmpty()) {
                Text("Lieferadresse", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                deliveryLines.forEach { Text(it) }
            }
            HorizontalDivider()
            Text("Positionen", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
            lines.forEach { line ->
                val summary = AttributeFormatter.compactSummary(line.attributeValues, categories, optionsByCategory)
                Text("${line.quantity} ${line.unit}  ${AttributeFormatter.describe(line.description, summary)}")
            }
            Text("Gesamt: $totalText", fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.End)
            if (notes.isNotBlank()) {
                HorizontalDivider()
                Text("Notizen", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                Text(notes)
            }
        }
    }
}

@Composable
private fun DeliveryNoteRow(label: String, enabled: Boolean, onPrint: () -> Unit, onShare: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, modifier = Modifier.weight(1f))
        TextButton(onClick = onPrint, enabled = enabled) { Text("Drucken") }
        TextButton(onClick = onShare, enabled = enabled) { Text("Teilen") }
    }
}

@Composable
private fun StageRow(label: String, at: LocalDate?, onMark: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column {
            Text(label)
            at?.let { Text(it.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")), style = MaterialTheme.typography.bodySmall) }
        }
        Switch(checked = at != null, enabled = at == null, onCheckedChange = { if (it) onMark() })
    }
}

@Composable
private fun OrderLineItemEditor(
    line: EditableOrderLine,
    categories: List<AttributeCategory>,
    optionsByCategory: Map<Long, List<AttributeOption>>,
    onChange: (EditableOrderLine) -> Unit,
    onRemove: () -> Unit
) {
    var showAttributeEditor by remember { mutableStateOf(false) }
    val attributeSummary = remember(line.attributeValues, categories, optionsByCategory) {
        AttributeFormatter.compactSummary(line.attributeValues, categories, optionsByCategory)
    }
    Card {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = line.description, onValueChange = { onChange(line.copy(description = it)) }, label = { Text("Beschreibung") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
            if (categories.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(attributeSummary.ifBlank { "Keine Merkmale gewählt" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    TextButton(onClick = { showAttributeEditor = !showAttributeEditor }) { Text(if (showAttributeEditor) "Fertig" else "Merkmale") }
                }
                if (showAttributeEditor) {
                    AttributeValuesEditor(categories = categories, optionsByCategory = optionsByCategory, values = line.attributeValues, onValuesChange = { onChange(line.copy(attributeValues = it)) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = line.quantity, onValueChange = { onChange(line.copy(quantity = it)) }, label = { Text("Menge") },
                    isError = line.quantity.isNotBlank() && Amounts.parse(line.quantity) == null,
                    supportingText = Amounts.recognisedHint(line.quantity, asEuro = false)?.let { { Text(it) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f)
                )
                OutlinedTextField(value = line.unit, onValueChange = { onChange(line.copy(unit = it)) }, label = { Text("Einheit") }, modifier = Modifier.weight(1f))
            }
            OutlinedTextField(
                value = line.unitPriceNet, onValueChange = { onChange(line.copy(unitPriceNet = it)) }, label = { Text("Preis je Einheit (€)") },
                isError = line.unitPriceNet.isNotBlank() && Amounts.parse(line.unitPriceNet) == null,
                supportingText = Amounts.recognisedHint(line.unitPriceNet, asEuro = true)?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth()
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                SelectField(
                    label = "Steuersatz", options = TaxRateType.values().toList(), selected = line.taxRateType,
                    optionLabel = { it.label }, onSelect = { onChange(line.copy(taxRateType = it)) }, modifier = Modifier.weight(1f)
                )
                val net = Amounts.parseOrZero(line.quantity) * Amounts.parseOrZero(line.unitPriceNet)
                Text(eurFmtOrder.format(net), fontWeight = FontWeight.Bold)
                IconButton(onClick = onRemove) { Icon(Icons.Filled.Delete, contentDescription = "Position entfernen") }
            }
        }
    }
}
