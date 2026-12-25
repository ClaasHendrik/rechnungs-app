package de.chc.rechnung.safety

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.BusinessSettings
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.InvoiceTemplate
import de.chc.rechnung.data.Payment
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.DatevExport
import de.chc.rechnung.domain.OpenItems
import de.chc.rechnung.domain.TaxAdvisorExport
import de.chc.rechnung.domain.TaxCalculator
import de.chc.rechnung.einvoice.ZugferdXml
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.print.InvoicePdfRenderer
import de.chc.rechnung.print.InvoiceRenderData
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import kotlin.random.Random
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
private val day = LocalDate.of(2026, 12, 1)
private val ZERO = BigDecimal("0.00")
private val customer = Customer(id = 1, customerNumber = "10007", name = "TEST Kunde", street = "Testweg", houseNumber = "1", postalCode = "00000", city = "TEST-Stadt")

/** Every text the renderer draws, in order. */
private class Texts : Canvas(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)) {
    val all = mutableListOf<String>()
    override fun drawText(text: String, x: Float, y: Float, paint: Paint) {
        // One layout draws the label and its amount apart, the other in one piece.
        val t = text.replace('\u00a0', ' '); val m = Regex("(.+:) (-?[\\d.]+,\\d{2} €)").matchEntire(t)
        if (m != null) all += m.groupValues.drop(1) else all += t
    }
    /** The amounts right after each label that [match]es. */
    fun after(match: (String) -> Boolean) = all.indices.filter { match(all[it]) && it + 1 < all.size }.mapNotNull { euro(all[it + 1]) }
}
private fun euro(s: String): BigDecimal? = if (!s.endsWith(" €")) null else s.removeSuffix(" €").replace(".", "").replace(',', '.').replace("--", "").toBigDecimalOrNull()
private fun csv(s: String) = if (s.isBlank()) ZERO else s.replace(',', '.').toBigDecimal()
private fun List<BigDecimal>.sum() = fold(ZERO) { a, v -> a + v }
private fun String.amounts(tag: String) = Regex("<ram:$tag(?: [^>]*)?>([^<]*)<").findAll(this).map { it.groupValues[1].toBigDecimal() }.toList()
private infix fun BigDecimal.same(o: BigDecimal) = compareTo(o) == 0

/** What page, PDF, e-invoice and exports say about one invoice; the differences, or nothing. */
private fun differences(template: InvoiceTemplate, inv: Invoice, items: List<InvoiceLineItem>, data: InvoiceRenderData): List<String> {
    val out = mutableListOf<String>()
    fun check(what: String, expected: BigDecimal, got: BigDecimal?) { if (got == null || !(expected same got)) out += "$what: $expected, but $got" }
    val t = TaxCalculator.totalsFor(inv, items); val ku = inv.kleinunternehmerAtIssue
    check("page, net and tax", t.grossTotal, t.netSubtotal + t.taxTotal)

    val pdf = Texts().also { c -> repeat(InvoicePdfRenderer.pageCount(template, data)) { InvoicePdfRenderer.drawPage(c, template, data, it) } }
    val final = data.isFinalWithDeductions
    val owed = pdf.after { it == "Rechnungsbetrag:" || it == "Stornobetrag:" || it == "Gesamtbetrag:" || it == "Noch zu zahlen:" }
    check("PDF, amount owed", t.grossTotal, owed.lastOrNull())
    val taxes = pdf.after { it.startsWith("zzgl. ") || it.startsWith("darin ") && it != "darin netto:" && it != "darin Nettobetrag:" }
    if (!ku && !final) check("PDF, taxes", t.taxTotal, taxes.sum())
    if (final) {
        val whole = pdf.after { it == "Gesamtleistung brutto:" || it == "Gesamtleistung:" }.last()
        val deducted = InvoicePdfRenderer.deductionRows(data).map { it.gross }.sum()
        check("PDF, whole job less the partial invoices", whole - deducted, owed.lastOrNull())
    }

    val xml = ZugferdXml.build(data)
    val due = xml.amounts("DuePayableAmount").single()
    val grand = xml.amounts("GrandTotalAmount").single(); val basis = xml.amounts("TaxBasisTotalAmount").single(); val tax = xml.amounts("TaxTotalAmount").single()
    check("e-invoice, amount owed", t.grossTotal, due)
    check("e-invoice, basis and tax", grand, basis + tax)
    check("e-invoice, prepaid", grand - xml.amounts("TotalPrepaidAmount").sum(), due)
    val head = xml.substringAfter("<ram:ApplicableHeaderTradeSettlement>")
    val lines = xml.substringBefore("<ram:ApplicableHeaderTradeSettlement>").amounts("LineTotalAmount").sum()
    check("e-invoice, lines", lines, head.amounts("LineTotalAmount").single())
    check("e-invoice, lines less discount", basis, lines - head.amounts("AllowanceTotalAmount").sum())
    check("e-invoice, discounts", head.amounts("AllowanceTotalAmount").sum(), head.amounts("ActualAmount").sum())
    check("e-invoice, tax per rate", tax, head.amounts("CalculatedAmount").sum())
    check("e-invoice, basis per rate", basis, Regex("</ram:ExemptionReason><ram:BasisAmount>([^<]*)<|<ram:TypeCode>VAT</ram:TypeCode><ram:BasisAmount>([^<]*)<").findAll(head)
        .map { (it.groupValues[1] + it.groupValues[2]).toBigDecimal() }.toList().sum())
    for (m in Regex("<ram:CalculatedAmount>([^<]*)<.*?<ram:BasisAmount>([^<]*)<.*?<ram:RateApplicablePercent>([^<]*)<").findAll(head.substringBefore("<ram:SpecifiedTradePaymentTerms>"))) {
        val (a, b, p) = m.destructured
        val exact = (b.toBigDecimal() * p.toBigDecimal()).divide(BigDecimal(100), 2, RoundingMode.HALF_UP)
        // Prices with tax: the tax is what is left of the price, the rule allows the difference of the lines' rounding.
        if (items.none { it.grossPricing } && !(exact same a.toBigDecimal())) out += "e-invoice, $p % of $b: $exact, but $a"
    }

    val bundle = TaxAdvisorExport.InvoiceBundle(inv, items, emptyList(), customer)
    val row = TaxAdvisorExport.invoicesCsv(listOf(bundle), day.plusYears(1)).trim().lines()[1].split(";")
    check("list for the tax adviser, gross", t.grossTotal, csv(row[21]))
    if (!ku) {
        check("list for the tax adviser, net per rate", t.netSubtotal, listOf(11, 13, 15, 16).map { csv(row[it]) }.sum())
        check("list for the tax adviser, tax per rate", t.taxTotal, listOf(12, 14).map { csv(row[it]) }.sum())
    }
    check("DATEV", t.grossTotal, DatevExport.grossByRate(bundle).values.toList().sum())
    return out
}

