package de.chc.rechnung.zeiten

import androidx.room.withTransaction
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.ui.components.FormEntry
import de.chc.rechnung.ui.components.NeedsAnswer
import de.chc.rechnung.ui.components.merge
import de.chc.verbund.KontorZeitenContract
import kotlinx.coroutines.flow.first
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Rules of the module "Zeiten & Projekte". Pure helpers (unit-tested) first, then the operations that write.
 */
object Zeiten {

    // ------------------------------------------------------------------ pure helpers

    private val HOUR_UNITS = setOf("stunde", "stunden", "std", "std.", "h")

    /** Whether a unit label means hours – used for catalogue items offered as rates and for offer lines. */
    fun isHourUnit(unit: String): Boolean = unit.trim().lowercase(Locale.GERMANY) in HOUR_UNITS

    /**
     * Reads a clock time: "7:30", "7.30", "07:30", "730", "0730", "7", "17". Returns minutes after midnight or null.
     * 24:00 is allowed as an end of day.
     */
    fun parseClock(text: String): Int? {
        val t = text.trim().replace('.', ':').replace(',', ':').replace(" ", "")
        if (t.isEmpty()) return null
        val (h, m) = when {
            t.contains(':') -> t.substringBefore(':').toIntOrNull() to t.substringAfter(':').ifEmpty { "0" }.toIntOrNull()
            t.length <= 2 -> t.toIntOrNull() to 0
            t.length in 3..4 -> t.dropLast(2).toIntOrNull() to t.takeLast(2).toIntOrNull()
            else -> null to null
        }
        if (h == null || m == null || m !in 0..59 || h !in 0..24 || (h == 24 && m != 0)) return null
        return h * 60 + m
    }

    /** Reads a duration: "2,5" / "2.5" (hours) or "2:30" (hours:minutes). Returns minutes or null; 0 is not a duration. */
    fun parseDuration(text: String): Int? {
        val t = text.trim().replace(" ", "").removeSuffix("h").removeSuffix("Std.").removeSuffix("Std")
        if (t.isEmpty()) return null
        val minutes = if (t.contains(':')) {
            val h = t.substringBefore(':').ifEmpty { "0" }.toIntOrNull() ?: return null
            val m = t.substringAfter(':').toIntOrNull() ?: return null
            if (m !in 0..59) return null
            h * 60 + m
        } else {
            val hours = t.replace(',', '.').toBigDecimalOrNull() ?: return null
            hours.multiply(BigDecimal(60)).setScale(0, RoundingMode.HALF_UP).toInt()
        }
        return minutes.takeIf { it in 1..(24 * 60) }
    }

    /** Worked minutes from a start and end time minus a break; null when the times do not make sense. */
    fun workedMinutes(start: Int, end: Int, breakMinutes: Int): Int? {
        val span = end - start
        if (span <= 0 || breakMinutes < 0 || breakMinutes >= span) return null
        return span - breakMinutes
    }

    fun clock(minutes: Int): String = "%d:%02d".format(minutes / 60, minutes % 60)

    /** Hours as a decimal with two places, as they go onto an invoice line (rounded half up). */
    fun hours(minutes: Int): Double = BigDecimal(minutes).divide(BigDecimal(60), 2, RoundingMode.HALF_UP).toDouble()

    private val hoursFmt = java.text.NumberFormat.getNumberInstance(Locale.GERMANY).apply { maximumFractionDigits = 2; minimumFractionDigits = 0 }

    /** "12,5 Std." */
    fun hoursLabel(minutes: Int): String = hoursFmt.format(hours(minutes)) + " Std."

    fun hoursLabel(hours: Double): String = hoursFmt.format(hours) + " Std."

    /** How billable hours become invoice lines (chosen when the invoice is created). */
    enum class InvoiceMode(val label: String, val hint: String) {
        GROUPED("Zusammengefasst", "Eine Zeile je Tätigkeit und Stundensatz, z. B. „Geselle – 12,5 Stunden“"),
        PER_ENTRY("Jeder Eintrag einzeln", "Eine Zeile je Eintrag mit Datum und Person")
    }

    private val dShort = DateTimeFormatter.ofPattern("dd.MM.")
    private val dFull = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    /** "03.–05.12.2026" or "05.12.2026". */
    fun periodLabel(from: LocalDate, to: LocalDate): String = when {
        from == to -> from.format(dFull)
        from.year == to.year && from.month == to.month -> "%02d.–%s".format(from.dayOfMonth, to.format(dFull))
        else -> from.format(dShort) + "–" + to.format(dFull)
    }

