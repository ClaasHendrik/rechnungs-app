package de.chc.termine.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.chc.rechnung.ui.components.Card
import de.chc.rechnung.ui.components.ExtendedFloatingActionButton
import de.chc.rechnung.ui.components.FilterChip
import androidx.compose.material3.IconButton
import de.chc.rechnung.ui.components.StatusKind
import de.chc.rechnung.ui.components.StatusLabel
import androidx.compose.material3.Text
import de.chc.rechnung.ui.components.TextButton
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.IsoFields
import java.util.Locale
import de.chc.verbund.KontorTermineContract as C

internal const val VIEW_WEEK = "WOCHE"
internal const val VIEW_STAFF = "MITARBEITER"
/** Filter value for appointments nobody is assigned to. */
private const val NOBODY = "\u0000ohne"

private val DE = Locale.GERMANY
private val SHORT = DateTimeFormatter.ofPattern("dd.MM.")
private val LONG = DateTimeFormatter.ofPattern("dd.MM.yyyy")
internal fun deDate(d: LocalDate): String = d.format(LONG)
internal fun deDate(iso: String?): String = iso?.let { runCatching { deDate(LocalDate.parse(it)) }.getOrNull() } ?: ""
internal fun dayName(d: LocalDate): String = d.dayOfWeek.getDisplayName(TextStyle.FULL, DE)
private fun dayShort(d: LocalDate): String = d.dayOfWeek.getDisplayName(TextStyle.SHORT, DE).removeSuffix(".")
internal fun mondayOf(d: LocalDate): LocalDate = d.with(DayOfWeek.MONDAY)
internal fun weekTitle(monday: LocalDate): String =
    "KW ${monday.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)} · ${monday.format(SHORT)}–${monday.plusDays(6).format(LONG)}"

@Composable
internal fun Hint(text: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))

/**
 * The week (Claas Q4/Q10): Monday to Sunday, per day whole-day appointments first, then by time. „Woche“ lists the
 * days (phone: with a staff filter); „Mitarbeiter“ shows one row per person – on a tablet as a grid of the seven days.
 */
