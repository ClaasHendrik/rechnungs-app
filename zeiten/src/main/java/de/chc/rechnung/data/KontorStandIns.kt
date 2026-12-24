package de.chc.rechnung.data

import java.time.LocalDate

/*
 * Zeiten app: stand-ins for the Kontor entities the shared Zeiten code reads. Same names and field names as in
 * Kontor (app/…/data/Entities.kt), but plain classes – the rows live in Kontor and come over the Verbund
 * (KontorZeitenContract, data minimum per Z #38). Fields the contract does not carry keep their defaults.
 */

data class Customer(
    val id: Long = 0,
    val name: String,
    val city: String = "",
    val customerNumber: String? = null,
    val isDraft: Boolean = false,
    val street: String = "",
    val houseNumber: String = "",
    val postalCode: String = "",
) {
    val streetLine: String get() = de.chc.rechnung.domain.Address.streetLine(street, houseNumber)
}

data class Product(
    val id: Long = 0,
    val name: String,
    val unit: String = "Stück",
    val defaultUnitPriceNet: Double = 0.0,
    val defaultTaxRate: TaxRateType = TaxRateType.STANDARD,
)

data class Invoice(
    val id: Long = 0,
    val invoiceNumber: String? = null,
    val customerId: Long,
    val invoiceDate: LocalDate = LocalDate.now(),
    val status: InvoiceStatus = InvoiceStatus.DRAFT,
)

data class InvoiceLineItem(
    val id: Long = 0,
    val invoiceId: Long,
    val position: Int,
    val description: String,
    val quantity: Double = 1.0,
    val unit: String = "Stück",
    val unitPriceNet: Double,
    val taxRateType: TaxRateType,
    val sourceProductId: Long? = null,
) : java.io.Serializable

/** Only an id: the Zeiten app asks Kontor for its default Vordruck by sending 0 (Kontor picks it). */
data class InvoiceTemplate(val id: Long = 0)

data class Order(
    val id: Long = 0,
    val customerId: Long,
    val orderDate: LocalDate = LocalDate.now(),
    val notes: String = "",
    val deliveryAddressEnabled: Boolean = false,
    val deliveryStreet: String = "",
    val deliveryHouseNumber: String = "",
    val deliveryPostalCode: String = "",
    val deliveryCity: String = "",
    val invoiceId: Long? = null,
    val deliveryNoteNumber: String? = null,
    val bestaetigtAt: LocalDate? = null,
    val geliefertAt: LocalDate? = null,
    /** Kontor's OrderStatus name, as sent over the Verbund. */
    val statusName: String = "OFFEN",
) {
    val isCancelled: Boolean get() = statusName == "STORNIERT"
    val status: OrderStatus get() = OrderStatus.entries.firstOrNull { it.name == statusName } ?: OrderStatus.OFFEN
}

data class OrderLineItem(
    val id: Long = 0,
    val orderId: Long,
    val position: Int,
    val description: String,
    val quantity: Double = 1.0,
    val unit: String = "Stück",
    val unitPriceNet: Double,
    val taxRateType: TaxRateType,
    val sourceProductId: Long? = null,
)

data class OrderWithLineItems(val order: Order, val lineItems: List<OrderLineItem>)

data class Offer(
    val id: Long = 0,
    val customerId: Long,
    val offerDate: LocalDate = LocalDate.now(),
    val notes: String = "",
    val deliveryAddressEnabled: Boolean = false,
    val deliveryStreet: String = "",
    val deliveryHouseNumber: String = "",
    val deliveryPostalCode: String = "",
    val deliveryCity: String = "",
    val offerNumber: String? = null,
    val invoiceId: Long? = null,
    val validUntil: LocalDate = LocalDate.now().plusDays(30),
    val acceptedAt: LocalDate? = null,
    val rejectedAt: LocalDate? = null,
    /** Not sent over the Verbund; Kontor itself leads an offer to its order (see OfferAwareProjectDao). */
    val orderId: Long? = null,
) : java.io.Serializable {
    val isDraft: Boolean get() = offerNumber == null

    // Same rule as Kontor's Offer.statusOn.
    fun statusOn(today: LocalDate): OfferStatus = when {
        offerNumber == null -> OfferStatus.ENTWURF
        acceptedAt != null -> OfferStatus.ANGENOMMEN
        rejectedAt != null -> OfferStatus.ABGELEHNT
        today.isAfter(validUntil) -> OfferStatus.ABGELAUFEN
        else -> OfferStatus.OFFEN
    }

    val status: OfferStatus get() = statusOn(LocalDate.now())
}

data class OfferLineItem(
    val id: Long = 0,
    val offerId: Long,
    val position: Int,
    val description: String,
    val quantity: Double = 1.0,
    val unit: String = "Stück",
    val unitPriceNet: Double,
    val taxRateType: TaxRateType,
    val sourceProductId: Long? = null,
)

data class OfferWithLineItems(val offer: Offer, val lineItems: List<OfferLineItem>)
