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
import de.chc.rechnung.data.FieldPosition
import de.chc.rechnung.data.HAlign
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.InvoiceTemplate
import de.chc.rechnung.data.LineItemColumn
import de.chc.rechnung.data.LineItemColumnKey
import de.chc.rechnung.data.TemplateField
import de.chc.rechnung.data.TemplateJson
import de.chc.rechnung.data.TemplateMode
import de.chc.rechnung.data.FixedRow
import de.chc.rechnung.data.OverlayOptions
import de.chc.rechnung.domain.AttributeFormatter
import de.chc.rechnung.domain.InvoiceTotals
import de.chc.rechnung.domain.TaxCalculator
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Everything the renderer needs about one invoice; assembled by the screen/ViewModel from Room + DataStore data. */
data class InvoiceRenderData(
    val invoiceNumberOrDraftLabel: String,
    val invoiceDate: java.time.LocalDate,
    val performanceDate: java.time.LocalDate?,
    val paymentTermsDays: Int,
    val customer: Customer,
    val lineItems: List<InvoiceLineItem>,
    val business: BusinessSettings,
    val kleinunternehmer: Boolean,
    /** Whole-invoice discount, 0/5/10/…/50 — see [de.chc.rechnung.domain.TaxCalculator]. */
    val discountPercent: Int = 0,
    /** See [de.chc.rechnung.data.Customer.taxRelevant] — purely informational, does not affect any printed amount. */
    val taxRelevant: Boolean = true,
    /** If false, delivery happens to the customer address above and the four fields below are ignored. */
    val deliveryAddressEnabled: Boolean = false,
    val deliveryName: String = "",
    val deliveryStreet: String = "",
    val deliveryPostalCode: String = "",
    val deliveryCity: String = "",
    /** For folding a line's attribute values (e.g. "Buche, ofenfertig, 33 cm") into its printed description. */
    val attributeCategories: List<AttributeCategory> = emptyList(),
    val attributeOptionsByCategory: Map<Long, List<AttributeOption>> = emptyMap(),
    val paymentType: de.chc.rechnung.data.PaymentType = de.chc.rechnung.data.PaymentType.TRANSFER,
    /** Zahlungsziel (0.7.1); anything but DAYS prints its own sentence and ignores the due date. */
    val paymentTerms: de.chc.rechnung.data.PaymentTerms = de.chc.rechnung.data.PaymentTerms.DAYS,
    val installmentCount: Int = 1,
    val installmentInterval: de.chc.rechnung.data.InstallmentInterval = de.chc.rechnung.data.InstallmentInterval.MONTHLY,
    /** Null = invoiceDate + paymentTermsDays (invoices from before the field existed, test prints). */
    val firstDueDate: java.time.LocalDate? = null,
    /** Draft: marked "ENTWURF" on every page, no payment request, no bank details (D28). */
    val isDraft: Boolean = false,
    /** Set on a Stornorechnung: number and date of the cancelled invoice (D2). */
    val stornoOfNumber: String? = null,
    val stornoOfDate: java.time.LocalDate? = null,
    /** Customer number as printed (snapshot on finalized invoices, D15). */
    val customerNumber: String? = null,
    val deliveryHouseNumber: String = "",
    /** 730: last day of the Leistungszeitraum; null = single Leistungsdatum. */
    val performanceEndDate: java.time.LocalDate? = null,
    /** 731 (D4): this invoice's own intro text (with placeholders); null = the default text from the settings. */
    val introText: String? = null,
    /** 732: Abschlags-/Schlussrechnung, the n of a partial invoice, and the job's name. */
    val kind: de.chc.rechnung.data.InvoiceKind = de.chc.rechnung.data.InvoiceKind.NORMAL,
    val partialNo: Int? = null,
    val advanceLabel: String = "",
    /** 733: final invoice lists its partial invoices in one combined line instead of one line each. */
    val deductionsCombined: Boolean = false
) {
    /** 733: lines that deduct a partial invoice (a final invoice only). */
    val deductionItems: List<InvoiceLineItem> get() = lineItems.filter { it.deductsInvoiceId != null }
    /** 733 (layout B): a final invoice shows the whole job first and deducts the partial invoices below the totals. */
    val isFinalWithDeductions: Boolean get() = kind == de.chc.rechnung.data.InvoiceKind.FINAL && deductionItems.isNotEmpty()
    /** Lines of the item table on plain paper; in layout B without the deductions (they get their own block). */
    val tableItems: List<InvoiceLineItem> get() = if (isFinalWithDeductions) lineItems.filter { it.deductsInvoiceId == null } else lineItems
    /** 733 (UStAE 14.8 Abs. 4): a partial invoice names the *expected* date or period of the service. */
    val isPartial: Boolean get() = kind == de.chc.rechnung.data.InvoiceKind.PARTIAL
    val isStorno: Boolean get() = stornoOfNumber != null
    /** Document title: "Rechnung", "Stornorechnung" or, for drafts, "Rechnungsentwurf". */
    val title: String get() = when { isDraft -> "Rechnungsentwurf"; isStorno -> "Stornorechnung"; else -> de.chc.rechnung.domain.AdvanceInvoices.title(kind, partialNo) }
    /** 732: headline of a draft, naming its kind. */
    val draftHeadline: String get() = when (kind) {
        de.chc.rechnung.data.InvoiceKind.NORMAL -> "Rechnungsentwurf – keine gültige Rechnung"
        else -> "Entwurf ${kind.label} – keine gültige Rechnung"
    }
    /** File name without ".pdf": Rechnung_2027-001, Stornorechnung_2027-004, Entwurf_Maier_2027-01-05. */
    val fileBaseName: String get() = when {
        isDraft -> "Entwurf_" + customer.name.replace(Regex("""[^\p{L}\p{N}]+"""), "_").trim('_').take(30) + "_" + invoiceDate
        isStorno -> "Stornorechnung_$invoiceNumberOrDraftLabel"
        else -> "${kind.label}_$invoiceNumberOrDraftLabel"
    }

    val effectiveFirstDue: java.time.LocalDate get() = firstDueDate ?: invoiceDate.plusDays(paymentTermsDays.toLong())
}

/** One page of a document: lines [start, start+count) of the full list; totals only on the last page. */
data class PageSlice(val start: Int, val count: Int, val isLast: Boolean, val pageNo: Int, val pageCount: Int)

private val dateFmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")
private val eurFmt = NumberFormat.getCurrencyInstance(Locale.GERMANY)
/** "1.234,56" without currency sign, for paper forms that already print "Euro". */
private val bareFmt = NumberFormat.getNumberInstance(Locale.GERMANY).apply { minimumFractionDigits = 2; maximumFractionDigits = 2 }

/**
 * Draws an invoice into an [android.graphics.pdf.PdfDocument], either as a
 * bare overlay (OVERLAY_ON_BLANK — meant to be fed through a printer tray
 * loaded with your existing pre-printed Vordruck paper, so nothing but the
 * variable text is drawn) or as a complete standalone invoice
 * (FULL_LAYOUT — borders, header and table lines included, for plain paper).
 */
object InvoicePdfRenderer {



    fun render(template: InvoiceTemplate, data: InvoiceRenderData): PdfDocument {
        val document = PdfDocument()
        val widthPt = mmToPt(template.pageWidthMm).toInt()
        val heightPt = mmToPt(template.pageHeightMm).toInt()
        val pages = planPages(template, data)
        pages.forEachIndexed { i, slice ->
            val page = document.startPage(PdfDocument.PageInfo.Builder(widthPt, heightPt, i + 1).create())
            drawSlice(page.canvas, template, data, slice)
            document.finishPage(page)
        }
        return document
    }

    /** Number of pages this invoice needs (0.9.4: documents run over as many pages as their lines need). */
    fun pageCount(template: InvoiceTemplate, data: InvoiceRenderData): Int = planPages(template, data).size

    /** Draws page [pageIndex] (0-based) in PDF points (1/72 inch); also used for the preview and in tests. */
    fun drawPage(canvas: Canvas, template: InvoiceTemplate, data: InvoiceRenderData, pageIndex: Int = 0) {
        val pages = planPages(template, data)
        drawSlice(canvas, template, data, pages[pageIndex.coerceIn(0, pages.lastIndex)])
    }

