package de.chc.rechnung.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp

/*
 * 747 (S, Claas 17.12.2026: "keep everything in"): the full style-sheet look of the optional styles – component
 * shapes, outlines, hard shadows / glow, top bar, bottom bar, body font, filled overdue. Spec for every value:
 * docs/styles/style-elements-spec.md. Every field defaults to "as before", so Nordlicht II (which sets none of
 * them) renders exactly as it did; the shared components in ui/components read these locals.
 */

/** Look-independent parts of a style (shapes, widths, fonts). */
data class StyleSpec(
    /** Buttons (filled and outlined); null = Material default (pill). */
    val buttonShape: Shape? = null,
    val chipShape: Shape? = null,
    /** Cards and SectionCards; null = MaterialTheme.shapes.medium. */
    val cardShape: Shape? = null,
    val inputShape: Shape? = null,
    val fabShape: Shape? = null,
    /** Width of the style's ink outline on cards, buttons, chips, inputs, FAB; 0 = none (as before). */
    val outline: Dp = 0.dp,
    /** Hard offset shadow (x = y) under cards, buttons and the FAB; 0 = none. */
    val shadowOffset: Dp = 0.dp,
    /** Button labels in their own font (e.g. Noir's small capitals) with this letter spacing; null = body font. */
    val buttonFont: FontFamily? = null,
    val buttonLetterSpacing: TextUnit = TextUnit.Unspecified,
    /** Size factor for [buttonFont], e.g. small capitals that read smaller than the body font. */
    val buttonFontScale: Float = 1f,
    /**
     * 756 (A8): amounts and key figures in their own font (see [de.chc.rechnung.ui.theme.figures]); null = body font.
     * Only from [figuresMinSp] up (Anstoß: Teko is too narrow for small amounts). „Besonders gut lesbar“ wins.
     */
    val figuresFont: FontFamily? = null,
    /** 756 (A9): small captions ([de.chc.rechnung.ui.components.SmallLabel]) – own font, capitals, letter spacing. */
    val labelFont: FontFamily? = null,
    val labelCaps: Boolean = false,
    val labelLetterSpacing: TextUnit = TextUnit.Unspecified,
    val figuresMinSp: Float = 0f,
    /** 757 (A16): the greeting line on Start („Guten Morgen!“) in the style's decoration font; null = no greeting line. */
    val greetingFont: FontFamily? = null,
    val greetingSp: Float = 20f,
    val greetingCaps: Boolean = false,
    val greetingLetterSpacing: TextUnit = TextUnit.Unspecified,
    /** Body, label and small-title text; null = DM Sans. „Besonders gut lesbar“ always wins (Atkinson). */
    val bodyFont: FontFamily? = null,
    /** Overdue / negative highlights filled in errorContainer (cards, „Überfällig“ badges) instead of a tint. */
    val filledOverdue: Boolean = false,
    /** Werk 17: four rivets on cards. */
    val rivets: Boolean = false,
    /** 751 (A2): filter-chip labels in their own font; null = as before. „Besonders gut lesbar“ wins. */
    val chipFont: FontFamily? = null,
    /** 752 (A2/A5/A6): labels of buttons / chips and the top-bar title drawn in capitals (semantics keep the spelling). */
    val buttonCaps: Boolean = false,
    val chipCaps: Boolean = false,
    val barTitleCaps: Boolean = false,
    /** 752 (audit B): hard shadow under cards when it differs from buttons (Drive-In: 4 dp cards, 3 dp buttons); null = [shadowOffset]. */
    val cardShadowOffset: Dp? = null,
    /** 753 (A10): status badges („offen“, „Abgeschlossen“ …) as an outlined box in CAPS, in this shape; null = as before. */
    val badgeShape: Shape? = null,
    /** 753 (A7): section headings (texts in the heading font) in capitals (Werk 17, Anstoß). */
    val headingCaps: Boolean = false
)

