package de.chc.rechnung.print

import android.graphics.Canvas
import android.graphics.pdf.PdfDocument
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AttributeCategory
import de.chc.rechnung.data.AttributeOption
import de.chc.rechnung.data.BusinessSettings
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.HAlign
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.LineItemColumn
import de.chc.rechnung.data.LineItemColumnKey
import de.chc.rechnung.domain.Address
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Everything the delivery note needs; assembled by [DeliveryNotePdfRenderer.load]. */
data class DeliveryNoteData(
    /** "LS-YYYY-NNN" (0.9.3): own gap-free series, assigned on the first delivery note of an order. */
    val number: String,
    val orderDate: LocalDate,
    val deliveryDate: LocalDate,
    val invoiceNumber: String?,
    val customer: Customer,
    val business: BusinessSettings,
    val lineItems: List<InvoiceLineItem>,
    val deliveryAddress: String?,
    val notes: String,
    val attributeCategories: List<AttributeCategory> = emptyList(),
    val attributeOptionsByCategory: Map<Long, List<AttributeOption>> = emptyMap()
) {
    val fileBaseName get() = "Lieferschein_$number"
}

/**
 * Lieferschein, customer version (0.8.0, Claas): positions and quantities, no prices, and a
 * signature block for the recipient. One A4 page, same look as the offer.
 */
object DeliveryNotePdfRenderer {
    private const val W = 210f
    private val df = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    /** Description wide, then quantity and unit – no price columns. */
    private val columns = mapOf(
        LineItemColumnKey.DESCRIPTION to LineItemColumn(0f, 128f),
        LineItemColumnKey.QUANTITY to LineItemColumn(130f, 20f, HAlign.RIGHT),
        LineItemColumnKey.UNIT to LineItemColumn(153f, 17f)
    )


    suspend fun load(app: RechnungApp, orderId: Long, today: LocalDate = LocalDate.now()): DeliveryNoteData? {
        val w = app.orderRepository.getOrderWithLineItems(orderId) ?: return null
        val o = w.order
        val customer = app.database.customerDao().getById(o.customerId) ?: return null
        val business = app.settingsRepository.settingsFlow.first()
        val lsNumber = app.orderRepository.deliveryNoteNumber(orderId, business.numberSeriesCode, today, de.chc.rechnung.domain.NumberFormats.deliveryNote(business))
        val invoiceNumber = o.invoiceId?.let { app.database.invoiceDao().getById(it)?.invoiceNumber }
        val delivery = if (!o.deliveryAddressEnabled) null else listOfNotNull(
            o.deliveryName.ifBlank { null },
            Address.streetLine(o.deliveryStreet, o.deliveryHouseNumber).ifBlank { null },
            "${o.deliveryPostalCode} ${o.deliveryCity}".trim().ifBlank { null }
        ).takeIf { it.isNotEmpty() }?.joinToString("\n")
        return DeliveryNoteData(
            number = lsNumber,
            orderDate = o.orderDate,
            deliveryDate = o.geliefertAt ?: o.unterwegsAt ?: today,
            invoiceNumber = invoiceNumber,
            customer = customer,
            business = business,
            lineItems = w.lineItems.sortedBy { it.position }.map {
                InvoiceLineItem(invoiceId = 0, position = it.position, description = it.description, quantity = it.quantity, unit = it.unit,
                    unitPriceNet = 0.0, taxRateType = it.taxRateType, attributeValuesJson = it.attributeValuesJson, sourceProductId = it.sourceProductId)
            },
            deliveryAddress = delivery,
            notes = o.notes,
            attributeCategories = app.database.attributeCategoryDao().getAll(),
            attributeOptionsByCategory = app.database.attributeOptionDao().getAll().groupBy { it.categoryId }
        )
    }

