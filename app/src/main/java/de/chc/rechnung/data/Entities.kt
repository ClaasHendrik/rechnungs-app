package de.chc.rechnung.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

@Entity(tableName = "customers", indices = [Index(value = ["customerNumber"], unique = true)])
data class Customer(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Street name only; the house number has its own field since 0.6.1 (see [houseNumber]). */
    val street: String = "",
    @ColumnInfo(defaultValue = "''")
    val houseNumber: String = "",
    val postalCode: String = "",
    val city: String = "",
    val country: String = "Deutschland",
    val email: String = "",
    val phone: String = "",
    val vatId: String = "",
    val taxStatus: CustomerTaxStatus = CustomerTaxStatus.DOMESTIC_PRIVATE,
    /**
     * Whether invoices to this customer are normally relevant for tax
     * reporting. Some customers (e.g. certain private/informal arrangements)
     * may be handled outside normal tax accounting entirely — this is a
     * stronger claim than the Kleinunternehmer VAT exemption above, and
     * should be confirmed with a Steuerberater before being relied on for an
     * actual tax return. Inherited onto new invoices for this customer
     * ([Invoice.taxRelevant]), but overridable per invoice.
     */
    @ColumnInfo(defaultValue = "1")
    val taxRelevant: Boolean = true,
    val notes: String = "",
    /**
     * Customer number (e.g. "10044"). Optional while entering a customer,
     * required before an invoice to this customer is finalized. Unique;
     * null = none yet (several customers may have none).
     */
    val customerNumber: String? = null,
    /** Leitweg-ID / buyer reference for e-invoices to public authorities (0.9.0); blank for everyone else. */
    @ColumnInfo(defaultValue = "''")
    val buyerReference: String = "",
    /** 0.9.5: the user confirmed the address has no house number (farm, "Am Sportplatz"); the field is then not required. */
    @ColumnInfo(defaultValue = "0")
    val noHouseNumber: Boolean = false,
    /**
     * 0.9.5: saved with "Als Entwurf speichern" – data still incomplete. A draft customer cannot be chosen for
     * invoices, offers or orders until it is completed and saved normally (Claas 05.12.2026).
     */
    @ColumnInfo(defaultValue = "0")
    val isDraft: Boolean = false,
    /**
     * 722 (schema 26): the user answered „Meine Eingabe ist richtig“ for an address the PLZ directory does not
     * confirm. Holds [de.chc.rechnung.domain.PostalDirectory.confirmationKey] of exactly that address ("DE|12345|ort"),
     * so a later change of PLZ or Ort is checked again. Empty = nothing confirmed.
     */
    @ColumnInfo(defaultValue = "''")
    val postalConfirmed: String = "",
    /** 734 (C13): federal state code ("HE", "BY" …) for public holidays when „Feiertage nach Kundenadresse“ is on; null = company's state. */
    val federalState: String? = null,
    /** 761 (schema 38, Einkauf & Lager A1): Kunde (default), Lieferant or beides. */
    @ColumnInfo(defaultValue = "'KUNDE'")
    val contactRole: ContactRole = ContactRole.KUNDE,
    /** 766+ (schema 43, Claas 20.12.): optional IBAN, normalised (no spaces, upper case); also used for matching. */
    @ColumnInfo(defaultValue = "''")
    val iban: String = "",
    /** Schema 43: the Rechnungsadresse (the address fields above) is also a delivery address. Extra addresses: [CustomerAddress]. */
    @ColumnInfo(defaultValue = "1")
    val mainIsDelivery: Boolean = true,
    // Level B change stamps (schema 25) – maintained by SQLite triggers (data/ChangeStamps.kt), never set by hand.
    @ColumnInfo(defaultValue = "0") val rev: Int = 0,
    @ColumnInfo(defaultValue = "0") val changedAt: Long = 0,
    @ColumnInfo(defaultValue = "") val changedBy: String = ""
) {
    /** "Hauptstraße 1" – street and house number for printing. */
    val streetLine: String get() = de.chc.rechnung.domain.Address.streetLine(street, houseNumber)
}

