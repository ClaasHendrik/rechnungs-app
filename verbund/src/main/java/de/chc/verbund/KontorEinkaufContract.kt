package de.chc.verbund

import android.os.Bundle
import org.json.JSONArray
import org.json.JSONObject

/**
 * Einkauf app ↔ Kontor (draft by S, 19.12.2026, on Z's schema 39: docs/einkauf/kontor-einkauf-tables-39.md).
 * Einkauf's data lives in Kontor's database (M #47, handover B1); the Einkauf app reads and writes it only through these
 * calls ([Verbund.call], signature permission). Kontor assigns ids and order numbers and checks every write.
 *
 * Wire format as in [KontorZeitenContract]: every answer is a Bundle with one string [KEY_JSON]; unknown methods
 * answer null (older Kontor → „Bitte Kontor aktualisieren“). Amounts and quantities are decimal strings („12.50“),
 * dates ISO („2026-12-19“), enums by Kontor's names (ContactRole, ProductUse, TaxRateType, PurchaseOrderStatus,
 * SplitKind). A write answers an [Answer]: the stored object, or a German message the app shows as it is.
 */
object KontorEinkaufContract {
    const val KEY_JSON = "json"

    // ---- reads ----------------------------------------------------------------------------------------------------
    /** Contacts with role LIEFERANT or BEIDES, with their details: [Supplier] list. */
    const val SUPPLIERS = "einkauf.suppliers"
    /** Contacts with role KUNDE only (to make one a supplier too): [Supplier] list without details. */
    const val CUSTOMERS_ONLY = "einkauf.customersOnly"
    /** Articles with use EINKAUF or BEIDES (arg "all" = every article, to mark one as bought too): [Article] list with sources. */
    const val ARTICLES = "einkauf.products"
    /** Purchase orders, newest first, with lines: [Order] list. arg = id → one [Order] or null. */
    const val ORDERS = "einkauf.orders"
    /** Received supplier invoices (Kontor's inbox) with their lines and splits: [ReceivedInvoice] list. */
    const val RECEIVED_INVOICES = "einkauf.receivedInvoices"
    /** The number the next order of a year would get (preview only; arg = year or null for this year): [NextNumber]. */
    const val NEXT_ORDER_NUMBER = "einkauf.nextOrderNumber"

    // ---- writes (arg = request JSON, answer = [Answer]) ----------------------------------------------------------
    /** [Supplier] (id 0 = new contact with role LIEFERANT; an existing KUNDE becomes BEIDES) → stored [Supplier]. */
    const val SAVE_SUPPLIER = "einkauf.saveSupplier"
    /** Article fields the Einkauf app may change: [ArticleUse] → stored [Article]. A new article: id 0. */
    const val SAVE_ARTICLE = "einkauf.saveArticle"
    /** [Source] (id 0 = new; preferred clears the others and sets the article's purchase price) → stored [Source]. */
    const val SAVE_SOURCE = "einkauf.saveSource"
    /** arg = source id → [Answer] with value `{"id": n}`. */
    const val DELETE_SOURCE = "einkauf.deleteSource"
    /** [Order] with lines (number, year and ids are Kontor's; a new order gets the next number) → stored [Order]. */
    const val SAVE_ORDER = "einkauf.saveOrder"
    /** [StatusChange] (only STORNIERT, or back from STORNIERT; the rest follows from receipts) → stored [Order]. */
    const val SET_ORDER_STATUS = "einkauf.setOrderStatus"
    /** [Receipt] (received quantity per line id, total so far, not the difference) → stored [Order]. */
    const val RECEIVE = "einkauf.receive"
    /** [Assignment] („Zur Bestellung zuordnen“ for the whole invoice; orderId null = remove) → stored [ReceivedInvoice]. */
    const val ASSIGN_INVOICE = "einkauf.assignInvoice"
    /** [Splits] (replaces all splits of the invoice) → stored [ReceivedInvoice]. */
    const val SAVE_SPLITS = "einkauf.saveSplits"
    /**
     * A file opened in the Einkauf app goes to Kontor's inbox, the same way as Kontor's own import. The file travels
     * in the call's extras: [EXTRA_FILE] (ParcelFileDescriptor, read-only) and [EXTRA_FILE_NAME]; arg is unused.
     * Answer: stored [ReceivedInvoice], or the message Kontor's own import shows (e.g. „Keine E-Rechnung erkannt“).
     */
    const val ADD_RECEIVED_FILE = "einkauf.addReceivedFile"
    const val EXTRA_FILE = "file"
    const val EXTRA_FILE_NAME = "fileName"
    /**
     * The order as PDF in Kontor's document look (logo, company data stay in Kontor). arg = order id. The result Bundle
     * carries [EXTRA_FILE] (read-only ParcelFileDescriptor) and [EXTRA_FILE_NAME] („Bestellung-B-2026-003.pdf“), or
     * only [KEY_JSON] with an error [Answer] when the order is missing. Added by Z 19.12. (S's proposal).
     */
    const val ORDER_PDF = "einkauf.orderPdf"

