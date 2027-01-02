package de.chc.rechnung.ui.screens
import androidx.compose.ui.semantics.Role
import de.chc.rechnung.ui.components.actionButton
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.components.AlertDialog
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.IconButton
import de.chc.rechnung.ui.components.Checkbox

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import de.chc.rechnung.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.chc.rechnung.BuildConfig
import de.chc.rechnung.R
import de.chc.rechnung.ui.components.rowControl
import de.chc.rechnung.ui.components.toggleRow
import de.chc.rechnung.ui.legal.LegalTexts
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.launch

// ------------------------------------------------------------------ first start

/**
 * Shown once before the app can be used (and again whenever [LegalTexts.VERSION]
 * is raised): three explicit confirmations, stored with date and text version.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConsentScreen(onAccepted: () -> Unit) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    var business by remember { mutableStateOf(false) }
    var terms by remember { mutableStateOf(false) }
    var responsibility by remember { mutableStateOf(false) }
    var showDoc by remember { mutableStateOf<LegalTexts.Doc?>(null) }

    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 720.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(R.drawable.kontor_lockup), contentDescription = "Kontor",
                    modifier = Modifier.height(64.dp)
                )
                Text(LegalTexts.WELCOME_TITLE, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                if (LegalTexts.IS_DRAFT) DraftBanner()
                Text(LegalTexts.WELCOME_TEXT, style = MaterialTheme.typography.bodyLarge)
                ConsentCheck(business, { business = it }, LegalTexts.CONFIRM_BUSINESS)
                ConsentCheck(terms, { terms = it }, LegalTexts.CONFIRM_TERMS)
                Column(verticalArrangement = Arrangement.spacedBy(de.chc.rechnung.ui.components.Gap.s)) {
                    OutlinedButton(onClick = { showDoc = LegalTexts.TERMS }, modifier = Modifier.actionButton()) { Text("Nutzungsbedingungen lesen") }
                    OutlinedButton(onClick = { showDoc = LegalTexts.PRIVACY }, modifier = Modifier.actionButton()) { Text("Datenschutzhinweis") }
                }
                ConsentCheck(responsibility, { responsibility = it }, LegalTexts.CONFIRM_RESPONSIBILITY)
                Button(
                    onClick = {
                        scope.launch {
                            app.settingsRepository.saveConsent(LegalTexts.VERSION)
                            onAccepted()
                        }
                    },
                    enabled = business && terms && responsibility,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                ) { Text("Weiter") }
                Text(
                    "Ihre Bestätigung wird mit Datum und Textfassung nur auf diesem Gerät gespeichert (und in Ihren Datensicherungen).",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
    showDoc?.let { doc ->
        AlertDialog(
            onDismissRequest = { showDoc = null },
            title = { Text(doc.title) },
            text = { Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) { Text(doc.body, style = MaterialTheme.typography.bodySmall) } },
            confirmButton = { TextButton(onClick = { showDoc = null }) { Text("Schließen") } }
        )
    }
}

@Composable
private fun ConsentCheck(checked: Boolean, onChange: (Boolean) -> Unit, text: String) {
    Row(
        Modifier.fillMaxWidth().toggleRow(checked, Role.Checkbox, onChange).padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        Checkbox(checked = checked, onCheckedChange = null, modifier = Modifier.rowControl())
        Spacer(Modifier.width(8.dp))
        Text(text, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun DraftBanner() {
    Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.small) {
        Text(LegalTexts.DRAFT_NOTE, Modifier.padding(10.dp), style = MaterialTheme.typography.labelLarge)
    }
}


// ------------------------------------------------------------------ "Rechtliches & Über die App"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LegalScreen(onBack: () -> Unit, onOpenDoc: (String) -> Unit) {
    val app = rechnungApp()
    val consent by app.settingsRepository.consentInfoFlow.collectAsState(initial = null)
    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Rechtliches & Über die App") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück") } }
        )
    }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (LegalTexts.IS_DRAFT) DraftBanner()
            LegalTexts.ALL.forEach { doc -> LegalNavCard(doc.title, null) { onOpenDoc(doc.id) } }
            LegalNavCard("Open-Source-Lizenzen", "Verwendete Bibliotheken und ihre Lizenzen") { onOpenDoc("licenses") }
            HorizontalDivider(Modifier.padding(vertical = 6.dp))
            Text("Über die App", fontWeight = FontWeight.Bold)
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(R.drawable.kontor_lockup), contentDescription = "Kontor",
                modifier = Modifier.height(48.dp)
            )
            Text("Version ${BuildConfig.VERSION_NAME}")
            Text("Sicherheitsupdates: kostenlos mindestens bis ${LegalTexts.Provider.SUPPORT_END}", style = MaterialTheme.typography.bodySmall)
            Text("Sicherheitslücken melden: ${LegalTexts.Provider.SECURITY_EMAIL}", style = MaterialTheme.typography.bodySmall)
            Text(
                "Ihre Bestätigung beim ersten Start: " + (consent ?: "noch nicht erteilt"),
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                "Datenhaltung: Alle Daten liegen nur auf diesem Gerät. Die App hat keine Internetberechtigung und überträgt nichts an den Anbieter.",
                style = MaterialTheme.typography.bodySmall
            )
            HorizontalDivider(Modifier.padding(vertical = 6.dp))
            Text("Tastenkürzel (mit Tastatur)", fontWeight = FontWeight.Bold)
            SHORTCUT_HELP.forEach { (keys, what) ->
                Row {
                    Text(keys, Modifier.width(150.dp), fontWeight = FontWeight.Medium)
                    Text(what)
                }
            }
        }
    }
}

val SHORTCUT_HELP = listOf(
    "Strg + S" to "Speichern",
    "Strg + N" to "Neu (Rechnung, Kunde, Artikel – je nach Liste)",
    "Strg + P" to "Vorschau / Drucken",
    "Strg + F" to "Suchen",
    "Esc" to "Zurück / Detail schließen",
    "Enter" to "Nächstes Feld",
    "Strg + Enter" to "Nächstes Feld (in mehrzeiligen Feldern)",
    "Tab / Umschalt + Tab" to "Nächstes / vorheriges Feld"
)

@Composable
private fun LegalNavCard(title: String, subtitle: String?, onClick: () -> Unit) {
    de.chc.rechnung.ui.components.AlignedCard(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold)
                subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LegalDocScreen(docId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val doc = LegalTexts.byId(docId)
    val title = doc?.title ?: "Open-Source-Lizenzen"
    val body = doc?.body ?: remember { licensesText(context) }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(title) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück") } }
        )
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState())) {
            if (doc != null && LegalTexts.IS_DRAFT) { DraftBanner(); Spacer(Modifier.height(10.dp)) }
            SelectionContainer {
                Text(body, style = MaterialTheme.typography.bodyMedium, lineHeight = if (doc == null) 16.sp else 22.sp)
            }
        }
    }
}

private val LIBRARIES = listOf(
    "AndroidX (Core, Activity, Lifecycle, Navigation, Room, DataStore, WorkManager, DocumentFile) – Google LLC",
    "Jetpack Compose (UI, Material 3, Material Icons) – Google LLC",
    "Kotlin Standard Library – JetBrains s.r.o.",
    "kotlinx.coroutines – JetBrains s.r.o.",
    "Guava ListenableFuture (über WorkManager) – Google LLC",
    "PdfBox-Android (PDF/A-3, ZUGFeRD) – Tom Roush, auf Basis von Apache PDFBox – The Apache Software Foundation",
    "Okio – Square, Inc."
)

/** Bouncy Castle (pulled in by PdfBox-Android) is MIT-licensed, not Apache: its notice must ship with the app. */
private const val BOUNCY_CASTLE_LICENSE = """Copyright (c) 2000-2022 The Legion of the Bouncy Castle Inc. (https://www.bouncycastle.org)

Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation files (the "Software"), to deal in the Software without restriction, including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE."""

