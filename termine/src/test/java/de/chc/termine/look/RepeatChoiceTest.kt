package de.chc.termine.look

import androidx.compose.ui.test.*
import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.termine.FakeTermineSource
import de.chc.termine.KontorState
import de.chc.termine.PhoneCalendar
import de.chc.termine.Reminders
import de.chc.termine.TermineApp
import de.chc.termine.TermineRoot
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Look finding 6: all repetition choices of a new appointment are on the phone screen. TEST data only. */
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE)
class RepeatChoiceTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val today = LocalDate.of(2026, 12, 21)
    private val changes = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(replay = 1).apply { tryEmit(Unit) }

    @Before fun setUp() {
        val app: TermineApp = ApplicationProvider.getApplicationContext()
        app.source = FakeTermineSource()
        app.kontor = { KontorState.CONNECTED }
        app.view = null
        app.changes = { changes }
        app.calendarMode = PhoneCalendar.OFF
        app.reminderMode = Reminders.OFF
    }

    private fun tap(text: String) = rule.tapAnywhere(text)
    private fun start(opened: String? = null) {
        rule.setContent { RechnungTheme { if (opened == null) TermineRoot(onExit = {}, today = today) else TermineRoot(onExit = {}, today = today, opened = opened) } }
        rule.waitForIdle()
    }
    private fun week() { start(); tap("Woche") }

    @Test fun allChoicesVisible() {
        week(); tap("Neuer Termin")
        val choices = listOf("einmalig", "jede Woche", "alle 2 Wochen", "jeden Monat")
        assertEquals(emptyList<String>(), rule.findings().filter { it.kind == "SIDE" && it.what in choices }.map { it.what })
    }
}
