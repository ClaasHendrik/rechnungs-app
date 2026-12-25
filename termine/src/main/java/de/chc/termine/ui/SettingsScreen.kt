package de.chc.termine.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import de.chc.rechnung.ui.components.RadioButton
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.termine.PhoneCalendar
import kotlinx.coroutines.launch

/** Settings of this phone: the phone's calendar (and the reminders, which follow the same three choices). */
@Composable
fun SettingsScreen(onBack: () -> Unit, extra: @Composable () -> Unit = {}) {
    val app = termineApp()
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(app.calendarMode) }
    var note by remember { mutableStateOf<String?>(null) }
    /** Kontor gave no answer for the appointments: say so and try again with „Noch einmal versuchen“. */
    var waiting by rememberSaveable { mutableStateOf(false) }

    suspend fun putUpcoming() {
        val n = app.syncUpcoming()
        waiting = n == null
        note = when (n) {
            null -> "Die Termine kommen in den Kalender, sobald Kontor antwortet."
            0 -> "Neue und geänderte Termine kommen ab jetzt von selbst in den Kalender."
            else -> "$n ${if (n == 1) "Termin steht" else "Termine stehen"} jetzt im Kalender; neue und geänderte kommen von selbst dazu."
        }
    }
    val retries = kontorRetries()
    LaunchedEffect(retries) { if (waiting) putUpcoming() }

    fun always() = scope.launch {
        if (kotlinx.coroutines.withContext(app.calendarThread) { app.calendarStore.calendarId() } == null) {
            note = "Auf diesem Telefon gibt es keinen Kalender, in den „Termine“ schreiben darf. Mit „bei jedem Termin fragen“ geht es trotzdem."
            return@launch
        }
        app.calendarMode = PhoneCalendar.ALWAYS; mode = PhoneCalendar.ALWAYS
        putUpcoming()
    }
    var reminder by remember { mutableStateOf(app.reminderMode) }
    var lead by remember { mutableStateOf(app.reminderLead) }
    var reminderNote by remember { mutableStateOf<String?>(null) }
    var wanted by remember { mutableStateOf<String?>(null) }
    fun setReminder(m: String) {
        if (reminder == de.chc.termine.Reminders.OFF && m != de.chc.termine.Reminders.OFF) app.reminderShownUpTo = System.currentTimeMillis()
        app.reminderMode = m; reminder = m; app.rescheduleReminders()
    }
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        wanted?.let { setReminder(it) }
        reminderNote = if (granted) null else "Ohne Erlaubnis für Mitteilungen zeigt das Telefon keine Erinnerungen. Sie können sie in den Einstellungen des Telefons erlauben."
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.all { it }) always()
        else note = "Ohne Erlaubnis kann „Termine“ nicht selbst in den Kalender schreiben. Mit „bei jedem Termin fragen“ brauchen Sie keine Erlaubnis."
    }

    Scaffold(topBar = {
        TopAppBar(title = { Text("Einstellungen") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück") } })
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Section("Handy-Kalender")
            Text("Termine zusätzlich im Kalender dieses Telefons – z. B. damit sie neben privaten Terminen stehen. Die Termine selbst bleiben in Kontor.",
                style = MaterialTheme.typography.bodyMedium)
            Column(Modifier.selectableGroup()) {
                listOf(
                    Triple(PhoneCalendar.OFF, "aus", "Nichts im Handy-Kalender."),
                    Triple(PhoneCalendar.ASK, "bei jedem Termin fragen", "Nach dem Anlegen und auf jeder Terminseite: „In den Handy-Kalender“. Ihr Kalender öffnet sich ausgefüllt, Sie speichern dort. Keine Erlaubnis nötig."),
                    Triple(PhoneCalendar.ALWAYS, "immer", "„Termine“ trägt jeden Termin selbst ein und hält ihn aktuell (Änderungen, Ausfälle, Löschen). Braucht einmal Ihre Erlaubnis für den Kalender."),
                ).forEach { (m, label, text) ->
                    Row(Modifier.fillMaxWidth().selectable(selected = mode == m, role = Role.RadioButton, onClick = {
                        note = null
                        when {
                            m != PhoneCalendar.ALWAYS -> {
                                if (mode == PhoneCalendar.ALWAYS) note = "Was schon im Kalender steht, bleibt dort; neue Termine kommen nicht mehr dazu."
                                app.calendarMode = m; mode = m
                            }
                            app.calendarAllowed() -> always()
                            else -> ask.launch(PhoneCalendar.PERMISSIONS)
                        }
                    }).padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
                        RadioButton(selected = mode == m, onClick = null)
                        Column(Modifier.padding(start = 8.dp)) {
                            Text(label, style = MaterialTheme.typography.bodyLarge)
                            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            note?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }

            Section("Erinnerungen")
            Text("Eine Mitteilung auf diesem Telefon vor dem Termin. Sie kann ein paar Minuten später kommen – dafür braucht „Termine“ keine besondere Erlaubnis für genaue Wecker.",
                style = MaterialTheme.typography.bodyMedium)
            Column(Modifier.selectableGroup()) {
                listOf(
                    Triple(de.chc.termine.Reminders.OFF, "aus", "Keine Erinnerungen."),
                    Triple(de.chc.termine.Reminders.ASK, "bei jedem Termin fragen", "Im Termin wählen Sie, ob und wann erinnert wird."),
                    Triple(de.chc.termine.Reminders.ALWAYS, "immer", "Jeder Termin erinnert – so früh wie unten gewählt, außer Sie wählen im Termin etwas anderes."),
                ).forEach { (m, label, text) ->
                    Row(Modifier.fillMaxWidth().selectable(selected = reminder == m, role = Role.RadioButton, onClick = {
                        reminderNote = null
                        if (m != de.chc.termine.Reminders.OFF && android.os.Build.VERSION.SDK_INT >= 33 && !de.chc.termine.Reminders.mayNotify(app)) {
                            wanted = m; notifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        } else setReminder(m)
                    }).padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
                        RadioButton(selected = reminder == m, onClick = null)
                        Column(Modifier.padding(start = 8.dp)) {
                            Text(label, style = MaterialTheme.typography.bodyLarge)
                            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            if (reminder == de.chc.termine.Reminders.ALWAYS) {
                Text("Wie früh", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    de.chc.termine.Reminders.LEADS.forEach { m ->
                        de.chc.rechnung.ui.components.FilterChip(selected = lead == m, onClick = { lead = m; app.reminderLead = m; app.rescheduleReminders() },
                            label = { Text(de.chc.termine.Reminders.leadLabel(m)) })
                    }
                }
                Text("Ganztägige Termine: am Morgen um 7 Uhr – bei „1 Tag vorher“ am Abend davor um 18 Uhr.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            reminderNote?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            extra()
        }
    }
}
