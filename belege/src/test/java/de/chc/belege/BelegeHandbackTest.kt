package de.chc.belege

import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.createMainThreadAndroidComposeRule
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

/**
 * M #55.2 „Daten an Kontor zurückgeben“: receipts in the app's old own database go to Kontor; only after Kontor's
 * counts and total match is the old database emptied. A wrong answer or none deletes nothing; a retry reuses the batch id.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class BelegeHandbackTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<MainActivity>()
    private val app: RechnungApp get() = androidx.test.core.app.ApplicationProvider.getApplicationContext()
    private lateinit var kontor: FakeKontor

    private fun waitForText(t: String) = compose.waitUntil(30_000) {
        compose.onAllNodesWithText(t, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }

    @Before fun oldReceiptsHere() {
        kontor = FakeKontor(app).install()
        runBlocking {
            app.localDatabase.expenseDao().upsert(Expense(id = 7, date = LocalDate.of(2026, 12, 2), supplier = "TEST Tankstelle", gross = 50.0))
            app.localDatabase.expenseDao().upsert(Expense(id = 8, date = LocalDate.of(2026, 12, 3), supplier = "TEST Baumarkt", gross = 20.5))
        }
        KontorStatus.probe = { de.chc.verbund.KontorConnection.State.CONNECTED }
    }
    @After fun reset() { KontorStatus.probe = KontorStatus::check }

    /** The hand-back runs off the main thread in the app, too. */
    private fun <T> io(f: () -> T): T = runBlocking(kotlinx.coroutines.Dispatchers.IO) { f() }

    private fun answer(expenses: Int, gross: String) = JSONObject().put("expenses", expenses).put("gross", gross).put("corrections", 0)
        .put("lines", 0).put("statements", 0).put("bankLines", 0).put("bankLinesSkipped", 0).put("mappings", 0)

    @Test fun cardHandsBackAndEmptiesOldDatabase() {
        val batches = mutableListOf<String>()
        kontor.handback = { r -> batches += r.getString("batchId"); assertEquals("rows", r.getString("mode")); answer(r.getJSONArray("expenses").length(), "70.50") }
        compose.activityRule.scenario.recreate()
        waitForText("Daten an Kontor zurückgeben")
        waitForText("2 Belege")
        compose.onAllNodes(hasClickAction() and hasAnyDescendant(hasText("Jetzt an Kontor zurückgeben")), useUnmergedTree = true).onLast().performClick()
        compose.waitUntil(30_000) { compose.onAllNodesWithText("Daten an Kontor zurückgeben", substring = true).fetchSemanticsNodes().isEmpty() }
        assertEquals(0, runBlocking { app.localDatabase.expenseDao().getAll().size })
        assertEquals(1, batches.size)
        assertEquals(null, io { KontorHandback.pending(app) })
    }

    /** 771: the phone is turned while Kontor still takes the data over – the card goes once it is done. */
    @Test fun cardGoesWhenTheScreenWasRebuiltMeanwhile() {
        val asked = java.util.concurrent.CountDownLatch(1)
        val go = java.util.concurrent.CountDownLatch(1)
        kontor.handback = { asked.countDown(); go.await(20, java.util.concurrent.TimeUnit.SECONDS); answer(2, "70.50") }
        compose.activityRule.scenario.recreate()
        waitForText("Jetzt an Kontor zurückgeben")
        compose.onAllNodes(hasClickAction() and hasAnyDescendant(hasText("Jetzt an Kontor zurückgeben")), useUnmergedTree = true).onLast().performClick()
        compose.waitUntil(10_000) { asked.count == 0L }
        compose.activityRule.scenario.recreate()
        waitForText("Jetzt an Kontor zurückgeben")
        go.countDown()
        compose.waitUntil(15_000) { compose.onAllNodesWithText("Daten an Kontor zurückgeben", substring = true).fetchSemanticsNodes().isEmpty() }
    }

    @Test fun wrongCountsDeleteNothingAndRetryKeepsBatch() {
        val batches = mutableListOf<String>()
        kontor.handback = { r -> batches += r.getString("batchId"); answer(1, "50.00") }
        val first = runCatching { io { KontorHandback.run(app) } }.exceptionOrNull()
        assert(first is KontorHandback.Mismatch) { "$first" }
        assertEquals(2, runBlocking { app.localDatabase.expenseDao().getAll().size })
        kontor.handback = { null } // Kontor does not answer
        assert(runCatching { io { KontorHandback.run(app) } }.isFailure)
        assertEquals(2, runBlocking { app.localDatabase.expenseDao().getAll().size })
        kontor.handback = { r -> batches += r.getString("batchId"); answer(2, "70.50") }
        assertEquals(2, io { KontorHandback.run(app) })
        assertEquals("the same batch id on every retry", 1, batches.distinct().size)
        assertEquals(0, runBlocking { app.localDatabase.expenseDao().getAll().size })
    }

    /** Kontor has another photo of that name and stores this one under a new one: here it keeps its name until Kontor has said yes. */
    @Test fun aPhotoKeepsItsNameUntilKontorHasEverything() = runBlocking(kotlinx.coroutines.Dispatchers.IO) {
        val dir = java.io.File(app.filesDir, "belege").apply { deleteRecursively(); mkdirs() }; java.io.File(dir, "TEST-foto.jpg").writeText("TEST Foto")
        app.localDatabase.openHelper.writableDatabase.execSQL("UPDATE expenses SET fileName = 'TEST-foto.jpg' WHERE id = 7")
        kontor.storedAs = { it.replace(".jpg", "-1.jpg") }
        val names = mutableListOf<String>()
        for (reply in listOf(JSONObject().put("error", "TEST Nein."), null, answer(2, "70.50"))) {
            assertEquals(listOf("TEST-foto.jpg"), dir.list()!!.toList()); assertEquals("TEST-foto.jpg", app.localDatabase.expenseDao().getById(7)!!.fileName)
            kontor.handback = { r -> names += r.getJSONArray("expenses").getJSONObject(0).getString("fileName"); reply }
            runCatching { KontorHandback.run(app) }
        }
        assertEquals(List(3) { "TEST-foto-1.jpg" }, names); assertEquals(listOf("TEST-foto-1.jpg"), dir.list()!!.toList())
        assertEquals(0, app.localDatabase.expenseDao().getAll().size)
    }

    @Test fun newReceiptGoesToKontor() = runBlocking(kotlinx.coroutines.Dispatchers.IO) {
        kontor.handback = { answer(2, "70.50") }
        KontorHandback.run(app)
        val id = app.database.expenseDao().upsert(Expense(date = LocalDate.of(2026, 12, 9), supplier = "TEST Forst", gross = 12.0))
        assertEquals(listOf("TEST Forst"), kontor.db.expenseDao().getAll().map { it.supplier })
        assertEquals(id, kontor.db.expenseDao().getAll().single().id)
    }
}