    fun render(data: DeliveryNoteData): PdfDocument {
        val doc = PdfDocument()
        planPages(data).forEachIndexed { i, slice ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(mmToPt(W).toInt(), mmToPt(297f).toInt(), i + 1).create())
            drawSlice(page.canvas, data, slice)
            doc.finishPage(page)
        }
        return doc
    }

    fun pageCount(data: DeliveryNoteData): Int = planPages(data).size

    fun drawPage(canvas: Canvas, data: DeliveryNoteData, pageIndex: Int = 0) {
        val pages = planPages(data)
        drawSlice(canvas, data, pages[pageIndex.coerceIn(0, pages.lastIndex)])
    }

    /** Last page must leave room for the signature block (from 215 mm); other pages end above the footer. */
    private fun planPages(data: DeliveryNoteData): List<PageSlice> {
        val scratch = Canvas(android.graphics.Bitmap.createBitmap(1, 1, android.graphics.Bitmap.Config.ARGB_8888))
        return InvoicePdfRenderer.planByMeasure(data.lineItems.size) { start, count, isLast ->
            drawContent(scratch, data, PageSlice(start, count, isLast, 1, 2)) <= if (isLast) 239f else 272f
        }
    }

    private fun drawSlice(canvas: Canvas, data: DeliveryNoteData, slice: PageSlice) {
        drawContent(canvas, data, slice)
        InvoicePdfRenderer.drawPageLabel(canvas, W, 297f, slice)
    }

    /** Returns the y below the table/notes, before the signature block. */
    private fun drawContent(canvas: Canvas, data: DeliveryNoteData, slice: PageSlice): Float = with(InvoicePdfRenderer) {
        val m = 20f
        val rightX = W - m
        val text = paint(10f)
        var y = 20f
        canvas.drawTextMm(senderLine(data.business), m, y, paint(7f)); y += 8f
        canvas.drawTextMm(data.customer.name, m, y, paint(11f)); y += 5f
        for (line in customerAddressBlock(data.customer).split("\n")) { canvas.drawTextMm(line, m, y, text); y += 5f }
        data.deliveryAddress?.let { block ->
            y += 3f
            canvas.drawTextMm("Lieferadresse:", m, y, paint(8.5f, bold = true)); y += 4.5f
            for (line in block.split("\n")) { canvas.drawTextMm(line, m, y, paint(9f)); y += 4.5f }
        }
        var ry = 20f
        canvas.drawTextMmAligned(data.business.businessName, rightX, ry, paint(11f, bold = true), HAlign.RIGHT); ry += 6f
        for (line in businessAddressBlock(data.business).split("\n")) { canvas.drawTextMmAligned(line, rightX, ry, paint(9f), HAlign.RIGHT); ry += 4.5f }
        y = maxOf(y, ry) + 12f

        canvas.drawTextMm("Lieferschein ${data.number}", m, y, paint(15f, bold = true)); y += 8f
        canvas.drawTextMm("Lieferdatum: ${data.deliveryDate.format(df)}", m, y, text); y += 5f
        canvas.drawTextMm("Auftrag vom: ${data.orderDate.format(df)}", m, y, text); y += 5f
        data.invoiceNumber?.let { canvas.drawTextMm("Rechnung Nr.: $it", m, y, text); y += 5f }
        data.customer.customerNumber?.takeIf { it.isNotBlank() }?.let { canvas.drawTextMm("Kundennummer: $it", m, y, text); y += 5f }
        y += 4f

        drawTableHeaderRow(canvas, m, y, columns, paint(9f, bold = true))
        canvas.drawLineMm(m, y + 2.5f, rightX, y + 2.5f)
        y += 8.5f
        y = drawLineItemRows(
            canvas = canvas, originXMm = m, startYMm = y, rowHeightMm = 7f, maxRows = slice.count, columns = columns,
            items = data.lineItems.subList(slice.start, slice.start + slice.count), fontSizePt = 9.5f, kleinunternehmer = true,
            categories = data.attributeCategories, optionsByCategory = data.attributeOptionsByCategory,
            growRows = true, rightEdgeMm = rightX
        ) - 3f
        canvas.drawLineMm(m, y, rightX, y)
        y += 9f
        val tax = listOfNotNull(data.business.taxNumber.ifBlank { null }?.let { "Steuernummer: $it" }, data.business.vatId.ifBlank { null }?.let { "USt-IdNr.: $it" })
        if (tax.isNotEmpty()) {
            canvas.drawLineMm(m, 280f, rightX, 280f)
            canvas.drawTextMm(tax.joinToString(" · "), m, 285f, paint(8f))
        }
        if (!slice.isLast) return y

        if (data.notes.isNotBlank()) {
            canvas.drawTextMm("Hinweise", m, y, paint(10f, bold = true)); y += 5f
            for (line in wrapLines(data.notes.trim(), text, W - 2 * m)) { canvas.drawTextMm(line, m, y, text); y += 5f }
            y += 4f
        }

        val contentEnd = y
        // Signature block for the recipient, kept clear of the footer.
        y = maxOf(y + 6f, 215f).coerceAtMost(245f)
        canvas.drawTextMm("Ware vollständig und in einwandfreiem Zustand erhalten.", m, y, text)
        y += 22f
        canvas.drawLineMm(m, y, m + 70f, y)
        canvas.drawLineMm(m + 90f, y, rightX, y)
        y += 4.5f
        canvas.drawTextMm("Ort, Datum", m, y, paint(8.5f))
        canvas.drawTextMm("Unterschrift Empfänger · Name in Druckbuchstaben", m + 90f, y, paint(8.5f))
        contentEnd
    }
}
