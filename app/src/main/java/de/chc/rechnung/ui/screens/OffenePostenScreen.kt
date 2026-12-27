package de.chc.rechnung.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import de.chc.rechnung.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.chc.rechnung.domain.OpenItems
import de.chc.rechnung.ui.components.EqualRow
import de.chc.rechnung.ui.components.Gap
import de.chc.rechnung.ui.components.IconButton
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.SectionCard
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val opEur = NumberFormat.getCurrencyInstance(Locale.GERMANY)
private val opDate = DateTimeFormatter.ofPattern("dd.MM.yyyy")

/**
 * 746 (Claas 17.12.2026): „Offene Posten“ – its own page under Geld instead of a preset filter of the
 * invoice list. Unpaid issued invoices by due date, overdue ones first; a payment can be entered right
 * here, and the reminder steps (former Geld entry „Mahnungen“) open under the overdue invoice.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OffenePostenScreen(onBack: () -> Unit, onOpenInvoice: (de.chc.rechnung.data.Invoice) -> Unit) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val invoices by app.database.invoiceDao().observeAll().collectAsState(initial = null)
    val items by app.database.invoiceLineItemDao().observeAll().collectAsState(initial = null)
    val payments by app.database.paymentDao().observeAll().collectAsState(initial = null)
    val reminders by app.database.reminderDao().observeAll().collectAsState(initial = emptyList())
    val names by remember(app.database) { app.database.customerDao().observeAll().map { l -> l.associate { it.id to it.name } } }
        .collectAsState(initial = emptyMap())
    // Null until invoices, lines and payments are there: a half-loaded page would show (and offer to book) a wrong amount.
    val loaded = remember(invoices, items, payments, reminders, names) {
        openItemsWhenLoaded(invoices, items, payments, reminders, names, LocalDate.now())
    }
    var payFor by remember { mutableStateOf<OpenItems.Item?>(null) }
    var dunningOpen by remember { mutableStateOf<Long?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Offene Posten") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück") } }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = Gap.page, vertical = Gap.m),
            verticalArrangement = Arrangement.spacedBy(Gap.s)
        ) {
            // --- S (Belege & Ausgaben, item 4): imported bank payments waiting for a decision; shows nothing otherwise ---
            if (de.chc.rechnung.Modules.belege) item { de.chc.rechnung.belege.BelegeEntry.BankPaymentsCard() } // M #11.2: entry points only while Belege is on
            // --- end S ---
            val summary = loaded ?: return@LazyColumn
            item {
                SectionCard {
                    if (summary.all.isEmpty()) {
                        Text("Alles bezahlt.", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Keine Rechnung ist mehr offen. Neue Rechnungen erscheinen hier, bis sie bezahlt sind.",
                            style = MaterialTheme.typography.bodyMedium)
                    } else {
                        Text("Offen: ${opEur.format(summary.totalOpen)}", style = de.chc.rechnung.ui.theme.figures(MaterialTheme.typography.titleLarge), fontWeight = FontWeight.Bold)
                        Text("${summary.all.size} ${if (summary.all.size == 1) "Rechnung" else "Rechnungen"}", style = MaterialTheme.typography.bodyMedium)
                        if (summary.overdue.isNotEmpty()) Text(
                            "Davon überfällig: ${opEur.format(summary.totalOverdue)} (${summary.overdue.size})",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            if (summary.overdue.isNotEmpty()) {
                item { SectionTitle("Überfällig – älteste zuerst") }
                items(summary.overdue, key = { "o" + it.invoice.id }) { item ->
                    OpenItemCard(item, onOpen = { onOpenInvoice(item.invoice) }, onPay = { payFor = item },
                        dunningShown = dunningOpen == item.invoice.id,
                        onDunning = { dunningOpen = if (dunningOpen == item.invoice.id) null else item.invoice.id },
                        onMessage = { m -> scope.launch { snackbar.showSnackbar(m) } })
                }
            }
            if (summary.notDue.isNotEmpty()) {
                item { SectionTitle("Noch nicht fällig") }
                items(summary.notDue, key = { "n" + it.invoice.id }) { item ->
                    OpenItemCard(item, onOpen = { onOpenInvoice(item.invoice) }, onPay = { payFor = item },
                        dunningShown = false, onDunning = null, onMessage = {})
                }
            }
            item {
                Text(
                    "Bezahlte und stornierte Rechnungen finden Sie unter „Rechnungen“.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Gap.s)
                )
            }
        }
    }

    payFor?.let { item ->
        val paidBefore by remember(item.invoice.id) { app.invoiceRepository.observePayments(item.invoice.id) }.collectAsState(initial = null)
        val earlier = paidBefore ?: return@let
        AddPaymentDialog(
            openAmount = item.open,
            invoiceDate = item.invoice.invoiceDate,
            firstPayment = earlier.isEmpty(),
            onDismiss = { payFor = null },
            onSave = { amount, date, note, key -> app.invoiceRepository.addPayment(item.invoice.id, amount, date, note, key) },
            onSaved = {
                payFor = null
                scope.launch { snackbar.showSnackbar("Zahlung für ${item.invoice.invoiceNumber ?: "die Rechnung"} gespeichert.") }
            }
        )
    }
}

/** The open items, or null while invoices, their lines or the payments are still loading. */
internal fun openItemsWhenLoaded(
    invoices: List<de.chc.rechnung.data.Invoice>?,
    items: List<de.chc.rechnung.data.InvoiceLineItem>?,
    payments: List<de.chc.rechnung.data.Payment>?,
    reminders: List<de.chc.rechnung.data.Reminder>,
    names: Map<Long, String>,
    today: LocalDate
): OpenItems.Summary? =
    if (invoices == null || items == null || payments == null) null
    else OpenItems.compute(invoices, items, payments, reminders, names, today)

