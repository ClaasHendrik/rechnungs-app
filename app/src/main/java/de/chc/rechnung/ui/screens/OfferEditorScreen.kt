package de.chc.rechnung.ui.screens

import androidx.compose.foundation.layout.offset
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
fun OfferEditorScreen(offerId: Long, onDone: () -> Unit, onOpenInvoice: (Long) -> Unit, onOpenOffer: (Long) -> Unit, onOpenProject: (Long) -> Unit = {}) {
    val app = rechnungApp()
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var loaded by retain { mutableStateOf(false) }
    var savedId by retain(offerId) { mutableLongStateOf(offerId) }
    var current by retain { mutableStateOf<Offer?>(null) }

    var customerId by retain { mutableStateOf<Long?>(null) }
    var offerDate by retain { mutableStateOf(LocalDate.now()) }
    var validUntil by retain { mutableStateOf(LocalDate.now()) }
    var introText by retain { mutableStateOf("") }
    var closingText by retain { mutableStateOf("") }
    var notes by retain { mutableStateOf("") }
    var deliveryAddressEnabled by retain { mutableStateOf(false) }
    var deliveryName by retain { mutableStateOf("") }
    var deliveryStreet by retain { mutableStateOf("") }
    var deliveryHouseNumber by retain { mutableStateOf("") }
    var deliveryPostalCode by retain { mutableStateOf("") }
    var deliveryCity by retain { mutableStateOf("") }
    var deliveryPostalConfirmed by retain { mutableStateOf("") }
    val lines = retain { mutableStateListOf<EditableOrderLine>() }
    var showDeleteDialog by retain { mutableStateOf(false) }
    var showFinalizeDialog by retain { mutableStateOf(false) }
    var showProductPicker by retain { mutableStateOf(false) }
    var showQuickCustomer by retain { mutableStateOf(false) }

    val customers by app.database.customerDao().observeAll().collectAsState(initial = emptyList())
    val products by app.database.productDao().observeAll().collectAsState(initial = emptyList())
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

    suspend fun reload(id: Long) {
        savedId = id
        app.offerRepository.getOfferWithLineItems(id)?.let { apply(it.offer, it.lineItems) }
    }

    val draftLoaded = retain { booleanArrayOf(false) }
    LaunchedEffect(offerId) {
        if (draftLoaded[0]) return@LaunchedEffect // 721: kept draft – do not reload over it
        if (offerId != 0L) reload(offerId)
        else apply(app.offerRepository.newDraft(customerId = 0L), emptyList())
        loaded = true
        draftLoaded[0] = true
    }

    val locked = current?.isDraft == false
    val totals = remember(lines.toList(), businessSettings.isKleinunternehmer) {
        TaxCalculator.calculateInvoiceTotals(lines.map { it.toInvoiceLineItemShape() }, businessSettings.isKleinunternehmer, 0)
    }

    suspend fun persist(): Long? {
        val cust = customerId ?: return null
        val offer = (current ?: Offer(customerId = cust)).copy(
            id = savedId, customerId = cust, offerDate = offerDate, validUntil = validUntil,
            introText = introText, closingText = closingText, notes = notes,
            deliveryAddressEnabled = deliveryAddressEnabled, deliveryName = deliveryName,
            deliveryStreet = deliveryStreet, deliveryHouseNumber = deliveryHouseNumber,
            deliveryPostalCode = deliveryPostalCode, deliveryCity = deliveryCity,
            deliveryPostalConfirmed = de.chc.rechnung.ui.components.PostalCheck.toStore("Deutschland", deliveryPostalCode, deliveryCity, deliveryPostalConfirmed)
        )
        return app.offerRepository.saveDraft(offer, lines.mapIndexed { i, l -> l.toOfferLineItem(i) }).also { savedId = it }
    }

    fun toast(text: String) = android.widget.Toast.makeText(context, text, android.widget.Toast.LENGTH_SHORT).show()

    /** Renders the stored offer; a draft is saved first so the PDF shows what is on screen. */
    suspend fun renderOffer(): Pair<OfferRenderData, android.graphics.pdf.PdfDocument>? {
        if (!locked) persist() ?: return null
        val data = OfferRenderDataLoader.load(app, savedId) ?: return null
        return data to OfferPdfRenderer.render(data)
    }

    de.chc.rechnung.ui.input.OnShortcut(de.chc.rechnung.ui.input.Shortcut.SAVE, enabled = loaded && !locked) {
        scope.launch {
            val ok = persist() != null
            toast(if (ok) "Angebot gespeichert" else "Bitte zuerst einen Kunden wählen")
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val customerName = customers.find { it.id == customerId }?.name
                    Text((current?.offerNumber ?: if (savedId == 0L) "Neues Angebot" else "Angebotsentwurf") + (customerName?.let { " · $it" } ?: ""), maxLines = 1)
                },
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } }
            )
        }
    ) { padding ->
        if (!loaded) return@Scaffold
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {

            current?.let { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Text("Status:", style = MaterialTheme.typography.bodyLarge); OfferStatusChip(it.status, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)) } }

            CustomerPicker(customers, customerId, enabled = !locked, onCreateNew = { showQuickCustomer = true }) { customerId = it }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DatePickerField("Angebotsdatum", offerDate, enabled = !locked, modifier = Modifier.weight(1f)) { offerDate = it }
                DatePickerField("Gültig bis", validUntil, enabled = !locked, modifier = Modifier.weight(1f)) { validUntil = it }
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
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Positionen", fontWeight = FontWeight.Bold)
                if (!locked) {
                    Row {
                        if (products.isNotEmpty()) {
                            TextButton(onClick = { showProductPicker = true }) { Icon(Icons.Filled.Add, contentDescription = null); Spacer(Modifier.width(4.dp)); Text("Aus Katalog") }
                        }
                        TextButton(onClick = { lines.add(EditableOrderLine()) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 12.dp, end = 0.dp, top = 8.dp, bottom = 8.dp)) { Icon(Icons.Filled.Add, contentDescription = null); Spacer(Modifier.width(4.dp)); Text("Frei") }
                    }
                }
            }
            lines.forEachIndexed { index, line ->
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
                        line = line, categories = categories, optionsByCategory = optionsByCategory,
                        onChange = { lines[index] = it }, onRemove = { lines.removeAt(index) }
                    )
                }
            }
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
                OutlinedButton(
                    onClick = { scope.launch { if (persist() != null) onDone() } },
                    enabled = customerId != null,
                    modifier = Modifier.actionButton()
                ) { de.chc.rechnung.ui.components.FitText("Entwurf speichern (noch keine Nummer)", fontWeight = FontWeight.Bold) }
                Button(
                    onClick = { showFinalizeDialog = true },
                    enabled = customerId != null && lines.isNotEmpty(),
                    modifier = Modifier.actionButton()
                ) { de.chc.rechnung.ui.components.FitText("Angebot abschließen", fontWeight = FontWeight.Bold) }
                if (savedId != 0L) {
                    TextButton(
                        onClick = { showDeleteDialog = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) { Icon(Icons.Filled.Delete, contentDescription = null); Spacer(Modifier.width(6.dp)); Text("Entwurf löschen") }
                }
            } else {
                val offer = current!!
                val status = offer.status
                if (offer.invoiceId != null) {
                    Button(onClick = { onOpenInvoice(offer.invoiceId!!) }, modifier = Modifier.actionButton()) { de.chc.rechnung.ui.components.FitText("Rechnungsentwurf öffnen", fontWeight = FontWeight.Bold) }
                    Text("Aus diesem Angebot wurde ein Rechnungsentwurf erstellt. Änderungen am Angebot werden nicht übernommen.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                } else {
                    if (status != OfferStatus.ABGELEHNT) {
                        Button(
                            onClick = { scope.launch { val invoiceId = app.offerRepository.convertToInvoice(savedId); reload(savedId); withContext(Dispatchers.Main) { onOpenInvoice(invoiceId) } } },
                            modifier = Modifier.actionButton()
                        ) { de.chc.rechnung.ui.components.FitText("In Rechnung umwandeln", fontWeight = FontWeight.Bold) }
                    }
                    if (offer.acceptedAt == null && offer.rejectedAt == null) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { scope.launch { app.offerRepository.markAccepted(savedId); reload(savedId) } }, modifier = Modifier.weight(1f)) { Text("Angenommen") }
                            OutlinedButton(onClick = { scope.launch { app.offerRepository.markRejected(savedId); reload(savedId) } }, modifier = Modifier.weight(1f)) { Text("Abgelehnt") }
                        }
                    } else {
                        TextButton(onClick = { scope.launch { app.offerRepository.reopen(savedId); reload(savedId) } }, modifier = Modifier.actionButton()) {
                            Text("Entscheidung zurücknehmen (${offer.acceptedAt?.let { "angenommen am " + it.format(offerEditorDateFmt) } ?: "abgelehnt am " + offer.rejectedAt!!.format(offerEditorDateFmt)})")
                        }
                    }
                }
            }

            // 736: hours for this offer are recorded in "Zeiten & Projekte" – the project takes customer and address from here.
            if (de.chc.rechnung.Modules.zeiten && locked && current?.status != OfferStatus.ABGELEHNT) {
                var projectId by remember(savedId) { mutableStateOf<Long?>(null) }
                LaunchedEffect(savedId) { projectId = de.chc.rechnung.zeiten.ZeitenSource.projectForOffer(app, savedId)?.id }
                OutlinedButton(
                    onClick = { scope.launch { val pid = projectId ?: de.chc.rechnung.zeiten.Zeiten.projectFromOffer(app, savedId); withContext(Dispatchers.Main) { onOpenProject(pid) } } },
                    modifier = Modifier.actionButton()
                ) { de.chc.rechnung.ui.components.FitText(if (projectId != null) "Projekt öffnen (Zeiten)" else "Zeiten erfassen – Projekt anlegen") }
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
                            val (data, _) = renderOffer() ?: return@launch
                            InvoicePrinting.print(context, data.fileBaseName, InvoiceTemplate(name = "Angebot", mode = TemplateMode.FORM_LAYOUT)) {
                                OfferPdfRenderer.render(data)
                            }
                        }
                    }, modifier = Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)) { de.chc.rechnung.ui.components.FitText("Drucken") }
                    OutlinedButton(onClick = {
                        scope.launch {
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
                    }, modifier = Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)) { de.chc.rechnung.ui.components.FitText("Teilen") }
                    OutlinedButton(onClick = {
                        scope.launch {
                            val (data, document) = renderOffer() ?: return@launch
                            runCatching { InvoicePrinting.saveToDownloads(context, data.fileBaseName, document) }
                                .onSuccess { toast("Als PDF im Downloads-Ordner gespeichert: ${data.fileBaseName}.pdf") }
                                .onFailure { toast("Speichern fehlgeschlagen: ${it.message}") }
                        }
                    }, modifier = Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)) { de.chc.rechnung.ui.components.FitText("PDF speichern") }
                }
            }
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

    if (showFinalizeDialog) {
        AlertDialog(
            onDismissRequest = { showFinalizeDialog = false },
            title = { Text("Angebot abschließen?") },
            text = { Text("Das Angebot erhält seine Nummer (AN-…) und kann danach nicht mehr geändert werden. Das Angebotsdatum wird auf heute gesetzt, „Gültig bis“ behält seinen Abstand.") },
            confirmButton = {
                TextButton(onClick = {
                    showFinalizeDialog = false
                    scope.launch {
                        val id = persist() ?: return@launch
                        val problem = runCatching { app.offerRepository.finalize(id) }.exceptionOrNull()?.message
                        if (problem != null) android.widget.Toast.makeText(context, problem, android.widget.Toast.LENGTH_LONG).show()
                        reload(id)
                    }
                }) { Text("Abschließen") }
            },
            dismissButton = { TextButton(onClick = { showFinalizeDialog = false }) { Text("Abbrechen") } }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Entwurf löschen?") },
            text = { Text("Der Angebotsentwurf wird endgültig gelöscht.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        scope.launch { app.offerRepository.deleteDraft(savedId); onDone() }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Löschen") }
            },
            dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text("Abbrechen") } }
        )
    }
}