/**
 * A Product doubles as a price-list entry: it names one specific combination
 * of attribute values (e.g. Holzart=Buche, Trocknungsgrad=ofenfertig,
 * Stücklänge=33cm) together with the price you charge for it. Picking a
 * Product on an invoice line prefills its attributes, unit and price; the
 * price can still be overwritten per line (e.g. for a discount) without
 * changing the catalog entry.
 */
@Entity(tableName = "products")
data class Product(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val unit: String = "Stück",
    val defaultUnitPriceNet: Double = 0.0,
    val defaultTaxRate: TaxRateType = TaxRateType.STANDARD,
    /** {categoryId -> AttributeValue}, JSON-encoded — see [AttributeJson]. */
    @ColumnInfo(defaultValue = "'{}'")
    val attributeValuesJson: String = "{}",
    /**
     * References [UnitEntity] (0.7, F5). [unit] above stays the free-text
     * label kept in sync with it — every existing call site that only reads
     * [unit] (PDF rendering, exports, order/offer line-item copies) keeps
     * working unchanged; only the product editor's unit picker and
     * [de.chc.rechnung.domain.PriceMatrix] need to know about [unitId].
     */
    @ColumnInfo(defaultValue = "0")
    val unitId: Long = 0,
    /**
     * 0.9.10 (F2): "Warengruppe" - a free-text catalogue group such as "Brennholz",
     * "Anzünden & Briketts", "Lieferung" or "Dienstleistung". Used to group the product
     * list and as a scope for "Alle Preise ändern" (F12); later for reports. Empty = none.
     * Price-table cells normally leave it empty: their table is their group.
     */
    @ColumnInfo(defaultValue = "''")
    val catalogGroup: String = "",
    /** 761 (schema 38, Einkauf & Lager A2): sold (default), bought, or both. */
    @ColumnInfo(defaultValue = "'VERKAUF'")
    val productUse: ProductUse = ProductUse.VERKAUF,
    /** 761 (schema 38, A3): purchase price, net, per product unit; null = not entered. Shown only for EINKAUF/BEIDES. */
    val purchasePriceNet: Double? = null
)

/**
 * A reusable invoice template. In OVERLAY_ON_BLANK mode this only stores
 * *positions* for each field (in millimetres from the top-left of the page) –
 * nothing else is drawn, so the output can be fed through a printer tray
 * loaded with your existing pre-printed Vordruck paper. In FULL_LAYOUT mode
 * the renderer additionally draws borders, the business header and table
 * lines, so it can be printed on plain paper.
 *
 * [fieldPositionsJson] and [lineItemColumnsJson] are simple JSON-encoded maps
 * (see [de.chc.rechnung.data.TemplateJson]) rather than a normalised table –
 * there are few fields, they're always read/written together, and this keeps
 * the template editor trivial to extend with new fields later.
 */
@Entity(tableName = "invoice_templates")
data class InvoiceTemplate(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val mode: TemplateMode = TemplateMode.OVERLAY_ON_BLANK,
    val pageWidthMm: Float = 210f,
    val pageHeightMm: Float = 297f,
    val fieldPositionsJson: String = "{}",
    val lineItemsStartYMm: Float = 120f,
    val lineItemsRowHeightMm: Float = 7f,
    val lineItemsMaxRows: Int = 12,
    val lineItemColumnsJson: String = "{}",
    val isDefault: Boolean = false,
    /** Absolute path to a photographed/scanned background image for this template (see [de.chc.rechnung.print.VordruckBackgroundImport]), shown faintly behind the calibration canvas. Null if none was imported — purely a calibration aid, never printed. */
    val backgroundImagePath: String? = null,
    /** Overlay-only extras for paper forms with pre-printed rows/units (see [OverlayOptions]); null = none. */
    val overlayOptionsJson: String? = null
)

