package de.chc.rechnung.domain

import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.Offer
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.ui.components.FormPart
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal data class OfferRecord(val offer: Offer, val lines: List<OfferLineItem>)

/** 773: an offer in parts, so that its form saves only what the user has changed. Number, answers, links and the internal note have their own ways. */
internal object OfferParts {
    private fun lines(r: OfferRecord) = r.lines.map {
        InvoiceLineItem(invoiceId = 0, position = it.position, description = it.description, quantity = it.quantity, unit = it.unit, unitPriceNet = it.unitPriceNet,
            taxRateType = it.taxRateType, attributeValuesJson = it.attributeValuesJson, sourceProductId = it.sourceProductId)
    }
    private fun day(d: LocalDate) = d.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
    private fun part(key: String, label: String, show: (Offer) -> String, value: (Offer) -> String = show, group: String? = null, take: (Offer, Offer) -> Offer) =
        FormPart<OfferRecord>(key, label, { value(it.offer) }, { show(it.offer) }, group) { a, b -> a.copy(offer = take(a.offer, b.offer)) }

    fun all(kleinunternehmer: Boolean, customerNames: Map<Long, String> = emptyMap(), details: (InvoiceLineItem) -> String = { "" }): List<FormPart<OfferRecord>> = listOf(
        part("customer", "Kunde", { customerNames[it.customerId].orEmpty() }, { "${it.customerId}" }, "where") { a, b -> a.copy(customerId = b.customerId) },
        part("offerDate", "Angebotsdatum", { day(it.offerDate) }, group = "dates") { a, b -> a.copy(offerDate = b.offerDate) },
        part("validUntil", "Gültig bis", { day(it.validUntil) }, group = "dates") { a, b -> a.copy(validUntil = b.validUntil) },
        part("introText", "Einleitung", { it.introText }) { a, b -> a.copy(introText = b.introText) },
        part("closingText", "Schlusstext", { it.closingText }) { a, b -> a.copy(closingText = b.closingText) },
        part("notes", "Bedingungen / Hinweise", { it.notes }) { a, b -> a.copy(notes = b.notes) },
        part("delivery", "Lieferadresse", { it.run { deliveryText(deliveryAddressEnabled, deliveryName, deliveryStreet, deliveryHouseNumber, deliveryPostalCode, deliveryCity) } },
            { it.run { listOf(deliveryAddressEnabled, deliveryName, deliveryStreet, deliveryHouseNumber, deliveryPostalCode, deliveryCity, deliveryPostalConfirmed).toString() } }, "where") { a, b ->
            a.copy(deliveryAddressEnabled = b.deliveryAddressEnabled, deliveryName = b.deliveryName, deliveryStreet = b.deliveryStreet, deliveryHouseNumber = b.deliveryHouseNumber,
                deliveryPostalCode = b.deliveryPostalCode, deliveryCity = b.deliveryCity, deliveryPostalConfirmed = b.deliveryPostalConfirmed)
        },
        FormPart("lines", "Positionen", { LineTexts.value(lines(it)) }, { LineTexts.show(lines(it), kleinunternehmer, details = details) }) { a, b -> a.copy(lines = b.lines) },
    )
}
