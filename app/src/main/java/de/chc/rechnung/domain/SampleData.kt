package de.chc.rechnung.domain

import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.TaxRateType
import kotlinx.coroutines.flow.first

/**
 * "Beispieldaten laden" (0.7.1, Steven's test round): a few invented TEST customers and two
 * draft invoices so a new user can try everything right away. Only TEST-prefixed customers
 * and drafts - "Übungsdaten löschen" removes all of it again, and no invoice number is used up.
 */
object SampleData {
    val CUSTOMERS = listOf(
        Customer(customerNumber = "90001", name = "TEST Familie Beispiel", street = "Musterweg", houseNumber = "1", postalCode = "12345", city = "Musterstadt"),
        Customer(customerNumber = "90002", name = "TEST Gasthaus Zum Wald", street = "Waldstraße", houseNumber = "12", postalCode = "12345", city = "Musterstadt"),
        Customer(customerNumber = "90003", name = "TEST Erika Muster", street = "Am Bach", houseNumber = "5", postalCode = "12346", city = "Beispieldorf")
    )

    /** True when the app holds no customers and no invoices and has not gone live yet. */
    suspend fun canOffer(app: RechnungApp): Boolean =
        !app.settingsRepository.isMarked(PracticeData.ECHTSTART_FLAG) &&
            app.database.customerDao().getAll().isEmpty() &&
            app.database.invoiceDao().getAll().isEmpty()

    suspend fun load(app: RechnungApp) {
        val db = app.database
        val ids = CUSTOMERS.map { db.customerDao().upsert(it) }
        val template = db.invoiceTemplateDao().getDefault() ?: db.invoiceTemplateDao().observeAll().first().firstOrNull() ?: return
        val ku = app.settingsRepository.settingsFlow.first().isKleinunternehmer
        fun line(i: Int, d: String, q: Double, u: String, p: Double) =
            InvoiceLineItem(invoiceId = 0, position = i, description = d, quantity = q, unit = u, unitPriceNet = p, taxRateType = TaxRateType.REDUCED)
        app.invoiceRepository.saveDraft(
            Invoice(customerId = ids[0], templateId = template.id, kleinunternehmerAtIssue = ku),
            listOf(line(0, "Brennholz Buche, ofenfertig (Beispiel)", 2.0, "Ster", 110.0), line(1, "Lieferung bis 25 km (Beispiel)", 1.0, "pauschal", 15.0))
        )
        app.invoiceRepository.saveDraft(
            Invoice(customerId = ids[1], templateId = template.id, kleinunternehmerAtIssue = ku),
            listOf(line(0, "Brennholz Eiche, ofenfertig (Beispiel)", 4.0, "Ster", 105.0))
        )
    }
}
