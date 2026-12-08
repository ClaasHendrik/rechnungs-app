package de.chc.kontor.desktop.ui

import de.chc.kontor.desktop.changes.Entity
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.TableView
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.chc.kontor.desktop.documents.Doc
import de.chc.kontor.desktop.documents.Documents
import de.chc.kontor.desktop.domain.CsvLists
import de.chc.kontor.desktop.domain.PaymentsView
import de.chc.kontor.desktop.domain.PriceTableView
import de.chc.kontor.desktop.domain.StandLogic
import de.chc.kontor.desktop.domain.de
import de.chc.kontor.desktop.domain.euro
import de.chc.kontor.desktop.stand.PcDocument
import de.chc.rechnung.belege.Belege
import de.chc.rechnung.einvoice.EInvoicePlausibility
import de.chc.rechnung.einvoice.EInvoiceReader
import de.chc.kontor.desktop.documents.EInvoiceCheck
import de.chc.kontor.desktop.documents.ReceivedPrintView
import java.time.LocalDate
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.OfferStatus
import de.chc.rechnung.data.OrderStatus
import de.chc.rechnung.domain.Amounts
import de.chc.rechnung.domain.AttributeLabels
import de.chc.rechnung.domain.InvoiceListView
import de.chc.rechnung.domain.KleinunternehmerLimit
import de.chc.rechnung.domain.PriceHints
import de.chc.rechnung.domain.TaxAdvisorExport
import de.chc.rechnung.domain.TaxCalculator
import java.io.ByteArrayInputStream
import java.math.BigDecimal
import javax.imageio.ImageIO

private fun eur(d: Double) = Amounts.euro(d)

/** Bank statements share the Belege selection with receipts; receipts created on the PC have small negative ids. */
private const val STATEMENT_BASE = -1_000_000_000L

/** A6: "Liste für Excel speichern…" – always the whole list (Claas, 06.12.). */
@Composable
fun CsvButton(platform: Platform, name: String, today: java.time.LocalDate, content: () -> String) {
    TextButton({ platform.runDocAction(DocAction.SaveAs(Doc(CsvLists.fileName(name, today), content().toByteArray(Charsets.UTF_8), false), csv = true)) }) {
        Icon(Icons.Outlined.TableView, null); Spacer(Modifier.width(4.dp)); Text("Liste für Excel")
    }
}

