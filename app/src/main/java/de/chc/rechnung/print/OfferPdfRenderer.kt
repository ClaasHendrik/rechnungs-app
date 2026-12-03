package de.chc.rechnung.print

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import de.chc.rechnung.data.AttributeCategory
import de.chc.rechnung.data.AttributeOption
import de.chc.rechnung.data.BusinessSettings
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.HAlign
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.TemplateJson
import de.chc.rechnung.domain.Address
import de.chc.rechnung.domain.TaxCalculator
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Everything the offer renderer needs; assembled by [OfferRenderDataLoader]. */
data class OfferRenderData(
    val offerNumberOrDraftLabel: String,
    val offerDate: LocalDate,
    val validUntil: LocalDate,
    val customer: Customer,
    val customerNumber: String?,
    /** Same shape as invoice lines so the invoice table code can be reused; never saved. */
    val lineItems: List<InvoiceLineItem>,
    val business: BusinessSettings,
    val kleinunternehmer: Boolean,
    val introText: String = "",
    val closingText: String = "",
    val notes: String = "",
    val deliveryAddressEnabled: Boolean = false,
    val deliveryName: String = "",
    val deliveryStreet: String = "",
    val deliveryHouseNumber: String = "",
    val deliveryPostalCode: String = "",
    val deliveryCity: String = "",
    val attributeCategories: List<AttributeCategory> = emptyList(),
    val attributeOptionsByCategory: Map<Long, List<AttributeOption>> = emptyMap(),
    val isDraft: Boolean = false
) {
    val title: String get() = if (isDraft) "Angebotsentwurf" else "Angebot"

    /** File name without ".pdf": Angebot_AN-2027-001, Angebotsentwurf_Maier_2027-01-05. */
    val fileBaseName: String get() =
        if (isDraft) "Angebotsentwurf_" + customer.name.replace(Regex("""[^\p{L}\p{N}]+"""), "_").trim('_').take(30) + "_" + offerDate
        else "Angebot_$offerNumberOrDraftLabel"
}

internal fun OfferLineItem.asInvoiceLineShape() = InvoiceLineItem(
    invoiceId = 0, position = position, description = description, quantity = quantity, unit = unit,
    unitPriceNet = unitPriceNet, taxRateType = taxRateType, attributeValuesJson = attributeValuesJson,
    sourceProductId = sourceProductId
)

private val dateFmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")
private val eurFmt = NumberFormat.getCurrencyInstance(Locale.GERMANY)

/**
 * Plain-paper A4 offer. Not an invoice: title "Angebot", validity date, no
 * bank details, no payment request. Runs over as many pages as its lines need (0.9.4).
 */
object OfferPdfRenderer {

    private const val PAGE_WIDTH_MM = 210f
    private const val PAGE_HEIGHT_MM = 297f


    fun render(data: OfferRenderData): PdfDocument {
        val document = PdfDocument()
        planPages(data).forEachIndexed { i, slice ->
            val page = document.startPage(PdfDocument.PageInfo.Builder(mmToPt(PAGE_WIDTH_MM).toInt(), mmToPt(PAGE_HEIGHT_MM).toInt(), i + 1).create())
            drawSlice(page.canvas, data, slice)
            document.finishPage(page)
        }
        return document
    }

    fun pageCount(data: OfferRenderData): Int = planPages(data).size

    /** Draws page [pageIndex] in PDF points; also used to check the layout as an image in tests. */
    fun drawPage(canvas: Canvas, data: OfferRenderData, pageIndex: Int = 0) {
        val pages = planPages(data)
        drawSlice(canvas, data, pages[pageIndex.coerceIn(0, pages.lastIndex)])
    }

    private fun planPages(data: OfferRenderData): List<PageSlice> {
        val scratch = Canvas(android.graphics.Bitmap.createBitmap(1, 1, android.graphics.Bitmap.Config.ARGB_8888))
        return InvoicePdfRenderer.planByMeasure(data.lineItems.size) { start, count, isLast ->
            drawContent(scratch, data, PageSlice(start, count, isLast, 1, 2)) <= PAGE_HEIGHT_MM - 15f
        }
    }

