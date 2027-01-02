package de.chc.belege

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.components.Unfinished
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
import java.io.File
import java.time.LocalDate

/**
 * Rehearsal 772 → today in the Belege app (C7, 03.01.2027). The files in resources/kept772 were written by the code of 772
 * (f1345bd3) with the input below; stored.json is what 772 itself stored for it. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h2400dp-xhdpi")
class KeptFrom772Test {
    @get:Rule val compose = createMainThreadAndroidComposeRule<MainActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private lateinit var kontor: FakeKontor
    private val slots = listOf("expense.1.bin", "expense.new-1798899870953.bin")

    @Before fun setUp() {
        Unfinished.clearAll(app)
        kontor = FakeKontor(app).install(); KontorStatus.probe = { KontorConnection.State.CONNECTED }
        runBlocking { kontor.db.expenseDao().upsert(Expense(id = 1, date = LocalDate.of(2026, 12, 1), supplier = "TEST Tankstelle", gross = 55.0, createdAt = 1_000)) }
        val dir = File(app.filesDir, "unfinished").apply { mkdirs() }
        slots.forEach { n -> File(dir, n).writeBytes(javaClass.classLoader!!.getResourceAsStream("kept772/$n")!!.readBytes()) }
    }
    @After fun reset() { KontorStatus.probe = KontorStatus::check; KontorConnection.retry(); Unfinished.clearAll(app) }

    private fun idle() { repeat(8) { Thread.sleep(40); compose.waitForIdle() } }
    private fun there(t: String) = compose.onAllNodesWithText(t, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun tap(t: String, last: Boolean = false) {
        compose.waitUntil(30_000) { there(t) }
        val all = compose.onAllNodes(hasText(t, substring = true))
        val n = all[if (last) all.fetchSemanticsNodes().size - 1 else 0]
        runCatching { n.performScrollTo() }; n.performClick(); idle()
    }
    private fun start() { KontorConnection.retry(); compose.activityRule.scenario.recreate(); idle() }
    private fun openStored(supplier: String) { tap(supplier); compose.waitUntil(30_000) { there("Weiter bearbeiten") } }
    private fun openNew() {
        compose.waitUntil(30_000) { compose.onAllNodes(hasContentDescription("Beleg erfassen")).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(hasContentDescription("Beleg erfassen"))[0].performClick(); idle()
        compose.waitUntil(30_000) { there("Weiter bearbeiten") }
    }
    private fun goOnAndSave() { tap("Weiter bearbeiten"); compose.waitUntil(30_000) { there("Beleg speichern") }; tap("Beleg speichern") }
    private fun asked() = there("Inzwischen geändert")
    private fun answer(mine: Boolean) {
        val choice = if (mine) "Ihre Eingabe:" else "Gespeichert:"
        val count = compose.onAllNodes(hasText(choice, substring = true)).fetchSemanticsNodes().size
        for (i in 0 until count) { compose.onAllNodes(hasText(choice, substring = true))[i].performScrollTo().performClick(); idle() }
        tap("Speichern", last = true)
    }
    private fun saved(record: Long) { compose.waitUntil(30_000) { idle(); Unfinished.list(app, "expense", record).isEmpty() } }

    private fun receipt(id: Long) = runBlocking { kontor.db.expenseDao().getById(id)!! }
    private fun parts(id: Long) = runBlocking { kontor.db.expenseLineDao().forExpense(id) }.map { Triple(it.taxRate.name, it.gross, it.category) }

    /** [id] as 772 stored it, from stored.json. */
    private fun assertAs772(id: Long) {
        val all = JSONObject(javaClass.classLoader!!.getResourceAsStream("kept772/stored.json")!!.readBytes().decodeToString())
        val rows = all.getJSONArray("expenses")
        val want = (0 until rows.length()).map { rows.getJSONObject(it) }.single { it.getString("id") == "$id" }
        val e = receipt(id)
        assertEquals(want.getString("date"), "${e.date.toEpochDay()}")
        assertEquals(want.getString("supplier"), e.supplier)
        assertEquals(want.getString("receiptNumber"), e.receiptNumber)
        assertEquals(want.getString("gross").toDouble(), e.gross, 0.001)
        assertEquals(want.getString("taxRate"), e.taxRate.name)
        assertEquals(want.getString("category"), e.category)
        assertEquals(want.getString("paidWith"), e.paidWith)
        assertEquals(want.getString("note"), e.note)
        assertEquals(want.getString("inputTaxDeductible") == "1", e.inputTaxDeductible)
        val lines = all.getJSONArray("expense_lines")
        assertEquals((0 until lines.length()).map { lines.getJSONObject(it) }.filter { it.getString("expenseId") == "$id" }
            .map { Triple(it.getString("taxRate"), it.getString("gross").toDouble(), it.getString("category")) }, parts(id))
    }

    /** The split was not known to 772, so the amount is asked once, although nothing changed elsewhere. */
    @Test fun changedReceiptWithTheInputAnswered() {
        start(); openStored("TEST Tankstelle"); goOnAndSave()
        compose.waitUntil(30_000) { asked() }
        assertEquals("nothing written before the answer", 55.0, receipt(1).gross, 0.001)
        answer(mine = true); saved(1)
        assertAs772(1)
    }

    @Test fun changedReceiptWithTheStoredAmountAnswered() {
        start(); openStored("TEST Tankstelle"); goOnAndSave()
        compose.waitUntil(30_000) { asked() }
        answer(mine = false); saved(1)
        receipt(1).let { assertEquals(Triple("TEST Baumarkt", 55.0, "TEST Schrauben und Futter"), Triple(it.supplier, it.gross, it.note)) }
        assertEquals(emptyList<Triple<String, Double, String>>(), parts(1))
    }

    /** Changed in Kontor: what was typed here too is asked, what was not typed here stays. */
    @Test fun changedReceiptAfterAChangeInKontor() {
        runBlocking { kontor.db.expenseDao().upsert(receipt(1).copy(supplier = "TEST von dort", date = LocalDate.of(2026, 12, 2), receiptNumber = "TEST-999")) }
        start(); openStored("TEST von dort"); goOnAndSave()
        compose.waitUntil(30_000) { asked() }
        assertEquals(true, there("Gespeichert: TEST von dort")); assertEquals(true, there("Ihre Eingabe: TEST Baumarkt"))
        assertEquals("the date was not typed here, so it is not asked", false, there("Datum auf dem Beleg:"))
        answer(mine = false); saved(1)
        receipt(1).let {
            assertEquals(listOf("TEST von dort", "2026-12-02", "TEST-999", "55.0", "TEST Schrauben und Futter"),
                listOf(it.supplier, "${it.date}", it.receiptNumber, "${it.gross}", it.note))
        }
    }

    /** Kontor restored: number 1 is another receipt now. Belege keeps its unfinished input through that, but does not offer it. */
    @Test fun changedInputIsNotOfferedForAnotherReceiptWithTheNumber() {
        runBlocking { kontor.db.expenseDao().upsert(receipt(1).copy(supplier = "TEST Anderer", createdAt = 2_000)) }
        start(); tap("TEST Anderer"); compose.waitUntil(30_000) { there("Beleg speichern") }
        assertEquals(false, there("Weiter bearbeiten"))
        assertEquals("kept, only not offered", 1, Unfinished.list(app, "expense", 1).size)
    }

    @Test fun newReceipt() {
        start(); openNew(); goOnAndSave()
        compose.waitUntil(30_000) { idle(); asked() || Unfinished.list(app, "expense", 0).isEmpty() }
        assertEquals("a new receipt is not asked about", false, asked())
        assertAs772(2)
    }
}
