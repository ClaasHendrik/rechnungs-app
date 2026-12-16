package de.chc.rechnung.round722

import de.chc.rechnung.data.BusinessSettings
import de.chc.rechnung.einvoice.EInvoicePlausibility
import de.chc.rechnung.einvoice.EInvoicePlausibility.Level
import de.chc.rechnung.einvoice.EInvoiceReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

/** Build 722: plausibility check of received e-invoices – figures, § 14 details, "addressed to me". Warnings only. */
class EInvoicePlausibilityTest {
    private fun d(s: String) = BigDecimal(s)
    private val me = BusinessSettings(businessName = "TEST Brennholz Muster", postalCode = "24937", city = "Flensburg")

    private fun invoice(
        lines: List<EInvoiceReader.Line> = listOf(
            EInvoiceReader.Line("1", "TEST Kettensägenöl", d("2"), "LTR", d("10.00"), d("20.00"), d("19")),
            EInvoiceReader.Line("2", "TEST Handschuhe", d("1"), "H87", d("80.00"), d("80.00"), d("19"))
        ),
        taxAmount: String = "19.00", grand: String = "119.00", due: String = "119.00",
        buyer: EInvoiceReader.Party = EInvoiceReader.Party("TEST Brennholz Muster", "Musterweg 1", "24937", "Flensburg", "DE")
    ) = EInvoiceReader.Invoice(
        syntax = "CII", sourceKind = "XML", profile = "urn:xrechnung", number = "TEST-1", typeCode = "380",
        issueDate = LocalDate.of(2026, 12, 1), dueDate = null, deliveryDate = LocalDate.of(2026, 11, 30), currency = "EUR",
        buyerReference = "", seller = EInvoiceReader.Party("TEST Forstbedarf GmbH", "Waldweg 2", "80331", "München", "DE", vatId = "DE123456789"),
        buyer = buyer, lines = lines,
        taxes = listOf(EInvoiceReader.Tax("S", d("19"), d("100.00"), d(taxAmount), "")),
        lineTotal = d("100.00"), allowanceTotal = null, chargeTotal = null, taxBasisTotal = d("100.00"), taxTotal = d(taxAmount),
        grandTotal = d(grand), prepaid = null, duePayable = d(due), iban = "", bic = "", accountName = "", paymentReference = "",
        paymentTerms = "", notes = emptyList()
    )

    @Test fun cleanInvoiceHasNoFindings() {
        assertEquals(emptyList<EInvoicePlausibility.Finding>(), EInvoicePlausibility.check(invoice(), me))
    }

    @Test fun wrongVatAndTotalsAreWarned() {
        val f = EInvoicePlausibility.check(invoice(taxAmount = "17.00", grand = "117.00", due = "119.00"), me)
        assertTrue(f.any { it.level == Level.WARNING && it.text.startsWith("USt 19 %") })
        assertTrue(f.any { it.level == Level.WARNING && it.text.startsWith("Zahlbetrag") })
    }

    @Test fun lineSumMismatchIsWarned() {
        val lines = listOf(EInvoiceReader.Line("1", "TEST Öl", d("1"), "LTR", d("90.00"), d("90.00"), d("19")))
        assertTrue(EInvoicePlausibility.check(invoice(lines = lines), me).any { it.text.startsWith("Die Positionen ergeben 90,00 EUR") })
    }

    @Test fun notAddressedToMe() {
        val other = EInvoiceReader.Party("TEST Fremdfirma", "Weg 1", "10115", "Berlin", "DE")
        assertTrue(EInvoicePlausibility.check(invoice(buyer = other), me).any { it.level == Level.WARNING && it.text.contains("nicht an Sie adressiert") })
    }

    @Test fun missingSellerTaxIdOnlyAboveSmallInvoiceLimit() {
        // 119 € gross: Kleinbetragsrechnung (≤ 250 €) – no tax id needed.
        val small = invoice().let { it.copy(seller = it.seller.copy(vatId = "")) }
        assertTrue(EInvoicePlausibility.check(small, me).none { it.text.startsWith("Steuernummer oder USt-IdNr.") })
        val large = small.copy(grandTotal = d("1190.00"), duePayable = d("1190.00"))
        assertTrue(EInvoicePlausibility.check(large, me).any { it.text.startsWith("Steuernummer oder USt-IdNr.") })
    }
}
