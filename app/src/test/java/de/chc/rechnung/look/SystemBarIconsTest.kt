package de.chc.rechnung.look

import android.graphics.Color
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.luminance
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.AppStyle
import de.chc.rechnung.ui.theme.DarkChoice
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.rechnung.ui.theme.StyleChoice
import de.chc.rechnung.ui.theme.styles.ANSTOSS
import de.chc.rechnung.ui.theme.styles.DRIVE_IN
import de.chc.rechnung.ui.theme.styles.NORDLICHT_NOIR
import de.chc.rechnung.ui.theme.styles.SCHUTZRAUM
import de.chc.rechnung.ui.theme.styles.WERK_17
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

private const val DAY = "w360dp-h740dp-notnight-xhdpi"
private const val NIGHT = "w360dp-h740dp-night-xhdpi"

/**
 * Clock, battery and the navigation buttons stay readable: over a see-through bar they follow the look of the app (also
 * „Immer dunkel“ and „Immer hell“), over a bar with a colour of its own they follow that colour. The bars themselves are
 * not drawn in tests, so this asks the window which icons it wants. Android 15 is only imitated by its number.
 */
@RunWith(AndroidJUnit4::class) @Config(sdk = [34], qualifiers = DAY)
class SystemBarIconsTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<ComponentActivity>()
    private val realSdk = Build.VERSION.SDK_INT

    private fun choose(dark: String, style: String = StyleChoice.DEFAULT) = runBlocking {
        ApplicationProvider.getApplicationContext<RechnungApp>().settingsRepository.run {
            setUiChoice(DarkChoice.KEY, dark); setUiChoice(StyleChoice.KEY, style)
        }
    }
    @After fun reset() { ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", realSdk); choose(DarkChoice.SYSTEM) }

    private fun icons(choice: String, prepare: ComponentActivity.() -> Unit, style: String = StyleChoice.DEFAULT): WindowInsetsControllerCompat {
        choose(choice, style)
        rule.runOnUiThread { rule.activity.prepare() }
        rule.setContent { RechnungTheme {} }
        rule.waitForIdle(); Thread.sleep(300); rule.waitForIdle() // the choice comes from the settings file
        return rule.activity.window.let { WindowCompat.getInsetsController(it, it.decorView) }
    }
    private fun assertIcons(dark: Boolean, of: WindowInsetsControllerCompat) {
        assertEquals("dark clock and battery", dark, of.isAppearanceLightStatusBars)
        assertEquals("dark navigation buttons", dark, of.isAppearanceLightNavigationBars)
    }
    private val seeThrough: ComponentActivity.() -> Unit = { enableEdgeToEdge() }
    private fun bars(status: Int, navigation: Int = Color.BLACK): ComponentActivity.() -> Unit =
        { window.statusBarColor = status; window.navigationBarColor = navigation }

    @Test fun seeThroughLight() = assertIcons(true, icons(DarkChoice.SYSTEM, seeThrough))
    @Config(qualifiers = NIGHT) @Test fun seeThroughDark() = assertIcons(false, icons(DarkChoice.SYSTEM, seeThrough))
    @Test fun alwaysDarkOnLightPhone() = assertIcons(false, icons(DarkChoice.DARK, seeThrough))
    @Config(qualifiers = NIGHT) @Test fun alwaysLightOnDarkPhone() = assertIcons(true, icons(DarkChoice.LIGHT, seeThrough))

    /** The clock lies on the top bar of the page, and in some styles that is dark in the light look as well. */
    private fun clockFollowsTheTopBar(style: AppStyle) {
        val bar = style.light.extras.barContent!!.luminance() < 0.5f
        val icons = icons(DarkChoice.LIGHT, seeThrough, style.id)
        assertEquals("${style.id}: dark clock and battery", bar, icons.isAppearanceLightStatusBars)
        assertEquals("${style.id}: dark navigation buttons", true, icons.isAppearanceLightNavigationBars)
    }
    @Test fun anstoss() = clockFollowsTheTopBar(ANSTOSS)
    @Test fun driveIn() = clockFollowsTheTopBar(DRIVE_IN)
    @Test fun schutzraum() = clockFollowsTheTopBar(SCHUTZRAUM)
    @Test fun werk17() = clockFollowsTheTopBar(WERK_17)
    @Test fun nordlichtNoir() = clockFollowsTheTopBar(NORDLICHT_NOIR)

    /** Up to Android 14 Kontor, Einkauf and Termine have a grey status bar, Scanner a dark blue one, all black buttons below. */
    @Test fun darkBarsKeepLightIcons() = assertIcons(false, icons(DarkChoice.LIGHT, bars(0xFF757575.toInt())))
    @Test fun darkBlueBarKeepsLightIcons() = assertIcons(false, icons(DarkChoice.LIGHT, bars(0xFF101A33.toInt())))
    @Test fun lightBarsHaveDarkIconsInTheDarkLook() = assertIcons(true, icons(DarkChoice.DARK, bars(Color.WHITE, 0xE6FFFFFF.toInt())))

    /** From Android 15 on the colours of the bars no longer count, the page is behind them. */
    @Test fun android15Light() = assertIcons(true, icons(DarkChoice.LIGHT, { android15(); bars(0xFF757575.toInt())() }))
    @Test fun android15Dark() = assertIcons(false, icons(DarkChoice.DARK, { android15(); bars(Color.WHITE, Color.WHITE)() }))
    private fun android15() = ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", 35)
}