// ================================================================================================ Home
@Composable
fun HomeScreen(state: AppState) {
    val logic = state.logic ?: return
    val h = logic.home
    val s = logic.stand
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenTitle(s.settings.businessName.ifBlank { "Home" }, "Heute ist der ${state.today.de()} · Daten vom Tablet, ${s.bandText().removePrefix("Stand vom ").substringBefore(" –")}")
        ScreenHelp(state, "Hier sehen Sie, was zu tun ist. Klicken Sie auf einen Eintrag, um ihn zu öffnen. Links wählen Sie die Bereiche – wie am Tablet.")
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1.4f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Card(title = "Zu erledigen (${h.todoCount})") {
                    if (h.todoCount == 0) Text("Alles erledigt.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TodoGroup("Überfällig – ${h.overdueAmount.euro()}", h.overdue, state, Status.OVERDUE)
                    TodoGroup("Entwürfe", h.drafts, state, Status.DRAFT)
                    TodoGroup("Aufträge bestätigt, noch nicht geliefert", h.ordersToDeliver, state, Status.CONFIRMED)
                    TodoGroup("Angebote laufen bald ab", h.offersExpiring, state, Status.OPEN)
                    TodoGroup("Kunden unvollständig (Entwurf)", h.draftCustomers, state, Status.DRAFT)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Card(title = "Dieses Jahr") {
                    Field("Umsatz", h.revenueThisYear.euro())
                    Field("Noch offen", h.openAmount.euro())
                    Text("Umsatz = alle ausgestellten Rechnungen ${state.today.year}, bezahlt oder nicht.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (s.settings.isKleinunternehmer) LimitCard(logic.limit, state)
            }
        }
    }
}

@Composable
private fun TodoGroup(title: String, items: List<StandLogic.Item>, state: AppState, status: Status) {
    if (items.isEmpty()) return
    SectionHeader(title)
    for (i in items) ListRow(false, {
        when (i.kind) {
            StandLogic.Kind.INVOICE -> state.goInvoice(i.id); StandLogic.Kind.CUSTOMER -> state.goCustomer(i.id)
            StandLogic.Kind.ORDER -> state.goOrder(i.id); StandLogic.Kind.OFFER -> state.goOffer(i.id)
        }
    }) { StatusLabel(status, ""); TwoLines(i.title, i.detail) }
}

@Composable
private fun LimitCard(st: KleinunternehmerLimit.Status, state: AppState) {
    Card(title = "Kleinunternehmer-Grenze (§ 19 UStG)") {
        Field("Umsatz ${st.year}", st.thisYear.euro())
        Field("Umsatz ${st.year - 1}", st.lastYear.euro())
        val share = st.shareOfNextYearLimit.coerceIn(0.0, 1.0)
        Box(Modifier.fillMaxWidth().height(10.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(5.dp))) {
            Box(Modifier.fillMaxWidth(share.toFloat()).height(10.dp).background(if (st.warn) K.colors.warning else K.colors.success, RoundedCornerShape(5.dp)))
        }
        Text(
            when {
                st.currentYearExceeded -> "Über 100.000 €: Die Regel endet sofort. Bitte sprechen Sie mit Ihrem Steuerberater."
                st.nextYearAtRisk -> "Über 25.000 €: Im nächsten Jahr gilt die Kleinunternehmer-Regel nicht mehr."
                else -> "${(share * 100).toInt()} % von 25.000 € – zählt nur, was in Kontor erfasst ist."
            }, style = MaterialTheme.typography.bodySmall, color = if (st.warn) K.colors.warning else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ================================================================================================ documents
/** The tablet's PDF with Drucken / Per E-Mail senden / Speichern unter… (spec §5). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DocumentPane(state: AppState, platform: Platform, doc: Doc?, missingText: String) {
    if (doc == null) {
        state.currentDocs = emptyList()
        Card { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.WarningAmber, null, tint = K.colors.warning); Text(missingText, style = MaterialTheme.typography.bodyMedium)
        } }
        return
    }
    state.currentDocs = listOf(doc)
    // FlowRow: on narrow windows (1366×768) a whole button moves to the next line instead of its text wrapping (D-W12).
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Button({ platform.runDocAction(DocAction.Print(listOf(doc))) }, colors = ButtonDefaults.buttonColors(containerColor = K.colors.accentFill, contentColor = K.colors.onAccent)) {
            Icon(Icons.Outlined.Print, null); Spacer(Modifier.width(6.dp)); Text("Drucken")
        }
        OutlinedButton({ platform.runDocAction(DocAction.Mail(listOf(doc))) }) { Icon(Icons.Outlined.Email, null); Spacer(Modifier.width(6.dp)); Text("Per E-Mail senden") }
        OutlinedButton({ platform.runDocAction(DocAction.SaveAs(doc)) }) { Icon(Icons.Outlined.Save, null); Spacer(Modifier.width(6.dp)); Text("Speichern unter…") }
        val xml = remember(doc.bytes) { if (doc.isFinalInvoice || doc.fileName.startsWith("Storno")) Documents.embeddedXml(doc.bytes) else null }
        if (xml != null) TextButton({ platform.runDocAction(DocAction.SaveAs(Doc(doc.fileName.removeSuffix(".pdf") + ".xml", xml.second, false))) }) {
            Text("E-Rechnung (XML) speichern…", maxLines = 1, softWrap = false)
        }
    }
    if (doc.isFinalInvoice) Text("Ausdrucke tragen den Vermerk „Kopie“. Per E-Mail und „Speichern unter…“ geht das unveränderte Original (E-Rechnung) hinaus.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
    Spacer(Modifier.height(8.dp))
    val pages = remember(doc.bytes) { runCatching { Documents.renderAll(doc.bytes, 96f).map { it.toComposeImageBitmap() } }.getOrDefault(emptyList()) }
    for (p in pages) {
        Image(p, "Seite", Modifier.fillMaxWidth().border(1.dp, K.colors.hairline).background(androidx.compose.ui.graphics.Color.White))
        Spacer(Modifier.height(12.dp))
    }
}

private fun invoiceDoc(logic: StandLogic, inv: Invoice): Doc? {
    val bytes = logic.invoicePdf(inv) ?: return null
    val number = (inv.invoiceNumber ?: "").replace(Regex("[^A-Za-z0-9 _.-]"), "_")
    val c = logic.stand.data.customerById[inv.customerId]
    return Doc(
        fileName = (if (inv.isStornoInvoice) "Stornorechnung_" else "Rechnung_") + number + ".pdf", bytes = bytes,
        isFinalInvoice = !inv.isStornoInvoice, mailTo = c?.email.orEmpty(),
        subject = (if (inv.isStornoInvoice) "Stornorechnung " else "Rechnung ") + inv.invoiceNumber + " – " + logic.stand.settings.businessName,
    )
}

private fun noPdfText(logic: StandLogic, draft: Boolean) = when {
    draft -> "Entwürfe können nur am Tablet gedruckt werden."
    !logic.stand.hasDocuments -> "Dieser Stand enthält keine PDFs. Am Tablet „Für den PC bereitstellen“ verwenden, dann können Sie hier drucken und versenden."
    else -> "Für dieses Dokument ist im Stand kein PDF enthalten."
}

// ================================================================================================ Rechnungen
private fun statusOf(r: InvoiceListView.Row): Status = when {
    r.invoice.isStornoInvoice -> Status.STORNO
    r.invoice.status == InvoiceStatus.CANCELLED -> Status.CANCELLED
    r.invoice.status == InvoiceStatus.DRAFT -> Status.DRAFT
    r.invoice.isImported && r.paid -> Status.IMPORTED
    r.paid -> Status.PAID
    r.overdue -> Status.OVERDUE
    else -> Status.OPEN
}

@Composable
fun InvoicesScreen(state: AppState, platform: Platform) {
    val logic = state.logic ?: return
    var view by remember { mutableStateOf(InvoiceListView.View.ALL) }
    var sort by remember { mutableStateOf(InvoiceListView.Sort.DATE) }
    var desc by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    val checked = remember { mutableStateListOf<Long>() }
    val focus = remember { FocusRequester() }
    LaunchedEffect(state.searchRequest) { if (state.searchRequest > 0) runCatching { focus.requestFocus() } }
    val all = logic.invoiceRows
    val rows = InvoiceListView.apply(all, view, sort, desc).filter { r ->
        query.isBlank() || listOf(r.invoice.invoiceNumber.orEmpty(), r.customerName, logic.stand.data.customerById[r.invoice.customerId]?.customerNumber.orEmpty())
            .any { it.contains(query.trim(), ignoreCase = true) }
    }
    MasterDetail(list = {
        ScreenTitle("Rechnungen", "${rows.size} von ${all.size}") {
            if (checked.isNotEmpty()) Button({
                val docs = checked.mapNotNull { id -> logic.stand.data.invoiceById[id]?.let { invoiceDoc(logic, it) } }
                platform.runDocAction(DocAction.Print(docs))
            }) { Icon(Icons.Outlined.Print, null); Spacer(Modifier.width(6.dp)); Text("${checked.size} drucken") }
            SortButton(sort, desc, InvoiceListView.Sort.entries, { it.label }) { s, d -> sort = s; desc = d }
            CsvButton(platform, "Rechnungen", state.today) { CsvLists.invoices(logic) }
        }
        ScreenHelp(state, "Rechnung anklicken: rechts erscheint sie mit Drucken, E-Mail und Speichern. Mehrere drucken: Häkchen setzen. ↑ ↓ wechselt die Rechnung, Strg+F sucht, Strg+P druckt.")
        SearchField(query, { query = it }, "Suchen: Nummer, Kunde, Kundennummer", focus)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            Chips(InvoiceListView.View.entries.toList(), view, { v -> "${v.label} ${all.count { InvoiceListView.matches(it, v) }}" }) { view = it }
        }
        Spacer(Modifier.height(8.dp))
        val nav = rememberNavList(state, rows.map { it.invoice.id }, state.selectedInvoice) { state.selectedInvoice = it }
        LazyList(Modifier.weight(1f), nav) {
            items(rows, key = { it.invoice.id }) { r ->
                ListRow(state.selectedInvoice == r.invoice.id, { state.selectedInvoice = r.invoice.id }) {
                    if (r.invoice.status != InvoiceStatus.DRAFT && logic.invoicePdf(r.invoice) != null) Checkbox(r.invoice.id in checked, { on -> if (on) checked += r.invoice.id else checked -= r.invoice.id })
                    else Spacer(Modifier.width(48.dp))
                    TwoLines(r.invoice.invoiceNumber ?: "Entwurf", "${r.customerName} · ${r.invoice.invoiceDate.de()}")
                    Column(horizontalAlignment = Alignment.End) {
                        Amount(r.gross.euro(), bold = true)
                        StatusLabel(statusOf(r), if (statusOf(r) == Status.OPEN || statusOf(r) == Status.OVERDUE) "${statusOf(r).label} ${r.due.euro()}" else statusOf(r).label)
                    }
                }
            }
            if (rows.isEmpty()) item { EmptyHint("Keine Rechnungen für diese Auswahl.") }
        }
    }, detail = {
        val inv = state.selectedInvoice?.let { logic.stand.data.invoiceById[it] }
        if (inv == null) EmptyHint("Wählen Sie links eine Rechnung.") else InvoiceDetail(state, platform, logic, inv)
    })
}

@Composable
fun <T> SortButton(sort: T, desc: Boolean, options: List<T>, label: (T) -> String, onChange: (T, Boolean) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton({ open = true }) { Text("Sortieren: ${label(sort)} ${if (desc) "↓" else "↑"}") }
        DropdownMenu(open, { open = false }) {
            for (o in options) DropdownMenuItem(text = { Text(label(o) + if (o == sort) (if (desc) "  ↓" else "  ↑") else "") }, onClick = {
                onChange(o, if (o == sort) !desc else desc); open = false
            })
        }
    }
}

@Composable
private fun InvoiceDetail(state: AppState, platform: Platform, logic: StandLogic, inv: Invoice) {
    val d = logic.stand.data
    val totals = logic.totals(inv)
    val st = logic.paymentStatus(inv)
    val customer = AttributeLabels.frozenCustomer(inv) ?: d.customerById[inv.customerId]
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScreenTitle(
            (if (inv.isStornoInvoice) "Stornorechnung " else if (inv.status == InvoiceStatus.DRAFT) "Rechnungsentwurf" else "Rechnung ") + (inv.invoiceNumber ?: ""),
            "vom ${inv.invoiceDate.de()}",
        )
        Card {
            Row {
                Column(Modifier.weight(1f)) {
                    Text(customer?.name ?: "–", style = MaterialTheme.typography.titleMedium)
                    customer?.let { c -> Text(listOf(c.streetLine, "${c.postalCode} ${c.city}".trim()).filter { it.isNotBlank() }.joinToString("\n"), style = MaterialTheme.typography.bodyMedium) }
                    customer?.customerNumber?.let { TextButton({ state.goCustomer(inv.customerId) }) { Text("Kunde $it öffnen") } }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(totals.grossTotal.euro(), style = MaterialTheme.typography.headlineSmall)
                    when {
                        inv.isStornoInvoice -> StatusLabel(Status.STORNO)
                        inv.status == InvoiceStatus.CANCELLED -> StatusLabel(Status.CANCELLED)
                        inv.status == InvoiceStatus.DRAFT -> StatusLabel(Status.DRAFT)
                        st != null && st.isFullyPaid -> StatusLabel(Status.PAID)
                        st != null && st.isOverdue -> StatusLabel(Status.OVERDUE, "Überfällig seit ${st.dueDate.de()}")
                        st != null -> StatusLabel(Status.OPEN, "Fällig am ${st.dueDate.de()}")
                    }
                }
            }
        }
        if (!inv.isImported) Card(title = "Positionen") {
            val attrs = logic.attributes(inv)
            for (li in d.itemsByInvoice[inv.id].orEmpty()) {
                val calc = TaxCalculator.calculateLine(li, inv.kleinunternehmerAtIssue)
                Row(Modifier.fillMaxWidth()) {
                    Text("${li.position}.", Modifier.width(28.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(AttributeLabels.describe(li.description, li.attributeValuesJson, attrs), Modifier.weight(1f))
                    Text("${Amounts.number(li.quantity)} ${li.unit} × ${eur(li.unitPriceNet)}", Modifier.padding(horizontal = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Amount(calc.netTotal.euro())
                }
            }
            Divider()
            if (totals.discountPercent > 0) Field("Rabatt ${totals.discountPercent} %", "– " + totals.discountAmount.euro())
            if (inv.kleinunternehmerAtIssue) Field("Gesamt", totals.grossTotal.euro() + "  (ohne USt, § 19 UStG)")
            else { Field("Netto", totals.netSubtotal.euro()); for ((r, t) in totals.taxByRate) Field("USt ${(r.rate * 100).toInt()} %", t.euro()); Field("Gesamt", totals.grossTotal.euro()) }
        } else Card(title = "Altrechnung") { Text("Vor Kontor geschrieben und nachträglich erfasst – nur der Bruttobetrag ist bekannt.") }
        val pays = d.paymentsByInvoice[inv.id].orEmpty()
        if (inv.status != InvoiceStatus.DRAFT) Card(title = "Zahlungen") {
            if (pays.isEmpty()) Text("Noch keine Zahlung erfasst.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            for (p in pays) Row { Text(p.date.de(), Modifier.width(110.dp)); Text(p.note, Modifier.weight(1f)); Amount(eur(p.amount)) }
            if (st != null && !st.isFullyPaid) Field("Noch offen", st.amountDue.euro())
            Text("Zahlungen erfassen Sie am Tablet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val reminders = d.remindersByInvoice[inv.id].orEmpty()
        if (reminders.isNotEmpty()) Card(title = "Zahlungserinnerung & Mahnung") {
            for (r in reminders) Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${r.title} vom ${r.date.de()}, Frist ${r.deadline.de()}", Modifier.weight(1f))
                logic.stand.document(PcDocument.REMINDER, r.id)?.let { b ->
                    TextButton({ platform.runDocAction(DocAction.Print(listOf(Doc("${r.title.replace(' ', '_')}_${inv.invoiceNumber}.pdf", b, false)))) }) { Text("Drucken") }
                }
            }
        }
        inv.cancelsInvoiceId?.let { id -> TextButton({ state.selectedInvoice = id }) { Text("Storniert Rechnung ${d.invoiceById[id]?.invoiceNumber}") } }
        d.invoices.firstOrNull { it.cancelsInvoiceId == inv.id }?.let { s -> TextButton({ state.selectedInvoice = s.id }) { Text("Storniert durch ${s.invoiceNumber}") } }
        InternalNoteEditor(state, Entity.INVOICE, inv.id, inv.internalNote)
        if (inv.isImported) {
            val scan = inv.attachmentPath?.let { logic.stand.file(it) }
            if (scan != null) ImageOrPdf(scan, inv.attachmentPath!!) else Text("Kein Scan vorhanden.")
        } else DocumentPane(state, platform, if (inv.status == InvoiceStatus.DRAFT) null else invoiceDoc(logic, inv), noPdfText(logic, inv.status == InvoiceStatus.DRAFT))
    }
}

/** A receipt photo or PDF, large (spec 4.1: "big screen makes checking receipts much easier"). */
@Composable
fun ImageOrPdf(bytes: ByteArray, name: String) {
    val images: List<ImageBitmap> = remember(bytes) {
        runCatching {
            if (name.lowercase().endsWith(".pdf")) Documents.renderAll(bytes, 96f).map { it.toComposeImageBitmap() }
            else listOfNotNull(ImageIO.read(ByteArrayInputStream(bytes))?.toComposeImageBitmap())
        }.getOrDefault(emptyList())
    }
    if (images.isEmpty()) Text("Datei kann nicht angezeigt werden.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    for (i in images) { Image(i, name, Modifier.fillMaxWidth().border(1.dp, K.colors.hairline)); Spacer(Modifier.height(8.dp)) }
}

// ================================================================================================ Angebote / Aufträge
@Composable
fun OffersScreen(state: AppState, platform: Platform) {
    val logic = state.logic ?: return
    val d = logic.stand.data
    var query by remember { mutableStateOf("") }
    val rows = d.offers.sortedWith(compareByDescending<de.chc.rechnung.data.Offer> { it.offerDate }.thenByDescending { it.id })
        .filter { query.isBlank() || (it.offerNumber.orEmpty() + " " + d.customerName(it.customerId)).contains(query.trim(), true) }
    MasterDetail(list = {
        ScreenTitle("Angebote", if (rows.size == 1) "1 Angebot" else "${rows.size} Angebote")
        ScreenHelp(state, "Angebot anklicken: rechts sehen Sie es mit dem PDF vom Tablet zum Drucken oder Versenden. ↑ ↓ wechselt das Angebot.")
        SearchField(query, { query = it }, "Suchen: Nummer, Kunde")
        Spacer(Modifier.height(8.dp))
        val nav = rememberNavList(state, rows.map { it.id }, state.selectedOffer) { state.selectedOffer = it }
        LazyList(Modifier.weight(1f), nav) {
            items(rows, key = { it.id }) { o ->
                val gross = TaxCalculator.calculateInvoiceTotals(d.itemsByOffer[o.id].orEmpty().map { it.toInvoiceLine() }, o.kleinunternehmerAtIssue ?: logic.stand.settings.isKleinunternehmer).grossTotal
                ListRow(state.selectedOffer == o.id, { state.selectedOffer = o.id }) {
                    TwoLines(o.offerNumber ?: "Entwurf", "${d.customerName(o.customerId)} · ${o.offerDate.de()} · gültig bis ${o.validUntil.de()}")
                    Column(horizontalAlignment = Alignment.End) { Amount(gross.euro(), bold = true); StatusLabel(o.statusOn(state.today).toStatus(), o.statusOn(state.today).label) }
                }
            }
            if (rows.isEmpty()) item { EmptyHint("Keine Angebote im Stand.") }
        }
    }, detail = {
        val o = state.selectedOffer?.let { id -> d.offers.firstOrNull { it.id == id } }
        if (o == null) EmptyHint("Wählen Sie links ein Angebot.") else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ScreenTitle("Angebot ${o.offerNumber ?: "(Entwurf)"}", "vom ${o.offerDate.de()} · gültig bis ${o.validUntil.de()}")
            Card { Field("Kunde", d.customerName(o.customerId)); Field("Status", o.statusOn(state.today).label); o.invoiceId?.let { id -> TextButton({ state.goInvoice(id) }) { Text("Zur Rechnung") } } }
            LinesCard(d.itemsByOffer[o.id].orEmpty().map { it.toInvoiceLine() }, o.kleinunternehmerAtIssue ?: logic.stand.settings.isKleinunternehmer)
            InternalNoteEditor(state, Entity.OFFER, o.id, o.internalNote)
            val pdf = logic.stand.document(PcDocument.OFFER, o.id)
            DocumentPane(state, platform, pdf?.let { Doc("Angebot_${o.offerNumber}.pdf", it, false, d.customerById[o.customerId]?.email.orEmpty(), "Angebot ${o.offerNumber}") }, noPdfText(logic, o.isDraft))
        }
    })
}

private fun OfferStatus.toStatus() = when (this) {
    OfferStatus.ENTWURF -> Status.DRAFT; OfferStatus.OFFEN -> Status.OPEN; OfferStatus.ANGENOMMEN -> Status.ACCEPTED
    OfferStatus.ABGELEHNT -> Status.REJECTED; OfferStatus.ABGELAUFEN -> Status.EXPIRED
}
private fun OrderStatus.toStatus() = when (this) {
    OrderStatus.OFFEN -> Status.OPEN; OrderStatus.BESTAETIGT -> Status.CONFIRMED; OrderStatus.UNTERWEGS -> Status.ON_THE_WAY
    OrderStatus.GELIEFERT -> Status.DELIVERED; OrderStatus.STORNIERT -> Status.CANCELLED
}

private fun de.chc.rechnung.data.OfferLineItem.toInvoiceLine() = de.chc.rechnung.data.InvoiceLineItem(invoiceId = 0, position = position, description = description, quantity = quantity, unit = unit, unitPriceNet = unitPriceNet, taxRateType = taxRateType, attributeValuesJson = attributeValuesJson)
private fun de.chc.rechnung.data.OrderLineItem.toInvoiceLine() = de.chc.rechnung.data.InvoiceLineItem(invoiceId = 0, position = position, description = description, quantity = quantity, unit = unit, unitPriceNet = unitPriceNet, taxRateType = taxRateType, attributeValuesJson = attributeValuesJson)

@Composable
private fun LinesCard(lines: List<de.chc.rechnung.data.InvoiceLineItem>, ku: Boolean, showPrices: Boolean = true) {
    Card(title = "Positionen") {
        for (li in lines) Row(Modifier.fillMaxWidth()) {
            Text("${li.position}.", Modifier.width(28.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(li.description, Modifier.weight(1f))
            Text("${Amounts.number(li.quantity)} ${li.unit}", Modifier.padding(horizontal = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (showPrices) Amount(TaxCalculator.calculateLine(li, ku).netTotal.euro())
        }
        if (showPrices) { Divider(); Field("Gesamt", TaxCalculator.calculateInvoiceTotals(lines, ku).grossTotal.euro() + if (ku) "  (ohne USt, § 19 UStG)" else "") }
    }
}

@Composable
fun OrdersScreen(state: AppState, platform: Platform) {
    val logic = state.logic ?: return
    val d = logic.stand.data
    var query by remember { mutableStateOf("") }
    val rows = d.orders.sortedWith(compareByDescending<de.chc.rechnung.data.Order> { it.orderDate }.thenByDescending { it.id })
        .filter { query.isBlank() || (d.customerName(it.customerId) + " " + it.deliveryNoteNumber.orEmpty()).contains(query.trim(), true) }
    MasterDetail(list = {
        ScreenTitle("Aufträge", if (rows.size == 1) "1 Auftrag" else "${rows.size} Aufträge")
        ScreenHelp(state, "Auftrag anklicken: rechts stehen Positionen, Status und der Lieferschein zum Drucken. ↑ ↓ wechselt den Auftrag.")
        SearchField(query, { query = it }, "Suchen: Kunde, Lieferschein-Nr.")
        Spacer(Modifier.height(8.dp))
        val nav = rememberNavList(state, rows.map { it.id }, state.selectedOrder) { state.selectedOrder = it }
        LazyList(Modifier.weight(1f), nav) {
            items(rows, key = { it.id }) { o ->
                ListRow(state.selectedOrder == o.id, { state.selectedOrder = o.id }) {
                    TwoLines(d.customerName(o.customerId), "vom ${o.orderDate.de()}" + (o.deliveryNoteNumber?.let { " · $it" } ?: ""))
                    StatusLabel(o.status.toStatus(), o.status.label)
                }
            }
            if (rows.isEmpty()) item { EmptyHint("Keine Aufträge im Stand.") }
        }
    }, detail = {
        val o = state.selectedOrder?.let { id -> d.orders.firstOrNull { it.id == id } }
        if (o == null) EmptyHint("Wählen Sie links einen Auftrag.") else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ScreenTitle("Auftrag vom ${o.orderDate.de()}", d.customerName(o.customerId))
            Card {
                Field("Status", o.status.label)
                o.bestaetigtAt?.let { Field("Bestätigt", it.de()) }; o.unterwegsAt?.let { Field("Unterwegs", it.de()) }; o.geliefertAt?.let { Field("Geliefert", it.de()) }
                if (o.deliveryAddressEnabled) Field("Lieferadresse", listOf(o.deliveryName, "${o.deliveryStreet} ${o.deliveryHouseNumber}".trim(), "${o.deliveryPostalCode} ${o.deliveryCity}".trim()).filter { it.isNotBlank() }.joinToString(", "))
                Field("Notiz", o.notes)
                o.invoiceId?.let { id -> TextButton({ state.goInvoice(id) }) { Text("Zur Rechnung") } }
            }
            LinesCard(d.itemsByOrder[o.id].orEmpty().map { it.toInvoiceLine() }, logic.stand.settings.isKleinunternehmer)
            InternalNoteEditor(state, Entity.ORDER, o.id, o.internalNote)
            Text("Lieferschein ${o.deliveryNoteNumber ?: ""}", style = MaterialTheme.typography.titleMedium)
            val pdf = logic.stand.document(PcDocument.DELIVERY_NOTE, o.id)
            DocumentPane(state, platform, pdf?.let { Doc("Lieferschein_${o.deliveryNoteNumber}.pdf", it, false, d.customerById[o.customerId]?.email.orEmpty(), "Lieferschein ${o.deliveryNoteNumber}") },
                if (o.deliveryNoteNumber == null) "Für diesen Auftrag wurde noch kein Lieferschein erstellt." else noPdfText(logic, false))
        }
    })
}

// ================================================================================================ Kunden
@Composable
fun CustomersScreen(state: AppState, platform: Platform) {
    val logic = state.logic ?: return
    val d = logic.stand.data
    var query by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf("Name") }
    var desc by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(state.searchRequest) { if (state.searchRequest > 0) runCatching { focus.requestFocus() } }
    val q = query.trim()
    val rows = d.customers.filter { c -> q.isEmpty() || listOf(c.name, c.customerNumber.orEmpty(), c.city, c.postalCode, c.phone, c.email).any { it.contains(q, true) } }
        .sortedWith(when (sort) {
            "Nummer" -> compareBy<Customer> { it.customerNumber?.toLongOrNull() ?: Long.MAX_VALUE }
            "Ort" -> compareBy<Customer>({ it.city.lowercase() }, { it.name.lowercase() })
            else -> compareBy { it.name.lowercase() }
        }).let { if (desc) it.reversed() else it }
    MasterDetail(list = {
        ScreenTitle("Kunden", "${rows.size} von ${d.customers.size}") {
            SortButton(sort, desc, listOf("Name", "Nummer", "Ort"), { it }) { s, x -> sort = s; desc = x }
            CsvButton(platform, "Kunden", state.today) { CsvLists.customers(logic) }
        }
        ScreenHelp(state, "Suchen Sie nach Name, Nummer, Ort, Telefon oder E-Mail (Strg+F). Rechts steht alles zu diesem Kunden – Rechnungen, Angebote, Aufträge, Zahlungen.")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SearchField(query, { query = it }, "Suchen: Name, Nummer, Ort, Telefon, E-Mail", focus, Modifier.weight(1f))
            if (state.session != null) Button({ state.editCustomer = 0L }) { Icon(Icons.Outlined.PersonAdd, null); Spacer(Modifier.width(6.dp)); Text("Neuer Kunde") }
        }
        Spacer(Modifier.height(8.dp))
        val nav = rememberNavList(state, rows.map { it.id }, state.selectedCustomer) { state.selectedCustomer = it }
        LazyList(Modifier.weight(1f), nav) {
            items(rows, key = { it.id }) { c ->
                ListRow(state.selectedCustomer == c.id, { state.selectedCustomer = c.id }) {
                    TwoLines(c.name, listOf(c.customerNumber.orEmpty(), "${c.postalCode} ${c.city}".trim()).filter { it.isNotBlank() }.joinToString(" · "))
                    if (c.isDraft) StatusLabel(Status.DRAFT)
                    ChangeBadge(state, Entity.CUSTOMER, c.id)
                }
            }
            if (rows.isEmpty()) item { EmptyHint("Kein Kunde gefunden.") }
        }
    }, detail = {
        val c = state.selectedCustomer?.let { d.customerById[it] }
        if (c == null) EmptyHint("Wählen Sie links einen Kunden.") else CustomerDetail(state, logic, c)
    })
}

@Composable
private fun CustomerDetail(state: AppState, logic: StandLogic, c: Customer) {
    val d = logic.stand.data
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScreenTitle(c.name, c.customerNumber?.let { "Kundennummer $it" } ?: if (c.id < 0) "Kundennummer folgt vom Tablet" else null) { ChangeBadge(state, Entity.CUSTOMER, c.id) }
        CustomerEditActions(state, c)
        if (c.isDraft) HelpLine("Kunde als Entwurf gespeichert – vervollständigen, dann ist er am Tablet für Rechnungen wählbar.")
        Card(title = "Kontakt") {
            Field("Anschrift", listOf(c.streetLine, "${c.postalCode} ${c.city}".trim(), c.country.takeIf { it != "Deutschland" }.orEmpty()).filter { it.isNotBlank() }.joinToString(", "))
            Field("Telefon", c.phone); Field("E-Mail", c.email); Field("Art", c.taxStatus.label); Field("USt-IdNr.", c.vatId)
            Field("Leitweg-ID", c.buyerReference); Field("Notiz", c.notes)
            if (c.postalConfirmed.isNotBlank()) Field("Adresse", "von Ihnen bestätigt („Meine Eingabe ist richtig“)")
        }
        val invoices = d.invoices.filter { it.customerId == c.id }.sortedByDescending { it.invoiceDate }
        val open = invoices.mapNotNull { logic.paymentStatus(it) }.fold(BigDecimal.ZERO) { a, s -> a + s.amountDue }
        Card(title = "Rechnungen (${invoices.size})" + if (open.signum() > 0) " · offen ${open.euro()}" else "") {
            if (invoices.isEmpty()) Text("Noch keine Rechnungen.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            for (i in invoices) ListRow(false, { state.goInvoice(i.id) }) {
                val row = logic.invoiceRows.first { it.invoice.id == i.id }
                TwoLines(i.invoiceNumber ?: "Entwurf", i.invoiceDate.de()); Amount(row.gross.euro()); StatusLabel(statusOf(row))
            }
        }
        val offers = d.offers.filter { it.customerId == c.id }
        if (offers.isNotEmpty()) Card(title = "Angebote (${offers.size})") {
            for (o in offers) ListRow(false, { state.goOffer(o.id) }) { TwoLines(o.offerNumber ?: "Entwurf", o.offerDate.de()); StatusLabel(o.statusOn(state.today).toStatus(), o.statusOn(state.today).label) }
        }
        val orders = d.orders.filter { it.customerId == c.id }
        if (orders.isNotEmpty()) Card(title = "Aufträge (${orders.size})") {
            for (o in orders) ListRow(false, { state.goOrder(o.id) }) { TwoLines("Auftrag vom ${o.orderDate.de()}", o.deliveryNoteNumber.orEmpty()); StatusLabel(o.status.toStatus(), o.status.label) }
        }
        val pays = invoices.flatMap { i -> d.paymentsByInvoice[i.id].orEmpty().map { i to it } }.sortedByDescending { it.second.date }
        if (pays.isNotEmpty()) Card(title = "Zahlungen (${pays.size})") {
            for ((i, p) in pays) Row { Text(p.date.de(), Modifier.width(110.dp)); Text(i.invoiceNumber.orEmpty(), Modifier.weight(1f)); Amount(eur(p.amount)) }
        }
    }
}

// ================================================================================================ Artikel
@Composable
fun ProductsScreen(state: AppState, @Suppress("UNUSED_PARAMETER") platform: Platform) {
    val logic = state.logic ?: return
    val d = logic.stand.data
    var query by remember { mutableStateOf("") }
    val tables = remember(logic) { PriceTableView.all(logic) }
    val inTables = tables.flatMap { it.productIds }.toSet()
    var tab by remember { mutableStateOf(if (tables.isEmpty()) -1 else 0) }
    val ku = logic.stand.settings.isKleinunternehmer
    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Artikel & Leistungen", "${d.products.size} Einträge · nur ansehen – Preise ändern Sie am Tablet" + if (!ku) " · Preise netto" else "")
        ScreenHelp(state, "Ihre Artikel und Preistabellen wie am Tablet – zum Nachsehen, etwa am Telefon mit Kunden. Preise ändern Sie am Tablet.")
        if (tables.isNotEmpty()) Row(Modifier.fillMaxWidth()) {
            Chips(tables.indices.toList() + -1, tab, { if (it < 0) "Weitere Artikel (${d.products.count { p -> p.id !in inTables }})" else "Preistabelle: ${tables[it].name}" }) { tab = it }
        }
        Spacer(Modifier.height(8.dp))
        if (tab >= 0) PriceTable(tables[tab]) else {
            SearchField(query, { query = it }, "Suchen: Artikel")
            Spacer(Modifier.height(8.dp))
            val rows = d.products.filter { it.id !in inTables && (query.isBlank() || it.name.contains(query.trim(), true)) }.sortedBy { it.name.lowercase() }
            LazyList(Modifier.weight(1f)) {
                // Tablet 723 (F2): grouped by Warengruppe once at least one product has one; ungrouped last.
                val sections = de.chc.rechnung.domain.CatalogGroups.sections(rows)
                sections.forEach { (group, list) ->
                    if (sections.size > 1 || group.isNotEmpty()) item(key = "g-$group") {
                        Text(group.ifEmpty { "Ohne Warengruppe" }, Modifier.padding(start = 16.dp, top = 12.dp, bottom = 2.dp),
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    items(list, key = { it.id }) { p ->
                        ListRow(false, {}) {
                            TwoLines(p.name, listOf(p.unit, p.description).filter { it.isNotBlank() }.joinToString(" · "))
                            if (PriceHints.missingPrice(p)) StatusLabel(Status.INFO, "Preis noch nicht eingetragen")
                            else Amount(eur(p.defaultUnitPriceNet), bold = true)
                        }
                    }
                }
                if (rows.isEmpty()) item { EmptyHint("Keine weiteren Artikel.") }
            }
        }
    }
}

/** A4: the tablet's price table as a grid – rows × columns, one block per third characteristic. */
@Composable
private fun PriceTable(t: PriceTableView) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (!t.complete) { HelpLine("Diese Preistabelle verweist auf ein Merkmal, das es nicht mehr gibt. Bitte am Tablet prüfen."); return@Column }
        Text(t.axes.joinToString(" × ") { it.category.name }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        for (block in t.blocks ?: listOf(null)) Card(title = block?.let { "${t.axes[2].category.name}: ${it.label}" }) {
            val cols = t.columns ?: listOf(null)
            Row(Modifier.fillMaxWidth()) {
                Text(t.axes[0].category.name, Modifier.weight(1.3f), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                for (c in cols) Text(c?.label ?: "Preis", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, textAlign = androidx.compose.ui.text.style.TextAlign.End, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Divider()
            for (r in t.rows) Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text(r.label, Modifier.weight(1.3f), style = MaterialTheme.typography.bodyLarge)
                for (c in cols) {
                    val p = t.cell(r, c, block)
                    Text(
                        when { p == null -> "–"; PriceHints.missingPrice(p) -> "fehlt"; else -> eur(p.defaultUnitPriceNet) },
                        Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.End, style = MaterialTheme.typography.bodyLarge,
                        color = if (p == null || PriceHints.missingPrice(p)) K.colors.warning else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        Text("„fehlt“ = Preis noch nicht eingetragen. Preise ändern Sie am Tablet unter Artikel → Preistabelle.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ================================================================================================ Zahlungen
/** A2: all payments, open amounts, overdue list (own area, Claas 06.12.). */
@Composable
fun PaymentsScreen(state: AppState, platform: Platform) {
    val logic = state.logic ?: return
    val v = remember(logic) { PaymentsView(logic) }
    var view by remember { mutableStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Zahlungen", "Eingänge und offene Beträge · Zahlungen erfassen Sie am Tablet") {
            CsvButton(platform, "Zahlungen", state.today) { CsvLists.payments(logic) }
        }
        ScreenHelp(state, "Alle Zahlungseingänge und was noch offen ist – praktisch zum Abgleich mit dem Kontoauszug. Zeile anklicken öffnet die Rechnung.")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Card(Modifier.weight(1f)) { Text("Noch offen", color = MaterialTheme.colorScheme.onSurfaceVariant); Text(v.openTotal.euro(), style = MaterialTheme.typography.headlineSmall); Text(if (v.open.size == 1) "1 Rechnung" else "${v.open.size} Rechnungen", style = MaterialTheme.typography.bodySmall) }
            Card(Modifier.weight(1f)) { Text("Davon überfällig", color = MaterialTheme.colorScheme.onSurfaceVariant); Text(v.overdueTotal.euro(), style = MaterialTheme.typography.headlineSmall, color = if (v.overdue.isNotEmpty()) K.colors.danger else MaterialTheme.colorScheme.onSurface); Text(if (v.overdue.size == 1) "1 Rechnung" else "${v.overdue.size} Rechnungen", style = MaterialTheme.typography.bodySmall) }
            Card(Modifier.weight(1f)) { Text("Eingänge diesen Monat", color = MaterialTheme.colorScheme.onSurfaceVariant); Text(v.receivedThisMonth.euro(), style = MaterialTheme.typography.headlineSmall); Text("${state.today.year} gesamt: ${v.receivedThisYear.euro()}", style = MaterialTheme.typography.bodySmall) }
        }
        Spacer(Modifier.height(12.dp))
        Chips(listOf(0, 1, 2), view, { listOf("Eingänge ${v.received.size}", "Offen ${v.open.size}", "Überfällig ${v.overdue.size}")[it] }) { view = it }
        Spacer(Modifier.height(8.dp))
        LazyList(Modifier.weight(1f)) {
            if (view == 0) {
                items(v.received, key = { it.payment.id }) { r ->
                    ListRow(false, { state.goInvoice(r.invoice.id) }) {
                        Text(r.payment.date.de(), Modifier.width(110.dp))
                        TwoLines(r.customerName, "Rechnung ${r.invoice.invoiceNumber.orEmpty()}" + if (r.payment.note.isNotBlank()) " · ${r.payment.note}" else "")
                        Amount(eur(r.payment.amount), bold = true)
                    }
                }
                if (v.received.isEmpty()) item { EmptyHint("Noch keine Zahlungen erfasst.") }
            } else {
                val list = if (view == 1) v.open else v.overdue
                items(list, key = { it.invoice.id }) { r ->
                    val st = logic.paymentStatus(r.invoice)
                    ListRow(false, { state.goInvoice(r.invoice.id) }) {
                        TwoLines("${r.invoice.invoiceNumber.orEmpty()} · ${r.customerName}", "vom ${r.invoice.invoiceDate.de()} · Betrag ${r.gross.euro()}" + (st?.let { " · fällig ${it.dueDate.de()}" } ?: ""))
                        Column(horizontalAlignment = Alignment.End) {
                            Amount(r.due.euro(), bold = true)
                            if (r.overdue) StatusLabel(Status.OVERDUE, "${v.daysOverdue(r)} Tage überfällig") else StatusLabel(Status.OPEN, "offen")
                        }
                    }
                }
                if (list.isEmpty()) item { EmptyHint(if (view == 1) "Keine offenen Rechnungen." else "Nichts überfällig.") }
            }
        }
    }
}

// ================================================================================================ Belege
@Composable
fun BelegeScreen(state: AppState, platform: Platform) {
    val logic = state.logic ?: return
    val d = logic.stand.data
    val rows = d.expenses.sortedWith(compareByDescending<de.chc.rechnung.belege.Expense> { it.date }.thenByDescending { it.id })
    MasterDetail(list = {
        ScreenTitle("Belege & Ausgaben", actions = { CsvButton(platform, "Belege", state.today) { CsvLists.receipts(logic) } }, subtitle = (if (rows.size == 1) "1 Beleg" else "${rows.size} Belege") + " · " + (if (d.statements.size == 1) "1 Kontoauszug" else "${d.statements.size} Kontoauszüge"))
        ScreenHelp(state, "Belegfotos und PDFs in groß. In der Monatszeile sehen Sie, ob der Kontoauszug fehlt. Neue Belege erfassen Sie am Tablet oder hier: Datei wählen, hereinziehen, Ordner überwachen oder scannen.")
        ReceiptIntakeCard(state, platform)
        Spacer(Modifier.height(8.dp))
        val navIds = rows.map { it.id } + d.statements.sortedWith(compareByDescending<de.chc.rechnung.belege.BankStatement> { it.year }.thenByDescending { it.month }).map { STATEMENT_BASE - it.id }
        state.listNav = AppState.ListNav(navIds, state.selectedExpense) { state.selectedExpense = it }
        LazyList(Modifier.weight(1f)) {
            val byMonth = rows.groupBy { java.time.YearMonth.from(it.date) }
            for ((m, list) in byMonth) {
                item { SectionHeader("${Belege.monthLabel(m)} · ${eur(list.sumOf { it.gross })}" + if (d.statements.none { it.year == m.year && it.month == m.monthValue }) " · Kontoauszug fehlt" else " · Kontoauszug ✓") }
                items(list, key = { "e${it.id}" }) { e ->
                    ListRow(state.selectedExpense == e.id, { state.selectedExpense = e.id }) {
                        TwoLines(e.supplier, "${e.date.de()} · ${e.categoryEnum.label} · ${e.paidWithEnum.label}")
                        if (e.fileName == null) StatusLabel(Status.INFO, "ohne Foto")
                        ChangeBadge(state, Entity.EXPENSE, e.id)
                        Amount(eur(e.gross), bold = true)
                    }
                }
            }
            if (d.statements.isNotEmpty()) {
                item { SectionHeader("Kontoauszüge") }
                items(d.statements.sortedWith(compareByDescending<de.chc.rechnung.belege.BankStatement> { it.year }.thenByDescending { it.month }), key = { "s${it.id}" }) { s ->
                    ListRow(state.selectedExpense == STATEMENT_BASE - s.id, { state.selectedExpense = STATEMENT_BASE - s.id }) { TwoLines("Kontoauszug %02d/%d".format(s.month, s.year), s.accountLabel) }
                }
            }
            if (rows.isEmpty() && d.statements.isEmpty()) item { EmptyHint("Keine Belege im Stand.") }
        }
    }, detail = {
        val sel = state.selectedExpense
        val e = sel?.takeIf { it > STATEMENT_BASE }?.let { id -> d.expenses.firstOrNull { it.id == id } }
        val s = sel?.takeIf { it <= STATEMENT_BASE }?.let { id -> d.statements.firstOrNull { it.id == STATEMENT_BASE - id } }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when {
                e != null -> {
                    ScreenTitle(e.supplier, "Beleg vom ${e.date.de()}") { ChangeBadge(state, Entity.EXPENSE, e.id) }
                    if (state.session != null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton({ state.editExpense = e.id }) { Icon(Icons.Outlined.Edit, null); Spacer(Modifier.width(6.dp)); Text("Bearbeiten") }
                        if (e.id < 0) TextButton({ state.change { it.discard("expense:pc-${-e.id}") }; state.selectedExpense = null }) { Text("Neuen Beleg verwerfen") }
                    }
                    val orig = state.session?.original?.data?.expenses?.firstOrNull { it.id == e.id }
                    if (orig?.exportedAt != null) HelpLine("Schon an den Steuerberater gegeben – Änderungen an Buchungsangaben nur mit Begründung.")
                    Card {
                        val (net, tax) = Belege.split(e)
                        Field("Betrag (brutto)", eur(e.gross)); Field("Steuersatz", "${(e.taxRate.rate * 100).toInt()} %")
                        if (e.inputTaxDeductible) { Field("Netto", net.euro()); Field("Vorsteuer", tax.euro()) } else Field("Vorsteuer", "kein Abzug (Kleinunternehmer)")
                        Field("Kategorie", e.categoryEnum.label); Field("Bezahlt mit", e.paidWithEnum.label); Field("Beleg-Nr.", e.receiptNumber); Field("Notiz", e.note)
                        if (e.id < 0) Field("Vorsteuer", "legt das Tablet beim Übernehmen fest")
                    }
                    val bytes = e.fileName?.let { logic.stand.file("belege/$it") }
                    if (bytes != null) {
                        OutlinedButton({ platform.runDocAction(DocAction.SaveAs(Doc(Belege.exportName(e).substringAfter('/'), bytes, false))) }) { Icon(Icons.Outlined.Save, null); Spacer(Modifier.width(6.dp)); Text("Speichern unter…") }
                        ImageOrPdf(bytes, e.fileName!!)
                    } else HelpLine("Zu diesem Beleg gibt es kein Foto. Bitte am Tablet nachfotografieren.")
                }
                s != null -> {
                    ScreenTitle("Kontoauszug %02d/%d".format(s.month, s.year), s.accountLabel)
                    logic.stand.file("belege/${s.fileName}")?.let { ImageOrPdf(it, s.fileName) } ?: Text("Datei fehlt im Stand.")
                }
                else -> EmptyHint("Wählen Sie links einen Beleg oder Kontoauszug.")
            }
        }
    })
}

// ================================================================================================ E-Rechnungen (received)
@Composable
fun ReceivedScreen(state: AppState, platform: Platform) {
    val logic = state.logic ?: return
    val d = logic.stand.data
    val rows = d.received.sortedByDescending { it.issueDate }
    MasterDetail(list = {
        ScreenTitle("Empfangene E-Rechnungen", if (rows.size == 1) "1 Rechnung von einem Lieferanten" else "${rows.size} Rechnungen von Lieferanten")
        ScreenHelp(state, "Rechnungen, die Lieferanten als E-Rechnung geschickt haben – lesbar aufbereitet. Neue E-Rechnungen nehmen Sie am Tablet auf.")
        val nav = rememberNavList(state, rows.map { it.id }, state.selectedReceived) { state.selectedReceived = it }
        LazyList(Modifier.weight(1f), nav) {
            items(rows, key = { it.id }) { r ->
                ListRow(state.selectedReceived == r.id, { state.selectedReceived = r.id }) {
                    TwoLines(r.sellerName, "Nr. ${r.number} · ${r.issueDate?.de() ?: "–"}" + (r.dueDate?.let { " · fällig ${it.de()}" } ?: ""))
                    Column(horizontalAlignment = Alignment.End) {
                        Amount(r.grandTotal?.let(::eur) ?: "–", bold = true)
                        when {
                            r.paid -> StatusLabel(Status.PAID)
                            r.dueDate != null && state.today.isAfter(r.dueDate) -> StatusLabel(Status.OVERDUE)
                            else -> StatusLabel(Status.OPEN)
                        }
                    }
                }
            }
            if (rows.isEmpty()) item { EmptyHint("Keine empfangenen E-Rechnungen im Stand.") }
        }
    }, detail = {
        val r = state.selectedReceived?.let { id -> d.received.firstOrNull { it.id == id } }
        if (r == null) EmptyHint("Wählen Sie links eine Rechnung.") else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val bytes = remember(r.id) { logic.stand.file("received/${r.storedName}") }
            val parsed = remember(r.id) { bytes?.let { runCatching { EInvoiceReader.read(it) } } }
            val inv = parsed?.getOrNull()
            // Tablet 722 (D-W13): plausibility check and the printable "Lesefassung".
            val findings = remember(r.id) { inv?.let { runCatching { EInvoiceCheck.findings(it, logic.stand.settings) }.getOrNull() } }
            val printView = remember(r.id) { if (inv != null && findings != null) runCatching { ReceivedPrintView.renderBytes(inv, r.originalName, findings) }.getOrNull() else null }
            ScreenTitle(r.sellerName, (inv?.title ?: if (r.isCreditNote) "Gutschrift" else "Rechnung") + " ${r.number}") {
                if (printView != null) {
                    val lf = Doc(ReceivedPrintView.fileName(r.storedName), printView, false)
                    OutlinedButton({ platform.runDocAction(DocAction.Print(listOf(lf))) }) {
                        Icon(Icons.Outlined.Print, null); Spacer(Modifier.width(6.dp)); Text("Lesefassung drucken")
                    }
                }
                if (bytes != null) OutlinedButton({ platform.runDocAction(DocAction.SaveAs(Doc(r.originalName, bytes, false))) }) {
                    Icon(Icons.Outlined.Save, null); Spacer(Modifier.width(6.dp)); Text("Original speichern unter…")
                }
            }
            when {
                bytes == null -> HelpLine("Die Datei dieser E-Rechnung ist im Stand nicht enthalten.")
                parsed!!.isFailure -> HelpLine("Die gespeicherte Datei konnte nicht gelesen werden: ${parsed.exceptionOrNull()?.message.orEmpty()}")
                else -> { findings?.let { PlausibilityCard(it) }; ReceivedInvoiceBody(parsed.getOrThrow()) }
            }
            Text(
                (if (r.paid) "Am Tablet als bezahlt markiert" else "Am Tablet noch nicht als bezahlt markiert") + " (Merkhilfe) · Original: ${r.originalName}" +
                    " · aufbewahren bis ${LocalDate.of((r.issueDate ?: LocalDate.ofEpochDay(r.receivedAt / 86_400_000L)).year, 12, 31).plusYears(8).de()}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    })
}

private fun money(v: BigDecimal?, currency: String): String = if (v == null) "–" else
    java.text.NumberFormat.getCurrencyInstance(java.util.Locale.GERMANY).apply { runCatching { this.currency = java.util.Currency.getInstance(currency.ifBlank { "EUR" }) } }.format(v)

/** Tablet 721 (Level B prep): the internal note – never printed, never in PDF or e-invoice. Shown only when set. */
@Composable
fun InternalNoteCard(note: String?) {
    if (note.isNullOrBlank()) return
    Card(title = "Interne Notiz") {
        Text(note)
        Text("Nur für Sie – erscheint nie auf dem Dokument, im PDF oder im Export.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Tablet 722: result of the plausibility check – warnings only, never blocks. Same wording as the tablet's card. */
@Composable
fun PlausibilityCard(findings: List<EInvoicePlausibility.Finding>) {
    val warnings = findings.count { it.level == EInvoicePlausibility.Level.WARNING }
    Column(
        Modifier.fillMaxWidth().background(if (warnings > 0) MaterialTheme.colorScheme.errorContainer else K.colors.card, androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
            .border(1.dp, K.colors.hairline, androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            when {
                findings.isEmpty() -> "✓ Beträge und Pflichtangaben sind plausibel."
                warnings == 0 -> "Beträge und Pflichtangaben sind plausibel – mit Hinweisen:"
                warnings == 1 -> "Bitte prüfen – 1 Auffälligkeit:"
                else -> "Bitte prüfen – $warnings Auffälligkeiten:"
            },
            fontWeight = FontWeight.Bold,
        )
        findings.forEach { f -> Text((if (f.level == EInvoicePlausibility.Level.WARNING) "⚠ " else "• ") + f.text, style = MaterialTheme.typography.bodySmall) }
        Text(
            "Kontor rechnet nach und prüft die Pflichtangaben nach § 14 UStG. Das ist keine formale Prüfung der E-Rechnung; " +
                "bei Zweifeln fragen Sie den Absender oder Ihre Steuerberatung.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A3: readable view of a supplier e-invoice – same sections and wording as the tablet's ReceivedInvoiceBody. */
@Composable
fun ReceivedInvoiceBody(inv: EInvoiceReader.Invoice) {
    val cur = inv.currency
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(Modifier.weight(1f), title = "Von") { PartyText(inv.seller) }
        Card(Modifier.weight(1f), title = "An") { PartyText(inv.buyer) }
    }
    Card(title = "Rechnung") {
        Field("Nummer", inv.number)
        inv.issueDate?.let { Field("Datum", it.de()) }
        inv.deliveryDate?.let { Field("Lieferung/Leistung", it.de()) }
        inv.dueDate?.let { Field("Fällig am", it.de()) }
        Field("Ihre Referenz", inv.buyerReference)
        Field("Format", "${if (inv.profile.contains("xrechnung", true)) "XRechnung" else "EN 16931"} · ${inv.syntax} · ${inv.sourceKind}")
    }
    if (inv.lines.isNotEmpty()) Card(title = "Positionen") {
        for (l in inv.lines) Column(Modifier.padding(vertical = 2.dp)) {
            Row { Text(l.name.ifBlank { "Position ${l.position}" }, Modifier.weight(1f)); Amount(money(l.lineTotal, cur)) }
            val qty = l.quantity?.stripTrailingZeros()?.toPlainString()?.replace('.', ',')
            Text(listOfNotNull(
                qty?.let { "$it ${unitWord(l.unitCode)}".trim() },
                l.netPrice?.let { "je " + money(it, cur) + " netto" },
                l.vatPercent?.let { "USt " + it.stripTrailingZeros().toPlainString().replace('.', ',') + " %" },
            ).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Card(title = "Beträge") {
        Field("Summe netto", money(inv.taxBasisTotal ?: inv.lineTotal, cur))
        for (t in inv.taxes) Field(when (t.category) {
            "E" -> "Steuerfrei" + (t.reason.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: "")
            "AE" -> "Steuerschuldnerschaft des Leistungsempfängers"
            "Z" -> "Nullsatz"
            else -> "USt " + (t.percent?.stripTrailingZeros()?.toPlainString()?.replace('.', ',') ?: "?") + " %"
        }, money(t.amount, cur))
        Field("Gesamt", money(inv.grandTotal, cur))
        inv.prepaid?.takeIf { it.signum() != 0 }?.let { Field("Bereits bezahlt", money(it, cur)) }
        if (inv.duePayable != null && inv.duePayable != inv.grandTotal) Field("Zu zahlen", money(inv.duePayable, cur))
    }
    if (inv.iban.isNotBlank() || inv.paymentTerms.isNotBlank()) Card(title = "Bezahlen") {
        Field("IBAN", inv.iban.chunked(4).joinToString(" "), mono = true)
        Field("BIC", inv.bic, mono = true)
        Field("Kontoinhaber", inv.accountName)
        Field("Verwendungszweck", inv.paymentReference)
        if (inv.paymentTerms.isNotBlank()) Text(inv.paymentTerms, style = MaterialTheme.typography.bodySmall)
    }
    if (inv.notes.isNotEmpty()) Card(title = "Hinweise") { inv.notes.forEach { Text(it, style = MaterialTheme.typography.bodySmall) } }
}

private fun unitWord(code: String) = when (code) {
    "H87", "C62", "XPP" -> "Stück"; "HUR" -> "Std."; "DAY" -> "Tag(e)"; "KGM" -> "kg"; "MTR" -> "m"; "MTK" -> "m²"
    "MTQ" -> "m³"; "LTR" -> "l"; "KMT" -> "km"; "TNE" -> "t"; "LS" -> "pauschal"; "MON" -> "Monat(e)"
    else -> code
}

@Composable
private fun PartyText(p: EInvoiceReader.Party) {
    Text(p.name.ifBlank { "–" }, fontWeight = FontWeight.Bold)
    if (p.street.isNotBlank()) Text(p.street)
    val city = listOf(p.postalCode, p.city).filter { it.isNotBlank() }.joinToString(" ")
    if (city.isNotBlank()) Text(city + if (p.country.isNotBlank() && p.country != "DE") " (${p.country})" else "")
    if (p.vatId.isNotBlank()) Text("USt-IdNr. ${p.vatId}", style = MaterialTheme.typography.bodySmall)
    if (p.taxNumber.isNotBlank()) Text("Steuernummer ${p.taxNumber}", style = MaterialTheme.typography.bodySmall)
    if (p.email.isNotBlank()) Text(p.email, style = MaterialTheme.typography.bodySmall)
}

// ================================================================================================ Steuerberater-Export
@Composable
fun ExportScreen(state: AppState, platform: Platform) {
    val logic = state.logic ?: return
    val presets = remember(state.today) { TaxAdvisorExport.presets(state.today) }
    var period by remember { mutableStateOf(presets.first()) }
    var step by remember { mutableStateOf(1) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScreenTitle("Export für den Steuerberater", "Gleiches Paket wie am Tablet – am PC direkt dort speichern, wo Ihr Steuerberater es braucht")
        ScreenHelp(state, "Wie am Tablet: Zeitraum wählen, prüfen, ZIP-Datei speichern – am PC gleich dort, wo Ihr Steuerberater sie abholt (z. B. ein geteilter Ordner).")
        StepHeader(step)
        when (step) {
            1 -> Card(title = "1 · Zeitraum") {
                Chips(presets, period, { "${it.from.de()} – ${it.to.de()}" }) { period = it }
                val sum = TaxAdvisorExport.summarize(logic.exportSource.all, period, TaxAdvisorExport.Options())
                Text("${sum.invoiceCount} Rechnungen · ${sum.grossTotal.euro()} · ${sum.paymentCount} Zahlungseingänge", style = MaterialTheme.typography.bodyLarge)
                Button({ step = 2 }) { Text("Weiter: Prüfen") }
            }
            2 -> Card(title = "2 · Prüfen") {
                val findings = remember(period) { logic.handoverCheck(period) }
                if (findings.isEmpty()) Text("✓ Alles vollständig.", color = K.colors.success)
                for (f in findings) ListRow(false, { f.invoiceId?.let(state::goInvoice) }) {
                    StatusLabel(if (f.warning) Status.OVERDUE else Status.INFO, if (f.warning) "Bitte prüfen" else "Hinweis"); Text(f.text, Modifier.weight(1f))
                }
                Text("Die Prüfung hält den Export nie auf – Sie entscheiden.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { TextButton({ step = 1 }) { Text("Zurück") }; Button({ step = 3 }) { Text("Weiter: Speichern") } }
            }
            else -> Card(title = "3 · Speichern") {
                val datev = remember(period) { TaxAdvisorExport.datevFor(logic.exportSource, period, TaxAdvisorExport.select(logic.exportSource.all, period, TaxAdvisorExport.Options()).first) }
                Text("Inhalt: Rechnungsliste, Positionen, Zahlungen, Zusammenfassung, PDFs, Belege, Kontoauszüge, empfangene E-Rechnungen" +
                    if (datev.files.isNotEmpty()) ", DATEV-Dateien (Vorschau – bitte mit Ihrem Steuerberater prüfen)." else ". DATEV: nicht enthalten (Einstellungen am Tablet).")
                Button({
                    val ids = TaxAdvisorExport.belegeFor(logic.exportSource, period).expenses.map { it.id }
                    platform.runDocAction(DocAction.SaveExport(TaxAdvisorExport.fileName(period), onSaved = { if (ids.isNotEmpty()) state.change { it.markExported(ids) } }) { out ->
                        TaxAdvisorExport.writeZip(logic.exportSource, period, TaxAdvisorExport.Options(), out)
                    })
                },
                    colors = ButtonDefaults.buttonColors(containerColor = K.colors.accentFill, contentColor = K.colors.onAccent)) {
                    Icon(Icons.Outlined.Save, null); Spacer(Modifier.width(6.dp)); Text("ZIP speichern unter…")
                }
                TextButton({ step = 2 }) { Text("Zurück") }
            }
        }
        ExportLogCard(state)
    }
}

/** A9: the PC's own export log (tablet format; merged with the tablet's in Level B). */
@Composable
private fun ExportLogCard(state: AppState) {
    var open by remember { mutableStateOf(false) }
    TextButton({ open = !open }) { Text(if (open) "Export-Protokoll dieses PCs ausblenden" else "Export-Protokoll dieses PCs anzeigen") }
    if (!open) return
    val entries = remember(state.message) { state.exportLog.entries().reversed() }
    val broken = remember(state.message) { state.exportLog.verify() }
    Card(title = "Export-Protokoll dieses PCs") {
        Text("Hält fest, welche Datei der PC wann gedruckt, gespeichert oder versendet hat – für Notfälle und Nachweise. " +
            "Neue Zeilen gehen mit der nächsten Änderungsdatei ans Tablet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (broken != null) StatusLabel(Status.OVERDUE, "Das Protokoll wurde ab Zeile $broken verändert.")
        if (entries.isEmpty()) Text("Noch keine Einträge.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        for (e in entries.take(200)) Row(Modifier.fillMaxWidth()) {
            Text(e.time, Modifier.width(170.dp), style = MaterialTheme.typography.bodySmall)
            Text(e.action, Modifier.width(230.dp), style = MaterialTheme.typography.bodySmall)
            Text(e.detail, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun StepHeader(step: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        for ((i, t) in listOf("Zeitraum", "Prüfen", "Speichern").withIndex()) {
            Text("${i + 1}. $t", fontWeight = if (step == i + 1) FontWeight.Bold else FontWeight.Normal,
                color = if (step == i + 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
