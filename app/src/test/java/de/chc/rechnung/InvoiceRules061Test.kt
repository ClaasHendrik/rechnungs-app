/* One test per class: the app keeps database and settings store per process (forkEvery = 1 gives each class a fresh one). */
package de.chc.rechnung

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class StornoInvoiceTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val year = LocalDate.now().year

    @Test fun stornoInvoiceGetsOwnNumberAndCancelsTheOriginal() = runBlocking {
        GuideSeed.base(app)
        val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val id = GuideSeed.draft(app, customerId, qty = 2.0)
        val original = app.invoiceRepository.finalize(id)
        assertEquals("10007", original.customerNumber)

        val stornoId = app.invoiceRepository.cancelWithStornoInvoice(id)
        val storno = app.invoiceRepository.getInvoiceWithLineItems(stornoId)!!
        assertEquals("$year-002", storno.invoice.invoiceNumber)
        assertEquals(id, storno.invoice.cancelsInvoiceId)
        assertEquals(InvoiceStatus.CANCELLED, storno.invoice.status)
        assertEquals(-2.0, storno.lineItems.single().quantity, 0.0)
        assertEquals(InvoiceStatus.CANCELLED, app.database.invoiceDao().getById(id)!!.status)
        assertEquals(stornoId, app.database.invoiceDao().getStornoFor(id)!!.id)

        // Together they add up to zero.
        val data = de.chc.rechnung.print.InvoiceRenderDataLoader.load(app, stornoId)!!.second
        assertEquals("$year-001", data.stornoOfNumber)
        assertEquals("Stornorechnung_$year-002", data.fileBaseName)
        val total = de.chc.rechnung.domain.TaxCalculator.calculateInvoiceTotals(data.lineItems, data.kleinunternehmer, data.discountPercent).grossTotal
        assertEquals(-220.0, total.toDouble(), 0.001)

        val draftId = GuideSeed.draft(app, customerId, qty = 1.0)
        val draftData = de.chc.rechnung.print.InvoiceRenderDataLoader.load(app, draftId)!!.second
        assertTrue(draftData.isDraft)
        assertTrue(draftData.fileBaseName.startsWith("Entwurf_TEST_Maria_Beispiel_"))
    }
}

@RunWith(AndroidJUnit4::class)
class NumberSeriesTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val year = LocalDate.now().year

    @Test fun secondDeviceUsesItsOwnSeries() = runBlocking {
        GuideSeed.base(app)
        app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(numberSeriesCode = "B"))
        val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val a = app.invoiceRepository.finalize(GuideSeed.draft(app, customerId))
        val b = app.invoiceRepository.finalize(GuideSeed.draft(app, customerId))
        assertEquals("$year-B-001", a.invoiceNumber)
        assertEquals("$year-B-002", b.invoiceNumber)
        // The main series is unaffected.
        app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(numberSeriesCode = ""))
        app.settingsRepository.resetCounter()
        assertEquals("$year-001", app.invoiceRepository.previewNextNumber())
    }
}

@RunWith(AndroidJUnit4::class)
class CustomerNumberRequiredTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val year = LocalDate.now().year

    @Test(expected = IllegalStateException::class)
    fun finalizingWithoutCustomerNumberIsRefused(): Unit = runBlocking {
        GuideSeed.base(app)
        val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA.copy(customerNumber = null))
        app.invoiceRepository.finalize(GuideSeed.draft(app, customerId))
    }
}

@RunWith(AndroidJUnit4::class)
class PracticeDataTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val year = LocalDate.now().year

    @Test fun practiceDataDeletesInvoicesAndTestCustomersOnly() = runBlocking {
        GuideSeed.base(app)
        val maria = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val id = GuideSeed.draft(app, maria)
        app.invoiceRepository.finalize(id)
        app.invoiceRepository.addPayment(id, 100.0, LocalDate.now(), "bar")
        GuideSeed.draft(app, maria)
        val before = app.database.customerDao().getAll().size

        val result = de.chc.rechnung.domain.PracticeData.delete(app)
        assertTrue(result.toString(), result is de.chc.rechnung.domain.PracticeData.Result.Deleted)
        assertEquals(0, app.database.invoiceDao().getAll().size)
        assertEquals(before - 1, app.database.customerDao().getAll().size)
        assertEquals("$year-001", app.invoiceRepository.previewNextNumber())
    }
}

