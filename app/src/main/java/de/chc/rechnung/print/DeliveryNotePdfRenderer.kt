package de.chc.rechnung.print

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import de.chc.rechnung.data.AttributeCategory
import de.chc.rechnung.data.AttributeJson
import de.chc.rechnung.data.AttributeOption
import de.chc.rechnung.data.BusinessSettings
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.HAlign
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.domain.Address
import de.chc.rechnung.domain.AttributeFormatter
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The two delivery-note documents: what the customer signs, and what the driver works from. */
enum class DeliveryNoteVariant(val title: String, val filePrefix: String) {
    /** Positions and quantities only (no prices, no internal notes), with a signature block for the recipient. */
    CUSTOMER("Lieferschein", "Lieferschein"),

    /** Internal driver sheet: big address and phone, order notes, tick boxes per position, space for remarks. */
    INTERNAL("Fahrerliste · intern", "Fahrerliste")
}

/** Everything the delivery-note renderer needs about one order; assembled by [DeliveryNoteRenderDataLoader]. */
data class DeliveryNoteRenderData(
    val customer: Customer,
    val business: BusinessSettings,
    val orderDate: LocalDate,
    /** Printed as "Lieferdatum": the day it was delivered, or today for a note printed ahead of the trip. */
    val deliveryDate: LocalDate,
    val lineItems: List<OrderLineItem>,
    /** Internal only — never printed on the customer variant. */
    val notes: String = "",
    val deliveryAddressEnabled: Boolean = false,
    val deliveryName: String = "",
    val deliveryStreet: String = "",
    val deliveryHouseNumber: String = "",
    val deliveryPostalCode: String = "",
    val deliveryCity: String = "",
    val attributeCategories: List<AttributeCategory> = emptyList(),
    val attributeOptionsByCategory: Map<Long, List<AttributeOption>> = emptyMap(),
    val customerNumber: String? = null
) {
    /** File name without ".pdf": Lieferschein_Maier_2027-01-05 / Fahrerliste_Maier_2027-01-05. */
    fun fileBaseName(variant: DeliveryNoteVariant): String =
        variant.filePrefix + "_" + customer.name.replace(Regex("""[^\p{L}\p{N}]+"""), "_").trim('_').take(30) + "_" + deliveryDate
}

/**
 * Draws a delivery note (Lieferschein) on A4 into an [android.graphics.pdf.PdfDocument].
 * Independent of the invoice Vordruck templates: a delivery note has no pre-printed
 * paper form to line up with, so page size and layout are fixed here. Multi-page when
 * the positions do not fit; the signature / remarks block always sits at the bottom of
 * the last page.
 */
object DeliveryNotePdfRenderer {

    private const val PAGE_W_MM = 210f
    private const val PAGE_H_MM = 297f
    private const val LEFT = 22f
    private const val RIGHT = PAGE_W_MM - 20f
    private const val BOTTOM_LIMIT = PAGE_H_MM - 20f
    private const val CONTINUATION_TOP = 34f
    private const val CUSTOMER_FOOTER_MM = 62f
    private const val INTERNAL_FOOTER_MM = 52f

    private val dateFmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private val qtyFmt = NumberFormat.getNumberInstance(Locale.GERMANY).apply { maximumFractionDigits = 2 }

    fun render(data: DeliveryNoteRenderData, variant: DeliveryNoteVariant): PdfDocument {
        val document = PdfDocument()
        val pageCount = pageCount(data, variant)
        val info = { number: Int -> PdfDocument.PageInfo.Builder(mmToPt(PAGE_W_MM).toInt(), mmToPt(PAGE_H_MM).toInt(), number).create() }
        for (index in 0 until pageCount) {
            val page = document.startPage(info(index + 1))
            drawPage(page.canvas, data, variant, index)
            document.finishPage(page)
        }
        return document
    }

    fun pageCount(data: DeliveryNoteRenderData, variant: DeliveryNoteVariant): Int = layout(data, variant).pages.size

    /** Draws one page in PDF points (1/72 inch); also used to check the layout as an image in tests. */
    fun drawPage(canvas: Canvas, data: DeliveryNoteRenderData, variant: DeliveryNoteVariant, pageIndex: Int = 0) {
        val layout = layout(data, variant)
        val rows = layout.pages.getOrNull(pageIndex) ?: return
        val isLast = pageIndex == layout.pages.lastIndex
        when (variant) {
            DeliveryNoteVariant.CUSTOMER -> drawCustomer(canvas, data, layout, rows, pageIndex, isLast)
            DeliveryNoteVariant.INTERNAL -> drawInternal(canvas, data, layout, rows, pageIndex, isLast)
        }
        if (layout.pages.size > 1) {
            canvas.drawTextMmAligned("Seite ${pageIndex + 1} von ${layout.pages.size}", RIGHT, PAGE_H_MM - 10f, paint(8.5f), HAlign.RIGHT)
        }
    }

