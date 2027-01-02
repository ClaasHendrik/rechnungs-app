package de.chc.rechnung.ui.screens

import de.chc.rechnung.ui.components.NewPosition
import de.chc.rechnung.ui.components.PositionsHeader
import de.chc.rechnung.ui.components.rememberPositionPlace
import de.chc.rechnung.ui.components.QuantityField
import de.chc.rechnung.ui.components.AttributeSummaryRow
import de.chc.rechnung.ui.components.counted
import de.chc.rechnung.ui.components.removeWithUndo
import androidx.compose.foundation.layout.offset
import de.chc.rechnung.ui.components.DatePickerField
import de.chc.rechnung.ui.components.actionButton
import de.chc.rechnung.ui.components.halfWidth
import de.chc.rechnung.ui.components.retain
import de.chc.rechnung.ui.components.valuesOf
import de.chc.rechnung.domain.FormEdit
import de.chc.rechnung.domain.InvoiceParts
import de.chc.rechnung.domain.InvoiceRecord
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.components.AlertDialog
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.IconButton
import de.chc.rechnung.ui.components.FilterChip
import de.chc.rechnung.ui.components.Switch

import androidx.compose.foundation.clickable
import de.chc.rechnung.ui.components.OutlinedTextField
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Visibility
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
import de.chc.rechnung.ui.components.SelectAction
import de.chc.rechnung.ui.components.SelectField
import de.chc.rechnung.domain.TaxCalculator
import de.chc.rechnung.domain.firstDue
import de.chc.rechnung.ui.components.AttributeValuesEditor
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

private val eurFmt = NumberFormat.getCurrencyInstance(Locale.GERMANY)
private val uiKeyCounter = AtomicLong(System.currentTimeMillis() * 1000) // 744: never repeats keys of lines restored from a slot

/** Discount steps offered on the invoice-level discount picker: 0, 5, 10, …, 50. */
private val discountSteps = (0..50 step 5).toList()

/** Whether a line's price field represents the net amount (as stored) or a target gross/customer-facing amount that net gets back-calculated from. UI-only — [InvoiceLineItem] always stores net. */
private enum class PriceEntryMode { NET, GROSS }

private data class EditableLine(
    val uiKey: Long = uiKeyCounter.incrementAndGet(),
    val description: String = "",
    val quantity: String = "1",
    val unit: String = "Stück",
    /** Always the net price, kept in sync with [grossPriceText] when [priceEntryMode] is GROSS — this is the single source of truth that gets saved. */
    val unitPriceNet: String = "0,00",
    val priceEntryMode: PriceEntryMode = PriceEntryMode.NET,
    /** Only shown/edited when [priceEntryMode] is GROSS; recomputed from [unitPriceNet] whenever the mode is switched to GROSS or the tax rate changes. */
    val grossPriceText: String = "0,00",
    val taxRateType: TaxRateType = TaxRateType.STANDARD,
    /** {categoryId -> AttributeValue}, copied from the chosen product when this line was added. Empty for a free-form line. */
    val attributeValues: Map<Long, AttributeValue> = emptyMap(),
    val sourceProductId: Long? = null
) : java.io.Serializable {
    fun toLineItem(invoiceId: Long, position: Int) = InvoiceLineItem(
        invoiceId = invoiceId,
        position = position,
        description = description,
        quantity = Amounts.parseOrZero(quantity),
        unit = unit,
        unitPriceNet = Amounts.parseOrZero(unitPriceNet),
        taxRateType = taxRateType,
        attributeValuesJson = AttributeJson.encode(attributeValues),
        sourceProductId = sourceProductId
    )

    companion object {
        fun fromProduct(product: Product): EditableLine = EditableLine(
            description = product.name,
            quantity = "1",
            unit = product.unit,
            unitPriceNet = String.format(Locale.GERMANY, "%.2f", product.defaultUnitPriceNet),
            taxRateType = product.defaultTaxRate,
            attributeValues = AttributeJson.decode(product.attributeValuesJson),
            sourceProductId = product.id
        )
    }
}

/** A stored unit price as text: 2 decimals, or up to 4 when the price came from a gross entry (0.7.1). */
internal fun formatUnitPrice(value: Double): String {
    val four = String.format(Locale.GERMANY, "%.4f", value)
    return if (four.endsWith("00")) four.dropLast(2) else four.trimEnd('0')
}

/**
 * 770: the net price behind a typed gross price. A number that cannot be right ([Amounts.isAbsurdInput]) stays as typed,
 * also as the net price: the form then says so and does not store it as 0.
 */
internal fun netTextFromGross(grossText: String, rate: TaxRateType, kleinunternehmer: Boolean): String =
    if (Amounts.isAbsurdInput(grossText)) grossText
    else formatUnitPrice(TaxCalculator.unitNetFromGross(BigDecimal.valueOf(Amounts.parseOrZero(grossText)), rate, kleinunternehmer).toDouble())

/** The gross price for a net price; a number that cannot be right stays as typed (see [netTextFromGross]). */
internal fun grossTextFromNet(netText: String, rate: TaxRateType, kleinunternehmer: Boolean): String =
    if (Amounts.isAbsurdInput(netText)) netText
    else String.format(Locale.GERMANY, "%.2f", TaxCalculator.grossFromNet(BigDecimal.valueOf(Amounts.parseOrZero(netText)), rate, kleinunternehmer))

/** What a number field says under a number that cannot be right; null for everything else. */
internal fun absurdHint(text: String, what: String): String? = if (Amounts.isAbsurdInput(text)) Amounts.absurdMessage(what) else null

/** The first quantity or net price of the positions that cannot be right, as the user reads it; null when all can be stored. */
internal fun positionsProblem(quantityAndPrice: List<Pair<String, String>>): String? =
    quantityAndPrice.withIndex().firstNotNullOfOrNull { (i, l) ->
        absurdHint(l.first, "Die Menge in Position ${i + 1}") ?: absurdHint(l.second, "Der Preis in Position ${i + 1}")
    }

/** The line switched to gross entry, its gross price derived from the stored net price (0.7.1 default). */
private fun EditableLine.asGrossEntry(kleinunternehmer: Boolean): EditableLine {
    if (kleinunternehmer) return this
    return copy(priceEntryMode = PriceEntryMode.GROSS, grossPriceText = grossTextFromNet(unitPriceNet, taxRateType, false))
}

private fun InvoiceLineItem.toEditable() = EditableLine(
    description = description,
    quantity = formatQty(quantity),
    unit = unit,
    unitPriceNet = formatUnitPrice(unitPriceNet),
    taxRateType = taxRateType,
    attributeValues = AttributeJson.decode(attributeValuesJson),
    sourceProductId = sourceProductId
)

/** Short confirmation; posted to the main thread (coroutines may resume elsewhere). */
internal fun toastOnMain(context: android.content.Context, text: String, long: Boolean = false) {
    val length = if (long) android.widget.Toast.LENGTH_LONG else android.widget.Toast.LENGTH_SHORT
    android.os.Handler(android.os.Looper.getMainLooper()).post { android.widget.Toast.makeText(context, text, length).show() }
}

