package de.chc.rechnung

import android.app.Application
import de.chc.belege.BelegeDatabase
import de.chc.belege.BelegeSettings

/**
 * The Belege app's application object. It keeps the name of Kontor's app object because the shared Belege code and UI
 * kit (copied from :app at build time) reach the database and settings through `RechnungApp`; here it only holds
 * the module's own database and settings.
 */
class RechnungApp : Application(), de.chc.rechnung.ui.theme.UiChoiceSource {
    override fun onCreate() {
        super.onCreate()
        // A small file that can't be read is set aside before anything opens it (773).
        de.chc.rechnung.ui.components.DamagedFiles.setAside(this)
    }

    /** 761: the look settings for the shared theme in :ui-kit. */
    override fun uiChoice(key: String, default: String) = settingsRepository.uiChoice(key, default)

    /** 763: Belege's data lives in Kontor's database (Claas 19.12.); every DAO call goes to Kontor. */
    val database: de.chc.belege.RemoteBelegeData by lazy { de.chc.belege.RemoteBelegeData(this) }
    /** The app's old own database – only read for „Daten an Kontor zurückgeben“ and then emptied. */
    val localDatabase: BelegeDatabase by lazy { BelegeDatabase.create(this) }
    val settingsRepository: BelegeSettings by lazy { BelegeSettings(this) }
}
