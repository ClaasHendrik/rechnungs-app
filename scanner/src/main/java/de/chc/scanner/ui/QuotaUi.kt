package de.chc.scanner.ui

import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.chc.scanner.core.Quota
import de.chc.scanner.core.Unlimited
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val dm = DateTimeFormatter.ofPattern("dd.MM.", Locale.GERMANY)
private fun monthName(d: LocalDate) = d.month.getDisplayName(TextStyle.FULL, Locale.GERMANY)

/** Start screen: how many scans are left, the 7-day window, and (test builds) the quota try-out switch. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuotaCard(
    quota: Quota, unlimited: Unlimited?, kontorPaid: Boolean, testBuild: Boolean, tryQuota: Boolean,
    onTryQuota: (Boolean) -> Unit, onStartWindow: (LocalDate) -> Unit, today: LocalDate = LocalDate.now(),
) {
    var pick by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp)) {
            if (unlimited != null) Text(unlimited.label, fontWeight = FontWeight.SemiBold)
            else {
                Text("Noch ${quota.left} von ${quota.allowance} Scans im ${monthName(today)}", fontWeight = FontWeight.SemiBold)
                Text(
                    "Listen zählen je Seite, Rechnungen und Belege je Dokument. Nicht genutzte Scans nehmen Sie in den nächsten Monat mit.",
                    style = MaterialTheme.typography.bodySmall,
                )
                when {
                    quota.inWindow(today) -> Text("Umstiegs-Woche bis ${quota.windowEnd()!!.format(dm)}: Rechnungen und Belege zählen nicht.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp))
                    !quota.windowUsed && kontorPaid -> {
                        Text("Mit Kontor: eine Umstiegs-Woche, in der Sie Ihre alten Rechnungen ohne Begrenzung einlesen. Sie wählen den Starttag.",
                            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
                        TextButton(onClick = { pick = true }) { Text("Starttag wählen") }
                    }
                }
            }
            if (testBuild) Row(verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 4.dp).toggleable(tryQuota, role = androidx.compose.ui.semantics.Role.Switch, onValueChange = onTryQuota)) {
                Text("Testversion: Kontingent ausprobieren", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                Switch(tryQuota, null)
            }
        }
    }
    if (pick) {
        val startMillis = today.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        val state = rememberDatePickerState(initialSelectedDateMillis = startMillis, selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= startMillis && utcTimeMillis < startMillis + 60L * 86_400_000
        })
        DatePickerDialog(
            onDismissRequest = { pick = false },
            confirmButton = {
                TextButton(onClick = {
                    pick = false
                    state.selectedDateMillis?.let { onStartWindow(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                }) { Text("Woche starten") }
            },
            dismissButton = { TextButton(onClick = { pick = false }) { Text("Abbrechen") } },
        ) { DatePicker(state) }
    }
}

/** Calm note when the month's scans are used up – nothing is lost, nothing is pushed. */
@Composable
fun QuotaUsedUpDialog(today: LocalDate = LocalDate.now(), onDismiss: () -> Unit) {
    val next = today.withDayOfMonth(1).plusMonths(1)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Scans für diesen Monat aufgebraucht") },
        text = {
            Text("Ab dem 1. ${monthName(next)} stehen Ihnen wieder ${Quota.PER_MONTH} Scans zur Verfügung. " +
                "Bis dahin können Sie Ihre bisherigen Scans weiter ansehen und teilen.")
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Verstanden") } },
    )
}
