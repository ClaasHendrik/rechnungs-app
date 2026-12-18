package de.chc.rechnung.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.chc.rechnung.ui.theme.Hyperlegible
import de.chc.rechnung.ui.theme.LocalLookExtras
import de.chc.rechnung.ui.theme.LocalStyleSpec
import java.time.LocalTime

/** „Guten Morgen!“ from 5 to 11, „Guten Tag!“ until 18, otherwise „Guten Abend!“ (also late at night). */
fun greetingText(now: LocalTime = LocalTime.now()): String = when {
    now.hour < 5 -> "Guten Abend!"
    now.hour < 11 -> "Guten Morgen!"
    now.hour < 18 -> "Guten Tag!"
    else -> "Guten Abend!"
}

/**
 * 757 (style gap audit A16): the greeting line above the company name on Start, in the style's decoration font
 * (one line, never data). Nothing for styles without a greeting font (Nordlicht II). „Besonders gut lesbar“: the line
 * stays, in the body font without capitals, spacing or glow.
 */
@Composable
fun Greeting(modifier: Modifier = Modifier, now: LocalTime = LocalTime.now()) {
    val s = LocalStyleSpec.current; val x = LocalLookExtras.current
    val font = s.greetingFont ?: return
    val legible = MaterialTheme.typography.bodyLarge.fontFamily == Hyperlegible
    val text = greetingText(now).let { if (s.greetingCaps && !legible) it.uppercase() else it }
    val color = x.greetingColor ?: MaterialTheme.colorScheme.primary
    val style = if (legible) MaterialTheme.typography.titleMedium.copy(color = color)
    else TextStyle(
        fontFamily = font, fontSize = s.greetingSp.sp, letterSpacing = s.greetingLetterSpacing, color = color,
        shadow = x.greetingGlow?.let { Shadow(it, Offset.Zero, with(LocalDensity.current) { 12.dp.toPx() }) }
    )
    Text(text, modifier, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
}
