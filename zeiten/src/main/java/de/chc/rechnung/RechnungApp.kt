package de.chc.rechnung

import android.app.Application
import de.chc.rechnung.data.AppDatabase
import de.chc.zeiten.KontorDraftInvoice
import de.chc.zeiten.ZeitenSettings

/**
 * The Zeiten app's application object. It keeps the name of Kontor's app object because the shared Zeiten code and UI
 * kit (copied from :app at build time) reach database, settings and invoicing through `RechnungApp`.
 */
class RechnungApp : Application(), de.chc.rechnung.ui.theme.UiChoiceSource {
    override fun onCreate() {
        super.onCreate()
        // A small file that can't be read is set aside before anything opens it (773).
        de.chc.rechnung.ui.components.DamagedFiles.setAside(this)
    }

    /** 761: the look settings for the shared theme in :ui-kit. */
    override fun uiChoice(key: String, default: String) = settingsRepository.uiChoice(key, default)

    /** M #41 (Claas 19.12.): Zeiten's data lives in Kontor's database; every project/time-entry call goes to Kontor. */
    val database: AppDatabase by lazy { AppDatabase.create(this) }
    /** The app's old own database – only read for „Daten an Kontor zurückgeben“ and then emptied. */
    val localDatabase: de.chc.rechnung.data.ZeitenLocalDatabase by lazy { de.chc.rechnung.data.ZeitenLocalDatabase.create(this) }
    val settingsRepository: ZeitenSettings by lazy { ZeitenSettings(this) }
    /** Invoices are Kontor's: a draft is asked for over the Verbund (kontor.invoice.draftFromProject). */
    val draftInvoiceFromProject: de.chc.rechnung.zeiten.DraftInvoiceFromProject get() = KontorDraftInvoice(this)
}

/** In this app the module is the app: always on. */
object Modules {
    @Volatile var zeiten: Boolean = true
}
