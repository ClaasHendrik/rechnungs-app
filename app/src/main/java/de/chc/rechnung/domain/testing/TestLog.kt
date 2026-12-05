package de.chc.rechnung.domain.testing

import android.content.Context
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Test log (0.9.5): what the testers saw and what they did with it – the raw material for designing the final
 * safeguards. Written only while test mode is on. Field names and check names only, **never the entered
 * values** (privacy; testers may use real data by mistake).
 *
 * One CSV line per event: time;screen;field;check;outcome;style;strictness. Outcome is one of [Outcome];
 * OVERRIDDEN ("Trotzdem") is the one that matters most and is flagged ⚑ in the app.
 * Lives next to the export log in `filesDir/protokoll/`, so a backup restore never replaces it.
 */
object TestLog {
    const val FILE = "test-protokoll.csv"
    const val HEADER = "Zeit;Bildschirm;Feld;Prüfung;Ergebnis;Darstellung;Strenge"
    private val ts = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    private val lock = Any()

    enum class Outcome(val label: String) {
        /** Save was attempted while this check failed; saving was held back. */
        BLOCKED("aufgehalten"),
        /** The user saved anyway ("Trotzdem"). */
        OVERRIDDEN("⚑ trotzdem gespeichert"),
        /** Saved directly although the check failed (strictness "Frei"); hint shown afterwards. */
        SAVED_WITH_WARNING("gespeichert mit Hinweis"),
        /** The check failed at an earlier attempt and passed when the user finally saved. */
        CORRECTED("korrigiert"),
        /** The user chose "Ergänzen" in the dialog (style "Beim Speichern"). */
        WENT_BACK("zurück zum Ergänzen"),
        /** The form was left without saving after a check had failed. */
        ABANDONED("ohne Speichern verlassen"),
        /** Saved as a draft ("Als Entwurf speichern") while this check was still open. */
        DRAFT_SAVED("als Entwurf gespeichert"),
        /** "Keine Hausnummer" (or a similar explicit option) was used. */
        EXPLICIT_NONE("bewusst „gibt es nicht“"),
        /** Free-text address experiment: the text could / could not be split into street, PLZ, city. */
        FREE_ADDRESS_OK("freie Adresse erkannt"),
        FREE_ADDRESS_FAILED("freie Adresse nicht erkannt")
    }

    data class Entry(val time: String, val screen: String, val field: String, val check: String, val outcome: String, val style: String, val strictness: String) {
        val isOverride: Boolean get() = outcome == Outcome.OVERRIDDEN.name
    }

    fun file(context: Context): File = File(File(context.filesDir, de.chc.rechnung.domain.ExportLog.DIR).apply { mkdirs() }, FILE)

    private fun clean(s: String) = s.replace(';', ',').replace('\n', ' ').replace('\r', ' ')

    /** Appends one line. Never throws. */
    fun record(context: Context, config: TestMode.Config, screen: String, field: String, check: String, outcome: Outcome, now: LocalDateTime = LocalDateTime.now()) {
        if (!config.enabled) return
        runCatching {
            synchronized(lock) {
                val f = file(context)
                if (!f.exists() || f.length() == 0L) f.writeText(HEADER + "\n", Charsets.UTF_8)
                f.appendText(
                    listOf(now.format(ts), screen, field, check, outcome.name, config.style.name, config.strictness.name)
                        .joinToString(";") { clean(it) } + "\n",
                    Charsets.UTF_8
                )
            }
        }
    }

    fun entries(context: Context): List<Entry> =
        file(context).takeIf { it.exists() }?.readLines(Charsets.UTF_8)?.drop(1)?.filter { it.isNotBlank() }
            ?.mapNotNull { l -> l.split(';').takeIf { it.size == 7 }?.let { Entry(it[0], it[1], it[2], it[3], it[4], it[5], it[6]) } }
            .orEmpty()

    fun clear(context: Context) { synchronized(lock) { file(context).delete() } }

    fun outcomeLabel(name: String): String = Outcome.entries.firstOrNull { it.name == name }?.label ?: name
}
