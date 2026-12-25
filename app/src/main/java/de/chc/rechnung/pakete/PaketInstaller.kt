package de.chc.rechnung.pakete

import androidx.room.withTransaction
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.BusinessSettings
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.CustomerTaxStatus
import de.chc.rechnung.data.AttributeCategory
import de.chc.rechnung.data.AttributeOption
import de.chc.rechnung.data.CategoryValueType
import de.chc.rechnung.data.PaymentTerms
import de.chc.rechnung.data.PriceMatrixGroup
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.Offer
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.data.UnitEntity
import de.chc.rechnung.data.UnitType
import de.chc.rechnung.domain.FirewoodVat
import de.chc.rechnung.domain.PriceMatrix
import de.chc.rechnung.domain.CustomerNumbers
import de.chc.rechnung.domain.ExportLog
import kotlinx.coroutines.flow.first

/**
 * Applies an industry package. Rules (Claas, 06.–08.12.; C21):
 *  - **Nothing is deleted or overwritten** that the user made: items are only added if no product of that name
 *    exists; a text is only replaced while it is still an app or package default; a setting is only changed while it
 *    still has the app default (Kleinunternehmer is the exception: the user answers it explicitly).
 *  - Content waiting for the expert check ([Branchenpaket.isCleared]) is left out.
 *  - Applying a second package later is allowed: it adds its own items and texts by the same rules, and becomes the
 *    current package. Every run is recorded in `package_installs`.
 * [plan] computes the changes without writing, so the screen can show them before the user confirms.
 */
object PaketInstaller {

    data class Aenderung(val title: String, val detail: String)

    data class Plan(
        val paket: Branchenpaket,
        val answers: Antworten,
        val settings: BusinessSettings,
        val changes: List<Aenderung>,
        val kept: List<Aenderung>,
        val newItems: List<PaketArtikel>,
        val newUnits: List<String>,
        /** Price tables to create; tables whose name already exists are listed in [kept] instead. */
        val newTables: List<PaketPreistabelle> = emptyList(),
        /** Content left out until the experts have checked it (shown, so nothing is silently missing). */
        val waitingForCheck: List<String>
    )

    /** Answers with defaults filled in, for the questions that are shown for these answers. */
    fun withDefaults(paket: Branchenpaket, answers: Antworten): Antworten {
        val out = answers.toMutableMap()
        paket.questions.forEach { q -> if (q.showIf(out) && out[q.id] == null && q.default != null) out[q.id] = q.default }
        return out.filterKeys { id -> paket.questions.firstOrNull { it.id == id }?.showIf(out) == true }
    }

    /** Questions still without an answer that must be answered (no default). */
    fun missing(paket: Branchenpaket, answers: Antworten): List<SetupFrage> =
        paket.questions.filter { it.showIf(answers) && it.isRequired() && answers[it.id] == null }

    fun items(paket: Branchenpaket, answers: Antworten): List<PaketArtikel> =
        paket.items.filter { it.showIf(answers) && paket.isCleared(it.needsCheck) }

    fun texts(paket: Branchenpaket, answers: Antworten): List<Textbaustein> =
        paket.texts.filter { it.showIf(answers) && it.target != TextZiel.NOTE && paket.isCleared(it.needsCheck) }

    /** Texts any package or the app itself would set for [target]: such a text counts as „not changed by the user“. */
    private fun knownDefaults(target: TextZiel): Set<String> {
        val app = when (target) {
            TextZiel.INVOICE_INTRO -> listOf(BusinessSettings.DEFAULT_INTRO_TEXT)
            TextZiel.INVOICE_CLOSING -> listOf(BusinessSettings.DEFAULT_CLOSING_TEXT)
            TextZiel.OFFER_INTRO -> listOf(BusinessSettings.DEFAULT_OFFER_INTRO_TEXT, BusinessSettings.OLD_OFFER_INTRO_TEXT)
            TextZiel.OFFER_CLOSING -> listOf(BusinessSettings.DEFAULT_OFFER_CLOSING_TEXT)
            TextZiel.NOTE -> emptyList()
        }
        return (app + PaketKatalog.ALL.flatMap { p -> p.texts.filter { it.target == target }.map { it.text } }).map { it.trim() }.toSet() + ""
    }

