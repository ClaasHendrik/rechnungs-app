package de.chc.rechnung.data

/**
 * The tax treatment that can apply to a single invoice line item.
 * Rates reflect current German VAT law (§12 UStG) plus the two special
 * cases relevant to a small consulting/freelance business.
 */
enum class TaxRateType(val label: String, val rate: Double) {
    STANDARD("19% Regelsteuersatz", 0.19),
    REDUCED("7% ermäßigter Steuersatz", 0.07),
    ZERO("0% steuerfrei (§4 UStG)", 0.0),
    REVERSE_CHARGE("0% – Steuerschuldnerschaft des Leistungsempfängers (§13b UStG)", 0.0);

    companion object {
        fun default() = STANDARD
    }
}

/**
 * Describes the customer's VAT situation, which drives which tax rates make
 * sense for that customer and whether the reverse-charge note is required.
 */
enum class CustomerTaxStatus(val label: String) {
    DOMESTIC_PRIVATE("Privatperson (Inland)"),
    DOMESTIC_BUSINESS("Unternehmen (Inland)"),
    EU_BUSINESS_REVERSE_CHARGE("Unternehmen (EU, Reverse-Charge mit USt-IdNr.)"),
    EU_PRIVATE("Privatperson (EU-Ausland)"),
    NON_EU("Kunde außerhalb der EU")
}

/** Whether a template is used to overlay a pre-printed paper form, or to print a complete invoice from scratch. */
enum class TemplateMode(val label: String) {
    OVERLAY_ON_BLANK("Druck auf vorgedrucktes Formular (Vordruck)"),
    FULL_LAYOUT("Vollständiges Layout (eigenes Design)"),
    /** Complete invoice on plain paper in the style of the paper invoice form (letterhead, "Kunde:", Menge/Sorte table, closing texts). */
    FORM_LAYOUT("Formular-Layout (wie Papiervorlage, auf Normalpapier)")
}

enum class InvoiceStatus {
    DRAFT,
    FINALIZED,
    CANCELLED
}

/** Every placeable field in an overlay template. Each maps to one [de.chc.rechnung.data.FieldPosition]. */
enum class TemplateField(val label: String) {
    INVOICE_NUMBER("Rechnungsnummer"),
    INVOICE_DATE("Rechnungsdatum"),
    PERFORMANCE_DATE("Leistungsdatum"),
    SENDER_LINE("Absenderzeile (klein, über Empfängeradresse)"),
    CUSTOMER_NAME("Kundenname"),
    CUSTOMER_NUMBER("Kundennummer"),
    CUSTOMER_ADDRESS("Kundenadresse (Straße/PLZ/Ort)"),
    DELIVERY_ADDRESS("Lieferadresse (nur falls abweichend gepflegt)"),
    PAYMENT_TERMS("Zahlungsziel"),
    SUBTOTAL("Zwischensumme (netto)"),
    DISCOUNT("Rabatt"),
    TAX_AMOUNT("Steuerbetrag"),
    TOTAL("Gesamtbetrag"),
    TAX_NOTE("Steuerhinweis (§19 UStG / Reverse Charge)"),
    BANK_DETAILS("Bankverbindung"),
    LINE_ITEMS_TABLE("Positionstabelle (Startpunkt)"),
    INVOICE_DATE_SHORT("Rechnungsdatum ohne Jahr (TT.MM)"),
    INVOICE_NUMBER_SHORT("Rechnungsnr. ohne Jahr (001)"),
    INVOICE_NUMBER_COMPACT("Rechnungsnr. kurz (27-001)")
}


/** How an invoice is to be paid — one value for the whole invoice, printed on it. */
enum class PaymentType(val label: String, val printed: String) {
    TRANSFER("Überweisung", "Überweisung"),
    CASH("Bar", "Barzahlung"),
    OTHER("Sonstiges", "Sonstige")
}

/**
 * Zahlungsziel (0.7.1, Steven's test round): when the invoice is due. [DAYS] uses the due date
 * (invoice date + n days, or the chosen first due date / installments); the others are due
 * on the invoice date and print their own sentence. 773, cash in two choices: [CASH_ON_DELIVERY] (the name is stored
 * since 0.7.1) means the money is in hand and records the full payment at finalization; [CASH_DUE] is paid in cash at the
 * delivery, stays open until then and is due on the day of delivery. An older app reads [CASH_DUE] as [DAYS].
 */
enum class PaymentTerms(val label: String) {
    DAYS("In X Tagen"),
    IMMEDIATE("Sofort ohne Abzug"),
    ON_RECEIPT("Nach Erhalt der Rechnung"),
    CASH_DUE("Bar bei Lieferung"),
    CASH_ON_DELIVERY("Bar erhalten");

    val isCash get() = this == CASH_DUE || this == CASH_ON_DELIVERY

    companion object {
        fun parse(name: String?): PaymentTerms = values().firstOrNull { it.name == name } ?: DAYS
    }
}

/** Spacing of installments when an invoice is paid in more than one rate. */
enum class InstallmentInterval(val label: String, val adjective: String) {
    WEEKLY("wöchentlich", "wöchentlichen"),
    BIWEEKLY("14-tägig", "zweiwöchentlichen"),
    MONTHLY("monatlich", "monatlichen")
}

/**
 * Derived (not stored) coarse status of an [Order] — the highest of its
 * independently markable stages ([Order.bestaetigtAt], [Order.unterwegsAt],
 * [Order.geliefertAt]), or STORNIERT once cancelled. Several stages can be
 * marked complete at once (e.g. entering an order that was already
 * delivered), so the stored truth is the set of stage dates, not this enum.
 */
enum class OrderStatus(val label: String) {
    OFFEN("Offen"),
    BESTAETIGT("Bestätigt"),
    UNTERWEGS("Unterwegs"),
    GELIEFERT("Geliefert"),
    STORNIERT("Storniert")
}

/**
 * Display status of an Angebot, derived from the stored facts (offer number,
 * acceptance/rejection dates, validity date) — never stored itself. [ENTWURF]
 * = no number yet; [ABGELAUFEN] = still undecided after "gültig bis".
 */
enum class OfferStatus(val label: String) {
    ENTWURF("Entwurf"),
    OFFEN("Offen"),
    ANGENOMMEN("Angenommen"),
    ABGELEHNT("Abgelehnt"),
    ABGELAUFEN("Abgelaufen")
}

/** 732: kind of invoice – a normal one, an Abschlagsrechnung (partial) or the Schlussrechnung (final) of a job. */
enum class InvoiceKind(val label: String) {
    NORMAL("Rechnung"), PARTIAL("Abschlagsrechnung"), FINAL("Schlussrechnung")
}

/** 761 (Einkauf & Lager, Part A1): what a contact is for. One contact can be both and exists only once. */
enum class ContactRole(val label: String) {
    KUNDE("Kunde"), LIEFERANT("Lieferant"), BEIDES("Beides");
    val isCustomer get() = this != LIEFERANT
    val isSupplier get() = this != KUNDE
}

/** 761 (Einkauf & Lager, Part A2): whether a product is sold, bought, or both. EINKAUF-only never shows in sales pickers. */
enum class ProductUse(val label: String) {
    VERKAUF("Verkauf"), EINKAUF("Einkauf"), BEIDES("Beides");
    val isSold get() = this != EINKAUF
    val isBought get() = this != VERKAUF
}
