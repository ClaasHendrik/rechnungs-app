package de.chc.rechnung.ui.screens

import kotlinx.coroutines.flow.first
import androidx.compose.foundation.layout.Column
import de.chc.rechnung.ui.components.HouseNumberFields
import de.chc.rechnung.ui.components.actionButton
import de.chc.rechnung.ui.components.InfoNote
import de.chc.rechnung.ui.components.retain
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.components.AlertDialog
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.Checkbox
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
import de.chc.rechnung.ui.components.Text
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
    LaunchedEffect(invoices) { summaries = CustomerBilling.summarizeAll(app.database, app.settingsRepository.settingsFlow.first().isKleinunternehmer) }
    var query by rememberSaveable { mutableStateOf("") }
    val searchFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    de.chc.rechnung.ui.input.OnShortcut(de.chc.rechnung.ui.input.Shortcut.SEARCH) { runCatching { searchFocus.requestFocus() } }

    // 0.8.0: sort Name / Kundennummer / PLZ-Ort, remembered.
    val sortScope = rememberCoroutineScope()
    val custSort by app.settingsRepository.uiChoice("customers_sort", "NAME").collectAsState(initial = "NAME")
    val custDesc by app.settingsRepository.uiChoice("customers_desc", "false").collectAsState(initial = "false")
    // 761 (Einkauf A1): Alle / Kunden / Lieferanten – offered only once a contact is marked as supplier.
    var roleFilter by rememberSaveable { mutableStateOf("ALLE") }
    val hasSuppliers = customers.any { it.contactRole.isSupplier }
    // Claas 20.12.2026: the search also finds a customer by a further (delivery) address.
    val extraAddresses by produceState(emptyMap<Long, List<de.chc.rechnung.data.CustomerAddress>>(), customers) {
        value = app.database.customerAddressDao().allAddresses().groupBy { it.customerId }
    }
    fun ownHit(c: de.chc.rechnung.data.Customer, q: String) =
        listOf(c.name, c.city, c.postalCode, c.street, c.email, c.phone, c.customerNumber.orEmpty()).any { it.contains(q, ignoreCase = true) }
    fun extraHit(c: de.chc.rechnung.data.Customer, q: String) = extraAddresses[c.id].orEmpty().firstOrNull { a ->
        listOf(a.label, a.street, "${a.street} ${a.houseNumber}", a.postalCode, a.city).any { it.contains(q, ignoreCase = true) }
    }
    val filtered = remember(customers, query, custSort, custDesc, roleFilter, hasSuppliers, extraAddresses) {
        val q = query.trim()
        val byRole = when {
            !hasSuppliers -> customers
            roleFilter == "KUNDEN" -> customers.filter { it.contactRole.isCustomer }
            roleFilter == "LIEFERANTEN" -> customers.filter { it.contactRole.isSupplier }
            else -> customers
        }
        val hits = if (q.isBlank()) byRole
        else byRole.filter { c -> ownHit(c, q) || extraHit(c, q) != null }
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
                title = { Text("Kunden") },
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
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                    Text("Noch keine Kunden angelegt.", style = MaterialTheme.typography.bodyMedium)
                    de.chc.rechnung.ui.components.Button(onClick = { onOpenCustomer(0L) }) { Text("Ersten Kunden anlegen") }
                }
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
                        if (hasSuppliers) de.chc.rechnung.ui.components.ChoiceRow(listOf("ALLE", "KUNDEN", "LIEFERANTEN"), roleFilter,
                            { when (it) { "KUNDEN" -> "Kunden"; "LIEFERANTEN" -> "Lieferanten"; else -> "Alle" } }, { roleFilter = it }, maxPerRow = 3)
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
                        headlineContent = {
                            if (customer.isDraft) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(customer.name)
                                de.chc.rechnung.ui.components.StatusLabel("Unvollständig", de.chc.rechnung.ui.components.StatusKind.WARNING)
                            } else Text(customer.name)
                        },
                        supportingContent = {
                            Column {
                                Text(
                                    listOfNotNull(customer.customerNumber?.let { "Nr. $it" }, "${customer.postalCode} ${customer.city}".trim().ifBlank { null })
                                        .joinToString(" · ").ifBlank { customer.taxStatus.label }
                                )
                                // Found only through a further address: say which one.
                                val q = query.trim()
                                if (q.isNotBlank() && !ownHit(customer, q)) extraHit(customer, q)?.let { a ->
                                    Text("Gefunden über: " + listOf(a.label, CustomerAddressesStore.oneLine(a.street, a.houseNumber, a.postalCode, a.city))
                                        .filter { it.isNotBlank() }.joinToString(" – "), style = MaterialTheme.typography.bodySmall)
                                }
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
    var loaded by retain(id = "CustomersScreen.CustomerEditorScreen.loaded") { mutableStateOf(false) }

    var form by retain(id = "CustomersScreen.CustomerEditorScreen.form") { mutableStateOf(CustomerForm()) }
    var addresses by retain(id = "CustomersScreen.CustomerEditorScreen.addresses") { mutableStateOf(AddressesState()) }
    var numberProblem by retain(id = "CustomersScreen.CustomerEditorScreen.numberProblem") { mutableStateOf<String?>(null) }
    val checkState = de.chc.rechnung.ui.checks.rememberFormChecks("Kunde")
    val checks = form.checks(numberProblem)
    de.chc.rechnung.ui.checks.LeaveTracker(checkState) { form.checks(numberProblem) }

    val pickContact = rememberPhoneContactPicker { c -> form = form.fromContact(c) }

    // 773: what the form started from, as plain text; only what differs from it is saved (see ChangedMeanwhile.kt).
    var startStored by retain(id = "CustomersScreen.CustomerEditorScreen.startStored") { mutableStateOf<Map<String, String>?>(null) }
    var startInForm by retain(id = "CustomersScreen.CustomerEditorScreen.startInForm") { mutableStateOf<Map<String, String>?>(null) }
    var asked by remember { mutableStateOf<Pair<de.chc.rechnung.data.Customer, List<de.chc.rechnung.ui.components.Clash>>?>(null) }

    val discardUnfinished = de.chc.rechnung.ui.components.rememberDraftDiscard()
    // Answers to an earlier question of the same save.
    var given by remember { mutableStateOf<Map<String, de.chc.rechnung.ui.components.ClashAnswer>>(emptyMap()) }
    val context = androidx.compose.ui.platform.LocalContext.current
    // One save at a time: two quick taps would be two new customers.
    val saving = de.chc.rechnung.ui.components.rememberOneSave<Boolean>("CustomersScreen.CustomerEditorScreen", onSaved = { onDone() },
        onError = { toastOnMain(context, de.chc.rechnung.ui.components.ownReason(it) ?: "Der Kunde konnte nicht gespeichert werden. Bitte versuchen Sie es noch einmal.", long = true) })
    fun store(customer: de.chc.rechnung.data.Customer, answers: Map<String, de.chc.rechnung.ui.components.ClashAnswer> = emptyMap()) = saving.start {
        val open = CustomerAddressesStore.saveChanges(app.database, customer, addresses, de.chc.rechnung.ui.components.FormStart(startStored, startInForm), answers)
        asked = if (open.isEmpty()) null else customer to open
        given = if (open.isEmpty()) emptyMap() else answers
        if (open.isEmpty()) true else null
    }
    asked?.let { (customer, open) ->
        de.chc.rechnung.ui.components.ChangedMeanwhileDialog(open, onBack = { asked = null }) { answers -> asked = null; store(customer, given + answers) }
    }
    fun save(force: Boolean = false) {
        scope.launch {
            numberProblem = de.chc.rechnung.domain.CustomerNumbers.problem(app.database, form.customerNumber, customerId)
            val toSave = form
            checkState.attemptSave(scope, toSave.checks(numberProblem), force) {
                toSave.logExplicitChoices(checkState)
                store(toSave.toCustomer(customerId))
            }
        }
    }

    /** 0.9.5: "Als Entwurf speichern" (744: „Unvollständig speichern“) – only name and a unique customer number are needed. */
    fun saveDraft() {
        scope.launch {
            numberProblem = de.chc.rechnung.domain.CustomerNumbers.problem(app.database, form.customerNumber, customerId)
            val toSave = form
            val all = toSave.checks(numberProblem)
            val must = all.filter { it.weight == de.chc.rechnung.ui.checks.Weight.MUST && it.id != "postalCode" }
            if (must.any { !it.ok }) { checkState.attemptSave(scope, must) {}; return@launch }
            checkState.saveDraft(scope, all) {
                toSave.logExplicitChoices(checkState)
                store(toSave.toCustomer(customerId, draft = true))
            }
        }
    }
    de.chc.rechnung.ui.input.OnShortcut(de.chc.rechnung.ui.input.Shortcut.SAVE, enabled = loaded) { save() }

    val draftLoaded = retain(id = "CustomersScreen.CustomerEditorScreen.draftLoaded") { booleanArrayOf(false) }
    LaunchedEffect(customerId) {
        if (draftLoaded[0]) return@LaunchedEffect // 721: kept draft – do not reload over it
        if (customerId != 0L) {
            CustomerAddressesStore.stored(app.database, customerId)?.let { r ->
                form = CustomerForm.of(r.customer)
                addresses = AddressesState(r.extras)
                startStored = CustomerParts.values(r)
                startInForm = CustomerParts.values(CustomerRecord.of(form.toCustomer(customerId, draft = r.customer.isDraft), addresses))
            }
        } else {
            form = CustomerForm(customerNumber = de.chc.rechnung.domain.CustomerNumbers.nextFree(app.database))
        }
        loaded = true
        draftLoaded[0] = true
    }
    // 744 (rule 3): unfinished input comes back; saving or deleting ends it.
    de.chc.rechnung.ui.components.DraftBaseline(loaded)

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
            OutlinedButton(onClick = pickContact, modifier = Modifier.actionButton()) {
                Icon(Icons.Filled.Contacts, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Aus Telefonkontakten übernehmen")
            }
            InfoNote(de.chc.rechnung.ui.legal.LegalTexts.NOTE_CUSTOMERS)
            de.chc.rechnung.ui.checks.ChecklistCard(checkState, checks, "der Kunde", onOverride = { save(force = true) })
            // 761 (Einkauf A1): one contact can be customer, supplier or both – it exists only once.
            Text("Dieser Kontakt ist", style = MaterialTheme.typography.labelLarge)
            de.chc.rechnung.ui.components.ChoiceRow(de.chc.rechnung.data.ContactRole.entries, form.contactRole,
                { if (it == de.chc.rechnung.data.ContactRole.BEIDES) "beides" else it.label }, { form = form.copy(contactRole = it) }, maxPerRow = 3)
            CustomerFormFields(form, onChange = { form = it; numberProblem = null }, checks = checks, checkState = checkState)
            // Claas 20.12.2026: a calm „exists already?“ hint while a new customer is typed (below the fields, so nothing
            // jumps above the field being typed in).
            if (customerId == 0L) DuplicateHint(app, form, onOpen = onOpenHistory)
            CustomerAddressesSection(form, { form = it }, addresses, { addresses = it })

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
            // 0.9.5: never greyed out – problems are explained in the style chosen in the test area.
            de.chc.rechnung.ui.checks.SaveProblems(checkState, checks, onOverride = { save(force = true) })
            if (form.isDraft) {
                Text("Dieser Kunde ist unvollständig: Er kann erst für Rechnungen, Angebote und Aufträge gewählt werden, wenn er vollständig gespeichert ist.",
                    style = MaterialTheme.typography.bodySmall)
            }
            de.chc.rechnung.ui.components.KeptSave(true) { save() }
            de.chc.rechnung.ui.checks.SaveButton(checkState, checks, "Speichern", onClick = { save() })
            de.chc.rechnung.ui.checks.MissingCounter(checkState, checks)
            // 0.9.5 (Claas): keep what is there without making the customer usable yet. Only for new customers or drafts –
            // an existing, complete customer may already be on invoices.
            if ((customerId == 0L || form.isDraft) && checks.any { !it.ok }) {
                OutlinedButton(onClick = { saveDraft() }, modifier = Modifier.actionButton()) { de.chc.rechnung.ui.components.FitText("Unvollständig speichern") }
            }

            if (customerId != 0L) {
                OutlinedButton(onClick = { onOpenHistory(customerId) }, modifier = Modifier.actionButton()) {
                    Icon(Icons.Filled.ReceiptLong, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Rechnungshistorie anzeigen")
                }
            }

            if (customerId != 0L) {
                var showDeleteConfirm by remember { mutableStateOf(false) }
                var deleteError by remember { mutableStateOf<String?>(null) }
                if (showDeleteConfirm) {
                    de.chc.rechnung.ui.components.LoudConfirmDialog(
                        title = "Kunde löschen?",
                        confirmLabel = "Kunde löschen",
                        onConfirm = {
                            showDeleteConfirm = false
                            scope.launch {
                                try {
                                    app.database.customerDao().getById(customerId)?.let { app.database.customerDao().delete(it) }
                                    discardUnfinished()
                                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { onDone() } // back to the main thread before navigating
                                } catch (e: Exception) {
                                    deleteError = "Kunde kann nicht gelöscht werden, solange Rechnungen, Angebote, Aufträge" + (if (de.chc.rechnung.Modules.zeiten) " oder Projekte" else "") + " auf ihn verweisen."
                                }
                            }
                        },
                        onDismiss = { showDeleteConfirm = false }
                    ) {
                        de.chc.rechnung.ui.components.CannotBeUndone()
                        Text("\"${form.name}\" wird gelöscht. Kunden mit Rechnungen (auch solchen ohne Nummer), Angeboten, Aufträgen${if (de.chc.rechnung.Modules.zeiten) " oder Projekten" else ""} können nicht gelöscht werden – Rechnungen müssen aus rechtlichen Gründen erhalten bleiben.")
                    }
                }
                OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.actionButton()
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Kunde löschen")
                }
                deleteError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

                // 0.9.4: GDPR erasure request while invoices must still be kept.
                var showAnonymise by remember { mutableStateOf(false) }
                if (showAnonymise) {
                    de.chc.rechnung.ui.components.LoudConfirmDialog(
                        title = "Kontaktdaten löschen (Datenschutz)?",
                        confirmLabel = "Kontaktdaten löschen",
                        onConfirm = {
                            showAnonymise = false
                            scope.launch {
                                de.chc.rechnung.domain.CustomerPrivacy.anonymise(app, customerId)
                                form = form.copy(email = "", phone = "", notes = "", iban = ""); addresses = AddressesState()
                            }
                        },
                        onDismiss = { showAnonymise = false }
                    ) {
                        de.chc.rechnung.ui.components.CannotBeUndone()
                        Text("Für Kunden, die die Löschung ihrer Daten verlangen: E-Mail, Telefon, Notizen, IBAN und weitere Adressen werden gelöscht. Name und Anschrift bleiben, weil Rechnungen 8 Jahre aufbewahrt werden müssen – das erlaubt die DSGVO (Art. 17 Abs. 3). Abgeschlossene Rechnungen bleiben unverändert.")
                    }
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
    /** 761 (Einkauf A1). */
    val contactRole: de.chc.rechnung.data.ContactRole = de.chc.rechnung.data.ContactRole.KUNDE,
    val taxStatus: CustomerTaxStatus = CustomerTaxStatus.DOMESTIC_PRIVATE,
    val taxRelevant: Boolean = true,
    val notes: String = "",
    val buyerReference: String = "",
    /** 734: federal state for public holidays ("" = not set). */
    val federalState: String = "",
    /** 0.9.5: "Keine Hausnummer" ticked. */
    val noHouseNumber: Boolean = false,
    /** 0.9.5 test experiment: address typed as free text (parsed into the fields). */
    val freeAddressText: String? = null,
    /** 0.9.5: the stored record is a draft ("Als Entwurf speichern"). */
    val isDraft: Boolean = false,
    /** 722: „Meine Eingabe ist richtig“ for an address the PLZ directory does not confirm. */
    val postalConfirmed: String = "",
    /** Schema 43 (Claas 20.12.): optional IBAN – also used to recognise the contact on scans and e-invoices. */
    val iban: String = "",
    /** Schema 43: the Rechnungsadresse is also a delivery address. */
    val mainIsDelivery: Boolean = true,
) : java.io.Serializable {
    fun postalError() = de.chc.rechnung.domain.Validation.postalCode(postalCode, country)
    fun numberFormatError() = de.chc.rechnung.domain.Validation.customerNumber(customerNumber.trim())
    fun vatError() = if (taxStatus == CustomerTaxStatus.EU_BUSINESS_REVERSE_CHARGE) de.chc.rechnung.domain.Validation.vatId(vatId) else null

    /**
     * All rules of the customer form (0.9.5), passed or not. Name, PLZ and a duplicate customer number can never be
     * overridden; the address is required, the house number unless "Keine Hausnummer" is ticked (Claas 05.12.2026).
     * No format check on street or house number: "N6" + "3" (Mannheim), "12–14", "3a" are all fine.
     */
    fun checks(numberProblem: String?): List<de.chc.rechnung.ui.checks.FieldCheck> {
        fun c(id: String, field: String, msg: String, w: de.chc.rechnung.ui.checks.Weight, ok: Boolean) = de.chc.rechnung.ui.checks.FieldCheck(id, field, msg, w, ok)
        val postalRule = de.chc.rechnung.domain.Validation.country(country).postalRule
        val numberMsg = numberFormatError() ?: numberProblem
        return listOfNotNull(
            c("name", "Name", "bitte eintragen", de.chc.rechnung.ui.checks.Weight.MUST, name.isNotBlank()),
            c("customerNumber", "Kundennummer", numberMsg ?: "", if (numberProblem != null) de.chc.rechnung.ui.checks.Weight.MUST else de.chc.rechnung.ui.checks.Weight.FORMAT, numberMsg == null),
            c("street", "Straße", "bitte eintragen", de.chc.rechnung.ui.checks.Weight.COMPLETENESS, street.isNotBlank()),
            c("houseNumber", "Hausnummer", "bitte eintragen – oder „Keine Hausnummer“ ankreuzen", de.chc.rechnung.ui.checks.Weight.COMPLETENESS, houseNumber.isNotBlank() || noHouseNumber),
            c("postalCode", "PLZ", postalError() ?: "bitte eintragen", de.chc.rechnung.ui.checks.Weight.MUST, postalError() == null && (postalCode.isNotBlank() || postalRule == null)),
            c("city", "Ort", "bitte eintragen", de.chc.rechnung.ui.checks.Weight.COMPLETENESS, city.isNotBlank()),
            de.chc.rechnung.ui.components.PostalCheck.fieldCheck(country, postalCode, city, postalConfirmed),
            if (taxStatus == CustomerTaxStatus.EU_BUSINESS_REVERSE_CHARGE) c("vatId", "USt-IdNr.", vatError() ?: "", de.chc.rechnung.ui.checks.Weight.FORMAT, vatError() == null) else null,
            // Optional; a typo is only pointed out, never blocks (generosity rule).
            if (iban.isNotBlank()) de.chc.rechnung.domain.Validation.iban(iban).let { e -> c("iban", "IBAN", e ?: "", de.chc.rechnung.ui.checks.Weight.FORMAT, e == null) } else null,
        )
    }

    /** Test log: explicit "gibt es nicht" choices and the free-address experiment. */
    fun logExplicitChoices(state: de.chc.rechnung.ui.checks.FormCheckState) {
        if (noHouseNumber && houseNumber.isBlank()) state.logExplicit("houseNumber", "Hausnummer", de.chc.rechnung.domain.testing.TestLog.Outcome.EXPLICIT_NONE)
        if (freeAddressText != null) state.logExplicit(
            "freeAddress", "Adresse (frei)",
            if (street.isNotBlank() && postalCode.isNotBlank() && city.isNotBlank()) de.chc.rechnung.domain.testing.TestLog.Outcome.FREE_ADDRESS_OK
            else de.chc.rechnung.domain.testing.TestLog.Outcome.FREE_ADDRESS_FAILED
        )
    }

    /** Free-text address experiment: "Musterweg 1\n12345 Musterstadt" → fields. Best effort; the fields show the result. */
    fun withFreeAddress(text: String): CustomerForm {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val last = lines.lastOrNull().orEmpty()
        val m = Regex("""^([A-Z]{0,2}-?\d[\d A-Z-]*?)\s+(\D.*)$""").matchEntire(last)
        val streetLine = if (lines.size >= 2) lines[lines.size - 2] else if (m == null) last else ""
        val (st, no) = de.chc.rechnung.domain.Address.split(streetLine)
        return copy(
            freeAddressText = text, street = st, houseNumber = no,
            postalCode = m?.groupValues?.get(1)?.trim().orEmpty(), city = m?.groupValues?.get(2)?.trim().orEmpty()
        )
    }

    fun toCustomer(id: Long, draft: Boolean = false) = Customer(
        id = id, customerNumber = customerNumber.trim().ifEmpty { null }, name = name.trim(),
        street = street.trim(), houseNumber = houseNumber.trim(), postalCode = postalCode.trim().uppercase(), city = city.trim(),
        country = country, email = email.trim(),
        phone = de.chc.rechnung.domain.Validation.internationalPhone(phone, country),
        vatId = vatId.trim().uppercase(), taxStatus = taxStatus, taxRelevant = taxRelevant, notes = notes,
        buyerReference = buyerReference.trim(), noHouseNumber = noHouseNumber && houseNumber.isBlank(), isDraft = draft,
        federalState = federalState.ifBlank { null }, contactRole = contactRole,
        postalConfirmed = de.chc.rechnung.ui.components.PostalCheck.toStore(country, postalCode.trim().uppercase(), city.trim(), postalConfirmed),
        iban = iban.uppercase().filter(Char::isLetterOrDigit), mainIsDelivery = mainIsDelivery,
    )

    fun streetLineForFree(): String = de.chc.rechnung.domain.Address.streetLine(street, houseNumber)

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
            buyerReference = c.buyerReference, noHouseNumber = c.noHouseNumber, isDraft = c.isDraft,
            federalState = c.federalState.orEmpty(), contactRole = c.contactRole,
            postalConfirmed = c.postalConfirmed, iban = c.iban.chunked(4).joinToString(" "), mainIsDelivery = c.mainIsDelivery
        )
    }
}

/** The address/contact block shared by the customer editor and the quick "new customer" dialog. */
@Composable
internal fun CustomerFormFields(
    form: CustomerForm, onChange: (CustomerForm) -> Unit,
    checks: List<de.chc.rechnung.ui.checks.FieldCheck>, checkState: de.chc.rechnung.ui.checks.FormCheckState,
    compact: Boolean = false
) {
    fun hint(id: String) = checkState.inline(checks, id)
    val numberError = hint("customerNumber")
    OutlinedTextField(
        value = form.customerNumber, onValueChange = { onChange(form.copy(customerNumber = it.filter { ch -> ch.isDigit() })) },
        label = { Text("Kundennummer") },
        isError = numberError != null,
        supportingText = { Text(numberError ?: "Pflicht vor dem Abschließen einer Rechnung. Vorschlag: nächste freie Nummer.") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth().focusRequester(checkState.requester("customerNumber"))
    )
    OutlinedTextField(
        value = form.name, onValueChange = { onChange(form.copy(name = it)) },
        label = { Text(if (compact) "Name *" else "Name") }, maxLines = 3,
        keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words),
        isError = hint("name") != null, supportingText = hint("name")?.let { m -> { Text(m) } },
        modifier = Modifier.fillMaxWidth().focusRequester(checkState.requester("name"))
    )
    // 0.9.5 test experiment (Testbereich): the whole address as free text.
    if (checkState.config.freeAddressOffered) {
        val toggleFree = { on: Boolean ->
            onChange(if (on) form.copy(freeAddressText = listOf(form.streetLineForFree(), "${form.postalCode} ${form.city}".trim()).filter { it.isNotBlank() }.joinToString("\n")) else form.copy(freeAddressText = null))
        }
        Row(Modifier.clickable { toggleFree(form.freeAddressText == null) }, verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = form.freeAddressText != null, onCheckedChange = { toggleFree(it) })
            Text("Adresse frei eingeben (Test)", style = MaterialTheme.typography.bodyMedium)
        }
    }
    if (form.freeAddressText != null) {
        OutlinedTextField(
            value = form.freeAddressText, onValueChange = { onChange(form.withFreeAddress(it)) },
            label = { Text("Adresse (Straße Nr., dann PLZ Ort)") }, minLines = 2,
            supportingText = { Text("Erkannt: Straße „${form.street}“, Nr. „${form.houseNumber}“, PLZ „${form.postalCode}“, Ort „${form.city}“") },
            modifier = Modifier.fillMaxWidth()
        )
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = form.street, onValueChange = { onChange(form.copy(street = it)) }, label = { Text("Straße") },
                keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words),
                isError = hint("street") != null, supportingText = hint("street")?.let { m -> { Text(m) } }, modifier = Modifier.weight(1.5f).focusRequester(checkState.requester("street"))
            )
            HouseNumberFields(
                value = form.houseNumber, onChange = { onChange(form.copy(houseNumber = it, noHouseNumber = if (it.isNotBlank()) false else form.noHouseNumber)) },
                enabled = !form.noHouseNumber, isError = hint("houseNumber") != null,
                numberModifier = Modifier.focusRequester(checkState.requester("houseNumber"))
            )
        }
        // 0.9.5 (Claas): the house number is required – unless there really is none (farm, "Am Sportplatz").
        val toggleNone = { on: Boolean -> onChange(form.copy(noHouseNumber = on, houseNumber = if (on) "" else form.houseNumber)) }
        Row(Modifier.clickable { toggleNone(!form.noHouseNumber) }, verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = form.noHouseNumber, onCheckedChange = { toggleNone(it) })
            Text(
                if (hint("houseNumber") != null) "Keine Hausnummer (gibt es bei dieser Adresse nicht) – sonst bitte oben eintragen" else "Keine Hausnummer (gibt es bei dieser Adresse nicht)",
                style = MaterialTheme.typography.bodySmall,
                color = if (hint("houseNumber") != null) MaterialTheme.colorScheme.error else androidx.compose.ui.graphics.Color.Unspecified
            )
        }
        val postalHint = hint("postalCode")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = form.postalCode, onValueChange = { onChange(form.copy(postalCode = it)) }, label = { Text("PLZ") },
                isError = postalHint != null,
                supportingText = postalHint?.let { msg -> { Text(msg) } },
                keyboardOptions = KeyboardOptions(keyboardType = if (de.chc.rechnung.domain.Validation.country(form.country).isoCode in setOf("DE", "AT", "CH", "FR", "IT", "BE", "DK")) KeyboardType.Number else KeyboardType.Text),
                selectAllOnFocus = false,
                modifier = Modifier.weight(1f).focusRequester(checkState.requester("postalCode"))
            )
            OutlinedTextField(
                value = form.city, onValueChange = { onChange(form.copy(city = it)) }, label = { Text("Ort") },
                keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words),
                selectAllOnFocus = de.chc.rechnung.ui.components.PostalCheck.selectCityOnFocus(form.country, form.postalCode, form.city),
                isError = hint("city") != null, supportingText = hint("city")?.let { m -> { Text(m) } }, modifier = Modifier.weight(2f).focusRequester(checkState.requester("city"))
            )
        }
    }
    de.chc.rechnung.ui.components.PostalCityHint(
        country = form.country, postalCode = form.postalCode, city = form.city, confirmed = form.postalConfirmed,
        onCity = { onChange(form.copy(city = it)) }, onConfirmed = { onChange(form.copy(postalConfirmed = it)) }
    )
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
        val vatError = hint("vatId")
        OutlinedTextField(
            value = form.vatId, onValueChange = { onChange(form.copy(vatId = it)) }, label = { Text("USt-IdNr. des Kunden") },
            isError = vatError != null, supportingText = vatError?.let { { Text(it) } },
            modifier = Modifier.fillMaxWidth()
        )
    }
    if (!compact) {
        val ibanError = hint("iban")
        // Live, calm feedback once the IBAN looks complete; a pasted IBAN is grouped in fours right away.
        val live = IbanInput.feedback(form.iban)
        OutlinedTextField(
            value = form.iban, onValueChange = { onChange(form.copy(iban = IbanInput.onType(form.iban, it))) }, label = { Text("IBAN (freiwillig)") },
            isError = ibanError != null,
            supportingText = { Text(ibanError ?: live ?: "Hilft, den Kontakt auf Belegen und E-Rechnungen wiederzuerkennen.") },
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
    // 734 (C13): only asked when due dates follow the customer's holidays.
    val byCustomer by de.chc.rechnung.ui.rechnungApp().settingsRepository.settingsFlow.collectAsState(initial = null)
    if (byCustomer?.holidaysByCustomer == true || form.federalState.isNotBlank()) {
        FederalStatePicker(form.federalState, label = "Bundesland (für Feiertage)") { onChange(form.copy(federalState = it)) }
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
 * status. Everything else can be completed later under „Kunden“.
 */
@Composable
fun QuickCustomerDialog(onDismiss: () -> Unit, onCreated: (id: Long, taxRelevant: Boolean) -> Unit) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    var form by remember { mutableStateOf(CustomerForm()) }
    var numberProblem by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val checkState = de.chc.rechnung.ui.checks.rememberFormChecks("Neuer Kunde (kurz)")
    val checks = form.checks(numberProblem)
    de.chc.rechnung.ui.checks.LeaveTracker(checkState) { form.checks(numberProblem) }
    fun create(force: Boolean = false) {
        scope.launch {
            numberProblem = de.chc.rechnung.domain.CustomerNumbers.problem(app.database, form.customerNumber, 0L)
            val toSave = form
            checkState.attemptSave(scope, toSave.checks(numberProblem), force) {
                if (saving) return@attemptSave // two quick taps: the second would hand on a customer that does not exist
                saving = true
                toSave.logExplicitChoices(checkState)
                val customer = toSave.toCustomer(0L)
                val id = app.database.customerDao().upsert(customer)
                onCreated(id, customer.taxRelevant)
            }
        }
    }
    LaunchedEffect(Unit) { form = form.copy(customerNumber = de.chc.rechnung.domain.CustomerNumbers.nextFree(app.database)) }
    val pickContact = rememberPhoneContactPicker { c -> form = form.fromContact(c) }
    // 747 (module session, Claas 17.12.): free version – no new customer once the free ones are used; calm note instead.
    val freeLeft by androidx.compose.runtime.produceState<Boolean?>(null) { value = de.chc.rechnung.domain.Kostenlos.kundeMoeglich(app) }
    if (freeLeft == false) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Kostenloses Kontor") },
            text = { Text(de.chc.rechnung.domain.Kostenlos.KUNDEN_TEXT) },
            confirmButton = { TextButton(onClick = onDismiss) { Text("Zurück") } }
        )
        return
    }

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
                de.chc.rechnung.ui.checks.ChecklistCard(checkState, checks, "der Kunde", onOverride = { create(force = true) })
                CustomerFormFields(form, onChange = { form = it; numberProblem = null }, checks = checks, checkState = checkState, compact = true)
                Text("Weitere Angaben später unter „Kunden“.", style = MaterialTheme.typography.bodySmall)
                de.chc.rechnung.ui.checks.SaveProblems(checkState, checks, onOverride = { create(force = true) })
                de.chc.rechnung.ui.checks.MissingCounter(checkState, checks)
            }
        },
        confirmButton = {
            TextButton(onClick = { create() }, enabled = !saving) { Text("Anlegen") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } }
    )
}

/** Idea 4 (Claas 20.12.2026): IBAN help while typing – never blocks, only explains. */
internal object IbanInput {
    private fun compact(s: String) = s.uppercase().filter(Char::isLetterOrDigit)
    fun grouped(s: String) = compact(s).chunked(4).joinToString(" ")

    /** Typing keeps the text as typed (the cursor must not jump); a paste (several characters at once) is grouped. */
    fun onType(old: String, new: String): String = if (compact(new).length - compact(old).length >= 5) grouped(new) else new

    /** null while typing; once long enough: „sieht richtig aus“ or the reason. */
    fun feedback(s: String): String? {
        val c = compact(s)
        val complete = if (c.startsWith("DE")) c.length >= 22 else c.length >= 15
        if (!complete) return null
        return de.chc.rechnung.domain.Validation.iban(c) ?: "Die IBAN sieht richtig aus."
    }
}
