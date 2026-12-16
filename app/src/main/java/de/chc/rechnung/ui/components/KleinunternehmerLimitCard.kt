package de.chc.rechnung.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.material3.Switch
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.launch
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.chc.rechnung.domain.KleinunternehmerLimit
import de.chc.rechnung.ui.rechnungApp
import java.text.NumberFormat
import java.util.Locale

private val eur0: NumberFormat = NumberFormat.getCurrencyInstance(Locale.GERMANY).apply { maximumFractionDigits = 0 }

/**
 * Turnover against the § 19 UStG limits (see [KleinunternehmerLimit]). [onlyWhenWarning]
 * (Rechnungen list) shows it only from 80 % of the 25,000 € limit; Optionen always shows it.
 * [refreshKey] recomputes it, e.g. when the invoice list changes.
 */
@Composable
fun KleinunternehmerLimitCard(refreshKey: Any?, onlyWhenWarning: Boolean, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, offerProjection: Boolean = false) {
    val app = rechnungApp()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val settings by app.settingsRepository.settingsFlow.collectAsState(initial = null)
    var status by remember { mutableStateOf<KleinunternehmerLimit.Status?>(null) }
    LaunchedEffect(refreshKey) { status = KleinunternehmerLimit.compute(app.database) }
    val s = status ?: return
    if (onlyWhenWarning && !s.warn) return
    val danger = s.nextYearAtRisk || s.lastYearExceeded
    de.chc.rechnung.ui.components.AlignedCard(
        modifier.fillMaxWidth().let { if (onClick != null) it.clickable(onClick = onClick) else it },
        colors = CardDefaults.cardColors(
            containerColor = if (s.warn) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(Modifier.padding(horizontal = Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Kleinunternehmer-Grenze (§ 19 UStG)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
            Text("Umsatz ${s.year} bisher: ${eur0.format(s.thisYear)} von ${eur0.format(KleinunternehmerLimit.NEXT_YEAR_LIMIT)}", style = MaterialTheme.typography.bodyMedium)
            LinearProgressIndicator(
                progress = { s.shareOfNextYearLimit.toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
                color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
            Text(
                when {
                    s.currentYearExceeded -> "Über 100.000 € in diesem Jahr: Die Kleinunternehmer-Regelung endet sofort. Bitte sprechen Sie umgehend mit Ihrer Steuerberatung."
                    s.nextYearAtRisk -> "Über 25.000 €: Ab ${s.year + 1} gilt die Kleinunternehmer-Regelung voraussichtlich nicht mehr. Bitte mit Ihrer Steuerberatung klären."
                    s.warn && !s.lastYearExceeded -> "Sie nähern sich der Grenze. Bleibt der Umsatz ${s.year} unter 25.000 €, gilt die Regelung auch ${s.year + 1}."
                    else -> "Bleibt der Umsatz ${s.year} unter 25.000 €, gilt die Regelung auch ${s.year + 1}. In diesem Jahr endet sie erst über 100.000 €."
                },
                style = MaterialTheme.typography.bodySmall
            )
            // 0.7.2: optional crude projection to 31 December (Home screen), shown or hidden by the user.
            val projection = KleinunternehmerLimit.projection(s)
            if (offerProjection && projection != null) {
                val show = settings?.showLimitProjection == true
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Switch(checked = show, onCheckedChange = { v -> scope.launch { settings?.let { app.settingsRepository.save(it.copy(showLimitProjection = v)) } } })
                    Text("Hochrechnung bis Jahresende anzeigen", style = MaterialTheme.typography.bodySmall)
                }
                if (show) {
                    Text(
                        "Hochrechnung ${s.year}: ca. ${eur0.format(projection)} – wenn es im Rest des Jahres im gleichen Tempo weitergeht wie bisher. " +
                            "Grobe Schätzung, Saisongeschäft wird nicht berücksichtigt.",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (projection > KleinunternehmerLimit.NEXT_YEAR_LIMIT) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                "Vorjahr ${s.year - 1}: ${eur0.format(s.lastYear)}" +
                    if (s.lastYearExceeded) " – über 25.000 €: Die Regelung gilt ${s.year} voraussichtlich nicht. Bitte mit Ihrer Steuerberatung klären." else "",
                style = MaterialTheme.typography.bodySmall
            )
            Text("Gezählt werden nur Rechnungen in dieser App (ohne Entwürfe).", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