    private fun drawSlice(canvas: Canvas, data: OfferRenderData, slice: PageSlice) {
        drawContent(canvas, data, slice)
        InvoicePdfRenderer.drawPageLabel(canvas, PAGE_WIDTH_MM, PAGE_HEIGHT_MM, slice)
    }

    private fun drawContent(canvas: Canvas, data: OfferRenderData, slice: PageSlice): Float = with(InvoicePdfRenderer) {
        if (data.isDraft) drawDraftWatermark(canvas)
        val totals = TaxCalculator.calculateInvoiceTotals(data.lineItems, data.kleinunternehmer, 0)
        val marginMm = 20f
        val rightX = PAGE_WIDTH_MM - marginMm
        val textPaint = paint(10f)
        var yMm = 20f

        canvas.drawTextMm(senderLine(data.business), marginMm, yMm, paint(7f))
        yMm += 8f
        canvas.drawTextMm(data.customer.name, marginMm, yMm, paint(11f))
        yMm += 5f
        for (line in customerAddressBlock(data.customer).split("\n")) {
            canvas.drawTextMm(line, marginMm, yMm, textPaint)
            yMm += 5f
        }
        deliveryAddressBlock(data)?.let { block ->
            yMm += 3f
            canvas.drawTextMm("Lieferadresse:", marginMm, yMm, paint(8.5f, bold = true))
            yMm += 4.5f
            for (line in block.split("\n")) {
                canvas.drawTextMm(line, marginMm, yMm, paint(9f))
                yMm += 4.5f
            }
        }

        var ryMm = 20f
        canvas.drawTextMmAligned(data.business.businessName, rightX, ryMm, paint(11f, bold = true), HAlign.RIGHT)
        ryMm += 6f
        for (line in businessAddressBlock(data.business).split("\n")) {
            canvas.drawTextMmAligned(line, rightX, ryMm, paint(9f), HAlign.RIGHT)
            ryMm += 4.5f
        }
        yMm = maxOf(yMm, ryMm) + 12f

        canvas.drawTextMm(
            if (data.isDraft) "Angebotsentwurf – kein gültiges Angebot" else "${data.title} ${data.offerNumberOrDraftLabel}",
            marginMm, yMm, paint(15f, bold = true)
        )
        yMm += 8f
        data.customerNumber?.let { canvas.drawTextMm("Kundennummer: $it", marginMm, yMm, textPaint); yMm += 5f }
        canvas.drawTextMm("Angebotsdatum: ${data.offerDate.format(dateFmt)}", marginMm, yMm, textPaint)
        yMm += 5f
        canvas.drawTextMm("Gültig bis: ${data.validUntil.format(dateFmt)}", marginMm, yMm, paint(10f, bold = true))
        yMm += 9f

        if (slice.pageNo == 1) yMm = drawParagraph(canvas, data.introText, marginMm, yMm, textPaint)

        val columns = TemplateJson.defaultColumns()
        val tableTop = yMm
        drawTableHeaderRow(canvas, marginMm, tableTop, columns, paint(9f, bold = true))
        canvas.drawLineMm(marginMm, tableTop + 2.5f, rightX, tableTop + 2.5f)
        yMm += 8.5f
        yMm = drawLineItemRows(
            canvas = canvas, originXMm = marginMm, startYMm = yMm, rowHeightMm = 7f, maxRows = slice.count, columns = columns,
            items = data.lineItems.subList(slice.start, slice.start + slice.count), fontSizePt = 9.5f, kleinunternehmer = data.kleinunternehmer,
            categories = data.attributeCategories, optionsByCategory = data.attributeOptionsByCategory,
            growRows = true, rightEdgeMm = rightX
        ) - 3f
        canvas.drawLineMm(marginMm, yMm, rightX, yMm)
        yMm += 8f
        if (!slice.isLast) return yMm

        canvas.drawTextMmAligned("Nettosumme: ${eurFmt.format(totals.netSubtotal)}", rightX, yMm, textPaint, HAlign.RIGHT)
        yMm += 5f
        if (!data.kleinunternehmer) {
            for ((rate, amount) in totals.taxByRate) {
                canvas.drawTextMmAligned("zzgl. ${rate.label}: ${eurFmt.format(amount)}", rightX, yMm, textPaint, HAlign.RIGHT)
                yMm += 5f
            }
        }
        yMm += 2f
        canvas.drawTextMmAligned("Gesamtbetrag: ${eurFmt.format(totals.grossTotal)}", rightX, yMm, paint(11f, bold = true), HAlign.RIGHT)
        yMm += 12f

        taxNote(data)?.let {
            canvas.drawTextMm(it, marginMm, yMm, paint(8.5f))
            yMm += 6f
        }
        if (data.notes.isNotBlank()) {
            canvas.drawTextMm("Bedingungen / Hinweise", marginMm, yMm, paint(10f, bold = true))
            yMm = drawParagraph(canvas, data.notes, marginMm, yMm + 5f, textPaint)
        }
        yMm = drawParagraph(canvas, data.closingText, marginMm, yMm, textPaint)

        canvas.drawLineMm(marginMm, yMm, rightX, yMm)
        yMm += 5f
        for (line in taxIdLines(data.business)) {
            canvas.drawTextMm(line, marginMm, yMm, paint(8f))
            yMm += 4.5f
        }
        yMm
    }

