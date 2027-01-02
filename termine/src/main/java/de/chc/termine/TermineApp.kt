package de.chc.termine

import android.app.Application
import android.content.Context
import android.provider.CalendarContract.Events
import de.chc.rechnung.ui.theme.DarkChoice
import de.chc.rechnung.ui.theme.FontChoice
import de.chc.rechnung.ui.theme.StyleChoice
import de.chc.rechnung.ui.theme.UiChoiceSource
import de.chc.verbund.KontorClient
import de.chc.verbund.Verbund
import de.chc.verbund.VerbundChanges
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The Termine app: data from Kontor ([source]); the look from Kontor too (style, dark mode, font – as in Scanner/Zeiten). */
class TermineApp : Application(), UiChoiceSource {
    /** Replaced by a fake in tests. */
    @Volatile var source: TermineSource = KontorTermineSource(this)
    /** Replaced in tests (Robolectric has no Kontor). */
    @Volatile var kontor: (Context) -> KontorState = ::kontorState
    /** Every change Kontor reports for the appointment tables (also changes made in Kontor or by another device's restore). Replaced in tests. */
    @Volatile var changes: () -> Flow<Unit> = {
        VerbundChanges.changes(this, KontorClient.kontorPackage(this) ?: Verbund.KONTOR_PACKAGES.first(), VerbundChanges.TERMINE)
    }

    private val prefs by lazy { getSharedPreferences("termine_look", Context.MODE_PRIVATE) }
    private val choices by lazy { MutableStateFlow(LOOK_DEFAULTS.mapValues { (k, d) -> prefs.getString(k, d) ?: d }) }

    override fun uiChoice(key: String, default: String): Flow<String> = choices.map { it[key] ?: default }

    override fun onCreate() {
        super.onCreate()
        // A small file that can't be read is set aside before anything opens it (773).
        de.chc.rechnung.ui.components.DamagedFiles.setAside(this)
    }

    /** Reads Kontor's look; call off the main thread. Kontor missing → defaults; not answering → keep the last. */
    fun refreshLook() {
        val pkg = KontorClient.kontorPackage(this)
        val look = if (pkg == null) LOOK_DEFAULTS
        else runCatching { Verbund.call(this, pkg, LOOK_METHOD) }.getOrNull()
            ?.let { b -> LOOK_DEFAULTS.mapValues { (k, d) -> b.getString(k) ?: d } } ?: return
        prefs.edit().apply { look.forEach { (k, v) -> putString(k, v) } }.apply()
        choices.value = look
    }

    private val viewPrefs by lazy { getSharedPreferences("termine_view", Context.MODE_PRIVATE) }
    /** „Ansicht“ (Claas Q4): null = not chosen yet → Mitarbeiter on a tablet, Woche on a phone. */
    var view: String?
        get() = viewPrefs.getString("view", null)
        set(v) { viewPrefs.edit().putString("view", v).apply() }

    // ---- reminders (Claas Q7, inexact) ------------------------------------------------------------------------------
    var reminderMode: String
        get() = viewPrefs.getString("reminder", Reminders.OFF) ?: Reminders.OFF
        set(v) { viewPrefs.edit().putString("reminder", v).apply() }
    var reminderLead: Int
        get() = viewPrefs.getInt("reminderLead", Reminders.DEFAULT_LEAD)
        set(v) { viewPrefs.edit().putInt("reminderLead", v).apply() }
    /** Reminders up to this moment were shown (or were before the setting was switched on). */
    var reminderShownUpTo: Long
        get() = viewPrefs.getLong("reminderShownUpTo", 0)
        set(v) { viewPrefs.edit().putLong("reminderShownUpTo", v).apply() }
    /** Set the alarm anew after a change; replaced in tests. */
    @Volatile var rescheduleReminders: () -> Unit = { Reminders.reschedule(this) }

    // ---- phone calendar (Claas Q7) -----------------------------------------------------------------------------
    /** [PhoneCalendar.OFF] (default) · [PhoneCalendar.ASK] · [PhoneCalendar.ALWAYS]; a setting of this phone. */
    var calendarMode: String
        get() = viewPrefs.getString("calendar", PhoneCalendar.OFF) ?: PhoneCalendar.OFF
        set(v) { viewPrefs.edit().putString("calendar", v).apply() }
    /** Replaced in tests. */
    @Volatile var calendarStore: CalendarStore = AndroidCalendarStore(this)
    @Volatile var calendarAllowed: () -> Boolean = { PhoneCalendar.hasPermission(this) }
    private val eventPrefs by lazy { getSharedPreferences("termine_calendar", Context.MODE_PRIVATE) }
    fun eventId(terminId: Long): Long? = eventPrefs.getLong("e$terminId", -1).takeIf { it >= 0 }
    private fun setEventId(terminId: Long, eventId: Long?) =
        eventPrefs.edit().apply { if (eventId == null) { remove("e$terminId"); remove("w$terminId"); remove("d$terminId") } else putLong("e$terminId", eventId) }.apply()

