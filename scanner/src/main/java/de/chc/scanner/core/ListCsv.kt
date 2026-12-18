package de.chc.scanner.core

/**
 * M1: recognised list text → CSV (semicolon, as German Excel expects; UTF-8 with BOM added by the caller).
 * A row is one OCR line; columns are split at wide gaps (2+ spaces), tabs, semicolons or a „|“ – page mode 6 keeps
 * the gaps of a printed table. Column mapping onto customer/product fields comes in M2.
 */
object ListCsv {
    private val split = Regex("""\s{2,}|\t|;|\s\|\s""")

    fun rows(text: String): List<List<String>> =
        text.lines().map { it.trim() }.filter { it.isNotEmpty() }.map { line -> line.split(split).map { it.trim() }.filter { it.isNotEmpty() } }

    fun csv(text: String): String = rows(text).joinToString("\r\n", postfix = "\r\n") { r -> r.joinToString(";") { cell(it) } }

    private fun cell(s: String): String {
        // Spreadsheet formula guard; a negative amount („-5,00“) stays a number.
        val formula = s.isNotEmpty() && (s[0] in "=+@" || (s[0] == '-' && s.getOrNull(1)?.isDigit() != true))
        val safe = if (formula) "'$s" else s
        return if (safe.any { it == ';' || it == '"' || it == '\n' }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }
}
