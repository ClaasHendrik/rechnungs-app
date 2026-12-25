package de.chc.rechnung.verbund

import androidx.room.withTransaction
import android.os.Bundle
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.Amounts
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.Zeiten
import de.chc.verbund.KontorZeitenContract as C
import de.chc.verbund.VerbundPaging
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.math.BigDecimal
import java.time.LocalDate

/**
 * Kontor's answers to the Zeiten app (S, contract agreed with Z #38). Read methods send only what Zeiten shows (data
 * minimum); the one write method creates a draft invoice and never finalizes it.
 */
object KontorZeitenHandlers {
    private val H = de.chc.rechnung.zeiten.ZeitenHandoverContract
    val METHODS = setOf(C.CUSTOMERS, C.PRODUCTS_HOURLY, C.OFFERS, C.ORDERS, C.INVOICES, C.DRAFT_FROM_PROJECT, H.METHOD_INFO, H.METHOD_CONFIRM, C.DAO, C.HANDBACK)

    private fun money(d: Double) = BigDecimal.valueOf(d).setScale(2, java.math.RoundingMode.HALF_UP).toPlainString()
    private fun qty(d: Double) = BigDecimal.valueOf(d).stripTrailingZeros().toPlainString()

    private fun customer(it: de.chc.rechnung.data.Customer) = C.Customer(it.id, it.customerNumber.orEmpty(), it.name, it.city, it.street, it.houseNumber, it.postalCode, it.isDraft)
    private fun invoice(it: de.chc.rechnung.data.Invoice) = C.Invoice(it.id, it.invoiceNumber.orEmpty(), it.status.name, it.invoiceDate.toString(), it.customerId)
    private fun <T> row(t: T, list: (List<T>) -> String) = org.json.JSONArray(list(listOf(t))).getJSONObject(0)

    /** The long lists in pages (VerbundPaging); null for every other call, which is answered in full. */
    private suspend fun page(db: de.chc.rechnung.data.AppDatabase, method: String, arg: String?, p: VerbundPaging.Request): Bundle? {
        if (arg != null) return null
        val pages = db.verbundPageDao()
        val customers = de.chc.rechnung.data.ContactRole.entries.filter { it.isCustomer }
        return when (method) {
            C.CUSTOMERS -> VerbundPaging.page(p, pages.customers(customers, p.after, p.limit + 1), { it.id }, { row(customer(it), C::customersJson) })
            C.OFFERS -> VerbundPaging.page(p, pages.offers(p.after, p.limit + 1), { it.id }, { C.docJson(offerDoc(it, emptyList())) })
            C.ORDERS -> VerbundPaging.page(p, pages.orders(p.after, p.limit + 1), { it.id }, { C.docJson(orderDoc(it, emptyList())) })
            C.INVOICES -> VerbundPaging.page(p, pages.invoices(p.after, p.limit + 1), { it.id }, { row(invoice(it), C::invoicesJson) })
            else -> null
        }
    }