private fun formatQty(q: Double): String = if (q == q.toLong().toDouble()) q.toLong().toString() else q.toString().replace(".", ",")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceEditorScreen(invoiceId: Long, onDone: () -> Unit, onPreview: (Long) -> Unit, onOpenSettings: () -> Unit = {}) {
    val app = rechnungApp()
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var loaded by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.loaded") { mutableStateOf(false) }
    // Id of the stored draft: starts as [invoiceId] (0 = new) and is updated by the
    // first save, so saving a new invoice twice never creates a second draft.
    var savedId by retain(invoiceId, id = "InvoiceEditorScreen.InvoiceEditorScreen.savedId") { mutableLongStateOf(invoiceId) }

    var status by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.status") { mutableStateOf(InvoiceStatus.DRAFT) }
    var invoiceNumber by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.invoiceNumber") { mutableStateOf<String?>(null) }
    var customerId by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.customerId") { mutableStateOf<Long?>(null) }
    var templateId by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.templateId") { mutableStateOf<Long?>(null) }
    var invoiceDate by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.invoiceDate") { mutableStateOf(LocalDate.now()) }
    var performanceDate by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.performanceDate") { mutableStateOf(LocalDate.now()) }
    // The stored draft has no date of supply; [performanceDate] shows the date of the invoice until it is saved.
    var supplyOpen by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.supplyOpen") { mutableStateOf(false) }
    // 730: Leistungszeitraum (end date) and the recurring invoice a draft came from.
    var performanceEndDate by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.performanceEndDate") { mutableStateOf<LocalDate?>(null) }
    var recurringId by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.recurringId") { mutableStateOf<Long?>(null) }
    // 734: due date from a recurring plan's rule (kept on finalize) and „Endpreise (brutto)“ for this invoice.
    var fixedDueDate by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.fixedDueDate") { mutableStateOf(false) }
    var endPrices by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.endPrices") { mutableStateOf(false) }
    var defaultTermsDays by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.defaultTermsDays") { mutableIntStateOf(14) }
    var firstDueDate by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.firstDueDate") { mutableStateOf(LocalDate.now().plusDays(14)) }
    var firstDueTouched by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.firstDueTouched") { mutableStateOf(false) }
    var paymentType by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.paymentType") { mutableStateOf(PaymentType.TRANSFER) }
    var paymentTerms by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.paymentTerms") { mutableStateOf(de.chc.rechnung.data.PaymentTerms.DAYS) }
    var installmentCount by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.installmentCount") { mutableIntStateOf(1) }
    var installmentInterval by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.installmentInterval") { mutableStateOf(InstallmentInterval.MONTHLY) }
    var discountPercent by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.discountPercent") { mutableIntStateOf(0) }
    var taxRelevant by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.taxRelevant") { mutableStateOf(true) }
    var taxRelevantTouched by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.taxRelevantTouched") { mutableStateOf(false) }
    var deliveryAddressEnabled by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.deliveryAddressEnabled") { mutableStateOf(false) }
    var deliveryName by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.deliveryName") { mutableStateOf("") }
    var deliveryStreet by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.deliveryStreet") { mutableStateOf("") }
    var deliveryHouseNumber by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.deliveryHouseNumber") { mutableStateOf("") }
    var deliveryPostalCode by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.deliveryPostalCode") { mutableStateOf("") }
    var deliveryCity by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.deliveryCity") { mutableStateOf("") }
    var deliveryPostalConfirmed by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.deliveryPostalConfirmed") { mutableStateOf("") }
    var notes by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.notes") { mutableStateOf("") }
    // 731 (D4): own intro text for this invoice; null = the default text from the settings.
    var introText by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.introText") { mutableStateOf<String?>(null) }
    var kleinunternehmerAtIssue by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.kleinunternehmerAtIssue") { mutableStateOf(true) }
    val lines = retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.lines") { mutableStateListOf<EditableLine>() }
    // 732: Abschlags-/Schlussrechnung; deductions are app-made lines, shown read-only and kept apart from [lines].
    var invoiceKind by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.invoiceKind") { mutableStateOf(de.chc.rechnung.data.InvoiceKind.NORMAL) }
    var advanceGroupId by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.advanceGroupId") { mutableStateOf<Long?>(null) }
    var advanceLabel by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.advanceLabel") { mutableStateOf("") }
    var partialNo by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.partialNo") { mutableStateOf<Int?>(null) }
    val deductions = retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.deductions") { mutableStateListOf<InvoiceLineItem>() }
    var deductionsCombined by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.deductionsCombined") { mutableStateOf(false) }
    var showFinalizeDialog by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.showFinalizeDialog") { mutableStateOf(false) }
    var freeLimitInfo by remember { mutableStateOf(false) } // 747: free version note (not retained: transient)
    var showDeleteDialog by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.showDeleteDialog") { mutableStateOf(false) }
    var showProductPicker by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.showProductPicker") { mutableStateOf(false) }
    val newPosition = remember { NewPosition() }
    var showQuickCustomer by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.showQuickCustomer") { mutableStateOf(false) }

    val customers by app.database.customerDao().observeAll().collectAsState(initial = emptyList())
    val templates by app.database.invoiceTemplateDao().observeAll().collectAsState(initial = emptyList())
    val allProducts by app.database.productDao().observeAll().collectAsState(initial = emptyList())
    // Einkauf A2: purchase-only articles never appear in the item picker.
    val products = remember(allProducts) { allProducts.filter { it.productUse.isSold } }
    val categories by app.database.attributeCategoryDao().observeAll().collectAsState(initial = emptyList())
    val optionsByCategory by androidx.compose.runtime.remember(app.database) { app.database.attributeOptionDao().observeAll().map { list -> list.groupBy { it.categoryId } } }
        .collectAsState(initial = emptyMap())
    val businessSettings by app.settingsRepository.settingsFlow.collectAsState(initial = BusinessSettings())

    // 773: only what differs from what the form started with is saved (see FormChanges.kt).
    val changes = de.chc.rechnung.ui.components.rememberFormChanges("InvoiceEditorScreen.InvoiceEditorScreen")
    fun values(i: Invoice, items: List<InvoiceLineItem>): Map<String, String> = InvoiceParts.all(false).valuesOf(InvoiceRecord(i, items))

    fun apply(invoice: Invoice, items: List<InvoiceLineItem>, st: BusinessSettings) {
        status = invoice.status
        invoiceNumber = invoice.invoiceNumber
        customerId = invoice.customerId
        templateId = invoice.templateId
        invoiceDate = invoice.invoiceDate
        performanceDate = invoice.performanceDate ?: invoice.invoiceDate
        supplyOpen = invoice.performanceDate == null
        performanceEndDate = invoice.performanceEndDate
        recurringId = invoice.recurringId
        fixedDueDate = invoice.fixedDueDate
        endPrices = items.any { it.grossPricing }
        firstDueDate = invoice.firstDue()
        firstDueTouched = true
        paymentType = invoice.paymentType
        paymentTerms = invoice.paymentTerms
        installmentCount = invoice.installmentCount
        installmentInterval = invoice.installmentInterval
        discountPercent = invoice.discountPercent
        taxRelevant = invoice.taxRelevant
        taxRelevantTouched = true
        deliveryAddressEnabled = invoice.deliveryAddressEnabled
        deliveryName = invoice.deliveryName
        deliveryStreet = invoice.deliveryStreet
        deliveryHouseNumber = invoice.deliveryHouseNumber
        deliveryPostalCode = invoice.deliveryPostalCode
        deliveryCity = invoice.deliveryCity
        deliveryPostalConfirmed = invoice.deliveryPostalConfirmed
        notes = invoice.notes
        introText = invoice.introText
        kleinunternehmerAtIssue = invoice.kleinunternehmerAtIssue
        invoiceKind = invoice.invoiceKind
        advanceGroupId = invoice.advanceGroupId
        advanceLabel = invoice.advanceLabel
        partialNo = invoice.partialNo
        deductionsCombined = invoice.deductionsCombined
        deductions.clear()
        deductions.addAll(items.filter { it.deductsInvoiceId != null })
        lines.clear()
        lines.addAll(items.filter { it.deductsInvoiceId == null }.map { it.toEditable().let { l -> if (st.pricesIncludeVat) l.asGrossEntry(st.isKleinunternehmer) else l } })
    }

    /** What the form holds, as it is stored; null without customer or layout. */
    fun asDraft(smallBusiness: Boolean = businessSettings.isKleinunternehmer): Pair<Invoice, List<InvoiceLineItem>>? {
        val cust = customerId ?: return null
        val templ = templateId ?: return null
        val endPriced = endPrices && !smallBusiness && invoiceKind == de.chc.rechnung.data.InvoiceKind.NORMAL
        val invoice = Invoice(
            id = savedId, customerId = cust, templateId = templ, invoiceDate = invoiceDate,
            performanceDate = performanceDate,
            performanceEndDate = performanceEndDate?.takeIf { it.isAfter(performanceDate) },
            recurringId = recurringId,
            // Kept in step with the explicit due date for anything that still reads the day count.
            paymentTermsDays = java.time.temporal.ChronoUnit.DAYS.between(invoiceDate, firstDueDate).toInt().coerceAtLeast(0),
            status = InvoiceStatus.DRAFT,
            paymentType = paymentType, paymentTerms = paymentTerms,
            installmentCount = if (paymentTerms == de.chc.rechnung.data.PaymentTerms.DAYS) installmentCount else 1,
            installmentInterval = installmentInterval,
            firstDueDate = if (paymentTerms == de.chc.rechnung.data.PaymentTerms.DAYS) firstDueDate else invoiceDate,
            kleinunternehmerAtIssue = smallBusiness, discountPercent = discountPercent,
            taxRelevant = taxRelevant,
            deliveryAddressEnabled = deliveryAddressEnabled,
            deliveryName = deliveryName, deliveryStreet = deliveryStreet, deliveryHouseNumber = deliveryHouseNumber,
            deliveryPostalCode = deliveryPostalCode, deliveryCity = deliveryCity,
            deliveryPostalConfirmed = de.chc.rechnung.ui.components.PostalCheck.toStore("Deutschland", deliveryPostalCode, deliveryCity, deliveryPostalConfirmed),
            notes = notes,
            introText = introText?.takeIf { it.isNotBlank() },
            invoiceKind = invoiceKind,
            advanceGroupId = advanceGroupId,
            advanceLabel = advanceLabel.trim(),
            deductionsCombined = deductionsCombined,
            fixedDueDate = fixedDueDate
        )
        val items = lines.mapIndexed { i, l -> l.toLineItem(0, i).copy(grossPricing = endPriced) } +
            (if (invoiceKind == de.chc.rechnung.data.InvoiceKind.FINAL) deductions.mapIndexed { i, d -> d.copy(id = 0, invoiceId = 0, position = lines.size + i) } else emptyList())
        return invoice to items
    }

    fun show(invoice: Invoice, items: List<InvoiceLineItem>, st: BusinessSettings) {
        apply(invoice, items, st)
        val stored = values(invoice, items)
        val shown = asDraft(st.isKleinunternehmer)?.let { (i, l) -> values(i, l) }.orEmpty()
        changes.begin(stored, shown, asRead = InvoiceParts.LINES)
    }

    val draftLoaded = retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.draftLoaded") { booleanArrayOf(false) }
    LaunchedEffect(invoiceId) {
        if (draftLoaded[0]) return@LaunchedEffect // 721: kept draft – do not reload over it
        if (invoiceId != 0L) {
            app.invoiceRepository.getInvoiceWithLineItems(invoiceId)?.let { (invoice, items) -> show(invoice, items, app.settingsRepository.settingsFlow.first()) }
        } else {
            val settings = app.settingsRepository.settingsFlow.first()
            defaultTermsDays = settings.defaultPaymentTermsDays
            paymentTerms = settings.defaultPaymentTerms
            if (paymentTerms.isCash) paymentType = PaymentType.CASH
            firstDueDate = if (paymentTerms == de.chc.rechnung.data.PaymentTerms.DAYS) invoiceDate.plusDays(settings.defaultPaymentTermsDays.toLong()) else invoiceDate
            kleinunternehmerAtIssue = settings.isKleinunternehmer
            endPrices = settings.endPrices
            templateId = app.database.invoiceTemplateDao().getDefault()?.id
                ?: app.database.invoiceTemplateDao().observeAll().first().firstOrNull()?.id
        }
        loaded = true
        draftLoaded[0] = true
    }
    // 744 (rule 3): unfinished input is kept on disk once it differs from what was loaded; saving ends that.
    de.chc.rechnung.ui.components.DraftBaseline(loaded)
    val discardUnfinished = de.chc.rechnung.ui.components.rememberDraftDiscard()

    val isEditable = status == InvoiceStatus.DRAFT

    val effectiveKleinunternehmer = if (isEditable) businessSettings.isKleinunternehmer else kleinunternehmerAtIssue
    // 734 (D6): not for partial/final invoices (their deductions are net amounts) and not without VAT.
    val grossPricingNow = endPrices && !effectiveKleinunternehmer && invoiceKind == de.chc.rechnung.data.InvoiceKind.NORMAL
    val totals = remember(lines.toList(), deductions.toList(), effectiveKleinunternehmer, discountPercent, grossPricingNow) {
        TaxCalculator.calculateInvoiceTotals(lines.map { it.toLineItem(0, 0).copy(grossPricing = grossPricingNow) } + deductions, effectiveKleinunternehmer, discountPercent)
    }

    /** 770: says which number cannot be right (true then); such a number is never stored as 0. */
    fun absurdNumber(): Boolean {
        val problem = positionsProblem(lines.map { it.quantity to it.unitPriceNet }) ?: return false
        toastOnMain(context, problem, long = true)
        return true
    }

    // Why nothing was saved, when the invoice is gone or issued.
    var messageGone by retain(id = "InvoiceEditorScreen.InvoiceEditorScreen.messageGone") { mutableStateOf<String?>(null) }
    // One „Abschließen“ at a time. It ends even if the phone is turned meanwhile; then the page that is there shows the invoice.
    val issue = de.chc.rechnung.ui.components.rememberOneSave<Long>("InvoiceEditorScreen.InvoiceEditorScreen",
        onSaved = { showFinalizeDialog = false; onPreview(it) }, onError = {
            if (it is de.chc.rechnung.domain.InvoiceRepository.NotChanged) { showFinalizeDialog = false; messageGone = it.message }
            else toastOnMain(context, "Das hat nicht geklappt. Bitte versuchen Sie es noch einmal.")
        })

    // The last save brought something from elsewhere that the user has not seen yet.
    var unseen by remember { mutableStateOf(false) }
    suspend fun persistDraft(): Long? {
        val (invoice, items) = asDraft() ?: return null
        if (absurdNumber()) return null
        val id = app.invoiceRepository.saveDraft(invoice, items, issue.key, FormEdit(changes.start, changes.answers, businessSettings.isKleinunternehmer))
        savedId = id; supplyOpen = false; discardUnfinished()
        unseen = false
        app.invoiceRepository.getInvoiceWithLineItems(id)?.takeIf { it.invoice.status == InvoiceStatus.DRAFT }?.let { r ->
            val storedItems = r.lineItems.sortedBy { it.position }
            val was = values(invoice, items)
            unseen = changes.saved(was, values(r.invoice, storedItems), asDraft()?.let { (i, l) -> values(i, l) } == was) { show(r.invoice, storedItems, businessSettings) }
        }
        return id
    }

    /** The issued invoice may be shown instead of the form, and the user is told. False when input would be lost: then the window says so and the page stays. */
    suspend fun showsAsIssued(id: Long): Boolean {
        if (asDraft()?.let { (invoice, items) -> app.invoiceRepository.differsFromIssued(id, invoice, items, supplyOpen) } == true) {
            showFinalizeDialog = false; messageGone = de.chc.rechnung.domain.InvoiceRepository.FinishedMeanwhile().message
            return false
        }
        toastOnMain(context, "Diese Rechnung ist schon abgeschlossen. Sie sehen sie jetzt so, wie sie abgeschlossen wurde.", long = true)
        return true
    }

    /** Issued from elsewhere since this page was opened: nothing is written any more, the invoice opens as it is, or [showsAsIssued] says why not. */
    suspend fun openedAsIssued(id: Long): Boolean {
        if (id == 0L || !app.invoiceRepository.isIssued(id)) return false
        if (showsAsIssued(id)) { discardUnfinished(); onPreview(id) }
        return true
    }

    /** [persistDraft] for everything but „Abschließen“; null when nothing was saved, or the invoice is issued and opens now. */
    lateinit var saveAfterAnswer: () -> Unit
    suspend fun saveChanges(): Long? {
        if (openedAsIssued(savedId)) return null
        val id = try { persistDraft() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
            if (e is de.chc.rechnung.domain.InvoiceRepository.NotChanged) messageGone = e.message
            else if (e is de.chc.rechnung.ui.components.NeedsAnswer) changes.ask(e) { saveAfterAnswer() }
            else if (!openedAsIssued(savedId)) toastOnMain(context, "Das hat nicht geklappt. Bitte versuchen Sie es noch einmal.")
            return null
        } ?: return null
        return id.takeIf { !openedAsIssued(it) }
    }
    // Only this save, also after „Abschließen“: the user sees the result before anything final.
    saveAfterAnswer = { scope.launch { if (saveChanges() != null) toastOnMain(context, de.chc.rechnung.ui.components.FormChanges.savedText("Änderungen gespeichert", unseen), long = unseen) } }

    // 744: a new invoice needs no save – its input is kept automatically; a stored one („Zum Prüfen“) saves changes.
    de.chc.rechnung.ui.input.OnShortcut(de.chc.rechnung.ui.input.Shortcut.SAVE, enabled = loaded && isEditable && savedId != 0L) {
        scope.launch {
            if (saveChanges() != null) toastOnMain(context, de.chc.rechnung.ui.components.FormChanges.savedText("Änderungen gespeichert", unseen), long = unseen)
            else if (customerId == null || templateId == null) toastOnMain(context, "Bitte zuerst Kunde und Layout wählen")
        }
    }
    de.chc.rechnung.ui.input.OnShortcut(de.chc.rechnung.ui.input.Shortcut.PRINT, enabled = loaded) {
        scope.launch {
            val id = if (isEditable) saveChanges() else savedId
            if (id != null && id != 0L) onPreview(id)
        }
    }

    val snackbar = remember { androidx.compose.material3.SnackbarHostState() }
    // A message from before must not offer to change a document that has just been fixed.
    LaunchedEffect(status != InvoiceStatus.DRAFT) { if (status != InvoiceStatus.DRAFT) snackbar.currentSnackbarData?.dismiss() }
    Scaffold(
        snackbarHost = { androidx.compose.material3.SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    // Drafts show the customer in the title, so it stays visible while scrolling to the positions.
                    val customerName = customers.find { it.id == customerId }?.name
                    Text(invoiceNumber ?: (if (savedId == 0L) "Neue Rechnung" else "Zum Prüfen") + (customerName?.let { " · $it" } ?: ""), maxLines = 1)
                },
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } },
                actions = {
                    if (savedId != 0L) {
                        de.chc.rechnung.ui.components.TopBarAction(Icons.Filled.Visibility, "Vorschau", { onPreview(savedId) })
                    }
                }
            )
        }
    ) { padding ->
        if (!loaded) return@Scaffold
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {

            if (!isEditable) {
                Card {
                    Text(
                        "Diese Rechnung wurde am ${invoiceDate.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy"))} abgeschlossen und trägt die endgültige Nummer $invoiceNumber. Abgeschlossene Rechnungen können aus Nachvollziehbarkeitsgründen nicht mehr bearbeitet werden.",
                        Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            CustomerPicker(customers, customerId, enabled = isEditable, onCreateNew = { showQuickCustomer = true }) { id ->
                customerId = id
            }
            TemplatePicker(templates, templateId, enabled = isEditable) { templateId = it }
            if (businessSettings.advanceInvoices || invoiceKind != de.chc.rechnung.data.InvoiceKind.NORMAL) AdvanceSection(
                customerId = customerId, ownId = savedId, editable = isEditable, kind = invoiceKind, groupId = advanceGroupId,
                label = advanceLabel, partialNo = partialNo,
                combined = deductionsCombined, onCombined = { deductionsCombined = it },
                onKind = { k ->
                    invoiceKind = k
                    if (k == de.chc.rechnung.data.InvoiceKind.NORMAL) { advanceGroupId = null; advanceLabel = "" }
                    if (k != de.chc.rechnung.data.InvoiceKind.FINAL) deductions.clear()
                    if (k == de.chc.rechnung.data.InvoiceKind.FINAL) advanceGroupId = null
                },
                onGroup = { gid, lbl -> advanceGroupId = gid; advanceLabel = lbl; deductions.clear() },
                onLabel = { advanceLabel = it },
                onDeduct = { deductions.clear(); deductions.addAll(it) },
                onOfferLines = { items ->
                    val before = lines.size
                    lines.addAll(items.map { it.toEditable().let { l -> if (businessSettings.pricesIncludeVat) l.asGrossEntry(businessSettings.isKleinunternehmer) else l } })
                    lines.getOrNull(before)?.let { newPosition.added(it.uiKey, NewPosition.Cursor.NONE) }
                }
            )

            de.chc.rechnung.ui.components.FieldPair {
                DatePickerField("Rechnungsdatum", invoiceDate, isEditable, Modifier.fillMaxWidth()) {
                    invoiceDate = it
                    // Until the due date was set by hand, it moves along with the invoice date.
                    if (!firstDueTouched) firstDueDate = it.plusDays(defaultTermsDays.toLong())
                }
                DatePickerField(
                    (if (invoiceKind == de.chc.rechnung.data.InvoiceKind.PARTIAL) "Voraussichtl. " else "") + (if (performanceEndDate != null) "Leistung von" else "Leistungsdatum"),
                    performanceDate, isEditable, Modifier.fillMaxWidth()) { performanceDate = it }
            }
            // 730: a Leistungszeitraum (e.g. a month of cleaning) instead of a single day.
            val endDate = performanceEndDate
            if (endDate != null) {
                de.chc.rechnung.ui.components.FieldPair(centered = true) {
                    DatePickerField("Leistung bis", endDate, isEditable, Modifier.fillMaxWidth()) { performanceEndDate = it }
                    if (isEditable) TextButton(onClick = { performanceEndDate = null }, modifier = Modifier.fillMaxWidth()) { Text("Nur ein Tag") }
                    else Spacer(Modifier.fillMaxWidth())
                }
                if (isEditable && !endDate.isAfter(performanceDate)) Text(
                    "„Leistung bis“ muss nach „Leistung von“ liegen – sonst gilt nur der eine Tag.",
                    style = MaterialTheme.typography.bodySmall, color = de.chc.rechnung.ui.theme.AppColors.current.danger
                )
            } else if (isEditable) {
                TextButton(onClick = { performanceEndDate = performanceDate.withDayOfMonth(performanceDate.lengthOfMonth()).let { if (it.isAfter(performanceDate)) it else performanceDate.plusDays(1) } }) {
                    Text("Zeitraum statt Tag angeben")
                }
            }
            if (isEditable && !de.chc.rechnung.ui.components.LocalScreenshotMode.current) {
                Text(
                    "Beim Abschließen wird das Rechnungsdatum auf den Tag des Abschlusses gesetzt – so passen Rechnungsnummer (Jahr) und Datum immer zusammen.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            PaymentPlanSection(
                enabled = isEditable,
                paymentTerms = paymentTerms,
                onPaymentTerms = { t ->
                    paymentTerms = t
                    if (t.isCash) paymentType = PaymentType.CASH
                    if (t == de.chc.rechnung.data.PaymentTerms.DAYS && !firstDueTouched) firstDueDate = invoiceDate.plusDays(defaultTermsDays.toLong())
                },
                firstDueDate = firstDueDate,
                onFirstDueDate = { firstDueDate = it; firstDueTouched = true },
                paymentType = paymentType,
                onPaymentType = { paymentType = it },
                installmentCount = installmentCount,
                onInstallmentCount = { installmentCount = it },
                interval = installmentInterval,
                onInterval = { installmentInterval = it },
                grossTotal = totals.grossTotal
            )
            DiscountPicker(discountPercent, enabled = isEditable) { discountPercent = it }

            de.chc.rechnung.ui.components.AlignedCard {
                Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Abweichende Lieferadresse")
                        Switch(checked = deliveryAddressEnabled, enabled = isEditable, onCheckedChange = { deliveryAddressEnabled = it })
                    }
                    if (deliveryAddressEnabled) {
                        Text(
                            "Standardmäßig wird an die Kundenadresse geliefert. Hier kann stattdessen eine abweichende Lieferadresse für diese eine Rechnung hinterlegt werden.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedTextField(
                            value = deliveryName, onValueChange = { deliveryName = it },
                            label = { Text("Name (Lieferadresse)") }, enabled = isEditable, modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = deliveryStreet, onValueChange = { deliveryStreet = it },
                                label = { Text("Straße") }, enabled = isEditable, modifier = Modifier.weight(2f)
                            )
                            OutlinedTextField(
                                value = deliveryHouseNumber, onValueChange = { deliveryHouseNumber = it },
                                label = { Text("Hausnr.") }, enabled = isEditable, modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = deliveryPostalCode, onValueChange = { deliveryPostalCode = it },
                                label = { Text("PLZ") }, enabled = isEditable, modifier = Modifier.weight(1f),
                                isError = de.chc.rechnung.domain.Validation.postalCode(deliveryPostalCode, "Deutschland") != null,
                                supportingText = de.chc.rechnung.domain.Validation.postalCode(deliveryPostalCode, "Deutschland")?.let { { Text(it) } },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), selectAllOnFocus = false
                            )
                            OutlinedTextField(
                                value = deliveryCity, onValueChange = { deliveryCity = it },
                                label = { Text("Ort") }, enabled = isEditable, modifier = Modifier.weight(2f),
                                selectAllOnFocus = de.chc.rechnung.ui.components.PostalCheck.selectCityOnFocus("Deutschland", deliveryPostalCode, deliveryCity)
                            )
                        }
                        // 722: PLZ ↔ Ort check, as in every address form (delivery addresses are German addresses here).
                        de.chc.rechnung.ui.components.PostalCityHint(
                            country = "Deutschland", postalCode = deliveryPostalCode, city = deliveryCity, confirmed = deliveryPostalConfirmed,
                            onCity = { deliveryCity = it }, onConfirmed = { deliveryPostalConfirmed = it }, enabled = isEditable
                        )
                    }
                }
            }

            // 0.7.1: "Steuerlich relevant" is no longer offered (Steven's test round). Only an invoice
            // that still carries the old "off" setting shows the switch, so it can be turned back on.
            if (!taxRelevant) Card {
                Row(
                    Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Steuerlich relevant")
                        Text(
                            "Aus, wenn dieser Umsatz nicht in die Steuererklärung gehört (z. B. bestimmte Kunden/Vereinbarungen) — bitte mit dem Steuerberater abstimmen.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(
                        checked = taxRelevant,
                        enabled = isEditable,
                        onCheckedChange = { taxRelevant = it; taxRelevantTouched = true }
                    )
                }
            }

            HorizontalDivider()
            PositionsHeader(
                canAdd = isEditable, hasCatalog = products.isNotEmpty(), onFromCatalog = { showProductPicker = true },
                onFree = {
                    lines.add(EditableLine().let { if (businessSettings.pricesIncludeVat) it.asGrossEntry(businessSettings.isKleinunternehmer) else it })
                    newPosition.added(lines.last().uiKey, NewPosition.Cursor.DESCRIPTION)
                }
            )

            if (effectiveKleinunternehmer) {
                Text(
                    "Kleinunternehmer (§ 19 UStG): Auf dieser Rechnung wird keine Umsatzsteuer berechnet. Preise ohne Umsatzsteuer eingeben.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary
                )
            }

            lines.forEachIndexed { index, line -> key(line.uiKey) {
                LineItemEditor(
                    line = line,
                    enabled = isEditable,
                    kleinunternehmer = effectiveKleinunternehmer,
                    categories = categories,
                    optionsByCategory = optionsByCategory,
                    newPosition = newPosition,
                    onChange = { lines[index] = it },
                    onRemove = { scope.launch { snackbar.removeWithUndo(lines, index, canUndo = { status == InvoiceStatus.DRAFT }) } }
                )
            } }

            if (deductions.isNotEmpty()) DeductionList(deductions)
            HorizontalDivider()
            TotalsSummary(totals, effectiveKleinunternehmer)

            IntroTextField(introText, businessSettings.introText, isEditable) { introText = it }

            OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notizen (intern, nicht gedruckt)") }, modifier = Modifier.fillMaxWidth(), enabled = isEditable, minLines = 2)

            if (isEditable) {
                Spacer(Modifier.height(8.dp))
                // 744 (rule 3): a new invoice is kept automatically until it is finished – no draft button. An invoice
                // the app prepared („Zum Prüfen“, stored without a number) can save changes for later.
                if (savedId == 0L) {
                    Text(
                        "Ihre Eingaben werden automatisch gemerkt – auch wenn Sie die Seite verlassen. Eine Nummer bekommt die Rechnung erst beim Abschließen.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                if (saveChanges() != null) toastOnMain(context, de.chc.rechnung.ui.components.FormChanges.savedText("Änderungen gespeichert", unseen), long = unseen)
                                else if (customerId == null || templateId == null) toastOnMain(context, "Bitte zuerst Kunde und Layout wählen")
                            }
                        },
                        enabled = customerId != null && templateId != null,
                        modifier = Modifier.actionButton()
                    ) { de.chc.rechnung.ui.components.FitText("Änderungen speichern (noch keine Nummer)") }
                }

                // 768 (Claas): when § 14 items are still missing the button looks greyed out, but stays tappable – it
                // opens the list of what is missing with the way to the company data (and back here afterwards).
                val stillMissing = remember(businessSettings, customerId, customers) {
                    de.chc.rechnung.domain.InvoiceMandatory.items(businessSettings, customers.find { it.id == customerId }).filter { !it.ok }
                }
                Button(
                    onClick = { if (!absurdNumber()) showFinalizeDialog = true },
                    enabled = customerId != null && templateId != null && lines.isNotEmpty(),
                    colors = if (stillMissing.isEmpty()) ButtonDefaults.buttonColors() else ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                    modifier = Modifier.actionButton()
                ) { de.chc.rechnung.ui.components.FitText("Rechnung abschließen (Nummer vergeben)", fontWeight = FontWeight.Bold) }
                if (stillMissing.isNotEmpty() && customerId != null) Text(
                    "Zum Abschließen fehlt noch: " + stillMissing.joinToString(", ") { it.field }.trimEnd('.') + ". Tippen zeigt, wo Sie es ergänzen.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                TextButton(
                    onClick = { showDeleteDialog = true },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth()
                ) { Icon(Icons.Filled.Delete, contentDescription = null); Spacer(Modifier.width(6.dp)); Text(if (savedId != 0L) "Rechnung löschen" else "Eingaben verwerfen") }
            }
            de.chc.rechnung.ui.components.UndoSpace(snackbar)
        }
    }

    changes.Question()
    messageGone?.let { de.chc.rechnung.ui.components.NotSavedDialog(it) { messageGone = null } }

    if (showDeleteDialog) {
        de.chc.rechnung.ui.components.LoudConfirmDialog(
            title = if (savedId != 0L) "Rechnung löschen?" else "Eingaben verwerfen?",
            confirmLabel = if (savedId != 0L) "Rechnung löschen" else "Eingaben verwerfen",
            onConfirm = {
                showDeleteDialog = false
                scope.launch {
                    if (openedAsIssued(savedId)) return@launch
                    if (savedId != 0L) app.invoiceRepository.getInvoiceWithLineItems(savedId)?.invoice?.let { app.invoiceRepository.deleteDraft(it) }
                    discardUnfinished()
                    onDone()
                }
            },
            onDismiss = { showDeleteDialog = false }
        ) {
            de.chc.rechnung.ui.components.CannotBeUndone()
            Text(
                if (savedId != 0L) "Die Rechnung wird gelöscht. Sie hat noch keine Nummer, es entsteht also keine Lücke."
                else "Alles, was Sie hier eingegeben haben, wird gelöscht."
            )
        }
    }

    if (showFinalizeDialog) {
        val customer = customers.find { it.id == customerId }
        var nextNumber by remember { mutableStateOf(businessSettings.previewNextInvoiceNumber()) }
        // D15: the customer number is required before finalizing; if it is missing, it is asked for right here.
        val needsNumber = customer != null && customer.customerNumber.isNullOrBlank()
        var numberText by remember { mutableStateOf("") }
        var numberError by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(Unit) {
            nextNumber = app.invoiceRepository.previewNextNumber()
            if (needsNumber) numberText = de.chc.rechnung.domain.CustomerNumbers.nextFree(app.database)
        }
        // 0.9.5: § 14 mandatory content, presented in the style chosen in the test area – never overridable.
        val finalizeChecks = remember(businessSettings, customer) {
            de.chc.rechnung.domain.InvoiceMandatory.items(businessSettings, customer).map {
                de.chc.rechnung.ui.checks.FieldCheck(it.id, it.field, it.message, de.chc.rechnung.ui.checks.Weight.MUST, it.ok)
            }
        }
        val finalizeState = de.chc.rechnung.ui.checks.rememberFormChecks("Rechnung abschließen")
        de.chc.rechnung.ui.checks.LeaveTracker(finalizeState) { finalizeChecks }
        AlertDialog(
            onDismissRequest = { if (!issue.running) showFinalizeDialog = false },
            title = { Text("Rechnung abschließen?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    de.chc.rechnung.ui.checks.ChecklistCard(finalizeState, finalizeChecks, "die Rechnung", onOverride = {})
                    Text(
                        "Bitte prüfen Sie Empfänger, Positionen und Beträge.\n\n" +
                            "Die Rechnung erhält die Nummer $nextNumber und das Rechnungsdatum " +
                            "${LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy"))} (heute). " +
                            "Danach kann sie nicht mehr geändert werden – Korrekturen nur per Storno."
                    )
                    // 727 (review M9, § 14 Abs. 4 Nr. 6 UStG): the date of supply is shown for an explicit check – it is
                    // often not today (delivery last week, invoice today).
                    val df = java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")
                    val periodEnd = performanceEndDate?.takeIf { it.isAfter(performanceDate) }
                    Text(
                        (if (periodEnd != null) "Leistungszeitraum: ${performanceDate.format(df)} – ${periodEnd.format(df)}"
                        else "Leistungsdatum: ${performanceDate.format(df)}" + (if (performanceDate == LocalDate.now()) " (heute)" else "")) +
                            " – stimmt das? Sonst bitte oben ändern.",
                        fontWeight = FontWeight.Bold
                    )
                    if (needsNumber) {
                        Text("${customer?.name} hat noch keine Kundennummer. Sie wird jetzt beim Kunden gespeichert:", fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = numberText, onValueChange = { numberText = it.filter { c -> c.isDigit() }; numberError = null },
                            label = { Text("Kundennummer") },
                            isError = numberError != null,
                            supportingText = { Text(numberError ?: "Vorschlag: nächste freie Nummer") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    // 724 (tester): the missing items were listed twice (problems line + "Noch offen"); keep only the
                    // red "Noch offen" line, and offer the way to where own business data is entered.
                    if (finalizeChecks.any { !it.ok }) de.chc.rechnung.ui.checks.MissingCounter(finalizeState, finalizeChecks)
                    if (finalizeChecks.any { !it.ok && it.id in setOf("ownName", "ownAddress", "ownTaxId") }) {
                        OutlinedButton(onClick = { showFinalizeDialog = false; onOpenSettings() }) { Text("Zu den Firmendaten") }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = !issue.running, onClick = { finalizeState.attemptSave(issue.scope, finalizeChecks) {
                    issue.run finalizeRun@{
                        // Issued already from elsewhere: nothing is written any more, the invoice opens as it is.
                        if (savedId != 0L && app.invoiceRepository.isIssued(savedId)) return@finalizeRun savedId.takeIf { showsAsIssued(it) }
                        if (needsNumber && customer != null) {
                            val problem = if (numberText.isBlank()) "Bitte eine Kundennummer eintragen"
                                else de.chc.rechnung.domain.CustomerNumbers.problem(app.database, numberText, customer.id)
                            if (problem != null) { numberError = problem; return@finalizeRun null }
                            app.database.customerDao().upsert(customer.copy(customerNumber = numberText.trim()))
                        }
                        val id = try { persistDraft() } catch (e: de.chc.rechnung.ui.components.NeedsAnswer) {
                            showFinalizeDialog = false; changes.ask(e) { saveAfterAnswer() }; return@finalizeRun null
                        }
                        if (id != null && app.invoiceRepository.isIssued(id)) return@finalizeRun id.takeIf { showsAsIssued(it) }
                        // 773: never with content the user has not seen.
                        if (id != null && unseen) {
                            showFinalizeDialog = false; toastOnMain(context, de.chc.rechnung.ui.components.FormChanges.LOOK_FIRST, long = true); return@finalizeRun null
                        }
                        // 747 (module session, Claas 17.12.): free version – the draft stays saved; only finalising waits.
                        if (id != null && customer != null && !de.chc.rechnung.domain.Kostenlos.rechnungMoeglich(app, customer.id)) {
                            showFinalizeDialog = false; freeLimitInfo = true; return@finalizeRun null
                        }
                        if (id != null) {
                            // M3 (pre-launch audit): finalize() refuses when a § 14 Abs. 4 UStG
                            // mandatory field is missing - show that reason instead of a silent crash.
                            val problem = runCatching { app.invoiceRepository.finalize(id) }.exceptionOrNull()?.let { de.chc.rechnung.ui.components.ownReason(it) ?: "Die Rechnung konnte nicht abgeschlossen werden. Bitte versuchen Sie es noch einmal." }
                            if (problem != null) { toastOnMain(context, problem); return@finalizeRun null }
                            // Backups run daily in the background (Mehr → Datensicherung).
                        }
                        id
                    }
                } }) { Text("Abschließen") }
            },
            dismissButton = { TextButton(enabled = !issue.running, onClick = { showFinalizeDialog = false }) { Text("Abbrechen") } }
        )
    }

    // 747 (module session): calm note when the free version's invoices for this customer are used up.
    if (freeLimitInfo) AlertDialog(
        onDismissRequest = { freeLimitInfo = false },
        title = { Text("Kostenloses Kontor") },
        text = { Text(de.chc.rechnung.domain.Kostenlos.RECHNUNGEN_TEXT) },
        confirmButton = { TextButton(onClick = { freeLimitInfo = false }) { Text("Zurück zur Rechnung") } }
    )

    if (showQuickCustomer) {
        QuickCustomerDialog(
            onDismiss = { showQuickCustomer = false },
            onCreated = { newId, newTaxRelevant ->
                showQuickCustomer = false
                customerId = newId
            }
        )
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
                            modifier = Modifier.clickable {
                                lines.add(EditableLine.fromProduct(product).let { if (businessSettings.pricesIncludeVat) it.asGrossEntry(businessSettings.isKleinunternehmer) else it })
                                newPosition.added(lines.last().uiKey, NewPosition.Cursor.AMOUNT)
                                showProductPicker = false
                            }
                        )
                        HorizontalDivider()
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showProductPicker = false }) { Text("Abbrechen") } }
        )
    }
}

