package de.chc.rechnung.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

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
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // 741: 340 → 480 dp – on a 360 dp phone a title plus "Drucken" plus two icons wrapped the title mid-word.
        val compact = maxWidth < 480.dp * density.fontScale
        val titleDensity = Density(density.density, minOf(density.fontScale, TITLE_MAX_FONT_SCALE))
        CompositionLocalProvider(LocalTopBarCompact provides compact) {
            androidx.compose.material3.TopAppBar(
                title = { CompositionLocalProvider(LocalDensity provides titleDensity) { title() } },
                navigationIcon = navigationIcon,
                actions = actions
            )
        }
    }
}

/** A title-bar action with icon and word; icon only (word as description) when the bar is compact. */
@Composable
fun TopBarAction(icon: ImageVector, label: String, onClick: () -> Unit, enabled: Boolean = true) {
    if (LocalTopBarCompact.current) {
        IconButton(onClick = onClick, enabled = enabled) { Icon(icon, contentDescription = label) }
    } else {
        TextButton(onClick = onClick, enabled = enabled) {
            Icon(icon, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(label)
        }
    }
}