private fun data(inv: Invoice, items: List<InvoiceLineItem>, storno: Boolean = false) = InvoiceRenderData(
    invoiceNumberOrDraftLabel = inv.invoiceNumber!!, invoiceDate = day, performanceDate = day, paymentTermsDays = 14, customer = customer, lineItems = items,
    business = BusinessSettings(businessName = "TEST Betrieb", ownerName = "TEST Inhaber", taxNumber = "00/000/00000", isKleinunternehmer = inv.kleinunternehmerAtIssue),
    kleinunternehmer = inv.kleinunternehmerAtIssue, discountPercent = inv.discountPercent, customerNumber = "10007",
    stornoOfNumber = if (storno) "2026-001" else null, stornoOfDate = if (storno) day else null)

/** Prices as people type them, and awkward ones (four digits behind a price with tax); quantities like 0.25 or 2.375. */
private fun line(r: Random, gross: Boolean, position: Int): InvoiceLineItem {
    val rate = TaxRateType.entries[if (r.nextInt(12) == 0) 3 else r.nextInt(3)].let { if (gross && it == TaxRateType.REVERSE_CHARGE) TaxRateType.STANDARD else it }
    val typed = BigDecimal(when (r.nextInt(4)) { 0 -> r.nextInt(1, 500); 1 -> r.nextInt(1, 100_000); 2 -> r.nextInt(1, 200) * 100; else -> r.nextInt(1, 2_000_000) }).movePointLeft(2)
    val net = if (gross || r.nextInt(3) == 0) TaxCalculator.unitNetFromGross(typed, rate, false) else typed
    val qty = when (r.nextInt(4)) { 0 -> 1.0; 1 -> r.nextInt(1, 40).toDouble(); 2 -> r.nextInt(1, 400) / 100.0; else -> r.nextInt(1, 40_000) / 1000.0 }
    return InvoiceLineItem(id = position + 1L, invoiceId = 1, position = position, description = "TEST Position ${position + 1}", quantity = qty * if (r.nextInt(15) == 0) -1 else 1,
        unit = "Stück", unitPriceNet = net.toDouble(), taxRateType = rate, grossPricing = gross)
}

private fun template() = runBlocking { GuideSeed.base(app); app.database.invoiceTemplateDao().getDefault()!!.copy(mode = de.chc.rechnung.data.TemplateMode.FULL_LAYOUT) }

