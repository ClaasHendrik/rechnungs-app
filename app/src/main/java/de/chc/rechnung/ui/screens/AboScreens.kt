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
import de.chc.rechnung.ui.components.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.chc.rechnung.ui.components.actionButton

/**
 * 747 (Claas 17.12.): shown instead of the customer editor when the free version's customers are used up.
 * Calm, no red, no price: says what still works and that nothing is lost.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KostenlosGrenzeScreen(onBack: () -> Unit, text: String = de.chc.rechnung.domain.Kostenlos.KUNDEN_TEXT) {
    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Kostenloses Kontor") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } }
        )
    }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp).widthIn(max = 640.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(text)
            Text("Ohne Grenze bleiben auch ohne Abo: Angebote, Aufträge, Artikel & Leistungen, Export und Datensicherung.",
                style = MaterialTheme.typography.bodySmall)
            Button(onClick = onBack, modifier = Modifier.actionButton()) { Text("Zurück") }
        }
    }
}

/** 747: one calm line on the Start page in the free version – how many customers are still free. Nothing with the Abo. */
@Composable
fun KostenlosHinweis(refreshKey: Any?) {
    if (!de.chc.rechnung.domain.Kostenlos.aktiv) return
    val app = de.chc.rechnung.ui.rechnungApp()
    val used by androidx.compose.runtime.produceState<Int?>(null, refreshKey, de.chc.rechnung.domain.Abo.stand) {
        value = de.chc.rechnung.domain.Kostenlos.kunden(app)
    }
    val n = used ?: return
    Text(kostenlosText(n), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

fun kostenlosText(usedCustomers: Int): String {
    val max = de.chc.rechnung.domain.Kostenlos.KUNDEN
    val je = de.chc.rechnung.domain.Kostenlos.RECHNUNGEN_JE_KUNDE
    val free = (max - usedCustomers).coerceAtLeast(0)
    return when (free) {
        0 -> "Kostenloses Kontor: $max von $max Kunden angelegt, je Kunde $je Rechnungen."
        1 -> "Kostenloses Kontor: noch 1 von $max Kunden frei, je Kunde $je Rechnungen."
        else -> "Kostenloses Kontor: noch $free von $max Kunden frei, je Kunde $je Rechnungen."
    }
}