    private fun drawSlice(canvas: Canvas, template: InvoiceTemplate, data: InvoiceRenderData, slice: PageSlice): Float {
        if (data.isDraft) drawDraftWatermark(canvas, template)
        val bottom = when (template.mode) {
            TemplateMode.OVERLAY_ON_BLANK -> drawOverlay(canvas, template, data, slice)
            TemplateMode.FULL_LAYOUT -> drawFullLayout(canvas, template, data, slice)
            TemplateMode.FORM_LAYOUT -> drawFormLayout(canvas, template, data, slice)
        }
        drawPageLabel(canvas, template.pageWidthMm, template.pageHeightMm, slice)
        return bottom
    }

    /**
     * Splits the lines into pages. Overlay: a fixed number of rows per sheet of the pre-printed form.
     * Plain layouts: measured — as many lines as fit; the last page must also hold the totals, notes
     * and bank details, which appear only there.
     */
    internal fun planPages(template: InvoiceTemplate, data: InvoiceRenderData): List<PageSlice> {
        val n = if (template.mode == TemplateMode.OVERLAY_ON_BLANK) data.lineItems.size else data.tableItems.size
        if (template.mode == TemplateMode.OVERLAY_ON_BLANK) {
            val options = TemplateJson.decodeOverlayOptions(template.overlayOptionsJson)
            val perPage = (template.lineItemsMaxRows - overlayTitleRows(data, options)).coerceAtLeast(1)
            if (options.fixedRows.isNotEmpty() || n <= perPage) return listOf(PageSlice(0, n, true, 1, 1))
            val chunks = (0 until n step perPage).map { it to minOf(perPage, n - it) }
            return chunks.mapIndexed { i, (start, count) -> PageSlice(start, count, i == chunks.lastIndex, i + 1, chunks.size) }
        }
        val scratch = Canvas(android.graphics.Bitmap.createBitmap(1, 1, android.graphics.Bitmap.Config.ARGB_8888))
        val formFooterTop = template.pageHeightMm - 36f
        val plainBottom = template.pageHeightMm - 15f
        val fits = { start: Int, count: Int, isLast: Boolean ->
            val slice = PageSlice(start, count, isLast, 1, 2)
            val end = when (template.mode) {
                TemplateMode.FORM_LAYOUT -> drawFormLayout(scratch, template, data, slice)
                else -> drawFullLayout(scratch, template, data, slice)
            }
            end <= if (isLast && template.mode == TemplateMode.FORM_LAYOUT) formFooterTop else plainBottom
        }
        val pages = planByMeasure(n, fits)
        val last = pages.last()
        if (n == 0 || fits(last.start, last.count, true)) return pages
        // The totals block (e.g. a final invoice's deduction table) does not fit even below a
        // single line: put all lines on pages of their own and the totals on a page without a table,
        // instead of letting the closing text run into the footer.
        val itemPages = planByMeasure(n) { start, count, _ -> count <= 1 || fits(start, count, false) }
            .map { it.start to it.count }
        val all = itemPages.map { (s, c) -> Triple(s, c, false) } + Triple(n, 0, true)
        return all.mapIndexed { i, (s, c, isLast) -> PageSlice(s, c, isLast, i + 1, all.size) }
    }

    /** Generic page planner used by invoices, offers and delivery notes. */
    internal fun planByMeasure(n: Int, fits: (start: Int, count: Int, isLast: Boolean) -> Boolean): List<PageSlice> {
        val ranges = mutableListOf<Triple<Int, Int, Boolean>>()
        var start = 0
        while (true) {
            val remaining = n - start
            if (remaining <= 1 || fits(start, remaining, true)) { ranges += Triple(start, remaining, true); break }
            var k = 1
            while (k + 1 < remaining && fits(start, k + 1, false)) k++
            ranges += Triple(start, k, false)
            start += k
        }
        return ranges.mapIndexed { i, (s, c, last) -> PageSlice(s, c, last, i + 1, ranges.size) }
    }

    /** "Seite 1 von 2 · Fortsetzung auf der nächsten Seite" at the bottom; nothing on a single-page document. */
    internal fun drawPageLabel(canvas: Canvas, pageWidthMm: Float, pageHeightMm: Float, slice: PageSlice) {
        if (slice.pageCount <= 1) return
        val text = "Seite ${slice.pageNo} von ${slice.pageCount}" + if (!slice.isLast) " · Fortsetzung auf der nächsten Seite" else ""
        canvas.drawTextMmAligned(text, pageWidthMm - 20f, pageHeightMm - 8f, paint(8.5f), HAlign.RIGHT)
    }

    /** Large light-grey diagonal "ENTWURF" across the page, drawn first so the text stays readable on top. */
    private fun drawDraftWatermark(canvas: Canvas, template: InvoiceTemplate) {
        val p = paint(96f, bold = true).apply { color = Color.argb(40, 0, 0, 0); textAlign = Paint.Align.CENTER }
        val cx = mmToPt(template.pageWidthMm / 2f)
        val cy = mmToPt(template.pageHeightMm / 2f)
        canvas.save()
        canvas.rotate(-35f, cx, cy)
        canvas.drawText("ENTWURF", cx, cy + 30f, p)
        canvas.restore()
    }

    private const val DRAFT_NOTE = "Dies ist keine Rechnung. Die Rechnung erhalten Sie nach Abschluss."

    private fun stornoLine(data: InvoiceRenderData): String =
        "Storno zur Rechnung Nr. ${data.stornoOfNumber}" + (data.stornoOfDate?.let { " vom ${it.format(dateFmt)}" } ?: "") + "."

    // ---------------------------------------------------------------- overlay

