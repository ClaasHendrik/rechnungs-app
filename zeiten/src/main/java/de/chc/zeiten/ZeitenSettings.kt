package de.chc.zeiten

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.zeitenStore by preferencesDataStore(name = "zeiten_settings")

/**
 * The few settings the shared code asks the app for (same member names as Kontor's SettingsRepository): look
 * (style, dark mode, font) and the Kleinunternehmer flag, copied from Kontor whenever the app comes to the front.
 */
class ZeitenSettings(private val context: Context) {
    data class Values(val isKleinunternehmer: Boolean)

    private val kleinKey = booleanPreferencesKey("kleinunternehmer")

    val settingsFlow: Flow<Values> = context.zeitenStore.data.map { Values(isKleinunternehmer = it[kleinKey] ?: false) }

    suspend fun setKleinunternehmer(value: Boolean) { context.zeitenStore.edit { it[kleinKey] = value } }

    fun uiChoice(key: String, default: String): Flow<String> = context.zeitenStore.data.map { it[stringPreferencesKey("ui_" + key)] ?: default }

    suspend fun setUiChoice(key: String, value: String) { context.zeitenStore.edit { it[stringPreferencesKey("ui_" + key)] = value } }
}
