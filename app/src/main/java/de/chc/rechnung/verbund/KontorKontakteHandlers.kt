package de.chc.rechnung.verbund

import android.os.Bundle
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Customer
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
    /**
     * Address take-over (changed / additional address, with the background log) needs schema 43 (Z). Until then the
     * address difference is not offered at all, so no build shows a choice that cannot be carried out.
     */
    internal var addressesSupported = false
    private const val SAVE_FAILED = "Kontor konnte das nicht speichern. Bitte versuchen Sie es noch einmal."

    fun call(app: RechnungApp, method: String, arg: String?): Bundle? = runBlocking {
        val json: String? = try {
            when (method) {
                C.MATCH -> C.query(arg)?.let { C.candidatesJson(match(app, it)) }
                C.SUPPLEMENT -> C.supplement(arg)?.let { supplement(app, it) } ?: C.errorJson(C.UNCLEAR)
                else -> null
            }
        } catch (e: IllegalArgumentException) {
            C.errorJson(e.message ?: SAVE_FAILED)
        } catch (e: Exception) {
            if (method == C.MATCH) null else C.errorJson(SAVE_FAILED)
        }
        json?.let(C::bundle)
    }

    suspend fun match(app: RechnungApp, q: C.Query): List<C.Candidate> {
        val all = app.database.customerDao().getAll()
        val byId = all.associateBy { it.id }
        val query = ContactMatcher.Query(q.name, Address(q.street, q.houseNumber, q.postalCode, q.city), q.phone, q.email, q.vatId, q.iban, q.role)
        return ContactMatcher.match(query, all.map(::contact)).map { hit ->
            val c = byId.getValue(hit.contact.id)
            C.Candidate(c.id, c.customerNumber.orEmpty(), c.name, oneLine(c), c.contactRole.label, hit.score, hit.reasons, differences(c, q))
        }
    }

    fun contact(c: Customer) = ContactMatcher.Contact(
        c.id, c.customerNumber.orEmpty(), c.name, Address(c.street, c.houseNumber, c.postalCode, c.city),
        c.phone, c.email, c.vatId, "", c.contactRole.isCustomer, c.contactRole.isSupplier,
    )

    /** What was scanned and is different from – or missing in – the stored contact. */
    fun differences(c: Customer, q: C.Query): List<C.Difference> {
        val out = ArrayList<C.Difference>()
        val scannedAddress = oneLine(q.street, q.houseNumber, q.postalCode, q.city)
        if (addressesSupported && q.postalCode.isNotBlank() && q.street.isNotBlank() &&
            ContactMatcher.street(q.street, q.houseNumber) + q.postalCode.filter(Char::isDigit) !=
            ContactMatcher.street(c.street, c.houseNumber) + c.postalCode.filter(Char::isDigit))
            out += C.Difference("ADDRESS", "Adresse", oneLine(c), scannedAddress)
        if (q.phone.isNotBlank() && ContactMatcher.phone(q.phone) != ContactMatcher.phone(c.phone)) out += C.Difference("PHONE", "Telefon", c.phone, q.phone.trim())
        if (q.email.isNotBlank() && !q.email.trim().equals(c.email.trim(), ignoreCase = true)) out += C.Difference("EMAIL", "E-Mail", c.email, q.email.trim())
        if (q.vatId.isNotBlank() && ContactMatcher.taxId(q.vatId) != ContactMatcher.taxId(c.vatId)) out += C.Difference("VAT_ID", "USt-IdNr./Steuernummer", c.vatId, q.vatId.trim())
        return out
    }

    /** Also used by Kontor's own screens (e-invoices): the updated contact, or a calm message. */
    suspend fun supplementAnswer(app: RechnungApp, s: C.Supplement): C.Answer<C.Candidate> = try {
        C.answer(supplement(app, s))
    } catch (e: IllegalArgumentException) { C.Answer(null, e.message ?: SAVE_FAILED) } catch (e: Exception) { C.Answer(null, SAVE_FAILED) }

    private suspend fun supplement(app: RechnungApp, s: C.Supplement): String {
        val dao = app.database.customerDao()
        val c = dao.getById(s.id) ?: throw IllegalArgumentException("Diesen Kontakt gibt es in Kontor nicht mehr.")
        require(s.addressMode == "NONE") { "Adressen ergänzt diese Kontor-Version noch nicht. Bitte aktualisieren Sie Kontor." }
        val updated = c.copy(
            phone = s.phone?.trim() ?: c.phone,
            email = s.email?.trim() ?: c.email,
            vatId = s.vatId?.trim() ?: c.vatId,
        )
        if (updated != c) dao.upsert(updated)
        return C.okJson(C.candidateJson(C.Candidate(updated.id, updated.customerNumber.orEmpty(), updated.name, oneLine(updated), updated.contactRole.label)))
    }

    private fun oneLine(c: Customer) = oneLine(c.street, c.houseNumber, c.postalCode, c.city)
    private fun oneLine(street: String, no: String, plz: String, city: String) =
        listOf("$street $no".trim(), "$plz $city".trim()).filter { it.isNotBlank() }.joinToString(", ")
}
