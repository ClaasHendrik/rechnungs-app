package de.chc.rechnung.pakete

import de.chc.rechnung.data.PaymentTerms
import de.chc.rechnung.data.TaxRateType

/**
 * Stream B (sprint 17.–20.12.2026): the format of an industry package ("Branchenpaket", specs in
 * docs/branchenpakete, M11). Packages are built into the app (decided 13.12.): each one is a Kotlin value in
 * [PaketKatalog], so the compiler checks it and an app update brings new or corrected packages.
 *
 * A package only ever *suggests*: the setup questions ([questions]) decide which parts apply, and
 * [PaketInstaller] adds what is missing without deleting or overwriting anything the user made.
 * Legal and tax content carries a [Pruefstatus]; content that is still [Pruefstatus.PRUEFEN] is never applied
 * until the experts have confirmed it in [checks] (verification record, P1 spec F10, decided 08.12.).
 */
data class Branchenpaket(
    /** Stable id, e.g. "de.coors.kontor.paket.handwerk". Stored in [PaketInstallation]; never change it. */
    val id: String,
    /** Name shown in the choice, e.g. „Handwerk & Bau“. */
    val name: String,
    /** One sentence under the name. */
    val shortText: String,
    /** Package version (semantic). A higher version may add items; the app never removes the user's data. */
    val version: String,
    /**
     * „Rechtsstand“: date of the last expert check, shown in the package info. Null = not checked yet; then every
     * [Pruefstatus.PRUEFEN] item stays off.
     */
    val rechtsstand: String?,
    /** C22: words a user might type for this trade (synonyms, job titles, typical work), lower case. */
    val keywords: List<String>,
    val questions: List<SetupFrage> = emptyList(),
    /** Unit labels the package's items use; missing ones are created (all of P2's exist in 0.9.10). */
    val units: List<String> = emptyList(),
    /** Warengruppen offered in the product editor (F2). */
    val catalogGroups: List<String> = emptyList(),
    val items: List<PaketArtikel> = emptyList(),
    /** Price tables (Preistabellen) created without prices; skipped if a table of that name exists (e.g. Steven's own). */
    val priceTables: List<PaketPreistabelle> = emptyList(),
    val texts: List<Textbaustein> = emptyList(),
    val documents: Dokumente = Dokumente(),
    val customers: Kundenvorgaben = Kundenvorgaben(),
    /** Customer defaults that depend on the answers (P1 Q5: bar → „Bar bei Lieferung“); wins over [customers]. */
    val customersBy: ((Antworten) -> Kundenvorgaben)? = null,
    /** Glossary for the package info and the training (spec part 15). */
    val glossary: List<Begriff> = emptyList(),
    /** Stream D (S5): own wording for walkthrough points, by point id (see onboarding/ErsterStartTexte). Same seven points. */
    val walkthrough: Map<String, String> = emptyMap(),
    /** Practice data (TEST prefix, practice prices) – only loaded on request, removed by „Übungsdaten löschen“. */
    val practice: Uebungsdaten = Uebungsdaten(),
    /** Verification record: one entry per point the experts must confirm (Prüfliste). */
    val checks: List<Pruefpunkt> = emptyList(),
    /** Main-app gaps the package still waits for (e.g. „H2 Hinweis je Rechnung“), shown in the package info. */
    val limits: List<String> = emptyList()
) {
    /** True once every verification point is confirmed; only then may the package be published as „geprüft“. */
    val fullyChecked: Boolean get() = checks.all { it.confirmedOn != null }

    fun check(id: String): Pruefpunkt? = checks.firstOrNull { it.id == id }

    /** Content tied to [checkId] is usable only when that point is confirmed. Null id = free content. */
    fun isCleared(checkId: String?): Boolean = checkId == null || check(checkId)?.confirmedOn != null
}

/** Answers to the setup questions: question id → option id (several ids comma-separated for a [SetupFrage.multi] question). */
typealias Antworten = Map<String, String>

/** True if [option] is (one of) the answer(s) to [question]. */
fun Antworten.has(question: String, option: String): Boolean = this[question]?.split(',')?.contains(option) == true

/**
 * One setup question (spec part 8.1). [showIf] hides follow-up questions (Q2 only if Q1 = Nein).
 * [default] = null means the user must answer (e.g. Kleinunternehmer).
 */
data class SetupFrage(
    val id: String,
    val text: String,
    val options: List<Option>,
    val default: String? = null,
    val help: String = "",
    val showIf: (Antworten) -> Boolean = { true },
    /** Several answers possible (checkboxes); [default] then lists option ids comma-separated, "" = none. */
    val multi: Boolean = false
) {
    data class Option(val id: String, val label: String)

    fun isRequired() = default == null
}

/**
 * A typical item (spec part 4). Packages carry **no real prices** (rule 06.–08.12.): the item is created with
 * price 0 and the user fills it in. [practicePrice] is only used for TEST practice products.
 */
