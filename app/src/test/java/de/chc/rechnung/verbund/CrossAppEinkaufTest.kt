package de.chc.rechnung.verbund

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.einkauf.KontorEinkaufSource
import de.chc.einkauf.KontorState
import de.chc.einkauf.kontorState
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.backup.BackupService
import de.chc.verbund.Verbund
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import java.time.LocalDate
import de.chc.verbund.KontorEinkaufContract as C
import de.chc.verbund.KontorLagerContract as L

/**
 * Cross-app, end to end (S, M #34): the Einkauf & Lager app's REAL client ([KontorEinkaufSource], compiled in from
 * einkauf/ by app/build.gradle.kts) against Kontor's REAL provider, over the ContentResolver – the path the two apps
 * take on a phone, minus the second process. Each app's own tests use a stand-in for the other side; this one doesn't.
 * TEST data only.
 */
@RunWith(AndroidJUnit4::class)
class CrossAppEinkaufTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private fun kontorUp() = Robolectric.setupContentProvider(KontorVerbundProvider::class.java, Verbund.authority(app.packageName))

    /** Robolectric's package is unsigned; on a phone all Kontor apps carry Claas's one key (M #37). Same test key here. */
    @Before fun signedWithOneKey() {
        @Suppress("DEPRECATION")
        org.robolectric.Shadows.shadowOf(app.packageManager).getInternalMutablePackageInfo(app.packageName).signatures =
            arrayOf(android.content.pm.Signature("00ff00ff"))
    }

    @Test fun supplierArticleOrderStockReorderPdfAndBackup() = runBlocking {
        kontorUp()
        assertEquals(KontorState.CONNECTED, kontorState(app))
        val src = KontorEinkaufSource(app)

        // 1. Supplier, bought-only article, source sold in packs (Kanister à 5 Liter) – as the screens do it.
        val sup = src.saveSupplier(C.Supplier(0, "", "TEST Forstbedarf", city = "TEST-Stadt", role = "LIEFERANT",
            details = C.SupplierDetails(contactPerson = "TEST Frau Ast", deliveryDays = 2))).value!!
        assertTrue(src.suppliers()!!.any { it.id == sup.id && it.name == "TEST Forstbedarf" })
        val oel = src.saveArticle(C.ArticleUse(0, "TEST Kettenöl", unit = "Liter", taxRate = "STANDARD", use = "EINKAUF")).value!!
        src.saveSource(C.Source(0, oel.id, sup.id, "KO-5", "19.50", "Kanister", "5", preferred = true)).let { assertTrue(it.error, it.ok) }
        assertEquals("19.50", src.articles()!!.first { it.id == oel.id }.purchasePriceNet)

        // 2. Keep stock, minimum 20 Liter → below, reorder: 20 Liter missing = 4 Kanister from the preferred source.
        val tracked = src.setTracked(L.Tracking(oel.id, true, "20")).value!!
        assertTrue(tracked.tracked); assertTrue(tracked.below)
        val r = src.reorderSuggestion()!!.single { it.productId == oel.id }
        assertEquals("20", r.missing); assertEquals("4", r.packs); assertEquals("Kanister", r.packUnit); assertEquals(sup.id, r.supplierId)

        // 3. The order exactly as the app's „Nachbestellen“ prefills it: 4 Kanister à 19,50 €.
        val number = src.nextOrderNumber()!!.number
        val order = src.saveOrder(C.Order(0, "", sup.id, LocalDate.now().toString(), null, lines = listOf(
            C.OrderLine(0, 0, oel.id, "TEST Kettenöl", "4", "Kanister", "19.50", "STANDARD", supplierItemNumber = "KO-5")))).value!!
        assertEquals(number, order.number)
        assertEquals("BESTELLT", order.status)

        // 4. „Ware ist da“ for all 4 Kanister → delivered; stock in the ARTICLE's unit: 4 × 5 = 20 Liter.
        val got = src.receive(C.Receipt(order.id, mapOf(order.lines.single().id to "4"))).value!!
        assertEquals("GELIEFERT", got.status)
        val afterReceipt = src.stock()!!.single { it.productId == oel.id }
        assertEquals("Wareneingang von 4 Kanister à 5 Liter", "20", afterReceipt.quantity)
        assertFalse(afterReceipt.below)
        val mv = src.movements(oel.id)!!.first()
        assertEquals("WARENEINGANG", mv.kind); assertEquals("Bestellung $number", mv.documentLabel)

        // 5. Kontor's own delivery to a customer lowers it (Kontor books, the app only reads).
        val kunde = app.database.customerDao().upsert(Customer(name = "TEST Kunde Holzbau"))
        app.orderRepository.save(Order(customerId = kunde, orderDate = LocalDate.now(), geliefertAt = LocalDate.now()),
            listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Kettenöl", quantity = 3.0, unit = "Liter",
                unitPriceNet = 6.0, taxRateType = TaxRateType.STANDARD, sourceProductId = oel.id)))
        assertEquals("17", src.stock()!!.single { it.productId == oel.id }.quantity)

        // 6. Correction: Kontor wants a reason (the app prefills „Gezählt“); then the counted quantity is the stock.
        assertFalse(src.correct(L.Correction(oel.id, "16")).ok)
        assertEquals("16", src.correct(L.Correction(oel.id, "16", "Gezählt")).value!!.quantity)
        assertEquals("KORREKTUR", src.movements(oel.id)!!.first().kind)

        // 7. The order PDF reaches the app as a file (Kontor loads the order and hands the file over read-only; only the
        //    drawing is a stand-in – Robolectric has no PdfDocument).
        val drawn = KontorEinkaufHandlers.pdfBytes
        KontorEinkaufHandlers.pdfBytes = { d -> "%PDF-1.4 TEST ${d.fileName}".toByteArray() }
        try {
            val pdfAnswer = src.orderPdf(order.id)
            assertTrue("orderPdf: ${pdfAnswer.error}", pdfAnswer.ok)
            val pdf = pdfAnswer.value!!
            assertTrue(pdf.name, pdf.name.endsWith(".pdf") && pdf.name.contains(number))
            assertEquals("%PDF-1.4 TEST ${pdf.name}", pdf.readText())
        } finally { KontorEinkaufHandlers.pdfBytes = drawn }
        assertNotNull("unknown order → calm error", src.orderPdf(999_999).error)

        // 8. Backup and restore (Gesamtsicherung): Einkauf & Lager data come back, the app reads the same again.
        val backup = BackupService.collect(app)
        src.correct(L.Correction(oel.id, "1", "TEST nach der Sicherung"))
        BackupService.restore(app, backup)
        kontorUp()
        assertEquals("16", src.stock()!!.single { it.productId == oel.id }.quantity)
        assertTrue(src.orders()!!.any { it.number == number && it.status == "GELIEFERT" })
        assertTrue(src.suppliers()!!.any { it.name == "TEST Forstbedarf" })
    }

    /** Kontor present but signed with another key (e.g. a test build next to a real one): the app reads nothing, writes nothing. */
    @Test fun kontorWithAnotherKeyAnswersNothing() = runBlocking {
        kontorUp()
        val other = object : android.content.ContextWrapper(app) { override fun getPackageName() = "de.chc.einkauf" }
        assertEquals(KontorState.OTHER_KEY, kontorState(other))
        val src = KontorEinkaufSource(other)
        assertNull(src.suppliers()); assertNull(src.stock()); assertNull(src.reorderSuggestion())
        assertEquals(C.NO_ANSWER, src.saveSupplier(C.Supplier(0, "", "TEST Niemand")).error)
        assertEquals(C.NO_ANSWER, src.orderPdf(1).error)
        assertTrue(app.database.customerDao().getAll().none { it.name == "TEST Niemand" })
    }

    /** Kontor not installed: the app reads nothing, writes nothing, never crashes (the screens show „Kontor installieren“). */
    @Test fun kontorMissing() = runBlocking {
        val einkauf = object : android.content.ContextWrapper(app) { override fun getPackageName() = "de.chc.einkauf" }
        org.robolectric.Shadows.shadowOf(app.packageManager).removePackage(app.packageName)
        assertEquals(KontorState.MISSING, kontorState(einkauf))
        val src = KontorEinkaufSource(einkauf)
        assertNull(src.suppliers()); assertNull(src.orders()); assertNull(src.stock(all = true))
        assertEquals(C.NO_ANSWER, src.saveOrder(C.Order(0, "", 1, LocalDate.now().toString(), null)).error)
        assertEquals(C.NO_ANSWER, src.setTracked(L.Tracking(1, true, "5")).error)
    }
}
