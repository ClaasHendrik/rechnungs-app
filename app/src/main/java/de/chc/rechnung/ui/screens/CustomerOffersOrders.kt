package de.chc.rechnung.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.Offer
import de.chc.rechnung.data.Order
import de.chc.rechnung.domain.TaxCalculator
import de.chc.rechnung.ui.components.Text
import de.chc.rechnung.ui.components.TextButton
import kotlinx.coroutines.flow.first
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Offers and orders of one customer, newest first, each with its gross amount as the editor shows it. */
internal data class CustomerDocs(val offers: List<Pair<Offer, java.math.BigDecimal>>, val orders: List<Pair<Order, java.math.BigDecimal>>)

private const val SHOWN = 3
private val docEur = NumberFormat.getCurrencyInstance(Locale.GERMANY)
private val docDate = DateTimeFormatter.ofPattern("dd.MM.yyyy")

internal suspend fun loadCustomerDocs(app: RechnungApp, customerId: Long, offers: List<Offer>, orders: List<Order>): CustomerDocs {
    val kleinunternehmer = app.settingsRepository.settingsFlow.first().isKleinunternehmer
    val offerRows = offers.filter { it.customerId == customerId }
        .sortedWith(compareByDescending<Offer> { it.offerDate }.thenByDescending { it.id })
        .map { o ->
            val lines = app.database.offerDao().getWithLineItems(o.id)?.lineItems.orEmpty().map {
                InvoiceLineItem(invoiceId = 0, position = 0, description = it.description, quantity = it.quantity, unit = it.unit,
                    unitPriceNet = it.unitPriceNet, taxRateType = it.taxRateType)
            }
            o to TaxCalculator.calculateInvoiceTotals(lines, o.kleinunternehmerAtIssue ?: kleinunternehmer, 0).grossTotal
        }
    val orderRows = orders.filter { it.customerId == customerId }
        .sortedWith(compareByDescending<Order> { it.orderDate }.thenByDescending { it.id })
        .map { o ->
            val lines = app.database.orderDao().getWithLineItems(o.id)?.lineItems.orEmpty().map {
                InvoiceLineItem(invoiceId = 0, position = 0, description = it.description, quantity = it.quantity, unit = it.unit,
                    unitPriceNet = it.unitPriceNet, taxRateType = it.taxRateType)
            }
            o to TaxCalculator.calculateInvoiceTotals(lines, kleinunternehmer, 0).grossTotal
        }
    return CustomerDocs(offerRows, orderRows)
}

/** One section: the latest [SHOWN], the rest behind „Alle anzeigen“. */
@Composable
internal fun <T> CustomerDocSection(
    title: String, rows: List<T>, all: Boolean, onToggle: () -> Unit, row: @Composable (T) -> Unit
) {
    de.chc.rechnung.ui.components.AlignedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontWeight = FontWeight.Bold)
            (if (all) rows else rows.take(SHOWN)).forEachIndexed { i, r ->
                if (i > 0) HorizontalDivider()
                row(r)
            }
            if (rows.size > SHOWN) TextButton(onClick = onToggle) { Text(if (all) "Weniger anzeigen" else "Alle anzeigen (${rows.size})") }
        }
    }
}

@Composable
internal fun CustomerDocRow(name: String, date: java.time.LocalDate, amount: java.math.BigDecimal, onClick: () -> Unit, status: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(name, Modifier.weight(1f), fontWeight = FontWeight.Bold)
            Text(docEur.format(amount), style = de.chc.rechnung.ui.theme.figures(MaterialTheme.typography.bodyMedium), fontWeight = FontWeight.Bold)
        }
        Text(date.format(docDate), style = MaterialTheme.typography.bodySmall)
        status()
    }
}
