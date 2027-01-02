package de.chc.rechnung.verbund

import kotlinx.coroutines.flow.first
import org.json.JSONObject
import android.os.Bundle
import android.os.ParcelFileDescriptor
import androidx.room.withTransaction
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.ContactRole
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.ProductUse
import de.chc.rechnung.data.ReceivedInvoice
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.Amounts
import de.chc.rechnung.domain.ReceivedInvoices
import de.chc.rechnung.einkauf.Einkauf
import de.chc.rechnung.einkauf.ProductSource
import de.chc.rechnung.einkauf.PurchaseOrder
import de.chc.rechnung.einkauf.PurchaseOrderLine
import de.chc.rechnung.einkauf.PurchaseOrderStatus
import de.chc.rechnung.einkauf.ReceivedInvoiceSplit
import de.chc.rechnung.einkauf.SplitKind
import de.chc.rechnung.einkauf.SupplierDetails
import de.chc.verbund.KontorEinkaufContract as C
import de.chc.verbund.VerbundPaging
import kotlinx.coroutines.runBlocking
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/**
 * Kontor's side of the Einkauf app (Z, contract by S: [C]). Einkauf's data lives in Kontor's database (schema 39);
 * Kontor assigns ids and order numbers and checks every write. A write answers [C.okJson] with the stored object or
 * [C.errorJson] with a calm German message – never an exception across the process boundary.
 */
object KontorEinkaufHandlers {
    val METHODS = setOf(
        C.SUPPLIERS, C.CUSTOMERS_ONLY, C.ARTICLES, C.ORDERS, C.RECEIVED_INVOICES, C.NEXT_ORDER_NUMBER,
        C.SAVE_SUPPLIER, C.SAVE_ARTICLE, C.SAVE_SOURCE, C.DELETE_SOURCE, C.SAVE_ORDER, C.SET_ORDER_STATUS, C.RECEIVE,
        C.ASSIGN_INVOICE, C.SAVE_SPLITS, C.ADD_RECEIVED_FILE, C.ORDER_PDF,
    )

    private class Refused(message: String) : Exception(message)

    private fun money(d: Double) = BigDecimal.valueOf(d).setScale(2, RoundingMode.HALF_UP).toPlainString()
    private fun qty(d: Double) = BigDecimal.valueOf(d).stripTrailingZeros().toPlainString()
    private fun num(s: String?, what: String): Double = Amounts.fromWire(s)
        ?: throw Refused(if (Amounts.isAbsurd(s)) Amounts.absurdMessage(what) else "$what fehlt oder ist keine Zahl.")
    /** For optional numbers: null when nothing usable was entered, but an absurd number is refused, not dropped. */
    private fun numOrNull(s: String?, what: String): Double? = if (Amounts.isAbsurd(s)) throw Refused(Amounts.absurdMessage(what)) else Amounts.fromWire(s)
    private fun date(s: String?, what: String): LocalDate = runCatching { LocalDate.parse(s) }.getOrNull() ?: throw Refused("$what fehlt oder ist kein Datum.")
    private fun tax(s: String) = TaxRateType.entries.firstOrNull { it.name == s } ?: throw Refused("Unbekannter Steuersatz.")
    private fun bundle(json: String) = C.bundle(json)

    /** 770: these make something new; repeated with the same key they make nothing ([RequestKeys]). */
    private val CREATING = setOf(C.SAVE_SUPPLIER, C.SAVE_ARTICLE, C.SAVE_SOURCE, C.SAVE_ORDER, C.ADD_RECEIVED_FILE)

