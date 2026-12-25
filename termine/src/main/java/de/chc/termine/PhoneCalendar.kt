package de.chc.termine

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CalendarContract
import android.provider.CalendarContract.Events
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import de.chc.verbund.KontorTermineContract as C

/**
 * The phone's own calendar (Claas Q7, decided 19.12.2026): aus · bei jedem Termin fragen · immer. „Fragen“ hands the
 * appointment to the calendar app (ACTION_INSERT, no permission); „immer“ writes it itself and keeps it up to date, which
 * needs the calendar permission. The link appointment → calendar entry is kept on this phone only (another phone has
 * its own calendar).
 */
object PhoneCalendar {
    const val OFF = "AUS"
    const val ASK = "FRAGEN"
    const val ALWAYS = "IMMER"
    val PERMISSIONS = arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)

    fun hasPermission(context: Context) = PERMISSIONS.all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    /** What the calendar entry says; the same for the hand-over and for writing it ourselves. */
    data class Entry(
        val title: String, val description: String, val location: String, val allDay: Boolean,
        val startMillis: Long, val endMillis: Long, val durationText: String?, val rrule: String?, val exdate: String?,
    )

    private val UTC_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")
    private val DAY_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd")

    /** [skips]: cancelled dates of a series (become EXDATE). [zone]: the phone's time zone. */
    fun entry(t: C.Termin, skips: List<LocalDate> = emptyList(), zone: ZoneId = ZoneId.systemDefault()): Entry {
        val first = t.day
        val last = t.lastDay ?: first
        val allDay = t.wholeDay
        val start: Long
        val end: Long
        // Clock time first, zone last: adding minutes to a zoned midnight counts real time and is an hour off on the
        // two days summer time changes.
        fun at(day: LocalDate, minute: Int) = day.atStartOfDay().plusMinutes(minute.toLong())
        fun millis(time: LocalDateTime) = time.atZone(zone).toInstant().toEpochMilli()
        /** Length of one date of a series, in clock time, so every date gets the same whatever night the first one is. */
        var seriesMinutes = 0L
        if (allDay) {
            // Whole-day entries are stored at UTC midnight, the end is the day after the last day.
            start = first.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            end = last.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        } else {
            val from = at(first, t.startMinute!!)
            val to = at(last, t.endMinute ?: (t.startMinute!! + 60))
            start = millis(from)
            end = millis(to).coerceAtLeast(start + 15 * 60_000)
            seriesMinutes = ChronoUnit.MINUTES.between(from, to).coerceAtLeast(15)
        }
        val rrule = t.repeatRule?.let { r ->
            val base = when (r) { "WEEKLY" -> "FREQ=WEEKLY"; "BIWEEKLY" -> "FREQ=WEEKLY;INTERVAL=2"; else -> "FREQ=MONTHLY" }
            base + (t.until?.let { ";UNTIL=" + it.atTime(23, 59, 59).atZone(zone).withZoneSameInstant(ZoneOffset.UTC).format(UTC_STAMP) } ?: "")
        }
        val exdate = if (rrule == null || skips.isEmpty()) null else skips.sorted().joinToString(",") { d ->
            if (allDay) d.format(DAY_STAMP)
            else at(d, t.startMinute!!).atZone(zone).withZoneSameInstant(ZoneOffset.UTC).format(UTC_STAMP)
        }
        // A series needs a duration instead of an end (Android's rule for repeating entries).
        val duration = if (rrule == null) null else if (allDay) "P${(end - start) / 86_400_000}D" else "PT${seriesMinutes}M"
        val description = listOfNotNull(
            C.kindLabel(t.kind),
            t.customerName.ifBlank { null },
            t.linkLabel.ifBlank { null },
            t.workers.takeIf { it.isNotEmpty() }?.joinToString(", ")?.let { "Mitarbeiter: $it" },
            t.notes.ifBlank { null },
        ).joinToString("\n")
        return Entry(t.title, description, t.place, allDay, start, end, duration, rrule, exdate)
    }

    /** „Bei jedem Termin fragen“: the calendar app opens with everything filled in; the user saves there (no permission). */
    fun insertIntent(e: Entry): Intent = Intent(Intent.ACTION_INSERT, Events.CONTENT_URI)
        .putExtra(Events.TITLE, e.title)
        .putExtra(Events.DESCRIPTION, e.description)
        .putExtra(Events.EVENT_LOCATION, e.location)
        .putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, e.allDay)
        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, e.startMillis)
        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, e.endMillis)
        .apply { e.rrule?.let { putExtra(Events.RRULE, it) } }

    fun values(e: Entry, calendarId: Long, zone: ZoneId = ZoneId.systemDefault()) = ContentValues().apply {
        put(Events.CALENDAR_ID, calendarId)
        put(Events.TITLE, e.title)
        put(Events.DESCRIPTION, e.description)
        put(Events.EVENT_LOCATION, e.location)
        put(Events.ALL_DAY, if (e.allDay) 1 else 0)
        put(Events.EVENT_TIMEZONE, if (e.allDay) "UTC" else zone.id)
        put(Events.DTSTART, e.startMillis)
        if (e.rrule != null) {
            put(Events.RRULE, e.rrule); put(Events.DURATION, e.durationText); putNull(Events.DTEND)
            if (e.exdate != null) put(Events.EXDATE, e.exdate) else putNull(Events.EXDATE)
        } else {
            put(Events.DTEND, e.endMillis); putNull(Events.RRULE); putNull(Events.DURATION); putNull(Events.EXDATE)
        }
    }
}

