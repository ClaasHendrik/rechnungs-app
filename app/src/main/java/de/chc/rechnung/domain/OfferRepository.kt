package de.chc.rechnung.domain

import de.chc.rechnung.ui.components.NeedsAnswer
import de.chc.rechnung.ui.components.merge
import androidx.room.withTransaction
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.BusinessSettingsRepository
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.Offer
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.OfferWithLineItems
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Offer numbers in the default format: "AN-" + the invoice scheme, e.g. "AN-2027-001" / "AN-2027-B-001". A separate
 * series, so invoice numbers stay gap-free. The format can be changed ([NumberFormats]); this is the default.
 */
object OfferNumbers {
    const val PREFIX = "AN-"

    fun format(year: Int, sequence: Int, series: String = ""): String = NumberFormat.OFFER_DEFAULT.format(year, sequence, series)
}

/**
 * Creates the linked draft invoice for an accepted offer. An interface, not a
 * direct call into [InvoiceRepository], so the offers domain depends only on
 * this contract (same pattern as [DraftInvoiceFromOrder]).
 */
fun interface DraftInvoiceFromOffer {
    suspend fun create(offer: Offer, lineItems: List<OfferLineItem>, templateId: Long): Long
}

/** The invoicing side of [DraftInvoiceFromOffer]: a normal draft (no number yet, fully editable). */
class InvoiceFromOfferCreator(private val invoiceRepository: InvoiceRepository) : DraftInvoiceFromOffer {
    override suspend fun create(offer: Offer, lineItems: List<OfferLineItem>, templateId: Long): Long {
        val invoice = Invoice(
            customerId = offer.customerId,
            templateId = templateId,
            invoiceDate = LocalDate.now(),
            status = InvoiceStatus.DRAFT,
            deliveryAddressEnabled = offer.deliveryAddressEnabled,
            deliveryName = offer.deliveryName,
            deliveryStreet = offer.deliveryStreet,
            deliveryHouseNumber = offer.deliveryHouseNumber,
            deliveryPostalCode = offer.deliveryPostalCode,
            deliveryCity = offer.deliveryCity,
            deliveryPostalConfirmed = offer.deliveryPostalConfirmed,
            notes = offer.notes
        )
        val invoiceLines = lineItems.map {
            InvoiceLineItem(
                invoiceId = 0,
                position = it.position,
                description = it.description,
                quantity = it.quantity,
                unit = it.unit,
                unitPriceNet = it.unitPriceNet,
                taxRateType = it.taxRateType,
                attributeValuesJson = it.attributeValuesJson,
                sourceProductId = it.sourceProductId
            )
        }
        return invoiceRepository.saveNewDraft(invoice, invoiceLines)
    }
}

/** Creates the order for an accepted offer; implemented by the orders module, same pattern as above. */
fun interface DraftOrderFromOffer {
    suspend fun create(offer: Offer, lineItems: List<OfferLineItem>, today: LocalDate): Long
}

/** Moves the offer's Zeiten project to the order created from it; implemented by the Zeiten module. */
interface LinkOfferProjectToOrder {
    /** Name of the project that would move to the order, or null when none would. */
    suspend fun candidate(offerId: Long): String?

    /** Name of the offer's project when hours of it are already billed, or null. */
    suspend fun withBilledHours(offerId: Long): String?

    suspend fun link(offerId: Long, orderId: Long)
}

/**
 * Offers (Angebote): a draft is editable and has no number; [finalize] assigns
 * the next "AN-YYYY-NNN" number and locks it. Accepting is either explicit
 * ([markAccepted]) or implied by [convertToInvoice].
 */
