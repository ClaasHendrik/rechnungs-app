package de.chc.rechnung.ui.screens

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
    selectedId: Long? = null
) {
    val app = rechnungApp()
    val offers by app.database.offerDao().observeAll().collectAsState(initial = emptyList())
    val customersById by app.database.customerDao().observeAll()
        .map { list -> list.associateBy { it.id } }
        .collectAsState(initial = emptyMap())

    Scaffold(
        topBar = { TopAppBar(title = { Text("Angebote") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { onOpenOffer(0L) }) { Icon(Icons.Filled.Add, contentDescription = "Neues Angebot") }
        }
    ) { padding ->
        if (offers.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Noch kein Angebot angelegt.")
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(padding)) {
                items(offers, key = { it.id }) { offer ->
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
internal fun OfferStatusChip(status: OfferStatus) {
    val color = when (status) {
        OfferStatus.ENTWURF -> Color(0xFF9E9E9E)
        OfferStatus.OFFEN -> Color(0xFFC98A1F)
        OfferStatus.ANGENOMMEN -> Color(0xFF1B4332)
        OfferStatus.ABGELEHNT -> Color(0xFFB00020)
        OfferStatus.ABGELAUFEN -> Color(0xFF795548)
    }
    Text(status.label, color = color, style = MaterialTheme.typography.labelSmall)
}
