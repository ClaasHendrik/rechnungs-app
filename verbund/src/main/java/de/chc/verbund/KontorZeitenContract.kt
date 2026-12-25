package de.chc.verbund

import android.os.Bundle
import org.json.JSONArray
import org.json.JSONObject

/**
 * Zeiten app ↔ Kontor (S, agreed with Z #38, 18.12.2026). Calls go through [Verbund.call] (signature permission).
 * Every answer is a Bundle with one string [KEY_JSON]; unknown methods answer null (older app → „bitte aktualisieren“).
 * Data minimum (Z #38.4): only the fields the Zeiten screens show or need for the invoice draft – no bank or tax ids.
 * Amounts are decimal strings („85.00“), dates ISO („2026-12-18“), enums by name.
 */
object KontorZeitenContract {
    const val KEY_JSON = "json"

    /**
     * Added 19.12. (Z OK 01:30): open one record in Kontor from a sibling app. An activity intent to Kontor's package,
     * protected by the Verbund permission like the provider; Kontor checks the record exists, else it just opens.
     */
    const val ACTION_OPEN_RECORD = "de.chc.kontor.action.OPEN_RECORD"
    const val EXTRA_KIND = "kind"
    const val EXTRA_ID = "id"
    const val KIND_INVOICE = "invoice"
    const val KIND_OFFER = "offer"
    const val KIND_ORDER = "order"
    /** Added 19.12. (storyboard proposal 5): a received (supplier) invoice, opened from Einkauf & Lager. */
    const val KIND_RECEIVED_INVOICE = "received_invoice"

    // ---- Kontor answers (Kontor's provider) ------------------------------------------------------------------
    /** All customers: [Customer] list. */
    const val CUSTOMERS = "kontor.customers"
    /** Catalogue items with an hour unit: [Product] list. */
    const val PRODUCTS_HOURLY = "kontor.products.hourly"
    /** Offers: [Doc] list without lines; with arg = id: one [Doc] with lines (or null). */
    const val OFFERS = "kontor.offers"
    /** Orders: as [OFFERS]. */
    const val ORDERS = "kontor.orders"
    /** Invoices: [Invoice] list (no lines). */
    const val INVOICES = "kontor.invoices"
    /** Write: a draft invoice from a project's hours. Request [DraftRequest] in arg, answer [DraftResult]. Draft only. */
    const val DRAFT_FROM_PROJECT = "kontor.invoice.draftFromProject"

    // ---- Zeiten answers (Zeiten app's provider; Kontor's ZeitenSource reads these after the move, Z #38.2) ---------
    /** Projects, arg = customerId (or null for all): [ProjectInfo] list. */
    const val ZEITEN_PROJECTS = "zeiten.projects"
    /** Billable minutes not yet invoiced, over all projects: `{"minutes": n}`. */
    const val ZEITEN_OPEN_MINUTES = "zeiten.openMinutes"

    // ---- M #41 (Claas 19.12.): Zeiten's data lives in Kontor's database -------------------------------------------
    // The Zeiten app keeps its screens and DAO interfaces; its DAOs call [DAO] and Kontor runs the same call on its own
    // tables (de.chc.rechnung.zeiten.ZeitenDaoCalls, rows in ZeitenJson). Answer [KEY_JSON] = {"ok": value} or
    // {"error": German message}. Changes are announced on VerbundChanges.changedUri(kontor, "zeiten").
    /** One DAO call: arg = {"op": one of the ops below, …args}. */
    const val DAO = "zeiten.dao"
    /**
     * „Daten an Kontor zurückgeben“: arg = {"batchId", "mode": "rows", "projects", "entries"} (the app's own ids) or
     * {"batchId", "mode": "moved", "tookOverAt"} for data from an earlier take-over. Once per batchId, one transaction.
     * Answer "rows": {"ok": {"projects": n, "entries": n, "minutes": n}}; "moved": {"ok": Kontor's ZeitenTransfer summary}.
     */
    const val HANDBACK = "zeiten.handback"