    fun call(app: RechnungApp, method: String, arg: String?, extras: Bundle? = null): Bundle? = runBlocking {
        val db = app.database
        VerbundPaging.request(extras)?.let { p -> page(db, method, arg, p)?.let { return@runBlocking it } }
        when (method) {
            C.CUSTOMERS -> C.bundle(C.customersJson(db.customerDao().getAll().filter { it.contactRole.isCustomer }.map(::customer)))
            C.PRODUCTS_HOURLY -> C.bundle(C.productsJson(db.productDao().getAll().filter { Zeiten.isHourUnit(it.unit) }
                .map { C.Product(it.id, it.name, it.unit, money(it.defaultUnitPriceNet), it.defaultTaxRate.name) }))
            C.OFFERS -> arg?.toLongOrNull()?.let { id ->
                db.offerDao().getWithLineItems(id)?.let { w -> C.bundle(C.docJson(offerDoc(w.offer, w.lineItems.map(::line))).toString()) }
            } ?: C.bundle(C.docsJson(db.offerDao().getAll().map { offerDoc(it, emptyList()) }))
            C.ORDERS -> arg?.toLongOrNull()?.let { id ->
                db.orderDao().getWithLineItems(id)?.let { w -> C.bundle(C.docJson(orderDoc(w.order, w.lineItems.map(::line))).toString()) }
            } ?: C.bundle(C.docsJson(db.orderDao().observeAll().first().map { orderDoc(it, emptyList()) }))
            C.INVOICES -> C.bundle(C.invoicesJson(db.invoiceDao().getAll().map(::invoice)))
            // 771: a failure inside Kontor is answered as one (nothing is stored); without an answer the app would say Kontor cannot be reached.
            C.DRAFT_FROM_PROJECT -> try {
                C.bundle(RequestKeys.once(db, extras?.getString(de.chc.verbund.PendingRequests.EXTRA),
                    made = { listOf(it.optLong("invoiceId")) }, exists = { db.invoiceDao().getById(it) != null }) { C.draftResultJson(draft(app, C.draftRequest(arg))) })
            } catch (e: Exception) {
                C.bundle(C.draftResultJson(C.DraftResult(false, error = C.calm(e.message?.takeIf { e is Zeiten.Locked }, "Kontor konnte den Entwurf nicht anlegen. Bitte versuchen Sie es noch einmal."))))
            }
            // The move (same as the Belege move): what Kontor holds, and the Zeiten app's confirmation after a checked import.
            H.METHOD_INFO -> Bundle().apply {
                putString(H.KEY_SUMMARY, de.chc.rechnung.zeiten.ZeitenTransfer.summary(db.openHelper.readableDatabase).toJson().toString())
                putLong(H.KEY_MOVED_AT, ZeitenMoved.movedAt(app))
            }
            H.METHOD_CONFIRM -> Bundle().apply {
                ZeitenMoved.confirm(app)
                putLong(H.KEY_MOVED_AT, ZeitenMoved.movedAt(app))
            }
            // M #41: the Zeiten app's DAOs run here, on Kontor's tables; and its hand-back of older own data.
            C.DAO, C.HANDBACK -> try {
                if (method == C.DAO) dao(db, org.json.JSONObject(arg ?: "{}"), extras)
                else C.bundle(org.json.JSONObject().put("ok", handback(app, org.json.JSONObject(arg ?: "{}"))).toString())
            } catch (e: Exception) {
                val msg = C.calm(e.message?.takeIf { e is IllegalArgumentException }, "Kontor konnte das nicht speichern. Bitte versuchen Sie es noch einmal.")
                C.bundle(org.json.JSONObject().put("error", msg).toString())
            }
            else -> null
        }
    }

    /** The new records of a saving call; none when one of its rows was stored before. */
    private fun made(r: org.json.JSONObject, answer: org.json.JSONObject): List<Long> = when (r.getString("op")) {
        C.PROJECT_UPSERT, C.ENTRY_UPSERT -> if (r.getJSONObject("row").optLong("id") == 0L) listOf(answer.getLong("ok")) else emptyList()
        C.ENTRIES_UPSERT_ALL -> {
            val rows = r.getJSONArray("rows"); val ids = answer.getJSONArray("ok")
            if ((0 until rows.length()).all { rows.getJSONObject(it).optLong("id") == 0L }) (0 until ids.length()).map(ids::getLong) else emptyList()
        }
        else -> emptyList()
    }

    private suspend fun dao(db: de.chc.rechnung.data.AppDatabase, r: org.json.JSONObject, extras: Bundle?): Bundle {
        val page = VerbundPaging.request(extras)
        return page?.let { de.chc.rechnung.zeiten.ZeitenDaoCalls.page(db.zeitenPageDao(), r, it) }
            ?: C.bundle(RequestKeys.once(db, extras?.getString(de.chc.verbund.PendingRequests.EXTRA), made = { made(r, it) }, exists = {
                if (r.getString("op") == C.PROJECT_UPSERT) db.projectDao().getById(it) != null else db.timeEntryDao().getById(it) != null
            }) {
                db.withTransaction {
                    de.chc.rechnung.zeiten.ZeitenDaoCalls.run(de.chc.rechnung.zeiten.OfferAwareProjectDao(db), db.timeEntryDao(), r) { db.invoiceDao().getById(it)?.status?.name }
                }.toString()
            })
    }

