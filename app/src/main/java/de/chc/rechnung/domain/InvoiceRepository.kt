package de.chc.rechnung.domain

import androidx.room.withTransaction
import de.chc.rechnung.ui.components.NeedsAnswer
import de.chc.rechnung.ui.components.merge
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.BusinessSettingsRepository
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.InvoiceWithLineItems
import de.chc.rechnung.data.Payment
import de.chc.rechnung.data.RequestKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/** Keys of opened forms in `request_keys`, beside those of the extra apps; kept as long as those. */
private const val FORM_KEY = "form:"
private const val FORM_KEY_MS = 7L * 24 * 3_600_000

/**
 * Coordinates the invoice + line-item DAOs with invoice-number reservation.
 * Kept separate from the raw DAOs so screens never have to remember the
 * "assign a number only on finalize, never touch a finalized invoice again"
 * rule themselves.
 */
class InvoiceRepository(
    private val db: AppDatabase,
    private val settingsRepo: BusinessSettingsRepository,
    /** Called after an invoice was finalized (721: backup "after every finished invoice"). */
    private val onFinalized: () -> Unit = {},
    /** 727 (review H1): archives an issued invoice (finalize, Storno) – see [IssuedArchive.ensure]. */
    private val onIssued: suspend (Long) -> Unit = {},
    /** 727 (review H5): writes a legally relevant event to the export log (action, detail). */
    private val log: (String, String) -> Unit = { _, _ -> },
    /**
     * Called inside the Storno transaction with the id of the cancelled original, so modules can release what was
     * billed on it (module "Zeiten & Projekte": its hours become billable again).
     */
    private val onCancelled: suspend (Long) -> Unit = {}
) {
    fun observeInvoices(): Flow<List<Invoice>> = db.invoiceDao().observeAll()

    fun observeInvoiceWithLineItems(id: Long): Flow<InvoiceWithLineItems?> =
        db.invoiceDao().observeWithLineItems(id)

    suspend fun getInvoiceWithLineItems(id: Long): InvoiceWithLineItems? =
        db.invoiceDao().getWithLineItems(id)

    /** What this form holds can't be stored any more. The page says why and keeps the input. */
    sealed class NotChanged(what: String) : de.chc.rechnung.ui.components.Refusal("Diese Rechnung wurde inzwischen $what. Ihre Eingaben sind nicht gespeichert, sie stehen noch hier."),
        de.chc.rechnung.ui.components.NotOfferedAgain

    /** The draft was deleted meanwhile. Stored now it would be there again. */
    class DeletedMeanwhile : NotChanged("gelöscht")

    /** The invoice has its number since. */
    class FinishedMeanwhile : NotChanged("abgeschlossen und lässt sich nicht mehr ändern")

    /**
     * Does what a form holds differ from the issued invoice [id]? Only what the form can change, and as the form shows it: [finalize]
     * moves the dates (never the distance to the due date) and gives the first partial invoice its job.
     * [supplyOpen]: the draft had no date of supply; the form shows the date of the invoice for it, and [finalize] puts in today's.
     */
    suspend fun differsFromIssued(id: Long, input: Invoice, lineItems: List<InvoiceLineItem>, supplyOpen: Boolean = false): Boolean {
        val (issued, lines) = getInvoiceWithLineItems(id) ?: return false
        fun form(i: Invoice): List<Any?> {
            val byDays = i.paymentTerms == de.chc.rechnung.data.PaymentTerms.DAYS
            return listOf(i.customerId, i.templateId, i.performanceEndDate?.takeIf { it.isAfter(i.performanceDate ?: i.invoiceDate) },
                i.paymentType, i.paymentTerms, if (!byDays) null else if (i.fixedDueDate) i.firstDue() else java.time.temporal.ChronoUnit.DAYS.between(i.invoiceDate, i.firstDue()),
                if (byDays) i.installmentCount to (if (i.installmentCount > 1) i.installmentInterval else null) else null, i.discountPercent, i.taxRelevant,
                i.deliveryAddressEnabled, i.deliveryName, i.deliveryStreet, i.deliveryHouseNumber, i.deliveryPostalCode, i.deliveryCity,
                i.notes, i.introText?.takeIf { it.isNotBlank() }, i.invoiceKind, i.advanceLabel.trim(), i.deductionsCombined,
                if (i.invoiceKind == de.chc.rechnung.data.InvoiceKind.PARTIAL) i.advanceGroupId?.takeIf { it != id } else i.advanceGroupId)
        }
        fun form(l: List<InvoiceLineItem>) = l.map { listOf(it.description, it.quantity, it.unit, java.math.BigDecimal.valueOf(it.unitPriceNet).setScale(4, java.math.RoundingMode.HALF_UP),
            it.taxRateType, it.sourceProductId, it.deductsInvoiceId, de.chc.rechnung.data.AttributeJson.decode(it.attributeValuesJson)) }
        val sameSupply = issued.performanceDate == (input.performanceDate ?: input.invoiceDate) ||
            supplyOpen && input.performanceDate == input.invoiceDate && issued.performanceDate == issued.invoiceDate
        return !sameSupply || form(issued) != form(input) || form(lines.sortedBy { it.position }) != form(lineItems)
    }

    /**
     * Creates or updates a DRAFT invoice and replaces its line items. Never
     * touches invoiceNumber. Wrapped in a single DB transaction so a save is
     * all-or-nothing — without this, a process death between the three
     * underlying statements could leave a saved invoice with no line items.
     * An invoice with an id that is not there any more: [DeletedMeanwhile]. A new one has none.
     */
    suspend fun saveDraft(invoice: Invoice, lineItems: List<InvoiceLineItem>): Long = saveDraft(invoice, lineItems, null)

    /**
     * 773: a new draft made from an order, offer or project gets „Standard-Zahlungsziel neuer Rechnungen“, as one typed in the form does;
     * before, it always said 14 days. „Bar erhalten“ becomes „Bar bei Lieferung“ here: the app never says by itself that money was received.
     */
    suspend fun saveNewDraft(invoice: Invoice, lineItems: List<InvoiceLineItem>): Long {
        val settings = settingsRepo.settingsFlow.first()
        val terms = settings.defaultPaymentTerms.let { if (it.isCash) de.chc.rechnung.data.PaymentTerms.CASH_DUE else it }
        return saveDraft(invoice.copy(
            paymentTerms = terms, paymentTermsDays = settings.defaultPaymentTermsDays,
            paymentType = if (terms.isCash) de.chc.rechnung.data.PaymentType.CASH else invoice.paymentType,
            firstDueDate = if (terms == de.chc.rechnung.data.PaymentTerms.DAYS) null else invoice.invoiceDate
        ), lineItems)
    }

    /**
     * [formKey] belongs to the opened form ([de.chc.rechnung.ui.components.OneSave]): what is saved from the same form again is the same
     * invoice, never a second one. If that invoice is issued already, nothing is written and its id comes back.
     * [edit] (773): from a form; only what the user has changed is written. Changed here and elsewhere: [NeedsAnswer], nothing is written.
     */
    suspend fun saveDraft(input: Invoice, lineItems: List<InvoiceLineItem>, formKey: String?, edit: FormEdit? = null): Long {
        require(input.status == InvoiceStatus.DRAFT) { "saveDraft can only be used while status == DRAFT" }
        // However the draft was made (offer, order, project, copy, recurring): it starts with today's tax setting.
        val smallBusiness = settingsRepo.settingsFlow.first().isKleinunternehmer
        val asShown = TaxCalculator.asShown(input, smallBusiness)
        return db.withTransaction {
            val same = formKey?.let { fromForm(it) }?.takeIf { input.id == 0L || it.id == input.id }
            if (same != null && same.status != InvoiceStatus.DRAFT) return@withTransaction same.id
            val invoice = if (same != null) asShown.copy(id = same.id) else asShown
            // Pre-launch audit (H2): check the *stored* row's status, not the status on the
            // object the caller happened to pass in - a caller could otherwise overwrite a
            // finalized invoice by constructing one with status = DRAFT and the right id.
            val stored = if (invoice.id == 0L) null else db.invoiceDao().getById(invoice.id) ?: throw DeletedMeanwhile()
            check(stored == null || stored.status == InvoiceStatus.DRAFT) { "Invoice ${invoice.id} is no longer a draft and cannot be overwritten" }
            // Level B: the internal note is changed only through setInternalNote, never by a (possibly stale) editor copy.
            val record = if (stored == null || edit == null || input.id == 0L) InvoiceRecord(invoice, lineItems) else merged(stored, InvoiceRecord(invoice, lineItems), edit, smallBusiness)
            val returned = db.invoiceDao().upsert(record.invoice.copy(internalNote = stored?.internalNote ?: ""))
            // Room's @Upsert returns -1 when it *updated* an existing row (only an insert
            // returns the new row id). For an existing draft the id is the one we already have.
            val id = if (invoice.id != 0L) invoice.id else returned
            db.invoiceLineItemDao().deleteForInvoice(id)
            db.invoiceLineItemDao().upsertAll(record.lines.mapIndexed { index, item -> item.copy(invoiceId = id, position = index) })
            FormKeys.remember(db, formKey, "invoice", id)
            id
        }
    }

    /** 773: the stored draft with what the user has changed in the form. */
    private suspend fun merged(stored: Invoice, entered: InvoiceRecord, edit: FormEdit, smallBusiness: Boolean): InvoiceRecord {
        val now = InvoiceRecord(stored, db.invoiceLineItemDao().getForInvoice(stored.id).sortedBy { it.position })
        val customers = listOf(entered.invoice.customerId, stored.customerId).distinct().mapNotNull { db.customerDao().getById(it) }.associate { it.id to it.name }
        val templates = listOf(entered.invoice.templateId, stored.templateId).distinct().mapNotNull { db.invoiceTemplateDao().getById(it) }.associate { it.id to it.name }
        val parts = InvoiceParts.all(edit.kleinunternehmer, customers, templates, lineDetails(db))
        val merged = parts.merge(edit.start, entered, now, edit.answers)
        if (merged.clashes.isNotEmpty()) throw NeedsAnswer(merged.clashes)
        val invoice = TaxCalculator.asShown(merged.record.invoice, smallBusiness)
        // No date of supply was stored, and the form shows the same day anyway: what the user saw is stored now, or „Abschließen“ would set the day of
        // finishing. Compared with the draft as stored: the merged one can already have another invoice date, and the day shown hangs on that.
        val supply = parts.first { it.key == "supply" }
        val seen = invoice.performanceDate == null && supply.value(now) == supply.value(entered)
        return merged.record.copy(invoice = if (seen) invoice.copy(performanceDate = entered.invoice.performanceDate, performanceEndDate = entered.invoice.performanceEndDate) else invoice)
    }

    suspend fun isIssued(id: Long): Boolean = db.invoiceDao().getById(id)?.let { it.status != InvoiceStatus.DRAFT } ?: false

    /** The invoice this form has stored before, if it still exists. */
    private suspend fun fromForm(formKey: String): Invoice? = FormKeys.stored(db, formKey)?.let { db.invoiceDao().getById(it) }

    /**
     * Locks the invoice: assigns the next number of the current year
     * ("YYYY-NNN", see [InvoiceNumbers]), sets the invoice date to [today]
     * (number year and invoice date always match), snapshots the current
     * Kleinunternehmer setting and marks it FINALIZED. Finalized invoices are
     * treated as immutable by the UI from this point on.
     *
     * The number is derived from the database inside the same transaction
     * that stores the invoice (highest number of the year + 1, never below the
     * counter in the settings), so it can neither be issued twice nor skipped.
     */
    suspend fun finalize(invoiceId: Long, today: LocalDate = LocalDate.now()): Invoice {
        val settings = settingsRepo.settingsFlow.first()
        val year = today.year
        val series = settings.numberSeriesCode
        val floor = settings.sequenceFloorFor(year)
        var again = false
        val finalized = db.withTransaction {
            val current = db.invoiceDao().getById(invoiceId) ?: error("Invoice $invoiceId not found")
            // Issued already (a second tap, or from another page): that invoice comes back as it is, never a second number.
            if (current.status != InvoiceStatus.DRAFT) { again = true; return@withTransaction current }
            settings.requireConfirmed()
            val customer = db.customerDao().getById(current.customerId)
            check(!customer?.customerNumber.isNullOrBlank()) { "Customer number missing" }
            // M3 (pre-launch audit): § 14 Abs. 4 UStG mandatory invoice content - refuse rather
            // than issue a document that can't legally stand as an invoice.
            InvoiceMandatory.firstProblem(settings, customer)?.let { throw de.chc.rechnung.ui.components.Refusal(it) }
            // 731: never issue an invoice with a placeholder the app cannot fill (e.g. "{Objekt}").
            val open = TextPlaceholders.unfilled((current.introText ?: settings.introText) + "\n" + settings.closingText)
            if (open.isNotEmpty()) throw de.chc.rechnung.ui.components.Refusal("Bitte im Einleitungs- oder Schlusstext noch ersetzen: ${open.joinToString(", ")}")
            // 732: Abschlags-/Schlussrechnung rules (job named, all partial invoices deducted, …).
            AdvanceInvoices.problem(db, current, db.invoiceLineItemDao().getForInvoice(invoiceId), settings.isKleinunternehmer)?.let { throw de.chc.rechnung.ui.components.Refusal(it) }
            val advanceJob = current.advanceGroupId?.let { AdvanceInvoices.job(db, current.customerId, it) }
            val fmt = NumberFormats.invoice(settings)
            val (seq, number) = NumberFormats.firstFree(fmt, year,
                NumberFormats.next(fmt, db.invoiceDao().maxSeqForYear(year, series), db.invoiceDao().maxSeqAll(series), floor), series) { db.invoiceDao().countWithNumber(it) > 0 }
            // A due date chosen in the draft keeps its distance to the invoice date.
            val shift = java.time.temporal.ChronoUnit.DAYS.between(current.invoiceDate, today)
            // Sofort / nach Erhalt / bar: due on the invoice date itself.
            val due = when {
                // 773: paid in cash at the delivery; written some days before, it is not overdue until then.
                current.paymentTerms == de.chc.rechnung.data.PaymentTerms.CASH_DUE -> maxOf(today, current.performanceEndDate ?: current.performanceDate ?: today)
                current.paymentTerms != de.chc.rechnung.data.PaymentTerms.DAYS -> today
                // 734 (C13): a due date from a recurring plan's due-day rule is a calendar date, not a distance.
                current.fixedDueDate -> current.firstDueDate
                else -> current.firstDueDate?.plusDays(shift)
            }
            val result = current.copy(
                invoiceNumber = number,
                invoiceYear = year,
                invoiceSeq = seq,
                numberSeries = series,
                customerNumber = customer?.customerNumber,
                invoiceDate = today,
                // 727 (review M9): the date of supply is always stored explicitly on an issued invoice, never left to a
                // print-time fallback. The editor always sends one (shown again in the finalize dialog).
                performanceDate = current.performanceDate ?: today,
                firstDueDate = due,
                // „{Tage}“ is printed from this: always the real distance to the due date (a recurring plan may have a fixed due day).
                paymentTermsDays = current.copy(invoiceDate = today, firstDueDate = due).termDays(),
                status = InvoiceStatus.FINALIZED,
                kleinunternehmerAtIssue = settings.isKleinunternehmer,
                // 732: a partial invoice gets its number within the job; the first one starts the job.
                partialNo = if (current.invoiceKind == de.chc.rechnung.data.InvoiceKind.PARTIAL) (advanceJob?.nextNo ?: 1) else null,
                advanceGroupId = if (current.invoiceKind == de.chc.rechnung.data.InvoiceKind.PARTIAL) (current.advanceGroupId ?: current.id) else current.advanceGroupId,
                // H1 (pre-launch audit): freeze recipient/issuer data so a reprint stays
                // reproducible even if the customer record or business settings change later.
                customerSnapshotJson = customer?.let { de.chc.rechnung.print.InvoiceSnapshots.encodeCustomer(it) },
                issuerSnapshotJson = de.chc.rechnung.print.InvoiceSnapshots.encodeIssuer(settings),
                // Same for the attribute labels the lines print with (renaming an option later
                // must not change an issued invoice).
                attributeSnapshotJson = de.chc.rechnung.print.InvoiceSnapshots.encodeAttributes(
                    db.invoiceLineItemDao().getForInvoice(invoiceId),
                    db.attributeCategoryDao().getAll(),
                    db.attributeOptionDao().getAll()
                )
            )
            db.invoiceDao().upsert(result)
            // 0.7.1: "Bar erhalten" means the money is already in hand - record it right away.
            if (result.paymentTerms == de.chc.rechnung.data.PaymentTerms.CASH_ON_DELIVERY && !result.isImported) {
                val lines = db.invoiceLineItemDao().getForInvoice(invoiceId)
                val gross = TaxCalculator.totalsFor(result, lines).grossTotal
                if (gross.signum() > 0) {
                    db.paymentDao().upsert(Payment(invoiceId = invoiceId, amount = gross.toDouble(), date = today, note = "bar bei Lieferung"))
                }
            }
            // B3 (pre-launch audit): the first real (non-TEST) finalized invoice is the point of
            // no return for "Übungsdaten löschen" - see PracticeData.delete().
            if (customer != null && !PracticeData.isTestCustomer(customer.name)) {
                settingsRepo.markOnce(PracticeData.ECHTSTART_FLAG)
            }
            result
        }
        if (again) return finalized
        settingsRepo.ensureCounterAtLeast(year, finalized.invoiceSeq!! + 1)
        log("Rechnung abgeschlossen", "${finalized.invoiceNumber} · Kunde ${finalized.customerNumber ?: "?"} · Rechnungsdatum ${finalized.invoiceDate}")
        runCatching { onIssued(finalized.id) }
        runCatching { onFinalized() }
        return finalized
    }

    /**
     * 773: after lost settings. Numbering goes on above the highest number in the database by itself; only the device's
     * series lives in the settings, so it is taken from the newest document, before the user confirms the settings.
     */
    suspend fun recoverSeries() {
        val settings = settingsRepo.settingsFlow.first()
        if (settings.toConfirm && settings.numberSeriesCode.isBlank()) latestSeries()?.takeIf { it.isNotBlank() }?.let { settingsRepo.setNumberSeries(it) }
    }

    /** The number series of the newest numbered invoice, offer or delivery note; null while there is none. */
    suspend fun latestSeries(): String? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { db.openHelper.readableDatabase.query(
        "SELECT series FROM (SELECT numberSeries AS series, 0 AS rank, invoiceDate AS day, id FROM invoices WHERE invoiceSeq IS NOT NULL " +
            "UNION ALL SELECT numberSeries, 1, offerDate, id FROM offers WHERE offerSeq IS NOT NULL " +
            "UNION ALL SELECT deliveryNoteSeries, 2, 0, id FROM orders WHERE deliveryNoteSeq IS NOT NULL) ORDER BY rank, day DESC, id DESC LIMIT 1"
    ).use { if (it.moveToFirst()) it.getString(0) else null } }

    /** The number the next finalize on [today] would assign (same rule as [finalize], nothing reserved). */
    suspend fun previewNextNumber(today: LocalDate = LocalDate.now()): String {
        val settings = settingsRepo.settingsFlow.first()
        val floor = settings.sequenceFloorFor(today.year)
        val series = settings.numberSeriesCode
        val fmt = NumberFormats.invoice(settings)
        return NumberFormats.firstFree(fmt, today.year,
            NumberFormats.next(fmt, db.invoiceDao().maxSeqForYear(today.year, series), db.invoiceDao().maxSeqAll(series), floor), series) { db.invoiceDao().countWithNumber(it) > 0 }.second
    }

    /**
     * Storno (cancellation) of a finalized invoice, as usual in Germany: a
     * separate "Stornorechnung" with its own number from the same series,
     * the same lines with negative quantities, and a reference to the
     * original. The original keeps its number and is marked CANCELLED. Both
     * documents carry status CANCELLED, so neither is counted in open items
     * or totals (together they add up to zero). A correction is then made by
     * duplicating the original. Returns the id of the Stornorechnung.
     */
    suspend fun cancelWithStornoInvoice(invoiceId: Long, today: LocalDate = LocalDate.now()): Long {
        val settings = settingsRepo.settingsFlow.first()
        settings.requireConfirmed()
        val year = today.year
        val series = settings.numberSeriesCode
        val floor = settings.sequenceFloorFor(year)
        val storno = db.withTransaction {
            val source = db.invoiceDao().getWithLineItems(invoiceId) ?: error("Invoice $invoiceId not found")
            val original = source.invoice
            check(original.status == InvoiceStatus.FINALIZED && !original.isImported && !original.isStornoInvoice) { "Only a finalized invoice can be cancelled" }
            val fmt = NumberFormats.invoice(settings)
            val (seq, number) = NumberFormats.firstFree(fmt, year,
                NumberFormats.next(fmt, db.invoiceDao().maxSeqForYear(year, series), db.invoiceDao().maxSeqAll(series), floor), series) { db.invoiceDao().countWithNumber(it) > 0 }
            val stornoInvoice = original.copy(
                id = 0,
                internalNote = "", // Level B: an internal note belongs to its own document, never copied
                invoiceNumber = number,
                invoiceYear = year,
                invoiceSeq = seq,
                numberSeries = series,
                invoiceDate = today,
                performanceDate = original.performanceDate ?: original.invoiceDate,
                // 730: the storno names the same Leistungszeitraum (performanceEndDate is copied); it is no recurring draft.
                recurringId = null,
                // 732: a Stornorechnung is never part of a job (the cancelled partial/final invoice keeps its place).
                invoiceKind = de.chc.rechnung.data.InvoiceKind.NORMAL, partialNo = null, advanceGroupId = null,
                firstDueDate = today,
                installmentCount = 1,
                // 727: written as a draft first, so its lines can be added; the GoBD triggers freeze it right after.
                status = InvoiceStatus.DRAFT,
                cancelsInvoiceId = original.id,
                notes = "",
                issuedPdfSha256 = null, issuedXmlSha256 = null, issuedEInvoice = false
            )
            val newId = db.invoiceDao().upsert(stornoInvoice)
            db.invoiceLineItemDao().upsertAll(source.lineItems.map { it.copy(id = 0, invoiceId = newId, quantity = -it.quantity) })
            db.invoiceDao().setStatus(newId, InvoiceStatus.CANCELLED)
            db.invoiceDao().setStatus(original.id, InvoiceStatus.CANCELLED)
            onCancelled(original.id)
            stornoInvoice.copy(id = newId, status = InvoiceStatus.CANCELLED)
        }
        settingsRepo.ensureCounterAtLeast(year, storno.invoiceSeq!! + 1)
        val originalNumber = db.invoiceDao().getById(invoiceId)?.invoiceNumber
        log("Rechnung storniert", "$originalNumber durch Stornorechnung ${storno.invoiceNumber} vom ${storno.invoiceDate}")
        runCatching { onIssued(storno.id) }
        return storno.id
    }

    /**
     * A finalized invoice is never deleted (that would silently create a gap
     * in the legally relevant numbering) — it is cancelled instead, keeping
     * its number and a record that it was voided. Only DRAFT invoices can be
     * deleted outright.
     */
    suspend fun cancel(invoiceId: Long) {
        cancelWithStornoInvoice(invoiceId)
    }

    suspend fun deleteDraft(invoice: Invoice) {
        check(invoice.status == InvoiceStatus.DRAFT) { "Only a draft invoice can be deleted; finalized invoices must be cancelled instead" }
        db.withTransaction {
            // Pre-launch audit (H2): re-check against the stored row, same reasoning as saveDraft above.
            val stored = db.invoiceDao().getById(invoice.id)
            check(stored == null || stored.status == InvoiceStatus.DRAFT) { "Invoice ${invoice.id} is no longer a draft and cannot be deleted" }
            db.invoiceDao().delete(invoice)
        }
    }

    // ------------------------------------------------------------ payments

    fun observePayments(invoiceId: Long): Flow<List<Payment>> = db.paymentDao().observeForInvoice(invoiceId)

    /** [formKey]: one opened dialog stores one payment, however often it is sent. Amounts are never compared: equal payments are allowed. */
    suspend fun addPayment(invoiceId: Long, amount: Double, date: LocalDate, note: String, formKey: String? = null) {
        // Payments are never deleted (only reversed), so an unusable amount must not get in.
        require(Amounts.isPlausible(amount)) { Amounts.absurdMessage("Der Betrag") }
        val stored = db.withTransaction {
            if (FormKeys.stored(db, formKey) != null) return@withTransaction false
            val id = db.paymentDao().upsert(Payment(invoiceId = invoiceId, amount = amount, date = date, note = note))
            FormKeys.remember(db, formKey, "payment", id)
            true
        }
        if (stored) log("Zahlung erfasst", "${numberOf(invoiceId)} · ${money(amount)} € · $date" + if (note.isNotBlank()) " · $note" else "")
    }

    /**
     * 773: „Bar erhalten“ on an open invoice with [de.chc.rechnung.data.PaymentTerms.CASH_DUE]: stores exactly what is open now and
     * returns it; null when there is nothing to store (paid meanwhile, tapped twice, cancelled, not issued).
     */
    suspend fun cashReceived(invoiceId: Long, today: LocalDate = LocalDate.now()): java.math.BigDecimal? {
        val open = db.withTransaction {
            val invoice = db.invoiceDao().getById(invoiceId)
                ?.takeIf { it.status == InvoiceStatus.FINALIZED && !it.isImported && !it.isStornoInvoice && it.paymentTerms == de.chc.rechnung.data.PaymentTerms.CASH_DUE }
                ?: return@withTransaction null
            val gross = TaxCalculator.totalsFor(invoice, db.invoiceLineItemDao().getForInvoice(invoiceId)).grossTotal
            val due = PaymentEvaluator.evaluateInvoice(invoice, gross, db.paymentDao().getForInvoice(invoiceId).map { it.amount }, today).amountDue
            if (due.signum() <= 0) return@withTransaction null
            db.paymentDao().upsert(Payment(invoiceId = invoiceId, amount = due.toDouble(), date = today, note = "bar erhalten"))
            due
        }
        if (open != null) log("Zahlung erfasst", "${numberOf(invoiceId)} · ${money(open.toDouble())} € · $today · bar erhalten")
        return open
    }

    /**
     * 727 (review H2): a payment is never deleted. It is reversed by a counter-entry with the negative amount, dated
     * [today], pointing at the original ([Payment.reversesPaymentId]) and carrying the [reason]. Both stay visible and in
     * every export; together they add up to zero.
     */
    suspend fun reversePayment(payment: Payment, reason: String, today: LocalDate = LocalDate.now()) {
        require(reason.isNotBlank()) { "Bitte einen Grund angeben." }
        db.withTransaction {
            val all = db.paymentDao().getForInvoice(payment.invoiceId)
            val stored = all.firstOrNull { it.id == payment.id } ?: throw de.chc.rechnung.ui.components.Refusal("Zahlung nicht gefunden.")
            check(stored.reversesPaymentId == null) { "Eine Stornobuchung kann nicht storniert werden." }
            check(all.none { it.reversesPaymentId == stored.id }) { "Diese Zahlung ist bereits storniert." }
            db.paymentDao().upsert(Payment(invoiceId = stored.invoiceId, amount = -stored.amount, date = today,
                note = "Storno der Zahlung vom ${stored.date.format(DE_DATE)}: ${reason.trim()}", reversesPaymentId = stored.id))
        }
        log("Zahlung storniert", "${numberOf(payment.invoiceId)} · ${money(payment.amount)} € vom ${payment.date} · Grund: ${reason.trim()}")
    }

    private suspend fun numberOf(invoiceId: Long) = db.invoiceDao().getById(invoiceId)?.invoiceNumber ?: "Entwurf #$invoiceId"
    private fun money(v: Double) = java.math.BigDecimal.valueOf(v).setScale(2, java.math.RoundingMode.HALF_UP).toPlainString().replace('.', ',')
    private val DE_DATE = java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")

    // --------------------------------------------------------- duplication

    /**
     * Creates a new DRAFT invoice by copying an existing invoice's customer,
     * template, discount, tax-relevance, delivery address, notes and line
     * items — everything except its number/status/payments — so the user
     * lands directly in a normal, fully editable draft rather than an extra
     * confirmation step. Only the date fields default to [newDate] (today,
     * unless specified) since that is virtually always the one thing that
     * needs to change for a repeat order; every other field stays editable
     * like any other draft.
     */
    suspend fun duplicateAsDraft(sourceInvoiceId: Long, newDate: LocalDate = LocalDate.now()): Long? {
        val source = db.invoiceDao().getWithLineItems(sourceInvoiceId) ?: return null
        val draft = source.invoice.copy(
            id = 0,
            internalNote = "", // Level B: an internal note belongs to its own document, never copied
            invoiceNumber = null,
            invoiceYear = null,
            invoiceSeq = null,
            status = InvoiceStatus.DRAFT,
            invoiceDate = newDate,
            performanceDate = newDate,
            // Same payment term as the original, counted from the new date.
            firstDueDate = newDate.plusDays(source.invoice.termDays().toLong()),
            paymentTermsDays = source.invoice.termDays(),
            isImported = false, importedGrossTotal = null, attachmentPath = null,
            numberSeries = "", customerNumber = null, cancelsInvoiceId = null,
            customerSnapshotJson = null, issuerSnapshotJson = null, attributeSnapshotJson = null,
            issuedPdfSha256 = null, issuedXmlSha256 = null, issuedEInvoice = false,
            performanceEndDate = null, recurringId = null,
            // 732: a copied Abschlagsrechnung is the next one of the same job; a copied Schlussrechnung becomes a normal invoice.
            invoiceKind = if (source.invoice.invoiceKind == de.chc.rechnung.data.InvoiceKind.FINAL || source.invoice.isStornoInvoice) de.chc.rechnung.data.InvoiceKind.NORMAL else source.invoice.invoiceKind,
            partialNo = null,
            advanceGroupId = if (source.invoice.invoiceKind == de.chc.rechnung.data.InvoiceKind.PARTIAL && !source.invoice.isStornoInvoice) (source.invoice.advanceGroupId ?: source.invoice.id) else null,
            advanceLabel = if (source.invoice.invoiceKind == de.chc.rechnung.data.InvoiceKind.PARTIAL && !source.invoice.isStornoInvoice) source.invoice.advanceLabel else "",
            deductionsCombined = false
        )
        // A Stornorechnung has negative quantities; its copy is meant as a normal invoice again.
        val copiedLines = source.lineItems.filter { it.deductsInvoiceId == null }.map { it.copy(id = 0, invoiceId = 0, quantity = if (source.invoice.isStornoInvoice) -it.quantity else it.quantity) }
        return saveDraft(draft, copiedLines)
    }
}
