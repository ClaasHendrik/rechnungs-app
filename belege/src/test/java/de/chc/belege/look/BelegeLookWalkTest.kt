package de.chc.belege.look

import androidx.compose.ui.test.*
import de.chc.belege.FakeKontor
import de.chc.belege.KontorStatus
import de.chc.belege.MainActivity
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BankLine
import de.chc.rechnung.belege.BankStatement
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.createMainThreadAndroidComposeRule
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Belege & Ausgaben: list, a new receipt (also with several tax rates, the longest form), statements. TEST data only. */
abstract class BelegeLook(private val cfg: String, scale: Float) {
    @get:Rule(order = 0) val textSize = TextSize(scale)
    @get:Rule(order = 1) val compose = createMainThreadAndroidComposeRule<MainActivity>()

    @Before fun setUp() {
        assumeTrue("measuring walk, set LOOK_AUDIT=1", looking)
        val app = compose.activity.application as RechnungApp
        FakeKontor(app).install()
        KontorStatus.probe = { de.chc.verbund.KontorConnection.State.CONNECTED }
        runBlocking {
            val dao = app.database.expenseDao()
            dao.upsert(Expense(date = LocalDate.of(year, 12, 2), supplier = "TEST Tankstelle", gross = 50.0))
            dao.upsert(Expense(date = LocalDate.of(year, 12, 3), supplier = "TEST Forstbetriebsgemeinschaft Oberlausitz-Niederschlesien GbR", gross = 12480.55))
            dao.upsert(Expense(date = LocalDate.of(year, 12, 9), supplier = "TEST Forstbedarf", gross = 118.9))
            val statement = app.database.bankStatementDao().upsert(BankStatement(year = year, month = 12, fileName = "TEST-auszug.pdf"))
            app.database.bankLineDao().insert(BankLine(bookingDate = LocalDate.of(year, 12, 4), amount = -118.9,
                counterparty = "TEST Forstbedarf", reference = "TEST Rechnung 4711", dedupeKey = "TEST-1", source = "CSV"))
            check(statement >= 0)
        }
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        de.chc.verbund.KontorConnection.retry() // the first read ran before the stand-in was there
        compose.waitForIdle()
    }
    @After fun reset() { KontorStatus.probe = KontorStatus::check }

    /** The list opens with the current year. */
    private val year get() = LocalDate.now().year
    private fun waitForText(t: String) = compose.waitUntil(30_000) {
        compose.onAllNodesWithText(t, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }
    private fun tap(text: String) = compose.tapAnywhere(text, part = true)
    private fun press(text: String) {
        compose.onAllNodes(hasClickAction() and hasAnyDescendant(hasText(text)), useUnmergedTree = true).onLast().performClick()
        compose.waitForIdle()
    }
    private fun list() = waitForText("Ausgaben $year")
    private fun look(name: String, go: () -> Unit) = compose.look(cfg, name, go)

    @Test fun s01() = look("01_belege_liste") { list() }
    @Test fun s02() = look("02_beleg_erfassen") { list(); press("Beleg erfassen"); waitForText("Lieferant") }
    @Test fun s03() = look("03_beleg_mehrere_saetze") { list(); press("Beleg erfassen"); waitForText("Lieferant"); tap("Mehrere Steuersätze") }
    @Test fun s04() = look("04_beleg_bearbeiten") { list(); tap("TEST Tankstelle"); waitForText("Lieferant") }
    @Test fun s05() = look("05_auszuege") { list(); tap("Kontoauszüge (") }
    @Test fun s06() = look("06_auszug_neu") { list(); tap("Kontoauszüge ("); press("Kontoauszug hinzufügen") }
    @Test fun s07() = look("07_auszug") { list(); tap("Kontoauszüge ("); tap("12/$year"); statement() }

    // The dialogs and pages the first walk left out (H3).
    @Test fun s10() = look("10_lizenzen") { list(); tap("Open-Source-Lizenzen") }
    @Test fun s11() = look("11_dialog_uebungsbelege") { list(); tap("Übungsbelege löschen") }
    @Test fun s12() = look("12_dialog_beleg_loeschen") { list(); tap("TEST Tankstelle"); waitForText("Lieferant"); bin("Beleg löschen") }
    @Test fun s13() = look("13_dialog_auszug_loeschen") { list(); tap("Kontoauszüge ("); tap("12/$year"); statement(); bin("Kontoauszug löschen") }
    @Test fun s16() = look("16_ohne_kontor") { list(); missingKontor() }

    /** The button is there from the start; it can be tapped only when the statement has loaded. */
    private fun statement() = compose.waitUntil(30_000) {
        compose.onAllNodes(hasText("Kontoauszug speichern") and hasClickAction() and isEnabled()).fetchSemanticsNodes().isNotEmpty()
    }
    private fun bin(name: String) { compose.onAllNodes(hasContentDescription(name)).onFirst().performClick(); compose.waitForIdle() }
    private fun missingKontor() {
        KontorStatus.probe = { de.chc.verbund.KontorConnection.State.MISSING }
        compose.activityRule.scenario.recreate(); compose.waitForIdle()
        de.chc.verbund.KontorConnection.retry(); compose.waitForIdle()
    }
}

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE)
class BelegeLookPhone100Test : BelegeLook("phone_100", 1f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE)
class BelegeLookPhone150Test : BelegeLook("phone_150", 1.5f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE)
class BelegeLookPhone200Test : BelegeLook("phone_200", 2f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = TABLET)
class BelegeLookTablet100Test : BelegeLook("tablet_100", 1f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = TABLET)
class BelegeLookTablet150Test : BelegeLook("tablet_150", 1.5f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = TABLET)
class BelegeLookTablet200Test : BelegeLook("tablet_200", 2f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE)
class BelegeLookPage100Test : BelegeLook("page_100", 1f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE)
class BelegeLookPage150Test : BelegeLook("page_150", 1.5f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE)
class BelegeLookPage200Test : BelegeLook("page_200", 2f)

// H3: the text size 1.3 and dark colours, for all screens above.
private const val PHONE_DARK = "w360dp-h740dp-night-xhdpi"
private const val PAGE_DARK = "w360dp-h3200dp-night-xhdpi"
private const val TABLET_DARK = "w1333dp-h800dp-land-night-hdpi"

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE)
class BelegeLookPhone130Test : BelegeLook("phone_130", 1.3f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = TABLET)
class BelegeLookTablet130Test : BelegeLook("tablet_130", 1.3f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE)
class BelegeLookPage130Test : BelegeLook("page_130", 1.3f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE_DARK)
class BelegeLookPhoneDark100Test : BelegeLook("phone_dark_100", 1f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PHONE_DARK)
class BelegeLookPhoneDark200Test : BelegeLook("phone_dark_200", 2f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE_DARK)
class BelegeLookPageDark100Test : BelegeLook("page_dark_100", 1f)

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = TABLET_DARK)
class BelegeLookTabletDark100Test : BelegeLook("tablet_dark_100", 1f)
