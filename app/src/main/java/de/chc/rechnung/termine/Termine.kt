package de.chc.rechnung.termine

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Pure rules of Termine (no database): series, days, labels. Shared by Kontor and the Termine app. */
object Termine {
    /**
     * One day on which an appointment shows up. [start] is the first day of this occurrence (for a series: the
     * occurrence's date; [Appointment.date] is the series' first one), [day] the day shown (differs on later days of
     * a job over several days).
     */
    data class Occurrence(val appointment: Appointment, val start: LocalDate, val day: LocalDate) {
        val isFirstDay: Boolean get() = day == start
    }

    /** Start dates of [a] in [from]..[to] (a series' dates, minus [skipped]); a single appointment has one. */
    fun starts(a: Appointment, from: LocalDate, to: LocalDate, skipped: Set<LocalDate> = emptySet()): List<LocalDate> {
        val span = spanDays(a)
        val rule = a.repeatRule ?: return listOf(a.date).filter { !it.isAfter(to) && !it.plusDays(span).isBefore(from) }
        val out = ArrayList<LocalDate>()
        var n = 0L
        while (true) {
            val d = step(a.date, rule, n++)
            if (d.isAfter(to) || (a.repeatUntil != null && d.isAfter(a.repeatUntil))) break
            if (!d.plusDays(span).isBefore(from) && d !in skipped) out += d
            if (n > 5000) break // guard against a broken rule
        }
        return out
    }

    /** Every day in [from]..[to] on which an appointment of [list] shows up, sorted for a day list. */
    fun occurrences(
        list: List<Appointment>, from: LocalDate, to: LocalDate,
        skips: List<AppointmentSkip> = emptyList(),
    ): List<Occurrence> {
        val skipped = skips.groupBy({ it.appointmentId }, { it.date }).mapValues { it.value.toSet() }
        return list.flatMap { a ->
            starts(a, from, to, skipped[a.id].orEmpty()).flatMap { s ->
                (0..spanDays(a)).map { s.plusDays(it) }.filter { !it.isBefore(from) && !it.isAfter(to) }.map { Occurrence(a, s, it) }
            }
        }.sortedWith(dayOrder)
    }

    /** Claas Q10: per day, whole-day ones first, then by time; no manual order. */
    val dayOrder: Comparator<Occurrence> = compareBy<Occurrence> { it.day }
        .thenBy { if (it.appointment.wholeDay || !it.isFirstDay) -1 else it.appointment.startMinute ?: -1 }
        .thenBy { it.appointment.title.lowercase() }
        .thenBy { it.appointment.id }

    private fun spanDays(a: Appointment): Long = a.endDate?.let { ChronoUnit.DAYS.between(a.date, it).coerceAtLeast(0) } ?: 0

    private fun step(first: LocalDate, rule: String, n: Long): LocalDate = when (rule) {
        TerminRepeat.WEEKLY -> first.plusWeeks(n)
        TerminRepeat.BIWEEKLY -> first.plusWeeks(2 * n)
        // Monthly from the first date, so the 31st stays the 31st where the month has one (plusMonths clamps).
        else -> first.plusMonths(n)
    }

    fun kindLabel(kind: String): String = when (kind) {
        TerminKind.BESICHTIGUNG -> "Besichtigung"
        TerminKind.EINSATZ -> "Einsatz"
        TerminKind.LIEFERUNG -> "Lieferung"
        TerminKind.ABHOLUNG -> "Abholung"
        TerminKind.ABNAHME -> "Abnahme"
        else -> "Sonstiges"
    }

    fun repeatLabel(rule: String?): String = when (rule) {
        TerminRepeat.WEEKLY -> "jede Woche"
        TerminRepeat.BIWEEKLY -> "alle 2 Wochen"
        TerminRepeat.MONTHLY -> "jeden Monat"
        else -> "einmalig"
    }

    /** „08:00“ from minutes after midnight. */
    fun clock(minute: Int): String = "%02d:%02d".format(minute / 60, minute % 60)

    /** „ganztägig“, „08:00“, „08:00–12:30“; later days of a job over several days: „Fortsetzung“. */
    fun timeLabel(o: Occurrence): String {
        val a = o.appointment
        if (!o.isFirstDay) return "Fortsetzung"
        val s = a.startMinute ?: return "ganztägig"
        return a.endMinute?.let { "${clock(s)}–${clock(it)}" } ?: clock(s)
    }

    /** "8", "8:30", "08:30" → minutes after midnight; null if not a time. */
    fun parseClock(text: String): Int? {
        val t = text.trim().replace('.', ':')
        val parts = t.split(':')
        val h = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val m = if (parts.size > 1) parts[1].toIntOrNull() ?: return null else 0
        if (parts.size > 2 || h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }
}
