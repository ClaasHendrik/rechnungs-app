package de.chc.rechnung

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.OrderStatus
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.OrderFromOfferCreator
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
