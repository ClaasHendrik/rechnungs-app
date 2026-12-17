package de.chc.rechnung.einvoice

import de.chc.rechnung.data.PaymentTerms
import de.chc.rechnung.data.PaymentType
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.print.InvoiceRenderData

/**
 * Plain-language hints for fields an e-invoice needs (0.9.1). Never blocks: the PDF is still a valid
 * invoice; the hints say what to add so the e-invoice is complete for the customer's software or a
 * public authority's portal.
 */
object EInvoiceCheck {

    fun problems(data: InvoiceRenderData): List<String> {
        val b = data.business
        val c = data.customer
        val out = mutableListOf<String>()
        val xrechnung = c.buyerReference.isNotBlank()
        if (b.taxNumber.isBlank() && b.vatId.isBlank()) out += "Steuernummer oder USt-IdNr. fehlt (Betrieb → Firmendaten & Steuer)."
        if (b.postalCode.isBlank() || b.city.isBlank()) out += "Ihre Anschrift ist unvollständig (Betrieb → Firmendaten & Steuer)."
        if (c.postalCode.isBlank() || c.city.isBlank()) out += "Die Anschrift des Kunden ist unvollständig."
        val transfer = data.paymentTerms != PaymentTerms.CASH_ON_DELIVERY && data.paymentType == PaymentType.TRANSFER
        if (transfer && b.iban.isBlank()) out += "IBAN fehlt – ohne sie kann die Software des Kunden die Überweisung nicht vorbereiten."
        if (!data.kleinunternehmer && data.lineItems.any { it.taxRateType == TaxRateType.REVERSE_CHARGE }) {
            if (b.vatId.isBlank()) out += "Für Reverse Charge (§ 13b) ist Ihre USt-IdNr. nötig."
            if (c.vatId.isBlank()) out += "Für Reverse Charge (§ 13b) ist die USt-IdNr. des Kunden nötig."
        }
        if (xrechnung) {
            if (c.email.isBlank()) out += "XRechnung: E-Mail-Adresse des Kunden (der Behörde) fehlt."
            if (b.email.isBlank()) out += "XRechnung: Ihre E-Mail-Adresse fehlt (Betrieb → Firmendaten & Steuer)."
            if (b.phone.isBlank()) out += "XRechnung: Ihre Telefonnummer fehlt (Betrieb → Firmendaten & Steuer)."
            if (b.ownerName.isBlank() && b.businessName.isBlank()) out += "XRechnung: Ansprechpartner fehlt (Betrieb → Firmendaten & Steuer)."
        }
        return out
    }
}