    private fun drawOverlay(canvas: Canvas, template: InvoiceTemplate, data: InvoiceRenderData, slice: PageSlice): Float {
        val positions = TemplateJson.decodeFieldPositions(template.fieldPositionsJson)
        val columns = TemplateJson.decodeColumns(template.lineItemColumnsJson)
        val totals = TaxCalculator.calculateInvoiceTotals(data.lineItems, data.kleinunternehmer, data.discountPercent)
        val options = TemplateJson.decodeOverlayOptions(template.overlayOptionsJson)
        fun amount(v: java.math.BigDecimal) = if (options.bareAmounts) bareFmt.format(v) else eurFmt.format(v)

        fun draw(field: TemplateField, text: String?) {
            if (text.isNullOrBlank()) return
            val pos = positions[field] ?: return
            drawText(canvas, text, pos, options.lineSpacingMm)
        }

        draw(TemplateField.INVOICE_DATE_SHORT, data.invoiceDate.format(DateTimeFormatter.ofPattern("dd.MM")))
        draw(TemplateField.INVOICE_NUMBER_SHORT, de.chc.rechnung.domain.InvoiceNumbers.runningPart(data.invoiceNumberOrDraftLabel))
        draw(TemplateField.INVOICE_NUMBER_COMPACT, de.chc.rechnung.domain.InvoiceNumbers.compact(data.invoiceNumberOrDraftLabel))

        draw(TemplateField.SENDER_LINE, senderLine(data.business))
        draw(TemplateField.CUSTOMER_NAME, data.customer.name)
        draw(TemplateField.CUSTOMER_NUMBER, data.customerNumber)
        draw(TemplateField.CUSTOMER_ADDRESS, customerAddressBlock(data.customer))
        draw(TemplateField.DELIVERY_ADDRESS, deliveryAddressBlock(data))
        draw(TemplateField.INVOICE_NUMBER, data.invoiceNumberOrDraftLabel)
        draw(TemplateField.INVOICE_DATE, data.invoiceDate.format(dateFmt))
        draw(TemplateField.PERFORMANCE_DATE, (if (data.isPartial) "voraussichtl. " else "") + performanceText(data))
        // 733: the paper form has its own printed title ("Rechnung"); the kind and the job go into the first row
        // of the item table, followed by an empty row, and the items move down by two rows.
        val titleRows = overlayTitleRows(data, options)
        val rowsTop = template.lineItemsStartYMm + titleRows * template.lineItemsRowHeightMm
        if (titleRows > 0) positions[TemplateField.LINE_ITEMS_TABLE]?.let { anchor ->
            val descX = columns[LineItemColumnKey.DESCRIPTION]?.let { columnX(anchor.xMm, it) } ?: anchor.xMm
            drawText(canvas, overlayTitleText(data), FieldPosition(descX, template.lineItemsStartYMm, anchor.fontSizePt))
        }
        if (!slice.isLast) {
            // Continuation sheet: header fields again, the rows of this page, no totals or payment block.
            positions[TemplateField.LINE_ITEMS_TABLE]?.let { anchor ->
                drawLineItemRows(canvas, anchor.xMm, rowsTop, template.lineItemsRowHeightMm, slice.count, columns,
                    data.lineItems.subList(slice.start, slice.start + slice.count), anchor.fontSizePt, data.kleinunternehmer,
                    data.attributeCategories, data.attributeOptionsByCategory)
            }
            return rowsTop + slice.count * template.lineItemsRowHeightMm
        }
        if (!data.isDraft && !data.isStorno) draw(TemplateField.PAYMENT_TERMS, paymentTermsText(data, totals.grossTotal))
        draw(
            TemplateField.SUBTOTAL,
            if (options.bareAmounts) amount(if (totals.discountPercent > 0) totals.netSubtotalBeforeDiscount else totals.netSubtotal)
            else "Netto: ${eurFmt.format(totals.netSubtotal)}"
        )
        // Only meaningful (and only drawn) if this field was actually
        // calibrated to a position on the paper form — most existing
        // Vordruck templates won't have a printed "Rabatt" line, so this is
        // simply skipped for them, same as any other uncalibrated field.
        draw(TemplateField.DISCOUNT, if (options.bareAmounts && totals.discountPercent > 0) "-" + amount(totals.discountAmount) else discountLine(totals))
        draw(TemplateField.TAX_AMOUNT, if (options.bareAmounts) amount(totals.taxTotal) else taxLine(totals))
        draw(TemplateField.TOTAL, if (options.bareAmounts) amount(totals.grossTotal) else "Gesamt: ${eurFmt.format(totals.grossTotal)}")
        draw(TemplateField.TAX_NOTE, taxNote(data))
        if (!data.isDraft) draw(TemplateField.BANK_DETAILS, bankDetailsBlock(data.business))

        val tableAnchor = positions[TemplateField.LINE_ITEMS_TABLE]
        if (tableAnchor != null && options.fixedRows.isNotEmpty()) {
            drawFixedRows(canvas, template, data, options, columns, tableAnchor)
        } else if (tableAnchor != null) {
            drawLineItemRows(
                canvas = canvas,
                originXMm = tableAnchor.xMm,
                startYMm = rowsTop,
                rowHeightMm = template.lineItemsRowHeightMm,
                maxRows = slice.count,
                columns = columns,
                items = data.lineItems.subList(slice.start, slice.start + slice.count),
                fontSizePt = tableAnchor.fontSizePt,
                kleinunternehmer = data.kleinunternehmer,
                categories = data.attributeCategories,
                optionsByCategory = data.attributeOptionsByCategory
            )
        }
        return rowsTop + slice.count * template.lineItemsRowHeightMm
    }

    /** 733: rows the title line takes on a pre-printed form (title + one empty row); none for normal invoices
     *  and none on forms with pre-printed product rows (no free row there — documented gap). */
    private fun overlayTitleRows(data: InvoiceRenderData, options: OverlayOptions): Int =
        if (data.kind != de.chc.rechnung.data.InvoiceKind.NORMAL && !data.isStorno && options.fixedRows.isEmpty()) 2 else 0

    internal fun overlayTitleText(data: InvoiceRenderData): String =
        listOfNotNull(if (data.isDraft) "Entwurf ${data.kind.label}" else data.title, data.advanceLabel.ifBlank { null }?.let { "Vorhaben: $it" }).joinToString(" · ")

    /** 733: one printed row of the deduction block: label, net, VAT, gross (positive amounts). */
    internal data class DeductionRow(val label: String, val net: java.math.BigDecimal, val tax: java.math.BigDecimal) {
        val gross: java.math.BigDecimal get() = net + tax
    }

    /** 733: deduction rows, one per partial invoice (all its tax rates added up), or one combined row. */
    internal fun deductionRows(data: InvoiceRenderData): List<DeductionRow> {
        val per = data.deductionItems.groupBy { it.deductsInvoiceId }.values.map { ls ->
            val calc = ls.map { TaxCalculator.calculateLine(it, data.kleinunternehmer) }
            DeductionRow(
                ls.first().description.substringBefore(" (").removePrefix("abzüglich ").trim(),
                calc.fold(java.math.BigDecimal.ZERO) { a, c -> a + c.netTotal }.negate(),
                calc.fold(java.math.BigDecimal.ZERO) { a, c -> a + c.taxAmount }.negate()
            )
        }
        if (!data.deductionsCombined || per.size < 2) return per
        val refs = per.joinToString(", ") { it.label.substringAfter("Abschlagsrechnung ").trim() }
        return listOf(DeductionRow("${per.size} Abschlagsrechnungen ($refs)", per.fold(java.math.BigDecimal.ZERO) { a, r -> a + r.net }, per.fold(java.math.BigDecimal.ZERO) { a, r -> a + r.tax }))
    }

    /**
     * 733 (layout B): "Gesamtleistung" (whole job with its VAT), the partial invoices deducted with net, VAT and gross,
     * then "Noch zu zahlen". Draws from [startY] between [left] and [right]; returns the next y. [full] = totals of the
     * job lines, [due] = totals of all lines (what is owed).
     */
    internal fun drawFinalSettlement(
        canvas: Canvas, data: InvoiceRenderData, full: InvoiceTotals, due: InvoiceTotals,
        left: Float, right: Float, startY: Float, size: Float
    ): Float {
        var y = startY
        val p = paint(size); val bold = paint(size, bold = true)
        val labelX = right - 85f
        fun line(label: String, value: String, pp: Paint = p) {
            canvas.drawTextMm(label, labelX, y, pp); canvas.drawTextMmAligned(value, right, y, pp, HAlign.RIGHT); y += size * 0.55f
        }
        val ku = data.kleinunternehmer
        if (!ku) {
            line("Gesamtleistung netto:", eurFmt.format(full.netSubtotal))
            for ((rate, amount) in full.taxByRate) line("zzgl. ${(rate.rate * 100).toInt()} % USt.:", eurFmt.format(amount))
        }
        line("Gesamtleistung${if (ku) "" else " brutto"}:", eurFmt.format(full.grossTotal), bold)
        y += size * 0.5f
        // Deduction table: label | netto | USt | brutto (Kleinunternehmer: label | Betrag)
        val cGross = right; val cTax = right - 24f; val cNet = right - 50f
        canvas.drawTextMm("abzüglich", left, y, bold)
        if (ku) canvas.drawTextMmAligned("Betrag", cGross, y, bold, HAlign.RIGHT)
        else { canvas.drawTextMmAligned("netto", cNet, y, bold, HAlign.RIGHT); canvas.drawTextMmAligned("USt", cTax, y, bold, HAlign.RIGHT); canvas.drawTextMmAligned("brutto", cGross, y, bold, HAlign.RIGHT) }
        canvas.drawLineMm(left, y + 1.8f, right, y + 1.8f)
        y += size * 0.62f
        val rows = deductionRows(data)
        val labelWidth = (if (ku) cGross - 30f else cNet - 24f) - left
        fun row(r: DeductionRow, pp: Paint) {
            val lines = wrapLines(r.label, pp, labelWidth)
            lines.forEachIndexed { i, l -> canvas.drawTextMm(l, left, y + i * size * 0.45f, pp) }
            if (ku) canvas.drawTextMmAligned(eurFmt.format(r.gross), cGross, y, pp, HAlign.RIGHT)
            else {
                canvas.drawTextMmAligned(eurFmt.format(r.net), cNet, y, pp, HAlign.RIGHT)
                canvas.drawTextMmAligned(eurFmt.format(r.tax), cTax, y, pp, HAlign.RIGHT)
                canvas.drawTextMmAligned(eurFmt.format(r.gross), cGross, y, pp, HAlign.RIGHT)
            }
            y += (lines.size - 1) * size * 0.45f + size * 0.58f
        }
        rows.forEach { row(it, p) }
        if (rows.size > 1) {
            canvas.drawLineMm(left, y - size * 0.38f, right, y - size * 0.38f, light = true)
            row(DeductionRow("Summe der Abschläge", rows.fold(java.math.BigDecimal.ZERO) { a, r -> a + r.net }, rows.fold(java.math.BigDecimal.ZERO) { a, r -> a + r.tax }), bold)
        }
        canvas.drawLineMm(left, y - size * 0.38f, right, y - size * 0.38f)
        y += size * 0.3f
        if (!ku) {
            line("Noch zu zahlen netto:", eurFmt.format(due.netSubtotal))
            for ((rate, amount) in due.taxByRate) line("zzgl. ${(rate.rate * 100).toInt()} % USt.:", eurFmt.format(amount))
        }
        line("Noch zu zahlen:", eurFmt.format(due.grossTotal), paint(size + 1f, bold = true))
        return y
    }