    // ---------------------------------------------------------------- layout

    private class Row(val position: Int, val quantity: String, val descriptionLines: List<String>, val heightMm: Float)

    private class Layout(
        val pages: List<List<Row>>,
        val firstTableTopMm: Float,
        val descX: Float,
        val qtyRight: Float
    )

    private fun fontSize(variant: DeliveryNoteVariant) = if (variant == DeliveryNoteVariant.INTERNAL) 11.5f else 10.5f
    private fun lineStep(variant: DeliveryNoteVariant) = if (variant == DeliveryNoteVariant.INTERNAL) 5.6f else 4.8f
    private fun rowGap(variant: DeliveryNoteVariant) = if (variant == DeliveryNoteVariant.INTERNAL) 4.4f else 3.2f

    /** Where the first table header sits; depends on how tall the address / notes blocks above it are. */
    private fun firstTableTop(data: DeliveryNoteRenderData, variant: DeliveryNoteVariant): Float = when (variant) {
        DeliveryNoteVariant.CUSTOMER -> customerHeadingY(data) + 6.5f + 6.5f + 4.5f + 8f
        DeliveryNoteVariant.INTERNAL -> internalHeaderBottom(data) + 6f
    }

    /** Baseline of the "Lieferschein" heading: below the customer block and, if present, the delivery address. */
    private fun customerHeadingY(data: DeliveryNoteRenderData): Float {
        var y = 45f + 6f + 5.5f * customerAddressLines(data.customer).size
        deliveryAddressLines(data)?.let { y += 7f + 4.6f * it.size }
        return maxOf(y + 14f, 88f)
    }

    private fun internalNotesLines(data: DeliveryNoteRenderData): List<String> =
        if (data.notes.isBlank()) emptyList() else wrapLines(data.notes.trim(), paint(11f), RIGHT - LEFT - 8f)

    private fun internalAddressLines(data: DeliveryNoteRenderData): List<String> =
        deliveryAddressLines(data) ?: (listOf(data.customer.name) + customerAddressLines(data.customer))

    /** Y (mm) below the internal sheet's title, address, phone and notes box; mirrors the drawing order in [drawInternal]. */
    private fun internalHeaderBottom(data: DeliveryNoteRenderData): Float {
        var y = 22f + 9f + 8f + 7f * internalAddressLines(data).size // title, "Lieferadresse" label, address lines
        if (deliveryAddressLines(data) != null) y += 6f               // "Kunde: …" line when delivering elsewhere
        if (data.customer.phone.isNotBlank()) y += 8f
        val notes = internalNotesLines(data)
        if (notes.isNotEmpty()) y += 5f + 5f * notes.size             // notes box: top at y - 3, height 8 + 5 * lines
        return y
    }

    private fun layout(data: DeliveryNoteRenderData, variant: DeliveryNoteVariant): Layout {
        val p = paint(fontSize(variant))
        val descX = if (variant == DeliveryNoteVariant.INTERNAL) LEFT + 40f else LEFT + 36f
        val qtyRight = if (variant == DeliveryNoteVariant.INTERNAL) LEFT + 34f else LEFT + 30f
        val descWidth = RIGHT - descX
        val rows = data.lineItems.mapIndexed { index, item ->
            val summary = AttributeFormatter.compactSummary(AttributeJson.decode(item.attributeValuesJson), data.attributeCategories, data.attributeOptionsByCategory)
            val lines = wrapLines(AttributeFormatter.describe(item.description, summary), p, descWidth)
            val quantity = "${qtyFmt.format(item.quantity)} ${item.unit}".trim()
            Row(index + 1, quantity, lines, (lines.size - 1) * lineStep(variant) + lineStep(variant) + rowGap(variant))
        }

        val firstTop = firstTableTop(data, variant)
        val footer = if (variant == DeliveryNoteVariant.CUSTOMER) CUSTOMER_FOOTER_MM else INTERNAL_FOOTER_MM
        val pages = mutableListOf<MutableList<Row>>(mutableListOf())
        var y = firstTop + 8f // below the table header
        for (row in rows) {
            if (y + row.heightMm > BOTTOM_LIMIT && pages.last().isNotEmpty()) {
                pages += mutableListOf<Row>()
                y = CONTINUATION_TOP + 8f
            }
            pages.last() += row
            y += row.heightMm
        }
        // The signature / remarks block must fit below the last row. If it does not, the last row moves
        // to a fresh page so the block never stands alone without a position above it.
        if (y > BOTTOM_LIMIT - footer && pages.last().size > 1) {
            pages += mutableListOf(pages.last().removeAt(pages.last().lastIndex))
        } else if (y > BOTTOM_LIMIT - footer) {
            pages += mutableListOf<Row>()
        }
        return Layout(pages, firstTop, descX, qtyRight)
    }

