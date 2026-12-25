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
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Termine: week, staff view, appointment, the new-appointment form (the longest), settings. „Today“ is 21.12.2026. */
abstract class TermineLook(private val cfg: String, scale: Float) {
    @get:Rule(order = 0) val textSize = TextSize(scale)
    @get:Rule(order = 1) val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val today = LocalDate.of(2026, 12, 21)
    private val changes = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(replay = 1).apply { tryEmit(Unit) }

    @Before fun setUp() {
        assumeTrue("measuring walk, set LOOK_AUDIT=1", looking)
        val app: TermineApp = ApplicationProvider.getApplicationContext()
        app.source = FakeTermineSource()
        de.chc.verbund.KontorConnection.retry() // forget „no answer“ of an earlier step, it is kept for the whole process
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
    private fun look(name: String, go: () -> Unit) = rule.look(cfg, name, go)

    @Test fun s01() = look("01_woche") { week() }
    @Test fun s02() = look("02_mitarbeiter") { week(); tap("Mitarbeiter") }
    @Test fun s03() = look("03_termin_neu") { week(); tap("Neuer Termin") }
    @Test fun s04() = look("04_termin_aus_kontor") {
        start("edit:0:${today.plusDays(1).toEpochDay()}:1:7")
        rule.waitUntil(10_000) { rule.onAllNodesWithText("TEST Kunde Holzbau", substring = true).fetchSemanticsNodes().isNotEmpty() }
    }
    @Test fun s05() = look("05_termin") { week(); tap("TEST Brennholz liefern") }
    @Test fun s06() = look("06_dialog_geliefert") { week(); tap("TEST Brennholz liefern"); tap("Erledigt") }
    @Test fun s07() = look("07_einstellungen") { week(); rule.onAllNodesWithContentDescription("Einstellungen").onFirst().performClick(); rule.waitForIdle() }

    // The dialogs and pages the first walk left out (H3).
    @Test fun s20() = look("20_lizenzen") { start(); tap("Open-Source-Lizenzen") }
    @Test fun s21() = look("21_dialog_rechnungsdatum") { week(); tap("TEST Brennholz liefern"); tap("Erledigt"); tap("Als geliefert markieren") }
    @Test fun s22() = look("22_dialog_termin_loeschen") { week(); tap("TEST Brennholz liefern"); tap("Termin löschen") }
    @Test fun s23() = look("23_reihe") { series() }
    @Test fun s24() = look("24_dialog_faellt_aus") { series(); tap("Fällt an diesem Tag aus") }
    @Test fun s25() = look("25_dialog_reihe_loeschen") { series(); tap("Ganze Reihe löschen") }
    @Test fun s26() = look("26_keine_antwort") { app().source = FakeTermineSource(answering = false); start() }
    @Test fun s27() = look("27_ohne_kontor") { app().kontor = { KontorState.MISSING }; start() }

    private fun series() { week(); tap("TEST Kaminholz stapeln") }
    private fun app(): TermineApp = ApplicationProvider.getApplicationContext()
}

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE)
class TermineLookPhone100Test : TermineLook("phone_100", 1f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE)
class TermineLookPhone150Test : TermineLook("phone_150", 1.5f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE)
class TermineLookPhone200Test : TermineLook("phone_200", 2f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = TABLET)
class TermineLookTablet100Test : TermineLook("tablet_100", 1f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = TABLET)
class TermineLookTablet150Test : TermineLook("tablet_150", 1.5f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = TABLET)
class TermineLookTablet200Test : TermineLook("tablet_200", 2f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE)
class TermineLookPage100Test : TermineLook("page_100", 1f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE)
class TermineLookPage150Test : TermineLook("page_150", 1.5f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE)
class TermineLookPage200Test : TermineLook("page_200", 2f)

// H3: the text size 1.3 and dark colours, for all screens above.
private const val PHONE_DARK = "w360dp-h740dp-night-xhdpi"
private const val PAGE_DARK = "w360dp-h3200dp-night-xhdpi"
private const val TABLET_DARK = "w1333dp-h800dp-land-night-hdpi"

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE)
class TermineLookPhone130Test : TermineLook("phone_130", 1.3f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = TABLET)
class TermineLookTablet130Test : TermineLook("tablet_130", 1.3f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE)
class TermineLookPage130Test : TermineLook("page_130", 1.3f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE_DARK)
class TermineLookPhoneDark100Test : TermineLook("phone_dark_100", 1f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE_DARK)
class TermineLookPhoneDark200Test : TermineLook("phone_dark_200", 2f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE_DARK)
class TermineLookPageDark100Test : TermineLook("page_dark_100", 1f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = TABLET_DARK)
class TermineLookTabletDark100Test : TermineLook("tablet_dark_100", 1f)
