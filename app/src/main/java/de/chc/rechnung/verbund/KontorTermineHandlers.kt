package de.chc.rechnung.verbund

import android.os.Bundle
import androidx.room.withTransaction
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.OfferStatus
import de.chc.rechnung.data.OrderStatus
import de.chc.rechnung.termine.Appointment
import de.chc.rechnung.termine.AppointmentSkip
import de.chc.rechnung.termine.AppointmentDone
import de.chc.rechnung.termine.TermineMapping
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import de.chc.verbund.KontorTermineContract as C
import de.chc.verbund.VerbundPaging

/**
 * Kontor's answers to the Termine app (S, KontorTermineContract; tables from schema 41). Reads send what the app shows;
 * writes answer [C.Answer]; the module apps hear of every change through [ModuleChanges] (table observer). „Erledigt“ changes the linked order only when the app asked the user (Claas Q8).
 */
object KontorTermineHandlers {
    val METHODS = setOf(C.LIST, C.GET, C.CUSTOMERS, C.LINKS, C.WORKERS, C.SAVE, C.DELETE, C.SKIP, C.DONE)
    private val WRITES = setOf(C.SAVE, C.DELETE, C.SKIP, C.DONE)
    private val DE = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private const val SAVE_FAILED = "Kontor konnte das nicht speichern. Bitte versuchen Sie es noch einmal."

    fun call(app: RechnungApp, method: String, arg: String?, extras: Bundle? = null): Bundle? = runBlocking {
        val json: String? = try {
            when (method) {
                C.LIST -> C.range(arg)?.let { r ->
                    VerbundPaging.request(extras)?.let { p -> return@runBlocking page(app, LocalDate.parse(r.from), LocalDate.parse(r.to), p) }
                    list(app, LocalDate.parse(r.from), LocalDate.parse(r.to))
                }
                C.GET -> arg?.toLongOrNull()?.let { id -> app.database.appointmentDao().getById(id)?.let { C.terminJson(display(app, listOf(it)).single()) } }
                C.CUSTOMERS -> {
                    val places = app.database.customerAddressDao().allAddresses().filter { it.isDelivery && it.street.isNotBlank() }
                        .groupBy({ it.customerId }) { C.Place(it.label, it.street, it.houseNumber, it.postalCode, it.city) }
                    val all = app.database.customerDao().getAll().filter { it.contactRole.isCustomer && !it.isDraft }.sortedBy { it.name.lowercase() }
                    fun kunde(c: Customer) = C.Kunde(c.id, c.customerNumber.orEmpty(), c.name, address(c), places[c.id].orEmpty())
                    VerbundPaging.request(extras)?.let { p ->
                        return@runBlocking VerbundPaging.pageOf(p, all, { it.id }, { org.json.JSONArray(C.kundenJson(listOf(kunde(it)))).getJSONObject(0) })
                    }
                    C.kundenJson(all.map(::kunde))
                }
                C.LINKS -> arg?.toLongOrNull()?.let { C.linksJson(links(app, it)) }
                C.WORKERS -> C.workersJson(app.database.appointmentDao().knownWorkers())
                C.SAVE -> C.termin(arg)?.let { t -> RequestKeys.once(app.database, extras?.getString(de.chc.verbund.PendingRequests.EXTRA),
                    made = { if (t.id == 0L) listOf(it.getJSONObject("value").getLong("id")) else emptyList() },
                    exists = { app.database.appointmentDao().getById(it) != null }) { save(app, t) } }
                    ?: return@runBlocking C.bundle(C.errorJson(C.UNCLEAR))
                C.DELETE -> arg?.toLongOrNull()?.let { id ->
                    app.database.appointmentDao().delete(id); C.okJson(C.deletedJson(id))
                }
                C.SKIP -> C.skip(arg)?.let { skip(app, it) }
                C.DONE -> C.done(arg)?.let { done(app, it) }
                else -> return@runBlocking null
            }
        } catch (e: IllegalArgumentException) {
            if (method in WRITES) C.errorJson(de.chc.rechnung.ui.components.ownReason(e) ?: SAVE_FAILED) else return@runBlocking null
        } catch (e: Exception) {
            // A failed read is no answer – also for GET, where „null“ below would mean „gone“.
            if (method in WRITES) C.errorJson(SAVE_FAILED) else return@runBlocking null
        }
        // GET of a deleted appointment answers JSON null („gone“); any other failed read answers nothing („no answer“).
        json?.let(C::bundle) ?: if (method == C.GET) C.bundle("null") else null
    }

