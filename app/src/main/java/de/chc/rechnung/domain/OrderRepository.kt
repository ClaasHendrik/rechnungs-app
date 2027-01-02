package de.chc.rechnung.domain

import de.chc.rechnung.ui.components.NeedsAnswer
import de.chc.rechnung.ui.components.merge
import androidx.room.withTransaction
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.AttributeJson
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.Offer
import de.chc.rechnung.data.OfferLineItem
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
 * Removes the draft invoice created for an order that is being cancelled (0.9.4). Returns false when
 * the invoice is no longer a draft (it has a number and must be cancelled with a Storno instead).
 * An interface owned by the orders module, implemented by invoicing — same pattern as above.
 */
fun interface DraftInvoiceDiscard {
    suspend fun discardIfDraft(invoiceId: Long): Boolean
}

class InvoiceDraftDiscarder(private val invoiceRepository: InvoiceRepository, private val db: AppDatabase) : DraftInvoiceDiscard {
    override suspend fun discardIfDraft(invoiceId: Long): Boolean {
        val invoice = db.invoiceDao().getById(invoiceId) ?: return true
        if (invoice.status != InvoiceStatus.DRAFT) return false
        invoiceRepository.deleteDraft(invoice)
        return true
    }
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
            // 727 (review M9): the date of supply is the delivery day, not the day the invoice is written.
            performanceDate = order.geliefertAt ?: order.unterwegsAt ?: LocalDate.now(),
            status = InvoiceStatus.DRAFT,
            deliveryAddressEnabled = order.deliveryAddressEnabled,
            deliveryName = order.deliveryName,
            deliveryStreet = order.deliveryStreet,
            deliveryHouseNumber = order.deliveryHouseNumber,
            deliveryPostalCode = order.deliveryPostalCode,
            deliveryCity = order.deliveryCity,
            deliveryPostalConfirmed = order.deliveryPostalConfirmed,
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
        return invoiceRepository.saveNewDraft(invoice, invoiceLines)
    }
}

/**
 * The orders side of [DraftOrderFromOffer]: a normal open order (no stages, no invoice yet), so billing
 * from it works as for any other order. Intro and closing text have no place on an order; the offer's
 * conditions ([Offer.notes]) become the order's notes.
 */
