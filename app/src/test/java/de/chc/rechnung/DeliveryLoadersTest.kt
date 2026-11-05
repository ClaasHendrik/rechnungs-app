package de.chc.rechnung

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.print.DeliveryNoteRenderDataLoader
import de.chc.rechnung.print.DeliveryTourRenderDataLoader
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Loaders behind the Lieferschein and the Tourenliste. One test per class — the database is a
 * process singleton (see OrderRepositoryTest for why).
 */
@RunWith(AndroidJUnit4::class)
class DeliveryLoadersTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    private fun line(description: String, quantity: Double, unit: String) = OrderLineItem(
        orderId = 0, position = 0, description = description, quantity = quantity, unit = unit,
        unitPriceNet = 100.0, taxRateType = TaxRateType.REDUCED
    )

    @Test fun noteNumberComesFromTheOrderIdAndTourKeepsTheGivenOrder() = runBlocking {
        GuideSeed.base(app)
        val maria = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val hof = GuideSeed.addCustomer(app, Customer(customerNumber = "10099", name = "TEST Hof Ellerbrook", street = "Ellerbrook", houseNumber = "1", postalCode = "29997", city = "Waldhausen", phone = "0123 99"))
        val first = app.orderRepository.save(Order(customerId = maria, notes = "Hund im Hof"), listOf(line("Buche, ofenfertig", 3.0, "Ster")))
        val second = app.orderRepository.save(
            Order(customerId = hof, deliveryAddressEnabled = true, deliveryName = "TEST Scheune", deliveryStreet = "Feldweg", deliveryHouseNumber = "4", deliveryPostalCode = "29996", deliveryCity = "Hinterdorf"),
            listOf(line("Buche, ofenfertig", 2.0, "Ster"), line("Anzündholz", 1.0, "Sack"))
        )

        val note = DeliveryNoteRenderDataLoader.load(app, first)!!
        assertEquals("L-" + first.toString().padStart(4, '0'), note.deliveryNoteNumber)
        assertEquals("TEST Maria Beispiel", note.customer.name)
        assertEquals("10007", note.customerNumber)

        // Driving order is exactly the order the ids are passed in, not the creation order.
        val tour = DeliveryTourRenderDataLoader.load(app, listOf(second, first))
        assertEquals(listOf("TEST Hof Ellerbrook", "TEST Maria Beispiel"), tour.stops.map { it.customerName })
        assertEquals(listOf("TEST Scheune", "Feldweg 4", "29996 Hinterdorf"), tour.stops[0].addressLines)
        assertEquals(listOf("Hauptstraße 1", "67471 Elmstein"), tour.stops[1].addressLines)
        assertEquals("Hund im Hof", tour.stops[1].notes)
        assertEquals(listOf(5.0, 1.0), tour.loadSummary.map { it.quantity })
        assertTrue(tour.stops.all { it.deliveryNoteNumber.startsWith("L-") })
    }
}
