package de.chc.belege

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.belegeStore by preferencesDataStore(name = "belege_settings")

/**
 * The few settings the shared code asks the app for (same member names as Kontor's SettingsRepository):
 * look (style, dark mode, font) and the Kleinunternehmer flag. The flag is copied from Kontor (`business.taxStatus`)
 * whenever the app comes to the front with Kontor connected; the look is still the app's own (no Verbund method yet).
 */
class BelegeSettings(private val context: Context) {
    data class Values(val isKleinunternehmer: Boolean)

    private val kleinKey = booleanPreferencesKey("kleinunternehmer")

    val settingsFlow: Flow<Values> = context.belegeStore.data.map { Values(isKleinunternehmer = it[kleinKey] ?: false) }

    suspend fun setKleinunternehmer(value: Boolean) { context.belegeStore.edit { it[kleinKey] = value } }

    fun uiChoice(key: String, default: String): Flow<String> = context.belegeStore.data.map { it[stringPreferencesKey("ui_" + key)] ?: default }

    suspend fun setUiChoice(key: String, value: String) { context.belegeStore.edit { it[stringPreferencesKey("ui_" + key)] = value } }
}
