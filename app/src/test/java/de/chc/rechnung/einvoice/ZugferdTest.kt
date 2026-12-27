package de.chc.rechnung.einvoice

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import de.chc.rechnung.data.BusinessSettings
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.PaymentTerms
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.print.InvoiceRenderData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.math.BigDecimal
import java.time.LocalDate

/**
 * Generated e-invoices pass the Mustang validator (XML schema, EN 16931 / XRechnung schematron,
 * PDF/A-3 via veraPDF). The base PDF is a Skia PDF from Chromium — the same PDF backend Android uses.
 */
@RunWith(AndroidJUnit4::class)
class ZugferdTest {
    private val business = BusinessSettings(
        businessName = "TEST Brennholz Mustermann", ownerName = "Max Mustermann", street = "Waldweg", houseNumber = "1",
        postalCode = "29999", city = "Musterdorf", email = "info@brennholz-mustermann.example", phone = "0123 4567890",
        taxNumber = "12/345/67890", iban = "DE02120300000000202051", bic = "BYLADEM1001", bankName = "Musterbank", isKleinunternehmer = true
    )
    private val customer = Customer(name = "TEST Maria Beispiel", street = "Hauptstraße", houseNumber = "1", postalCode = "67471", city = "Elmstein", email = "maria@example.com")
    private fun line(desc: String, qty: Double, unit: String, price: Double, rate: TaxRateType) =
        InvoiceLineItem(invoiceId = 1, position = 0, description = desc, quantity = qty, unit = unit, unitPriceNet = price, taxRateType = rate)
    private fun data(ku: Boolean, lines: List<InvoiceLineItem>, discount: Int = 0, terms: PaymentTerms = PaymentTerms.DAYS, storno: Boolean = false, biz: BusinessSettings = business) = InvoiceRenderData(
        invoiceNumberOrDraftLabel = if (storno) "2026-002" else "2026-001", invoiceDate = LocalDate.of(2026, 12, 1), performanceDate = LocalDate.of(2026, 11, 28),
        paymentTermsDays = 14, customer = customer, lineItems = lines, business = biz.copy(isKleinunternehmer = ku), kleinunternehmer = ku,
        discountPercent = discount, paymentTerms = terms, customerNumber = "10007",
        stornoOfNumber = if (storno) "2026-001" else null, stornoOfDate = if (storno) LocalDate.of(2026, 11, 30) else null
    )

    private fun check(name: String, d: InvoiceRenderData, extras: ZugferdXml.Extras = ZugferdXml.Extras()): String {
        PDFBoxResourceLoader.init(ApplicationProvider.getApplicationContext())
        val xml = ZugferdXml.build(d, extras)
        val base = javaClass.classLoader!!.getResourceAsStream("einvoice/skia-sample.pdf")!!.readBytes()
        val icc = javaClass.classLoader!!.getResourceAsStream("einvoice/sRGB.icc") ?: File("src/main/assets/icc/sRGB.icc").inputStream()
        val pdf = ZugferdPdf.convert(base, xml, ZugferdPdf.Meta("Rechnung ${d.invoiceNumberOrDraftLabel}", d.business.businessName, "Rechnung", ZugferdXml.profileFor(extras)), icc)
        val dir = File("build/zugferd").apply { mkdirs() }
        File(dir, "$name.xml").writeText(xml)
        val f = File(dir, "$name.pdf").apply { writeBytes(pdf) }
        val report = validate(f.absolutePath)
        File(dir, "$name-report.xml").writeText(report)
        return report
    }

    /** Mustang validator in its own class loader (see app/build.gradle.kts, configuration eInvoiceValidator). */
    private fun validate(path: String): String {
        val cp = System.getProperty("einvoice.validator.classpath") ?: error("validator classpath missing")
        val urls = cp.split(File.pathSeparator).filter { it.isNotBlank() }.map { File(it).toURI().toURL() }.toTypedArray()
        val loader = java.net.URLClassLoader(urls, ClassLoader::class.java.getMethod("getPlatformClassLoader").invoke(null) as ClassLoader)
        val prev = Thread.currentThread().contextClassLoader
        Thread.currentThread().contextClassLoader = loader
        try {
            val cls = loader.loadClass("org.mustangproject.validator.ZUGFeRDValidator")
            val v = cls.getDeclaredConstructor().newInstance()
            return cls.getMethod("validate", String::class.java).invoke(v, path) as String
        } finally { Thread.currentThread().contextClassLoader = prev }
    }