    /**
     * Paper forms with pre-printed rows ("Nadelholz", "Buchenholz", …): each
     * invoice line goes into the first row whose keyword it contains (the
     * fallback row otherwise); lines in the same row are added up. The unit
     * price is printed only if all lines in the row share it.
     */
    private fun drawFixedRows(
        canvas: Canvas, template: InvoiceTemplate, data: InvoiceRenderData, options: OverlayOptions,
        columns: Map<LineItemColumnKey, LineItemColumn>, anchor: FieldPosition
    ) {
        val rows = options.fixedRows
        val fallback = rows.indexOfFirst { it.fallback }
        val grouped = data.lineItems.groupBy { item ->
            val summary = AttributeFormatter.compactSummary(AttributeJson.decode(item.attributeValuesJson), data.attributeCategories, data.attributeOptionsByCategory)
            val text = "${item.description} $summary".lowercase(Locale.GERMANY)
            val desc = item.description.trim().lowercase(Locale.GERMANY)
            rows.indices.firstOrNull { i ->
                val r = rows[i]
                !r.fallback && r.keywords.any { kw ->
                    val k = kw.lowercase(Locale.GERMANY)
                    if (r.matchAtStart) desc.startsWith(k) else text.contains(k)
                }
            } ?: fallback
        }
        val qtyFmt = NumberFormat.getNumberInstance(Locale.GERMANY).apply { maximumFractionDigits = 2 }
        fun amount(v: java.math.BigDecimal) = if (options.bareAmounts) bareFmt.format(v) else eurFmt.format(v)
        for ((rowIndex, items) in grouped) {
            if (rowIndex < 0) continue
            val row = rows[rowIndex]
            val y = template.lineItemsStartYMm + rowIndex * template.lineItemsRowHeightMm
            fun put(key: LineItemColumnKey, text: String) {
                val col = columns[key] ?: return
                drawText(canvas, text, FieldPosition(columnX(anchor.xMm, col), y, anchor.fontSizePt, align = col.align))
            }
            val qty = items.sumOf { it.quantity }
            val unit = items.map { it.unit }.distinct().singleOrNull().orEmpty()
            val total = items.fold(java.math.BigDecimal.ZERO) { acc, it -> acc + TaxCalculator.calculateLine(it, data.kleinunternehmer).netTotal }
            put(LineItemColumnKey.QUANTITY, (qtyFmt.format(qty) + " " + unit.takeIf { it != "Stück" && it != "pauschal" }.orEmpty()).trim())
            val prices = items.map { it.unitPriceNet }.distinct()
            if (row.showUnitPrice && prices.size == 1) put(LineItemColumnKey.UNIT_PRICE, amount(java.math.BigDecimal.valueOf(prices.single())))
            put(LineItemColumnKey.LINE_TOTAL, amount(total))
        }
    }

    // ------------------------------------------------------------ form layout