    fun call(app: RechnungApp, method: String, arg: String?, extras: Bundle?): Bundle? = runBlocking {
        val db = app.database
        if (method !in METHODS) return@runBlocking null
        suspend fun answer(): Bundle? =
            when (method) {
                // ---- reads ----
                C.SUPPLIERS -> {
                    val details = db.einkaufDao().allSupplierDetails().associateBy { it.contactId }
                    bundle(C.suppliersJson(db.customerDao().getAll().filter { it.contactRole.isSupplier }.map { supplier(it, details[it.id]) }))
                }
                C.CUSTOMERS_ONLY -> bundle(C.suppliersJson(db.customerDao().getAll().filter { it.contactRole == ContactRole.KUNDE && !it.isDraft }.map { supplier(it, null) }))
                C.ARTICLES -> {
                    val sources = db.einkaufDao().allSources().groupBy { it.productId }
                    val all = db.productDao().getAll()
                    bundle(C.articlesJson((if (arg == "all") all else all.filter { it.productUse.isBought }).map { article(it, sources[it.id].orEmpty()) }))
                }
                C.ORDERS -> arg?.toLongOrNull()?.let { id ->
                    bundle(db.einkaufDao().order(id)?.let { C.orderJson(order(app, it)) } ?: "null")
                } ?: bundle(C.ordersJson(db.einkaufDao().allOrders().map { order(app, it) }))
                C.RECEIVED_INVOICES -> bundle(C.receivedInvoicesJson(db.receivedInvoiceDao().getAll().map { received(app, it) }))
                C.NEXT_ORDER_NUMBER -> {
                    val year = arg?.toIntOrNull() ?: LocalDate.now().year
                    bundle(C.nextNumberJson(C.NextNumber(year, Einkauf.nextOrderNumber(db, year).second)))
                }
                // ---- writes ----
                C.SAVE_SUPPLIER -> ok(C.supplierJson(saveSupplier(app, C.supplier(arg) ?: throw Refused(INCOMPLETE))))
                C.SAVE_ARTICLE -> ok(C.articleJson(saveArticle(app, C.articleUse(arg) ?: throw Refused(INCOMPLETE))))
                C.SAVE_SOURCE -> ok(C.sourceJson(saveSource(app, C.source(arg) ?: throw Refused(INCOMPLETE))))
                C.DELETE_SOURCE -> {
                    val id = arg?.toLongOrNull() ?: throw Refused(INCOMPLETE)
                    db.einkaufDao().deleteSource(id)
                    ok(C.deletedJson(id))
                }
                C.SAVE_ORDER -> ok(C.orderJson(saveOrder(app, C.order(arg) ?: throw Refused(INCOMPLETE))))
                C.SET_ORDER_STATUS -> ok(C.orderJson(setStatus(app, C.statusChange(arg) ?: throw Refused(INCOMPLETE))))
                C.RECEIVE -> {
                    val r = C.receipt(arg) ?: throw Refused(INCOMPLETE)
                    db.einkaufDao().order(r.orderId) ?: throw Refused(ORDER_MISSING)
                    val stored = Einkauf.receive(db, r.orderId, r.received.mapValues { (_, q) -> num(q, "Die gelieferte Menge") })
                    ok(C.orderJson(order(app, stored)))
                }
                C.ASSIGN_INVOICE -> {
                    val a = C.assignment(arg) ?: throw Refused(INCOMPLETE)
                    val inv = db.receivedInvoiceDao().getById(a.invoiceId) ?: throw Refused(INVOICE_MISSING)
                    if (a.orderId != null) db.einkaufDao().order(a.orderId!!) ?: throw Refused(ORDER_MISSING)
                    // A file that cannot be read only means no price paid. What is stored is stored together.
                    val file = a.orderId?.let { runCatching { ReceivedInvoices.read(app, inv) }.getOrNull() }
                    db.withTransaction {
                        db.receivedInvoiceDao().setPurchaseOrder(inv.id, a.orderId)
                        if (file != null) Einkauf.rememberPaidPrices(db, a.orderId!!, file, inv.issueDate)
                    }
                    ok(C.receivedInvoiceJson(received(app, db.receivedInvoiceDao().getById(a.invoiceId)!!)))
                }
                C.SAVE_SPLITS -> ok(C.receivedInvoiceJson(saveSplits(app, C.splits(arg) ?: throw Refused(INCOMPLETE))))
                C.ADD_RECEIVED_FILE -> ok(C.receivedInvoiceJson(addFile(app, extras)))
                C.ORDER_PDF -> orderPdf(app, arg?.toLongOrNull() ?: throw Refused(INCOMPLETE))
                else -> null
            }
        try {
            VerbundPaging.request(extras)?.let { p -> KontorEinkaufPages.page(app, method, arg, p)?.let { return@runBlocking it } }
            val key = extras?.getString(de.chc.verbund.PendingRequests.EXTRA)
            if (key == null || method !in CREATING) answer()
            else bundle(RequestKeys.once(db, key,
                made = { if (method == C.ADD_RECEIVED_FILE || JSONObject(arg!!).optLong("id") == 0L) listOf(it.getJSONObject("value").getLong("id")) else emptyList() },
                exists = { id ->
                    when (method) {
                        C.SAVE_SUPPLIER -> db.customerDao().getById(id) != null
                        C.SAVE_ARTICLE -> db.productDao().getById(id) != null
                        C.SAVE_SOURCE -> db.einkaufDao().allSources().any { it.id == id }
                        C.SAVE_ORDER -> db.einkaufDao().order(id) != null
                        else -> db.receivedInvoiceDao().getById(id) != null
                    }
                }) { answer()!!.getString(C.KEY_JSON)!! })
        } catch (e: Refused) {
            bundle(C.errorJson(e.message.orEmpty()))
        } catch (e: Einkauf.NotPossible) {
            bundle(C.errorJson(e.message.orEmpty()))
        } catch (e: Exception) {
            android.util.Log.w("KontorEinkauf", "$method failed", e)
            bundle(C.errorJson("Kontor konnte das nicht speichern. Bitte versuchen Sie es noch einmal."))
        }
    }

