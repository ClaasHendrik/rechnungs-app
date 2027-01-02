package de.chc.rechnung.domain

import de.chc.rechnung.data.BusinessSettings
import de.chc.rechnung.data.DueRule
import de.chc.rechnung.data.RecurringInvoice
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/**
 * 734 (C13, Claas 12.12.2026): German public holidays, computed offline (Easter rule + a per-state table written by
 * us – no external calendar, no licence). Germany only for 1.0 (C14).
 *
 * Town-level holidays are not a town list but three switches, shown only where they matter:
 * Bavaria – Mariä Himmelfahrt (most towns, default on) and Augsburg's Hohes Friedensfest; Saxony and Thuringia –
 * Fronleichnam in some towns (default off). Rosenmontag, Heiligabend and Silvester are not public holidays.
 */
object Holidays {
    /** Code → name, in the usual order. */
    val STATES = linkedMapOf(
        "BW" to "Baden-Württemberg", "BY" to "Bayern", "BE" to "Berlin", "BB" to "Brandenburg", "HB" to "Bremen",
        "HH" to "Hamburg", "HE" to "Hessen", "MV" to "Mecklenburg-Vorpommern", "NI" to "Niedersachsen",
        "NW" to "Nordrhein-Westfalen", "RP" to "Rheinland-Pfalz", "SL" to "Saarland", "SN" to "Sachsen",
        "ST" to "Sachsen-Anhalt", "SH" to "Schleswig-Holstein", "TH" to "Thüringen"
    )

    /** Which holiday calendar applies: a state plus its town-level switches. */
    data class Calendar(
        val state: String,
        val mariaeHimmelfahrt: Boolean = state == "BY",
        val augsburg: Boolean = false,
        val fronleichnamLocal: Boolean = false
    )

    fun calendarOf(s: BusinessSettings) = Calendar(
        state = s.federalState,
        mariaeHimmelfahrt = s.holidayMariaeHimmelfahrt,
        augsburg = s.holidayAugsburg,
        fronleichnamLocal = s.holidayFronleichnamLocal
    )

    /** Easter Sunday (anonymous Gregorian algorithm). */
    fun easter(year: Int): LocalDate {
        val a = year % 19; val b = year / 100; val c = year % 100; val d = b / 4; val e = b % 4
        val f = (b + 8) / 25; val g = (b - f + 1) / 3; val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4; val k = c % 4; val l = (32 + 2 * e + 2 * i - h - k) % 7; val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31; val day = (h + l - 7 * m + 114) % 31 + 1
        return LocalDate.of(year, month, day)
    }

    /** All public holidays of [year] in [cal] with their names. */
    fun of(year: Int, cal: Calendar): Map<LocalDate, String> {
        val e = easter(year)
        val s = cal.state
        val out = sortedMapOf<LocalDate, String>()
        fun add(d: LocalDate, name: String) { out[d] = name }
        fun fixed(m: Int, d: Int) = LocalDate.of(year, m, d)
        add(fixed(1, 1), "Neujahr")
        add(e.minusDays(2), "Karfreitag")
        add(e.plusDays(1), "Ostermontag")
        add(fixed(5, 1), "Tag der Arbeit")
        add(e.plusDays(39), "Christi Himmelfahrt")
        add(e.plusDays(50), "Pfingstmontag")
        add(fixed(10, 3), "Tag der Deutschen Einheit")
        add(fixed(12, 25), "1. Weihnachtstag")
        add(fixed(12, 26), "2. Weihnachtstag")
        if (s in setOf("BW", "BY", "ST")) add(fixed(1, 6), "Heilige Drei Könige")
        if (s == "BE" && year >= 2019 || s == "MV" && year >= 2023) add(fixed(3, 8), "Internationaler Frauentag")
        if (s in setOf("BW", "BY", "HE", "NW", "RP", "SL") || (s in setOf("SN", "TH") && cal.fronleichnamLocal)) add(e.plusDays(60), "Fronleichnam")
        if (s == "BY" && cal.augsburg) add(fixed(8, 8), "Augsburger Friedensfest")
        if (s == "SL" || (s == "BY" && cal.mariaeHimmelfahrt)) add(fixed(8, 15), "Mariä Himmelfahrt")
        if (s == "TH" && year >= 2019) add(fixed(9, 20), "Weltkindertag")
        if (s in setOf("BB", "MV", "SN", "ST", "TH") || (s in setOf("HB", "HH", "NI", "SH") && year >= 2018)) add(fixed(10, 31), "Reformationstag")
        if (s in setOf("BW", "BY", "NW", "RP", "SL")) add(fixed(11, 1), "Allerheiligen")
        if (s == "SN") add(bussUndBettag(year), "Buß- und Bettag")
        return out
    }

