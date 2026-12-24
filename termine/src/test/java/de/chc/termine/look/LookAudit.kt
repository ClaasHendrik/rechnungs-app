package de.chc.termine.look

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

// Copy of app/src/test/java/de/chc/rechnung/look/LookAudit.kt (C6); change both together.
/**
 * Look and accessibility measurements (C6) on one screen, read from the Compose semantics tree and the screenshot.
 * Nothing here asserts: every hit is a candidate that a person checks against the picture before it goes into the report.
 *
 * Kinds: SIZE (touch area under 48 dp), NAME (nothing for a screen reader to say), CUT (text or control cut off),
 * SIDE (only reachable or readable by scrolling sideways),
 * BREAK (word broken in the middle), OVERLAP (two texts on top of each other), CONTRAST (measured below WCAG AA).
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
object LookAudit {

    data class Finding(val kind: String, val what: String, val detail: String, val x: Int, val y: Int, val w: Int, val h: Int) {
        fun tsv(screen: String) = listOf(screen, kind, what, detail, x, y, w, h).joinToString("\t") { it.toString().replace('\t', ' ').replace('\n', '⏎') }
    }

    /**
     * [merged] and [unmerged] are the semantics roots of the topmost window (a dialog, if one is open).
     * [picture] is the screenshot and [offX]/[offY] where that window sits in it; null = no contrast check.
     */
    fun audit(merged: SemanticsNode, unmerged: SemanticsNode, density: Float, picture: Bitmap?, offX: Int, offY: Int): List<Finding> {
        val out = mutableListOf<Finding>()
        val screenW = merged.size.width
        val screenH = merged.size.height

        for (at in all(merged)) {
            val n = at.node
            val clickable = n.config.getOrNull(SemanticsActions.OnClick) != null || n.config.getOrNull(SemanticsActions.SetText) != null
            if (!clickable) continue
            val visible = n.boundsInRoot
            val pos = n.positionInRoot
            val label = nameOf(n)
            val hidden = n.config.getOrNull(SemanticsProperties.InvisibleToUser) != null
            if (hidden) continue
            // Nothing visible at all (below the fold, beside the screen) is fine inside a scroller; partly visible
            // counts per direction.
            val gone = visible.width < 1 || visible.height < 1
            val clippedX = !gone && visible.width < n.size.width - 1
            val clippedY = !gone && visible.height < n.size.height - 1
            val shown = label.ifEmpty { "(ohne Namen)" }
            fun add(kind: String, detail: String) = out.add(
                Finding(kind, shown, detail, pos.x.toInt() + offX, pos.y.toInt() + offY, n.size.width, n.size.height)
            )

            if (n.size.width == 0 || n.size.height == 0) { add("CUT", "control squeezed to ${n.size.width}x${n.size.height} px"); continue }
            if (gone && !at.scrollX && !at.scrollY) { add("CUT", "control not visible at all, cannot be scrolled to"); continue }
            if (at.scrollX && (clippedX || (gone && (pos.x >= screenW || pos.x + n.size.width <= 0)))) {
                add("SIDE", "${(visible.width / density).toInt()} of ${(n.size.width / density).toInt()} dp wide on screen")
            }
            if ((clippedX && !at.scrollX) || (clippedY && !at.scrollY)) {
                add("CUT", "control only ${(visible.width / density).toInt()}x${(visible.height / density).toInt()} dp visible of ${(n.size.width / density).toInt()}x${(n.size.height / density).toInt()} dp, cannot be scrolled")
            }
            if (label.isEmpty()) add("NAME", "clickable without text or description (${(n.size.width / density).toInt()}x${(n.size.height / density).toInt()} dp)")
            // Touch area: only for controls that are fully on screen (half-scrolled ones are measured short).
            if (!gone && !clippedX && !clippedY) {
                val touch = n.touchBoundsInRoot
                val w = touch.width / density
                val h = touch.height / density
                if (w < 47.5f || h < 47.5f) add("SIZE", "touch area ${w.toInt()}x${h.toInt()} dp (drawn ${(n.size.width / density).toInt()}x${(n.size.height / density).toInt()} dp)")
            }
        }

        val texts = mutableListOf<Pair<At, TextLayoutResult>>()
        for (at in all(unmerged)) {
            val n = at.node
            val action = n.config.getOrNull(SemanticsActions.GetTextLayoutResult) ?: continue
            val results = mutableListOf<TextLayoutResult>()
            action.action?.invoke(results)
            val r = results.firstOrNull() ?: continue
            texts += at to r
        }

        for ((at, r) in texts) {
            val n = at.node
            val text = r.layoutInput.text.text
            if (text.isBlank()) continue
            val pos = n.positionInRoot
            val visible = n.boundsInRoot
            val short = text.take(60)
            fun add(kind: String, detail: String) = out.add(
                Finding(kind, short, detail, pos.x.toInt() + offX, pos.y.toInt() + offY, n.size.width, n.size.height)
            )
            val offScreen = pos.y >= screenH || pos.x >= screenW || pos.y + n.size.height <= 0 || pos.x + n.size.width <= 0
            if ((n.size.width == 0 || n.size.height == 0) && !offScreen) { add("CUT", "text squeezed to nothing"); continue }
            if ((0 until r.lineCount).any { r.isLineEllipsized(it) }) add("CUT", "ends in „…“ after ${r.lineCount} line(s)")
            else if (r.multiParagraph.didExceedMaxLines) add("CUT", "continues on a hidden line (cut without „…“)")
            else {
                val widest = (0 until r.lineCount).maxOf { r.getLineRight(it) - r.getLineLeft(it) }
                val bottom = r.getLineBottom(r.lineCount - 1)
                if (widest > n.size.width + density || bottom > n.size.height + density) {
                    add("CUT", "text ${(widest / density).toInt()}x${(bottom / density).toInt()} dp larger than its box ${(n.size.width / density).toInt()}x${(n.size.height / density).toInt()} dp")
                }
            }
            val gone = visible.width < 1 || visible.height < 1
            val clippedX = !gone && visible.width < n.size.width - 1
            val clippedY = !gone && visible.height < n.size.height - 1
            if (gone && !offScreen && !at.scrollX && !at.scrollY) add("CUT", "text not visible at all, cannot be scrolled to")
            if ((clippedX && !at.scrollX) || (clippedY && !at.scrollY)) {
                add("CUT", "only ${(visible.width / density).toInt()}x${(visible.height / density).toInt()} dp of ${(n.size.width / density).toInt()}x${(n.size.height / density).toInt()} dp visible, cannot be scrolled")
            }
            // Inside an input field the node is the whole field, so a value can be cut although it "fits" the node:
            // subtract the usual padding (and a trailing icon) before comparing.
            if (at.field && n.config.getOrNull(SemanticsProperties.EditableText)?.text?.isNotBlank() == true && !gone) {
                val icon = if (n.children.any { it.config.getOrNull(SemanticsActions.OnClick) != null }) 48 else 0
                val roomW = n.size.width - (16 + if (icon > 0) icon else 16) * density
                val valueW = (0 until r.lineCount).maxOf { r.getLineRight(it) - r.getLineLeft(it) }
                if (r.lineCount == 1 && valueW > roomW + 2 * density) add("CUT", "value „$short“ does not fit its field (${(valueW / density).toInt()} of ${(roomW / density).toInt()} dp)")
                val needH = r.getLineBottom(r.lineCount - 1) + 24 * density
                if (needH > n.size.height + density) add("CUT", "value cut at the bottom: field ${(n.size.height / density).toInt()} dp high, text needs ${(needH / density).toInt()} dp")
            }
            var breaks = 0
            var example = ""
            for (line in 0 until r.lineCount - 1) {
                val end = r.getLineEnd(line, visibleEnd = true)
                val next = r.getLineStart(line + 1)
                if (end == next && end in 1 until text.length && text[end - 1].isLetterOrDigit() && text[end].isLetterOrDigit()) {
                    breaks++
                    if (example.isEmpty()) example = text.substring(max(0, end - 12), end) + "|" + text.substring(end, min(text.length, end + 12))
                }
            }
            if (breaks > 0) add("BREAK", "word broken in the middle: …$example…")

            if (picture != null && !gone && visible.width > 4 && visible.height > 4 && !clippedX && !clippedY && !at.disabled) {
                val style = r.layoutInput.style
                val sp = if (style.fontSize.isSp) style.fontSize.value else 14f
                val bold = (style.fontWeight?.weight ?: FontWeight.Normal.weight) >= 700
                val need = if (sp >= 24f || (sp >= 18.66f && bold)) 3.0 else 4.5
                val ratio = measuredContrast(picture, visible.left.toInt() + offX, visible.top.toInt() + offY, visible.width.toInt(), visible.height.toInt())
                if (ratio != null && ratio.first < need - 0.15) {
                    add("CONTRAST", "%.2f:1 (needs %.1f:1), text %s on %s, %.0f sp".format(ratio.first, need, ratio.second, ratio.third, sp))
                }
            }
        }

        // Two texts drawn over each other (a text inside another node's text is its child, not an overlap).
        val boxes = texts.filter { (_, r) -> r.layoutInput.text.text.isNotBlank() }.filter { !it.first.field }.map { (at, r) -> Triple(at.node, r.layoutInput.text.text, at.node.boundsInRoot) }
            .filter { it.third.width > 1 && it.third.height > 1 }
        for (i in boxes.indices) for (j in i + 1 until boxes.size) {
            val a = boxes[i].third
            val b = boxes[j].third
            val ix = min(a.right, b.right) - max(a.left, b.left)
            val iy = min(a.bottom, b.bottom) - max(a.top, b.top)
            if (ix <= 0 || iy <= 0) continue
            val share = ix * iy / min(a.width * a.height, b.width * b.height)
            if (share > 0.25f) out.add(
                Finding("OVERLAP", boxes[i].second.take(40) + " / " + boxes[j].second.take(40), "${(share * 100).toInt()} % of the smaller text covered",
                    a.left.toInt() + offX, a.top.toInt() + offY, a.width.toInt(), a.height.toInt())
            )
        }
        return out
    }

    /** A node with what its ancestors (and it) say: inside a horizontal / vertical scroller, disabled, text field. */
    private data class At(val node: SemanticsNode, val scrollX: Boolean, val scrollY: Boolean, val disabled: Boolean, val field: Boolean)

    private fun all(n: SemanticsNode, sx: Boolean = false, sy: Boolean = false, off: Boolean = false, field: Boolean = false): Sequence<At> = sequence {
        val disabled = off || n.config.getOrNull(SemanticsProperties.Disabled) != null
        val inField = field || n.config.getOrNull(SemanticsActions.SetText) != null || n.config.getOrNull(SemanticsProperties.EditableText) != null
        yield(At(n, sx, sy, disabled, inField))
        val childX = sx || n.config.getOrNull(SemanticsProperties.HorizontalScrollAxisRange) != null
        val childY = sy || n.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange) != null
        for (c in n.children) yieldAll(all(c, childX, childY, disabled, inField))
    }

    private fun nameOf(n: SemanticsNode): String {
        val text = n.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text }.orEmpty()
        val desc = n.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ").orEmpty()
        return listOf(desc, text).filter { it.isNotBlank() }.joinToString(" · ").take(60)
    }

    /**
     * Text contrast as drawn: the most frequent colour in the text's box is the background; the text colour is the
     * colour at the 97th percentile of contrast against it (skips anti-aliasing and single stray pixels).
     * Returns ratio, text colour, background colour; null if the box holds only one colour.
     */
    fun measuredContrast(bmp: Bitmap, x: Int, y: Int, w: Int, h: Int): Triple<Double, String, String>? {
        val x0 = max(0, x); val y0 = max(0, y)
        val x1 = min(bmp.width, x + w); val y1 = min(bmp.height, y + h)
        if (x1 - x0 < 2 || y1 - y0 < 2) return null
        val px = IntArray((x1 - x0) * (y1 - y0))
        bmp.getPixels(px, 0, x1 - x0, x0, y0, x1 - x0, y1 - y0)
        val bg = px.toList().groupingBy { it and 0x00F8F8F8 }.eachCount().maxByOrNull { it.value }!!.key
        val bgColor = px.first { (it and 0x00F8F8F8) == bg }
        val bgLum = luminance(bgColor)
        val ratios = px.map { it to contrast(luminance(it), bgLum) }.sortedBy { it.second }
        // The text colour: 97th percentile of the box. A short word in a wide box covers so little of it that this
        // would hit a soft letter edge, so there it is taken among the drawn pixels only.
        val drawn = ratios.count { it.second >= 1.15 }
        val at = if (drawn < ratios.size / 10) ratios.size - 1 - (drawn * 0.15).toInt() else (ratios.size * 0.97).toInt()
        val pick = ratios[at.coerceAtMost(ratios.size - 1)]
        if (pick.second < 1.15) return null
        return Triple(pick.second, hex(pick.first), hex(bgColor))
    }

    private fun hex(c: Int) = "#%06X".format(c and 0xFFFFFF)
    private fun channel(v: Int): Double { val s = v / 255.0; return if (s <= 0.04045) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4) }
    private fun luminance(c: Int) = 0.2126 * channel(Color.red(c)) + 0.7152 * channel(Color.green(c)) + 0.0722 * channel(Color.blue(c))
    private fun contrast(a: Double, b: Double) = (max(a, b) + 0.05) / (min(a, b) + 0.05)
}
