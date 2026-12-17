package de.chc.rechnung.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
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
import de.chc.rechnung.ui.theme.LocalLookExtras
import de.chc.rechnung.ui.theme.LocalStyleSpec
import de.chc.rechnung.ui.theme.glow
import de.chc.rechnung.ui.theme.hardShadow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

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
internal fun styleBorder(): androidx.compose.foundation.BorderStroke? {
    val s = LocalStyleSpec.current; val c = LocalLookExtras.current.outlineColor
    return if (s.outline > 0.dp && c != null) androidx.compose.foundation.BorderStroke(s.outline, c) else null
}

/** 747: hard offset shadow (and glow, if [glow]) of the style around an element of [shape]. */
@Composable
internal fun Modifier.styleDecor(shape: Shape, glow: Boolean = false, shadow: Boolean = true): Modifier {
    val s = LocalStyleSpec.current; val x = LocalLookExtras.current
    // A disabled button is see-through: no shadow under it, or the shadow would show through as a dark block.
    return this.then(if (glow) Modifier.glow(x.glow, shape) else Modifier).let { if (shadow) it.hardShadow(s.shadowOffset, x.shadowColor, shape) else it }
}

/** 747: button labels in the style's button font (e.g. Noir's small capitals); unchanged without one. */
@Composable
private fun styledLabel(content: @Composable RowScope.() -> Unit): @Composable RowScope.() -> Unit {
    val s = LocalStyleSpec.current
    val legible = MaterialTheme.typography.bodyLarge.fontFamily == de.chc.rechnung.ui.theme.Hyperlegible
    if (s.buttonFont == null || legible) return content
    return {
        androidx.compose.material3.ProvideTextStyle(LocalTextStyle.current.let { t -> t.copy(fontFamily = s.buttonFont, letterSpacing = s.buttonLetterSpacing, fontSize = if (s.buttonFontScale != 1f && t.fontSize.isSp) t.fontSize * s.buttonFontScale else t.fontSize) }) { content() }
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
        onClick, modifier.styleDecor(shape, shadow = enabled).let { if (s.buttonShape != null) it.focusFrame(shape) else it.focusFrame() }, enabled,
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
    val b = styleBorder()
    if (styled == null && b == null && LocalStyleSpec.current.shadowOffset == 0.dp && LocalLookExtras.current.glow == null) {
        androidx.compose.material3.FloatingActionButton(onClick, modifier.focusFrame(RoundedCornerShape(16.dp)), containerColor = de.chc.rechnung.ui.theme.AppColors.current.accentFill, contentColor = de.chc.rechnung.ui.theme.AppColors.current.onAccent, content = content)
        return
    }
    val shape = styled ?: androidx.compose.material3.FloatingActionButtonDefaults.shape
    androidx.compose.material3.FloatingActionButton(
        onClick, modifier.styleDecor(shape, glow = true).focusFrame(shape).then(if (b != null) Modifier.border(b, shape) else Modifier),
        shape = shape, containerColor = de.chc.rechnung.ui.theme.AppColors.current.accentFill, contentColor = de.chc.rechnung.ui.theme.AppColors.current.onAccent, content = content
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
    val shape = s.fabShape?.takeIf { it != CircleShape } ?: s.buttonShape ?: androidx.compose.material3.FloatingActionButtonDefaults.extendedFabShape
    return Triple(shape, de.chc.rechnung.ui.theme.AppColors.current.accentFill, de.chc.rechnung.ui.theme.AppColors.current.onAccent)
}

@Composable
private fun Modifier.extendedFabDecor(shape: Shape): Modifier {
    val b = styleBorder()
    return styleDecor(shape, glow = true).then(if (b != null) Modifier.border(b, shape) else Modifier)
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
    androidx.compose.material3.FilterChip(
        selected = selected,
        onClick = onClick,
        label = label,
        modifier = modifier.focusFrame(if (s.chipShape != null) shape else RoundedCornerShape(8.dp)).then(if (selected) Modifier.glow(x.glow, shape, 6.dp) else Modifier),
        enabled = enabled,
        shape = shape,
        leadingIcon = if (selected) ({ Icon(Icons.Filled.Check, contentDescription = null, Modifier.size(18.dp)) }) else null,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
            disabledSelectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = enabled, selected = selected,
            borderColor = x.outlineColor ?: MaterialTheme.colorScheme.outline, borderWidth = if (s.outline > 0.dp) s.outline else 1.5.dp,
            selectedBorderColor = if (s.outline > 0.dp && x.outlineColor != null) x.outlineColor else Color.Transparent,
            selectedBorderWidth = if (s.outline > 0.dp) s.outline else 0.dp
        )
    )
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

/** 747: true in Nordlicht II (no style-sheet look set). */
@Composable
fun plainStyle(): Boolean = LocalStyleSpec.current == de.chc.rechnung.ui.theme.StyleSpec()
