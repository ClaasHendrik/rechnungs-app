package de.chc.rechnung.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.chc.rechnung.ui.components.actionButton

/**
 * 747 (block 2): shown instead of an editor while the subscription has ended ([de.chc.rechnung.domain.Abo.readOnly]).
 * Calm, no red, no price: says what still works and that nothing is lost.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NurLesenScreen(onBack: () -> Unit) {
    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Nur noch Lesen") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } }
        )
    }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp).widthIn(max = 640.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Ihr Kontor-Abo ist beendet.", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("Ihre Daten bleiben vollständig erhalten. Das geht weiterhin:")
            Text(
                "• Rechnungen, Angebote, Kunden und Artikel ansehen\n" +
                    "• PDFs öffnen, drucken und teilen\n" +
                    "• Export für den Steuerberater\n" +
                    "• Datensicherung erstellen und zurückspielen"
            )
            Text("Neues anlegen und Ändern ist wieder möglich, sobald Sie Ihr Abo verlängern.")
            Button(onClick = onBack, modifier = Modifier.actionButton()) { Text("Zurück") }
        }
    }
}
