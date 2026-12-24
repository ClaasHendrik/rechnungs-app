package de.chc.rechnung.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import kotlin.math.roundToInt
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics

/**
 * Build 725 alignment rules (Claas, 10.12.2026): everything on a screen sits on a few shared edges, and
 * elements that belong together have the same size, so functional areas can be told apart by layout alone.
 *
 * - Page edge: [Gap.page] on every screen.
 * - Cards never push their content inwards: a [SectionCard] reaches [Gap.cardBleed] into the page edge, so
 *   a field inside a card is exactly as wide as a field outside it, and text starts on the same line.
 * - Inside one area the gap is [Gap.s]; between areas it is [Gap.l] (see [SectionSpacer]).
 * - Buttons stacked under each other are full width and [Gap.action] tall ([actionButton]); a choice of
 *   a few options is one row of equal parts ([ChoiceRow]).
 */
object Gap {
    val xs = 4.dp
    val s = 8.dp
    val m = 16.dp
    val l = 24.dp
    val page = 16.dp
    val cardBleed = 8.dp
    val action = 52.dp
}

/** Lets an element reach [by] beyond its parent's content edge on both sides (the parent's padding). */
fun Modifier.bleed(by: Dp): Modifier = layout { measurable, constraints ->
    val extra = by.roundToPx() * 2
    if (!constraints.hasBoundedWidth) {
        val p = measurable.measure(constraints)
        return@layout layout(p.width, p.height) { p.place(0, 0) }
    }
    val p = measurable.measure(constraints.copy(minWidth = constraints.maxWidth + extra, maxWidth = constraints.maxWidth + extra))
    layout(constraints.maxWidth, p.height) { p.place(-by.roundToPx(), 0) }
}

/** Full width, same height for every action button in a stack. */
fun Modifier.actionButton(): Modifier = this.fillMaxWidth().heightIn(min = Gap.action)

/**
 * A card for one functional area. Its content lines up with the page content outside the card (the card
 * itself reaches into the page edge). Only use it inside a parent that has the page padding.
 */
@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    colors: CardColors = CardDefaults.cardColors(),
    onClick: (() -> Unit)? = null,
    spacing: Dp = Gap.s,
    /** 751: filled overdue card in the optional styles (see [Card]). */
    overdue: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val clickMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    Card(modifier.fillMaxWidth().bleed(Gap.cardBleed).then(clickMod), colors = colors, overdue = overdue) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = Gap.cardBleed, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(spacing)
        ) {
            if (title != null) Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

/** The larger gap that separates two functional areas (on top of the column's own spacing). */
@Composable
fun SectionSpacer() = Spacer(Modifier.height(Gap.l - Gap.s))

/** Two (or more) fields side by side in equal parts with the standard gap. */
@Composable
fun EqualRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) =
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Gap.s), content = content)

/**
 * One choice out of a few options as equal-width parts that fill the row. Up to [maxPerRow] options share
 * one row; more options wrap, and every row has the same number of columns, so the parts line up.
 * [extraLabel]/[onExtra] add one more part at the end (e.g. "+ eigene") in the same grid.
 */
