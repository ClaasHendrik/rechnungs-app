package de.chc.rechnung.safety

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.LegalGate
import de.chc.rechnung.RechnungAppRoot
import de.chc.rechnung.data.*
import de.chc.rechnung.guide.GuideHarness
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.guide.TABLET
import de.chc.rechnung.ui.input.LocalShortcuts
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowToast
import java.time.LocalDate

/** Second check of 4dde2c15: the way from a customer's history, tapped twice, turned, changed, finished and deleted behind the page's back. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TABLET)
open class HistoryWayTest : GuideHarness() {
    private val inEditor = hasText("Rechnung abschließen", substring = true) and hasClickAction()
    private val line = hasText("Entwurf — noch nicht abgeschlossen", substring = true) and hasClickAction()
    private fun count(m: SemanticsMatcher) = compose.onAllNodes(m).fetchSemanticsNodes().size
    private fun back() { tap(compose.onAllNodes(hasContentDescription("Zurück")).let { it[it.fetchSemanticsNodes().size - 1] }) }
    private fun twice(m: SemanticsMatcher) { waitFor(m); scrollTo(compose.onAllNodes(m)[0])
        val click = compose.onAllNodes(m)[0].fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        compose.runOnUiThread { click(); click() }; compose.waitForIdle() }

    @Test fun way() {
        seedBase()
        val (a, b) = runBlocking {
            val c = app.database.customerDao().upsert(Customer(name = "TEST Verlauf", street = "Testweg", houseNumber = "1", postalCode = "24937", city = "Flensburg", customerNumber = "T-1"))
            de.chc.rechnung.guide.GuideSeed.draft(app, c, qty = 2.0) to de.chc.rechnung.guide.GuideSeed.draft(app, c, qty = 3.0)
        }
        val turn = StateRestorationTester(compose)
        turn.setContent { RechnungTheme { androidx.compose.runtime.CompositionLocalProvider(LocalShortcuts provides shortcuts) { LegalGate { RechnungAppRoot() } } } }
        compose.waitForIdle()
        goTo("Kunden"); waitFor(hasText("TEST Verlauf")); scrollTo(text("TEST Verlauf")); tap(text("TEST Verlauf")); waitFor(hasText("Rechnungshistorie anzeigen")); scrollTo(text("Rechnungshistorie anzeigen")); tap(text("Rechnungshistorie anzeigen"))
        waitFor(line); assertEquals(2, count(line))
        twice(line); waitFor(inEditor); turn.emulateSavedInstanceStateRestore(); compose.waitForIdle(); waitFor(inEditor); back(); waitFor(line); assertEquals("one step back", 0, count(inEditor)); assertEquals(2, count(line)); println("ZZ twice and turned ok")
        turn.emulateSavedInstanceStateRestore(); compose.waitForIdle(); waitFor(line)
        // Finished while the editor is open, then back: the history shows its number.
        twice(line); waitFor(inEditor)
        val shown = runBlocking { listOf(a, b) }
        val number = runBlocking { app.invoiceRepository.finalize(shown[0]).invoiceNumber!! }; compose.waitForIdle()
        back(); waitFor(hasText(number, substring = true)); waitFor(line); assertEquals(1, count(line)); println("ZZ finished behind the editor ok")
        twice(hasText(number, substring = true) and hasClickAction()); waitFor(hasText("Rechnung $number")); assertEquals(0, count(inEditor)); back(); waitFor(line); println("ZZ preview ok")
        // The line is still there when its draft goes: tapped in the same moment.
        val click = compose.onAllNodes(line)[0].fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        runBlocking { app.invoiceRepository.deleteDraft(app.database.invoiceDao().getById(b)!!) }; ShadowToast.reset(); compose.runOnUiThread { click() }
        compose.waitUntil(UI_TIMEOUT_MS) { ShadowLooper.idleMainLooper(); ShadowToast.getTextOfLatestToast() != null }
        assertEquals("Diese Rechnung gibt es nicht mehr.", ShadowToast.getTextOfLatestToast()); assertEquals(0, count(inEditor)); println("ZZ deleted ok")
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class HistoryWayPhoneTest : HistoryWayTest() { override val phonePrefix = true }
