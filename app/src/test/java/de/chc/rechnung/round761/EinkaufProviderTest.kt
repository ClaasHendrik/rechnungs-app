/* 761: Kontor's answers to the Einkauf app, through the contract's JSON exactly as the app sends it. TEST data only. */
package de.chc.rechnung.round761

import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Product
import de.chc.rechnung.verbund.KontorEinkaufHandlers as H
import de.chc.verbund.KontorEinkaufContract as C
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

@RunWith(AndroidJUnit4::class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class EinkaufProviderTest {
    private fun call(method: String, arg: String? = null, extras: android.os.Bundle? = null) = C.json(H.call(app, method, arg, extras))

    @Test fun fullRoundTrip() {
        // A customer who also supplies shows up under customersOnly, then becomes BEIDES.
        val kunde = runBlocking { app.database.customerDao().upsert(Customer(customerNumber = "17611", name = "TEST Hof Weber", street = "", postalCode = "", city = "")) }
        assertTrue(C.suppliers(call(C.CUSTOMERS_ONLY)).any { it.id == kunde })
        val weber = C.answer(call(C.SAVE_SUPPLIER, C.supplierJson(C.suppliers(call(C.CUSTOMERS_ONLY)).first { it.id == kunde }.copy(role = "BEIDES"))), C::supplier)
        assertEquals("BEIDES", weber.value!!.role)

        // New supplier with details; Kontor gives the number.
        val neu = C.answer(call(C.SAVE_SUPPLIER, C.supplierJson(C.Supplier(0, name = "TEST Sägewerk Kern", city = "Elmstein",
            details = C.SupplierDetails(ourCustomerNumber = "K-77", minOrderNet = "150", deliveryDays = 3, contactPerson = "TEST Frau Kern", deliveryTerms = "frei Haus ab 500 €")))), C::supplier).value!!
        assertEquals("LIEFERANT", neu.role); assertTrue(neu.number.isNotBlank()); assertEquals("150.00", neu.details!!.minOrderNet)
        assertEquals("TEST Frau Kern", neu.details!!.contactPerson); assertEquals("frei Haus ab 500 €", neu.details!!.deliveryTerms)
        assertEquals(setOf(kunde, neu.id), C.suppliers(call(C.SUPPLIERS)).map { it.id }.filter { it == kunde || it == neu.id }.toSet())
        assertEquals("Bitte geben Sie einen Namen ein.", C.answer(call(C.SAVE_SUPPLIER, C.supplierJson(C.Supplier(0, name = " "))), C::supplier).error)

        // Article bought only; a sold article stays sellable (EINKAUF → BEIDES).
        val oel = C.answer(call(C.SAVE_ARTICLE, C.articleUseJson(C.ArticleUse(0, "TEST Kettenöl", "Liter", "STANDARD"))), C::article).value!!
        assertEquals("EINKAUF", oel.use)
        val ofen = runBlocking { app.database.productDao().upsert(Product(name = "TEST Kaminholz", unit = "Ster", defaultUnitPriceNet = 90.0)) }
        assertEquals("BEIDES", C.answer(call(C.SAVE_ARTICLE, C.articleUseJson(C.ArticleUse(ofen, "TEST Kaminholz", "Ster", "REDUCED"))), C::article).value!!.use)
        assertTrue(C.articles(call(C.ARTICLES)).none { it.id == -1L })
        assertTrue(C.articles(call(C.ARTICLES)).any { it.id == oel.id })

        // Sources: preferred one sets the purchase price; a customer-only contact is refused as supplier.
        C.answer(call(C.SAVE_SOURCE, C.sourceJson(C.Source(0, oel.id, neu.id, purchasePriceNet = "4.50", preferred = true))), C::source).value!!
        val cheap = C.answer(call(C.SAVE_SOURCE, C.sourceJson(C.Source(0, oel.id, kunde, purchasePriceNet = "3.90", preferred = true))), C::source).value!!
        val art = C.articles(call(C.ARTICLES)).first { it.id == oel.id }
        assertEquals("3.90", art.purchasePriceNet); assertEquals(1, art.sources.count { it.preferred }); assertEquals(cheap.id, art.sources.first().id)
        assertEquals(cheap.id, C.deleted(C.answer(call(C.DELETE_SOURCE, cheap.id.toString())) { it }.value))

        // Lead time round trip; "last paid" cannot be set by the app.
        val buche = C.answer(call(C.SAVE_ARTICLE, C.articleUseJson(C.ArticleUse(0, "TEST Buche Rundholz", "Festmeter", "REDUCED"))), C::article).value!!
        val bucheSrc = C.answer(call(C.SAVE_SOURCE, C.sourceJson(C.Source(0, buche.id, neu.id, supplierItemNumber = "Rundholz 1 m", purchasePriceNet = "32",
            leadTimeDays = 5, lastPaidNet = "1.00"))), C::source).value!!
        assertEquals(5, bucheSrc.leadTimeDays); assertNull(bucheSrc.lastPaidNet)

        // Orders: number from Kontor, receipt, cancel and back.
        val preview = C.nextNumber(call(C.NEXT_ORDER_NUMBER, "2026"))!!
        val o = C.answer(call(C.SAVE_ORDER, C.orderJson(C.Order(0, supplierId = neu.id, orderDate = "2026-12-19", lines = listOf(
            C.OrderLine(position = 0, productId = oel.id, description = "TEST Kettenöl", quantity = "20", unit = "Liter", unitPriceNet = "4.50", taxRate = "STANDARD"),
            C.OrderLine(position = 1, description = "TEST Rundholz Fichte", quantity = "12", unit = "Festmeter", unitPriceNet = "70", taxRate = "REDUCED"),
            C.OrderLine(position = 2, productId = buche.id, description = "TEST Buche", quantity = "10", unit = "Festmeter", unitPriceNet = "32", taxRate = "REDUCED", supplierItemNumber = "Rundholz 1 m"))))), C::order).value!!
        assertEquals(preview.number, o.number); assertEquals(3, o.lines.size); assertEquals("Rundholz 1 m", o.lines[2].supplierItemNumber)
        val part = C.answer(call(C.RECEIVE, C.receiptJson(C.Receipt(o.id, mapOf(o.lines[0].id to "20")))), C::order).value!!
        assertEquals("TEILWEISE_GELIEFERT", part.status)
        assertEquals("STORNIERT", C.answer(call(C.SET_ORDER_STATUS, C.statusChangeJson(C.StatusChange(o.id, "STORNIERT"))), C::order).value!!.status)
        assertEquals("Eine stornierte Bestellung lässt sich nicht mehr ändern.", C.answer(call(C.SAVE_ORDER, C.orderJson(part)), C::order).error)
        assertEquals("TEILWEISE_GELIEFERT", C.answer(call(C.SET_ORDER_STATUS, C.statusChangeJson(C.StatusChange(o.id, "BESTELLT"))), C::order).value!!.status)
        assertEquals(o.number, C.order(call(C.ORDERS, o.id.toString()))!!.number)
        // The order as PDF in Kontor's document look: the page draws, the file travels (stand-in bytes – no PdfDocument here).
        val data = runBlocking { de.chc.rechnung.print.PurchaseOrderPdfRenderer.load(app, o.id) }!!
        assertEquals(3, data.lineItems.size); assertEquals("Art.-Nr. Rundholz 1 m – TEST Buche", data.lineItems[2].description)
        assertEquals(1, de.chc.rechnung.print.PurchaseOrderPdfRenderer.pageCount(data))
        val bmp = android.graphics.Bitmap.createBitmap(1190, 1684, android.graphics.Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.WHITE) }
        val canvas = android.graphics.Canvas(bmp).apply { scale(2f, 2f) }
        de.chc.rechnung.print.PurchaseOrderPdfRenderer.drawPage(canvas, data)
        File("build/guide-shots").apply { mkdirs() }.resolve("einkauf-bestellung.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        H.pdfBytes = { "%PDF-TEST ${it.number}".toByteArray() }
        val pdf = H.call(app, C.ORDER_PDF, o.id.toString(), null)!!
        assertEquals("Bestellung-${o.number}.pdf", pdf.getString(C.EXTRA_FILE_NAME))
        @Suppress("DEPRECATION") val bytes = ParcelFileDescriptor.AutoCloseInputStream(pdf.getParcelable<ParcelFileDescriptor>(C.EXTRA_FILE)!!).use { it.readBytes() }
        assertEquals("%PDF-TEST ${o.number}", String(bytes))
        assertEquals(H.ORDER_MISSING, C.answer(call(C.ORDER_PDF, "999999"), C::order).error)
        assertEquals("Die Menge muss größer als 0 sein („TEST x“).", C.answer(call(C.SAVE_ORDER, C.orderJson(C.Order(0, supplierId = neu.id, orderDate = "2026-12-19",
            lines = listOf(C.OrderLine(position = 0, description = "TEST x", quantity = "0", unit = "Stück", unitPriceNet = "1", taxRate = "STANDARD"))))), C::order).error)

        // A file opened in the Einkauf app lands in Kontor's inbox; then assign and split.
        val f = File(app.cacheDir, "einkauf-test.xml").apply { writeBytes(EinkaufProviderTest::class.java.classLoader!!.getResourceAsStream("einvoice/ubl-xrechnung-sample.xml")!!.readBytes()) }
        val extras = android.os.Bundle().apply {
            putParcelable(C.EXTRA_FILE, ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)); putString(C.EXTRA_FILE_NAME, "einkauf-test.xml")
        }
        val invA = C.answer(call(C.ADD_RECEIVED_FILE, null, extras), C::receivedInvoice)
        assertEquals(null, invA.error)
        val inv = invA.value!!
        assertTrue("lines from the file", inv.lines.isNotEmpty())
        val again = android.os.Bundle().apply { putParcelable(C.EXTRA_FILE, ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)) }
        assertEquals("Diese Rechnung ist schon gespeichert.", C.answer(call(C.ADD_RECEIVED_FILE, null, again), C::receivedInvoice).error)
        assertEquals(o.id, C.answer(call(C.ASSIGN_INVOICE, C.assignmentJson(C.Assignment(inv.id, o.id))), C::receivedInvoice).value!!.purchaseOrderId)
        // C3: the invoice line with the supplier's article number gives the price actually paid.
        val paid = C.articles(call(C.ARTICLES)).first { it.id == buche.id }.sources.first()
        assertEquals("30.00", paid.lastPaidNet); assertEquals("2026-11-20", paid.lastPaidDate)
        val split = C.answer(call(C.SAVE_SPLITS, C.splitsJson(C.Splits(inv.id, listOf(C.Split(0, "WARE", o.id), C.Split(1, "BETRIEBSAUSGABE"))))), C::receivedInvoice).value!!
        assertEquals(listOf("WARE", "BETRIEBSAUSGABE"), split.splits.map { it.kind })
        assertEquals("Eine Position ist doppelt zugeordnet.", C.answer(call(C.SAVE_SPLITS, C.splitsJson(C.Splits(inv.id, listOf(C.Split(0, "WARE"), C.Split(0, "WARE"))))), C::receivedInvoice).error)
        assertNull(C.answer(call(C.ASSIGN_INVOICE, C.assignmentJson(C.Assignment(inv.id, null))), C::receivedInvoice).value!!.purchaseOrderId)
        assertNotNull(C.receivedInvoices(call(C.RECEIVED_INVOICES)).firstOrNull { it.id == inv.id })

        // Broken or unknown input never throws.
        assertEquals(H.INCOMPLETE, C.answer(call(C.SAVE_ORDER, "{kaputt"), C::order).error)
        assertNull(H.call(app, "einkauf.unbekannt", null, null))
    }
}
