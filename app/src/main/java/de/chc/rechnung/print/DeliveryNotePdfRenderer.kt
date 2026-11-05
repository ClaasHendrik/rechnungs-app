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

/**
 * The Lieferschein number is derived from the order's database id, so it needs no extra
 * column or counter (and no schema migration): stable, unique, never reused. It is not a
 * gap-free series, which a delivery note does not require.
 */
object DeliveryNoteNumbers {
    fun forOrder(orderId: Long): String = "L-" + orderId.toString().padStart(4, '0')
}

/** Everything the delivery-note renderer needs about one order; assembled by [DeliveryNoteRenderDataLoader]. */
data class DeliveryNoteRenderData(
    val customer: Customer,
    val business: BusinessSettings,
    val orderDate: LocalDate,
    /** Printed as "Datum": the day it was delivered, or today for a note printed ahead of the trip. */
    val deliveryDate: LocalDate,
    val lineItems: List<OrderLineItem>,
    /** Printed as "Liefer-Nr."; see [DeliveryNoteNumbers]. Blank = not printed. */
    val deliveryNoteNumber: String = "",
    /** The customer's own order number, printed as "Bestell-Nr." when set. */
    val customerReference: String = "",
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
 * paper form to line up with, so page size and layout are fixed here. The customer variant
 * follows the usual German Lieferschein layout (business name / logo area, sender line,
 * recipient left, number/date block right, intro sentence, Pos. / Bezeichnung / Menge /
 * Einheit table, business footer). Multi-page when the positions do not fit; the
 * signature / remarks block always sits at the bottom of the last page.
 */
object DeliveryNotePdfRenderer {

    private const val PAGE_W_MM = 210f
    private const val PAGE_H_MM = 297f
    private const val LEFT = 22f
    private const val RIGHT = PAGE_W_MM - 20f
    private const val CONTINUATION_TOP = 34f
    private const val CUSTOMER_FOOTER_MM = 44f
    private const val INTERNAL_FOOTER_MM = 52f
    private const val BUSINESS_FOOTER_TOP = 262f
    private const val INTRO = "Wir bedanken uns für die gute Zusammenarbeit und liefern Ihnen wie vereinbart folgende Waren:"

    private val dateFmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private val qtyFmt = NumberFormat.getNumberInstance(Locale.GERMANY).apply { maximumFractionDigits = 2 }
    private val qtyFmt2 = NumberFormat.getNumberInstance(Locale.GERMANY).apply { minimumFractionDigits = 2; maximumFractionDigits = 2 }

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

    private class RowLine(val text: String, val detail: Boolean)

    private class Row(val position: Int, val quantity: String, val unit: String, val lines: List<RowLine>, val heightMm: Float)

    private class Layout(val pages: List<List<Row>>, val firstTableTopMm: Float, val cols: Columns)

    /** [unitX] is null where quantity and unit are printed together (driver sheet). */
    private class Columns(val posRight: Float, val descX: Float, val qtyRight: Float, val unitX: Float?, val descWidthMm: Float)

    private fun columns(variant: DeliveryNoteVariant) = when (variant) {
        DeliveryNoteVariant.CUSTOMER -> Columns(posRight = LEFT + 8f, descX = LEFT + 14f, qtyRight = RIGHT - 30f, unitX = RIGHT - 26f, descWidthMm = RIGHT - 30f - 18f - (LEFT + 14f))
        DeliveryNoteVariant.INTERNAL -> Columns(posRight = LEFT + 8f, descX = LEFT + 40f, qtyRight = LEFT + 34f, unitX = null, descWidthMm = RIGHT - (LEFT + 40f))
    }

    /** Lowest y (mm) the table may reach; the customer note keeps room for the business footer. */
    private fun bottomLimit(variant: DeliveryNoteVariant) = if (variant == DeliveryNoteVariant.CUSTOMER) 252f else PAGE_H_MM - 20f
    private fun fontSize(variant: DeliveryNoteVariant) = if (variant == DeliveryNoteVariant.INTERNAL) 11.5f else 10.5f
    private fun lineStep(variant: DeliveryNoteVariant) = if (variant == DeliveryNoteVariant.INTERNAL) 5.6f else 4.8f
    private fun rowGap(variant: DeliveryNoteVariant) = if (variant == DeliveryNoteVariant.INTERNAL) 4.4f else 3.4f

    /** Where the first table header sits; depends on how tall the address / notes blocks above it are. */
    private fun firstTableTop(data: DeliveryNoteRenderData, variant: DeliveryNoteVariant): Float = when (variant) {
        DeliveryNoteVariant.CUSTOMER -> customerHeadingY(data) + 11f + 5f * (introLines().size - 1) + 10f
        DeliveryNoteVariant.INTERNAL -> internalHeaderBottom(data) + 6f
    }

    private fun introLines(): List<String> = wrapLines(INTRO, paint(10f), RIGHT - LEFT)

    /** Baseline of the "Lieferschein" heading: below the recipient block and, if present, the delivery address. */
    private fun customerHeadingY(data: DeliveryNoteRenderData): Float {
        var y = 46f + 5.5f * customerAddressLines(data.customer).size
        deliveryAddressLines(data)?.let { y += 7f + 4.6f * it.size }
        return maxOf(y + 14f, 78f)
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
        val cols = columns(variant)
        val customer = variant == DeliveryNoteVariant.CUSTOMER
        val name = paint(fontSize(variant), bold = customer)
        val detail = paint(9f)
        val step = lineStep(variant)
        val rows = data.lineItems.mapIndexed { index, item ->
            val summary = AttributeFormatter.compactSummary(AttributeJson.decode(item.attributeValuesJson), data.attributeCategories, data.attributeOptionsByCategory)
            val lines = if (customer) {
                // Name on top, the characteristics (wood, quality, …) in a smaller line below — unless the name already says it.
                wrapLines(item.description, name, cols.descWidthMm).map { RowLine(it, detail = false) } +
                    if (AttributeFormatter.isCoveredBy(item.description, summary)) emptyList()
                    else wrapLines(summary, detail, cols.descWidthMm).map { RowLine(it, detail = true) }
            } else {
                wrapLines(AttributeFormatter.describe(item.description, summary), name, cols.descWidthMm).map { RowLine(it, detail = false) }
            }
            val quantity = if (customer) qtyFmt2.format(item.quantity) else "${qtyFmt.format(item.quantity)} ${item.unit}".trim()
            Row(index + 1, quantity, if (customer) item.unit else "", lines, lines.size * step + rowGap(variant))
        }

        val limit = bottomLimit(variant)
        val footer = if (customer) CUSTOMER_FOOTER_MM else INTERNAL_FOOTER_MM
        val firstTop = firstTableTop(data, variant)
        val pages = mutableListOf<MutableList<Row>>(mutableListOf())
        var y = firstTop + 8f // below the table header
        for (row in rows) {
            if (y + row.heightMm > limit && pages.last().isNotEmpty()) {
                pages += mutableListOf<Row>()
                y = CONTINUATION_TOP + 8f
            }
            pages.last() += row
            y += row.heightMm
        }
        // The signature / remarks block must fit below the last row. If it does not, the last row moves
        // to a fresh page so the block never stands alone without a position above it.
        if (y > limit - footer && pages.last().size > 1) {
            pages += mutableListOf(pages.last().removeAt(pages.last().lastIndex))
        } else if (y > limit - footer) {
            pages += mutableListOf<Row>()
        }
        return Layout(pages, firstTop, cols)
    }

    // -------------------------------------------------------- customer variant

    private fun drawCustomer(canvas: Canvas, data: DeliveryNoteRenderData, layout: Layout, rows: List<Row>, pageIndex: Int, isLast: Boolean) {
        val small = paint(9.5f)
        val text = paint(10.5f)
        var tableTop = CONTINUATION_TOP
        if (pageIndex > 0) drawContinuationHeader(canvas, data, DeliveryNoteVariant.CUSTOMER)
        if (pageIndex == 0) {
            // Business name where a logo would sit; contact details and bank data go in the footer.
            data.business.businessName.ifBlank { null }?.let { canvas.drawTextMm(it, LEFT, 24f, paint(20f, bold = true)) }
            canvas.drawTextMm(senderLine(data.business), LEFT, 38f, paint(7f))

            // Recipient, left
            var y = 46f
            canvas.drawTextMm(data.customer.name, LEFT, y, paint(11f))
            customerAddressLines(data.customer).forEach { line -> y += 5.5f; canvas.drawTextMm(line, LEFT, y, paint(11f)) }
            deliveryAddressLines(data)?.let { block ->
                y += 7f
                canvas.drawTextMm("Lieferadresse:", LEFT, y, small)
                block.forEach { line -> y += 4.6f; canvas.drawTextMm(line, LEFT, y, small) }
            }

            // Number / date block, right
            var my = 46f
            listOfNotNull(
                data.deliveryNoteNumber.ifBlank { null }?.let { "Liefer-Nr.: $it" },
                data.customerNumber?.let { "Kunden-Nr.: $it" },
                data.customerReference.ifBlank { null }?.let { "Bestell-Nr.: $it" },
                "Auftrag vom: ${data.orderDate.format(dateFmt)}",
                "Datum: ${data.deliveryDate.format(dateFmt)}"
            ).forEach { line -> canvas.drawTextMm(line, 128f, my, paint(10f)); my += 6f }

            val heading = customerHeadingY(data)
            canvas.drawTextMm(DeliveryNoteVariant.CUSTOMER.title, LEFT, heading, paint(15f, bold = true))
            introLines().forEachIndexed { i, line -> canvas.drawTextMm(line, LEFT, heading + 11f + i * 5f, paint(10f)) }
            tableTop = layout.firstTableTopMm
        }

        drawTable(canvas, layout, rows, DeliveryNoteVariant.CUSTOMER, tableTop, withCheckbox = false)

        if (isLast) {
            val limit = bottomLimit(DeliveryNoteVariant.CUSTOMER)
            canvas.drawTextMm("Die Ware wurde vollständig und ohne erkennbare Mängel erhalten.", LEFT, limit - 36f, text)
            val lineY = limit - 12f
            canvas.drawLineMm(LEFT, lineY, LEFT + 45f, lineY)
            canvas.drawLineMm(LEFT + 60f, lineY, RIGHT, lineY)
            canvas.drawTextMm("Datum", LEFT, lineY + 4.5f, small)
            canvas.drawTextMm("Name in Druckbuchstaben und Unterschrift", LEFT + 60f, lineY + 4.5f, small)
        }
        drawBusinessFooter(canvas, data.business)
    }

    /** Small print at the bottom of every page: address and contact, then tax numbers and bank details. */
    private fun drawBusinessFooter(canvas: Canvas, b: BusinessSettings) {
        val p = paint(7.5f)
        val contact = listOfNotNull(
            b.businessName.ifBlank { null }, b.streetLine.ifBlank { null }, "${b.postalCode} ${b.city}".trim().ifBlank { null },
            b.phone.ifBlank { null }?.let { "${b.phoneLabel.ifBlank { "Tel." }}: $it" }, b.email.ifBlank { null }
        ).joinToString(" · ")
        val finance = listOfNotNull(
            b.taxNumber.ifBlank { null }?.let { "Steuernummer: $it" }, b.vatId.ifBlank { null }?.let { "USt-IdNr.: $it" },
            b.bankName.ifBlank { null }, b.iban.ifBlank { null }?.let { "IBAN: $it" }, b.bic.ifBlank { null }?.let { "BIC: $it" }
        ).joinToString(" · ")
        var y = BUSINESS_FOOTER_TOP
        for (paragraph in listOf(contact, finance).filter { it.isNotBlank() }) {
            wrapLines(paragraph, p, RIGHT - LEFT).forEach { line -> canvas.drawTextMm(line, LEFT, y, p); y += 3.6f }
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
            canvas.drawTextMmAligned("Datum: ${data.deliveryDate.format(dateFmt)}", RIGHT, y, paint(11f, bold = true), HAlign.RIGHT)
            if (data.deliveryNoteNumber.isNotBlank()) canvas.drawTextMmAligned("Liefer-Nr.: ${data.deliveryNoteNumber}", RIGHT, y + 5.5f, small, HAlign.RIGHT)
            if (data.customerReference.isNotBlank()) canvas.drawTextMmAligned("Bestell-Nr.: ${data.customerReference}", RIGHT, y + 10f, small, HAlign.RIGHT)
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
            val top = bottomLimit(DeliveryNoteVariant.INTERNAL) - INTERNAL_FOOTER_MM + 4f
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
        val number = data.deliveryNoteNumber.ifBlank { null }?.let { " $it" }.orEmpty()
        canvas.drawTextMm("${variant.title}$number · ${data.customer.name} (Fortsetzung)", LEFT, 22f, paint(11f, bold = true))
        canvas.drawTextMmAligned("Datum: ${data.deliveryDate.format(dateFmt)}", RIGHT, 22f, paint(10f), HAlign.RIGHT)
    }

    private fun drawTable(canvas: Canvas, layout: Layout, rows: List<Row>, variant: DeliveryNoteVariant, top: Float, withCheckbox: Boolean) {
        if (rows.isEmpty() && top == CONTINUATION_TOP) return // footer-only page: no empty table
        val cols = layout.cols
        val head = paint(10f, bold = true)
        val step = lineStep(variant)
        val customer = variant == DeliveryNoteVariant.CUSTOMER
        if (withCheckbox) canvas.drawTextMm("Erl.", LEFT, top, head) else canvas.drawTextMmAligned("Pos.", cols.posRight, top, head, HAlign.RIGHT)
        canvas.drawTextMmAligned("Menge", cols.qtyRight, top, head, HAlign.RIGHT)
        cols.unitX?.let { canvas.drawTextMm("Einheit", it, top, head) }
        canvas.drawTextMm("Bezeichnung", cols.descX, top, head)
        canvas.drawLineMm(LEFT, top + 2.2f, RIGHT, top + 2.2f)

        val name = paint(fontSize(variant), bold = customer)
        val detail = paint(9f).apply { color = Color.DKGRAY }
        var y = top + 8f
        rows.forEachIndexed { index, row ->
            if (index > 0) {
                val separatorY = y - (step + rowGap(variant)) / 2f
                canvas.drawLineMm(LEFT, separatorY, RIGHT, separatorY, light = true)
            }
            if (withCheckbox) canvas.drawBoxMm(LEFT, y - 3.8f, LEFT + 4.6f, y + 0.8f)
            else canvas.drawTextMmAligned("${row.position}", cols.posRight, y, paint(fontSize(variant)), HAlign.RIGHT)
            canvas.drawTextMmAligned(row.quantity, cols.qtyRight, y, if (withCheckbox) paint(fontSize(variant), bold = true) else paint(fontSize(variant)), HAlign.RIGHT)
            cols.unitX?.let { canvas.drawTextMm(row.unit, it, y, paint(fontSize(variant))) }
            row.lines.forEachIndexed { i, line -> canvas.drawTextMm(line.text, cols.descX, y + i * step, if (line.detail) detail else name) }
            y += row.heightMm
        }
        canvas.drawLineMm(LEFT, y - rowGap(variant), RIGHT, y - rowGap(variant))
    }

    private fun senderLine(business: BusinessSettings): String =
        listOf(business.businessName, business.streetLine, "${business.postalCode} ${business.city}".trim())
            .filter { it.isNotBlank() }.joinToString(" · ")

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
}
