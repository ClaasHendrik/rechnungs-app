package de.chc.rechnung.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.chc.rechnung.ui.theme.LocalLookExtras
import de.chc.rechnung.ui.theme.LocalStyleSpec
import de.chc.rechnung.ui.theme.glow
import de.chc.rechnung.ui.theme.hardShadow

/**
 * Keyboard focus made visible (D32): a thick orange frame around the
 * element that has the keyboard focus (Tab / arrow keys). Touch does not
 * move the focus to buttons, so the frame only shows when working with the
 * keyboard.
 */
val FocusFrameColor = Color(0xFFC2412F)

/** 0.8.2: the frame uses the theme accent (Nordlicht II "focus ring"), also in dark mode. */
fun Modifier.focusFrame(shape: Shape = RoundedCornerShape(50)): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    val color = MaterialTheme.colorScheme.primary
    this
        .onFocusChanged { focused = it.hasFocus }
        .then(if (focused) Modifier.border(3.dp, color, shape) else Modifier)
}

// Drop-in replacements for the Material 3 controls (same names, imported
// explicitly by the screens), adding the focus frame and — for chips — a
// clearly visible selected state (D34).

/** 747: the style's ink outline (full look), or null when the style has none (Nordlicht II). */
@Composable
fun styleBorder(): androidx.compose.foundation.BorderStroke? {
    val s = LocalStyleSpec.current; val c = LocalLookExtras.current.outlineColor
    return if (s.outline > 0.dp && c != null) androidx.compose.foundation.BorderStroke(s.outline, c) else null
}

/** 747: hard offset shadow (and glow, if [glow]) of the style around an element of [shape]. */
@Composable
fun Modifier.styleDecor(shape: Shape, glow: Boolean = false, shadow: Boolean = true, shadowColor: Color? = null): Modifier {
    val s = LocalStyleSpec.current; val x = LocalLookExtras.current
    // A disabled button is see-through: no shadow under it, or the shadow would show through as a dark block.
    return this.then(if (glow) Modifier.glow(x.glow, shape) else Modifier).let { if (shadow) it.hardShadow(s.shadowOffset, shadowColor ?: x.shadowColor, shape) else it }
}

/*
 * 751 (style gap audit A1/A4): a style's own face (gradient, inset bar) is drawn by a modifier, so it has to sit on
 * the control's visible size. Material centres a small control (40 dp button, 32 dp chip) in a 48 dp touch box
 * inside its own modifier chain; [visibleSize] moves that 48 dp box in front of our face instead – same touch area,
 * same layout, the face no longer spills into the touch margin.
 */
@Composable
private fun VisibleSize(content: @Composable () -> Unit) =
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalMinimumInteractiveComponentSize provides androidx.compose.ui.unit.Dp.Unspecified, content = content)

/** Fill [brush] in [shape], plus an inset bar (height, colour) along the bottom edge (Schutzraum). */
private fun Modifier.face(brush: androidx.compose.ui.graphics.Brush, shape: Shape, inset: Pair<androidx.compose.ui.unit.Dp, Color>? = null): Modifier =
    this.background(brush, shape).then(if (inset == null) Modifier else Modifier.drawBehind {
        val path = androidx.compose.ui.graphics.Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawBehind)) }
        val h = inset.first.toPx()
        clipPath(path) { drawRect(inset.second, topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - h), size = androidx.compose.ui.geometry.Size(size.width, h)) }
    })

/** The label in the chip font of the style (unless „Besonders gut lesbar“ is on). */
@Composable
private fun chipLabel(label: @Composable () -> Unit): @Composable () -> Unit {
    val f = LocalStyleSpec.current.chipFont
    val caps = LocalStyleSpec.current.chipCaps
    val legible = MaterialTheme.typography.bodyLarge.fontFamily == de.chc.rechnung.ui.theme.Hyperlegible
    if ((f == null && !caps) || legible) return label
    return { ProvideCaps(caps) { if (f == null) label() else androidx.compose.material3.ProvideTextStyle(LocalTextStyle.current.copy(fontFamily = f)) { label() } } }
}

