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

/**
 * D5 "Aufträge & Lieferungen" pilot: multi-stage completion and the
 * auto-created linked draft invoice. One test per class — the database is a
 * process singleton and Gradle only forks per class (see InvoiceRules061Test
 * for the same pattern), so several @Test methods in one class here would
 * share a stale cached AppDatabase instance across Robolectric's
 * per-method Application reset.
 */
private suspend fun seedOrder(app: RechnungApp, customerId: Long, qty: Double = 2.0): Long {
    val db = app.database
    val product = db.productDao().observeAll().first().first { it.name.startsWith("Buche · ofenfertig") && it.name.endsWith("Abholung") }
    val order = Order(customerId = customerId)
    val line = OrderLineItem(
        orderId = 0, position = 0, description = product.name, quantity = qty, unit = product.unit,
        unitPriceNet = product.defaultUnitPriceNet, taxRateType = product.defaultTaxRate,
        attributeValuesJson = product.attributeValuesJson, sourceProductId = product.id
    )
    return app.orderRepository.save(order, listOf(line))
}

@RunWith(AndroidJUnit4::class)
class OrderOffenStatusTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun newOrderIsOffenAndHasNoInvoiceYet() = runBlocking {
        GuideSeed.base(app)
        val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val id = seedOrder(app, customerId)

        val loaded = app.orderRepository.getOrderWithLineItems(id)!!
        assertEquals(OrderStatus.OFFEN, loaded.order.status)
        assertNull(loaded.order.invoiceId)
        assertEquals(1, loaded.lineItems.size)
    }
}

@RunWith(AndroidJUnit4::class)
class OrderConfirmationCreatesInvoiceTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun confirmingAnOrderCreatesALinkedDraftInvoiceWithTheSameLines() = runBlocking {
        GuideSeed.base(app)
        val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val id = seedOrder(app, customerId, qty = 3.0)

        val confirmed = app.orderRepository.markStages(id, bestaetigtAt = LocalDate.now())
        assertEquals(OrderStatus.BESTAETIGT, confirmed.status)
        assertNotNull(confirmed.invoiceId)

        val invoice = app.invoiceRepository.getInvoiceWithLineItems(confirmed.invoiceId!!)!!
        assertEquals(customerId, invoice.invoice.customerId)
        assertEquals(1, invoice.lineItems.size)
        assertEquals(3.0, invoice.lineItems.single().quantity, 0.0)
        assertNull(invoice.invoice.invoiceNumber) // still a draft
    }
}

@RunWith(AndroidJUnit4::class)
class OrderConfirmTwiceTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun confirmingTwiceNeverCreatesASecondInvoice() = runBlocking {
        GuideSeed.base(app)
        val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val id = seedOrder(app, customerId)

        val first = app.orderRepository.markStages(id, bestaetigtAt = LocalDate.now())
        val second = app.orderRepository.markStages(id, unterwegsAt = LocalDate.now())

        assertEquals(first.invoiceId, second.invoiceId)
        assertEquals(1, app.database.invoiceDao().observeAll().first().size)
        assertEquals(OrderStatus.UNTERWEGS, second.status)
    }
}

@RunWith(AndroidJUnit4::class)
class OrderMultiStageTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun multipleStagesCanBeMarkedCompleteAtOnce() = runBlocking {
        GuideSeed.base(app)
        val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val id = seedOrder(app, customerId)
        val today = LocalDate.now()

        // Entering an order that was already fully delivered: all three stages at once.
        val order = app.orderRepository.markStages(id, bestaetigtAt = today, unterwegsAt = today, geliefertAt = today)

        assertEquals(OrderStatus.GELIEFERT, order.status)
        assertNotNull(order.invoiceId)
        assertEquals(1, app.database.invoiceDao().observeAll().first().size)
    }
}
