package de.chc.belege

import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BelegeHandoverContract
import de.chc.rechnung.belege.Expense
import de.chc.rechnung.createMainThreadAndroidComposeRule
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** M #36: practice receipts („TEST…“) can be deleted in the Belege app itself and by Kontor's „Übungsdaten löschen“. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class BelegePracticeTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<MainActivity>()
    private val app get() = compose.activity.application as RechnungApp

    private fun waitForText(t: String) = compose.waitUntil(30_000) {
        compose.onAllNodesWithText(t, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }

    @Before fun seed() {
        FakeKontor(app).install()
        runBlocking {
            val dao = app.database.expenseDao()
            dao.getAll().forEach { dao.delete(it.id) }
            dao.upsert(Expense(id = 1, date = LocalDate.of(2026, 12, 2), supplier = "TEST Tankstelle", gross = 50.0))
            dao.upsert(Expense(id = 2, date = LocalDate.of(2026, 12, 3), supplier = "TEST Baumarkt", gross = 20.0))
            dao.upsert(Expense(id = 3, date = LocalDate.of(2026, 12, 4), supplier = "Bürobedarf Muster", gross = 10.0))
        }
        KontorStatus.probe = { de.chc.verbund.KontorConnection.State.MISSING }
        compose.activityRule.scenario.recreate()
    }

    @After fun reset() { KontorStatus.probe = KontorStatus::check }

    @Test fun buttonDeletesOnlyPractice() {
        waitForText("2 Übungsbelege löschen")
        compose.onAllNodes(hasClickAction() and hasAnyDescendant(hasText("2 Übungsbelege löschen")), useUnmergedTree = true).onLast().performClick()
        waitForText("Übungsbelege löschen?")
        compose.onAllNodes(hasClickAction() and hasAnyDescendant(hasText("Übungsbelege löschen")), useUnmergedTree = true).onLast().performClick()
        waitForText("2 Übungsbelege gelöscht.")
        assertEquals(listOf("Bürobedarf Muster"), runBlocking { app.database.expenseDao().getAll().map { it.supplier } })
        // The button goes once the count is re-read (async) – wait for it instead of checking at once.
        compose.waitUntil(30_000) { compose.onAllNodesWithText("Übungsbelege löschen", substring = true).fetchSemanticsNodes().isEmpty() }
    }

    @Test fun providerDeletesForKontor() {
        val out = BelegeVerbundProvider().apply { attachInfo(compose.activity, null) }
            .call(BelegeHandoverContract.METHOD_DELETE_PRACTICE, null, null)
        assertEquals(2, out!!.getInt(BelegeHandoverContract.KEY_IDS))
        assertEquals(listOf("Bürobedarf Muster"), runBlocking { app.database.expenseDao().getAll().map { it.supplier } })
    }
}
