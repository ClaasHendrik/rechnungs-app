package de.chc.termine.ui

import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.chc.rechnung.ui.components.AlertDialog
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.LoudConfirmDialog
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.StatusKind
import de.chc.rechnung.ui.components.StatusLabel
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.components.actionButton
import kotlinx.coroutines.launch
import java.time.LocalDate
import de.chc.verbund.KontorTermineContract as C

/** Steps of „Erledigt“ for an appointment that belongs to an order (Claas Q8: ask both, never do it silently). */
private enum class DoneStep { DELIVERED, INVOICE_DATE }

/**
 * One appointment as it falls on [day]. A single one can be marked erledigt; for a series the day can be cancelled
 * (Claas Q6); both can be changed or deleted.
 */
@Composable
fun TerminScreen(id: Long, day: LocalDate, reload: Int, onBack: () -> Unit, onEdit: () -> Unit, onChanged: () -> Unit, onDeleted: () -> Unit,
                 askCalendar: Boolean = false) {
    val app = termineApp()
    val scope = rememberCoroutineScope()
    var t by remember { mutableStateOf<C.Termin?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var step by remember { mutableStateOf<DoneStep?>(null) }
    var delivered by remember { mutableStateOf(false) }
    var askDelete by remember { mutableStateOf(false) }
    var askSkip by remember { mutableStateOf(false) }
    /** „Bei jedem Termin fragen“: right after a new appointment was saved. */
    var offerCalendar by remember { mutableStateOf(askCalendar && app.calendarMode == de.chc.termine.PhoneCalendar.ASK) }
    val context = androidx.compose.ui.platform.LocalContext.current
    fun toCalendar(x: C.Termin) = scope.launch {
        runCatching { context.startActivity(de.chc.termine.PhoneCalendar.insertIntent(de.chc.termine.PhoneCalendar.entry(x, app.skipsOf(x)))) }
            .onFailure { error = "Auf diesem Telefon ist keine Kalender-App, die Termine übernehmen kann." }
    }
    /** Cancelled dates of a series, so one can be brought back („Findet doch statt“); null until Kontor has answered. */
    var skipped by remember { mutableStateOf<List<LocalDate>?>(null) }
    var skipsAsked by remember { mutableStateOf(false) }
    /** Without an answer the days known so far stay. */
    suspend fun loadSkips(x: C.Termin) { app.readSkips(x)?.let { skipped = it.sorted() }; skipsAsked = true }
    LaunchedEffect(id, reload) { t = app.source.get(id); loaded = true; t?.let { loadSkips(it) } }

    fun apply(a: C.Answer<*>, then: () -> Unit = onChanged) { if (a.ok) { error = null; app.rescheduleReminders(); then() } else error = a.error }
    fun done(d: C.Done) = scope.launch { apply(app.source.done(d)) { onChanged(); scope.launch { t = app.source.get(id) } } }
    fun cancelDay(x: C.Termin) = scope.launch {
        apply(app.source.skip(C.Skip(x.id, day.toString()))) { onChanged(); scope.launch { app.syncCalendar(x.id); onBack() } }
    }
    fun restoreDay(x: C.Termin, date: LocalDate) = scope.launch {
        apply(app.source.skip(C.Skip(x.id, date.toString(), skipped = false))) {
            skipped = skipped?.minus(date)
            onChanged(); scope.launch { app.syncCalendar(x.id); loadSkips(x) }
        }
    }

    Scaffold(topBar = {
        TopAppBar(title = { Text("Termin") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück") } })
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val x = t
            if (x == null) {
                if (loaded) Hint("Diesen Termin gibt es nicht mehr – oder Kontor hat gerade nicht geantwortet.")
                return@Column
            }
            val occ = C.Occurrence(x, day, day)
            Text(x.title, style = MaterialTheme.typography.headlineSmall)
            if (occ.isDone) StatusLabel(if (x.isSeries) "an diesem Tag erledigt" else "erledigt" + (x.doneAt?.let { " am ${deDate(it)}" } ?: ""), StatusKind.SUCCESS)
            Fact("Wann", buildString {
                append("${dayName(day)}, ${deDate(day)}")
                x.lastDay?.let { last -> append(" bis ${deDate(day.plusDays(java.time.temporal.ChronoUnit.DAYS.between(x.day, last)))}") }
                append(" · ${C.timeLabel(occ)}")
            })
            Fact("Art", C.kindLabel(x.kind))
            if (x.isSeries) Fact("Wiederholung", C.repeatLabel(x.repeatRule) + (x.repeatUntil?.let { " bis ${deDate(it)}" } ?: ""))
            if (x.customerName.isNotBlank()) Fact("Kunde", x.customerName)
            if (x.linkLabel.isNotBlank()) Fact("Gehört zu", x.linkLabel)
            Fact("Ort", x.place.ifBlank { if (x.addressMode == "OWN") "im Betrieb" else "–" })
            if (x.workers.isNotEmpty()) Fact("Mitarbeiter", x.workers.joinToString(", "))
            if (x.notes.isNotBlank()) Fact("Notizen", x.notes)
            x.reminderMinutes?.takeIf { it > 0 && app.reminderMode != de.chc.termine.Reminders.OFF }?.let { Fact("Erinnerung", de.chc.termine.Reminders.leadLabel(it)) }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }

            // A series is marked done per date (M #48.1); the series itself stays „geplant“.
            if (!occ.isDone) Button(onClick = {
                if (x.orderId != null) step = DoneStep.DELIVERED else done(C.Done(x.id, true, day.toString()))
            }, modifier = Modifier.actionButton()) { Text("Erledigt") }
            if (occ.isDone) OutlinedButton(onClick = { done(C.Done(x.id, false, day.toString())) },
                modifier = Modifier.actionButton()) { Text("Wieder auf „geplant“") }
            if (x.isSeries) OutlinedButton(onClick = { askSkip = true }, modifier = Modifier.actionButton()) { Text("Fällt an diesem Tag aus") }
            if (x.isSeries && skipped == null && skipsAsked)
                Text("Die ausgefallenen Tage erscheinen hier, sobald Kontor antwortet.", style = MaterialTheme.typography.bodySmall)
            if (x.isSeries && !skipped.isNullOrEmpty()) {
                Section("Ausgefallene Tage")
                skipped.orEmpty().forEach { d ->
                    androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text("${dayName(d)}, ${deDate(d)}", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = { restoreDay(x, d) },
                            modifier = Modifier.semantics { contentDescription = "${dayName(d)}, ${deDate(d)}: findet doch statt" }) { Text("Findet doch statt") }
                    }
                }
            }
            if (app.calendarMode == de.chc.termine.PhoneCalendar.ASK) OutlinedButton(onClick = { toCalendar(x) }, modifier = Modifier.actionButton()) { Text("In den Handy-Kalender") }
            OutlinedButton(onClick = onEdit, modifier = Modifier.actionButton()) { Text("Ändern") }
            TextButton(onClick = { askDelete = true }) { Text(if (x.isSeries) "Ganze Reihe löschen" else "Termin löschen") }

            when (step) {
                DoneStep.DELIVERED -> Question(
                    title = "Auftrag als geliefert markieren?",
                    text = "Der Termin gehört zu: ${x.linkLabel.ifBlank { "Auftrag" }}. Soll der Auftrag am ${deDate(day)} als geliefert gelten?",
                    yes = "Als geliefert markieren", onYes = { delivered = true; step = DoneStep.INVOICE_DATE },
                    no = "Nein, nur erledigt", onNo = { step = null; done(C.Done(x.id, true, day.toString())) },
                    onDismiss = { step = null },
                )
                DoneStep.INVOICE_DATE -> Question(
                    title = "Datum für die Rechnung übernehmen?",
                    text = "Soll der ${deDate(day)} als Liefer- bzw. Leistungsdatum in die Rechnung zum Auftrag übernommen werden?",
                    yes = "Datum übernehmen", onYes = { step = null; done(C.Done(x.id, true, day.toString(), delivered, true)) },
                    no = "Nicht übernehmen", onNo = { step = null; done(C.Done(x.id, true, day.toString(), delivered, false)) },
                    onDismiss = { step = null },
                )
                null -> Unit
            }
            if (askSkip) AlertDialog(
                onDismissRequest = { askSkip = false },
                title = { Text("Termin am ${deDate(day)} ausfallen lassen?") },
                text = { Text("Nur dieser Tag fällt aus; die anderen Termine der Reihe bleiben.") },
                confirmButton = { TextButton(onClick = {
                    askSkip = false
                    cancelDay(x)
                }) { Text("Fällt aus") } },
                dismissButton = { TextButton(onClick = { askSkip = false }) { Text("Abbrechen") } },
            )
            if (offerCalendar) AlertDialog(
                onDismissRequest = { offerCalendar = false },
                title = { Text("Auch in den Handy-Kalender?") },
                text = { Text("Ihr Kalender öffnet sich mit dem Termin; Sie speichern ihn dort.") },
                confirmButton = { TextButton(onClick = { offerCalendar = false; toCalendar(x) }) { Text("In den Kalender") } },
                dismissButton = { TextButton(onClick = { offerCalendar = false }) { Text("Jetzt nicht") } },
            )
            if (askDelete) LoudConfirmDialog(
                title = if (x.isSeries) "Ganze Reihe löschen?" else "Termin löschen?",
                confirmLabel = if (x.isSeries) "Reihe löschen" else "Termin löschen",
                onConfirm = { askDelete = false; scope.launch { apply(app.source.delete(x.id)) { app.removeFromCalendar(x.id); onDeleted() } } },
                onDismiss = { askDelete = false },
            ) { Text(if (x.isSeries) "Alle Termine dieser Reihe werden gelöscht. Das lässt sich nicht rückgängig machen."
                     else "Der Termin wird gelöscht. Das lässt sich nicht rückgängig machen.") }
        }
    }
}

@Composable
private fun Fact(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

/**
 * A question with two answers. Material's dialog lays them over each other when „yes“ needs two lines and „no“ one,
 * so at large text they stand below each other in one column.
 */
@Composable
private fun Question(title: String, text: String, yes: String, onYes: () -> Unit, no: String, onNo: () -> Unit, onDismiss: () -> Unit) {
    val stacked = LocalDensity.current.fontScale > 1.3f
    val yesButton: @Composable () -> Unit = { TextButton(onClick = onYes) { Text(yes) } }
    val noButton: @Composable () -> Unit = { TextButton(onClick = onNo) { Text(no) } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = if (stacked) ({ Column(horizontalAlignment = Alignment.End) { yesButton(); noButton() } }) else yesButton,
        dismissButton = if (stacked) null else noButton,
    )
}