    // ---- types ----------------------------------------------------------------------------------------------------
    /** Optional supplier data (table supplier_details). */
    data class SupplierDetails(
        val ourCustomerNumber: String = "", val orderEmail: String = "", val orderPhone: String = "",
        val minOrderNet: String? = null, val deliveryDays: Int? = null, val paymentTermsDays: Int? = null, val notes: String = "",
        /** Ansprechpartner and Lieferbedingungen (free text), handover C1 – added by Z 19.12. */
        val contactPerson: String = "", val deliveryTerms: String = "",
    )
    /** A contact as the Einkauf screens need it (table customers + supplier_details). Bank data: only the optional IBAN (schema 43). */
    data class Supplier(
        val id: Long, val number: String = "", val name: String,
        val street: String = "", val houseNumber: String = "", val postalCode: String = "", val city: String = "",
        val country: String = "Deutschland", val email: String = "", val phone: String = "", val vatId: String = "",
        val notes: String = "", val role: String = "LIEFERANT", val draft: Boolean = false,
        val details: SupplierDetails? = null,
        /** Schema 43, optional. null = not sent (an older Einkauf app) → Kontor keeps what it has. */
        val iban: String? = null,
    )
    /** Where an article can be bought (table product_sources). */
    data class Source(
        val id: Long, val productId: Long, val supplierId: Long, val supplierItemNumber: String = "",
        val purchasePriceNet: String, val packUnit: String = "", val packQuantity: String = "1",
        val preferred: Boolean = false, val priceDate: String? = null, val notes: String = "",
        /** Lieferzeit in days (C1). [lastPaidNet]/[lastPaidDate]: from assigned supplier invoices, set by Kontor only (C3). */
        val leadTimeDays: Int? = null, val lastPaidNet: String? = null, val lastPaidDate: String? = null,
    )
    /** An article (table products) with its sources; [purchasePriceNet] = price of the preferred source. */
    data class Article(
        val id: Long, val name: String, val description: String = "", val unit: String, val salesPriceNet: String,
        val taxRate: String, val use: String, val purchasePriceNet: String? = null, val sources: List<Source> = emptyList(),
    )
    /** The article fields the Einkauf app may write. Sales price and catalogue stay Kontor's. */
    data class ArticleUse(
        val id: Long, val name: String, val unit: String, val taxRate: String, val use: String = "EINKAUF", val description: String = "",
    )
    data class OrderLine(
        val id: Long = 0, val position: Int, val productId: Long? = null, val description: String, val quantity: String,
        val unit: String, val unitPriceNet: String, val taxRate: String, val receivedQuantity: String = "0",
        /** The supplier's article number, prefilled from the source, printed on the order (C1). */
        val supplierItemNumber: String = "",
    )
    /** A purchase order (tables purchase_orders + purchase_order_lines). [number] is empty until Kontor stored it. */
    data class Order(
        val id: Long, val number: String = "", val supplierId: Long, val orderDate: String, val expectedDate: String? = null,
        val status: String = "BESTELLT", val notes: String = "", val lines: List<OrderLine> = emptyList(),
        val createdAt: Long = 0, val updatedAt: Long = 0,
    )
    /** One line of a received invoice as Kontor read it from the file (index = position in the file, from 0). */
    data class InvoiceLine(
        val index: Int, val description: String, val quantity: String = "", val unit: String = "",
        val netAmount: String, val taxRate: String = "",
    )
    /** Per-line split (table received_invoice_splits). No split for a line = not decided yet. */
    data class Split(val lineIndex: Int, val kind: String, val purchaseOrderId: Long? = null, val suggested: Boolean = false)
    /**
     * A received supplier invoice (table received_invoices). [supplierId] = the contact Kontor matched by tax id or
     * name (null = none); [lines] as read from the file (empty if the file has none).
     */
    data class ReceivedInvoice(
        val id: Long, val sellerName: String, val sellerTaxId: String = "", val number: String,
        val issueDate: String? = null, val dueDate: String? = null, val grandTotal: String? = null, val currency: String = "EUR",
        val isCreditNote: Boolean = false, val paid: Boolean = false, val purchaseOrderId: Long? = null, val supplierId: Long? = null,
        val lines: List<InvoiceLine> = emptyList(), val splits: List<Split> = emptyList(),
        /** C4.3: Kontor's suggestion for the open order this invoice belongs to (null = none, or already assigned). */
        val suggestion: OrderSuggestion? = null,
    )
    /**
     * C4.3 (Claas 20.12.2026): a suggestion only – the user confirms in the app. [notes] = calm differences in
     * quantity or price, German, shown as they are (empty = matches the order).
     */
    data class OrderSuggestion(val orderId: Long, val orderNumber: String, val reason: String, val notes: List<String> = emptyList())
    data class NextNumber(val year: Int, val number: String)
    data class StatusChange(val orderId: Long, val status: String)
    data class Receipt(val orderId: Long, val received: Map<Long, String>)
    data class Assignment(val invoiceId: Long, val orderId: Long?)
    data class Splits(val invoiceId: Long, val splits: List<Split>)
    /** Answer to a write: the stored object, or [error] (German, shown as it is). */
    data class Answer<T>(val value: T?, val error: String? = null) { val ok get() = value != null && error == null }

