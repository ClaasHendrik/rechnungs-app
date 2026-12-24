package de.chc.rechnung.verbund

import android.os.Bundle
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.einkauf.Lager
import de.chc.rechnung.einkauf.StockItem
import de.chc.rechnung.einkauf.StockMovement
import de.chc.verbund.KontorEinkaufContract as E
import de.chc.verbund.KontorLagerContract as C
import de.chc.verbund.VerbundPaging
import de.chc.rechnung.domain.Amounts
import kotlinx.coroutines.runBlocking
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.format.DateTimeFormatter
import kotlin.math.ceil

/**
 * Kontor's side of Lager (Z, contract by S: [C]). Every read first books what documents changed ([Lager.sync]), so the
 * numbers are always current. Writes answer through [E.okJson]/[E.errorJson], never with an exception.
 */
object KontorLagerHandlers {
    val METHODS = setOf(C.STOCK, C.MOVEMENTS, C.REORDER_SUGGESTION, C.SET_TRACKED, C.CORRECT)

    private val df = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private fun qty(d: Double) = BigDecimal.valueOf(d).setScale(3, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString().let { if (it == "-0") "0" else it }
    private fun money(d: Double) = BigDecimal.valueOf(d).setScale(2, RoundingMode.HALF_UP).toPlainString()
    private fun num(s: String?): Double? = Amounts.fromWire(s)
    private fun notANumber(s: String?, what: String) = if (Amounts.isAbsurd(s)) Amounts.absurdMessage(what) else "$what ist keine Zahl."

    fun call(app: RechnungApp, method: String, arg: String?, extras: Bundle? = null): Bundle? = runBlocking {
        if (method !in METHODS) return@runBlocking null
        val db = app.database
        try {
            // The lists can be asked for in pages ([VerbundPaging]); the stock is booked once, for the first page.
            val page = VerbundPaging.request(extras)
            if (page == null || page.after == 0L) Lager.sync(db)
            when (method) {
                C.STOCK -> {
                    val items = db.lagerDao().items().associateBy { it.productId }
                    val products = db.productDao().getAll().filter { if (arg == "all") it.productUse.isBought || items[it.id]?.tracked == true else items[it.id]?.tracked == true }
                    page?.let { VerbundPaging.pageOf(it, products, { x -> x.id }, { x -> first(C.stocksJson(listOf(stock(app, x, items[x.id])))) }) }
                        ?: E.bundle(C.stocksJson(products.map { stock(app, it, items[it.id]) }))
                }
                C.MOVEMENTS -> {
                    val id = arg?.toLongOrNull() ?: return@runBlocking E.bundle(C.movementsJson(emptyList()))
                    val all = db.lagerDao().movements(id)
                    page?.let { VerbundPaging.pageOf(it, all, { m -> m.id }, { m -> first(C.movementsJson(listOf(movement(app, m)))) }) }
                        ?: E.bundle(C.movementsJson(all.map { movement(app, it) }))
                }
                C.REORDER_SUGGESTION -> {
                    val all = reorder(app)
                    page?.let { VerbundPaging.pageOf(it, all, { r -> r.productId }, { r -> first(C.reorderJson(listOf(r))) }) }
                        ?: E.bundle(C.reorderJson(all))
                }
                C.SET_TRACKED -> {
                    val t = C.tracking(arg) ?: return@runBlocking E.bundle(E.errorJson(KontorEinkaufHandlers.INCOMPLETE))
                    val p = db.productDao().getById(t.productId) ?: return@runBlocking E.bundle(E.errorJson("Der Artikel wurde in Kontor nicht gefunden."))
                    val min = t.minStock?.takeIf { it.isNotBlank() }?.let { num(it) ?: return@runBlocking E.bundle(E.errorJson(notANumber(it, "Der Mindestbestand"))) }
                    if (min != null && min < 0) return@runBlocking E.bundle(E.errorJson("Der Mindestbestand darf nicht negativ sein."))
                    Lager.setTracked(db, p.id, t.tracked, min)
                    E.bundle(E.okJson(C.stockJson(stock(app, p, db.lagerDao().item(p.id)))))
                }
                C.CORRECT -> {
                    val c = C.correction(arg) ?: return@runBlocking E.bundle(E.errorJson(KontorEinkaufHandlers.INCOMPLETE))
                    val p = db.productDao().getById(c.productId) ?: return@runBlocking E.bundle(E.errorJson("Der Artikel wurde in Kontor nicht gefunden."))
                    if (db.lagerDao().item(p.id)?.tracked != true) return@runBlocking E.bundle(E.errorJson("Für „${p.name}“ wird kein Bestand geführt."))
                    val q = num(c.newQuantity) ?: return@runBlocking E.bundle(E.errorJson(notANumber(c.newQuantity, "Der gezählte Bestand")))
                    if (c.note.isBlank()) return@runBlocking E.bundle(E.errorJson("Bitte geben Sie einen Grund für die Korrektur an."))
                    Lager.correct(db, p.id, q, c.note)
                    E.bundle(E.okJson(C.stockJson(stock(app, p, db.lagerDao().item(p.id)))))
                }
                else -> null
            }
        } catch (e: Exception) {
            android.util.Log.w("KontorLager", "$method failed", e)
            E.bundle(E.errorJson("Kontor konnte das nicht ausführen. Bitte versuchen Sie es noch einmal."))
        }
    }

    /** The one row of a one-row list, as the contract writes it. */
    private fun first(json: String) = org.json.JSONArray(json).getJSONObject(0)

    private suspend fun stock(app: RechnungApp, p: de.chc.rechnung.data.Product, item: StockItem?): C.Stock {
        val q = app.database.lagerDao().stock(p.id)
        return C.Stock(p.id, p.name, p.unit, item?.tracked == true, qty(q), item?.minStock?.let(::qty),
            item?.tracked == true && Lager.below(q, item.minStock), item?.trackedSince?.toString())
    }

    private suspend fun movement(app: RechnungApp, m: StockMovement) =
        C.Movement(m.id, m.productId, m.date.toString(), qty(m.quantity), m.kind.name, m.documentKey, label(app, m.documentKey), m.note, m.createdAt)

    /** What the user reads for a document key. */
    suspend fun label(app: RechnungApp, key: String?): String {
        val db = app.database
        val (kind, idText) = key?.split(":", limit = 2)?.takeIf { it.size == 2 }?.let { it[0] to it[1] } ?: return ""
        val id = idText.toLongOrNull() ?: return ""
        return when (kind) {
            "po" -> db.einkaufDao().order(id)?.let { "Bestellung ${it.number}" } ?: "Bestellung (gelöscht)"
            "order" -> db.orderDao().getById(id)?.let { o ->
                o.deliveryNoteNumber?.let { "Lieferschein $it" } ?: "Auftrag vom ${o.orderDate.format(df)}"
            } ?: "Auftrag (gelöscht)"
            "invoice" -> db.invoiceDao().getById(id)?.let { "Rechnung ${it.invoiceNumber ?: "(Entwurf)"}" } ?: "Rechnung (gelöscht)"
            else -> ""
        }
    }

    private suspend fun reorder(app: RechnungApp): List<C.ReorderLine> {
        val db = app.database
        val items = db.lagerDao().items().filter { it.tracked && it.minStock != null }
        return items.mapNotNull { item ->
            val p = db.productDao().getById(item.productId) ?: return@mapNotNull null
            val q = db.lagerDao().stock(p.id)
            if (!Lager.below(q, item.minStock)) return@mapNotNull null
            val missing = item.minStock!! - q
            val src = db.einkaufDao().sourcesFor(p.id).firstOrNull { it.preferred }
            val packs = src?.let { ceil(missing / it.packQuantity.coerceAtLeast(1e-9) - 1e-9).toInt().coerceAtLeast(1) }
            C.ReorderLine(p.id, p.name, p.unit, qty(q), qty(item.minStock!!), qty(missing), src?.supplierId, src?.id,
                src?.supplierItemNumber.orEmpty(), src?.packUnit.orEmpty(), src?.packQuantity?.let(::qty) ?: "1",
                src?.purchasePriceNet?.let(::money), packs?.toString())
        }
    }
}
