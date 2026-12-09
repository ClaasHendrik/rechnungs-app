package de.chc.rechnung

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.Offer
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.OfferStatus
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Angebote: numbering, locking, conversion to a draft invoice. One test per
 * class — same reason as in OrderRepositoryTest (process-singleton database,
 * Gradle forks per class, not per method).
 */
private val DAY = LocalDate.of(2027, 1, 5)

private suspend fun seedOffer(app: RechnungApp, customerId: Long, qty: Double = 2.0, notes: String = ""): Long {
    val product = app.database.productDao().observeAll().first().first { it.name.startsWith("Buche · ofenfertig") && it.name.endsWith("Abholung") }
    val offer = Offer(customerId = customerId, offerDate = DAY, validUntil = DAY.plusDays(30), notes = notes)
    val line = OfferLineItem(
        offerId = 0, position = 0, description = product.name, quantity = qty, unit = product.unit,
        unitPriceNet = product.defaultUnitPriceNet, taxRateType = product.defaultTaxRate,
        attributeValuesJson = product.attributeValuesJson, sourceProductId = product.id
    )
    return app.offerRepository.saveDraft(offer, listOf(line))
}

@RunWith(AndroidJUnit4::class)
class OfferFinalizeNumberTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun finalizingAssignsConsecutiveOfferNumbersAndLeavesTheInvoiceSeriesAlone() = runBlocking {
        GuideSeed.base(app)
        val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val a = seedOffer(app, customerId)
        val b = seedOffer(app, customerId)

        assertEquals(OfferStatus.ENTWURF, app.offerRepository.getOfferWithLineItems(a)!!.offer.statusOn(DAY))

        val first = app.offerRepository.finalize(a, today = DAY.plusDays(3))
        val second = app.offerRepository.finalize(b, today = DAY.plusDays(3))
        assertEquals("AN-2027-001", first.offerNumber)
        assertEquals("AN-2027-002", second.offerNumber)
        assertEquals(DAY.plusDays(3), first.offerDate)
        assertEquals(DAY.plusDays(33), first.validUntil) // keeps its 30-day distance
        assertEquals(OfferStatus.OFFEN, first.statusOn(DAY.plusDays(3)))

        assertEquals("2027-001", app.invoiceRepository.previewNextNumber(DAY)) // invoice numbers untouched
    }
}

@RunWith(AndroidJUnit4::class)
class OfferLockedAfterFinalizeTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun aNumberedOfferCannotBeEditedOrDeletedAndAnEmptyOneCannotBeFinalized() = runBlocking<Unit> {
        GuideSeed.base(app)
        val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)

        val empty = app.offerRepository.saveDraft(Offer(customerId = customerId), emptyList())
        assertThrows(IllegalStateException::class.java) { runBlocking { app.offerRepository.finalize(empty, DAY) } }

        val id = seedOffer(app, customerId)
        val finalized = app.offerRepository.finalize(id, DAY)
        assertThrows(IllegalStateException::class.java) { runBlocking { app.offerRepository.saveDraft(finalized.copy(notes = "x"), emptyList()) } }
        assertThrows(IllegalStateException::class.java) { runBlocking { app.offerRepository.deleteDraft(id) } }
    }
}

@RunWith(AndroidJUnit4::class)
class OfferConvertToInvoiceTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun convertingCreatesOneLinkedDraftInvoiceAndMarksTheOfferAccepted() = runBlocking {
        GuideSeed.base(app)
        val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val id = seedOffer(app, customerId, qty = 3.0, notes = "Lieferung frei Haus")
        app.offerRepository.finalize(id, DAY)

        val invoiceId = app.offerRepository.convertToInvoice(id, DAY)
        val invoice = app.invoiceRepository.getInvoiceWithLineItems(invoiceId)!!
        assertEquals(customerId, invoice.invoice.customerId)
        assertEquals(3.0, invoice.lineItems.single().quantity, 0.0)
        assertEquals("Lieferung frei Haus", invoice.invoice.notes)
        assertNull(invoice.invoice.invoiceNumber) // still a draft

