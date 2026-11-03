package de.chc.rechnung

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.OrderStatus
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** D5 "Aufträge & Lieferungen" pilot: multi-stage completion and the auto-created linked draft invoice. */
@RunWith(AndroidJUnit4::class)
class OrderRepositoryTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    private suspend fun seedOrder(customerId: Long, qty: Double = 2.0): Long {
        val db = app.database
        val product = db.productDao().observeAll().first().first { it.name.startsWith("Buche, ofenfertig") && it.name.endsWith("Abholung") }
        val order = Order(customerId = customerId)
        val line = OrderLineItem(
            orderId = 0, position = 0, description = product.name, quantity = qty, unit = product.unit,
            unitPriceNet = product.defaultUnitPriceNet, taxRateType = product.defaultTaxRate,
            attributeValuesJson = product.attributeValuesJson, sourceProductId = product.id
        )
        return app.orderRepository.save(order, listOf(line))
    }

    @Test
    fun newOrderIsOffenAndHasNoInvoiceYet() = runBlocking {
        GuideSeed.base(app)
        val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val id = seedOrder(customerId)

        val loaded = app.orderRepository.getOrderWithLineItems(id)!!
        assertEquals(OrderStatus.OFFEN, loaded.order.status)
        assertNull(loaded.order.invoiceId)
        assertEquals(1, loaded.lineItems.size)
    }

    @Test
    fun confirmingAnOrderCreatesALinkedDraftInvoiceWithTheSameLines() = runBlocking {
        GuideSeed.base(app)
        val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val id = seedOrder(customerId, qty = 3.0)

        val confirmed = app.orderRepository.markStages(id, bestaetigtAt = LocalDate.now())
        assertEquals(OrderStatus.BESTAETIGT, confirmed.status)
        assertNotNull(confirmed.invoiceId)

        val invoice = app.invoiceRepository.getInvoiceWithLineItems(confirmed.invoiceId!!)!!
        assertEquals(customerId, invoice.invoice.customerId)
        assertEquals(1, invoice.lineItems.size)
        assertEquals(3.0, invoice.lineItems.single().quantity, 0.0)
        assertNull(invoice.invoice.invoiceNumber) // still a draft
    }

    @Test
    fun confirmingTwiceNeverCreatesASecondInvoice() = runBlocking {
        GuideSeed.base(app)
        val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val id = seedOrder(customerId)

        val first = app.orderRepository.markStages(id, bestaetigtAt = LocalDate.now())
        val second = app.orderRepository.markStages(id, unterwegsAt = LocalDate.now())

        assertEquals(first.invoiceId, second.invoiceId)
        assertEquals(1, app.database.invoiceDao().observeAll().first().size)
        assertEquals(OrderStatus.UNTERWEGS, second.status)
    }

    @Test
    fun multipleStagesCanBeMarkedCompleteAtOnce() = runBlocking {
        GuideSeed.base(app)
        val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val id = seedOrder(customerId)
        val today = LocalDate.now()

        // Entering an order that was already fully delivered: all three stages at once.
        val order = app.orderRepository.markStages(id, bestaetigtAt = today, unterwegsAt = today, geliefertAt = today)

        assertEquals(OrderStatus.GELIEFERT, order.status)
        assertNotNull(order.invoiceId)
        assertEquals(1, app.database.invoiceDao().observeAll().first().size)
    }
}
