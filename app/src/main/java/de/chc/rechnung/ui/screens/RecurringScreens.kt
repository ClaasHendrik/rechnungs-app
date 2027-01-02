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
import de.chc.rechnung.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import de.chc.rechnung.data.DueRule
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
    val endMonth: LocalDate?,
    // 734 (C13): due day. [exact] = „Genauer Tag“ chosen (shows the day / weekday fields).
    val dueRule: DueRule = DueRule.DAY_OF_MONTH,
    val dueDay: Int = 1,
    val dueWeekday: Int = 4,
    val termDays: Int = 14,
    val exact: Boolean = false
) {
    /** Last billed day: end of [endMonth]. */
    val endDate: LocalDate? get() = endMonth?.let { it.withDayOfMonth(it.lengthOfMonth()) }
    val valid: Boolean get() = open.isEmpty()

    /** Rule 22: what keeps „Einrichten“ / „Speichern“ grey. */
    val open: List<de.chc.rechnung.ui.components.OpenPoint> get() = de.chc.rechnung.ui.components.openPoints((name.isBlank()) to de.chc.rechnung.ui.components.OpenPoint("Bezeichnung"), (mask == 0) to de.chc.rechnung.ui.components.OpenPoint("mindestens ein Monat"), (endMonth != null && endMonth.isBefore(start.withDayOfMonth(1))) to de.chc.rechnung.ui.components.OpenPoint("letzter Monat nach dem ersten Zeitraum"))

    fun asPlan(base: RecurringInvoice? = null): RecurringInvoice = (base ?: RecurringInvoice(name = name, customerId = 0, templateId = 0, nextPeriodStart = start)).copy(
        name = name.trim(), interval = interval, nextPeriodStart = start, monthsMask = mask, endDate = endDate,
        dueRule = dueRule, dueDay = dueDay, dueWeekday = dueWeekday, paymentTermsDays = termDays
    )

    /**
     * 757 (C15): another rhythm. Into „alle 2 Wochen“: due on a weekday after the period (Thursday unless one was set),
     * the payment term stays. Back to a month rhythm: the period starts on the 1st again, a weekday rule becomes „am 1.“.
     */
    fun withInterval(i: RecurringInterval): PlanForm = when {
        i.weekly && !interval.weekly -> copy(interval = i, exact = false,
            dueRule = if (dueRule == DueRule.PAYMENT_TERM) dueRule else DueRule.WEEKDAY_AFTER)
        !i.weekly && interval.weekly -> copy(interval = i, start = start.withDayOfMonth(1),
            dueRule = if (dueRule == DueRule.WEEKDAY_AFTER) DueRule.DAY_OF_MONTH else dueRule, dueDay = if (dueRule == DueRule.WEEKDAY_AFTER) 1 else dueDay)
        else -> copy(interval = i)
    }

    companion object {
        fun of(p: RecurringInvoice) = PlanForm(
            p.name, p.interval, p.nextPeriodStart, p.monthsMask, p.endDate?.withDayOfMonth(1),
            p.dueRule, p.dueDay, p.dueWeekday, p.paymentTermsDays,
            exact = !(p.dueRule == DueRule.DAY_OF_MONTH && p.dueDay == 1) && p.dueRule != DueRule.PAYMENT_TERM && p.dueRule != DueRule.WEEKDAY_AFTER
        )
    }
}

private fun monthYear(d: LocalDate) = "${RecurringInvoices.monthName(d.monthValue)} ${d.year}"
private fun shortMonth(m: Int) = java.time.Month.of(m).getDisplayName(java.time.format.TextStyle.SHORT, Locale.GERMANY)
private val dayFmt = java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")

/** 734 (C12, option C): season presets – months as bits. */
private val SEASONS = listOf(
    "Ganzjährig\nJan–Dez" to RecurringInvoice.ALL_MONTHS,
    "Winter\nOkt–März" to listOf(10, 11, 12, 1, 2, 3).fold(0) { a, m -> a or (1 shl (m - 1)) },
    "Sommer\nApr–Sep" to (4..9).fold(0) { a, m -> a or (1 shl (m - 1)) },
    "Eigene\nMonate wählen" to -1
)

