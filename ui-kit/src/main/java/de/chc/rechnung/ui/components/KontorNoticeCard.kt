package de.chc.rechnung.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Why Kontor can't be used: not installed, or installed but not answering (older or other edition). */
enum class KontorAbsence { MISSING, NOT_ANSWERING }

/**
 * The one "ohne Kontor" notice shared by all extra apps (navigation storyboard, proposal 3, Claas 19.12.2026):
 * same card, same wording, same button everywhere. [title] and [missingText] default to the wording for apps that keep
 * their data in Kontor; the Scanner (works alone) passes its own, naming only what is missing. [stillPossible] adds
 * what still works until Kontor is there (e.g. "Bis dahin können Sie Ihre Belege ansehen …").
 */
@Composable
fun KontorNoticeCard(
    appName: String,
    absence: KontorAbsence,
    onInstall: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    title: String = "$appName arbeitet zusammen mit Kontor",
    missingText: String = "$appName speichert alles in Kontor – so ist alles in einer Datensicherung. Bitte installieren Sie Kontor.",
    stillPossible: String? = null,
) {
    Card(modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontWeight = FontWeight.Bold)
            val body = when (absence) {
                KontorAbsence.MISSING -> missingText
                KontorAbsence.NOT_ANSWERING -> "Kontor ist installiert, antwortet aber nicht – vielleicht eine ältere oder eine andere " +
                    "Ausgabe (z. B. eine Testversion). Bitte aktualisieren Sie Kontor oder installieren Sie beide Apps aus derselben Quelle."
            }
            Text(listOfNotNull(body, stillPossible).joinToString(" "), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onInstall) {
                Text(if (absence == KontorAbsence.MISSING) "Kontor installieren" else "Kontor aktualisieren")
            }
        }
    }
}
