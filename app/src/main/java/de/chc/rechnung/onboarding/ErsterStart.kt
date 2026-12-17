package de.chc.rechnung.onboarding

import de.chc.rechnung.RechnungApp
import de.chc.rechnung.domain.PracticeData
import de.chc.rechnung.domain.backup.BackupConfig
import de.chc.rechnung.pakete.PaketInstaller
import de.chc.rechnung.pakete.PaketKatalog
import kotlinx.coroutines.flow.first

/**
 * Stream D, decision S4: setup part 1 (industry package) → walkthrough → training → setup part 2. Every step can be
 * skipped; walkthrough, training and setup stay reachable on the page „Erste Schritte“.
 *
 * Only a fresh install sees the full-screen part: an app that already holds data (business name, customers,
 * invoices or an applied package) is marked as started, so updates and testers' devices are never interrupted.
 */
object ErsterStart {
    /**
     * Own small SharedPreferences file (not the shared settings store): two device-local flags of this flow. After a
     * restore onto a new device the data check in [shouldRun] marks the app as started again.
     */
    private const val PREFS = "erster_start"
    /** Set once the full-screen part ended (finished or skipped); never cleared. */
    const val FLAG = "erststart_v1"
    /** Set by „Fertig – Kontor ist eingerichtet“. */
    const val EINGERICHTET_FLAG = "erststart_eingerichtet_v1"

    private fun prefs(app: RechnungApp) = app.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
    fun isMarked(app: RechnungApp, flag: String) = prefs(app).getBoolean(flag, false)
    fun mark(app: RechnungApp, flag: String) = prefs(app).edit().putBoolean(flag, true).apply()

    /** True when the full-screen first start should run now. Marks existing installs as started (once). */
    suspend fun shouldRun(app: RechnungApp): Boolean {
        if (isMarked(app, FLAG)) return false
        val db = app.database
        val hasData = app.settingsRepository.settingsFlow.first().businessName.isNotBlank() ||
            db.customerDao().getAll().isNotEmpty() || db.invoiceDao().getAll().isNotEmpty() ||
            db.paketInstallationDao().current() != null
        if (hasData) { mark(app, FLAG); return false }
        return true
    }

    fun finish(app: RechnungApp) = mark(app, FLAG)

    /** Walkthrough wording of the current package (or the general one). */
    suspend fun rundgang(app: RechnungApp): List<ErsterStartTexte.Punkt> =
        ErsterStartTexte.rundgang(PaketInstaller.currentPackage(app)?.walkthrough.orEmpty())

    // --- Training ----------------------------------------------------------------------------------------------------
    data class Training(val blocked: Boolean, val hasPracticeData: Boolean, val done: Set<String>)

    suspend fun training(app: RechnungApp): Training {
        val db = app.database
        val blocked = app.settingsRepository.isMarked(PracticeData.ECHTSTART_FLAG)
        val testIds = db.customerDao().getAll().filter { PracticeData.isTestCustomer(it.name) }.map { it.id }.toSet()
        val invoices = db.invoiceDao().getAll().filter { it.customerId in testIds && !it.isImported }
        val offers = db.offerDao().getAll().filter { it.customerId in testIds }
        val done = buildSet {
            if (offers.any { it.invoiceId != null }) add("angebot")
            val issued = invoices.filter { it.invoiceNumber != null }
            if (issued.isNotEmpty()) add("abschliessen")
            if (issued.any { db.paymentDao().getForInvoice(it.id).isNotEmpty() }) add("zahlung")
        }
        return Training(blocked, invoices.isNotEmpty() || offers.isNotEmpty(), done)
    }

    /** Practice data of the current package with its stored answers; the neutral package if none was applied. */
    suspend fun createPracticeData(app: RechnungApp): PaketInstaller.Uebung {
        val row = app.database.paketInstallationDao().current()
        val paket = PaketKatalog.byId(row?.packageId) ?: PaketKatalog.NEUTRAL
        return PaketInstaller.loadPractice(app, paket, row?.let { PaketInstaller.decodeAnswers(it.answers) }.orEmpty())
    }

    // --- Setup part 2 ------------------------------------------------------------------------------------------------
    data class Einrichtung(val firmaFehlt: List<String>, val sicherung: Boolean, val uebungsdaten: Int, val echtstart: Boolean, val fertig: Boolean) {
        val firma get() = firmaFehlt.isEmpty()
    }

    suspend fun einrichtung(app: RechnungApp): Einrichtung {
        val s = app.settingsRepository.settingsFlow.first()
        val missing = buildList {
            if (s.businessName.isBlank()) add("Name")
            if (s.street.isBlank() || s.postalCode.isBlank() || s.city.isBlank()) add("Anschrift")
            if (s.taxNumber.isBlank() && s.vatId.isBlank()) add("Steuernummer oder USt-IdNr.")
        }
        val p = PracticeData.preview(app)
        val echt = app.settingsRepository.isMarked(PracticeData.ECHTSTART_FLAG)
        return Einrichtung(
            firmaFehlt = missing,
            sicherung = BackupConfig(app).targetUri != null,
            uebungsdaten = if (echt) 0 else p.invoices + p.offers + p.testCustomers + p.testProducts,
            echtstart = echt,
            fertig = isMarked(app, EINGERICHTET_FLAG)
        )
    }
}