    /** Wrapped paragraph(s) at 5 mm pitch; returns the y below it plus a gap, or [yMm] unchanged for blank text. */
    private fun drawParagraph(canvas: Canvas, text: String, xMm: Float, yMm: Float, p: Paint): Float = with(InvoicePdfRenderer) {
        if (text.isBlank()) return yMm
        var y = yMm
        for (line in wrapLines(text.trim(), p, PAGE_WIDTH_MM - 2 * xMm)) {
            canvas.drawTextMm(line, xMm, y, p)
            y += 5f
        }
        return y + 4f
    }

    private fun drawDraftWatermark(canvas: Canvas) = with(InvoicePdfRenderer) {
        val p = paint(96f, bold = true).apply { color = Color.argb(40, 0, 0, 0); textAlign = Paint.Align.CENTER }
        val cx = mmToPt(PAGE_WIDTH_MM / 2f)
        val cy = mmToPt(PAGE_HEIGHT_MM / 2f)
        canvas.save()
        canvas.rotate(-35f, cx, cy)
        canvas.drawText("ENTWURF", cx, cy + 30f, p)
        canvas.restore()
    }

    private fun deliveryAddressBlock(data: OfferRenderData): String? {
        if (!data.deliveryAddressEnabled) return null
        val lines = listOfNotNull(
            data.deliveryName.ifBlank { null },
            Address.streetLine(data.deliveryStreet, data.deliveryHouseNumber).ifBlank { null },
            "${data.deliveryPostalCode} ${data.deliveryCity}".trim().ifBlank { null }
        )
        return lines.takeIf { it.isNotEmpty() }?.joinToString("\n")
    }

    private fun taxNote(data: OfferRenderData): String? = when {
        data.kleinunternehmer -> "Gemäß § 19 Abs. 1 UStG wird keine Umsatzsteuer berechnet."
        TaxCalculator.requiresReverseChargeNote(data.lineItems, false) -> "Steuerschuldnerschaft des Leistungsempfängers (§13b UStG)."
        else -> null
    }

    /** Tax number / VAT id only — an offer carries no bank details. */
    private fun taxIdLines(business: BusinessSettings): List<String> = listOfNotNull(
        business.taxNumber.ifBlank { null }?.let { "Steuernummer: $it" },
        business.vatId.ifBlank { null }?.let { "USt-IdNr.: $it" }
    ).let { if (it.isEmpty()) emptyList() else listOf(it.joinToString(" · ")) }
}