/** First month of the (first) run of selected months, so a winter season reads Okt … März in one block. */
private fun seasonStart(mask: Int): Int {
    val sel = (1..12).filter { RecurringInvoices.inSeason(mask, it) }
    if (sel.size == 12 || sel.isEmpty()) return 1
    return sel.firstOrNull { !RecurringInvoices.inSeason(mask, if (it == 1) 12 else it - 1) } ?: 1
}

/** „2026: Dez · 2027: Jan, Feb, Mär, Okt …“ */
private fun previewLine(form: PlanForm): String {
    val next = RecurringInvoices.upcoming(form.asPlan(), 6)
    if (next.isEmpty()) return "keine – der letzte Monat liegt davor"
    if (form.interval.weekly) {
        val f = java.time.format.DateTimeFormatter.ofPattern("d.M.")
        return next.groupBy { it.first.year }.entries.joinToString(" · ") { (y, ps) -> "$y: " + ps.joinToString(", ") { it.first.format(f) } } +
            (if (next.size == 6) " …" else "")
    }
    return next.groupBy { it.first.year }.entries.joinToString(" · ") { (y, ps) -> "$y: " + ps.joinToString(", ") { shortMonth(it.first.monthValue) } } +
        (if (next.size == 6) " …" else "")
}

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

@Composable
private fun NumberStepper(label: String, value: Int, range: IntRange, text: (Int) -> String, onChange: (Int) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onChange((value - 1).coerceIn(range)) }, enabled = value > range.first) { Icon(Icons.Filled.ChevronLeft, contentDescription = "weniger") }
            Text(text(value), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
            IconButton(onClick = { onChange((value + 1).coerceIn(range)) }, enabled = value < range.last) { Icon(Icons.Filled.ChevronRight, contentDescription = "mehr") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlanFields(form: PlanForm, startLabel: String = "Erster Zeitraum", onChange: (PlanForm) -> Unit) {
    val app = rechnungApp()
    val settings by remember { app.settingsRepository.settingsFlow }.collectAsState(initial = null)
    Column(verticalArrangement = Arrangement.spacedBy(Gap.s)) {
        OutlinedTextField(
            value = form.name, onValueChange = { onChange(form.copy(name = it)) },
            label = { Text("Bezeichnung (z. B. „Treppenhausreinigung Lindenweg 8“)") },
            singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        Text("Wie oft?", style = MaterialTheme.typography.labelLarge)
        ChoiceRow(RecurringInterval.entries, form.interval, { it.label.replaceFirstChar(Char::uppercase) }, { onChange(form.withInterval(it)) }, maxPerRow = 2)
        if (form.interval.weekly) {
            // 757 (C15): a two-weekly period starts on any day; shown with its end so the weekday is clear.
            de.chc.rechnung.ui.components.DatePickerField("$startLabel ab", form.start, enabled = true, modifier = Modifier.fillMaxWidth()) { onChange(form.copy(start = it)) }
            val end = RecurringInvoices.periodEnd(form.start, form.interval)
            Text(
                "${de.chc.rechnung.domain.DueDates.weekdayName(form.start.dayOfWeek.value)}, ${form.start.format(dayFmt)} bis " +
                    "${de.chc.rechnung.domain.DueDates.weekdayName(end.dayOfWeek.value)}, ${end.format(dayFmt)}, dann immer 14 Tage weiter.",
                style = MaterialTheme.typography.bodySmall
            )
        } else MonthStepper(startLabel, form.start) { onChange(form.copy(start = it.withDayOfMonth(1))) }

        // 734 (C12, option C): the months repeat every year – said plainly, with presets and real dates below.
        Text("Jedes Jahr in diesen Monaten", style = MaterialTheme.typography.labelLarge)
        val preset = SEASONS.firstOrNull { it.second == form.mask } ?: SEASONS.last()
        // 741: four two-line buttons in a row are too tight on a phone (labels shrank or got cut) – 2 × 2 there.
        androidx.compose.foundation.layout.BoxWithConstraints {
            ChoiceRow(SEASONS, preset, { it.first }, { p -> if (p.second > 0) onChange(form.copy(mask = p.second)) }, maxPerRow = if (maxWidth < 480.dp) 2 else 4)
        }
        val first = seasonStart(form.mask)
        de.chc.rechnung.ui.components.ToggleGrid(
            options = (0 until 12).map { (first - 1 + it) % 12 + 1 },
            isSelected = { m -> RecurringInvoices.inSeason(form.mask, m) },
            label = { m -> shortMonth(m) },
            onToggle = { m -> onChange(form.copy(mask = form.mask xor (1 shl (m - 1)))) },
            perRow = 4
        )
        if (form.interval != RecurringInterval.MONTHLY) Text(
            "Bei „${form.interval.label}“ zählt der Monat, in dem ein Zeitraum beginnt.",
            style = MaterialTheme.typography.bodySmall
        )
        if (form.mask != 0) Text("Nächste Entwürfe: ${previewLine(form)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = form.endMonth != null, onCheckedChange = { on -> onChange(form.copy(endMonth = if (on) form.start.plusMonths(11) else null)) })
            Text("Endet (letzter Monat)", Modifier.clickable { onChange(form.copy(endMonth = if (form.endMonth == null) form.start.plusMonths(11) else null)) })
        }
        form.endMonth?.let { MonthStepper("Letzter Monat", it) { m -> onChange(form.copy(endMonth = m.withDayOfMonth(1))) } }
        if (form.mask == 0) Text("Bitte mindestens einen Monat wählen.", color = de.chc.rechnung.ui.theme.AppColors.current.danger, style = MaterialTheme.typography.bodySmall)
        if (form.endMonth != null && form.endMonth.isBefore(form.start.withDayOfMonth(1))) Text(
            "Der letzte Monat liegt vor dem ersten Zeitraum.", color = de.chc.rechnung.ui.theme.AppColors.current.danger, style = MaterialTheme.typography.bodySmall
        )

        // 734 (C13): when is the payment due?
        HorizontalDivider()
        Text("Wann ist die Zahlung fällig?", style = MaterialTheme.typography.labelLarge)
        val choices = if (form.interval.weekly) listOf("weekday", "term") else listOf("first", "exact", "term")
        val choice = when { form.dueRule == DueRule.PAYMENT_TERM -> "term"; form.interval.weekly -> "weekday"; form.exact -> "exact"; else -> "first" }
        ChoiceRow(choices, choice, { when (it) { "first" -> "Am 1. des Monats"; "exact" -> "Genauer Tag"; "weekday" -> "An einem Wochentag"; else -> "Tage nach Rechnung" } }, { c ->
            onChange(when (c) {
                "first" -> form.copy(dueRule = DueRule.DAY_OF_MONTH, dueDay = 1, exact = false)
                "exact" -> form.copy(dueRule = if (form.dueRule == DueRule.PAYMENT_TERM) DueRule.DAY_OF_MONTH else form.dueRule, exact = true)
                "weekday" -> form.copy(dueRule = DueRule.WEEKDAY_AFTER, exact = false)
                else -> form.copy(dueRule = DueRule.PAYMENT_TERM, exact = false)
            })
        }, maxPerRow = 3)
        if (choice == "weekday") {
            ChoiceRow((1..7).toList(), form.dueWeekday, { de.chc.rechnung.domain.DueDates.weekdayName(it).take(2) }, { onChange(form.copy(dueWeekday = it)) }, maxPerRow = 4)
        }
        if (choice == "exact") {
            ChoiceRow(listOf(DueRule.DAY_OF_MONTH, DueRule.NTH_WEEKDAY), form.dueRule, { if (it == DueRule.DAY_OF_MONTH) "Tag im Monat" else "Wochentag" }, { r ->
                onChange(form.copy(dueRule = r, dueDay = if (r == DueRule.NTH_WEEKDAY) form.dueDay.coerceIn(1, 5) else form.dueDay))
            }, maxPerRow = 2)
            if (form.dueRule == DueRule.DAY_OF_MONTH) {
                NumberStepper("Tag im Monat", form.dueDay, 1..31, { if (it >= 31) "letzter Tag" else "$it." }) { onChange(form.copy(dueDay = it)) }
            } else {
                ChoiceRow((1..5).toList(), form.dueDay.coerceIn(1, 5), { if (it == 5) "Letzter" else "$it." }, { onChange(form.copy(dueDay = it)) }, maxPerRow = 5)
                ChoiceRow((1..7).toList(), form.dueWeekday, { de.chc.rechnung.domain.DueDates.weekdayName(it).take(2) }, { onChange(form.copy(dueWeekday = it)) }, maxPerRow = 4)
            }
        }
        if (choice == "term") {
            NumberStepper("Tage nach Rechnungsdatum", form.termDays, 0..365, { de.chc.rechnung.ui.components.counted(it, "Tag", "Tage") }) { onChange(form.copy(termDays = it)) }
        }
        val cal = settings?.let { de.chc.rechnung.domain.Holidays.calendarOf(it) } ?: de.chc.rechnung.domain.Holidays.Calendar("")
        val nextPeriod = RecurringInvoices.upcoming(form.asPlan(), 1).firstOrNull()
        Text(
            buildString {
                append("Fällig " + de.chc.rechnung.domain.DueDates.describe(form.dueRule, form.dueDay, form.dueWeekday, form.termDays) + ".")
                if (form.dueRule != DueRule.PAYMENT_TERM) {
                    append(" Fällt der Tag auf ein Wochenende oder einen Feiertag, gilt der nächste Werktag")
                    append(if (cal.state.isBlank()) " (Feiertage: nur bundesweite – Bundesland in den Einstellungen wählen)." else " (${de.chc.rechnung.domain.Holidays.STATES[cal.state]}).")
                }
                nextPeriod?.let { (s, e) ->
                    val due = de.chc.rechnung.domain.DueDates.dueDate(form.dueRule, form.dueDay, form.dueWeekday, form.termDays, e, maxOf(e, LocalDate.now()), cal)
                    append(" Für ${RecurringInvoices.periodLabel(s, e)}: ${de.chc.rechnung.domain.DueDates.weekdayName(due.dayOfWeek.value)}, ${due.format(dayFmt)}.")
                }
            },
            style = MaterialTheme.typography.bodySmall
        )
    }
}

/**
 * 734 (C13, Claas 12.12.): due dates before today are allowed after a confirmation. Returns the text, or null if
 * no draft would be due before today.
 */
private suspend fun pastDueText(app: de.chc.rechnung.RechnungApp, plan: RecurringInvoice, customerId: Long): String? {
    val today = LocalDate.now()
    val settings = app.settingsRepository.settingsFlow.first()
    val cal = RecurringInvoices.calendarFor(app, settings, customerId)
    val now = RecurringInvoices.immediateDrafts(plan, today, cal)
    val past = now.filter { it.second.isBefore(today) }
    if (past.isEmpty()) return null
    val fmt = java.time.format.DateTimeFormatter.ofPattern("d. MMMM yyyy", Locale.GERMANY)
    val first = if (past.size == 1) "Die erste Zahlung ist am ${past[0].second.format(fmt)} fällig – also vor heute."
        else "Die ersten ${past.size} Zahlungen (${past.first().second.format(fmt)} bis ${past.last().second.format(fmt)}) sind vor heute fällig."
    val drafts = if (now.size == 1) " Der Entwurf dafür wird sofort angelegt." else " Die ${now.size} Entwürfe dafür werden sofort angelegt."
    return "$first$drafts Stimmt das so?"
}

/**
 * 730: „Als wiederkehrend einrichten“ – from an invoice (draft or issued). Customer, template, payment, delivery
 * address and all positions are copied; the app then creates a draft at the end of every period.
 */
@Composable
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
fun RecurringSetupPage(invoiceId: Long, onDismiss: () -> Unit, onCreated: (String) -> Unit) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    var form by remember { mutableStateOf<PlanForm?>(null) }
    var saving by remember { mutableStateOf(false) }
    var customerId by remember { mutableStateOf(0L) }
    var pastDue by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(invoiceId) {
        val (inv, _) = app.invoiceRepository.getInvoiceWithLineItems(invoiceId) ?: return@LaunchedEffect
        val customer = app.database.customerDao().getById(inv.customerId)
        customerId = inv.customerId
        form = PlanForm(customer?.name.orEmpty(), RecurringInterval.MONTHLY, RecurringInvoices.defaultFirstStart(inv), RecurringInvoice.ALL_MONTHS, null,
            termDays = inv.paymentTermsDays.coerceAtLeast(0))
    }
    fun create(f: PlanForm) {
        // Two quick taps would set up two plans, and both would make an invoice every time. It stays „saving“ after success: the page closes.
        if (saving) return
        saving = true
        scope.launch {
            RecurringInvoices.createFromInvoice(app, invoiceId, f.name, f.interval, f.start, f.mask, f.endDate, f.dueRule, f.dueDay, f.dueWeekday, f.termDays)
            val first = RecurringInvoices.nextBilledPeriod(f.asPlan())
            onCreated(
                "Eingerichtet: ${f.name.trim()}." + (first?.let { (s, e) -> " Erste Rechnung zum Prüfen am ${maxOf(e, LocalDate.now()).format(dayFmt)} (${RecurringInvoices.periodLabel(s, e)})." } ?: "")
            )
        }
    }
    // 743 (interface rule 10, Claas 17.12.2026): about ten inputs – a page, not a dialog. Back arrow, the bottom
    // bar stays visible; on a tablet it fills the detail pane next to the list.
    androidx.activity.compose.BackHandler(enabled = !saving) { onDismiss() }
    androidx.compose.material3.Scaffold(topBar = {
        androidx.compose.material3.TopAppBar(
            title = { Text("Wiederkehrend einrichten") },
            navigationIcon = {
                de.chc.rechnung.ui.components.IconButton(onClick = { if (!saving) onDismiss() }) {
                    androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                }
            }
        )
    }) { padding ->
        val f = form
        if (f == null) CircularProgressIndicator(Modifier.padding(padding).padding(16.dp))
        else Column(
            Modifier.padding(padding).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(Gap.s)
        ) {
            Text(
                "Kunde, Positionen, Preise und Zahlungsart werden übernommen. Am Ende jedes Zeitraums legt die App " +
                    "eine Rechnung zum Prüfen an – Sie sehen sie an und schließen sie ab. Es geht nichts von allein hinaus.",
                style = MaterialTheme.typography.bodySmall
            )
            PlanFields(f) { form = it }
            de.chc.rechnung.ui.components.GreyButton("Einrichten", f.open,
                { scope.launch { pastDue = pastDueText(app, f.asPlan(), customerId); if (pastDue == null) create(f) } },
                Modifier.fillMaxWidth(), enabled = !saving)
        }
    }
    pastDue?.let { text ->
        PastDueDialog(text, onChange = { pastDue = null }, onConfirm = { pastDue = null; form?.let { create(it) } })
    }
}

/** 734 (C13): „Zahlung vor heute fällig“ – allowed after the user confirms. */
@Composable
private fun PastDueDialog(text: String, onChange: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onChange,
        title = { Text("Zahlung vor heute fällig") },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Ja, so übernehmen") } },
        dismissButton = { TextButton(onClick = onChange) { Text("Ändern") } }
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
                                "Zum Prüfen" + (if (s != null && e != null) " · ${RecurringInvoices.periodLabel(s, e)}" else "") + " · antippen zum Ansehen",
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (inv.internalNote == RecurringInvoices.RESTORE_NOTE) Text(
                                "Nach Wiederherstellung angelegt – bitte prüfen, ob schon berechnet",
                                style = MaterialTheme.typography.bodySmall, color = de.chc.rechnung.ui.theme.AppColors.current.danger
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
                        Text("Fällig " + de.chc.rechnung.domain.DueDates.describe(plan.dueRule, plan.dueDay, plan.dueWeekday, plan.paymentTermsDays), style = MaterialTheme.typography.bodySmall)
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
                        // Issued from another page meanwhile: neither „abgeschlossen“ now nor a failure.
                        if (app.invoiceRepository.isIssued(inv.id)) continue
                        // 747 (module session): free version – over the limit the invoice stays „Zum Prüfen“.
                        if (!de.chc.rechnung.domain.Kostenlos.rechnungMoeglich(app, inv.customerId)) {
                            failed += "${names[inv.customerId] ?: "–"}: kostenlos sind ${de.chc.rechnung.domain.Kostenlos.RECHNUNGEN_JE_KUNDE} Rechnungen je Kunde"
                            continue
                        }
                        runCatching { app.invoiceRepository.finalize(inv.id) }
                            .onSuccess { ok++ }
                            .onFailure { failed += "${names[inv.customerId] ?: "–"}: ${de.chc.rechnung.ui.components.ownReason(it) ?: "nicht erstellt, bitte noch einmal versuchen"}" }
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
    var pastDue by remember { mutableStateOf<String?>(null) }
    val kleinunternehmer by remember { app.settingsRepository.settingsFlow }.collectAsState(initial = null)

    LaunchedEffect(planId) {
        val p = app.database.recurringInvoiceDao().getById(planId) ?: return@LaunchedEffect
        plan = p
        active = p.active
        intro = p.introText.orEmpty()
        customerName = app.database.customerDao().getById(p.customerId)?.name.orEmpty()
        form = PlanForm.of(p)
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
                label = { Text("Einleitungstext (leer = Standard aus den Einstellungen)") },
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
            fun doSave() {
                scope.launch {
                    val updated = f.asPlan(p).copy(active = active, introText = intro.trim().ifBlank { null })
                    RecurringInvoices.save(app, updated, lineForms.map { it.line.copy(quantity = parse(it.qty)!!, unitPriceNet = parse(it.price)!!) })
                    plan = updated
                    saved = "Gespeichert. Gilt für die nächsten Entwürfe – bereits erstellte Rechnungen bleiben, wie sie sind."
                }
            }
            pastDue?.let { text -> PastDueDialog(text, onChange = { pastDue = null }, onConfirm = { pastDue = null; doSave() }) }
            de.chc.rechnung.ui.components.GreyButton("Speichern",
                f.open + de.chc.rechnung.ui.components.openPoints((!linesValid) to de.chc.rechnung.ui.components.OpenPoint("je Position Beschreibung, Menge und Preis")),
                {
                    scope.launch {
                        pastDue = if (active) pastDueText(app, f.asPlan(p), p.customerId) else null
                        if (pastDue == null) doSave()
                    }
                }, Modifier.actionButton())
        }
    }

    if (confirmDelete) de.chc.rechnung.ui.components.LoudConfirmDialog(
        title = "Wiederkehrende Rechnung löschen?",
        confirmLabel = "Wiederkehrende Rechnung löschen",
        onConfirm = {
            confirmDelete = false
            scope.launch { plan?.let { RecurringInvoices.delete(app, it) }; onBack() }
        },
        onDismiss = { confirmDelete = false }
    ) {
        de.chc.rechnung.ui.components.CannotBeUndone()
        Text("Es werden keine weiteren Rechnungen zum Prüfen erstellt. Bereits erstellte Rechnungen bleiben erhalten.")
    }
}
