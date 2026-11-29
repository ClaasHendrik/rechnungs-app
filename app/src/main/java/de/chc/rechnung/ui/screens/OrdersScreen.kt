package de.chc.rechnung.ui.screens
import kotlinx.coroutines.launch
import de.chc.rechnung.ui.components.FloatingActionButton

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderStatus
import de.chc.rechnung.ui.rechnungApp
import de.chc.rechnung.ui.components.focusFrame
import kotlinx.coroutines.flow.map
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
    // 0.8.0: sort by date or customer, remembered.
    val sortScope = rememberCoroutineScope()
    val sortKey by app.settingsRepository.uiChoice("orders_sort", "DATE").collectAsState(initial = "DATE")
    val sortDesc by app.settingsRepository.uiChoice("orders_desc", "true").collectAsState(initial = "true")
    val sorted = remember(orders, customersById, sortKey, sortDesc) {
        val cmp: Comparator<de.chc.rechnung.data.Order> =
            if (sortKey == "CUSTOMER") compareBy({ customersById[it.customerId]?.name?.lowercase() ?: "" }, { it.orderDate }) else compareBy({ it.orderDate }, { it.id })
        orders.sortedWith(if (sortDesc == "true") cmp.reversed() else cmp)
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Aufträge") }, actions = {
            de.chc.rechnung.ui.components.SortMenu(
                options = listOf("DATE", "CUSTOMER"), selected = sortKey, descending = sortDesc == "true",
                label = { if (it == "CUSTOMER") "Kunde" else "Datum" },
                onChange = { s, d -> sortScope.launch { app.settingsRepository.setUiChoice("orders_sort", s); app.settingsRepository.setUiChoice("orders_desc", d.toString()) } }
            )
        }) },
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
                items(sorted, key = { it.id }) { order ->
                    OrderRow(order, customersById[order.customerId]?.name ?: "–", selected = order.id == selectedId) {
                        onOpenOrder(order.id)
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun OrderRow(order: Order, customerName: String, selected: Boolean = false, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(customerName) },
        supportingContent = { Text(order.orderDate.format(orderDateFmt)) },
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