@Composable
fun WeekScreen(reload: Int, today: LocalDate, wide: Boolean, view: String, onView: (String) -> Unit,
               onOpen: (Long, LocalDate) -> Unit, onNew: (LocalDate) -> Unit) {
    val app = termineApp()
    var mondayDay by rememberSaveable { mutableLongStateOf(mondayOf(today).toEpochDay()) }
    val monday = LocalDate.ofEpochDay(mondayDay)
    val sunday = monday.plusDays(6)
    var week by remember { mutableStateOf<C.Week?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(reload, mondayDay) { week = app.source.week(monday, sunday); loaded = true }
    val all = week?.let { C.occurrences(it.termine, monday, sunday, it.skips) }.orEmpty()
    val people = all.flatMap { it.termin.workers }.distinct().sortedBy { it.lowercase() }
    val shown = all.filter { o ->
        when (filter) { null -> true; NOBODY -> o.termin.workers.isEmpty(); else -> filter in o.termin.workers }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { mondayDay -= 7 }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Woche davor") }
                    Text(weekTitle(monday), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).semantics { heading() })
                    IconButton(onClick = { mondayDay += 7 }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Woche danach") }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (monday != mondayOf(today)) TextButton(onClick = { mondayDay = mondayOf(today).toEpochDay() }) { Text("Heute") }
                    FilterChip(selected = view == VIEW_WEEK, onClick = { onView(VIEW_WEEK) }, label = { Text("Woche") })
                    FilterChip(selected = view == VIEW_STAFF, onClick = { onView(VIEW_STAFF) }, label = { Text("Mitarbeiter") })
                }
                // Staff filter (phone, Claas Q4): only in the day list, only when someone is assigned this week.
                if (view == VIEW_WEEK && people.isNotEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text("Alle") })
                        people.forEach { p -> FilterChip(selected = filter == p, onClick = { filter = if (filter == p) null else p }, label = { Text(p) }) }
                        FilterChip(selected = filter == NOBODY, onClick = { filter = if (filter == NOBODY) null else NOBODY }, label = { Text("Ohne Mitarbeiter") })
                    }
                }
            }
            when {
                !loaded -> Unit
                week == null -> item { Hint("Kontor hat gerade nicht geantwortet. Ihre Termine erscheinen hier, sobald Kontor erreichbar ist.") }
                view == VIEW_STAFF && wide -> item { StaffGrid(all, people, monday, today, onOpen) }
                view == VIEW_STAFF -> {
                    if (all.isEmpty()) item { Hint("Diese Woche sind keine Termine eingetragen.") }
                    (people + NOBODY).forEach { p ->
                        val mine = all.filter { if (p == NOBODY) it.termin.workers.isEmpty() else p in it.termin.workers }
                        if (mine.isNotEmpty()) {
                            item(key = "p-$p") { DayHeader(if (p == NOBODY) "Ohne Mitarbeiter" else p, false) }
                            items(mine, key = { "p-$p-${it.termin.id}-${it.day}" }) { o -> TerminCard(o, withDay = true) { onOpen(o.termin.id, o.start) } }
                        }
                    }
                }
                else -> (0..6).map { monday.plusDays(it.toLong()) }.forEach { d ->
                    val day = shown.filter { it.day == d }
                    item(key = "d-$d") { DayHeader("${dayName(d)}, ${d.format(SHORT)}", d == today) }
                    if (day.isEmpty()) item(key = "e-$d") {
                        Text("frei", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.clickable(onClickLabel = "Neuen Termin an diesem Tag anlegen") { onNew(d) }.padding(vertical = 4.dp))
                    }
                    items(day, key = { "o-${it.termin.id}-${it.day}" }) { o -> TerminCard(o) { onOpen(o.termin.id, o.start) } }
                }
            }
        }
        ExtendedFloatingActionButton(
            text = { Text("Neuer Termin") }, icon = { Icon(Icons.Filled.Add, null) },
            onClick = { onNew(if (monday == mondayOf(today)) today else monday) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
}

@Composable
private fun DayHeader(text: String, today: Boolean) {
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
        if (today) Text("  heute", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
    }
}

/** One appointment on one day: time, title; kind, customer, place; who. */
@Composable
internal fun TerminCard(o: C.Occurrence, withDay: Boolean = false, onClick: () -> Unit) {
    val t = o.termin
    Card(Modifier.fillMaxWidth().clickable(onClickLabel = "Termin öffnen", onClick = onClick)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val time = (if (withDay) "${dayShort(o.day)} ${o.day.format(SHORT)} · " else "") + C.timeLabel(o)
                Text(time, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(if (withDay) 170.dp else 110.dp))
                Text(t.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            val facts = listOfNotNull(C.kindLabel(t.kind), t.customerName.ifBlank { null }, t.place.ifBlank { null },
                if (t.isSeries) C.repeatLabel(t.repeatRule) else null)
            Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
            if (t.workers.isNotEmpty()) Text(t.workers.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (t.status == "ERLEDIGT") StatusLabel("erledigt", StatusKind.SUCCESS)
        }
    }
}

/** Tablet „Mitarbeiter“: a row per person (and one for unassigned), a column per day. */
@Composable
private fun StaffGrid(all: List<C.Occurrence>, people: List<String>, monday: LocalDate, today: LocalDate, onOpen: (Long, LocalDate) -> Unit) {
    val days = (0..6).map { monday.plusDays(it.toLong()) }
    val rows = people + listOfNotNull(NOBODY.takeIf { all.any { it.termin.workers.isEmpty() } })
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row {
            Box(Modifier.width(120.dp))
            days.forEach { d ->
                Text("${dayShort(d)} ${d.format(SHORT)}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f),
                    color = if (d == today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            }
        }
        if (rows.isEmpty()) Hint("Diese Woche sind keine Termine eingetragen.")
        rows.forEach { p ->
            Row {
                Text(if (p == NOBODY) "Ohne Mitarbeiter" else p, style = MaterialTheme.typography.titleSmall, modifier = Modifier.width(120.dp).padding(top = 8.dp))
                days.forEach { d ->
                    Column(Modifier.weight(1f).padding(end = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        all.filter { it.day == d && (if (p == NOBODY) it.termin.workers.isEmpty() else p in it.termin.workers) }.forEach { o ->
                            Card(Modifier.fillMaxWidth().clickable(onClickLabel = "Termin öffnen") { onOpen(o.termin.id, o.start) }) {
                                Column(Modifier.padding(6.dp)) {
                                    Text(C.timeLabel(o), style = MaterialTheme.typography.labelSmall)
                                    Text(o.termin.title, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
