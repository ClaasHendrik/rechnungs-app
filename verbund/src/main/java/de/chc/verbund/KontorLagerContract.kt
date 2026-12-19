package de.chc.verbund

import org.json.JSONArray
import org.json.JSONObject

/**
 * Lager (Part D) in the app „Einkauf & Lager“ ↔ Kontor (draft by S, 19.12.2026, on Z's schema 39: `stock_items` +
 * append-only `stock_movements`; Kontor books document differences itself, see Kontor's `einkauf/Lager.kt`).
 * Same wire format and answers as [KontorEinkaufContract] (Bundle `json`, decimal strings, ISO dates, enum names;
 * writes answer [KontorEinkaufContract.Answer] via `okJson`/`errorJson`). Kept in its own file so the two contracts
 * can grow without touching each other. Stocktake (Inventur) waits for the experts (F4) – nothing here for it.
 */
object KontorLagerContract {
    // ---- reads ----------------------------------------------------------------------------------------------------
    /** Stock per article: [Stock] list of articles with stock kept. arg "all" = every article, tracked or not (to switch one
     *  on; sold-only articles too, e.g. own production like firewood). */
    const val STOCK = "lager.stock"
    /** Movements of one article, newest first: arg = productId → [Movement] list. */
    const val MOVEMENTS = "lager.movements"
    /** Articles below their minimum, with what to order from the preferred source: [ReorderLine] list. */
    const val REORDER_SUGGESTION = "lager.reorderSuggestion"

    // ---- writes ---------------------------------------------------------------------------------------------------
    /** [Tracking] (keep stock on/off, minimum) → stored [Stock]. Switching on starts from today (no back-booking). */
    const val SET_TRACKED = "lager.setTracked"
    /** [Correction] (the counted NEW quantity; Kontor books the difference as KORREKTUR with the note) → stored [Stock]. */
    const val CORRECT = "lager.correct"

    // ---- types ----------------------------------------------------------------------------------------------------
    /**
     * One article's stock. [quantity] = sum of movements in the article's [unit]; [below] = under [minStock].
     * [trackedSince]: ISO date stock keeping was switched on (documents before it are not booked).
     */
    data class Stock(
        val productId: Long, val name: String, val unit: String, val tracked: Boolean, val quantity: String = "0",
        val minStock: String? = null, val below: Boolean = false, val trackedSince: String? = null,
    )
    /**
     * One movement. [kind] = WARENEINGANG / LIEFERUNG / RECHNUNG / KORREKTUR; [quantity] signed.
     * [documentKey] as Kontor stores it ("po:7", "order:12", "invoice:40", null for a correction);
     * [documentLabel] = what the user sees („Bestellung B-2026-003“, „Auftrag AU-2026-012“, „Rechnung RE-2026-040“).
     */
    data class Movement(
        val id: Long, val productId: Long, val date: String, val quantity: String, val kind: String,
        val documentKey: String? = null, val documentLabel: String = "", val note: String = "", val createdAt: Long = 0,
    )
    data class Tracking(val productId: Long, val tracked: Boolean, val minStock: String? = null)
    data class Correction(val productId: Long, val newQuantity: String, val note: String = "")
    /**
     * Reorder hint: [missing] = minimum − stock (in the article's unit). [packs] = how many packs of the preferred
     * source cover it (rounded up; null without a source). Source fields empty when the article has no preferred source.
     */
    data class ReorderLine(
        val productId: Long, val name: String, val unit: String, val quantity: String, val minStock: String, val missing: String,
        val supplierId: Long? = null, val sourceId: Long? = null, val supplierItemNumber: String = "", val packUnit: String = "",
        val packQuantity: String = "1", val purchasePriceNet: String? = null, val packs: String? = null,
    )