    /**
     * The invoice lines for [entries] (only billable, not yet billed entries are passed in).
     * Grouped: one line per activity + rate + VAT rate, in the order the activity first appears.
     * Per entry: one line per entry, by date.
     * Quantity is in hours with two decimals, unit "Stunde", the price is the rate stored on the entry.
     */
    fun invoiceLines(project: Project, entries: List<TimeEntry>, mode: InvoiceMode): List<InvoiceLineItem> {
        val sorted = entries.sortedWith(compareBy<TimeEntry>({ it.date }, { it.startMinute ?: 0 }, { it.id }))
        return when (mode) {
            InvoiceMode.GROUPED -> sorted
                .groupBy { Triple(it.activity.trim(), it.hourlyRateNet, it.taxRateType) }
                .entries.mapIndexed { i, (key, list) ->
                    val minutes = list.sumOf { it.minutes }
                    val from = list.minOf { it.date }
                    val to = list.maxOf { it.date }
                    InvoiceLineItem(
                        invoiceId = 0, position = i,
                        description = "${key.first.ifBlank { "Arbeitszeit" }} – ${project.name} (${periodLabel(from, to)})",
                        quantity = hours(minutes), unit = "Stunde",
                        unitPriceNet = key.second, taxRateType = key.third,
                        sourceProductId = list.map { it.productId }.distinct().singleOrNull()
                    )
                }
            InvoiceMode.PER_ENTRY -> sorted.mapIndexed { i, e ->
                val time = if (e.startMinute != null && e.endMinute != null) " ${clock(e.startMinute)}–${clock(e.endMinute)}" else ""
                val text = listOf(e.worker, e.activity.ifBlank { "Arbeitszeit" }).filter { it.isNotBlank() }.joinToString(", ") +
                    (if (e.description.isNotBlank()) ": ${e.description}" else "")
                InvoiceLineItem(
                    invoiceId = 0, position = i,
                    description = "${e.date.format(dFull)}$time · $text",
                    quantity = hours(e.minutes), unit = "Stunde",
                    unitPriceNet = e.hourlyRateNet, taxRateType = e.taxRateType,
                    sourceProductId = e.productId
                )
            }
        }
    }

    /** One hour line of the linked offer, shown with less weight next to what was recorded. */
    data class OfferedHours(val description: String, val offeredHours: Double, val recordedMinutes: Int?, val productId: Long?)

    /**
     * Offered vs. recorded hours. Offer lines in hours are matched to billable entries by catalogue item (internal time
     * was never offered); a line typed by hand (no catalogue item) has no match ([OfferedHours.recordedMinutes] = null).
     * Other offer lines (material, flat fees) are not hours and are left out.
     */
    fun offeredHours(offerLines: List<OfferLineItem>, entries: List<TimeEntry>): List<OfferedHours> =
        offerLines.filter { isHourUnit(it.unit) }.sortedBy { it.position }.map { line ->
            val recorded = line.sourceProductId?.let { pid -> entries.filter { it.billable && it.productId == pid }.sumOf { it.minutes } }
            OfferedHours(line.description, line.quantity, recorded, line.sourceProductId)
        }

    data class Totals(val minutes: Int, val billableOpenMinutes: Int, val billableOpenNet: Double, val billedMinutes: Int, val internalMinutes: Int)

    fun totals(entries: List<TimeEntry>): Totals {
        val open = entries.filter { it.billable && !it.isBilled }
        val net = open.sumOf { BigDecimal(it.hourlyRateNet).multiply(BigDecimal(hours(it.minutes))) }.setScale(2, RoundingMode.HALF_UP).toDouble()
        return Totals(
            minutes = entries.sumOf { it.minutes },
            billableOpenMinutes = open.sumOf { it.minutes },
            billableOpenNet = net,
            billedMinutes = entries.filter { it.isBilled }.sumOf { it.minutes },
            internalMinutes = entries.filter { !it.billable }.sumOf { it.minutes },
        )
    }

    /**
     * 738: the same for an order's hour lines ("beauftragt"). An order bills its own lines through its draft invoice,
     * so these hours are already on an invoice once the order is confirmed – see [orderBillsHours].
     */
    fun orderedHours(orderLines: List<OrderLineItem>, entries: List<TimeEntry>): List<OfferedHours> =
        offeredHours(orderLines.map {
            OfferLineItem(offerId = 0, position = it.position, description = it.description, quantity = it.quantity, unit = it.unit,
                unitPriceNet = it.unitPriceNet, taxRateType = it.taxRateType, sourceProductId = it.sourceProductId)
        }, entries)

    /** Hours the order itself already bills (its hour lines), when it has an invoice; 0 otherwise. */
    fun orderBillsHours(orderHasInvoice: Boolean, orderLines: List<OrderLineItem>): Double =
        if (!orderHasInvoice) 0.0 else orderLines.filter { isHourUnit(it.unit) }.sumOf { it.quantity }

    /**
     * 739 (Claas: „only extra hours“): what an order's own invoice already covers. The order's hour lines cover the
     * recorded billable hours of the same catalogue item (lines without item cover entries without item), the oldest
     * first. Entries already linked to [orderInvoiceId] count as covered. Returns entries to link completely and one
     * entry per item to split (covered minutes; the rest stays open and is billed from the project).
     */
    data class CoverPlan(val link: List<Long>, val split: List<Pair<Long, Int>>) { val isEmpty get() = link.isEmpty() && split.isEmpty() }

