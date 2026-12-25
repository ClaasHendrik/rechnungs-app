package de.chc.scanner.look

import android.content.Context
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.core.view.WindowCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.DarkChoice
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.scanner.MainActivity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

private const val DAY = "w360dp-h740dp-notnight-xhdpi"
private const val NIGHT = "w360dp-h740dp-night-xhdpi"

/** Clock, battery and navigation buttons of Scanner stand out from what is really behind them (Android 14). */
@RunWith(AndroidJUnit4::class) @Config(sdk = [34], qualifiers = DAY)
class ScannerSystemBarsTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<ComponentActivity>()

    private fun choose(dark: String) {
        ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("scanner_look", Context.MODE_PRIVATE)
            .edit().putString(DarkChoice.KEY, dark).commit()
    }
    @After fun reset() = choose(DarkChoice.SYSTEM)

    private fun start(choice: String) {
        choose(choice)
        // The bars of the real start page.
        var status = 0; var navigation = 0
        ActivityScenario.launch(MainActivity::class.java).use { app ->
            app.onActivity { status = it.window.statusBarColor; navigation = it.window.navigationBarColor }
        }
        rule.runOnUiThread { rule.activity.window.statusBarColor = status; rule.activity.window.navigationBarColor = navigation }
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
            assertEquals("see-through status bar", false, Color(it.window.statusBarColor).alpha == 0f)
            assertReadable(it.window, darkPage = false)
        }
    } }
}
