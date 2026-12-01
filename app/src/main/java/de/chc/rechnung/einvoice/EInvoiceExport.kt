package de.chc.rechnung.einvoice

import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.PaymentTerms
import de.chc.rechnung.domain.TaxCalculator
import de.chc.rechnung.print.InvoicePdfRenderer
import de.chc.rechnung.print.InvoiceRenderData
import de.chc.rechnung.print.InvoiceRenderDataLoader
import kotlinx.coroutines.flow.first
import java.io.ByteArrayOutputStream

/**
 * The PDF that leaves the device (share, save, e-mail, tax-advisor export), 0.9.0: for an issued
 * invoice with the e-invoice setting on, a ZUGFeRD PDF/A-3 with embedded XML; otherwise the plain PDF.
 * Drafts and imported old invoices never become e-invoices. If the conversion fails, the plain PDF is
 * returned and [Result.eInvoiceError] says why, so sharing never breaks.
 */
object EInvoiceExport {

    data class Result(val data: InvoiceRenderData, val bytes: ByteArray, val isEInvoice: Boolean, val eInvoiceError: String? = null)

    suspend fun pdfFor(app: RechnungApp, invoiceId: Long): Result? {
        val (template, data) = InvoiceRenderDataLoader.load(app, invoiceId) ?: return null
        val doc = InvoicePdfRenderer.render(InvoiceRenderDataLoader.pdfTemplate(app, template), data)
        val plain = try { ByteArrayOutputStream().also { doc.writeTo(it) }.toByteArray() } finally { doc.close() }
        val inv = app.database.invoiceDao().getById(invoiceId) ?: return Result(data, plain, false)
        val enabled = app.settingsRepository.settingsFlow.first().eInvoice
        val eligible = enabled && !data.isDraft && !inv.isImported && inv.invoiceNumber != null && inv.status != InvoiceStatus.DRAFT
        if (!eligible) return Result(data, plain, false)
        return runCatching {
            val gross = TaxCalculator.calculateInvoiceTotals(data.lineItems, data.kleinunternehmer, data.discountPercent).grossTotal
            val extras = ZugferdXml.Extras(
                buyerReference = data.customer.buyerReference,
                prepaid = if (data.paymentTerms == PaymentTerms.CASH_ON_DELIVERY) gross else java.math.BigDecimal.ZERO
            )
            val xml = ZugferdXml.build(data, extras)
            val meta = ZugferdPdf.Meta(
                title = "${data.title} ${data.invoiceNumberOrDraftLabel}",
                author = data.business.businessName.ifBlank { data.business.ownerName },
                subject = "${data.title} ${data.invoiceNumberOrDraftLabel} an ${data.customer.name}",
                profile = ZugferdXml.profileFor(extras)
            )
            Result(data, ZugferdPdf.convert(app, plain, xml, meta), true)
        }.getOrElse { Result(data, plain, false, it.message ?: it.javaClass.simpleName) }
    }
}