    /**
     * Complete invoice on plain paper, modelled on the paper invoice form:
     * letterhead left + contact right, "Kunde:" block, "Rechnung" with number
     * and date, an intro sentence, a Menge / Sorte / Einzelpreis / Gesamtpreis
     * table with only the lines actually sold, Gesamtsumme / Rechnungsbetrag,
     * tax and payment notes, closing text, bank details bottom left and a
     * confirmation line bottom right. All business texts come from Optionen.
     */
    private fun drawFormLayout(canvas: Canvas, template: InvoiceTemplate, data: InvoiceRenderData, slice: PageSlice): Float {
        val b = data.business
        val totals = TaxCalculator.calculateInvoiceTotals(data.lineItems, data.kleinunternehmer, data.discountPercent)
        val left = 22f
        val right = template.pageWidthMm - 20f
        val midX = 108f
        val text = paint(10.5f)
        val small = paint(9.5f)

        // Letterhead
        var y = 22f
        listOfNotNull(
            b.businessName.ifBlank { null },
            b.streetLine.ifBlank { null },
            "${b.postalCode} ${b.city}".trim().ifBlank { null }
        ).forEachIndexed { i, line -> canvas.drawTextMm(line, left, y + i * 5f, if (i == 0) paint(11f, bold = true) else text) }
        var ry = 22f
        listOfNotNull(
            b.email.ifBlank { null }?.let { "E-Mail: $it" },
            b.phone.ifBlank { null }?.let { "${b.phoneLabel.ifBlank { "Tel." }}: $it" },
            b.headerExtraLine.ifBlank { null }
        ).forEach { line -> canvas.drawTextMm(line, midX, ry, small); ry += 4.8f }

        // Customer
        y = 45f
        canvas.drawTextMm("Kunde:", left, y, small)
        y += 6f
        canvas.drawTextMm(data.customer.name, left, y, paint(11f))
        customerAddressBlock(data.customer).split("\n").filter { it.isNotBlank() }.forEach { line ->
            y += 5.5f
            canvas.drawTextMm(line, left, y, paint(11f))
        }
        deliveryAddressBlock(data)?.let { block ->
            y += 7f
            canvas.drawTextMm("Lieferadresse:", left, y, small)
            block.split("\n").forEach { line -> y += 4.6f; canvas.drawTextMm(line, left, y, small) }
        }

        // Invoice heading + date
        y = maxOf(y + 14f, 88f)
        canvas.drawTextMm(if (data.isDraft) data.draftHeadline else data.title, left, y, paint(14f, bold = true))
        canvas.drawTextMmAligned("Datum: ${data.invoiceDate.format(dateFmt)}", right, y, text, HAlign.RIGHT)
        y += 6.5f
        canvas.drawTextMm(if (data.isDraft) "Rechnungsnr.: wird beim Abschluss vergeben" else "Rechnungsnr.: ${data.invoiceNumberOrDraftLabel}", left, y, text)
        data.customerNumber?.let { canvas.drawTextMmAligned("Kundennr.: $it", right, y, text, HAlign.RIGHT) }
        if (data.isStorno) { y += 6f; canvas.drawTextMm(stornoLine(data), left, y, text) }
        advanceLine(data)?.let { y += 6f; canvas.drawTextMm(it, left, y, text) }
        y += 11f
        if (!data.isStorno) introTextFor(data)?.let { intro ->
            wrapLines(intro, text, right - left).forEach { canvas.drawTextMm(it, left, y, text); y += 5.2f }
            y += 4.8f
        }

        // Table: Menge | Sorte | Einzelpreis | Gesamtpreis — only lines actually sold
        // (none on a totals-only last page, see planPages)
        if (slice.count > 0) {
        val colQtyRight = left + 20f
        val colDesc = left + 25f
        val colPriceRight = 150f
        val colTotalRight = right
        val head = paint(10f, bold = true)
        canvas.drawTextMmAligned("Menge", colQtyRight, y, head, HAlign.RIGHT)
        canvas.drawTextMm("Sorte", colDesc, y, head)
        canvas.drawTextMmAligned("Einzelpreis", colPriceRight, y, head, HAlign.RIGHT)
        canvas.drawTextMmAligned("Gesamtpreis", colTotalRight, y, head, HAlign.RIGHT)
        canvas.drawLineMm(left, y + 2.2f, right, y + 2.2f)
        y += 8f
        val qtyFmt = NumberFormat.getNumberInstance(Locale.GERMANY).apply { maximumFractionDigits = 2 }
        // Each row is as high as its longest cell (D38): wrapped descriptions get their own lines,
        // and a light rule separates the rows.
        val descWidthMm = colPriceRight - colDesc - 26f
        val lineStep = 4.8f
        data.tableItems.subList(slice.start, slice.start + slice.count).forEachIndexed { index, item ->
            val calc = TaxCalculator.calculateLine(item, data.kleinunternehmer)
            val summary = AttributeFormatter.compactSummary(AttributeJson.decode(item.attributeValuesJson), data.attributeCategories, data.attributeOptionsByCategory)
            val desc = AttributeFormatter.describe(item.description, summary)
            val descLines = wrapLines(desc, text, descWidthMm)
            if (index > 0) canvas.drawLineMm(left, y - 4.6f, right, y - 4.6f, light = true)
            canvas.drawTextMmAligned("${qtyFmt.format(item.quantity)} ${item.unit}".trim(), colQtyRight, y, text, HAlign.RIGHT)
            descLines.forEachIndexed { i, line -> canvas.drawTextMm(line, colDesc, y + i * lineStep, text) }
            val gross = item.grossPricing && !data.kleinunternehmer
            canvas.drawTextMmAligned(eurFmt.format(if (gross) TaxCalculator.unitGross(item) else java.math.BigDecimal.valueOf(item.unitPriceNet)), colPriceRight, y, text, HAlign.RIGHT)
            canvas.drawTextMmAligned(eurFmt.format(if (gross) calc.grossTotal else calc.netTotal), colTotalRight, y, text, HAlign.RIGHT)
            y += (descLines.size - 1) * lineStep + 7.5f
        }
        canvas.drawLineMm(left, y - 3.5f, right, y - 3.5f)
        y += 4f
        }
        if (!slice.isLast) return y

        // Totals: "Gesamtsumme" = sum of lines, "Rechnungsbetrag" = what is owed
        val labelX = 118f
        fun totalLine(label: String, value: String, bold: Boolean = false) {
            canvas.drawTextMm(label, labelX, y, paint(10.5f, bold))
            canvas.drawTextMmAligned(value, right, y, paint(10.5f, bold), HAlign.RIGHT)
            y += 6f
        }
        if (data.isFinalWithDeductions) {
            val full = TaxCalculator.calculateInvoiceTotals(data.tableItems, data.kleinunternehmer, data.discountPercent)
            y = drawFinalSettlement(canvas, data, full, totals, left, right, y, 10.5f) + 8f
        } else if (isGross(data)) {
            // 734 (D6) „Endpreise“: the gross amounts lead, the VAT is shown as contained.
            val before = data.lineItems.fold(java.math.BigDecimal.ZERO) { a, it -> a + TaxCalculator.calculateLine(it, false).grossTotal }
            if (totals.discountPercent > 0) {
                totalLine("Gesamtsumme:", eurFmt.format(before))
                totalLine("Rabatt (${totals.discountPercent} %):", "-" + eurFmt.format(before - totals.grossTotal))
            }
            totalLine(if (data.isStorno) "Stornobetrag:" else "Rechnungsbetrag:", eurFmt.format(totals.grossTotal), bold = true)
            totalLine("darin netto:", eurFmt.format(totals.netSubtotal))
            for ((rate, amount) in totals.taxByRate) totalLine("darin ${(rate.rate * 100).toInt()} % USt.:", eurFmt.format(amount))
            y += 8f
        } else {
        totalLine("Gesamtsumme:", eurFmt.format(totals.netSubtotalBeforeDiscount))
        if (totals.discountPercent > 0) totalLine("Rabatt (${totals.discountPercent} %):", "-" + eurFmt.format(totals.discountAmount))
        if (!data.kleinunternehmer) {
            if (totals.discountPercent > 0) totalLine("Netto:", eurFmt.format(totals.netSubtotal))
            for ((rate, amount) in totals.taxByRate) totalLine("zzgl. ${(rate.rate * 100).toInt()} % USt.:", eurFmt.format(amount))
        }
        y += 1.5f
        totalLine(if (data.isStorno) "Stornobetrag:" else "Rechnungsbetrag:", eurFmt.format(totals.grossTotal), bold = true)
        y += 8f
        }

        // Notes: tax, Leistungsdatum, payment
        val notes = mutableListOf<String>()
        taxNote(data)?.let { notes += it }
        b.taxNumber.ifBlank { null }?.let { notes += "Steuernummer: $it" }
        b.vatId.ifBlank { null }?.let { notes += "USt-IdNr.: $it" }
        val perf = data.performanceDate ?: data.invoiceDate
        notes += when {
            data.isPartial -> (if (data.performanceEndDate != null) "Voraussichtlicher Leistungszeitraum: " else "Voraussichtliches Leistungsdatum: ") + performanceText(data)
            data.performanceEndDate != null -> "Leistungszeitraum: ${performanceText(data)}"
            perf == data.invoiceDate -> "Rechnungsdatum entspricht dem Leistungsdatum."
            else -> "Leistungsdatum: ${perf.format(dateFmt)}"
        }
        notes.forEach { canvas.drawTextMm(it, left, y, small); y += 4.8f }
        y += 4f
        when {
            data.isDraft -> { canvas.drawTextMm(DRAFT_NOTE, left, y, paint(10.5f, bold = true)); y += 4.8f }
            data.isStorno -> { canvas.drawTextMm("Bereits gezahlte Beträge werden erstattet oder verrechnet.", left, y, small); y += 4.8f }
            else -> y = drawFormPaymentText(canvas, data, totals.grossTotal, left, y, small)
        }
        y += 6f

        // Closing
        if (!data.isStorno) placeholders(b.closingText, data).split("\n").filter { it.isNotBlank() }.forEach { canvas.drawTextMm(it, left, y, text); y += 5.2f }
        y += 5f
        canvas.drawTextMm("Mit freundlichen Grüßen", left, y, text)
        y += 5.2f
        b.businessName.ifBlank { null }?.let { canvas.drawTextMm(it, left, y, text) }

        // Footer: bank details bottom left, confirmation bottom right
        val footerY = template.pageHeightMm - 32f
        var fy = footerY
        if (!data.isDraft) listOfNotNull(
            b.bankName.ifBlank { null },
            (b.accountHolder.ifBlank { b.ownerName }).ifBlank { null },
            b.iban.ifBlank { null }?.let { "IBAN: $it" },
            b.bic.ifBlank { null }?.let { "BIC: $it" }
        ).forEach { canvas.drawTextMm(it, left, fy, small); fy += 4.6f }
        b.confirmationText.ifBlank { null }?.takeIf { !data.isDraft && !data.isStorno }?.let {
            canvas.drawLineMm(right - 70f, footerY + 4f, right, footerY + 4f)
            canvas.drawTextMmAligned(it, right, footerY + 9f, small, HAlign.RIGHT)
        }
        return y
    }