@Composable
internal fun CustomerPicker(
    customers: List<Customer>,
    selectedId: Long?,
    enabled: Boolean,
    onCreateNew: (() -> Unit)? = null,
    onSelect: (Long) -> Unit
) {
    // 0.9.5: draft customers (incomplete, "Als Entwurf speichern") cannot be chosen.
    val drafts = customers.count { it.isDraft && it.id != selectedId }
    SelectField(
        label = "Kunde",
        // 761 (Einkauf A1): supplier-only contacts are not offered as customers (an already chosen one stays visible).
        options = customers.filter { (!it.isDraft && it.contactRole.isCustomer) || it.id == selectedId },
        selected = customers.find { it.id == selectedId },
        optionLabel = { it.name },
        optionDescription = { c -> listOfNotNull(c.customerNumber?.let { "Nr. $it" }, "${c.postalCode} ${c.city}".trim().ifBlank { null }).joinToString(" · ") },
        onSelect = { onSelect(it.id) },
        enabled = enabled,
        placeholder = "Kunde auswählen",
        action = onCreateNew?.let { SelectAction("+ Neuer Kunde", it) },
        emptyText = "Noch keine Kunden angelegt",
        supportingText = if (drafts > 0) "${counted(drafts, "Kunde", "Kunden")} unvollständig, noch nicht wählbar – erst unter „Kunden“ vervollständigen." else null,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun TemplatePicker(templates: List<InvoiceTemplate>, selectedId: Long?, enabled: Boolean, onSelect: (Long) -> Unit) {
    val selected = templates.find { it.id == selectedId }
    SelectField(
        label = "Vordruck / Layout",
        options = templates,
        selected = selected,
        optionLabel = { it.name },
        optionDescription = { de.chc.rechnung.domain.DefaultTemplates.description(it) },
        onSelect = { onSelect(it.id) },
        enabled = enabled,
        placeholder = "Layout auswählen",
        emptyText = "Noch kein Layout angelegt",
        supportingText = selected?.let { de.chc.rechnung.domain.DefaultTemplates.description(it) },
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun DiscountPicker(selected: Int, enabled: Boolean, onSelect: (Int) -> Unit) {
    SelectField(
        label = "Rabatt (auf die gesamte Rechnung)",
        options = discountSteps,
        selected = selected,
        optionLabel = { if (it == 0) "Kein Rabatt" else "$it %" },
        onSelect = onSelect,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth()
    )
}

private val installmentChoices = (1..24).toList()

/**
 * Payment terms of the invoice as a whole: first due date (the single
 * payment, or the first rate), payment type, and optionally a number of
 * equal installments with their spacing — previewed with amount and date
 * per rate, exactly as they will be printed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaymentPlanSection(
    enabled: Boolean,
    paymentTerms: de.chc.rechnung.data.PaymentTerms,
    onPaymentTerms: (de.chc.rechnung.data.PaymentTerms) -> Unit,
    firstDueDate: LocalDate,
    onFirstDueDate: (LocalDate) -> Unit,
    paymentType: PaymentType,
    onPaymentType: (PaymentType) -> Unit,
    installmentCount: Int,
    onInstallmentCount: (Int) -> Unit,
    interval: InstallmentInterval,
    onInterval: (InstallmentInterval) -> Unit,
    grossTotal: BigDecimal
) {
    de.chc.rechnung.ui.components.AlignedCard {
        Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Zahlung", fontWeight = FontWeight.Bold)
            SelectField(
                label = "Zahlungsziel",
                options = de.chc.rechnung.data.PaymentTerms.values().toList(),
                selected = paymentTerms,
                optionLabel = { it.label },
                onSelect = onPaymentTerms,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth()
            )
            when (paymentTerms) {
                de.chc.rechnung.data.PaymentTerms.IMMEDIATE -> Text("Auf der Rechnung: „Zahlbar sofort ohne Abzug.“", style = MaterialTheme.typography.bodySmall)
                de.chc.rechnung.data.PaymentTerms.ON_RECEIPT -> Text("Auf der Rechnung: „Zahlbar nach Erhalt der Rechnung ohne Abzug.“", style = MaterialTheme.typography.bodySmall)
                de.chc.rechnung.data.PaymentTerms.CASH_DUE -> Text("Auf der Rechnung: „Zahlbar bar bei Lieferung.“ Die Rechnung bleibt offen, bis Sie auf ihrer Seite „… bar erhalten“ antippen.", style = MaterialTheme.typography.bodySmall)
                de.chc.rechnung.data.PaymentTerms.CASH_ON_DELIVERY -> Text("Auf der Rechnung: „Betrag bar erhalten.“ Beim Abschließen wird die Zahlung automatisch eingetragen.", style = MaterialTheme.typography.bodySmall)
                de.chc.rechnung.data.PaymentTerms.DAYS -> Unit
            }
            if (paymentTerms == de.chc.rechnung.data.PaymentTerms.DAYS) de.chc.rechnung.ui.components.FieldPair {
                DatePickerField("Erste Fälligkeit", firstDueDate, enabled, Modifier.fillMaxWidth(), onFirstDueDate)
                SelectField(
                    label = "Anzahl Raten",
                    options = installmentChoices,
                    selected = installmentCount,
                    optionLabel = { n -> if (n == 1) "Einmalig" else "$n Raten" },
                    onSelect = onInstallmentCount,
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            de.chc.rechnung.ui.components.SmallLabel("Zahlungsart")
            de.chc.rechnung.ui.components.ChoiceRow(PaymentType.values().toList(), paymentType, { it.label }, onPaymentType, enabled = enabled)
            if (installmentCount > 1 && paymentTerms == de.chc.rechnung.data.PaymentTerms.DAYS) {
                Text("Abstand der Raten", style = MaterialTheme.typography.labelMedium)
                de.chc.rechnung.ui.components.ChoiceRow(InstallmentInterval.values().toList(), interval, { it.label }, onInterval, enabled = enabled)
                val schedule = remember(grossTotal, installmentCount, interval, firstDueDate) {
                    de.chc.rechnung.domain.InstallmentPlan.schedule(grossTotal, installmentCount, interval, firstDueDate)
                }
                val dateFmt = java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")
                HorizontalDivider()
                schedule.forEach { inst ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${inst.number}. Rate · fällig ${inst.dueDate.format(dateFmt)}", style = MaterialTheme.typography.bodySmall)
                        Text(eurFmt.format(inst.amount), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    }
                }
                if (grossTotal.signum() == 0) {
                    Text("Beträge erscheinen, sobald Positionen eingetragen sind.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}


private const val SERVICE_TIP_KEY = "tip_service_line_seen"

/**
 * "Als Artikel speichern" (0.7, F4): a free line (no [EditableLine.sourceProductId])
 * can be saved into the product catalog without changing the invoice itself —
 * the line stays a free line, unlinked, exactly as it was. Works on a draft
 * being edited; the line's current, possibly-still-being-typed values are
 * what gets saved (spec §4.4: "Alles ist aus der Rechnungszeile übernommen").
 */
@Composable
private fun SaveLineAsProductAction(line: EditableLine, onSaved: () -> Unit) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    var showDialog by remember { mutableStateOf(false) }
    var name by remember(showDialog) { mutableStateOf(line.description) }
    var unitText by remember(showDialog) { mutableStateOf(line.unit) }
    var priceText by remember(showDialog) { mutableStateOf(line.unitPriceNet) }
    var confirmOverwrite by remember(showDialog) { mutableStateOf(false) }

    suspend fun insert() {
        val unit = app.database.unitDao().resolveOrCreate(unitText.trim())
        app.database.productDao().upsert(
            Product(
                name = name.trim(), unit = unit.label, unitId = unit.id,
                defaultUnitPriceNet = Amounts.parseOrZero(priceText), defaultTaxRate = line.taxRateType,
                attributeValuesJson = AttributeJson.encode(line.attributeValues)
            )
        )
        showDialog = false
        onSaved()
    }

    TextButton(onClick = { showDialog = true }) { Text("Als Artikel speichern") }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("Als Artikel speichern") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (confirmOverwrite) {
                        Text("Einen Artikel mit diesem Namen gibt es schon.", color = MaterialTheme.colorScheme.error)
                    } else {
                        Text(
                            "Die Position steht danach im Katalog und lässt sich bei der nächsten Rechnung mit zwei Tipps einfügen.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Bezeichnung") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = unitText, onValueChange = { unitText = it }, label = { Text("Einheit") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(
                            value = priceText, onValueChange = { priceText = it }, label = { Text("Preis netto (€)") },
                            isError = Amounts.isAbsurdInput(priceText),
                            supportingText = absurdHint(priceText, "Der Preis")?.let { { Text(it) } },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            "Alles ist aus der Rechnungszeile übernommen. Die Rechnung selbst bleibt unverändert.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        if (!confirmOverwrite) {
                            val exists = app.database.productDao().observeAll().first()
                                .any { it.name.equals(name.trim(), ignoreCase = true) && it.unit.equals(unitText.trim(), ignoreCase = true) }
                            if (exists) confirmOverwrite = true else insert()
                        } else insert()
                    }
                }, enabled = name.isNotBlank() && unitText.isNotBlank() && !Amounts.isAbsurdInput(priceText)) {
                    Text(if (confirmOverwrite) "Trotzdem speichern" else "In Katalog speichern")
                }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text("Abbrechen") } }
        )
    }
}

