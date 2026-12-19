package de.chc.rechnung.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

/**
 * M #41.3 contrast half (S, 19.12.2026): the extra apps (Termine, Zeiten, Scanner, Einkauf – they take Kontor's look)
 * use plain Material 3 parts that [StyleContrastTest] does not cover: the standard Card (surfaceContainerHighest),
 * dialogs (surfaceContainerHigh), and hints, links and error text straight on the page (background). Every style,
 * light and dark, must meet WCAG 2.2 AA there too: 4.5:1 for text.
 */
class ExtraAppContrastTest {
    private fun lum(c: Color): Double {
        fun ch(v: Float): Double = if (v <= 0.04045f) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        return 0.2126 * ch(c.red) + 0.7152 * ch(c.green) + 0.0722 * ch(c.blue)
    }
    private fun ratio(a: Color, b: Color): Double {
        val (l1, l2) = lum(a) to lum(b)
        return (maxOf(l1, l2) + 0.05) / (minOf(l1, l2) + 0.05)
    }

    @Test fun plainMaterialPartsMeetAA() {
        val failures = mutableListOf<String>()
        for (style in AppStyles.all) for ((lookName, look) in listOf("hell" to style.light, "dunkel" to style.dark)) {
            val c = look.colors
            val p = look.palette
            val bgs = listOf("background" to c.background, "card" to c.surfaceContainerHighest, "dialog" to c.surfaceContainerHigh,
                "chipRow" to c.surfaceContainerLow)
            val fgs = listOf("onSurface" to c.onSurface, "onSurfaceVariant" to c.onSurfaceVariant, "primary" to c.primary,
                "error" to c.error, "success" to p.success)
            for ((bn, bg) in bgs + ("surface" to c.surface)) for ((fn, fg) in fgs + ("tertiary" to c.tertiary)) { // Einkauf „Unter dem Mindestbestand“
                val r = ratio(fg, bg)
                if (r < 4.5) failures += "${style.id} $lookName $fn/$bn: %.2f".format(r)
            }
            // Scanner's info card.
            ratio(c.onTertiaryContainer, c.tertiaryContainer).let { if (it < 4.5) failures += "${style.id} $lookName onTertiaryContainer/tertiaryContainer: %.2f".format(it) }
        }
        assertTrue("Contrast failures:\n" + failures.joinToString("\n"), failures.isEmpty())
    }
}
