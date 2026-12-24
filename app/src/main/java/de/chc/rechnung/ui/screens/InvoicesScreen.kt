package de.chc.rechnung.ui.screens
import de.chc.rechnung.ui.components.FilterChip
import de.chc.rechnung.ui.components.OutlinedButton
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.FloatingActionButton

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.*
import de.chc.rechnung.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.domain.InvoiceTotals
import de.chc.rechnung.domain.PaymentEvaluator
import de.chc.rechnung.domain.PaymentStatus
import de.chc.rechnung.domain.TaxCalculator
import de.chc.rechnung.ui.rechnungApp
import de.chc.rechnung.ui.components.focusFrame
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.util.Locale

private val eurFmt = NumberFormat.getCurrencyInstance(Locale.GERMANY)
private val dateFmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoicesScreen(
    onOpenInvoice: (Long) -> Unit,
    onOpenImported: (Long) -> Unit = {},
    onImport: () -> Unit = {},
    onOpenBackup: () -> Unit = {},
    onOpenRecurring: () -> Unit = {},
    selectedId: Long? = null,
    /** Finalized and cancelled invoices open in the preview (payments, PDF, sharing), drafts in the editor (D11). */
    onOpenPreview: (Long) -> Unit = onOpenInvoice,
    /** 743 (menu B, rule 4): the list is a page of Verkauf/Geld – back to the area page. */
    onBack: (() -> Unit)? = null
) {
    val app = rechnungApp()
    val invoices by app.database.invoiceDao().observeAll().collectAsState(initial = emptyList())
    val smallBusinessToday by androidx.compose.runtime.remember { app.settingsRepository.settingsFlow.map<_, Boolean?> { it.isKleinunternehmer } }.collectAsState(initial = null)
    val kleinunternehmer = smallBusinessToday == true
    val customersById by androidx.compose.runtime.remember(app.database) { app.database.customerDao().observeAll().map { list -> list.associateBy { it.id } } }
        .collectAsState(initial = emptyMap())
    // 0.8.0: views + sorting, remembered per list.
    val scope = rememberCoroutineScope()
    val allItems by app.database.invoiceLineItemDao().observeAll().collectAsState(initial = emptyList())
    val allPayments by app.database.paymentDao().observeAll().collectAsState(initial = emptyList())
    val viewName by app.settingsRepository.uiChoice("invoices_view", "ALL").collectAsState(initial = "ALL")
    val sortName by app.settingsRepository.uiChoice("invoices_sort", "DATE").collectAsState(initial = "DATE")
    val descName by app.settingsRepository.uiChoice("invoices_desc", "true").collectAsState(initial = "true")
    val view = de.chc.rechnung.domain.InvoiceListView.parseView(viewName)
    val sort = de.chc.rechnung.domain.InvoiceListView.parseSort(sortName)
    val desc = descName == "true"
    val rows = remember(invoices, allItems, allPayments, customersById, smallBusinessToday) {
        de.chc.rechnung.domain.InvoiceListView.rows(invoices, allItems, allPayments, customersById.mapValues { it.value.name }, smallBusinessToday)
    }
    val shown = remember(rows, view, sort, desc) { de.chc.rechnung.domain.InvoiceListView.apply(rows, view, sort, desc) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Rechnungen") },
                navigationIcon = { if (onBack != null) de.chc.rechnung.ui.components.IconButton(onClick = onBack) { androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück") } },
                actions = {
                    de.chc.rechnung.ui.components.SortMenu(
                        options = de.chc.rechnung.domain.InvoiceListView.Sort.values().toList(), selected = sort, descending = desc,
                        label = { it.label },
                        onChange = { s, d -> scope.launch { app.settingsRepository.setUiChoice("invoices_sort", s.name); app.settingsRepository.setUiChoice("invoices_desc", d.toString()) } }
                    )
                    de.chc.rechnung.ui.components.TopBarAction(Icons.Filled.Repeat, "Wiederkehrende Rechnungen", onOpenRecurring)
                    de.chc.rechnung.ui.components.TopBarAction(Icons.Filled.UploadFile, "Alte importieren", onImport)
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { onOpenInvoice(0L) }) { Icon(Icons.Filled.Add, contentDescription = "Neue Rechnung") }
        }
    ) { padding ->
        if (invoices.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(24.dp)) {
                    Text("Noch keine Rechnung angelegt.")
                    de.chc.rechnung.ui.components.Button(onClick = { onOpenInvoice(0L) }) { Text("Erste Rechnung schreiben") }
                    // 0.7.1: on a fresh install, offer sample data to try things out (removable via "Übungsdaten löschen").
                    val scope = rememberCoroutineScope()
                    var offerSample by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) { offerSample = de.chc.rechnung.domain.SampleData.canOffer(app) }
                    if (offerSample) {
                        OutlinedButton(materialDefaults = true, onClick = { scope.launch { de.chc.rechnung.domain.SampleData.load(app); offerSample = false } }) {
                            Text("Beispieldaten zum Ausprobieren laden")
                        }
                        Text(
                            "Legt drei TEST-Kunden und zwei Rechnungsentwürfe an. Vor dem echten Start entfernen Sie alles mit Mehr → Firmendaten & Steuer → „Übungsdaten löschen“.",
                            style = MaterialTheme.typography.bodySmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(padding)) {
                item { BackupWarning(onOpenBackup) }
                // § 19 UStG limit: only from 80 % of 25,000 € (full view under Optionen → Basisdaten).
                if (kleinunternehmer) item {
                    de.chc.rechnung.ui.components.KleinunternehmerLimitCard(
                        refreshKey = invoices, onlyWhenWarning = true,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
                item {
                    // 769: only filters with entries; what doesn't fit wraps instead of hiding at the edge.
                    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                    androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        de.chc.rechnung.domain.InvoiceListView.offered(rows, view).forEach { (v, n) ->
                            FilterChip(
                                selected = v == view,
                                onClick = { scope.launch { app.settingsRepository.setUiChoice("invoices_view", v.name) } },
                                label = { Text("${v.label} ($n)") },
                                materialDefaults = true
                            )
                        }
                    }
                }
                if (shown.isEmpty()) item {
                    Text("Keine Rechnungen in der Ansicht „${view.label}“.", modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
                }
                items(shown.map { it.invoice }, key = { it.id }) { invoice ->
                    InvoiceRow(invoice, customersById[invoice.customerId]?.name ?: "–", app, smallBusinessToday, selected = invoice.id == selectedId) {
                        when {
                            invoice.isImported -> onOpenImported(invoice.id)
                            invoice.status == InvoiceStatus.DRAFT -> onOpenInvoice(invoice.id)
                            else -> onOpenPreview(invoice.id)
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun InvoiceRow(invoice: Invoice, customerName: String, app: de.chc.rechnung.RechnungApp, smallBusinessToday: Boolean?, selected: Boolean = false, onClick: () -> Unit) {
    // Observed (not loaded once): on the tablet the list stays visible next to the editor/preview,
    // so a changed draft or a new payment must update the row right away (fixed in 0.6.0-beta.2).
    val withItems by remember(invoice.id) { app.database.invoiceDao().observeWithLineItems(invoice.id) }.collectAsState(initial = null)
    val payments by remember(invoice.id) { app.database.paymentDao().observeForInvoice(invoice.id) }.collectAsState(initial = emptyList())
    val totals: InvoiceTotals? = remember(withItems, smallBusinessToday) {
        withItems?.let { TaxCalculator.totalsFor(TaxCalculator.asShown(it.invoice, smallBusinessToday), it.lineItems) }
    }
    val paymentStatus: PaymentStatus? = remember(withItems, totals, payments) {
        val inv = withItems?.invoice
        if (inv != null && totals != null && inv.status == InvoiceStatus.FINALIZED)
            PaymentEvaluator.evaluateInvoice(inv, totals.grossTotal, payments.map { it.amount })
        else null
    }
    ListItem(
        headlineContent = { Text(if (invoice.isStornoInvoice) "${invoice.invoiceNumber} (Stornorechnung)" else invoice.invoiceNumber ?: "Noch ohne Nummer") },
        supportingContent = {
            Column {
                Text("$customerName · ${invoice.invoiceDate.format(dateFmt)}")
                // 733: "2. Abschlag · Badsanierung Lindenweg 8" / "Schlussrechnung · …"
                if (invoice.invoiceKind != de.chc.rechnung.data.InvoiceKind.NORMAL && !invoice.isStornoInvoice) Text(
                    listOfNotNull(
                        if (invoice.invoiceKind == de.chc.rechnung.data.InvoiceKind.PARTIAL) (invoice.partialNo?.let { "$it. " } ?: "") + "Abschlag" else "Schlussrechnung",
                        invoice.advanceLabel.ifBlank { null }
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium
                )
                paymentStatus?.let { ps ->
                    val (text, kind) = when {
                        ps.isFullyPaid -> "Bezahlt" to de.chc.rechnung.ui.components.StatusKind.SUCCESS
                        ps.isOverdue && ps.overdueAmount.compareTo(ps.amountDue) != 0 ->
                            "Überfällig: ${eurFmt.format(ps.overdueAmount)} (offen ${eurFmt.format(ps.amountDue)})" to de.chc.rechnung.ui.components.StatusKind.DANGER
                        ps.isOverdue -> "Überfällig: ${eurFmt.format(ps.amountDue)}" to de.chc.rechnung.ui.components.StatusKind.DANGER
                        else -> "Offen: ${eurFmt.format(ps.amountDue)}" to de.chc.rechnung.ui.components.StatusKind.NEUTRAL
                    }
                    de.chc.rechnung.ui.components.StatusLabel(text, kind)
                }
                if (invoice.installmentCount > 1) {
                    Text("${invoice.installmentCount} Raten ${invoice.installmentInterval.label}", style = MaterialTheme.typography.labelSmall)
                }
                if (!invoice.taxRelevant) {
                    de.chc.rechnung.ui.components.StatusLabel("Nicht steuerrelevant", de.chc.rechnung.ui.components.StatusKind.WARNING)
                }
            }
        },
        trailingContent = {
            Column(horizontalAlignment = Alignment.End) {
                Text(totals?.grossTotal?.let { eurFmt.format(it) } ?: "…", style = de.chc.rechnung.ui.theme.figures(androidx.compose.material3.LocalTextStyle.current))
                if (invoice.isImported) de.chc.rechnung.ui.components.StatusLabel("Importiert", de.chc.rechnung.ui.components.StatusKind.NEUTRAL)
                else if (invoice.isStornoInvoice) de.chc.rechnung.ui.components.StatusLabel("Storno", de.chc.rechnung.ui.components.StatusKind.DANGER)
                else StatusChip(invoice.status)
            }
        },
        colors = if (selected) ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.secondaryContainer) else ListItemDefaults.colors(),
        modifier = Modifier.focusFrame(androidx.compose.ui.graphics.RectangleShape).clickable(onClick = onClick)
    )
}

@Composable
private fun StatusChip(status: InvoiceStatus) {
    val (label, kind) = when (status) {
        InvoiceStatus.DRAFT -> "Zum Prüfen" to de.chc.rechnung.ui.components.StatusKind.NEUTRAL
        InvoiceStatus.FINALIZED -> "Abgeschlossen" to de.chc.rechnung.ui.components.StatusKind.SUCCESS
        InvoiceStatus.CANCELLED -> "Storniert" to de.chc.rechnung.ui.components.StatusKind.DANGER
    }
    de.chc.rechnung.ui.components.StatusLabel(label, kind)
}

/**
 * Shown only when a backup target is set up but backups are failing or have
 * not succeeded for 3 days — a silent cloud problem should not go unnoticed.
 */
@Composable
private fun BackupWarning(onOpenBackup: () -> Unit) =
    BackupAlert(onOpenBackup, showNotSetUp = false, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp))
