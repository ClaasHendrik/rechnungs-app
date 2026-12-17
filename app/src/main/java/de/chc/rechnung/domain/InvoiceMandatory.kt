package de.chc.rechnung.domain

import de.chc.rechnung.data.BusinessSettings
import de.chc.rechnung.data.Customer

/**
 * § 14 Abs. 4 UStG mandatory content that the app checks before an invoice is issued (M3, pre-launch audit).
 * One list for both the hard refusal in [InvoiceRepository.finalize] and the friendly presentation in the
 * finalize dialog (0.9.5: all missing items at once instead of the first one as a toast). Never relaxed by
 * the test area.
 */
object InvoiceMandatory {

    data class Item(val id: String, val field: String, val message: String, val ok: Boolean)

    fun items(settings: BusinessSettings, customer: Customer?): List<Item> = listOf(
        Item("ownName", "Eigener Name/Firma", "unter Betrieb → Firmendaten & Steuer eintragen", settings.businessName.isNotBlank()),
        Item("ownAddress", "Eigene Anschrift", "unter Betrieb → Firmendaten & Steuer eintragen",
            settings.street.isNotBlank() && settings.postalCode.isNotBlank() && settings.city.isNotBlank()),
        Item("ownTaxId", "Steuernummer oder USt-IdNr.", "unter Betrieb → Firmendaten & Steuer eintragen",
            settings.taxNumber.isNotBlank() || settings.vatId.isNotBlank()),
        Item("customerAddress", "Anschrift des Kunden", "beim Kunden ergänzen (Straße, PLZ, Ort)",
            customer != null && customer.street.isNotBlank() && customer.postalCode.isNotBlank() && customer.city.isNotBlank())
    )

    /** Text of the first missing item, as used in the refusal of [InvoiceRepository.finalize]. */
    fun firstProblem(settings: BusinessSettings, customer: Customer?): String? =
        items(settings, customer).firstOrNull { !it.ok }?.let { "Fehlende Pflichtangabe: ${it.field} (${it.message})" }
}