    // ---- JSON -----------------------------------------------------------------------------------------------------
    private fun JSONObject.str(k: String) = if (has(k) && !isNull(k)) getString(k) else ""
    private fun JSONObject.strOrNull(k: String) = if (has(k) && !isNull(k)) getString(k) else null
    private fun JSONObject.longOrNull(k: String) = if (has(k) && !isNull(k)) getLong(k) else null
    private fun Any?.orNull(): Any = this ?: JSONObject.NULL
    private fun <T> list(json: String?, f: (JSONObject) -> T): List<T> =
        runCatching { JSONArray(json ?: return emptyList()).let { a -> (0 until a.length()).map { f(a.getJSONObject(it)) } } }.getOrDefault(emptyList())
    private fun <T> one(json: String?, f: (JSONObject) -> T): T? = runCatching { f(JSONObject(json ?: return null)) }.getOrNull()

    private fun stockObj(s: Stock) = JSONObject().put("productId", s.productId).put("name", s.name).put("unit", s.unit).put("tracked", s.tracked)
        .put("quantity", s.quantity).put("minStock", s.minStock.orNull()).put("below", s.below).put("trackedSince", s.trackedSince.orNull())
    private fun stockOf(o: JSONObject) = Stock(o.getLong("productId"), o.str("name"), o.str("unit"), o.optBoolean("tracked"),
        o.str("quantity").ifBlank { "0" }, o.strOrNull("minStock"), o.optBoolean("below"), o.strOrNull("trackedSince"))
    fun stockJson(s: Stock) = stockObj(s).toString()
    fun stock(json: String?) = one(json, ::stockOf)
    fun stocksJson(s: List<Stock>) = JSONArray(s.map(::stockObj)).toString()
    fun stocks(json: String?) = list(json, ::stockOf)

    private fun movementObj(m: Movement) = JSONObject().put("id", m.id).put("productId", m.productId).put("date", m.date).put("quantity", m.quantity)
        .put("kind", m.kind).put("documentKey", m.documentKey.orNull()).put("documentLabel", m.documentLabel).put("note", m.note).put("createdAt", m.createdAt)
    fun movementsJson(m: List<Movement>) = JSONArray(m.map(::movementObj)).toString()
    fun movements(json: String?) = list(json) { Movement(it.getLong("id"), it.getLong("productId"), it.getString("date"), it.getString("quantity"),
        it.getString("kind"), it.strOrNull("documentKey"), it.str("documentLabel"), it.str("note"), it.optLong("createdAt")) }

    fun trackingJson(t: Tracking) = JSONObject().put("productId", t.productId).put("tracked", t.tracked).put("minStock", t.minStock.orNull()).toString()
    fun tracking(json: String?) = one(json) { Tracking(it.getLong("productId"), it.getBoolean("tracked"), it.strOrNull("minStock")) }

    fun correctionJson(c: Correction) = JSONObject().put("productId", c.productId).put("newQuantity", c.newQuantity).put("note", c.note).toString()
    fun correction(json: String?) = one(json) { Correction(it.getLong("productId"), it.getString("newQuantity"), it.str("note")) }

    private fun reorderObj(r: ReorderLine) = JSONObject().put("productId", r.productId).put("name", r.name).put("unit", r.unit).put("quantity", r.quantity)
        .put("minStock", r.minStock).put("missing", r.missing).put("supplierId", r.supplierId.orNull()).put("sourceId", r.sourceId.orNull())
        .put("supplierItemNumber", r.supplierItemNumber).put("packUnit", r.packUnit).put("packQuantity", r.packQuantity)
        .put("purchasePriceNet", r.purchasePriceNet.orNull()).put("packs", r.packs.orNull())
    fun reorderJson(r: List<ReorderLine>) = JSONArray(r.map(::reorderObj)).toString()
    fun reorder(json: String?) = list(json) { ReorderLine(it.getLong("productId"), it.str("name"), it.str("unit"), it.str("quantity"), it.str("minStock"),
        it.str("missing"), it.longOrNull("supplierId"), it.longOrNull("sourceId"), it.str("supplierItemNumber"), it.str("packUnit"),
        it.str("packQuantity").ifBlank { "1" }, it.strOrNull("purchasePriceNet"), it.strOrNull("packs")) }
}
