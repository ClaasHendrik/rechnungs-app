package de.chc.rechnung

import kotlinx.coroutines.flow.first
import android.app.Application
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.BusinessSettingsRepository
import de.chc.rechnung.domain.InvoiceFromOfferCreator
import de.chc.rechnung.domain.InvoiceFromOrderCreator
import de.chc.rechnung.domain.InvoiceRepository
import de.chc.rechnung.domain.OfferRepository
import de.chc.rechnung.domain.OrderRepository
import java.io.File

/**
 * Simple hand-rolled dependency container (no Hilt/Dagger) — the object
 * graph here is tiny (one database, one settings store, one derived
 * repository) so a DI framework would add more ceremony than it saves.
 * ViewModels read what they need from `(application as RechnungApp)`.
 */
class RechnungApp : Application(), de.chc.rechnung.ui.theme.UiChoiceSource {
    /** 761: the look settings for the shared theme in :ui-kit. */
    override fun uiChoice(key: String, default: String) = settingsRepository.uiChoice(key, default)


    override fun onCreate() {
        super.onCreate()
        // Before anything reads the app's files: an interrupted restore gets its old files back.
        de.chc.rechnung.domain.backup.BackupService.clearStaging(this)
        // A small file that can't be read is set aside before anything opens it (773).
        de.chc.rechnung.ui.components.DamagedFiles.setAside(this)
        // Zeiten as its own app (S, Z #39): after the move Kontor reads projects and hours live from it.
        de.chc.rechnung.zeiten.ZeitenSource.live = de.chc.rechnung.verbund.ZeitenLiveReads::forApp
        // 724: keep the stack trace of an uncaught crash for the share dialog on the next start.
        CrashReport.install(this)
        // Module data in Kontor's DB (Claas 19.12.): tell the module apps when their tables change.
        de.chc.rechnung.verbund.ModuleChanges.install(this, database)
        // L2 (pre-launch audit): shared exports (backup copies, Steuerberater-Export, vCards)
        // sit in the cache dir only long enough for the share sheet to read them (see
        // ShareHelper.cacheFile) - clear any left over from a previous run (e.g. the app was
        // killed before the share completed) on every cold start instead of letting them
        // accumulate indefinitely with customer data inside.
        runCatching { File(cacheDir, "exports").deleteRecursively() }
    }

    /** Not cached here: a backup restore closes and replaces the database (see AppDatabase.closeAndReset). */
    val database: AppDatabase get() = AppDatabase.getInstance(this)
    val settingsRepository: BusinessSettingsRepository by lazy { BusinessSettingsRepository(this) }
    val invoiceRepository: InvoiceRepository get() = InvoiceRepository(
        database, settingsRepository,
        onFinalized = { de.chc.rechnung.domain.backup.BackupScheduler.afterInvoiceFinalized(this) },
        onIssued = { id -> de.chc.rechnung.domain.IssuedArchive.ensure(this, id) },
        log = { action, detail -> de.chc.rechnung.domain.ExportLog.record(this, action, detail) },
        onCancelled = { id -> de.chc.rechnung.zeiten.Zeiten.releaseCancelledInvoice(this, id) }
    )
    val orderRepository: OrderRepository get() = OrderRepository(database, InvoiceFromOrderCreator(invoiceRepository), de.chc.rechnung.domain.InvoiceDraftDiscarder(invoiceRepository, database),
        de.chc.rechnung.zeiten.OrderProjectMove(database) { de.chc.rechnung.verbund.ZeitenMoved.movedAt(this) > 0L },
        mayNumber = { settingsRepository.settingsFlow.first().requireConfirmed() })
    val offerRepository: OfferRepository get() = OfferRepository(database, settingsRepository, InvoiceFromOfferCreator(invoiceRepository),
        de.chc.rechnung.domain.OrderFromOfferCreator(orderRepository, database),
        de.chc.rechnung.zeiten.OfferProjectToOrderLink(database) { de.chc.rechnung.verbund.ZeitenMoved.movedAt(this) > 0L })
    /** 736: module "Zeiten & Projekte" – billing hours goes through this interface, owned by the module. */
    val draftInvoiceFromProject: de.chc.rechnung.zeiten.DraftInvoiceFromProject get() = de.chc.rechnung.domain.InvoiceFromProjectCreator(invoiceRepository, database)
}
