package de.chc.rechnung.zeiten.ui

import de.chc.rechnung.ui.components.valuesOf
import de.chc.rechnung.zeiten.EntryParts
import de.chc.rechnung.zeiten.ProjectParts
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import de.chc.rechnung.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.Offer
import de.chc.rechnung.data.OfferStatus
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderWithLineItems
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.Amounts
import de.chc.rechnung.ui.components.AlertDialog
import de.chc.rechnung.ui.components.Button
import de.chc.rechnung.ui.components.FilterChip
import de.chc.rechnung.ui.components.IconButton
import de.chc.rechnung.ui.components.OutlinedButton
import de.chc.rechnung.ui.components.OutlinedTextField
import de.chc.rechnung.ui.components.RadioButton
import de.chc.rechnung.ui.components.SelectAction
import de.chc.rechnung.ui.components.SelectField
import de.chc.rechnung.ui.components.Switch
import de.chc.rechnung.ui.components.TextButton
import de.chc.rechnung.ui.components.TopAppBar
import de.chc.rechnung.ui.components.actionButton
import de.chc.rechnung.ui.components.retain
import de.chc.rechnung.ui.rechnungApp
import de.chc.rechnung.ui.screens.CustomerPicker
import de.chc.rechnung.ui.components.DatePickerField
import de.chc.rechnung.ui.components.InfoNote
import de.chc.rechnung.zeiten.Project
import de.chc.rechnung.zeiten.TimeEntry
import de.chc.rechnung.zeiten.Zeiten
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.sign
import de.chc.rechnung.ui.components.Card
import de.chc.rechnung.ui.components.OutlinedCard
import de.chc.rechnung.ui.components.ExtendedFloatingActionButton

/** Navigation after a database call: back on the main thread (as in the offer screen). */
private suspend fun onMain(block: () -> Unit) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { block() }

private val dFmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")
private val dayFmt = DateTimeFormatter.ofPattern("EEEE, d. MMMM yyyy", Locale.GERMANY)

/**
 * Claas 19.12.2026: at the entry point of a save, say plainly that only a complete, saved record is stored – nothing
 * half (Kontor saves each step all-or-nothing).
 */
internal const val SAVE_HINT = "Hinweis: Gespeichert wird nur, was vollständig eingegeben und mit „Speichern“ bestätigt ist – nie etwas Halbes."

@Composable
private fun SaveHint() = Text(SAVE_HINT, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth())

/** Project and customer names are what a list is read for: up to this many lines before they end in „…“. */
private const val NAME_LINES = 3

/** Text in less weight: information from another module that is not recorded time (e.g. what was offered). */
@Composable
private fun Light(text: String, modifier: Modifier = Modifier) =
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)

/** Finished offers that are still relevant for work: open or accepted (not drafts, not rejected or expired). */
private fun Offer.isLive(today: LocalDate) = statusOn(today).let { it == OfferStatus.OFFEN || it == OfferStatus.ANGENOMMEN }

// =====================================================================================================================
// Overview
// =====================================================================================================================

/** Entry point of the module: running projects, offers without a project (less weight), closed projects. */
@OptIn(ExperimentalMaterial3Api::class)
/**
 * After Zeiten moved to its own app (S, Z #39 (a)): Kontor provides a notice here and its Zeiten screens turn
 * read-only – the mirror can be looked at, nothing is entered or invoiced in Kontor. Null in the Zeiten app and before the move.
 */
val LocalZeitenReadOnly = androidx.compose.runtime.compositionLocalOf<(@Composable () -> Unit)?> { null }

@Composable
fun ZeitenScreen(onBack: () -> Unit, onOpenProject: (Long) -> Unit, onNewProject: () -> Unit, onNewEntry: () -> Unit, onOpenOpenHours: () -> Unit = {}) {
    val app = rechnungApp()
    val readOnly = LocalZeitenReadOnly.current
    val scope = rememberCoroutineScope()
    val projects by app.database.projectDao().observeAll().collectAsState(initial = emptyList())
    val entries by app.database.timeEntryDao().observeAll().collectAsState(initial = emptyList())
    val customers by app.database.customerDao().observeAll().collectAsState(initial = emptyList())
    val offers by app.database.offerDao().observeAll().collectAsState(initial = emptyList())
    val orders by app.database.orderDao().observeAll().collectAsState(initial = emptyList())
    val today = LocalDate.now()
    // 738: ordered hours per running order (not cancelled, not delivered yet) – only orders with hour lines are listed.
    var ordered by remember { mutableStateOf<Map<Long, Double>>(emptyMap()) }
    LaunchedEffect(orders) {
        ordered = orders.filter { !it.isCancelled && it.geliefertAt == null }.associate { o ->
            o.id to app.database.orderDao().getWithLineItems(o.id)?.lineItems.orEmpty().filter { Zeiten.isHourUnit(it.unit) }.sumOf { it.quantity }
        }.filterValues { it > 0 }
    }
    // Offered hours per offer (hour lines of the offer), read from the offers module – never typed again here.
    var offered by remember { mutableStateOf<Map<Long, Double>>(emptyMap()) }
    LaunchedEffect(offers) {
        offered = offers.filter { !it.isDraft }.associate { o ->
            o.id to (app.database.offerDao().getWithLineItems(o.id)?.lineItems.orEmpty().filter { Zeiten.isHourUnit(it.unit) }.sumOf { it.quantity })
        }
    }
    var showClosed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { Zeiten.applyAllOrderCovers(app) }
    // „Projekt anlegen“ without an answer from Kontor (Zeiten app): the card says so instead of the app closing.
    var notCreated by remember { mutableStateOf<Pair<String, String?>?>(null) }
    fun createProject(card: String, create: suspend () -> Long) {
        notCreated = null
        scope.launch {
            try { val pid = create(); onMain { onOpenProject(pid) } }
            catch (e: Zeiten.Locked) { notCreated = card to e.message }
            catch (e: IllegalArgumentException) { notCreated = card to e.message }
        }
    }
    val byProject = entries.groupBy { it.projectId }
    val customerName = { id: Long? -> customers.firstOrNull { it.id == id }?.name }
    val running = projects.filter { !it.isClosed }
    val closed = projects.filter { it.isClosed }
    val linkedOffers = projects.mapNotNull { it.offerId }.toSet()
    val linkedOrders = projects.mapNotNull { it.orderId }.toSet()
    val ordersWithoutProject = orders.filter { it.id in ordered && it.id !in linkedOrders }
    val offersWithoutProject = offers.filter { it.isLive(today) && it.id !in linkedOffers }
        .sortedByDescending { it.offerDate }

    // On a phone „Neues Projekt“ would squeeze the title into two lines, so it sits below it there.
    val narrow = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 600
    Scaffold(
        topBar = {
            TopAppBar(
                // Brand: the module tile (Midnight, clock, Purple ticks) next to the name.
                title = { Row(verticalAlignment = Alignment.CenterVertically) { ZeitenTile(28.dp); Spacer(Modifier.width(10.dp)); Text("Zeiten & Projekte") } },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } },
                actions = { if (readOnly == null && !narrow) TextButton(onClick = onNewProject) { Text("Neues Projekt") } }
            )
        },
        floatingActionButton = {
            if (readOnly == null) ExtendedFloatingActionButton(onClick = onNewEntry, icon = { Icon(Icons.Filled.Add, contentDescription = "Zeit erfassen") }, text = { Text("Zeit erfassen") })
        }
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (narrow && readOnly == null) item(key = "new-project") {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { TextButton(onClick = onNewProject) { Text("Neues Projekt") } }
            }
            readOnly?.let { notice -> item { notice() } }
            if (projects.isEmpty()) item {
                InfoNote("Arbeitszeiten je Projekt oder Baustelle erfassen – für sich selbst oder für mehrere Personen auf einmal. " +
                    "Abrechenbare Stunden werden mit einem Tipp zum Rechnungsentwurf. Kunde, Adresse und Stundensätze kommen aus dem, " +
                    "was schon in der App steht; aus einem Angebot entsteht das Projekt ohne neues Eintippen.")
            }
            if (entries.isNotEmpty()) item {
                val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val week = entries.filter { !it.date.isBefore(monday) && !it.date.isAfter(today) }.sumOf { it.minutes }
                val t = Zeiten.totals(entries)
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text("Diese Woche", style = MaterialTheme.typography.bodySmall)
                            Text(Zeiten.hoursLabel(week), fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1f).clickable(enabled = t.billableOpenMinutes > 0, onClick = onOpenOpenHours)) {
                            Text("Noch nicht abgerechnet", style = MaterialTheme.typography.bodySmall)
                            Text(Zeiten.hoursLabel(t.billableOpenMinutes), fontWeight = FontWeight.Bold)
                            if (t.billableOpenNet > 0) Text(Amounts.euro(t.billableOpenNet) + " netto", style = MaterialTheme.typography.bodySmall)
                            if (t.billableOpenMinutes > 0) Text("Alle ansehen ›", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            if (running.isNotEmpty()) item { Text("Laufende Projekte", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            items(running, key = { "p" + it.id }) { p ->
                ProjectCard(p, customerName(p.customerId), byProject[p.id].orEmpty(), p.offerId?.let { id -> offers.firstOrNull { it.id == id } }, p.offerId?.let { offered[it] }, p.orderId?.let { id -> orders.firstOrNull { it.id == id } }, p.orderId?.let { ordered[it] }) { onOpenProject(p.id) }
            }
            if (offersWithoutProject.isNotEmpty()) {
                item {
                    Column(Modifier.padding(top = 8.dp)) {
                        Text("Angebote ohne Projekt", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Light("Abgegeben, noch keine Zeiten erfasst. Ein Tipp legt das Projekt mit Kunde und Adresse aus dem Angebot an.")
                    }
                }
                items(offersWithoutProject, key = { "o" + it.id }) { o ->
                    val name = "Angebot ${o.offerNumber} · ${customerName(o.customerId).orEmpty()}"
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        TextWithButton(name, Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Column {
                                Text(name, style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = NAME_LINES, overflow = TextOverflow.Ellipsis)
                                val h = offered[o.id] ?: 0.0
                                Light((if (h > 0) Zeiten.hoursLabel(h) + " angeboten · " else "") + o.statusOn(today).label +
                                    (if (o.acceptedAt == null) " · gültig bis ${o.validUntil.format(dFmt)}" else ""))
                            }
                            TextButton(onClick = { createProject("o${o.id}") { Zeiten.projectFromOffer(app, o.id) } }) { Text("Projekt anlegen") }
                        }
                        notCreated?.takeIf { it.first == "o${o.id}" }?.second?.let { NotCreated(it) }
                    }
                }
            }
            if (ordersWithoutProject.isNotEmpty()) {
                item {
                    Column(Modifier.padding(top = 8.dp)) {
                        Text("Aufträge ohne Projekt", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Light("Aufträge mit Stunden, zu denen noch keine Zeiten erfasst werden. Ein Tipp legt das Projekt mit Kunde und Adresse aus dem Auftrag an.")
                    }
                }
                items(ordersWithoutProject, key = { "a" + it.id }) { o ->
                    val name = "Auftrag vom ${o.orderDate.format(dFmt)} · ${customerName(o.customerId).orEmpty()}"
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        TextWithButton(name, Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Column {
                                Text(name, style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = NAME_LINES, overflow = TextOverflow.Ellipsis)
                                Light(Zeiten.hoursLabel(ordered[o.id] ?: 0.0) + " beauftragt" + (if (o.bestaetigtAt != null) " · bestätigt" else ""))
                            }
                            TextButton(onClick = { createProject("a${o.id}") { Zeiten.projectFromOrder(app, o.id) } }) { Text("Projekt anlegen") }
                        }
                        notCreated?.takeIf { it.first == "a${o.id}" }?.second?.let { NotCreated(it) }
                    }
                }
            }
            if (closed.isNotEmpty()) {
                item {
                    TextButton(onClick = { showClosed = !showClosed }) { Text((if (showClosed) "Abgeschlossene ausblenden" else "Abgeschlossene Projekte anzeigen") + " (${closed.size})") }
                }
                if (showClosed) items(closed, key = { "c" + it.id }) { p ->
                    ProjectCard(p, customerName(p.customerId), byProject[p.id].orEmpty(), p.offerId?.let { id -> offers.firstOrNull { it.id == id } }, p.offerId?.let { offered[it] }, p.orderId?.let { id -> orders.firstOrNull { it.id == id } }, p.orderId?.let { ordered[it] }) { onOpenProject(p.id) }
                }
            }
        }
    }
}

@Composable
private fun NotCreated(reason: String) =
    Text(reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp))