    fun orderCover(entries: List<TimeEntry>, orderLines: List<OrderLineItem>, orderInvoiceId: Long?): CoverPlan {
        if (orderInvoiceId == null) return CoverPlan(emptyList(), emptyList())
        val cover = orderLines.filter { isHourUnit(it.unit) }.groupBy { it.sourceProductId }
            .mapValues { (_, l) -> BigDecimal(l.sumOf { it.quantity }).multiply(BigDecimal(60)).setScale(0, RoundingMode.HALF_UP).toInt() }
        val link = mutableListOf<Long>(); val split = mutableListOf<Pair<Long, Int>>()
        cover.forEach { (pid, minutes) ->
            val same = entries.filter { it.billable && it.productId == pid }
            var remaining = minutes - same.filter { it.invoiceId == orderInvoiceId }.sumOf { it.minutes }
            for (e in same.filter { it.invoiceId == null }.sortedWith(compareBy({ it.date }, { it.startMinute ?: 0 }, { it.id }))) {
                if (remaining <= 0) break
                if (e.minutes <= remaining) { link += e.id; remaining -= e.minutes } else { split += e.id to remaining; remaining = 0 }
            }
        }
        return CoverPlan(link, split)
    }

    /** Minutes of [entries] covered by the order's own invoice. */
    fun coveredByOrder(entries: List<TimeEntry>, orderInvoiceId: Long?): Int =
        if (orderInvoiceId == null) 0 else entries.filter { it.invoiceId == orderInvoiceId }.sumOf { it.minutes }

    /** Name suggestion for a project made from an order (orders have no number): "Auftrag vom 03.12.2026 – TEST Kunde". */
    fun projectNameFromOrder(orderDate: LocalDate, customerName: String?): String =
        listOfNotNull("Auftrag vom " + orderDate.format(DateTimeFormatter.ofPattern("dd.MM.yyyy")), customerName?.takeIf { it.isNotBlank() }).joinToString(" – ")

    /** One project with billable time that is not on any invoice yet („Nicht abgerechnete Stunden“). */
    data class OpenProject(val project: Project, val minutes: Int, val net: Double, val oldest: LocalDate, val entries: Int)

    /** Projects with open billable time, the longest waiting first (oldest unbilled day). */
    fun openByProject(projects: List<Project>, entries: List<TimeEntry>): List<OpenProject> {
        val open = entries.filter { it.billable && !it.isBilled }.groupBy { it.projectId }
        return projects.mapNotNull { p ->
            val list = open[p.id] ?: return@mapNotNull null
            val t = totals(list)
            OpenProject(p, t.billableOpenMinutes, t.billableOpenNet, list.minOf { it.date }, list.size)
        }.sortedWith(compareBy({ it.oldest }, { it.project.name }))
    }

    /** Hours already in a draft invoice that was not issued yet – billed in the app's sense, but not sent. */
    data class DraftHours(val invoiceId: Long, val projectId: Long, val minutes: Int)

    fun hoursInDrafts(entries: List<TimeEntry>, draftInvoiceIds: Set<Long>): List<DraftHours> =
        entries.filter { it.invoiceId != null && it.invoiceId in draftInvoiceIds }
            .groupBy { it.invoiceId!! to it.projectId }
            .map { (k, list) -> DraftHours(k.first, k.second, list.sumOf { it.minutes }) }
            .sortedBy { it.invoiceId }

    /** Name suggestion for a project made from an offer: "Angebot AN-2026-003 – TEST Kunde". */
    fun projectNameFromOffer(offerNumber: String?, customerName: String?): String =
        listOfNotNull(offerNumber?.let { "Angebot $it" }, customerName?.takeIf { it.isNotBlank() }).joinToString(" – ").ifBlank { "Neues Projekt" }

    // ------------------------------------------------------------------ writing

    open class Locked(message: String) : Exception(message)
    /** The entry or project was deleted in another place meanwhile. Stored now it would be there again. */
    class Deleted(message: String = DELETED) : Locked(message), de.chc.rechnung.ui.components.NotOfferedAgain
    const val DELETED = "Dieser Zeiteintrag wurde inzwischen gelöscht. Ihre Eingaben sind nicht gespeichert, sie stehen noch hier."
    /**
     * The number now belongs to another record than the one the form had loaded: Kontor restored a backup while the Zeiten app stayed open.
     * When it was made tells them apart. Nothing is written or deleted.
     */
    private fun sameOne(stored: Long, loaded: Long, what: String, again: String) {
        if (stored != loaded) throw Locked("Hier steht inzwischen ein $what, zum Beispiel nach dem Wiederherstellen einer Sicherung. Es wurde nichts geändert. Bitte $again.")
    }
    private const val CHOOSE_ANOTHER = "Dieses Projekt wurde inzwischen gelöscht. Bitte wählen Sie ein anderes Projekt. Ihre Eingaben stehen noch hier."
    const val PROJECT_DELETED = "Dieses Projekt wurde inzwischen gelöscht. Ihre Eingaben sind nicht gespeichert, sie stehen noch hier."

