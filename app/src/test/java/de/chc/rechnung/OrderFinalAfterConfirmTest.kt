package de.chc.rechnung

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.OrderStatus
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * A confirmed order has become an invoice and is final: it can no longer be edited (new wishes are a
 * new order), while the delivery stages still move on. One test per class (shared DB singleton, see
 * OrderRepositoryTest).
 */
@RunWith(AndroidJUnit4::class)
class OrderFinalAfterConfirmTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    private fun line(quantity: Double) = OrderLineItem(
        orderId = 0, position = 0, description = "Buche, ofenfertig", quantity = quantity, unit = "Ster",
        unitPriceNet = 100.0, taxRateType = TaxRateType.REDUCED
    )

    @Test fun confirmedOrderRefusesEditsButStillAdvancesAndKeepsItsReference() = runBlocking {
        GuideSeed.base(app)
        val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)

        // Before confirmation everything can be edited freely, including the customer's own reference.
        val id = app.orderRepository.save(Order(customerId = customerId, customerReference = "B-4711"), listOf(line(2.0)))
        app.orderRepository.save(Order(id = id, customerId = customerId, customerReference = "B-4712"), listOf(line(3.0)))
        assertEquals("B-4712", app.orderRepository.getOrderWithLineItems(id)!!.order.customerReference)

        val confirmed = app.orderRepository.markStages(id, bestaetigtAt = LocalDate.now())
        assertTrue(confirmed.isFinal)

        // The reference is only for talking to the customer: it does not end up on the invoice.
        val invoice = app.invoiceRepository.getInvoiceWithLineItems(confirmed.invoiceId!!)!!.invoice
        assertNull(invoice.invoiceNumber)
        assertTrue(!invoice.notes.contains("B-4712"))

        // After confirmation: edits are refused and nothing changes ...
        try {
            app.orderRepository.save(Order(id = id, customerId = customerId, customerReference = "X"), listOf(line(9.0)))
            fail("a confirmed order must not be editable")
        } catch (expected: IllegalStateException) {
            // fine
        }
        val after = app.orderRepository.getOrderWithLineItems(id)!!
        assertEquals("B-4712", after.order.customerReference)
        assertEquals(3.0, after.lineItems.single().quantity, 0.0)

        // ... but the delivery stages still move on.
        assertEquals(OrderStatus.GELIEFERT, app.orderRepository.markStages(id, unterwegsAt = LocalDate.now(), geliefertAt = LocalDate.now()).status)
    }
}
