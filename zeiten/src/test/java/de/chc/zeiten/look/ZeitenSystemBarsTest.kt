package de.chc.zeiten.look

import android.view.Window
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.core.view.WindowCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.DarkChoice
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.zeiten.MainActivity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

private const val DAY = "w360dp-h740dp-notnight-xhdpi"
private const val NIGHT = "w360dp-h740dp-night-xhdpi"

/** Clock, battery and navigation buttons of Zeiten stand out from what is really behind them (Android 14). */
@RunWith(AndroidJUnit4::class) @Config(sdk = [34], qualifiers = DAY)
class ZeitenSystemBarsTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<ComponentActivity>()

    private fun choose(dark: String) = runBlocking {
        ApplicationProvider.getApplicationContext<RechnungApp>().settingsRepository.setUiChoice(DarkChoice.KEY, dark)
    }
    @After fun reset() = choose(DarkChoice.SYSTEM)

    private fun start(choice: String) {
        choose(choice)
        rule.runOnUiThread { rule.activity.enableEdgeToEdge() } // as MainActivity does
        rule.setContent { RechnungTheme {} }
        rule.waitForIdle(); Thread.sleep(300); rule.waitForIdle() // the choice may come from a settings file
    }

    /** Behind an opaque bar is its own colour, behind a see-through one the page. */
    private fun assertReadable(window: Window, darkPage: Boolean) {
        fun lightBehind(bar: Int) = Color(bar).let { if (it.alpha > 0.5f) it.luminance() > 0.5f else !darkPage }
        val icons = WindowCompat.getInsetsController(window, window.decorView)
        assertEquals("dark clock and battery", lightBehind(window.statusBarColor), icons.isAppearanceLightStatusBars)
        assertEquals("dark navigation buttons", lightBehind(window.navigationBarColor), icons.isAppearanceLightNavigationBars)
    }

    @Test fun light() { start(DarkChoice.SYSTEM); assertReadable(rule.activity.window, darkPage = false) }
    @Config(qualifiers = NIGHT) @Test fun dark() { start(DarkChoice.SYSTEM); assertReadable(rule.activity.window, darkPage = true) }
    @Test fun alwaysDarkOnLightPhone() { start(DarkChoice.DARK); assertReadable(rule.activity.window, darkPage = true) }
    @Config(qualifiers = NIGHT) @Test fun alwaysLightOnDarkPhone() { start(DarkChoice.LIGHT); assertReadable(rule.activity.window, darkPage = false) }

    /** The real start of the app, with the bars it really has. */
    @Test fun theAppItself() { ActivityScenario.launch(MainActivity::class.java).use { app ->
        rule.waitForIdle()
        app.onActivity {
            assertEquals("see-through status bar", true, Color(it.window.statusBarColor).alpha == 0f)
            assertReadable(it.window, darkPage = false)
        }
    } }
}
