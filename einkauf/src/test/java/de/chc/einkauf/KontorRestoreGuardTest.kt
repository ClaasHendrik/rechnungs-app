package de.chc.einkauf

import android.os.Bundle
import androidx.compose.ui.test.assert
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Kontor restores a backup while a supplier form is open: the form goes, the app says so once. TEST data only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class KontorRestoreGuardTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val fake = FakeEinkaufSource()

    @Before fun setUp() {
        KontorMark.reset()
        val app: EinkaufApp = ApplicationProvider.getApplicationContext()
        app.source = fake
        app.kontor = { KontorState.CONNECTED }
    }
    @After fun clean() = KontorMark.reset()

    private fun answer(mark: String) {
        rule.runOnIdle { KontorMark.receive(Bundle().apply { putString(KontorMark.KEY_MARK, mark) }) }
        rule.waitForIdle()
    }

    private fun name() = rule.onNode(hasSetTextAction() and hasText("Name", substring = true))

    @Test fun theOpenSupplierFormGoesAfterARestore() {
        rule.setContent { RechnungTheme { EinkaufRoot(onExit = {}) } }; rule.waitForIdle()
        answer("A")
        rule.onNodeWithText("Neuer Lieferant", useUnmergedTree = true).performClick(); rule.waitForIdle()
        name().performTextInput("TEST Kaffeerösterei")
        answer("B")
        rule.onNodeWithText("Sicherung wiederhergestellt").assertExists()
        rule.onNodeWithText("Speichern").assertDoesNotExist()
        assertEquals("writes stay refused until the notice is seen", "A", KontorMark.current())
        rule.onNodeWithText("OK").performClick(); rule.waitForIdle()
        assertEquals("B", KontorMark.current())
        rule.onNodeWithText("Sicherung wiederhergestellt").assertDoesNotExist()
        rule.onNodeWithText("TEST Sägewerk").assertExists()
        assertTrue(fake.suppliers.none { it.name == "TEST Kaffeerösterei" })
        rule.onNodeWithText("Neuer Lieferant", useUnmergedTree = true).performClick(); rule.waitForIdle()
        rule.onNodeWithText("TEST Kaffeerösterei").assertDoesNotExist()
    }
}
