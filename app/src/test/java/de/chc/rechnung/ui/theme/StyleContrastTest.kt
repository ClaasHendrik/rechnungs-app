package de.chc.rechnung.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

/**
 * 742 (S1 + interface rule 14): every look (light and dark) of every style in [AppStyles.all] must meet
 * WCAG 2.2 AA – 4.5:1 for text pairs, 3:1 for non-text (input borders). A style may only be added to
 * [AppStyles.all] when this test passes for both of its looks. Failures list every pair at once.
 */
class StyleContrastTest {

    private fun lum(c: Color): Double {
        fun ch(v: Float): Double = if (v <= 0.04045f) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        return 0.2126 * ch(c.red) + 0.7152 * ch(c.green) + 0.0722 * ch(c.blue)
    }

    private fun ratio(a: Color, b: Color): Double {
        val (l1, l2) = lum(a) to lum(b)
        return (maxOf(l1, l2) + 0.05) / (minOf(l1, l2) + 0.05)
    }

    /** Pairs (name, foreground, background, minimum ratio) for one look. */
    private fun pairs(look: StyleLook, greetingSp: Float = 0f): List<Pair<String, Triple<Color, Color, Double>>> {
        val c = look.colors
        val p = look.palette
        val text = 4.5
        val bgs = listOf("surface" to c.surface, "raised" to c.surfaceContainerLowest)
        val out = mutableListOf(
            "onBackground/background" to Triple(c.onBackground, c.background, text),
            "onPrimary/primary" to Triple(c.onPrimary, c.primary, text),
            "onPrimaryContainer/primaryContainer" to Triple(c.onPrimaryContainer, c.primaryContainer, text),
            "onSecondaryContainer/secondaryContainer" to Triple(c.onSecondaryContainer, c.secondaryContainer, text),
            "onError/error" to Triple(c.onError, c.error, text),
            "onErrorContainer/errorContainer" to Triple(c.onErrorContainer, c.errorContainer, text),
            "onAccent/accentFill" to Triple(p.onAccent, p.accentFill, text)
        )
        for ((bn, bg) in bgs) {
            out += "onSurface/$bn" to Triple(c.onSurface, bg, text)
            out += "onSurfaceVariant/$bn" to Triple(c.onSurfaceVariant, bg, text)
            out += "primary/$bn" to Triple(c.primary, bg, text)          // links, active text
            out += "error/$bn" to Triple(c.error, bg, text)              // loud warning text (rule 7)
            out += "success/$bn" to Triple(p.success, bg, text)
            out += "warning/$bn" to Triple(p.warning, bg, text)
            out += "danger/$bn" to Triple(p.danger, bg, text)
            out += "info/$bn" to Triple(p.info, bg, text)
            out += "subtle/$bn" to Triple(p.subtle, bg, text)
            out += "outline/$bn" to Triple(c.outline, bg, 3.0)         // input borders, non-text
        }
        // 751 (style gap audit): the style's own faces – a gradient is checked at every colour stop (darkest and
        // lightest included); a transparent face is checked against what shows through it.
        val x = look.extras
        fun face(name: String, fg: Color?, brush: androidx.compose.ui.graphics.Brush?, min: Double, behind: List<Pair<String, Color>>) {
            if (fg == null || brush == null) return
            for ((i, stop) in stops(brush).withIndex()) {
                if (stop.alpha == 0f) behind.forEach { (bn, bg) -> out += "$name/$bn" to Triple(fg, bg, min) }
                else out += "$name/stop$i" to Triple(fg, stop, min)
            }
        }
        face("chipActiveContent", x.chipActiveContent ?: c.onPrimary, x.chipActiveFill, text, bgs)
        face("mainButtonContent", x.mainButtonContent ?: p.onAccent, x.mainButtonBrush, text, bgs)
        face("fabContent", x.fabContent ?: p.onAccent, x.fabBrush, 3.0, listOf("surface" to c.surface))        // icon, non-text
        face("navActiveContent", x.navActiveContent ?: c.onSecondaryContainer, x.navIndicatorBrush, 3.0, listOf("nav" to (x.navColor ?: c.surfaceContainer)))
        face("onErrorContainer", c.onErrorContainer, x.overdueBrush, text, emptyList())
        // 753: the top-bar title on the bar (every stop of a gradient bar).
        face("barTitle", x.barTitle, x.barBrush, text, emptyList())
        // 756 (A9): small captions on the page and on cards, or on their own plaque.
        if (x.labelPlaque != null) face("labelColor", x.labelColor ?: c.onSurfaceVariant, x.labelPlaque, text, emptyList())
        else x.labelColor?.let { lc -> (bgs + ("background" to c.background)).forEach { (bn, bg) -> out += "labelColor/$bn" to Triple(lc, bg, text) } }
        // 757 (A6/A7): gradient letters – headings and the bar title are large bold text (≥ 22 sp), WCAG 1.4.3 large text 3:1;
        // every gradient stop is checked against every bar stop (pessimistic: the title's bottom never meets the bar's top).
        x.headingBrush?.let { b -> stops(b).forEachIndexed { i, st -> out += "headingBrush$i/background" to Triple(st, c.background, 3.0) } }
        x.barTitleBrush?.let { b -> val bar = x.barBrush?.let(::stops) ?: listOf(c.surface)
            stops(b).forEachIndexed { i, st -> bar.forEachIndexed { j, bg -> out += "barTitleBrush$i/bar$j" to Triple(st, bg, 3.0) } } }
        // 757 (A14): gradient card border (non-text) on the page; the gold lead card's text and caption on every stop.
        x.cardBorderBrush?.let { b -> stops(b).forEachIndexed { i, st -> out += "cardBorderBrush$i/background" to Triple(st, c.background, 3.0) } }
        face("kpiContent", x.kpiContent, x.kpiBrush, text, emptyList())
        face("kpiLabel", x.kpiLabel, x.kpiBrush, text, emptyList())
        // 757 (A16): greeting line on the page; ≥ 18.66 sp is large text (the greeting fonts are bold or display faces).
        x.greetingColor?.let { gc -> out += "greetingColor/background" to Triple(gc, c.background, if (greetingSp >= 18.66f) 3.0 else text) }
        // 752: a card outline of its own is a non-text border on the page.
        x.cardOutline?.let { out += "cardOutline/background" to Triple(it, c.background, 3.0) }
        return out
    }

    /** Colour stops of a brush (SolidColor or a gradient; read by reflection – the gradient keeps them private). */
    private fun stops(b: androidx.compose.ui.graphics.Brush): List<Color> = when (b) {
        is androidx.compose.ui.graphics.SolidColor -> listOf(b.value)
        else -> {
            val f = generateSequence<Class<*>>(b.javaClass) { it.superclass }.firstNotNullOf { cl -> cl.declaredFields.firstOrNull { it.name == "colors" } }
            f.isAccessible = true
            @Suppress("UNCHECKED_CAST") (f.get(b) as List<Color>)
        }
    }

    @Test
    fun everyLookMeetsAA() {
        val failures = mutableListOf<String>()
        for (style in AppStyles.all) {
            for ((lookName, look) in listOf("hell" to style.light, "dunkel" to style.dark)) {
                for ((name, t) in pairs(look, style.spec.greetingSp)) {
                    val r = ratio(t.first, t.second)
                    if (r < t.third) failures += "${style.id} $lookName $name: %.2f < %.1f".format(r, t.third)
                }
            }
        }
        assertTrue("Contrast failures:\n" + failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun idsAreUnique() {
        val ids = AppStyles.all.map { it.id }
        assertTrue("Duplicate style ids: $ids", ids.size == ids.toSet().size)
    }
}
