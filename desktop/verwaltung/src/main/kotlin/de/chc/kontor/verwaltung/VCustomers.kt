package de.chc.kontor.verwaltung

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import de.chc.kontor.desktop.changes.ChangeSession
import de.chc.kontor.desktop.changes.CustomerForm
import de.chc.kontor.desktop.changes.Entity
import de.chc.kontor.desktop.changes.blockers
import de.chc.kontor.desktop.domain.CustomerImport
import de.chc.kontor.desktop.domain.Duplicates
import de.chc.kontor.desktop.ui.Chips
import de.chc.kontor.desktop.ui.Divider
import de.chc.kontor.desktop.ui.EmptyHint
import de.chc.kontor.desktop.ui.K
import de.chc.kontor.desktop.ui.LazyList
import de.chc.kontor.desktop.ui.ScreenTitle
import de.chc.kontor.desktop.ui.SearchField
import de.chc.kontor.desktop.ui.Status
import de.chc.kontor.desktop.ui.StatusLabel
import de.chc.kontor.desktop.ui.TextIn
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.domain.PostalDirectory
import de.chc.rechnung.domain.Validation

private enum class CFilter(val label: String) { ALL("Alle"), DRAFT("Entwürfe"), INCOMPLETE("Unvollständig"), DUPLICATES("Mögliche Doppelte"), CHANGED("Am PC geändert") }

@Composable
fun CustomersScreen(state: VState, platform: VPlatform) {
    @Suppress("UNUSED_VARIABLE") val t = state.tick
    val v = state.view ?: return
    val s = state.session
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(CFilter.ALL) }
    val all = v.data.customers
    val dupIds = remember(state.tick) { Duplicates.groups(all).flatMap { g -> g.customers.map { it.id } }.toSet() }
    fun changed(c: Customer) = s != null && (s.recordFor(Entity.CUSTOMER, c.id) != null || s.mergeFor(c.id) != null)
    val shown = all.filter { c ->
        (state.focus?.contains(c.id) ?: true) &&
            (query.isBlank() || listOf(c.name, c.city, c.street, c.email, c.phone, c.customerNumber.orEmpty(), c.postalCode).any { it.contains(query.trim(), ignoreCase = true) }) &&
            when (filter) {
                CFilter.ALL -> true; CFilter.DRAFT -> c.isDraft
                CFilter.INCOMPLETE -> !c.isDraft && (CustomerForm.of(c).missing().isNotEmpty() || CustomerForm.of(c).postalProblem() != null)
                CFilter.DUPLICATES -> c.id in dupIds; CFilter.CHANGED -> changed(c)
            }
    }.sortedWith(compareBy({ it.customerNumber?.toLongOrNull() ?: Long.MAX_VALUE }, { it.name.lowercase() }))
    val sel = state.selected
    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Kunden", "${all.size} Kunden · ${sel.size} ausgewählt") {
            Button({ state.editCustomer = 0L }) { Text("Neuer Kunde") }
            OutlinedButton({
                platform.pickCsvFile()?.let { f ->
                    try { state.importPreview = CustomerImport.preview(f.readBytes(), all) } catch (e: CustomerImport.NotReadable) { state.message = e.message }
                    catch (e: Exception) { state.message = "Die Datei konnte nicht gelesen werden: ${e.message}" }
                }
            }) { Text("CSV importieren…") }
        }
        ScreenHelp(state, "Klicken Sie Kunden an, um mehrere auszuwählen. Dann können Sie sie gemeinsam ändern oder doppelte zusammenführen. " +
            "Alles geht als Änderungsdatei ans Tablet; die Kundennummer vergibt das Tablet.")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SearchField(query, { query = it }, "Name, Ort, Telefon, Nr. …", modifier = Modifier.width(320.dp))
            Chips(CFilter.entries, filter, { it.label + if (it == CFilter.DUPLICATES && dupIds.isNotEmpty()) " (${dupIds.size})" else "" }) { filter = it }
        }
        state.focus?.let { f ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Nur ${f.size} Kunde(n) aus „Prüfen“.", style = MaterialTheme.typography.bodySmall)
                TextButton({ state.focus = null }) { Text("Alle zeigen") }
            }
        }
        Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton({ state.selected = if (shown.all { it.id in sel }) sel - shown.map { it.id }.toSet() else sel + shown.map { it.id } }, enabled = shown.isNotEmpty()) {
                Text(if (shown.isNotEmpty() && shown.all { it.id in sel }) "Angezeigte abwählen" else "Angezeigte auswählen")
            }
            OutlinedButton({ state.editCustomer = sel.single() }, enabled = sel.size == 1) { Text("Bearbeiten") }
            OutlinedButton({ state.bulkEdit = true }, enabled = sel.isNotEmpty()) { Text("Mehrere ändern…") }
            OutlinedButton({ state.mergeDialog = true }, enabled = sel.count { it > 0 } >= 2) { Text("Zusammenführen…") }
            if (sel.isNotEmpty()) TextButton({ state.selected = emptySet() }) { Text("Auswahl aufheben") }
        }
        Header()
        if (shown.isEmpty()) EmptyHint("Keine Kunden für diese Auswahl.")
        LazyList(Modifier.weight(1f)) {
            items(shown, key = { it.id }) { c -> CustomerRow(state, c, c.id in sel, c.id in dupIds, changed(c)) }
        }
    }
}

