package de.chc.rechnung.ui.screens

import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import de.chc.rechnung.Modules
import de.chc.rechnung.domain.KleinunternehmerLimit
import de.chc.rechnung.domain.NumberFormats
import de.chc.rechnung.ui.components.AlignedCard
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.Gap
import de.chc.rechnung.ui.components.IconButton
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.Switch
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale

/**
 * 745: Mehr › Zusatzbereiche. Parts of Kontor that not every business needs can be switched off here;
 * switching off only hides them – stored data stays, is backed up and still goes into the tax-adviser export.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZusatzbereicheScreen(onBack: () -> Unit) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    var hasData by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { hasData = Modules.hasBelegeData(app) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Zusatzbereiche") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } }
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Kontor ist zuerst für Ihre Rechnungen da. Bereiche, die nicht jeder Betrieb braucht, schalten Sie hier ein oder aus.",
                style = MaterialTheme.typography.bodyMedium
            )
            AlignedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Belege & Ausgaben", fontWeight = FontWeight.Bold)
                            Text("Kassenbons, Quittungen und Kontoauszüge fotografieren und für den Steuerberater sammeln.", style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(checked = Modules.belege, onCheckedChange = { on -> scope.launch { Modules.setBelege(app, on) } })
                    }
                    Text(
                        if (Modules.belege) "Eingeschaltet: „Beleg erfassen“ auf der Startseite und „Belege & Ausgaben“ unter Geld."
                        else "Ausgeschaltet: der Bereich ist ausgeblendet.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (hasData) Text(
                        "Es sind schon Belege gespeichert. Ausschalten blendet den Bereich nur aus – die Belege bleiben gespeichert, " +
                            "sind in der Datensicherung und gehen weiter in den Export für den Steuerberater.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            // 758: the separate Kontor apps – one calm list, „Öffnen“ where installed (no store links, no nagging).
            val context = androidx.compose.ui.platform.LocalContext.current
            val installed = remember { de.chc.rechnung.verbund.ModuleApps.all.associateWith { de.chc.rechnung.verbund.ModuleApps.installed(context, it) != null } }
            Text("Zusatz-Apps", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
            Text(
                "Eigene Apps, die mit Kontor zusammenarbeiten. Sie teilen Kunden, Rechnungen und Einstellungen mit Kontor, " +
                    "damit Sie nichts doppelt eingeben.",
                style = MaterialTheme.typography.bodyMedium
            )
            de.chc.rechnung.verbund.ModuleApps.all.forEach { m ->
                AlignedCard(Modifier.fillMaxWidth()) {
                    // Phone: the button below the text, so the description keeps the full width.
                    val open: (@Composable () -> Unit)? = if (installed[m] == true) {
                        { de.chc.rechnung.ui.components.OutlinedButton(onClick = { de.chc.rechnung.verbund.ModuleApps.open(context, m) }) { Text("Öffnen") } }
                    } else null
                    val text: @Composable () -> Unit = {
                        Text(m.name, fontWeight = FontWeight.Bold)
                        Text(m.what, style = MaterialTheme.typography.bodySmall)
                        if (installed[m] != true) Text("Nicht installiert", style = MaterialTheme.typography.bodySmall, color = de.chc.rechnung.ui.theme.AppColors.current.subtle)
                    }
                    val padding = Modifier.padding(horizontal = Gap.cardBleed, vertical = 12.dp)
                    if (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 600) Column(padding.fillMaxWidth()) {
                        text()
                        open?.invoke()
                    } else Row(padding, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { text() }
                        open?.invoke()
                    }
                }
            }
            // Storyboard proposal 1 (Claas 19.12.2026): where „Beleg erfassen“, „Zeit erfassen“ and the areas open. Default: in the app.
            if (installed.values.any { it }) {
                val MA = de.chc.rechnung.verbund.ModuleApps
                AlignedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(horizontal = Gap.cardBleed, vertical = 12.dp).selectableGroup(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Wenn die Zusatz-App da ist", fontWeight = FontWeight.Bold)
                        Text("Gilt für „Beleg erfassen“ und „Zeit erfassen“ auf der Startseite und für die Bereiche unter Geld und Verkauf.",
                            style = MaterialTheme.typography.bodySmall)
                        listOf(true to "in der App öffnen", false to "in Kontor bleiben").forEach { (inApp, label) ->
                            Row(
                                Modifier.fillMaxWidth().selectable(selected = MA.openInApp == inApp, role = androidx.compose.ui.semantics.Role.RadioButton,
                                    onClick = { scope.launch { MA.setOpenInApp(app, inApp) } }).padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                androidx.compose.material3.RadioButton(selected = MA.openInApp == inApp, onClick = null)
                                Text(label, modifier = Modifier.padding(start = 12.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 745, level A of "Umstieg auf Kontor": everything a business needs to switch mid-year – continue its invoice numbers,
 * tell Kontor the turnover made before (Kleinunternehmer limit), and enter open old invoices one after another.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UmstiegScreen(
    onBack: () -> Unit,
    onImportInvoices: () -> Unit,
    onOpenNumberFormats: () -> Unit,
    onOpenContacts: () -> Unit,
    onImportFile: (String) -> Unit = {}
) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    val settings by app.settingsRepository.settingsFlow.collectAsState(initial = null)
    val year = remember { LocalDate.now().year }
    val eur = remember { NumberFormat.getCurrencyInstance(Locale.GERMANY) }

    var lastNumberText by remember { mutableStateOf("") }
    val lastFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    val thisFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    val lastYearFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    var numberNote by remember { mutableStateOf<String?>(null) }
    var thisYearText by remember { mutableStateOf("") }
    var lastYearText by remember { mutableStateOf("") }
    var turnoverNote by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        thisYearText = app.settingsRepository.uiChoice(KleinunternehmerLimit.beforeKontorKey(year), "").first()
        lastYearText = app.settingsRepository.uiChoice(KleinunternehmerLimit.beforeKontorKey(year - 1), "").first()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Umstieg auf Kontor") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } }
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Sie haben bisher auf Papier, mit Word, Excel oder einem anderen Programm geschrieben? Mit diesen drei Schritten " +
                    "macht Kontor nahtlos dort weiter, wo Sie aufgehört haben – auch mitten im Jahr.",
                style = MaterialTheme.typography.bodyMedium
            )

            // 1. Continue the invoice numbers.
            val s = settings
            AlignedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("1. Rechnungsnummern fortsetzen", fontWeight = FontWeight.Bold)
                    if (s != null) {
                        val yearly = NumberFormats.invoice(s).restartsYearly
                        Text("Ihre nächste Rechnung in Kontor bekommt zurzeit die Nummer ${s.previewNextInvoiceNumber(year)}.", style = MaterialTheme.typography.bodyMedium)
                        OutlinedTextField(
                            value = lastNumberText,
                            onValueChange = { v -> lastNumberText = v.filter { it.isDigit() }.take(6); numberNote = null },
                            label = { Text(if (yearly) "Laufende Nummer Ihrer letzten Rechnung $year" else "Laufende Nummer Ihrer letzten Rechnung") },
                            supportingText = { Text("Nur die Zahl, die hochgezählt wird – bei „$year-042“ also 42.") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth().then(Modifier.focusRequester(lastFocus))
                        )
                        val last = lastNumberText.toIntOrNull()
                        if (last != null && last >= 1) {
                            val after = s.copy(nextInvoiceSequence = last + 1, numberSequenceYear = year)
                            Text("Dann bekommt Ihre nächste Rechnung die Nummer ${after.previewNextInvoiceNumber(year)}.", style = MaterialTheme.typography.bodySmall)
                        }
                        de.chc.rechnung.ui.components.GreyButton("Nummer übernehmen",
                            de.chc.rechnung.ui.components.openPoints(((lastNumberText.toIntOrNull() ?: 0) < 1) to de.chc.rechnung.ui.components.OpenPoint("Laufende Nummer", lastFocus)),
                            {
                                val n = lastNumberText.toIntOrNull() ?: return@GreyButton
                                scope.launch {
                                    app.settingsRepository.save(s.copy(nextInvoiceSequence = n + 1, numberSequenceYear = year))
                                    numberNote = "Übernommen. Kontor zählt ab ${n + 1} weiter."
                                    lastNumberText = ""
                                }
                            }, Modifier.fillMaxWidth())
                        numberNote?.let { Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall) }
                        Text(
                            "Kontor vergibt nie eine Nummer, die es schon gibt. Sah Ihre Nummer bisher anders aus (z. B. „RE-0815“), " +
                                "stellen Sie das Format unter Nummernformate ein.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedButton(onClick = onOpenNumberFormats, modifier = Modifier.fillMaxWidth()) { Text("Nummernformate öffnen") }
                    }
                }
            }

            // 2. Turnover before Kontor (Kleinunternehmer limit).
            AlignedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("2. Umsatz vor Kontor", fontWeight = FontWeight.Bold)
                    Text(
                        "Für die Kleinunternehmer-Grenze zählt der ganze Jahresumsatz – auch was Sie vor Kontor eingenommen haben. " +
                            "Tragen Sie hier die Summe Ihrer Rechnungen ohne Kontor ein (netto).",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = thisYearText, onValueChange = { thisYearText = it; turnoverNote = null },
                        label = { Text("Umsatz $year vor Kontor (€)") }, singleLine = true,
                        isError = thisYearText.isNotBlank() && KleinunternehmerLimit.parseAmount(thisYearText) == null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth().then(Modifier.focusRequester(thisFocus))
                    )
                    OutlinedTextField(
                        value = lastYearText, onValueChange = { lastYearText = it; turnoverNote = null },
                        label = { Text("Umsatz ${year - 1} vor Kontor (€)") }, singleLine = true,
                        isError = lastYearText.isNotBlank() && KleinunternehmerLimit.parseAmount(lastYearText) == null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth().then(Modifier.focusRequester(lastYearFocus))
                    )
                    val okThis = thisYearText.isBlank() || KleinunternehmerLimit.parseAmount(thisYearText) != null
                    val okLast = lastYearText.isBlank() || KleinunternehmerLimit.parseAmount(lastYearText) != null
                    de.chc.rechnung.ui.components.GreyButton("Umsatz übernehmen",
                        de.chc.rechnung.ui.components.openPoints((!okThis) to de.chc.rechnung.ui.components.OpenPoint("Umsatz $year als Betrag, z. B. 12500", thisFocus), (!okLast) to de.chc.rechnung.ui.components.OpenPoint("Umsatz ${year - 1} als Betrag, z. B. 12500", lastYearFocus)),
                        {
                            scope.launch {
                                fun clean(t: String) = KleinunternehmerLimit.parseAmount(t)?.toPlainString() ?: ""
                                app.settingsRepository.setUiChoice(KleinunternehmerLimit.beforeKontorKey(year), clean(thisYearText))
                                app.settingsRepository.setUiChoice(KleinunternehmerLimit.beforeKontorKey(year - 1), clean(lastYearText))
                                val st = KleinunternehmerLimit.compute(app)
                                turnoverNote = "Übernommen. Umsatz $year jetzt zusammen: ${eur.format(st.thisYear)}."
                            }
                        }, Modifier.fillMaxWidth())
                    turnoverNote?.let { Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall) }
                    Text(
                        "Haben Sie für ein Jahr hier einen Betrag eingetragen, zählen alte Rechnungen aus Schritt 3 für dieses Jahr " +
                            "nicht noch einmal mit. Leer lassen, wenn Sie lieber alle alten Rechnungen einzeln eingeben.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            // 3. Open old invoices, one after another.
            AlignedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("3. Offene alte Rechnungen übernehmen", fontWeight = FontWeight.Bold)
                    Text(
                        "Rechnungen, die noch nicht bezahlt sind, tragen Sie mit Kunde, Nummer, Datum und Betrag ein – auf Wunsch mit " +
                            "Foto des Originals. Mit „Speichern und nächste“ geht es ohne Umweg zur nächsten. Danach sehen Sie sie bei den " +
                            "offenen Posten und können Zahlungen und Mahnungen wie gewohnt erfassen.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(onClick = onImportInvoices, modifier = Modifier.fillMaxWidth()) { Text("Alte Rechnungen eingeben") }
                    Text("Ihre Kunden stehen schon im Telefonbuch? Dann übernehmen Sie sie von dort.", style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = onOpenContacts, modifier = Modifier.fillMaxWidth()) { Text("Kunden aus Kontakten übernehmen") }
                }
            }

            // 747 (module session, block 1): level B – lists from Excel or CSV.
            AlignedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Aus Excel oder CSV übernehmen", fontWeight = FontWeight.Bold)
                    Text(
                        "Sie haben Ihre Kunden, Artikel oder offenen Rechnungen schon in einer Liste? Dann übernehmen Sie sie auf einmal. " +
                            "Vor dem Speichern sehen Sie jede Zeile; was es schon gibt, wird nicht überschrieben.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedButton(onClick = { onImportFile("KUNDEN") }, modifier = Modifier.fillMaxWidth()) { Text("Kunden aus Liste übernehmen") }
                    OutlinedButton(onClick = { onImportFile("ARTIKEL") }, modifier = Modifier.fillMaxWidth()) { Text("Artikel & Leistungen aus Liste übernehmen") }
                    OutlinedButton(onClick = { onImportFile("RECHNUNGEN") }, modifier = Modifier.fillMaxWidth()) { Text("Offene Rechnungen aus Liste übernehmen") }
                }
            }
        }
    }
}
