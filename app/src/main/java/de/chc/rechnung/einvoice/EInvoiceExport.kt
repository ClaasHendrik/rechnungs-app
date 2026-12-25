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

    /** The pure XML e-invoice (XRechnung with Leitweg-ID, otherwise EN 16931), 0.9.1. Null for drafts/imports. */
    data class XmlResult(val data: InvoiceRenderData, val xml: String, val fileBaseName: String, val profile: ZugferdXml.Profile, val archiveProblem: String? = null)

    /**
     * 727 (H1): for an issued invoice the archived XML ([de.chc.rechnung.domain.IssuedArchive]); if that copy is missing
     * or altered, a fresh one with [XmlResult.archiveProblem] set (the caller tells the user).
     */
    suspend fun xmlFor(app: RechnungApp, invoiceId: Long): XmlResult? {
        val live = renderXml(app, invoiceId) ?: return null
        val inv = de.chc.rechnung.domain.IssuedArchive.ensure(app, invoiceId) ?: return live
        val archived = de.chc.rechnung.domain.IssuedArchive.readXml(app, inv)
        if (archived != null) return live.copy(xml = String(archived, Charsets.UTF_8))
        de.chc.rechnung.domain.ExportLog.record(app, "Archivkopie fehlt", "${inv.invoiceNumber} (XML) – neu erzeugt")
        return live.copy(archiveProblem = ARCHIVE_PROBLEM)
    }

    const val ARCHIVE_PROBLEM = "Die archivierte Fassung dieser Rechnung fehlt oder wurde verändert. Es wurde eine neue Fassung erzeugt – bitte prüfen."

    /** The XML as the current code builds it (live). Used once, at issue time, and as fallback. */
    suspend fun renderXml(app: RechnungApp, invoiceId: Long): XmlResult? {
        val (_, data) = InvoiceRenderDataLoader.load(app, invoiceId) ?: return null
        val inv = app.database.invoiceDao().getById(invoiceId) ?: return null
        if (data.isDraft || inv.isImported || inv.invoiceNumber == null || inv.status == InvoiceStatus.DRAFT) return null
        val extras = extrasFor(data)
        val profile = ZugferdXml.profileFor(extras)
        val base = (if (profile == ZugferdXml.Profile.XRECHNUNG) "XRechnung_" else "E-Rechnung_") + data.invoiceNumberOrDraftLabel
        return XmlResult(data, ZugferdXml.build(data, extras), base, profile)
    }

    private fun extrasFor(data: InvoiceRenderData): ZugferdXml.Extras {
        val gross = TaxCalculator.calculateInvoiceTotals(data.lineItems, data.kleinunternehmer, data.discountPercent).grossTotal
        return ZugferdXml.Extras(
            buyerReference = data.customer.buyerReference,
            prepaid = if (data.paymentTerms == PaymentTerms.CASH_ON_DELIVERY) gross else java.math.BigDecimal.ZERO
        )
    }

    data class Result(val data: InvoiceRenderData, val bytes: ByteArray, val isEInvoice: Boolean, val eInvoiceError: String? = null, val archiveProblem: String? = null)

    /**
     * The PDF that leaves the device. 727 (H1): an issued invoice is served from its archived copy, never re-rendered;
     * drafts are rendered live. If the archived copy is missing or altered, a fresh PDF with [Result.archiveProblem].
     */
    suspend fun pdfFor(app: RechnungApp, invoiceId: Long): Result? {
        val inv = de.chc.rechnung.domain.IssuedArchive.ensure(app, invoiceId)
        if (inv == null || !de.chc.rechnung.domain.IssuedArchive.isIssued(inv)) return renderPdf(app, invoiceId)
        val (_, data) = InvoiceRenderDataLoader.load(app, invoiceId) ?: return null
        val archived = de.chc.rechnung.domain.IssuedArchive.readPdf(app, inv)
        if (archived != null) return Result(data, archived, inv.issuedEInvoice)
        de.chc.rechnung.domain.ExportLog.record(app, "Archivkopie fehlt", "${inv.invoiceNumber} (PDF) – neu erzeugt")
        return de.chc.rechnung.domain.IssuedArchive.pdfRenderer(app, invoiceId)?.copy(archiveProblem = ARCHIVE_PROBLEM)
    }

    /** The PDF as the current code renders it (live). Used once, at issue time, for drafts, and as fallback. */
    suspend fun renderPdf(app: RechnungApp, invoiceId: Long): Result? {
        val (template, data) = InvoiceRenderDataLoader.load(app, invoiceId) ?: return null
        val doc = InvoicePdfRenderer.render(InvoiceRenderDataLoader.pdfTemplate(app, template), data)
        val plain = try { ByteArrayOutputStream().also { doc.writeTo(it) }.toByteArray() } finally { doc.close() }
        val inv = app.database.invoiceDao().getById(invoiceId) ?: return Result(data, plain, false)
        val enabled = app.settingsRepository.settingsFlow.first().eInvoice
        val eligible = enabled && !data.isDraft && !inv.isImported && inv.invoiceNumber != null && inv.status != InvoiceStatus.DRAFT
        if (!eligible) return Result(data, plain, false)
        return orPlain(data, plain) {
            val extras = extrasFor(data)
            val xml = ZugferdXml.build(data, extras)
            val meta = ZugferdPdf.Meta(
                title = "${data.title} ${data.invoiceNumberOrDraftLabel}",
                author = data.business.businessName.ifBlank { data.business.ownerName },
                subject = "${data.title} ${data.invoiceNumberOrDraftLabel} an ${data.customer.name}",
                profile = ZugferdXml.profileFor(extras)
            )
            ZugferdPdf.convert(app, plain, xml, meta)
        }
    }

    /** The e-invoice [make] gives, or the plain PDF with the reason in words of this app. */
    internal inline fun orPlain(data: InvoiceRenderData, plain: ByteArray, make: () -> ByteArray): Result =
        runCatching { Result(data, make(), true) }
            .getOrElse { Result(data, plain, false, de.chc.rechnung.ui.components.ownReason(it) ?: "Das Umwandeln hat nicht geklappt.") }
}