    private fun current(s: BusinessSettings, t: TextZiel): String = when (t) {
        TextZiel.INVOICE_INTRO -> s.introText
        TextZiel.INVOICE_CLOSING -> s.closingText
        TextZiel.OFFER_INTRO -> s.offerIntroText
        TextZiel.OFFER_CLOSING -> s.offerClosingText
        TextZiel.NOTE -> ""
    }

    private fun withText(s: BusinessSettings, t: TextZiel, text: String): BusinessSettings = when (t) {
        TextZiel.INVOICE_INTRO -> s.copy(introText = text)
        TextZiel.INVOICE_CLOSING -> s.copy(closingText = text)
        TextZiel.OFFER_INTRO -> s.copy(offerIntroText = text)
        TextZiel.OFFER_CLOSING -> s.copy(offerClosingText = text)
        TextZiel.NOTE -> s
    }

    /** Pure part of the plan: what changes in the settings. Returns the new settings and the lists for the screen. */
    internal fun planSettings(paket: Branchenpaket, answers: Antworten, s0: BusinessSettings): Triple<BusinessSettings, List<Aenderung>, List<Aenderung>> {
        var s = s0
        val changes = mutableListOf<Aenderung>()
        val kept = mutableListOf<Aenderung>()
        answers[PaketKatalog.KU]?.let { a ->
            val ku = a == "ja"
            if (ku != s.isKleinunternehmer) {
                s = s.copy(isKleinunternehmer = ku)
                changes += Aenderung("Kleinunternehmer", if (ku) "Ein – keine Umsatzsteuer auf Rechnungen" else "Aus – Rechnungen mit Umsatzsteuer")
            }
        }
        for (t in texts(paket, answers)) {
            val now = current(s, t.target).trim()
            when {
                now == t.text.trim() -> Unit
                now in knownDefaults(t.target) -> { s = withText(s, t.target, t.text); changes += Aenderung(t.target.label, t.text) }
                else -> kept += Aenderung(t.target.label, "Ihr eigener Text bleibt.")
            }
        }
        paket.documents.advanceInvoices?.let { if (it && !s.advanceInvoices) { s = s.copy(advanceInvoices = true); changes += Aenderung("Abschlags- und Schlussrechnungen", "Im Rechnungs-Editor unter „Art der Rechnung“ verfügbar") } }
        paket.documents.eInvoice?.let { if (it && !s.eInvoice) { s = s.copy(eInvoice = true); changes += Aenderung("E-Rechnung", "Einschalten") } }
        paket.documents.offerValidityDays?.let { d ->
            if (d != s.offerValidityDays) {
                if (s.offerValidityDays == BusinessSettings.DEFAULT_OFFER_VALIDITY_DAYS) { s = s.copy(offerValidityDays = d); changes += Aenderung("Angebote gültig", "$d Tage") }
                else kept += Aenderung("Angebote gültig", "Ihre ${s.offerValidityDays} Tage bleiben.")
            }
        }
        val customers = paket.customersBy?.invoke(answers) ?: paket.customers
        customers.paymentTerms?.let { t ->
            if (t != s.defaultPaymentTerms) {
                if (s.defaultPaymentTerms == PaymentTerms.DAYS) { s = s.copy(defaultPaymentTerms = t); changes += Aenderung("Zahlungsbedingung", t.label) }
                else kept += Aenderung("Zahlungsbedingung", "Ihre Einstellung „${s.defaultPaymentTerms.label}“ bleibt.")
            }
        }
        customers.paymentTermsDays?.let { d ->
            if (d != s.defaultPaymentTermsDays) {
                if (s.defaultPaymentTermsDays == 14) { s = s.copy(defaultPaymentTermsDays = d); changes += Aenderung("Zahlungsziel", "$d Tage") }
                else kept += Aenderung("Zahlungsziel", "Ihre ${s.defaultPaymentTermsDays} Tage bleiben.")
            }
        }
        return Triple(s, changes, kept)
    }