    /** The entry's time changed while its form was open; [stored] is what counts now. Nothing was saved. */
    class TimeChanged(val stored: TimeEntry) : Locked("Die Zeit dieses Eintrags hat sich inzwischen geändert, zum Beispiel weil der Auftrag einen Teil " +
        "der Stunden abdeckt. Oben steht jetzt der neue Stand. Bitte prüfen Sie ihn und speichern Sie dann noch einmal.")

    /**
     * Saves a project and returns its id. [opened] is the project as the form loaded it: when the form did not change
     * the order, what happened to the stored one meanwhile (offer became an order, order copied) is kept.
     * [edit] (773): from a form; only what the user has changed is written. Changed here and elsewhere: [NeedsAnswer], nothing is written.
     */
    suspend fun saveProject(app: RechnungApp, entered: Project, opened: Project? = null, edit: FormEntry? = null): Long = app.database.withTransaction {
        require(entered.name.isNotBlank()) { "Bitte einen Namen für das Projekt eingeben." }
        var p = entered
        val db = app.database
        // Asked here, too: an older Kontor would store it again. Without an answer the read itself fails (StrictReads).
        val stored = if (p.id != 0L) db.projectDao().getById(p.id) ?: throw Deleted(PROJECT_DELETED) else null
        if (stored != null && edit != null) sameOne(stored.createdAt, entered.createdAt, "anderes Projekt", "gehen Sie zurück und öffnen Sie das Projekt neu")
        if (stored != null && edit != null) {
            val merged = ProjectParts.all().merge(edit.start, entered, stored, edit.answers)
            // Only a question needs the names; without them (a deleted order, no answer) it is asked all the same.
            if (merged.clashes.isNotEmpty()) throw NeedsAnswer(
                try { ProjectParts.all(projectNames(db, listOf(entered, stored))).merge(edit.start, entered, stored, edit.answers).clashes }
                catch (c: kotlinx.coroutines.CancellationException) { throw c } catch (_: Exception) { merged.clashes })
            p = merged.record
        }
        // With [edit] the parts have decided already, an answer of the user included.
        val orderUntouched = edit == null && stored != null && opened != null && p.orderId == opened.orderId && p.customerId == stored.customerId
        val row = if (orderUntouched) p.copy(orderId = stored.orderId) else p
        val returned = db.projectDao().upsert(withOfferOrder(db, row.copy(name = p.name.trim())))
        if (p.id != 0L) p.id else returned
    }

    private suspend fun projectNames(db: AppDatabase, projects: List<Project>): ProjectNames {
        val day = DateTimeFormatter.ofPattern("dd.MM.yyyy")
        return ProjectNames(
            projects.mapNotNull { it.customerId }.distinct().mapNotNull { db.customerDao().getById(it) }.associate { it.id to it.name },
            projects.mapNotNull { it.offerId }.distinct().mapNotNull { db.offerDao().getById(it) }.associate { it.id to "Angebot ${it.offerNumber.orEmpty()}".trim() },
            projects.mapNotNull { it.orderId }.distinct().mapNotNull { db.orderDao().getById(it) }.associate { it.id to "Auftrag vom ${it.orderDate.format(day)}" },
        )
    }

    /** Closes a project, or opens it again with null. Nothing else of it is written. */
    suspend fun setClosed(app: RechnungApp, id: Long, day: LocalDate?): Long = app.database.withTransaction {
        // Written from this one reading: with a second one a change made in Kontor in between would be lost.
        val stored = app.database.projectDao().getById(id) ?: throw Deleted(PROJECT_DELETED)
        app.database.projectDao().upsert(withOfferOrder(app.database, stored.copy(closedAt = day)))
        id
    }

    /** Deletes a project with its time entries. Not possible once an entry was billed – close the project instead. */
    suspend fun deleteProject(app: RechnungApp, id: Long) = app.database.withTransaction {
        if (app.database.timeEntryDao().forProject(id).any { it.isBilled })
            throw Locked("Zu diesem Projekt gibt es abgerechnete Zeiten. Es kann nicht gelöscht werden – schließen Sie es stattdessen ab.")
        app.database.projectDao().delete(id)
    }