    // ---- JSON helpers ---------------------------------------------------------------------------------------------
    fun bundle(json: String) = Bundle().apply { putString(KEY_JSON, json) }
    fun json(b: Bundle?): String? = b?.getString(KEY_JSON)

    private fun JSONObject.str(k: String) = if (has(k) && !isNull(k)) getString(k) else ""
    private fun JSONObject.strOrNull(k: String) = if (has(k) && !isNull(k)) getString(k) else null
    private fun JSONObject.longOrNull(k: String) = if (has(k) && !isNull(k)) getLong(k) else null
    private fun JSONObject.intOrNull(k: String) = if (has(k) && !isNull(k)) getInt(k) else null
    private fun Any?.orNull(): Any = this ?: JSONObject.NULL
    private fun <T> listOf(a: JSONArray?, f: (JSONObject) -> T): List<T> = if (a == null) emptyList() else (0 until a.length()).map { f(a.getJSONObject(it)) }
    private fun <T> list(json: String?, f: (JSONObject) -> T): List<T> = runCatching { listOf(JSONArray(json ?: return emptyList()), f) }.getOrDefault(emptyList())
    private fun <T> one(json: String?, f: (JSONObject) -> T): T? = runCatching { f(JSONObject(json ?: return null)) }.getOrNull()
    private fun <T> array(items: List<T>, f: (T) -> JSONObject) = JSONArray(items.map(f))