    suspend fun plan(app: RechnungApp, paket: Branchenpaket, rawAnswers: Antworten): Plan {
        val answers = withDefaults(paket, rawAnswers)
        val s0 = app.settingsRepository.settingsFlow.first()
        val (s, changes, kept) = planSettings(paket, answers, s0)
        val existing = app.database.productDao().getAll().map { it.name.trim().lowercase() }.toSet()
        val items = items(paket, answers).filter { it.name.trim().lowercase() !in existing }
        val unitsNow = app.database.unitDao().getAll().map { it.label }.toSet()
        val tablesNow = app.database.priceMatrixGroupDao().getAll().map { it.name.trim().lowercase() }.toSet()
        val (tablesKept, tables) = paket.priceTables.partition { it.name.trim().lowercase() in tablesNow }
        val keptAll = kept + tablesKept.map { Aenderung("Preistabelle „${it.name}“", "Ihre vorhandene Preistabelle bleibt, wie sie ist.") }
        val units = (paket.units + items.map { it.unit } + tables.map { it.unit }).distinct().filter { it !in unitsNow }
        val waiting = paket.items.filter { it.showIf(answers) && !paket.isCleared(it.needsCheck) }.map { "Artikel „${it.name}“" } +
            paket.texts.filter { it.showIf(answers) && it.needsCheck != null && !paket.isCleared(it.needsCheck) }.map { "Hinweis ${it.id}: " + it.text.take(60) + if (it.text.length > 60) "…" else "" }
        return Plan(paket, answers, s, changes, keptAll, items, units, newTables = tables, waitingForCheck = waiting)
    }

    /** Writes [plan]. Returns the summary stored with the installation. */
    suspend fun apply(app: RechnungApp, plan: Plan, now: Long = System.currentTimeMillis()): String {
        val db = app.database
        // Settings are in DataStore, not in Room – written first; the database part is one transaction.
        app.settingsRepository.save(plan.settings)
        db.withTransaction {
            plan.newUnits.forEach { unit(db, it) }
            plan.newItems.forEach { a ->
                val unit = unit(db, a.unit)
                db.productDao().upsert(Product(name = a.name, unit = unit.label, unitId = unit.id, defaultUnitPriceNet = 0.0, defaultTaxRate = a.taxRate(plan.answers), catalogGroup = a.group))
            }
            plan.newTables.forEach { createTable(db, it, plan.answers) }
        }
        // S3: the user chose the firewood rate explicitly, so the older F14 card („7 % bestätigen?“) must not ask again.
        if (ratesAsked(plan.paket, plan.answers)) app.settingsRepository.markOnce(FirewoodVat.FLAG)
        val summary = buildList {
            plan.changes.forEach { add("${it.title}: ${it.detail.lineSequence().first()}") }
            if (plan.newItems.isNotEmpty()) add("${plan.newItems.size} Artikel ohne Preis angelegt")
            if (plan.newUnits.isNotEmpty()) add("Einheiten: " + plan.newUnits.joinToString())
            plan.newTables.forEach { add("Preistabelle „${it.name}“ mit ${it.entries} Einträgen ohne Preis") }
            if (plan.waitingForCheck.isNotEmpty()) add("${plan.waitingForCheck.size} Inhalte warten auf die fachliche Prüfung")
        }.joinToString("\n").ifEmpty { "Keine Änderungen nötig" }
        db.paketInstallationDao().insert(PaketInstallation(packageId = plan.paket.id, packageVersion = plan.paket.version,
            rechtsstand = plan.paket.rechtsstand ?: "", answers = encodeAnswers(plan.answers), summary = summary, appliedAt = now))
        ExportLog.record(app, "Branchenpaket übernommen", "${plan.paket.name} ${plan.paket.version}: " + summary.replace("\n", "; "))
        return summary
    }

