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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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

    fun always() = scope.launch {
        if (app.calendarStore.calendarId() == null) {
            note = "Auf diesem Telefon gibt es keinen Kalender, in den „Termine“ schreiben darf. Mit „bei jedem Termin fragen“ geht es trotzdem."
            return@launch
        }
        app.calendarMode = PhoneCalendar.ALWAYS; mode = PhoneCalendar.ALWAYS
        val n = app.syncUpcoming()
        note = if (n == 0) "Neue und geänderte Termine kommen ab jetzt von selbst in den Kalender."
            else "$n ${if (n == 1) "Termin steht" else "Termine stehen"} jetzt im Kalender; neue und geänderte kommen von selbst dazu."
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
            extra()
        }
    }
}
