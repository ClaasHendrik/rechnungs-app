package de.chc.rechnung.ui.screens
import de.chc.rechnung.ui.components.Card
import de.chc.rechnung.ui.components.DatePickerField
import de.chc.rechnung.ui.components.InfoNote
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.IconButton
import de.chc.rechnung.ui.components.FilterChip
import de.chc.rechnung.ui.components.Switch

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import de.chc.rechnung.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.chc.rechnung.domain.TaxAdvisorExport
import de.chc.rechnung.print.InvoiceRenderDataLoader
import de.chc.rechnung.ui.ShareHelper
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.launch
import java.io.File
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.util.Locale

private val taxEur = NumberFormat.getCurrencyInstance(Locale.GERMANY)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun TaxAdvisorExportScreen(
    onBack: () -> Unit,
    onOpenInvoice: (Long) -> Unit = {},
    onOpenReceived: (Long) -> Unit = {},
    onOpenBackup: () -> Unit = {},
    onOpenDatev: () -> Unit = {},
    onOpenBelege: () -> Unit = {}
) {
    val app = rechnungApp()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val presets = remember { TaxAdvisorExport.presets() }
    val presetNames = listOf("Letzter Monat", "Letztes Quartal", "Dieses Jahr", "Letztes Jahr")
    var selectedPreset by remember { mutableIntStateOf(1) }
    var from by remember { mutableStateOf(presets[1].from) }
    var to by remember { mutableStateOf(presets[1].to) }
    var includePdfs by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var all by remember { mutableStateOf<List<TaxAdvisorExport.InvoiceBundle>?>(null) }
    LaunchedEffect(Unit) { all = TaxAdvisorExport.loadAll(app) }

    val dFmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    val period = remember(selectedPreset, from, to) {
        if (selectedPreset in presets.indices && presets[selectedPreset].from == from && presets[selectedPreset].to == to) presets[selectedPreset]
        else TaxAdvisorExport.Period(from, to, "${from}_bis_${to}")
    }
    val options = TaxAdvisorExport.Options(includePdfs = includePdfs)
    val summary = remember(all, period) { all?.let { TaxAdvisorExport.summarize(it, period, options) } }

    // 0.9.4: completeness check for the chosen period (step 2), recomputed when the period changes.
    var findings by remember { mutableStateOf<List<de.chc.rechnung.domain.HandoverCheck.Finding>?>(null) }
    LaunchedEffect(period) {
        findings = null
        findings = runCatching { de.chc.rechnung.domain.HandoverCheck.check(app, period) }.getOrDefault(emptyList())
    }

    /** The file, and what to say about invoices whose PDF is missing in it. */
    suspend fun build(): Pair<File, String?> {
        val file = ShareHelper.cacheFile(context, TaxAdvisorExport.fileName(period))
        val missing = TaxAdvisorExport.writeZip(app, period, options, file) { id -> InvoiceRenderDataLoader.renderPdf(app, id) }
        return file to TaxAdvisorExport.missingFiles(missing)
    }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri: Uri? ->
        if (uri != null) scope.launch {
            busy = true; message = null
            message = runCatching { val (f, missing) = build(); kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ShareHelper.copyTo(context, f, uri) }; listOfNotNull("Gespeichert: ${f.name}", missing).joinToString("\n") }
                .getOrElse { de.chc.rechnung.ui.components.failureText(it, "Export fehlgeschlagen", "Der Export hat nicht geklappt. Bitte versuchen Sie es noch einmal oder wählen Sie einen anderen Speicherort.") }
            busy = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Export für Steuerberater") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } }
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Eine ZIP-Datei mit Rechnungsausgangsliste, Positionen, Zahlungseingängen und Summen (CSV, öffnet in Excel) " +
                    "sowie allen Rechnungen als PDF.",
                style = MaterialTheme.typography.bodySmall
            )
            InfoNote(de.chc.rechnung.ui.legal.LegalTexts.NOTE_TAX_EXPORT)
            Text("1 · Zeitraum wählen", fontWeight = FontWeight.Bold)
            de.chc.rechnung.ui.components.ChoiceRow(
                presetNames.indices.toList(), selectedPreset.takeIf { it >= 0 }, { presetNames[it] },
                { i -> selectedPreset = i; from = presets[i].from; to = presets[i].to }, maxPerRow = 2
            )
            de.chc.rechnung.ui.components.FieldPair {
                DatePickerField("Von", from, enabled = !busy, modifier = Modifier.fillMaxWidth()) { from = it; selectedPreset = -1 }
                DatePickerField("Bis", to, enabled = !busy, modifier = Modifier.fillMaxWidth()) { to = it; selectedPreset = -1 }
            }
            if (to.isBefore(from)) Text("„Bis“ liegt vor „Von“.", color = MaterialTheme.colorScheme.error)

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Rechnungen als PDF beifügen", Modifier.weight(1f))
                Switch(checked = includePdfs, onCheckedChange = { includePdfs = it })
            }

            de.chc.rechnung.ui.components.AlignedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${period.from.format(dFmt)} – ${period.to.format(dFmt)}", fontWeight = FontWeight.Bold)
                    if (summary == null) Text("Wird berechnet …")
                    else {
                        Text("${de.chc.rechnung.ui.components.counted(summary.invoiceCount, "Rechnung", "Rechnungen")} · Brutto (ohne Stornos) ${taxEur.format(summary.grossTotal)}")
                        Text("${summary.paymentCount} Zahlungseingänge im Zeitraum")
                    }
                }
            }

            Text("2 · Vollständigkeit prüfen", fontWeight = FontWeight.Bold)
            val f = findings
            when {
                f == null -> Text("Wird geprüft …", style = MaterialTheme.typography.bodySmall)
                f.isEmpty() -> de.chc.rechnung.ui.components.StatusLabel("Alles vollständig – nichts gefunden, was fehlt.", de.chc.rechnung.ui.components.StatusKind.SUCCESS)
                else -> {
                    Text(
                        "Bitte vor dem Senden ansehen. Sie können trotzdem exportieren – die Hinweise helfen, Rückfragen zu vermeiden. Antippen öffnet den Eintrag.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    f.forEach { finding ->
                        val clickable = finding.invoiceId != null || finding.receivedId != null || finding.aboutBackup || finding.aboutDatev || finding.aboutBelege
                        Card(
                            Modifier.fillMaxWidth().then(
                                if (clickable) Modifier.clickable {
                                    when {
                                        finding.invoiceId != null -> onOpenInvoice(finding.invoiceId)
                                        finding.receivedId != null -> onOpenReceived(finding.receivedId)
                                        finding.aboutDatev -> onOpenDatev()
                                        finding.aboutBelege -> onOpenBelege()
                                        else -> onOpenBackup()
                                    }
                                } else Modifier
                            )
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                de.chc.rechnung.ui.components.StatusLabel(
                                    if (finding.level == de.chc.rechnung.domain.HandoverCheck.Level.WARNING) "Bitte prüfen" else "Hinweis",
                                    if (finding.level == de.chc.rechnung.domain.HandoverCheck.Level.WARNING) de.chc.rechnung.ui.components.StatusKind.WARNING else de.chc.rechnung.ui.components.StatusKind.INFO
                                )
                                Text(finding.text, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }

            Text("3 · An den Steuerberater senden", fontWeight = FontWeight.Bold)
            val canExport = !busy && !to.isBefore(from) && summary != null
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { saveLauncher.launch(TaxAdvisorExport.fileName(period)) }, enabled = canExport, modifier = Modifier.weight(1f)) {
                    Text("Als Datei speichern")
                }
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            busy = true; message = null
                            runCatching {
                                val (f, missing) = build()
                                message = missing
                                ShareHelper.share(context, f, "application/zip", "Rechnungsdaten ${period.from.format(dFmt)} – ${period.to.format(dFmt)}",
                                    "Anbei die Rechnungsdaten für den Zeitraum ${period.from.format(dFmt)} bis ${period.to.format(dFmt)}.")
                            }.onFailure { message = de.chc.rechnung.ui.components.failureText(it, "Export fehlgeschlagen", "Der Export hat nicht geklappt. Bitte versuchen Sie es noch einmal oder wählen Sie einen anderen Speicherort.") }
                            busy = false
                        }
                    },
                    enabled = canExport, modifier = Modifier.weight(1f)
                ) { Text("Per E-Mail senden") }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            // The buttons are often the last thing on the screen: what is said below them comes into view.
            val said = remember { BringIntoViewRequester() }
            message?.let { Text(it, Modifier.bringIntoViewRequester(said), style = MaterialTheme.typography.bodySmall) }
            LaunchedEffect(message) { if (message != null) { withFrameNanos { }; said.bringIntoView() } }
            val datev by app.settingsRepository.datevFlow.collectAsState(initial = null)
            Text(
                if (datev?.isConfigured == true) "Enthält DATEV-Dateien (Ordner „DATEV“, Vorschau – bitte mit Ihrem Steuerberater prüfen)."
                else "Ohne DATEV-Datei: Berater- und Mandantennummer fehlen noch. Die Listen (CSV) und PDFs sind trotzdem dabei.",
                style = MaterialTheme.typography.bodySmall
            )
            TextButton(onClick = onOpenDatev, materialDefaults = true) { Text("DATEV-Einstellungen") }
        }
    }
}