    /** The Wednesday before 23 November. */
    fun bussUndBettag(year: Int): LocalDate {
        var d = LocalDate.of(year, 11, 22)
        while (d.dayOfWeek != DayOfWeek.WEDNESDAY) d = d.minusDays(1)
        return d
    }

    fun isHoliday(d: LocalDate, cal: Calendar) = d in of(d.year, cal)

    fun isWorkingDay(d: LocalDate, cal: Calendar) =
        d.dayOfWeek != DayOfWeek.SATURDAY && d.dayOfWeek != DayOfWeek.SUNDAY && !isHoliday(d, cal)

    /** [d] itself if it is a working day, else the next one. */
    fun nextWorkingDay(d: LocalDate, cal: Calendar): LocalDate {
        var x = d
        while (!isWorkingDay(x, cal)) x = x.plusDays(1)
        return x
    }
}

/** 734 (C13): due dates of recurring drafts. */
object DueDates {
    private val weekdayNames = DayOfWeek.entries.associateWith { it.getDisplayName(TextStyle.FULL, Locale.GERMANY) }

    fun weekdayName(isoDay: Int): String = weekdayNames.getValue(DayOfWeek.of(isoDay))

    /** „1.“, „2.“ … „letzter“ for [RecurringInvoice.dueDay] with [DueRule.NTH_WEEKDAY]. */
    fun ordinal(n: Int): String = if (n >= 5) "letzter" else "$n."

    /** Plain-language rule, e.g. „am 1. des Folgemonats“, „am 2. Donnerstag des Folgemonats“, „14 Tage nach Rechnungsdatum“. */
    fun describe(rule: DueRule, day: Int, weekday: Int, termDays: Int): String = when (rule) {
        DueRule.PAYMENT_TERM -> "${if (termDays == 1) "1 Tag" else "$termDays Tage"} nach Rechnungsdatum"
        DueRule.DAY_OF_MONTH -> if (day >= 31) "am letzten Tag des Folgemonats" else "am $day. des Folgemonats"
        DueRule.NTH_WEEKDAY -> "am ${ordinal(day)} ${weekdayName(weekday)} des Folgemonats"
        DueRule.WEEKDAY_AFTER -> "am nächsten ${weekdayName(weekday)} nach dem Zeitraum"
    }

    /**
     * Due date of the draft for a period ending on [periodEnd], created on [invoiceDate]. Day-of-month and n-th-weekday
     * rules look at the month after the period, the weekday rule at the days after it; all but the payment term move a
     * weekend or public holiday to the next working day.
     */
    fun dueDate(rule: DueRule, day: Int, weekday: Int, termDays: Int, periodEnd: LocalDate, invoiceDate: LocalDate, cal: Holidays.Calendar): LocalDate {
        val month = YearMonth.from(periodEnd).plusMonths(1)
        val raw = when (rule) {
            DueRule.PAYMENT_TERM -> return invoiceDate.plusDays(termDays.toLong())
            DueRule.DAY_OF_MONTH -> month.atDay(day.coerceIn(1, month.lengthOfMonth()))
            DueRule.NTH_WEEKDAY -> nthWeekday(month, day, DayOfWeek.of(weekday.coerceIn(1, 7)))
            DueRule.WEEKDAY_AFTER -> nextWeekdayAfter(periodEnd, DayOfWeek.of(weekday.coerceIn(1, 7)))
        }
        return Holidays.nextWorkingDay(raw, cal)
    }

    fun dueDate(plan: RecurringInvoice, periodEnd: LocalDate, invoiceDate: LocalDate, cal: Holidays.Calendar): LocalDate =
        dueDate(plan.dueRule, plan.dueDay, plan.dueWeekday, plan.paymentTermsDays, periodEnd, invoiceDate, cal)

    /** 757 (C15): the first [dow] after [day] (never [day] itself). */
    fun nextWeekdayAfter(day: LocalDate, dow: DayOfWeek): LocalDate {
        var d = day.plusDays(1)
        while (d.dayOfWeek != dow) d = d.plusDays(1)
        return d
    }

    /** The [n]-th (5 = last) [dow] of [month]. */
    fun nthWeekday(month: YearMonth, n: Int, dow: DayOfWeek): LocalDate {
        if (n >= 5) {
            var d = month.atEndOfMonth()
            while (d.dayOfWeek != dow) d = d.minusDays(1)
            return d
        }
        var d = month.atDay(1)
        while (d.dayOfWeek != dow) d = d.plusDays(1)
        return d.plusWeeks((n.coerceAtLeast(1) - 1).toLong())
    }
}
