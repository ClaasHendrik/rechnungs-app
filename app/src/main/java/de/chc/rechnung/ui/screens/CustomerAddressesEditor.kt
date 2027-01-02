package de.chc.rechnung.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.room.withTransaction
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.CustomerAddress
import de.chc.rechnung.data.CustomerAddressLog
import de.chc.rechnung.ui.components.Checkbox
import de.chc.rechnung.ui.components.Clash
import de.chc.rechnung.ui.components.ClashAnswer
import de.chc.rechnung.ui.components.FormStart
import de.chc.rechnung.ui.components.merge
import de.chc.rechnung.ui.components.IconButton
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.OutlinedTextField
import de.chc.rechnung.ui.components.Switch
import de.chc.rechnung.ui.components.Text
import de.chc.rechnung.ui.components.actionButton
import androidx.compose.material3.Icon

/**
 * Schema 43 (Claas 20.12.2026): a customer can have any number of further addresses. Each can be a delivery address;
 * exactly one address is the Rechnungsadresse – its box is ticked, and the others' boxes are greyed out until it is
 * unticked. The Rechnungsadresse always lives in the customer's own columns (invoices and PDFs unchanged); choosing a
 * further address swaps the values on save, and every change of the Rechnungsadresse is written to a background log.
 */
internal data class AddressDraft(
    val id: Long = 0,
    val label: String = "",
    val street: String = "",
    val houseNumber: String = "",
    val postalCode: String = "",
    val city: String = "",
    val country: String = "Deutschland",
    val isDelivery: Boolean = true,
) : java.io.Serializable {
    val isBlank get() = listOf(label, street, houseNumber, postalCode, city).all { it.isBlank() }
    fun toEntity(customerId: Long, now: Long) = CustomerAddress(
        id = id, customerId = customerId, label = label.trim(), street = street.trim(), houseNumber = houseNumber.trim(),
        postalCode = postalCode.trim().uppercase(), city = city.trim(), country = country.trim().ifBlank { "Deutschland" },
        isDelivery = isDelivery, createdAt = now,
    )
    companion object {
        fun of(a: CustomerAddress) = AddressDraft(a.id, a.label, a.street, a.houseNumber, a.postalCode, a.city, a.country, a.isDelivery)
    }
}

/** Editor state of the extra addresses; [billing] = index into [extras] that becomes the Rechnungsadresse, -1 = the main one. */
internal data class AddressesState(
    val extras: List<AddressDraft> = emptyList(),
    val billing: Int = -1,
    val removedIds: List<Long> = emptyList(),
) : java.io.Serializable {
    /** The further address that becomes the Rechnungsadresse, null = the main one stays. */
    val swapped get() = extras.getOrNull(billing)?.takeIf { !it.isBlank }
}

