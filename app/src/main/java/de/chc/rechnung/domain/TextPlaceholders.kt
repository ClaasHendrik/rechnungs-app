package de.chc.rechnung.domain

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * 731 (D4, package text blocks): placeholders in the invoice intro and closing text, filled from the invoice itself.
 *
 * Filled automatically: {Monat} ("Mai 2027", month of the service), {von} / {bis} (Leistungszeitraum, or the service
 * day twice), {Leistungsdatum}, {Rechnungsdatum}, {Tage} (payment term in days).
 * Every other "{…}" ({Objekt}, {Anlass}, {Datum} – which date is meant differs per text) is the user's to replace:
 * [unfilled] lists them, and an invoice cannot be issued while one is left.
 */
object TextPlaceholders {
    private val dayFmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private val pattern = Regex("\\{([^{}\\n]{1,40})\\}")

    val AUTOMATIC = listOf("Monat", "von", "bis", "Leistungsdatum", "Rechnungsdatum", "Tage")

    /** Short help text for the editor and the settings. */
    const val HELP = "Platzhalter, die die App selbst füllt: {Monat}, {von}, {bis}, {Leistungsdatum}, {Rechnungsdatum}, {Tage}. " +
        "Eigene wie {Objekt} ersetzen Sie vor dem Abschließen."

    data class Context(val invoiceDate: LocalDate, val performanceDate: LocalDate?, val performanceEndDate: LocalDate?, val paymentTermsDays: Int)

    fun fill(text: String, c: Context): String {
        if ('{' !in text) return text
        val start = c.performanceDate ?: c.invoiceDate
        val end = c.performanceEndDate ?: start
        return pattern.replace(text) { m ->
            when (m.groupValues[1].trim()) {
                "Monat" -> "${start.month.getDisplayName(TextStyle.FULL, Locale.GERMANY)} ${start.year}"
                "von" -> start.format(dayFmt)
                "bis" -> end.format(dayFmt)
                "Leistungsdatum" -> start.format(dayFmt)
                "Rechnungsdatum" -> c.invoiceDate.format(dayFmt)
                "Tage" -> c.paymentTermsDays.toString()
                else -> m.value
            }
        }
    }

    /** Placeholders the app cannot fill, e.g. ["{Objekt}"]. */
    fun unfilled(text: String): List<String> =
        pattern.findAll(text).filter { it.groupValues[1].trim() !in AUTOMATIC }.map { it.value }.distinct().toList()
}