@Composable
fun <T> ChoiceRow(
    options: List<T>,
    selected: T?,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    maxPerRow: Int = if (options.any { label(it).length > 12 }) 2 else 3,
    extraLabel: String? = null,
    onExtra: () -> Unit = {}
) {
    val items: List<Any?> = options + (if (extraLabel != null) listOf(ExtraItem) else emptyList())
    val perRow = items.size.coerceIn(1, maxPerRow)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Gap.xs)) {
        items.chunked(perRow).forEach { row ->
            EqualRow {
                row.forEach { o ->
                    @Suppress("UNCHECKED_CAST")
                    if (o === ExtraItem) Segment(extraLabel!!, false, enabled, Modifier.weight(1f)) { onExtra() }
                    else Segment(label(o as T), selected == o, enabled, Modifier.weight(1f)) { onSelect(o) }
                }
                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

private object ExtraItem

/**
 * Several on/off choices (e.g. months) as the same equal-width segments as [ChoiceRow], in a grid with
 * [perRow] columns. Pick [perRow] so it divides the number of options (12 months → 4), then every row is full.
 */
@Composable
fun <T> ToggleGrid(
    options: List<T>,
    isSelected: (T) -> Boolean,
    label: (T) -> String,
    onToggle: (T) -> Unit,
    modifier: Modifier = Modifier,
    perRow: Int = 4,
    enabled: Boolean = true
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Gap.xs)) {
        options.chunked(perRow).forEach { row ->
            EqualRow {
                row.forEach { o -> Segment(label(o), isSelected(o), enabled, Modifier.weight(1f)) { onToggle(o) } }
                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/**
 * One part of a [ChoiceRow]: selected = filled accent with bold text, otherwise outlined. No check icon,
 * so a label like "Überweisung" fits a third of a phone row (725; filled vs. outlined reads without colour).
 */
@Composable
private fun Segment(text: String, selected: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)
    val cs = MaterialTheme.colorScheme
    val container = when { selected && enabled -> cs.primary; selected -> cs.primary.copy(alpha = 0.45f); else -> androidx.compose.ui.graphics.Color.Transparent }
    androidx.compose.material3.Surface(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        color = container,
        contentColor = if (selected) cs.onPrimary else cs.onSurface,
        border = if (selected) null else androidx.compose.foundation.BorderStroke(1.5.dp, if (enabled) cs.outline else cs.outlineVariant),
        modifier = modifier.height(44.dp).focusFrame(shape).androidxSelectable(selected)
    ) {
        androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().padding(horizontal = 6.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
            val main = MaterialTheme.typography.labelLarge.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
            // 741: "Word\nsubline" shows as two lines (word at full size, subline small) instead of one shrunk, cut line.
            val lines = text.split('\n', limit = 2)
            if (lines.size == 2) {
                androidx.compose.foundation.layout.Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                    FitText(lines[0], style = main, textAlign = TextAlign.Center, wrap = false)
                    FitText(lines[1], style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, wrap = false)
                }
            } else {
                FitText(text, style = main, textAlign = TextAlign.Center, wrap = false)
            }
        }
    }
}

/** Tells accessibility services (and tests) that the part is a selectable option and whether it is chosen. */
private fun Modifier.androidxSelectable(selected: Boolean): Modifier =
    this.semantics { this.selected = selected; role = Role.RadioButton }

/**
 * Drop-in for `Card(Modifier.fillMaxWidth())` on a padded page: the card reaches into the page edge and
 * the caller's inner padding uses [Gap.cardBleed] horizontally, so the card's content lines up with the page.
 */
@Composable
fun AlignedCard(
    modifier: Modifier = Modifier,
    colors: CardColors = CardDefaults.cardColors(),
    content: @Composable ColumnScope.() -> Unit
) = Card(modifier.bleed(Gap.cardBleed), colors = colors, content = content)

/**
 * Two fields side by side, or one below the other where half the width is too narrow for a date beside its
 * calendar button (large text on a phone). Give the fields `Modifier.fillMaxWidth()`.
 */
@Composable
fun FieldPair(gap: Dp = Gap.s, centered: Boolean = false, content: @Composable () -> Unit) {
    Layout(content, Modifier.fillMaxWidth()) { fields, constraints ->
        val between = gap.roundToPx()
        val half = (constraints.maxWidth - between) / 2
        val stacked = fields.size < 2 || half < narrowestDateField()
        // The last of two side by side takes the odd pixel, as a Row with equal weights does.
        val placed = fields.mapIndexed { i, field ->
            val width = if (stacked) constraints.maxWidth else if (i == 0) half else constraints.maxWidth - between - half
            field.measure(Constraints(minWidth = width, maxWidth = width))
        }
        val height = if (stacked) placed.sumOf { it.height } + between * (placed.size - 1).coerceAtLeast(0) else placed.maxOf { it.height }
        layout(constraints.maxWidth, height) {
            var y = 0
            placed.forEachIndexed { i, p ->
                if (stacked) { p.placeRelative(0, y); y += p.height + between }
                else p.placeRelative(i * (half + between), if (centered) (height - p.height) / 2 else 0)
            }
        }
    }
}

/** A whole date, the field's padding and the calendar button; it grows with the phone's text size. */
private fun Density.narrowestDateField(): Int = (64.dp.toPx() + 82.dp.toPx() * fontScale).roundToInt()

/**
 * Exactly one cell of an [EqualRow] with two parts, for a field that stands alone (e.g. a single date). The full
 * width where half of it would cut a date off.
 */
fun Modifier.halfWidth(): Modifier = layout { measurable, constraints ->
    if (!constraints.hasBoundedWidth) {
        val p = measurable.measure(constraints)
        return@layout layout(p.width, p.height) { p.place(0, 0) }
    }
    val half = ((constraints.maxWidth - Gap.s.roundToPx()) / 2).coerceAtLeast(0)
    val w = if (half < narrowestDateField()) constraints.maxWidth else half
    val p = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
    layout(p.width, p.height) { p.place(0, 0) }
}