/** Look-dependent parts (light / dark). Null = as before. */
data class LookExtras(
    /**
     * 757 (A6/A7): gradient over the letters of headings (style heading font) and of the top-bar title, e.g. Anstoß gold.
     * Drawn over the glyphs only (SrcAtop), so text and semantics are unchanged. Checked stop by stop in the contrast test:
     * headings against the background and the title against the bar, both large bold text (3:1, WCAG 1.4.3).
     */
    val headingBrush: Brush? = null,
    /** 757 (A14): card border as a gradient (Anstoß cyan → pink), drawn at [StyleSpec.outline]; non-text, 3:1 on the page. */
    val cardBorderBrush: Brush? = null,
    /** 757 (A14): the first key figure on the Start page as a „player card“ (Anstoß gold) with its own text and caption colour. */
    val kpiBrush: Brush? = null,
    val kpiContent: Color? = null,
    val kpiLabel: Color? = null,
    val barTitleBrush: Brush? = null,
    /** 756 (A9): colour of small captions; null = onSurfaceVariant. With [labelPlaque] the text sits on that plate. */
    val labelColor: Color? = null,
    val labelPlaque: Brush? = null,
    /** 757 (A16): greeting colour and the optional glow around its letters (Neon). */
    val greetingColor: Color? = null,
    val greetingGlow: Color? = null,
    /** Colour of the ink outline ([StyleSpec.outline]). */
    val outlineColor: Color? = null,
    /** Colour of the hard shadow ([StyleSpec.shadowOffset]). */
    val shadowColor: Color? = null,
    /** Soft coloured glow around the main action / FAB / active chip (dark looks only, by the style guides). */
    val glow: Color? = null,
    /** 757 (A15): where else [glow] shows – cards, outlined buttons, the active nav pill, under the top bar. */
    val glowCards: Boolean = false,
    val glowOutlined: Boolean = false,
    val glowNav: Boolean = false,
    val glowBar: Boolean = false,
    /** Border of outlined buttons when it differs from [outlineColor] (e.g. Noir's gold). */
    val buttonBorder: Color? = null,
    /** Top bar: background (colour or gradient) and title/icon colour. */
    val barBrush: Brush? = null,
    val barContent: Color? = null,
    val barTitle: Color? = null,
    /** Lines under the top bar, top to bottom (height, colour); a gap is a transparent colour. */
    val barRules: List<Pair<Dp, Color>> = emptyList(),
    /** Diagonal hazard stripes under the top bar (Werk 17): two colours. */
    val barStripes: Pair<Color, Color>? = null,
    /** Bottom navigation: background, line on top, active pill. */
    val navColor: Color? = null,
    val navRule: Color? = null,
    val navIndicator: Color? = null,
    val navActiveContent: Color? = null,
    /** Icons and labels of the inactive nav items, for a coloured nav bar (Schutzraum). */
    val navContent: Color? = null,
    /** Second (outer) ring around cards, e.g. Nordlicht Noir's double frame. */
    val cardRing: Color? = null,
    /* 751 (style gap audit A1, A4, A11, A12, A13) – all null = as before. */
    /** Active filter chip: fill (colour or gradient; transparent = outline-only), label/check colour, border. */
    val chipActiveFill: Brush? = null,
    val chipActiveContent: Color? = null,
    val chipActiveBorder: Color? = null,
    /** Main action (filled) button: fill, label colour, border, and an inset bar along its bottom (height, colour). */
    val mainButtonBrush: Brush? = null,
    val mainButtonContent: Color? = null,
    val mainButtonBorder: Color? = null,
    val mainButtonInset: Pair<Dp, Color>? = null,
    /** „+“ button: fill, icon colour, ring (width, colour) and the colour of its hard shadow. */
    val fabBrush: Brush? = null,
    val fabContent: Color? = null,
    val fabRing: Pair<Dp, Color>? = null,
    val fabShadowColor: Color? = null,
    /** Active bottom-nav / rail item: fill (gradient or transparent), ring, corner radius of the pill. */
    val navIndicatorBrush: Brush? = null,
    val navIndicatorRing: Pair<Dp, Color>? = null,
    val navIndicatorRadius: Dp? = null,
    /** Filled overdue cards: fill instead of errorContainer (e.g. a gradient) and an inner line (Noir). */
    val overdueBrush: Brush? = null,
    val overdueInnerLine: Color? = null,
    /** 752 (audit B): card outline when it differs from the outline of chips and inputs (Neon, Werk 17); null = [outlineColor]. */
    val cardOutline: Color? = null
)