    private fun ok(json: String) = bundle(C.okJson(json))

    const val INCOMPLETE = "Die Anfrage der App „Einkauf“ war unvollständig."
    const val ORDER_MISSING = "Die Bestellung wurde in Kontor nicht gefunden."
    const val INVOICE_MISSING = "Die Rechnung wurde in Kontor nicht gefunden."

    // ---- mapping ------------------------------------------------------------------------------------------------------
    internal fun supplier(c: Customer, d: SupplierDetails?) = C.Supplier(
        c.id, c.customerNumber.orEmpty(), c.name, c.street, c.houseNumber, c.postalCode, c.city, c.country, c.email, c.phone, c.vatId,
        c.notes, c.contactRole.name, c.isDraft,
        d?.let { C.SupplierDetails(it.ourCustomerNumber, it.orderEmail, it.orderPhone, it.minOrderNet?.let(::money), it.deliveryDays, it.paymentTermsDays, it.notes,
            contactPerson = it.contactPerson, deliveryTerms = it.deliveryTerms) },
        iban = c.iban,
    )

    private fun source(s: ProductSource) = C.Source(s.id, s.productId, s.supplierId, s.supplierItemNumber, money(s.purchasePriceNet), s.packUnit,
        qty(s.packQuantity), s.preferred, s.priceDate?.toString(), s.notes,
        leadTimeDays = s.leadTimeDays, lastPaidNet = s.lastPaidNet?.let(::money), lastPaidDate = s.lastPaidDate?.toString())

    internal fun article(p: Product, sources: List<ProductSource>) = C.Article(p.id, p.name, p.description, p.unit, money(p.defaultUnitPriceNet),
        p.defaultTaxRate.name, p.productUse.name, p.purchasePriceNet?.let(::money),
        sources.sortedWith(compareByDescending<ProductSource> { it.preferred }.thenBy { it.purchasePriceNet }).map(::source))

    internal suspend fun order(app: RechnungApp, o: PurchaseOrder) = C.Order(
        o.id, o.number, o.supplierId, o.orderDate.toString(), o.expectedDate?.toString(), o.status.name, o.notes,
        app.database.einkaufDao().lines(o.id).map {
            C.OrderLine(it.id, it.position, it.productId, it.description, qty(it.quantity), it.unit, money(it.unitPriceNet), it.taxRate.name, qty(it.receivedQuantity),
                supplierItemNumber = it.supplierItemNumber)
        }, o.createdAt, o.updatedAt
    )

    internal suspend fun received(app: RechnungApp, r: ReceivedInvoice): C.ReceivedInvoice {
        val parsed = runCatching { ReceivedInvoices.read(app, r) }.getOrNull()
        val lines = parsed?.lines.orEmpty().mapIndexed { i, l ->
            C.InvoiceLine(i, l.name, l.quantity?.stripTrailingZeros()?.toPlainString().orEmpty(), l.unitCode,
                (l.lineTotal ?: l.netPrice?.let { p -> l.quantity?.let { p * it } ?: p })?.setScale(2, RoundingMode.HALF_UP)?.toPlainString() ?: "0.00",
                l.vatPercent?.stripTrailingZeros()?.toPlainString().orEmpty())
        }
        val supplierId = matchSupplier(app, r)
        // C4.3: suggest the open order only while the invoice is not assigned yet; the user confirms in the app.
        val suggestion = if (r.purchaseOrderId == null && supplierId != null && !r.isCreditNote) {
            val orders = app.database.einkaufDao().allOrders().filter { it.supplierId == supplierId }.map { order(app, it) }
            de.chc.rechnung.einkauf.OrderMatching.suggest(lines, orders)?.let { C.OrderSuggestion(it.orderId, it.orderNumber, it.reason, it.notes) }
        } else null
        return C.ReceivedInvoice(
            r.id, r.sellerName, r.sellerTaxId, r.number, r.issueDate?.toString(), r.dueDate?.toString(), r.grandTotal?.let(::money), r.currency,
            r.isCreditNote, r.paid, r.purchaseOrderId, supplierId, lines,
            app.database.einkaufDao().splits(r.id).map { C.Split(it.lineIndex, it.kind.name, it.purchaseOrderId, it.suggested) },
            suggestion
        )
    }

