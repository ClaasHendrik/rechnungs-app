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
 * Optional style "Anstoß" (S1, Claas 17.12.2026; source: brand/styles/, style samples).
 * Football game menus under floodlights: stadium navy, cyan light, trophy gold for the main action. Own name and artwork only – no marks of the game the poster quotes.
 * Heading font Titillium Web Bold Italic (SIL OFL, subset to Latin); body text and figures stay in the app font.
 * Loud warning (rule 7): neon pink-red (light C8004A, dark FF5CA8), apart from the gold accent.
 * Every look passes StyleContrastTest (WCAG AA).
 */

val TitilliumHeading = FontFamily(Font(R.font.titillium_web_bold_italic, FontWeight.Bold))

val Exo2Heading = FontFamily(Font(R.font.exo2_black_italic, FontWeight.Black, androidx.compose.ui.text.font.FontStyle.Italic))

/** 751: overdue fill, gradient as decided by Claas (FF2E95→B00056). The top stop is E0006E for now: white text on
 * FF2E95 is only 3.5:1, on E0006E 4.8:1 (ask via M). Same in light and dark. */
val AnstossOverdue = Brush.linearGradient(listOf(Color(0xFFE0006E), Color(0xFFB00056)))

val TitilliumBody = FontFamily(
    Font(R.font.titillium_web_regular, FontWeight.Normal),
    Font(R.font.titillium_web_semibold, FontWeight.Medium),
    Font(R.font.titillium_web_semibold, FontWeight.SemiBold),
    Font(R.font.titillium_web_bold_italic, FontWeight.Bold)
)

private val AnstossLight = StyleLook(
    colors = NordlichtLightColors.copy(
        primary = Color(0xFF00697F), onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFD2F6FC), onPrimaryContainer = Color(0xFF0A1126),
        secondary = Color(0xFF44506E), onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFFFF0C2), onSecondaryContainer = Color(0xFF0A1126),
        tertiary = Color(0xFF0B7A55),
        background = Color(0xFFF2F5FA), onBackground = Color(0xFF0A1126), surface = Color(0xFFF2F5FA), onSurface = Color(0xFF0A1126),
        surfaceVariant = Color(0xFFE4EAF3), onSurfaceVariant = Color(0xFF44506E),
        surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFFFFFF), surfaceContainer = Color(0xFFFFFFFF),
        surfaceContainerHigh = Color(0xFFFFFFFF), surfaceContainerHighest = Color(0xFFFFFFFF),
        outline = Color(0xFF44506E), outlineVariant = Color(0xFFD5DDEA),
        error = Color(0xFFC8004A), onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFC8004A), onErrorContainer = Color.White
    ),
    palette = NordlichtLightPalette.copy(
        accentFill = Color(0xFFF3B61F), onAccent = Color(0xFF0A1126),
        success = Color(0xFF0B7A55), warning = Color(0xFF7A5200), danger = Color(0xFFC8004A),
        info = Color(0xFF1F5F94), subtle = Color(0xFF4F5B78)
    ),
    extras = LookExtras(
        greetingColor = Color(0xFF00697F),
        cardBorderBrush = Brush.linearGradient(listOf(Color(0xFF00697F), Color(0xFFC8004A))), kpiBrush = Brush.linearGradient(listOf(Color(0xFFFFE58A), Color(0xFFF3B61F), Color(0xFFB07A0A))), kpiContent = Color(0xFF0A1126), /* caption in kpiContent: sheet 3A2A00 is 3.7:1 on the dark gold */
        // 751 (style gap audit A1, A4, A11–A13): values from the style sheet
        chipActiveFill = androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFFFFE58A), Color(0xFFF3B61F))), chipActiveContent = Color(0xFF0A1126), chipActiveBorder = Color(0xFFFFF4C2),
        mainButtonBrush = androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFFFFE58A), Color(0xFFF3B61F), Color(0xFFC98A0A))), mainButtonContent = Color(0xFF0A1126), mainButtonBorder = Color(0xFFFFF4C2),
        fabBrush = androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF2AA3BA), Color(0xFF00879E))), fabContent = Color(0xFF0A1126), fabRing = 2.dp to Color(0xFF0A1126),
        navIndicatorBrush = androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFFFFE58A), Color(0xFFF3B61F))), overdueBrush = AnstossOverdue,
        outlineColor = Color(0xFFB8C4DC), buttonBorder = Color(0xFF00697F),
        barBrush = Brush.verticalGradient(listOf(Color(0xFF14224A), Color(0xFF0A1126))), barContent = Color.White, barTitle = Color(0xFFF3B61F), barTitleBrush = Brush.verticalGradient(listOf(Color(0xFFFFF4C2), Color(0xFFF3B61F), Color(0xFFB07A0A))),
        barRules = listOf(2.dp to Color(0xFF00697F)),
        navColor = Color.White, navRule = Color(0xFFB8C4DC), navIndicator = Color(0xFFF3B61F), navActiveContent = Color(0xFF0A1126)
    )
)