@Composable
private fun ProjectCard(p: Project, customer: String?, entries: List<TimeEntry>, offer: Offer?, offeredHours: Double?, order: Order? = null, plannedHours: Double? = null, onClick: () -> Unit) {
    val t = Zeiten.totals(entries)
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(p.name, fontWeight = FontWeight.Bold, maxLines = NAME_LINES, overflow = TextOverflow.Ellipsis)
            val where = listOfNotNull(customer ?: "ohne Kunde (intern)", p.siteLine.takeIf { p.siteAddressEnabled && it.isNotBlank() }).joinToString(" · ")
            Text(where, style = MaterialTheme.typography.bodySmall, maxLines = NAME_LINES, overflow = TextOverflow.Ellipsis)
            Text(
                if (entries.isEmpty()) "Noch keine Zeiten erfasst"
                else Zeiten.hoursLabel(t.minutes) + " erfasst" + (if (t.billableOpenMinutes > 0) " · ${Zeiten.hoursLabel(t.billableOpenMinutes)} nicht abgerechnet" else ""),
                style = MaterialTheme.typography.bodyMedium
            )
            if (offer != null) Light("Angebot ${offer.offerNumber ?: "(Entwurf)"}" + (offeredHours?.takeIf { it > 0 }?.let { ": ${Zeiten.hoursLabel(it)} angeboten" } ?: ""))
            // Recorded billable hours against what was offered or ordered (Purple bar, square ends).
            (plannedHours ?: offeredHours)?.takeIf { it > 0 }?.let { HoursBar(t.minutes - t.internalMinutes, it, Modifier.padding(top = 4.dp)) }
            if (order != null && !p.name.contains("Auftrag vom ${order.orderDate.format(dFmt)}")) Light("Auftrag vom ${order.orderDate.format(dFmt)}")
            if (p.isClosed) Light("Abgeschlossen am ${p.closedAt!!.format(dFmt)}")
        }
    }
}

