package de.chc.rechnung.eingang

import android.net.Uri

/**
 * 749 (Z #12): a file handed to Kontor through „Teilen“ / „Öffnen mit“. Kontor guesses what it is and offers the
 * matching place; the user confirms. Nothing is saved before that, and every target shows its own preview again.
 */
object Eingang {

    /** What the file looks like. */
    enum class Art { TABELLE, KONTOAUSZUG, E_RECHNUNG, PDF, UNBEKANNT }

    /** Where it can go. [label] is the button text in the chooser. */
    enum class Ziel(val label: String, val hint: String) {
        KUNDEN("Kunden übernehmen", "Kunden aus der Tabelle anlegen"),
        ARTIKEL("Artikel & Leistungen übernehmen", "Artikel und Leistungen aus der Tabelle anlegen"),
        ALTE_RECHNUNGEN_TABELLE("Offene alte Rechnungen übernehmen", "Rechnungen, die Sie vor Kontor geschrieben haben"),
        KONTOAUSZUG("Als Kontoauszug einlesen", "Zahlungen den offenen Rechnungen zuordnen"),
        E_RECHNUNG("Als empfangene E-Rechnung speichern", "Rechnung eines Lieferanten"),
        BELEG("Als Beleg (Ausgabe) erfassen", "Quittung, Kassenbon, Lieferantenrechnung"),
        ALTE_RECHNUNG_PDF("Als alte Rechnung übernehmen", "Eine Rechnung, die Sie vor Kontor geschrieben haben"),
    }

    /** A received file waiting for the user's choice. [grund]: why it is not taken as an e-invoice, when that is known (770). */
    class Datei(val uri: Uri, val name: String, val bytes: ByteArray, val art: Art, val grund: String? = null)

    /**
     * Guesses the kind of file from its content first, the name second. [isEInvoice] and [isCamt] are passed in so this
     * stays free of the readers (and testable without them).
     */
    fun erkenne(bytes: ByteArray, name: String, isEInvoice: (ByteArray) -> Boolean, isCamt: (ByteArray) -> Boolean): Art {
        val lower = name.lowercase()
        val pdf = bytes.size >= 4 && bytes[0] == '%'.code.toByte() && bytes[1] == 'P'.code.toByte() &&
            bytes[2] == 'D'.code.toByte() && bytes[3] == 'F'.code.toByte()
        if (pdf) return if (runCatching { isEInvoice(bytes) }.getOrDefault(false)) Art.E_RECHNUNG else Art.PDF
        val zip = bytes.size >= 2 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()
        if (zip) return if (lower.endsWith(".xlsx") || lower.isBlank() || !lower.contains('.')) Art.TABELLE else Art.UNBEKANNT
        if (lower.endsWith(".xls")) return Art.TABELLE // the table import explains how to re-save it
        val head = String(bytes, 0, minOf(bytes.size, 4096), Charsets.ISO_8859_1).removePrefix("\u00EF\u00BB\u00BF") // a UTF-8 byte order mark
            .trimStart('\uFEFF', ' ', '\r', '\n', '\t')
        if (head.startsWith("<")) return when {
            runCatching { isCamt(bytes) }.getOrDefault(false) -> Art.KONTOAUSZUG
            runCatching { isEInvoice(bytes) }.getOrDefault(false) -> Art.E_RECHNUNG
            else -> Art.UNBEKANNT
        }
        if (lower.endsWith(".csv") || lower.endsWith(".txt") || lower.endsWith(".tsv") || looksLikeTable(head))
            return if (looksLikeStatement(head)) Art.KONTOAUSZUG else Art.TABELLE
        return Art.UNBEKANNT
    }

    private fun looksLikeTable(head: String): Boolean {
        val first = head.lineSequence().firstOrNull().orEmpty()
        return first.count { it == ';' } >= 1 || first.count { it == ',' } >= 2 || first.count { it == '\t' } >= 1
    }

    /** Column names German online banking uses in CSV exports (the first lines may hold account details). */
    private val STATEMENT_WORDS = listOf("buchungstag", "buchungsdatum", "valuta", "wertstellung", "verwendungszweck",
        "auftraggeber", "empfänger", "zahlungspflichtige", "umsatzart", "buchungstext", "gläubiger-id", "glaeubiger")

    fun looksLikeStatement(head: String): Boolean {
        val top = head.lineSequence().take(15).joinToString("\n").lowercase()
        return STATEMENT_WORDS.count { top.contains(it) } >= 2
    }

    /** The targets offered for [art], the likely one first. Belege targets only when the module is switched on. */
    fun ziele(art: Art, belege: Boolean): List<Ziel> = when (art) {
        Art.TABELLE -> listOf(Ziel.KUNDEN, Ziel.ARTIKEL, Ziel.ALTE_RECHNUNGEN_TABELLE) + (if (belege) listOf(Ziel.KONTOAUSZUG) else emptyList())
        Art.KONTOAUSZUG -> if (belege) listOf(Ziel.KONTOAUSZUG) else emptyList()
        Art.E_RECHNUNG -> listOf(Ziel.E_RECHNUNG) + (if (belege) listOf(Ziel.BELEG) else emptyList())
        Art.PDF -> (if (belege) listOf(Ziel.BELEG) else emptyList()) + Ziel.ALTE_RECHNUNG_PDF
        Art.UNBEKANNT -> emptyList()
    }

    /** One line saying what Kontor thinks the file is. */
    fun beschreibung(art: Art): String = when (art) {
        Art.TABELLE -> "Kontor erkennt eine Tabelle (Excel oder CSV)."
        Art.KONTOAUSZUG -> "Kontor erkennt einen Kontoauszug aus dem Online-Banking."
        Art.E_RECHNUNG -> "Kontor erkennt eine E-Rechnung."
        Art.PDF -> "Kontor erkennt ein PDF."
        Art.UNBEKANNT -> "Kontor kann mit dieser Datei leider nichts anfangen."
    }

    /** Text when nothing fits; for a statement with Belege switched off it says where to switch it on. */
    fun keinZiel(art: Art): String = when (art) {
        Art.KONTOAUSZUG -> "Kontoauszüge liest Kontor im Bereich „Belege & Ausgaben“ ein. Dieser Bereich ist ausgeschaltet; " +
            "Sie können ihn unter Mehr › Zusatzbereiche einschalten."
        else -> "Kontor übernimmt Tabellen (Excel, CSV), Kontoauszüge (CAMT, CSV), E-Rechnungen (XRechnung, ZUGFeRD) und PDF-Dateien."
    }

    // ------------------------------------------------------------------ hand-over to the target screen

    /** The file the chosen target screen picks up when it opens (consumed once). */
    class Uebergabe(val ziel: Ziel, val uri: Uri, val name: String, val bytes: ByteArray)

    @Volatile private var uebergabe: Uebergabe? = null

    fun uebergeben(u: Uebergabe) { uebergabe = u }

    /** The waiting file for one of [ziele], or null. Taking it clears it. */
    @Synchronized fun abholen(vararg ziele: Ziel): Uebergabe? {
        val u = uebergabe ?: return null
        if (u.ziel !in ziele) return null
        uebergabe = null
        return u
    }
}