    /**
     * „Daten an Kontor zurückgeben“ (M #41.2, same as Z's Belege hand-back). Rows the Zeiten app kept on its own are
     * imported with new ids, once per batch id, in one transaction; links to records Kontor does not have (customer,
     * offer, order, item, invoice) are dropped rather than refused. Data from an earlier take-over: [movedBack].
     */
    private suspend fun handback(app: RechnungApp, r: org.json.JSONObject): org.json.JSONObject {
        val J = de.chc.rechnung.zeiten.ZeitenJson
        val batchId = r.optString("batchId").takeIf { it.isNotBlank() } ?: throw IllegalArgumentException("Die Übergabe ist unvollständig.")
        val db = app.database
        if (r.optString("mode") == "moved") return movedBack(app, batchId, r.optLong("tookOverAt"))
        val result = Handback.once(db, de.chc.verbund.VerbundChanges.ZEITEN, batchId) {
            suspend fun <T> known(id: Long?, find: suspend (Long) -> T?): Long? = id?.takeIf { find(it) != null }
            // A take-over whose answer got lost leaves a copy in the Zeiten app: the same id and creation time is the
            // same record, never a second one. While Kontor was read-only the app's version is the newer one.
            val appIsNewer = ZeitenMoved.movedAt(app) > 0L
            val idMap = HashMap<Long, Long>()
            val projects = J.list(r.optJSONArray("projects"), J::project)
            // 770: only rows Kontor had before this import can be "the same" – never one this import has just numbered.
            val ownProjects = db.projectDao().getAll().associateBy { it.id }
            val ownEntries = db.timeEntryDao().getAll().associateBy { it.id }
            for (p in projects) {
                val mine = ownProjects[p.id]?.takeIf { it.createdAt == p.createdAt }
                if (mine != null && !appIsNewer) { idMap[p.id] = mine.id; continue }
                val row = p.copy(id = mine?.id ?: 0,
                    customerId = known(p.customerId) { db.customerDao().getById(it) },
                    offerId = known(p.offerId) { db.offerDao().getById(it) },
                    orderId = known(p.orderId) { db.orderDao().getById(it) })
                val id = db.projectDao().upsert(de.chc.rechnung.zeiten.Zeiten.withOfferOrder(db, row))
                idMap[p.id] = mine?.id ?: id
            }
            val entries = J.list(r.optJSONArray("entries"), J::entry)
            var minutes = 0L
            val entryIds = HashSet<Long>()
            for (e in entries) {
                val pid = idMap[e.projectId] ?: throw IllegalArgumentException("Die Übergabe ist unvollständig (Projekt ${e.projectId} fehlt).")
                val mine = ownEntries[e.id]?.takeIf { it.createdAt == e.createdAt }
                val billedOn = known(e.invoiceId) { db.invoiceDao().getById(it) }
                if (mine != null && !appIsNewer) {
                    // Billed hours never become open again.
                    if (mine.invoiceId == null && billedOn != null) db.timeEntryDao().upsert(mine.copy(invoiceId = billedOn))
                    // Kontor's own version of this hour stays, by design: it counts as sent.
                    entryIds += mine.id; minutes += e.minutes
                    continue
                }
                val written = db.timeEntryDao().upsert(e.copy(id = mine?.id ?: 0, projectId = pid,
                    productId = known(e.productId) { db.productDao().getById(it) },
                    invoiceId = mine?.invoiceId ?: billedOn))
                val id = mine?.id ?: written
                entryIds += id; minutes += db.timeEntryDao().getById(id)?.minutes ?: 0
            }
            val projectCount = idMap.values.toSet().count { db.projectDao().getById(it) != null }
            val entryCount = entryIds.count { db.timeEntryDao().getById(it) != null }
            Handback.complete(projectCount, projects.size)
            Handback.complete(entryCount, entries.size)
            org.json.JSONObject().put("projects", projectCount).put("entries", entryCount).put("minutes", minutes).toString()
        }
        // Everything is in Kontor now, so its Zeiten must not stay read-only (lost take-over answer).
        free(app)
        return org.json.JSONObject(result)
    }

    private fun free(app: RechnungApp) {
        if (ZeitenMoved.movedAt(app) == 0L) return
        ZeitenMoved.reset(app)
        ModuleChanges.notify(app, de.chc.verbund.VerbundChanges.ZEITEN)
    }

    /**
     * The Zeiten app's data came from Kontor (earlier take-over; Kontor kept a read-only copy). Kontor refreshes its
     * copy from that app one last time (pairing rule of the mirror), makes its Zeiten normal again and answers its
     * whole Zeiten summary for the app to compare. Once per batch id.
     */
    private suspend fun movedBack(app: RechnungApp, batchId: String, tookOverAt: Long): org.json.JSONObject {
        val db = app.database
        db.handbackDao().get(batchId)?.let {
            // Stopped after saving the batch: the retry still frees Kontor.
            if (ZeitenMoved.movedAt(app) == tookOverAt) free(app)
            return org.json.JSONObject(it.resultJson)
        }
        if (tookOverAt == 0L || ZeitenMoved.movedAt(app) != tookOverAt)
            throw IllegalArgumentException("Diese Zeiten gehören zu einer anderen Kontor-Installation. Bitte wenden Sie sich an den Support.")
        if (!ZeitenMirror.refresh(app)) throw IllegalArgumentException("Kontor konnte die Zeiten nicht lesen. Bitte versuchen Sie es noch einmal.")
        val summary = de.chc.rechnung.zeiten.ZeitenTransfer.summary(db.openHelper.writableDatabase).toJson().toString()
        db.handbackDao().insert(HandbackBatch(batchId, de.chc.verbund.VerbundChanges.ZEITEN, summary, System.currentTimeMillis()))
        free(app)
        return org.json.JSONObject(summary)
    }