/** What stands in the calendar under a number now. [app] and [mark] are the calendar's columns for the app an entry comes from; no calendar shows them. */
class Seen(val there: Boolean, val title: String? = null, val start: Long? = null, val app: String? = null, val mark: String? = null)

/** Writes entries into the phone's calendar („immer“). Replaced by a fake in tests (Robolectric has no calendar). */
interface CalendarStore {
    /** The calendar to write to (the primary writable one), or null if the phone has none we may write to. */
    fun calendarId(): Long?
    /** Reads the entry before it is touched: its number may belong to something else by now. Null when that did not work. */
    fun read(eventId: Long): Seen?
    /** Inserts or updates; answers the entry id, or null if it did not work. */
    fun upsert(eventId: Long?, values: ContentValues): Long?
    /** True when the entry is not there any more (also when somebody had deleted it), false when it did not work. */
    fun delete(eventId: Long): Boolean
}

class AndroidCalendarStore(private val context: Context) : CalendarStore {
    override fun calendarId(): Long? = runCatching {
        val c = CalendarContract.Calendars.CONTENT_URI
        val cols = arrayOf(CalendarContract.Calendars._ID, CalendarContract.Calendars.IS_PRIMARY)
        context.contentResolver.query(c, cols,
            "${CalendarContract.Calendars.VISIBLE} = 1 AND ${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ${CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR}",
            null, null)?.use { cur ->
            var any: Long? = null
            while (cur.moveToNext()) {
                if (any == null) any = cur.getLong(0)
                if (cur.getInt(1) == 1) return@use cur.getLong(0)
            }
            any
        }
    }.getOrNull()

    override fun read(eventId: Long): Seen? = runCatching {
        val cols = arrayOf(Events.TITLE, Events.DTSTART, Events.CUSTOM_APP_PACKAGE, Events.CUSTOM_APP_URI, Events.DELETED)
        context.contentResolver.query(ContentUris.withAppendedId(Events.CONTENT_URI, eventId), cols, null, null, null)?.use { c ->
            // Deleted by the user and only waiting for the account to be told: not there any more.
            if (!c.moveToFirst() || c.getInt(4) == 1) Seen(false)
            else Seen(true, c.getString(0), if (c.isNull(1)) null else c.getLong(1), c.getString(2), c.getString(3))
        }
    }.getOrNull()

    override fun upsert(eventId: Long?, values: ContentValues): Long? = runCatching {
        val r = context.contentResolver
        if (eventId != null && r.update(ContentUris.withAppendedId(Events.CONTENT_URI, eventId), values, null, null) > 0) eventId
        else r.insert(Events.CONTENT_URI, values)?.let(ContentUris::parseId)
    }.getOrNull()

    // Asked directly: a ContentResolver answers 0, as for an entry that is gone, also when the phone has no calendar just now.
    override fun delete(eventId: Long): Boolean = runCatching {
        context.contentResolver.acquireContentProviderClient(Events.CONTENT_URI)!!.use { it.delete(ContentUris.withAppendedId(Events.CONTENT_URI, eventId), null, null) }
    }.isSuccess
}
