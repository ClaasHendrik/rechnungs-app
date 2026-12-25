package de.chc.rechnung.round769

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.guide.GuideHarness
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.ui.screens.OrderEditorScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** C-7 finding 2: the bin beside a line can be taken back; nothing is lost or doubled. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_GUIDE)
class Round769LineUndoTest : GuideHarness() {

    @Test
    fun removeUndoKeepsOrderAndFields() {
        seedBase()
        val id = runBlocking {
            val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
            fun line(i: Int, d: String) = OrderLineItem(orderId = 0, position = i, description = d, quantity = 3.0 + i, unit = "SRM", unitPriceNet = 110.0 + i, taxRateType = TaxRateType.REDUCED)
            app.orderRepository.save(Order(customerId = c, orderDate = LocalDate.now()), listOf(line(0, "TEST Buche"), line(1, "TEST Eiche"), line(2, "TEST Birke")))
        }
        fun saved() = runBlocking { app.orderRepository.getOrderWithLineItems(id)!!.lineItems.sortedBy { it.position }.map { "${it.description} ${it.quantity} ${it.unit} ${it.unitPriceNet} ${it.taxRateType}" } }
        val before = saved()
        var done = 0
        compose.setContent { RechnungTheme { OrderEditorScreen(orderId = id, onDone = { done++ }, onOpenOrder = {}, onOpenInvoice = {}, onOpenProject = {}) } }
        val bin = hasContentDescription("Position entfernen")

        fun remove(n: Int) {
            waitFor(bin)
            compose.onAllNodes(bin)[n].performScrollTo()
            tap(compose.onAllNodes(bin)[n])
            waitForText("Position entfernt")
        }
        remove(1)
        assertEquals(0, compose.onAllNodes(hasText("TEST Eiche")).fetchSemanticsNodes().size)
        shot("C7_02_position_entfernt")
        tap(text("Rückgängig"))
        waitForText("TEST Eiche")
        save { done }
        assertEquals(before, saved())

        remove(0)
        // The end of the page has room, so „Speichern“ is free above the message.
        // Scrolled to the very end, as a user would.
        repeat(4) { compose.onRoot().performTouchInput { swipeUp() }; compose.waitForIdle() }
        val saveBottom = compose.onAllNodes(hasText("Speichern") and hasClickAction())[0].fetchSemanticsNode().boundsInRoot.bottom
        val messageTop = text("Position entfernt").fetchSemanticsNode().boundsInRoot.top
        shot("C7_02b_speichern_frei")
        org.junit.Assert.assertTrue("Speichern $saveBottom, Meldung $messageTop", saveBottom < messageTop - 48)
        save { done }
        assertEquals(before.drop(1), saved())
    }

    private fun save(done: () -> Int) {
        val was = done()
        val button = hasText("Speichern") and hasClickAction()
        compose.onAllNodes(button)[0].performScrollTo()
        // Through semantics: the message can lie over the button for a few seconds.
        compose.onAllNodes(button)[0].performSemanticsAction(SemanticsActions.OnClick)
        // The page says it is done on the main thread, so that must get its turn.
        compose.waitUntil(UI_TIMEOUT_MS) { compose.waitForIdle(); done() > was }
    }
}
