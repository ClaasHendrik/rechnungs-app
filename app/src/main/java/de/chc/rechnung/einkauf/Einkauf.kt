package de.chc.rechnung.einkauf

import androidx.room.withTransaction
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.ContactRole
import de.chc.rechnung.data.Customer

/**
 * Einkauf rules kept by Kontor (schema 39). The Einkauf app calls these through the Verbund provider; Kontor assigns
 * ids and numbers, so the module never invents them.
 */
object Einkauf {

    fun orderNumber(year: Int, seq: Int) = "B-%04d-%03d".format(year, seq)

    suspend fun nextOrderNumber(db: AppDatabase, year: Int): Pair<Int, String> {
        val seq = (db.einkaufDao().maxSeq(year) ?: 0) + 1
        return seq to orderNumber(year, seq)
    }

    /** A contact becomes a supplier: KUNDE → BEIDES, LIEFERANT/BEIDES stay. */
    fun asSupplier(role: ContactRole) = if (role == ContactRole.KUNDE) ContactRole.BEIDES else role

    /** Saves contact + supplier details; a new contact gets role LIEFERANT, an existing customer becomes BEIDES. */
    suspend fun saveSupplier(db: AppDatabase, contact: Customer, details: SupplierDetails?, now: Long = System.currentTimeMillis()): Long =
        db.withTransaction {
            val existing = if (contact.id > 0) db.customerDao().getById(contact.id) else null
            val role = if (existing == null) asSupplier(if (contact.contactRole == ContactRole.KUNDE) ContactRole.LIEFERANT else contact.contactRole)
                else asSupplier(existing.contactRole)
            val id = db.customerDao().upsert(contact.copy(contactRole = role)).let { if (contact.id > 0) contact.id else it }
            if (details != null) db.einkaufDao().upsertSupplierDetails(details.copy(contactId = id, updatedAt = now))
            id
        }

    /** Saves a source; a preferred one clears the others and sets the article's purchase price. */
    suspend fun saveSource(db: AppDatabase, source: ProductSource): Long = db.withTransaction {
        val dao = db.einkaufDao()
        val id = dao.upsertSource(source).let { if (source.id > 0) source.id else it }
        if (source.preferred) {
            dao.clearPreferred(source.productId, id)
            db.productDao().getById(source.productId)?.let { p ->
                db.productDao().upsert(p.copy(purchasePriceNet = source.purchasePriceNet))
            }
        }
        id
    }

    /** Saves an order with its lines. A new order gets the next number of its order year. */
    suspend fun saveOrder(db: AppDatabase, order: PurchaseOrder, lines: List<PurchaseOrderLine>, now: Long = System.currentTimeMillis()): PurchaseOrder =
        db.withTransaction {
            val dao = db.einkaufDao()
            val stored = if (order.id > 0) {
                val old = dao.order(order.id) ?: error("order ${order.id} not found")
                // Number, year and sequence never change once given.
                order.copy(number = old.number, year = old.year, seq = old.seq, createdAt = old.createdAt, updatedAt = now)
            } else {
                val year = order.orderDate.year
                val (seq, number) = nextOrderNumber(db, year)
                order.copy(number = number, year = year, seq = seq, createdAt = now, updatedAt = now)
            }
            val id = dao.upsertOrder(stored).let { if (stored.id > 0) stored.id else it }
            dao.deleteLines(id)
            lines.forEachIndexed { i, l -> dao.upsertLine(l.copy(id = 0, orderId = id, position = i)) }
            val withStatus = stored.copy(id = id, status = statusAfterReceipt(stored.status, dao.lines(id)))
            if (withStatus.status != stored.status) dao.upsertOrder(withStatus)
            withStatus
        }

    /** Status from what arrived; STORNIERT stays. */
    fun statusAfterReceipt(current: PurchaseOrderStatus, lines: List<PurchaseOrderLine>): PurchaseOrderStatus = when {
        current == PurchaseOrderStatus.STORNIERT -> current
        lines.isNotEmpty() && lines.all { it.receivedQuantity >= it.quantity - 1e-9 } -> PurchaseOrderStatus.GELIEFERT
        lines.any { it.receivedQuantity > 1e-9 } -> PurchaseOrderStatus.TEILWEISE_GELIEFERT
        else -> PurchaseOrderStatus.BESTELLT
    }

    /** Books received quantities per line id and updates the status. */
    suspend fun receive(db: AppDatabase, orderId: Long, received: Map<Long, Double>, now: Long = System.currentTimeMillis()): PurchaseOrder =
        db.withTransaction {
            val dao = db.einkaufDao()
            val order = dao.order(orderId) ?: error("order $orderId not found")
            dao.lines(orderId).forEach { l -> received[l.id]?.let { q -> dao.upsertLine(l.copy(receivedQuantity = q.coerceAtLeast(0.0))) } }
            val updated = order.copy(status = statusAfterReceipt(order.status, dao.lines(orderId)), updatedAt = now)
            dao.upsertOrder(updated)
            updated
        }

    suspend fun cancel(db: AppDatabase, orderId: Long, now: Long = System.currentTimeMillis()) {
        val dao = db.einkaufDao()
        dao.order(orderId)?.let { dao.upsertOrder(it.copy(status = PurchaseOrderStatus.STORNIERT, updatedAt = now)) }
    }

    /**
     * C3: when a supplier invoice is assigned to an order, remember per source what was actually paid. An invoice line
     * belongs to an order line if it carries the supplier's article number in its text, else if its text equals the
     * line's description. Unit price = the line's net price, else line total / quantity. Lines without a match: nothing.
     */
    suspend fun rememberPaidPrices(db: AppDatabase, orderId: Long, invoice: de.chc.rechnung.einvoice.EInvoiceReader.Invoice, invoiceDate: java.time.LocalDate?) {
        val dao = db.einkaufDao()
        val order = dao.order(orderId) ?: return
        for (l in dao.lines(orderId)) {
            val productId = l.productId ?: continue
            val source = dao.sourcesFor(productId).firstOrNull { it.supplierId == order.supplierId } ?: continue
            val number = l.supplierItemNumber.ifBlank { source.supplierItemNumber }.trim()
            val hit = invoice.lines.firstOrNull { number.isNotEmpty() && it.name.contains(number, ignoreCase = true) }
                ?: invoice.lines.firstOrNull { it.name.trim().equals(l.description.trim(), ignoreCase = true) }
                ?: continue
            val unit = hit.netPrice ?: hit.lineTotal?.let { t -> hit.quantity?.takeIf { it.signum() != 0 }?.let { q -> t.divide(q, 4, java.math.RoundingMode.HALF_UP) } }
                ?: continue
            dao.upsertSource(source.copy(lastPaidNet = unit.toDouble(), lastPaidDate = invoiceDate ?: order.orderDate))
        }
    }

    /** Margin hint for an article: sales price net minus purchase price net, and percent of the sales price. */
    fun margin(salesNet: Double, purchaseNet: Double?): Pair<Double, Double>? =
        if (purchaseNet == null || salesNet <= 0.0) null else (salesNet - purchaseNet) to ((salesNet - purchaseNet) / salesNet * 100.0)

}