    /**
     * Practice customers of the package (TEST prefix – „Übungsdaten löschen“ removes them). Sprint 2 adds the practice
     * cases (offers, invoices). Returns how many were added; existing ones with the same name are left alone.
     */
    /** What [loadPractice] added. */
    data class Uebung(val customers: Int, val invoices: Int, val offers: Int)

    /**
     * Practice data of a package: its TEST customers (added once, by name) and its practice cases as drafts without a
     * number. A practice case is only written for a customer that has no invoice or offer yet, so pressing the button
     * twice adds nothing. All or nothing: customers without their cases would look like finished practice data.
     * Only before the first real invoice (the screen checks [PracticeData.ECHTSTART_FLAG]).
     */
    suspend fun loadPractice(app: RechnungApp, paket: Branchenpaket, answers: Antworten = emptyMap()): Uebung {
        val db = app.database
        val settings = app.settingsRepository.settingsFlow.first()
        return db.withTransaction {
            var customers = 0
            val drafts = mutableListOf<Pair<Long, UebungsBeleg>>()
            val byName = db.customerDao().getAll().associateBy { it.name.trim().lowercase() }
            for (k in paket.practice.customers) {
                require(k.name.startsWith("TEST")) { "Practice customers must start with TEST: ${k.name}" }
                if (k.name.lowercase() in byName) continue
                db.customerDao().upsert(Customer(customerNumber = CustomerNumbers.nextFree(db), name = k.name, street = k.street, houseNumber = k.houseNumber,
                    postalCode = k.postalCode, city = k.city,
                    taxStatus = if (k.business) CustomerTaxStatus.DOMESTIC_BUSINESS else CustomerTaxStatus.DOMESTIC_PRIVATE))
                customers++
            }
            val now = db.customerDao().getAll().associateBy { it.name.trim().lowercase() }
            for (d in paket.practice.documents.filter { it.showIf(answers) }) {
                val c = now[d.customer.trim().lowercase()] ?: continue
                require(c.name.startsWith("TEST")) { "Practice documents only for TEST customers: ${c.name}" }
                if (db.invoiceDao().countForCustomer(c.id) > 0 || db.offerDao().getAll().any { it.customerId == c.id }) continue
                drafts += c.id to d
            }
            // Saved through the repositories, like a draft typed in the editor.
            val products = db.productDao().getAll().associateBy { it.name.trim().lowercase() }
            var invoices = 0
            var offers = 0
            for ((customerId, d) in drafts) {
                val customer = db.customerDao().getById(customerId) ?: continue
                val lines = d.lines.filter { it.showIf(answers) }.mapIndexed { i, l ->
                    val p = products[l.product.trim().lowercase()]
                    Triple(i, l, p)
                }
                when (d.kind) {
                    UebungsBeleg.Art.RECHNUNG -> {
                        // Same fallback as SampleData: the default Vordruck, else the first one; without any, no practice invoice.
                        val templateId = (db.invoiceTemplateDao().getDefault() ?: db.invoiceTemplateDao().observeAll().first().firstOrNull())?.id ?: continue
                        app.invoiceRepository.saveDraft(
                            Invoice(customerId = customerId, templateId = templateId, performanceDate = java.time.LocalDate.now(),
                                paymentTermsDays = settings.defaultPaymentTermsDays, paymentTerms = settings.defaultPaymentTerms,
                                taxRelevant = customer.taxRelevant),
                            lines.map { (i, l, p) ->
                                InvoiceLineItem(invoiceId = 0, position = i, description = l.text, quantity = l.quantity, unit = l.unit,
                                    unitPriceNet = l.price, taxRateType = p?.defaultTaxRate ?: l.fallbackRate(answers), sourceProductId = p?.id)
                            })
                        invoices++
                    }
                    UebungsBeleg.Art.ANGEBOT -> {
                        app.offerRepository.saveDraft(
                            Offer(customerId = customerId, validUntil = java.time.LocalDate.now().plusDays(settings.offerValidityDays.toLong()),
                                introText = settings.offerIntroText, closingText = settings.offerClosingText),
                            lines.map { (i, l, p) ->
                                OfferLineItem(offerId = 0, position = i, description = l.text, quantity = l.quantity, unit = l.unit,
                                    unitPriceNet = l.price, taxRateType = p?.defaultTaxRate ?: l.fallbackRate(answers), sourceProductId = p?.id)
                            })
                        offers++
                    }
                }
            }
            Uebung(customers, invoices, offers)
        }
    }