    /** The supplier contact of a received invoice: same VAT-ID/tax number, else same name (suppliers first). */
    suspend fun matchSupplier(app: RechnungApp, r: ReceivedInvoice): Long? {
        r.supplierId?.let { return it } // confirmed by the user (schema 43)
        val contacts = app.database.customerDao().getAll().filter { !it.isDraft }.sortedByDescending { it.contactRole.isSupplier }
        if (r.sellerTaxId.isNotBlank()) contacts.firstOrNull { ReceivedInvoices.taxKey(it.vatId, "") == r.sellerTaxId }?.let { return it.id }
        return contacts.firstOrNull { it.name.trim().equals(r.sellerName.trim(), ignoreCase = true) }?.id
    }

    // ---- writes -------------------------------------------------------------------------------------------------------
    private suspend fun saveSupplier(app: RechnungApp, s: C.Supplier): C.Supplier {
        val db = app.database
        if (s.name.isBlank()) throw Refused("Bitte geben Sie einen Namen ein.")
        val existing = if (s.id > 0) db.customerDao().getById(s.id) ?: throw Refused("Der Kontakt wurde in Kontor nicht gefunden.") else null
        val number = s.number.trim().ifEmpty { existing?.customerNumber ?: de.chc.rechnung.domain.CustomerNumbers.nextFree(db) }
        db.customerDao().getAll().firstOrNull { it.customerNumber == number && it.id != s.id }
            ?.let { throw Refused("Die Nummer $number gehört schon zu „${it.name}“.") }
        val base = existing ?: Customer(name = s.name, street = "", postalCode = "", city = "")
        // Only the fields the Einkauf screens show; tax status, bank data etc. stay as Kontor has them.
        val contact = base.copy(
            customerNumber = number, name = s.name.trim(), street = s.street.trim(), houseNumber = s.houseNumber.trim(),
            postalCode = s.postalCode.trim(), city = s.city.trim(), country = s.country.ifBlank { base.country }, email = s.email.trim(),
            phone = s.phone.trim(), vatId = s.vatId.trim(), notes = s.notes,
            iban = s.iban?.uppercase()?.filter(Char::isLetterOrDigit) ?: base.iban,
            contactRole = ContactRole.entries.firstOrNull { it.name == s.role } ?: ContactRole.LIEFERANT,
        )
        val details = s.details?.let {
            SupplierDetails(contactId = 0, ourCustomerNumber = it.ourCustomerNumber.trim(), orderEmail = it.orderEmail.trim(),
                orderPhone = it.orderPhone.trim(), contactPerson = it.contactPerson.trim(), deliveryTerms = it.deliveryTerms.trim(),
                minOrderNet = numOrNull(it.minOrderNet, "Der Mindestbestellwert"), deliveryDays = it.deliveryDays, paymentTermsDays = it.paymentTermsDays, notes = it.notes)
        }
        val id = Einkauf.saveSupplier(db, contact, details)
        return supplier(db.customerDao().getById(id)!!, db.einkaufDao().supplierDetails(id))
    }