    private fun line(it: de.chc.rechnung.data.OfferLineItem) =
        C.Line(it.position, it.description, qty(it.quantity), it.unit, money(it.unitPriceNet), it.taxRateType.name, it.sourceProductId)
    private fun line(it: de.chc.rechnung.data.OrderLineItem) =
        C.Line(it.position, it.description, qty(it.quantity), it.unit, money(it.unitPriceNet), it.taxRateType.name, it.sourceProductId)

    private fun offerDoc(o: de.chc.rechnung.data.Offer, lines: List<C.Line>) = C.Doc(
        o.id, o.offerNumber.orEmpty(), o.customerId, o.offerDate.toString(), o.status.name,
        o.deliveryAddressEnabled, o.deliveryStreet, o.deliveryHouseNumber, o.deliveryPostalCode, o.deliveryCity, o.invoiceId, lines, o.notes,
        validUntil = o.validUntil.toString(), acceptedAt = o.acceptedAt?.toString(), rejectedAt = o.rejectedAt?.toString(),
    )

    private fun orderDoc(o: de.chc.rechnung.data.Order, lines: List<C.Line>) = C.Doc(
        o.id, o.deliveryNoteNumber.orEmpty(), o.customerId, o.orderDate.toString(), o.status.name,
        o.deliveryAddressEnabled, o.deliveryStreet, o.deliveryHouseNumber, o.deliveryPostalCode, o.deliveryCity, o.invoiceId, lines, o.notes,
        confirmedAt = o.bestaetigtAt?.toString(), deliveredAt = o.geliefertAt?.toString(),
    )

    /** Draft only (Z #38.3): checks the customer and that every line is sane, answers a German message otherwise. */
    suspend fun draft(app: RechnungApp, r: C.DraftRequest?): C.DraftResult {
        r ?: return C.DraftResult(false, error = "Die Anfrage der Zeiten-App war unvollständig.")
        app.database.customerDao().getById(r.customerId) ?: return C.DraftResult(false, error = "Der Kunde wurde in Kontor nicht gefunden.")
        if (r.lines.isEmpty()) return C.DraftResult(false, error = "Es gibt keine Stunden zum Abrechnen.")
        val lines = r.lines.map { l ->
            val q = Amounts.fromWire(l.quantity)
            val p = Amounts.fromWire(l.unitPriceNet)
            val t = TaxRateType.entries.firstOrNull { it.name == l.taxRate }
            if (q == null || q <= 0 || p == null || t == null) return C.DraftResult(false, error = "Eine Position ist unvollständig („${l.description}“).")
            InvoiceLineItem(invoiceId = 0, position = l.position, description = l.description, quantity = q, unit = l.unit,
                unitPriceNet = p, taxRateType = t, sourceProductId = l.sourceProductId)
        }
        val from = runCatching { LocalDate.parse(r.from) }.getOrNull()
        val to = runCatching { LocalDate.parse(r.to) }.getOrNull()
        if (from == null || to == null) return C.DraftResult(false, error = "Der Leistungszeitraum fehlt.")
        val project = Project(id = r.projectId, name = r.projectName, customerId = r.customerId, siteAddressEnabled = r.siteAddressEnabled,
            siteStreet = r.siteStreet, siteHouseNumber = r.siteHouseNumber, sitePostalCode = r.sitePostalCode, siteCity = r.siteCity)
        // The Zeiten app does not know Kontor's templates: 0 (or an unknown id) means Kontor's default Vordruck.
        val templates = app.database.invoiceTemplateDao()
        val templateId = r.templateId.takeIf { it > 0 && templates.getById(it) != null } ?: templates.getDefault()?.id
            ?: return C.DraftResult(false, null, "In Kontor ist noch kein Rechnungsvordruck eingerichtet.")
        // Draft and the link of its hours in one step: never a draft without its hours, never hours billed without a draft.
        val entryIds = r.entryIds.distinct()
        val id = try {
            app.database.withTransaction {
                app.draftInvoiceFromProject.create(project, r.customerId, lines, from, to, templateId, entryIds).also {
                    // 770: an hour billed or deleted in the meantime would be on the draft twice or for nothing.
                    if (entryIds.isNotEmpty() && app.database.timeEntryDao().markBilled(entryIds, it) != entryIds.size) throw HoursChanged()
                }
            }
        } catch (e: HoursChanged) {
            return C.DraftResult(false, error = "Einige Stunden wurden inzwischen abgerechnet oder gelöscht. Bitte öffnen Sie das Projekt neu und versuchen Sie es noch einmal.")
        }
        return C.DraftResult(true, id)
    }

    private class HoursChanged : RuntimeException()
}
