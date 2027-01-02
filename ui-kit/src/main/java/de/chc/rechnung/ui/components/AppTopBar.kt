package de.chc.rechnung.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Constraints
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.drawWithContent

/** True when the title bar is short of space (narrow pane or large Android text size). */
val LocalTopBarCompact = compositionLocalOf { false }

/** Titles grow with the Android text size, but only up to this factor — beyond it they would wrap mid-word. */
private const val TITLE_MAX_FONT_SCALE = 1.2f

/**
 * Drop-in for Material's TopAppBar (0.8.2, large-text check): caps the title's font scale and
 * turns labelled actions ([TopBarAction]) into icon-only buttons when space is tight, so the title
 * stays on one line. Everything else in the app keeps following the Android text size fully.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopAppBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {}
) {
    val density = LocalDensity.current
    val titleDensity = Density(density.density, minOf(density.fontScale, TITLE_MAX_FONT_SCALE))
    // 745 (Galaxy A13 report): a fixed width threshold alone let labelled actions overflow on phones slightly wider
    // than it – Material then lays the actions over the back arrow and squeezes the title to nothing. So the bar
    // measures its actions with words first and switches to icons whenever they don't leave room for arrow + title.
    // 773 (A2): a form with kept input says so under its title bar; for every other screen the line is empty.
    androidx.compose.foundation.layout.Column {
    SubcomposeLayout(modifier.fillMaxWidth()) { constraints ->
        val maxW = constraints.maxWidth
        val byWidth = maxW < (480.dp * density.fontScale).roundToPx()
        val wideActions = if (byWidth) Int.MAX_VALUE else subcompose("probe") {
            CompositionLocalProvider(LocalTopBarCompact provides false) { Row(content = actions) }
        }.maxOfOrNull { it.measure(Constraints()).width } ?: 0
        // Room the bar needs besides the actions: navigation icon with its padding, plus a title of a few words.
        val reserve = (64.dp + 140.dp * minOf(density.fontScale, TITLE_MAX_FONT_SCALE)).roundToPx()
        val compact = byWidth || wideActions + reserve > maxW
        val bar = subcompose("bar") {
            CompositionLocalProvider(LocalTopBarCompact provides compact) {
                StyledBar {
                    androidx.compose.material3.TopAppBar(
                        title = { CompositionLocalProvider(LocalDensity provides titleDensity) { ProvideCaps(de.chc.rechnung.ui.theme.LocalStyleSpec.current.barTitleCaps) { CompositionLocalProvider(LocalTextBrush provides de.chc.rechnung.ui.theme.LocalLookExtras.current.barTitleBrush) { title() } } } },
                        navigationIcon = navigationIcon,
                        actions = actions,
                        colors = barColors()
                    )
                }
            }
        }.map { it.measure(constraints.copy(minWidth = maxW)) }
        val h = bar.maxOfOrNull { it.height } ?: 0
        layout(maxW, h) { bar.forEach { it.placeRelative(0, 0) } }
    }
    KeptLine()
    }
}

/** 747 (full style look): the style's bar colours; Material's defaults for Nordlicht II. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun barColors(): androidx.compose.material3.TopAppBarColors {
    val x = de.chc.rechnung.ui.theme.LocalLookExtras.current
    if (x.barBrush == null && x.barContent == null && x.barTitle == null) return androidx.compose.material3.TopAppBarDefaults.topAppBarColors()
    val d = androidx.compose.material3.TopAppBarDefaults.topAppBarColors()
    val c = x.barContent
    return androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
        containerColor = if (x.barBrush != null) androidx.compose.ui.graphics.Color.Transparent else d.containerColor,
        scrolledContainerColor = if (x.barBrush != null) androidx.compose.ui.graphics.Color.Transparent else d.scrolledContainerColor,
        titleContentColor = x.barTitle ?: c ?: d.titleContentColor,
        navigationIconContentColor = c ?: d.navigationIconContentColor,
        actionIconContentColor = c ?: d.actionIconContentColor
    )
}

/** 747: the bar's background (gradient) and the style's lines or stripes under it; nothing extra for Nordlicht II. */
@Composable
private fun StyledBar(bar: @Composable () -> Unit) {
    val x = de.chc.rechnung.ui.theme.LocalLookExtras.current
    if (x.barBrush == null && x.barRules.isEmpty() && x.barStripes == null) { bar(); return }
    // the tube glows in its own colour: the bottom rule's, at the glow's strength
    val g = x.glow?.takeIf { x.glowBar }?.let { gl -> x.barRules.lastOrNull()?.second?.copy(alpha = gl.alpha) ?: gl }
    androidx.compose.foundation.layout.Column(
        (if (x.barBrush != null) Modifier.background(x.barBrush) else Modifier)
            // 757 (A15): the tube glow under the bar, drawn over the page's top edge (the bar is placed after the body).
            .then(if (g != null) Modifier.drawWithContent {
                drawContent()
                val h = 10.dp.toPx()
                drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(g, g.copy(alpha = 0f)), startY = size.height, endY = size.height + h),
                    topLeft = androidx.compose.ui.geometry.Offset(0f, size.height), size = androidx.compose.ui.geometry.Size(size.width, h))
            } else Modifier)
    ) {
        bar()
        x.barRules.forEach { (h, c) ->
            androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height(h).background(androidx.compose.ui.graphics.SolidColor(c)))
        }
        x.barStripes?.let { (a, b) ->
            androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(8.dp)) {
                drawRect(b)
                val w = 8.dp.toPx(); var px = -size.height
                while (px < size.width) {
                    val p = androidx.compose.ui.graphics.Path().apply {
                        moveTo(px, size.height); lineTo(px + w, size.height); lineTo(px + w + size.height, 0f); lineTo(px + size.height, 0f); close()
                    }
                    drawPath(p, a); px += 2 * w
                }
            }
        }
    }
}


/** A title-bar action with icon and word; icon only (word as description) when the bar is compact. */
@Composable
fun TopBarAction(icon: ImageVector, label: String, onClick: () -> Unit, enabled: Boolean = true) {
    val onBar = de.chc.rechnung.ui.theme.LocalLookExtras.current.barContent
    if (LocalTopBarCompact.current) {
        IconButton(onClick = onClick, enabled = enabled) { Icon(icon, contentDescription = label) }
    } else {
        TextButton(onClick = onClick, enabled = enabled, colors = if (onBar != null) androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = onBar) else androidx.compose.material3.ButtonDefaults.textButtonColors()) {
            Icon(icon, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(label)
        }
    }
}
