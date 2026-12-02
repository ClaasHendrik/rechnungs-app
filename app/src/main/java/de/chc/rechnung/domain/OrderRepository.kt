package de.chc.rechnung.domain

import androidx.room.withTransaction
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.OrderWithLineItems
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * Creates the linked draft invoice for a confirmed order. Kept as an
 * interface, not a direct call into [InvoiceRepository], so the orders
 * domain depends only on this contract rather than on invoicing internals
 * (see docs/decisions-log.md: "a module gets only the functionality it
 * needs; a cross-module need is built as an explicit interface in the
 * owning module").
 */
fun interface DraftInvoiceFromOrder {
    suspend fun create(order: Order, lineItems: List<OrderLineItem>, customer: Customer, templateId: Long): Long
}

/**
 * The invoicing side of the [DraftInvoiceFromOrder] contract: builds a
 * normal draft invoice (same rules as any other draft — no number yet,
 * fully editable) from the order's delivery address, notes and line items.
 */
class InvoiceFromOrderCreator(private val invoiceRepository: InvoiceRepository) : DraftInvoiceFromOrder {
    override suspend fun create(order: Order, lineItems: List<OrderLineItem>, customer: Customer, templateId: Long): Long {
        val invoice = Invoice(
            customerId = order.customerId,
            templateId = templateId,
            invoiceDate = LocalDate.now(),
            status = InvoiceStatus.DRAFT,
            deliveryAddressEnabled = order.deliveryAddressEnabled,
            deliveryName = order.deliveryName,
            deliveryStreet = order.deliveryStreet,
            deliveryHouseNumber = order.deliveryHouseNumber,
            deliveryPostalCode = order.deliveryPostalCode,
            deliveryCity = order.deliveryCity,
            notes = order.notes
        )
        val invoiceLines = lineItems.map {
            InvoiceLineItem(
                invoiceId = 0,
                position = it.position,
                description = it.description,
                quantity = it.quantity,
                unit = it.unit,
                unitPriceNet = it.unitPriceNet,
                taxRateType = it.taxRateType,
                attributeValuesJson = it.attributeValuesJson,
                sourceProductId = it.sourceProductId
            )
        }
        return invoiceRepository.saveDraft(invoice, invoiceLines)
    }
}

/**
 * Coordinates the order + order-line-item DAOs, mirroring
 * [InvoiceRepository]'s draft-save shape.
 *
 * Stages (bestätigt/unterwegs/geliefert) can each be marked complete
 * independently, and more than one at a time (e.g. entering an order that
 * was already delivered) — see [markStages]. The first time "bestätigt" is
 * marked complete, a linked draft invoice is created automatically; later
 * calls never create a second one, since [Order.invoiceId] is only ever set
 * once and then left alone.
 */
class OrderRepository(
    private val db: AppDatabase,
    private val draftInvoiceFromOrder: DraftInvoiceFromOrder
) {
    fun observeOrders(): Flow<List<Order>> = db.orderDao().observeAll()

    fun observeOrderWithLineItems(id: Long): Flow<OrderWithLineItems?> = db.orderDao().observeWithLineItems(id)

    suspend fun getOrderWithLineItems(id: Long): OrderWithLineItems? = db.orderDao().getWithLineItems(id)

    /** Creates or updates an order and replaces its line items, all in one transaction (same reasoning as [InvoiceRepository.saveDraft]). */
    suspend fun save(order: Order, lineItems: List<OrderLineItem>): Long = db.withTransaction {
        // The editor rebuilds the Order from its fields; keep the repository-owned delivery-note number.
        val kept = if (order.id == 0L) order else db.orderDao().getById(order.id)?.let { old ->
            order.copy(deliveryNoteNumber = old.deliveryNoteNumber, deliveryNoteYear = old.deliveryNoteYear,
                deliveryNoteSeq = old.deliveryNoteSeq, deliveryNoteSeries = old.deliveryNoteSeries)
        } ?: order
        val returned = db.orderDao().upsert(kept)
        val id = if (order.id != 0L) order.id else returned
        db.orderLineItemDao().deleteForOrder(id)
        db.orderLineItemDao().upsertAll(lineItems.mapIndexed { index, item -> item.copy(orderId = id, position = index) })
        id
    }

    suspend fun delete(order: Order) = db.orderDao().delete(order)

    /**
     * The order's delivery-note number, assigned on first use: "LS-" + year-number (+ device series),
     * highest issued in that year and series + 1, so the series has no gaps. Asking again returns the
     * same number (a reprinted delivery note keeps it).
     */
    suspend fun deliveryNoteNumber(orderId: Long, series: String, today: java.time.LocalDate = java.time.LocalDate.now()): String = db.withTransaction {
        val order = db.orderDao().getById(orderId) ?: error("Order $orderId not found")
        order.deliveryNoteNumber?.let { return@withTransaction it }
        val seq = InvoiceNumbers.nextSequence(db.orderDao().maxDeliveryNoteSeqForYear(today.year, series), 1)
        val number = "LS-" + InvoiceNumbers.format(today.year, seq, series)
        db.orderDao().upsert(order.copy(deliveryNoteNumber = number, deliveryNoteYear = today.year, deliveryNoteSeq = seq, deliveryNoteSeries = series))
        number
    }

    /**
     * Marks any subset of stages complete in one call — pass a date to mark
     * that stage done, leave it null to leave it as it was (not to clear
     * it). The first time [bestaetigtAt] becomes non-null on an order with
     * no linked invoice yet, a draft invoice is created from the order's
     * current customer, delivery address and line items and linked via
     * [Order.invoiceId]; the invoice itself is then a normal, independently
     * editable draft (changes to the order afterwards do not re-sync it).
     */
    suspend fun markStages(
        orderId: Long,
        bestaetigtAt: LocalDate? = null,
        unterwegsAt: LocalDate? = null,
        geliefertAt: LocalDate? = null,
        cancelledAt: LocalDate? = null
    ): Order = db.withTransaction {
        val existing = db.orderDao().getWithLineItems(orderId) ?: error("Order $orderId not found")
        val order = existing.order
        val needsInvoice = bestaetigtAt != null && order.bestaetigtAt == null && order.invoiceId == null
        var updated = order.copy(
            bestaetigtAt = bestaetigtAt ?: order.bestaetigtAt,
            unterwegsAt = unterwegsAt ?: order.unterwegsAt,
            geliefertAt = geliefertAt ?: order.geliefertAt,
            cancelledAt = cancelledAt ?: order.cancelledAt
        )
        if (needsInvoice) {
            val customer = db.customerDao().getById(order.customerId) ?: error("Customer ${order.customerId} not found")
            val templateId = db.invoiceTemplateDao().getDefault()?.id ?: error("No default Vordruck configured")
            val invoiceId = draftInvoiceFromOrder.create(updated, existing.lineItems, customer, templateId)
            updated = updated.copy(invoiceId = invoiceId)
        }
        db.orderDao().upsert(updated)
        updated
    }
}
