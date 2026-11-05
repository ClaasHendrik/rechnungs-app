package de.chc.rechnung.print

import de.chc.rechnung.RechnungApp
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/** Assembles everything needed to draw the delivery note of one stored order. */
object DeliveryNoteRenderDataLoader {

    suspend fun load(app: RechnungApp, orderId: Long): DeliveryNoteRenderData? {
        val withItems = app.orderRepository.getOrderWithLineItems(orderId) ?: return null
        val order = withItems.order
        val customer = app.database.customerDao().getById(order.customerId) ?: return null
        val business = app.settingsRepository.settingsFlow.first()
        return DeliveryNoteRenderData(
            customer = customer,
            business = business,
            orderDate = order.orderDate,
            deliveryDate = order.geliefertAt ?: LocalDate.now(),
            lineItems = withItems.lineItems,
            deliveryNoteNumber = DeliveryNoteNumbers.forOrder(order.id),
            customerReference = order.customerReference,
            notes = order.notes,
            deliveryAddressEnabled = order.deliveryAddressEnabled,
            deliveryName = order.deliveryName,
            deliveryStreet = order.deliveryStreet,
            deliveryHouseNumber = order.deliveryHouseNumber,
            deliveryPostalCode = order.deliveryPostalCode,
            deliveryCity = order.deliveryCity,
            attributeCategories = app.database.attributeCategoryDao().getAll(),
            attributeOptionsByCategory = app.database.attributeOptionDao().getAll().groupBy { it.categoryId },
            customerNumber = customer.customerNumber?.takeIf { it.isNotBlank() }
        )
    }
}