    // ---- supplier ---------------------------------------------------------------------------------------------------
    private fun detailsJson(d: SupplierDetails) = JSONObject().put("ourCustomerNumber", d.ourCustomerNumber).put("orderEmail", d.orderEmail)
        .put("orderPhone", d.orderPhone).put("minOrderNet", d.minOrderNet.orNull()).put("deliveryDays", d.deliveryDays.orNull())
        .put("paymentTermsDays", d.paymentTermsDays.orNull()).put("notes", d.notes)
        .put("contactPerson", d.contactPerson).put("deliveryTerms", d.deliveryTerms)
    private fun details(o: JSONObject) = SupplierDetails(o.str("ourCustomerNumber"), o.str("orderEmail"), o.str("orderPhone"),
        o.strOrNull("minOrderNet"), o.intOrNull("deliveryDays"), o.intOrNull("paymentTermsDays"), o.str("notes"),
        o.str("contactPerson"), o.str("deliveryTerms"))
    private fun supplierObj(s: Supplier) = JSONObject().put("id", s.id).put("number", s.number).put("name", s.name)
        .put("street", s.street).put("houseNumber", s.houseNumber).put("postalCode", s.postalCode).put("city", s.city)
        .put("country", s.country).put("email", s.email).put("phone", s.phone).put("vatId", s.vatId).put("notes", s.notes)
        .put("role", s.role).put("draft", s.draft).put("details", s.details?.let(::detailsJson).orNull())
        .apply { s.iban?.let { put("iban", it) } }
    private fun supplierOf(o: JSONObject) = Supplier(o.getLong("id"), o.str("number"), o.str("name"), o.str("street"), o.str("houseNumber"),
        o.str("postalCode"), o.str("city"), o.str("country").ifBlank { "Deutschland" }, o.str("email"), o.str("phone"), o.str("vatId"),
        o.str("notes"), o.str("role").ifBlank { "LIEFERANT" }, o.optBoolean("draft"), o.optJSONObject("details")?.let(::details),
        iban = if (o.has("iban")) o.str("iban") else null)
    fun supplierJson(s: Supplier) = supplierObj(s).toString()
    fun supplier(json: String?) = one(json, ::supplierOf)
    fun suppliersJson(s: List<Supplier>) = array(s, ::supplierObj).toString()
    fun suppliers(json: String?) = list(json, ::supplierOf)

    // ---- articles and sources -------------------------------------------------------------------------------------
    private fun sourceObj(s: Source) = JSONObject().put("id", s.id).put("productId", s.productId).put("supplierId", s.supplierId)
        .put("supplierItemNumber", s.supplierItemNumber).put("purchasePriceNet", s.purchasePriceNet).put("packUnit", s.packUnit)
        .put("packQuantity", s.packQuantity).put("preferred", s.preferred).put("priceDate", s.priceDate.orNull()).put("notes", s.notes)
        .put("leadTimeDays", s.leadTimeDays.orNull()).put("lastPaidNet", s.lastPaidNet.orNull()).put("lastPaidDate", s.lastPaidDate.orNull())
    private fun sourceOf(o: JSONObject) = Source(o.getLong("id"), o.getLong("productId"), o.getLong("supplierId"), o.str("supplierItemNumber"),
        o.str("purchasePriceNet"), o.str("packUnit"), o.str("packQuantity").ifBlank { "1" }, o.optBoolean("preferred"), o.strOrNull("priceDate"), o.str("notes"),
        o.intOrNull("leadTimeDays"), o.strOrNull("lastPaidNet"), o.strOrNull("lastPaidDate"))
    fun sourceJson(s: Source) = sourceObj(s).toString()
    fun source(json: String?) = one(json, ::sourceOf)

    private fun articleObj(a: Article) = JSONObject().put("id", a.id).put("name", a.name).put("description", a.description).put("unit", a.unit)
        .put("salesPriceNet", a.salesPriceNet).put("taxRate", a.taxRate).put("use", a.use).put("purchasePriceNet", a.purchasePriceNet.orNull())
        .put("sources", array(a.sources, ::sourceObj))
    private fun articleOf(o: JSONObject) = Article(o.getLong("id"), o.str("name"), o.str("description"), o.str("unit"), o.str("salesPriceNet"),
        o.str("taxRate"), o.str("use"), o.strOrNull("purchasePriceNet"), listOf(o.optJSONArray("sources"), ::sourceOf))
    fun articleJson(a: Article) = articleObj(a).toString()
    fun article(json: String?) = one(json, ::articleOf)
    fun articlesJson(a: List<Article>) = array(a, ::articleObj).toString()
    fun articles(json: String?) = list(json, ::articleOf)

    fun articleUseJson(a: ArticleUse) = JSONObject().put("id", a.id).put("name", a.name).put("unit", a.unit).put("taxRate", a.taxRate)
        .put("use", a.use).put("description", a.description).toString()
    fun articleUse(json: String?) = one(json) { ArticleUse(it.getLong("id"), it.str("name"), it.str("unit"), it.str("taxRate"), it.str("use").ifBlank { "EINKAUF" }, it.str("description")) }

