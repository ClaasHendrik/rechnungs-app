package de.chc.rechnung.domain

import androidx.room.withTransaction
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.RecurringInterval
import de.chc.rechnung.data.RecurringInvoice
import de.chc.rechnung.data.RecurringInvoiceLine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * 730 (M12, Claas 10.12.2026): recurring invoices.
 *
 * - A period is [RecurringInvoice.nextPeriodStart] … start + interval − 1 day. Once its last day has come, a **draft**
 *   is created (never a finished invoice); the user checks and finalizes it.
 * - Periods starting in a month outside [RecurringInvoice.monthsMask] are skipped (season months).
 * - Months missed while the app was not opened are caught up on the next start.
 * - [RecurringInvoice.endDate] ends the plan; a period cut by it is billed up to that day.
 * - The draft carries the period as Leistungszeitraum (performanceDate … performanceEndDate).
 * - 734 (C13): the due date follows the plan's [de.chc.rechnung.data.DueRule] (default: 1st of the month after the
 *   period, moved to the next working day); see [DueDates].
 * - 734 (D5): a period that already has an invoice from this plan is never billed twice. Drafts for periods that
 *   ended before a backup was restored get an internal note asking to check them (the lost data may have billed them).
 */
object RecurringInvoices {
    private val mutex = Mutex()
    private val monthFmt = DateTimeFormatter.ofPattern("MM.yyyy")
    private val dayFmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    /** Set after a start that created drafts, so the UI can say so once. */
    val lastCreated = MutableStateFlow(0)

    /** Ui-choice key: date of the last restore (set by BackupService.restore). */
    const val RESTORED_ON_KEY = "recurring_restored_on"

    const val RESTORE_NOTE = "Nach dem Wiederherstellen einer Sicherung angelegt. Bitte prüfen Sie, ob dieser Zeitraum schon berechnet wurde."

    /** Safety stop for a plan started far in the past (10 years of monthly periods, ~4½ years of two-weekly ones). */
    private const val MAX_PERIODS_PER_RUN = 120

    fun periodEnd(start: LocalDate, interval: RecurringInterval): LocalDate = interval.advance(start).minusDays(1)

    fun inSeason(mask: Int, month: Int): Boolean = mask and (1 shl (month - 1)) != 0

    fun monthName(month: Int): String = java.time.Month.of(month).getDisplayName(TextStyle.FULL, Locale.GERMANY)

    /** "April–Oktober", "ganzjährig", or a list such as "Jan., März, Mai". */
    fun seasonLabel(mask: Int): String {
        if (mask and RecurringInvoice.ALL_MONTHS == RecurringInvoice.ALL_MONTHS) return "ganzjährig"
        val months = (1..12).filter { inSeason(mask, it) }
        if (months.isEmpty()) return "keine Monate"
        // One run of months, also across the turn of the year (winter season "Oktober–März").
        val prev = { m: Int -> if (m == 1) 12 else m - 1 }
        val runStarts = months.filter { !inSeason(mask, prev(it)) }
        if (runStarts.size == 1 && months.size > 2) {
            val first = runStarts.single()
            val last = generateSequence(first) { if (it == 12) 1 else it + 1 }.take(months.size).last()
            return "${monthName(first)}–${monthName(last)}"
        }
        return months.joinToString(", ") { java.time.Month.of(it).getDisplayName(TextStyle.SHORT, Locale.GERMANY) }
    }

    fun periodLabel(start: LocalDate, end: LocalDate): String =
        if (start.dayOfMonth == 1 && end == start.withDayOfMonth(start.lengthOfMonth())) "${monthName(start.monthValue)} ${start.year}"
        else "${start.format(dayFmt)} – ${end.format(dayFmt)}"

    /** The next period that will get a draft (skipping months out of season), or null if the plan has ended. */
    fun nextBilledPeriod(plan: RecurringInvoice): Pair<LocalDate, LocalDate>? {
        var start = plan.nextPeriodStart
        repeat(60) {  // 757: two-weekly periods need up to ~26 steps to skip a long off-season
            if (plan.endDate != null && start.isAfter(plan.endDate)) return null
            val end = periodEnd(start, plan.interval).let { e -> plan.endDate?.let { if (it.isBefore(e)) it else e } ?: e }
            if (inSeason(plan.monthsMask, start.monthValue)) return start to end
            start = plan.interval.advance(start)
        }
        return null
    }