    /** The cancelled dates of a series, read from Kontor over the series' whole length (two years when open-ended). */
    suspend fun skipsOf(t: de.chc.verbund.KontorTermineContract.Termin): List<java.time.LocalDate> = readSkips(t).orEmpty()

    /** As [skipsOf], but null when Kontor gives no answer: unknown is not „none“. */
    suspend fun readSkips(t: de.chc.verbund.KontorTermineContract.Termin): List<java.time.LocalDate>? {
        if (!t.isSeries) return emptyList()
        val week = source.week(t.day, t.until ?: t.day.plusYears(2)) ?: return null
        return week.skips.filter { it.id == t.id && it.skipped }.map { java.time.LocalDate.parse(it.date) }
    }

    /** One calendar change at a time, so a catch-up and a save cannot write the same appointment twice. */
    private val calendarLock = Mutex()
    private fun pending(): Set<String> = eventPrefs.getStringSet(KEY_PENDING, null).orEmpty()
    /** Remembers (or forgets) that the entry of [terminId] still has to follow, because Kontor gave no answer. */
    private fun later(terminId: Long, yes: Boolean) {
        val now = pending()
        val then = if (yes) now + terminId.toString() else now - terminId.toString()
        if (then != now) eventPrefs.edit().putStringSet(KEY_PENDING, then).apply()
    }

    /**
     * „Immer“: after a change, the calendar entry follows (written, updated or removed). Quiet when it cannot.
     * Nothing in the phone's calendar is removed or replaced without Kontor's answer; [catchUpCalendar] does it later.
     * True only when the entry was really written: the phone may have no calendar any more, or refuse.
     */
    suspend fun syncCalendar(terminId: Long): Boolean = calendarLock.withLock {
        if (calendarMode != PhoneCalendar.ALWAYS || !calendarAllowed()) return@withLock false
        val t = when (val found = source.find(terminId)) {
            Found.NoAnswer -> { later(terminId, true); return@withLock false }
            Found.Gone -> { remove(terminId); return@withLock false }
            is Found.There -> found.termin
        }
        val skips = readSkips(t)
        later(terminId, skips == null)
        if (skips == null) return@withLock false
        inCalendar {
            val cal = calendarStore.calendarId() ?: return@inCalendar false
            val entry = PhoneCalendar.entry(t, skips)
            val known = eventId(terminId)?.let { event ->
                val seen = calendarStore.read(event) ?: return@inCalendar false
                event.takeIf { isOurs(terminId, seen, entry) }
            }
            val values = PhoneCalendar.values(entry, cal).apply { put(Events.CUSTOM_APP_PACKAGE, packageName); put(Events.CUSTOM_APP_URI, mark(terminId)) }
            val id = calendarStore.upsert(known, values) ?: return@inCalendar false
            setEventId(terminId, id)
            val last = if (t.isSeries) t.until ?: java.time.LocalDate.MAX else t.lastDay ?: t.day
            eventPrefs.edit().putLong("d$terminId", last.toEpochDay()).apply()
            true
        }
    }

    /** The appointment an entry belongs to: when the calendar was emptied, the number may be the one of another appointment. */
    private fun mark(terminId: Long) = "termin:$terminId"

    /**
     * Whether the entry under a remembered number is the one written for [terminId]. The calendar may have been emptied and count anew, or
     * this app's settings came to a new phone: then it is somebody's private entry. Entries of older versions carry no mark; they are ours
     * when the title or the start is what the appointment says [now] or what was written last. In doubt: not ours, never touched.
     */
    private fun isOurs(terminId: Long, seen: Seen, now: PhoneCalendar.Entry?): Boolean {
        if (!seen.there) return false
        if (seen.app != null) return seen.app == packageName && seen.mark == mark(terminId)
        val last = eventPrefs.getString("w$terminId", null).orEmpty()
        return seen.title != null && (seen.title == now?.title || last.startsWith("Entry(title=${seen.title}, description=")) ||
            seen.start != null && (seen.start == now?.startMillis || ", startMillis=${seen.start}, " in last)
    }

