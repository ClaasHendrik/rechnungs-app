package de.chc.rechnung.verbund

import android.os.Bundle
import de.chc.rechnung.RechnungApp
import androidx.room.withTransaction
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.CustomerAddress
import de.chc.rechnung.data.CustomerAddressLog
import de.chc.rechnung.umstieg.TabellenImport
import de.chc.rechnung.domain.ContactMatcher
import de.chc.rechnung.domain.ContactMatcher.Address
import de.chc.verbund.KontorKontakteContract as C
import kotlinx.coroutines.runBlocking

/**
 * Kontor's side of record matching (M #48.2, Claas 20.12.2026): [C.MATCH] compares a scanned name/address with all
 * customers and suppliers ([ContactMatcher]); [C.SUPPLEMENT] writes only what the user ticked in the Scanner. Also the
 * entry point for received e-invoices (same matcher, called in Kontor directly).
 */
object KontorKontakteHandlers {
    val METHODS = setOf(C.MATCH, C.SUPPLEMENT)
    private const val SAVE_FAILED = "Kontor konnte das nicht speichern. Bitte versuchen Sie es noch einmal."

    fun call(app: RechnungApp, method: String, arg: String?): Bundle? = runBlocking {
        val json: String? = try {
            when (method) {
                C.MATCH -> C.query(arg)?.let { C.candidatesJson(match(app, it)) }
                C.SUPPLEMENT -> C.supplement(arg)?.let { supplement(app, it) } ?: C.errorJson(C.UNCLEAR)
                else -> null
            }
        } catch (e: IllegalArgumentException) {
            C.errorJson(de.chc.rechnung.ui.components.ownReason(e) ?: SAVE_FAILED)
        } catch (e: Exception) {
            if (method == C.MATCH) null else C.errorJson(SAVE_FAILED)
        }
        json?.let(C::bundle)
    }

    suspend fun match(app: RechnungApp, q: C.Query): List<C.Candidate> {
        val all = app.database.customerDao().getAll()
        val more = app.database.customerAddressDao().allAddresses().groupBy { it.customerId }
        val byId = all.associateBy { it.id }
        val query = ContactMatcher.Query(q.name, Address(q.street, q.houseNumber, q.postalCode, q.city), q.phone, q.email, q.vatId, q.iban, q.role)
        return ContactMatcher.match(query, all.map { contact(it, more[it.id].orEmpty()) }).map { hit ->
            val c = byId.getValue(hit.contact.id)
            C.Candidate(c.id, c.customerNumber.orEmpty(), c.name, oneLine(c), c.contactRole.label, hit.score, hit.reasons,
                differences(c, q, more[c.id].orEmpty()))
        }
    }

    fun contact(c: Customer, more: List<CustomerAddress> = emptyList()) = ContactMatcher.Contact(
        c.id, c.customerNumber.orEmpty(), c.name, Address(c.street, c.houseNumber, c.postalCode, c.city),
        c.phone, c.email, c.vatId, c.iban, c.contactRole.isCustomer, c.contactRole.isSupplier,
        more.map { Address(it.street, it.houseNumber, it.postalCode, it.city) },
    )