    const val PROJECTS_ALL = "project.getAll"                    // → [Project]
    const val PROJECT_BY_ID = "project.getById"                  // id → Project | null
    const val PROJECT_FOR_OFFER = "project.forOffer"             // offerId → Project | null
    const val PROJECT_FOR_ORDER = "project.forOrder"             // orderId → Project | null
    const val PROJECTS_FOR_CUSTOMER = "project.forCustomer"      // customerId → [Project]
    const val PROJECTS_COUNT_FOR_CUSTOMER = "project.countForCustomer" // customerId → n
    const val PROJECT_UPSERT = "project.upsert"                  // row → id
    const val PROJECT_DELETE = "project.delete"                  // id
    const val ENTRIES_ALL = "entry.getAll"                       // → [TimeEntry]
    const val ENTRIES_FOR_PROJECT = "entry.forProject"           // projectId → [TimeEntry]
    const val ENTRY_BY_ID = "entry.getById"                      // id → TimeEntry | null
    const val ENTRIES_FOR_INVOICE = "entry.forInvoice"           // invoiceId → [TimeEntry]
    const val ENTRIES_RELEASE_INVOICE = "entry.releaseInvoice"   // invoiceId → n
    const val RECENT_WORKERS = "entry.recentWorkers"             // → [String]
    const val ENTRY_UPSERT = "entry.upsert"                      // row → id
    /** Added 19.12. (S): several rows in one go – Kontor saves all or none (a crew entry for several people). */
    const val ENTRIES_UPSERT_ALL = "entry.upsertAll"             // rows → [id]
    /**
     * Added for 772 (optional, inside a changed row of the two calls above): {"minutes", "invoiceId" | null} as the app last read that entry. If Kontor's own entry says
     * something else by now, nothing is stored and the answer is {"error", "changed": true}: the app reads again. An older Kontor ignores it, an older app does not send it.
     */
    const val SEEN = "seen"
    const val CHANGED = "changed"
    const val ENTRIES_MARK_BILLED = "entry.markBilled"           // ids, invoiceId → n
    const val ENTRY_DELETE = "entry.delete"                      // id

    const val NO_KONTOR = "Kontor ist nicht erreichbar. Bitte installieren oder aktualisieren Sie Kontor."
    /** After [NO_KONTOR], when a new record was sent and no answer came: Kontor may have stored it all the same. */
    const val MAYBE_SAVED = "Vielleicht ist der Eintrag schon gespeichert. Bitte sehen Sie in der Liste nach."
    const val NOT_SAVED = "Das hat gerade nicht geklappt. Bitte versuchen Sie es noch einmal."

    /**
     * Only plain sentences reach the user: a message that looks technical (an exception name, „For input string“,
     * Kotlin's „Failed requirement.“, no full stop at the end …) becomes [fallback]. Used on both ends, so an older
     * Kontor's raw text is calmed down in the app too.
     */
    fun calm(message: String?, fallback: String = NOT_SAVED): String {
        val m = message?.trim().orEmpty()
        val technical = m.isEmpty() || m.length > 300 || m == "Failed requirement." || m.startsWith("For input string") ||
            Regex("Exception|Error|java\\.|kotlin\\.|android\\.|org\\.json|\\bnull\\b|\\$|\\{|\\}").containsMatchIn(m) ||
            m.last() !in ".!?“\")"
        return if (technical) fallback else m
    }

    data class Customer(
        val id: Long, val number: String, val name: String, val city: String,
        /** Added 19.12. (optional): shown as „Beim Kunden: …“ on a project without its own site address. */
        val street: String = "", val houseNumber: String = "", val postalCode: String = "",
        /** Added 19.12. (optional): an incomplete customer cannot be chosen or invoiced (same rule as in Kontor). */
        val draft: Boolean = false,
    )
    data class Product(val id: Long, val name: String, val unit: String, val priceNet: String, val taxRate: String)
    data class Line(
        val position: Int, val description: String, val quantity: String, val unit: String,
        val unitPriceNet: String, val taxRate: String, val sourceProductId: Long?,
    )
    /** An offer or order. [number] = offer/order number; [invoiceId] only for orders already invoiced. */
    data class Doc(
        val id: Long, val number: String, val customerId: Long?, val date: String?, val status: String,
        val deliveryAddressEnabled: Boolean = false, val deliveryStreet: String = "", val deliveryHouseNumber: String = "",
        val deliveryPostalCode: String = "", val deliveryCity: String = "", val invoiceId: Long? = null,
        val lines: List<Line> = emptyList(),
        /** Added 19.12. (optional, old senders omit it): taken over as the project's notes. */
        val notes: String = "",
        /** Added 19.12. (optional, ISO dates): offer validity/answer, order confirmation/delivery – shown next to the hours. */
        val validUntil: String? = null, val acceptedAt: String? = null, val rejectedAt: String? = null,
        val confirmedAt: String? = null, val deliveredAt: String? = null,
    )
    data class Invoice(val id: Long, val number: String, val status: String, val date: String?, val customerId: Long?)
    data class DraftRequest(
        val projectId: Long, val projectName: String, val customerId: Long, val from: String, val to: String,
        val templateId: Long, val lines: List<Line>,
        val siteStreet: String = "", val siteHouseNumber: String = "", val sitePostalCode: String = "", val siteCity: String = "",
        val siteAddressEnabled: Boolean = false,
        /** Added 19.12. (S, optional): the hours on this draft – Kontor links them in the same step, so a draft never exists without its hours. */
        val entryIds: List<Long> = emptyList(),
    )
    data class DraftResult(val ok: Boolean, val invoiceId: Long? = null, val error: String? = null)
    data class ProjectInfo(
        val id: Long, val name: String, val customerId: Long?, val offerId: Long?, val orderId: Long?, val closed: Boolean,
        /** Added 19.12. (optional): the project's totals, for the customer's history in Kontor (Zeiten.Totals). */
        val minutes: Int = 0, val billableOpenMinutes: Int = 0, val billableOpenNet: String = "0", val billedMinutes: Int = 0, val internalMinutes: Int = 0,
        /** Added 19.12. (optional): ISO date of closing, creation time (ms, for „newest first“). */
        val closedAt: String? = null, val createdAt: Long = 0,
    )