@Composable
internal fun CustomerAddressesSection(
    form: CustomerForm, onForm: (CustomerForm) -> Unit,
    state: AddressesState, onState: (AddressesState) -> Unit,
) {
    Text("Adressen", style = MaterialTheme.typography.labelLarge)
    // The address above (main fields).
    AddressFlags(
        delivery = form.mainIsDelivery, onDelivery = { onForm(form.copy(mainIsDelivery = it)) },
        billing = state.billing == -1, billingEnabled = state.billing == -1 || state.billing == NONE,
        onBilling = { checked -> if (!checked) onState(state.copy(billing = NONE)) else onState(state.copy(billing = -1)) },
        what = "Adresse oben",
    )
    if (state.billing == NONE) {
        Text("Bitte setzen Sie bei einer Adresse den Haken „Rechnungsadresse“. Ohne Haken bleibt die Adresse oben die Rechnungsadresse.",
            style = MaterialTheme.typography.bodySmall)
    }
    state.extras.forEachIndexed { i, a ->
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                fun set(n: AddressDraft) = onState(state.copy(extras = state.extras.toMutableList().also { it[i] = n }))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(a.label, { set(a.copy(label = it)) }, label = { Text("Bezeichnung (z. B. Lager Nord)") }, modifier = Modifier.weight(1f))
                    IconButton(onClick = {
                        val rest = state.extras.toMutableList().also { it.removeAt(i) }
                        val billing = when { state.billing == i -> -1; state.billing > i -> state.billing - 1; else -> state.billing }
                        onState(AddressesState(rest, billing, if (a.id != 0L) state.removedIds + a.id else state.removedIds))
                    }) { Icon(Icons.Filled.Delete, contentDescription = "Adresse entfernen") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(a.street, { set(a.copy(street = it)) }, label = { Text("Straße") }, modifier = Modifier.weight(3f))
                    OutlinedTextField(a.houseNumber, { set(a.copy(houseNumber = it)) }, label = { Text("Nr.") }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(a.postalCode, { set(a.copy(postalCode = it)) }, label = { Text("PLZ") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(a.city, { set(a.copy(city = it)) }, label = { Text("Ort") }, modifier = Modifier.weight(2f))
                }
                AddressFlags(
                    delivery = a.isDelivery, onDelivery = { set(a.copy(isDelivery = it)) },
                    billing = state.billing == i, billingEnabled = state.billing == i || state.billing == NONE,
                    onBilling = { checked -> onState(state.copy(billing = if (checked) i else NONE)) },
                    what = a.label.ifBlank { "Adresse ${i + 2}" },
                )
            }
        }
    }
    OutlinedButton(onClick = { onState(state.copy(extras = state.extras + AddressDraft())) }, modifier = Modifier.actionButton()) {
        Icon(Icons.Filled.Add, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text("Weitere Adresse (z. B. Lieferadresse)")
    }
}

/** No box ticked yet (the user unticked one); treated as „the address above“ on save. */
internal const val NONE = -2

@Composable
private fun AddressFlags(delivery: Boolean, onDelivery: (Boolean) -> Unit, billing: Boolean, billingEnabled: Boolean, onBilling: (Boolean) -> Unit, what: String) {
    // Two rows: on a narrow phone one row would squeeze the box under the text.
    Row(verticalAlignment = Alignment.CenterVertically) {
        Switch(checked = delivery, onCheckedChange = onDelivery, modifier = Modifier.semantics { contentDescription = "$what: Lieferadresse" })
        Spacer(Modifier.width(8.dp))
        Text("Lieferadresse", modifier = Modifier.weight(1f))
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = billing, onCheckedChange = onBilling, enabled = billingEnabled,
            modifier = Modifier.semantics { contentDescription = "$what: Rechnungsadresse" })
        Text("Rechnungsadresse", color = if (billingEnabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
    }
}

internal object CustomerAddressesStore {
    suspend fun load(db: AppDatabase, customerId: Long): AddressesState =
        if (customerId == 0L) AddressesState() else AddressesState(db.customerAddressDao().addresses(customerId).map(AddressDraft::of))

    fun oneLine(street: String, no: String, plz: String, city: String) =
        listOf("$street $no".trim(), "$plz $city".trim()).filter { it.isNotBlank() }.joinToString(", ")
    private fun oneLine(c: Customer) = oneLine(c.street, c.houseNumber, c.postalCode, c.city)

    /** Saves [customer] (as built from the form) with the extra addresses as a whole, in one transaction. Returns the customer id. */
    suspend fun save(db: AppDatabase, customer: Customer, state: AddressesState, now: Long = System.currentTimeMillis()): Long =
        db.withTransaction { write(db, stored(db, customer.id), CustomerRecord.of(customer, state), state, now) }

    /**
     * 773: saves only what the user has changed since the form was opened. Returns what the user has to decide first; then nothing
     * is written. A customer deleted meanwhile is saved again as entered.
     */
    suspend fun saveChanges(db: AppDatabase, customer: Customer, state: AddressesState, start: FormStart, answers: Map<String, ClashAnswer> = emptyMap(),
                            now: Long = System.currentTimeMillis()): List<Clash> = db.withTransaction {
        val entered = CustomerRecord.of(customer, state)
        val before = stored(db, customer.id)
        if (before == null) { write(db, null, entered, state, now); return@withTransaction emptyList() }
        val merged = CustomerParts.all(state.swapped != null).merge(start, entered, before, answers)
        if (merged.clashes.isEmpty()) write(db, before, merged.record, state, now)
        merged.clashes
    }

    suspend fun stored(db: AppDatabase, id: Long): CustomerRecord? =
        if (id == 0L) null else db.customerDao().getById(id)?.let { CustomerRecord(it, load(db, id).extras) }

    private suspend fun write(db: AppDatabase, before: CustomerRecord?, record: CustomerRecord, state: AddressesState, now: Long): Long {
        val dao = db.customerAddressDao()
        val upserted = db.customerDao().upsert(record.customer)
        val id = if (record.customer.id != 0L) record.customer.id else upserted
        check(id > 0) { "Diese Kundennummer ist inzwischen vergeben. Bitte wählen Sie eine andere." } // Room's upsert only returns -1 then
        // Only addresses that were there and are not wanted any more; unchanged ones are not touched.
        val keep = record.extras.map { it.id }.toSet()
        before?.extras.orEmpty().filter { it.id !in keep }.forEach { dao.deleteAddress(it.id) }
        record.extras.filter { it !in before?.extras.orEmpty() }.forEach { dao.upsertAddress(it.toEntity(id, now)) }
        val oldLine = before?.customer?.let(::oneLine)
        val newLine = oneLine(record.customer)
        if (oldLine != null && oldLine != newLine) {
            dao.addLog(CustomerAddressLog(customerId = id, changedAt = now, oldAddress = oldLine, newAddress = newLine, source = if (state.swapped != null) "SWAP" else "EDIT"))
        }
        return id
    }
}