    /**
     * Creates the drafts of every period that has ended by [today]. Returns the new invoice ids.
     * One transaction per draft, together with advancing the plan, so a crash can neither skip nor double a period.
     */
    suspend fun createDue(app: RechnungApp, today: LocalDate = LocalDate.now()): List<Long> = mutex.withLock {
        val db = app.database
        val dao = db.recurringInvoiceDao()
        val created = mutableListOf<Long>()
        val settings = app.settingsRepository.settingsFlow.first()
        val kleinunternehmer = settings.isKleinunternehmer
        val restoredOn = app.settingsRepository.uiChoice(RESTORED_ON_KEY, "").first().let { runCatching { LocalDate.parse(it) }.getOrNull() }
        for (stale in dao.getActive()) {
            var guard = 0
            while (guard++ < MAX_PERIODS_PER_RUN) {
                val plan = dao.getById(stale.id) ?: break
                if (!plan.active) break
                val start = plan.nextPeriodStart
                if (plan.endDate != null && start.isAfter(plan.endDate)) break
                val fullEnd = periodEnd(start, plan.interval)
                val end = plan.endDate?.let { if (it.isBefore(fullEnd)) it else fullEnd } ?: fullEnd
                if (end.isAfter(today)) break
                val next = plan.interval.advance(start)
                db.withTransaction {
                    // D5: never a second invoice for the same period of the same plan.
                    if (inSeason(plan.monthsMask, start.monthValue) && db.invoiceDao().countForRecurringPeriod(plan.id, start) == 0) {
                        val cal = calendarFor(app, settings, plan.customerId)
                        val id = createDraft(app, plan, dao.linesFor(plan.id), start, end, today, kleinunternehmer, cal)
                        if (restoredOn != null && end.isBefore(restoredOn)) db.invoiceDao().setInternalNote(id, RESTORE_NOTE)
                        created += id
                    }
                    dao.upsert(plan.copy(nextPeriodStart = next))
                }
            }
        }
        if (created.isNotEmpty()) {
            ExportLog.record(app, "Wiederkehrende Entwürfe erstellt", "${created.size} Entwurf/Entwürfe zum Prüfen")
            lastCreated.value = lastCreated.value + created.size
        }
        created
    }

    /** Holiday calendar for a plan's due dates: the company's state, or the customer's if so set and stored. */
    suspend fun calendarFor(app: RechnungApp, settings: de.chc.rechnung.data.BusinessSettings, customerId: Long): Holidays.Calendar {
        val own = Holidays.calendarOf(settings)
        if (!settings.holidaysByCustomer) return own
        val state = app.database.customerDao().getById(customerId)?.federalState?.takeIf { it in Holidays.STATES }
        return if (state == null || state == own.state) own else Holidays.Calendar(state)
    }

    /**
     * The periods that would get a draft right away if a plan like [plan] were saved [today], with their due dates.
     * For the warning „Zahlung vor heute fällig“ (C13).
     */
    fun immediateDrafts(plan: RecurringInvoice, today: LocalDate, cal: Holidays.Calendar): List<Pair<LocalDate, LocalDate>> {
        val out = mutableListOf<Pair<LocalDate, LocalDate>>()
        var start = plan.nextPeriodStart
        var guard = 0
        while (guard++ < MAX_PERIODS_PER_RUN) {
            if (plan.endDate != null && start.isAfter(plan.endDate)) break
            val fullEnd = periodEnd(start, plan.interval)
            val end = plan.endDate?.let { if (it.isBefore(fullEnd)) it else fullEnd } ?: fullEnd
            if (end.isAfter(today)) break
            if (inSeason(plan.monthsMask, start.monthValue)) out += end to DueDates.dueDate(plan, end, today, cal)
            start = plan.interval.advance(start)
        }
        return out
    }

    /** The next [count] billed periods from [plan]'s next period, as (start, end) – for the preview „Nächste Entwürfe“. */
    fun upcoming(plan: RecurringInvoice, count: Int): List<Pair<LocalDate, LocalDate>> {
        val out = mutableListOf<Pair<LocalDate, LocalDate>>()
        var start = plan.nextPeriodStart
        var guard = 0
        while (out.size < count && guard++ < 60) {
            if (plan.endDate != null && start.isAfter(plan.endDate)) break
            val fullEnd = periodEnd(start, plan.interval)
            val end = plan.endDate?.let { if (it.isBefore(fullEnd)) it else fullEnd } ?: fullEnd
            if (inSeason(plan.monthsMask, start.monthValue)) out += start to end
            start = plan.interval.advance(start)
        }
        return out
    }

