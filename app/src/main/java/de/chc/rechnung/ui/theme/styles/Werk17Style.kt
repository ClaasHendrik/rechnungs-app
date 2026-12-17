package de.chc.rechnung.ui.theme.styles

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.chc.rechnung.R
import de.chc.rechnung.ui.theme.AppStyle
import de.chc.rechnung.ui.theme.NordlichtDarkColors
import de.chc.rechnung.ui.theme.NordlichtDarkPalette
import de.chc.rechnung.ui.theme.NordlichtLightColors
import de.chc.rechnung.ui.theme.NordlichtLightPalette
import de.chc.rechnung.ui.theme.StyleLook

/*
 * Optional style "Werk 17" (S1, Claas 17.12.2026; source: brand/styles/, style samples).
 * Industrial workshop: concrete and steel, signal orange for the main action, terminal green for "done".
 * Heading font Saira Condensed Bold, shipped UNMODIFIED (its OFL reserves the name "Saira"); body text and figures stay in the app font.
 * Loud warning (rule 7): a pinkish red (light C8102E, dark FF5C7A), kept apart from the signal orange by hue; in dark the two have the same brightness, so the warning always comes with its icon and "!" header.
 * Every look passes StyleContrastTest (WCAG AA).
 */

val SairaHeading = FontFamily(Font(R.font.saira_condensed_bold, FontWeight.Bold))

private val Werk17Light = StyleLook(
    colors = NordlichtLightColors.copy(
        primary = Color(0xFFA84300), onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFFE0CC), onPrimaryContainer = Color(0xFF121417),
        secondary = Color(0xFF4A5058), onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFDDE0E4), onSecondaryContainer = Color(0xFF121417),
        tertiary = Color(0xFF1E7A3C),
        background = Color(0xFFECEDEE), onBackground = Color(0xFF121417), surface = Color(0xFFECEDEE), onSurface = Color(0xFF121417),
        surfaceVariant = Color(0xFFE0E2E5), onSurfaceVariant = Color(0xFF4A5058),
        surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFFFFFF), surfaceContainer = Color(0xFFFFFFFF),
        surfaceContainerHigh = Color(0xFFFFFFFF), surfaceContainerHighest = Color(0xFFFFFFFF),
        outline = Color(0xFF4A5058), outlineVariant = Color(0xFFD0D4D9),
        error = Color(0xFFC8102E), onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFADBDF), onErrorContainer = Color(0xFF5A1020)
    ),
    palette = NordlichtLightPalette.copy(
        accentFill = Color(0xFFFF6B00), onAccent = Color(0xFF121417),
        success = Color(0xFF1E7A3C), warning = Color(0xFF7A5200), danger = Color(0xFFC8102E),
        info = Color(0xFF1F5F94), subtle = Color(0xFF555B63)
    )
)

private val Werk17Dark = StyleLook(
    colors = NordlichtDarkColors.copy(
        primary = Color(0xFFFF8A3D), onPrimary = Color(0xFF121417),
        primaryContainer = Color(0xFF4A2410), onPrimaryContainer = Color(0xFFE8EAED),
        secondary = Color(0xFFA7ADB5), onSecondary = Color(0xFF121417),
        secondaryContainer = Color(0xFF2A2E33), onSecondaryContainer = Color(0xFFE8EAED),
        tertiary = Color(0xFF3DDC84),
        background = Color(0xFF121417), onBackground = Color(0xFFE8EAED), surface = Color(0xFF121417), onSurface = Color(0xFFE8EAED),
        surfaceVariant = Color(0xFF0C0E10), onSurfaceVariant = Color(0xFFA7ADB5),
        surfaceContainerLowest = Color(0xFF1C1F23), surfaceContainerLow = Color(0xFF1C1F23), surfaceContainer = Color(0xFF1C1F23),
        surfaceContainerHigh = Color(0xFF1C1F23), surfaceContainerHighest = Color(0xFF1C1F23),
        outline = Color(0xFF7A828C), outlineVariant = Color(0xFF2A2E33),
        error = Color(0xFFFF5C7A), onError = Color(0xFF121417),
        errorContainer = Color(0xFF5A1020), onErrorContainer = Color(0xFFFADBDF)
    ),
    palette = NordlichtDarkPalette.copy(
        accentFill = Color(0xFFFF6B00), onAccent = Color(0xFF121417),
        success = Color(0xFF3DDC84), warning = Color(0xFFE5A910), danger = Color(0xFFFF5C7A),
        info = Color(0xFF6FB8F0), subtle = Color(0xFF959CA6)
    )
)

val WERK_17 = AppStyle(
    id = "WERK_17",
    name = "Werk 17",
    description = "Werkstatt: Stahl, Signalorange, Warnstreifen",
    light = Werk17Light,
    dark = Werk17Dark,
    headingFont = SairaHeading,
    corner = 2.dp
)
