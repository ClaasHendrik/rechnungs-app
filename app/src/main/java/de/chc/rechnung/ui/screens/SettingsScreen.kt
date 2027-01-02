package de.chc.rechnung.ui.screens

import androidx.compose.ui.semantics.Role
import de.chc.rechnung.ui.components.HouseNumberFields
import de.chc.rechnung.ui.components.actionButton
import de.chc.rechnung.ui.components.InfoNote
import de.chc.rechnung.ui.components.named
import de.chc.rechnung.ui.components.retain
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.components.AlertDialog
import de.chc.rechnung.ui.components.SelectField
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.Switch
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.rowControl
import de.chc.rechnung.ui.components.toggleRow
import kotlinx.coroutines.flow.first
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.Checkbox

import androidx.compose.foundation.clickable
import androidx.compose.ui.focus.focusRequester
import de.chc.rechnung.ui.components.OutlinedTextField
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import de.chc.rechnung.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.chc.rechnung.data.BusinessSettings
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onOpenBasisdaten: () -> Unit = {},
    onOpenBackup: () -> Unit = {},
    onOpenReceived: () -> Unit = {},
    onOpenContacts: () -> Unit = {},
    onOpenTaxExport: () -> Unit = {},
    onOpenPc: () -> Unit = {},
    onOpenNumberFormats: () -> Unit = {},
    onOpenDatev: () -> Unit = {},
    onOpenBelege: () -> Unit = {},
    onOpenZeiten: () -> Unit = {},
    onOpenPakete: () -> Unit = {},
    onOpenLegal: () -> Unit = {},
    onOpenTestArea: () -> Unit = {},
    onBack: (() -> Unit)? = null,
    /** 743: 0 = "Betrieb" (Firmendaten & Steuer), 1 = "App" (Darstellung) – the entry it was opened from. */
    initialTab: Int = 0,
    /** 768 (Claas): opened from „Rechnung abschließen“ – once the company data is complete and saved, go back to the invoice. */
    onCompleteReturn: (() -> Unit)? = null
) {
    val app = rechnungApp()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by app.settingsRepository.settingsFlow.collectAsState(initial = BusinessSettings())

    // 0.8.0: unsaved edits survive settings saved elsewhere (start screen, projection switch on Home):
    // the form only follows the stored settings while it has no own changes.
    var base by retain(id = "SettingsScreen.SettingsScreen.base") { mutableStateOf<BusinessSettings?>(null) }
    var form by retain(id = "SettingsScreen.SettingsScreen.form") { mutableStateOf(settings) }
    // The day count as typed, so the field can be cleared completely while editing (0.7.1).
    var termsDaysText by retain(id = "SettingsScreen.SettingsScreen.termsDaysText") { mutableStateOf(settings.defaultPaymentTermsDays.toString()) }
    LaunchedEffect(settings) {
        if (base == null || form == base) {
            form = settings
            termsDaysText = settings.defaultPaymentTermsDays.toString()
        } else {
            form = form.copy(landingPage = settings.landingPage, showLimitProjection = settings.showLimitProjection)
        }
        base = settings
    }
    var tab by rememberSaveable { mutableIntStateOf(initialTab) }
    var savedJustNow by retain(id = "SettingsScreen.SettingsScreen.savedJustNow") { mutableStateOf(false) }
    var showPracticeDialog by retain(id = "SettingsScreen.SettingsScreen.showPracticeDialog") { mutableStateOf(false) }
    val backupConfig = remember { de.chc.rechnung.domain.backup.BackupConfig(app) }
    val V = de.chc.rechnung.domain.Validation
    // Rules of the company data (D20; 0.9.5 with switchable presentation, see ui/checks). The own USt-IdNr. is
    // optional and only checked softly (hint below the field, never blocks saving).
    val checkState = de.chc.rechnung.ui.checks.rememberFormChecks("Firmendaten")
    fun settingsChecks(): List<de.chc.rechnung.ui.checks.FieldCheck> {
        fun c(id: String, field: String, msg: String?, w: de.chc.rechnung.ui.checks.Weight, ok: Boolean = msg == null) =
            de.chc.rechnung.ui.checks.FieldCheck(id, field, msg ?: "", w, ok)
        val daysOk = form.defaultPaymentTerms != de.chc.rechnung.data.PaymentTerms.DAYS || termsDaysText.trim().toIntOrNull()?.takeIf { it in 0..365 } != null
        // 768 (Claas): "vollständig" here means the same as „ready to finalize an invoice“ – the § 14 items of
        // InvoiceMandatory are checked here too. Stricter in one point: the house number (or „Keine Hausnummer“) is asked
        // for here, while finalizing does not require it. Saving stays possible (completeness only).
        return listOf(
            c("businessName", "Firmen-/Freiberuflername", "Pflicht auf jeder Rechnung", de.chc.rechnung.ui.checks.Weight.COMPLETENESS, form.businessName.isNotBlank()),
            c("street", "Straße", "Pflicht auf jeder Rechnung", de.chc.rechnung.ui.checks.Weight.COMPLETENESS, form.street.isNotBlank()),
            c("city", "Ort", "Pflicht auf jeder Rechnung", de.chc.rechnung.ui.checks.Weight.COMPLETENESS, form.city.isNotBlank()),
            c("taxNumber0", "Steuernummer oder USt-IdNr.", "eins von beiden ist Pflicht auf jeder Rechnung", de.chc.rechnung.ui.checks.Weight.COMPLETENESS,
                form.taxNumber.isNotBlank() || form.vatId.isNotBlank()),
            c("postalCode", "PLZ", V.postalCode(form.postalCode, form.country), de.chc.rechnung.ui.checks.Weight.MUST),
            de.chc.rechnung.ui.components.PostalCheck.fieldCheck(form.country, form.postalCode, form.city, form.postalConfirmed),
            // 0.9.5 (Claas): house number required once a street is entered – unless there is none.
            c("houseNumber", "Hausnummer", "bitte eintragen – oder „Keine Hausnummer“ ankreuzen", de.chc.rechnung.ui.checks.Weight.COMPLETENESS,
                form.houseNumber.isNotBlank() || form.noHouseNumber),
            c("taxNumber", "Steuernummer", V.taxNumber(form.taxNumber), de.chc.rechnung.ui.checks.Weight.FORMAT),
            c("iban", "IBAN", V.iban(form.iban), de.chc.rechnung.ui.checks.Weight.FORMAT),
            c("bic", "BIC", V.bic(form.bic), de.chc.rechnung.ui.checks.Weight.FORMAT),
            c("paymentDays", "Zahlungsziel", "Bitte eine Zahl von 0 bis 365 eingeben.", de.chc.rechnung.ui.checks.Weight.MUST, daysOk),
            c("numberSeries", "Nummernkreis", "ungültig", de.chc.rechnung.ui.checks.Weight.MUST, de.chc.rechnung.domain.InvoiceNumbers.isValidSeries(form.numberSeriesCode))
        )
    }
    val checks = settingsChecks()
    fun hint(id: String) = checkState.inline(checks, id)
    fun saveSettings(force: Boolean = false) {
        savedJustNow = false
        val toSave = form
        checkState.attemptSave(scope, settingsChecks(), force) {
            if (toSave.noHouseNumber && toSave.houseNumber.isBlank())
                checkState.logExplicit("houseNumber", "Hausnummer", de.chc.rechnung.domain.testing.TestLog.Outcome.EXPLICIT_NONE)
            // A changed number series starts its own count (the stored counter belonged to the old series).
            if (toSave.numberSeriesCode != settings.numberSeriesCode) {
                app.settingsRepository.resetCounter()
                de.chc.rechnung.domain.ExportLog.record(app, "Nummernkreis geändert", "„${settings.numberSeriesCode.ifBlank { "Hauptgerät" }}“ → „${toSave.numberSeriesCode.ifBlank { "Hauptgerät" }}“")
            }
            // Number formats are owned by their own screen (locked, triple confirmation) – never overwritten from this form.
            val latest = app.settingsRepository.settingsFlow.first()
            app.settingsRepository.save(toSave.copy(phone = V.internationalPhone(toSave.phone, toSave.country),
                postalConfirmed = de.chc.rechnung.ui.components.PostalCheck.toStore(toSave.country, toSave.postalCode, toSave.city, toSave.postalConfirmed), noHouseNumber = toSave.noHouseNumber && toSave.houseNumber.isBlank(),
                invoiceNumberFormat = latest.invoiceNumberFormat, offerNumberFormat = latest.offerNumberFormat, deliveryNoteNumberFormat = latest.deliveryNoteNumberFormat))
            savedJustNow = true
            if (onCompleteReturn != null && settingsChecks().all { it.ok }) onCompleteReturn()
        }
    }
    de.chc.rechnung.ui.input.OnShortcut(de.chc.rechnung.ui.input.Shortcut.SAVE) { saveSettings() }

    Scaffold(topBar = { TopAppBar(title = { Text("Einstellungen") }, navigationIcon = {
        // 721 (test finding #2): a visible way back, although Einstellungen is a main screen.
        if (onBack != null) de.chc.rechnung.ui.components.IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") }
    }) }) { padding ->
      Column(Modifier.fillMaxSize().padding(padding)) {
        // 0.8.0: two areas - what belongs to the business (printed on documents) and what belongs to the app/device.
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Betrieb") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("App") })
        }
        if (tab == 1) {
          Column(
            Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Text("Startseite", fontWeight = FontWeight.Bold)
            SelectField(
                label = "Die App öffnet mit",
                options = listOf("HOME", "INVOICES"),
                selected = settings.landingPage,
                optionLabel = { if (it == "INVOICES") "Rechnungen" else "Home (Übersicht und To Do)" },
                onSelect = { v -> scope.launch { app.settingsRepository.save(settings.copy(landingPage = v)) } },
                modifier = Modifier.fillMaxWidth()
            )
            Text("Gilt ab dem nächsten Öffnen der App.", style = MaterialTheme.typography.bodySmall)
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            // 742 (Claas 17.12.): light/dark – follows Android by default, can be fixed per app.
            Text("Darstellung", fontWeight = FontWeight.Bold)
            val darkChoice by app.settingsRepository.uiChoice(de.chc.rechnung.ui.theme.DarkChoice.KEY, de.chc.rechnung.ui.theme.DarkChoice.SYSTEM)
                .collectAsState(initial = de.chc.rechnung.ui.theme.DarkChoice.SYSTEM)
            de.chc.rechnung.ui.components.ChoiceRow(
                de.chc.rechnung.ui.theme.DarkChoice.all, darkChoice, { de.chc.rechnung.ui.theme.DarkChoice.label(it) },
                { v -> scope.launch { app.settingsRepository.setUiChoice(de.chc.rechnung.ui.theme.DarkChoice.KEY, v) } },
                maxPerRow = 3
            )
            // 742 (S1): style choice – shown once there is more than Nordlicht II to choose from.
            if (de.chc.rechnung.ui.theme.AppStyles.all.size > 1) {
                val styleChoice by app.settingsRepository.uiChoice(de.chc.rechnung.ui.theme.StyleChoice.KEY, de.chc.rechnung.ui.theme.StyleChoice.DEFAULT)
                    .collectAsState(initial = de.chc.rechnung.ui.theme.StyleChoice.DEFAULT)
                SelectField(
                    label = "Stil der App",
                    options = de.chc.rechnung.ui.theme.AppStyles.all.map { it.id },
                    selected = de.chc.rechnung.ui.theme.AppStyles.byId(styleChoice).id,
                    optionLabel = { id -> de.chc.rechnung.ui.theme.AppStyles.byId(id).let { "${it.name} – ${it.description}" } },
                    onSelect = { v -> scope.launch { app.settingsRepository.setUiChoice(de.chc.rechnung.ui.theme.StyleChoice.KEY, v) } },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Ändert nur Farben, Ecken und Überschriften. Rechnungen und andere PDFs bleiben unverändert.", style = MaterialTheme.typography.bodySmall)
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            // 0.8.2 (Claas): legibility before style guide — optional hyperlegible font.
            Text("Schrift", fontWeight = FontWeight.Bold)
            val fontChoice by app.settingsRepository.uiChoice(de.chc.rechnung.ui.theme.FontChoice.KEY, de.chc.rechnung.ui.theme.FontChoice.STANDARD)
                .collectAsState(initial = de.chc.rechnung.ui.theme.FontChoice.STANDARD)
            SelectField(
                label = "Schriftart in der App",
                options = listOf(de.chc.rechnung.ui.theme.FontChoice.STANDARD, de.chc.rechnung.ui.theme.FontChoice.LEGIBLE),
                selected = fontChoice,
                optionLabel = { if (it == de.chc.rechnung.ui.theme.FontChoice.LEGIBLE) "Besonders gut lesbar" else "Standard" },
                onSelect = { v -> scope.launch { app.settingsRepository.setUiChoice(de.chc.rechnung.ui.theme.FontChoice.KEY, v) } },
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                "„Besonders gut lesbar“ nutzt eine Schrift mit klar unterscheidbaren Buchstaben (z. B. I, l und 1) und etwas mehr Abstand – " +
                    "hilfreich bei Sehschwäche oder Leseschwierigkeiten. Die Schriftgröße stellen Sie wie gewohnt in den Android-Einstellungen ein. " +
                    "Rechnungen und andere PDFs bleiben unverändert.",
                style = MaterialTheme.typography.bodySmall
            )
            // 743 (menu B): Branchenpaket, Datensicherung, Belege, E-Rechnungen, Export, PC, DATEV, Rechtliches and the
            // test area moved to their areas (Betrieb, Geld, Kunden) – one place for each function (docs/ui-rules.md).
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            PracticeDataCard(onClick = { showPracticeDialog = true })
          }
        } else {
          Column(
            Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            // 743 (menu B): "Preistabellen, Merkmale & Vordrucke" moved to Mehr → Was ich verkaufe.
            de.chc.rechnung.ui.checks.ChecklistCard(checkState, checks, "die Firmendaten", onOverride = { saveSettings(force = true) })
            Text("Firmendaten (erscheinen auf jeder Rechnung)", fontWeight = FontWeight.Bold)
            InfoNote(de.chc.rechnung.ui.legal.LegalTexts.NOTE_COMPANY_DATA)
            val words = androidx.compose.foundation.text.KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words)
            Text("Bitte füllen Sie alle mit * markierten Felder aus.", style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(value = form.businessName, onValueChange = { form = form.copy(businessName = it) }, label = { Text("Firmen-/Freiberuflername *") },
                keyboardOptions = words, isError = hint("businessName") != null, modifier = Modifier.fillMaxWidth().focusRequester(checkState.requester("businessName")))
            OutlinedTextField(value = form.ownerName, onValueChange = { form = form.copy(ownerName = it) }, label = { Text("Ansprechpartner (optional)") }, keyboardOptions = words, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = form.street, onValueChange = { form = form.copy(street = it) }, label = { Text("Straße *") }, keyboardOptions = words,
                    isError = hint("street") != null, modifier = Modifier.weight(1.5f).focusRequester(checkState.requester("street")))
                HouseNumberFields(
                    value = form.houseNumber, onChange = { form = form.copy(houseNumber = it, noHouseNumber = if (it.isNotBlank()) false else form.noHouseNumber) },
                    enabled = !form.noHouseNumber, isError = hint("houseNumber") != null,
                    numberLabel = if (form.noHouseNumber) "Nr." else "Nr. *",
                    numberModifier = Modifier.focusRequester(checkState.requester("houseNumber"))
                )
            }
            Row(Modifier.toggleRow(form.noHouseNumber, Role.Checkbox) { form = form.copy(noHouseNumber = it, houseNumber = if (it) "" else form.houseNumber) }, verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = form.noHouseNumber, onCheckedChange = null, modifier = Modifier.rowControl())
                Text(
                    if (hint("houseNumber") != null) "Keine Hausnummer (gibt es bei dieser Adresse nicht) – sonst bitte oben eintragen" else "Keine Hausnummer (gibt es bei dieser Adresse nicht)",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (hint("houseNumber") != null) MaterialTheme.colorScheme.error else androidx.compose.ui.graphics.Color.Unspecified
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ValidatedField(form.postalCode, { form = form.copy(postalCode = it) }, "PLZ *", hint("postalCode"), Modifier.weight(1f).focusRequester(checkState.requester("postalCode")), number = true)
                OutlinedTextField(value = form.city, onValueChange = { form = form.copy(city = it) }, label = { Text("Ort *") }, keyboardOptions = words,
                    isError = hint("city") != null, modifier = Modifier.weight(2f).focusRequester(checkState.requester("city")),
                    selectAllOnFocus = de.chc.rechnung.ui.components.PostalCheck.selectCityOnFocus(form.country, form.postalCode, form.city))
            }
            de.chc.rechnung.ui.components.PostalCityHint(
                country = form.country, postalCode = form.postalCode, city = form.city, confirmed = form.postalConfirmed,
                onCity = { form = form.copy(city = it) }, onConfirmed = { form = form.copy(postalConfirmed = it) }
            )
            de.chc.rechnung.ui.components.SelectField(
                label = "Land", options = V.countries.map { it.name }.dropLast(1), selected = V.country(form.country).name,
                optionLabel = { it }, onSelect = { form = form.copy(country = it) }, modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = form.email, onValueChange = { form = form.copy(email = it) }, label = { Text("E-Mail") },
                supportingText = V.emailWarning(form.email)?.let { { Text(it) } },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Email),
                modifier = Modifier.fillMaxWidth()
            )
            // 768 (Claas): the same phone field as for customers (starts empty, phone keypad, shows the stored form);
            // the word printed before the number is a separate, optional field (empty = „Tel.“).
            val storedPhone = V.internationalPhone(form.phone, form.country)
            OutlinedTextField(
                value = form.phone, onValueChange = { form = form.copy(phone = it) }, label = { Text("Telefon") },
                supportingText = (V.phoneWarning(form.phone) ?: if (storedPhone != form.phone.trim() && storedPhone.isNotEmpty()) "Wird gespeichert als $storedPhone" else null)?.let { { Text(it) } },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = if (form.phoneLabel == "Tel.") "" else form.phoneLabel, onValueChange = { form = form.copy(phoneLabel = it) },
                label = { Text("Wort vor der Nummer auf der Rechnung (optional)") }, placeholder = { Text("Tel.") },
                supportingText = { Text("Zum Beispiel „Mobil“ oder „Büro“. Leer lassen = „Tel.“") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = form.headerExtraLine, onValueChange = { form = form.copy(headerExtraLine = it) },
                label = { Text("Zusatzzeile im Briefkopf (z. B. Öffnungszeiten)") }, modifier = Modifier.fillMaxWidth()
            )

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("Steuerliches", fontWeight = FontWeight.Bold)

            Card {
                Row(
                    Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Kleinunternehmer (§19 UStG)")
                        Text(
                            "Wenn aktiv, wird auf allen neuen Rechnungen keine Umsatzsteuer ausgewiesen, unabhängig vom Steuersatz einzelner Positionen.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(checked = form.isKleinunternehmer, onCheckedChange = { form = form.copy(isKleinunternehmer = it) }, modifier = Modifier.named("Kleinunternehmer (§19 UStG)"))
                }
            }
            if (form.isKleinunternehmer) {
                de.chc.rechnung.ui.components.KleinunternehmerLimitCard(refreshKey = Unit, onlyWhenWarning = false)
            }

            ValidatedField(form.taxNumber, { form = form.copy(taxNumber = it) }, "Steuernummer", hint("taxNumber"), Modifier.fillMaxWidth().focusRequester(checkState.requester("taxNumber")))
            OutlinedTextField(
                value = form.vatId, onValueChange = { form = form.copy(vatId = it) },
                label = { Text("USt-IdNr. (falls vorhanden)") },
                supportingText = { Text(V.vatId(form.vatId)?.let { "Hinweis: $it – Speichern ist trotzdem möglich." } ?: "Optional. Kleinunternehmer haben meist keine – dann leer lassen.") },
                modifier = Modifier.fillMaxWidth()
            )

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("Bankverbindung", fontWeight = FontWeight.Bold)
            OutlinedTextField(value = form.bankName, onValueChange = { form = form.copy(bankName = it) }, label = { Text("Bank") }, modifier = Modifier.fillMaxWidth())
            ValidatedField(form.iban, { form = form.copy(iban = it) }, "IBAN", hint("iban"), Modifier.fillMaxWidth().focusRequester(checkState.requester("iban")))
            ValidatedField(form.bic, { form = form.copy(bic = it) }, "BIC", hint("bic"), Modifier.fillMaxWidth().focusRequester(checkState.requester("bic")))
            OutlinedTextField(value = form.accountHolder, onValueChange = { form = form.copy(accountHolder = it) }, label = { Text("Kontoinhaber (falls abweichend)") }, modifier = Modifier.fillMaxWidth())

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("Texte auf der Rechnung (Formular-Layout)", fontWeight = FontWeight.Bold)
            OutlinedTextField(value = form.introText, onValueChange = { form = form.copy(introText = it) }, label = { Text("Einleitung über der Tabelle") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            Text("Standard für jede Rechnung; in einer Rechnung können Sie einen eigenen Text eintragen. " + de.chc.rechnung.domain.TextPlaceholders.HELP, style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(value = form.closingText, onValueChange = { form = form.copy(closingText = it) }, label = { Text("Schlusstext") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = form.confirmationText, onValueChange = { form = form.copy(confirmationText = it) }, label = { Text("Zeile unten rechts (leer = keine)") }, modifier = Modifier.fillMaxWidth())

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("Rechnungsnummerierung", fontWeight = FontWeight.Bold)
            val year = java.time.LocalDate.now().year
            var nextNumber by remember { mutableStateOf("") }
            LaunchedEffect(settings) { nextNumber = app.invoiceRepository.previewNextNumber() }
            val invoiceFormat = de.chc.rechnung.domain.NumberFormats.invoice(settings)
            Text(
                "Format: ${invoiceFormat.format(year, 1)}. " +
                    (if (invoiceFormat.restartsYearly) "Das Jahr in der Nummer wechselt von selbst: ab 1. Januar ${year + 1} heißt die erste Rechnung ${invoiceFormat.format(year + 1, 1)}. Sie müssen dafür nichts einstellen. " else "Die Zählung läuft über die Jahre weiter. ") +
                    "Nächste Nummer: $nextNumber — sie wird erst beim Abschließen einer Rechnung vergeben und nie wiederverwendet.",
                style = MaterialTheme.typography.bodySmall
            )
            OutlinedButton(onClick = onOpenNumberFormats, modifier = Modifier.actionButton()) { de.chc.rechnung.ui.components.FitText("Nummernformat (Rechnungen, Angebote, Lieferscheine) …") }
            // 0.7.1: a dropdown instead of typing a letter (Steven's test round).
            SelectField(
                label = "Dieses Gerät",
                options = listOf("") + de.chc.rechnung.domain.InvoiceNumbers.SERIES_CODES,
                selected = form.numberSeriesCode,
                optionLabel = { c ->
                    when (c) {
                        "" -> "Einziges Gerät ($year-001)"
                        "A" -> "Hauptgerät bei mehreren Geräten ($year-A-001)"
                        else -> "Weiteres Gerät $c ($year-$c-001)"
                    }
                },
                onSelect = { c -> form = form.copy(numberSeriesCode = c) },
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                "Arbeiten Sie mit mehreren Geräten, bekommt jedes eine eigene Nummernreihe – das Hauptgerät „A“, die anderen je einen " +
                    "eigenen Buchstaben oder eine Ziffer. So vergeben zwei Geräte nie dieselbe Rechnungsnummer. Mit nur einem Gerät: „Einziges Gerät“.",
                style = MaterialTheme.typography.bodySmall
            )
            OutlinedTextField(
                value = form.sequenceFloorFor(year).toString(),
                onValueChange = { v -> v.toIntOrNull()?.takeIf { it >= 1 }?.let { form = form.copy(nextInvoiceSequence = it, numberSequenceYear = year) } },
                label = { Text(if (de.chc.rechnung.domain.NumberFormats.invoice(settings).restartsYearly) "Nächste laufende Nr. für $year (mindestens)" else "Nächste laufende Nr. (mindestens)") },
                supportingText = { Text("Nur nötig, wenn Sie in diesem Jahr schon Rechnungen außerhalb der App geschrieben haben. Niedriger als die letzte vergebene Nummer geht nicht.") },
                modifier = Modifier.fillMaxWidth()
            )
            InfoNote(de.chc.rechnung.ui.legal.LegalTexts.NOTE_E_INVOICE)
            SelectField(
                label = "Standard-Zahlungsziel neuer Rechnungen",
                options = de.chc.rechnung.data.PaymentTerms.values().toList(),
                selected = form.defaultPaymentTerms,
                optionLabel = { it.label },
                onSelect = { form = form.copy(defaultPaymentTerms = it) },
                modifier = Modifier.fillMaxWidth()
            )
            if (form.defaultPaymentTerms == de.chc.rechnung.data.PaymentTerms.DAYS) {
                val daysError = hint("paymentDays") != null
                OutlinedTextField(
                    value = termsDaysText,
                    onValueChange = { v ->
                        termsDaysText = v.filter { it.isDigit() }.take(3)
                        termsDaysText.toIntOrNull()?.let { form = form.copy(defaultPaymentTermsDays = it) }
                    },
                    label = { Text("Tage bis zur Fälligkeit") },
                    isError = daysError,
                    supportingText = { Text(if (daysError) "Bitte eine Zahl von 0 bis 365 eingeben." else "Wird als Fälligkeitsdatum auf die Rechnung gedruckt, z. B. „Zahlbar bis zum …“. Für Raten wählen Sie die Raten in der Rechnung selbst.") },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (!form.isKleinunternehmer) {
                de.chc.rechnung.ui.components.AlignedCard {
                    Row(Modifier.fillMaxWidth().padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text("Preise inklusive Umsatzsteuer eingeben")
                            Text(
                                if (form.pricesIncludeVat) "An: Sie tippen den Preis, den der Kunde zahlt (brutto). Die App rechnet die enthaltene USt heraus."
                                else "Aus: Sie tippen Nettopreise, die USt kommt obendrauf.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Switch(checked = form.pricesIncludeVat, onCheckedChange = { form = form.copy(pricesIncludeVat = it) }, modifier = Modifier.named("Preise inklusive Umsatzsteuer eingeben"))
                    }
                }
                de.chc.rechnung.ui.components.AlignedCard {
                    Row(Modifier.fillMaxWidth().padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text("Endpreise (brutto) auf der Rechnung")
                            Text(
                                if (form.endPrices) "An: Neue Rechnungen zeigen Bruttopreise. Der Betrag je Position bleibt auf den Cent genau (45,00 € bleibt 45,00 €), die USt wird herausgerechnet und als „darin enthalten“ ausgewiesen. Üblich bei Privatkunden."
                                else "Aus: Nettopreise, die USt kommt obendrauf. Dabei kann ein Bruttopreis um 1 Cent abweichen (45,00 € wird 45,01 €).",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Switch(checked = form.endPrices, onCheckedChange = { form = form.copy(endPrices = it) }, modifier = Modifier.named("Endpreise (brutto) auf der Rechnung"))
                    }
                }
            }

            Text("Feiertage", fontWeight = FontWeight.Bold)
            Text(
                "Fällt eine Zahlung wiederkehrender Rechnungen auf ein Wochenende oder einen Feiertag, gilt der nächste Werktag. Dafür braucht die App Ihr Bundesland.",
                style = MaterialTheme.typography.bodySmall
            )
            FederalStatePicker(form.federalState) { form = form.copy(federalState = it) }
            if (form.federalState == "BY") {
                CheckRow("Mariä Himmelfahrt (15. August) ist bei uns Feiertag", form.holidayMariaeHimmelfahrt) { form = form.copy(holidayMariaeHimmelfahrt = it) }
                CheckRow("Augsburg (Hohes Friedensfest, 8. August)", form.holidayAugsburg) { form = form.copy(holidayAugsburg = it) }
            }
            if (form.federalState == "SN" || form.federalState == "TH") {
                CheckRow("Fronleichnam ist bei uns Feiertag", form.holidayFronleichnamLocal) { form = form.copy(holidayFronleichnamLocal = it) }
            }
            CheckRow("Feiertage nach Kundenadresse (wenn beim Kunden ein Bundesland eingetragen ist)", form.holidaysByCustomer) { form = form.copy(holidaysByCustomer = it) }

            de.chc.rechnung.ui.components.AlignedCard {
                Row(Modifier.fillMaxWidth().toggleRow(form.eInvoice, Role.Switch) { form = form.copy(eInvoice = it) }.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text("Rechnungen als E-Rechnung (ZUGFeRD) ausgeben")
                        Text(
                            if (form.eInvoice) "An: Jede abgeschlossene Rechnung, die Sie teilen, speichern oder per E-Mail senden, enthält zusätzlich die Rechnungsdaten für die Buchhaltungssoftware Ihres Kunden (ZUGFeRD, Profil EN 16931; bei Behörden mit Leitweg-ID: XRechnung). Für den Kunden sieht sie aus wie bisher."
                            else "Aus: Rechnungen gehen als normales PDF hinaus.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(checked = form.eInvoice, onCheckedChange = null, modifier = Modifier.rowControl())
                }
            }

            de.chc.rechnung.ui.components.AlignedCard {
                Row(Modifier.fillMaxWidth().toggleRow(form.advanceInvoices, Role.Switch) { form = form.copy(advanceInvoices = it) }.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text("Abschlags- und Schlussrechnungen verwenden")
                        Text(
                            if (form.advanceInvoices) "An: Im Rechnungsentwurf wählen Sie „Rechnung“, „Abschlagsrechnung“ oder „Schlussrechnung“. Für größere Aufträge, die Sie in Teilen abrechnen."
                            else "Aus: Jede Rechnung ist eine normale Rechnung. Einschalten, wenn Sie größere Aufträge in Teilen abrechnen.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(checked = form.advanceInvoices, onCheckedChange = null, modifier = Modifier.rowControl())
                }
            }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("Angebote", fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = form.offerValidityDays.toString(),
                onValueChange = { v -> v.toIntOrNull()?.takeIf { it in 1..365 }?.let { form = form.copy(offerValidityDays = it) } },
                label = { Text("Angebot gültig (Tage)") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(value = form.offerIntroText, onValueChange = { form = form.copy(offerIntroText = it) }, label = { Text("Einleitung bei neuen Angeboten") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = form.offerClosingText, onValueChange = { form = form.copy(offerClosingText = it) }, label = { Text("Schlusstext bei neuen Angeboten") }, minLines = 2, modifier = Modifier.fillMaxWidth())

            Spacer(Modifier.height(8.dp))
            de.chc.rechnung.ui.checks.SaveProblems(checkState, checks, onOverride = { saveSettings(force = true) })
            de.chc.rechnung.ui.checks.SaveButton(checkState, checks, if (savedJustNow) "Gespeichert ✓" else "Speichern", onClick = { saveSettings() })
            de.chc.rechnung.ui.checks.MissingCounter(checkState, checks)
          }
        }
      }
    }

    if (showPracticeDialog) PracticeDataDialog(onDismiss = { showPracticeDialog = false })
}

@Composable
private fun PracticeDataDialog(onDismiss: () -> Unit) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    var preview by remember { mutableStateOf<de.chc.rechnung.domain.PracticeData.Preview?>(null) }
    var understood by remember { mutableStateOf(false) }
    var running by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { preview = de.chc.rechnung.domain.PracticeData.preview(app) }
    AlertDialog(
        onDismissRequest = { if (!running) onDismiss() },
        title = { Text(if (result == null) "Übungsdaten löschen?" else "Übungsdaten") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val r = result
                if (r != null) Text(r)
                else {
                    val p = preview
                    Text(
                        if (p == null) "Wird gezählt …"
                        else "Gelöscht werden: ${de.chc.rechnung.ui.components.counted(p.invoices, "Rechnung/Entwurf", "Rechnungen/Entwürfe")} mit ${de.chc.rechnung.ui.components.counted(p.payments, "Zahlung", "Zahlungen")}, ${de.chc.rechnung.ui.components.counted(p.offers, "Angebot", "Angebote")}, ${de.chc.rechnung.ui.components.counted(p.testCustomers, "TEST-Kunde", "TEST-Kunden")} und ${p.testProducts} TEST-Artikel.\n\nVorher wird eine Datensicherung gemacht. Das Löschen lässt sich danach nur über „Wiederherstellen“ rückgängig machen."
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = understood, onCheckedChange = { understood = it }, modifier = Modifier.named("Ich habe verstanden: Es sind nur Übungsdaten."))
                        Text("Ich habe verstanden: Es sind nur Übungsdaten.", Modifier.clickable { understood = !understood })
                    }
                    de.chc.rechnung.ui.components.MissingLine(de.chc.rechnung.ui.components.openPoints((!understood) to de.chc.rechnung.ui.components.OpenPoint("Häkchen oben")))
                    if (running) LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            if (result != null) TextButton(onClick = onDismiss) { Text("Fertig") }
            else TextButton(
                enabled = understood && !running && preview != null,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                onClick = {
                    running = true
                    scope.launch {
                        result = when (val r = de.chc.rechnung.domain.PracticeData.delete(app)) {
                            is de.chc.rechnung.domain.PracticeData.Result.Deleted ->
                                "Erledigt: ${de.chc.rechnung.ui.components.counted(r.invoices, "Rechnung", "Rechnungen")}, ${de.chc.rechnung.ui.components.counted(r.testCustomers, "TEST-Kunde", "TEST-Kunden")} und ${r.testProducts} TEST-Artikel gelöscht. Sicherung: ${r.backupFile}. Die nächste Rechnung erhält wieder die Nummer …-001."
                            is de.chc.rechnung.domain.PracticeData.Result.BackupFailed ->
                                "Nichts gelöscht – die Datensicherung hat nicht geklappt: ${r.message}"
                            is de.chc.rechnung.domain.PracticeData.Result.Refused -> r.message
                        }
                        running = false
                    }
                }
            ) { Text("Jetzt löschen") }
        },
        dismissButton = { if (result == null) TextButton(onClick = onDismiss, enabled = !running) { Text("Abbrechen") } }
    )
}

/** Text field with a hard check: the error text appears right under the field. */
@Composable
private fun ValidatedField(value: String, onChange: (String) -> Unit, label: String, error: String?, modifier: Modifier = Modifier.fillMaxWidth(), number: Boolean = false) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) },
        isError = error != null, supportingText = error?.let { { Text(it) } },
        keyboardOptions = if (number) androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number) else androidx.compose.foundation.text.KeyboardOptions.Default,
        selectAllOnFocus = false,
        modifier = modifier
    )
}


@Composable
private fun PracticeDataCard(onClick: () -> Unit) {
    Text("Vor dem Echtstart", fontWeight = FontWeight.Bold)
    de.chc.rechnung.ui.components.AlignedCard(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Übungsdaten löschen", fontWeight = FontWeight.Bold)
            Text(
                "Löscht alle in der App geschriebenen Rechnungen (auch Entwürfe und Stornos), ihre Zahlungen, alle Angebote und gespeicherten PDFs " +
                    "sowie Kunden, deren Name mit „TEST“ beginnt. Echte Kunden, importierte Altrechnungen, Preise, Layouts und " +
                    "Einstellungen bleiben. Vorher wird automatisch eine Datensicherung gemacht. Danach beginnt die Nummerierung wieder bei 001.",
                style = MaterialTheme.typography.bodySmall
            )
            OutlinedButton(onClick = onClick, modifier = Modifier.actionButton()) { de.chc.rechnung.ui.components.FitText("Übungsdaten löschen …") }
        }
    }
}

@Composable
private fun NavCard(title: String, subtitle: String, onClick: () -> Unit) {
    de.chc.rechnung.ui.components.AlignedCard(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null)
        }
    }
}

/** 734 (C13): federal state of the business, „—“ = not set (only nationwide holidays). */
@Composable
internal fun FederalStatePicker(value: String, label: String = "Bundesland Ihres Betriebs", onChange: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        de.chc.rechnung.ui.components.OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
            Text("$label: " + (de.chc.rechnung.domain.Holidays.STATES[value] ?: "nicht gewählt"))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("nicht gewählt (nur bundesweite Feiertage)") }, onClick = { onChange(""); open = false })
            de.chc.rechnung.domain.Holidays.STATES.forEach { (code, name) ->
                DropdownMenuItem(text = { Text(name) }, onClick = { onChange(code); open = false })
            }
        }
    }
}

@Composable
private fun CheckRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleRow(checked, Role.Checkbox, onChange), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = null, modifier = Modifier.rowControl())
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