/** 747: button labels in the style's button font (e.g. Noir's small capitals); unchanged without one. */
@Composable
private fun styledLabel(content: @Composable RowScope.() -> Unit): @Composable RowScope.() -> Unit {
    val s = LocalStyleSpec.current
    val legible = MaterialTheme.typography.bodyLarge.fontFamily == de.chc.rechnung.ui.theme.Hyperlegible
    if ((s.buttonFont == null && !s.buttonCaps) || legible) return content
    return {
        ProvideCaps(s.buttonCaps) {
            if (s.buttonFont == null) content()
            else androidx.compose.material3.ProvideTextStyle(LocalTextStyle.current.let { t -> t.copy(fontFamily = s.buttonFont, letterSpacing = s.buttonLetterSpacing, fontSize = if (s.buttonFontScale != 1f && t.fontSize.isSp) t.fontSize * s.buttonFontScale else t.fontSize) }) { content() }
        }
    }
}

@Composable
fun Button(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(containerColor = de.chc.rechnung.ui.theme.AppColors.current.accentFill, contentColor = de.chc.rechnung.ui.theme.AppColors.current.onAccent),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    /** 747: true for the few places that showed Material's own button; it stays exactly that in Nordlicht II. */
    materialDefaults: Boolean = false,
    content: @Composable RowScope.() -> Unit
) {
    if (materialDefaults && plainStyle()) { androidx.compose.material3.Button(onClick, modifier, enabled, contentPadding = contentPadding, content = content); return }
    val styled = LocalStyleSpec.current.buttonShape
    val shape = styled ?: ButtonDefaults.shape
    val x = LocalLookExtras.current
    val brush = x.mainButtonBrush
    // 751 (A4): the style's own main-button face – only for the accent button in its default colours, and only while enabled.
    if (brush != null && enabled && colors == ButtonDefaults.buttonColors(containerColor = de.chc.rechnung.ui.theme.AppColors.current.accentFill, contentColor = de.chc.rechnung.ui.theme.AppColors.current.onAccent)) {
        val s = LocalStyleSpec.current
        val border = x.mainButtonBorder?.let { androidx.compose.foundation.BorderStroke(if (s.outline > 0.dp) s.outline else 1.dp, it) } ?: styleBorder()
        VisibleSize {
            androidx.compose.material3.Button(
                onClick, modifier.minimumInteractiveComponentSize().styleDecor(shape, glow = true).face(brush, shape, x.mainButtonInset).focusFrame(shape), true,
                shape = shape, colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = x.mainButtonContent ?: de.chc.rechnung.ui.theme.AppColors.current.onAccent),
                border = border, contentPadding = contentPadding, content = styledLabel(content)
            )
        }
        return
    }
    androidx.compose.material3.Button(
        onClick, modifier.styleDecor(shape, glow = enabled, shadow = enabled).let { if (styled != null) it.focusFrame(shape) else it.focusFrame() }, enabled,
        shape = shape, colors = colors, border = styleBorder(), contentPadding = contentPadding, content = styledLabel(content)
    )
}

@Composable
fun OutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    materialDefaults: Boolean = false,
    content: @Composable RowScope.() -> Unit
) {
    if (materialDefaults && plainStyle()) { androidx.compose.material3.OutlinedButton(onClick, modifier, enabled, contentPadding = contentPadding, content = content); return }
    val s = LocalStyleSpec.current; val x = LocalLookExtras.current
    val shape = s.buttonShape ?: ButtonDefaults.outlinedShape
    val width = if (s.outline > 0.dp) s.outline else 1.5.dp
    val color = x.buttonBorder ?: x.outlineColor ?: MaterialTheme.colorScheme.primary
    androidx.compose.material3.OutlinedButton(
        onClick, modifier.styleDecor(shape, glow = enabled && x.glowOutlined, shadow = enabled).let { if (s.buttonShape != null) it.focusFrame(shape) else it.focusFrame() }, enabled,
        shape = shape, contentPadding = contentPadding,
        // With a hard shadow the button needs a solid face (the sheets show it on the card colour), else the shadow shows through.
        colors = if (s.shadowOffset > 0.dp && colors == ButtonDefaults.outlinedButtonColors()) ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainer) else colors,
        border = androidx.compose.foundation.BorderStroke(width, if (enabled) color else MaterialTheme.colorScheme.outlineVariant),
        content = styledLabel(content)
    )
}