val LocalStyleSpec = staticCompositionLocalOf { StyleSpec() }
val LocalLookExtras = staticCompositionLocalOf { LookExtras() }

/** Shortcuts for the shared components. */
object StyleLocals {
    val spec: StyleSpec @Composable get() = LocalStyleSpec.current
    val extras: LookExtras @Composable get() = LocalLookExtras.current
}

/** A hard offset shadow drawn behind the element in its own shape (no blur), as in the style sheets. */
fun Modifier.hardShadow(offset: Dp, color: Color?, shape: Shape): Modifier =
    if (offset <= 0.dp || color == null) this
    else drawBehind {
        val o = offset.toPx()
        val outline = shape.createOutline(size, layoutDirection, this)
        translate(o, o) { drawOutlineShape(outline, color) }
    }

/** A soft glow: a few widening, fading strokes around the shape. */
fun Modifier.glow(color: Color?, shape: Shape, radius: Dp = 10.dp): Modifier =
    if (color == null) this
    else drawBehind {
        val outline = shape.createOutline(size, layoutDirection, this)
        val steps = 5
        for (i in steps downTo 1) {
            val w = radius.toPx() * i / steps
            val path = outline.asPath()
            drawPath(path, color.copy(alpha = color.alpha * 0.16f), style = Stroke(width = w * 2))
        }
    }

/** Werk 17: four rivets, 9 dp in from each corner, drawn over the card. */
fun Modifier.rivets(on: Boolean, color: Color): Modifier =
    if (!on) this
    else drawWithContent {
        drawContent()
        val d = 9.dp.toPx(); val r = 2.dp.toPx()
        listOf(Offset(d, d), Offset(size.width - d, d), Offset(d, size.height - d), Offset(size.width - d, size.height - d))
            .forEach { drawCircle(color, r, it) }
    }

private fun Outline.asPath(): Path = when (this) {
    is Outline.Rectangle -> Path().apply { addRect(rect) }
    is Outline.Rounded -> Path().apply { addRoundRect(roundRect) }
    is Outline.Generic -> path
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawOutlineShape(outline: Outline, color: Color) =
    drawPath(outline.asPath(), color)

/** Shapes used by the styles. */
object StyleShapes {
    fun round(r: Dp): Shape = RoundedCornerShape(r)
    val circle: Shape = CircleShape
    val pill: Shape = RoundedCornerShape(50)
    /** 751 (A3): a parallelogram leaning by [degrees] (Anstoß chips, −10°) – the label stays upright, the touch area unchanged. */
    fun slanted(degrees: Float): Shape = androidx.compose.foundation.shape.GenericShape { size, _ ->
        val d = kotlin.math.abs(size.height * kotlin.math.tan(Math.toRadians(degrees.toDouble())).toFloat())
        moveTo(d, 0f); lineTo(size.width, 0f); lineTo(size.width - d, size.height); lineTo(0f, size.height); close()
    }
    /** A square standing on its corner (Anstoß's "+"). */
    val diamond: Shape = androidx.compose.foundation.shape.GenericShape { size, _ ->
        moveTo(size.width / 2f, 0f); lineTo(size.width, size.height / 2f); lineTo(size.width / 2f, size.height); lineTo(0f, size.height / 2f); close()
    }
}
