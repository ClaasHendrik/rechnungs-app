package de.chc.rechnung.verbund

import android.os.Bundle
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.Zeiten
import de.chc.verbund.KontorZeitenContract as C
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
    val METHODS = setOf(C.CUSTOMERS, C.PRODUCTS_HOURLY, C.OFFERS, C.ORDERS, C.INVOICES, C.DRAFT_FROM_PROJECT, H.METHOD_INFO, H.METHOD_CONFIRM)

    private fun money(d: Double) = BigDecimal.valueOf(d).setScale(2, java.math.RoundingMode.HALF_UP).toPlainString()
    private fun qty(d: Double) = BigDecimal.valueOf(d).stripTrailingZeros().toPlainString()

    fun call(app: RechnungApp, method: String, arg: String?): Bundle? = runBlocking {
        val db = app.database
        when (method) {
            C.CUSTOMERS -> C.bundle(C.customersJson(db.customerDao().getAll().filter { it.contactRole.isCustomer }.map { C.Customer(it.id, it.customerNumber.orEmpty(), it.name, it.city, it.street, it.houseNumber, it.postalCode, it.isDraft) }))
            C.PRODUCTS_HOURLY -> C.bundle(C.productsJson(db.productDao().getAll().filter { Zeiten.isHourUnit(it.unit) }
                .map { C.Product(it.id, it.name, it.unit, money(it.defaultUnitPriceNet), it.defaultTaxRate.name) }))
            C.OFFERS -> arg?.toLongOrNull()?.let { id ->
                db.offerDao().getWithLineItems(id)?.let { w -> C.bundle(C.docJson(offerDoc(w.offer, w.lineItems.map(::line))).toString()) }
            } ?: C.bundle(C.docsJson(db.offerDao().getAll().map { offerDoc(it, emptyList()) }))
            C.ORDERS -> arg?.toLongOrNull()?.let { id ->
                db.orderDao().getWithLineItems(id)?.let { w -> C.bundle(C.docJson(orderDoc(w.order, w.lineItems.map(::line))).toString()) }
            } ?: C.bundle(C.docsJson(db.orderDao().observeAll().first().map { orderDoc(it, emptyList()) }))
            C.INVOICES -> C.bundle(C.invoicesJson(db.invoiceDao().getAll().map { C.Invoice(it.id, it.invoiceNumber.orEmpty(), it.status.name, it.invoiceDate.toString(), it.customerId) }))
            C.DRAFT_FROM_PROJECT -> C.bundle(C.draftResultJson(draft(app, C.draftRequest(arg))))
            // The move (same as the Belege move): what Kontor holds, and the Zeiten app's confirmation after a checked import.
            H.METHOD_INFO -> Bundle().apply {
                putString(H.KEY_SUMMARY, de.chc.rechnung.zeiten.ZeitenTransfer.summary(db.openHelper.readableDatabase).toJson().toString())
                putLong(H.KEY_MOVED_AT, ZeitenMoved.movedAt(app))
            }
            H.METHOD_CONFIRM -> Bundle().apply {
                ZeitenMoved.confirm(app)
                putLong(H.KEY_MOVED_AT, ZeitenMoved.movedAt(app))
            }
            else -> null
        }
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
            val q = l.quantity.toDoubleOrNull()
            val p = l.unitPriceNet.toDoubleOrNull()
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
        val id = app.draftInvoiceFromProject.create(project, r.customerId, lines, from, to, templateId)
        return C.DraftResult(true, id)
    }
}
