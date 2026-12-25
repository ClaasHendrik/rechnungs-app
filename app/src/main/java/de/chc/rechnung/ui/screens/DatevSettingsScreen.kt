package de.chc.rechnung.ui.screens

import de.chc.rechnung.ui.components.InfoNote
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import de.chc.rechnung.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.chc.rechnung.data.DatevSettings
import de.chc.rechnung.domain.DatevExport
import de.chc.rechnung.ui.components.IconButton
import de.chc.rechnung.ui.components.OutlinedTextField
import de.chc.rechnung.ui.components.RadioButton
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.components.choiceRow
import de.chc.rechnung.ui.components.rowControl
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Optionen → "DATEV-Einstellungen" (0.9.6, Claas 05.12.2026). Filled in once together with the tax advisor; every change is
 * saved immediately. Without Berater-/Mandantennummer the tax-advisor export simply has no DATEV folder.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatevSettingsScreen(onBack: () -> Unit) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    var s by remember { mutableStateOf<DatevSettings?>(null) }
    LaunchedEffect(Unit) { s = app.settingsRepository.datevFlow.first() }
    fun set(n: DatevSettings) { s = n; scope.launch { app.settingsRepository.saveDatev(n) } }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("DATEV-Einstellungen") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } },
        )
    }) { padding ->
        val c = s ?: return@Scaffold
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            InfoNote(
                "Mit diesen Angaben legt der „Export für Steuerberater“ zusätzlich Dateien im DATEV-Format bei, die Ihr Steuerberater " +
                    "direkt einlesen kann. Die Konten sind übliche Standardwerte – bitte einmal vom Steuerberater bestätigen lassen. " +
                    "Noch Vorschau: bitte die erste Datei gemeinsam mit dem Steuerberater prüfen."
            )

            Text("Steuerberater", fontWeight = FontWeight.Bold)
            NumberField("Beraternummer", c.beraterNr, "4–7 Ziffern, steht in Schreiben des Steuerberaters") { set(c.copy(beraterNr = it)) }
            NumberField("Mandantennummer", c.mandantNr, "Ihre Nummer beim Steuerberater, 1–5 Ziffern") { set(c.copy(mandantNr = it)) }

            Text("Kontenrahmen", fontWeight = FontWeight.Bold)
            DatevSettings.Skr.entries.forEach { k ->
                RadioRow(k.label, if (k == DatevSettings.Skr.SKR03) "Am häufigsten bei kleinen Betrieben" else "Gliederung nach Bilanz", c.skr == k) { set(c.withSkr(k)) }
            }
            NumberField("Sachkontenlänge", c.accountLength.toString(), "Meist 4. Kundennummern 10000–69999 werden zu Debitorenkonten.") {
                it.toIntOrNull()?.takeIf { n -> n in 4..8 }?.let { n -> set(c.copy(accountLength = n)) }
            }
            NumberField("Wirtschaftsjahr beginnt im Monat", c.fiscalYearStartMonth.toString(), "1 = Januar (Kalenderjahr)") {
                it.toIntOrNull()?.takeIf { n -> n in 1..12 }?.let { n -> set(c.copy(fiscalYearStartMonth = n)) }
            }

            Text("Erlöskonten", fontWeight = FontWeight.Bold)
            NumberField("Kleinunternehmer (§ 19)", c.revenueKleinunternehmer) { set(c.copy(revenueKleinunternehmer = it)) }
            NumberField("19 % USt", c.revenue19) { set(c.copy(revenue19 = it)) }
            NumberField("7 % USt", c.revenue7) { set(c.copy(revenue7 = it)) }
            NumberField("Steuerfrei (0 %)", c.revenueTaxFree) { set(c.copy(revenueTaxFree = it)) }
            NumberField("§ 13b (Steuerschuldnerschaft des Kunden)", c.revenueReverseCharge) { set(c.copy(revenueReverseCharge = it)) }
            NumberField("Sammeldebitor", c.fallbackDebtor, "Für Kunden ohne passende Kundennummer (z. B. Barverkauf)") { set(c.copy(fallbackDebtor = it)) }

            Text("Zahlungen an DATEV übergeben", fontWeight = FontWeight.Bold)
            DatevSettings.PaymentsMode.entries.forEach { m -> RadioRow(m.label, m.hint, c.payments == m) { set(c.copy(payments = m)) } }
            if (c.payments != DatevSettings.PaymentsMode.NONE) {
                NumberField("Kasse", c.cashAccount) { set(c.copy(cashAccount = it)) }
                if (c.payments == DatevSettings.PaymentsMode.ALL) NumberField("Bank", c.bankAccount) { set(c.copy(bankAccount = it)) }
            }
            Text("Zahlungen stehen unabhängig davon immer in der Liste „Zahlungen.csv“.", style = MaterialTheme.typography.bodySmall)

            val problems = DatevExport.settingsProblems(c)
            if (problems.isEmpty()) de.chc.rechnung.ui.components.StatusLabel("Vollständig – der Export enthält DATEV-Dateien.", de.chc.rechnung.ui.components.StatusKind.SUCCESS)
            else InfoNote("Noch keine DATEV-Datei:\n" + problems.joinToString("\n") { "• $it" }, warning = true)

            TextButton(onClick = { set(DatevSettings(beraterNr = c.beraterNr, mandantNr = c.mandantNr)) }) { Text("Konten auf Standardwerte zurücksetzen") }
        }
    }
}

@Composable
private fun NumberField(label: String, value: String, hint: String? = null, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = { v -> onChange(v.filter(Char::isDigit).take(9)) },
        label = { Text(label) }, modifier = Modifier.fillMaxWidth(),
        supportingText = hint?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}

@Composable
private fun RadioRow(title: String, explanation: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().choiceRow(selected, onClick).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = null, modifier = Modifier.rowControl())
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(title)
            Text(explanation, style = MaterialTheme.typography.bodySmall)
        }
    }
}
