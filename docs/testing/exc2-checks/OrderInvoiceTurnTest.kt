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

/** Check of dc1c7a71: „Rechnung öffnen“ tapped twice, after a turn, deleted behind the page's back, and with a number given meanwhile. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TABLET)
open class OrderInvoiceTurnTest : GuideHarness() {
    private val inEditor = hasText("Rechnung abschließen", substring = true) and hasClickAction()
    private val open = hasText("Rechnung öffnen") and hasClickAction()
    private val name = "TEST Dreher"
    private fun count(m: SemanticsMatcher) = compose.onAllNodes(m).fetchSemanticsNodes().size
    private fun back() { tap(compose.onAllNodes(hasContentDescription("Zurück")).let { it[it.fetchSemanticsNodes().size - 1] }) }
    /** Two taps before anything else can happen. */
    private fun twice() {
        waitFor(open); scrollTo(compose.onAllNodes(open)[0])
        val click = compose.onAllNodes(open)[0].fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        compose.runOnUiThread { click(); click() }
        compose.waitForIdle()
    }
    private fun expectOrder(why: String) { waitFor(open); assertEquals("$why: no editor left on top", 0, count(inEditor)) }
    private fun noticed() {
        compose.waitUntil(UI_TIMEOUT_MS) { ShadowLooper.idleMainLooper(); ShadowToast.getTextOfLatestToast() != null }
        assertEquals("Diese Rechnung gibt es nicht mehr.", ShadowToast.getTextOfLatestToast())
    }

    @Test fun twiceTurnedAndChangedMeanwhile() {
        seedBase()
        fun order(name: String): Pair<Long, Long> = runBlocking {
            val c = app.database.customerDao().upsert(Customer(name = name, street = "Testweg", houseNumber = "1", postalCode = "24937", city = "Flensburg", customerNumber = "T-$name"))
            val id = app.orderRepository.save(Order(customerId = c), listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Buche", quantity = 2.0, unit = "Ster", unitPriceNet = 110.0, taxRateType = TaxRateType.REDUCED)))
            id to app.orderRepository.markStages(id, bestaetigtAt = LocalDate.now(), unterwegsAt = null, geliefertAt = null).invoiceId!!
        }
        val invoice = order(name).second; val (goneOrder, gone) = order("TEST Weg")
        val turn = StateRestorationTester(compose)
        turn.setContent { RechnungTheme { androidx.compose.runtime.CompositionLocalProvider(LocalShortcuts provides shortcuts) { LegalGate { RechnungAppRoot() } } } }
        compose.waitForIdle()
        goTo("Aufträge"); waitFor(hasContentDescription("Neuer Auftrag")); waitFor(hasText(name)); scrollTo(text(name)); tap(text(name)); waitFor(open)

        twice(); waitFor(inEditor); back(); expectOrder("one step back after two taps")
        println("ZZ twice ok")
        turn.emulateSavedInstanceStateRestore(); compose.waitForIdle()
        waitFor(open); twice(); waitFor(inEditor)
        turn.emulateSavedInstanceStateRestore(); compose.waitForIdle()
        waitFor(inEditor); back(); expectOrder("turned in the order and in the editor")
        println("ZZ turn ok")

        // Issued behind the page's back: preview, no editor.
        val number = runBlocking { app.invoiceRepository.finalize(invoice).invoiceNumber!! }
        twice(); waitFor(hasText("Rechnung $number")); assertEquals(0, count(inEditor))
        turn.emulateSavedInstanceStateRestore(); compose.waitForIdle(); waitFor(hasText("Rechnung $number"))
        back(); expectOrder("from the preview")
        println("ZZ issued ok")

        // Deleted behind the page's back; the page still knows it.
        goTo("Aufträge"); waitFor(hasText("TEST Weg")); scrollTo(text("TEST Weg")); tap(text("TEST Weg")); waitFor(open)
        runBlocking { app.invoiceRepository.deleteDraft(app.database.invoiceDao().getById(gone)!!) }
        compose.waitForIdle()
        println("ZZ order still names the invoice: ${runBlocking { app.database.orderDao().getById(goneOrder)!!.invoiceId }}, button ${count(open)}")
        ShadowToast.reset(); twice(); noticed(); assertEquals(0, count(inEditor)); waitFor(open)
        println("ZZ deleted: notice")
        turn.emulateSavedInstanceStateRestore(); compose.waitForIdle()
        println("ZZ after a turn: button ${count(open)}")
        if (count(open) > 0) { ShadowToast.reset(); twice(); noticed(); assertEquals(0, count(inEditor)) }
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE)
class OrderInvoiceTurnPhoneTest : OrderInvoiceTurnTest() { override val phonePrefix = true }
