package de.chc.rechnung.round769

import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.performScrollTo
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Leaving the page while the message shows is no failure: no toast, the date stays. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_GUIDE)
class Round769StageLeaveTest : GuideHarness() {

    @Test
    fun leavingWhileTheMessageShowsKeepsTheStatus() {
        seedBase()
        val id = runBlocking {
            val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
            val id = app.orderRepository.save(Order(customerId = c, orderDate = LocalDate.now()),
                listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Buche", quantity = 3.0, unit = "SRM", unitPriceNet = 110.0, taxRateType = TaxRateType.REDUCED)))
            app.orderRepository.markStages(id, bestaetigtAt = LocalDate.now())
            id
        }
        val open = androidx.compose.runtime.mutableStateOf(true)
        compose.setContent { RechnungTheme { if (open.value) OrderEditorScreen(orderId = id, onDone = {}, onOpenOrder = {}, onOpenInvoice = {}, onOpenProject = {}) } }
        setDelivered()
        org.robolectric.shadows.ShadowToast.reset()
        compose.runOnUiThread { open.value = false }
        compose.waitForIdle()
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertNull(org.robolectric.shadows.ShadowToast.getTextOfLatestToast())
        assertNotNull(runBlocking { app.orderRepository.getOrderWithLineItems(id)!!.order.geliefertAt })
    }

    private fun setDelivered() {
        waitForText("Geliefert")
        val label = text("Geliefert")
        label.performScrollTo()
        compose.waitForIdle()
        val y = text("Geliefert").fetchSemanticsNode().boundsInWindow.center.y
        val toggles = compose.onAllNodes(isToggleable())
        val index = toggles.fetchSemanticsNodes().indexOfFirst { kotlin.math.abs(it.boundsInWindow.center.y - y) < 60f }
        tap(toggles[index])
        waitForText("Als geliefert markiert")
    }
}