// =====================================================================================================================
// Project
// =====================================================================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectScreen(
    id: Long, onBack: () -> Unit, onEdit: () -> Unit, onNewEntry: () -> Unit, onOpenEntry: (Long) -> Unit,
    onOpenInvoice: (Long) -> Unit, onOpenOffer: (Long) -> Unit, onOpenOrder: (Long) -> Unit = {},
) {
    val app = rechnungApp()
    val readOnly = LocalZeitenReadOnly.current
    val scope = rememberCoroutineScope()
    val project by app.database.projectDao().observe(id).collectAsState(initial = null)
    val entries by app.database.timeEntryDao().observeForProject(id).collectAsState(initial = emptyList())
    val invoices by app.database.invoiceDao().observeAll().collectAsState(initial = emptyList())
    var customer by remember { mutableStateOf<Customer?>(null) }
    var offer by remember { mutableStateOf<de.chc.rechnung.data.OfferWithLineItems?>(null) }
    var order by remember { mutableStateOf<OrderWithLineItems?>(null) }
    var billDialog by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    LaunchedEffect(id) { Zeiten.coverIfPossible(app, id)?.let { message = it } }
    LaunchedEffect(project?.customerId, project?.offerId, project?.orderId) {
        customer = project?.customerId?.let { app.database.customerDao().getById(it) }
        offer = project?.offerId?.let { app.database.offerDao().getWithLineItems(it) }
        order = project?.orderId?.let { Zeiten.loadOrder(app, it) }
    }
    val p = project
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(p?.name ?: "Projekt", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } },
            actions = { if (readOnly == null) IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = "Projekt bearbeiten") } }
        )
    }) { padding ->
        if (p == null) return@Scaffold
        val t = Zeiten.totals(entries)
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            readOnly?.invoke()
            // Who and where – read from the customer record, not stored twice.
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(customer?.name ?: "Ohne Kunde (interne Arbeit)", fontWeight = FontWeight.Bold)
                Text(
                    if (p.siteAddressEnabled && p.siteLine.isNotBlank()) "Baustelle / Objekt: ${p.siteLine}"
                    else customer?.let { c -> "Beim Kunden: " + listOf(c.streetLine, "${c.postalCode} ${c.city}".trim()).filter { it.isNotBlank() }.joinToString(", ") } ?: "",
                    style = MaterialTheme.typography.bodySmall
                )
                if (p.notes.isNotBlank()) Text(p.notes, style = MaterialTheme.typography.bodySmall)
                if (p.isClosed) Light("Abgeschlossen am ${p.closedAt!!.format(dFmt)}")
            }

            // The offer, with less weight: what was offered, next to what was recorded.
            offer?.let { o ->
                val lines = Zeiten.offeredHours(o.lineItems, entries)
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Laut Angebot ${o.offer.offerNumber ?: "(Entwurf)"} – angeboten, nicht erfasst",
                            style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (lines.isEmpty()) Light("Das Angebot enthält keine Positionen in Stunden.")
                        lines.forEach { l ->
                            Light("${l.description}: ${Zeiten.hoursLabel(l.offeredHours)} angeboten" + (l.recordedMinutes?.let { " · ${Zeiten.hoursLabel(it)} erfasst" } ?: ""))
                        }
                        if (lines.size > 1) {
                            Light("Zusammen: ${Zeiten.hoursLabel(lines.sumOf { it.offeredHours })} angeboten · ${Zeiten.hoursLabel(t.minutes - t.internalMinutes)} abrechenbar erfasst")
                        }
                        HoursBar(t.minutes - t.internalMinutes, lines.sumOf { it.offeredHours }, Modifier.padding(vertical = 4.dp))
                        TextButton(onClick = { onOpenOffer(o.offer.id) }, contentPadding = PaddingValues(0.dp)) { Text("Angebot öffnen") }
                    }
                }
            }

            // The order, with less weight – like the offer. An order bills its own lines through its draft invoice.
            order?.let { o -> OrderCard(o, entries, t, onOpenOrder) }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Erfasst: ${Zeiten.hoursLabel(t.minutes)}", fontWeight = FontWeight.Bold)
                    Text("Noch nicht abgerechnet: ${Zeiten.hoursLabel(t.billableOpenMinutes)}" + (if (t.billableOpenNet > 0) " · ${Amounts.euro(t.billableOpenNet)} netto" else ""))
                    if (t.billedMinutes > 0) Text("Abgerechnet: ${Zeiten.hoursLabel(t.billedMinutes)}", style = MaterialTheme.typography.bodySmall)
                    if (t.internalMinutes > 0) Text("Intern (nicht abrechenbar): ${Zeiten.hoursLabel(t.internalMinutes)}", style = MaterialTheme.typography.bodySmall)
                    if (t.billableOpenMinutes > 0 && readOnly == null) {
                        Button(onClick = { billDialog = true }, enabled = p.customerId != null, modifier = Modifier.actionButton()) { Text("Rechnung erstellen") }
                        if (p.customerId == null) Light("Für eine Rechnung dem Projekt zuerst einen Kunden zuordnen (Bearbeiten).")
                    }
                }
            }
            message?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            if (readOnly == null) OutlinedButton(onClick = onNewEntry, modifier = Modifier.actionButton()) { Icon(Icons.Filled.Add, contentDescription = null); Spacer(Modifier.width(6.dp)); Text("Zeit erfassen") }

            if (entries.isEmpty()) Light("Noch keine Zeiten erfasst.")
            entries.groupBy { it.date }.forEach { (date, list) ->
                Text(date.format(dayFmt) + " · " + Zeiten.hoursLabel(list.sumOf { it.minutes }), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                list.forEach { e -> EntryRow(e, invoices.firstOrNull { it.id == e.invoiceId }, byOrder = e.invoiceId != null && e.invoiceId == order?.order?.invoiceId) { if (readOnly == null) onOpenEntry(e.id) } }
            }

            if (readOnly == null) {
            HorizontalDivider()
            OutlinedButton(
                onClick = {
                    scope.launch {
                        // The Zeiten app without an answer from Kontor: say so instead of closing the app.
                        try { Zeiten.setClosed(app, p.id, if (p.isClosed) null else LocalDate.now()); message = null }
                        catch (e: Zeiten.Locked) { message = e.message }
                        catch (e: IllegalArgumentException) { message = e.message }
                    }
                },
                modifier = Modifier.actionButton()
            ) { Text(if (p.isClosed) "Projekt wieder öffnen" else "Projekt abschließen") }
            if (entries.none { it.isBilled }) {
                TextButton(onClick = { confirmDelete = true }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error), modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Delete, contentDescription = null); Spacer(Modifier.width(6.dp)); Text("Projekt löschen")
                }
            }
            }
        }
    }
    if (billDialog) InvoiceFromProjectDialog(id, onDismiss = { billDialog = false }, onCreated = onOpenInvoice, onError = { message = it })
    // Sweep 747 (ui-rules 5/6): deleting cannot be undone – the shared loud question, button names the action.
    if (confirmDelete) de.chc.rechnung.ui.components.LoudConfirmDialog(
        title = "Projekt löschen?",
        confirmLabel = "Projekt löschen",
        onConfirm = {
            confirmDelete = false
            scope.launch { try { Zeiten.deleteProject(app, id); onMain { onBack() } } catch (e: Zeiten.Locked) { message = e.message } }
        },
        onDismiss = { confirmDelete = false }
    ) {
        val what = when (entries.size) {
            0 -> "Das Projekt wird gelöscht. Es hat keine erfassten Zeiten."
            1 -> "Das Projekt und die eine erfasste Zeit werden gelöscht."
            else -> "Das Projekt und alle ${entries.size} erfassten Zeiten werden gelöscht."
        }
        Text("$what Kunde und Angebot bleiben unverändert.")
        de.chc.rechnung.ui.components.CannotBeUndone()
    }
}

@Composable
private fun OrderCard(o: OrderWithLineItems, entries: List<TimeEntry>, t: Zeiten.Totals, onOpenOrder: (Long) -> Unit) {
    val lines = Zeiten.orderedHours(o.lineItems, entries)
    val billedByOrder = Zeiten.orderBillsHours(o.order.invoiceId != null, o.lineItems)
    val covered = Zeiten.coveredByOrder(entries, o.order.invoiceId)
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Laut Auftrag vom ${o.order.orderDate.format(dFmt)} – beauftragt, nicht erfasst",
                style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (lines.isEmpty()) Light("Der Auftrag enthält keine Positionen in Stunden.")
            lines.forEach { l ->
                Light("${l.description}: ${Zeiten.hoursLabel(l.offeredHours)} beauftragt" + (l.recordedMinutes?.let { " · ${Zeiten.hoursLabel(it)} erfasst" } ?: ""))
            }
            if (lines.size > 1) Light("Zusammen: ${Zeiten.hoursLabel(lines.sumOf { it.offeredHours })} beauftragt · ${Zeiten.hoursLabel(t.minutes - t.internalMinutes)} abrechenbar erfasst")
            HoursBar(t.minutes - t.internalMinutes, lines.sumOf { it.offeredHours }, Modifier.padding(vertical = 4.dp))
            if (billedByOrder > 0) Text(
                "Die ${Zeiten.hoursLabel(billedByOrder)} laut Auftrag rechnet der Auftrag selbst ab. Erfasste Zeiten füllen sie zuerst auf " +
                    "(bisher ${Zeiten.hoursLabel(covered)}); hier abgerechnet wird nur, was darüber hinausgeht.",
                style = MaterialTheme.typography.bodySmall
            )
            else if (o.order.invoiceId == null && lines.isNotEmpty()) Light(
                "Sobald der Auftrag bestätigt ist, rechnet er seine Stunden selbst ab; hier wird dann nur abgerechnet, was darüber hinausgeht."
            )
            TextButton(onClick = { onOpenOrder(o.order.id) }, contentPadding = PaddingValues(0.dp)) { Text("Auftrag öffnen") }
        }
    }
}

@Composable
private fun EntryRow(e: TimeEntry, invoice: Invoice?, byOrder: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            val time = if (e.startMinute != null && e.endMinute != null)
                "${Zeiten.clock(e.startMinute)}–${Zeiten.clock(e.endMinute)}" + (if (e.breakMinutes > 0) " (${e.breakMinutes} Min. Pause)" else "") + " · " else ""
            Text(time + listOf(e.worker, e.activity).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "Arbeitszeit" }, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (e.description.isNotBlank()) Text(e.description, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val status = when {
                !e.billable -> "intern, wird nicht abgerechnet"
                byOrder -> "laut Auftrag – steht auf dessen Rechnung" + (invoice?.invoiceNumber?.let { " $it" } ?: " (Entwurf)")
                invoice != null && invoice.invoiceNumber != null -> "abgerechnet · Rechnung ${invoice.invoiceNumber}"
                invoice != null -> "im Rechnungsentwurf"
                else -> null
            }
            status?.let { Light(it) }
        }
        Text(Zeiten.hoursLabel(e.minutes), fontWeight = FontWeight.Bold)
    }
}

// =====================================================================================================================
// Project editor
// =====================================================================================================================

