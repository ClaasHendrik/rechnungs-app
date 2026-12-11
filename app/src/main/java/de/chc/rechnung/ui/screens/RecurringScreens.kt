package de.chc.rechnung.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.RecurringInterval
import de.chc.rechnung.data.RecurringInvoice
import de.chc.rechnung.data.RecurringInvoiceLine
import de.chc.rechnung.domain.RecurringInvoices
import de.chc.rechnung.ui.components.AlertDialog
import de.chc.rechnung.ui.components.AlignedCard
import de.chc.rechnung.ui.components.ChoiceRow
import de.chc.rechnung.ui.components.FilterChip
import de.chc.rechnung.ui.components.Gap
import de.chc.rechnung.ui.components.IconButton
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.OutlinedTextField
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.components.actionButton
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale

private val eur = NumberFormat.getCurrencyInstance(Locale.GERMANY)

/** Editable settings of a plan (shared by the set-up dialog and the edit screen). */
private data class PlanForm(
    val name: String,
    val interval: RecurringInterval,
    val start: LocalDate,
    val mask: Int,
    val endMonth: LocalDate?
) {
    /** Last billed day: end of [endMonth]. */
    val endDate: LocalDate? get() = endMonth?.let { it.withDayOfMonth(it.lengthOfMonth()) }
    val valid: Boolean get() = name.isNotBlank() && mask != 0 && (endMonth == null || !endMonth.isBefore(start.withDayOfMonth(1)))
}

private fun monthYear(d: LocalDate) = "${RecurringInvoices.monthName(d.monthValue)} ${d.year}"

@Composable
private fun MonthStepper(label: String, value: LocalDate, onChange: (LocalDate) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onChange(value.minusMonths(1)) }) { Icon(Icons.Filled.ChevronLeft, contentDescription = "Monat zurück") }
            Text(monthYear(value), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
            IconButton(onClick = { onChange(value.plusMonths(1)) }) { Icon(Icons.Filled.ChevronRight, contentDescription = "Monat vor") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlanFields(form: PlanForm, startLabel: String = "Erster Zeitraum", onChange: (PlanForm) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Gap.s)) {
        OutlinedTextField(
            value = form.name, onValueChange = { onChange(form.copy(name = it)) },
            label = { Text("Bezeichnung (z. B. „Treppenhausreinigung Lindenweg 8“)") },
            singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        Text("Wie oft?", style = MaterialTheme.typography.labelLarge)
        ChoiceRow(RecurringInterval.entries, form.interval, { it.label.replaceFirstChar(Char::uppercase) }, { onChange(form.copy(interval = it)) }, maxPerRow = 2)
        MonthStepper(startLabel, form.start) { onChange(form.copy(start = it.withDayOfMonth(1))) }
        Text("In welchen Monaten? (${RecurringInvoices.seasonLabel(form.mask)})", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..12).forEach { m ->
                val on = RecurringInvoices.inSeason(form.mask, m)
                FilterChip(
                    selected = on,
                    onClick = { onChange(form.copy(mask = form.mask xor (1 shl (m - 1)))) },
                    label = { Text(java.time.Month.of(m).getDisplayName(java.time.format.TextStyle.SHORT, Locale.GERMANY)) }
                )
            }
        }
        if (form.interval != RecurringInterval.MONTHLY) Text(
            "Bei „${form.interval.label}“ zählt der Monat, in dem ein Zeitraum beginnt.",
            style = MaterialTheme.typography.bodySmall
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = form.endMonth != null, onCheckedChange = { on -> onChange(form.copy(endMonth = if (on) form.start.plusMonths(11) else null)) })
            Text("Endet (letzter Monat)", Modifier.clickable { onChange(form.copy(endMonth = if (form.endMonth == null) form.start.plusMonths(11) else null)) })
        }
        form.endMonth?.let { MonthStepper("Letzter Monat", it) { m -> onChange(form.copy(endMonth = m.withDayOfMonth(1))) } }
        if (form.mask == 0) Text("Bitte mindestens einen Monat wählen.", color = de.chc.rechnung.ui.theme.AppColors.current.danger, style = MaterialTheme.typography.bodySmall)
        if (form.endMonth != null && form.endMonth.isBefore(form.start.withDayOfMonth(1))) Text(
            "Der letzte Monat liegt vor dem ersten Zeitraum.", color = de.chc.rechnung.ui.theme.AppColors.current.danger, style = MaterialTheme.typography.bodySmall
        )
    }
}

