package de.chc.rechnung.ui.screens
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.components.AlertDialog
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.IconButton
import de.chc.rechnung.ui.components.Switch
import de.chc.rechnung.ui.components.FloatingActionButton

import androidx.compose.foundation.clickable
import de.chc.rechnung.ui.components.OutlinedTextField
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.ImportExport
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.CustomerTaxStatus
import de.chc.rechnung.ui.components.SelectField
import de.chc.rechnung.ui.components.focusFrame
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import de.chc.rechnung.domain.CustomerBilling
import de.chc.rechnung.ui.components.rememberPhoneContactPicker
import de.chc.rechnung.ui.rechnungApp
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

private val custEur = NumberFormat.getCurrencyInstance(Locale.GERMANY)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomersScreen(onOpenCustomer: (Long) -> Unit, onOpenHistory: (Long) -> Unit, onOpenContactsTransfer: () -> Unit = {}, selectedId: Long? = null) {
    val app = rechnungApp()
    val customers by app.database.customerDao().observeAll().collectAsState(initial = emptyList())
    val invoices by app.database.invoiceDao().observeAll().collectAsState(initial = emptyList())
    var summaries by remember { mutableStateOf<Map<Long, CustomerBilling.Summary>>(emptyMap()) }
    LaunchedEffect(invoices) { summaries = CustomerBilling.summarizeAll(app.database) }
    var query by rememberSaveable { mutableStateOf("") }
    val searchFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    de.chc.rechnung.ui.input.OnShortcut(de.chc.rechnung.ui.input.Shortcut.SEARCH) { runCatching { searchFocus.requestFocus() } }

    // 0.8.0: sort Name / Kundennummer / PLZ-Ort, remembered.
    val sortScope = rememberCoroutineScope()
    val custSort by app.settingsRepository.uiChoice("customers_sort", "NAME").collectAsState(initial = "NAME")
    val custDesc by app.settingsRepository.uiChoice("customers_desc", "false").collectAsState(initial = "false")
    val filtered = remember(customers, query, custSort, custDesc) {
        val q = query.trim()
        val hits = if (q.isBlank()) customers
        else customers.filter { c ->
            listOf(c.name, c.city, c.postalCode, c.street, c.email, c.phone, c.customerNumber.orEmpty()).any { it.contains(q, ignoreCase = true) }
        }
        val cmp: Comparator<de.chc.rechnung.data.Customer> = when (custSort) {
            "NUMBER" -> compareBy({ it.customerNumber?.toLongOrNull() ?: Long.MAX_VALUE }, { it.customerNumber.orEmpty() })
            "PLACE" -> compareBy({ it.postalCode }, { it.city.lowercase() }, { it.name.lowercase() })
            else -> compareBy { it.name.lowercase() }
        }
        hits.sortedWith(if (custDesc == "true") cmp.reversed() else cmp)
    }
    val totalOutstanding = summaries.values.fold(BigDecimal.ZERO) { acc, s -> acc + s.totalOutstanding }
    val totalOverdue = summaries.values.fold(BigDecimal.ZERO) { acc, s -> acc + s.totalOverdue }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Kundendatenbank") },
                actions = {
                    de.chc.rechnung.ui.components.SortMenu(
                        options = listOf("NAME", "NUMBER", "PLACE"), selected = custSort, descending = custDesc == "true",
                        label = { when (it) { "NUMBER" -> "Kundennummer"; "PLACE" -> "PLZ / Ort"; else -> "Name" } },
                        onChange = { s, d -> sortScope.launch { app.settingsRepository.setUiChoice("customers_sort", s); app.settingsRepository.setUiChoice("customers_desc", d.toString()) } }
                    )
                    IconButton(onClick = onOpenContactsTransfer) { Icon(Icons.Filled.ImportExport, contentDescription = "Kontakte exportieren / importieren") }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { onOpenCustomer(0L) }) { Icon(Icons.Filled.Add, contentDescription = "Neuer Kunde") }
        }
    ) { padding ->
        if (customers.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Noch keine Kunden angelegt.", style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(bottom = 88.dp)) {
                item {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            label = { Text("Suchen (Name, Kundennr., Ort, PLZ, …)") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().focusRequester(searchFocus)
                        )
                        Text(
                            "${customers.size} Kunden · offen gesamt ${custEur.format(totalOutstanding)}" +
                                if (totalOverdue.signum() > 0) " · davon überfällig ${custEur.format(totalOverdue)}" else "",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    HorizontalDivider()
                }
                items(filtered, key = { it.id }) { customer ->
                    val s = summaries[customer.id]
                    ListItem(
                        headlineContent = { Text(customer.name) },
                        supportingContent = {
                            Column {
                                Text(
                                    listOfNotNull(customer.customerNumber?.let { "Nr. $it" }, "${customer.postalCode} ${customer.city}".trim().ifBlank { null })
                                        .joinToString(" · ").ifBlank { customer.taxStatus.label }
                                )
                                if (s != null && s.totalOutstanding.signum() > 0) {
                                    Text(
                                        if (s.totalOverdue.signum() > 0 && s.totalOverdue.compareTo(s.totalOutstanding) != 0) "Überfällig: ${custEur.format(s.totalOverdue)} (offen ${custEur.format(s.totalOutstanding)})"
                                        else if (s.totalOverdue.signum() > 0) "Überfällig: ${custEur.format(s.totalOverdue)}"
                                        else "Offen: ${custEur.format(s.totalOutstanding)}",
                                        color = if (s.totalOverdue.signum() > 0) de.chc.rechnung.ui.theme.AppColors.current.danger else de.chc.rechnung.ui.theme.AppColors.current.subtle,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        },
                        trailingContent = {
                            if (s != null && s.entries.isNotEmpty()) {
                                IconButton(onClick = { onOpenHistory(customer.id) }) {
                                    Icon(Icons.Filled.ReceiptLong, contentDescription = "Rechnungshistorie")
                                }
                            }
                        },
                        colors = if (customer.id == selectedId) ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.secondaryContainer) else ListItemDefaults.colors(),
                        modifier = Modifier.focusFrame(androidx.compose.ui.graphics.RectangleShape).clickable { onOpenCustomer(customer.id) }
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerEditorScreen(customerId: Long, onDone: () -> Unit, onOpenHistory: (Long) -> Unit = {}) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    var loaded by remember { mutableStateOf(false) }

    var form by remember { mutableStateOf(CustomerForm()) }
    var numberProblem by remember { mutableStateOf<String?>(null) }
    var showErrors by remember { mutableStateOf(false) }

    val pickContact = rememberPhoneContactPicker { c -> form = form.fromContact(c) }

    fun save() {
        scope.launch {
            numberProblem = de.chc.rechnung.domain.CustomerNumbers.problem(app.database, form.customerNumber, customerId)
            if (form.hardErrors().isNotEmpty() || numberProblem != null) { showErrors = true; return@launch }
            app.database.customerDao().upsert(form.toCustomer(customerId))
            onDone()
        }
    }
    de.chc.rechnung.ui.input.OnShortcut(de.chc.rechnung.ui.input.Shortcut.SAVE, enabled = loaded) { save() }

    LaunchedEffect(customerId) {
        if (customerId != 0L) {
            app.database.customerDao().getById(customerId)?.let { c -> form = CustomerForm.of(c) }
        } else {
            form = CustomerForm(customerNumber = de.chc.rechnung.domain.CustomerNumbers.nextFree(app.database))
        }
        loaded = true
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (customerId == 0L) "Neuer Kunde" else "Kunde bearbeiten") },
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } }
            )
        }
    ) { padding ->
        if (!loaded) return@Scaffold
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(onClick = pickContact, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Contacts, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Aus Telefonkontakten übernehmen")
            }
            InfoNote(de.chc.rechnung.ui.legal.LegalTexts.NOTE_CUSTOMERS)
            CustomerFormFields(form, onChange = { form = it; numberProblem = null }, showErrors = showErrors, numberProblem = numberProblem)

            // 0.7.1: no longer offered; shown only for a customer still set to "off" (legacy).
            if (!form.taxRelevant) Card {
                Row(
                    Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Steuerlich relevant")
                        Text(
                            "Neue Rechnungen an diesen Kunden übernehmen diese Einstellung (pro Rechnung änderbar). Aus, wenn Umsätze mit diesem Kunden nicht in die Steuererklärung gehören — das ist mehr als die Kleinunternehmerregelung und sollte mit dem Steuerberater abgestimmt werden.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(checked = form.taxRelevant, onCheckedChange = { form = form.copy(taxRelevant = it) })
                }
            }

            OutlinedTextField(value = form.notes, onValueChange = { form = form.copy(notes = it) }, label = { Text("Notizen") }, modifier = Modifier.fillMaxWidth(), minLines = 2)

            Spacer(Modifier.height(8.dp))
            if (showErrors && (form.hardErrors().isNotEmpty() || numberProblem != null)) {
                Text("Bitte die rot markierten Felder prüfen.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
            Button(
                onClick = { save() },
                enabled = form.name.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Speichern") }

            if (customerId != 0L) {
                OutlinedButton(onClick = { onOpenHistory(customerId) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.ReceiptLong, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Rechnungshistorie anzeigen")
                }
            }

            if (customerId != 0L) {
                var showDeleteConfirm by remember { mutableStateOf(false) }
                var deleteError by remember { mutableStateOf<String?>(null) }
                if (showDeleteConfirm) {
                    AlertDialog(
                        onDismissRequest = { showDeleteConfirm = false },
                        title = { Text("Kunde löschen?") },
                        text = { Text("\"${form.name}\" wird endgültig gelöscht. Kunden mit Rechnungen (auch Entwürfen), Angeboten oder Aufträgen können nicht gelöscht werden — Rechnungen müssen aus rechtlichen Gründen erhalten bleiben.") },
                        confirmButton = {
                            TextButton(onClick = {
                                showDeleteConfirm = false
                                scope.launch {
                                    try {
                                        app.database.customerDao().getById(customerId)?.let { app.database.customerDao().delete(it) }
                                        onDone()
                                    } catch (e: Exception) {
                                        deleteError = "Kunde kann nicht gelöscht werden, solange Rechnungen, Angebote oder Aufträge auf ihn verweisen."
                                    }
                                }
                            }) { Text("Löschen") }
                        },
                        dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Abbrechen") } }
                    )
                }
                OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Kunde löschen")
                }
                deleteError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

                // 0.9.4: GDPR erasure request while invoices must still be kept.
                var showAnonymise by remember { mutableStateOf(false) }
                if (showAnonymise) {
                    AlertDialog(
                        onDismissRequest = { showAnonymise = false },
                        title = { Text("Kontaktdaten löschen (Datenschutz)?") },
                        text = {
                            Text(
                                "Für Kunden, die die Löschung ihrer Daten verlangen: E-Mail, Telefon und Notizen werden gelöscht. " +
                                    "Name und Anschrift bleiben, weil Rechnungen 8 Jahre aufbewahrt werden müssen – das erlaubt die DSGVO " +
                                    "(Art. 17 Abs. 3). Abgeschlossene Rechnungen bleiben unverändert."
                            )
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                showAnonymise = false
                                scope.launch {
                                    de.chc.rechnung.domain.CustomerPrivacy.anonymise(app, customerId)
                                    form = form.copy(email = "", phone = "", notes = "")
                                }
                            }) { Text("Löschen") }
                        },
                        dismissButton = { TextButton(onClick = { showAnonymise = false }) { Text("Abbrechen") } }
                    )
                }
                TextButton(onClick = { showAnonymise = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Kontaktdaten löschen (Datenschutz-Anfrage)")
                }
            }
        }
    }
}

/** Editable copy of a customer's master data, with the checks of D20. */
internal data class CustomerForm(
    val customerNumber: String = "",
    val name: String = "",
    val street: String = "",
    val houseNumber: String = "",
    val postalCode: String = "",
    val city: String = "",
    val country: String = "Deutschland",
    val email: String = "",
    val phone: String = "",
    val vatId: String = "",
    val taxStatus: CustomerTaxStatus = CustomerTaxStatus.DOMESTIC_PRIVATE,
    val taxRelevant: Boolean = true,
    val notes: String = "",
    val buyerReference: String = ""
) {
    fun postalError() = de.chc.rechnung.domain.Validation.postalCode(postalCode, country)
    fun numberFormatError() = de.chc.rechnung.domain.Validation.customerNumber(customerNumber.trim())
    fun vatError() = if (taxStatus == CustomerTaxStatus.EU_BUSINESS_REVERSE_CHARGE) de.chc.rechnung.domain.Validation.vatId(vatId) else null
    fun hardErrors() = listOfNotNull(postalError(), numberFormatError(), vatError(), if (name.isBlank()) "Name fehlt" else null)

    fun toCustomer(id: Long) = Customer(
        id = id, customerNumber = customerNumber.trim().ifEmpty { null }, name = name.trim(),
        street = street.trim(), houseNumber = houseNumber.trim(), postalCode = postalCode.trim().uppercase(), city = city.trim(),
        country = country, email = email.trim(),
        phone = de.chc.rechnung.domain.Validation.internationalPhone(phone, country),
        vatId = vatId.trim().uppercase(), taxStatus = taxStatus, taxRelevant = taxRelevant, notes = notes,
        buyerReference = buyerReference.trim()
    )

    fun fromContact(c: de.chc.rechnung.domain.VCard.Contact): CustomerForm {
        val (st, no) = de.chc.rechnung.domain.Address.split(c.street)
        return copy(
            name = c.name.ifBlank { name },
            street = if (c.street.isNotBlank()) st else street,
            houseNumber = if (c.street.isNotBlank()) no else houseNumber,
            postalCode = c.postalCode.ifBlank { postalCode }, city = c.city.ifBlank { city },
            country = if (c.country.isNotBlank()) de.chc.rechnung.domain.Validation.country(c.country).name else country,
            email = c.email.ifBlank { email }, phone = c.phone.ifBlank { phone }
        )
    }

    companion object {
        fun of(c: Customer) = CustomerForm(
            customerNumber = c.customerNumber.orEmpty(), name = c.name, street = c.street, houseNumber = c.houseNumber,
            postalCode = c.postalCode, city = c.city,
            country = de.chc.rechnung.domain.Validation.country(c.country).name.takeIf { it != "Anderes Land" } ?: c.country,
            email = c.email, phone = c.phone, vatId = c.vatId, taxStatus = c.taxStatus, taxRelevant = c.taxRelevant, notes = c.notes,
            buyerReference = c.buyerReference
        )
    }
}

/** The address/contact block shared by the customer editor and the quick "new customer" dialog. */
@Composable
internal fun CustomerFormFields(form: CustomerForm, onChange: (CustomerForm) -> Unit, showErrors: Boolean, numberProblem: String?, compact: Boolean = false) {
    val numberError = form.numberFormatError() ?: numberProblem
    OutlinedTextField(
        value = form.customerNumber, onValueChange = { onChange(form.copy(customerNumber = it.filter { ch -> ch.isDigit() })) },
        label = { Text("Kundennummer") },
        isError = numberError != null,
        supportingText = { Text(numberError ?: "Pflicht vor dem Abschließen einer Rechnung. Vorschlag: nächste freie Nummer.") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = form.name, onValueChange = { onChange(form.copy(name = it)) },
        label = { Text(if (compact) "Name *" else "Name") }, maxLines = 3,
        isError = showErrors && form.name.isBlank(),
        modifier = Modifier.fillMaxWidth()
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = form.street, onValueChange = { onChange(form.copy(street = it)) }, label = { Text("Straße") }, modifier = Modifier.weight(1f))
        OutlinedTextField(value = form.houseNumber, onValueChange = { onChange(form.copy(houseNumber = it)) }, label = { Text("Hausnr.") }, modifier = Modifier.width(110.dp))
    }
    val postalError = form.postalError()
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = form.postalCode, onValueChange = { onChange(form.copy(postalCode = it)) }, label = { Text("PLZ") },
            isError = postalError != null,
            supportingText = (postalError ?: if (showErrors) de.chc.rechnung.domain.Validation.postalCodeWarning(form.postalCode) else null)?.let { msg -> { Text(msg) } },
            keyboardOptions = KeyboardOptions(keyboardType = if (de.chc.rechnung.domain.Validation.country(form.country).isoCode in setOf("DE", "AT", "CH", "FR", "IT", "BE", "DK")) KeyboardType.Number else KeyboardType.Text),
            selectAllOnFocus = false,
            modifier = Modifier.width(150.dp)
        )
        OutlinedTextField(value = form.city, onValueChange = { onChange(form.copy(city = it)) }, label = { Text("Ort") }, modifier = Modifier.weight(1f))
    }
    if (!compact) {
        val countries = de.chc.rechnung.domain.Validation.countries.map { it.name }
        SelectField(
            label = "Land",
            options = if (form.country in countries) countries else countries + form.country,
            selected = form.country,
            optionLabel = { it },
            onSelect = { onChange(form.copy(country = it)) },
            modifier = Modifier.fillMaxWidth()
        )
    }
    val emailWarning = de.chc.rechnung.domain.Validation.emailWarning(form.email)
    OutlinedTextField(
        value = form.email, onValueChange = { onChange(form.copy(email = it)) }, label = { Text("E-Mail") },
        supportingText = emailWarning?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        modifier = Modifier.fillMaxWidth()
    )
    val phoneWarning = de.chc.rechnung.domain.Validation.phoneWarning(form.phone)
    val stored = de.chc.rechnung.domain.Validation.internationalPhone(form.phone, form.country)
    OutlinedTextField(
        value = form.phone, onValueChange = { onChange(form.copy(phone = it)) }, label = { Text("Telefon") },
        supportingText = (phoneWarning ?: if (stored != form.phone.trim() && stored.isNotEmpty()) "Wird gespeichert als $stored" else null)?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        modifier = Modifier.fillMaxWidth()
    )
    TaxStatusDropdown(form.taxStatus) { onChange(form.copy(taxStatus = it)) }
    if (form.taxStatus == CustomerTaxStatus.EU_BUSINESS_REVERSE_CHARGE) {
        val vatError = form.vatError()
        OutlinedTextField(
            value = form.vatId, onValueChange = { onChange(form.copy(vatId = it)) }, label = { Text("USt-IdNr. des Kunden") },
            isError = vatError != null, supportingText = vatError?.let { { Text(it) } },
            modifier = Modifier.fillMaxWidth()
        )
    }
    if (form.taxStatus == CustomerTaxStatus.DOMESTIC_BUSINESS || form.buyerReference.isNotBlank()) {
        OutlinedTextField(
            value = form.buyerReference, onValueChange = { onChange(form.copy(buyerReference = it)) }, label = { Text("Leitweg-ID (nur bei Behörden)") },
            supportingText = { Text("Nur für Rechnungen an Behörden und öffentliche Auftraggeber. Mit Leitweg-ID wird die E-Rechnung als XRechnung ausgegeben.") },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun TaxStatusDropdown(selected: CustomerTaxStatus, onSelected: (CustomerTaxStatus) -> Unit) {
    SelectField(
        label = "Steuerstatus des Kunden",
        options = CustomerTaxStatus.values().toList(),
        selected = selected,
        optionLabel = { it.label },
        onSelect = onSelected,
        modifier = Modifier.fillMaxWidth()
    )
}


/**
 * Short "new customer" form used where a full editor would interrupt the flow
 * (the invoice editor and the import screen): name and address, contact, tax
 * status. Everything else can be completed later in the Kundendatenbank.
 */
@Composable
fun QuickCustomerDialog(onDismiss: () -> Unit, onCreated: (id: Long, taxRelevant: Boolean) -> Unit) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    var form by remember { mutableStateOf(CustomerForm()) }
    var numberProblem by remember { mutableStateOf<String?>(null) }
    var showErrors by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { form = form.copy(customerNumber = de.chc.rechnung.domain.CustomerNumbers.nextFree(app.database)) }
    val pickContact = rememberPhoneContactPicker { c -> form = form.fromContact(c) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Neuer Kunde") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = pickContact) {
                    Icon(Icons.Filled.Contacts, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Aus Telefonkontakten")
                }
                CustomerFormFields(form, onChange = { form = it; numberProblem = null }, showErrors = showErrors, numberProblem = numberProblem, compact = true)
                Text("Weitere Angaben später in der Kundendatenbank.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    scope.launch {
                        numberProblem = de.chc.rechnung.domain.CustomerNumbers.problem(app.database, form.customerNumber, 0L)
                        if (form.hardErrors().isNotEmpty() || numberProblem != null) { showErrors = true; return@launch }
                        saving = true
                        val customer = form.toCustomer(0L)
                        val id = app.database.customerDao().upsert(customer)
                        onCreated(id, customer.taxRelevant)
                    }
                },
                enabled = form.name.isNotBlank() && !saving
            ) { Text("Anlegen") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } }
    )
}
