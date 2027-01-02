package de.chc.einkauf.ui

import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import de.chc.rechnung.ui.components.OpenPoint
import de.chc.rechnung.ui.components.openPoints
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.chc.einkauf.Money
import de.chc.rechnung.ui.components.Card
import de.chc.rechnung.ui.components.ExtendedFloatingActionButton
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.OutlinedTextField
import de.chc.rechnung.ui.components.TextButton
import de.chc.verbund.KontorEinkaufContract as C

/** Lieferanten: contacts with role Lieferant or Beides in Kontor, with what matters for ordering. */
@Composable
fun SuppliersList(reload: Int, onOpen: (Long) -> Unit, onNew: () -> Unit, onFromCustomer: (Long) -> Unit) {
    val app = einkaufApp()
    var list by remember { mutableStateOf<List<C.Supplier>?>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var pickCustomer by remember { mutableStateOf<List<C.Supplier>?>(null) }
    var pickLoading by remember { mutableStateOf(false) }
    LaunchedEffect(reload) { list = app.source.suppliers(); loaded = true }
    // No answer: no list to choose from (never „there are none“); the retry notice says it.
    LaunchedEffect(pickLoading) { if (pickLoading) { pickCustomer = app.source.customersOnly(); pickLoading = false } }

    Box(Modifier.fillMaxSize()) {
        val shown = list.orEmpty().filter { query.isBlank() || "${it.name} ${it.city} ${it.number}".contains(query.trim(), ignoreCase = true) }
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Suchen") },
                    leadingIcon = { Icon(Icons.Filled.Search, null) })
            }
            item {
                OutlinedButton(onClick = { pickLoading = true }, modifier = Modifier.fillMaxWidth()) { Text("Kunden auch als Lieferant führen") }
            }
            when {
                !loaded -> Unit
                list == null -> item { Hint("Ihre Lieferanten erscheinen hier, sobald Kontor antwortet.") }
                shown.isEmpty() && query.isBlank() -> item { Hint("Noch keine Lieferanten. Legen Sie Ihren ersten mit „Neuer Lieferant“ an.") }
                shown.isEmpty() -> item { Hint("Kein Lieferant passt zu „$query“.") }
            }
            items(shown, key = { it.id }) { s -> SupplierCard(s) { onOpen(s.id) } }
        }
        ExtendedFloatingActionButton(
            text = { Text("Neuer Lieferant") }, icon = { Icon(Icons.Filled.Add, "Neuer Lieferant") }, onClick = onNew,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }

    pickCustomer?.let { customers ->
        AlertDialog(
            onDismissRequest = { pickCustomer = null },
            title = { Text("Welcher Kunde liefert auch an Sie?") },
            text = {
                if (customers.isEmpty()) Text("In Kontor gibt es keine Kunden, die noch nicht Lieferant sind.")
                else LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(customers, key = { it.id }) { c ->
                        TextButton(onClick = { pickCustomer = null; onFromCustomer(c.id) }, modifier = Modifier.fillMaxWidth()) {
                            Text(listOf(c.name, c.city).filter { it.isNotBlank() }.joinToString(", "), Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickCustomer = null }) { Text("Schließen") } },
        )
    }
}

@Composable
private fun SupplierCard(s: C.Supplier, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClickLabel = "öffnen", onClick = onClick)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(s.name, style = MaterialTheme.typography.titleMedium)
            val place = listOf(s.postalCode, s.city).filter { it.isNotBlank() }.joinToString(" ")
            if (place.isNotBlank()) Text(place, style = MaterialTheme.typography.bodyMedium)
            val d = s.details
            val facts = listOfNotNull(
                d?.contactPerson?.takeIf { it.isNotBlank() },
                d?.ourCustomerNumber?.takeIf { it.isNotBlank() }?.let { "Ihre Kundennr.: $it" },
                d?.deliveryDays?.let { if (it == 1) "Lieferzeit 1 Tag" else "Lieferzeit $it Tage" },
                d?.minOrderNet?.let { "ab ${Money.euro(it)}" },
                if (s.role == "BEIDES") "auch Kunde" else null,
            )
            if (facts.isNotEmpty()) Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
internal fun Hint(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 16.dp))

/**
 * New or existing supplier. [fromCustomer]: [id] is a customer in Kontor who also becomes a supplier (role BEIDES,
 * Kontor decides); the form starts with the customer's data.
 */
