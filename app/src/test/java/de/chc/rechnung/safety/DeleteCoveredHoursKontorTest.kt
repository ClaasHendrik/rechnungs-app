package de.chc.rechnung.safety

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.Zeiten
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** In Kontor's own database: hours the order covers are deleted, and other hours take their place. TEST data only. */
@RunWith(AndroidJUnit4::class)
class DeleteCoveredHoursKontorTest {
    private val app = ApplicationProvider.getApplicationContext<RechnungApp>()

    @Test fun othersTakeThePlace(): Unit = runBlocking {
        GuideSeed.base(app); val db = app.database
        val customer = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val work = db.productDao().getById(db.productDao().upsert(Product(name = "TEST Montage", unit = "Stunde", defaultUnitPriceNet = 60.0)))!!
        val order = app.orderRepository.save(Order(customerId = customer), listOf(OrderLineItem(orderId = 0, position = 0, description = work.name, quantity = 6.0, unit = "Stunde", unitPriceNet = 60.0, taxRateType = TaxRateType.STANDARD, sourceProductId = work.id)))
        val project = Zeiten.projectFromOrder(app, order)
        val invoice = app.orderRepository.markStages(order, bestaetigtAt = LocalDate.now()).invoiceId!!
        for (day in 3..5) Zeiten.saveEntries(app, TimeEntry(projectId = project, date = LocalDate.of(2026, 12, day), minutes = 240, productId = work.id, activity = work.name, hourlyRateNet = 60.0), listOf("TEST Klaus"))
        suspend fun hours() = db.timeEntryDao().forProject(project).sortedWith(compareBy({ it.date }, { it.id }))
            .groupBy { it.date.dayOfMonth }.map { (d, l) -> "$d: ${l.filter { it.invoiceId == invoice }.sumOf { it.minutes }} + ${l.filter { it.invoiceId == null }.sumOf { it.minutes }}" }
        assertEquals("with the order + open", listOf("3: 240 + 0", "4: 120 + 120", "5: 0 + 240"), hours())
        suspend fun first() = db.timeEntryDao().forProject(project).filter { it.invoiceId == invoice }.minBy { it.date }
        Zeiten.deleteEntry(app, first().id)
        assertEquals(listOf("4: 240 + 0", "5: 120 + 120"), hours())
        Zeiten.deleteEntry(app, db.timeEntryDao().forProject(project).first { it.invoiceId == null }.id)
        assertEquals("an open one changes nothing else", listOf("4: 240 + 0", "5: 120 + 0"), hours())
    }
}