internal fun licensesText(context: android.content.Context): String {
    val apache = runCatching { context.resources.openRawResource(R.raw.apache_license_2_0).bufferedReader().use { it.readText() } }.getOrDefault("")
    return buildString {
        append("Diese App verwendet folgende Open-Source-Bibliotheken, alle unter der Apache License, Version 2.0:\n\n")
        LIBRARIES.forEach { append("• ").append(it).append('\n') }
        append("• Schrift Yellowtail – Astigmatic (Brian J. Bonislawsky) (Begrüßung im Stil „Drive-In“)\n")
        // Trial: this file exists only in builds with -Pbilling (app/src/billing).
        runCatching { context.assets.open("licenses/Google-Play-Billing.txt").bufferedReader().use { it.readText() } }.getOrNull()?.let { append(it) }
        append("\nUnter der MIT-Lizenz (Text unten):\n\n")
        append("• Bouncy Castle (Verschlüsselungsbausteine, über PdfBox-Android) – The Legion of the Bouncy Castle Inc.\n")
        append("\nUnter der BSD-Lizenz, 3 Klauseln (Text unten):\n\n")
        append("• Protocol Buffers – Google LLC – BSD-Lizenz (3 Klauseln)\n")
        append("\nFarbprofil sRGB2014 – International Color Consortium (frei verwendbar und weitergebbar)\n")
        append("\nSchriften unter der SIL Open Font License, Version 1.1:\n\n")
        append("• DM Sans – The DM Sans Project Authors\n• DM Mono – The DM Mono Project Authors\n")
        append("• Atkinson Hyperlegible – Braille Institute of America, Inc.\n")
        append("• Fredoka – The Fredoka Project Authors (Stil „Klare Linie“)\n")
        append("• Cormorant – The Cormorant Project Authors (Stil „Nordlicht Noir“)\n")
        append("• Nunito – The Nunito Project Authors (Stil „Klare Linie“)\n")
        append("• Jost – The Jost Project Authors (Stil „Nordlicht Noir“)\n")
        append("• Roboto Condensed – The Roboto Project Authors (Stil „Drive-In“)\n")
        append("• Exo 2 – The Exo 2 Project Authors (Stil „Anstoß“)\n")
        append("• Titan One – Rodrigo Fuenzalida (Stil „Drive-In“)\n")
        append("• Passion One – Fontstage (Stil „Schutzraum“)\n")
        append("• Saira – The Saira Project Authors (Stile „Werk 17“ und „Schutzraum“)\n")
        append("• Titillium Web – Accademia di Belle Arti di Urbino (Stil „Anstoß“)\n")
        append("• Rajdhani – Indian Type Foundry (Stil „Neon Nights“)\n")
        append("• Roboto Mono – The Roboto Mono Project Authors (Beträge im Stil „Drive-In“)\n")
        append("• Share Tech Mono – Carrois Type Design, Ralph du Carrois (Beträge in den Stilen „Werk 17“ und „Schutzraum“)\n")
        append("• Teko – The Teko Project Authors (Kennzahlen im Stil „Anstoß“)\n")
        append("• Comic Neue – The Comic Neue Project Authors (Begrüßung im Stil „Klare Linie“)\n")
        append("• Cinzel – The Cinzel Project Authors (Begrüßung im Stil „Nordlicht Noir“)\n")
        append("• Saira Stencil One – The Saira Stencil Project Authors (Begrüßung im Stil „Werk 17“)\n")
        append("• Monoton – Vernon Adams (Begrüßung im Stil „Neon Nights“)\n")
        append("• Liberation Sans (Ersatzschrift in PdfBox-Android) – Google Corporation, Red Hat, Inc.\n")
        append("\nPdfBox-Android enthält außerdem Schriftmaße und Zeichenlisten von Adobe und Daten des Unicode-Konsortiums " +
            "(Hinweise und Lizenzen unten).\n")
        // 722: PLZ directory (assets/plz) – attribution required by CC BY 4.0 and ODbL.
        append("\nPLZ-Verzeichnis (Deutschland, Österreich, Schweiz), zusammengeführt aus:\n\n")
        append("• GeoNames (geonames.org), Postleitzahlen – Lizenz: Creative Commons Namensnennung 4.0 (CC BY 4.0)\n")
        append("• OpenPLZ API (openplzapi.org): Deutschland auf Basis von OpenStreetMap – © OpenStreetMap-Mitwirkende, " +
            "Lizenz: Open Database License (ODbL) 1.0; Österreich: Statistik Austria; Schweiz: Bundesamt für Landestopografie swisstopo\n")
        append("Das daraus erstellte PLZ-Verzeichnis in dieser App steht ebenfalls unter der Open Database License (ODbL) 1.0 " +
            "(opendatacommons.org/licenses/odbl/1-0/). Es liegt als Textdatei im App-Paket (assets/plz).\n")
        append("\n").append(apache)
        append("\n\nMIT-Lizenz (Bouncy Castle):\n\n").append(BOUNCY_CASTLE_LICENSE)
        // Carried inside DataStore, which itself is Apache 2.0.
        runCatching { context.assets.open("licenses/BSD-Protocol-Buffers.txt").bufferedReader().use { it.readText() } }.getOrNull()
            ?.let { append("\n\nBSD-Lizenz, 3 Klauseln (Protocol Buffers):\n\n").append(it) }
        // 729 (review M6): Apache 2.0 §4(d) – the NOTICE of PdfBox/PDFBox, plus the Adobe and Unicode data licences.
        runCatching { context.assets.open("licenses/PdfBox-Android-NOTICE.txt").bufferedReader().use { it.readText() } }.getOrNull()
            ?.let { append("\n\n").append(it) }
        listOf("licenses/OFL-DM-Sans.txt", "licenses/OFL-Atkinson-Hyperlegible.txt", "licenses/OFL-Fredoka.txt", "licenses/OFL-Cormorant.txt", "licenses/OFL-Titan-One.txt", "licenses/OFL-Passion-One.txt", "licenses/OFL-Saira.txt", "licenses/OFL-Roboto-Mono.txt", "licenses/OFL-Share-Tech-Mono.txt", "licenses/OFL-Teko.txt", "licenses/OFL-Comic-Neue.txt", "licenses/OFL-Cinzel.txt", "licenses/OFL-Saira-Stencil-One.txt", "licenses/OFL-Monoton.txt", "licenses/OFL-Titillium-Web.txt", "licenses/OFL-Rajdhani.txt", "licenses/OFL-Nunito.txt", "licenses/OFL-Jost.txt", "licenses/OFL-Roboto-Condensed.txt", "licenses/OFL-Exo-2.txt").forEach { f ->
            runCatching { context.assets.open(f).bufferedReader().use { it.readText() } }.getOrNull()?.let { append("\n\n").append(it) }
        }
    }
}