    /** Payment sentence(s) for the form layout, worded like the paper form, plus the installment list if any. */
    private fun drawFormPaymentText(canvas: Canvas, data: InvoiceRenderData, gross: java.math.BigDecimal, x: Float, startY: Float, p: Paint): Float {
        var y = startY
        val due = data.effectiveFirstDue
        val lines = mutableListOf<String>()
        val special = termsSentence(data)
        if (special != null) {
            lines += special
        } else if (data.installmentCount > 1) {
            lines += "Zahlbar in ${data.installmentCount} ${data.installmentInterval.adjective} Raten (${data.paymentType.printed}):"
            schedule(data, gross).forEach { lines += "${it.number}. Rate: ${eurFmt.format(it.amount)} fällig am ${it.dueDate.format(dateFmt)}" }
        } else {
            lines += when (data.paymentType) {
                de.chc.rechnung.data.PaymentType.CASH -> "Rechnungsbetrag ist in bar zu entrichten."
                de.chc.rechnung.data.PaymentType.TRANSFER ->
                    if (!due.isAfter(data.invoiceDate)) "Zahlbar sofort per Überweisung ohne Abzug."
                    else "Zahlbar per Überweisung bis zum ${due.format(dateFmt)} ohne Abzug."
                de.chc.rechnung.data.PaymentType.OTHER -> "Zahlbar bis zum ${due.format(dateFmt)} ohne Abzug."
            }
        }
        lines.forEach { canvas.drawTextMm(it, x, y, p); y += 4.8f }
        return y
    }

    // ------------------------------------------------------------ full layout

    private fun drawFullLayout(canvas: Canvas, template: InvoiceTemplate, data: InvoiceRenderData, slice: PageSlice): Float {
        val totals = TaxCalculator.calculateInvoiceTotals(data.lineItems, data.kleinunternehmer, data.discountPercent)
        val marginMm = 20f
        val pageWidthMm = template.pageWidthMm
        val textPaint = paint(10f)

        var yMm = 20f

        // Small sender line above the recipient address (standard DIN 5008 window-envelope layout)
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

        // Header block, top-right: business name/address + invoice meta
        val rightX = pageWidthMm - marginMm
        var ryMm = 20f
        canvas.drawTextMmAligned(data.business.businessName, rightX, ryMm, paint(11f, bold = true), HAlign.RIGHT)
        ryMm += 6f
        for (line in businessAddressBlock(data.business).split("\n")) {
            canvas.drawTextMmAligned(line, rightX, ryMm, paint(9f), HAlign.RIGHT)
            ryMm += 4.5f
        }

        yMm = maxOf(yMm, ryMm) + 12f

        canvas.drawTextMm(
            if (data.isDraft) data.draftHeadline else "${data.title} ${data.invoiceNumberOrDraftLabel}",
            marginMm, yMm, paint(15f, bold = true)
        )
        yMm += 8f
        if (data.isStorno) { canvas.drawTextMm(stornoLine(data), marginMm, yMm, textPaint); yMm += 5f }
        data.customerNumber?.let { canvas.drawTextMm("Kundennummer: $it", marginMm, yMm, textPaint); yMm += 5f }
        canvas.drawTextMm("Rechnungsdatum: ${data.invoiceDate.format(dateFmt)}", marginMm, yMm, textPaint)
        yMm += 5f
        canvas.drawTextMm(
            (if (data.isPartial) "Voraussichtl. " else "") + (if (data.performanceEndDate != null) "Leistungszeitraum: " else "Leistungsdatum: ") + performanceText(data),
            marginMm, yMm, textPaint
        )
        advanceLine(data)?.let { yMm += 5f; canvas.drawTextMm(it, marginMm, yMm, textPaint) }
        yMm += 10f
        // 731: this layout never printed the default intro text; it prints an invoice's own one (D4).
        if (!data.isStorno && data.introText != null) introTextFor(data)?.let { intro ->
            wrapLines(intro, textPaint, pageWidthMm - 2 * marginMm).forEach { canvas.drawTextMm(it, marginMm, yMm, textPaint); yMm += 5f }
            yMm += 4f
        }

        // Table header (none on a totals-only last page, see planPages)
        if (slice.count > 0) {
        val columns = TemplateJson.defaultColumns()
        val tableTop = yMm
        drawTableHeaderRow(canvas, marginMm, tableTop, columns, paint(9f, bold = true))
        // Rule sits just under the header text; first row starts clearly below it.
        canvas.drawLineMm(marginMm, tableTop + 2.5f, pageWidthMm - marginMm, tableTop + 2.5f)
        yMm += 8.5f

        yMm = drawLineItemRows(
            canvas = canvas,
            originXMm = marginMm,
            startYMm = yMm,
            rowHeightMm = 7f,
            maxRows = slice.count,
            columns = columns,
            items = data.tableItems.subList(slice.start, slice.start + slice.count),
            fontSizePt = 9.5f,
            kleinunternehmer = data.kleinunternehmer,
            categories = data.attributeCategories,
            optionsByCategory = data.attributeOptionsByCategory,
            growRows = true,
            rightEdgeMm = pageWidthMm - marginMm
        ) - 3f
        canvas.drawLineMm(marginMm, yMm, pageWidthMm - marginMm, yMm)
        yMm += 8f
        }
        if (!slice.isLast) return yMm

        if (data.isFinalWithDeductions) {
            val full = TaxCalculator.calculateInvoiceTotals(data.tableItems, data.kleinunternehmer, data.discountPercent)
            yMm = drawFinalSettlement(canvas, data, full, totals, marginMm, rightX, yMm, 10f) + 8f
        } else if (isGross(data)) {
            // 734 (D6) „Endpreise“: the gross amounts lead, the VAT is shown as contained.
            val before = data.lineItems.fold(java.math.BigDecimal.ZERO) { a, it -> a + TaxCalculator.calculateLine(it, false).grossTotal }
            if (totals.discountPercent > 0) {
                canvas.drawTextMmAligned("Zwischensumme: ${eurFmt.format(before)}", rightX, yMm, textPaint, HAlign.RIGHT); yMm += 5f
                canvas.drawTextMmAligned("Rabatt (${totals.discountPercent}%): -${eurFmt.format(before - totals.grossTotal)}", rightX, yMm, textPaint, HAlign.RIGHT); yMm += 5f
                yMm += 2f
            }
            canvas.drawTextMmAligned("${if (data.isStorno) "Stornobetrag" else "Gesamtbetrag"}: ${eurFmt.format(totals.grossTotal)}", rightX, yMm, paint(11f, bold = true), HAlign.RIGHT)
            yMm += 6f
            canvas.drawTextMmAligned("darin Nettobetrag: ${eurFmt.format(totals.netSubtotal)}", rightX, yMm, textPaint, HAlign.RIGHT); yMm += 5f
            for ((rate, amount) in totals.taxByRate) {
                canvas.drawTextMmAligned("darin ${rate.label}: ${eurFmt.format(amount)}", rightX, yMm, textPaint, HAlign.RIGHT); yMm += 5f
            }
            yMm += 7f
        } else {
        if (totals.discountPercent > 0) {
            canvas.drawTextMmAligned("Zwischensumme: ${eurFmt.format(totals.netSubtotalBeforeDiscount)}", rightX, yMm, textPaint, HAlign.RIGHT)
            yMm += 5f
            canvas.drawTextMmAligned("Rabatt (${totals.discountPercent}%): -${eurFmt.format(totals.discountAmount)}", rightX, yMm, textPaint, HAlign.RIGHT)
            yMm += 5f
        }
        canvas.drawTextMmAligned("Nettosumme: ${eurFmt.format(totals.netSubtotal)}", rightX, yMm, textPaint, HAlign.RIGHT)
        yMm += 5f
        for ((rate, amount) in totals.taxByRate) {
            if (data.kleinunternehmer) continue
            canvas.drawTextMmAligned("zzgl. ${rate.label}: ${eurFmt.format(amount)}", rightX, yMm, textPaint, HAlign.RIGHT)
            yMm += 5f
        }
        yMm += 2f
        canvas.drawTextMmAligned("${if (data.isStorno) "Stornobetrag" else "Gesamtbetrag"}: ${eurFmt.format(totals.grossTotal)}", rightX, yMm, paint(11f, bold = true), HAlign.RIGHT)
        yMm += 12f
        }

        taxNote(data)?.let {
            canvas.drawTextMm(it, marginMm, yMm, paint(8.5f))
            yMm += 6f
        }
        yMm = when {
            data.isDraft -> { canvas.drawTextMm(DRAFT_NOTE, marginMm, yMm, paint(10f, bold = true)); yMm + 5f }
            data.isStorno -> { canvas.drawTextMm("Bereits gezahlte Beträge werden erstattet oder verrechnet.", marginMm, yMm, textPaint); yMm + 5f }
            else -> drawPaymentTerms(canvas, data, totals.grossTotal, marginMm, yMm, textPaint)
        }
        yMm += 5f

        canvas.drawLineMm(marginMm, yMm, pageWidthMm - marginMm, yMm)
        yMm += 5f
        val footer = if (data.isDraft) bankDetailsBlock(data.business).split("\n").filter { it.startsWith("Steuernummer") || it.startsWith("USt") } else bankDetailsBlock(data.business).split("\n")
        for (line in footer) {
            canvas.drawTextMm(line, marginMm, yMm, paint(8f))
            yMm += 4.5f
        }
        return yMm
    }

