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
 * Optional style "Drive-In" (S1, Claas 17.12.2026; source: brand/drive-in/, brand system "Drive-In" v4.0).
 * Retro diner: cream, asphalt, mustard. In the app the main action is Mustard with Asphalt text; Ketchup red is
 * kept for the loud warning and overdue money (rule 7 – red must stay apart from the accent), as the overdue card
 * in the Drive-In app samples already did. Heading font Titan One, shipped UNMODIFIED: its OFL reserves the name
 * "Titan", so a subset would have to be renamed. Body text and figures stay in the app font.
 */

private val Asphalt = Color(0xFF22282B)
private val Cream = Color(0xFFF6EEDC)
private val Paper = Color(0xFFFFFBF2)
private val Mustard = Color(0xFFEDB443)

val TitanOneHeading = FontFamily(Font(R.font.titan_one_regular, FontWeight.Normal))

private val DriveInLight = StyleLook(
    colors = NordlichtLightColors.copy(
        primary = Asphalt, onPrimary = Cream,
        primaryContainer = Color(0xFFFBE3B0), onPrimaryContainer = Asphalt,
        secondary = Color(0xFF5E605C), onSecondary = Paper,
        secondaryContainer = Color(0xFFEADFC6), onSecondaryContainer = Asphalt,
        tertiary = Color(0xFF2E7045),
        background = Cream, onBackground = Asphalt, surface = Cream, onSurface = Asphalt,
        surfaceVariant = Color(0xFFEFE4CC), onSurfaceVariant = Color(0xFF5E605C),
        surfaceContainerLowest = Paper, surfaceContainerLow = Paper, surfaceContainer = Paper,
        surfaceContainerHigh = Paper, surfaceContainerHighest = Paper,
        outline = Asphalt, outlineVariant = Color(0xFFDCCFB3),
        error = Color(0xFFB42A24), onError = Paper,
        errorContainer = Color(0xFFF9DCD6), onErrorContainer = Color(0xFF5A1712)
    ),
    palette = NordlichtLightPalette.copy(
        accentFill = Mustard, onAccent = Asphalt,
        success = Color(0xFF2E7045), warning = Color(0xFF8A5A0E), danger = Color(0xFFB42A24),
        info = Color(0xFF2B6A8C), subtle = Color(0xFF5E605C)
    )
)

private val DriveInDark = StyleLook(
    colors = NordlichtDarkColors.copy(
        primary = Mustard, onPrimary = Asphalt,
        primaryContainer = Color(0xFF4A3A14), onPrimaryContainer = Cream,
        secondary = Color(0xFFBDB6A6), onSecondary = Asphalt,
        secondaryContainer = Color(0xFF3A4246), onSecondaryContainer = Cream,
        tertiary = Color(0xFF7CC79A),
        background = Asphalt, onBackground = Cream, surface = Asphalt, onSurface = Cream,
        surfaceVariant = Color(0xFF1A1F21), onSurfaceVariant = Color(0xFFBDB6A6),
        surfaceContainerLowest = Color(0xFF2D3438), surfaceContainerLow = Color(0xFF2D3438), surfaceContainer = Color(0xFF2D3438),
        surfaceContainerHigh = Color(0xFF2D3438), surfaceContainerHighest = Color(0xFF2D3438),
        outline = Color(0xFFBDB6A6), outlineVariant = Color(0xFF3A4246),
        error = Color(0xFFFF6F61), onError = Asphalt,
        errorContainer = Color(0xFF5A1712), onErrorContainer = Color(0xFFF9DCD6)
    ),
    palette = NordlichtDarkPalette.copy(
        accentFill = Mustard, onAccent = Asphalt,
        success = Color(0xFF7CC79A), warning = Color(0xFFF2C66B), danger = Color(0xFFFF6F61),
        info = Color(0xFF7FB8E0), subtle = Color(0xFFA9A291)
    )
)

val DRIVE_IN = AppStyle(
    id = "DRIVE_IN",
    name = "Drive-In",
    description = "Amerikanisches Diner: Creme, Senfgelb, Asphalt",
    light = DriveInLight,
    dark = DriveInDark,
    headingFont = TitanOneHeading,
    corner = 10.dp
)
