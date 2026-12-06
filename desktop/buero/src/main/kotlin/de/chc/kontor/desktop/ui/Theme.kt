package de.chc.kontor.desktop.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.ui.unit.em
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.sp

/**
 * Nordlicht II, mapped exactly like the tablet (app/…/ui/theme/Theme.kt, light scheme; decisions log 30.11.):
 * Snow background, white cards, Midnight ink, coral accent #C2412F, status colours from the guide.
 * Dark mode is not offered in W1 (Windows users rarely switch; flagged in the status report).
 */
@Immutable
data class KontorColors(
    val accentFill: Color = Color(0xFFE85A4A), val onAccent: Color = Color(0xFF101A33),
    val success: Color = Color(0xFF2B7449), val warning: Color = Color(0xFF8A5A12), val danger: Color = Color(0xFFA8322A),
    val info: Color = Color(0xFF1F5F94), val subtle: Color = Color(0xFF5D677C),
    val moduleInvoices: Color = Color(0xFFE85A4A), val moduleOffers: Color = Color(0xFFF28DB2), val moduleOrders: Color = Color(0xFF6FB8F0),
    val moduleBelege: Color = Color(0xFFF59A4A), val moduleNeutral: Color = Color(0xFFA9B2C3),
    val amberBand: Color = Color(0xFFFFF1D6), val card: Color = Color.White, val hairline: Color = Color(0xFFDDE1E8),
)

val LocalKontorColors = staticCompositionLocalOf { KontorColors() }

private val lightScheme = lightColorScheme(
    primary = Color(0xFFC2412F), onPrimary = Color.White,
    primaryContainer = Color(0xFFFBE3DE), onPrimaryContainer = Color(0xFF101A33),
    secondary = Color(0xFF4C566B), onSecondary = Color.White,
    secondaryContainer = Color(0xFFFBE3DE), onSecondaryContainer = Color(0xFF101A33),
    tertiary = Color(0xFF2B7449),
    background = Color(0xFFF5F6F8), onBackground = Color(0xFF101A33),
    surface = Color(0xFFF5F6F8), onSurface = Color(0xFF101A33),
    surfaceVariant = Color(0xFFECEEF2), onSurfaceVariant = Color(0xFF4C566B),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White, surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White, surfaceContainerHighest = Color(0xFFECEEF2),
    outline = Color(0xFF4C566B), outlineVariant = Color(0xFFDDE1E8),
    error = Color(0xFFA8322A), errorContainer = Color(0xFFF9E0DC), onErrorContainer = Color(0xFF5A1712),
)

val DmSans = FontFamily(
    Font("fonts/dm_sans_regular.ttf", FontWeight.Normal),
    Font("fonts/dm_sans_medium.ttf", FontWeight.Medium),
    Font("fonts/dm_sans_bold.ttf", FontWeight.Bold),
)
/** "Besonders gut lesbar" – Atkinson Hyperlegible, same as the tablet's font option. */
val Hyperlegible = FontFamily(
    Font("fonts/atkinson_regular.ttf", FontWeight.Normal),
    Font("fonts/atkinson_regular.ttf", FontWeight.Medium),
    Font("fonts/atkinson_bold.ttf", FontWeight.Bold),
)
val DmMono = FontFamily(Font("fonts/dm_mono_regular.ttf", FontWeight.Normal), Font("fonts/dm_mono_medium.ttf", FontWeight.Medium))

private fun typography(f: FontFamily, legible: Boolean): Typography {
    val base = Typography()
    // Legible: like the tablet – more space between letters and lines, sizes unchanged.
    fun TextStyle.f() = if (!legible) copy(fontFamily = f)
        else copy(fontFamily = f, letterSpacing = 0.02.em, lineHeight = if (fontSize.isSp) (fontSize.value * 1.5f).sp else lineHeight)
    return Typography(
        displayLarge = base.displayLarge.f(), displayMedium = base.displayMedium.f(), displaySmall = base.displaySmall.f(),
        headlineLarge = base.headlineLarge.f(), headlineMedium = base.headlineMedium.f().copy(fontWeight = FontWeight.Bold),
        headlineSmall = base.headlineSmall.f().copy(fontWeight = FontWeight.Bold),
        titleLarge = base.titleLarge.f().copy(fontWeight = FontWeight.Bold), titleMedium = base.titleMedium.f().copy(fontWeight = FontWeight.Medium),
        titleSmall = base.titleSmall.f().copy(fontWeight = FontWeight.Medium),
        bodyLarge = base.bodyLarge.f(), bodyMedium = base.bodyMedium.copy(fontSize = 15.sp).f(), bodySmall = base.bodySmall.copy(fontSize = 13.sp).f(),
        labelLarge = base.labelLarge.f().copy(fontWeight = FontWeight.Medium), labelMedium = base.labelMedium.f(), labelSmall = base.labelSmall.f(),
    )
}

@Composable
fun KontorTheme(legible: Boolean = false, content: @Composable () -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(LocalKontorColors provides KontorColors()) {
        MaterialTheme(colorScheme = lightScheme, typography = typography(if (legible) Hyperlegible else DmSans, legible), content = content)
    }
}

object K {
    val colors: KontorColors @Composable get() = LocalKontorColors.current
}
