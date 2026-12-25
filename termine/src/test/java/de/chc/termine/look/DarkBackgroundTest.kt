package de.chc.termine.look

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.DarkChoice
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.termine.FakeTermineSource
import de.chc.termine.KontorState
import de.chc.termine.PhoneCalendar
import de.chc.termine.Reminders
import de.chc.termine.TermineApp
import de.chc.termine.TermineRoot
import de.chc.verbund.KontorConnection
import java.time.LocalDate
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

/** Look finding 8: in dark mode no part of the screen stays light. TEST data only. */
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE_NIGHT)
class DarkBackgroundTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val changes = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(replay = 1).apply { tryEmit(Unit) }

    private fun start(answering: Boolean = true) {
        val app: TermineApp = ApplicationProvider.getApplicationContext()
        app.source = FakeTermineSource(answering = answering)
        KontorConnection.retry()
        app.kontor = { KontorState.CONNECTED }
        app.view = null
        app.changes = { changes }
        app.calendarMode = PhoneCalendar.OFF
        app.reminderMode = Reminders.OFF
        rule.setContent { RechnungTheme { TermineRoot(onExit = {}, today = LocalDate.of(2026, 12, 21)) } }
    }
    @After fun forgetNoAnswer() = KontorConnection.retry()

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

    @Test fun noAnswerPhone() { start(answering = false); assertDark() }
    @Config(qualifiers = TABLET_NIGHT) @Test fun rightHalfTablet() { start(); assertDark() }
    @Config(qualifiers = TABLET_NIGHT) @Test fun noAnswerTablet() { start(answering = false); assertDark() }
    /** „Immer dunkel“ in Kontor, the phone itself is set to light. */
    @Config(qualifiers = "w360dp-h740dp-notnight-xhdpi") @Test fun alwaysDarkOnLightPhone() {
        ApplicationProvider.getApplicationContext<TermineApp>().getSharedPreferences("termine_look", android.content.Context.MODE_PRIVATE)
            .edit().putString(DarkChoice.KEY, DarkChoice.DARK).commit()
        start(answering = false); assertDark()
    }
    @Config(qualifiers = TABLET) @Test fun lightTabletStays() { start(); assertAsBefore() }
}