    // -------------------------------------------------------- customer variant

    private fun drawCustomer(canvas: Canvas, data: DeliveryNoteRenderData, layout: Layout, rows: List<Row>, pageIndex: Int, isLast: Boolean) {
        val b = data.business
        val text = paint(10.5f)
        val small = paint(9.5f)

        var tableTop = CONTINUATION_TOP
        if (pageIndex > 0) drawContinuationHeader(canvas, data, DeliveryNoteVariant.CUSTOMER)
        if (pageIndex == 0) {
            // Letterhead, same as the invoice form layout.
            listOfNotNull(
                b.businessName.ifBlank { null },
                b.streetLine.ifBlank { null },
                "${b.postalCode} ${b.city}".trim().ifBlank { null }
            ).forEachIndexed { i, line -> canvas.drawTextMm(line, LEFT, 22f + i * 5f, if (i == 0) paint(11f, bold = true) else text) }
            var ry = 22f
            listOfNotNull(
                b.email.ifBlank { null }?.let { "E-Mail: $it" },
                b.phone.ifBlank { null }?.let { "${b.phoneLabel.ifBlank { "Tel." }}: $it" },
                b.headerExtraLine.ifBlank { null }
            ).forEach { line -> canvas.drawTextMm(line, 108f, ry, small); ry += 4.8f }

            var y = 45f
            canvas.drawTextMm("Kunde:", LEFT, y, small)
            y += 6f
            canvas.drawTextMm(data.customer.name, LEFT, y, paint(11f))
            customerAddressLines(data.customer).forEach { line -> y += 5.5f; canvas.drawTextMm(line, LEFT, y, paint(11f)) }
            deliveryAddressLines(data)?.let { block ->
                y += 7f
                canvas.drawTextMm("Lieferadresse:", LEFT, y, small)
                block.forEach { line -> y += 4.6f; canvas.drawTextMm(line, LEFT, y, small) }
            }

            y = customerHeadingY(data)
            canvas.drawTextMm(DeliveryNoteVariant.CUSTOMER.title, LEFT, y, paint(14f, bold = true))
            canvas.drawTextMmAligned("Lieferdatum: ${data.deliveryDate.format(dateFmt)}", RIGHT, y, text, HAlign.RIGHT)
            y += 6.5f
            canvas.drawTextMm("Auftrag vom ${data.orderDate.format(dateFmt)}", LEFT, y, text)
            data.customerNumber?.let { canvas.drawTextMmAligned("Kundennr.: $it", RIGHT, y, text, HAlign.RIGHT) }
            y += 6.5f
            canvas.drawTextMm("Geliefert wurde folgende Ware:", LEFT, y + 4.5f, text)
            tableTop = layout.firstTableTopMm
        }

        drawTable(canvas, layout, rows, DeliveryNoteVariant.CUSTOMER, tableTop, withCheckbox = false)

        if (isLast) {
            val top = BOTTOM_LIMIT - CUSTOMER_FOOTER_MM + 6f
            canvas.drawTextMm("Die Ware wurde vollständig und ohne erkennbare Mängel erhalten.", LEFT, top, text)
            val lineY = top + 30f
            canvas.drawLineMm(LEFT, lineY, LEFT + 45f, lineY)
            canvas.drawLineMm(LEFT + 60f, lineY, RIGHT, lineY)
            canvas.drawTextMm("Datum", LEFT, lineY + 4.5f, small)
            canvas.drawTextMm("Name in Druckbuchstaben und Unterschrift", LEFT + 60f, lineY + 4.5f, small)
        }
    }

    // -------------------------------------------------------- internal variant

