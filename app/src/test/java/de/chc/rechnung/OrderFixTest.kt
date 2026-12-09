/* One test per class: the app keeps database and settings store per process (forkEvery = 1 gives each class a fresh one). */
package de.chc.rechnung

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * 0.9.4 (Claas): a confirmed order is fixed — saving changes nothing, so invoice and delivery note always
 * match. A change = cancel and copy: the draft invoice is removed, an issued one is reported, the copy is
 * an ordinary editable order.
 */
@RunWith(AndroidJUnit4::class)
class OrderFixTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun fixedOrder(): Unit = runBlocking {
        GuideSeed.base(app)
        val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val line = OrderLineItem(orderId = 0, position = 0, description = "TEST Buche", quantity = 2.0, unit = "Ster", unitPriceNet = 100.0, taxRateType = TaxRateType.REDUCED)
        val id = app.orderRepository.save(Order(customerId = c), listOf(line))

        // Not fixed yet: changes are saved.
        app.orderRepository.save(Order(id = id, customerId = c, notes = "vorher"), listOf(line))
        assertEquals("vorher", app.database.orderDao().getById(id)!!.notes)

        // Confirm → fixed, draft invoice created; later saves change neither content nor lines.
        val confirmed = app.orderRepository.markStages(id, bestaetigtAt = LocalDate.now())
        assertTrue(confirmed.isFixed)
        val invoiceId = confirmed.invoiceId!!
        app.orderRepository.save(Order(id = id, customerId = c, notes = "nachher"), listOf(line.copy(quantity = 9.0)))
        assertEquals("vorher", app.database.orderDao().getById(id)!!.notes)
        assertEquals(2.0, app.orderRepository.getOrderWithLineItems(id)!!.lineItems.single().quantity, 0.0)
        // Stages can still be set on a fixed order.
        assertNotNull(app.orderRepository.markStages(id, geliefertAt = LocalDate.now()).geliefertAt)

        // Cancel and copy: draft invoice removed, old order cancelled, copy editable with the same lines.
        val r = app.orderRepository.cancelAndCopy(id)
        assertTrue(r.draftInvoiceRemoved)
        assertNull(r.issuedInvoiceId)
        assertNull(app.database.invoiceDao().getById(invoiceId))
        assertNotNull(app.database.orderDao().getById(id)!!.cancelledAt)
        val copy = app.orderRepository.getOrderWithLineItems(r.newOrderId)!!
        assertTrue(!copy.order.isFixed)
        assertEquals(2.0, copy.lineItems.single().quantity, 0.0)
        app.orderRepository.save(copy.order.copy(notes = "neu"), copy.lineItems)
        assertEquals("neu", app.database.orderDao().getById(r.newOrderId)!!.notes)

        // An issued invoice is kept and reported (it needs a Storno).
        val c2 = app.orderRepository.markStages(r.newOrderId, bestaetigtAt = LocalDate.now())
        app.invoiceRepository.finalize(c2.invoiceId!!)
        val r2 = app.orderRepository.cancelAndCopy(r.newOrderId)
        assertEquals(c2.invoiceId, r2.issuedInvoiceId)
        assertNotNull(app.database.invoiceDao().getById(c2.invoiceId!!))
    }
}