    /** Anchor x for a column's text: left edge, centre, or right edge depending on its alignment. */
    private fun columnX(originXMm: Float, col: LineItemColumn): Float = originXMm + col.xOffsetMm + when (col.align) {
        HAlign.LEFT -> 0f
        HAlign.CENTER -> col.widthMm / 2f
        HAlign.RIGHT -> col.widthMm
    }

    /** 734 (D6): the invoice uses „Endpreise (brutto)“. */
    private fun isGross(data: InvoiceRenderData) = !data.kleinunternehmer && data.lineItems.any { it.grossPricing }

    internal fun drawTableHeaderRow(canvas: Canvas, originXMm: Float, yMm: Float, columns: Map<LineItemColumnKey, LineItemColumn>, p: Paint) {
        val labels = mapOf(
            LineItemColumnKey.DESCRIPTION to "Bezeichnung",
            LineItemColumnKey.QUANTITY to "Menge",
            LineItemColumnKey.UNIT to "Einh.",
            LineItemColumnKey.UNIT_PRICE to "Einzelpreis",
            LineItemColumnKey.TAX_LABEL to "USt.",
            LineItemColumnKey.LINE_TOTAL to "Gesamt"
        )
        for ((key, col) in columns) {
            val text = labels[key] ?: continue
            drawText(canvas, text, FieldPosition(columnX(originXMm, col), yMm, p.textSize, align = col.align, bold = true))
        }
    }

    internal fun drawLineItemRows(
        canvas: Canvas,
        originXMm: Float,
        startYMm: Float,
        rowHeightMm: Float,
        maxRows: Int,
        columns: Map<LineItemColumnKey, LineItemColumn>,
        items: List<InvoiceLineItem>,
        fontSizePt: Float,
        kleinunternehmer: Boolean,
        categories: List<AttributeCategory> = emptyList(),
        optionsByCategory: Map<Long, List<AttributeOption>> = emptyMap(),
        /** Full layout: a row grows with its longest (wrapped) cell and rows get a light separator (D38). Overlay rows keep their fixed pitch. */
        growRows: Boolean = false,
        rightEdgeMm: Float = 0f
    ): Float {
        val qtyFmt = NumberFormat.getNumberInstance(Locale.GERMANY).apply { maximumFractionDigits = 2 }
        val lineStep = fontSizePt * 0.42f + 0.6f
        var rowY = startYMm
        items.take(maxRows).forEachIndexed { index, item ->
            val calc = TaxCalculator.calculateLine(item, kleinunternehmer)
            var rowLines = 1

            fun put(key: LineItemColumnKey, text: String) {
                val col = columns[key] ?: return
                if (growRows) {
                    val lines = wrapLines(text, paint(fontSizePt), col.widthMm)
                    rowLines = maxOf(rowLines, lines.size)
                    lines.forEachIndexed { i, line -> canvas.drawTextMmAligned(line, columnX(originXMm, col), rowY + i * lineStep, paint(fontSizePt), col.align) }
                } else {
                    drawText(canvas, text, FieldPosition(columnX(originXMm, col), rowY, fontSizePt, align = col.align, maxWidthMm = col.widthMm))
                }
            }
            if (growRows && index > 0) canvas.drawLineMm(originXMm, rowY - 4.4f, rightEdgeMm, rowY - 4.4f, light = true)

            val attributeValues = AttributeJson.decode(item.attributeValuesJson)
            val attributeSummary = if (attributeValues.isEmpty()) "" else
                AttributeFormatter.compactSummary(attributeValues, categories, optionsByCategory)
            val printedDescription = AttributeFormatter.describe(item.description, attributeSummary)

            put(LineItemColumnKey.DESCRIPTION, printedDescription)
            put(LineItemColumnKey.QUANTITY, qtyFmt.format(item.quantity))
            put(LineItemColumnKey.UNIT, item.unit)
            val gross = item.grossPricing && !kleinunternehmer
            put(LineItemColumnKey.UNIT_PRICE, eurFmt.format(if (gross) TaxCalculator.unitGross(item) else java.math.BigDecimal.valueOf(item.unitPriceNet)))
            put(LineItemColumnKey.TAX_LABEL, if (kleinunternehmer) "–" else "${(item.taxRateType.rate * 100).toInt()}%")
            put(LineItemColumnKey.LINE_TOTAL, eurFmt.format(if (gross) calc.grossTotal else calc.netTotal))
            rowY += if (growRows) (rowLines - 1) * lineStep + rowHeightMm else rowHeightMm
        }
        return rowY
    }

