package de.chc.rechnung

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.OrderStatus
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.OrderFromOfferCreator
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.Zeiten
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Accepted offer -> order: customer, delivery address, positions, prices, tax rates, texts and internal note. */
@RunWith(AndroidJUnit4::class)
class OrderFromOfferTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun orderTakesOverEverythingAnOrderCanHold() = runBlocking {
        GuideSeed.base(app)
        val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val today = LocalDate.of(2027, 1, 15)
        val offer = app.offerRepository.newDraft(customerId, today).copy(
            notes = "TEST Lieferung nach Absprache", introText = "TEST Einleitung", closingText = "TEST Schluss",
            deliveryAddressEnabled = true, deliveryName = "TEST Hof", deliveryStreet = "Testweg", deliveryHouseNumber = "3",
            deliveryPostalCode = "12345", deliveryCity = "Testdorf", deliveryPostalConfirmed = "12345|Testdorf",
            internalNote = "TEST intern: Hund im Hof"
        )
        val lines = listOf(
            OfferLineItem(offerId = 0, position = 0, description = "TEST Buche", quantity = 2.5, unit = "Ster",
                unitPriceNet = 95.5, taxRateType = TaxRateType.entries.first(), attributeValuesJson = """{"a":"b"}"""),
            OfferLineItem(offerId = 0, position = 1, description = "TEST Anfahrt", quantity = 1.0, unit = "Pauschal",
                unitPriceNet = 20.0, taxRateType = TaxRateType.entries.last())
        )

        val id = OrderFromOfferCreator(app.orderRepository, app.database).create(offer, lines, today)

        val result = app.orderRepository.getOrderWithLineItems(id)!!
        val order = result.order
        assertEquals(customerId, order.customerId)
        assertEquals(today, order.orderDate)
        assertEquals(OrderStatus.OFFEN, order.status)
        assertNull(order.invoiceId)
        assertNull(order.deliveryNoteNumber)
        assertEquals("TEST Lieferung nach Absprache", order.notes)
        assertEquals("TEST intern: Hund im Hof", order.internalNote)
        assertEquals(listOf(true, "TEST Hof", "Testweg", "3", "12345", "Testdorf", "12345|Testdorf"),
            listOf(order.deliveryAddressEnabled, order.deliveryName, order.deliveryStreet, order.deliveryHouseNumber,
                order.deliveryPostalCode, order.deliveryCity, order.deliveryPostalConfirmed))
        val got = result.lineItems.sortedBy { it.position }
        assertEquals(lines.map { listOf(it.description, it.quantity, it.unit, it.unitPriceNet, it.taxRateType, it.attributeValuesJson, it.sourceProductId) },
            got.map { listOf(it.description, it.quantity, it.unit, it.unitPriceNet, it.taxRateType, it.attributeValuesJson, it.sourceProductId) })
    }
}

/** A finalized offer with one line, for the conversion tests below (one test per class, see OrderRepositoryTest). */
private suspend fun finalizedOffer(app: RechnungApp): Long {
    GuideSeed.base(app)
    val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
    val id = app.offerRepository.saveDraft(
        app.offerRepository.newDraft(customerId),
        listOf(OfferLineItem(offerId = 0, position = 0, description = "TEST Buche", unitPriceNet = 95.0, taxRateType = TaxRateType.entries.first()))
    )
    app.offerRepository.finalize(id)
    return id
}

private suspend fun RechnungApp.offer(id: Long) = database.offerDao().getById(id)!!
private suspend fun RechnungApp.orderCount() = database.orderDao().observeAll().first().size
private fun mustFail(block: suspend () -> Unit) = assertThrows(IllegalStateException::class.java) { runBlocking { block() } }

@RunWith(AndroidJUnit4::class)
class OfferToOrderOnceTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun twoTapsMakeOneOrderAndTheOfferCannotAlsoBeInvoiced() = runBlocking<Unit> {
        val id = finalizedOffer(app)
        val (a, b) = listOf(async { app.offerRepository.convertToOrder(id) }, async { app.offerRepository.convertToOrder(id) }).awaitAll()

        assertEquals(a, b)
        assertEquals(1, app.orderCount())
        assertEquals(a, app.offer(id).orderId)
        assertNotNull(app.offer(id).acceptedAt)
        mustFail { app.offerRepository.convertToInvoice(id) }
        mustFail { app.offerRepository.reopen(id) }
        mustFail { app.offerRepository.markRejected(id) }
        assertEquals(0, app.database.invoiceDao().observeAll().first().size)
        // A copy of the offer starts without the link.
        assertNull(app.offer(app.offerRepository.duplicateAsDraft(id)).orderId)
    }
}

@RunWith(AndroidJUnit4::class)
class OfferToOrderAgainTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun theLinkFollowsACancelledCopyAndADeletedOrderAllowsConvertingAgain() = runBlocking {
        val id = finalizedOffer(app)
        val first = app.offerRepository.convertToOrder(id)
        app.orderRepository.markStages(first, bestaetigtAt = LocalDate.now())

        val copy = app.orderRepository.cancelAndCopy(first).newOrderId
        assertEquals(copy, app.offer(id).orderId)

        app.orderRepository.delete(app.orderRepository.getOrderWithLineItems(copy)!!.order)
        assertNull(app.offer(id).orderId)
        val again = app.offerRepository.convertToOrder(id)
        assertEquals(again, app.offer(id).orderId)
    }
}

@RunWith(AndroidJUnit4::class)
class OfferToOrderRefusedTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun anInvoicedRejectedOrDraftOfferCannotBecomeAnOrder() = runBlocking<Unit> {
        val invoiced = finalizedOffer(app)
        app.offerRepository.convertToInvoice(invoiced)
        mustFail { app.offerRepository.convertToOrder(invoiced) }

        val rejected = app.offerRepository.duplicateAsDraft(invoiced)
        mustFail { app.offerRepository.convertToOrder(rejected) } // still a draft
        app.offerRepository.finalize(rejected)
        app.offerRepository.markRejected(rejected)
        mustFail { app.offerRepository.convertToOrder(rejected) }
        assertEquals(0, app.orderCount())
    }
}

@RunWith(AndroidJUnit4::class)
class OfferToOrderProjectTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun theProjectMovesToTheOrderOnlyWhileNoHourIsBilled() = runBlocking {
        val id = finalizedOffer(app)
        val projects = app.database.projectDao()
        val projectId = Zeiten.projectFromOffer(app, id)
        val name = projects.getById(projectId)!!.name

        // A billed hour keeps the project where it is.
        val invoiceId = app.invoiceRepository.saveDraft(
            Invoice(customerId = app.offer(id).customerId, templateId = app.database.invoiceTemplateDao().getDefault()!!.id, status = InvoiceStatus.DRAFT),
            emptyList()
        )
        val entry = TimeEntry(projectId = projectId, date = LocalDate.now(), minutes = 60, invoiceId = invoiceId)
        val entryId = app.database.timeEntryDao().upsert(entry)
        assertNull(app.offerRepository.projectMovingToOrder(id))

        app.database.timeEntryDao().upsert(entry.copy(id = entryId, invoiceId = null))
        assertEquals(name, app.offerRepository.projectMovingToOrder(id))
        val orderId = app.offerRepository.convertToOrder(id)
        assertEquals(orderId, projects.getById(projectId)!!.orderId)
        assertEquals(id, projects.getById(projectId)!!.offerId)
    }
}