    /** What was scanned and is different from – or missing in – the stored contact. */
    fun differences(c: Customer, q: C.Query, more: List<CustomerAddress> = emptyList()): List<C.Difference> {
        val out = ArrayList<C.Difference>()
        val scannedAddress = oneLine(q.street, q.houseNumber, q.postalCode, q.city)
        fun key(street: String, no: String, plz: String) = ContactMatcher.street(street, no) + plz.filter(Char::isDigit)
        val known = listOf(key(c.street, c.houseNumber, c.postalCode)) + more.map { key(it.street, it.houseNumber, it.postalCode) }
        // A scanned address Kontor already has (main or further) is no difference.
        if (q.postalCode.isNotBlank() && q.street.isNotBlank() && key(q.street, q.houseNumber, q.postalCode) !in known)
            out += C.Difference("ADDRESS", "Adresse", oneLine(c), scannedAddress)
        if (q.phone.isNotBlank() && ContactMatcher.phone(q.phone) != ContactMatcher.phone(c.phone)) out += C.Difference("PHONE", "Telefon", c.phone, q.phone.trim())
        if (q.email.isNotBlank() && !q.email.trim().equals(c.email.trim(), ignoreCase = true)) out += C.Difference("EMAIL", "E-Mail", c.email, q.email.trim())
        if (q.vatId.isNotBlank() && ContactMatcher.taxId(q.vatId) != ContactMatcher.taxId(c.vatId)) out += C.Difference("VAT_ID", "USt-IdNr./Steuernummer", c.vatId, q.vatId.trim())
        if (ContactMatcher.iban(q.iban).isNotEmpty() && ContactMatcher.iban(q.iban) != ContactMatcher.iban(c.iban)) out += C.Difference("IBAN", "IBAN", grouped(c.iban), grouped(ContactMatcher.iban(q.iban))) // shown in fours; supplement normalises
        return out
    }

    /** Also used by Kontor's own screens (e-invoices): the updated contact, or a calm message. */
    suspend fun supplementAnswer(app: RechnungApp, s: C.Supplement): C.Answer<C.Candidate> = try {
        C.answer(supplement(app, s))
    } catch (e: IllegalArgumentException) { C.Answer(null, de.chc.rechnung.ui.components.ownReason(e) ?: SAVE_FAILED) } catch (e: Exception) { C.Answer(null, SAVE_FAILED) }

    private suspend fun supplement(app: RechnungApp, s: C.Supplement): String {
        val dao = app.database.customerDao()
        val c = dao.getById(s.id) ?: throw IllegalArgumentException("Diesen Kontakt gibt es in Kontor nicht mehr.")
        // The scanned street may carry the house number („TEST-Weg 5“): split as the table import does.
        val (street, no) = if (s.houseNumber.isBlank()) TabellenImport.splitStreet(s.street) else s.street.trim() to s.houseNumber.trim()
        val hasAddress = street.isNotBlank() || s.postalCode.isNotBlank() || s.city.isNotBlank()
        var updated = c.copy(
            phone = s.phone?.trim() ?: c.phone,
            email = s.email?.trim() ?: c.email,
            vatId = s.vatId?.trim() ?: c.vatId,
            iban = s.iban?.let(ContactMatcher::iban)?.ifEmpty { null } ?: c.iban,
        )
        val addresses = app.database.customerAddressDao()
        app.database.withTransaction {
            when (s.addressMode) {
                // Claas: the address has changed – the new one becomes the Rechnungsadresse, the old one is logged.
                "CHANGED" -> if (hasAddress) {
                    val before = oneLine(c)
                    updated = updated.copy(street = street, houseNumber = no, postalCode = s.postalCode.trim(), city = s.city.trim())
                    addresses.addLog(CustomerAddressLog(customerId = c.id, changedAt = System.currentTimeMillis(), oldAddress = before,
                        newAddress = oneLine(updated), source = "SCANNER"))
                }
                // Claas: an additional address – kept as a further (delivery) address; the Rechnungsadresse stays.
                "ADDITIONAL" -> if (hasAddress) addresses.upsertAddress(CustomerAddress(customerId = c.id, street = street, houseNumber = no,
                    postalCode = s.postalCode.trim(), city = s.city.trim(), isDelivery = true, createdAt = System.currentTimeMillis()))
            }
            if (updated != c) dao.upsert(updated)
        }
        return C.okJson(C.candidateJson(C.Candidate(updated.id, updated.customerNumber.orEmpty(), updated.name, oneLine(updated), updated.contactRole.label)))
    }

    private fun grouped(iban: String) = iban.uppercase().filter(Char::isLetterOrDigit).chunked(4).joinToString(" ")
    private fun oneLine(c: Customer) = oneLine(c.street, c.houseNumber, c.postalCode, c.city)
    private fun oneLine(street: String, no: String, plz: String, city: String) =
        listOf("$street $no".trim(), "$plz $city".trim()).filter { it.isNotBlank() }.joinToString(", ")
}