    /** Breaks [text] into lines that fit [maxWidthMm] (words longer than a line are kept whole). */
    internal fun wrapLines(text: String, p: Paint, maxWidthMm: Float): List<String> {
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

    // --------------------------------------------------------------- helpers

    internal fun senderLine(business: BusinessSettings): String =
        listOf(business.businessName, business.streetLine, "${business.postalCode} ${business.city}".trim())
            .filter { it.isNotBlank() }.joinToString(" · ")

    internal fun businessAddressBlock(business: BusinessSettings): String = listOfNotNull(
        business.streetLine.ifBlank { null },
        "${business.postalCode} ${business.city}".trim().ifBlank { null },
        business.email.ifBlank { null },
        business.phone.ifBlank { null }
    ).joinToString("\n")

    internal fun customerAddressBlock(customer: Customer): String = listOfNotNull(
        customer.streetLine.ifBlank { null },
        "${customer.postalCode} ${customer.city}".trim().ifBlank { null },
        customer.country.takeIf { it.isNotBlank() && it != "Deutschland" }
    ).joinToString("\n")

    /** Null (→ not drawn) unless the invoice explicitly opted into a delivery address different from the customer's billing address. */
    private fun deliveryAddressBlock(data: InvoiceRenderData): String? {
        if (!data.deliveryAddressEnabled) return null
        val lines = listOfNotNull(
            data.deliveryName.ifBlank { null },
            de.chc.rechnung.domain.Address.streetLine(data.deliveryStreet, data.deliveryHouseNumber).ifBlank { null },
            "${data.deliveryPostalCode} ${data.deliveryCity}".trim().ifBlank { null }
        )
        return lines.takeIf { it.isNotEmpty() }?.joinToString("\n")
    }

    private fun bankDetailsBlock(business: BusinessSettings): String {
        val taxLine = listOfNotNull(
            business.taxNumber.ifBlank { null }?.let { "Steuernummer: $it" },
            business.vatId.ifBlank { null }?.let { "USt-IdNr.: $it" }
        ).joinToString(" · ")
        val bankLine = listOfNotNull(
            business.bankName.ifBlank { null },
            business.iban.ifBlank { null },
            business.bic.ifBlank { null }
        ).joinToString(" · ")
        return listOf(taxLine, bankLine).filter { it.isNotBlank() }.joinToString("\n")
    }

    private fun schedule(data: InvoiceRenderData, gross: java.math.BigDecimal) =
        de.chc.rechnung.domain.InstallmentPlan.schedule(gross, data.installmentCount, data.installmentInterval, data.effectiveFirstDue)

    /** The sentence for a Zahlungsziel other than "in X Tagen", or null for DAYS. */
    private fun termsSentence(data: InvoiceRenderData): String? = when (data.paymentTerms) {
        de.chc.rechnung.data.PaymentTerms.DAYS -> null
        de.chc.rechnung.data.PaymentTerms.IMMEDIATE -> "Zahlbar sofort ohne Abzug."
        de.chc.rechnung.data.PaymentTerms.ON_RECEIPT -> "Zahlbar nach Erhalt der Rechnung ohne Abzug."
        de.chc.rechnung.data.PaymentTerms.CASH_ON_DELIVERY -> "Betrag bar erhalten."
    }

    private fun paymentHeadline(data: InvoiceRenderData): String =
        termsSentence(data) ?: if (data.installmentCount <= 1) "Zahlbar bis zum ${data.effectiveFirstDue.format(dateFmt)} ohne Abzug. Zahlungsart: ${data.paymentType.printed}."
        else "Zahlbar in ${data.installmentCount} ${data.installmentInterval.adjective} Raten. Zahlungsart: ${data.paymentType.printed}."

    /** Plain multi-line text (overlay mode prints it at the calibrated PAYMENT_TERMS position). */
    private fun paymentTermsText(data: InvoiceRenderData, gross: java.math.BigDecimal): String {
        if (data.installmentCount <= 1 || data.paymentTerms != de.chc.rechnung.data.PaymentTerms.DAYS) return paymentHeadline(data)
        val rates = schedule(data, gross).joinToString("\n") { "${it.number}. Rate: ${eurFmt.format(it.amount)} fällig am ${it.dueDate.format(dateFmt)}" }
        return paymentHeadline(data) + "\n" + rates
    }

    /**
     * Full layout: headline, then every installment with amount and due date —
     * in one column up to 6 rates, otherwise in two or three columns so even
     * 24 rates stay on the page. Returns the y position below the block.
     */
    private fun drawPaymentTerms(canvas: Canvas, data: InvoiceRenderData, gross: java.math.BigDecimal, xMm: Float, startYMm: Float, p: Paint): Float {
        var yMm = startYMm
        canvas.drawTextMm(paymentHeadline(data), xMm, yMm, p)
        yMm += 5f
        if (data.installmentCount <= 1) return yMm
        val rates = schedule(data, gross)
        val cols = when { rates.size <= 6 -> 1; rates.size <= 12 -> 2; else -> 3 }
        val perCol = (rates.size + cols - 1) / cols
        val colWidthMm = 57f
        val small = paint(8.5f)
        rates.forEachIndexed { i, r ->
            val col = i / perCol
            val row = i % perCol
            val text = if (cols == 1) "${r.number}. Rate: ${eurFmt.format(r.amount)} fällig am ${r.dueDate.format(dateFmt)}"
                else "${r.number}. ${r.dueDate.format(dateFmt)}  ${eurFmt.format(r.amount)}"
            canvas.drawTextMm(text, xMm + col * colWidthMm, yMm + row * 4.3f, if (cols == 1) p else small)
        }
        return yMm + perCol * 4.3f + 1f
    }

    private fun taxLine(totals: InvoiceTotals): String {
        if (totals.taxTotal.signum() == 0) return "USt.: 0,00 €"
        return "USt.: ${eurFmt.format(totals.taxTotal)}"
    }

    /** Null (→ not drawn) if there is no discount on this invoice. */
    private fun discountLine(totals: InvoiceTotals): String? {
        if (totals.discountPercent <= 0) return null
        return "Rabatt (${totals.discountPercent}%): -${eurFmt.format(totals.discountAmount)}"
    }

    /** 732: „Vorhaben: Badsanierung Lindenweg 8“ on partial and final invoices. */
    internal fun advanceLine(data: InvoiceRenderData): String? =
        if (data.kind == de.chc.rechnung.data.InvoiceKind.NORMAL || data.isStorno || data.advanceLabel.isBlank()) null else "Vorhaben: ${data.advanceLabel}"

    /** 731: placeholders ({Monat}, {von}, …) filled from the invoice. */
    internal fun placeholders(text: String, data: InvoiceRenderData): String = de.chc.rechnung.domain.TextPlaceholders.fill(
        text, de.chc.rechnung.domain.TextPlaceholders.Context(data.invoiceDate, data.performanceDate, data.performanceEndDate, data.paymentTermsDays)
    )

    /** 731: the intro text to print – the invoice's own, else the default – with placeholders filled; null = none. */
    internal fun introTextFor(data: InvoiceRenderData): String? = placeholders(data.introText ?: data.business.introText, data).trim().ifBlank { null }

    /** 730: "12.05.2027" or, for a Leistungszeitraum, "01.05.2027 – 31.05.2027". */
    internal fun performanceText(data: InvoiceRenderData): String {
        val start = data.performanceDate ?: data.invoiceDate
        val end = data.performanceEndDate ?: return start.format(dateFmt)
        return if (end == start) start.format(dateFmt) else "${start.format(dateFmt)} – ${end.format(dateFmt)}"
    }

    private fun taxNote(data: InvoiceRenderData): String? {
        if (data.kleinunternehmer) return "Gemäß § 19 Abs. 1 UStG wird keine Umsatzsteuer berechnet."
        if (TaxCalculator.requiresReverseChargeNote(data.lineItems, false)) {
            return "Steuerschuldnerschaft des Leistungsempfängers (§13b UStG)."
        }
        return null
    }

    internal fun paint(sizePt: Float, bold: Boolean = false): Paint = Paint().apply {
        isAntiAlias = true
        textSize = sizePt
        color = Color.BLACK
        typeface = android.graphics.Typeface.create(
            android.graphics.Typeface.DEFAULT,
            if (bold) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL
        )
    }

    private fun drawText(canvas: Canvas, text: String, pos: FieldPosition, lineSpacingMm: Float? = null) {
        val p = paint(pos.fontSizePt, pos.bold)
        val step = lineSpacingMm ?: (pos.fontSizePt * 0.42f)
        if (pos.maxWidthMm != null && text.contains("\n").not() && p.measureText(text) > mmToPt(pos.maxWidthMm)) {
            // naive wrap: break on spaces until it fits maxWidth, one continuation line per overflow
            wrapAndDraw(canvas, text, pos, p, step)
            return
        }
        for ((i, line) in text.split("\n").withIndex()) {
            canvas.drawTextMmAligned(line, pos.xMm, pos.yMm + i * step, p, pos.align)
        }
    }

    private fun wrapAndDraw(canvas: Canvas, text: String, pos: FieldPosition, p: Paint, step: Float = pos.fontSizePt * 0.42f) {
        val maxWidthPt = mmToPt(pos.maxWidthMm ?: 1000f)
        val words = text.split(" ")
        var line = StringBuilder()
        var row = 0
        for (word in words) {
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (p.measureText(candidate) > maxWidthPt && line.isNotEmpty()) {
                canvas.drawTextMmAligned(line.toString(), pos.xMm, pos.yMm + row * step, p, pos.align)
                line = StringBuilder(word)
                row += 1
            } else {
                line = StringBuilder(candidate)
            }
        }
        if (line.isNotEmpty()) {
            canvas.drawTextMmAligned(line.toString(), pos.xMm, pos.yMm + row * step, p, pos.align)
        }
    }

    internal fun Canvas.drawTextMm(text: String, xMm: Float, yMm: Float, p: Paint) {
        drawText(text, mmToPt(xMm), mmToPt(yMm), p)
    }

    internal fun Canvas.drawTextMmAligned(text: String, xMm: Float, yMm: Float, p: Paint, align: HAlign) {
        val xPt = mmToPt(xMm)
        val yPt = mmToPt(yMm)
        val width = p.measureText(text)
        val drawX = when (align) {
            HAlign.LEFT -> xPt
            HAlign.CENTER -> xPt - width / 2f
            HAlign.RIGHT -> xPt - width
        }
        drawText(text, drawX, yPt, p)
    }

    internal fun Canvas.drawLineMm(x1Mm: Float, y1Mm: Float, x2Mm: Float, y2Mm: Float, light: Boolean = false) {
        val p = Paint().apply { color = if (light) Color.rgb(200, 200, 200) else Color.DKGRAY; strokeWidth = if (light) 0.4f else 0.75f }
        drawLine(mmToPt(x1Mm), mmToPt(y1Mm), mmToPt(x2Mm), mmToPt(y2Mm), p)
    }
}
