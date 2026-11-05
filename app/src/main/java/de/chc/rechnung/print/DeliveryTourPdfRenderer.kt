package de.chc.rechnung.print

import android.graphics.Canvas
import android.graphics.pdf.PdfDocument
import de.chc.rechnung.data.BusinessSettings
import de.chc.rechnung.data.HAlign
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One position to load: [text] is the printed description, already including characteristics. */
data class TourItem(val text: String, val quantity: Double, val unit: String)

/** One delivery on the tour, in driving order. */
data class TourStop(
    val deliveryNoteNumber: String,
    val customerName: String,
    /** Where to drive to: the delivery address if the order has one, else the customer's address. */
    val addressLines: List<String>,
    val phone: String,
    val items: List<TourItem>,
    val notes: String
)

data class DeliveryTourRenderData(
    val date: LocalDate,
    val business: BusinessSettings,
    val stops: List<TourStop>
) {
    val fileBaseName: String get() = "Tourenliste_$date"

    /** Everything that goes on the truck: the same product and unit across all stops added up, in order of first appearance. */
    val loadSummary: List<TourItem>
        get() {
            val sums = LinkedHashMap<Pair<String, String>, TourItem>()
            for (item in stops.flatMap { it.items }) {
                val key = item.text.trim().lowercase(Locale.GERMANY) to item.unit.trim().lowercase(Locale.GERMANY)
                val soFar = sums[key]
                sums[key] = if (soFar == null) item else soFar.copy(quantity = soFar.quantity + item.quantity)
            }
            return sums.values.toList()
        }
}

/**
 * Internal tour overview (Tourenliste): one row per stop with address, phone, goods and
 * hints, a tick box per stop, and a loading summary on top. A4 portrait, multi-page.
 */
object DeliveryTourPdfRenderer {

    private const val PAGE_W_MM = 210f
    private const val PAGE_H_MM = 297f
    private const val LEFT = 22f
    private const val RIGHT = PAGE_W_MM - 20f
    private const val BOTTOM = PAGE_H_MM - 20f
    private const val CONTINUATION_TOP = 34f
    private const val STEP = 4.5f

    private const val NR_X = LEFT
    private const val WHO_X = LEFT + 9f
    private const val WHO_W = 50f
    private const val GOODS_X = WHO_X + WHO_W + 3f
    private const val GOODS_W = 52f
    private const val HINT_X = GOODS_X + GOODS_W + 3f
    private const val HINT_W = RIGHT - 7f - HINT_X

    private val dateFmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private val qtyFmt = NumberFormat.getNumberInstance(Locale.GERMANY).apply { maximumFractionDigits = 2 }

    private class Row(val number: Int, val who: List<String>, val goods: List<String>, val hints: List<String>, val heightMm: Float)

    private class Layout(val pages: List<List<Row>>, val firstTableTop: Float, val summary: List<String>)

    fun render(data: DeliveryTourRenderData): PdfDocument {
        val document = PdfDocument()
        for (index in 0 until pageCount(data)) {
            val page = document.startPage(PdfDocument.PageInfo.Builder(mmToPt(PAGE_W_MM).toInt(), mmToPt(PAGE_H_MM).toInt(), index + 1).create())
            drawPage(page.canvas, data, index)
            document.finishPage(page)
        }
        return document
    }

    fun pageCount(data: DeliveryTourRenderData): Int = layout(data).pages.size

