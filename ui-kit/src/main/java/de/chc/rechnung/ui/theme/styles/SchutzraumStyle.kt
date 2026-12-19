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

val SairaCondensedBody = FontFamily(
    Font(R.font.saira_condensed_regular, FontWeight.Normal),
    Font(R.font.saira_condensed_medium, FontWeight.Medium),
    Font(R.font.saira_condensed_bold, FontWeight.SemiBold),
    Font(R.font.saira_condensed_bold, FontWeight.Bold)
)

/** 751: chip labels in Saira Condensed Bold (the sheet's 700), at Material's chip weight. */
val SairaCondensedChip = FontFamily(Font(R.font.saira_condensed_bold, FontWeight.Medium), Font(R.font.saira_condensed_bold, FontWeight.Bold))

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
        errorContainer = Color(0xFFBE3A14), onErrorContainer = Color.White
    ),
    palette = NordlichtLightPalette.copy(
        accentFill = AtomYellow, onAccent = Ink,
        success = Color(0xFF2E6B2E), warning = Color(0xFF8A4A00), danger = Color(0xFFB3330F),
        info = ShelterBlue, subtle = Color(0xFF4A525A)
    ),
    extras = LookExtras(
        greetingColor = Color(0xFFBE3A14),
        labelColor = Color(0xFFFFFFFF),
        labelPlaque = androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF6A737C), Color(0xFF4A525A))),
        // 751 (style gap audit A1, A4, A11–A13): values from the style sheet
        chipActiveFill = androidx.compose.ui.graphics.SolidColor(Color(0xFF004B87)), chipActiveContent = Color(0xFFFFD100), chipActiveBorder = Color(0xFF002E54),
        mainButtonBrush = androidx.compose.ui.graphics.SolidColor(Color(0xFF004B87)), mainButtonContent = Color(0xFFFFD100), mainButtonBorder = Color(0xFF002E54), mainButtonInset = 5.dp to Color(0xFFFFD100),
        fabBrush = androidx.compose.ui.graphics.SolidColor(Color(0xFF004B87)), fabContent = Color(0xFFFFD100), fabRing = 3.dp to Color(0xFFFFD100),
        outlineColor = Color(0xFF4A525A), shadowColor = Color(0x331B2430), buttonBorder = Color(0xFF4A525A),
        barBrush = Brush.verticalGradient(listOf(Color(0xFF2A5E4A), Color(0xFF1F4A3A))), barContent = Color(0xFFF6EEDC), barTitle = AtomYellow,
        navColor = ShelterBlue, navRule = AtomYellow, navIndicator = AtomYellow, navActiveContent = Ink, navContent = Color.White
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
        errorContainer = Color(0xFFBE3A14), onErrorContainer = Color.White
    ),
    palette = NordlichtDarkPalette.copy(
        accentFill = AtomYellow, onAccent = Night,
        success = Color(0xFF5BE04A), warning = Color(0xFFFFB347), danger = Color(0xFFFF6B4A),
        info = Color(0xFF6FB0F0), subtle = Color(0xFF98A2AD)
    ),
    extras = LookExtras(
        greetingColor = Color(0xFFFF6B4A),
        labelColor = Color(0xFFFFFFFF),
        labelPlaque = androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF5A636C), Color(0xFF71767D)) /* sheet 8A9098: white only 3.2:1 → nearest grey with 4.5:1 */),
        // 751 (style gap audit A1, A4, A11–A13): values from the style sheet
        chipActiveFill = androidx.compose.ui.graphics.SolidColor(Color(0xFF1D5796)), chipActiveContent = Color(0xFFFFD100), chipActiveBorder = Color(0xFF0B2440),
        mainButtonBrush = androidx.compose.ui.graphics.SolidColor(Color(0xFF1D5796)), mainButtonContent = Color(0xFFFFD100), mainButtonBorder = Color(0xFF0B2440), mainButtonInset = 5.dp to Color(0xFFFFD100),
        fabBrush = androidx.compose.ui.graphics.SolidColor(Color(0xFF1D5796)), fabContent = Color(0xFFFFD100), fabRing = 3.dp to Color(0xFFFFD100),
        outlineColor = Color(0xFF8A9098), shadowColor = Color(0x66000000), buttonBorder = Color(0xFF8A9098),
        barBrush = Brush.verticalGradient(listOf(Color(0xFF2A5E4A), Color(0xFF1F4A3A))), barContent = Color(0xFFF6EEDC), barTitle = AtomYellow,
        navColor = Color(0xFF2A6CB0), navRule = AtomYellow, navIndicator = AtomYellow, navActiveContent = Night, navContent = Color.White
    )
)

val SCHUTZRAUM = AppStyle(
    id = "SCHUTZRAUM",
    name = "Schutzraum",
    description = "50er-Jahre-Zukunft: Blau, Gelb und Stahl",
    light = SchutzraumLight,
    dark = SchutzraumDark,
    headingFont = PassionOneHeading,
    corner = 8.dp,
    // 747: full style-sheet look (Claas 17.12.2026): heavy 3 dp frames with a soft offset shadow, green bar without
    // frame (Claas), blue nav bar with a yellow line, Passion One on buttons.
    spec = StyleSpec(
        greetingFont = de.chc.rechnung.ui.theme.PassionOneGreeting, greetingSp = 21f,
        buttonShape = RoundedCornerShape(8.dp), chipShape = RoundedCornerShape(6.dp), cardShape = RoundedCornerShape(8.dp),
        inputShape = RoundedCornerShape(6.dp), fabShape = StyleShapes.circle, outline = 3.dp, shadowOffset = 3.dp,
        buttonFont = PassionOneHeading, buttonLetterSpacing = 0.5.sp, bodyFont = SairaCondensedBody, labelFont = SairaCondensedChip, labelCaps = true, labelLetterSpacing = 1.1.sp, figuresFont = de.chc.rechnung.ui.theme.ShareTechMonoFigures, chipFont = SairaCondensedChip, buttonCaps = true, chipCaps = true, barTitleCaps = true, badgeShape = RoundedCornerShape(4.dp), filledOverdue = true
    )
)