    // ---- JSON mapping ---------------------------------------------------------------------------------------------
    fun bundle(json: String) = Bundle().apply { putString(KEY_JSON, json) }
    fun json(b: Bundle?): String? = b?.getString(KEY_JSON)

    private fun JSONObject.str(k: String) = if (has(k) && !isNull(k)) getString(k) else ""
    private fun JSONObject.strOrNull(k: String) = if (has(k) && !isNull(k)) getString(k) else null
    private fun JSONObject.longOrNull(k: String) = if (has(k) && !isNull(k)) getLong(k) else null
    private fun <T> list(json: String?, f: (JSONObject) -> T): List<T> =
        runCatching { JSONArray(json ?: return emptyList()).let { a -> (0 until a.length()).map { f(a.getJSONObject(it)) } } }.getOrDefault(emptyList())
    private fun <T> array(items: List<T>, f: (T) -> JSONObject) = JSONArray(items.map(f)).toString()

    fun customersJson(c: List<Customer>) = array(c) { JSONObject().put("id", it.id).put("number", it.number).put("name", it.name).put("city", it.city)
        .put("street", it.street).put("houseNumber", it.houseNumber).put("postalCode", it.postalCode).put("draft", it.draft) }
    fun customers(json: String?) = list(json) { Customer(it.getLong("id"), it.str("number"), it.str("name"), it.str("city"),
        it.str("street"), it.str("houseNumber"), it.str("postalCode"), it.optBoolean("draft")) }

    fun productsJson(p: List<Product>) = array(p) { JSONObject().put("id", it.id).put("name", it.name).put("unit", it.unit).put("priceNet", it.priceNet).put("taxRate", it.taxRate) }
    fun products(json: String?) = list(json) { Product(it.getLong("id"), it.str("name"), it.str("unit"), it.str("priceNet"), it.str("taxRate")) }

    private fun lineJson(l: Line) = JSONObject().put("position", l.position).put("description", l.description).put("quantity", l.quantity)
        .put("unit", l.unit).put("unitPriceNet", l.unitPriceNet).put("taxRate", l.taxRate).put("sourceProductId", l.sourceProductId ?: JSONObject.NULL)
    private fun line(o: JSONObject) = Line(o.optInt("position"), o.str("description"), o.str("quantity"), o.str("unit"), o.str("unitPriceNet"), o.str("taxRate"), o.longOrNull("sourceProductId"))

    fun docJson(d: Doc): JSONObject = JSONObject().put("id", d.id).put("number", d.number).put("customerId", d.customerId ?: JSONObject.NULL)
        .put("date", d.date ?: JSONObject.NULL).put("status", d.status).put("deliveryAddressEnabled", d.deliveryAddressEnabled)
        .put("deliveryStreet", d.deliveryStreet).put("deliveryHouseNumber", d.deliveryHouseNumber).put("deliveryPostalCode", d.deliveryPostalCode)
        .put("deliveryCity", d.deliveryCity).put("invoiceId", d.invoiceId ?: JSONObject.NULL).put("lines", JSONArray(d.lines.map(::lineJson)))
        .put("notes", d.notes).put("validUntil", d.validUntil ?: JSONObject.NULL).put("acceptedAt", d.acceptedAt ?: JSONObject.NULL)
        .put("rejectedAt", d.rejectedAt ?: JSONObject.NULL).put("confirmedAt", d.confirmedAt ?: JSONObject.NULL).put("deliveredAt", d.deliveredAt ?: JSONObject.NULL)
    private fun doc(o: JSONObject) = Doc(
        o.getLong("id"), o.str("number"), o.longOrNull("customerId"), o.strOrNull("date"), o.str("status"),
        o.optBoolean("deliveryAddressEnabled"), o.str("deliveryStreet"), o.str("deliveryHouseNumber"), o.str("deliveryPostalCode"),
        o.str("deliveryCity"), o.longOrNull("invoiceId"), list(o.optJSONArray("lines")?.toString(), ::line),
        o.str("notes"), o.strOrNull("validUntil"), o.strOrNull("acceptedAt"), o.strOrNull("rejectedAt"), o.strOrNull("confirmedAt"), o.strOrNull("deliveredAt"),
    )
    fun docsJson(d: List<Doc>) = array(d, ::docJson)
    fun docs(json: String?) = list(json, ::doc)
    fun doc(json: String?): Doc? = runCatching { doc(JSONObject(json ?: return null)) }.getOrNull()

