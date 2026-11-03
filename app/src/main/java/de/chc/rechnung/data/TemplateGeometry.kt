package de.chc.rechnung.data

import org.json.JSONObject

enum class HAlign { LEFT, CENTER, RIGHT }

/** Position and styling of one field on the page, in millimetres from the top-left corner. */
data class FieldPosition(
    val xMm: Float,
    val yMm: Float,
    val fontSizePt: Float = 10f,
    val bold: Boolean = false,
    val maxWidthMm: Float? = null,
    val align: HAlign = HAlign.LEFT
)

/** Horizontal layout of one column within the line-items table, relative to the table's left edge. */
data class LineItemColumn(
    val xOffsetMm: Float,
    val widthMm: Float,
    val align: HAlign = HAlign.LEFT
)

enum class LineItemColumnKey { DESCRIPTION, QUANTITY, UNIT, UNIT_PRICE, TAX_LABEL, LINE_TOTAL }

/**
 * One pre-printed row of a paper form (e.g. "Buchenholz"). Invoice lines are
 * sorted into these rows by keyword; several lines in the same row are added
 * up. [matchAtStart] = keyword must begin the description (used for
 * "Lieferung", so "Buche, ofenfertig, Lieferung" still lands under Buche).
 * The [fallback] row takes everything that matched nothing else.
 */
data class FixedRow(
    val label: String,
    val keywords: List<String>,
    val showUnitPrice: Boolean = true,
    val matchAtStart: Boolean = false,
    val fallback: Boolean = false
)

/** Extra behaviour for overlay templates whose paper already prints labels, units and rows. */
data class OverlayOptions(
    /** Print amounts as "125,00" without "€" (the paper already says "Euro"). */
    val bareAmounts: Boolean = false,
    /** Line spacing for multi-line fields such as the customer address, to hit pre-printed lines. Null = from font size. */
    val lineSpacingMm: Float? = null,
    /** Empty = normal line-by-line table; otherwise lines are sorted into these pre-printed rows. */
    val fixedRows: List<FixedRow> = emptyList()
)

/**
 * Minimal hand-rolled JSON (de)serialization for the two small maps stored on
 * [InvoiceTemplate]. Avoids pulling in a JSON library dependency for what is,
 * in total, a handful of floats per template.
 */
object TemplateJson {

    fun encodeFieldPositions(map: Map<TemplateField, FieldPosition>): String {
        val root = JSONObject()
        for ((field, pos) in map) {
            val o = JSONObject()
            o.put("x", pos.xMm)
            o.put("y", pos.yMm)
            o.put("size", pos.fontSizePt)
            o.put("bold", pos.bold)
            pos.maxWidthMm?.let { o.put("maxW", it) }
            o.put("align", pos.align.name)
            root.put(field.name, o)
        }
        return root.toString()
    }

    fun decodeFieldPositions(json: String): Map<TemplateField, FieldPosition> {
        if (json.isBlank()) return emptyMap()
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return emptyMap()
        val result = mutableMapOf<TemplateField, FieldPosition>()
        for (key in root.keys()) {
            val field = runCatching { TemplateField.valueOf(key) }.getOrNull() ?: continue
            val o = root.getJSONObject(key)
            result[field] = FieldPosition(
                xMm = o.optDouble("x", 0.0).toFloat(),
                yMm = o.optDouble("y", 0.0).toFloat(),
                fontSizePt = o.optDouble("size", 10.0).toFloat(),
                bold = o.optBoolean("bold", false),
                maxWidthMm = if (o.has("maxW")) o.optDouble("maxW").toFloat() else null,
                align = runCatching { HAlign.valueOf(o.optString("align", "LEFT")) }.getOrDefault(HAlign.LEFT)
            )
        }
        return result
    }

    fun encodeColumns(map: Map<LineItemColumnKey, LineItemColumn>): String {
        val root = JSONObject()
        for ((key, col) in map) {
            val o = JSONObject()
            o.put("x", col.xOffsetMm)
            o.put("w", col.widthMm)
            o.put("align", col.align.name)
            root.put(key.name, o)
        }
        return root.toString()
    }

    fun decodeColumns(json: String): Map<LineItemColumnKey, LineItemColumn> {
        if (json.isBlank()) return emptyMap()
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return emptyMap()
        val result = mutableMapOf<LineItemColumnKey, LineItemColumn>()
        for (key in root.keys()) {
            val colKey = runCatching { LineItemColumnKey.valueOf(key) }.getOrNull() ?: continue
            val o = root.getJSONObject(key)
            result[colKey] = LineItemColumn(
                xOffsetMm = o.optDouble("x", 0.0).toFloat(),
                widthMm = o.optDouble("w", 20.0).toFloat(),
                align = runCatching { HAlign.valueOf(o.optString("align", "LEFT")) }.getOrDefault(HAlign.LEFT)
            )
        }
        return result
    }