    /**
     * Saves one entry; for a new entry with several [workers] (a foreman entering for the crew) one entry per person
     * with the same times. Returns the ids. A billed entry is locked ([Locked]).
     * [opened] is the entry as the form loaded it. If a matching shortened it since, the rest is an entry of its own: writing the
     * form's old length back would count that rest twice. An untouched time follows the stored one, a typed one is asked again.
     * [edit] (773) replaces [opened]: only what the user has changed is written. Anything else than the time that was changed here and
     * elsewhere: [NeedsAnswer], nothing is written. [projectMade]: when the project the user chose was made.
     */
    suspend fun saveEntries(app: RechnungApp, entry: TimeEntry, workers: List<String>, opened: TimeEntry? = null, edit: FormEntry? = null,
                            projectMade: Long? = null): List<Long> = app.database.withTransaction {
        require(entry.minutes > 0) { "Bitte eine Zeit eingeben." }
        val dao = app.database.timeEntryDao()
        var project = entry.projectId
        val chosen = if (projectMade != null || entry.id == 0L) app.database.projectDao().getById(project) else null
        if (projectMade != null) chosen?.let { sameOne(it.createdAt, projectMade, "anderes Projekt", "wählen Sie das Projekt noch einmal aus") }
        if (entry.id != 0L) {
            // Asked here, too: an older Kontor would store it again. Without an answer the read itself fails (StrictReads).
            val stored = dao.getById(entry.id) ?: throw Deleted()
            if (edit != null) sameOne(stored.createdAt, entry.createdAt, "anderer Zeiteintrag", "gehen Sie zurück und öffnen Sie den Eintrag neu")
            if (stored.isBilled && !coveredByOrderDraft(app, stored))
                throw Locked("Dieser Eintrag ist schon abgerechnet und kann nicht mehr geändert werden.")
            val mine = entry.copy(worker = workers.firstOrNull()?.trim() ?: entry.worker)
            val row = if (edit != null) {
                val names = listOf(entry.projectId, stored.projectId).distinct().mapNotNull { app.database.projectDao().getById(it) }.associate { it.id to it.name }
                val merged = EntryParts.all(names, app.settingsRepository.settingsFlow.first().isKleinunternehmer).merge(edit.start, mine, stored, edit.answers)
                if (merged.clashes.any { it.key == EntryParts.TIME }) throw TimeChanged(stored)
                if (merged.clashes.isNotEmpty()) throw NeedsAnswer(merged.clashes)
                project = merged.record.projectId
                merged.record
            } else if (opened == null || stored.minutes == opened.minutes) mine
                else if (entry.minutes == opened.minutes && entry.startMinute == opened.startMinute && entry.endMinute == opened.endMinute)
                    mine.copy(minutes = stored.minutes, startMinute = stored.startMinute, endMinute = stored.endMinute, breakMinutes = stored.breakMinutes)
                else throw TimeChanged(stored)
            if (project != stored.projectId && (chosen?.takeIf { it.id == project } ?: app.database.projectDao().getById(project)) == null) throw Locked(CHOOSE_ANOTHER)
            dao.upsert(row.copy(invoiceId = null))
            listOf(entry.id)
        } else {
            // Its hours went with it; stored without it, Kontor closed here (until 772).
            if (chosen == null) throw Locked(CHOOSE_ANOTHER)
            val names = workers.map { it.trim() }.filter { it.isNotEmpty() }.distinct().ifEmpty { listOf("") }
            val now = System.currentTimeMillis()
            // One call for the whole crew: saved for everyone or for no one.
            dao.upsertAll(names.map { entry.copy(id = 0, worker = it, invoiceId = null, createdAt = now) })
        }.also { coverIfPossible(app, project) }
    }

    /** [made]: when the entry the user saw was made. */
    suspend fun deleteEntry(app: RechnungApp, id: Long, made: Long? = null): Unit = app.database.withTransaction {
        val dao = app.database.timeEntryDao()
        val e = dao.getById(id) ?: return@withTransaction
        if (made != null) sameOne(e.createdAt, made, "anderer Zeiteintrag", "gehen Sie zurück und öffnen Sie den Eintrag neu")
        if (e.isBilled && !coveredByOrderDraft(app, e)) throw Locked("Dieser Eintrag ist schon abgerechnet und kann nicht gelöscht werden.")
        dao.delete(id)
        // Another entry may now fall under the order's hours.
        if (e.invoiceId != null) {
            // The entry is deleted, so an error here must not look as if it were not. Entries that stay linked still count as covered.
            try {
                // A step of its own: changed in Kontor meanwhile, only this is read and done again, not the deleting.
                app.database.withTransaction {
                    dao.forProject(e.projectId).filter { it.invoiceId == e.invoiceId }.map { it.copy(invoiceId = null) }
                        .let { if (it.isNotEmpty()) saveAll(dao, it) }
                }
            } catch (x: Locked) { return@withTransaction }
            coverIfPossible(app, e.projectId)
        }
    }

