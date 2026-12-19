package de.chc.rechnung.einkauf

import androidx.room.withTransaction
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.InvoiceStatus
import java.time.LocalDate
import kotlin.math.abs
import kotlinx.coroutines.flow.first

/**
 * Lager (Part D) kept by Kontor. Stock = sum of append-only movements. Documents book through [sync]: for every
 * tracked article it compares what each document *should* have booked with what it *has* booked and adds only the
 * difference – so a repeat never doubles, and un-delivering or a storno reverses by itself. [sync] runs before every
 * stock read, so no screen of Kontor needs to know about Lager.
 *
 * What a document should book (only articles with stock kept, only documents dated on/after `trackedSince`):
 * - purchase order `po:<id>`: + received quantity per line (also when cancelled later – the goods are there);
 * - Kontor order `order:<id>`: − quantity per line once it is delivered (geliefert), 0 otherwise or when cancelled;
 * - invoice `invoice:<id>`: − quantity per line when finalized, not imported, not a storno invoice and not made from
 *   an order (the order books it), 0 otherwise (a cancelled invoice gives its quantity back).
 * Stocktake rules wait for the experts (F4).
 */
object Lager {
    private const val EPS = 1e-9

    data class Booking(val key: String, val productId: Long, val date: LocalDate, val quantity: Double, val kind: StockKind)

    /** The quantities every document should have booked for the tracked articles. */
    suspend fun wanted(db: AppDatabase): List<Booking> {
        val items = db.lagerDao().items().filter { it.tracked }.associateBy { it.productId }
        if (items.isEmpty()) return emptyList()
        fun counts(productId: Long?, date: LocalDate) = productId != null && items[productId]?.let { !date.isBefore(it.trackedSince) } == true
        val out = mutableListOf<Booking>()
        val ek = db.einkaufDao()
        for (o in ek.allOrders()) for (l in ek.lines(o.id)) {
            if (counts(l.productId, o.orderDate) && l.receivedQuantity > EPS)
                out += Booking("po:${o.id}", l.productId!!, o.orderDate, l.receivedQuantity, StockKind.WARENEINGANG)
        }
        val orders = db.orderDao().observeAll().first()
        val invoiceFromOrder = orders.mapNotNull { it.invoiceId }.toSet()
        for (o in orders) {
            val delivered = o.geliefertAt ?: continue
            if (o.cancelledAt != null) continue
            for (l in db.orderLineItemDao().getForOrder(o.id)) if (counts(l.sourceProductId, delivered))
                out += Booking("order:${o.id}", l.sourceProductId!!, delivered, -l.quantity, StockKind.LIEFERUNG)
        }
        for (inv in db.invoiceDao().getAll()) {
            if (inv.status != InvoiceStatus.FINALIZED || inv.isImported || inv.isStornoInvoice || inv.id in invoiceFromOrder) continue
            for (l in db.invoiceLineItemDao().getForInvoice(inv.id)) if (counts(l.sourceProductId, inv.invoiceDate))
                out += Booking("invoice:${inv.id}", l.sourceProductId!!, inv.invoiceDate, -l.quantity, StockKind.RECHNUNG)
        }
        return out
    }

    /** Books the differences. Articles whose stock is no longer kept keep their history untouched. */
    suspend fun sync(db: AppDatabase, now: Long = System.currentTimeMillis()) = db.withTransaction {
        val tracked = db.lagerDao().items().filter { it.tracked }.map { it.productId }.toSet()
        val want = wanted(db).groupBy { it.key to it.productId }
        val have = db.lagerDao().documentMovements().filter { it.productId in tracked }.groupBy { it.documentKey!! to it.productId }
        for (k in want.keys + have.keys) {
            val w = want[k].orEmpty()
            val diff = w.sumOf { it.quantity } - have[k].orEmpty().sumOf { it.quantity }
            if (abs(diff) < EPS) continue
            val kind = w.firstOrNull()?.kind ?: have[k]!!.first().kind
            val date = w.firstOrNull()?.date ?: LocalDate.now()
            db.lagerDao().insert(StockMovement(productId = k.second, date = date, quantity = diff, kind = kind, documentKey = k.first,
                note = if (w.isEmpty()) "Rückbuchung" else "", createdAt = now))
        }
    }

    suspend fun setTracked(db: AppDatabase, productId: Long, tracked: Boolean, minStock: Double?, today: LocalDate = LocalDate.now(), now: Long = System.currentTimeMillis()) {
        val old = db.lagerDao().item(productId)
        db.lagerDao().upsertItem(StockItem(productId, tracked, minStock?.takeIf { it >= 0 },
            // Switching on (again) starts from today: older documents are not booked backwards.
            trackedSince = if (old != null && old.tracked && tracked) old.trackedSince else today, updatedAt = now))
    }

    /** Stocktake-free correction: the counted [newQuantity] becomes the stock; the difference is a KORREKTUR movement. */
    suspend fun correct(db: AppDatabase, productId: Long, newQuantity: Double, note: String, today: LocalDate = LocalDate.now(), now: Long = System.currentTimeMillis()): Double {
        sync(db, now)
        val diff = newQuantity - db.lagerDao().stock(productId)
        if (abs(diff) >= EPS) db.lagerDao().insert(StockMovement(productId = productId, date = today, quantity = diff, kind = StockKind.KORREKTUR, note = note.trim(), createdAt = now))
        return db.lagerDao().stock(productId)
    }

    fun below(stock: Double, minStock: Double?) = minStock != null && stock < minStock - EPS
}