    // ---- orders -----------------------------------------------------------------------------------------------------
    private fun lineObj(l: OrderLine) = JSONObject().put("id", l.id).put("position", l.position).put("productId", l.productId.orNull())
        .put("description", l.description).put("quantity", l.quantity).put("unit", l.unit).put("unitPriceNet", l.unitPriceNet)
        .put("taxRate", l.taxRate).put("receivedQuantity", l.receivedQuantity).put("supplierItemNumber", l.supplierItemNumber)
    private fun lineOf(o: JSONObject) = OrderLine(o.optLong("id"), o.optInt("position"), o.longOrNull("productId"), o.str("description"),
        o.str("quantity"), o.str("unit"), o.str("unitPriceNet"), o.str("taxRate"), o.str("receivedQuantity").ifBlank { "0" }, o.str("supplierItemNumber"))
    private fun orderObj(r: Order) = JSONObject().put("id", r.id).put("number", r.number).put("supplierId", r.supplierId)
        .put("orderDate", r.orderDate).put("expectedDate", r.expectedDate.orNull()).put("status", r.status).put("notes", r.notes)
        .put("lines", array(r.lines, ::lineObj)).put("createdAt", r.createdAt).put("updatedAt", r.updatedAt)
    private fun orderOf(o: JSONObject) = Order(o.getLong("id"), o.str("number"), o.getLong("supplierId"), o.getString("orderDate"),
        o.strOrNull("expectedDate"), o.str("status").ifBlank { "BESTELLT" }, o.str("notes"), listOf(o.optJSONArray("lines"), ::lineOf),
        o.optLong("createdAt"), o.optLong("updatedAt"))
    fun orderJson(r: Order) = orderObj(r).toString()
    fun order(json: String?) = one(json, ::orderOf)
    fun ordersJson(r: List<Order>) = array(r, ::orderObj).toString()
    fun orders(json: String?) = list(json, ::orderOf)

    fun nextNumberJson(n: NextNumber) = JSONObject().put("year", n.year).put("number", n.number).toString()
    fun nextNumber(json: String?) = one(json) { NextNumber(it.getInt("year"), it.getString("number")) }

    fun statusChangeJson(c: StatusChange) = JSONObject().put("orderId", c.orderId).put("status", c.status).toString()
    fun statusChange(json: String?) = one(json) { StatusChange(it.getLong("orderId"), it.getString("status")) }

    fun receiptJson(r: Receipt) = JSONObject().put("orderId", r.orderId)
        .put("received", JSONArray(r.received.map { (id, q) -> JSONObject().put("lineId", id).put("quantity", q) })).toString()
    fun receipt(json: String?) = one(json) { o ->
        Receipt(o.getLong("orderId"), listOf(o.optJSONArray("received")) { it.getLong("lineId") to it.getString("quantity") }.toMap())
    }

