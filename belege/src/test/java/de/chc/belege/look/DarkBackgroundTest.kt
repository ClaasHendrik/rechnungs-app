package de.chc.belege.look

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.core.app.ApplicationProvider
import de.chc.belege.BelegeAppRoot
import de.chc.belege.FakeKontor
import de.chc.belege.KontorStatus
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.DarkChoice
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.verbund.KontorConnection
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

/** Look finding 8 in Belege: Kontor is there but gives no answer; the notice at the bottom has no light strip around it. TEST data only. */
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE_NIGHT)
class DarkBackgroundTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    private fun start(choice: String = DarkChoice.SYSTEM) {
        FakeKontor(app).install()
        app.database.call = { _, _, _ -> null }
        KontorStatus.probe = { KontorConnection.State.CONNECTED }
        KontorConnection.retry()
        runBlocking { app.settingsRepository.setUiChoice(DarkChoice.KEY, choice) }
        rule.setContent { RechnungTheme { BelegeAppRoot(onExit = {}) } }
        rule.waitUntil(30_000) { rule.onAllNodesWithText("Noch einmal versuchen").fetchSemanticsNodes().isNotEmpty() }
    }
    @After fun reset() {
        runBlocking { app.settingsRepository.setUiChoice(DarkChoice.KEY, DarkChoice.SYSTEM) }
        KontorStatus.probe = KontorStatus::check; KontorConnection.retry()
    }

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

    @Test fun noAnswerPhone() { start(); assertDark() }
    @Config(fontScale = 2f) @Test fun noAnswerPhoneLargeText() { start(); assertDark() }
    @Config(qualifiers = TABLET_NIGHT) @Test fun noAnswerTablet() { start(); assertDark() }
    @Config(qualifiers = TABLET_NIGHT, fontScale = 2f) @Test fun noAnswerTabletLargeText() { start(); assertDark() }
    /** „Immer dunkel“ in Kontor, the phone itself is set to light. */
    @Config(qualifiers = "w360dp-h740dp-notnight-xhdpi") @Test fun alwaysDarkOnLightPhone() { start(DarkChoice.DARK); assertDark() }
    /** Light mode is as it was: the window still shows there. */
    @Config(qualifiers = "w360dp-h740dp-notnight-xhdpi") @Test fun lightPhoneStays() {
        start(); uncovered().let { assertTrue("only ${it * 100} % of the window shows", it > 0.01) }
    }
}
