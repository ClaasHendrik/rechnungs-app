package de.chc.kontor.desktop.changes

import de.chc.rechnung.data.Customer
import de.chc.rechnung.domain.PostalDirectory
import de.chc.rechnung.domain.Validation

/**
 * The tablet's customer form rules (0.9.5, 722) as plain data – shared by Büro and Verwaltung.
 * Hard rules: name, PLZ format, PLZ↔Ort fits or is confirmed. Completeness (street, house number, PLZ, Ort) makes a
 * customer a draft. [values] gives the change-file fields.
 */
data class CustomerForm(
    val name: String = "", val street: String = "", val houseNumber: String = "", val noHouseNumber: Boolean = false,
    val postalCode: String = "", val city: String = "", val country: String = "Deutschland", val email: String = "",
    val phone: String = "", val vatId: String = "", val buyerReference: String = "", val notes: String = "",
    val postalConfirmed: String = "", val isDraft: Boolean = false,
) {
    fun postalError() = Validation.postalCode(postalCode, country)
    fun postalResult() = PostalDirectory.check(country, postalCode, city)
    fun postalConfirmedNow() = postalConfirmed.isNotEmpty() && postalConfirmed == PostalDirectory.confirmationKey(country, postalCode, city)
    fun postalProblem(): String? = PostalDirectory.message(postalResult(), postalCode).takeUnless { postalConfirmedNow() }
    /** What's missing for a complete customer (tablet 0.9.5 rules, weight COMPLETENESS). */
    fun missing(): List<String> = listOfNotNull(
        "Straße".takeIf { street.isBlank() },
        "Hausnummer (oder „Keine Hausnummer“)".takeIf { houseNumber.isBlank() && !noHouseNumber },
        "PLZ".takeIf { postalCode.isBlank() && Validation.country(country).postalRule != null },
        "Ort".takeIf { city.isBlank() },
    )

    fun values(draft: Boolean): Map<String, Any?> {
        val plz = postalCode.trim().uppercase()
        val keep = postalConfirmed.isNotEmpty() && postalConfirmed == PostalDirectory.confirmationKey(country, plz, city.trim()) &&
            PostalDirectory.check(country, plz, city.trim()).let { it is PostalDirectory.Result.Mismatch || it is PostalDirectory.Result.UnknownPostalCode }
        return mapOf(
            "name" to name.trim(), "street" to street.trim(), "houseNumber" to houseNumber.trim(),
            "noHouseNumber" to (noHouseNumber && houseNumber.isBlank()), "postalCode" to plz, "city" to city.trim(), "country" to country,
            "email" to email.trim(), "phone" to Validation.internationalPhone(phone, country), "vatId" to vatId.trim().uppercase(),
            "buyerReference" to buyerReference.trim(), "notes" to notes, "isDraft" to draft,
            "postalConfirmed" to if (keep) postalConfirmed else "",
        )
    }

    companion object {
        fun of(c: Customer) = CustomerForm(c.name, c.street, c.houseNumber, c.noHouseNumber, c.postalCode, c.city,
            Validation.country(c.country).name.takeIf { it != "Anderes Land" } ?: c.country, c.email, c.phone, c.vatId,
            c.buyerReference, c.notes, c.postalConfirmed, c.isDraft)
    }
}


/** Result of checking a form for saving. */
fun CustomerForm.blockers(): List<String> = listOfNotNull(
    "Name fehlt".takeIf { name.isBlank() },
    postalError()?.let { "PLZ: $it" },
    postalProblem(),
)