/**
 * 730: „Als wiederkehrend einrichten“ – from an invoice (draft or issued). Customer, template, payment, delivery
 * address and all positions are copied; the app then creates a draft at the end of every period.
 */
@Composable
fun RecurringSetupDialog(invoiceId: Long, onDismiss: () -> Unit, onCreated: (String) -> Unit) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    var form by remember { mutableStateOf<PlanForm?>(null) }
    var saving by remember { mutableStateOf(false) }
    LaunchedEffect(invoiceId) {
        val (inv, _) = app.invoiceRepository.getInvoiceWithLineItems(invoiceId) ?: return@LaunchedEffect
        val customer = app.database.customerDao().getById(inv.customerId)
        form = PlanForm(customer?.name.orEmpty(), RecurringInterval.MONTHLY, RecurringInvoices.defaultFirstStart(inv), RecurringInvoice.ALL_MONTHS, null)
    }
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("Als wiederkehrend einrichten") },
        text = {
            val f = form
            if (f == null) CircularProgressIndicator()
            else Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
                Text(
                    "Kunde, Positionen, Preise und Zahlungsart werden übernommen. Am Ende jedes Zeitraums legt die App " +
                        "einen Entwurf an – Sie prüfen ihn und schließen ihn ab. Es geht nichts von allein hinaus.",
                    style = MaterialTheme.typography.bodySmall
                )
                PlanFields(f) { form = it }
            }
        },
        confirmButton = {
            TextButton(enabled = form?.valid == true && !saving, onClick = {
                val f = form ?: return@TextButton
                saving = true
                scope.launch {
                    RecurringInvoices.createFromInvoice(app, invoiceId, f.name, f.interval, f.start, f.mask, f.endDate)
                    val first = RecurringInvoices.nextBilledPeriod(
                        RecurringInvoice(name = f.name, customerId = 0, templateId = 0, interval = f.interval, monthsMask = f.mask, nextPeriodStart = f.start, endDate = f.endDate)
                    )
                    saving = false
                    onCreated(
                        "Eingerichtet: ${f.name.trim()}." + (first?.let { (s, e) -> " Erster Entwurf am ${e.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy"))} (${RecurringInvoices.periodLabel(s, e)})." } ?: "")
                    )
                }
            }) { Text("Einrichten") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("Abbrechen") } }
    )
}

