package de.chc.rechnung.print

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import de.chc.rechnung.data.HAlign

/*
 * Small drawing helpers (millimetre coordinates, German plain-paper layouts) shared by the
 * delivery-note and tour-list renderers. [InvoicePdfRenderer] keeps its own private copies on purpose:
 * the shipped invoice output must not change.
 */

internal fun paint(sizePt: Float, bold: Boolean = false): Paint = Paint().apply {
    isAntiAlias = true
    textSize = sizePt
    color = Color.BLACK
    typeface = android.graphics.Typeface.create(
        android.graphics.Typeface.DEFAULT,
        if (bold) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL
    )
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

internal fun Canvas.drawTextMm(text: String, xMm: Float, yMm: Float, p: Paint) {
    drawText(text, mmToPt(xMm), mmToPt(yMm), p)
}

internal fun Canvas.drawTextMmAligned(text: String, xMm: Float, yMm: Float, p: Paint, align: HAlign) {
    val xPt = mmToPt(xMm)
    val width = p.measureText(text)
    val drawX = when (align) {
        HAlign.LEFT -> xPt
        HAlign.CENTER -> xPt - width / 2f
        HAlign.RIGHT -> xPt - width
    }
    drawText(text, drawX, mmToPt(yMm), p)
}

internal fun Canvas.drawLineMm(x1Mm: Float, y1Mm: Float, x2Mm: Float, y2Mm: Float, light: Boolean = false) {
    val p = Paint().apply { color = if (light) Color.rgb(200, 200, 200) else Color.DKGRAY; strokeWidth = if (light) 0.4f else 0.75f }
    drawLine(mmToPt(x1Mm), mmToPt(y1Mm), mmToPt(x2Mm), mmToPt(y2Mm), p)
}

internal fun Canvas.drawBoxMm(leftMm: Float, topMm: Float, rightMm: Float, bottomMm: Float) {
    val p = Paint().apply { color = Color.DKGRAY; strokeWidth = 0.75f; style = Paint.Style.STROKE }
    drawRect(mmToPt(leftMm), mmToPt(topMm), mmToPt(rightMm), mmToPt(bottomMm), p)
}
