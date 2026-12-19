package de.chc.rechnung.print

import android.graphics.Canvas
import android.graphics.pdf.PdfDocument
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.BusinessSettings
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.HAlign
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.TemplateJson
import de.chc.rechnung.einkauf.PurchaseOrderStatus
import kotlinx.coroutines.flow.first
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Everything the purchase order (Bestellung, Einkauf) needs; assembled by [PurchaseOrderPdfRenderer.load]. */
data class PurchaseOrderData(
    val number: String,
    val orderDate: LocalDate,
    val expectedDate: LocalDate?,
    val cancelled: Boolean,
    val supplier: Customer,
    val ourCustomerNumber: String,
    val contactPerson: String,
    val deliveryTerms: String,
    val business: BusinessSettings,
    val lineItems: List<InvoiceLineItem>,
    val notes: String,
) {
    val fileName get() = "Bestellung-$number.pdf"
    val netTotal get() = lineItems.sumOf { it.quantity * it.unitPriceNet }
}

/**
 * Bestellung to a supplier (Einkauf, requested by the Einkauf app through `einkauf.orderPdf`). Kontor's document look:
 * same header, address block and table as offer and delivery note. Net prices only – what the supplier charges in VAT
 * is on his invoice. The supplier's article number leads each line.
 */
object PurchaseOrderPdfRenderer {
    private const val W = 210f
    private val df = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private val eur = NumberFormat.getCurrencyInstance(Locale.GERMANY)

    suspend fun load(app: RechnungApp, orderId: Long): PurchaseOrderData? {
        val db = app.database
        val o = db.einkaufDao().order(orderId) ?: return null
        val supplier = db.customerDao().getById(o.supplierId) ?: return null
        val details = db.einkaufDao().supplierDetails(o.supplierId)
        return PurchaseOrderData(
            number = o.number, orderDate = o.orderDate, expectedDate = o.expectedDate, cancelled = o.status == PurchaseOrderStatus.STORNIERT,
            supplier = supplier, ourCustomerNumber = details?.ourCustomerNumber.orEmpty(), contactPerson = details?.contactPerson.orEmpty(),
            deliveryTerms = details?.deliveryTerms.orEmpty(), business = app.settingsRepository.settingsFlow.first(),
            lineItems = db.einkaufDao().lines(orderId).map {
                InvoiceLineItem(invoiceId = 0, position = it.position,
                    description = listOf(it.supplierItemNumber.takeIf { n -> n.isNotBlank() }?.let { n -> "Art.-Nr. $n" }, it.description).filterNotNull().joinToString(" – "),
                    quantity = it.quantity, unit = it.unit, unitPriceNet = it.unitPriceNet, taxRateType = it.taxRate)
            },
            notes = o.notes,
        )
    }

