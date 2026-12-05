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

    /** How "Speichern" looks while the record is incomplete (Claas 05.12.2026: soft for now, locked kept for later). */
    enum class ButtonMode(val label: String, val explanation: String) {
        SANFT("Wirkt inaktiv", "Knopf sieht grau aus, reagiert aber: ein Tipp springt zur ersten fehlenden Angabe."),
        GESPERRT("Ganz gesperrt", "Knopf ist grau und reagiert nicht, bis alles ausgefüllt ist."),
        AKTIV("Immer aktiv", "Knopf sieht immer normal aus; Hinweise erst nach dem Antippen.")
    }

    data class Config(
        val enabled: Boolean, val style: Style, val strictness: Strictness, val freeAddress: Boolean,
        /** "Noch offen: …" line under "Speichern". */
        val counter: Boolean = true,
        val button: ButtonMode = ButtonMode.SANFT
    ) {
        /** What the app does with the test area switched off (default for everyone, Steven included). */
        val effectiveStyle: Style get() = if (enabled) style else Style.LEISE
        val effectiveStrictness: Strictness get() = if (enabled) strictness else Strictness.STRENG
        val freeAddressOffered: Boolean get() = enabled && freeAddress
        val effectiveCounter: Boolean get() = if (enabled) counter else true
        val effectiveButton: ButtonMode get() = if (enabled) button else ButtonMode.SANFT
    }

    val OFF = Config(false, Style.LEISE, Strictness.STRENG, false)

    private const val K_ENABLED = "test_enabled"
    private const val K_STYLE = "test_style"
    private const val K_STRICT = "test_strictness"
    private const val K_FREE_ADDRESS = "test_free_address"
    private const val K_COUNTER = "test_counter"
    private const val K_BUTTON = "test_button"

    fun flow(repo: BusinessSettingsRepository): Flow<Config> = combine(
        combine(repo.uiChoice(K_ENABLED, "0"), repo.uiChoice(K_STYLE, Style.LEISE.name), repo.uiChoice(K_STRICT, Strictness.STRENG.name)) { a, b, c -> Triple(a, b, c) },
        combine(repo.uiChoice(K_FREE_ADDRESS, "0"), repo.uiChoice(K_COUNTER, "1"), repo.uiChoice(K_BUTTON, ButtonMode.SANFT.name)) { a, b, c -> Triple(a, b, c) }
    ) { (e, st, sr), (fa, co, bu) ->
        Config(
            enabled = e == "1",
            style = Style.entries.firstOrNull { it.name == st } ?: Style.LEISE,
            strictness = Strictness.entries.firstOrNull { it.name == sr } ?: Strictness.STRENG,
            freeAddress = fa == "1",
            counter = co == "1",
            button = ButtonMode.entries.firstOrNull { it.name == bu } ?: ButtonMode.SANFT
        )
    }

    suspend fun current(repo: BusinessSettingsRepository): Config = flow(repo).first()

    suspend fun save(repo: BusinessSettingsRepository, c: Config) {
        repo.setUiChoice(K_ENABLED, if (c.enabled) "1" else "0")
        repo.setUiChoice(K_STYLE, c.style.name)
        repo.setUiChoice(K_STRICT, c.strictness.name)
        repo.setUiChoice(K_FREE_ADDRESS, if (c.freeAddress) "1" else "0")
        repo.setUiChoice(K_COUNTER, if (c.counter) "1" else "0")
        repo.setUiChoice(K_BUTTON, c.button.name)
    }
}