    private suspend fun saveArticle(app: RechnungApp, a: C.ArticleUse): C.Article {
        val db = app.database
        if (a.name.isBlank() || a.unit.isBlank()) throw Refused("Bitte geben Sie Namen und Einheit ein.")
        val use = ProductUse.entries.firstOrNull { it.name == a.use } ?: throw Refused("Unbekannte Verwendung.")
        val existing = if (a.id > 0) db.productDao().getById(a.id) ?: throw Refused("Der Artikel wurde in Kontor nicht gefunden.") else null
        // An article Kontor already sells must stay sellable: the Einkauf app can add EINKAUF, not take VERKAUF away.
        val newUse = if (existing != null && existing.productUse.isSold && !use.isSold) ProductUse.BEIDES else use
        val unit = db.unitDao().findByLabel(a.unit.trim())
        val p = (existing ?: Product(name = a.name, unit = a.unit, defaultUnitPriceNet = 0.0)).copy(
            name = a.name.trim(), description = a.description, unit = a.unit.trim(), unitId = unit?.id ?: existing?.unitId ?: 0L,
            defaultTaxRate = tax(a.taxRate), productUse = newUse,
        )
        val id = db.productDao().upsert(p).let { if (p.id > 0) p.id else it }
        return article(db.productDao().getById(id)!!, db.einkaufDao().sourcesFor(id))
    }

