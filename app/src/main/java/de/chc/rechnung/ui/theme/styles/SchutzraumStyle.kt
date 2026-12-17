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
 * Optional style "Schutzraum" (S1, Claas 17.12.2026; source: brand/styles/, style samples round 2).
 * 1950s shelter optimism: aged paper, shelter blue, atom yellow, steel grey. Main action Atomgelb with dark text,
 * active colour shelter blue (light) / yellow (dark). Own name and colours only – no marks of the game the poster
 * quotes. Heading font Passion One Bold, shipped UNMODIFIED (its OFL reserves the name "Passion"). Body text and
 * figures stay in the app font. Loud warning (rule 7): rust red (light B3330F, dark FF6B4A), apart from the yellow.
 */

private val Paper = Color(0xFFEDE6D3)
private val Raised = Color(0xFFF8F3E6)
private val Ink = Color(0xFF1B2430)
private val Night = Color(0xFF10161D)
private val ShelterBlue = Color(0xFF004B87)
private val AtomYellow = Color(0xFFFFD100)

val PassionOneHeading = FontFamily(Font(R.font.passion_one_bold, FontWeight.Bold))

private val SchutzraumLight = StyleLook(
    colors = NordlichtLightColors.copy(
        primary = ShelterBlue, onPrimary = Color.White,
        primaryContainer = Color(0xFFD6E4F2), onPrimaryContainer = Ink,
        secondary = Color(0xFF4A525A), onSecondary = Color.White,
        secondaryContainer = Color(0xFFFFF0A8), onSecondaryContainer = Ink,
        tertiary = Color(0xFF2E6B2E),
        background = Paper, onBackground = Ink, surface = Paper, onSurface = Ink,
        surfaceVariant = Color(0xFFE2D9C2), onSurfaceVariant = Color(0xFF4A525A),
        surfaceContainerLowest = Raised, surfaceContainerLow = Raised, surfaceContainer = Raised,
        surfaceContainerHigh = Raised, surfaceContainerHighest = Raised,
        outline = Color(0xFF4A525A), outlineVariant = Color(0xFFCFC5AC),
        error = Color(0xFFB3330F), onError = Color.White,
        errorContainer = Color(0xFFF8DDD3), onErrorContainer = Color(0xFF4A1405)
    ),
    palette = NordlichtLightPalette.copy(
        accentFill = AtomYellow, onAccent = Ink,
        success = Color(0xFF2E6B2E), warning = Color(0xFF8A4A00), danger = Color(0xFFB3330F),
        info = ShelterBlue, subtle = Color(0xFF4A525A)
    )
)

private val SchutzraumDark = StyleLook(
    colors = NordlichtDarkColors.copy(
        primary = AtomYellow, onPrimary = Night,
        primaryContainer = Color(0xFF0B3A66), onPrimaryContainer = Paper,
        secondary = Color(0xFFA9B3BE), onSecondary = Night,
        secondaryContainer = Color(0xFF2A3440), onSecondaryContainer = Paper,
        tertiary = Color(0xFF5BE04A),
        background = Night, onBackground = Paper, surface = Night, onSurface = Paper,
        surfaceVariant = Color(0xFF0A0F14), onSurfaceVariant = Color(0xFFA9B3BE),
        surfaceContainerLowest = Ink, surfaceContainerLow = Ink, surfaceContainer = Ink,
        surfaceContainerHigh = Ink, surfaceContainerHighest = Ink,
        outline = Color(0xFF8A9098), outlineVariant = Color(0xFF2A3440),
        error = Color(0xFFFF6B4A), onError = Night,
        errorContainer = Color(0xFF4A1405), onErrorContainer = Color(0xFFF8DDD3)
    ),
    palette = NordlichtDarkPalette.copy(
        accentFill = AtomYellow, onAccent = Night,
        success = Color(0xFF5BE04A), warning = Color(0xFFFFB347), danger = Color(0xFFFF6B4A),
        info = Color(0xFF6FB0F0), subtle = Color(0xFF98A2AD)
    )
)

val SCHUTZRAUM = AppStyle(
    id = "SCHUTZRAUM",
    name = "Schutzraum",
    description = "50er-Jahre-Zukunft: Blau, Gelb und Stahl",
    light = SchutzraumLight,
    dark = SchutzraumDark,
    headingFont = PassionOneHeading,
    corner = 8.dp
)