private val AnstossDark = StyleLook(
    colors = NordlichtDarkColors.copy(
        primary = Color(0xFF00E5FF), onPrimary = Color(0xFF0A1126),
        primaryContainer = Color(0xFF0E3A55), onPrimaryContainer = Color(0xFFFFFFFF),
        secondary = Color(0xFFA9B6D6), onSecondary = Color(0xFF0A1126),
        secondaryContainer = Color(0xFF22305A), onSecondaryContainer = Color(0xFFFFFFFF),
        tertiary = Color(0xFF10B981),
        background = Color(0xFF0A1126), onBackground = Color(0xFFFFFFFF), surface = Color(0xFF0A1126), onSurface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFF070C1C), onSurfaceVariant = Color(0xFFA9B6D6),
        surfaceContainerLowest = Color(0xFF111B3A), surfaceContainerLow = Color(0xFF111B3A), surfaceContainer = Color(0xFF111B3A),
        surfaceContainerHigh = Color(0xFF111B3A), surfaceContainerHighest = Color(0xFF111B3A),
        outline = Color(0xFF6A7AA9), outlineVariant = Color(0xFF22305A),
        error = Color(0xFFFF5CA8), onError = Color(0xFF0A1126),
        errorContainer = Color(0xFFC8004A), onErrorContainer = Color.White
    ),
    palette = NordlichtDarkPalette.copy(
        accentFill = Color(0xFFF3B61F), onAccent = Color(0xFF0A1126),
        success = Color(0xFF10B981), warning = Color(0xFFFFC94D), danger = Color(0xFFFF5CA8),
        info = Color(0xFF6FB8F0), subtle = Color(0xFF8E9BBD)
    ),
    extras = LookExtras(
        greetingColor = Color(0xFF00E5FF),
        cardBorderBrush = Brush.linearGradient(listOf(Color(0xFF00E5FF), Color(0xFFFF007A))), kpiBrush = Brush.linearGradient(listOf(Color(0xFFFFE58A), Color(0xFFF3B61F), Color(0xFFB07A0A))), kpiContent = Color(0xFF0A1126), /* caption in kpiContent: sheet 3A2A00 is 3.7:1 on the dark gold */
        // 751 (style gap audit A1, A4, A11–A13): values from the style sheet
        chipActiveFill = androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFFFFE58A), Color(0xFFF3B61F))), chipActiveContent = Color(0xFF0A1126), chipActiveBorder = Color(0xFFFFF4C2),
        mainButtonBrush = androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFFFFE58A), Color(0xFFF3B61F), Color(0xFFC98A0A))), mainButtonContent = Color(0xFF0A1126), mainButtonBorder = Color(0xFFFFF4C2),
        fabBrush = androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF5FF2FF), Color(0xFF00B8D4))), fabContent = Color(0xFF0A1126), fabRing = 2.dp to Color.White,
        navIndicatorBrush = androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFFFFE58A), Color(0xFFF3B61F))), overdueBrush = AnstossOverdue,
        outlineColor = Color(0xFF22305A), buttonBorder = Color(0xFF00E5FF), glow = Color(0x4400E5FF), glowOutlined = true, glowBar = true,
        barBrush = Brush.verticalGradient(listOf(Color(0xFF14224A), Color(0xFF0A1126))), barContent = Color.White, barTitle = Color(0xFFF3B61F), barTitleBrush = Brush.verticalGradient(listOf(Color(0xFFFFF4C2), Color(0xFFF3B61F), Color(0xFFB07A0A))), headingBrush = Brush.verticalGradient(listOf(Color(0xFFFFF4C2), Color(0xFFF3B61F), Color(0xFFB07A0A))),
        barRules = listOf(2.dp to Color(0xFF00E5FF)),
        navColor = Color(0xFF0D1530), navRule = Color(0xFF22305A), navIndicator = Color(0xFFF3B61F), navActiveContent = Color(0xFF0A1126)
    )
)

val ANSTOSS = AppStyle(
    id = "ANSTOSS",
    name = "Anstoß",
    description = "Fußball unter Flutlicht: Navy, Cyan und Pokalgold",
    light = AnstossLight,
    dark = AnstossDark,
    headingFont = Exo2Heading,
    corner = 12.dp,
    // 747: full style-sheet look (Claas 17.12.2026): navy stadium bar with a gold title, sporty italic Exo 2 on
    // headings and buttons (if the titles fit), diamond "+", magenta overdue in both looks.
    spec = StyleSpec(
        greetingFont = de.chc.rechnung.ui.theme.Exo2Greeting, greetingSp = 17f, greetingCaps = true, greetingLetterSpacing = 1.02.sp,
        buttonShape = RoundedCornerShape(10.dp), chipShape = StyleShapes.slanted(10f), cardShape = RoundedCornerShape(12.dp),
        inputShape = RoundedCornerShape(10.dp), fabShape = StyleShapes.diamond, outline = 2.dp,
        buttonFont = Exo2Heading, buttonLetterSpacing = 0.5.sp, bodyFont = TitilliumBody, labelFont = Exo2Heading, labelCaps = true, labelLetterSpacing = 0.96.sp, figuresFont = de.chc.rechnung.ui.theme.TekoFigures, figuresMinSp = 22f, chipFont = Exo2Heading, buttonCaps = true, chipCaps = true, barTitleCaps = true, badgeShape = RoundedCornerShape(6.dp), headingCaps = true, filledOverdue = true
    )
)