    /**
     * „Rechnung erstellen“: a normal draft invoice (customer, site address as delivery address, service period) from the
     * project's billable entries that are not billed yet, through [DraftInvoiceFromProject]. The entries are then linked
     * to the draft; deleting the draft releases them again (ON DELETE SET NULL). Returns the invoice id.
     */
    suspend fun createInvoice(app: RechnungApp, projectId: Long, mode: InvoiceMode, creator: DraftInvoiceFromProject = app.draftInvoiceFromProject): Long {
        val db = app.database
        return db.withTransaction {
            val project = db.projectDao().getById(projectId) ?: error("Project $projectId not found")
            val customerId = project.customerId ?: throw Locked("Bitte dem Projekt zuerst einen Kunden zuordnen.")
            val customer = db.customerDao().getById(customerId) ?: throw Locked("Der Kunde des Projekts fehlt.")
            applyOrderCover(app, projectId)
            if (customer.isDraft) throw Locked("Der Kunde ist noch unvollständig. Bitte erst unter „Kunden“ vervollständigen.")
            val open = db.timeEntryDao().forProject(projectId).filter { it.billable && !it.isBilled }
            if (open.isEmpty()) throw Locked("Es gibt keine offenen abrechenbaren Zeiten.")
            val templateId = db.invoiceTemplateDao().getDefault()?.id ?: error("No default Vordruck configured")
            val invoiceId = creator.create(project, customerId, invoiceLines(project, open, mode), open.minOf { it.date }, open.maxOf { it.date }, templateId,
                open.map { it.id })
            db.timeEntryDao().markBilled(open.map { it.id }, invoiceId)
            invoiceId
        }
    }

    /**
     * A project for an offer (from the offer screen): customer, delivery address and the offer link are taken over,
     * nothing is typed again. Returns the existing project when the offer already has one. Once the offer became an
     * order, that order's project wins and a new project belongs to the order, so no hour is billed twice.
     */
    suspend fun projectFromOffer(app: RechnungApp, offerId: Long): Long = app.database.withTransaction {
        val db = app.database
        existingProjectForOffer(db, offerId)?.let { return@withTransaction it.id }
        val offer = db.offerDao().getById(offerId) ?: error("Offer $offerId not found")
        val customer = db.customerDao().getById(offer.customerId)
        db.projectDao().upsert(
            Project(
                name = projectNameFromOffer(offer.offerNumber, customer?.name),
                customerId = offer.customerId, offerId = offer.id,
                siteAddressEnabled = offer.deliveryAddressEnabled,
                siteStreet = offer.deliveryStreet, siteHouseNumber = offer.deliveryHouseNumber,
                sitePostalCode = offer.deliveryPostalCode, siteCity = offer.deliveryCity,
                notes = offer.notes
            ).let { withOfferOrder(db, it) }
        )
    }

    /** The project of the order this offer became, otherwise the project linked to the offer. */
    suspend fun existingProjectForOffer(db: AppDatabase, offerId: Long): Project? =
        db.offerDao().getById(offerId)?.orderId?.let { db.projectDao().forOrder(it) } ?: db.projectDao().forOffer(offerId)

    /**
     * A new project that names an offer but no order joins the offer's order – unless that order has a project already
     * (one order, one project). A stored project joins only when this offer is newly chosen and none of its hours is
     * billed, so „Kein Auftrag“ stays. Also used for projects coming from the Zeiten app.
     */
    suspend fun withOfferOrder(db: AppDatabase, project: Project): Project {
        val offerId = project.offerId
        if (project.orderId != null || offerId == null) return project
        val orderId = db.offerDao().getById(offerId)?.orderId ?: return project
        if (project.id != 0L && (db.projectDao().getById(project.id)?.offerId == offerId ||
                db.timeEntryDao().forProject(project.id).any { it.isBilled })
        ) return project
        return if (db.projectDao().forOrder(orderId) != null) project else project.copy(orderId = orderId)
    }

    /**
     * 738: a project for an order (from the order screen): customer, delivery address, notes and the order link are
     * taken over. Returns the existing project when the order already has one.
     */
    suspend fun projectFromOrder(app: RechnungApp, orderId: Long): Long = app.database.withTransaction {
        val db = app.database
        db.projectDao().forOrder(orderId)?.let { return@withTransaction it.id }
        // The list of hours can be older than what is stored.
        val order = db.orderDao().getById(orderId) ?: throw Locked("Dieser Auftrag wurde inzwischen gelöscht.")
        if (order.isCancelled) throw Locked("Dieser Auftrag wurde inzwischen storniert.")
        val customer = db.customerDao().getById(order.customerId)
        db.projectDao().upsert(
            Project(
                name = projectNameFromOrder(order.orderDate, customer?.name),
                customerId = order.customerId, orderId = order.id,
                siteAddressEnabled = order.deliveryAddressEnabled,
                siteStreet = order.deliveryStreet, siteHouseNumber = order.deliveryHouseNumber,
                sitePostalCode = order.deliveryPostalCode, siteCity = order.deliveryCity,
                notes = order.notes
            )
        )
    }

