package de.chc.rechnung.round769

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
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

/** Confirming the order while „Rückgängig“ still shows: the message goes, the fixed order keeps its lines. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_GUIDE)
class Round769LineFixedTest : GuideHarness() {

    @Test
    fun noUndoAfterTheOrderIsConfirmed() {
        seedBase()
        val id = runBlocking {
            val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
            fun line(i: Int, d: String) = OrderLineItem(orderId = 0, position = i, description = d, quantity = 3.0, unit = "SRM", unitPriceNet = 110.0, taxRateType = TaxRateType.REDUCED)
            app.orderRepository.save(Order(customerId = c, orderDate = LocalDate.now()), listOf(line(0, "TEST Buche"), line(1, "TEST Eiche")))
        }
        compose.setContent { RechnungTheme { OrderEditorScreen(orderId = id, onDone = {}, onOpenOrder = {}, onOpenInvoice = {}, onOpenProject = {}) } }
        val bin = hasContentDescription("Position entfernen")
        waitFor(bin)
        compose.onAllNodes(bin)[0].performScrollTo()
        tap(compose.onAllNodes(bin)[0])
        waitForText("Position entfernt")

        text("Bestätigt (festschreiben)").performScrollTo()
        compose.waitForIdle()
        val y = text("Bestätigt (festschreiben)").fetchSemanticsNode().boundsInWindow.center.y
        val toggles = compose.onAllNodes(isToggleable())
        val index = toggles.fetchSemanticsNodes().indexOfFirst { kotlin.math.abs(it.boundsInWindow.center.y - y) < 60f }
        toggles[index].performSemanticsAction(SemanticsActions.OnClick)
        waitForText("Festschreiben")
        tap(text("Festschreiben"))
        compose.waitUntil(UI_TIMEOUT_MS) { compose.onAllNodes(hasText("Rückgängig")).fetchSemanticsNodes().isEmpty() }
        compose.waitUntil(UI_TIMEOUT_MS) { runBlocking { app.orderRepository.getOrderWithLineItems(id)!!.order.bestaetigtAt != null } }
        assertEquals(listOf("TEST Eiche"), runBlocking { app.orderRepository.getOrderWithLineItems(id)!!.lineItems.map { it.description } })
    }
}