/** New project ([id] 0) or edit one. Customer, offer and address come from the records that already exist. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectEditorScreen(id: Long, onDone: (Long?) -> Unit, onNewCustomer: () -> Unit) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    val customers by app.database.customerDao().observeAll().collectAsState(initial = emptyList())
    val offers by app.database.offerDao().observeAll().collectAsState(initial = emptyList())
    val orders by app.database.orderDao().observeAll().collectAsState(initial = emptyList())
    var loaded by retain(id = "ZeitenScreens.ProjectEditorScreen.loaded") { mutableStateOf(false) }
    var existing by retain(id = "ZeitenScreens.ProjectEditorScreen.existing") { mutableStateOf<Project?>(null) }
    var name by retain(id = "ZeitenScreens.ProjectEditorScreen.name") { mutableStateOf("") }
    var customerId by retain(id = "ZeitenScreens.ProjectEditorScreen.customerId") { mutableStateOf<Long?>(null) }
    var offerId by retain(id = "ZeitenScreens.ProjectEditorScreen.offerId") { mutableStateOf<Long?>(null) }
    var orderId by retain(id = "ZeitenScreens.ProjectEditorScreen.orderId") { mutableStateOf<Long?>(null) }
    var siteEnabled by retain(id = "ZeitenScreens.ProjectEditorScreen.siteEnabled") { mutableStateOf(false) }
    var street by retain(id = "ZeitenScreens.ProjectEditorScreen.street") { mutableStateOf("") }
    var houseNumber by retain(id = "ZeitenScreens.ProjectEditorScreen.houseNumber") { mutableStateOf("") }
    var postalCode by retain(id = "ZeitenScreens.ProjectEditorScreen.postalCode") { mutableStateOf("") }
    var city by retain(id = "ZeitenScreens.ProjectEditorScreen.city") { mutableStateOf("") }
    var notes by retain(id = "ZeitenScreens.ProjectEditorScreen.notes") { mutableStateOf("") }
    var message by retain(id = "ZeitenScreens.ProjectEditorScreen.message") { mutableStateOf<String?>(null) }
    var messageDeleted by retain(id = "ZeitenScreens.ProjectEditorScreen.messageDeleted") { mutableStateOf<String?>(null) }
    val done = retain(id = "ZeitenScreens.ProjectEditorScreen.done") { booleanArrayOf(false) }
    // Rule 3 (744): unfinished input is kept; after saving it is no longer needed.
    // 773: only what differs from what the form started with is saved (see FormChanges.kt).
    val changes = de.chc.rechnung.ui.components.rememberFormChanges("ZeitenScreens.ProjectEditorScreen")
    fun entered() = (existing ?: Project(name = "")).copy(
        name = name, customerId = customerId, offerId = offerId, orderId = orderId, siteAddressEnabled = siteEnabled,
        siteStreet = street.trim(), siteHouseNumber = houseNumber.trim(), sitePostalCode = postalCode.trim(), siteCity = city.trim(), notes = notes.trim())
    lateinit var saveAgain: () -> Unit
    val formSave = de.chc.rechnung.ui.components.rememberOneSave<Long>("ZeitenScreens.ProjectEditorScreen", onSaved = { if (id == 0L) projectJustMade = it; onDone(it) },
        // Kontor's own refusal reaches the Zeiten app as a plain text.
        onError = { e -> if (e is de.chc.rechnung.ui.components.NeedsAnswer) changes.ask(e) { saveAgain() } else refusal(e).let { if (e is Zeiten.Deleted || it == Zeiten.PROJECT_DELETED) { messageDeleted = it; message = null } else message = it } }, onBack = { onDone(null) })
    // 770: an existing record that can't be read must not open as an empty form – saving would create a second one.
    var missing by remember { mutableStateOf(false) }
    val retries by de.chc.verbund.KontorConnection.retries.collectAsState()
    LaunchedEffect(id, retries) {
        if (done[0]) return@LaunchedEffect
        val stored = if (id != 0L) app.database.projectDao().getById(id) else null
        missing = id != 0L && stored == null
        if (missing) return@LaunchedEffect
        stored?.let { p ->
            existing = p; name = p.name; customerId = p.customerId; offerId = p.offerId; orderId = p.orderId; siteEnabled = p.siteAddressEnabled
            street = p.siteStreet; houseNumber = p.siteHouseNumber; postalCode = p.sitePostalCode; city = p.siteCity; notes = p.notes
            changes.begin(ProjectParts.all().valuesOf(p), ProjectParts.all().valuesOf(entered()))
        }
        loaded = true; done[0] = true
    }
    // Input kept from before a restore of Kontor comes without its record numbers: a stored project keeps Kontor's.
    val kept = de.chc.rechnung.ui.components.LocalDraftStore.current
    LaunchedEffect(kept, retries) {
        if (id != 0L && kept?.linksDropped == true) app.database.projectDao().getById(id)?.let { p ->
            customerId = p.customerId; offerId = p.offerId; orderId = p.orderId; kept.linksTaken()
        }
    }
    de.chc.rechnung.ui.components.DraftBaseline(loaded)
    val today = LocalDate.now()
    val customerOrders = orders.filter { it.customerId == customerId && (!it.isCancelled || it.id == orderId) }
    val customerOffers = offers.filter { it.customerId == customerId && !it.isDraft && (it.isLive(today) || it.id == offerId) }

    LaunchedEffect(loaded) { if (loaded) existing?.let { changes.beginIfUnknown(ProjectParts.all().valuesOf(it)) } }
    saveAgain = { formSave.start { Zeiten.saveProject(app, entered(), opened = existing, edit = de.chc.rechnung.ui.components.FormEntry(changes.start, changes.answers)) } }
    changes.Question()
    messageDeleted?.let { de.chc.rechnung.ui.components.NotSavedDialog(it) { messageDeleted = null } }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(if (id == 0L) "Neues Projekt" else "Projekt bearbeiten") },
            navigationIcon = { IconButton(onClick = { formSave.leave(); onDone(null) }) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } },
        )
    }) { padding ->
        if (missing) {
            InfoNote("Dieses Projekt gibt es nicht mehr – oder Kontor hat gerade nicht geantwortet. Bitte gehen Sie zurück und versuchen Sie es noch einmal.", Modifier.padding(padding).padding(16.dp))
            return@Scaffold
        }
        if (!loaded) return@Scaffold
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CustomerPicker(customers = customers, selectedId = customerId, enabled = true, onCreateNew = onNewCustomer) { cid ->
                if (cid != customerId) { offerId = null; orderId = null }
                customerId = cid
                if (name.isBlank()) name = customers.firstOrNull { it.id == cid }?.name.orEmpty()
            }
            Light("Optional – ohne Kunde ist es ein internes Projekt (z. B. Werkstatt), das nicht abgerechnet wird.")
            if (customerId != null) {
                SelectField(
                    label = "Zu Angebot (optional)",
                    options = listOf<Offer?>(null) + customerOffers,
                    selected = customerOffers.firstOrNull { it.id == offerId },
                    optionLabel = { o -> o?.let { "Angebot ${it.offerNumber} · ${it.offerDate.format(dFmt)}" } ?: "Kein Angebot" },
                    optionDescription = { o -> o?.statusOn(today)?.label },
                    onSelect = { o ->
                        offerId = o?.id
                        // Take over what the offer already holds, without overwriting what was typed here.
                        if (o != null) {
                            if (name.isBlank() || name == customers.firstOrNull { it.id == customerId }?.name)
                                name = Zeiten.projectNameFromOffer(o.offerNumber, customers.firstOrNull { it.id == customerId }?.name)
                            if (!siteEnabled && o.deliveryAddressEnabled) {
                                siteEnabled = true; street = o.deliveryStreet; houseNumber = o.deliveryHouseNumber; postalCode = o.deliveryPostalCode; city = o.deliveryCity
                            }
                        }
                    },
                    placeholder = "Kein Angebot",
                    emptyText = "Keine offenen oder angenommenen Angebote für diesen Kunden",
                    modifier = Modifier.fillMaxWidth()
                )
                SelectField(
                    label = "Zu Auftrag (optional)",
                    options = listOf<Order?>(null) + customerOrders,
                    selected = customerOrders.firstOrNull { it.id == orderId },
                    optionLabel = { o -> o?.let { "Auftrag vom ${it.orderDate.format(dFmt)}" } ?: "Kein Auftrag" },
                    optionDescription = { o -> o?.let { if (it.bestaetigtAt != null) "bestätigt" else "noch nicht bestätigt" } },
                    onSelect = { o ->
                        orderId = o?.id
                        if (o != null) {
                            if (name.isBlank() || name == customers.firstOrNull { it.id == customerId }?.name)
                                name = Zeiten.projectNameFromOrder(o.orderDate, customers.firstOrNull { it.id == customerId }?.name)
                            if (!siteEnabled && o.deliveryAddressEnabled) {
                                siteEnabled = true; street = o.deliveryStreet; houseNumber = o.deliveryHouseNumber; postalCode = o.deliveryPostalCode; city = o.deliveryCity
                            }
                        }
                    },
                    placeholder = "Kein Auftrag",
                    emptyText = "Keine Aufträge für diesen Kunden",
                    modifier = Modifier.fillMaxWidth()
                )
            }
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name des Projekts *") }, modifier = Modifier.fillMaxWidth(),
                supportingText = { Text("z. B. „Badsanierung Lindenweg 8“ oder „Gartenpflege 2027“") })
            // TalkBack: one stop with label and state (the whole row toggles).
            Row(Modifier.toggleable(siteEnabled, role = androidx.compose.ui.semantics.Role.Switch, onValueChange = { siteEnabled = it }),
                verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = siteEnabled, onCheckedChange = null)
                Spacer(Modifier.width(8.dp))
                Text("Eigene Adresse (Baustelle / Objekt)")
            }
            if (!siteEnabled) Light("Gearbeitet wird an der Adresse des Kunden.")
            if (siteEnabled) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = street, onValueChange = { street = it }, label = { Text("Straße") }, modifier = Modifier.weight(3f))
                    OutlinedTextField(value = houseNumber, onValueChange = { houseNumber = it }, label = { Text("Nr.") }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = postalCode, onValueChange = { postalCode = it }, label = { Text("PLZ") }, modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("Ort") }, modifier = Modifier.weight(2f))
                }
                Light("Kommt auf die Rechnung als Lieferadresse / Ort der Leistung.")
            }
            OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notiz (intern)") }, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 5)
            message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            SaveHint()
            Button(
                onClick = saveAgain,
                enabled = name.isNotBlank() && !formSave.running,
                modifier = Modifier.actionButton()
            ) { Text("Speichern") }
        }
    }
}

// =====================================================================================================================
// Time entry
// =====================================================================================================================

/** What a refused save says on the page; anything else is a fault of the app and must not be hidden. */
private fun refusal(e: Exception): String? = if (e is Zeiten.Locked || e is IllegalArgumentException) e.message else throw e

