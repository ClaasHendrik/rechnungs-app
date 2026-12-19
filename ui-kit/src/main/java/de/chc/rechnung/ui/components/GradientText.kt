package de.chc.rechnung.ui.components

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush

/**
 * 757 (A6): a gradient for the letters of every [Text] below (the top bar provides the style's title gradient).
 * [Text] draws with the brush instead of the colour; semantics and spelling stay.
 */
val LocalTextBrush = staticCompositionLocalOf<Brush?> { null }