    fun invoicesJson(i: List<Invoice>) = array(i) { JSONObject().put("id", it.id).put("number", it.number).put("status", it.status).put("date", it.date ?: JSONObject.NULL).put("customerId", it.customerId ?: JSONObject.NULL) }
    fun invoices(json: String?) = list(json) { Invoice(it.getLong("id"), it.str("number"), it.str("status"), it.strOrNull("date"), it.longOrNull("customerId")) }

    fun draftRequestJson(r: DraftRequest) = JSONObject().put("projectId", r.projectId).put("projectName", r.projectName).put("customerId", r.customerId)
        .put("from", r.from).put("to", r.to).put("templateId", r.templateId).put("lines", JSONArray(r.lines.map(::lineJson)))
        .put("siteStreet", r.siteStreet).put("siteHouseNumber", r.siteHouseNumber).put("sitePostalCode", r.sitePostalCode)
        .put("siteCity", r.siteCity).put("siteAddressEnabled", r.siteAddressEnabled).put("entryIds", JSONArray(r.entryIds)).toString()
    fun draftRequest(json: String?): DraftRequest? = runCatching {
        val o = JSONObject(json ?: return null)
        DraftRequest(o.getLong("projectId"), o.str("projectName"), o.getLong("customerId"), o.getString("from"), o.getString("to"),
            o.optLong("templateId"), list(o.optJSONArray("lines")?.toString(), ::line),
            o.str("siteStreet"), o.str("siteHouseNumber"), o.str("sitePostalCode"), o.str("siteCity"), o.optBoolean("siteAddressEnabled"),
            o.optJSONArray("entryIds")?.let { a -> (0 until a.length()).map { a.getLong(it) } }.orEmpty())
    }.getOrNull()

    fun draftResultJson(r: DraftResult) = JSONObject().put("ok", r.ok).put("invoiceId", r.invoiceId ?: JSONObject.NULL).put("error", r.error ?: JSONObject.NULL).toString()
    fun draftResult(json: String?): DraftResult = runCatching {
        val o = JSONObject(json ?: return DraftResult(false, error = "Kontor hat nicht geantwortet."))
        DraftResult(o.getBoolean("ok"), o.longOrNull("invoiceId"), o.strOrNull("error"))
    }.getOrDefault(DraftResult(false, error = "Kontor hat nicht verständlich geantwortet."))

    fun projectsJson(p: List<ProjectInfo>) = array(p) { JSONObject().put("id", it.id).put("name", it.name).put("customerId", it.customerId ?: JSONObject.NULL)
        .put("offerId", it.offerId ?: JSONObject.NULL).put("orderId", it.orderId ?: JSONObject.NULL).put("closed", it.closed)
        .put("minutes", it.minutes).put("billableOpenMinutes", it.billableOpenMinutes).put("billableOpenNet", it.billableOpenNet)
        .put("billedMinutes", it.billedMinutes).put("internalMinutes", it.internalMinutes)
        .put("closedAt", it.closedAt ?: JSONObject.NULL).put("createdAt", it.createdAt) }
    fun projects(json: String?) = list(json) { ProjectInfo(it.getLong("id"), it.str("name"), it.longOrNull("customerId"), it.longOrNull("offerId"), it.longOrNull("orderId"), it.optBoolean("closed"),
        it.optInt("minutes"), it.optInt("billableOpenMinutes"), it.str("billableOpenNet").ifBlank { "0" }, it.optInt("billedMinutes"), it.optInt("internalMinutes"),
        it.strOrNull("closedAt"), it.optLong("createdAt")) }

    fun openMinutesJson(m: Int) = JSONObject().put("minutes", m).toString()
    fun openMinutes(json: String?): Int = runCatching { JSONObject(json ?: return 0).getInt("minutes") }.getOrDefault(0)
}