@Composable
fun TextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.textButtonColors(),
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    materialDefaults: Boolean = false,
    content: @Composable RowScope.() -> Unit
) {
    if (materialDefaults && plainStyle()) { androidx.compose.material3.TextButton(onClick, modifier, enabled, colors = colors, contentPadding = contentPadding, content = content); return }
    androidx.compose.material3.TextButton(onClick, modifier.focusFrame(), enabled, colors = colors, contentPadding = contentPadding, content = styledLabel(content))
}

@Composable
fun IconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable () -> Unit) =
    androidx.compose.material3.IconButton(onClick, modifier.focusFrame(CircleShape), enabled, content = content)

@Composable
fun FloatingActionButton(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val styled = LocalStyleSpec.current.fabShape
    val x = LocalLookExtras.current
    val b = x.fabRing?.let { androidx.compose.foundation.BorderStroke(it.first, it.second) } ?: styleBorder()
    if (styled == null && b == null && LocalStyleSpec.current.shadowOffset == 0.dp && x.glow == null && x.fabBrush == null) {
        androidx.compose.material3.FloatingActionButton(onClick, modifier.focusFrame(RoundedCornerShape(16.dp)), containerColor = de.chc.rechnung.ui.theme.AppColors.current.accentFill, contentColor = de.chc.rechnung.ui.theme.AppColors.current.onAccent, content = content)
        return
    }
    val shape = styled ?: androidx.compose.material3.FloatingActionButtonDefaults.shape
    val brush = x.fabBrush
    androidx.compose.material3.FloatingActionButton(
        onClick, modifier.styleDecor(shape, glow = true, shadowColor = x.fabShadowColor).then(if (brush != null) Modifier.face(brush, shape) else Modifier).focusFrame(shape).then(if (b != null) Modifier.border(b, shape) else Modifier),
        shape = shape, containerColor = if (brush != null) Color.Transparent else de.chc.rechnung.ui.theme.AppColors.current.accentFill,
        contentColor = x.fabContent ?: de.chc.rechnung.ui.theme.AppColors.current.onAccent, content = content
    )
}

/** 747: same as Material's, styled like [FloatingActionButton]; unchanged for Nordlicht II. */
@Composable
private fun extendedFabLook(): Triple<Shape, Color, Color> {
    val s = LocalStyleSpec.current
    if (s == de.chc.rechnung.ui.theme.StyleSpec()) return Triple(
        androidx.compose.material3.FloatingActionButtonDefaults.extendedFabShape,
        androidx.compose.material3.FloatingActionButtonDefaults.containerColor,
        androidx.compose.material3.contentColorFor(androidx.compose.material3.FloatingActionButtonDefaults.containerColor)
    )
    val shape = s.fabShape?.takeIf { it != CircleShape && it != de.chc.rechnung.ui.theme.StyleShapes.diamond } ?: s.buttonShape ?: androidx.compose.material3.FloatingActionButtonDefaults.extendedFabShape
    val x = LocalLookExtras.current
    return Triple(shape, if (x.fabBrush != null) Color.Transparent else de.chc.rechnung.ui.theme.AppColors.current.accentFill, x.fabContent ?: de.chc.rechnung.ui.theme.AppColors.current.onAccent)
}

@Composable
private fun Modifier.extendedFabDecor(shape: Shape): Modifier {
    val x = LocalLookExtras.current
    val b = x.fabRing?.let { androidx.compose.foundation.BorderStroke(it.first, it.second) } ?: styleBorder()
    return styleDecor(shape, glow = true, shadowColor = x.fabShadowColor).then(x.fabBrush?.let { Modifier.face(it, shape) } ?: Modifier).then(if (b != null) Modifier.border(b, shape) else Modifier)
}

@Composable
fun ExtendedFloatingActionButton(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val (shape, bg, fg) = extendedFabLook()
    androidx.compose.material3.ExtendedFloatingActionButton(onClick = onClick, modifier = modifier.extendedFabDecor(shape), shape = shape, containerColor = bg, contentColor = fg, content = content)
}

@Composable
fun ExtendedFloatingActionButton(text: @Composable () -> Unit, icon: @Composable () -> Unit, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val (shape, bg, fg) = extendedFabLook()
    androidx.compose.material3.ExtendedFloatingActionButton(text = text, icon = icon, onClick = onClick, modifier = modifier.extendedFabDecor(shape), shape = shape, containerColor = bg, contentColor = fg)
}