/** 730: list of recurring invoices, with the drafts they created that still wait for a check. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringListScreen(onBack: () -> Unit, onOpenPlan: (Long) -> Unit, onOpenDraft: (Long) -> Unit) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    val plans by app.database.recurringInvoiceDao().observeAll().collectAsState(initial = null)
    val lines by app.database.recurringInvoiceDao().observeAllLines().collectAsState(initial = emptyList())
    val invoices by app.database.invoiceDao().observeAll().collectAsState(initial = emptyList())
    val customers by app.database.customerDao().observeAll().collectAsState(initial = emptyList())
    val names = remember(customers) { customers.associate { it.id to it.name } }
    val drafts = remember(invoices) { invoices.filter { it.recurringId != null && it.status == InvoiceStatus.DRAFT }.sortedBy { it.performanceDate } }
    var confirmAll by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    // Opening the list also catches up due periods; the drafts show right here, so no extra start-up dialog.
    LaunchedEffect(Unit) { runCatching { RecurringInvoices.createDue(app) }; RecurringInvoices.lastCreated.value = 0 }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Wiederkehrende Rechnungen") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück") } }
        )
    }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(Gap.s)
        ) {
            message?.let { Text(it, fontWeight = FontWeight.Bold) }
            if (drafts.isNotEmpty()) {
                Text("Zu prüfen (${drafts.size})", style = MaterialTheme.typography.titleMedium)
                drafts.forEach { inv ->
                    AlignedCard(Modifier.fillMaxWidth().clickable { onOpenDraft(inv.id) }) {
                        Column(Modifier.padding(horizontal = Gap.cardBleed, vertical = 10.dp)) {
                            Text(names[inv.customerId] ?: "–", fontWeight = FontWeight.Bold)
                            val s = inv.performanceDate; val e = inv.performanceEndDate
                            Text(
                                "Entwurf" + (if (s != null && e != null) " · ${RecurringInvoices.periodLabel(s, e)}" else "") + " · zum Prüfen antippen",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
                OutlinedButton(onClick = { confirmAll = true }, enabled = !busy, modifier = Modifier.actionButton()) {
                    Text(if (drafts.size == 1) "Diesen Entwurf abschließen" else "Alle ${drafts.size} abschließen")
                }
                HorizontalDivider()
            }
            val list = plans
            if (list == null) CircularProgressIndicator()
            else if (list.isEmpty()) Text(
                "Noch keine wiederkehrende Rechnung. So richten Sie eine ein: Rechnung öffnen → ⋮ → „Als wiederkehrend einrichten“.",
                style = MaterialTheme.typography.bodyMedium
            )
            else list.forEach { plan ->
                val planLines = lines.filter { it.recurringId == plan.id }
                AlignedCard(Modifier.fillMaxWidth().clickable { onOpenPlan(plan.id) }) {
                    Column(Modifier.padding(horizontal = Gap.cardBleed, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(plan.name, fontWeight = FontWeight.Bold)
                        Text("${names[plan.customerId] ?: "–"} · ${plan.interval.label} · ${RecurringInvoices.seasonLabel(plan.monthsMask)}", style = MaterialTheme.typography.bodySmall)
                        Text("${eur.format(RecurringInvoices.periodNet(planLines))} netto je Zeitraum", style = MaterialTheme.typography.bodySmall)
                        val next = RecurringInvoices.nextBilledPeriod(plan)
                        Text(
                            when {
                                !plan.active -> "Pausiert"
                                next == null -> "Beendet"
                                else -> "Nächster Entwurf: ${next.second.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy"))} (${RecurringInvoices.periodLabel(next.first, next.second)})"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (!plan.active || next == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }

    if (confirmAll) AlertDialog(
        onDismissRequest = { confirmAll = false },
        title = { Text(if (drafts.size == 1) "Entwurf abschließen?" else "Alle ${drafts.size} abschließen?") },
        text = {
            Text(
                "Haben Sie die Entwürfe angesehen? Jeder erhält jetzt eine Rechnungsnummer und das heutige Datum und kann danach " +
                    "nicht mehr geändert werden – Korrekturen nur per Storno."
            )
        },
        confirmButton = {
            TextButton(onClick = {
                confirmAll = false; busy = true
                scope.launch {
                    var ok = 0
                    val failed = mutableListOf<String>()
                    for (inv in drafts) {
                        runCatching { app.invoiceRepository.finalize(inv.id) }
                            .onSuccess { ok++ }
                            .onFailure { failed += "${names[inv.customerId] ?: "–"}: ${it.message}" }
                    }
                    message = "$ok abgeschlossen." + (if (failed.isNotEmpty()) " Nicht abgeschlossen – bitte einzeln öffnen: " + failed.joinToString("; ") else "")
                    busy = false
                }
            }) { Text("Abschließen") }
        },
        dismissButton = { TextButton(onClick = { confirmAll = false }) { Text("Abbrechen") } }
    )
}

/** Editable copy of a plan line. */
private data class LineForm(val line: RecurringInvoiceLine, val qty: String, val price: String)

private fun num(d: Double): String = java.math.BigDecimal.valueOf(d).stripTrailingZeros().toPlainString().replace('.', ',')
private fun parse(s: String): Double? = s.trim().replace(".", "").replace(',', '.').toDoubleOrNull()

