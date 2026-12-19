package de.chc.rechnung.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.chc.rechnung.ui.theme.Hyperlegible
import de.chc.rechnung.ui.theme.LocalLookExtras
import de.chc.rechnung.ui.theme.LocalStyleSpec

/**
 * 756 (style gap audit A9): a small caption over a value or a group of fields („Umsatz 2026 bisher“, „Zahlungsart“).
 * In Nordlicht II as before (labelMedium, onSurfaceVariant); the other styles draw it in their label font, colour,
 * letter spacing and capitals, Schutzraum on a steel plaque. „Besonders gut lesbar“: plain, no capitals.
 * Only for captions – hints and warnings stay normal text.
 */
@Composable
fun SmallLabel(text: String, modifier: Modifier = Modifier) {
    val spec = LocalStyleSpec.current
    val x = LocalLookExtras.current
    val base = MaterialTheme.typography.labelMedium
    if (base.fontFamily == Hyperlegible) {
        Text(text, modifier = modifier, style = base, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val style = base.copy(fontFamily = spec.labelFont ?: base.fontFamily, letterSpacing = if (spec.labelLetterSpacing != androidx.compose.ui.unit.TextUnit.Unspecified) spec.labelLetterSpacing else base.letterSpacing)
    val m = x.labelPlaque?.let { modifier.background(it, RoundedCornerShape(3.dp)).padding(horizontal = 6.dp, vertical = 2.dp) } ?: modifier
    ProvideCaps(spec.labelCaps) {
        Text(text, modifier = m, style = style, color = x.labelColor ?: MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
