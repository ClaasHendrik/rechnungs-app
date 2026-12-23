package de.chc.rechnung.guide

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.zeiten.OfferAwareProjectDao
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.Zeiten
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Hours of an offer that became an order are billed once. One test per class, each class has its own database. */
private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

private suspend fun hoursOffer(): Long {
    GuideSeed.base(app)
    val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
    val id = app.offerRepository.saveDraft(app.offerRepository.newDraft(c),
        listOf(OfferLineItem(offerId = 0, position = 0, description = "TEST Arbeit", quantity = 2.0, unit = "Stunde", unitPriceNet = 50.0, taxRateType = TaxRateType.STANDARD)))
    app.offerRepository.finalize(id)
    return id
}
private suspend fun twoHours(project: Long) = app.database.timeEntryDao().upsert(TimeEntry(projectId = project, date = LocalDate.now(), minutes = 120, hourlyRateNet = 50.0))
private suspend fun billedHours(): Double = app.database.invoiceDao().observeAll().first().filter { it.status != InvoiceStatus.CANCELLED }
    .sumOf { app.invoiceRepository.getInvoiceWithLineItems(it.id)!!.lineItems.filter { l -> Zeiten.isHourUnit(l.unit) }.sumOf { l -> l.quantity } }
private suspend fun tryBill(project: Long) = runCatching { Zeiten.createInvoice(app, project, Zeiten.InvoiceMode.GROUPED) }

@RunWith(AndroidJUnit4::class)
class LateProjectBilledOnceTest {
    @Test fun twoHoursAreBilledOnce(): Unit = runBlocking {
        val o = hoursOffer()
        app.orderRepository.markStages(app.offerRepository.convertToOrder(o), bestaetigtAt = LocalDate.now())
        val p = Zeiten.projectFromOffer(app, o); twoHours(p); tryBill(p)
        assertEquals(2.0, billedHours(), 0.0)
    }
}

@RunWith(AndroidJUnit4::class)
class BilledFirstIsToldTest {
    @Test fun theUserIsToldOrTheHoursAreBilledOnce(): Unit = runBlocking {
        val o = hoursOffer(); val p = Zeiten.projectFromOffer(app, o); twoHours(p); tryBill(p)
        assertNotNull(app.offerRepository.projectWithBilledHours(o))
    }
}

@RunWith(AndroidJUnit4::class)
class CancelledCopyBilledOnceTest {
    @Test fun twoHoursAreBilledOnce(): Unit = runBlocking {
        val o = hoursOffer(); val p = Zeiten.projectFromOffer(app, o); twoHours(p)
        val order = app.offerRepository.convertToOrder(o)
        app.orderRepository.markStages(order, bestaetigtAt = LocalDate.now())
        app.orderRepository.markStages(app.orderRepository.cancelAndCopy(order).newOrderId, bestaetigtAt = LocalDate.now())
        tryBill(p)
        assertEquals(2.0, billedHours(), 0.0)
    }
}

/** What Kontor answers the Zeiten app, which does not know which order an offer became. */
@RunWith(AndroidJUnit4::class)
class ZeitenAppProjectJoinsOrderTest {
    @Test fun aNewProjectNamingTheOfferBelongsToItsOrder(): Unit = runBlocking {
        val o = hoursOffer()
        val order = app.offerRepository.convertToOrder(o)
        val offer = app.database.offerDao().getById(o)!!
        val dao = OfferAwareProjectDao(app.database)
        val id = dao.upsert(Project(name = "TEST Projekt", customerId = offer.customerId, offerId = o))
        assertEquals(order, app.database.projectDao().getById(id)!!.orderId)
        assertEquals(id, dao.forOffer(o)!!.id)
    }
}
