/* 733: final invoice layout B, combined deductions, expected service date on partial invoices, setting. TEST data only. */
package de.chc.rechnung.round733

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.BusinessSettings
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceKind
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.AdvanceInvoices
import de.chc.rechnung.domain.IssuedArchive
import de.chc.rechnung.einvoice.EInvoiceExport
import de.chc.rechnung.einvoice.ZugferdXml
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.print.InvoicePdfRenderer
import de.chc.rechnung.print.InvoiceRenderDataLoader
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.math.BigDecimal
import java.time.LocalDate

private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

/** Customer + two issued partial invoices (3.000 and 4.000 net) of one job; returns (customer, first partial id). */
private suspend fun job(ku: Boolean): Pair<Long, Long> {
    IssuedArchive.pdfRenderer = { a, id -> EInvoiceExport.Result(InvoiceRenderDataLoader.load(a, id)!!.second, "%PDF-TEST".toByteArray(), false) }
    GuideSeed.base(app)
    val s = app.settingsRepository
    s.save(s.settingsFlow.first().copy(isKleinunternehmer = ku, vatId = if (ku) "" else "DE123456789"))
    val c = GuideSeed.addCustomer(app, Customer(customerNumber = "10733", name = "TEST Familie Beispiel", street = "Hauptstraße", houseNumber = "1", postalCode = "67471", city = "Elmstein"))
    suspend fun partial(net: Double, group: Long?, day: LocalDate): Long {
        val id = app.invoiceRepository.saveDraft(Invoice(customerId = c, templateId = template().id, invoiceKind = InvoiceKind.PARTIAL, advanceGroupId = group,
            advanceLabel = "TEST Badsanierung Lindenweg 8", performanceDate = LocalDate.of(2027, 4, 1), performanceEndDate = LocalDate.of(2027, 4, 30)), listOf(line("Abschlag", net)))
        return app.invoiceRepository.finalize(id, day).id
    }
    val p1 = partial(3000.0, null, LocalDate.of(2027, 3, 3))
    partial(4000.0, p1, LocalDate.of(2027, 4, 1))
    return c to p1
}

private suspend fun template() = app.database.invoiceTemplateDao().getDefault() ?: app.database.invoiceTemplateDao().observeAll().first().first()

private fun line(d: String, net: Double, qty: Double = 1.0, unit: String = "pauschal") =
    InvoiceLineItem(invoiceId = 0, position = 0, description = d, quantity = qty, unit = unit, unitPriceNet = net, taxRateType = TaxRateType.STANDARD)

private val JOB = listOf(line("Rückbau des alten Bades inkl. Entsorgung", 1800.0), line("Sanitärinstallation", 3900.0),
    line("Fliesenarbeiten Wand und Boden", 100.0, 43.0, "m²"), line("Material Fliesen und Kleber", 1000.0))

private suspend fun finalInvoice(c: Long, p1: Long, combined: Boolean): Long {
    val ded = AdvanceInvoices.deductionLines(app.database, AdvanceInvoices.job(app.database, c, p1)!!, JOB.size)
    val id = app.invoiceRepository.saveDraft(Invoice(customerId = c, templateId = template().id, invoiceKind = InvoiceKind.FINAL, advanceGroupId = p1,
        advanceLabel = "TEST Badsanierung Lindenweg 8", deductionsCombined = combined, performanceDate = LocalDate.of(2027, 3, 8), performanceEndDate = LocalDate.of(2027, 4, 28)),
        JOB.mapIndexed { i, l -> l.copy(position = i) } + ded)
    return app.invoiceRepository.finalize(id, LocalDate.of(2027, 4, 30)).id
}

