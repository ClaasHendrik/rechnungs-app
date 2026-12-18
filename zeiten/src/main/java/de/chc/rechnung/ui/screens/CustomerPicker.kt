package de.chc.rechnung.ui.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import de.chc.rechnung.data.Customer
import de.chc.rechnung.ui.components.SelectAction
import de.chc.rechnung.ui.components.SelectField

/**
 * Zeiten app: the customer picker of Kontor's invoice editor (same signature), on the customers Kontor sends.
 * Customers are Kontor's: „+ Neuer Kunde“ opens Kontor (the caller decides what onCreateNew does).
 */
@Composable
internal fun CustomerPicker(
    customers: List<Customer>,
    selectedId: Long?,
    enabled: Boolean,
    onCreateNew: (() -> Unit)? = null,
    onSelect: (Long) -> Unit
) {
    SelectField(
        label = "Kunde",
        options = customers.filter { !it.isDraft || it.id == selectedId },
        selected = customers.find { it.id == selectedId },
        optionLabel = { it.name },
        optionDescription = { c -> listOfNotNull(c.customerNumber?.let { "Nr. $it" }, c.city.ifBlank { null }).joinToString(" · ") },
        onSelect = { onSelect(it.id) },
        enabled = enabled,
        placeholder = "Kunde auswählen",
        action = onCreateNew?.let { SelectAction("+ Neuer Kunde (in Kontor)", it) },
        emptyText = "Keine Kunden – Kunden kommen aus Kontor",
        modifier = Modifier.fillMaxWidth()
    )
}
