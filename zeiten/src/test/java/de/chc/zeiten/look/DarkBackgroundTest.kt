package de.chc.zeiten.look

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.DarkChoice
import de.chc.verbund.KontorConnection
import de.chc.zeiten.KontorStatus
import de.chc.zeiten.MainActivity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val PHONE_NIGHT = "w360dp-h740dp-night-xhdpi"
private const val TABLET_NIGHT = "w1333dp-h800dp-land-night-hdpi"

/** Look finding 8: in dark mode no part of the screen stays light. */
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE_NIGHT)
class DarkBackgroundTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<MainActivity>()

    private fun start(state: KontorConnection.State) {
        KontorStatus.probe = { state }
        rule.activityRule.scenario.recreate()
        rule.waitForIdle()
    }
    private fun choose(dark: String) = runBlocking {
        ApplicationProvider.getApplicationContext<RechnungApp>().settingsRepository.setUiChoice(DarkChoice.KEY, dark)
    }
    @After fun reset() { KontorStatus.probe = KontorStatus::check; KontorConnection.retry(); choose(DarkChoice.SYSTEM) }

    /** Share of the screen in the light grey of the window behind the app (#FAFAFA). */
    private fun uncovered(): Double {
        rule.waitForIdle()
        lateinit var bmp: Bitmap
        rule.runOnUiThread {
            val window = rule.activity.window.decorView
            bmp = Bitmap.createBitmap(window.width, window.height, Bitmap.Config.ARGB_8888)
            window.draw(Canvas(bmp))
        }
        val px = IntArray(bmp.width * bmp.height).also { bmp.getPixels(it, 0, bmp.width, 0, 0, bmp.width, bmp.height) }
        return px.count { it == 0xFFFAFAFA.toInt() }.toDouble() / px.size
    }
    private fun assertDark() = uncovered().let { assertTrue("${(it * 100).toInt()} % of the screen is light", it < 0.001) }
    /** Light mode is as it was: the window still shows there. */
    private fun assertAsBefore() = uncovered().let { assertTrue("only ${it * 100} % of the window shows", it > 0.01) }

    @Test fun homePhone() { start(KontorConnection.State.CONNECTED); assertDark() }
    @Test fun withoutKontorPhone() { start(KontorConnection.State.MISSING); assertDark() }
    @Config(qualifiers = TABLET_NIGHT) @Test fun homeTablet() { start(KontorConnection.State.CONNECTED); assertDark() }
    /** „Immer dunkel“ in Kontor, the phone itself is set to light. */
    @Config(qualifiers = "w360dp-h740dp-notnight-xhdpi") @Test fun alwaysDarkOnLightPhone() {
        choose(DarkChoice.DARK)
        start(KontorConnection.State.CONNECTED); assertDark()
    }
    @Config(qualifiers = TABLET) @Test fun lightTabletStays() { start(KontorConnection.State.CONNECTED); assertAsBefore() }
}