    fun encodeOverlayOptions(o: OverlayOptions): String = JSONObject().apply {
        put("bareAmounts", o.bareAmounts)
        o.lineSpacingMm?.let { put("lineSpacingMm", it) }
        put("fixedRows", org.json.JSONArray().apply {
            o.fixedRows.forEach { r ->
                put(JSONObject().apply {
                    put("label", r.label)
                    put("keywords", org.json.JSONArray(r.keywords))
                    put("showUnitPrice", r.showUnitPrice)
                    put("matchAtStart", r.matchAtStart)
                    put("fallback", r.fallback)
                })
            }
        })
    }.toString()

    fun decodeOverlayOptions(json: String?): OverlayOptions {
        if (json.isNullOrBlank()) return OverlayOptions()
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return OverlayOptions()
        val rows = root.optJSONArray("fixedRows")
        return OverlayOptions(
            bareAmounts = root.optBoolean("bareAmounts", false),
            lineSpacingMm = if (root.has("lineSpacingMm")) root.optDouble("lineSpacingMm").toFloat() else null,
            fixedRows = if (rows == null) emptyList() else (0 until rows.length()).map { i ->
                val r = rows.getJSONObject(i)
                val kw = r.optJSONArray("keywords")
                FixedRow(
                    label = r.optString("label"),
                    keywords = if (kw == null) emptyList() else (0 until kw.length()).map { kw.getString(it) },
                    showUnitPrice = r.optBoolean("showUnitPrice", true),
                    matchAtStart = r.optBoolean("matchAtStart", false),
                    fallback = r.optBoolean("fallback", false)
                )
            }
        )
    }

    /** A sensible starting layout for a brand new OVERLAY template, matching a typical A4 Rechnungs-Vordruck. */
    fun defaultOverlayFieldPositions(): Map<TemplateField, FieldPosition> = mapOf(
        TemplateField.SENDER_LINE to FieldPosition(20f, 45f, 7f),
        TemplateField.CUSTOMER_NAME to FieldPosition(20f, 52f, 11f),
        TemplateField.CUSTOMER_ADDRESS to FieldPosition(20f, 57f, 11f, maxWidthMm = 80f),
        TemplateField.INVOICE_NUMBER to FieldPosition(140f, 50f, 11f),
        TemplateField.INVOICE_DATE to FieldPosition(140f, 56f, 11f),
        TemplateField.PERFORMANCE_DATE to FieldPosition(140f, 62f, 11f),
        TemplateField.LINE_ITEMS_TABLE to FieldPosition(20f, 100f, 10f),
        TemplateField.SUBTOTAL to FieldPosition(150f, 220f, 10f, align = HAlign.RIGHT),
        TemplateField.TAX_AMOUNT to FieldPosition(150f, 227f, 10f, align = HAlign.RIGHT),
        TemplateField.TOTAL to FieldPosition(150f, 236f, 11f, bold = true, align = HAlign.RIGHT),
        TemplateField.TAX_NOTE to FieldPosition(20f, 250f, 8f, maxWidthMm = 150f),
        TemplateField.PAYMENT_TERMS to FieldPosition(20f, 260f, 9f),
        TemplateField.BANK_DETAILS to FieldPosition(20f, 270f, 8f, maxWidthMm = 150f)
    )

    fun defaultColumns(): Map<LineItemColumnKey, LineItemColumn> = mapOf(
        // Fits the 170 mm between 20 mm page margins on A4. A right-aligned
        // column's text ends at xOffset + width (see InvoicePdfRenderer.columnX).
        LineItemColumnKey.DESCRIPTION to LineItemColumn(0f, 72f),
        LineItemColumnKey.QUANTITY to LineItemColumn(74f, 14f, HAlign.RIGHT),
        LineItemColumnKey.UNIT to LineItemColumn(91f, 12f),
        LineItemColumnKey.UNIT_PRICE to LineItemColumn(104f, 24f, HAlign.RIGHT),
        LineItemColumnKey.TAX_LABEL to LineItemColumn(130f, 10f, HAlign.RIGHT),
        LineItemColumnKey.LINE_TOTAL to LineItemColumn(142f, 28f, HAlign.RIGHT)
    )
}
