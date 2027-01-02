package de.chc.rechnung.print

import de.chc.rechnung.domain.termDays
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.InvoiceTemplate
import kotlinx.coroutines.flow.first
import java.io.ByteArrayOutputStream

/** Assembles everything needed to draw one stored invoice (used by the preview and the Steuerberater export). */
object InvoiceRenderDataLoader {

    suspend fun load(app: RechnungApp, invoiceId: Long): Pair<InvoiceTemplate, InvoiceRenderData>? {
        val withItems = app.invoiceRepository.getInvoiceWithLineItems(invoiceId) ?: return null
        val invoice = withItems.invoice
        val template = app.database.invoiceTemplateDao().getById(invoice.templateId) ?: return null
        // H1 (pre-launch audit): a finalized/cancelled invoice renders from its own frozen
        // snapshot, not a live read - so a later address correction or changed business
        // settings can't silently change how an already-issued invoice prints. Drafts (which
        // have no snapshot yet) and invoices finalized before this field existed fall back to
        // a live read, same as before.
        val isLocked = invoice.status != InvoiceStatus.DRAFT
        val snapshotCustomer = if (isLocked) invoice.customerSnapshotJson?.let {
            InvoiceSnapshots.decodeCustomer(it, invoice.customerId, invoice.customerNumber)
        } else null
        val snapshotIssuer = if (isLocked) invoice.issuerSnapshotJson?.let { InvoiceSnapshots.decodeIssuer(it) } else null
        val customer = snapshotCustomer ?: app.database.customerDao().getById(invoice.customerId) ?: return null
        val business = snapshotIssuer ?: app.settingsRepository.settingsFlow.first()
        // Finalized and cancelled invoices keep the setting they were issued with.
        val effectiveKleinunternehmer = if (invoice.status != InvoiceStatus.DRAFT) invoice.kleinunternehmerAtIssue else business.isKleinunternehmer
        val original = invoice.cancelsInvoiceId?.let { app.database.invoiceDao().getById(it) }
        val frozen = attributesFor(app, invoice)
        val categories = frozen.categories
        val optionsByCategory = frozen.optionsByCategory
        val data = InvoiceRenderData(
            invoiceNumberOrDraftLabel = invoice.invoiceNumber ?: "ENTWURF",
            invoiceDate = invoice.invoiceDate,
            performanceDate = invoice.performanceDate,
            performanceEndDate = invoice.performanceEndDate,
            introText = invoice.introText,
            kind = invoice.invoiceKind, partialNo = invoice.partialNo, advanceLabel = invoice.advanceLabel, deductionsCombined = invoice.deductionsCombined,
            // A draft shows what it will carry; an issued invoice prints as it was issued.
            paymentTermsDays = if (invoice.status == InvoiceStatus.DRAFT) invoice.termDays() else invoice.paymentTermsDays,
            customer = customer,
            lineItems = withItems.lineItems,
            business = business,
            kleinunternehmer = effectiveKleinunternehmer,
            discountPercent = invoice.discountPercent,
            taxRelevant = invoice.taxRelevant,
            deliveryAddressEnabled = invoice.deliveryAddressEnabled,
            deliveryName = invoice.deliveryName,
            deliveryStreet = invoice.deliveryStreet,
            deliveryPostalCode = invoice.deliveryPostalCode,
            deliveryCity = invoice.deliveryCity,
            attributeCategories = categories,
            attributeOptionsByCategory = optionsByCategory,
            paymentType = invoice.paymentType,
            paymentTerms = invoice.paymentTerms,
            installmentCount = invoice.installmentCount,
            installmentInterval = invoice.installmentInterval,
            firstDueDate = invoice.firstDueDate,
            isDraft = invoice.status == InvoiceStatus.DRAFT,
            stornoOfNumber = original?.invoiceNumber ?: invoice.cancelsInvoiceId?.let { "?" },
            stornoOfDate = original?.invoiceDate,
            customerNumber = (invoice.customerNumber ?: customer.customerNumber)?.takeIf { it.isNotBlank() },
            deliveryHouseNumber = invoice.deliveryHouseNumber
        )
        return template to data
    }

    /**
     * Attribute categories/options to print [invoice]'s lines with: the snapshot frozen at
     * finalization when there is one, otherwise (drafts, older invoices) the current catalog.
     */
    suspend fun attributesFor(app: RechnungApp, invoice: de.chc.rechnung.data.Invoice): InvoiceSnapshots.Attributes {
        if (invoice.status != InvoiceStatus.DRAFT) {
            invoice.attributeSnapshotJson?.let { InvoiceSnapshots.decodeAttributes(it) }?.let { return it }
        }
        return InvoiceSnapshots.Attributes(
            app.database.attributeCategoryDao().getAll(),
            app.database.attributeOptionDao().getAll().groupBy { it.categoryId }
        )
    }

    /**
     * Template for a PDF that leaves the device (save, share, e-mail, tax export):
     * always a complete invoice on white paper (D16). An overlay ("Papier-Vordruck
     * ausfüllen") only prints the entries without letterhead and table, which is
     * useless for the customer — so the plain-paper form layout is used instead.
     */
    suspend fun pdfTemplate(app: RechnungApp, template: InvoiceTemplate): InvoiceTemplate {
        if (template.mode != de.chc.rechnung.data.TemplateMode.OVERLAY_ON_BLANK) return template
        val all = app.database.invoiceTemplateDao().observeAll().first()
        return all.firstOrNull { it.mode == de.chc.rechnung.data.TemplateMode.FORM_LAYOUT }
            ?: all.firstOrNull { it.mode == de.chc.rechnung.data.TemplateMode.FULL_LAYOUT }
            ?: InvoiceTemplate(name = "Komplette Rechnung", mode = de.chc.rechnung.data.TemplateMode.FORM_LAYOUT)
    }

    /** The invoice as it leaves the device (tax export): ZUGFeRD e-invoice where applicable (0.9.0). */
    suspend fun renderPdf(app: RechnungApp, invoiceId: Long): ByteArray? =
        de.chc.rechnung.einvoice.EInvoiceExport.pdfFor(app, invoiceId)?.bytes

    /** The invoice as plain PDF bytes, always as a complete invoice (see [pdfTemplate]). */
    suspend fun renderPlainPdf(app: RechnungApp, invoiceId: Long): ByteArray? {
        val (template, data) = load(app, invoiceId) ?: return null
        val doc = InvoicePdfRenderer.render(pdfTemplate(app, template), data)
        return try {
            ByteArrayOutputStream().also { doc.writeTo(it) }.toByteArray()
        } finally {
            doc.close()
        }
    }
}
