package de.chc.belege

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import de.chc.rechnung.createMainThreadComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BelegeEntry
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.belege.ExpenseLine
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.verbund.KontorBelegeContract as C
import de.chc.verbund.KontorConnection
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** One missed answer of Kontor never costs a stored split or typed input. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class BelegeSplitNoAnswerTest {
    @get:Rule val compose = createMainThreadComposeRule()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private lateinit var kontor: FakeKontor
    @Before fun kontorThere() { kontor = FakeKontor(app).install(); KontorConnection.retry() }
    @After fun reset() = KontorConnection.retry()

    private fun splitReceipt() = runBlocking {
        val id = kontor.db.expenseDao().upsert(Expense(date = LocalDate.of(2026, 12, 1), supplier = "TEST Markt", gross = 50.0, taxRate = TaxRateType.STANDARD))
        kontor.db.expenseLineDao().insertAll(listOf(ExpenseLine(expenseId = id, taxRate = TaxRateType.STANDARD, gross = 30.0, category = "OTHER"),
            ExpenseLine(expenseId = id, taxRate = TaxRateType.REDUCED, gross = 20.0, category = "OTHER")))
        id
    }
    private fun parts(id: Long) = runBlocking { kontor.db.expenseLineDao().forExpense(id) }.map { it.taxRate to it.gross }
    private val both = listOf(TaxRateType.STANDARD to 30.0, TaxRateType.REDUCED to 20.0)
    private fun there(t: String) = compose.onAllNodes(hasText(t, substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    /** Opened without its parts it looked like a plain receipt, and saving a note removed the split. */
    @Test fun aSplitReceiptIsNotShownAsAPlainOne() {
        val id = splitReceipt(); val real = app.database.call; var done = 0
        app.database.call = { m, a, e -> if (m == C.DAO && JSONObject(a!!).getString("op") == C.LINES_FOR) null else real(m, a, e) }
        compose.setContent { RechnungTheme { BelegeEntry.ExpenseEditor(id, onDone = { done++ }) } }
        compose.waitUntil(30_000) { there("Kontor hat gerade nicht geantwortet") || there("Lieferant / Geschäft") }
        val shownAsPlain = there("Lieferant / Geschäft")
        app.database.call = real
        if (!shownAsPlain) { compose.runOnUiThread { KontorConnection.retry() }; compose.waitUntil(30_000) { there("Lieferant / Geschäft") } }
        compose.onNode(hasSetTextAction() and hasText("Notiz", substring = true)).performScrollTo().performTextInput("TEST Notiz")
        compose.onNode(hasText("Beleg speichern") and hasClickAction()).performScrollTo().performClick()
        compose.waitUntil(30_000) { compose.waitForIdle(); done == 1 }
        assertEquals("the split is still there", both, parts(id))
        assertEquals("TEST Notiz", runBlocking { kontor.db.expenseDao().getById(id) }!!.note)
        assertEquals("not shown as a plain receipt", false, shownAsPlain)
    }

    /** „No answer“ is not „deleted“: the unfinished input of this receipt stays; only a deleted one lets it go. */
    @Test fun unfinishedInputIsKeptWithoutAnAnswer(): Unit = runBlocking {
        val id = splitReceipt(); val real = app.database.call
        assertEquals(true, BelegeEntry.receiptExists(app, id))
        assertEquals(false, BelegeEntry.receiptExists(app, id + 1))
        app.database.call = { m, a, e -> if (m == C.DAO) null else real(m, a, e) }
        assertEquals(true, BelegeEntry.receiptExists(app, id))
    }
}