@Entity(
    tableName = "invoices",
    foreignKeys = [
        ForeignKey(entity = Customer::class, parentColumns = ["id"], childColumns = ["customerId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = InvoiceTemplate::class, parentColumns = ["id"], childColumns = ["templateId"], onDelete = ForeignKey.RESTRICT)
    ],
    indices = [Index("customerId"), Index("templateId"), Index("invoiceNumber", unique = true), Index(value = ["invoiceYear", "invoiceSeq"])]
)
data class Invoice(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Null while status == DRAFT. Assigned exactly once, at finalization time. */
    val invoiceNumber: String? = null,
    val customerId: Long,
    val templateId: Long,
    val invoiceDate: LocalDate = LocalDate.now(),
    val performanceDate: LocalDate? = null,
    val paymentTermsDays: Int = 14,
    val status: InvoiceStatus = InvoiceStatus.DRAFT,
    /** Snapshot of the Kleinunternehmer setting at the moment of finalization, so past invoices stay correct if the setting later changes. */
    val kleinunternehmerAtIssue: Boolean = true,
    /** Whole-invoice discount, 0/5/10/…/50, applied to every line's net amount before tax (see [de.chc.rechnung.domain.TaxCalculator]). */
    @ColumnInfo(defaultValue = "0")
    val discountPercent: Int = 0,
    /** See [Customer.taxRelevant] — defaults from the customer but can be overridden per invoice. */
    @ColumnInfo(defaultValue = "1")
    val taxRelevant: Boolean = true,
    /** If false (the default), the invoice/customer address is used for delivery too and the fields below are ignored. */
    @ColumnInfo(defaultValue = "0")
    val deliveryAddressEnabled: Boolean = false,
    @ColumnInfo(defaultValue = "''")
    val deliveryName: String = "",
    @ColumnInfo(defaultValue = "''")
    val deliveryStreet: String = "",
    @ColumnInfo(defaultValue = "''")
    val deliveryHouseNumber: String = "",
    @ColumnInfo(defaultValue = "''")
    val deliveryPostalCode: String = "",
    @ColumnInfo(defaultValue = "''")
    val deliveryCity: String = "",
    /** 722 (schema 26): confirmation key of the delivery address the user marked as correct, see [Customer.postalConfirmed]. */
    @ColumnInfo(defaultValue = "''")
    val deliveryPostalConfirmed: String = "",
    val notes: String = "",
    /**
     * True for an older invoice written outside this app and entered afterwards
     * (scan/photo + key facts) so it shows up in the customer's billing history
     * and open/overdue totals. Such an invoice has no line items: its amount is
     * [importedGrossTotal], its number is the original one (stored with an
     * "Alt " prefix so it can never collide with the app's own gapless series),
     * and it never consumes a number from that series.
     */
    @ColumnInfo(defaultValue = "0")
    val isImported: Boolean = false,
    /** Gross total of an imported invoice, as printed on the original. Null for invoices written in the app. */
    val importedGrossTotal: Double? = null,
    /** Absolute path (app-private storage) of the scanned/uploaded original of an imported invoice, if any. */
    val attachmentPath: String? = null,
    /** Cash / transfer / other — applies to the invoice as a whole and is printed on it. */
    @ColumnInfo(defaultValue = "'TRANSFER'")
    val paymentType: PaymentType = PaymentType.TRANSFER,
    /** 1 = one regular payment; more = paid in that many equal installments (cent remainder on the last). */
    @ColumnInfo(defaultValue = "1")
    val installmentCount: Int = 1,
    /** Spacing of the installments; ignored when [installmentCount] is 1. */
    @ColumnInfo(defaultValue = "'MONTHLY'")
    val installmentInterval: InstallmentInterval = InstallmentInterval.MONTHLY,
    /** Zahlungsziel (0.7.1, Room 16 -> 17); see [PaymentTerms]. Existing invoices: DAYS (unchanged behaviour). */
    @ColumnInfo(defaultValue = "'DAYS'")
    val paymentTerms: PaymentTerms = PaymentTerms.DAYS,
    /**
     * Due date of the single payment, or of the first installment. Null on
     * invoices created before this field existed — they fall back to
     * [invoiceDate] + [paymentTermsDays] (see de.chc.rechnung.domain.firstDue).
     */
    val firstDueDate: LocalDate? = null,
    /**
     * Year and running number of [invoiceNumber] in the "YYYY-NNN" scheme
     * (see de.chc.rechnung.domain.InvoiceNumbers), stored separately so lists
     * sort numerically and the next number of a year can be found reliably.
     * Null for drafts, imported invoices and numbers in an older format.
     */
    val invoiceYear: Int? = null,
    val invoiceSeq: Int? = null,
    /**
     * Number series of the device that finalized the invoice ("" = main
     * device, "B", "C" … = further devices, see [de.chc.rechnung.domain.InvoiceNumbers]).
     * Each series counts on its own, so two devices can never issue the same number.
     */
    @ColumnInfo(defaultValue = "''")
    val numberSeries: String = "",
    /** Customer number copied from the customer when the invoice is finalized (later changes to the customer do not alter issued invoices). */
    val customerNumber: String? = null,
    /** Set on a Stornorechnung: the id of the invoice it cancels. Both then carry status CANCELLED (not counted in totals). */
    val cancelsInvoiceId: Long? = null,
    /**
     * Snapshot of the customer and business settings at the moment of finalization
     * (pre-launch audit, H1): without this, re-rendering a finalized invoice (reprint,
     * Steuerberater export) read the *current* customer record and business settings,
     * so an address correction or a changed tax number would silently change how an
     * already-issued invoice prints — GoBD requires an issued document to stay
     * reproducible unchanged for the retention period. JSON-encoded (see
     * [de.chc.rechnung.print.InvoiceSnapshots]), same pattern as [kleinunternehmerAtIssue]
     * but for the full recipient/issuer data rather than one flag. Null for drafts and
     * for invoices finalized before this field existed; [de.chc.rechnung.print.InvoiceRenderDataLoader]
     * falls back to a live read in that case.
     */
    val customerSnapshotJson: String? = null,
    val issuerSnapshotJson: String? = null,
    /**
     * The attribute categories/options the line items referred to, frozen at finalization
     * (29.11.2026, same reasoning as the two snapshots above): a line prints its
     * description plus attribute labels resolved from option ids, so renaming or deleting
     * an option would otherwise change how an issued invoice reprints. Null for drafts and
     * for invoices finalized before this field existed (live read, as before).
     */
    val attributeSnapshotJson: String? = null,
    /** Level B (schema 25): internal note – never printed, never in PDF/ZUGFeRD/CSV/DATEV; editable after finalising. */
    @ColumnInfo(defaultValue = "") val internalNote: String = "",
    // Change stamps of [internalNote] – maintained by SQLite triggers (data/ChangeStamps.kt).
    @ColumnInfo(defaultValue = "0") val internalNoteRev: Int = 0,
    @ColumnInfo(defaultValue = "0") val internalNoteChangedAt: Long = 0,
    @ColumnInfo(defaultValue = "") val internalNoteChangedBy: String = "",
    /**
     * 727 (schema 28, review H1): SHA-256 of the PDF / XML e-invoice as issued, stored once in
     * `filesDir/issued/` (see [de.chc.rechnung.domain.IssuedArchive]). Every reprint, share and export serves
     * that file. Null for drafts, imported invoices and (until archived) invoices issued before 727.
     * Write-once: the GoBD triggers reject any change once set (see [GobdGuards]).
     */
    val issuedPdfSha256: String? = null,
    val issuedXmlSha256: String? = null,
    /** True when the archived PDF is a ZUGFeRD e-invoice (XML embedded). */
    @ColumnInfo(defaultValue = "0") val issuedEInvoice: Boolean = false,
    /** 730: last day of the Leistungszeitraum; null = a single Leistungsdatum ([performanceDate]). */
    val performanceEndDate: LocalDate? = null,
    /** 730: the recurring invoice this draft was created from (informational; never changes the invoice). */
    val recurringId: Long? = null,
    /** 731 (D4): intro text of this invoice; null = the default text from the settings. May hold placeholders. */
    val introText: String? = null,
    /** 732: normal invoice, Abschlagsrechnung or Schlussrechnung. */
    @ColumnInfo(defaultValue = "'NORMAL'") val invoiceKind: InvoiceKind = InvoiceKind.NORMAL,
    /** 732: the n of „n. Abschlagsrechnung“, given at issue (numbers within a job never repeat). */
    val partialNo: Int? = null,
    /** 732: links the partial invoices of one job and its final invoice – the id of the job's first partial invoice. */
    val advanceGroupId: Long? = null,
    /** 732: name of the job („Badsanierung Lindenweg 8“), printed on partial and final invoices. */
    @ColumnInfo(defaultValue = "''") val advanceLabel: String = "",
    /** 733: final invoice lists its partial invoices in one combined line (false = one line each). */
    @ColumnInfo(defaultValue = "0") val deductionsCombined: Boolean = false,
    /** 734 (C13): the due date came from a recurring plan's due-day rule; finalizing keeps it instead of shifting it. */
    @ColumnInfo(defaultValue = "0") val fixedDueDate: Boolean = false
) {
    val isStornoInvoice: Boolean get() = cancelsInvoiceId != null
}

@Entity(
    tableName = "invoice_line_items",
    foreignKeys = [
        ForeignKey(entity = Invoice::class, parentColumns = ["id"], childColumns = ["invoiceId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Product::class, parentColumns = ["id"], childColumns = ["sourceProductId"], onDelete = ForeignKey.SET_NULL)
    ],
    indices = [Index("invoiceId"), Index("sourceProductId")]
)
data class InvoiceLineItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceId: Long,
    val position: Int,
    val description: String,
    val quantity: Double = 1.0,
    val unit: String = "Stück",
    val unitPriceNet: Double,
    val taxRateType: TaxRateType,
    /** {categoryId -> AttributeValue}, JSON-encoded — copied from the chosen Product at the time this line was created (see [AttributeJson]). Empty for a free-form line with no product. */
    @ColumnInfo(defaultValue = "'{}'")
    val attributeValuesJson: String = "{}",
    /** Which Product this line was created from, purely informational (e.g. to re-open it for editing); never used to recompute price/attributes after the fact. Null for a free-form line. */
    val sourceProductId: Long? = null,
    /** 732: on a Schlussrechnung, this negative line deducts the partial invoice with this id (one line per tax rate). */
    val deductsInvoiceId: Long? = null,
    /** 734 (D6): „Endpreise (brutto)“ – the gross line amount is kept and the VAT taken out of it (see [de.chc.rechnung.domain.TaxCalculator]). */
    @ColumnInfo(defaultValue = "0")
    val grossPricing: Boolean = false
) : java.io.Serializable

/**
 * One payment received against an invoice. Deliberately a simple running
 * log (one row per payment received) rather than a predefined installment
 * schedule — it supports the "monthly/weekly rates" case just as well (each
 * installment paid is simply logged as it comes in) while staying trivial
 * for a single one-off payment, and needs no upfront plan to be agreed and
 * entered before any money has actually changed hands. Amount due/paid is
 * always derived by summing these against the invoice total (see
 * [de.chc.rechnung.domain.PaymentEvaluator]), never stored redundantly.
 */
@Entity(
    tableName = "payments",
    foreignKeys = [
        ForeignKey(entity = Invoice::class, parentColumns = ["id"], childColumns = ["invoiceId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("invoiceId")]
)
data class Payment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceId: Long,
    val amount: Double,
    val date: LocalDate = LocalDate.now(),
    val note: String = "",
    /**
     * 727 (schema 28, review H2): payments are never deleted. A mistaken payment is reversed by a second row
     * with the negative amount and this field pointing at the original; the reason is in [note].
     */
    val reversesPaymentId: Long? = null
)

/**
 * An order (Auftrag), the pilot of the "Aufträge & Lieferungen" module.
 * Deliberately mirrors [Invoice]'s delivery-address fields and line-item
 * shape, since an order becomes an invoice.
 *
 * The three delivery stages ([bestaetigtAt], [unterwegsAt], [geliefertAt])
 * are independent nullable dates, not a single enum: any subset can be set
 * at once (see decisions log, D5) — e.g. entering an order that was already
 * delivered sets all three together, not one at a time. [OrderStatus]
 * derives the coarse display status from them.
 *
 * No Auftragsnummer of its own yet (decisions log, D5: "reduce complexity" —
 * an order is identified by customer + date like a draft invoice is, until
 * there's a reason to number it).
 */
@Entity(
    tableName = "orders",
    foreignKeys = [
        ForeignKey(entity = Customer::class, parentColumns = ["id"], childColumns = ["customerId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = Invoice::class, parentColumns = ["id"], childColumns = ["invoiceId"], onDelete = ForeignKey.SET_NULL)
    ],
    indices = [Index("customerId"), Index("invoiceId")]
)
data class Order(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerId: Long,
    val orderDate: LocalDate = LocalDate.now(),
    val notes: String = "",
    val deliveryAddressEnabled: Boolean = false,
    val deliveryName: String = "",
    val deliveryStreet: String = "",
    val deliveryHouseNumber: String = "",
    val deliveryPostalCode: String = "",
    val deliveryCity: String = "",
    @ColumnInfo(defaultValue = "''")
    val deliveryPostalConfirmed: String = "",
    val bestaetigtAt: LocalDate? = null,
    val unterwegsAt: LocalDate? = null,
    val geliefertAt: LocalDate? = null,
    val cancelledAt: LocalDate? = null,
    /** The draft invoice auto-created when [bestaetigtAt] was first set (see [de.chc.rechnung.domain.OrderRepository.markStages]); null until then. */
    val invoiceId: Long? = null,
    /**
     * 0.9.3: delivery-note number "LS-YYYY-NNN" (with the device series letter like invoices), assigned
     * the first time a delivery note is produced for this order; gap-free per year and series.
     * Owned by [de.chc.rechnung.domain.OrderRepository.deliveryNoteNumber] — never set by the editor.
     */
    val deliveryNoteNumber: String? = null,
    val deliveryNoteYear: Int? = null,
    val deliveryNoteSeq: Int? = null,
    val deliveryNoteSeries: String = "",
    /** Level B (schema 25): internal note – never printed, never in PDF/ZUGFeRD/CSV/DATEV; editable after finalising. */
    @ColumnInfo(defaultValue = "") val internalNote: String = "",
    // Change stamps of [internalNote] – maintained by SQLite triggers (data/ChangeStamps.kt).
    @ColumnInfo(defaultValue = "0") val internalNoteRev: Int = 0,
    @ColumnInfo(defaultValue = "0") val internalNoteChangedAt: Long = 0,
    @ColumnInfo(defaultValue = "") val internalNoteChangedBy: String = ""
) {
    val isCancelled: Boolean get() = cancelledAt != null

    /**
     * 0.9.4 (Claas): an order is **fixed** ("festgeschrieben") once it is confirmed, once a delivery note
     * was produced, or once it is cancelled. From then on its content can no longer change, so the
     * customer's invoice and delivery note always match what the business sees. A change means:
     * cancel and copy into a new order ([de.chc.rechnung.domain.OrderRepository.cancelAndCopy]).
     */
    val isFixed: Boolean get() = bestaetigtAt != null || deliveryNoteNumber != null || cancelledAt != null

    val status: OrderStatus get() = when {
        cancelledAt != null -> OrderStatus.STORNIERT
        geliefertAt != null -> OrderStatus.GELIEFERT
        unterwegsAt != null -> OrderStatus.UNTERWEGS
        bestaetigtAt != null -> OrderStatus.BESTAETIGT
        else -> OrderStatus.OFFEN
    }
}

/** Line item of an [Order] — same shape as [InvoiceLineItem], copied onto the auto-created draft invoice. */
@Entity(
    tableName = "order_line_items",
    foreignKeys = [
        ForeignKey(entity = Order::class, parentColumns = ["id"], childColumns = ["orderId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Product::class, parentColumns = ["id"], childColumns = ["sourceProductId"], onDelete = ForeignKey.SET_NULL)
    ],
    indices = [Index("orderId"), Index("sourceProductId")]
)
data class OrderLineItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orderId: Long,
    val position: Int,
    val description: String,
    val quantity: Double = 1.0,
    val unit: String = "Stück",
    val unitPriceNet: Double,
    val taxRateType: TaxRateType,
    @ColumnInfo(defaultValue = "'{}'")
    val attributeValuesJson: String = "{}",
    val sourceProductId: Long? = null
)

/**
 * Angebot (quote). Not an invoice: own number series ("AN-2027-001", assigned
 * on finishing like invoices, see [de.chc.rechnung.domain.OfferRepository.finalize]),
 * no bank details, no payment request. [offerNumber] == null means draft.
 * "In Rechnung umwandeln" creates a linked draft invoice and sets [invoiceId].
 */
@Entity(
    tableName = "offers",
    foreignKeys = [
        ForeignKey(entity = Customer::class, parentColumns = ["id"], childColumns = ["customerId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = Invoice::class, parentColumns = ["id"], childColumns = ["invoiceId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(entity = Order::class, parentColumns = ["id"], childColumns = ["orderId"], onDelete = ForeignKey.SET_NULL)
    ],
    indices = [Index("customerId"), Index("invoiceId"), Index("orderId")]
)
data class Offer(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerId: Long,
    val offerDate: LocalDate = LocalDate.now(),
    /** "gültig bis"; kept at the same distance to [offerDate] when the draft is finalized on a later day. */
    val validUntil: LocalDate = LocalDate.now().plusDays(30),
    val introText: String = "",
    val closingText: String = "",
    /** Conditions / remarks; copied to the notes of the invoice created from this offer. */
    val notes: String = "",
    val deliveryAddressEnabled: Boolean = false,
    val deliveryName: String = "",
    val deliveryStreet: String = "",
    val deliveryHouseNumber: String = "",
    val deliveryPostalCode: String = "",
    val deliveryCity: String = "",
    @ColumnInfo(defaultValue = "''")
    val deliveryPostalConfirmed: String = "",
    val offerNumber: String? = null,
    val offerYear: Int? = null,
    val offerSeq: Int? = null,
    val numberSeries: String = "",
    val acceptedAt: LocalDate? = null,
    val rejectedAt: LocalDate? = null,
    /** The draft invoice created by "In Rechnung umwandeln"; null until converted. */
    val invoiceId: Long? = null,
    /** 0.9.3: § 19 status frozen when the offer is finished (like invoices); null for drafts and older offers (read live). */
    val kleinunternehmerAtIssue: Boolean? = null,
    /** Level B (schema 25): internal note – never printed, never in PDF/ZUGFeRD/CSV/DATEV; editable after finalising. */
    @ColumnInfo(defaultValue = "") val internalNote: String = "",
    // Change stamps of [internalNote] – maintained by SQLite triggers (data/ChangeStamps.kt).
    @ColumnInfo(defaultValue = "0") val internalNoteRev: Int = 0,
    @ColumnInfo(defaultValue = "0") val internalNoteChangedAt: Long = 0,
    @ColumnInfo(defaultValue = "") val internalNoteChangedBy: String = "",
    /** Schema 44: the order made from this offer; empty again when that order is deleted. */
    @ColumnInfo(defaultValue = "NULL") val orderId: Long? = null
) : java.io.Serializable {
    val isDraft: Boolean get() = offerNumber == null

    fun statusOn(today: LocalDate): OfferStatus = when {
        offerNumber == null -> OfferStatus.ENTWURF
        acceptedAt != null -> OfferStatus.ANGENOMMEN
        rejectedAt != null -> OfferStatus.ABGELEHNT
        today.isAfter(validUntil) -> OfferStatus.ABGELAUFEN
        else -> OfferStatus.OFFEN
    }

    val status: OfferStatus get() = statusOn(LocalDate.now())
}

/** Line item of an [Offer] — same shape as [InvoiceLineItem], copied onto the invoice created from the offer. */
@Entity(
    tableName = "offer_line_items",
    foreignKeys = [
        ForeignKey(entity = Offer::class, parentColumns = ["id"], childColumns = ["offerId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Product::class, parentColumns = ["id"], childColumns = ["sourceProductId"], onDelete = ForeignKey.SET_NULL)
    ],
    indices = [Index("offerId"), Index("sourceProductId")]
)
data class OfferLineItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val offerId: Long,
    val position: Int,
    val description: String,
    val quantity: Double = 1.0,
    val unit: String = "Stück",
    val unitPriceNet: Double,
    val taxRateType: TaxRateType,
    @ColumnInfo(defaultValue = "'{}'")
    val attributeValuesJson: String = "{}",
    val sourceProductId: Long? = null
)

/**
 * Level B (schema 25): one row (id 1) naming the device that writes to this database. Rewritten on every open from
 * this installation's own id ([ChangeStamps.deviceId]), so a restored backup never keeps the other device's id.
 * [writingAs] is set while changes from another device (the PC's change file) are applied, so the stamps name it.
 */
@Entity(tableName = "device_info")
data class DeviceInfo(
    @PrimaryKey val id: Int = 1,
    val deviceId: String,
    val writingAs: String? = null
)
