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
 * Optional style "Neon Nights" (S1, Claas 17.12.2026; source: brand/styles/, style samples).
 * Neon sign at night: violet, glass-tube pink and cyan. Main action cyan; pink is the loud warning, as the interface rules suggest for this style.
 * Heading font Rajdhani Bold (SIL OFL, subset to Latin – 400 KB to 41 KB); body text and figures stay in the app font.
 * Loud warning (rule 7): pink (light C2185B, dark FF4FA8), apart from the cyan accent.
 * Every look passes StyleContrastTest (WCAG AA).
 */

val RajdhaniHeading = FontFamily(Font(R.font.rajdhani_bold, FontWeight.Bold))

private val NeonNightsLight = StyleLook(
    colors = NordlichtLightColors.copy(
        primary = Color(0xFF6A2BC2), onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFE6DAFB), onPrimaryContainer = Color(0xFF1A0B33),
        secondary = Color(0xFF5B4F73), onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFD3F7FC), onSecondaryContainer = Color(0xFF1A0B33),
        tertiary = Color(0xFF1E7A4C),
        background = Color(0xFFF7F3FC), onBackground = Color(0xFF1A0B33), surface = Color(0xFFF7F3FC), onSurface = Color(0xFF1A0B33),
        surfaceVariant = Color(0xFFEEE7F8), onSurfaceVariant = Color(0xFF5B4F73),
        surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFFFFFF), surfaceContainer = Color(0xFFFFFFFF),
        surfaceContainerHigh = Color(0xFFFFFFFF), surfaceContainerHighest = Color(0xFFFFFFFF),
        outline = Color(0xFF5B4F73), outlineVariant = Color(0xFFE2D8F0),
        error = Color(0xFFC2185B), onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFD6EA), onErrorContainer = Color(0xFF5A0F38)
    ),
    palette = NordlichtLightPalette.copy(
        accentFill = Color(0xFF18E0FF), onAccent = Color(0xFF1A0B33),
        success = Color(0xFF1E7A4C), warning = Color(0xFF7A5200), danger = Color(0xFFC2185B),
        info = Color(0xFF1F5F94), subtle = Color(0xFF5B4F73)
    )
)

private val NeonNightsDark = StyleLook(
    colors = NordlichtDarkColors.copy(
        primary = Color(0xFF18E0FF), onPrimary = Color(0xFF12061F),
        primaryContainer = Color(0xFF3B1673), onPrimaryContainer = Color(0xFFF5EEFF),
        secondary = Color(0xFFC3B6DB), onSecondary = Color(0xFF12061F),
        secondaryContainer = Color(0xFF4A1640), onSecondaryContainer = Color(0xFFF5EEFF),
        tertiary = Color(0xFF4BE38F),
        background = Color(0xFF12061F), onBackground = Color(0xFFF5EEFF), surface = Color(0xFF12061F), onSurface = Color(0xFFF5EEFF),
        surfaceVariant = Color(0xFF0B0314), onSurfaceVariant = Color(0xFFC3B6DB),
        surfaceContainerLowest = Color(0xFF1E0B36), surfaceContainerLow = Color(0xFF1E0B36), surfaceContainer = Color(0xFF1E0B36),
        surfaceContainerHigh = Color(0xFF1E0B36), surfaceContainerHighest = Color(0xFF1E0B36),
        outline = Color(0xFF8A78AD), outlineVariant = Color(0xFF3B1673),
        error = Color(0xFFFF4FA8), onError = Color(0xFF12061F),
        errorContainer = Color(0xFF5A0F38), onErrorContainer = Color(0xFFFFD6EA)
    ),
    palette = NordlichtDarkPalette.copy(
        accentFill = Color(0xFF18E0FF), onAccent = Color(0xFF12061F),
        success = Color(0xFF4BE38F), warning = Color(0xFFFFC266), danger = Color(0xFFFF4FA8),
        info = Color(0xFF7FC8FF), subtle = Color(0xFFA898C4)
    )
)

val NEON_NIGHTS = AppStyle(
    id = "NEON_NIGHTS",
    name = "Neon Nights",
    description = "Neonlicht bei Nacht: Violett, Pink und Cyan",
    light = NeonNightsLight,
    dark = NeonNightsDark,
    headingFont = RajdhaniHeading,
    corner = 14.dp
)