/** "Ohne Artikel" or a catalogue item priced per hour. */
private data class RateChoice(val product: Product?)

/**
 * Input fields side by side in equal parts, or one per line where the longest word of [texts] (labels, a typical value)
 * would not fit into its part (large text on a phone). Only text size and width decide, never the typed input, so no field
 * moves while typing. Give the fields `Modifier.fillMaxWidth()`.
 */
@Composable
private fun FieldsInLine(vararg texts: String, content: @Composable () -> Unit) {
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val style = MaterialTheme.typography.bodyLarge // an empty field shows its label in this size
    androidx.compose.ui.layout.Layout(content, Modifier.fillMaxWidth()) { fields, constraints ->
        val gap = 8.dp.roundToPx()
        val space = constraints.maxWidth - gap * (fields.size - 1)
        val stacked = fields.size > 1 && space / fields.size < narrowestField(texts, measurer, style)
        // Side by side, odd pixels go to the first fields, as in a Row with equal weights.
        val part = (space.toFloat() / fields.size).roundToInt()
        var rest = space - part * fields.size
        val placed = fields.map { field ->
            val extra = rest.sign
            rest -= extra
            val width = if (stacked) constraints.maxWidth else part + extra
            field.measure(constraints.copy(minWidth = width, maxWidth = width, minHeight = 0))
        }
        val height = if (stacked) placed.sumOf { it.height } + gap * (placed.size - 1) else placed.maxOf { it.height }
        layout(constraints.maxWidth, height) {
            var at = 0
            placed.forEach { p ->
                if (stacked) { p.placeRelative(0, at); at += p.height + gap } else { p.placeRelative(at, 0); at += p.width + gap }
            }
        }
    }
}

/** An input field with its button beside it, or the button below on the right where the longest word of [label] would not fit. */
@Composable
private fun FieldWithButton(label: String, content: @Composable () -> Unit) {
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val style = MaterialTheme.typography.bodyLarge
    BesideOrBelow(Modifier, 8.dp, { beside, _ -> beside >= narrowestField(arrayOf(label), measurer, style) }, content)
}

/**
 * A text that starts with [name] (bodyMedium) and its button beside it. The button goes below on the right where the text would keep less
 * than half of the width (large text on a phone) or the name would not fit into its [NAME_LINES] lines.
 */
@Composable
private fun TextWithButton(name: String, modifier: Modifier, content: @Composable () -> Unit) {
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val style = MaterialTheme.typography.bodyMedium
    BesideOrBelow(modifier, 0.dp, { beside, all ->
        beside * 2 >= all && !measurer.measure(name, style, maxLines = NAME_LINES, constraints = androidx.compose.ui.unit.Constraints(maxWidth = beside), density = this).hasVisualOverflow
    }, content)
}

/** The first of two children beside the second (a button) if [fits] accepts the width left for it (of the whole width), otherwise above it. */
@Composable
private fun BesideOrBelow(modifier: Modifier, space: Dp, fits: androidx.compose.ui.unit.Density.(Int, Int) -> Boolean, content: @Composable () -> Unit) {
    androidx.compose.ui.layout.Layout(content, modifier.fillMaxWidth()) { (first, button), constraints ->
        val gap = space.roundToPx()
        val b = button.measure(constraints.copy(minWidth = 0, minHeight = 0))
        val beside = constraints.maxWidth - gap - b.width
        val stacked = !fits(beside, constraints.maxWidth)
        val width = if (stacked) constraints.maxWidth else beside
        val f = first.measure(constraints.copy(minWidth = width, maxWidth = width, minHeight = 0))
        val height = if (stacked) f.height + gap + b.height else maxOf(f.height, b.height)
        layout(constraints.maxWidth, height) {
            f.placeRelative(0, if (stacked) 0 else Alignment.CenterVertically.align(f.height, height))
            b.placeRelative(constraints.maxWidth - b.width, if (stacked) f.height + gap else Alignment.CenterVertically.align(b.height, height))
        }
    }
}

/** Width of a field that holds the longest word of [texts] in one piece: the word and 16 dp inside the field on each side. */
private fun androidx.compose.ui.unit.Density.narrowestField(texts: Array<out String>, measurer: androidx.compose.ui.text.TextMeasurer, style: androidx.compose.ui.text.TextStyle): Int =
    texts.flatMap { it.split(' ') }.maxOf { measurer.measure(it, style, softWrap = false, density = this).size.width } + 32.dp.roundToPx()

/** The project that was made last, for the time entry form that asked for it („+ Neues Projekt“). */
private var projectJustMade: Long? = null

