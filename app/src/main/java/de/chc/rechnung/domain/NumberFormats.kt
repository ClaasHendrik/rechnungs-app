package de.chc.rechnung.domain

import de.chc.rechnung.data.BusinessSettings
import kotlinx.coroutines.flow.first
import org.json.JSONObject

/**
 * User-chosen number formats (Claas "Go" 06.12.2026, plan of 05.12.2026) for invoices (Stornorechnungen share the
 * invoice series), offers and delivery notes. Building blocks: prefix, year (2026 / 26 / none), separator
 * ("-" / "/" / none), minimum digits (2–6), yearly restart or continuous counting. The device series code is still
 * inserted automatically after the year ("2026-B-001").
 *
 * The defaults reproduce the fixed formats used before ("2026-001", "AN-2026-001", "LS-2026-001"), so nobody has to
 * touch anything. Without a year the counter always runs on across years, so a number can never repeat.
 * The year and running number are stored on every document (`invoiceYear`/`invoiceSeq` …) – sorting, the gap check
 * and the counter never parse the text.
 *
 * Once the first document of a type is issued, its format is locked; changing it needs three confirmations in the
 * screen and is written to the activity log ([de.chc.rechnung.ui.screens.NumberFormatScreen]).
 */
data class NumberFormat(
    val prefix: String = "",
    val year: YearStyle = YearStyle.FULL,
    val separator: String = "-",
    val digits: Int = 3,
    val yearlyRestart: Boolean = true,
) {
    enum class YearStyle(val label: String) { FULL("2026"), SHORT("26"), NONE("ohne Jahr") }

    /** Restart at 1 every January – only possible when the year is part of the number. */
    val restartsYearly: Boolean get() = yearlyRestart && year != YearStyle.NONE

    fun format(year: Int, sequence: Int, series: String = ""): String = listOfNotNull(
        prefix.ifEmpty { null },
        when (this.year) { YearStyle.FULL -> "$year"; YearStyle.SHORT -> "%02d".format(year % 100); YearStyle.NONE -> null },
        series.ifEmpty { null },
        sequence.toString().padStart(digits, '0'),
    ).joinToString(separator)

    /** Plain-language problem with this format, or null. Limits keep every number a valid DATEV document number. */
    fun problem(): String? = when {
        prefix.length > MAX_PREFIX -> "Das Präfix darf höchstens $MAX_PREFIX Zeichen haben."
        !prefix.all { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' } -> "Im Präfix sind nur Buchstaben (ohne Umlaute) und Ziffern erlaubt."
        separator !in SEPARATORS -> "Ungültiges Trennzeichen."
        digits !in 2..6 -> "Die Stellenzahl muss zwischen 2 und 6 liegen."
        separator.isEmpty() && prefix.isNotEmpty() && prefix.last().isDigit() && year != YearStyle.NONE ->
            "Ohne Trennzeichen darf das Präfix nicht mit einer Ziffer enden – sonst verschwimmt es mit der Jahreszahl."
        else -> null
    }

    val isDefaultInvoice: Boolean get() = this == INVOICE_DEFAULT

    fun toJson(): String = JSONObject().put("prefix", prefix).put("year", year.name).put("separator", separator)
        .put("digits", digits).put("yearlyRestart", yearlyRestart).toString()

    companion object {
        const val MAX_PREFIX = 8
        /** DATEV "Belegfeld 1" holds 36 characters; prefix 8 + year 4 + series 3 + 6 digits + separators stays far below. */
        const val MAX_LENGTH = 36
        val SEPARATORS = listOf("-", "/", "")
        val INVOICE_DEFAULT = NumberFormat()
        val OFFER_DEFAULT = NumberFormat(prefix = "AN")
        val DELIVERY_NOTE_DEFAULT = NumberFormat(prefix = "LS")

        /** Stored value ("" = default) → format; anything unreadable falls back to [default]. */
        fun parse(json: String, default: NumberFormat): NumberFormat {
            if (json.isBlank()) return default
            return runCatching {
                val o = JSONObject(json)
                NumberFormat(
                    prefix = o.optString("prefix", default.prefix),
                    year = YearStyle.entries.firstOrNull { it.name == o.optString("year") } ?: default.year,
                    separator = o.optString("separator", default.separator),
                    digits = o.optInt("digits", default.digits),
                    yearlyRestart = o.optBoolean("yearlyRestart", default.yearlyRestart),
                ).takeIf { it.problem() == null } ?: default
            }.getOrDefault(default)
        }
    }
}

/** The three formats as stored in the settings. */
object NumberFormats {
    enum class Kind(val label: String) { INVOICE("Rechnungen und Stornorechnungen"), OFFER("Angebote"), DELIVERY_NOTE("Lieferscheine") }

    fun invoice(s: BusinessSettings) = NumberFormat.parse(s.invoiceNumberFormat, NumberFormat.INVOICE_DEFAULT)
    fun offer(s: BusinessSettings) = NumberFormat.parse(s.offerNumberFormat, NumberFormat.OFFER_DEFAULT)
    fun deliveryNote(s: BusinessSettings) = NumberFormat.parse(s.deliveryNoteNumberFormat, NumberFormat.DELIVERY_NOTE_DEFAULT)

    fun of(s: BusinessSettings, kind: Kind) = when (kind) { Kind.INVOICE -> invoice(s); Kind.OFFER -> offer(s); Kind.DELIVERY_NOTE -> deliveryNote(s) }

    fun withFormat(s: BusinessSettings, kind: Kind, f: NumberFormat): BusinessSettings {
        val v = if (f == default(kind)) "" else f.toJson()
        return when (kind) {
            Kind.INVOICE -> s.copy(invoiceNumberFormat = v)
            Kind.OFFER -> s.copy(offerNumberFormat = v)
            Kind.DELIVERY_NOTE -> s.copy(deliveryNoteNumberFormat = v)
        }
    }

    fun default(kind: Kind) = when (kind) { Kind.INVOICE -> NumberFormat.INVOICE_DEFAULT; Kind.OFFER -> NumberFormat.OFFER_DEFAULT; Kind.DELIVERY_NOTE -> NumberFormat.DELIVERY_NOTE_DEFAULT }

    /** Is the format of [kind] locked (a document of that kind already has a number)? */
    suspend fun isLocked(app: de.chc.rechnung.RechnungApp, kind: Kind): Boolean = when (kind) {
        Kind.INVOICE -> app.database.invoiceDao().countNumbered() > 0
        Kind.OFFER -> app.database.offerDao().countNumbered() > 0
        Kind.DELIVERY_NOTE -> app.database.orderDao().countDeliveryNotes() > 0
    }

    /**
     * The next running number for one series. Yearly restart: one above the highest of [year]; continuous: one above
     * the highest of all years. Never below [floor].
     */
    fun next(f: NumberFormat, maxInYear: Int?, maxAll: Int?, floor: Int): Int =
        InvoiceNumbers.nextSequence(if (f.restartsYearly) maxInYear else maxAll, floor)

    /**
     * Safety net after a format change: if the text of the next number already exists (an old number in another
     * format can look the same), move on to the next free running number. Returns (sequence, number).
     */
    suspend fun firstFree(f: NumberFormat, year: Int, start: Int, series: String, exists: suspend (String) -> Boolean): Pair<Int, String> {
        var seq = start
        while (exists(f.format(year, seq, series))) seq++
        return seq to f.format(year, seq, series)
    }

    /** The next number of [kind] under format [f] (nothing reserved). */
    suspend fun previewNext(app: de.chc.rechnung.RechnungApp, kind: Kind, f: NumberFormat, today: java.time.LocalDate = java.time.LocalDate.now()): String {
        val s = app.settingsRepository.settingsFlow.first()
        val series = s.numberSeriesCode
        val y = today.year
        val db = app.database
        val seq = when (kind) {
            Kind.INVOICE -> next(f, db.invoiceDao().maxSeqForYear(y, series), db.invoiceDao().maxSeqAll(series),
                if (!f.restartsYearly || s.numberSequenceYear == y) s.nextInvoiceSequence.coerceAtLeast(1) else 1)
            Kind.OFFER -> next(f, db.offerDao().maxSeqForYear(y, series), db.offerDao().maxSeqAll(series), 1)
            Kind.DELIVERY_NOTE -> next(f, db.orderDao().maxDeliveryNoteSeqForYear(y, series), db.orderDao().maxDeliveryNoteSeqAll(series), 1)
        }
        return f.format(y, seq, series)
    }

    private suspend fun exists(app: de.chc.rechnung.RechnungApp, kind: Kind, number: String): Boolean = when (kind) {
        Kind.INVOICE -> app.database.invoiceDao().countWithNumber(number) > 0
        Kind.OFFER -> app.database.offerDao().countWithNumber(number) > 0
        Kind.DELIVERY_NOTE -> app.database.orderDao().countWithDeliveryNoteNumber(number) > 0
    }

    /**
     * Saves a new format for [kind]. Refuses (returns the reason) an invalid format, one whose numbers could get too
     * long for DATEV, or one whose very next number already exists. A change of a locked format is written to the
     * activity log. The three confirmations are the screen's job.
     */
    suspend fun change(app: de.chc.rechnung.RechnungApp, kind: Kind, f: NumberFormat, today: java.time.LocalDate = java.time.LocalDate.now()): String? {
        f.problem()?.let { return it }
        val s = app.settingsRepository.settingsFlow.first()
        val longest = f.format(today.year, 999_999, s.numberSeriesCode.ifEmpty { "AAA" })
        if (longest.length > NumberFormat.MAX_LENGTH) return "Die Nummern würden zu lang (höchstens ${NumberFormat.MAX_LENGTH} Zeichen)."
        val next = previewNext(app, kind, f, today)
        if (exists(app, kind, next)) return "Mit diesem Format wäre die nächste Nummer „$next“ – die gibt es schon. Bitte ein anderes Format wählen (z. B. mit Jahr oder anderem Präfix)."
        val old = of(s, kind)
        if (old == f) return null
        val locked = isLocked(app, kind)
        app.settingsRepository.save(withFormat(s, kind, f))
        ExportLog.record(app, "Nummernformat geändert", "${kind.label}: ${old.format(today.year, 1)} → ${f.format(today.year, 1)}" +
            (if (old.restartsYearly != f.restartsYearly) if (f.restartsYearly) ", Zählung jährlich neu" else ", Zählung läuft weiter" else "") +
            if (locked) " (nach dreifacher Bestätigung; bereits vergebene Nummern bleiben unverändert)" else "")
        return null
    }
}
