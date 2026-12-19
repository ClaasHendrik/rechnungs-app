package de.chc.rechnung.ui.theme.styles

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.chc.rechnung.uikit.R
import de.chc.rechnung.ui.theme.AppStyle
import de.chc.rechnung.ui.theme.NordlichtDarkColors
import de.chc.rechnung.ui.theme.NordlichtDarkPalette
import de.chc.rechnung.ui.theme.NordlichtLightColors
import de.chc.rechnung.ui.theme.NordlichtLightPalette
import de.chc.rechnung.ui.theme.StyleLook
import de.chc.rechnung.ui.theme.LookExtras
import de.chc.rechnung.ui.theme.StyleSpec
import de.chc.rechnung.ui.theme.StyleShapes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.sp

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

val RobotoCondensedBody = FontFamily(
    Font(R.font.roboto_condensed_regular, FontWeight.Normal),
    Font(R.font.roboto_condensed_medium, FontWeight.Medium),
    Font(R.font.roboto_condensed_bold, FontWeight.SemiBold),
    Font(R.font.roboto_condensed_bold, FontWeight.Bold)
)

/** 751: chip labels in Roboto Condensed Bold (the sheet's 700), at Material's chip weight. */
val RobotoCondensedChip = FontFamily(Font(R.font.roboto_condensed_bold, FontWeight.Medium), Font(R.font.roboto_condensed_bold, FontWeight.Bold))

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
        errorContainer = Color(0xFFC8312B), onErrorContainer = Cream
    ),
    palette = NordlichtLightPalette.copy(
        accentFill = Mustard, onAccent = Asphalt,
        success = Color(0xFF2E7045), warning = Color(0xFF8A5A0E), danger = Color(0xFFB42A24),
        info = Color(0xFF2B6A8C), subtle = Color(0xFF5E605C)
    ),
    extras = LookExtras(
        greetingColor = Color(0xFFC8312B),
        labelColor = Color(0xFFA3241F),
        // 751 (style gap audit A1, A4, A11–A13): values from the style sheet
        chipActiveFill = androidx.compose.ui.graphics.SolidColor(Color(0xFF22282B)), chipActiveContent = Color(0xFFF6EEDC), chipActiveBorder = Color(0xFF22282B),
        outlineColor = Asphalt, shadowColor = Asphalt,
        barBrush = SolidColor(Asphalt), barContent = Cream, barTitle = Cream,
        barRules = listOf(4.dp to Mustard, 4.dp to Color(0xFFC8312B)),
        navColor = Paper, navRule = Asphalt, navIndicator = Mustard, navActiveContent = Asphalt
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
        errorContainer = Color(0xFFC8312B), onErrorContainer = Cream
    ),
    palette = NordlichtDarkPalette.copy(
        accentFill = Mustard, onAccent = Asphalt,
        success = Color(0xFF7CC79A), warning = Color(0xFFF2C66B), danger = Color(0xFFFF6F61),
        info = Color(0xFF7FB8E0), subtle = Color(0xFFA9A291)
    ),
    extras = LookExtras(
        greetingColor = Color(0xFFDC4139), /* sheet C8312B is 2.8:1 on Asphalt */
        labelColor = Color(0xFFF0806F),
        // 751 (style gap audit A1, A4, A11–A13): values from the style sheet
        chipActiveFill = androidx.compose.ui.graphics.SolidColor(Color(0xFFF6EEDC)), chipActiveContent = Color(0xFF22282B), chipActiveBorder = Color(0xFFBDB6A6),
        outlineColor = Color(0xFFBDB6A6), shadowColor = Color(0xFF0C0F10),
        barBrush = SolidColor(Color(0xFF1A1F21)), barContent = Cream, barTitle = Cream,
        barRules = listOf(4.dp to Mustard, 4.dp to Color(0xFFC8312B)),
        navColor = Color(0xFF2D3438), navRule = Color(0xFFBDB6A6), navIndicator = Mustard, navActiveContent = Asphalt
    )
)

val DRIVE_IN = AppStyle(
    id = "DRIVE_IN",
    name = "Drive-In",
    description = "Amerikanisches Diner: Creme, Senfgelb, Asphalt",
    light = DriveInLight,
    dark = DriveInDark,
    headingFont = TitanOneHeading,
    corner = 10.dp,
    // 747: full style-sheet look (Claas 17.12.2026): ink outline and a hard offset shadow, Asphalt bar with
    // Mustard and Ketchup stripes, round "+". Main action stays Mustard (tweak); Ketchup only for overdue/warnings.
    spec = StyleSpec(
        greetingFont = de.chc.rechnung.ui.theme.YellowtailGreeting, greetingSp = 26f,
        buttonShape = RoundedCornerShape(10.dp), chipShape = StyleShapes.pill, cardShape = RoundedCornerShape(14.dp),
        inputShape = RoundedCornerShape(10.dp), fabShape = StyleShapes.circle, outline = 2.dp, shadowOffset = 3.dp, cardShadowOffset = 4.dp,
        bodyFont = RobotoCondensedBody, labelFont = RobotoCondensedChip, labelCaps = true, labelLetterSpacing = 1.44.sp, figuresFont = de.chc.rechnung.ui.theme.RobotoMonoFigures, chipFont = RobotoCondensedChip, badgeShape = RoundedCornerShape(6.dp), filledOverdue = true
    )
)
