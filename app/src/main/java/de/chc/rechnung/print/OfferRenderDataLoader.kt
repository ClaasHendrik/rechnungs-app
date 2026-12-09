package de.chc.rechnung.print

import de.chc.rechnung.RechnungApp
import kotlinx.coroutines.flow.first

/** Assembles everything needed to draw one stored offer. */
object OfferRenderDataLoader {

    suspend fun load(app: RechnungApp, offerId: Long): OfferRenderData? {
        val withItems = app.offerRepository.getOfferWithLineItems(offerId) ?: return null
        val offer = withItems.offer
        val customer = app.database.customerDao().getById(offer.customerId) ?: return null
        val business = app.settingsRepository.settingsFlow.first()
        return OfferRenderData(
            offerNumberOrDraftLabel = offer.offerNumber ?: "ENTWURF",
            offerDate = offer.offerDate,
            validUntil = offer.validUntil,
            customer = customer,
            customerNumber = customer.customerNumber?.takeIf { it.isNotBlank() },
            lineItems = withItems.lineItems.map { it.asInvoiceLineShape() },
            business = business,
            kleinunternehmer = offer.kleinunternehmerAtIssue ?: business.isKleinunternehmer,
            introText = offer.introText,
            closingText = offer.closingText,
            notes = offer.notes,
            deliveryAddressEnabled = offer.deliveryAddressEnabled,
            deliveryName = offer.deliveryName,
            deliveryStreet = offer.deliveryStreet,
            deliveryHouseNumber = offer.deliveryHouseNumber,
            deliveryPostalCode = offer.deliveryPostalCode,
            deliveryCity = offer.deliveryCity,
            attributeCategories = app.database.attributeCategoryDao().getAll(),
            attributeOptionsByCategory = app.database.attributeOptionDao().getAll().groupBy { it.categoryId },
            isDraft = offer.isDraft
        )
    }
}