    private fun xrLike(biz: BusinessSettings) = data(false, listOf(line("Brennholz Buche", 4.0, "Ster", 95.0, TaxRateType.REDUCED)), biz = biz)

    @Test fun allScenarios() {
        val results = mutableListOf<Pair<String, String>>()
        results += "ku" to check("ku", data(true, listOf(line("Buche, ofenfertig 33 cm", 2.0, "Ster", 110.0, TaxRateType.REDUCED), line("Lieferung bis 25 km", 1.0, "pauschal", 25.0, TaxRateType.REDUCED))))
        val vatBiz = business.copy(vatId = "DE123456789")
        results += "vat" to check("vat", data(false, listOf(line("Buche, ofenfertig", 3.0, "Ster", 99.5327, TaxRateType.REDUCED), line("Arbeitsstunde", 2.5, "Stunde", 48.0, TaxRateType.STANDARD)), discount = 10, biz = vatBiz))
        results += "cash" to check("cash", data(true, listOf(line("Fichte frisch", 1.0, "Ster", 60.0, TaxRateType.REDUCED)), terms = PaymentTerms.CASH_ON_DELIVERY), ZugferdXml.Extras(prepaid = BigDecimal("60.00")))
        results += "storno" to check("storno", data(true, listOf(line("Buche, ofenfertig 33 cm", -2.0, "Ster", 110.0, TaxRateType.REDUCED)), storno = true))
        results += "xrechnung" to check("xrechnung", data(false, listOf(line("Brennholz Buche", 4.0, "Ster", 95.0, TaxRateType.REDUCED)), biz = vatBiz), ZugferdXml.Extras(buyerReference = "991-12345-67"))
        // 730: Leistungszeitraum (recurring invoice) → BillingSpecifiedPeriod instead of a delivery date.
        val period = data(true, listOf(line("Treppenhausreinigung", 1.0, "pauschal", 80.0, TaxRateType.STANDARD)))
            .copy(performanceDate = LocalDate.of(2026, 11, 1), performanceEndDate = LocalDate.of(2026, 11, 30))
        results += "period" to check("period", period)
        val periodXml = ZugferdXml.build(period, ZugferdXml.Extras())
        assertTrue(periodXml.contains("BillingSpecifiedPeriod") && periodXml.contains("20261130") && !periodXml.contains("ActualDeliverySupplyChainEvent"))
        // 732: Abschlagsrechnung (TypeCode 326) and a Schlussrechnung with negative deduction lines (380), both with VAT.
        val partial = data(false, listOf(line("Abschlag 30 % von Angebot A-2026-004", 1.0, "pauschal", 3000.0, TaxRateType.STANDARD)), biz = vatBiz)
            .copy(kind = de.chc.rechnung.data.InvoiceKind.PARTIAL, partialNo = 1, advanceLabel = "TEST Badsanierung")
        results += "partial" to check("partial", partial)
        assertTrue(ZugferdXml.build(partial, ZugferdXml.Extras()).contains("<ram:TypeCode>326</ram:TypeCode>"))
        val final = data(false, listOf(
            line("Badsanierung gesamt", 1.0, "pauschal", 10000.0, TaxRateType.STANDARD),
            line("abzüglich 1. Abschlagsrechnung 2026-001 vom 01.10.2026 (netto 3.000,00 €, darin USt 19 %: 570,00 €)", -1.0, "pauschal", 3000.0, TaxRateType.STANDARD).copy(deductsInvoiceId = 91)
        ), biz = vatBiz).copy(kind = de.chc.rechnung.data.InvoiceKind.FINAL, advanceLabel = "TEST Badsanierung")
        results += "final" to check("final", final)
        // 733 (layout B): whole job as lines and VAT, the partial invoice as prepaid amount.
        val finalXml = ZugferdXml.build(final, ZugferdXml.Extras())
        assertTrue(finalXml, finalXml.contains("<ram:GrandTotalAmount>11900.00</ram:GrandTotalAmount>") && finalXml.contains("<ram:TotalPrepaidAmount>3570.00</ram:TotalPrepaidAmount>") &&
            finalXml.contains("<ram:DuePayableAmount>8330.00</ram:DuePayableAmount>") && !finalXml.contains("<ram:LineID>2</ram:LineID>"))
        // 734 (D6) „Endpreise (brutto)“: gross lines, mixed rates, with and without discount.
        fun g(desc: String, qty: Double, gross: String, rate: TaxRateType) = line(desc, qty, "Stück",
            de.chc.rechnung.domain.TaxCalculator.unitNetFromGross(BigDecimal(gross), rate, false).toDouble(), rate).copy(grossPricing = true)
        val grossLines = listOf(g("Massage 60 Minuten", 3.0, "45.00", TaxRateType.STANDARD), g("Gutschein Buch", 1.0, "24.90", TaxRateType.REDUCED), g("Pflegeöl", 2.0, "13.00", TaxRateType.STANDARD))
        results += "gross" to check("gross", data(false, grossLines, biz = vatBiz))
        results += "gross-discount" to check("gross-discount", data(false, grossLines, discount = 10, biz = vatBiz))
        assertTrue(ZugferdXml.build(data(false, grossLines, biz = vatBiz), ZugferdXml.Extras()).contains("<ram:GrandTotalAmount>185.90</ram:GrandTotalAmount>"))
        // 772: the instalments stand in the payment text, in the words of the PDF; the date is the first due date (only one is allowed). A final invoice: what is left to pay.
        fun terms(xml: String) = xml.substringAfter("<ram:SpecifiedTradePaymentTerms>").substringBefore("</ram:SpecifiedTradePaymentTerms>")
        val inThree = xrLike(vatBiz).copy(installmentCount = 3, firstDueDate = LocalDate.of(2026, 12, 31))
        assertEquals("<ram:Description>Zahlbar in 3 monatlichen Raten ohne Abzug:\n1. Rate: 135,53 € fällig am 31.12.2026\n2. Rate: 135,53 € fällig am 31.01.2027\n3. Rate: 135,54 € fällig am 28.02.2027</ram:Description>" +
            "<ram:DueDateDateTime><udt:DateTimeString format=\"102\">20261231</udt:DateTimeString></ram:DueDateDateTime>", terms(ZugferdXml.build(inThree)))
        assertTrue(terms(ZugferdXml.build(final.copy(installmentCount = 2))).contains("2 monatlichen Raten ohne Abzug:\n1. Rate: 4.165,00 € fällig am 15.12.2026\n2. Rate: 4.165,00 € fällig am 15.01.2027<"))
        results += "installments" to check("installments", inThree)
        results += "installments-final" to check("installments-final", final.copy(installmentCount = 2))
        val weekly = inThree.copy(installmentCount = 24, installmentInterval = de.chc.rechnung.data.InstallmentInterval.WEEKLY)
        assertTrue(terms(ZugferdXml.build(weekly)).let { "24 wöchentlichen Raten" in it && "24. Rate: " in it })
        results += "installments-xrechnung" to check("installments-xrechnung", weekly, ZugferdXml.Extras(buyerReference = "991-12345-67"))
        // The overall verdict is the last <summary> (after the PDF and the XML part).
        // Pure XML (as shared for public-authority portals), validated on its own.
        val xr = data(false, listOf(line("Brennholz Buche", 4.0, "Ster", 95.0, TaxRateType.REDUCED)), biz = vatBiz)
        val xmlFile = File("build/zugferd/xrechnung-standalone.xml").apply { writeText(ZugferdXml.build(xr, ZugferdXml.Extras(buyerReference = "991-12345-67"))) }
        results += "xrechnung-standalone" to validate(xmlFile.absolutePath).also { File("build/zugferd/xrechnung-standalone-report.xml").writeText(it) }
        // Missing-field hints: complete data has none; XRechnung without customer e-mail says so.
        assertTrue(EInvoiceCheck.problems(data(true, listOf(line("Buche", 1.0, "Ster", 90.0, TaxRateType.REDUCED)))).isEmpty())
        val noMail = xr.copy(customer = xr.customer.copy(email = "", buyerReference = "991-12345-67"))
        assertTrue(EInvoiceCheck.problems(noMail).any { it.contains("E-Mail-Adresse des Kunden") })
        val failed = results.filter { it.second.trimEnd().substringBeforeLast("</validation>").substringAfterLast("<summary").startsWith(" status=\"valid\"").not() }.map { it.first }
        File("build/zugferd/summary.txt").writeText("failed: $failed")
        assertTrue("invalid: $failed (reports in app/build/zugferd)", failed.isEmpty())
    }
}
