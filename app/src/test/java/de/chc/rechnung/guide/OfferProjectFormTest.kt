package de.chc.rechnung.guide

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.Zeiten
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Saving a project form must not undo what happened to the project's order meanwhile. One test per class. */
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
class FormOpenedBeforeConversionTest {
    @Test fun twoHoursAreBilledOnce(): Unit = runBlocking {
        val o = hoursOffer(); val p = Zeiten.projectFromOffer(app, o); twoHours(p)
        val form = app.database.projectDao().getById(p)!!
        val order = app.offerRepository.convertToOrder(o)
        Zeiten.saveProject(app, form.copy(name = "TEST neuer Name"), opened = form)
        app.orderRepository.markStages(order, bestaetigtAt = LocalDate.now()); tryBill(p)
        assertEquals(2.0, billedHours(), 0.0)
    }
}

@RunWith(AndroidJUnit4::class)
class NewProjectForOrderedOfferTest {
    @Test fun twoHoursAreBilledOnce(): Unit = runBlocking {
        val o = hoursOffer(); app.orderRepository.markStages(app.offerRepository.convertToOrder(o), bestaetigtAt = LocalDate.now())
        val c = app.database.offerDao().getById(o)!!.customerId
        val p = Zeiten.saveProject(app, Project(name = "TEST Projekt", customerId = c, offerId = o)); twoHours(p); tryBill(p)
        assertEquals(2.0, billedHours(), 0.0)
    }
}

@RunWith(AndroidJUnit4::class)
class FormOpenedBeforeCancelCopyTest {
    @Test fun twoHoursAreBilledOnce(): Unit = runBlocking {
        val o = hoursOffer(); val p = Zeiten.projectFromOffer(app, o); twoHours(p)
        val order = app.offerRepository.convertToOrder(o); app.orderRepository.markStages(order, bestaetigtAt = LocalDate.now())
        val form = app.database.projectDao().getById(p)!!
        val copy = app.orderRepository.cancelAndCopy(order).newOrderId
        Zeiten.saveProject(app, form.copy(name = "TEST neuer Name"), opened = form)
        app.orderRepository.markStages(copy, bestaetigtAt = LocalDate.now()); tryBill(p)
        assertEquals(2.0, billedHours(), 0.0)
    }
}

@RunWith(AndroidJUnit4::class)
class OfferChosenLaterInFormTest {
    @Test fun twoHoursAreBilledOnce(): Unit = runBlocking {
        val o = hoursOffer(); app.orderRepository.markStages(app.offerRepository.convertToOrder(o), bestaetigtAt = LocalDate.now())
        val c = app.database.offerDao().getById(o)!!.customerId
        val p = Zeiten.saveProject(app, Project(name = "TEST Projekt", customerId = c)); twoHours(p)
        val form = app.database.projectDao().getById(p)!!
        Zeiten.saveProject(app, form.copy(offerId = o), opened = form); tryBill(p)
        assertEquals(2.0, billedHours(), 0.0)
    }
}

@RunWith(AndroidJUnit4::class)
class NoOrderStaysInFormTest {
    @Test fun theChoiceIsKept(): Unit = runBlocking {
        val o = hoursOffer(); val p = Zeiten.projectFromOffer(app, o); app.offerRepository.convertToOrder(o)
        val form = app.database.projectDao().getById(p)!!
        Zeiten.saveProject(app, form.copy(orderId = null), opened = form)
        assertNull(app.database.projectDao().getById(p)!!.orderId)
    }
}