/** Selected = filled accent with a check mark; not selected = outlined. */
@Composable
fun FilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    materialDefaults: Boolean = false
) {
    if (materialDefaults && plainStyle()) { androidx.compose.material3.FilterChip(selected = selected, onClick = onClick, label = label, modifier = modifier, enabled = enabled); return }
    val s = LocalStyleSpec.current; val x = LocalLookExtras.current
    val shape = s.chipShape ?: FilterChipDefaults.shape
    // 751 (A1): the style's own active chip (gradient, colours, outline-only); the check icon always stays (Claas, rule 14).
    val activeFill = if (selected && enabled) x.chipActiveFill else null
    val activeContent = x.chipActiveContent ?: MaterialTheme.colorScheme.onPrimary
    val chip: @Composable (Modifier) -> Unit = { m ->
        androidx.compose.material3.FilterChip(
            selected = selected,
            onClick = onClick,
            label = chipLabel(label),
            modifier = m,
            enabled = enabled,
            shape = shape,
            leadingIcon = if (selected) ({ Icon(Icons.Filled.Check, contentDescription = null, Modifier.size(18.dp)) }) else null,
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = if (x.chipActiveFill != null) Color.Transparent else MaterialTheme.colorScheme.primary,
                selectedLabelColor = activeContent,
                selectedLeadingIconColor = activeContent,
                disabledSelectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            ),
            border = FilterChipDefaults.filterChipBorder(
                enabled = enabled, selected = selected,
                borderColor = x.outlineColor ?: MaterialTheme.colorScheme.outline, borderWidth = if (s.outline > 0.dp) s.outline else 1.5.dp,
                selectedBorderColor = x.chipActiveBorder ?: if (s.outline > 0.dp && x.outlineColor != null) x.outlineColor else Color.Transparent,
                selectedBorderWidth = if (s.outline > 0.dp) s.outline else if (x.chipActiveBorder != null) 1.5.dp else 0.dp
            )
        )
    }
    val base = modifier.focusFrame(if (s.chipShape != null) shape else RoundedCornerShape(8.dp))
    if (activeFill == null) chip(base.then(if (selected) Modifier.glow(x.glow, shape, 6.dp) else Modifier))
    else VisibleSize { chip(modifier.minimumInteractiveComponentSize().glow(x.glow, shape, 6.dp).face(activeFill, shape).focusFrame(shape)) }
}

@Composable
fun Switch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) =
    androidx.compose.material3.Switch(checked, onCheckedChange, modifier.focusFrame(), enabled = enabled)

@Composable
fun Checkbox(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) =
    androidx.compose.material3.Checkbox(checked, onCheckedChange, modifier.focusFrame(RoundedCornerShape(6.dp)), enabled = enabled)

@Composable
fun RadioButton(selected: Boolean, onClick: (() -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) =
    androidx.compose.material3.RadioButton(selected, onClick, modifier.focusFrame(CircleShape), enabled = enabled)

/**
 * A row that is one switch or tick box as a whole: TalkBack reads its text as the name, and a tap anywhere switches it.
 * The control inside gets [rowControl] and no action of its own.
 */
fun Modifier.toggleRow(checked: Boolean, role: Role, onChange: (Boolean) -> Unit): Modifier =
    focusFrame(RoundedCornerShape(8.dp)).toggleable(checked, role = role, onValueChange = onChange)

/** The same for one of several choices. */
fun Modifier.choiceRow(selected: Boolean, onClick: () -> Unit): Modifier =
    focusFrame(RoundedCornerShape(8.dp)).selectable(selected, role = Role.RadioButton, onClick = onClick)

/** Without an action of its own a control takes less room; this keeps the usual 48 dp, so no row changes its height. */
@Composable
fun Modifier.rowControl(): Modifier = minimumInteractiveComponentSize()

/** A name for TalkBack where the text beside the control must not switch it (tax, consents). */
fun Modifier.named(name: String): Modifier = semantics { contentDescription = name }

/**
 * Buttons side by side; one that has no room left goes into the next line. In a plain Row the last button gets what the
 * others leave, with large text or a wide look down to one letter per line („Alle Preise ändern“, 25.12.2026).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ButtonRow(modifier: Modifier = Modifier, gap: Dp = 8.dp, content: @Composable () -> Unit) =
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(gap), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }

/** 747: true in Nordlicht II (no style-sheet look set). */
@Composable
fun plainStyle(): Boolean = LocalStyleSpec.current == de.chc.rechnung.ui.theme.StyleSpec()