    private fun drawInternal(canvas: Canvas, data: DeliveryNoteRenderData, layout: Layout, rows: List<Row>, pageIndex: Int, isLast: Boolean) {
        val small = paint(9.5f)
        var tableTop = CONTINUATION_TOP

        if (pageIndex > 0) drawContinuationHeader(canvas, data, DeliveryNoteVariant.INTERNAL)
        if (pageIndex == 0) {
            var y = 22f
            canvas.drawTextMm(DeliveryNoteVariant.INTERNAL.title, LEFT, y, paint(14f, bold = true))
            canvas.drawTextMmAligned("Lieferdatum: ${data.deliveryDate.format(dateFmt)}", RIGHT, y, paint(11f, bold = true), HAlign.RIGHT)
            y += 9f
            canvas.drawTextMm("Lieferadresse", LEFT, y, small)
            y += 8f
            internalAddressLines(data).forEachIndexed { i, line ->
                canvas.drawTextMm(line, LEFT, y, if (i == 0) paint(15f, bold = true) else paint(13f))
                y += 7f
            }
            if (deliveryAddressLines(data) != null) {
                canvas.drawTextMm("Kunde: ${data.customer.name}", LEFT, y - 1f, paint(10.5f))
                y += 6f
            }
            if (data.customer.phone.isNotBlank()) {
                canvas.drawTextMm("Tel.: ${data.customer.phone}", LEFT, y, paint(13f, bold = true))
                y += 8f
            }
            val notes = internalNotesLines(data)
            if (notes.isNotEmpty()) {
                val boxTop = y - 3f
                val boxHeight = 8f + 5f * notes.size
                canvas.drawBoxMm(LEFT, boxTop, RIGHT, boxTop + boxHeight)
                canvas.drawTextMm("Hinweise zum Auftrag", LEFT + 3f, boxTop + 4.5f, paint(9f, bold = true))
                notes.forEachIndexed { i, line -> canvas.drawTextMm(line, LEFT + 3f, boxTop + 10f + i * 5f, paint(11f)) }
            }
            tableTop = layout.firstTableTopMm
        }

        drawTable(canvas, layout, rows, DeliveryNoteVariant.INTERNAL, tableTop, withCheckbox = true)

        if (isLast) {
            val top = BOTTOM_LIMIT - INTERNAL_FOOTER_MM + 4f
            canvas.drawTextMm("Anmerkungen Fahrer", LEFT, top, small)
            for (i in 1..3) canvas.drawLineMm(LEFT, top + i * 8f, RIGHT, top + i * 8f, light = true)
            val sigY = top + 40f
            canvas.drawTextMm("Geliefert am:", LEFT, sigY, paint(10.5f))
            canvas.drawLineMm(LEFT + 26f, sigY, LEFT + 66f, sigY)
            canvas.drawTextMm("Uhrzeit:", LEFT + 76f, sigY, paint(10.5f))
            canvas.drawLineMm(LEFT + 94f, sigY, LEFT + 124f, sigY)
        }
    }

    // ----------------------------------------------------------------- shared

    /** Pages after the first carry only a one-line header so the table can use the space. */
    private fun drawContinuationHeader(canvas: Canvas, data: DeliveryNoteRenderData, variant: DeliveryNoteVariant) {
        canvas.drawTextMm("${variant.title} · ${data.customer.name} (Fortsetzung)", LEFT, 22f, paint(11f, bold = true))
        canvas.drawTextMmAligned("Lieferdatum: ${data.deliveryDate.format(dateFmt)}", RIGHT, 22f, paint(10f), HAlign.RIGHT)
    }

