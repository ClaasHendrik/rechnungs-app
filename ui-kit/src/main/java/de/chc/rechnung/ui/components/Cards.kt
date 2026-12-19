package de.chc.rechnung.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CardElevation
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import de.chc.rechnung.ui.theme.glow
import de.chc.rechnung.ui.theme.LocalLookExtras
import de.chc.rechnung.ui.theme.LocalStyleSpec
import de.chc.rechnung.ui.theme.rivets
import de.chc.rechnung.ui.theme.hardShadow

/*
 * 747 (S, full style look): drop-in replacements for Material 3's Card and OutlinedCard (same names, imported
 * explicitly by the screens). They add the style's card shape, ink outline, hard shadow, outer ring (Noir) and
 * rivets (Werk 17); with Nordlicht II (no style spec) they are exactly Material's cards.
 */

@Composable
private fun Modifier.cardDecor(shape: Shape): Modifier {
    val s = LocalStyleSpec.current; val x = LocalLookExtras.current
    val ring = x.cardRing
    return this
        .then(if (x.glowCards) Modifier.glow(x.glow, shape, 8.dp) else Modifier)
        .then(if (ring != null) Modifier.drawBehind {
            val g = 4.dp.toPx(); val w = 1.dp.toPx()
            drawRect(ring, topLeft = androidx.compose.ui.geometry.Offset(-g, -g),
                size = androidx.compose.ui.geometry.Size(size.width + 2 * g, size.height + 2 * g), style = Stroke(w))
        } else Modifier)
        .then(if (s.cardShadowOffset != null) Modifier.hardShadow(s.cardShadowOffset, x.shadowColor, shape) else Modifier.styleDecor(shape))
        .rivets(s.rivets, x.outlineColor ?: androidx.compose.ui.graphics.Color.Gray)
}

/** 752: the card's ink outline – the style's card colour where it has one ([LookExtras.cardOutline]). */
@Composable
private fun cardBorder(): BorderStroke? {
    val s = LocalStyleSpec.current; val x = LocalLookExtras.current; val c = x.cardOutline
    // 757 (A14): a gradient card border where the style has one.
    if (x.cardBorderBrush != null && s.outline > 0.dp) return BorderStroke(s.outline, x.cardBorderBrush)
    return if (c != null && s.outline > 0.dp) BorderStroke(s.outline, c) else styleBorder()
}

@Composable
fun Card(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    colors: CardColors = CardDefaults.cardColors(),
    elevation: CardElevation = CardDefaults.cardElevation(),
    border: BorderStroke? = null,
    /** 751 (A12): an overdue card – filled in the style's alert colour in the optional styles; ignored in Nordlicht II. */
    overdue: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val s = LocalStyleSpec.current
    val sh = shape ?: s.cardShape ?: CardDefaults.shape
    val filled = overdue && s.filledOverdue
    androidx.compose.material3.Card(
        modifier.cardDecor(sh).then(if (filled) Modifier.overdueFace(sh) else Modifier), shape = sh,
        colors = if (filled) overdueCardColors() else colors, elevation = elevation, border = border ?: cardBorder()
        , content = content
    )
}

/** 751 (A12): colours of a filled overdue card; the fill is errorContainer unless the style draws its own ([overdueFace]). */
@Composable
fun overdueCardColors(): CardColors {
    val x = LocalLookExtras.current
    return CardDefaults.cardColors(
        containerColor = if (x.overdueBrush != null) androidx.compose.ui.graphics.Color.Transparent else MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer
    )
}

/** True when overdue cards are filled (optional styles); then texts on them use the card's content colour. */
@Composable
fun overdueFilled(): Boolean = LocalStyleSpec.current.filledOverdue

/** The style's own overdue fill (Anstoß gradient) and inner line (Noir: 1 dp rose line, 3 dp in from the edge). */
@Composable
private fun Modifier.overdueFace(shape: Shape): Modifier {
    val x = LocalLookExtras.current
    val brush = x.overdueBrush; val line = x.overdueInnerLine
    return this
        .then(if (brush != null) Modifier.background(brush, shape) else Modifier)
        .then(if (line != null) Modifier.drawWithContent {
            drawContent()
            val g = 3.5.dp.toPx(); val w = 1.dp.toPx()
            drawRect(line, topLeft = androidx.compose.ui.geometry.Offset(g, g), size = androidx.compose.ui.geometry.Size(size.width - 2 * g, size.height - 2 * g), style = Stroke(w))
        } else Modifier)
}

@Composable
fun OutlinedCard(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    colors: CardColors = CardDefaults.outlinedCardColors(),
    elevation: CardElevation = CardDefaults.outlinedCardElevation(),
    border: BorderStroke = cardBorder() ?: CardDefaults.outlinedCardBorder(),
    content: @Composable ColumnScope.() -> Unit
) {
    val sh = shape ?: LocalStyleSpec.current.cardShape ?: CardDefaults.outlinedShape
    androidx.compose.material3.OutlinedCard(modifier.cardDecor(sh), shape = sh, colors = colors, elevation = elevation, border = border, content = content)
}
