package de.chc.rechnung.ui.theme

import kotlinx.coroutines.flow.Flow

/**
 * 761 (:ui-kit): where [RechnungTheme] reads the user's look settings (font, style, dark mode). Each app's
 * Application class implements it with its own settings store, so the shared theme needs no app class.
 */
interface UiChoiceSource {
    fun uiChoice(key: String, default: String): Flow<String>
}