    fun render(data: PurchaseOrderData): PdfDocument {
        val doc = PdfDocument()
        planPages(data).forEachIndexed { i, slice ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(mmToPt(W).toInt(), mmToPt(297f).toInt(), i + 1).create())
            drawContent(page.canvas, data, slice)
            InvoicePdfRenderer.drawPageLabel(page.canvas, W, 297f, slice)
            doc.finishPage(page)
        }
        return doc
    }

    fun renderBytes(data: PurchaseOrderData): ByteArray {
        val doc = render(data)
        return try { java.io.ByteArrayOutputStream().also { doc.writeTo(it) }.toByteArray() } finally { doc.close() }
    }

    fun pageCount(data: PurchaseOrderData): Int = planPages(data).size

    /** For previews and tests: one page onto any canvas. */
    fun drawPage(canvas: Canvas, data: PurchaseOrderData, pageIndex: Int = 0) {
        val pages = planPages(data)
        val slice = pages[pageIndex.coerceIn(0, pages.lastIndex)]
        drawContent(canvas, data, slice)
        InvoicePdfRenderer.drawPageLabel(canvas, W, 297f, slice)
    }

    private fun planPages(data: PurchaseOrderData): List<PageSlice> {
        val scratch = Canvas(android.graphics.Bitmap.createBitmap(1, 1, android.graphics.Bitmap.Config.ARGB_8888))
        return InvoicePdfRenderer.planByMeasure(data.lineItems.size) { start, count, isLast ->
            drawContent(scratch, data, PageSlice(start, count, isLast, 1, 2)) <= if (isLast) 250f else 272f
        }
    }

    private fun drawContent(canvas: Canvas, data: PurchaseOrderData, slice: PageSlice): Float = with(InvoicePdfRenderer) {
        val m = 20f
        val rightX = W - m
        val text = paint(10f)
        var y = 20f
        canvas.drawTextMm(senderLine(data.business), m, y, paint(7f)); y += 8f
        canvas.drawTextMm(data.supplier.name, m, y, paint(11f)); y += 5f
        for (line in customerAddressBlock(data.supplier).split("\n")) { canvas.drawTextMm(line, m, y, text); y += 5f }
        var ry = 20f
        canvas.drawTextMmAligned(data.business.businessName, rightX, ry, paint(11f, bold = true), HAlign.RIGHT); ry += 6f
        for (line in businessAddressBlock(data.business).split("\n")) { canvas.drawTextMmAligned(line, rightX, ry, paint(9f), HAlign.RIGHT); ry += 4.5f }
        y = maxOf(y, ry) + 12f

        canvas.drawTextMm(if (data.cancelled) "Bestellung ${data.number} – storniert" else "Bestellung ${data.number}", m, y, paint(15f, bold = true)); y += 8f
        canvas.drawTextMm("Bestelldatum: ${data.orderDate.format(df)}", m, y, text); y += 5f
        data.expectedDate?.let { canvas.drawTextMm("Gewünschter Liefertermin: ${it.format(df)}", m, y, paint(10f, bold = true)); y += 5f }
        data.ourCustomerNumber.takeIf { it.isNotBlank() }?.let { canvas.drawTextMm("Unsere Kundennummer bei Ihnen: $it", m, y, text); y += 5f }
        data.contactPerson.takeIf { it.isNotBlank() }?.let { canvas.drawTextMm("Ansprechpartner: $it", m, y, text); y += 5f }
        y += 4f

        // No VAT column: a purchase order shows net prices; the supplier's invoice carries the VAT.
        val columns = TemplateJson.defaultColumns() - de.chc.rechnung.data.LineItemColumnKey.TAX_LABEL
        drawTableHeaderRow(canvas, m, y, columns, paint(9f, bold = true))
        canvas.drawLineMm(m, y + 2.5f, rightX, y + 2.5f)
        y += 8.5f
        y = drawLineItemRows(
            canvas = canvas, originXMm = m, startYMm = y, rowHeightMm = 7f, maxRows = slice.count, columns = columns,
            items = data.lineItems.subList(slice.start, slice.start + slice.count), fontSizePt = 9.5f, kleinunternehmer = true,
            categories = emptyList(), optionsByCategory = emptyMap(), growRows = true, rightEdgeMm = rightX
        ) - 3f
        canvas.drawLineMm(m, y, rightX, y)
        y += 8f
        val tax = listOfNotNull(data.business.taxNumber.ifBlank { null }?.let { "Steuernummer: $it" }, data.business.vatId.ifBlank { null }?.let { "USt-IdNr.: $it" })
        if (tax.isNotEmpty()) {
            canvas.drawLineMm(m, 280f, rightX, 280f)
            canvas.drawTextMm(tax.joinToString(" · "), m, 285f, paint(8f))
        }
        if (!slice.isLast) return y

        canvas.drawTextMmAligned("Summe netto: ${eur.format(data.netTotal)}", rightX, y, paint(11f, bold = true), HAlign.RIGHT); y += 5f
        canvas.drawTextMmAligned("Preise netto, zuzüglich Umsatzsteuer", rightX, y, paint(8.5f), HAlign.RIGHT); y += 9f
        if (data.deliveryTerms.isNotBlank()) { canvas.drawTextMm("Lieferbedingungen: ${data.deliveryTerms}", m, y, text); y += 6f }
        if (data.notes.isNotBlank()) {
            canvas.drawTextMm("Hinweise", m, y, paint(10f, bold = true)); y += 5f
            for (line in wrapLines(data.notes.trim(), text, W - 2 * m)) { canvas.drawTextMm(line, m, y, text); y += 5f }
            y += 2f
        }
        canvas.drawTextMm("Bitte bestätigen Sie uns die Bestellung und den Liefertermin.", m, y + 4f, text)
        y + 10f
    }
}