    private suspend fun saveSource(app: RechnungApp, s: C.Source): C.Source {
        val db = app.database
        db.productDao().getById(s.productId) ?: throw Refused("Der Artikel wurde in Kontor nicht gefunden.")
        val sup = db.customerDao().getById(s.supplierId) ?: throw Refused("Der Lieferant wurde in Kontor nicht gefunden.")
        if (!sup.contactRole.isSupplier) throw Refused("„${sup.name}“ ist in Kontor nicht als Lieferant eingetragen.")
        val old = if (s.id > 0) db.einkaufDao().allSources().firstOrNull { it.id == s.id } else null
        val price = num(s.purchasePriceNet, "Der Einkaufspreis")
        if (price < 0) throw Refused("Der Einkaufspreis darf nicht negativ sein.")
        val id = Einkauf.saveSource(db, ProductSource(
            id = s.id, productId = s.productId, supplierId = s.supplierId, supplierItemNumber = s.supplierItemNumber.trim(),
            purchasePriceNet = price, packUnit = s.packUnit.trim(), packQuantity = numOrNull(s.packQuantity, "Die Menge je Packung")?.takeIf { it > 0 } ?: 1.0,
            preferred = s.preferred, priceDate = s.priceDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }, notes = s.notes,
            leadTimeDays = s.leadTimeDays?.takeIf { it >= 0 },
            // „Zuletzt bezahlt“ comes only from assigned supplier invoices (C3) – the app cannot set it.
            lastPaidNet = old?.lastPaidNet, lastPaidDate = old?.lastPaidDate,
        ))
        return source(db.einkaufDao().sourcesFor(s.productId).first { it.id == id })
    }

    private suspend fun saveOrder(app: RechnungApp, o: C.Order): C.Order {
        val db = app.database
        val sup = db.customerDao().getById(o.supplierId) ?: throw Refused("Der Lieferant wurde in Kontor nicht gefunden.")
        if (!sup.contactRole.isSupplier) throw Refused("„${sup.name}“ ist in Kontor nicht als Lieferant eingetragen.")
        val old = if (o.id > 0) db.einkaufDao().order(o.id) ?: throw Refused(ORDER_MISSING) else null
        if (old?.status == PurchaseOrderStatus.STORNIERT) throw Refused("Eine stornierte Bestellung lässt sich nicht mehr ändern.")
        val lines = o.lines.mapIndexed { i, l ->
            if (l.description.isBlank()) throw Refused("Eine Position hat keine Bezeichnung.")
            val q = num(l.quantity, "Die Menge")
            if (q <= 0) throw Refused("Die Menge muss größer als 0 sein („${l.description}“).")
            // What has arrived is not taken from the request: Einkauf.saveOrder keeps Kontor's own value.
            PurchaseOrderLine(id = l.id, orderId = 0, position = i, productId = l.productId?.takeIf { db.productDao().getById(it) != null },
                description = l.description.trim(), quantity = q, unit = l.unit.trim(), unitPriceNet = num(l.unitPriceNet, "Der Preis"),
                taxRate = tax(l.taxRate), supplierItemNumber = l.supplierItemNumber.trim())
        }
        val stored = Einkauf.saveOrder(db, PurchaseOrder(
            id = o.id, number = "", year = 0, seq = 0, supplierId = o.supplierId, orderDate = date(o.orderDate, "Das Bestelldatum"),
            expectedDate = o.expectedDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            status = old?.status ?: PurchaseOrderStatus.BESTELLT, notes = o.notes,
        ), lines, toConfirm = app.settingsRepository.settingsFlow.first().toConfirm)
        return order(app, stored)
    }

    private suspend fun setStatus(app: RechnungApp, c: C.StatusChange): C.Order {
        val db = app.database
        val o = db.einkaufDao().order(c.orderId) ?: throw Refused(ORDER_MISSING)
        val stored = when (c.status) {
            PurchaseOrderStatus.STORNIERT.name -> { Einkauf.cancel(db, o.id); db.einkaufDao().order(o.id)!! }
            // Back from STORNIERT: the status follows from what arrived.
            else -> if (o.status != PurchaseOrderStatus.STORNIERT) o else o.copy(
                status = Einkauf.statusAfterReceipt(PurchaseOrderStatus.BESTELLT, db.einkaufDao().lines(o.id)), updatedAt = System.currentTimeMillis()
            ).also { db.einkaufDao().upsertOrder(it) }
        }
        return order(app, stored)
    }

    private suspend fun saveSplits(app: RechnungApp, s: C.Splits): C.ReceivedInvoice {
        val db = app.database
        val inv = db.receivedInvoiceDao().getById(s.invoiceId) ?: throw Refused(INVOICE_MISSING)
        val splits = s.splits.map { sp ->
            val kind = SplitKind.entries.firstOrNull { it.name == sp.kind } ?: throw Refused("Unbekannte Zuordnung.")
            if (sp.purchaseOrderId != null) db.einkaufDao().order(sp.purchaseOrderId!!) ?: throw Refused(ORDER_MISSING)
            ReceivedInvoiceSplit(receivedInvoiceId = inv.id, lineIndex = sp.lineIndex, kind = kind, purchaseOrderId = sp.purchaseOrderId, suggested = sp.suggested)
        }
        if (splits.map { it.lineIndex }.toSet().size != splits.size) throw Refused("Eine Position ist doppelt zugeordnet.")
        db.withTransaction {
            db.einkaufDao().deleteSplits(inv.id)
            splits.forEach { db.einkaufDao().upsertSplit(it) }
        }
        return received(app, inv)
    }

    /** Robolectric has no PdfDocument; tests put a stand-in here (as for the GoBD archive). */
    @Volatile var pdfBytes: (de.chc.rechnung.print.PurchaseOrderData) -> ByteArray = de.chc.rechnung.print.PurchaseOrderPdfRenderer::renderBytes

    /** Renders fresh on every call into Kontor's cache and hands it over read-only. */
    private suspend fun orderPdf(app: RechnungApp, orderId: Long): Bundle {
        val data = de.chc.rechnung.print.PurchaseOrderPdfRenderer.load(app, orderId) ?: throw Refused(ORDER_MISSING)
        val dir = java.io.File(app.cacheDir, "verbund").apply { mkdirs() }
        val file = java.io.File(dir, data.fileName).apply { writeBytes(pdfBytes(data)) }
        return Bundle().apply {
            putParcelable(C.EXTRA_FILE, ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY))
            putString(C.EXTRA_FILE_NAME, data.fileName)
        }
    }

    private suspend fun addFile(app: RechnungApp, extras: Bundle?): C.ReceivedInvoice {
        @Suppress("DEPRECATION")
        val pfd = extras?.getParcelable<ParcelFileDescriptor>(C.EXTRA_FILE) ?: throw Refused(INCOMPLETE)
        val bytes = pfd.use { ParcelFileDescriptor.AutoCloseInputStream(it).use { s -> de.chc.rechnung.data.FileLimits.readCapped(s, de.chc.rechnung.data.FileLimits.DOCUMENT) } }
            ?: throw Refused(de.chc.rechnung.data.FileLimits.tooLarge(de.chc.rechnung.data.FileLimits.DOCUMENT))
        val name = extras.getString(C.EXTRA_FILE_NAME).orEmpty()
        return when (val r = ReceivedInvoices.add(app, bytes, name)) {
            is ReceivedInvoices.AddResult.Added -> received(app, app.database.receivedInvoiceDao().getById(r.id)!!)
            is ReceivedInvoices.AddResult.Duplicate -> throw Refused("Diese Rechnung ist schon gespeichert.")
            is ReceivedInvoices.AddResult.NotAnEInvoice -> throw Refused(r.reason.ifBlank { "Keine E-Rechnung erkannt." })
        }
    }
}
