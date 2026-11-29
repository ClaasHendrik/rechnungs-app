package de.chc.rechnung.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
fun KleinunternehmerLimitCard(refreshKey: Any?, onlyWhenWarning: Boolean, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val app = rechnungApp()
    var status by remember { mutableStateOf<KleinunternehmerLimit.Status?>(null) }
    LaunchedEffect(refreshKey) { status = KleinunternehmerLimit.compute(app.database) }
    val s = status ?: return
    if (onlyWhenWarning && !s.warn) return
    val danger = s.nextYearAtRisk || s.lastYearExceeded
    Card(
        modifier.fillMaxWidth().let { if (onClick != null) it.clickable(onClick = onClick) else it },
        colors = CardDefaults.cardColors(
            containerColor = if (s.warn) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
            Text(
                "Vorjahr ${s.year - 1}: ${eur0.format(s.lastYear)}" +
                    if (s.lastYearExceeded) " – über 25.000 €: Die Regelung gilt ${s.year} voraussichtlich nicht. Bitte mit Ihrer Steuerberatung klären." else "",
                style = MaterialTheme.typography.bodySmall
            )
            Text("Gezählt werden nur Rechnungen in dieser App (ohne Entwürfe).", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
