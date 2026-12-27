package de.chc.zeiten

import androidx.compose.ui.test.*
import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.keyboard
import de.chc.rechnung.ui.components.WithKontorRetry
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.verbund.KontorConnection
import de.chc.rechnung.zeiten.ui.ProjectEditorScreen
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The notice „Kontor hat gerade nicht geantwortet“ goes while the keyboard is open and comes back, inside a theme that makes room itself. TEST data only. */
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class KeyboardNoticeBreakTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    @After fun reset() { Unit; KontorConnection.retry() }

    @Test fun goesAndComesBack() {
        FakeKontor(app).install(); Unit; KontorConnection.retry(); app.database.call = { _, _, _ -> null }
        rule.setContent { RechnungTheme { WithKontorRetry("Zeiten & Projekte") { ProjectEditorScreen(id = 0L, onDone = {}, onNewCustomer = {}) } } }
        fun notices() = rule.onAllNodesWithText("Noch einmal versuchen").fetchSemanticsNodes().size
        kotlinx.coroutines.runBlocking { app.database.projectDao().getAll() }
        rule.waitUntil(30_000) { notices() == 1 }
        val field = rule.onAllNodes(hasSetTextAction())[0]; field.performTextInput("7"); val seen = mutableListOf<Int>()
        repeat(3) { rule.keyboard(300, barDp = 24); seen += notices(); rule.keyboard(0, barDp = 24); seen += notices() }
        println("ZZ de.chc.zeiten notices open, closed …: $seen"); assertEquals(listOf(0, 1, 0, 1, 0, 1), seen); field.assert(hasText("7", substring = true))
    }
}