data class PaketArtikel(
    val name: String,
    val unit: String,
    val group: String,
    val taxRate: TaxRateType = TaxRateType.STANDARD,
    val practicePrice: Double? = null,
    /** Shown only for these answers (e.g. Q3 = Elektro, Q6 = pauschal). */
    val showIf: (Antworten) -> Boolean = { true },
    /** Item that stays off until this verification point is confirmed (e.g. Photovoltaik 0 %). */
    val needsCheck: String? = null,
    /** Question whose answer ("7" / "19") sets the VAT rate (decision S3: firewood VAT is asked, not preset). */
    val taxFrom: String? = null
) {
    fun taxRate(answers: Antworten): TaxRateType = rateFor(answers, taxFrom) ?: taxRate
}

internal fun rateFor(answers: Antworten, question: String?): TaxRateType? = when (question?.let { answers[it] }) {
    "7" -> TaxRateType.REDUCED
    "19" -> TaxRateType.STANDARD
    else -> null
}

/**
 * A price table (spec part 3): two option lists, one entry per combination, all without price. Built with the app's
 * own price-table mechanism (PriceMatrix), so the user edits it like a table made by hand.
 */
data class PaketPreistabelle(
    val name: String,
    val unit: String,
    val axes: List<Pair<String, List<String>>>,
    val taxRate: TaxRateType = TaxRateType.STANDARD,
    val taxFrom: String? = null
) {
    fun taxRate(answers: Antworten): TaxRateType = rateFor(answers, taxFrom) ?: taxRate
    val entries: Int get() = axes.fold(1) { acc, a -> acc * a.second.size }
}

/** A glossary entry (spec part 15); entries waiting for the expert check stay hidden like texts. */
data class Begriff(val term: String, val text: String, val needsCheck: String? = null)

/** Where a text block goes. Only the targets the app has a field for today; the others wait for H2 (note per invoice). */
enum class TextZiel(val label: String) {
    INVOICE_INTRO("Einleitung Rechnung"),
    INVOICE_CLOSING("Schlusstext Rechnung"),
    OFFER_INTRO("Einleitung Angebot"),
    OFFER_CLOSING("Schlusstext Angebot"),
    /** Needs a printed note per invoice (gap H2) – kept for the guides and the later text-block picker. */
    NOTE("Hinweis auf der Rechnung")
}

/** Spec part 7: text blocks. A block with [needsCheck] is applied only after that point is confirmed. */
data class Textbaustein(
    val id: String,
    val target: TextZiel,
    val text: String,
    val needsCheck: String? = null,
    val showIf: (Antworten) -> Boolean = { true }
)

enum class Pruefstatus { FREI, PRUEFEN }

/** Spec part 6. Null = leave the user's setting as it is. */
data class Dokumente(
    val advanceInvoices: Boolean? = null,
    val eInvoice: Boolean? = null,
    val offerValidityDays: Int? = null
)

/** Spec part 9. */
data class Kundenvorgaben(val paymentTermsDays: Int? = null, val paymentTerms: PaymentTerms? = null)

data class Uebungsdaten(
    val customers: List<UebungsKunde> = emptyList(),
    /** Practice cases (spec part 13): draft invoices and offers with explicit prices, all for TEST customers. */
    val documents: List<UebungsBeleg> = emptyList()
)

/**
 * A practice invoice or offer, created as a draft (no number) for one of the package's TEST customers. Prices are
 * written on the lines only; the catalogue items stay without price. „Übungsdaten löschen“ removes them again.
 */
data class UebungsBeleg(
    val kind: Art,
    /** Name of a [UebungsKunde] of the same package. */
    val customer: String,
    val lines: List<UebungsPosition>,
    val showIf: (Antworten) -> Boolean = { true }
) {
    enum class Art { RECHNUNG, ANGEBOT }
}

data class UebungsPosition(
    val text: String,
    val quantity: Double,
    val unit: String,
    val price: Double,
    /** Catalogue item to link (its VAT rate is used); defaults to [text]. Missing item = line without link, [fallbackRate]. */
    val product: String = text,
    val showIf: (Antworten) -> Boolean = { true },
    /** VAT when the item is not in the catalogue (e.g. the user's own table names its entries differently). */
    val taxRate: TaxRateType = TaxRateType.STANDARD,
    val taxFrom: String? = null
) {
    fun fallbackRate(answers: Antworten): TaxRateType = rateFor(answers, taxFrom) ?: taxRate
}

data class UebungsKunde(
    val name: String,
    val business: Boolean = false,
    val street: String = "",
    val houseNumber: String = "",
    val postalCode: String = "",
    val city: String = ""
)

/**
 * One line of the verification record (P1 spec 0a, option A: in the package file). Roles, not names, are kept in the
 * file (names in an internal register, recommendation 08.12.). [confirmedOn] = null: not checked yet.
 */
data class Pruefpunkt(
    val id: String,
    val question: String,
    val source: String,
    val checkedBy: String? = null,
    val confirmedOn: String? = null
)