@Composable
private fun LineItemEditor(
    line: EditableLine,
    enabled: Boolean,
    kleinunternehmer: Boolean,
    categories: List<AttributeCategory>,
    optionsByCategory: Map<Long, List<AttributeOption>>,
    newPosition: NewPosition,
    onChange: (EditableLine) -> Unit,
    onRemove: () -> Unit
) {
    var showAttributeEditor by remember { mutableStateOf(false) }
    val attributeSummary = remember(line.attributeValues, categories, optionsByCategory) {
        AttributeFormatter.compactSummary(line.attributeValues, categories, optionsByCategory)
    }
    var savedAsProduct by remember(line.uiKey) { mutableStateOf(false) }

    val place = rememberPositionPlace(line.uiKey, newPosition)
    de.chc.rechnung.ui.components.AlignedCard(place.card) {
        Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = line.description, onValueChange = { onChange(line.copy(description = it)) },
                label = { Text("Beschreibung") }, enabled = enabled, maxLines = 3, modifier = place.description.fillMaxWidth()
            )
            if (line.sourceProductId == null && line.description.isNotBlank() && !savedAsProduct) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("FREIE POSITION", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    SaveLineAsProductAction(line = line, onSaved = { savedAsProduct = true })
                }
                // 0.8.1 (Claas): services belong in the catalogue like goods. One-time tip, "Verstanden" hides it for good.
                if (enabled && de.chc.rechnung.domain.PriceHints.looksLikeService(line.description)) {
                    val tipApp = rechnungApp()
                    val tipScope = rememberCoroutineScope()
                    val tipSeen by tipApp.settingsRepository.uiChoice(SERVICE_TIP_KEY, "").collectAsState(initial = "1")
                    if (tipSeen.isEmpty()) {
                        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.small) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "Tipp: Leistungen wie Lieferung oder Anfahrt gehören in den Katalog, genau wie Ihre Waren. " +
                                        "Mit „Als Artikel speichern“ legen Sie sie einmal an – beim nächsten Mal ist sie mit zwei Tipps und dem richtigen Preis da.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                TextButton(onClick = { tipScope.launch { tipApp.settingsRepository.setUiChoice(SERVICE_TIP_KEY, "1") } }) { Text("Verstanden") }
                            }
                        }
                    }
                }
            }
            if (categories.isNotEmpty()) {
                AttributeSummaryRow(attributeSummary, editing = showAttributeEditor, canEdit = enabled, onToggle = { showAttributeEditor = !showAttributeEditor })
                if (showAttributeEditor && enabled) {
                    AttributeValuesEditor(
                        categories = categories,
                        optionsByCategory = optionsByCategory,
                        values = line.attributeValues,
                        onValuesChange = { onChange(line.copy(attributeValues = it)) }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuantityField(line.quantity, { onChange(line.copy(quantity = it)) }, place.amount.weight(1f), enabled)
                OutlinedTextField(
                    value = line.unit, onValueChange = { onChange(line.copy(unit = it)) },
                    label = { Text("Einheit") }, enabled = enabled, modifier = Modifier.weight(1f)
                )
            }
            PriceEntryField(line = line, enabled = enabled, kleinunternehmer = kleinunternehmer, onChange = onChange)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (kleinunternehmer) {
                    // D35: under § 19 the line's rate does not matter — say so instead of offering rates.
                    Text(
                        "Keine Umsatzsteuer – Kleinunternehmer nach § 19 UStG",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    SelectField(
                        label = "Steuersatz",
                        options = TaxRateType.values().toList(),
                        selected = line.taxRateType,
                        optionLabel = { it.label },
                        onSelect = { rate ->
                            // In Brutto mode the customer-facing price should stay fixed when the
                            // rate changes — only the net/tax split behind it shifts.
                            val updated = if (line.priceEntryMode == PriceEntryMode.GROSS)
                                line.copy(taxRateType = rate, unitPriceNet = netTextFromGross(line.grossPriceText, rate, kleinunternehmer))
                            else line.copy(taxRateType = rate)
                            onChange(updated)
                        },
                        enabled = enabled,
                        modifier = Modifier.weight(1f)
                    )
                }
                val net = Amounts.parseOrZero(line.quantity) * Amounts.parseOrZero(line.unitPriceNet)
                Text(eurFmt.format(net), fontWeight = FontWeight.Bold)
                if (enabled) {
                    IconButton(onClick = onRemove, modifier = Modifier.offset(x = 12.dp)) { Icon(Icons.Filled.Delete, contentDescription = "Position entfernen") }
                }
            }
        }
    }
}

