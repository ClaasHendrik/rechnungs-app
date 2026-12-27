package de.chc.rechnung.ui.screens
import kotlinx.coroutines.flow.first
import androidx.compose.material.icons.filled.UploadFile
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.IconButton

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import de.chc.rechnung.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.domain.CustomerBilling
import de.chc.rechnung.domain.firstDue
import de.chc.rechnung.ui.rechnungApp
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.util.Locale

private val historyEur = NumberFormat.getCurrencyInstance(Locale.GERMANY)
private val historyDate = DateTimeFormatter.ofPattern("dd.MM.yyyy")
private val colorOk: Color @androidx.compose.runtime.Composable get() = de.chc.rechnung.ui.theme.AppColors.current.success
private val colorOverdue: Color @androidx.compose.runtime.Composable get() = de.chc.rechnung.ui.theme.AppColors.current.danger
private val colorMuted: Color @androidx.compose.runtime.Composable get() = de.chc.rechnung.ui.theme.AppColors.current.subtle

/**
 * Rechnungshistorie of one customer: totals (billed / paid / outstanding /
 * overdue) on top, then every invoice with its payment terms, due date,
 * logged payments and status. Tapping an invoice opens its full detail view.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerHistoryScreen(
    customerId: Long,
    onBack: () -> Unit,
    onOpenInvoice: (Long) -> Unit,
    onOpenImported: (Long) -> Unit = {},
    onImport: (customerId: Long) -> Unit = {},
    /** 737: the customer's projects (module "Zeiten & Projekte"). */
    onOpenProject: (Long) -> Unit = {},
    onOpenOffer: (Long) -> Unit = {},
    onOpenOrder: (Long) -> Unit = {}
) {
    val app = rechnungApp()
    var customer by remember { mutableStateOf<Customer?>(null) }
    var summary by remember { mutableStateOf<CustomerBilling.Summary?>(null) }

    // Reload whenever invoices change (e.g. a payment logged in the detail view, then "back").
    val invoicesVersion by app.database.invoiceDao().observeAll().collectAsState(initial = emptyList())
    val offers by app.database.offerDao().observeAll().collectAsState(initial = null)
    val orders by app.database.orderDao().observeAll().collectAsState(initial = null)
    var docs by remember { mutableStateOf<CustomerDocs?>(null) }
    var allOffers by rememberSaveable { mutableStateOf(false) }
    var allOrders by rememberSaveable { mutableStateOf(false) }
    // Kept outside the list, so "back" from an offer or order returns to the same place.
    val listState = rememberLazyListState()
    LaunchedEffect(customerId, invoicesVersion, offers, orders) {
        customer = app.database.customerDao().getById(customerId)
        docs = loadCustomerDocs(app, customerId, offers ?: return@LaunchedEffect, orders ?: return@LaunchedEffect)
        summary = CustomerBilling.summarize(app.database, customerId, app.settingsRepository.settingsFlow.first().isKleinunternehmer)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Rechnungshistorie")
                        customer?.let { Text(it.name, style = MaterialTheme.typography.bodySmall) }
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } },
                actions = {
                    de.chc.rechnung.ui.components.TopBarAction(androidx.compose.material.icons.Icons.Filled.UploadFile, "Alte erfassen", { onImport(customerId) })
                }
            )
        }
    ) { padding ->
        val s = summary
        val d = docs
        if (s == null || d == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            state = listState,
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item { CustomerHistorySummaryCard(s) }
            if (d.offers.isNotEmpty()) item(key = "offers") {
                CustomerDocSection("Angebote", d.offers, allOffers, { allOffers = !allOffers }) { (offer, amount) ->
                    CustomerDocRow(offer.offerNumber ?: "Angebot", offer.offerDate, amount, { onOpenOffer(offer.id) }) {
                        OfferStatusChip(offer.status)
                    }
                }
            }
            if (d.orders.isNotEmpty()) item(key = "orders") {
                CustomerDocSection("Aufträge", d.orders, allOrders, { allOrders = !allOrders }) { (order, amount) ->
                    CustomerDocRow("Auftrag", order.orderDate, amount, { onOpenOrder(order.id) }) { OrderStatusChip(order.status) }
                }
            }
            customer?.let { c -> item { CustomerAddressesCard(c) } }
            // Termine „D“ (Claas 20.12.2026): with the Termine app installed, plan an appointment for this customer there.
            item { PlanAppointmentButton(customerId = customerId) }
            if (de.chc.rechnung.Modules.zeiten) item { de.chc.rechnung.zeiten.ui.CustomerProjectsCard(customerId, onOpenProject) }
            if (s.entries.isEmpty()) {
                item { Text("Für diesen Kunden gibt es noch keine Rechnungen.", Modifier.padding(8.dp)) }
            }
            if (s.entries.isNotEmpty() && (d.offers.isNotEmpty() || d.orders.isNotEmpty())) {
                item { Text("Rechnungen", Modifier.padding(start = 8.dp, top = 4.dp), fontWeight = FontWeight.Bold) }
            }
            items(s.entries, key = { it.invoice.id }) { entry ->
                HistoryInvoiceCard(entry) {
                    if (entry.invoice.isImported) onOpenImported(entry.invoice.id) else onOpenInvoice(entry.invoice.id)
                }
            }
        }
    }
}