class OrderFromOfferCreator(private val orderRepository: OrderRepository, private val db: AppDatabase) : DraftOrderFromOffer {
    override suspend fun create(offer: Offer, lineItems: List<OfferLineItem>, today: LocalDate): Long = db.withTransaction {
        val order = Order(
            customerId = offer.customerId,
            orderDate = today,
            notes = offer.notes,
            deliveryAddressEnabled = offer.deliveryAddressEnabled,
            deliveryName = offer.deliveryName,
            deliveryStreet = offer.deliveryStreet,
            deliveryHouseNumber = offer.deliveryHouseNumber,
            deliveryPostalCode = offer.deliveryPostalCode,
            deliveryCity = offer.deliveryCity,
            deliveryPostalConfirmed = offer.deliveryPostalConfirmed
        )
        val lines = lineItems.map {
            OrderLineItem(
                orderId = 0,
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
        val id = orderRepository.save(order, lines)
        // save() never takes over an internal note (it may come from a stale editor), so set it explicitly.
        if (offer.internalNote.isNotEmpty()) db.orderDao().setInternalNote(id, offer.internalNote)
        id
    }
}

/** Moves the Zeiten project of a cancelled order to its copy; implemented by the Zeiten module. */
fun interface MoveOrderProject {
    suspend fun move(fromOrderId: Long, toOrderId: Long)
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
    private val draftInvoiceFromOrder: DraftInvoiceFromOrder,
    private val draftInvoiceDiscard: DraftInvoiceDiscard = DraftInvoiceDiscard { false },
    private val moveOrderProject: MoveOrderProject = MoveOrderProject { _, _ -> },
    /** 773: throws if no number may be given at the moment (the settings were lost and not yet confirmed). */
    private val mayNumber: suspend () -> Unit = {}
) {
    fun observeOrders(): Flow<List<Order>> = db.orderDao().observeAll()

    fun observeOrderWithLineItems(id: Long): Flow<OrderWithLineItems?> = db.orderDao().observeWithLineItems(id)

    suspend fun getOrderWithLineItems(id: Long): OrderWithLineItems? = db.orderDao().getWithLineItems(id)

    /** What this form holds can't be stored any more. The page says why and keeps the input. */
    sealed class NotChanged(message: String) : de.chc.rechnung.ui.components.Refusal(message), de.chc.rechnung.ui.components.NotOfferedAgain

    /** The order was deleted meanwhile. Stored now it would be there again. */
    class DeletedMeanwhile : NotChanged("Dieser Auftrag wurde inzwischen gelöscht. Ihre Eingaben sind nicht gespeichert, sie stehen noch hier.")

    /** The order was open for changes and has been fixed or cancelled meanwhile, for example reported delivered in the Termine app. */
    class FixedMeanwhile(order: Order) : NotChanged(
        "Der Auftrag wurde inzwischen " + (if (order.isCancelled) "storniert" else if (order.geliefertAt != null) "als geliefert gemeldet" else "festgeschrieben") +
            " und lässt sich nicht mehr ändern. Ihre Eingaben sind nicht gespeichert, sie stehen noch hier."
    )

    /** Does what the form holds differ from the [stored] order? Only what the form can change. */
    private suspend fun differs(stored: Order, order: Order, lineItems: List<OrderLineItem>): Boolean {
        fun lines(l: List<OrderLineItem>) = l.map { it.copy(id = 0, orderId = 0, position = 0, attributeValuesJson = "") to AttributeJson.decode(it.attributeValuesJson) }
        return stored.copy(customerId = order.customerId, orderDate = order.orderDate, notes = order.notes, deliveryAddressEnabled = order.deliveryAddressEnabled,
            deliveryName = order.deliveryName, deliveryStreet = order.deliveryStreet, deliveryHouseNumber = order.deliveryHouseNumber,
            deliveryPostalCode = order.deliveryPostalCode, deliveryCity = order.deliveryCity) != stored ||
            lines(db.orderDao().getWithLineItems(stored.id)?.lineItems.orEmpty().sortedBy { it.position }) != lines(lineItems)
    }

    /**
     * Creates or updates an order and replaces its line items, all in one transaction (same reasoning as [InvoiceRepository.saveDraft]).
     * [editing]: the user could change the order in the form. If it has been fixed meanwhile and something would be lost, [FixedMeanwhile] says so.
     * An order with a number that is not there any more: [DeletedMeanwhile]. A new one has none.
     * [edit] (773): from a form; only what the user has changed is written. Changed here and elsewhere: [NeedsAnswer], nothing is written.
     */
    suspend fun save(input: Order, lineItems: List<OrderLineItem>, formKey: String? = null, editing: Boolean = false, edit: FormEdit? = null): Long = db.withTransaction {
        // Saved from the same form again: the same order, never a second one.
        val same = FormKeys.stored(db, formKey)?.takeIf { input.id == 0L && db.orderDao().getById(it) != null }
        val order = if (same != null) input.copy(id = same) else input
        // The editor rebuilds the Order from its fields; keep the repository-owned delivery-note number.
        val stored = if (order.id == 0L) null else db.orderDao().getById(order.id) ?: throw DeletedMeanwhile()
        // 0.9.4: a fixed order never changes through save (enforced here, not only in the screen).
        if (stored != null && stored.isFixed) {
            if (editing && differs(stored, order, lineItems)) throw FixedMeanwhile(stored)
            return@withTransaction stored.id
        }
        // A new order saved a second time from the same form: the form is right.
        val record = if (stored == null || edit == null || input.id == 0L) OrderRecord(order, lineItems) else {
            val names = listOf(order.customerId, stored.customerId).distinct().mapNotNull { db.customerDao().getById(it) }.associate { it.id to it.name }
            val now = OrderRecord(stored, db.orderDao().getWithLineItems(stored.id)?.lineItems.orEmpty().sortedBy { it.position })
            val merged = OrderParts.all(edit.kleinunternehmer, names, lineDetails(db)).merge(edit.start, OrderRecord(order, lineItems), now, edit.answers)
            if (merged.clashes.isNotEmpty()) throw NeedsAnswer(merged.clashes)
            merged.record
        }
        val kept = stored?.let { old ->
            record.order.copy(deliveryNoteNumber = old.deliveryNoteNumber, deliveryNoteYear = old.deliveryNoteYear,
                deliveryNoteSeq = old.deliveryNoteSeq, deliveryNoteSeries = old.deliveryNoteSeries,
                cancelledAt = old.cancelledAt,
                // The steps have their own way ([step]). A form can be older than what is stored.
                bestaetigtAt = old.bestaetigtAt, unterwegsAt = old.unterwegsAt, geliefertAt = old.geliefertAt, invoiceId = old.invoiceId,
                // Level B: the internal note is changed only through setInternalNote.
                internalNote = old.internalNote)
        } ?: order.copy(internalNote = "")
        val returned = db.orderDao().upsert(kept)
        val id = if (order.id != 0L) order.id else returned
        db.orderLineItemDao().deleteForOrder(id)
        db.orderLineItemDao().upsertAll(record.lines.mapIndexed { index, item -> item.copy(orderId = id, position = index) })
        FormKeys.remember(db, formKey, "order", id)
        id
    }

    /** For something made from a stored order: either the order is there and not cancelled, and [make] runs, or [NotChanged] and nothing is stored. */
    suspend fun <T> from(orderId: Long, make: suspend () -> T): T = db.withTransaction {
        val order = db.orderDao().getById(orderId) ?: throw DeletedMeanwhile()
        if (order.isCancelled) throw FixedMeanwhile(order)
        make()
    }

    suspend fun delete(order: Order) = db.orderDao().delete(order)

    /**
     * „Rückgängig“ right after „Unterwegs“/„Geliefert“: takes back what this [step] has set, and nothing another app has reported.
     * A confirmation stays. Nothing else is written by those steps; stock ([de.chc.rechnung.einkauf.Lager.sync]) and delivery
     * note follow the dates on their next read. Cancelled since: it stays as it was, [FixedMeanwhile]. Returns the order as it is stored now.
     */
    suspend fun undo(step: Step): Order? = db.withTransaction {
        db.orderDao().getById(step.after.id)?.let {
            if (it.isCancelled) throw FixedMeanwhile(it)
            it.copy(
                unterwegsAt = if (step.before.unterwegsAt != step.after.unterwegsAt) step.before.unterwegsAt else it.unterwegsAt,
                geliefertAt = if (step.before.geliefertAt != step.after.geliefertAt) step.before.geliefertAt else it.geliefertAt
            ).also { back -> db.orderDao().upsert(back) }
        }
    }

    data class CancelResult(val newOrderId: Long, val draftInvoiceRemoved: Boolean, val issuedInvoiceId: Long?)

    /**
     * Cancels a fixed order and copies its content into a new, editable order (no stages, no invoice,
     * no delivery-note number). The linked invoice: a draft is removed; an issued invoice stays and is
     * reported back, since it has to be cancelled with a Storno by the user. There is one copy: an order that is cancelled
     * already is refused ([FixedMeanwhile]), one that is not there any more, too ([DeletedMeanwhile]).
     */
    suspend fun cancelAndCopy(orderId: Long, today: LocalDate = LocalDate.now()): CancelResult = db.withTransaction {
        val existing = db.orderDao().getWithLineItems(orderId) ?: throw DeletedMeanwhile()
        val order = existing.order
        if (order.isCancelled) throw FixedMeanwhile(order)
        val invoiceId = order.invoiceId
        // Inside the transaction: a failure later on must not leave the order without its draft invoice.
        val removed = invoiceId != null && draftInvoiceDiscard.discardIfDraft(invoiceId)
        db.orderDao().upsert(order.copy(cancelledAt = today, invoiceId = if (removed) null else order.invoiceId))
        val copy = order.copy(
            id = 0, orderDate = today, bestaetigtAt = null, unterwegsAt = null, geliefertAt = null, cancelledAt = null,
            internalNote = "", // Level B: an internal note belongs to its own document, never copied
            invoiceId = null, deliveryNoteNumber = null, deliveryNoteYear = null, deliveryNoteSeq = null, deliveryNoteSeries = ""
        )
        val newId = db.orderDao().upsert(copy)
        db.orderLineItemDao().upsertAll(existing.lineItems.map { it.copy(id = 0, orderId = newId) })
        // The offer this order came from follows the copy, so "Auftrag öffnen" leads to the live one.
        db.offerDao().getAll().filter { it.orderId == orderId }.forEach { db.offerDao().upsert(it.copy(orderId = newId)) }
        moveOrderProject.move(orderId, newId)
        CancelResult(newId, removed, if (invoiceId != null && !removed) invoiceId else null)
    }

    /**
     * The order's delivery-note number, assigned on first use: "LS-" + year-number (+ device series),
     * highest issued in that year and series + 1, so the series has no gaps. Asking again returns the
     * same number (a reprinted delivery note keeps it).
     */
    suspend fun deliveryNoteNumber(
        orderId: Long, series: String, today: java.time.LocalDate = java.time.LocalDate.now(),
        format: NumberFormat = NumberFormat.DELIVERY_NOTE_DEFAULT,
    ): String = db.withTransaction {
        if (db.orderDao().getById(orderId)?.deliveryNoteNumber == null) mayNumber()
        val order = db.orderDao().getById(orderId) ?: error("Order $orderId not found")
        order.deliveryNoteNumber?.let { return@withTransaction it }
        val (seq, number) = NumberFormats.firstFree(format, today.year,
            NumberFormats.next(format, db.orderDao().maxDeliveryNoteSeqForYear(today.year, series), db.orderDao().maxDeliveryNoteSeqAll(series), 1), series) {
            db.orderDao().countWithDeliveryNoteNumber(it) > 0
        }
        db.orderDao().upsert(order.copy(deliveryNoteNumber = number, deliveryNoteYear = today.year, deliveryNoteSeq = seq, deliveryNoteSeries = series))
        number
    }

    /**
     * Marks any subset of stages complete in one call — pass a date to mark
     * that stage done, leave it null to leave it as it was (not to clear
     * it). A date that is stored already is never overwritten. The first time [bestaetigtAt] becomes non-null on an order with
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
    ): Order = step(orderId, bestaetigtAt, unterwegsAt, geliefertAt, cancelledAt).after

    /** The order before and after [step]. */
    class Step(val before: Order, val after: Order)

    /** [markStages], with what „Rückgängig“ needs ([undo]). A cancelled order takes no step and gets no invoice: [FixedMeanwhile]. */
    suspend fun step(
        orderId: Long,
        bestaetigtAt: LocalDate? = null,
        unterwegsAt: LocalDate? = null,
        geliefertAt: LocalDate? = null,
        cancelledAt: LocalDate? = null
    ): Step = db.withTransaction {
        val existing = db.orderDao().getWithLineItems(orderId) ?: throw DeletedMeanwhile()
        val order = existing.order
        if (order.isCancelled && (bestaetigtAt ?: unterwegsAt ?: geliefertAt) != null) throw FixedMeanwhile(order)
        val needsInvoice = bestaetigtAt != null && order.bestaetigtAt == null && order.invoiceId == null
        var updated = order.copy(
            bestaetigtAt = order.bestaetigtAt ?: bestaetigtAt,
            unterwegsAt = order.unterwegsAt ?: unterwegsAt,
            geliefertAt = order.geliefertAt ?: geliefertAt,
            cancelledAt = order.cancelledAt ?: cancelledAt
        )
        if (needsInvoice) {
            val customer = db.customerDao().getById(order.customerId) ?: error("Customer ${order.customerId} not found")
            val templateId = db.invoiceTemplateDao().getDefault()?.id ?: error("No default Vordruck configured")
            val invoiceId = draftInvoiceFromOrder.create(updated, existing.lineItems, customer, templateId)
            updated = updated.copy(invoiceId = invoiceId)
        }
        db.orderDao().upsert(updated)
        Step(order, updated)
    }
}
