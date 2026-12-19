package de.chc.belege

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import de.chc.rechnung.RechnungApp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Step 1 proof: the separate Belege app starts on its own database, shows the overview and opens the receipt editor. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class BelegeAppStartTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    // The rule starts the activity before @Before runs, so recreate it with the test probe in place.
    @org.junit.Before fun kontorThere() { KontorStatus.probe = { KontorStatus.State.CONNECTED }; compose.activityRule.scenario.recreate() }
    @org.junit.After fun reset() { KontorStatus.probe = KontorStatus::check }

    private fun waitForText(t: String) = compose.waitUntil(30_000) {
        compose.onAllNodesWithText(t, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }

    @Test fun startsAndOpensReceiptEditor() {
        waitForText("Belege & Ausgaben")
        waitForText("Kontoauszüge (0)")
        compose.onAllNodes(hasClickAction() and hasAnyDescendant(hasText("Beleg erfassen")), useUnmergedTree = true).onLast().performClick()
        waitForText("Lieferant")
        val app = compose.activity.application as RechnungApp
        assertEquals(0, runBlocking { app.database.expenseDao().getAll().size })
        assertEquals(BelegeDatabase.NAME, app.database.openHelper.databaseName)
    }

    /** Claas 18.12.: without Kontor the data stays readable, nothing new can be entered. */
    @Test fun withoutKontorReadOnlyWithInstallHint() {
        KontorStatus.probe = { KontorStatus.State.MISSING }
        compose.activityRule.scenario.recreate()
        waitForText("Kontor installieren")
        compose.waitForIdle()
        assertEquals(0, compose.onAllNodes(hasClickAction() and hasAnyDescendant(hasText("Beleg erfassen")), useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    /** Without any test hook, Robolectric has no Kontor installed: the real check must say MISSING. */
    @Test fun realCheckWithoutKontorSaysMissing() {
        assertEquals(KontorStatus.State.MISSING, KontorStatus.check(compose.activity))
    }
}
