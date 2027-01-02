package de.chc.rechnung.ui.screens
import de.chc.rechnung.ui.components.counted
import de.chc.rechnung.ui.components.Card
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.bleed
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import de.chc.rechnung.ui.components.TopAppBar

import de.chc.rechnung.ui.components.AlertDialog
import de.chc.rechnung.ui.components.TextButton
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Euro
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.*
import de.chc.rechnung.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.chc.rechnung.data.BusinessSettings
import de.chc.rechnung.domain.HomeSummary
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val eurHome: NumberFormat = NumberFormat.getCurrencyInstance(Locale.GERMANY)

/**
 * Home (0.7.2): the screen the app opens on - "what needs doing now" plus two figures for the
 * year. Kept to the current state on purpose; trends and breakdowns are the Auswertungen module.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    onNewInvoice: () -> Unit,
    onNewCustomer: () -> Unit,
    onNewOffer: () -> Unit,
    onNewOrder: () -> Unit,
    onOpenInvoice: (Long) -> Unit,
    onOpenDraft: (Long) -> Unit,
    onOpenOrder: (Long) -> Unit,
    onOpenOffer: (Long) -> Unit,
    onOpenBackup: () -> Unit,
    /** 722: the "nicht eingerichtet" hint opens the setup wizard directly. */
    onSetUpBackup: () -> Unit = onOpenBackup,
    onOpenCustomer: (Long) -> Unit = {},
    onNewExpense: () -> Unit = {},
    onOpenBelege: () -> Unit = {},
    /** 736: module "Zeiten & Projekte". */
    onNewTimeEntry: () -> Unit = {},
    onOpenZeiten: () -> Unit = {},
    /** 737: the "noch nicht abgerechnet" line opens the list of open hours. */
    onOpenZeitenOpen: () -> Unit = onOpenZeiten,
    /** 773 (A3): open the form in which this input waits. */
    onOpenWaiting: (type: String, recordId: Long) -> Unit = { _, _ -> }
) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    val settings by app.settingsRepository.settingsFlow.collectAsState(initial = BusinessSettings())
    val invoices by app.database.invoiceDao().observeAll().collectAsState(initial = emptyList())
    var summary by remember { mutableStateOf<HomeSummary.Summary?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    LaunchedEffect(invoices, refresh) { summary = HomeSummary.compute(app) }
    var showPaymentPicker by remember { mutableStateOf(false) }
    val waiting = de.chc.rechnung.ui.components.rememberWaiting(de.chc.rechnung.ui.components.Unfinished.TYPES.keys, again = refresh) { aboutWaiting(app, it) }
    // 758 (module entry points): once receipts live in the installed Belege app, „Beleg erfassen“ opens it – also when
    // Kontor's own Belege area is switched off.
    val context = androidx.compose.ui.platform.LocalContext.current
    val belegeMoved by remember { de.chc.rechnung.verbund.BelegeMoved.flow(context) }.collectAsState()
    val belegeApp = remember(belegeMoved) { (belegeMoved ?: 0L) != 0L && de.chc.rechnung.verbund.ModuleApps.installed(context, de.chc.rechnung.verbund.ModuleApps.BELEGE) != null }

    Scaffold(topBar = { TopAppBar(title = { Text("Start") }) }) { padding -> // 743: "Start" (menu B)
        val s = summary
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1 · Header
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                de.chc.rechnung.ui.components.Greeting()
                Text(settings.businessName.ifBlank { "Ihr Betrieb" }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d. MMMM yyyy", Locale.GERMANY)) +
                        (s?.let { " · Nächste Rechnungsnummer: ${it.nextInvoiceNumber}" } ?: ""),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                // 747 (module session): what is left in the free version, only there (Claas 17.12.).
                KostenlosHinweis(refreshKey = invoices)
            }

            // 2 · Quick actions
            // 763 (Claas 19.12.): „Neue Rechnung“ alone across the full width, below it a 2×2 block of equal buttons,
            // clockwise from top left: Zahlung erfassen, Neues Angebot, Neuer Auftrag, Neuer Kunde.
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickAction("Neue Rechnung", Icons.Filled.Add, primary = true, modifier = Modifier.fillMaxWidth(), onClick = onNewInvoice)
                de.chc.rechnung.ui.components.EqualRow {
                    QuickAction("Zahlung erfassen", Icons.Filled.Euro, modifier = Modifier.weight(1f), onClick = { showPaymentPicker = true })
                    QuickAction("Neues Angebot", Icons.Filled.RequestQuote, modifier = Modifier.weight(1f), onClick = onNewOffer)
                }
                de.chc.rechnung.ui.components.EqualRow {
                    QuickAction("Neuer Kunde", Icons.Filled.PersonAdd, modifier = Modifier.weight(1f), onClick = onNewCustomer)
                    QuickAction("Neuer Auftrag", Icons.Filled.LocalShipping, modifier = Modifier.weight(1f), onClick = onNewOrder)
                }
            }
            // 736/763: the module actions sit with the links below the block („Beleg erfassen“ moved here in 763).
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                // 745: „Belege & Ausgaben“ is a switchable module; 758: also shown when the Belege app holds the receipts.
                if (de.chc.rechnung.Modules.belege || belegeApp) {
                    TextButton(onClick = onNewExpense, contentPadding = PaddingValues(vertical = 8.dp)) { Text("Beleg erfassen") }
                }
                if (de.chc.rechnung.Modules.belege) {
                    TextButton(onClick = onOpenBelege, contentPadding = PaddingValues(vertical = 8.dp)) { Text("Belege & Ausgaben ansehen") }
                }
                if (de.chc.rechnung.Modules.zeiten) {
                    TextButton(onClick = onNewTimeEntry, contentPadding = PaddingValues(vertical = 8.dp)) { Text("Zeit erfassen") }
                }
                // Termine „D“ (Claas 20.12.2026): a direct way into the Termine app, only when it is installed.
                val ctx = androidx.compose.ui.platform.LocalContext.current
                val termine = remember(refresh) { de.chc.rechnung.verbund.ModuleApps.installed(ctx, de.chc.rechnung.verbund.ModuleApps.TERMINE) != null }
                if (termine) TextButton(onClick = { de.chc.rechnung.verbund.ModuleApps.open(ctx, de.chc.rechnung.verbund.ModuleApps.TERMINE) },
                    contentPadding = PaddingValues(vertical = 8.dp)) { Text("Termine") }
            }
            if (de.chc.rechnung.Modules.zeiten && s != null && s.openBillableMinutes > 0) {
                TextButton(onClick = onOpenZeitenOpen, contentPadding = PaddingValues(vertical = 0.dp)) {
                    Text("Zeiten & Projekte: ${de.chc.rechnung.zeiten.Zeiten.hoursLabel(s.openBillableMinutes)} noch nicht abgerechnet")
                }
            }

            if (s != null && !s.hasAnyData) {
                GettingStarted(onDone = { refresh++ })
            }

            // 3 · To Do
            if (s != null) {
                Text("To Do", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                BackupWarningLine(onOpenBackup, onSetUpBackup)
                // 773 (A3): first in „To Do“.
                de.chc.rechnung.ui.components.WaitingGroup(waiting.orEmpty()) { onOpenWaiting(it.type, it.recordId) }
                if (s.todoCount == 0 && waiting?.isEmpty() == true) {
                    Text("Alles erledigt – nichts überfällig, nichts zu prüfen.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TodoGroup("Überfällig", s.overdue, highlight = true, total = s.overdueAmount.takeIf { s.overdue.isNotEmpty() }, onOpen = onOpenInvoice)
                TodoGroup("Rechnungen zum Prüfen (noch ohne Nummer)", s.drafts, onOpen = onOpenDraft)
                TodoGroup("Aufträge bestätigt, noch nicht geliefert", s.ordersToDeliver, onOpen = onOpenOrder)
                TodoGroup("Angebote laufen bald ab (${HomeSummary.OFFER_WARN_DAYS} Tage)", s.offersExpiring, onOpen = onOpenOffer)
                TodoGroup("Kunden unvollständig", s.draftCustomers, onOpen = onOpenCustomer)

                // 4 · This year
                Text("Dieses Jahr", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Row(Modifier.bleed(de.chc.rechnung.ui.components.Gap.cardBleed).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Figure("Umsatz ${LocalDate.now().year} bisher", eurHome.format(s.revenueThisYear), "alle abgeschlossenen Rechnungen, bezahlt oder nicht", Modifier.weight(1f), lead = true)
                    Figure("Offen", eurHome.format(s.openAmount), "${counted(s.openInvoices.size, "Rechnung", "Rechnungen")} noch nicht bezahlt", Modifier.weight(1f))
                }
                if (settings.isKleinunternehmer) {
                    de.chc.rechnung.ui.components.KleinunternehmerLimitCard(refreshKey = invoices, onlyWhenWarning = false, offerProjection = true)
                }

                // 5 · Module teaser
                Text(
                    "Mehr Auswertungen (Verläufe, Vergleiche, Kunden und Artikel): Modul „Auswertungen“ – in Entwicklung.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
        }
    }

    if (showPaymentPicker) {
        val open = summary?.openInvoices.orEmpty()
        AlertDialog(
            onDismissRequest = { showPaymentPicker = false },
            title = { Text("Zahlung erfassen – für welche Rechnung?") },
            text = {
                if (open.isEmpty()) Text("Keine offene Rechnung.")
                else Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    open.forEach { item ->
                        ListItem(
                            headlineContent = { Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            supportingContent = { Text(item.detail) },
                            modifier = Modifier.clickable { showPaymentPicker = false; onOpenInvoice(item.id) }
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPaymentPicker = false }) { Text("Schließen") } }
        )
    }
}

@Composable
private fun QuickAction(label: String, icon: ImageVector, primary: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    // Compact, so two fit side by side on a phone; equal width and height (725).
    val pad = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
    val content: @Composable RowScope.() -> Unit = {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
        de.chc.rechnung.ui.components.FitText(label, style = MaterialTheme.typography.labelLarge, wrap = false)
    }
    val m = modifier.height(48.dp)
    if (primary) Button(onClick = onClick, modifier = m, contentPadding = pad, materialDefaults = true, content = content)
    else OutlinedButton(onClick = onClick, modifier = m, contentPadding = pad, materialDefaults = true, content = content)
}

@Composable
private fun TodoGroup(title: String, items: List<HomeSummary.Item>, highlight: Boolean = false, total: java.math.BigDecimal? = null, onOpen: (Long) -> Unit) {
    if (items.isEmpty()) return
    var expanded by remember { mutableStateOf(false) }
    val shown = if (expanded) items else items.take(3)
    Card(
        colors = CardDefaults.cardColors(containerColor = if (highlight) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth().bleed(de.chc.rechnung.ui.components.Gap.cardBleed),
        overdue = highlight
    ) {
        // 725: title and rows start on the page's text edge (card reaches into the page margin).
        val inset = de.chc.rechnung.ui.components.Gap.cardBleed
        Column(Modifier.padding(vertical = 8.dp)) {
            Text(
                "$title: ${items.size}" + (total?.let { " · ${eurHome.format(it)}" } ?: ""),
                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = inset, vertical = 4.dp)
            )
            shown.forEach { item ->
                Column(Modifier.fillMaxWidth().clickable { onOpen(item.id) }.padding(horizontal = inset, vertical = 8.dp)) {
                    Text(item.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    // 747: on the filled overdue card of the optional styles the detail line uses the card's text colour.
                    Text(item.detail, style = MaterialTheme.typography.bodyMedium, color = if (highlight && de.chc.rechnung.ui.theme.LocalStyleSpec.current.filledOverdue) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (items.size > 3) {
                TextButton(onClick = { expanded = !expanded }, contentPadding = PaddingValues(horizontal = inset, vertical = 8.dp)) {
                    Text(if (expanded) "Weniger anzeigen" else "Alle ${items.size} anzeigen")
                }
            }
        }
    }
}

@Composable
private fun Figure(label: String, value: String, note: String, modifier: Modifier = Modifier, lead: Boolean = false) {
    // 757 (A14): the lead figure as the style's „player card“ (Anstoß gold); otherwise a normal card.
    val x = de.chc.rechnung.ui.theme.LocalLookExtras.current
    val legible = MaterialTheme.typography.bodyLarge.fontFamily == de.chc.rechnung.ui.theme.Hyperlegible
    val kpiBrush = x.kpiBrush
    val kpiContent = x.kpiContent
    if (lead && kpiBrush != null && kpiContent != null && !legible) {
        val sh = de.chc.rechnung.ui.theme.LocalStyleSpec.current.cardShape ?: androidx.compose.material3.CardDefaults.shape
        androidx.compose.runtime.CompositionLocalProvider(
            de.chc.rechnung.ui.theme.LocalLookExtras provides x.copy(labelColor = x.kpiLabel ?: kpiContent, labelPlaque = null)
        ) {
            Card(modifier.fillMaxHeight().background(kpiBrush, sh), shape = sh,
                colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = androidx.compose.ui.graphics.Color.Transparent, contentColor = kpiContent)) {
                FigureContent(label, value, note, kpiContent)
            }
        }
        return
    }
    Card(modifier.fillMaxHeight()) { FigureContent(label, value, note, MaterialTheme.colorScheme.onSurfaceVariant) }
}

@Composable
private fun FigureContent(label: String, value: String, note: String, noteColor: androidx.compose.ui.graphics.Color) {
    run {
        Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            de.chc.rechnung.ui.components.SmallLabel(label)
            Text(value, style = de.chc.rechnung.ui.theme.figures(MaterialTheme.typography.headlineSmall), fontWeight = FontWeight.Bold)
            Text(note, style = MaterialTheme.typography.bodySmall, color = noteColor)
        }
    }
}

/** 721: shared with the Rechnungen list – failed or missed backup (with "Jetzt sichern"), or not set up yet. */
@Composable
private fun BackupWarningLine(onOpenBackup: () -> Unit, onSetUp: () -> Unit) = BackupAlert(onOpenBackup, showNotSetUp = true, onSetUp = onSetUp)

/** Shown while the app holds no customers and no invoices yet. */
@Composable
private fun GettingStarted(onDone: () -> Unit) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    var canOfferSample by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { canOfferSample = de.chc.rechnung.domain.SampleData.canOffer(app) }
    de.chc.rechnung.ui.components.AlignedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("So fangen Sie an", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("1. Mehr → Firmendaten & Steuer: eigene Firmendaten, Steuernummer und Bankverbindung eintragen.", style = MaterialTheme.typography.bodyMedium)
            Text("2. Artikel & Leistungen: Ihre Preisliste anlegen – auch Lieferung, Anfahrt & Co.", style = MaterialTheme.typography.bodyMedium)
            Text("3. Kunden anlegen und die erste Rechnung schreiben – zum Üben mit Kunden, deren Name mit „TEST“ beginnt.", style = MaterialTheme.typography.bodyMedium)
            Text("4. Mehr → Datensicherung einrichten.", style = MaterialTheme.typography.bodyMedium)
            Text("Sie hatten schon Rechnungen vor Kontor? Mehr → Umstieg auf Kontor: Nummern fortsetzen und offene Rechnungen übernehmen.", style = MaterialTheme.typography.bodyMedium)
            if (canOfferSample) {
                OutlinedButton(materialDefaults = true, onClick = { scope.launch { de.chc.rechnung.domain.SampleData.load(app); canOfferSample = false; onDone() } }) {
                    Text("Beispieldaten zum Ausprobieren laden")
                }
            }
        }
    }
}

/** Can changes to this record still be saved? Input for a locked or deleted one is not offered (rule 3). */
internal suspend fun editableNow(app: de.chc.rechnung.RechnungApp, type: String, id: Long): Boolean = when (type) {
    "invoice" -> app.database.invoiceDao().getById(id)?.status == de.chc.rechnung.data.InvoiceStatus.DRAFT
    "offer" -> app.database.offerDao().getById(id)?.isDraft == true
    "order" -> app.database.orderDao().getById(id)?.isFixed == false
    "customer" -> app.database.customerDao().getById(id) != null
    "product" -> app.database.productDao().getById(kotlin.math.abs(id)) != null // < 0: copy of that product
    "expense" -> de.chc.rechnung.belege.BelegeEntry.receiptExists(app, id)
    // Module „Zeiten & Projekte“: a billed time entry is locked, so its unfinished changes are dropped.
    "project" -> app.database.projectDao().getById(id) != null
    "timeentry" -> app.database.timeEntryDao().getById(id)?.let { !it.isBilled } == true
    else -> true
}

/** 773 (A3): who or what a waiting input is about; null if its record can no longer be saved. */
private suspend fun aboutWaiting(app: de.chc.rechnung.RechnungApp, slot: de.chc.rechnung.ui.components.Unfinished.Slot): String? {
    if (slot.recordId != 0L && !editableNow(app, slot.type, slot.recordId)) return null
    fun value(name: String) = de.chc.rechnung.ui.components.Unfinished.value(slot, name)
    return when (slot.type) {
        "invoice", "offer", "order" -> (value("customerId") as? Long)?.let { app.database.customerDao().getById(it)?.name }
        "customer" -> (value("form") as? CustomerForm)?.name
        "product", "project" -> value("name") as? String
        "expense" -> value("supplier") as? String
        "timeentry" -> (value("project") as? Long)?.let { app.database.projectDao().getById(it)?.name }
        else -> null
    }.orEmpty()
}
