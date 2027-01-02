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
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Look finding 5: „Datei wählen“ stays readable at large text. TEST data only. */
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = PAGE)
class ReceiptButtonsTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<MainActivity>()

    @Before fun setUp() {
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

    private fun broken(): List<String> {
        list(); press("Beleg erfassen"); waitForText("Lieferant")
        return compose.findings().filter { (it.kind == "CUT" || it.kind == "BREAK") && it.what == "Datei wählen" }.map { it.kind }
    }

    @Config(fontScale = 1.5f) @Test fun atOneAndAHalf() = assertEquals(emptyList<String>(), broken())

    @Config(fontScale = 2f) @Test fun atDoubleSize() = assertEquals(emptyList<String>(), broken())
}