/**
 * Netto/Brutto toggle plus the matching price field. In Brutto mode the user
 * types the price the customer actually pays and [EditableLine.unitPriceNet]
 * — the value that actually gets saved — is kept in sync automatically by
 * backing the tax out of it, so the rest of the app never needs to know a
 * line was entered this way.
 */
@Composable
private fun PriceEntryField(line: EditableLine, enabled: Boolean, kleinunternehmer: Boolean, onChange: (EditableLine) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Under § 19 net and gross are the same — no toggle needed (D35).
        if (!kleinunternehmer) {
            Text("Preis eingeben als", style = MaterialTheme.typography.labelMedium)
            de.chc.rechnung.ui.components.ChoiceRow(listOf(PriceEntryMode.NET, PriceEntryMode.GROSS), line.priceEntryMode, { if (it == PriceEntryMode.NET) "Netto" else "Brutto" }, { m ->
                if (m == PriceEntryMode.NET) onChange(line.copy(priceEntryMode = PriceEntryMode.NET))
                else onChange(line.copy(priceEntryMode = PriceEntryMode.GROSS, grossPriceText = grossTextFromNet(line.unitPriceNet, line.taxRateType, kleinunternehmer)))
            }, enabled = enabled)
        }
        if (kleinunternehmer || line.priceEntryMode == PriceEntryMode.NET) {
            OutlinedTextField(
                value = line.unitPriceNet,
                onValueChange = { onChange(line.copy(unitPriceNet = it)) },
                label = { Text(if (kleinunternehmer) "Preis je Einheit (€) – ohne USt (§ 19 UStG)" else "Preis netto – zzgl. ${(line.taxRateType.rate * 100).toInt()} % USt") },
                enabled = enabled,
                isError = line.unitPriceNet.isNotBlank() && Amounts.parse(line.unitPriceNet) == null,
                supportingText = (absurdHint(line.unitPriceNet, "Der Preis") ?: Amounts.recognisedHint(line.unitPriceNet, asEuro = true))?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            OutlinedTextField(
                value = line.grossPriceText,
                onValueChange = { input ->
                    onChange(line.copy(grossPriceText = input, unitPriceNet = netTextFromGross(input, line.taxRateType, kleinunternehmer)))
                },
                label = { Text("Preis brutto – enthält ${(line.taxRateType.rate * 100).toInt()} % USt") },
                enabled = enabled,
                isError = Amounts.isAbsurdInput(line.unitPriceNet),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                supportingText = {
                    Text(absurdHint(line.unitPriceNet, "Der Preis") ?: "→ Netto: ${eurFmt.format(Amounts.parseOrZero(line.unitPriceNet))}")
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun TotalsSummary(totals: de.chc.rechnung.domain.InvoiceTotals, kleinunternehmer: Boolean) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
        if (totals.discountPercent > 0) {
            Text("Zwischensumme: ${eurFmt.format(totals.netSubtotalBeforeDiscount)}")
            Text("Rabatt (${totals.discountPercent}%): -${eurFmt.format(totals.discountAmount)}")
        }
        Text("Netto: ${eurFmt.format(totals.netSubtotal)}")
        if (!kleinunternehmer) {
            for ((rate, amount) in totals.taxByRate) {
                if (amount.signum() == 0 && rate == TaxRateType.ZERO) continue
                Text("${rate.label}: ${eurFmt.format(amount)}")
            }
        } else {
            Text("USt. (§19 UStG): 0,00 €")
        }
        Text("Gesamt: ${eurFmt.format(totals.grossTotal)}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
    }
}

/** 731 (D4): the intro text above the positions – the default from the settings, or this invoice's own. */
@Composable
private fun IntroTextField(value: String?, defaultText: String, editable: Boolean, onChange: (String?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            de.chc.rechnung.ui.components.Checkbox(
                checked = value != null, enabled = editable,
                onCheckedChange = { on -> onChange(if (on) defaultText else null) }
            )
            Text("Eigener Einleitungstext für diese Rechnung", Modifier.weight(1f))
        }
        if (value == null) Text(
            if (defaultText.isBlank()) "Kein Einleitungstext (Standard in den Einstellungen ist leer)." else "Standard: „$defaultText“",
            style = MaterialTheme.typography.bodySmall
        ) else {
            OutlinedTextField(
                value = value, onValueChange = { onChange(it) }, label = { Text("Einleitungstext") },
                modifier = Modifier.fillMaxWidth(), enabled = editable, minLines = 2
            )
            val open = de.chc.rechnung.domain.TextPlaceholders.unfilled(value)
            Text(
                if (open.isEmpty()) de.chc.rechnung.domain.TextPlaceholders.HELP
                else "Bitte noch ersetzen: ${open.joinToString(", ")}",
                style = MaterialTheme.typography.bodySmall,
                color = if (open.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else de.chc.rechnung.ui.theme.AppColors.current.danger
            )
        }
    }
}

/** 732: invoice kind (Rechnung / Abschlagsrechnung / Schlussrechnung) and the job it belongs to. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun AdvanceSection(
    customerId: Long?, ownId: Long, editable: Boolean, kind: de.chc.rechnung.data.InvoiceKind, groupId: Long?, label: String, partialNo: Int?,
    combined: Boolean, onCombined: (Boolean) -> Unit,
    onKind: (de.chc.rechnung.data.InvoiceKind) -> Unit, onGroup: (Long?, String) -> Unit, onLabel: (String) -> Unit,
    onDeduct: (List<InvoiceLineItem>) -> Unit, onOfferLines: (List<InvoiceLineItem>) -> Unit
) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    var jobs by remember { mutableStateOf<List<de.chc.rechnung.domain.AdvanceInvoices.Job>>(emptyList()) }
    var showOffer by remember { mutableStateOf(false) }
    var projectNames by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(customerId, kind) {
        jobs = customerId?.let { de.chc.rechnung.domain.AdvanceInvoices.jobsFor(app.database, it) }.orEmpty()
        // 758: open Zeiten projects of the customer, offered as the Vorhaben of a new Abschlagsrechnung.
        projectNames = if (kind == de.chc.rechnung.data.InvoiceKind.PARTIAL && customerId != null)
            de.chc.rechnung.zeiten.ZeitenSource.openProjectNames(app, customerId) else emptyList()
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Art der Rechnung", style = MaterialTheme.typography.labelLarge)
        // 759 (M #41): three in a row cut „Abschlagsrechnung“ on a phone – two per row there, the third wraps.
        androidx.compose.foundation.layout.BoxWithConstraints {
            de.chc.rechnung.ui.components.ChoiceRow(de.chc.rechnung.data.InvoiceKind.entries, kind, { it.label }, onKind, enabled = editable, maxPerRow = if (maxWidth < 480.dp) 2 else 3)
        }
        if (!editable) {
            if (kind != de.chc.rechnung.data.InvoiceKind.NORMAL && label.isNotBlank()) Text("Vorhaben: $label")
            return@Column
        }
        when (kind) {
            de.chc.rechnung.data.InvoiceKind.NORMAL -> Unit
            de.chc.rechnung.data.InvoiceKind.PARTIAL -> {
                // Jobs that already have an issued partial invoice and no final invoice yet.
                val open = jobs.filter { !it.settled && it.issued.isNotEmpty() && it.groupId != ownId }
                val current = open.firstOrNull { it.groupId == groupId }
                if (open.isNotEmpty()) SelectField(
                    label = "Vorhaben",
                    options = listOf<de.chc.rechnung.domain.AdvanceInvoices.Job?>(null) + open,
                    selected = current,
                    optionLabel = { it?.let { j -> "${j.label} (${j.issued.size} bisher)" } ?: "Neues Vorhaben" },
                    onSelect = { j -> onGroup(j?.groupId, j?.label ?: "") },
                    placeholder = "Neues Vorhaben",
                    modifier = Modifier.fillMaxWidth()
                )
                if (current == null) OutlinedTextField(
                    value = label, onValueChange = onLabel, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    label = { Text("Vorhaben (z. B. „Badsanierung Lindenweg 8“)") }
                )
                // 758 (Claas 18.12.): the customer's open projects as one-tap suggestions; the text stays editable.
                // Names already used by an open Vorhaben are left out (that one is picked above instead).
                val used = open.map { it.label.trim() }.toSet()
                val offered = projectNames.filter { it !in used && it != label.trim() }.take(3)
                if (current == null && offered.isNotEmpty()) {
                    Text("Aus Ihren Projekten:", style = MaterialTheme.typography.bodySmall)
                    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        offered.forEach { n -> OutlinedButton(onClick = { onLabel(n) }) { Text(n, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } }
                    }
                }
                Text(
                    "Wird beim Abschließen die ${partialNo ?: current?.nextNo ?: 1}. Abschlagsrechnung zu diesem Vorhaben. " +
                        "Betrag frei eintragen oder aus einem Angebot berechnen.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedButton(onClick = { showOffer = true }, enabled = customerId != null) { Text("Betrag aus Angebot berechnen …") }
            }
            de.chc.rechnung.data.InvoiceKind.FINAL -> {
                val candidates = jobs.filter { !it.settled && it.issued.any { i -> i.status == InvoiceStatus.FINALIZED } }
                val current = candidates.firstOrNull { it.groupId == groupId }
                if (candidates.isEmpty()) Text(
                    "Für diesen Kunden gibt es keine offene Abschlagsrechnung. Eine Schlussrechnung braucht mindestens eine abgeschlossene Abschlagsrechnung.",
                    color = de.chc.rechnung.ui.theme.AppColors.current.danger, style = MaterialTheme.typography.bodySmall
                ) else {
                    SelectField(
                        label = "Vorhaben, das abgeschlossen wird",
                        options = candidates, selected = current,
                        optionLabel = { j -> "${j.label} (${j.issued.count { it.status == InvoiceStatus.FINALIZED }} Abschläge)" },
                        onSelect = { j -> onGroup(j.groupId, j.label) },
                        placeholder = "Vorhaben wählen", modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "Tragen Sie unten die gesamte Leistung ein. Die Abschlagsrechnungen werden danach mit Nummer, Datum, " +
                            "Nettobetrag und Umsatzsteuer abgezogen.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text("Abschläge auf der Rechnung", style = MaterialTheme.typography.labelLarge)
                    de.chc.rechnung.ui.components.ChoiceRow(listOf(false, true), combined, { if (it) "Zusammengefasst" else "Einzeln" }, onCombined, maxPerRow = 2)
                    OutlinedButton(enabled = current != null, onClick = {
                        val job = current ?: return@OutlinedButton
                        scope.launch { onDeduct(de.chc.rechnung.domain.AdvanceInvoices.deductionLines(app.database, job, 0)) }
                    }) { Text("Abschläge abziehen") }
                }
            }
        }
    }
    if (showOffer && customerId != null) OfferPercentDialog(customerId, onDismiss = { showOffer = false }) { items -> showOffer = false; onOfferLines(items) }
}

@Composable
private fun OfferPercentDialog(customerId: Long, onDismiss: () -> Unit, onDone: (List<InvoiceLineItem>) -> Unit) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    var offers by remember { mutableStateOf<List<de.chc.rechnung.data.Offer>?>(null) }
    var offer by remember { mutableStateOf<de.chc.rechnung.data.Offer?>(null) }
    var percent by remember { mutableStateOf("30") }
    LaunchedEffect(customerId) { offers = de.chc.rechnung.domain.AdvanceInvoices.offersFor(app.database, customerId).also { offer = it.firstOrNull() } }
    val pct = percent.replace(',', '.').toBigDecimalOrNull()?.takeIf { it.signum() > 0 && it <= java.math.BigDecimal(100) }
    de.chc.rechnung.ui.components.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Betrag aus Angebot") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val list = offers
                when {
                    list == null -> CircularProgressIndicator()
                    list.isEmpty() -> Text("Für diesen Kunden gibt es kein abgeschlossenes Angebot.")
                    else -> {
                        SelectField(
                            label = "Angebot", options = list, selected = offer,
                            optionLabel = { "${it.offerNumber} vom ${it.offerDate.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy"))}" },
                            onSelect = { offer = it }, modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = percent, onValueChange = { percent = it }, label = { Text("Prozent der Angebotssumme") }, singleLine = true,
                            isError = pct == null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            de.chc.rechnung.ui.components.TextButton(enabled = offer != null && pct != null, onClick = {
                val o = offer ?: return@TextButton; val p = pct ?: return@TextButton
                scope.launch { onDone(de.chc.rechnung.domain.AdvanceInvoices.linesFromOffer(app.database, o.id, p)) }
            }) { Text("Übernehmen") }
        },
        dismissButton = { de.chc.rechnung.ui.components.TextButton(onClick = onDismiss) { Text("Abbrechen") } }
    )
}

/** 732: the deductions of a Schlussrechnung (made by the app, not editable). */
@Composable
private fun DeductionList(deductions: List<InvoiceLineItem>) {
    val eur = java.text.NumberFormat.getCurrencyInstance(java.util.Locale.GERMANY)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Abzüge", style = MaterialTheme.typography.titleSmall)
        deductions.forEach { d ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(d.description, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                Text(eur.format(d.unitPriceNet * d.quantity), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
