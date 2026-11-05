package de.chc.rechnung.ui.screens
import de.chc.rechnung.ui.components.FloatingActionButton
import de.chc.rechnung.ui.components.IconButton
import de.chc.rechnung.ui.components.TextButton

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import de.chc.rechnung.data.InvoiceTemplate
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderStatus
import de.chc.rechnung.print.DeliveryNoteNumbers
import de.chc.rechnung.print.DeliveryTourPdfRenderer
import de.chc.rechnung.print.DeliveryTourRenderDataLoader
import de.chc.rechnung.print.InvoicePrinting
import de.chc.rechnung.ui.rechnungApp
import de.chc.rechnung.ui.components.focusFrame
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter

private val orderDateFmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")

/**
 * Pilot screen for the Aufträge & Lieferungen module (D5). Mirrors
 * [InvoicesScreen]'s list/detail shape so the two modules feel like one app.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrdersScreen(
    onOpenOrder: (Long) -> Unit,
    selectedId: Long? = null
) {
    val app = rechnungApp()
    val orders by app.database.orderDao().observeAll().collectAsState(initial = emptyList())
    val customersById by app.database.customerDao().observeAll()
        .map { list -> list.associateBy { it.id } }
        .collectAsState(initial = emptyMap())

    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var showTourDialog by remember { mutableStateOf(false) }

    /** Tour list for [ids] in driving order: straight to the print dialog or the share sheet. */
    fun tourList(ids: List<Long>, print: Boolean) {
        scope.launch {
            val data = DeliveryTourRenderDataLoader.load(app, ids)
            if (print) {
                InvoicePrinting.print(context, data.fileBaseName, InvoiceTemplate(name = "Tourenliste"), pageCount = DeliveryTourPdfRenderer.pageCount(data)) {
                    DeliveryTourPdfRenderer.render(data)
                }
            } else {
                val uri = InvoicePrinting.exportToUri(context, data.fileBaseName, DeliveryTourPdfRenderer.render(data))
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "Tourenliste teilen"))
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Aufträge") },
                actions = {
                    IconButton(onClick = { showTourDialog = true }) { Icon(Icons.Filled.FormatListNumbered, contentDescription = "Tourenliste") }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { onOpenOrder(0L) }) { Icon(Icons.Filled.Add, contentDescription = "Neuer Auftrag") }
        }
    ) { padding ->
        if (orders.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Noch kein Auftrag angelegt.")
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(padding)) {
                items(orders, key = { it.id }) { order ->
                    OrderRow(order, customersById[order.customerId]?.name ?: "–", selected = order.id == selectedId) {
                        onOpenOrder(order.id)
                    }
                    HorizontalDivider()
                }
            }
        }
    }

    if (showTourDialog) {
        val candidates = remember(orders) {
            orders.filter { it.status == OrderStatus.BESTAETIGT || it.status == OrderStatus.UNTERWEGS }
                .sortedWith(compareBy({ it.orderDate }, { it.id }))
        }
        TourDialog(
            candidates = candidates,
            customerName = { customersById[it.customerId]?.name ?: "–" },
            onDismiss = { showTourDialog = false },
            onPrint = { showTourDialog = false; tourList(it, print = true) },
            onShare = { showTourDialog = false; tourList(it, print = false) }
        )
    }
}

/** Picks the orders for a tour and their driving order (arrows), then prints or shares the Tourenliste. */
@Composable
private fun TourDialog(
    candidates: List<Order>,
    customerName: (Order) -> String,
    onDismiss: () -> Unit,
    onPrint: (List<Long>) -> Unit,
    onShare: (List<Long>) -> Unit
) {
    val entries = remember { mutableStateListOf<Pair<Order, Boolean>>().apply { addAll(candidates.map { it to true }) } }
    fun move(from: Int, to: Int) {
        val item = entries.removeAt(from)
        entries.add(to, item)
    }
    val ids = entries.filter { it.second }.map { it.first.id }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tourenliste") },
        text = {
            if (entries.isEmpty()) {
                Text("Es gibt keine bestätigten oder unterwegs befindlichen Aufträge.")
            } else {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("Die Reihenfolge ist die Fahrtreihenfolge; mit den Pfeilen verschieben.", style = MaterialTheme.typography.bodySmall)
                    entries.forEachIndexed { index, (order, checked) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = checked, onCheckedChange = { entries[index] = order to it })
                            Column(Modifier.weight(1f)) {
                                Text(customerName(order), maxLines = 1)
                                Text(order.orderDate.format(orderDateFmt) + " · " + order.status.label, style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { move(index, index - 1) }, enabled = index > 0) { Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Nach oben") }
                            IconButton(onClick = { move(index, index + 1) }, enabled = index < entries.lastIndex) { Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Nach unten") }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = { onPrint(ids) }, enabled = ids.isNotEmpty()) { Text("Drucken") }
                TextButton(onClick = { onShare(ids) }, enabled = ids.isNotEmpty()) { Text("Teilen") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } }
    )
}

@Composable
private fun OrderRow(order: Order, customerName: String, selected: Boolean = false, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(customerName) },
        supportingContent = { Text(DeliveryNoteNumbers.forOrder(order.id) + " · " + order.orderDate.format(orderDateFmt)) },
        trailingContent = { StatusChip(order.status) },
        colors = if (selected) ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.secondaryContainer) else ListItemDefaults.colors(),
        modifier = Modifier.focusFrame(androidx.compose.ui.graphics.RectangleShape).clickable(onClick = onClick)
    )
}

@Composable
private fun StatusChip(status: OrderStatus) {
    val color = when (status) {
        OrderStatus.OFFEN -> Color(0xFF9E9E9E)
        OrderStatus.BESTAETIGT -> Color(0xFFC98A1F)
        OrderStatus.UNTERWEGS -> Color(0xFF1B6EC2)
        OrderStatus.GELIEFERT -> Color(0xFF1B4332)
        OrderStatus.STORNIERT -> Color(0xFFB00020)
    }
    Text(status.label, color = color, style = MaterialTheme.typography.labelSmall)
}
