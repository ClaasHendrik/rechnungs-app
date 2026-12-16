package de.chc.rechnung.einvoice

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.BusinessSettings
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.PaymentTerms
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.ReceivedInvoices
import de.chc.rechnung.print.InvoiceRenderData
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.math.BigDecimal
import java.time.LocalDate

/** Received e-invoices (0.9.1): CII (own output, as XML and inside a ZUGFeRD PDF) and UBL XRechnung are read correctly. */
@RunWith(AndroidJUnit4::class)
class EInvoiceReaderTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val business = BusinessSettings(
        businessName = "TEST Brennholz Mustermann", ownerName = "Max Mustermann", street = "Waldweg", houseNumber = "1",
        postalCode = "29999", city = "Musterdorf", email = "info@brennholz-mustermann.example", phone = "0123 4567890",
        taxNumber = "12/345/67890", vatId = "DE123456789", iban = "DE02120300000000202051", bic = "BYLADEM1001", bankName = "Musterbank"
    )
    private val data = InvoiceRenderData(
        invoiceNumberOrDraftLabel = "2026-001", invoiceDate = LocalDate.of(2026, 12, 1), performanceDate = LocalDate.of(2026, 11, 28),
        paymentTermsDays = 14,
        customer = Customer(name = "TEST Maria Beispiel", street = "Hauptstraße", houseNumber = "1", postalCode = "67471", city = "Elmstein", email = "maria@example.com"),
        lineItems = listOf(InvoiceLineItem(invoiceId = 1, position = 0, description = "Brennholz Buche", quantity = 4.0, unit = "Ster", unitPriceNet = 95.0, taxRateType = TaxRateType.REDUCED)),
        business = business, kleinunternehmer = false, discountPercent = 0, paymentTerms = PaymentTerms.DAYS, customerNumber = "10007"
    )
    private fun res(name: String) = javaClass.classLoader!!.getResourceAsStream("einvoice/$name")!!.readBytes()

    @Test fun ownCiiXml() {
        val inv = EInvoiceReader.read(ZugferdXml.build(data, ZugferdXml.Extras(buyerReference = "991-12345-67")).toByteArray())
        assertEquals("CII", inv.syntax)
        assertEquals("2026-001", inv.number)
        assertEquals(LocalDate.of(2026, 12, 1), inv.issueDate)
        assertEquals("TEST Brennholz Mustermann", inv.seller.name)
        assertEquals("DE123456789", inv.seller.vatId)
        assertEquals("TEST Maria Beispiel", inv.buyer.name)
        assertEquals("991-12345-67", inv.buyerReference)
        assertTrue(inv.profile.contains("xrechnung"))
        assertEquals(1, inv.lines.size)
        assertEquals(0, BigDecimal("380.00").compareTo(inv.taxBasisTotal))
        assertEquals(0, BigDecimal("406.60").compareTo(inv.grandTotal))
        assertEquals("DE02120300000000202051", inv.iban)
    }

    @Test fun zugferdPdf() {
        PDFBoxResourceLoader.init(ApplicationProvider.getApplicationContext())
        val xml = ZugferdXml.build(data)
        val icc = File("src/main/assets/icc/sRGB.icc").inputStream()
        val pdf = ZugferdPdf.convert(res("skia-sample.pdf"), xml, ZugferdPdf.Meta("Rechnung 2026-001", business.businessName, "Rechnung", ZugferdXml.Profile.EN16931), icc)
        val inv = EInvoiceReader.read(pdf)
        assertEquals("PDF (ZUGFeRD/Factur-X)", inv.sourceKind)
        assertEquals("2026-001", inv.number)
        // A plain PDF is recognised as "not an e-invoice" with a German reason.
        val plain = runCatching { EInvoiceReader.read(res("skia-sample.pdf")) }.exceptionOrNull()
        assertTrue(plain is EInvoiceReader.NotAnEInvoice && plain.message!!.contains("normale PDF"))
    }

    @Test fun ublXRechnung() {
        val inv = EInvoiceReader.read(res("ubl-xrechnung-sample.xml"))
        assertEquals("UBL", inv.syntax)
        assertEquals("TEST-RE-4711", inv.number)
        assertEquals("TEST Sägewerk Beispiel GmbH", inv.seller.name)
        assertEquals("67466", inv.seller.postalCode)
        assertEquals("DE999999999", inv.seller.vatId)
        assertEquals("TEST Brennholz Mustermann", inv.buyer.name)
        assertEquals(LocalDate.of(2026, 12, 4), inv.dueDate)
        assertEquals(LocalDate.of(2026, 11, 18), inv.deliveryDate)
        assertEquals(2, inv.lines.size)
        assertEquals("MTQ", inv.lines[0].unitCode)
        assertEquals(0, BigDecimal("416.50").compareTo(inv.grandTotal))
        assertEquals(0, BigDecimal("66.50").compareTo(inv.taxes.single().amount))
        assertEquals("BYLADEM1001", inv.bic)
        assertEquals("Rechnung", inv.title)
    }

    @Test fun ublCreditNoteAndJunk() {
        val credit = String(res("ubl-xrechnung-sample.xml"), Charsets.UTF_8)
            .replace("ubl:Invoice", "ubl:CreditNote").replace("schema:xsd:Invoice-2", "schema:xsd:CreditNote-2")
            .replace("InvoiceLine>", "CreditNoteLine>").replace("InvoicedQuantity", "CreditedQuantity")
            .replace("<cbc:InvoiceTypeCode>380</cbc:InvoiceTypeCode>", "<cbc:CreditNoteTypeCode>381</cbc:CreditNoteTypeCode>")
        val inv = EInvoiceReader.read(credit.toByteArray())
        assertTrue(inv.isCreditNote)
        assertEquals("Gutschrift", inv.title)
        assertEquals(2, inv.lines.size)
        assertTrue(runCatching { EInvoiceReader.read("hallo".toByteArray()) }.exceptionOrNull() is EInvoiceReader.NotAnEInvoice)
        assertTrue(runCatching { EInvoiceReader.read("<Order/>".toByteArray()) }.exceptionOrNull() is EInvoiceReader.NotAnEInvoice)
    }

    @Test fun storeAndDuplicate(): Unit = runBlocking {
        val bytes = res("ubl-xrechnung-sample.xml")
        val added = ReceivedInvoices.add(app, bytes, "rechnung.xml", now = 1_000L)
        assertTrue(added is ReceivedInvoices.AddResult.Added)
        val id = (added as ReceivedInvoices.AddResult.Added).id
        val row = app.database.receivedInvoiceDao().getById(id)!!
        assertEquals(416.5, row.grandTotal!!, 0.001)
        assertTrue(ReceivedInvoices.file(app, row).exists())
        assertEquals(LocalDate.of(2034, 12, 31), ReceivedInvoices.keepUntil(row))
        assertEquals("TEST-RE-4711", ReceivedInvoices.read(app, row).number)
        assertTrue(ReceivedInvoices.add(app, bytes, "nochmal.xml", now = 2_000L) is ReceivedInvoices.AddResult.Duplicate)
        assertTrue(ReceivedInvoices.add(app, "kein xml".toByteArray(), "x.txt") is ReceivedInvoices.AddResult.NotAnEInvoice)
        val nov = de.chc.rechnung.domain.TaxAdvisorExport.Period(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), "2026-11")
        val inPeriod = de.chc.rechnung.domain.TaxAdvisorExport.receivedIn(app, nov)
        assertEquals(1, inPeriod.size)
        assertTrue(de.chc.rechnung.domain.TaxAdvisorExport.receivedCsv(inPeriod).contains("TEST Sägewerk Beispiel GmbH;TEST-RE-4711;Rechnung;416,50"))
        ReceivedInvoices.delete(app, row)
        assertTrue(!ReceivedInvoices.file(app, row).exists())
    }
}