    /**
     * Applies [orderCover] for one project: covered entries are linked to the order's invoice (so they count as billed
     * through the order and are never billed again); an entry crossing the limit is split in two (times are dropped,
     * the duration stays). Does nothing without an order or before the order has its invoice.
     */
    suspend fun applyOrderCover(app: RechnungApp, projectId: Long) = app.database.withTransaction {
        val db = app.database
        val orderId = db.projectDao().getById(projectId)?.orderId ?: return@withTransaction
        val order = loadOrder(app, orderId) ?: return@withTransaction
        val invoiceId = order.order.invoiceId ?: return@withTransaction
        val dao = db.timeEntryDao()
        val entries = dao.forProject(projectId)
        val plan = orderCover(entries, order.lineItems, invoiceId)
        if (plan.isEmpty) return@withTransaction
        // Two steps in the Zeiten app. Stopped in between, the linked entries count as covered and the next time does the rest.
        if (plan.link.isNotEmpty()) dao.markBilled(plan.link, invoiceId)
        val parts = plan.split.flatMap { (id, covered) ->
            val e = entries.first { it.id == id }.copy(startMinute = null, endMinute = null, breakMinutes = 0)
            listOf(e.copy(minutes = covered, invoiceId = invoiceId),
                e.copy(id = 0, minutes = e.minutes - covered, invoiceId = null, createdAt = System.currentTimeMillis()))
        }
        // One call for all parts: shortened first and the rest added after, the rest could get lost.
        if (parts.isNotEmpty()) saveAll(dao, parts)
    }

    /** All or none; in the Zeiten app a refusal while saving (an IllegalArgumentException there) becomes [Locked], which the screens show. */
    private suspend fun saveAll(dao: TimeEntryDao, entries: List<TimeEntry>) {
        try { dao.upsertAll(entries) } catch (e: IllegalArgumentException) { throw Locked(e.message ?: KontorZeitenContract.NOT_SAVED) }
    }

    /**
     * An order as the module sees it: when the order's invoice was cancelled (Storno), the order counts as having no
     * invoice, so it covers no hours any more and they are billed from the project.
     */
    suspend fun loadOrder(app: RechnungApp, orderId: Long): de.chc.rechnung.data.OrderWithLineItems? {
        val o = app.database.orderDao().getWithLineItems(orderId) ?: return null
        val invoiceId = o.order.invoiceId ?: return o
        // 770: an invoice that is not there covers nothing either.
        return if ((app.database.invoiceDao().getById(invoiceId)?.status ?: InvoiceStatus.CANCELLED) == InvoiceStatus.CANCELLED) o.copy(order = o.order.copy(invoiceId = null)) else o
    }

    /**
     * Storno of an invoice (called by the invoice repository inside its transaction): every entry billed on the
     * cancelled invoice – from the project or covered by its order – becomes billable again.
     */
    suspend fun releaseCancelledInvoice(app: RechnungApp, invoiceId: Long): Int = app.database.timeEntryDao().releaseInvoice(invoiceId)

    /** Billable minutes on an invoice, for the Storno dialog. */
    suspend fun minutesOnInvoice(app: RechnungApp, invoiceId: Long): Int = app.database.timeEntryDao().forInvoice(invoiceId).sumOf { it.minutes }

    /** [applyOrderCover] for every project with an order (before showing open hours). Returns the first reason, as [coverIfPossible]. */
    suspend fun applyAllOrderCovers(app: RechnungApp): String? =
        app.database.projectDao().getAll().filter { it.orderId != null }.map { coverIfPossible(app, it.id) }.firstOrNull { it != null }

    /**
     * [applyOrderCover], but without an answer from Kontor it waits for the next time hours are shown: what the user
     * just saved must not look failed because of it (770). Returns Kontor's reason when it refused, for the pages that show the
     * hours; null when all is done or Kontor did not answer.
     */
    suspend fun coverIfPossible(app: RechnungApp, projectId: Long): String? =
        try { applyOrderCover(app, projectId); null }
        catch (e: Locked) { e.message.takeUnless { it == KontorZeitenContract.NO_KONTOR || it == KontorZeitenContract.NOT_SAVED } }

    /**
     * True when [e] is only "billed" by covering it with its order's invoice and that invoice is still a draft – then it
     * may be changed or deleted (the cover is applied again afterwards).
     */
    suspend fun coveredByOrderDraft(app: RechnungApp, e: TimeEntry): Boolean {
        val db = app.database
        val invoiceId = e.invoiceId ?: return false
        val orderId = db.projectDao().getById(e.projectId)?.orderId ?: return false
        if (db.orderDao().getById(orderId)?.invoiceId != invoiceId) return false
        return db.invoiceDao().getById(invoiceId)?.status == InvoiceStatus.DRAFT
    }

    /** Rate products: catalogue items priced per hour. */
    suspend fun rateProducts(app: RechnungApp) = app.database.productDao().getAll().filter { isHourUnit(it.unit) }