/** The smallest case: one article at 10,00 € with 7 % tax, 10 % discount; the invoice says 8,41 + 0,59 = 9,00. */
@RunWith(AndroidJUnit4::class)
class ListsWithEndPricesTest {
    @Test fun theListsSayWhatTheInvoiceSays() {
        val items = listOf(InvoiceLineItem(id = 1, invoiceId = 1, position = 0, description = "TEST Artikel", quantity = 1.0, unit = "Stück",
            unitPriceNet = TaxCalculator.unitNetFromGross(BigDecimal("10.00"), TaxRateType.REDUCED, false).toDouble(), taxRateType = TaxRateType.REDUCED, grossPricing = true))
        val inv = Invoice(id = 1, customerId = 1, templateId = 1, invoiceNumber = "2026-001", invoiceDate = day, status = InvoiceStatus.FINALIZED, kleinunternehmerAtIssue = false, discountPercent = 10)
        val bundle = TaxAdvisorExport.InvoiceBundle(inv, items, emptyList(), customer)
        val row = TaxAdvisorExport.invoicesCsv(listOf(bundle), day.plusYears(1)).trim().lines()[1].split(";")
        assertEquals(listOf("8,41", "0,59", "9,00"), listOf(row[13], row[14], row[21]))
        assertEquals(mapOf(TaxRateType.REDUCED to BigDecimal("9.00")), DatevExport.grossByRate(bundle))
    }
}

/** 10,000 invoices: the page, the PDF, the e-invoice, the list for the tax adviser and DATEV say the same, to the cent. TEST data only. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE)
class SumsToTheCentTest {
    @Test fun everywhereTheSame() {
        val template = template(); val wrong = linkedMapOf<String, Int>(); val examples = mutableListOf<String>()
        repeat(10_000) { seed ->
            val r = Random(seed); val ku = r.nextInt(6) == 0; val gross = !ku && r.nextInt(3) == 0
            val items = List(when (r.nextInt(20)) { 0 -> 60; in 1..5 -> r.nextInt(8, 25); else -> r.nextInt(1, 8) }) { line(r, gross, it) }
            val inv = Invoice(id = 1, customerId = 1, templateId = 1, invoiceNumber = "2026-001", invoiceDate = day, performanceDate = day, status = InvoiceStatus.FINALIZED,
                kleinunternehmerAtIssue = ku, discountPercent = if (r.nextInt(3) == 0) r.nextInt(1, 11) * 5 else 0)
            val total = TaxCalculator.totalsFor(inv, items)
            if (total.grossTotal.signum() < 0) return@repeat
            val back = items.map { it.copy(quantity = -it.quantity) }
            val storno = TaxCalculator.totalsFor(inv, back)
            val found = differences(template, inv, items, data(inv, items)) +
                (if (total.grossTotal + storno.grossTotal same ZERO && total.taxTotal + storno.taxTotal same ZERO) emptyList() else listOf("cancelled: ${storno.grossTotal}")) +
                differences(template, inv, back, data(inv, back, storno = true)).map { "cancelled, $it" }
            found.map { it.substringBefore(":") }.distinct().forEach { wrong[it] = (wrong[it] ?: 0) + 1 }
            if (found.isNotEmpty() && examples.size < 5) examples += "seed $seed (tax prices $gross, ${inv.discountPercent} %, ${items.size} lines): $found"
        }
        assertEquals("$wrong\n" + examples.joinToString("\n"), 0, wrong.size)
    }
}

/** Partial payments. TEST data only. */
@RunWith(AndroidJUnit4::class)
class PaidInPartsTest {
    /** Paid in up to six parts: what is still open is exactly the rest, and after the last part nothing. */
    @Test fun paidInParts() {
        repeat(10_000) { seed ->
            val r = Random(seed); val items = List(r.nextInt(1, 8)) { line(r, false, it).copy(quantity = r.nextInt(1, 9).toDouble()) }
            val inv = Invoice(id = 1, customerId = 1, templateId = 1, invoiceNumber = "2026-001", invoiceDate = day, status = InvoiceStatus.FINALIZED, kleinunternehmerAtIssue = false)
            var rest = TaxCalculator.totalsFor(inv, items).grossTotal; val paid = mutableListOf<Payment>()
            val parts = r.nextInt(1, 7)
            repeat(parts) { n ->
                val part = if (n == parts - 1) rest else BigDecimal(r.nextLong(1, rest.movePointRight(2).toLong().coerceAtLeast(2))).movePointLeft(2).min(rest)
                if (part.signum() <= 0) return@repeat
                paid += Payment(id = n + 1L, invoiceId = 1, amount = part.toDouble(), date = day); rest -= part
                val open = OpenItems.compute(listOf(inv), items, paid, emptyList(), mapOf(1L to "TEST"), day).totalOpen
                assertEquals("seed $seed, part ${n + 1} of $parts", 0, rest.compareTo(open))
            }
        }
    }
}
