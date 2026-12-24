package de.chc.rechnung.ui.screens
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import de.chc.rechnung.ui.components.TopAppBar
import kotlinx.coroutines.launch
import de.chc.rechnung.ui.components.FloatingActionButton

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import de.chc.rechnung.ui.components.Text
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
    selectedId: Long? = null,
    onBack: (() -> Unit)? = null
) {
    val app = rechnungApp()
    val orders by app.database.orderDao().observeAll().collectAsState(initial = emptyList())
    val customersById by androidx.compose.runtime.remember(app.database) { app.database.customerDao().observeAll().map { list -> list.associateBy { it.id } } }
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
        topBar = { TopAppBar(title = { Text("Aufträge") }, navigationIcon = { if (onBack != null) de.chc.rechnung.ui.components.IconButton(onClick = onBack) { androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück") } }, actions = {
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
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                    Text("Noch kein Auftrag angelegt.")
                    de.chc.rechnung.ui.components.Button(onClick = { onOpenOrder(0L) }) { Text("Ersten Auftrag anlegen") }
                }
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
        trailingContent = { OrderStatusChip(order.status) },
        colors = if (selected) ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.secondaryContainer) else ListItemDefaults.colors(),
        modifier = Modifier.focusFrame(androidx.compose.ui.graphics.RectangleShape).clickable(onClick = onClick)
    )
}

@Composable
internal fun OrderStatusChip(status: OrderStatus) {
    val kind = when (status) {
        OrderStatus.OFFEN -> de.chc.rechnung.ui.components.StatusKind.OPEN // 724: tester wanted "Offen" to stand out
        OrderStatus.BESTAETIGT -> de.chc.rechnung.ui.components.StatusKind.WARNING
        OrderStatus.UNTERWEGS -> de.chc.rechnung.ui.components.StatusKind.INFO
        OrderStatus.GELIEFERT -> de.chc.rechnung.ui.components.StatusKind.SUCCESS
        OrderStatus.STORNIERT -> de.chc.rechnung.ui.components.StatusKind.DANGER
    }
    de.chc.rechnung.ui.components.StatusLabel(status.label, kind)
}
