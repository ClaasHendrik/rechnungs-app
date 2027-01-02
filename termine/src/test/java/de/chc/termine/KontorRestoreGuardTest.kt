package de.chc.termine

import android.os.Bundle
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.verbund.KontorMark
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Kontor restores a backup while an appointment form is open: the form goes, the app says so once. TEST data only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class KontorRestoreGuardTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val fake = FakeTermineSource()

    @Before fun setUp() {
        KontorMark.reset()
        val app: TermineApp = ApplicationProvider.getApplicationContext()
        app.source = fake
        app.kontor = { KontorState.CONNECTED }
        app.view = null
        app.changes = { kotlinx.coroutines.flow.MutableSharedFlow<Unit>(replay = 1).apply { tryEmit(Unit) } }
    }
    @After fun clean() = KontorMark.reset()

    private fun answer(mark: String) {
        rule.runOnIdle { KontorMark.receive(Bundle().apply { putString(KontorMark.KEY_MARK, mark) }) }
        rule.waitForIdle()
    }

    private fun title() = rule.onNode(hasSetTextAction() and hasText("Titel", substring = true))
    private fun openNew() { rule.onNodeWithText("Neuer Termin", useUnmergedTree = true).performClick(); rule.waitForIdle() }

    @Test fun theOpenAppointmentFormGoesAfterARestore() {
        rule.setContent { RechnungTheme { TermineRoot(onExit = {}, today = LocalDate.of(2026, 12, 21)) } }; rule.waitForIdle()
        answer("A")
        openNew()
        title().performTextInput("TEST Ofen abnehmen")
        answer("B")
        rule.onNodeWithText("Sicherung wiederhergestellt").assertExists()
        title().assertDoesNotExist()
        rule.onNodeWithText("OK").performClick(); rule.waitForIdle()
        assertEquals("B", KontorMark.current())
        openNew()
        rule.onNodeWithText("TEST Ofen abnehmen").assertDoesNotExist()
    }
}