    /** True when the user picked VAT rates in this setup (not the case for Kleinunternehmer, who are not asked). */
    fun ratesAsked(paket: Branchenpaket, answers: Antworten): Boolean =
        (paket.items.mapNotNull { it.taxFrom } + paket.priceTables.mapNotNull { it.taxFrom }).any { answers[it] != null }

    /** Existing unit, or a new one of the right kind (resolveOrCreate alone would make every new unit a count). */
    private suspend fun unit(db: de.chc.rechnung.data.AppDatabase, label: String): UnitEntity {
        db.unitDao().findByLabel(label)?.let { return it }
        val type = when (label) {
            "Festmeter", "Raummeter", "Schüttraummeter", "Ster", "m³", "l" -> UnitType.VOLUME
            "t", "kg" -> UnitType.WEIGHT
            "Stunde", "Tag", "Monat" -> UnitType.TIME
            "m", "km" -> UnitType.LENGTH
            "m²" -> UnitType.AREA
            "pauschal" -> UnitType.FLAT
            else -> UnitType.COUNT
        }
        val sort = db.unitDao().nextSortOrder(type)
        val id = db.unitDao().upsert(UnitEntity(label = label, type = type, isCustom = true, sortOrder = sort))
        return UnitEntity(id = id, label = label, type = type, isCustom = true, sortOrder = sort)
    }

    /** Categories (reused by name, missing options added), the price-table group, then one entry per combination. */
    private suspend fun createTable(db: de.chc.rechnung.data.AppDatabase, t: PaketPreistabelle, answers: Antworten) {
        val categoryIds = t.axes.map { (name, options) ->
            val existing = db.attributeCategoryDao().getAll().firstOrNull { it.name.trim().equals(name, ignoreCase = true) }
            val id = existing?.id ?: db.attributeCategoryDao().upsert(AttributeCategory(name = name, valueType = CategoryValueType.SINGLE_SELECT, sortOrder = db.attributeCategoryDao().nextSortOrder()))
            val have = db.attributeOptionDao().getForCategory(id).map { it.label.trim().lowercase() }.toSet()
            options.filter { it.lowercase() !in have }.forEach { o ->
                db.attributeOptionDao().upsert(AttributeOption(categoryId = id, label = o, sortOrder = db.attributeOptionDao().nextSortOrder(id)))
            }
            id
        }
        val unit = unit(db, t.unit)
        val group = PriceMatrixGroup(name = t.name, unitId = unit.id, defaultTaxRate = t.taxRate(answers),
            axis0CategoryId = categoryIds[0], axis1CategoryId = categoryIds.getOrNull(1), axis2CategoryId = categoryIds.getOrNull(2),
            sortOrder = db.priceMatrixGroupDao().nextSortOrder())
        PriceMatrix.sync(db, group.copy(id = db.priceMatrixGroupDao().upsert(group)))
    }

    fun encodeAnswers(a: Antworten): String = a.entries.sortedBy { it.key }.joinToString("\n") { "${it.key}=${it.value}" }

    fun decodeAnswers(s: String): Antworten = s.lineSequence().mapNotNull { l -> l.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] } }.toMap()

    /** The package the business uses now (newest installation), or null if none was chosen yet. */
    suspend fun currentPackage(app: RechnungApp): Branchenpaket? = PaketKatalog.byId(app.database.paketInstallationDao().current()?.packageId)
}