@Composable
fun SupplierEditorScreen(id: Long, fromCustomer: Boolean, onBack: () -> Unit, onSaved: () -> Unit) {
    val app = einkaufApp()
    var loaded by remember { mutableStateOf(id == 0L) }
    var gone by remember { mutableStateOf(false) }
    var base by remember { mutableStateOf(C.Supplier(0, name = "")) }
    var f by rememberSaveable { mutableStateOf(SupplierForm()) }
    var error by remember { mutableStateOf<String?>(null) }
    val form = de.chc.rechnung.ui.components.rememberKontorSave(id == 0L)
    var saving by form
    /** The fields are filled once; a rebuilt screen (rotation, background) keeps what was typed. */
    var filled by rememberSaveable { mutableStateOf(false) }
    val retries = kontorRetries()
    LaunchedEffect(id, retries) {
        if (id == 0L) return@LaunchedEffect
        val all = if (fromCustomer) app.source.customersOnly() else app.source.suppliers()
        val found = all?.firstOrNull { it.id == id }
        gone = all != null && found == null
        if (found != null) { base = found; if (!filled) { filled = true; f = SupplierForm.of(found) } }
        else if (gone && filled) error = "Dieser Eintrag ist in Kontor gerade nicht zu finden."
        loaded = true
    }
    LaunchedEffect(saving) {
        if (!saving) return@LaunchedEffect
        val a = form.ask { app.source.saveSupplier(f.toSupplier(base)) }
        saving = false
        if (a.ok) onSaved() else error = a.error
    }
    val title = when { fromCustomer -> "Kunde als Lieferant"; id == 0L -> "Neuer Lieferant"; else -> "Lieferant" }
    if (id != 0L && !filled) {
        WaitingScreen(title, onBack, when {
            !loaded -> null
            gone -> "Dieser Eintrag ist in Kontor gerade nicht zu finden."
            else -> "Der Eintrag erscheint hier, sobald Kontor antwortet."
        })
        return
    }
    val nameFocus = remember { FocusRequester() }
    FormScreen(title, onBack, saveEnabled = loaded && !saving && (id == 0L || base.id != 0L), onSave = { error = null; saving = true }, error = error,
        open = openPoints(f.name.isBlank() to OpenPoint("Name", nameFocus))) {
        Section("Kontakt")
        Field("Name *", f.name, Modifier.fillMaxWidth().focusRequester(nameFocus)) { f = f.copy(name = it) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field("Straße", f.street, Modifier.weight(3f)) { f = f.copy(street = it) }
            Field("Nr.", f.houseNumber, Modifier.weight(1f)) { f = f.copy(houseNumber = it) }
        }
        SideBySide(valueSide("44444"), valueSide("Mönchengladbach"), secondWeight = 2f) { // 4 is the widest digit; a longer town
            Field("PLZ", f.postalCode, number = true) { f = f.copy(postalCode = it) }
            Field("Ort", f.city) { f = f.copy(city = it) }
        }
        Field("E-Mail", f.email) { f = f.copy(email = it) }
        Field("Telefon", f.phone) { f = f.copy(phone = it) }
        Field("USt-IdNr.", f.vatId) { f = f.copy(vatId = it) }
        Field("IBAN (freiwillig)", f.iban, supporting = de.chc.verbund.Iban.feedback(f.iban) ?: "Hilft, den Lieferanten auf Belegen und E-Rechnungen wiederzuerkennen.") { f = f.copy(iban = de.chc.verbund.Iban.onType(f.iban, it)) }
        Section("Für Bestellungen")
        Field("Ansprechpartner", f.contactPerson) { f = f.copy(contactPerson = it) }
        Field("Ihre Kundennummer dort", f.ourCustomerNumber) { f = f.copy(ourCustomerNumber = it) }
        Field("E-Mail für Bestellungen", f.orderEmail, supporting = "Leer lassen, wenn es die E-Mail oben ist.") { f = f.copy(orderEmail = it) }
        Field("Telefon für Bestellungen", f.orderPhone) { f = f.copy(orderPhone = it) }
        Field("Mindestbestellwert netto (€)", f.minOrderNet, number = true) { f = f.copy(minOrderNet = it) }
        SideBySide(fieldSide("Lieferzeit (Tage)"), fieldSide("Zahlungsziel (Tage)")) {
            Field("Lieferzeit (Tage)", f.deliveryDays, number = true) { f = f.copy(deliveryDays = it) }
            Field("Zahlungsziel (Tage)", f.paymentTermsDays, number = true) { f = f.copy(paymentTermsDays = it) }
        }
        Field("Lieferbedingungen", f.deliveryTerms, supporting = "z. B. frei Haus ab 500 €") { f = f.copy(deliveryTerms = it) }
        Field("Notizen", f.notes, singleLine = false) { f = f.copy(notes = it) }
    }
}

/** Form state as typed text; turned into the contract type on save (lenient: unreadable numbers are left empty). */
data class SupplierForm(
    val name: String = "", val street: String = "", val houseNumber: String = "", val postalCode: String = "", val city: String = "",
    val email: String = "", val phone: String = "", val vatId: String = "",
    val ourCustomerNumber: String = "", val orderEmail: String = "", val orderPhone: String = "",
    val minOrderNet: String = "", val deliveryDays: String = "", val paymentTermsDays: String = "", val notes: String = "",
    val contactPerson: String = "", val deliveryTerms: String = "",
    val iban: String = "",
) : java.io.Serializable {
    fun toSupplier(base: C.Supplier) = base.copy(
        name = name.trim(), street = street.trim(), houseNumber = houseNumber.trim(), postalCode = postalCode.trim(), city = city.trim(),
        email = email.trim(), phone = phone.trim(), vatId = vatId.trim(), iban = iban.trim(),
        details = C.SupplierDetails(
            ourCustomerNumber.trim(), orderEmail.trim(), orderPhone.trim(), Money.wire(Money.parse(minOrderNet)),
            deliveryDays.trim().toIntOrNull(), paymentTermsDays.trim().toIntOrNull(), notes.trim(),
            contactPerson.trim(), deliveryTerms.trim(),
        ),
    )
    companion object {
        fun of(s: C.Supplier) = SupplierForm(
            s.name, s.street, s.houseNumber, s.postalCode, s.city, s.email, s.phone, s.vatId,
            s.details?.ourCustomerNumber.orEmpty(), s.details?.orderEmail.orEmpty(), s.details?.orderPhone.orEmpty(),
            Money.field(s.details?.minOrderNet), s.details?.deliveryDays?.toString().orEmpty(), s.details?.paymentTermsDays?.toString().orEmpty(),
            s.details?.notes.orEmpty(), s.details?.contactPerson.orEmpty(), s.details?.deliveryTerms.orEmpty(),
            iban = s.iban.orEmpty().chunked(4).joinToString(" "),
        )
    }
}