/** 730: edit a recurring invoice – period settings, positions (quantity, net price), pause, delete. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringEditScreen(planId: Long, onBack: () -> Unit) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    var plan by remember { mutableStateOf<RecurringInvoice?>(null) }
    var form by remember { mutableStateOf<PlanForm?>(null) }
    var active by remember { mutableStateOf(true) }
    var intro by remember { mutableStateOf("") }
    val lineForms = remember { mutableStateListOf<LineForm>() }
    var customerName by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf<String?>(null) }
    val kleinunternehmer by remember { app.settingsRepository.settingsFlow }.collectAsState(initial = null)

    LaunchedEffect(planId) {
        val p = app.database.recurringInvoiceDao().getById(planId) ?: return@LaunchedEffect
        plan = p
        active = p.active
        intro = p.introText.orEmpty()
        customerName = app.database.customerDao().getById(p.customerId)?.name.orEmpty()
        form = PlanForm(p.name, p.interval, p.nextPeriodStart, p.monthsMask, p.endDate?.withDayOfMonth(1))
        lineForms.clear()
        app.database.recurringInvoiceDao().linesFor(p.id).forEach { lineForms += LineForm(it, num(it.quantity), num(it.unitPriceNet)) }
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Wiederkehrende Rechnung") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück") } },
            actions = { IconButton(onClick = { confirmDelete = true }, enabled = plan != null) { Icon(Icons.Filled.Delete, contentDescription = "Löschen") } }
        )
    }) { padding ->
        val f = form
        val p = plan
        if (f == null || p == null) { Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }; return@Scaffold }
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(Gap.s)
        ) {
            Text("Kunde: $customerName", fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Aktiv (sonst pausiert)", Modifier.weight(1f))
                Switch(checked = active, onCheckedChange = { active = it })
            }
            PlanFields(f, startLabel = "Nächster Zeitraum") { form = it }
            Text(
                "„Nächster Zeitraum“: der erste Zeitraum, für den noch kein Entwurf erstellt wurde.",
                style = MaterialTheme.typography.bodySmall
            )
            OutlinedTextField(
                value = intro, onValueChange = { intro = it },
                label = { Text("Einleitungstext (leer = Standard aus den Optionen)") },
                modifier = Modifier.fillMaxWidth(), minLines = 2
            )
            Text("Zum Beispiel „Reinigung im {Monat} laut Vertrag:“. " + de.chc.rechnung.domain.TextPlaceholders.HELP, style = MaterialTheme.typography.bodySmall)
            HorizontalDivider()
            Text("Positionen (Preise ${if (kleinunternehmer?.isKleinunternehmer == false) "netto, ohne USt." else "netto"})", style = MaterialTheme.typography.titleMedium)
            lineForms.forEachIndexed { i, lf ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedTextField(
                        value = lf.line.description, onValueChange = { lineForms[i] = lf.copy(line = lf.line.copy(description = it)) },
                        label = { Text("Beschreibung") }, modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = lf.qty, onValueChange = { lineForms[i] = lf.copy(qty = it) }, label = { Text("Menge (${lf.line.unit})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f),
                            isError = parse(lf.qty) == null
                        )
                        OutlinedTextField(
                            value = lf.price, onValueChange = { lineForms[i] = lf.copy(price = it) }, label = { Text("Preis € netto") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f),
                            isError = parse(lf.price) == null
                        )
                    }
                    if (lineForms.size > 1) TextButton(onClick = { lineForms.removeAt(i) }) { Text("Position entfernen") }
                }
            }
            val linesValid = lineForms.isNotEmpty() && lineForms.all { parse(it.qty) != null && parse(it.price) != null && it.line.description.isNotBlank() }
            saved?.let { Text(it, fontWeight = FontWeight.Bold) }
            de.chc.rechnung.ui.components.Button(
                enabled = f.valid && linesValid,
                onClick = {
                    scope.launch {
                        val updated = p.copy(
                            name = f.name.trim(), interval = f.interval, nextPeriodStart = f.start, monthsMask = f.mask,
                            endDate = f.endDate, active = active, introText = intro.trim().ifBlank { null }
                        )
                        RecurringInvoices.save(app, updated, lineForms.map { it.line.copy(quantity = parse(it.qty)!!, unitPriceNet = parse(it.price)!!) })
                        plan = updated
                        saved = "Gespeichert. Gilt für die nächsten Entwürfe – bereits erstellte Rechnungen bleiben, wie sie sind."
                    }
                },
                modifier = Modifier.actionButton()
            ) { Text("Speichern") }
        }
    }

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Wiederkehrende Rechnung löschen?") },
        text = { Text("Es werden keine weiteren Entwürfe erstellt. Bereits erstellte Entwürfe und Rechnungen bleiben erhalten.") },
        confirmButton = {
            TextButton(onClick = {
                confirmDelete = false
                scope.launch { plan?.let { RecurringInvoices.delete(app, it) }; onBack() }
            }) { Text("Löschen") }
        },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Abbrechen") } }
    )
}
