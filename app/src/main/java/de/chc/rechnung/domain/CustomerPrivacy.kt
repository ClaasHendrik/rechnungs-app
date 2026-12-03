package de.chc.rechnung.domain

import de.chc.rechnung.RechnungApp

/**
 * GDPR erasure request for a customer who still has invoices (0.9.4, spec v3 T10). Invoices must be
 * kept (§ 147 AO), so the customer record cannot be deleted — but everything the invoices do not need
 * is cleared: e-mail, phone and notes. Issued invoices keep their frozen copy of the address, as the law
 * requires. GDPR Art. 17 (3) b allows keeping what a legal retention duty needs.
 */
object CustomerPrivacy {
    suspend fun anonymise(app: RechnungApp, customerId: Long) {
        val dao = app.database.customerDao()
        val c = dao.getById(customerId) ?: return
        dao.upsert(c.copy(email = "", phone = "", notes = ""))
        ExportLog.record(app, "Kundendaten gelöscht (DSGVO)", "Kunde ${c.customerNumber ?: c.id}: E-Mail, Telefon, Notizen entfernt")
    }
}