        val offer = app.offerRepository.getOfferWithLineItems(id)!!.offer
        assertEquals(invoiceId, offer.invoiceId)
        assertEquals(OfferStatus.ANGENOMMEN, offer.statusOn(DAY))
        assertNotNull(offer.acceptedAt)

        assertEquals(invoiceId, app.offerRepository.convertToInvoice(id, DAY)) // no second invoice
    }
}

@RunWith(AndroidJUnit4::class)
class OfferDecisionRulesTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun draftsAndRejectedOffersCannotBeConvertedAndADecisionCanBeUndone() = runBlocking {
        GuideSeed.base(app)
        val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val id = seedOffer(app, customerId)
        assertThrows(IllegalStateException::class.java) { runBlocking { app.offerRepository.convertToInvoice(id, DAY) } } // draft

        app.offerRepository.finalize(id, DAY)
        val rejected = app.offerRepository.markRejected(id, DAY)
        assertEquals(OfferStatus.ABGELEHNT, rejected.statusOn(DAY))
        assertThrows(IllegalStateException::class.java) { runBlocking { app.offerRepository.convertToInvoice(id, DAY) } }

        val reopened = app.offerRepository.reopen(id)
        assertEquals(OfferStatus.OFFEN, reopened.statusOn(DAY))
        assertTrue(app.offerRepository.convertToInvoice(id, DAY) > 0)
    }
}

@RunWith(AndroidJUnit4::class)
class OfferPracticeDataAndBackupTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun practiceDataRemovesOffersAndTheReadableBackupListsThem() = runBlocking {
        GuideSeed.base(app)
        val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val id = seedOffer(app, customerId, qty = 2.0)
        app.offerRepository.finalize(id, DAY)
        app.offerRepository.convertToInvoice(id, DAY)

        val json = org.json.JSONObject(de.chc.rechnung.domain.BackupManager.buildBackupJson(app))
        val offer = json.getJSONArray("offers").getJSONObject(0)
        assertEquals("AN-2027-001", offer.getString("offerNumber"))
        assertEquals(1, offer.getJSONArray("lineItems").length())

        val before = app.database.customerDao().getAll().size
        val result = de.chc.rechnung.domain.PracticeData.delete(app)
        assertTrue(result.toString(), result is de.chc.rechnung.domain.PracticeData.Result.Deleted)
        assertTrue(app.database.offerDao().getAll().isEmpty())
        assertEquals(before - 1, app.database.customerDao().getAll().size) // the TEST customer no longer blocked by its offer
    }
}

@RunWith(AndroidJUnit4::class)
class OfferDuplicateTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun duplicatingGivesAFreshDraftWithTheSamePositionsAndNoNumberOrDecision() = runBlocking {
        GuideSeed.base(app)
        val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val id = seedOffer(app, customerId, qty = 4.0, notes = "Lieferung frei Haus")
        app.offerRepository.finalize(id, DAY)
        app.offerRepository.markRejected(id, DAY)

        val copyId = app.offerRepository.duplicateAsDraft(id, DAY.plusDays(10))
        val copy = app.offerRepository.getOfferWithLineItems(copyId)!!
        assertTrue(copyId != id)
        assertNull(copy.offer.offerNumber)
        assertNull(copy.offer.rejectedAt)
        assertNull(copy.offer.invoiceId)
        assertEquals(DAY.plusDays(10), copy.offer.offerDate)
        assertEquals(DAY.plusDays(40), copy.offer.validUntil)
        assertEquals(customerId, copy.offer.customerId)
        assertEquals("Lieferung frei Haus", copy.offer.notes)
        assertEquals(4.0, copy.lineItems.single().quantity, 0.0)
        assertEquals("AN-2027-001", app.offerRepository.getOfferWithLineItems(id)!!.offer.offerNumber) // original untouched

        assertEquals("AN-2027-002", app.offerRepository.finalize(copyId, DAY.plusDays(10)).offerNumber)
    }
}

