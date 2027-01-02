package de.chc.belege

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.belegeStore by de.chc.rechnung.data.checkedPreferences("belege_settings",
    de.chc.rechnung.ui.components.DamagedFiles.APP_SETTINGS_RESTORED, de.chc.rechnung.ui.components.DamagedFiles.APP_SETTINGS_LOST)

/**
 * The few settings the shared code asks the app for (same member names as Kontor's SettingsRepository):
 * look (style, dark mode, font) and the Kleinunternehmer flag. The flag is copied from Kontor (`business.taxStatus`)
 * whenever the app comes to the front with Kontor connected; the look (style, dark mode, font) likewise (`ui.look`, M #37); without Kontor the defaults.
 */
class BelegeSettings(private val context: Context) {
    data class Values(val isKleinunternehmer: Boolean)

    private val kleinKey = booleanPreferencesKey("kleinunternehmer")

    val settingsFlow: Flow<Values> = context.belegeStore.data.map { Values(isKleinunternehmer = it[kleinKey] ?: false) }

    suspend fun setKleinunternehmer(value: Boolean) { context.belegeStore.edit { it[kleinKey] = value } }

    fun uiChoice(key: String, default: String): Flow<String> = context.belegeStore.data.map { it[stringPreferencesKey("ui_" + key)] ?: default }

    suspend fun setUiChoice(key: String, value: String) { context.belegeStore.edit { it[stringPreferencesKey("ui_" + key)] = value } }
}