    fun drawPage(canvas: Canvas, data: DeliveryTourRenderData, pageIndex: Int = 0) {
        val layout = layout(data)
        val rows = layout.pages.getOrNull(pageIndex) ?: return
        var top = CONTINUATION_TOP
        if (pageIndex == 0) {
            canvas.drawTextMm("Tourenliste", LEFT, 22f, paint(15f, bold = true))
            canvas.drawTextMmAligned("Datum: ${data.date.format(dateFmt)}", RIGHT, 22f, paint(11f, bold = true), HAlign.RIGHT)
            val stops = if (data.stops.size == 1) "1 Stopp" else "${data.stops.size} Stopps"
            canvas.drawTextMm(listOfNotNull(stops, data.business.businessName.ifBlank { null }).joinToString(" · "), LEFT, 28f, paint(9.5f))
            if (layout.summary.isNotEmpty()) {
                canvas.drawTextMm("Beladung gesamt", LEFT, 38f, paint(10f, bold = true))
                layout.summary.forEachIndexed { i, line -> canvas.drawTextMm(line, LEFT, 38f + 5.5f + i * STEP, paint(10f)) }
            }
            top = layout.firstTableTop
        } else {
            canvas.drawTextMm("Tourenliste (Fortsetzung)", LEFT, 22f, paint(11f, bold = true))
            canvas.drawTextMmAligned("Datum: ${data.date.format(dateFmt)}", RIGHT, 22f, paint(10f), HAlign.RIGHT)
        }

        val head = paint(10f, bold = true)
        canvas.drawTextMm("Nr.", NR_X, top, head)
        canvas.drawTextMm("Kunde / Adresse", WHO_X, top, head)
        canvas.drawTextMm("Ware", GOODS_X, top, head)
        canvas.drawTextMm("Hinweise", HINT_X, top, head)
        canvas.drawTextMm("Erl.", RIGHT - 6f, top, head)
        canvas.drawLineMm(LEFT, top + 2.2f, RIGHT, top + 2.2f)

        val text = paint(9.5f)
        val bold = paint(9.5f, bold = true)
        var y = top + 8f
        rows.forEachIndexed { index, row ->
            if (index > 0) canvas.drawLineMm(LEFT, y - 4.4f, RIGHT, y - 4.4f, light = true)
            canvas.drawTextMm("${row.number}", NR_X, y, paint(11f, bold = true))
            row.who.forEachIndexed { i, line -> canvas.drawTextMm(line, WHO_X, y + i * STEP, if (i == 0) bold else text) }
            row.goods.forEachIndexed { i, line -> canvas.drawTextMm(line, GOODS_X, y + i * STEP, text) }
            row.hints.forEachIndexed { i, line -> canvas.drawTextMm(line, HINT_X, y + i * STEP, text) }
            canvas.drawBoxMm(RIGHT - 5f, y - 3.6f, RIGHT, y + 1f)
            y += row.heightMm
        }
        canvas.drawLineMm(LEFT, y - 4.4f, RIGHT, y - 4.4f)

        if (layout.pages.size > 1) {
            canvas.drawTextMmAligned("Seite ${pageIndex + 1} von ${layout.pages.size}", RIGHT, PAGE_H_MM - 10f, paint(8.5f), HAlign.RIGHT)
        }
    }

    private fun layout(data: DeliveryTourRenderData): Layout {
        val text = paint(9.5f)
        val bold = paint(9.5f, bold = true)
        val rows = data.stops.mapIndexed { index, stop ->
            val who = wrapLines(stop.customerName, bold, WHO_W).take(2) + stop.addressLines.flatMap { wrapLines(it, text, WHO_W) } +
                listOfNotNull(stop.phone.ifBlank { null }?.let { "Tel.: $it" })
            val goods = stop.items.flatMap { wrapLines("${qtyFmt.format(it.quantity)} ${it.unit} ${it.text}".trim(), text, GOODS_W) }
            val hints = (listOfNotNull(stop.deliveryNoteNumber.ifBlank { null }?.let { "Liefer-Nr. $it" }) +
                (if (stop.notes.isBlank()) emptyList() else wrapLines(stop.notes.trim(), text, HINT_W)))
            Row(index + 1, who, goods, hints, maxOf(who.size, goods.size, hints.size, 1) * STEP + 4f)
        }

        val summary = data.loadSummary.flatMap { wrapLines("${qtyFmt.format(it.quantity)} ${it.unit} ${it.text}".trim(), paint(10f), RIGHT - LEFT) }
        val firstTop = if (summary.isEmpty()) 38f else 38f + 5.5f + summary.size * STEP + 6f

        val pages = mutableListOf<MutableList<Row>>(mutableListOf())
        var y = firstTop + 8f
        for (row in rows) {
            if (y + row.heightMm > BOTTOM && pages.last().isNotEmpty()) {
                pages += mutableListOf<Row>()
                y = CONTINUATION_TOP + 8f
            }
            pages.last() += row
            y += row.heightMm
        }
        return Layout(pages, firstTop, summary)
    }
}