    private suspend fun list(app: RechnungApp, from: LocalDate, to: LocalDate): String {
        val dao = app.database.appointmentDao()
        val touching = dao.touching(from, to)
        val skips = dao.skips(touching.filter { it.repeatRule != null }.map { it.id })
        return C.weekJson(C.Week(display(app, touching), skips.map { C.Skip(it.appointmentId, it.date.toString()) }))
    }

    /** [list] in pages ([VerbundPaging]): each page carries its appointments and the cancelled dates of its series. */
    private suspend fun page(app: RechnungApp, from: LocalDate, to: LocalDate, p: VerbundPaging.Request): Bundle {
        val rows = app.database.verbundPageDao().appointments(from, to, p.after, p.limit + 1)
        val termine = display(app, rows)
        val skips = app.database.appointmentDao().skips(rows.filter { it.repeatRule != null }.map { it.id })
            .map { C.Skip(it.appointmentId, it.date.toString()) }
        return VerbundPaging.page(p, termine, { it.id }, { org.json.JSONObject(C.terminJson(it)) }) { sent ->
            val ids = (0 until sent.length()).mapTo(HashSet()) { sent.getJSONObject(it).getLong("id") }
            org.json.JSONObject(C.weekJson(C.Week(emptyList(), skips.filter { it.id in ids }))).put("termine", sent).toString()
        }
    }

    /** Adds workers and the display fields (customer name, place, link label) to stored appointments. */
    private suspend fun display(app: RechnungApp, list: List<Appointment>): List<C.Termin> {
        if (list.isEmpty()) return emptyList()
        val db = app.database
        val workers = db.appointmentDao().workers(list.map { it.id }).groupBy({ it.appointmentId }, { it.worker })
        val series = list.filter { it.repeatRule != null }.map { it.id }
        val dones = if (series.isEmpty()) emptyMap() else
            db.appointmentDao().dones(series).groupBy({ it.appointmentId }, { it.date.toString() })
        val customers = HashMap<Long, Customer?>()
        return list.map { a ->
            val c = a.customerId?.let { id -> customers.getOrPut(id) { db.customerDao().getById(id) } }
            val order = a.orderId?.let { db.orderDao().getById(it) }
            val place = when (a.addressMode) {
                "OWN" -> ""
                "CUSTOMER" -> order?.takeIf { it.deliveryAddressEnabled }?.let { address(it.deliveryStreet, it.deliveryHouseNumber, it.deliveryPostalCode, it.deliveryCity) }
                    ?.ifBlank { null } ?: c?.let(::address).orEmpty()
                else -> address(a.street, a.houseNumber, a.postalCode, a.city)
            }
            val link = when {
                order != null -> "Auftrag " + orderLabel(order)
                a.offerId != null -> db.offerDao().getById(a.offerId)?.let { "Angebot " + offerLabel(it) }
                a.projectId != null -> db.projectDao().getById(a.projectId)?.let { "Projekt " + it.name }
                else -> null
            }
            TermineMapping.termin(a, workers[a.id].orEmpty().sortedBy { it.lowercase() }, c?.name.orEmpty(), place, link.orEmpty())
                .copy(doneDates = dones[a.id].orEmpty().sorted())
        }
    }

    private fun address(c: Customer) = address(c.street, c.houseNumber, c.postalCode, c.city)
    private fun address(street: String, no: String, plz: String, city: String) =
        listOf("$street $no".trim(), "$plz $city".trim()).filter { it.isNotBlank() }.joinToString(", ")
    private fun orderLabel(o: de.chc.rechnung.data.Order) = listOfNotNull(o.deliveryNoteNumber, "vom ${o.orderDate.format(DE)}").joinToString(" ")
    private fun offerLabel(o: de.chc.rechnung.data.Offer) = listOfNotNull(o.offerNumber ?: "Entwurf", "vom ${o.offerDate.format(DE)}").joinToString(" ")

    /** The customer's open orders, offers and projects – what an appointment can belong to. */
    private suspend fun links(app: RechnungApp, customerId: Long): C.Links {
        val db = app.database
        val orders = db.orderDao().observeAll().first().filter { it.customerId == customerId && it.status != OrderStatus.GELIEFERT && it.status != OrderStatus.STORNIERT }
        val offers = db.offerDao().getAll().filter { it.customerId == customerId && it.status in setOf(OfferStatus.ENTWURF, OfferStatus.OFFEN, OfferStatus.ANGENOMMEN) }
        val projects = db.projectDao().getAll().filter { it.customerId == customerId && it.closedAt == null }
        return C.Links(
            orders.sortedByDescending { it.orderDate }.map { o ->
                C.Link(o.id, orderLabel(o), if (o.deliveryAddressEnabled) address(o.deliveryStreet, o.deliveryHouseNumber, o.deliveryPostalCode, o.deliveryCity) else "")
            },
            offers.sortedByDescending { it.offerDate }.map { C.Link(it.id, offerLabel(it)) },
            projects.sortedBy { it.name.lowercase() }.map { p ->
                C.Link(p.id, p.name, if (p.siteAddressEnabled) address(p.siteStreet, p.siteHouseNumber, p.sitePostalCode, p.siteCity) else "")
            },
        )
    }