/** H2 (pre-launch audit): immutability is enforced against the stored row, not the status on whatever object a caller passes in. */
@RunWith(AndroidJUnit4::class)
class FinalizedInvoiceCannotBeOverwrittenOrDeletedTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun savingOrDeletingAFinalizedInvoiceAsADraftIsRefused() = runBlocking {
        GuideSeed.base(app)
        val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val id = GuideSeed.draft(app, customerId)
        val finalized = app.invoiceRepository.finalize(id)
        assertEquals(InvoiceStatus.FINALIZED, finalized.status)

        // A caller claiming status = DRAFT (e.g. a stale in-memory copy) must not succeed either way.
        val forgedDraft = finalized.copy(status = InvoiceStatus.DRAFT, notes = "tampered")
        assertTrue(runCatching { app.invoiceRepository.saveDraft(forgedDraft, emptyList()) }.isFailure)
        assertTrue(runCatching { app.invoiceRepository.deleteDraft(forgedDraft) }.isFailure)

        val stillThere = app.database.invoiceDao().getById(id)!!
        assertEquals(InvoiceStatus.FINALIZED, stillThere.status)
        assertEquals("", stillThere.notes)
    }
}

/** M3 (pre-launch audit): § 14 Abs. 4 UStG mandatory fields are checked at finalize. */
@RunWith(AndroidJUnit4::class)
class FinalizeRefusesWithoutMandatoryFieldsTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun missingCustomerAddressRefusesFinalize() = runBlocking {
        GuideSeed.base(app)
        val incomplete = de.chc.rechnung.data.Customer(customerNumber = "10008", name = "TEST Ohne Adresse")
        app.database.customerDao().upsert(incomplete)
        val customerId = app.database.customerDao().getByNumber("10008")!!.id
        val id = GuideSeed.draft(app, customerId)

        val error = runCatching { app.invoiceRepository.finalize(id) }.exceptionOrNull()
        assertTrue(error is IllegalStateException)
        assertTrue(error!!.message!!.contains("Anschrift des Kunden"))
        assertEquals(InvoiceStatus.DRAFT, app.database.invoiceDao().getById(id)!!.status)
    }
}

/** H1 (pre-launch audit): a finalized invoice re-renders from its own snapshot, unaffected by later changes to the customer record or business settings. */
@RunWith(AndroidJUnit4::class)
class FinalizedInvoiceReprintIsUnaffectedByLaterChangesTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun addressAndBusinessSettingsChangesDoNotAlterAnIssuedInvoicesPrintout() = runBlocking {
        GuideSeed.base(app)
        val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val id = GuideSeed.draft(app, customerId)
        app.invoiceRepository.finalize(id)

        // The customer moves, and the business corrects its own tax number - both after the fact.
        val movedCustomer = app.database.customerDao().getById(customerId)!!.copy(city = "Nirgendwo", street = "Neue Straße")
        app.database.customerDao().upsert(movedCustomer)
        val settings = app.settingsRepository.settingsFlow.first()
        app.settingsRepository.save(settings.copy(taxNumber = "99/999/99999-CHANGED"))

        val (_, data) = de.chc.rechnung.print.InvoiceRenderDataLoader.load(app, id)!!
        assertEquals("Elmstein", data.customer.city)
        assertTrue(data.customer.street.isNotBlank() && data.customer.street != "Neue Straße")
        assertNotEquals("99/999/99999-CHANGED", data.business.taxNumber)
    }
}

/** B3 (pre-launch audit): once a real (non-TEST) invoice is finalized, "Übungsdaten löschen" must refuse, permanently. */
@RunWith(AndroidJUnit4::class)
class EchtstartBlocksPracticeDataDeleteTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun finalizingARealInvoiceRefusesPracticeDataDeleteFromThenOn() = runBlocking {
        GuideSeed.base(app)
        // "Mustermann" - the standard German placeholder name, not a real customer - deliberately
        // not TEST-prefixed, since that's exactly the distinction this test exercises.
        val real = de.chc.rechnung.data.Customer(customerNumber = "20001", name = "Mustermann GmbH", street = "Musterweg", houseNumber = "1", postalCode = "12345", city = "Musterstadt")
        app.database.customerDao().upsert(real)
        val realId = app.database.customerDao().getByNumber("20001")!!.id
        app.invoiceRepository.finalize(GuideSeed.draft(app, realId))

        assertTrue(app.settingsRepository.isMarked(de.chc.rechnung.domain.PracticeData.ECHTSTART_FLAG))

        val maria = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        GuideSeed.draft(app, maria)
        val result = de.chc.rechnung.domain.PracticeData.delete(app)
        assertTrue(result.toString(), result is de.chc.rechnung.domain.PracticeData.Result.Refused)
        // Nothing was touched: both invoices (real and TEST) are still there.
        assertEquals(2, app.database.invoiceDao().getAll().size)
    }
}