/**
 * Record ([id] 0) or edit one block of time. A new entry starts with what was used last (project, person, activity,
 * rate), so a typical day is: check the date, type the times, save. Several people at once = one entry each.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimeEntryEditorScreen(id: Long, projectId: Long, onDone: () -> Unit, onNewProject: () -> Unit) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    val projects by app.database.projectDao().observeAll().collectAsState(initial = emptyList())
    var loaded by retain(id = "ZeitenScreens.TimeEntryEditorScreen.loaded") { mutableStateOf(false) }
    var existing by retain(id = "ZeitenScreens.TimeEntryEditorScreen.existing") { mutableStateOf<TimeEntry?>(null) }
    var project by retain(id = "ZeitenScreens.TimeEntryEditorScreen.project") { mutableStateOf<Long?>(projectId.takeIf { it != 0L }) }
    // When [project] was made: after a restore of Kontor its number can belong to another project.
    var projectCreated by retain(id = "ZeitenScreens.TimeEntryEditorScreen.projectCreated") { mutableStateOf<Long?>(null) }
    var date by retain(id = "ZeitenScreens.TimeEntryEditorScreen.date") { mutableStateOf(LocalDate.now()) }
    var byDuration by retain(id = "ZeitenScreens.TimeEntryEditorScreen.byDuration") { mutableStateOf(false) }
    var fromText by retain(id = "ZeitenScreens.TimeEntryEditorScreen.fromText") { mutableStateOf("") }
    var toText by retain(id = "ZeitenScreens.TimeEntryEditorScreen.toText") { mutableStateOf("") }
    var breakText by retain(id = "ZeitenScreens.TimeEntryEditorScreen.breakText") { mutableStateOf("") }
    var durationText by retain(id = "ZeitenScreens.TimeEntryEditorScreen.durationText") { mutableStateOf("") }
    var workers by retain(id = "ZeitenScreens.TimeEntryEditorScreen.workers") { mutableStateOf<List<String>>(emptyList()) }
    var newWorker by retain(id = "ZeitenScreens.TimeEntryEditorScreen.newWorker") { mutableStateOf("") }
    // Lists read from the database: kept in memory only (not part of the user's input), reloaded on every open.
    var recent by retain { mutableStateOf<List<String>>(emptyList()) }
    var products by retain { mutableStateOf<List<Product>>(emptyList()) }
    var productId by retain(id = "ZeitenScreens.TimeEntryEditorScreen.productId") { mutableStateOf<Long?>(null) }
    var activity by retain(id = "ZeitenScreens.TimeEntryEditorScreen.activity") { mutableStateOf("") }
    var rateText by retain(id = "ZeitenScreens.TimeEntryEditorScreen.rateText") { mutableStateOf("") }
    var taxRate by retain(id = "ZeitenScreens.TimeEntryEditorScreen.taxRate") { mutableStateOf(TaxRateType.STANDARD) }
    var billable by retain(id = "ZeitenScreens.TimeEntryEditorScreen.billable") { mutableStateOf(true) }
    var description by retain(id = "ZeitenScreens.TimeEntryEditorScreen.description") { mutableStateOf("") }
    var message by retain(id = "ZeitenScreens.TimeEntryEditorScreen.message") { mutableStateOf<String?>(null) }
    var confirmDelete by retain(id = "ZeitenScreens.TimeEntryEditorScreen.confirmDelete") { mutableStateOf(false) }
    var kleinunternehmer by retain(id = "ZeitenScreens.TimeEntryEditorScreen.kleinunternehmer") { mutableStateOf(false) }
    val done = retain(id = "ZeitenScreens.TimeEntryEditorScreen.done") { booleanArrayOf(false) }
    val discardUnfinished = de.chc.rechnung.ui.components.rememberDraftDiscard()
    val changes = de.chc.rechnung.ui.components.rememberFormChanges("ZeitenScreens.TimeEntryEditorScreen")
    lateinit var saveAgain: () -> Unit
    val formSave = de.chc.rechnung.ui.components.rememberOneSave<Long>("ZeitenScreens.TimeEntryEditorScreen", onSaved = { onDone() },
        onError = { if (it is de.chc.rechnung.ui.components.NeedsAnswer) changes.ask(it) { saveAgain() } else message = refusal(it) }, onBack = onDone)
    fun typedMinutes(): Int? {
        if (byDuration) return Zeiten.parseDuration(durationText)
        return Zeiten.workedMinutes(Zeiten.parseClock(fromText) ?: return null, Zeiten.parseClock(toText) ?: return null, breakText.trim().ifEmpty { "0" }.toIntOrNull() ?: return null)
    }
    /** What the form holds, as it is stored; null without project or time. */
    fun entered(): TimeEntry? {
        val p = project ?: return null
        val worked = typedMinutes() ?: return null
        return (existing ?: TimeEntry(projectId = p, date = date, minutes = 0)).copy(
            projectId = p, date = date,
            startMinute = if (byDuration) null else Zeiten.parseClock(fromText), endMinute = if (byDuration) null else Zeiten.parseClock(toText),
            breakMinutes = if (byDuration) 0 else (breakText.trim().ifEmpty { "0" }.toIntOrNull() ?: 0), minutes = worked,
            productId = productId, activity = activity.trim(), hourlyRateNet = if (billable) Amounts.parse(rateText) ?: 0.0 else 0.0,
            taxRateType = taxRate, billable = billable, description = description.trim())
    }

    fun showTime(e: TimeEntry) {
        byDuration = e.startMinute == null
        fromText = e.startMinute?.let { Zeiten.clock(it) }.orEmpty(); toText = e.endMinute?.let { Zeiten.clock(it) }.orEmpty()
        breakText = if (e.breakMinutes > 0) e.breakMinutes.toString() else ""
        durationText = if (e.startMinute == null) Zeiten.clock(e.minutes) else ""
    }
    // 770: an existing record that can't be read must not open as an empty form – saving would create a second one.
    var missing by remember { mutableStateOf(false) }
    val retries by de.chc.verbund.KontorConnection.retries.collectAsState()
    LaunchedEffect(id, retries) {
        kleinunternehmer = app.settingsRepository.settingsFlow.first().isKleinunternehmer
        products = Zeiten.rateProducts(app)
        recent = app.database.timeEntryDao().recentWorkers()
        // Restored unfinished input (rule 3) already holds what the user typed: do not load over it.
        if (done[0]) {
            // Only that the hours of a new entry never land on another project than the one that was chosen. No answer: asked again later.
            val chosen = project; val created = projectCreated
            if (id == 0L && chosen != null && created != null) runCatching { kotlinx.coroutines.withContext(de.chc.verbund.StrictReads) { app.database.projectDao().getById(chosen)?.createdAt } }
                .onSuccess { if (it != created && project == chosen) { project = null; projectCreated = null } }
            return@LaunchedEffect
        }
        val e = if (id != 0L) app.database.timeEntryDao().getById(id) else null
        missing = id != 0L && e == null
        if (missing) return@LaunchedEffect
        // A new entry starts from the last one (same project if given): person, activity, rate, billable.
        val template = e ?: Zeiten.lastEntry(app, project)
        if (e != null) {
            existing = e; project = e.projectId; date = e.date
            showTime(e)
            description = e.description
        } else if (project == null) {
            project = template?.projectId?.takeIf { pid -> app.database.projectDao().getById(pid)?.isClosed == false }
        }
        template?.let { t -> workers = listOf(t.worker).filter { it.isNotBlank() } }
        // Activity and rate: the entry itself, or for a new one the last billable entry (a new entry starts billable).
        (e ?: Zeiten.lastEntry(app, project, billableOnly = true))?.let { t ->
            productId = t.productId?.takeIf { pid -> products.any { it.id == pid } }
            activity = t.activity; rateText = if (t.hourlyRateNet > 0) "%.2f".format(Locale.GERMANY, t.hourlyRateNet) else ""
            taxRate = t.taxRateType; billable = e?.billable ?: true
        }
        projectCreated = project?.let { app.database.projectDao().getById(it)?.createdAt }
        // 773: only what differs from what the form started with is saved (see FormChanges.kt).
        if (e != null) changes.begin(EntryParts.all().valuesOf(e), entered()?.let { EntryParts.all().valuesOf(it) }.orEmpty())
        loaded = true; done[0] = true
    }
    // Input kept from before a restore of Kontor comes without its record numbers: a stored entry keeps Kontor's.
    val kept = de.chc.rechnung.ui.components.LocalDraftStore.current
    LaunchedEffect(kept, retries) {
        if (id != 0L && kept?.linksDropped == true) app.database.timeEntryDao().getById(id)?.let { e ->
            project = e.projectId; productId = e.productId
            projectCreated = app.database.projectDao().getById(e.projectId)?.createdAt
            kept.linksTaken()
        }
    }
    de.chc.rechnung.ui.components.DraftBaseline(loaded)

    // A project made with "+ Neues Projekt" from this form is selected on return, so it is not picked a second time. No other one:
    // not a project that only shows up in the list, or the hours could be billed to the wrong customer.
    var pendingProject by retain(id = "ZeitenScreens.TimeEntryEditorScreen.pendingProject") { mutableStateOf(false) }
    LaunchedEffect(loaded) {
        if (!loaded || !pendingProject) return@LaunchedEffect
        pendingProject = false
        if (project == null) projectJustMade?.let { project = it; projectCreated = app.database.projectDao().getById(it)?.createdAt }
        projectJustMade = null
    }
    // Read from the order, not entered: kept in memory only, or looking at such an entry would count as a change.
    var editableCovered by retain { mutableStateOf(false) }
    LaunchedEffect(existing) { editableCovered = existing?.let { Zeiten.coveredByOrderDraft(app, it) } ?: false }
    val locked = existing?.isBilled == true && !editableCovered
    val start = Zeiten.parseClock(fromText)
    val end = Zeiten.parseClock(toText)
    val minutes = typedMinutes()
    val rate = Amounts.parse(rateText) ?: 0.0
    val canSave = loaded && !locked && project != null && minutes != null && (!billable || rate > 0)
    LaunchedEffect(loaded) { if (loaded) existing?.let { changes.beginIfUnknown(EntryParts.all().valuesOf(it)) } }
    saveAgain = {
        formSave.start {
            try {
                entered()?.let { e ->
                    Zeiten.saveEntries(app, e, workers + listOfNotNull(newWorker.trim().takeIf { it.isNotEmpty() && workers.isEmpty() }), opened = existing,
                        edit = de.chc.rechnung.ui.components.FormEntry(changes.start, changes.answers), projectMade = projectCreated).first()
                }
            } catch (e: Zeiten.TimeChanged) {
                onMain { existing = e.stored; showTime(e.stored); changes.seen(EntryParts.TIME, EntryParts.all().first { it.key == EntryParts.TIME }.value(e.stored)) }
                throw e
            }
        }
    }
    changes.Question()

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(if (id == 0L) "Zeit erfassen" else "Zeiteintrag") },
            navigationIcon = { IconButton(onClick = { formSave.leave(); onDone() }) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } },
            actions = { if (id != 0L && !locked) IconButton(onClick = { confirmDelete = true }, enabled = !formSave.running) { Icon(Icons.Filled.Delete, contentDescription = "Eintrag löschen") } },
        )
    }) { padding ->
        if (missing) {
            InfoNote("Diesen Zeiteintrag gibt es nicht mehr – oder Kontor hat gerade nicht geantwortet. Bitte gehen Sie zurück und versuchen Sie es noch einmal.", Modifier.padding(padding).padding(16.dp))
            return@Scaffold
        }
        if (!loaded) return@Scaffold
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (editableCovered) Light("Diese Zeit zählt zu den Stunden laut Auftrag (auf dessen Rechnungsentwurf). Änderungen werden neu verrechnet.")
            if (locked) InfoNote("Dieser Eintrag ist schon abgerechnet und kann nicht mehr geändert werden. Wird der Rechnungsentwurf gelöscht, ist er wieder frei.")
            val selectable = projects.filter { !it.isClosed || it.id == project }
            SelectField(
                label = "Projekt *",
                options = selectable,
                selected = projects.firstOrNull { it.id == project },
                optionLabel = { it.name },
                onSelect = { project = it.id; projectCreated = it.createdAt },
                enabled = !locked,
                action = SelectAction("+ Neues Projekt") { projectJustMade = null; pendingProject = true; onNewProject() },
                emptyText = "Noch kein Projekt angelegt",
                placeholder = "Projekt auswählen",
                modifier = Modifier.fillMaxWidth()
            )
            DatePickerField("Datum", date, enabled = !locked, modifier = Modifier.fillMaxWidth()) { date = it }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !byDuration, onClick = { byDuration = false }, label = { Text("Von – Bis") }, enabled = !locked)
                FilterChip(selected = byDuration, onClick = { byDuration = true }, label = { Text("Nur Dauer") }, enabled = !locked)
            }
            if (!byDuration) {
                FieldsInLine("Von", "Bis", "Pause Min.", "00:00") {
                    OutlinedTextField(value = fromText, onValueChange = { fromText = it }, label = { Text("Von") }, placeholder = { Text("7:30") }, enabled = !locked,
                        isError = fromText.isNotBlank() && start == null, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text))
                    OutlinedTextField(value = toText, onValueChange = { toText = it }, label = { Text("Bis") }, placeholder = { Text("16:00") }, enabled = !locked,
                        isError = toText.isNotBlank() && end == null, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text))
                    OutlinedTextField(value = breakText, onValueChange = { breakText = it.filter { c -> c.isDigit() } }, label = { Text("Pause Min.") }, enabled = !locked,
                        modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
            } else {
                OutlinedTextField(value = durationText, onValueChange = { durationText = it }, label = { Text("Dauer") }, placeholder = { Text("2,5 oder 2:30") }, enabled = !locked,
                    isError = durationText.isNotBlank() && minutes == null, modifier = Modifier.fillMaxWidth())
            }
            Text(
                when {
                    minutes != null -> "Arbeitszeit: ${Zeiten.clock(minutes)} Std. (${Zeiten.hoursLabel(minutes)})"
                    !byDuration && start != null && end != null -> "Bitte prüfen: „Bis“ muss nach „Von“ liegen und die Pause kürzer sein."
                    else -> "Arbeitszeit: –"
                },
                fontWeight = FontWeight.Bold
            )

            // Who – one entry per person when several are chosen (foreman entering for the crew).
            Text(if (existing == null) "Wer? (mehrere möglich)" else "Wer?", style = MaterialTheme.typography.titleSmall)
            val shown = (workers + recent).distinct()
            if (shown.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                shown.forEach { w ->
                    FilterChip(selected = w in workers, enabled = !locked, onClick = {
                        workers = when {
                            w in workers -> workers - w
                            existing != null -> listOf(w)
                            else -> workers + w
                        }
                    }, label = { Text(w) })
                }
            }
            if (!locked) FieldWithButton("Name hinzufügen") {
                OutlinedTextField(value = newWorker, onValueChange = { newWorker = it }, label = { Text("Name hinzufügen") }, modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = {
                    val n = newWorker.trim()
                    if (n.isNotEmpty()) { workers = if (existing != null) listOf(n) else (workers + n).distinct(); newWorker = "" }
                }, enabled = newWorker.isNotBlank()) { Text("Hinzufügen") }
            }
            if (existing == null && workers.size > 1) Light("Es werden ${workers.size} Einträge mit derselben Zeit gespeichert – einer je Person.")

            // What and at which rate – from „Artikel & Leistungen“ (items priced per Stunde), so the rate is typed once.
            Row(Modifier.toggleable(billable, enabled = !locked, role = androidx.compose.ui.semantics.Role.Switch, onValueChange = { billable = it }),
                verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = billable, onCheckedChange = null, enabled = !locked)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("Abrechenbar")
                    Light(if (billable) "Kommt beim Abrechnen auf die Rechnung." else "Interne Zeit – wird erfasst, aber nie abgerechnet.")
                }
            }
            val choices = listOf(RateChoice(null)) + products.map { RateChoice(it) }
            SelectField(
                label = "Tätigkeit / Stundensatz",
                options = choices,
                selected = choices.firstOrNull { it.product?.id == productId },
                optionLabel = { c -> c.product?.let { "${it.name} · ${Amounts.euro(it.defaultUnitPriceNet)}/Std." } ?: "Ohne Artikel – selbst eintragen" },
                onSelect = { c ->
                    productId = c.product?.id
                    c.product?.let { p -> activity = p.name; rateText = "%.2f".format(Locale.GERMANY, p.defaultUnitPriceNet); taxRate = p.defaultTaxRate }
                },
                enabled = !locked,
                supportingText = if (products.isEmpty()) "Tipp: Stundensätze einmal unter „Artikel & Leistungen“ mit der Einheit „Stunde“ anlegen – dann sind sie hier wählbar." else null,
                modifier = Modifier.fillMaxWidth()
            )
            if (productId == null) OutlinedTextField(value = activity, onValueChange = { activity = it }, label = { Text("Tätigkeit") }, placeholder = { Text("z. B. Geselle, Beratung") },
                enabled = !locked, modifier = Modifier.fillMaxWidth())
            if (billable) FieldsInLine("Stundensatz netto *", "MwSt.") {
                OutlinedTextField(value = rateText, onValueChange = { rateText = it }, label = { Text("Stundensatz netto *") }, suffix = { Text("€") }, enabled = !locked,
                    isError = rateText.isNotBlank() && rate <= 0, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                if (!kleinunternehmer) SelectField(label = "MwSt.", options = Zeiten.RATES, selected = taxRate, optionLabel = { "${(it.rate * 100).toInt()} %" },
                    onSelect = { taxRate = it }, enabled = !locked, modifier = Modifier.fillMaxWidth())
            }
            if (billable && productId != null) Light("Satz aus „Artikel & Leistungen“. Eine Änderung hier gilt nur für diesen Eintrag.")
            OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Was wurde gemacht? (optional)") }, enabled = !locked,
                modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 4)
            message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (!locked) SaveHint()
            if (!locked) Button(
                onClick = saveAgain,
                enabled = canSave && !formSave.running,
                modifier = Modifier.actionButton()
            ) { Text(if (existing == null && workers.size > 1) "${workers.size} Einträge speichern" else "Speichern") }
            if (!locked && project == null) Light("Bitte ein Projekt wählen oder anlegen.")
        }
    }
    if (confirmDelete) de.chc.rechnung.ui.components.LoudConfirmDialog(
        title = "Zeiteintrag löschen?",
        confirmLabel = "Zeiteintrag löschen",
        onConfirm = {
            confirmDelete = false
            scope.launch { try { Zeiten.deleteEntry(app, id, made = existing?.createdAt); onMain { discardUnfinished(); onDone() } } catch (e: Zeiten.Locked) { message = e.message } }
        },
        onDismiss = { confirmDelete = false }
    ) { de.chc.rechnung.ui.components.CannotBeUndone() }
}