class OfferRepository(
    private val db: AppDatabase,
    private val settingsRepo: BusinessSettingsRepository,
    private val draftInvoiceFromOffer: DraftInvoiceFromOffer,
    private val draftOrderFromOffer: DraftOrderFromOffer,
    private val projectLink: LinkOfferProjectToOrder
) {
    fun observeOffers(): Flow<List<Offer>> = db.offerDao().observeAll()

    fun observeOfferWithLineItems(id: Long): Flow<OfferWithLineItems?> = db.offerDao().observeWithLineItems(id)

    suspend fun getOfferWithLineItems(id: Long): OfferWithLineItems? = db.offerDao().getWithLineItems(id)

    /** A new offer for [customerId], pre-filled from the settings (validity, intro/closing text). */
    suspend fun newDraft(customerId: Long, today: LocalDate = LocalDate.now()): Offer {
        val s = settingsRepo.settingsFlow.first()
        return Offer(
            customerId = customerId,
            offerDate = today,
            validUntil = today.plusDays(s.offerValidityDays.toLong()),
            introText = s.offerIntroText,
            closingText = s.offerClosingText
        )
    }

    /** What this form holds can't be stored any more. The page says why and keeps the input. */
    sealed class NotChanged(what: String) : de.chc.rechnung.ui.components.Refusal("Dieses Angebot wurde inzwischen $what. Ihre Eingaben sind nicht gespeichert, sie stehen noch hier."),
        de.chc.rechnung.ui.components.NotOfferedAgain

    /** The draft was deleted meanwhile. Stored now it would be there again. */
    class DeletedMeanwhile : NotChanged("gelöscht")

    /** The offer has its number since. */
    class FinishedMeanwhile : NotChanged("abgeschlossen und lässt sich nicht mehr ändern")

    /** Does what the form holds differ from the finished offer? Only what the form can change; [finalize] moves both dates, never their distance. */
    private suspend fun differs(stored: Offer, offer: Offer, lineItems: List<OfferLineItem>): Boolean {
        fun lines(l: List<OfferLineItem>) = l.map { it.copy(id = 0, offerId = 0, position = 0, attributeValuesJson = "") to de.chc.rechnung.data.AttributeJson.decode(it.attributeValuesJson) }
        return stored.copy(customerId = offer.customerId, introText = offer.introText, closingText = offer.closingText, notes = offer.notes,
            deliveryAddressEnabled = offer.deliveryAddressEnabled, deliveryName = offer.deliveryName, deliveryStreet = offer.deliveryStreet,
            deliveryHouseNumber = offer.deliveryHouseNumber, deliveryPostalCode = offer.deliveryPostalCode, deliveryCity = offer.deliveryCity) != stored ||
            ChronoUnit.DAYS.between(stored.offerDate, stored.validUntil) != ChronoUnit.DAYS.between(offer.offerDate, offer.validUntil) ||
            lines(db.offerDao().getWithLineItems(stored.id)?.lineItems.orEmpty().sortedBy { it.position }) != lines(lineItems)
    }

    /**
     * Creates or updates a draft and replaces its line items in one transaction. A finalized offer is locked: nothing is
     * written, and if something would be lost, [FinishedMeanwhile] says so. One with an id that is not there any more: [DeletedMeanwhile].
     * A new one has none. [formKey] belongs to the opened form: what is saved from the same form again is the same offer, never a second one.
     * [edit] (773): from a form; only what the user has changed is written. Changed here and elsewhere: [NeedsAnswer], nothing is written.
     */
    suspend fun saveDraft(input: Offer, lineItems: List<OfferLineItem>, formKey: String? = null, edit: FormEdit? = null): Long = db.withTransaction {
        val same = FormKeys.stored(db, formKey)?.takeIf { input.id == 0L && db.offerDao().getById(it) != null }
        val offer = if (same != null) input.copy(id = same) else input
        val stored = if (offer.id == 0L) null else db.offerDao().getById(offer.id) ?: throw DeletedMeanwhile()
        check(offer.isDraft) { "Only a draft offer can be edited" }
        if (stored?.isDraft == false) { if (differs(stored, offer, lineItems)) throw FinishedMeanwhile(); return@withTransaction stored.id }
        // Level B: the internal note is changed only through setInternalNote, never by a (possibly stale) editor copy.
        val record = if (stored == null || edit == null || input.id == 0L) OfferRecord(offer, lineItems) else {
            val names = listOf(offer.customerId, stored.customerId).distinct().mapNotNull { db.customerDao().getById(it) }.associate { it.id to it.name }
            val now = OfferRecord(stored, db.offerDao().getWithLineItems(stored.id)?.lineItems.orEmpty().sortedBy { it.position })
            val merged = OfferParts.all(edit.kleinunternehmer, names, lineDetails(db)).merge(edit.start, OfferRecord(offer, lineItems), now, edit.answers)
            if (merged.clashes.isNotEmpty()) throw NeedsAnswer(merged.clashes)
            merged.record
        }
        val returned = db.offerDao().upsert(record.offer.copy(internalNote = stored?.internalNote ?: ""))
        val id = if (offer.id != 0L) offer.id else returned
        db.offerLineItemDao().deleteForOffer(id)
        db.offerLineItemDao().upsertAll(record.lines.mapIndexed { index, item -> item.copy(offerId = id, position = index) })
        FormKeys.remember(db, formKey, "offer", id)
        id
    }

    /** Only drafts can be deleted; a numbered offer stays (reject it instead). */
    suspend fun deleteDraft(offerId: Long) = db.withTransaction {
        val offer = db.offerDao().getById(offerId) ?: return@withTransaction
        if (!offer.isDraft) throw FinishedMeanwhile()
        db.offerDao().delete(offer)
    }

    /**
     * Assigns the next number of the year (highest issued + 1, in this device's
     * number series), sets the offer date to [today] and keeps "gültig bis" at
     * its distance to the offer date, like the due date of an invoice.
     */
    suspend fun finalize(offerId: Long, today: LocalDate = LocalDate.now()): Offer {
        val settings = settingsRepo.settingsFlow.first()
        settings.requireConfirmed()
        val series = settings.numberSeriesCode
        return db.withTransaction {
            val current = db.offerDao().getWithLineItems(offerId) ?: error("Offer $offerId not found")
            val offer = current.offer
            check(offer.isDraft) { "Only a draft offer can be finalized" }
            check(current.lineItems.isNotEmpty()) { "An offer needs at least one position" }
            val fmt = NumberFormats.offer(settings)
            val (seq, number) = NumberFormats.firstFree(fmt, today.year,
                NumberFormats.next(fmt, db.offerDao().maxSeqForYear(today.year, series), db.offerDao().maxSeqAll(series), 1), series) { db.offerDao().countWithNumber(it) > 0 }
            val result = offer.copy(
                offerNumber = number,
                offerYear = today.year,
                offerSeq = seq,
                numberSeries = series,
                offerDate = today,
                kleinunternehmerAtIssue = settings.isKleinunternehmer,
                validUntil = offer.validUntil.plusDays(ChronoUnit.DAYS.between(offer.offerDate, today))
            )
            db.offerDao().upsert(result)
            result
        }
    }

    /**
     * A new draft with the same customer, texts, delivery address and positions
     * (no number, not accepted, no invoice link); dated [today] with the default validity.
     * Works for any offer, e.g. to re-quote a rejected or expired one.
     */
    suspend fun duplicateAsDraft(offerId: Long, today: LocalDate = LocalDate.now()): Long = db.withTransaction {
        val source = db.offerDao().getWithLineItems(offerId) ?: error("Offer $offerId not found")
        val fresh = newDraft(source.offer.customerId, today)
        val copy = source.offer.copy(
            id = 0, offerDate = today, validUntil = fresh.validUntil,
            internalNote = "", // Level B: an internal note belongs to its own document, never copied
            offerNumber = null, offerYear = null, offerSeq = null, numberSeries = "", kleinunternehmerAtIssue = null,
            acceptedAt = null, rejectedAt = null, invoiceId = null, orderId = null
        )
        saveDraft(copy, source.lineItems.map { it.copy(id = 0) })
    }

    suspend fun markAccepted(offerId: Long, on: LocalDate = LocalDate.now()): Offer = decide(offerId) { it.copy(acceptedAt = on, rejectedAt = null) }

    suspend fun markRejected(offerId: Long, on: LocalDate = LocalDate.now()): Offer = decide(offerId) { it.copy(rejectedAt = on, acceptedAt = null) }

    /** Undoes an accept/reject tapped by mistake; not possible once an invoice or order was created from the offer. */
    suspend fun reopen(offerId: Long): Offer = decide(offerId) { it.copy(acceptedAt = null, rejectedAt = null) }

    private suspend fun decide(offerId: Long, change: (Offer) -> Offer): Offer = db.withTransaction {
        val offer = db.offerDao().getById(offerId) ?: error("Offer $offerId not found")
        check(!offer.isDraft) { "Finalize the offer first" }
        check(offer.invoiceId == null) { "The offer was already converted to an invoice" }
        check(offer.orderId == null) { "The offer was already converted to an order" }
        change(offer).also { db.offerDao().upsert(it) }
    }

    /**
     * "In Rechnung umwandeln": creates a draft invoice (same customer, positions,
     * delivery address, notes) and links it. Marks the offer accepted if it was
     * not yet. Converting again returns the existing invoice instead of a second one.
     * An offer becomes an order or an invoice, not both.
     */
    suspend fun convertToInvoice(offerId: Long, today: LocalDate = LocalDate.now()): Long = db.withTransaction {
        val existing = db.offerDao().getWithLineItems(offerId) ?: error("Offer $offerId not found")
        val offer = existing.offer
        offer.invoiceId?.let { return@withTransaction it }
        check(!offer.isDraft) { "Finalize the offer first" }
        check(offer.rejectedAt == null) { "A rejected offer cannot be converted" }
        check(offer.orderId == null) { "The offer was already converted to an order" }
        val templateId = db.invoiceTemplateDao().getDefault()?.id ?: error("No default Vordruck configured")
        val invoiceId = draftInvoiceFromOffer.create(offer, existing.lineItems, templateId)
        db.offerDao().upsert(offer.copy(acceptedAt = offer.acceptedAt ?: today, invoiceId = invoiceId))
        invoiceId
    }

    /** Name of the Zeiten project that [convertToOrder] would move to the new order, for the confirmation. */
    suspend fun projectMovingToOrder(offerId: Long): String? = projectLink.candidate(offerId)

    /** Name of the offer's project when some of its hours are already billed: the new invoice needs a look. */
    suspend fun projectWithBilledHours(offerId: Long): String? = projectLink.withBilledHours(offerId)

    /**
     * "In Auftrag umwandeln": creates an open order (see [DraftOrderFromOffer]), links it, marks the offer accepted
     * if it was not yet and moves the offer's project along - all or nothing. Converting again returns the existing
     * order; after that order was deleted (the database then clears [Offer.orderId]) it is possible again.
     */
    suspend fun convertToOrder(offerId: Long, today: LocalDate = LocalDate.now()): Long = db.withTransaction {
        val existing = db.offerDao().getWithLineItems(offerId) ?: error("Offer $offerId not found")
        val offer = existing.offer
        offer.orderId?.let { return@withTransaction it }
        check(!offer.isDraft) { "Finalize the offer first" }
        check(offer.rejectedAt == null) { "A rejected offer cannot be converted" }
        check(offer.invoiceId == null) { "The offer was already converted to an invoice" }
        val orderId = draftOrderFromOffer.create(offer, existing.lineItems, today)
        db.offerDao().upsert(offer.copy(acceptedAt = offer.acceptedAt ?: today, orderId = orderId))
        projectLink.link(offerId, orderId)
        orderId
    }
}