/**
 * „Termin planen“: opens the Termine app's new-appointment form with the customer (and order) chosen. Shown only when
 * Termine is installed – without it Kontor shows nothing about appointments (Claas 20.12.2026, option „D“).
 */
@Composable
fun PlanAppointmentButton(customerId: Long?, orderId: Long? = null) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val installed = remember { de.chc.rechnung.verbund.ModuleApps.installed(context, de.chc.rechnung.verbund.ModuleApps.TERMINE) != null }
    if (installed) de.chc.rechnung.ui.components.OutlinedButton(
        onClick = { de.chc.rechnung.verbund.ModuleApps.open(context, de.chc.rechnung.verbund.ModuleApps.TERMINE, customerId = customerId, orderId = orderId) },
        modifier = Modifier.fillMaxWidth()
    ) { Text("Termin planen (in Termine)") }
}

/**
 * Schema 43: the Rechnungsadresse and the customer's further addresses, so a driver or office can see at a glance where
 * goods go. Shown only when there is at least one further address (otherwise the editor already shows everything).
 */
@Composable
internal fun CustomerAddressesCard(c: Customer) {
    val app = rechnungApp()
    val extras by produceState(emptyList<de.chc.rechnung.data.CustomerAddress>(), c.id) { value = app.database.customerAddressDao().addresses(c.id) }
    if (extras.isEmpty()) return
    fun line(street: String, no: String, plz: String, city: String) = CustomerAddressesStore.oneLine(street, no, plz, city).ifBlank { "–" }
    de.chc.rechnung.ui.components.AlignedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Adressen", fontWeight = FontWeight.Bold)
            Column {
                Text("Rechnungsadresse" + if (c.mainIsDelivery) " · auch Lieferadresse" else "", style = MaterialTheme.typography.labelMedium, color = colorMuted)
                Text(line(c.street, c.houseNumber, c.postalCode, c.city), style = MaterialTheme.typography.bodyMedium)
            }
            extras.forEach { a ->
                Column {
                    Text(listOf(a.label.ifBlank { "Weitere Adresse" }, if (a.isDelivery) "Lieferadresse" else "").filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.labelMedium, color = colorMuted)
                    Text(line(a.street, a.houseNumber, a.postalCode, a.city), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun CustomerHistorySummaryCard(s: CustomerBilling.Summary) {
    de.chc.rechnung.ui.components.AlignedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Übersicht", fontWeight = FontWeight.Bold)
            SummaryLine("Abgerechnet (${s.finalizedCount} Rechnung${if (s.finalizedCount == 1) "" else "en"})", s.totalBilled)
            SummaryLine("Bezahlt", s.totalPaid, colorOk)
            SummaryLine("Offen", s.totalOutstanding, if (s.totalOutstanding.signum() > 0) Color.Unspecified else colorMuted)
            SummaryLine(
                "Davon überfällig" + if (s.overdueCount > 0) " (${s.overdueCount})" else "",
                s.totalOverdue,
                if (s.totalOverdue.signum() > 0) colorOverdue else colorMuted
            )
            // 772: without it „Bezahlt“ and „Offen“ would not add up to „Abgerechnet“ (as long as there is no return).
            if (s.totalOverpaid.signum() > 0) Text("Überzahlt: ${historyEur.format(s.totalOverpaid)}", style = MaterialTheme.typography.bodyMedium)
            val extra = listOfNotNull(
                s.draftCount.takeIf { it > 0 }?.let { if (it == 1) "1 Entwurf" else "$it Entwürfe" },
                s.cancelledCount.takeIf { it > 0 }?.let { "$it storniert" }
            )
            if (extra.isNotEmpty()) {
                Text("Nicht mitgezählt: ${extra.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = colorMuted)
            }
        }
    }
}

@Composable
private fun SummaryLine(label: String, amount: BigDecimal, color: Color = Color.Unspecified) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(historyEur.format(amount), style = de.chc.rechnung.ui.theme.figures(MaterialTheme.typography.bodyMedium), fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
private fun HistoryInvoiceCard(entry: CustomerBilling.InvoiceEntry, onClick: () -> Unit) {
    val inv = entry.invoice
    val ps = entry.paymentStatus
    de.chc.rechnung.ui.components.AlignedCard(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(inv.invoiceNumber ?: "Zum Prüfen", fontWeight = FontWeight.Bold) // Sweep 747 (module session, M #11 yes): same word as the invoice list
                Text(historyEur.format(entry.totals.grossTotal), style = de.chc.rechnung.ui.theme.figures(androidx.compose.material3.LocalTextStyle.current), fontWeight = FontWeight.Bold)
            }
            Text(
                "Rechnungsdatum ${inv.invoiceDate.format(historyDate)}" + if (inv.isImported) " · importiert" else "",
                style = MaterialTheme.typography.bodySmall
            )

            when (inv.status) {
                InvoiceStatus.DRAFT -> Text("Entwurf — noch nicht abgeschlossen", style = MaterialTheme.typography.bodySmall, color = colorMuted)
                InvoiceStatus.CANCELLED -> Text("Storniert", style = MaterialTheme.typography.bodySmall, color = colorOverdue)
                InvoiceStatus.FINALIZED -> if (ps != null) {
                    Text(
                        (if (inv.installmentCount > 1) "${inv.installmentCount} Raten ${inv.installmentInterval.label} ab ${inv.firstDue().format(historyDate)}"
                        else "Fällig am ${ps.dueDate.format(historyDate)}") + " · ${inv.paymentType.label}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    val (statusText, statusColor) = when {
                        ps.isFullyPaid -> "Bezahlt" to colorOk
                        ps.isOverdue && ps.overdueAmount.compareTo(ps.amountDue) != 0 ->
                            "Überfällig: ${historyEur.format(ps.overdueAmount)} (offen ${historyEur.format(ps.amountDue)})" to colorOverdue
                        ps.isOverdue -> "Überfällig: ${historyEur.format(ps.amountDue)} offen" to colorOverdue
                        else -> "Offen: ${historyEur.format(ps.amountDue)}" to colorMuted
                    }
                    Text(statusText, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = statusColor)
                    if (ps.overpaid.signum() > 0) Text("Überzahlt: ${historyEur.format(ps.overpaid)}", style = MaterialTheme.typography.bodySmall)
                    if (ps.amountPaid.signum() > 0 && !ps.isFullyPaid) {
                        Text("Bisher bezahlt: ${historyEur.format(ps.amountPaid)}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            if (entry.payments.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text("Zahlungseingänge:", style = MaterialTheme.typography.labelSmall)
                entry.payments.forEach { p ->
                    Text(
                        "• ${p.date.format(historyDate)}: ${historyEur.format(p.amount)}" + if (p.note.isNotBlank()) " (${p.note})" else "",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            if (!inv.taxRelevant) {
                Text("Nicht steuerrelevant", style = MaterialTheme.typography.labelSmall, color = colorOverdue)
            }
            Text("Antippen für alle Details", style = MaterialTheme.typography.labelSmall, color = colorMuted)
        }
    }
}
