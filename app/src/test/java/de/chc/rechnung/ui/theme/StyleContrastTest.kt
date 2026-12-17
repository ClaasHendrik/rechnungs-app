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
    private fun pairs(look: StyleLook): List<Pair<String, Triple<Color, Color, Double>>> {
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
        return out
    }

    @Test
    fun everyLookMeetsAA() {
        val failures = mutableListOf<String>()
        for (style in AppStyles.all) {
            for ((lookName, look) in listOf("hell" to style.light, "dunkel" to style.dark)) {
                for ((name, t) in pairs(look)) {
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