// =====================================================================================================================
// Shared: invoice from a project
// =====================================================================================================================

/** „Rechnung erstellen“ for one project: choose grouped or per-entry lines, then the draft opens. */
@Composable
fun InvoiceFromProjectDialog(projectId: Long, onDismiss: () -> Unit, onCreated: (Long) -> Unit, onError: (String?) -> Unit) {
    val app = rechnungApp()
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(Zeiten.InvoiceMode.GROUPED) }
    var busy by remember { mutableStateOf(false) }
    // 738: an order bills its own lines – warn before its hours land on a second invoice.
    var orderHours by remember { mutableStateOf(0.0) }
    LaunchedEffect(projectId) {
        val o = app.database.projectDao().getById(projectId)?.orderId?.let { Zeiten.loadOrder(app, it) }
        orderHours = o?.let { Zeiten.orderBillsHours(it.order.invoiceId != null, it.lineItems) } ?: 0.0
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rechnung erstellen") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Alle abrechenbaren, noch nicht abgerechneten Zeiten kommen in einen Rechnungsentwurf. Sie können ihn danach wie jeden Entwurf prüfen und ändern.")
                if (orderHours > 0) Text(
                    "Die ${Zeiten.hoursLabel(orderHours)} laut Auftrag rechnet der Auftrag selbst ab – auf diese Rechnung kommen nur die Stunden darüber hinaus.",
                    style = MaterialTheme.typography.bodySmall
                )
                Zeiten.InvoiceMode.entries.forEach { m ->
                    Row(Modifier.fillMaxWidth().selectable(mode == m, role = androidx.compose.ui.semantics.Role.RadioButton, onClick = { mode = m }),
                        verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = mode == m, onClick = null)
                        Column { Text(m.label); Text(m.hint, style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
        },
        confirmButton = {
            // The dialog stays until the draft exists: its scope would be cancelled if it closed first.
            TextButton(onClick = {
                if (busy) return@TextButton
                busy = true
                scope.launch {
                    try { onError(null); val id = Zeiten.createInvoice(app, projectId, mode); onMain { onDismiss(); onCreated(id) } }
                    catch (e: Zeiten.Locked) { onMain { onError(e.message); onDismiss() } }
                }
            }, enabled = !busy) { Text("Entwurf erstellen") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } }
    )
}