@Composable
private fun SectionTitle(text: String) =
    Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = Gap.s))

@Composable
private fun OpenItemCard(
    item: OpenItems.Item,
    onOpen: () -> Unit,
    onPay: () -> Unit,
    dunningShown: Boolean,
    onDunning: (() -> Unit)?,
    onMessage: (String) -> Unit
) {
    // 751 (A12): overdue items are filled cards in the optional styles; their texts then use the card's colour.
    val filled = item.overdue && de.chc.rechnung.ui.components.overdueFilled()
    val muted = if (filled) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant
    val onCard = if (filled) androidx.compose.material3.ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainer) else androidx.compose.material3.ButtonDefaults.outlinedButtonColors()
    SectionCard(onClick = onOpen, spacing = 4.dp, overdue = item.overdue) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(item.customerName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(opEur.format(item.open), style = de.chc.rechnung.ui.theme.figures(MaterialTheme.typography.titleMedium), fontWeight = FontWeight.Bold)
        }
        Text("Rechnung ${item.invoice.invoiceNumber ?: "–"} vom ${item.invoice.invoiceDate.format(opDate)}", style = MaterialTheme.typography.bodyMedium)
        Text(
            if (item.overdue) "Fällig seit ${item.dueDate.format(opDate)} (${item.daysOverdue} ${if (item.daysOverdue == 1L) "Tag" else "Tage"})"
            else "Fällig am ${item.dueDate.format(opDate)}",
            style = MaterialTheme.typography.bodyMedium,
            color = if (filled) MaterialTheme.colorScheme.onErrorContainer else if (item.overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (filled) FontWeight.Bold else null
        )
        // 772: only a part is overdue (instalments): how much, in the words of the invoice list.
        if (item.overdue && item.status.overdueAmount.compareTo(item.open) != 0) Text(
            "Überfällig: ${opEur.format(item.status.overdueAmount)} (offen ${opEur.format(item.open)})", style = MaterialTheme.typography.bodyMedium,
            color = if (filled) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.error
        )
        if (onDunning != null) Text(
            item.lastReminder?.let { "Zuletzt: ${it.title} vom ${it.date.format(opDate)}" } ?: "Noch nicht gemahnt",
            style = MaterialTheme.typography.bodySmall, color = muted
        )
        Spacer(Modifier.height(4.dp))
        EqualRow {
            OutlinedButton(onClick = onPay, modifier = Modifier.weight(1f), colors = onCard) { Text("Zahlung erfassen", textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
            if (onDunning != null) OutlinedButton(onClick = onDunning, modifier = Modifier.weight(1f), colors = onCard) {
                Text(if (dunningShown) "Mahnen schließen" else "Mahnen", textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
        if (dunningShown) ReminderCard(item.invoice.id, item.invoice.invoiceNumber, isOpen = true, isOverdue = true, onMessage = onMessage, status = item.status)
    }
}
