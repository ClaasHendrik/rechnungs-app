package de.chc.rechnung.pakete

import androidx.room.withTransaction
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.BusinessSettings
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.CustomerTaxStatus
import de.chc.rechnung.data.Product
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
        paket.customers.paymentTermsDays?.let { d ->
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
        val units = (paket.units + items.map { it.unit }).distinct().filter { it !in unitsNow }
        val waiting = paket.items.filter { it.showIf(answers) && !paket.isCleared(it.needsCheck) }.map { "Artikel „${it.name}“" } +
            paket.texts.filter { it.showIf(answers) && it.needsCheck != null && !paket.isCleared(it.needsCheck) }.map { "Hinweis ${it.id}: " + it.text.take(60) + if (it.text.length > 60) "…" else "" }
        return Plan(paket, answers, s, changes, kept, items, units, waiting)
    }

    /** Writes [plan]. Returns the summary stored with the installation. */
    suspend fun apply(app: RechnungApp, plan: Plan, now: Long = System.currentTimeMillis()): String {
        val db = app.database
        // Settings are in DataStore, not in Room – written first; the database part is one transaction.
        app.settingsRepository.save(plan.settings)
        db.withTransaction {
            plan.newUnits.forEach { db.unitDao().resolveOrCreate(it) }
            plan.newItems.forEach { a ->
                val unit = db.unitDao().resolveOrCreate(a.unit)
                db.productDao().upsert(Product(name = a.name, unit = unit.label, unitId = unit.id, defaultUnitPriceNet = 0.0, defaultTaxRate = a.taxRate, catalogGroup = a.group))
            }
        }
        val summary = buildList {
            plan.changes.forEach { add("${it.title}: ${it.detail.lineSequence().first()}") }
            if (plan.newItems.isNotEmpty()) add("${plan.newItems.size} Artikel ohne Preis angelegt")
            if (plan.newUnits.isNotEmpty()) add("Einheiten: " + plan.newUnits.joinToString())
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
    suspend fun loadPracticeCustomers(app: RechnungApp, paket: Branchenpaket): Int {
        val db = app.database
        var added = 0
        db.withTransaction {
            val names = db.customerDao().getAll().map { it.name.trim().lowercase() }.toSet()
            for (k in paket.practice.customers) {
                require(k.name.startsWith("TEST")) { "Practice customers must start with TEST: ${k.name}" }
                if (k.name.lowercase() in names) continue
                db.customerDao().upsert(Customer(customerNumber = CustomerNumbers.nextFree(db), name = k.name, street = k.street, houseNumber = k.houseNumber,
                    postalCode = k.postalCode, city = k.city,
                    taxStatus = if (k.business) CustomerTaxStatus.DOMESTIC_BUSINESS else CustomerTaxStatus.DOMESTIC_PRIVATE))
                added++
            }
        }
        return added
    }

    fun encodeAnswers(a: Antworten): String = a.entries.sortedBy { it.key }.joinToString("\n") { "${it.key}=${it.value}" }

    fun decodeAnswers(s: String): Antworten = s.lineSequence().mapNotNull { l -> l.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] } }.toMap()

    /** The package the business uses now (newest installation), or null if none was chosen yet. */
    suspend fun currentPackage(app: RechnungApp): Branchenpaket? = PaketKatalog.byId(app.database.paketInstallationDao().current()?.packageId)
}
