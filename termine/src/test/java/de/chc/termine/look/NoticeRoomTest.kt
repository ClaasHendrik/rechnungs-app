package de.chc.termine.look

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import de.chc.rechnung.createMainThreadAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.core.app.ApplicationProvider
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

private const val SIDEWAYS = "w740dp-h360dp-land-xhdpi"

/**
 * Look finding 13: the notice „Kontor hat gerade nicht geantwortet“ leaves the page its room. It takes at most half the
 * height, its text can be read to the end by scrolling, and its button is in view without. TEST data only.
 */
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi")
class NoticeRoomTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()

    private fun start(state: KontorState = KontorState.CONNECTED) {
        val app: TermineApp = ApplicationProvider.getApplicationContext()
        app.source = FakeTermineSource(answering = false)
        KontorConnection.retry()
        app.kontor = { state }
        app.view = null
        app.calendarMode = PhoneCalendar.OFF
        app.reminderMode = Reminders.OFF
        rule.setContent { RechnungTheme { TermineRoot(onExit = {}, today = LocalDate.of(2026, 12, 21)) } }
        rule.waitForIdle()
    }
    @After fun forgetNoAnswer() = KontorConnection.retry()

    private fun top(text: String): Dp = rule.onNodeWithText(text, useUnmergedTree = true).getUnclippedBoundsInRoot().top
    private fun bottom(text: String): Dp = rule.onNodeWithText(text, useUnmergedTree = true).getUnclippedBoundsInRoot().bottom
    private fun screen(): Dp = rule.activity.window.decorView.height.let { (it / rule.density.density).dp }

    /** The notice reaches from its title (with the padding above it) to its button (with the padding below). */
    private fun assertRoom(button: String = "Noch einmal versuchen", title: String = "Kontor hat gerade nicht geantwortet", lastWords: String = "öffnen Sie Kontor einmal selbst.") {
        rule.onNodeWithText(button).assertIsDisplayed()
        val notice = bottom(button) - top(title) + 32.dp
        assertTrue("the notice is $notice high, the screen ${screen()}", notice <= screen() / 2 + 1.dp)
        repeat(8) { if (bottomOfText(lastWords) > top(button)) { rule.onNode(hasScrollAction() and hasAnyDescendant(hasText(title))).performTouchInput { swipeUp() }; rule.waitForIdle() } }
        // Read to the end: the last line of the text is above the button now.
        assertTrue("the text ends above the button", bottomOfText(lastWords) <= top(button) + 1.dp)
        rule.onNodeWithText(button).assertIsDisplayed()
    }
    private fun bottomOfText(part: String): Dp = rule.onNodeWithText(part, substring = true).getUnclippedBoundsInRoot().bottom

    /** „Neuer Termin“ does not lie on the week and its arrows. */
    private fun assertWeekFree() = assertTrue("„Neuer Termin“ covers the week",
        top("Neuer Termin") - 16.dp >= bottomOfText("KW 52"))

    @Test fun phone() { start(); assertRoom(); assertWeekFree() }
    @Config(fontScale = 1.5f) @Test fun phone150() { start(); assertRoom(); assertWeekFree() }
    @Config(fontScale = 2f) @Test fun phone200() { start(); assertRoom(); assertWeekFree() }
    @Config(qualifiers = SIDEWAYS) @Test fun sideways() { start(); assertRoom() }
    @Config(qualifiers = SIDEWAYS, fontScale = 2f) @Test fun sideways200() { start(); assertRoom() }
    /** The card at the top of the start page, while Kontor is missing. */
    @Config(fontScale = 2f) @Test fun withoutKontor200() {
        start(KontorState.MISSING)
        assertRoom("Kontor installieren", "Termine arbeitet zusammen mit Kontor", "Bitte installieren Sie Kontor.")
    }
}