    // ---- received invoices ------------------------------------------------------------------------------------------
    private fun invoiceLineObj(l: InvoiceLine) = JSONObject().put("index", l.index).put("description", l.description).put("quantity", l.quantity)
        .put("unit", l.unit).put("netAmount", l.netAmount).put("taxRate", l.taxRate)
    private fun invoiceLineOf(o: JSONObject) = InvoiceLine(o.getInt("index"), o.str("description"), o.str("quantity"), o.str("unit"), o.str("netAmount"), o.str("taxRate"))
    private fun splitObj(s: Split) = JSONObject().put("lineIndex", s.lineIndex).put("kind", s.kind).put("purchaseOrderId", s.purchaseOrderId.orNull()).put("suggested", s.suggested)
    private fun splitOf(o: JSONObject) = Split(o.getInt("lineIndex"), o.getString("kind"), o.longOrNull("purchaseOrderId"), o.optBoolean("suggested"))
    private fun receivedObj(r: ReceivedInvoice) = JSONObject().put("id", r.id).put("sellerName", r.sellerName).put("sellerTaxId", r.sellerTaxId)
        .put("number", r.number).put("issueDate", r.issueDate.orNull()).put("dueDate", r.dueDate.orNull()).put("grandTotal", r.grandTotal.orNull())
        .put("currency", r.currency).put("isCreditNote", r.isCreditNote).put("paid", r.paid).put("purchaseOrderId", r.purchaseOrderId.orNull())
        .put("supplierId", r.supplierId.orNull()).put("lines", array(r.lines, ::invoiceLineObj)).put("splits", array(r.splits, ::splitObj))
        .put("suggestion", r.suggestion?.let(::suggestionObj).orNull())
    private fun suggestionObj(s: OrderSuggestion) = JSONObject().put("orderId", s.orderId).put("orderNumber", s.orderNumber)
        .put("reason", s.reason).put("notes", JSONArray(s.notes))
    private fun suggestionOf(o: JSONObject) = OrderSuggestion(o.getLong("orderId"), o.str("orderNumber"), o.str("reason"),
        o.optJSONArray("notes")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty())
    private fun receivedOf(o: JSONObject) = ReceivedInvoice(o.getLong("id"), o.str("sellerName"), o.str("sellerTaxId"), o.str("number"),
        o.strOrNull("issueDate"), o.strOrNull("dueDate"), o.strOrNull("grandTotal"), o.str("currency").ifBlank { "EUR" }, o.optBoolean("isCreditNote"),
        o.optBoolean("paid"), o.longOrNull("purchaseOrderId"), o.longOrNull("supplierId"),
        listOf(o.optJSONArray("lines"), ::invoiceLineOf), listOf(o.optJSONArray("splits"), ::splitOf),
        o.optJSONObject("suggestion")?.let(::suggestionOf))
    fun receivedInvoiceJson(r: ReceivedInvoice) = receivedObj(r).toString()
    fun receivedInvoice(json: String?) = one(json, ::receivedOf)
    fun receivedInvoicesJson(r: List<ReceivedInvoice>) = array(r, ::receivedObj).toString()
    fun receivedInvoices(json: String?) = list(json, ::receivedOf)

    fun assignmentJson(a: Assignment) = JSONObject().put("invoiceId", a.invoiceId).put("orderId", a.orderId.orNull()).toString()
    fun assignment(json: String?) = one(json) { Assignment(it.getLong("invoiceId"), it.longOrNull("orderId")) }

    fun splitsJson(s: Splits) = JSONObject().put("invoiceId", s.invoiceId).put("splits", array(s.splits, ::splitObj)).toString()
    fun splits(json: String?) = one(json) { Splits(it.getLong("invoiceId"), listOf(it.optJSONArray("splits"), ::splitOf)) }

    // ---- answers to writes ------------------------------------------------------------------------------------------
    /** Kontor: the stored object as JSON ([valueJson] from one of the `…Json` functions above). */
    fun okJson(valueJson: String) = JSONObject().put("ok", true).put("value", JSONObject(valueJson)).toString()
    /** Kontor: a refusal with a calm German message. */
    fun errorJson(message: String) = JSONObject().put("ok", false).put("error", message).toString()
    /** Einkauf app: reads an answer; null JSON = Kontor did not answer (missing or too old). */
    fun <T> answer(json: String?, decode: (String) -> T?): Answer<T> {
        if (json == null) return Answer(null, NO_ANSWER)
        return try {
            val o = JSONObject(json)
            if (!o.optBoolean("ok")) Answer(null, o.str("error").ifBlank { UNCLEAR })
            else {
                val v: T? = decode(o.getJSONObject("value").toString())
                if (v != null) Answer(v, null) else Answer(null, UNCLEAR)
            }
        } catch (e: org.json.JSONException) {
            Answer(null, UNCLEAR)
        }
    }
    fun deletedJson(id: Long) = JSONObject().put("id", id).toString()
    fun deleted(json: String?): Long? = one(json) { it.getLong("id") }

    const val NO_ANSWER = "Kontor hat nicht geantwortet. Bitte prüfen Sie, ob Kontor installiert und aktuell ist."
    const val UNCLEAR = "Kontor hat nicht verständlich geantwortet. Bitte aktualisieren Sie Kontor und die App „Einkauf & Lager“."
}