// =====================================================================================================================
// Open hours over all projects
// =====================================================================================================================

/**
 * „Nicht abgerechnete Stunden“: every project with billable time not on an invoice yet, the longest waiting first,
 * grouped by customer, each with „Rechnung erstellen“. Below, with less weight, hours already in a draft invoice that
 * was not issued yet – so nothing is forgotten between „erfasst“ and „verschickt“.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpenHoursScreen(onBack: () -> Unit, onOpenProject: (Long) -> Unit, onOpenInvoice: (Long) -> Unit) {
    val app = rechnungApp()
    val readOnly = LocalZeitenReadOnly.current
    val projects by app.database.projectDao().observeAll().collectAsState(initial = emptyList())
    val entries by app.database.timeEntryDao().observeAll().collectAsState(initial = emptyList())
    val customers by app.database.customerDao().observeAll().collectAsState(initial = emptyList())
    val invoices by app.database.invoiceDao().observeAll().collectAsState(initial = emptyList())
    var billFor by remember { mutableStateOf<Long?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { Zeiten.applyAllOrderCovers(app)?.let { message = it } }
    val today = LocalDate.now()
    val open = Zeiten.openByProject(projects, entries)
    val drafts = Zeiten.hoursInDrafts(entries, invoices.filter { it.status == InvoiceStatus.DRAFT }.map { it.id }.toSet())
    val customerName = { id: Long? -> customers.firstOrNull { it.id == id }?.name }
    // Customers in the order of their longest waiting project; projects without a customer last.
    val groups = open.groupBy { it.project.customerId }.entries.sortedWith(compareBy({ it.key == null }, { g -> g.value.minOf { it.oldest } }))

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Nicht abgerechnete Stunden") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Zurück") } },
        )
    }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            readOnly?.let { notice -> item { notice() } }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Abrechenbar, noch auf keiner Rechnung", style = MaterialTheme.typography.bodySmall)
                        Text(Zeiten.hoursLabel(open.sumOf { it.minutes }) + " · " + Amounts.euro(open.sumOf { it.net }) + " netto", fontWeight = FontWeight.Bold)
                        if (open.isNotEmpty()) Text("${open.size} Projekt" + (if (open.size == 1) "" else "e") + " · ältester Tag ${open.minOf { it.oldest }.format(dFmt)}",
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            message?.let { m -> item { Text(m, color = MaterialTheme.colorScheme.error) } }
            if (open.isEmpty()) item { InfoNote("Alles abgerechnet – es gibt keine abrechenbaren Zeiten, die noch auf keiner Rechnung stehen.") }
            groups.forEach { (customerId, list) ->
                item(key = "c$customerId") {
                    Column(Modifier.padding(top = 8.dp)) {
                        Text(customerName(customerId) ?: "Ohne Kunde", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (list.size > 1) Light(Zeiten.hoursLabel(list.sumOf { it.minutes }) + " · " + Amounts.euro(list.sumOf { it.net }) + " netto")
                    }
                }
                items(list, key = { "p" + it.project.id }) { o ->
                    val days = ChronoUnit.DAYS.between(o.oldest, today)
                    Card(Modifier.fillMaxWidth().clickable { onOpenProject(o.project.id) }) {
                        // Button below the text, so the name keeps the full width on a phone.
                        Column(Modifier.padding(12.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(o.project.name, fontWeight = FontWeight.Bold, maxLines = NAME_LINES, overflow = TextOverflow.Ellipsis)
                                Text(Zeiten.hoursLabel(o.minutes) + " · " + Amounts.euro(o.net) + " netto · ${o.entries} Eintr" + (if (o.entries == 1) "ag" else "äge"))
                                Light("Seit ${o.oldest.format(dFmt)}" + when { days <= 0 -> " (heute)"; days == 1L -> " (gestern)"; else -> " ($days Tage)" } +
                                    (if (o.project.isClosed) " · Projekt abgeschlossen" else ""))
                                if (o.project.customerId == null) Light("Ohne Kunde – zum Abrechnen im Projekt einen Kunden zuordnen.")
                            }
                            if (o.project.customerId != null && readOnly == null) TextButton(onClick = { billFor = o.project.id }, modifier = Modifier.align(Alignment.End)) { Text("Rechnung erstellen") }
                        }
                    }
                }
            }
            if (drafts.isNotEmpty()) {
                item {
                    Column(Modifier.padding(top = 12.dp)) {
                        Text("In Rechnungsentwürfen", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Light("Schon in einem Entwurf, aber noch nicht abgeschlossen und verschickt.")
                    }
                }
                items(drafts, key = { "d${it.invoiceId}_${it.projectId}" }) { d ->
                    val p = projects.firstOrNull { it.id == d.projectId }
                    OutlinedCard(Modifier.fillMaxWidth().clickable { onOpenInvoice(d.invoiceId) }) {
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(p?.name.orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = NAME_LINES, overflow = TextOverflow.Ellipsis)
                            Light(Zeiten.hoursLabel(d.minutes) + " · " + (customerName(p?.customerId) ?: "") + " · Entwurf öffnen")
                        }
                    }
                }
            }
        }
    }
    billFor?.let { pid -> InvoiceFromProjectDialog(pid, onDismiss = { billFor = null }, onCreated = onOpenInvoice, onError = { message = it }) }
}

// =====================================================================================================================
// For other modules: a customer's projects
// =====================================================================================================================

/**
 * The customer's projects with recorded and open hours – for the customer's screens (main app). Shows nothing when
 * the customer has no project. Read-only; tapping opens the project.
 */
@Composable
fun CustomerProjectsCard(customerId: Long, onOpenProject: (Long) -> Unit, modifier: Modifier = Modifier) {
    val app = rechnungApp()
    val projects by app.database.projectDao().observeAll().collectAsState(initial = emptyList())
    val entries by app.database.timeEntryDao().observeAll().collectAsState(initial = emptyList())
    val mine = projects.filter { it.customerId == customerId }.sortedWith(compareBy({ it.isClosed }, { it.name }))
    if (mine.isEmpty()) return
    val byProject = entries.groupBy { it.projectId }
    // Same card as the customer history around it.
    de.chc.rechnung.ui.components.AlignedCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = de.chc.rechnung.ui.components.Gap.cardBleed, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Projekte (Zeiten)", fontWeight = FontWeight.Bold)
            mine.forEach { p ->
                val t = Zeiten.totals(byProject[p.id].orEmpty())
                Column(Modifier.fillMaxWidth().clickable { onOpenProject(p.id) }.padding(vertical = 4.dp)) {
                    Text(p.name + (if (p.isClosed) " (abgeschlossen)" else ""), maxLines = NAME_LINES, overflow = TextOverflow.Ellipsis)
                    Light(
                        if (t.minutes == 0) "Noch keine Zeiten erfasst"
                        else Zeiten.hoursLabel(t.minutes) + " erfasst" + (if (t.billableOpenMinutes > 0) " · ${Zeiten.hoursLabel(t.billableOpenMinutes)} nicht abgerechnet" else "")
                    )
                }
            }
        }
    }
}
