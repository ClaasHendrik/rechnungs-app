/* One test per class: the app keeps database and settings store per process (forkEvery = 1 gives each class a fresh one). */
package de.chc.rechnung

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.PaymentTerms
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.CatalogCategories
import de.chc.rechnung.domain.Lieferzonen
import de.chc.rechnung.domain.PracticeData
import de.chc.rechnung.domain.PriceMatrix
import de.chc.rechnung.domain.PriceMatrixGroups
import de.chc.rechnung.domain.SampleData
import de.chc.rechnung.domain.TaxCalculator
import de.chc.rechnung.guide.GuideSeed
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.math.BigDecimal
import java.time.LocalDate

/** "Bar bei Lieferung": finalize records the full payment and makes the invoice due on its date. */
@RunWith(AndroidJUnit4::class)
class CashOnDeliveryTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun finalizeRecordsCashPayment() = runBlocking {
        GuideSeed.base(app)
        val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val id = GuideSeed.draft(app, customerId, qty = 2.0)
        val draft = app.database.invoiceDao().getById(id)!!
        app.database.invoiceDao().upsert(draft.copy(paymentTerms = PaymentTerms.CASH_ON_DELIVERY, firstDueDate = draft.invoiceDate.plusDays(14)))
        val today = LocalDate.now()
        val done = app.invoiceRepository.finalize(id, today)
        assertEquals(today, done.firstDueDate)
        val payments = app.database.paymentDao().getForInvoice(id)
        assertEquals(1, payments.size)
        assertEquals(220.0, payments.single().amount, 0.001)
    }
}

/** Gross entry keeps 4 decimals so 3 × 10,00 € brutto stays 30,00 €. */
@RunWith(AndroidJUnit4::class)
class GrossEntryRoundingTest {
    @Test fun threeTimesTenGrossIsThirty() {
        val unitNet = TaxCalculator.unitNetFromGross(BigDecimal("10.00"), TaxRateType.STANDARD, false)
        val line = de.chc.rechnung.data.InvoiceLineItem(invoiceId = 0, position = 0, description = "x", quantity = 3.0, unit = "Stück", unitPriceNet = unitNet.toDouble(), taxRateType = TaxRateType.STANDARD)
        val totals = TaxCalculator.calculateInvoiceTotals(listOf(line), kleinunternehmer = false)
        assertEquals(0, BigDecimal("30.00").compareTo(totals.grossTotal))
    }
}

/** The one-time Lieferzonen conversion: Lieferart axis removed, pickup prices kept, zone products added. */
@RunWith(AndroidJUnit4::class)
class LieferzonenMigrationTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun convertsThreeAxisMatrix() = runBlocking {
        GuideSeed.base(app) // 3-axis Brennholz matrix with prices (Buche ofenfertig Abholung = 110 €)
        val db = app.database
        val before = db.productDao().observeAll().first().size
        Lieferzonen.migrate(db)
        val group = db.priceMatrixGroupDao().getAll().single()
        assertNull(group.axis2CategoryId)
        val delivery = CatalogCategories.find(db.attributeCategoryDao().getAll(), CatalogCategories.DELIVERY_OPTION)!!
        assertFalse(group.axis0CategoryId == delivery.id || group.axis1CategoryId == delivery.id)
        val products = db.productDao().observeAll().first()
        assertTrue(products.none { it.name.endsWith("Abholung") || it.name.endsWith("· Lieferung") })
        val buche = products.single { it.name.startsWith("Buche · ofenfertig") }
        assertEquals(110.0, buche.defaultUnitPriceNet, 0.001)
        Lieferzonen.ZONES.forEach { z -> assertEquals(1, products.count { it.name == z }) }
        // A sync afterwards creates nothing new (no duplicate cells).
        val result = PriceMatrix.sync(db, group)
        assertEquals(0, result.created)
        assertEquals(before / 2 + Lieferzonen.ZONES.size, db.productDao().observeAll().first().size)
        // Running it twice adds no second set of zone products.
        Lieferzonen.migrate(db)
        Lieferzonen.ZONES.forEach { z -> assertEquals(1, db.productDao().observeAll().first().count { it.name == z }) }
    }
}

/** Sample data on a fresh install, removable via "Übungsdaten löschen". */
@RunWith(AndroidJUnit4::class)
class SampleDataTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun loadAndRemove() = runBlocking {
        app.settingsRepository.markOnce("presetCustomersLoaded_v1")
        de.chc.rechnung.domain.DefaultTemplates.ensure(app)
        assertTrue(SampleData.canOffer(app))
        SampleData.load(app)
        assertEquals(3, app.database.customerDao().getAll().size)
        assertEquals(2, app.database.invoiceDao().getAll().size)
        assertFalse(SampleData.canOffer(app))
        PracticeData.delete(app)
        assertEquals(0, app.database.customerDao().getAll().size)
        assertEquals(0, app.database.invoiceDao().getAll().size)
    }
}

/** A normal backup passes the new completeness check; a broken one does not. */
@RunWith(AndroidJUnit4::class)
class BackupVerifyTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun verifyCatchesEmptyDatabase() = runBlocking {
        GuideSeed.base(app)
        val svc = de.chc.rechnung.domain.backup.BackupService
        val contents = svc.collect(app)
        val f = java.io.File(app.cacheDir, "verify.rabk")
        val written = de.chc.rechnung.domain.backup.BackupArchive.writeFile(contents, f, "geheimes-passwort")
        assertNull(svc.verify(contents, f, "geheimes-passwort", written))
        val empty = de.chc.rechnung.domain.backup.BackupContents(contents.manifest, ByteArray(0), contents.settingsJson, contents.files, contents.readableJson)
        assertTrue(svc.verify(empty, f, null, de.chc.rechnung.domain.backup.BackupArchive.writeFile(empty, f, null)) != null)
    }
}