    /**
     * What a new entry starts with: the last entry of the same project, else of any project. With [billableOnly] the
     * last billable one – activity and rate come from there, so one internal hour does not turn the next entry internal.
     */
    suspend fun lastEntry(app: RechnungApp, projectId: Long?, billableOnly: Boolean = false): TimeEntry? {
        val dao = app.database.timeEntryDao()
        fun pick(list: List<TimeEntry>) = list.filter { !billableOnly || it.billable }.maxByOrNull { it.id }
        return projectId?.let { pick(dao.forProject(it)) } ?: pick(dao.getAll())
    }

    val RATES = listOf(TaxRateType.STANDARD, TaxRateType.REDUCED, TaxRateType.ZERO)
}

/**
 * Creates the draft invoice for a project. Owned by this module, implemented by invoicing
 * ([de.chc.rechnung.domain.InvoiceFromProjectCreator]) – the same pattern as DraftInvoiceFromOrder / DraftInvoiceFromOffer.
 */
fun interface DraftInvoiceFromProject {
    /** [entryIds]: the hours on the draft; a creator in another app links them in the same step (inside Kontor the caller's transaction does). */
    suspend fun create(project: Project, customerId: Long, lines: List<InvoiceLineItem>, from: LocalDate, to: LocalDate, templateId: Long,
                       entryIds: List<Long>): Long
}

/**
 * What other modules read from this one (customers' history, offers, Home). Read-only. While the module is switched
 * off ([de.chc.rechnung.Modules.zeiten], v1.0) the reads for Home and the customer's history return nothing without
 * touching the database, so a hidden module costs no queries.
 */
object ZeitenSource {
    data class ProjectSummary(val project: Project, val totals: Zeiten.Totals)

    /**
     * After Zeiten moved to its own app (S, Z #38/#39): the reads go there, live over the Verbund. Set by Kontor only
     * (RechnungApp.onCreate); answers null before the move and always in the Zeiten app itself, so the local database
     * is read. With the Zeiten app missing it answers empty lists and 0 – never Kontor's frozen copy.
     */
    interface Live {
        suspend fun projects(customerId: Long?): List<ProjectSummary>
        suspend fun openMinutes(): Int
    }
    @Volatile var live: (RechnungApp) -> Live? = { null }

    suspend fun projectForOffer(app: RechnungApp, offerId: Long): Project? {
        val l = live(app) ?: return Zeiten.existingProjectForOffer(app.database, offerId)
        return l.projects(null).firstOrNull { it.project.offerId == offerId }?.project
    }

    /** 738: the project for an order, if there is one (order screen). */
    suspend fun projectForOrder(app: RechnungApp, orderId: Long): Project? {
        val l = live(app) ?: return app.database.projectDao().forOrder(orderId)
        return l.projects(null).firstOrNull { it.project.orderId == orderId }?.project
    }

    /**
     * Names of the customer's open projects (not closed), newest first – offered as „Vorhaben“ on a new
     * Abschlagsrechnung (Claas 18.12.). Empty while the module is off. Kontor reads only this, so it keeps working
     * when Zeiten becomes its own app (then this asks the Zeiten app through the Verbund).
     */
    suspend fun openProjectNames(app: RechnungApp, customerId: Long): List<String> =
        if (!de.chc.rechnung.Modules.zeiten) emptyList()
        else (live(app)?.projects(customerId)?.map { it.project } ?: app.database.projectDao().forCustomer(customerId))
            .filter { !it.isClosed }.sortedByDescending { it.createdAt }
            .map { it.name.trim() }.filter { it.isNotBlank() }.distinct()

    suspend fun forCustomer(app: RechnungApp, customerId: Long): List<ProjectSummary> =
        if (!de.chc.rechnung.Modules.zeiten) emptyList()
        else live(app)?.projects(customerId)
            ?: app.database.projectDao().forCustomer(customerId).map { ProjectSummary(it, Zeiten.totals(app.database.timeEntryDao().forProject(it.id))) }

    /**
     * Billable hours not on an invoice yet, over all projects (Home). Hours an order already bills are not counted.
     * Read-only: the cover is worked out here, not saved (Home must not write; saving happens in the module's screens).
     */
    suspend fun openBillableMinutes(app: RechnungApp): Int {
        if (!de.chc.rechnung.Modules.zeiten) return 0
        live(app)?.let { return it.openMinutes() }
        val db = app.database
        val all = db.timeEntryDao().getAll()
        val open = all.filter { it.billable && !it.isBilled }.sumOf { it.minutes }
        val pendingCover = db.projectDao().getAll().filter { it.orderId != null }.sumOf { p ->
            val order = Zeiten.loadOrder(app, p.orderId!!) ?: return@sumOf 0
            val entries = all.filter { it.projectId == p.id }
            val plan = Zeiten.orderCover(entries, order.lineItems, order.order.invoiceId)
            entries.filter { it.id in plan.link }.sumOf { it.minutes } + plan.split.sumOf { it.second }
        }
        return open - pendingCover
    }
}