    /** Off the main thread, and to the end even when the page goes: an entry written but not remembered would come a second time. */
    private suspend fun <T> inCalendar(block: () -> T): T =
        kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable + calendarThread) { block() }
    /** Replaced in tests. */
    @Volatile var calendarThread: kotlinx.coroutines.CoroutineDispatcher = kotlinx.coroutines.Dispatchers.IO

    private val appScope = kotlinx.coroutines.MainScope()
    /** [syncCalendar] after a save whose page closes at once: goes on without the page. */
    fun calendarFollows(terminId: Long) { appScope.launch { syncCalendar(terminId) } }

    /** [removeFromCalendar] after a delete whose page closes at once. */
    fun calendarForgets(terminId: Long) { appScope.launch { removeFromCalendar(terminId) } }

    suspend fun removeFromCalendar(terminId: Long) = calendarLock.withLock { remove(terminId) }

    /** The calendar may not be touched just now, or refuses: the entry stays known and goes with a later catch-up. */
    private suspend fun remove(terminId: Long) {
        val event = eventId(terminId)
        val done = event == null || calendarAllowed() && inCalendar {
            val seen = calendarStore.read(event) ?: return@inCalendar false
            // Not ours: only the number is forgotten.
            (!isOurs(terminId, seen, null) || calendarStore.delete(event)).also { if (it) setEventId(terminId, null) }
        }
        later(terminId, !done)
    }

    /**
     * „Immer“ also for what did not go through a page of this app: entered, changed or deleted in Kontor, or saved by a
     * page that was left before the answer. At the start, on every change Kontor reports and on „Noch einmal versuchen“.
     */
    suspend fun catchUpCalendar() {
        if (calendarMode != PhoneCalendar.ALWAYS || !calendarAllowed()) return
        syncUpcoming(all = eventPrefs.getBoolean(KEY_PENDING_ALL, false))
        pending().forEach { key -> key.toLongOrNull()?.let { syncCalendar(it) } }
    }

    /** Today; fixed in tests, so they don't depend on the day they run. */
    @Volatile var clock: () -> java.time.LocalDate = java.time.LocalDate::now

    /**
     * The appointments from today on, for a year, and the calendar agree afterwards. [all]: every one is written
     * (switching to „immer“); otherwise only what is different from the last time, so the phone's calendar is not
     * rewritten with every change and an entry somebody deleted there stays away. Answers how many are in the calendar,
     * or null when Kontor gives no answer (then [catchUpCalendar] does it).
     */
    suspend fun syncUpcoming(today: java.time.LocalDate = clock(), all: Boolean = true): Int? {
        val week = source.week(today, today.plusYears(1))
        if (week == null) { if (all) eventPrefs.edit().putBoolean(KEY_PENDING_ALL, true).apply(); return null }
        val coming = week.termine.filter { de.chc.verbund.KontorTermineContract.starts(it, today, today.plusYears(1)).isNotEmpty() }
        for (t in coming) {
            val skips = week.skips.filter { it.id == t.id && it.skipped }.map { java.time.LocalDate.parse(it.date) }.sorted()
            val now = PhoneCalendar.entry(t, skips).toString()
            if (!all && eventPrefs.getString("w${t.id}", null) == now) continue
            // Not written (no calendar, refused): stays different, so the next pass tries again.
            if (syncCalendar(t.id)) eventPrefs.edit().putString("w${t.id}", now).apply()
        }
        // In the calendar for a day to come, but not among them: deleted, or moved further away or back. Kontor is asked about each.
        val ids = coming.map { it.id }.toSet()
        eventPrefs.all.keys.filter { it.startsWith("e") }.mapNotNull { it.drop(1).toLongOrNull() }
            .filter { it !in ids && eventPrefs.getLong("d$it", Long.MAX_VALUE) >= today.toEpochDay() }.forEach { syncCalendar(it) }
        if (all) eventPrefs.edit().putBoolean(KEY_PENDING_ALL, false).apply()
        return coming.count { eventId(it.id) != null }
    }

    companion object {
        private const val KEY_PENDING = "pending"
        private const val KEY_PENDING_ALL = "pendingAll"
        const val LOOK_METHOD = "ui.look"
        val LOOK_DEFAULTS: Map<String, String> get() = mapOf(
            StyleChoice.KEY to StyleChoice.DEFAULT, DarkChoice.KEY to DarkChoice.SYSTEM, FontChoice.KEY to FontChoice.STANDARD,
        )
    }
}