    private suspend fun save(app: RechnungApp, t: C.Termin): String {
        val db = app.database
        val dao = db.appointmentDao()
        require(t.title.isNotBlank()) { "Bitte geben Sie dem Termin einen Titel." }
        val day = runCatching { LocalDate.parse(t.date) }.getOrNull() ?: throw IllegalArgumentException("Das Datum fehlt.")
        t.endDate?.let { require(!LocalDate.parse(it).isBefore(day)) { "Der letzte Tag liegt vor dem ersten." } }
        // Links to records Kontor no longer has are dropped rather than refused (generous; the app shows what is left).
        val customer = t.customerId?.let { db.customerDao().getById(it) }
        val clean = t.copy(
            customerId = customer?.id,
            orderId = t.orderId?.takeIf { db.orderDao().getById(it) != null },
            offerId = t.offerId?.takeIf { db.offerDao().getById(it) != null },
            projectId = t.projectId?.takeIf { db.projectDao().getById(it) != null },
            addressMode = if (customer == null && t.addressMode == "CUSTOMER") "OTHER" else t.addressMode,
        )
        val old = if (t.id != 0L) dao.getById(t.id) ?: throw IllegalArgumentException("Diesen Termin gibt es nicht mehr.") else null
        val id = db.withTransaction {
            val stored = TermineMapping.appointment(clean, createdAt = old?.createdAt ?: System.currentTimeMillis())
                .copy(status = old?.status ?: "GEPLANT", doneAt = old?.doneAt)
            val newId = dao.upsert(stored).let { if (t.id != 0L) t.id else it }
            dao.setWorkers(newId, t.workers.map { it.trim() }.filter { it.isNotEmpty() }.distinct())
            newId
        }
        return C.okJson(C.terminJson(display(app, listOf(dao.getById(id)!!)).single()))
    }

    private suspend fun skip(app: RechnungApp, s: C.Skip): String {
        val dao = app.database.appointmentDao()
        val a = dao.getById(s.id) ?: throw IllegalArgumentException("Diesen Termin gibt es nicht mehr.")
        val date = LocalDate.parse(s.date)
        if (s.skipped) dao.addSkip(AppointmentSkip(a.id, date)) else dao.removeSkip(a.id, date)
        return C.okJson(C.terminJson(display(app, listOf(a)).single()))
    }

    /**
     * Erledigt (or back to geplant). [C.Done.orderDelivered]: the linked order is marked geliefert on that day – an order
     * not confirmed yet is confirmed on the same day, as in Kontor's own order screen (that also creates its draft
     * invoice). [C.Done.takeDateForInvoice]: that day becomes the Leistungsdatum of the order's invoice while it is a draft.
     * A series is marked done per date (table appointment_dones); its own status is not touched.
     * All of it or nothing.
     */
    private suspend fun done(app: RechnungApp, d: C.Done): String = app.database.withTransaction {
        val db = app.database
        val dao = db.appointmentDao()
        val a = dao.getById(d.id) ?: throw IllegalArgumentException("Diesen Termin gibt es nicht mehr.")
        val date = LocalDate.parse(d.date)
        if (d.done && (d.orderDelivered || d.takeDateForInvoice)) {
            val order = a.orderId?.let { db.orderDao().getById(it) } ?: throw IllegalArgumentException("Den Auftrag zu diesem Termin gibt es nicht mehr.")
            require(order.status != OrderStatus.STORNIERT) { "Der Auftrag ist storniert." }
            val updated = if (d.orderDelivered && order.geliefertAt == null)
                app.orderRepository.markStages(order.id, bestaetigtAt = order.bestaetigtAt ?: date, geliefertAt = date) else order
            if (d.takeDateForInvoice) updated.invoiceId?.let { db.invoiceDao().getById(it) }?.takeIf { it.status == InvoiceStatus.DRAFT }?.let {
                db.invoiceDao().upsert(it.copy(performanceDate = date))
            }
        }
        if (a.repeatRule != null) {
            // Series (schema 42): only this date; the series itself stays geplant.
            if (d.done) dao.addDone(AppointmentDone(a.id, date)) else dao.removeDone(a.id, date)
        } else dao.upsert(a.copy(status = if (d.done) "ERLEDIGT" else "GEPLANT", doneAt = if (d.done) date else null))
        C.okJson(C.terminJson(display(app, listOf(dao.getById(a.id)!!)).single()))
    }
}