/** Draws page 1 of [invoiceId] with every template (full, form, overlay) into build/guide-shots/733. */
private suspend fun shoot(name: String, invoiceId: Long) {
    val dir = File("build/guide-shots/733").apply { mkdirs() }
    val (_, data) = InvoiceRenderDataLoader.load(app, invoiceId)!!
    val stored = app.database.invoiceTemplateDao().observeAll().first().map { InvoiceRenderDataLoader.pdfTemplate(app, it) }
    val extra = listOf(de.chc.rechnung.data.InvoiceTemplate(id = 9001, name = "TEST Komplett", mode = de.chc.rechnung.data.TemplateMode.FULL_LAYOUT))
    for (t in stored + extra) {
        for (page in InvoicePdfRenderer.planPages(t, data).indices) {
            val bmp = Bitmap.createBitmap((595 * 1.5f).toInt(), (842 * 1.5f).toInt(), Bitmap.Config.ARGB_8888)
            InvoicePdfRenderer.drawPage(Canvas(bmp).apply { drawColor(Color.WHITE); scale(1.5f, 1.5f) }, t, data, page)
            File(dir, "${name}_${t.mode.name.lowercase()}_${t.id}_p${page + 1}.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}

private fun String.plain() = replace(' ', ' ')

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE)
class LayoutBSeparateTest {
    @Test fun separate(): Unit = runBlocking {
        val (c, p1) = job(ku = false)
        val fin = finalInvoice(c, p1, combined = false)
        val (_, data) = InvoiceRenderDataLoader.load(app, fin)!!
        assertTrue(data.isFinalWithDeductions)
        assertEquals(4, data.tableItems.size)
        val rows = InvoicePdfRenderer.deductionRows(data)
        assertEquals(2, rows.size)
        assertTrue(rows[0].label, rows[0].label.startsWith("1. Abschlagsrechnung ") && rows[0].label.endsWith("vom 03.03.2027"))
        assertEquals(0, BigDecimal("3000.00").compareTo(rows[0].net)); assertEquals(0, BigDecimal("570.00").compareTo(rows[0].tax))
        assertEquals(0, BigDecimal("4760.00").compareTo(rows[1].gross))
        // e-invoice: whole job + prepaid partials = due 4.760 €
        val xml = ZugferdXml.build(data, ZugferdXml.Extras())
        assertTrue(xml.contains("<ram:GrandTotalAmount>13090.00</ram:GrandTotalAmount>"))
        assertTrue(xml.contains("<ram:TotalPrepaidAmount>8330.00</ram:TotalPrepaidAmount>"))
        assertTrue(xml.contains("<ram:DuePayableAmount>4760.00</ram:DuePayableAmount>"))
        shoot("final_einzeln", fin)
        // The partial invoices show the expected period.
        shoot("abschlag_2", p1 + 1)
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE)
class LayoutBCombinedTest {
    @Test fun combined(): Unit = runBlocking {
        val (c, p1) = job(ku = false)
        val fin = finalInvoice(c, p1, combined = true)
        val (_, data) = InvoiceRenderDataLoader.load(app, fin)!!
        val rows = InvoicePdfRenderer.deductionRows(data)
        assertEquals(1, rows.size)
        assertTrue(rows[0].label, rows[0].label.startsWith("2 Abschlagsrechnungen (") && rows[0].label.contains("vom 01.04.2027)"))
        assertEquals(0, BigDecimal("8330.00").compareTo(rows[0].gross))
        // The choice is frozen with the issued invoice.
        try {
            app.database.openHelper.writableDatabase.execSQL("UPDATE invoices SET deductionsCombined = 0 WHERE id = $fin")
            org.junit.Assert.fail("deductionsCombined must be frozen")
        } catch (e: Exception) { assertTrue(generateSequence<Throwable>(e) { it.cause }.any { it.message.orEmpty().contains("GoBD") }) }
        shoot("final_zusammengefasst", fin)
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE)
class LayoutBKleinunternehmerTest {
    @Test fun ku(): Unit = runBlocking {
        val (c, p1) = job(ku = true)
        val fin = finalInvoice(c, p1, combined = false)
        val (_, data) = InvoiceRenderDataLoader.load(app, fin)!!
        val rows = InvoicePdfRenderer.deductionRows(data)
        assertEquals(listOf(0, 0), rows.map { it.tax.signum() })
        assertEquals(0, BigDecimal("7000.00").compareTo(rows.fold(BigDecimal.ZERO) { a, r -> a + r.gross }))
        shoot("final_ku", fin)
    }
}

class AdvanceSettingDefaultTest {
    @Test fun offByDefault() {
        assertFalse(BusinessSettings().advanceInvoices)
        val d = de.chc.rechnung.print.InvoiceRenderData("1", LocalDate.of(2027, 1, 1), null, 14,
            Customer(name = "TEST"), listOf(line("x", 1.0)), BusinessSettings(), true, kind = InvoiceKind.PARTIAL, partialNo = 2, advanceLabel = "TEST Bad")
        assertEquals("2. Abschlagsrechnung · Vorhaben: TEST Bad", InvoicePdfRenderer.overlayTitleText(d))
        assertTrue(d.isPartial); assertFalse(d.isFinalWithDeductions)
    }
}
