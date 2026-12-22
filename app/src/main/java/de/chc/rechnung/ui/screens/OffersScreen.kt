package de.chc.rechnung.ui.screens
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.ui.unit.dp
import de.chc.rechnung.ui.components.TopAppBar

import kotlinx.coroutines.launch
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
import de.chc.rechnung.data.Offer
import de.chc.rechnung.data.OfferStatus
import de.chc.rechnung.ui.components.FloatingActionButton
import de.chc.rechnung.ui.components.focusFrame
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.flow.map
import java.time.format.DateTimeFormatter

private val offerDateFmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")

/** Offer list of the Angebote module; same list/detail shape as [OrdersScreen]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OffersScreen(
    onOpenOffer: (Long) -> Unit,
    selectedId: Long? = null,
    onBack: (() -> Unit)? = null
) {
    val app = rechnungApp()
    val offers by app.database.offerDao().observeAll().collectAsState(initial = emptyList())
    val customersById by androidx.compose.runtime.remember(app.database) { app.database.customerDao().observeAll().map { list -> list.associateBy { it.id } } }
        .collectAsState(initial = emptyMap())
    // 0.8.0: sort by date or customer, remembered.
    val sortScope = rememberCoroutineScope()
    val sortKey by app.settingsRepository.uiChoice("offers_sort", "DATE").collectAsState(initial = "DATE")
    val sortDesc by app.settingsRepository.uiChoice("offers_desc", "true").collectAsState(initial = "true")
    val sorted = remember(offers, customersById, sortKey, sortDesc) {
        val cmp: Comparator<de.chc.rechnung.data.Offer> =
            if (sortKey == "CUSTOMER") compareBy({ customersById[it.customerId]?.name?.lowercase() ?: "" }, { it.offerDate }) else compareBy({ it.offerDate }, { it.id })
        offers.sortedWith(if (sortDesc == "true") cmp.reversed() else cmp)
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Angebote") }, navigationIcon = { if (onBack != null) de.chc.rechnung.ui.components.IconButton(onClick = onBack) { androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück") } }, actions = {
            de.chc.rechnung.ui.components.SortMenu(
                options = listOf("DATE", "CUSTOMER"), selected = sortKey, descending = sortDesc == "true",
                label = { if (it == "CUSTOMER") "Kunde" else "Datum" },
                onChange = { s, d -> sortScope.launch { app.settingsRepository.setUiChoice("offers_sort", s); app.settingsRepository.setUiChoice("offers_desc", d.toString()) } }
            )
        }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { onOpenOffer(0L) }) { Icon(Icons.Filled.Add, contentDescription = "Neues Angebot") }
        }
    ) { padding ->
        if (offers.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                    Text("Noch kein Angebot angelegt.")
                    de.chc.rechnung.ui.components.Button(onClick = { onOpenOffer(0L) }) { Text("Erstes Angebot schreiben") }
                }
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(padding)) {
                items(sorted, key = { it.id }) { offer ->
                    OfferRow(offer, customersById[offer.customerId]?.name ?: "–", selected = offer.id == selectedId) {
                        onOpenOffer(offer.id)
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun OfferRow(offer: Offer, customerName: String, selected: Boolean = false, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(customerName) },
        supportingContent = {
            Text(
                (offer.offerNumber ?: "Entwurf") + " · " + offer.offerDate.format(offerDateFmt) +
                    (if (offer.isDraft) "" else " · gültig bis " + offer.validUntil.format(offerDateFmt))
            )
        },
        trailingContent = { OfferStatusChip(offer.status) },
        colors = if (selected) ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.secondaryContainer) else ListItemDefaults.colors(),
        modifier = Modifier.focusFrame(androidx.compose.ui.graphics.RectangleShape).clickable(onClick = onClick)
    )
}

@Composable
internal fun OfferStatusChip(status: OfferStatus, style: androidx.compose.ui.text.TextStyle = androidx.compose.material3.MaterialTheme.typography.labelSmall) {
    val kind = when (status) {
        OfferStatus.ENTWURF -> de.chc.rechnung.ui.components.StatusKind.NEUTRAL
        OfferStatus.OFFEN -> de.chc.rechnung.ui.components.StatusKind.WARNING
        OfferStatus.ANGENOMMEN -> de.chc.rechnung.ui.components.StatusKind.SUCCESS
        OfferStatus.ABGELEHNT -> de.chc.rechnung.ui.components.StatusKind.DANGER
        OfferStatus.ABGELAUFEN -> de.chc.rechnung.ui.components.StatusKind.NEUTRAL
    }
    de.chc.rechnung.ui.components.StatusLabel(status.label, kind, style = style, iconSize = if (style.fontSize.value > 14f) 20.dp else 14.dp)
}
