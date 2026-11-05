package de.chc.rechnung.print

import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AttributeJson
import de.chc.rechnung.domain.Address
import de.chc.rechnung.domain.AttributeFormatter
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/** Assembles the tour list for the given orders, in the given order (= driving order). */
object DeliveryTourRenderDataLoader {

    suspend fun load(app: RechnungApp, orderIds: List<Long>, date: LocalDate = LocalDate.now()): DeliveryTourRenderData {
        val business = app.settingsRepository.settingsFlow.first()
        val categories = app.database.attributeCategoryDao().getAll()
        val optionsByCategory = app.database.attributeOptionDao().getAll().groupBy { it.categoryId }
        val stops = orderIds.mapNotNull { id ->
            val withItems = app.orderRepository.getOrderWithLineItems(id) ?: return@mapNotNull null
            val order = withItems.order
            val customer = app.database.customerDao().getById(order.customerId) ?: return@mapNotNull null
            val address = if (order.deliveryAddressEnabled) {
                listOfNotNull(
                    order.deliveryName.ifBlank { null },
                    Address.streetLine(order.deliveryStreet, order.deliveryHouseNumber).ifBlank { null },
                    "${order.deliveryPostalCode} ${order.deliveryCity}".trim().ifBlank { null }
                )
            } else {
                listOfNotNull(
                    Address.streetLine(customer.street, customer.houseNumber).ifBlank { null },
                    "${customer.postalCode} ${customer.city}".trim().ifBlank { null }
                )
            }
            TourStop(
                deliveryNoteNumber = DeliveryNoteNumbers.forOrder(order.id),
                customerName = customer.name,
                addressLines = address,
                phone = customer.phone,
                items = withItems.lineItems.sortedBy { it.position }.map {
                    val summary = AttributeFormatter.compactSummary(AttributeJson.decode(it.attributeValuesJson), categories, optionsByCategory)
                    TourItem(AttributeFormatter.describe(it.description, summary), it.quantity, it.unit)
                },
                notes = order.notes
            )
        }
        return DeliveryTourRenderData(date, business, stops)
    }
}