@Composable
private fun Header() {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val st = MaterialTheme.typography.labelMedium
        Text("", Modifier.width(40.dp)); Text("Nr.", Modifier.width(64.dp), style = st); Text("Name", Modifier.weight(2.2f), style = st)
        Text("Adresse", Modifier.weight(2.4f), style = st); Text("Telefon / E-Mail", Modifier.weight(2f), style = st); Text("Hinweis", Modifier.width(170.dp), style = st)
    }
    Divider()
}

@Composable
private fun CustomerRow(state: VState, c: Customer, selected: Boolean, dup: Boolean, changed: Boolean) {
    val toggle = { state.selected = if (selected) state.selected - c.id else state.selected + c.id }
    Row(Modifier.fillMaxWidth().clickable(onClick = toggle).padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Checkbox(selected, { toggle() }, Modifier.width(40.dp))
        Text(c.customerNumber ?: if (c.id < 0) "neu" else "–", Modifier.width(64.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(c.name, Modifier.weight(2.2f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
        Text(listOf(c.streetLine, listOf(c.postalCode, c.city).filter { it.isNotBlank() }.joinToString(" ")).filter { it.isNotBlank() }.joinToString(", "),
            Modifier.weight(2.4f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(listOf(c.phone, c.email).filter { it.isNotBlank() }.joinToString(" · "), Modifier.weight(2f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(Modifier.width(170.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            when {
                changed -> StatusLabel(Status.INFO, if (c.id < 0) "neu am PC" else "am PC geändert")
                c.isDraft -> StatusLabel(Status.DRAFT)
                dup -> StatusLabel(Status.OPEN, "doppelt?")
            }
        }
    }
}

// ================================================================================================ edit / new
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomerDialog(state: VState) {
    val id = state.editCustomer ?: return
    val v = state.view ?: return
    val existing = if (id != 0L) v.data.customerById[id] else null
    val isNew = id == 0L
    val pcCreated = id < 0
    var f by remember(id) { mutableStateOf(existing?.let { CustomerForm.of(it) } ?: CustomerForm()) }
    var tried by remember(id) { mutableStateOf(false) }
    val close = { state.editCustomer = null }
    val mayDraft = isNew || pcCreated || existing?.isDraft == true
    val dups = remember(f.name, f.email, f.phone, f.street, f.postalCode) {
        Duplicates.matches(Customer(id = Long.MIN_VALUE, name = f.name, street = f.street, houseNumber = f.houseNumber, postalCode = f.postalCode,
            email = f.email, phone = f.phone), v.data.customers.filter { it.id != id })
    }
    fun save(draft: Boolean) {
        tried = true
        if (f.blockers().isNotEmpty()) return
        if (!draft && f.missing().isNotEmpty()) return
        val values = f.values(draft)
        state.change { s ->
            when {
                isNew -> { val t = s.create(Entity.CUSTOMER, values); state.selected = setOf(-t.removePrefix("pc-").toLong()) }
                pcCreated -> s.editCreated("pc-${-id}", values)
                else -> s.edit(Entity.CUSTOMER, id, values.filterKeys { it in ChangeSession.CUSTOMER_FIELDS })
            }
        }
        close()
    }
    AlertDialog(
        onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false), modifier = Modifier.padding(24.dp).widthIn(min = 640.dp, max = 760.dp),
        title = { Text(if (isNew) "Neuer Kunde" else "Kunde bearbeiten") },
        text = {
            Column(Modifier.heightIn(max = 620.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextIn("Name *", f.name, { f = f.copy(name = it) }, error = if (tried && f.name.isBlank()) "bitte eintragen" else null)
                if (dups.isNotEmpty()) Text("Gibt es schon? " + dups.take(3).joinToString("; ") { (c, r) -> c.name + (c.customerNumber?.let { " ($it)" } ?: "") + " – " + r },
                    color = K.colors.warning, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextIn("Straße", f.street, { f = f.copy(street = it) }, Modifier.weight(3f))
                    TextIn("Hausnummer", f.houseNumber, { f = f.copy(houseNumber = it) }, Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(f.noHouseNumber, { f = f.copy(noHouseNumber = it) }); Text("Keine Hausnummer") }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextIn("PLZ", f.postalCode, { plz -> f = f.copy(postalCode = plz).let { n -> PostalDirectory.autoFill(n.country, plz, n.city)?.let { n.copy(city = it) } ?: n } },
                        Modifier.weight(1f), error = f.postalError())
                    TextIn("Ort", f.city, { f = f.copy(city = it) }, Modifier.weight(2f))
                    TextIn("Land", f.country, { f = f.copy(country = it) }, Modifier.weight(1.2f))
                }
                val sugg = PostalDirectory.suggestions(f.country, f.postalCode).filterNot { PostalDirectory.fits(f.city, it) }
                f.postalProblem()?.let { msg ->
                    Text(msg, color = K.colors.warning)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        sugg.take(3).forEach { p -> OutlinedButton({ f = f.copy(city = p) }) { Text(p) } }
                        TextButton({ f = f.copy(postalConfirmed = PostalDirectory.confirmationKey(f.country, f.postalCode, f.city)) }) { Text("Meine Eingabe ist richtig") }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextIn("E-Mail", f.email, { f = f.copy(email = it) }, Modifier.weight(1f), warning = Validation.emailWarning(f.email))
                    TextIn("Telefon", f.phone, { f = f.copy(phone = it) }, Modifier.weight(1f), warning = Validation.phoneWarning(f.phone))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextIn("USt-IdNr.", f.vatId, { f = f.copy(vatId = it) }, Modifier.weight(1f), warning = Validation.vatId(f.vatId))
                    TextIn("Leitweg-ID / Referenz", f.buyerReference, { f = f.copy(buyerReference = it) }, Modifier.weight(1f))
                }
                TextIn("Notizen", f.notes, { f = f.copy(notes = it) }, singleLine = false)
                val missing = f.missing()
                if (tried && missing.isNotEmpty()) Text("Noch offen: ${missing.joinToString(", ")}." + if (mayDraft) " Als Entwurf speichern und später vervollständigen?" else " Bitte ergänzen.",
                    color = if (mayDraft) K.colors.warning else MaterialTheme.colorScheme.error)
                if (tried && f.postalProblem() != null) Text("PLZ und Ort passen nicht zusammen – bitte prüfen oder „Meine Eingabe ist richtig“.", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (mayDraft && f.missing().isNotEmpty()) OutlinedButton({ save(true) }) { Text("Als Entwurf speichern") }
                Button({ save(false) }) { Text("Speichern") }
            }
        },
        dismissButton = { TextButton(close) { Text("Abbrechen") } },
    )
}

// ================================================================================================ bulk edit
/** Fields that make sense for many customers at once. Anything per person (name, street) is edited one by one. */
private val BULK = listOf("country" to "Land", "city" to "Ort", "postalCode" to "PLZ", "buyerReference" to "Leitweg-ID / Referenz", "notesAppend" to "Notiz anhängen")

@Composable
fun BulkEditDialog(state: VState) {
    if (!state.bulkEdit) return
    val v = state.view ?: return
    val chosen = v.data.customers.filter { it.id in state.selected }
    val on = remember { mutableStateMapOf<String, Boolean>() }
    val value = remember { mutableStateMapOf<String, String>() }
    val close = { state.bulkEdit = false }
    fun apply() {
        val done = mutableListOf<String>(); val skipped = mutableListOf<String>()
        state.change { s ->
            for (c in chosen) {
                var f = CustomerForm.of(c)
                if (on["country"] == true) f = f.copy(country = value["country"].orEmpty())
                if (on["city"] == true) f = f.copy(city = value["city"].orEmpty())
                if (on["postalCode"] == true) f = f.copy(postalCode = value["postalCode"].orEmpty())
                if (on["buyerReference"] == true) f = f.copy(buyerReference = value["buyerReference"].orEmpty())
                if (on["notesAppend"] == true && value["notesAppend"].orEmpty().isNotBlank()) f = f.copy(notes = listOf(f.notes, value["notesAppend"]!!.trim()).filter { it.isNotBlank() }.joinToString("\n"))
                val problems = f.blockers() + if (!c.isDraft) f.missing() else emptyList()
                if (problems.isNotEmpty()) { skipped += c.name + ": " + problems.joinToString(", "); continue }
                val keys = buildSet {
                    if (on["country"] == true) add("country"); if (on["city"] == true) add("city"); if (on["postalCode"] == true) add("postalCode")
                    if (on["buyerReference"] == true) add("buyerReference"); if (on["notesAppend"] == true) add("notes"); add("postalConfirmed")
                }
                val vals = f.values(c.isDraft).filterKeys { it in keys }
                if (c.id < 0) s.editCreated("pc-${-c.id}", vals) else s.edit(Entity.CUSTOMER, c.id, vals)
                done += c.name
            }
        }
        close()
        state.message = "${done.size} Kunde(n) geändert." + if (skipped.isEmpty()) "" else "\n\nNicht geändert (würde Regeln verletzen):\n" + skipped.joinToString("\n") { "• $it" }
    }
    AlertDialog(
        onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false), modifier = Modifier.padding(24.dp).widthIn(min = 600.dp, max = 720.dp),
        title = { Text("${chosen.size} Kunden gemeinsam ändern") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Haken Sie an, was geändert werden soll. Jeder Kunde wird einzeln nach den Regeln des Tablets geprüft; wer sie verletzen würde, bleibt unverändert.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                for ((k, label) in BULK) Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(on[k] == true, { on[k] = it })
                    TextIn(label, value[k].orEmpty(), { value[k] = it; on[k] = true }, Modifier.weight(1f))
                }
            }
        },
        confirmButton = { Button({ apply() }, enabled = on.values.any { it }) { Text("Ändern") } },
        dismissButton = { TextButton(close) { Text("Abbrechen") } },
    )
}

// ================================================================================================ merge
@Composable
fun MergeDialog(state: VState) {
    if (!state.mergeDialog) return
    val v = state.view ?: return
    val chosen = v.data.customers.filter { it.id in state.selected && it.id > 0 }
    val pcNew = state.selected.count { it < 0 }
    var keep by remember { mutableStateOf(chosen.maxByOrNull { c -> v.data.invoices.count { it.customerId == c.id } }?.id) }
    val close = { state.mergeDialog = false }
    fun docs(c: Customer): String {
        val inv = v.data.invoices.filter { it.customerId == c.id }
        val issued = inv.count { it.status != InvoiceStatus.DRAFT }
        return "$issued Rechnung(en), ${inv.size - issued} Entwurf/Entwürfe, ${v.data.offers.count { it.customerId == c.id }} Angebot(e), ${v.data.orders.count { it.customerId == c.id }} Auftrag/Aufträge"
    }
    AlertDialog(
        onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false), modifier = Modifier.padding(24.dp).widthIn(min = 640.dp, max = 820.dp),
        title = { Text("Kunden zusammenführen") },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Welcher Kunde bleibt? Angebote, Aufträge und Rechnungsentwürfe der anderen gehen auf ihn über. " +
                    "Geschriebene Rechnungen bleiben beim Kunden, an den sie gingen (die Anschrift auf einer Rechnung darf sich nicht ändern) – " +
                    "ein Kunde mit geschriebenen Rechnungen bleibt deshalb bestehen.", style = MaterialTheme.typography.bodySmall)
                if (pcNew > 0) Text("$pcNew am PC neu angelegte Kunden sind nicht dabei – sie lassen sich einfach verwerfen.", color = K.colors.warning, style = MaterialTheme.typography.bodySmall)
                for (c in chosen) Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(keep == c.id, { keep = c.id })
                    Column(Modifier.weight(1f)) {
                        Text(c.name + (c.customerNumber?.let { " ($it)" } ?: ""), fontWeight = FontWeight.Medium)
                        Text(listOf(c.streetLine, c.postalCode + " " + c.city, c.phone, c.email).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                        Text(docs(c), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        },
        confirmButton = {
            Button({
                val k = keep ?: return@Button
                var given: List<String>? = null
                state.change { given = it.merge(k, chosen.map { c -> c.id } - k) }
                close(); state.selected = setOf(k)
                state.message = if (given == null) "Zusammenführen ging nicht – ein Kunde fehlt im Stand." else
                    "Zusammenführen vorgemerkt. Es geschieht am Tablet, sobald Sie die Änderungsdatei dort einspielen." +
                        (given!!.takeIf { it.isNotEmpty() }?.let { "\n\nDiese Änderungen an den zusammengeführten Kunden entfallen:\n" + it.joinToString("\n") { d -> "• $d" } } ?: "")
            }, enabled = keep != null && chosen.size >= 2) { Text("Zusammenführen") }
        },
        dismissButton = { TextButton(close) { Text("Abbrechen") } },
    )
}

// ================================================================================================ CSV import
@Composable
fun ImportDialog(state: VState) {
    val p = state.importPreview ?: return
    val take = remember(p) { mutableStateMapOf<Int, Boolean>().apply { p.rows.forEach { r -> put(r.line, r.importable && r.duplicates.isEmpty()) } } }
    var keepNumber by remember(p) { mutableStateOf(true) }
    val close = { state.importPreview = null }
    val n = p.rows.count { take[it.line] == true && it.importable }
    AlertDialog(
        onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false), modifier = Modifier.padding(24.dp).widthIn(min = 820.dp, max = 1100.dp),
        title = { Text("Kunden aus CSV übernehmen – Vorschau") },
        text = {
            Column(Modifier.heightIn(max = 600.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${p.rows.size} Zeilen gelesen (Trennzeichen „${if (p.separator == '\t') "Tab" else p.separator.toString()}“, ${p.charset}). " +
                    "Übernommen werden neue Kunden; die Kundennummer vergibt das Tablet. Mögliche Doppelte sind zunächst abgewählt.",
                    style = MaterialTheme.typography.bodySmall)
                if (p.unknownColumns.isNotEmpty()) Text("Nicht verwendete Spalten: ${p.unknownColumns.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(keepNumber, { keepNumber = it }); Text("Alte Kundennummer aus der Datei in die Notiz schreiben") }
                Divider()
                for (r in p.rows) {
                    Row(verticalAlignment = Alignment.Top) {
                        Checkbox(take[r.line] == true && r.importable, { take[r.line] = it }, enabled = r.importable)
                        Column(Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Zeile ${r.line}: " + r.form.name.ifBlank { "(ohne Namen)" }, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                                when {
                                    !r.importable -> StatusLabel(Status.OVERDUE, "geht nicht")
                                    r.duplicates.isNotEmpty() -> StatusLabel(Status.OPEN, "doppelt?")
                                    r.asDraft -> StatusLabel(Status.DRAFT, "als Entwurf")
                                    else -> StatusLabel(Status.PAID, "vollständig")
                                }
                            }
                            Text(listOf(listOf(r.form.street, r.form.houseNumber).filter { it.isNotBlank() }.joinToString(" "), r.form.postalCode + " " + r.form.city, r.form.phone, r.form.email)
                                .filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                            (r.blockers + r.duplicates.map { "Gibt es schon? $it" } + r.missing.takeIf { it.isNotEmpty() }?.let { listOf("Fehlt: " + it.joinToString(", ")) }.orEmpty() + r.hints)
                                .forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = if (it in r.blockers) MaterialTheme.colorScheme.error else K.colors.warning) }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button({
                state.change { s ->
                    for (r in p.rows.filter { take[it.line] == true && it.importable }) {
                        val f = if (keepNumber && r.oldNumber.isNotBlank()) r.form.copy(notes = listOf(r.form.notes, "Alte Kundennummer: ${r.oldNumber}").filter { it.isNotBlank() }.joinToString("\n")) else r.form
                        s.create(Entity.CUSTOMER, f.values(r.asDraft))
                    }
                }
                close(); state.message = "$n Kunde(n) übernommen. Sie stehen in der Liste als „neu am PC“ und gehen mit der nächsten Änderungsdatei ans Tablet."
            }, enabled = n > 0) { Text("$n übernehmen") }
        },
        dismissButton = { TextButton(close) { Text("Abbrechen") } },
    )
}
