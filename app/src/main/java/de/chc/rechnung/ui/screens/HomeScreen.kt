package de.chc.rechnung.ui.screens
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
    onOpenCustomer: (Long) -> Unit = {},
    onNewExpense: () -> Unit = {},
    onOpenBelege: () -> Unit = {}
) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    val settings by app.settingsRepository.settingsFlow.collectAsState(initial = BusinessSettings())
    val invoices by app.database.invoiceDao().observeAll().collectAsState(initial = emptyList())
    var summary by remember { mutableStateOf<HomeSummary.Summary?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    LaunchedEffect(invoices, refresh) { summary = HomeSummary.compute(app) }
    var showPaymentPicker by remember { mutableStateOf(false) }

    Scaffold(topBar = { TopAppBar(title = { Text("Home") }) }) { padding ->
        val s = summary
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1 · Header
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(settings.businessName.ifBlank { "Ihr Betrieb" }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d. MMMM yyyy", Locale.GERMANY)) +
                        (s?.let { " · Nächste Rechnungsnummer: ${it.nextInvoiceNumber}" } ?: ""),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 2 · Quick actions
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickAction("Neue Rechnung", Icons.Filled.Add, primary = true, onClick = onNewInvoice)
                QuickAction("Zahlung erfassen", Icons.Filled.Euro, onClick = { showPaymentPicker = true })
                QuickAction("Neuer Kunde", Icons.Filled.PersonAdd, onClick = onNewCustomer)
                QuickAction("Neues Angebot", Icons.Filled.RequestQuote, onClick = onNewOffer)
                QuickAction("Neuer Auftrag", Icons.Filled.LocalShipping, onClick = onNewOrder)
                QuickAction("Beleg erfassen", Icons.Filled.ReceiptLong, onClick = onNewExpense)
            }
            TextButton(onClick = onOpenBelege) { Text("Belege & Ausgaben ansehen") }

            if (s != null && !s.hasAnyData) {
                GettingStarted(onDone = { refresh++ })
            }

            // 3 · To Do
            if (s != null) {
                Text("To Do", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                BackupWarningLine(onOpenBackup)
                if (s.todoCount == 0) {
                    Text("Alles erledigt – nichts überfällig, keine offenen Entwürfe.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TodoGroup("Überfällig", s.overdue, highlight = true, total = s.overdueAmount.takeIf { s.overdue.isNotEmpty() }, onOpen = onOpenInvoice)
                TodoGroup("Entwürfe, noch nicht abgeschlossen", s.drafts, onOpen = onOpenDraft)
                TodoGroup("Aufträge bestätigt, noch nicht geliefert", s.ordersToDeliver, onOpen = onOpenOrder)
                TodoGroup("Angebote laufen bald ab (${HomeSummary.OFFER_WARN_DAYS} Tage)", s.offersExpiring, onOpen = onOpenOffer)
                TodoGroup("Kunden unvollständig (Entwurf)", s.draftCustomers, onOpen = onOpenCustomer)

                // 4 · This year
                Text("Dieses Jahr", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Figure("Umsatz ${LocalDate.now().year} bisher", eurHome.format(s.revenueThisYear), "alle abgeschlossenen Rechnungen, bezahlt oder nicht", Modifier.weight(1f))
                    Figure("Offen", eurHome.format(s.openAmount), "${s.openInvoices.size} Rechnung(en) noch nicht bezahlt", Modifier.weight(1f))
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
private fun QuickAction(label: String, icon: ImageVector, primary: Boolean = false, onClick: () -> Unit) {
    // Compact, so two fit side by side on a phone.
    val pad = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
    val content: @Composable RowScope.() -> Unit = {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
    if (primary) Button(onClick = onClick, contentPadding = pad, content = content)
    else OutlinedButton(onClick = onClick, contentPadding = pad, content = content)
}

@Composable
private fun TodoGroup(title: String, items: List<HomeSummary.Item>, highlight: Boolean = false, total: java.math.BigDecimal? = null, onOpen: (Long) -> Unit) {
    if (items.isEmpty()) return
    var expanded by remember { mutableStateOf(false) }
    val shown = if (expanded) items else items.take(3)
    Card(
        colors = CardDefaults.cardColors(containerColor = if (highlight) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(vertical = 8.dp)) {
            Text(
                "$title: ${items.size}" + (total?.let { " · ${eurHome.format(it)}" } ?: ""),
                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
            shown.forEach { item ->
                ListItem(
                    headlineContent = { Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    supportingContent = { Text(item.detail) },
                    colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                    modifier = Modifier.clickable { onOpen(item.id) }
                )
            }
            if (items.size > 3) {
                TextButton(onClick = { expanded = !expanded }, modifier = Modifier.padding(horizontal = 8.dp)) {
                    Text(if (expanded) "Weniger anzeigen" else "Alle ${items.size} anzeigen")
                }
            }
        }
    }
}

@Composable
private fun Figure(label: String, value: String, note: String, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Same rule as the Rechnungen list: only when backups are set up but failing or stale for 3 days. */
@Composable
private fun BackupWarningLine(onOpenBackup: () -> Unit) {
    val app = rechnungApp()
    val config = remember { de.chc.rechnung.domain.backup.BackupConfig(app) }
    val threeDays = 3L * 24 * 60 * 60 * 1000
    val stale = config.targetKind != null && config.lastSuccessAt > 0 && System.currentTimeMillis() - config.lastSuccessAt > threeDays
    val notSetUp = config.targetKind == null
    if (!notSetUp && config.lastError == null && !stale) return
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onOpenBackup),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Text(
            when {
                notSetUp -> "Datensicherung ist noch nicht eingerichtet. Tippen zum Einrichten."
                config.lastError != null -> "Datensicherung: ${config.lastError} Tippen zum Prüfen."
                else -> "Datensicherung: seit über 3 Tagen keine erfolgreiche Sicherung. Tippen zum Prüfen."
            },
            modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium
        )
    }
}

/** Shown while the app holds no customers and no invoices yet. */
@Composable
private fun GettingStarted(onDone: () -> Unit) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    var canOfferSample by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { canOfferSample = de.chc.rechnung.domain.SampleData.canOffer(app) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("So fangen Sie an", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("1. Optionen: eigene Firmendaten, Steuernummer und Bankverbindung eintragen.", style = MaterialTheme.typography.bodyMedium)
            Text("2. Artikel & Leistungen: Ihre Preisliste anlegen – auch Lieferung, Anfahrt & Co.", style = MaterialTheme.typography.bodyMedium)
            Text("3. Kunden anlegen und die erste Rechnung schreiben – zum Üben mit Kunden, deren Name mit „TEST“ beginnt.", style = MaterialTheme.typography.bodyMedium)
            Text("4. Optionen → Datensicherung einrichten.", style = MaterialTheme.typography.bodyMedium)
            if (canOfferSample) {
                OutlinedButton(onClick = { scope.launch { de.chc.rechnung.domain.SampleData.load(app); canOfferSample = false; onDone() } }) {
                    Text("Beispieldaten zum Ausprobieren laden")
                }
            }
        }
    }
}
