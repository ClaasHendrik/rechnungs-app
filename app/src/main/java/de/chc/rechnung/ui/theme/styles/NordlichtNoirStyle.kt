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
 * Optional style "Nordlicht Noir" (S1, Claas 17.12.2026; source: brand/styles/, style samples round 2).
 * Nordlicht II in a dinner jacket: tuxedo black, gold, midnight navy. Gold is the main action (accent fill) and,
 * in dark, the active colour; in light the active colour is Midnight Navy (gold text on white would fail contrast).
 * Heading font Cormorant SC Bold (SIL OFL, subset to Latin), body text and figures stay in the app font. Sharp corners.
 * Loud warning (rule 7): red (light C1121F, dark FF4D4F), clearly apart from the gold accent.
 */

private val Tuxedo = Color(0xFF0A0A0A)
private val Ivory = Color(0xFFF7F4EC)
private val IceWhite = Color(0xFFF9F9FB)
private val Gold = Color(0xFFD4AF37)

/** Cormorant SC Bold instead of Cinzel (style sample): Cinzel is ~23 % wider than the app font and broke phone titles. */
val CormorantHeading = FontFamily(Font(R.font.cormorant_sc_bold, FontWeight.Bold))

private val NoirLight = StyleLook(
    colors = NordlichtLightColors.copy(
        primary = Color(0xFF0B1D33), onPrimary = IceWhite,
        primaryContainer = Color(0xFFE4E8EF), onPrimaryContainer = Tuxedo,
        secondary = Color(0xFF4A525A), onSecondary = Color.White,
        secondaryContainer = Color(0xFFEFE3BF), onSecondaryContainer = Tuxedo,
        tertiary = Color(0xFF2B6E45),
        background = Ivory, onBackground = Tuxedo, surface = Ivory, onSurface = Tuxedo,
        surfaceVariant = Color(0xFFEEEAE0), onSurfaceVariant = Color(0xFF4A525A),
        surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White, surfaceContainer = Color.White,
        surfaceContainerHigh = Color.White, surfaceContainerHighest = Color.White,
        outline = Color(0xFF4A525A), outlineVariant = Color(0xFFDCD6C8),
        error = Color(0xFFC1121F), onError = Color.White,
        errorContainer = Color(0xFFFADBD7), onErrorContainer = Color(0xFF5A1712)
    ),
    palette = NordlichtLightPalette.copy(
        accentFill = Gold, onAccent = Tuxedo,
        success = Color(0xFF2B6E45), warning = Color(0xFF7A5A0E), danger = Color(0xFFC1121F),
        info = Color(0xFF1F4F8A), subtle = Color(0xFF5A6068)
    )
)

private val NoirDark = StyleLook(
    colors = NordlichtDarkColors.copy(
        primary = Gold, onPrimary = Tuxedo,
        primaryContainer = Color(0xFF2E2714), onPrimaryContainer = IceWhite,
        secondary = Color(0xFFA9AEB4), onSecondary = Tuxedo,
        secondaryContainer = Color(0xFF1E2A3D), onSecondaryContainer = IceWhite,
        tertiary = Color(0xFF8FC9A2),
        background = Tuxedo, onBackground = IceWhite, surface = Tuxedo, onSurface = IceWhite,
        surfaceVariant = Color(0xFF050505), onSurfaceVariant = Color(0xFFA9AEB4),
        surfaceContainerLowest = Color(0xFF15171B), surfaceContainerLow = Color(0xFF15171B), surfaceContainer = Color(0xFF15171B),
        surfaceContainerHigh = Color(0xFF15171B), surfaceContainerHighest = Color(0xFF15171B),
        outline = Color(0xFF8C7853), outlineVariant = Color(0xFF2A2E33),
        error = Color(0xFFFF4D4F), onError = Tuxedo,
        errorContainer = Color(0xFF4A1214), onErrorContainer = Color(0xFFFADBD7)
    ),
    palette = NordlichtDarkPalette.copy(
        accentFill = Gold, onAccent = Tuxedo,
        success = Color(0xFF8FC9A2), warning = Color(0xFFF0B860), danger = Color(0xFFFF4D4F),
        info = Color(0xFF7FA6D9), subtle = Color(0xFF9AA0A8)
    )
)

val NORDLICHT_NOIR = AppStyle(
    id = "NORDLICHT_NOIR",
    name = "Nordlicht Noir",
    description = "Schwarz und Gold, edel und ruhig",
    light = NoirLight,
    dark = NoirDark,
    headingFont = CormorantHeading,
    corner = 2.dp
)
