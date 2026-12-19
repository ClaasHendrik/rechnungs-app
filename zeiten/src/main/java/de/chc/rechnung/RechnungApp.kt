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
    /** 761: the look settings for the shared theme in :ui-kit. */
    override fun uiChoice(key: String, default: String) = settingsRepository.uiChoice(key, default)

    val database: AppDatabase by lazy { AppDatabase.create(this) }
    val settingsRepository: ZeitenSettings by lazy { ZeitenSettings(this) }
    /** Invoices are Kontor's: a draft is asked for over the Verbund (kontor.invoice.draftFromProject). */
    val draftInvoiceFromProject: de.chc.rechnung.zeiten.DraftInvoiceFromProject get() = KontorDraftInvoice(this)
}

/** In this app the module is the app: always on. */
object Modules {
    @Volatile var zeiten: Boolean = true
}