    private fun drawTable(canvas: Canvas, layout: Layout, rows: List<Row>, variant: DeliveryNoteVariant, top: Float, withCheckbox: Boolean) {
        if (rows.isEmpty() && top == CONTINUATION_TOP) return // footer-only page: no empty table
        val head = paint(10f, bold = true)
        val body = paint(fontSize(variant))
        val posRight = LEFT + 8f
        if (withCheckbox) {
            canvas.drawTextMm("Erl.", LEFT, top, head)
        } else {
            canvas.drawTextMmAligned("Pos.", posRight, top, head, HAlign.RIGHT)
        }
        canvas.drawTextMmAligned("Menge", layout.qtyRight, top, head, HAlign.RIGHT)
        canvas.drawTextMm("Bezeichnung", layout.descX, top, head)
        canvas.drawLineMm(LEFT, top + 2.2f, RIGHT, top + 2.2f)

        var y = top + 8f
        rows.forEachIndexed { index, row ->
            if (index > 0) {
                val separatorY = y - (lineStep(variant) + rowGap(variant)) / 2f
                canvas.drawLineMm(LEFT, separatorY, RIGHT, separatorY, light = true)
            }
            if (withCheckbox) {
                canvas.drawBoxMm(LEFT, y - 3.8f, LEFT + 4.6f, y + 0.8f)
            } else {
                canvas.drawTextMmAligned("${row.position}", posRight, y, body, HAlign.RIGHT)
            }
            canvas.drawTextMmAligned(row.quantity, layout.qtyRight, y, if (withCheckbox) paint(fontSize(variant), bold = true) else body, HAlign.RIGHT)
            row.descriptionLines.forEachIndexed { i, line -> canvas.drawTextMm(line, layout.descX, y + i * lineStep(variant), body) }
            y += row.heightMm
        }
        canvas.drawLineMm(LEFT, y - rowGap(variant), RIGHT, y - rowGap(variant))
    }

    private fun customerAddressLines(customer: Customer): List<String> = listOfNotNull(
        Address.streetLine(customer.street, customer.houseNumber).ifBlank { null },
        "${customer.postalCode} ${customer.city}".trim().ifBlank { null },
        customer.country.takeIf { it.isNotBlank() && it != "Deutschland" }
    )

    /** Null (→ not drawn) unless the order explicitly has a delivery address different from the customer's. */
    private fun deliveryAddressLines(data: DeliveryNoteRenderData): List<String>? {
        if (!data.deliveryAddressEnabled) return null
        return listOfNotNull(
            data.deliveryName.ifBlank { null },
            Address.streetLine(data.deliveryStreet, data.deliveryHouseNumber).ifBlank { null },
            "${data.deliveryPostalCode} ${data.deliveryCity}".trim().ifBlank { null }
        ).takeIf { it.isNotEmpty() }
    }

    /** Breaks [text] into lines that fit [maxWidthMm] (words longer than a line are kept whole). */
    private fun wrapLines(text: String, p: Paint, maxWidthMm: Float): List<String> {
        val maxWidthPt = mmToPt(maxWidthMm)
        val out = mutableListOf<String>()
        for (paragraph in text.split("\n")) {
            var line = ""
            for (word in paragraph.split(" ").filter { it.isNotEmpty() }) {
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (p.measureText(candidate) > maxWidthPt && line.isNotEmpty()) { out += line; line = word } else line = candidate
            }
            out += line
        }
        return out.ifEmpty { listOf("") }
    }

    private fun paint(sizePt: Float, bold: Boolean = false): Paint = Paint().apply {
        isAntiAlias = true
        textSize = sizePt
        color = Color.BLACK
        typeface = android.graphics.Typeface.create(
            android.graphics.Typeface.DEFAULT,
            if (bold) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL
        )
    }

    private fun Canvas.drawTextMm(text: String, xMm: Float, yMm: Float, p: Paint) {
        drawText(text, mmToPt(xMm), mmToPt(yMm), p)
    }

    private fun Canvas.drawTextMmAligned(text: String, xMm: Float, yMm: Float, p: Paint, align: HAlign) {
        val xPt = mmToPt(xMm)
        val width = p.measureText(text)
        val drawX = when (align) {
            HAlign.LEFT -> xPt
            HAlign.CENTER -> xPt - width / 2f
            HAlign.RIGHT -> xPt - width
        }
        drawText(text, drawX, mmToPt(yMm), p)
    }

    private fun Canvas.drawLineMm(x1Mm: Float, y1Mm: Float, x2Mm: Float, y2Mm: Float, light: Boolean = false) {
        val p = Paint().apply { color = if (light) Color.rgb(200, 200, 200) else Color.DKGRAY; strokeWidth = if (light) 0.4f else 0.75f }
        drawLine(mmToPt(x1Mm), mmToPt(y1Mm), mmToPt(x2Mm), mmToPt(y2Mm), p)
    }

    private fun Canvas.drawBoxMm(leftMm: Float, topMm: Float, rightMm: Float, bottomMm: Float) {
        val p = Paint().apply { color = Color.DKGRAY; strokeWidth = 0.75f; style = Paint.Style.STROKE }
        drawRect(mmToPt(leftMm), mmToPt(topMm), mmToPt(rightMm), mmToPt(bottomMm), p)
    }
}