    private suspend fun createDraft(
        app: RechnungApp, plan: RecurringInvoice, lines: List<RecurringInvoiceLine>,
        start: LocalDate, end: LocalDate, today: LocalDate, kleinunternehmer: Boolean, cal: Holidays.Calendar
    ): Long {
        val db = app.database
        val template = db.invoiceTemplateDao().getById(plan.templateId) ?: db.invoiceTemplateDao().getDefault()
            ?: db.invoiceTemplateDao().observeAll().first().first()
        val invoice = Invoice(
            customerId = plan.customerId, templateId = template.id, invoiceDate = today,
            performanceDate = start, performanceEndDate = end,
            paymentTermsDays = plan.paymentTermsDays, firstDueDate = DueDates.dueDate(plan, end, today, cal),
            fixedDueDate = plan.dueRule != de.chc.rechnung.data.DueRule.PAYMENT_TERM,
            status = InvoiceStatus.DRAFT, kleinunternehmerAtIssue = kleinunternehmer,
            discountPercent = plan.discountPercent, taxRelevant = plan.taxRelevant, paymentType = plan.paymentType,
            deliveryAddressEnabled = plan.deliveryAddressEnabled, deliveryName = plan.deliveryName,
            deliveryStreet = plan.deliveryStreet, deliveryHouseNumber = plan.deliveryHouseNumber,
            deliveryPostalCode = plan.deliveryPostalCode, deliveryCity = plan.deliveryCity,
            notes = plan.notes, recurringId = plan.id, introText = plan.introText
        )
        val items = lines.map {
            InvoiceLineItem(
                invoiceId = 0, position = it.position, description = it.description, quantity = it.quantity, unit = it.unit,
                unitPriceNet = it.unitPriceNet, taxRateType = it.taxRateType, attributeValuesJson = it.attributeValuesJson,
                sourceProductId = it.sourceProductId, grossPricing = it.grossPricing && !kleinunternehmer
            )
        }
        return app.invoiceRepository.saveDraft(invoice, items)
    }

    /** Default first period of a plan made from [invoice]: the month after the invoice's (last) service day. */
    fun defaultFirstStart(invoice: Invoice): LocalDate =
        (invoice.performanceEndDate ?: invoice.performanceDate ?: invoice.invoiceDate).withDayOfMonth(1).plusMonths(1)

    /** Creates a plan from an invoice (draft or issued): customer, template, payment, delivery address and all lines. */
    suspend fun createFromInvoice(
        app: RechnungApp, invoiceId: Long, name: String, interval: RecurringInterval, firstStart: LocalDate,
        monthsMask: Int, endDate: LocalDate?,
        dueRule: de.chc.rechnung.data.DueRule = de.chc.rechnung.data.DueRule.DAY_OF_MONTH, dueDay: Int = 1, dueWeekday: Int = 4,
        paymentTermsDays: Int? = null
    ): Long {
        val db = app.database
        val (inv, items) = app.invoiceRepository.getInvoiceWithLineItems(invoiceId) ?: throw de.chc.rechnung.ui.components.Refusal("Rechnung nicht gefunden.")
        return db.withTransaction {
            val id = db.recurringInvoiceDao().upsert(
                RecurringInvoice(
                    name = name.trim(), customerId = inv.customerId, templateId = inv.templateId, interval = interval,
                    monthsMask = monthsMask, nextPeriodStart = if (interval.weekly) firstStart else firstStart.withDayOfMonth(1), endDate = endDate,
                    paymentTermsDays = (paymentTermsDays ?: inv.paymentTermsDays).coerceAtLeast(0), paymentType = inv.paymentType,
                    dueRule = dueRule, dueDay = dueDay, dueWeekday = dueWeekday,
                    discountPercent = inv.discountPercent, taxRelevant = inv.taxRelevant,
                    deliveryAddressEnabled = inv.deliveryAddressEnabled, deliveryName = inv.deliveryName,
                    deliveryStreet = inv.deliveryStreet, deliveryHouseNumber = inv.deliveryHouseNumber,
                    deliveryPostalCode = inv.deliveryPostalCode, deliveryCity = inv.deliveryCity,
                    notes = inv.notes, introText = inv.introText, createdFromInvoiceId = inv.id
                )
            )
            db.recurringInvoiceDao().upsertLines(items.filter { it.deductsInvoiceId == null }.mapIndexed { i, it ->
                RecurringInvoiceLine(
                    recurringId = id, position = i, description = it.description, quantity = it.quantity, unit = it.unit,
                    unitPriceNet = it.unitPriceNet, taxRateType = it.taxRateType, attributeValuesJson = it.attributeValuesJson,
                    sourceProductId = it.sourceProductId, grossPricing = it.grossPricing
                )
            })
            ExportLog.record(app, "Wiederkehrende Rechnung eingerichtet", "${name.trim()}, ${interval.label}, ab ${firstStart.format(if (interval.weekly) dayFmt else monthFmt)}")
            id
        }
    }

    /** Saves a changed plan and its lines (positions renumbered). */
    suspend fun save(app: RechnungApp, plan: RecurringInvoice, lines: List<RecurringInvoiceLine>) {
        val db = app.database
        db.withTransaction {
            db.recurringInvoiceDao().upsert(plan)
            db.recurringInvoiceDao().deleteLines(plan.id)
            db.recurringInvoiceDao().upsertLines(lines.mapIndexed { i, l -> l.copy(id = 0, recurringId = plan.id, position = i) })
        }
    }

    /** Deletes a plan. Drafts and invoices already created from it stay. */
    suspend fun delete(app: RechnungApp, plan: RecurringInvoice) {
        app.database.recurringInvoiceDao().delete(plan)
        ExportLog.record(app, "Wiederkehrende Rechnung gelöscht", plan.name)
    }

    /** Net sum of one period (before discount), for lists. */
    fun periodNet(lines: List<RecurringInvoiceLine>): Double = lines.sumOf { it.quantity * it.unitPriceNet }
}
