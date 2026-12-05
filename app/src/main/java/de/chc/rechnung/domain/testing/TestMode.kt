package de.chc.rechnung.domain.testing

import de.chc.rechnung.data.BusinessSettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

/**
 * Test mode (0.9.5, Claas 05.12.2026): until the closed test, testers may switch how strictly the app checks
 * input and how it presents problems, so we can learn which warnings people notice, accept or override –
 * the basis for "natural, supportive" safeguards in the final version. Off by default (and for Steven);
 * switched on in Optionen → App → "Testbereich" at the very bottom, which is removed for the release.
 *
 * Legal rules for issuing an invoice (§ 14 UStG) are never relaxed by this.
 */
object TestMode {

    /** How problems in a form are presented. */
    enum class Style(val label: String, val explanation: String) {
        LEISE("Leise", "Hinweis direkt unter dem Feld, beim Speichern eine kurze Zeile."),
        BEIM_SPEICHERN("Beim Speichern", "Beim Tippen keine Hinweise; beim Speichern ein Fenster mit allem, was fehlt."),
        BEGLEITEND("Begleitend", "Oben eine freundliche Checkliste, die sich beim Ausfüllen abhakt – nie rot.")
    }

    /** How strictly format and completeness checks hold the user back. */
    enum class Strictness(val label: String, val explanation: String) {
        STRENG("Streng", "Wie heute: Speichern erst, wenn alles passt."),
        HINWEIS("Hinweis", "Formfehler und fehlende Angaben lassen sich mit „Trotzdem speichern“ übergehen."),
        FREI("Frei", "Speichert sofort; Hinweise erscheinen erst danach.")
    }

    data class Config(val enabled: Boolean, val style: Style, val strictness: Strictness, val freeAddress: Boolean) {
        /** What the app does with the test area switched off: today's behaviour. */
        val effectiveStyle: Style get() = if (enabled) style else Style.LEISE
        val effectiveStrictness: Strictness get() = if (enabled) strictness else Strictness.STRENG
        val freeAddressOffered: Boolean get() = enabled && freeAddress
    }

    val OFF = Config(false, Style.LEISE, Strictness.STRENG, false)

    private const val K_ENABLED = "test_enabled"
    private const val K_STYLE = "test_style"
    private const val K_STRICT = "test_strictness"
    private const val K_FREE_ADDRESS = "test_free_address"

    fun flow(repo: BusinessSettingsRepository): Flow<Config> = combine(
        repo.uiChoice(K_ENABLED, "0"), repo.uiChoice(K_STYLE, Style.LEISE.name),
        repo.uiChoice(K_STRICT, Strictness.STRENG.name), repo.uiChoice(K_FREE_ADDRESS, "0")
    ) { e, st, sr, fa ->
        Config(
            enabled = e == "1",
            style = Style.entries.firstOrNull { it.name == st } ?: Style.LEISE,
            strictness = Strictness.entries.firstOrNull { it.name == sr } ?: Strictness.STRENG,
            freeAddress = fa == "1"
        )
    }

    suspend fun current(repo: BusinessSettingsRepository): Config = flow(repo).first()

    suspend fun save(repo: BusinessSettingsRepository, c: Config) {
        repo.setUiChoice(K_ENABLED, if (c.enabled) "1" else "0")
        repo.setUiChoice(K_STYLE, c.style.name)
        repo.setUiChoice(K_STRICT, c.strictness.name)
        repo.setUiChoice(K_FREE_ADDRESS, if (c.freeAddress) "1" else "0")
    }
}
