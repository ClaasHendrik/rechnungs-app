package de.chc.rechnung.ui.screens

import de.chc.rechnung.data.Customer
import de.chc.rechnung.ui.components.FormPart
import de.chc.rechnung.ui.components.FormStart
import de.chc.rechnung.ui.components.valuesOf

/** A customer with the further addresses, as they are stored: the chosen Rechnungsadresse is in the customer's own columns. */
internal data class CustomerRecord(val customer: Customer, val extras: List<AddressDraft>) {
    companion object {
        /** What the form would store. A chosen further Rechnungsadresse swaps places with the main one; blank ones are dropped. */
        fun of(customer: Customer, state: AddressesState): CustomerRecord {
            val extras = state.extras.toMutableList()
            val e = state.swapped
            val main = if (e == null) customer else {
                extras[state.billing] = AddressDraft(
                    id = e.id, label = "Frühere Rechnungsadresse", street = customer.street, houseNumber = customer.houseNumber,
                    postalCode = customer.postalCode, city = customer.city, country = customer.country, isDelivery = customer.mainIsDelivery,
                )
                customer.copy(street = e.street.trim(), houseNumber = e.houseNumber.trim(), postalCode = e.postalCode.trim().uppercase(),
                    city = e.city.trim(), country = e.country.ifBlank { customer.country }, mainIsDelivery = e.isDelivery)
            }
            return CustomerRecord(main, extras.filter { !it.isBlank }.map { AddressDraft.of(it.toEntity(customer.id, 0)) })
        }
    }
}

/** 773: a customer in parts, so that the form saves only what the user has changed (see ChangedMeanwhile.kt). */
internal object CustomerParts {
    private fun part(key: String, label: String, show: (Customer) -> String, value: (Customer) -> String = show, take: (Customer, Customer) -> Customer) =
        FormPart<CustomerRecord>(key, label, { value(it.customer) }, { show(it.customer) }) { a, b -> a.copy(customer = take(a.customer, b.customer)) }

    private fun main(c: Customer) = CustomerAddressesStore.oneLine(c.street, c.houseNumber, c.postalCode, c.city) + if (c.country == "Deutschland" || c.country.isBlank()) "" else ", ${c.country}"
    private fun mainValue(c: Customer) = listOf(c.street, c.houseNumber, c.postalCode, c.city, c.country, c.noHouseNumber, c.postalConfirmed, c.mainIsDelivery).toString()
    private fun takeMain(a: Customer, b: Customer) = a.copy(street = b.street, houseNumber = b.houseNumber, postalCode = b.postalCode, city = b.city, country = b.country,
        noHouseNumber = b.noHouseNumber, postalConfirmed = b.postalConfirmed, mainIsDelivery = b.mainIsDelivery)
    private fun extras(r: CustomerRecord) = r.extras.joinToString("\n") { a ->
        listOf(a.label, CustomerAddressesStore.oneLine(a.street, a.houseNumber, a.postalCode, a.city)).filter { it.isNotBlank() }.joinToString(": ")
    }
    /** Without the numbers: the same address entered in two places is the same. */
    private fun extrasValue(r: CustomerRecord) = r.extras.map { it.copy(id = 0) }.toString()

    /** Who chooses another Rechnungsadresse moves both, so then main and further addresses are one question: half of it would lose one. */
    fun all(swapped: Boolean): List<FormPart<CustomerRecord>> = listOf(
        part("name", "Name", { it.name }) { a, b -> a.copy(name = b.name) },
        part("customerNumber", "Kundennummer", { it.customerNumber.orEmpty() }) { a, b -> a.copy(customerNumber = b.customerNumber) },
        part("email", "E-Mail", { it.email }) { a, b -> a.copy(email = b.email) },
        part("phone", "Telefon", { it.phone }) { a, b -> a.copy(phone = b.phone) },
        part("tax", "Steuerstatus des Kunden und USt-IdNr.", { c -> listOf(c.taxStatus.label, c.vatId).filter { it.isNotBlank() }.joinToString(", ") },
            { "${it.taxStatus.name} ${it.vatId}" }) { a, b -> a.copy(taxStatus = b.taxStatus, vatId = b.vatId) },
        part("taxRelevant", "Steuerlich relevant", { if (it.taxRelevant) "ja" else "nein" }) { a, b -> a.copy(taxRelevant = b.taxRelevant) },
        part("notes", "Notizen", { it.notes }) { a, b -> a.copy(notes = b.notes) },
        part("buyerReference", "Leitweg-ID", { it.buyerReference }) { a, b -> a.copy(buyerReference = b.buyerReference) },
        part("isDraft", "Unvollständig", { if (it.isDraft) "ja" else "nein" }) { a, b -> a.copy(isDraft = b.isDraft) },
        part("federalState", "Bundesland", { it.federalState.orEmpty() }) { a, b -> a.copy(federalState = b.federalState) },
        part("contactRole", "Dieser Kontakt ist", { it.contactRole.label }) { a, b -> a.copy(contactRole = b.contactRole) },
        part("iban", "IBAN", { it.iban.chunked(4).joinToString(" ") }) { a, b -> a.copy(iban = b.iban) },
    ) + if (swapped) listOf(
        FormPart("allAddresses", "Adressen", { mainValue(it.customer) + extrasValue(it) }, { listOf(main(it.customer), extras(it)).filter(String::isNotBlank).joinToString("\n") }) { a, b ->
            CustomerRecord(takeMain(a.customer, b.customer), b.extras)
        }
    ) else listOf(
        part("address", "Adresse", ::main, ::mainValue, ::takeMain),
        FormPart("extras", "Weitere Adressen", ::extrasValue, ::extras) { a, b -> a.copy(extras = b.extras) },
    )

    fun values(r: CustomerRecord): HashMap<String, String> = all(true).valuesOf(r).apply { putAll(all(false).valuesOf(r)) }
    fun start(stored: CustomerRecord, inForm: CustomerRecord) = FormStart(values(stored), values(inForm))
}
