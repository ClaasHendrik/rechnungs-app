package de.chc.kontor.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.chc.kontor.desktop.BuildInfo
import de.chc.kontor.desktop.changes.ChangeFile
import de.chc.kontor.desktop.changes.ChangeSession
import de.chc.kontor.desktop.changes.Entity
import de.chc.kontor.desktop.changes.PcDevice
import de.chc.kontor.desktop.changes.PendingStore
import de.chc.kontor.desktop.changes.RecordEdit
import de.chc.kontor.desktop.changes.TabletSimulator
import de.chc.kontor.desktop.changes.Values
import de.chc.kontor.desktop.platform.Scanner
import de.chc.rechnung.belege.Belege
import de.chc.rechnung.belege.ExpenseCategory
import de.chc.rechnung.belege.PaidWith
import de.chc.rechnung.data.Customer
import de.chc.rechnung.domain.PostalDirectory
import de.chc.rechnung.domain.Validation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.format.DateTimeFormatter

// ================================================================================================ badges
/** „geändert – noch nicht am Tablet“ / „neu – Nummer folgt“ / „gesendet – wartet aufs Tablet“. */
@Composable
fun ChangeBadge(state: AppState, entity: Entity, id: Long) {
    @Suppress("UNUSED_VARIABLE") val tick = state.changeTick
    val r = state.session?.recordFor(entity, id) ?: return
    StatusLabel(Status.CONFIRMED, badgeText(r, entity))
}

fun badgeText(r: RecordEdit, entity: Entity): String = when {
    r.sentIn != null -> "gesendet – wartet aufs Tablet"
    r.isNew && entity == Entity.CUSTOMER -> "neu – Nummer folgt"
    r.isNew -> "neu – noch nicht am Tablet"
    else -> "geändert – noch nicht am Tablet"
}

// ================================================================================================ top band
/** Level B part of the data band: pending count and the way to the change file. */
@Composable
fun PendingChip(state: AppState) {
    @Suppress("UNUSED_VARIABLE") val tick = state.changeTick
    val s = state.session ?: return
    val n = s.pending.unsent
    if (n == 0 && s.pending.count == 0) return
    OutlinedButton({ state.area = Area.CHANGES }) {
        Text(if (n > 0) "$n ${if (n == 1) "Änderung" else "Änderungen"} fürs Tablet" else "Änderungen gesendet")
    }
}

// ================================================================================================ customers
private data class CustomerForm(
    val name: String = "", val street: String = "", val houseNumber: String = "", val noHouseNumber: Boolean = false,
    val postalCode: String = "", val city: String = "", val country: String = "Deutschland", val email: String = "",
    val phone: String = "", val vatId: String = "", val buyerReference: String = "", val notes: String = "",
    val postalConfirmed: String = "", val isDraft: Boolean = false,
) {
    fun postalError() = Validation.postalCode(postalCode, country)
    fun postalResult() = PostalDirectory.check(country, postalCode, city)
    fun postalConfirmedNow() = postalConfirmed.isNotEmpty() && postalConfirmed == PostalDirectory.confirmationKey(country, postalCode, city)
    fun postalProblem(): String? = PostalDirectory.message(postalResult(), postalCode).takeUnless { postalConfirmedNow() }
    /** What's missing for a complete customer (tablet 0.9.5 rules, weight COMPLETENESS). */
    fun missing(): List<String> = listOfNotNull(
        "Straße".takeIf { street.isBlank() },
        "Hausnummer (oder „Keine Hausnummer“)".takeIf { houseNumber.isBlank() && !noHouseNumber },
        "PLZ".takeIf { postalCode.isBlank() && Validation.country(country).postalRule != null },
        "Ort".takeIf { city.isBlank() },
    )

    fun values(draft: Boolean): Map<String, Any?> {
        val plz = postalCode.trim().uppercase()
        val keep = postalConfirmed.isNotEmpty() && postalConfirmed == PostalDirectory.confirmationKey(country, plz, city.trim()) &&
            PostalDirectory.check(country, plz, city.trim()).let { it is PostalDirectory.Result.Mismatch || it is PostalDirectory.Result.UnknownPostalCode }
        return mapOf(
            "name" to name.trim(), "street" to street.trim(), "houseNumber" to houseNumber.trim(),
            "noHouseNumber" to (noHouseNumber && houseNumber.isBlank()), "postalCode" to plz, "city" to city.trim(), "country" to country,
            "email" to email.trim(), "phone" to Validation.internationalPhone(phone, country), "vatId" to vatId.trim().uppercase(),
            "buyerReference" to buyerReference.trim(), "notes" to notes, "isDraft" to draft,
            "postalConfirmed" to if (keep) postalConfirmed else "",
        )
    }

    companion object {
        fun of(c: Customer) = CustomerForm(c.name, c.street, c.houseNumber, c.noHouseNumber, c.postalCode, c.city,
            Validation.country(c.country).name.takeIf { it != "Anderes Land" } ?: c.country, c.email, c.phone, c.vatId,
            c.buyerReference, c.notes, c.postalConfirmed, c.isDraft)
    }
}

/** „Bearbeiten“ / „Neuer Kunde“ – same rules as the tablet's customer form (0.9.5, 722). */
@Composable
fun CustomerEditDialog(state: AppState) {
    val id = state.editCustomer ?: return
    val logic = state.logic ?: return
    val session = state.session ?: return
    val existing = if (id != 0L) logic.stand.data.customerById[id] else null
    val isNew = id == 0L
    val pcCreated = id < 0
    var f by remember(id) { mutableStateOf(existing?.let { CustomerForm.of(it) } ?: CustomerForm()) }
    var tried by remember(id) { mutableStateOf(false) }
    val close = { state.editCustomer = null }
    val mayDraft = isNew || pcCreated || existing?.isDraft == true
    fun save(draft: Boolean) {
        tried = true
        if (f.name.isBlank() || f.postalError() != null || f.postalProblem() != null) return
        if (!draft && f.missing().isNotEmpty()) return
        val v = f.values(draft)
        state.change { s ->
            when {
                isNew -> { val t = s.create(Entity.CUSTOMER, v); state.selectedCustomer = -t.removePrefix("pc-").toLong() }
                pcCreated -> s.editCreated("pc-${-id}", v)
                else -> s.edit(Entity.CUSTOMER, id, v.filterKeys { it in ChangeSession.CUSTOMER_FIELDS })
            }
        }
        close()
    }
    AlertDialog(
        onDismissRequest = close, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false), modifier = Modifier.padding(24.dp).widthIn(min = 640.dp, max = 760.dp),
        title = { Text(if (isNew) "Neuer Kunde" else "Kunde bearbeiten") },
        text = {
            Column(Modifier.heightIn(max = 620.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Die Änderung gilt sofort hier am PC und geht mit der nächsten Änderungsdatei ans Tablet." +
                    if (isNew) " Die Kundennummer vergibt das Tablet." else "",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextIn("Name *", f.name, { f = f.copy(name = it) }, error = if (tried && f.name.isBlank()) "bitte eintragen" else null)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextIn("Straße", f.street, { f = f.copy(street = it) }, Modifier.weight(3f))
                    TextIn("Hausnummer", f.houseNumber, { f = f.copy(houseNumber = it) }, Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(f.noHouseNumber, { f = f.copy(noHouseNumber = it) }); Text("Keine Hausnummer (z. B. Hof, „Am Sportplatz“)")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextIn("PLZ", f.postalCode, { plz ->
                        f = f.copy(postalCode = plz).let { n -> PostalDirectory.autoFill(n.country, plz, n.city)?.let { n.copy(city = it) } ?: n }
                    }, Modifier.weight(1f), error = f.postalError())
                    TextIn("Ort", f.city, { f = f.copy(city = it) }, Modifier.weight(2f))
                    TextIn("Land", f.country, { f = f.copy(country = it) }, Modifier.weight(1.2f))
                }
                val sugg = PostalDirectory.suggestions(f.country, f.postalCode).filterNot { PostalDirectory.fits(f.city, it) }
                if (f.city.isBlank() && sugg.size > 1) FlowRowChips(sugg) { f = f.copy(city = it) }
                f.postalProblem()?.let { msg ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(msg, color = K.colors.warning)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            sugg.take(3).forEach { p -> OutlinedButton({ f = f.copy(city = p) }) { Text(p) } }
                            TextButton({ f = f.copy(postalConfirmed = PostalDirectory.confirmationKey(f.country, f.postalCode, f.city)) }) { Text("Meine Eingabe ist richtig") }
                        }
                    }
                }
                if (f.postalConfirmedNow()) Text("✓ Adresse von Ihnen bestätigt.", style = MaterialTheme.typography.bodySmall, color = K.colors.success)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextIn("E-Mail", f.email, { f = f.copy(email = it) }, Modifier.weight(1f), warning = Validation.emailWarning(f.email))
                    TextIn("Telefon", f.phone, { f = f.copy(phone = it) }, Modifier.weight(1f), warning = Validation.phoneWarning(f.phone))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextIn("USt-IdNr.", f.vatId, { f = f.copy(vatId = it) }, Modifier.weight(1f))
                    TextIn("Leitweg-ID / Referenz", f.buyerReference, { f = f.copy(buyerReference = it) }, Modifier.weight(1f))
                }
                TextIn("Notizen", f.notes, { f = f.copy(notes = it) }, singleLine = false)
                if (!isNew) Text("Kundennummer, Art (privat/gewerblich) und Steuerangaben ändern Sie am Tablet.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val missing = f.missing()
                if (tried && missing.isNotEmpty()) Text(
                    "Noch offen: ${missing.joinToString(", ")}." + if (mayDraft) " Sie können den Kunden als Entwurf speichern und später vervollständigen." else " Bitte ergänzen.",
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

@Composable
fun TextIn(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier.fillMaxWidth(),
           error: String? = null, warning: String? = null, singleLine: Boolean = true) {
    OutlinedTextField(value, onChange, modifier, label = { Text(label) }, singleLine = singleLine, isError = error != null,
        minLines = if (singleLine) 1 else 2,
        supportingText = (error ?: warning)?.let { t -> { Text(t, color = if (error != null) MaterialTheme.colorScheme.error else K.colors.warning) } })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRowChips(items: List<String>, onPick: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { items.forEach { p -> OutlinedButton({ onPick(p) }) { Text(p) } } }
}

/** Buttons on the customer detail. */
@Composable
fun CustomerEditActions(state: AppState, c: Customer) {
    if (state.session == null) return
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton({ state.editCustomer = c.id }) { Icon(Icons.Outlined.Edit, null); Spacer(Modifier.width(6.dp)); Text("Bearbeiten") }
        if (c.id < 0) TextButton({ state.change { it.discard("customer:pc-${-c.id}") }; state.selectedCustomer = null }) {
            Icon(Icons.Outlined.Delete, null); Spacer(Modifier.width(4.dp)); Text("Neuen Kunden verwerfen")
        }
    }
}

// ================================================================================================ internal note
/** Internal note – readable everywhere, editable on the PC (Level B); never on the document. */
@Composable
fun InternalNoteEditor(state: AppState, entity: Entity, id: Long, note: String?) {
    var editing by remember(entity, id) { mutableStateOf(false) }
    var text by remember(entity, id, note) { mutableStateOf(note.orEmpty()) }
    if (state.session == null) { InternalNoteCard(note); return }
    if (!editing && note.isNullOrBlank()) {
        TextButton({ editing = true }) { Icon(Icons.Outlined.Add, null); Spacer(Modifier.width(4.dp)); Text("Interne Notiz hinzufügen") }
        return
    }
    Card(title = "Interne Notiz") {
        if (editing) {
            OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), minLines = 3)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ state.change { it.edit(entity, id, mapOf("internalNote" to text.trim())) }; editing = false }) { Text("Speichern") }
                TextButton({ text = note.orEmpty(); editing = false }) { Text("Abbrechen") }
            }
        } else {
            Text(note.orEmpty())
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton({ editing = true }) { Icon(Icons.Outlined.Edit, null); Spacer(Modifier.width(4.dp)); Text("Bearbeiten") }
                ChangeBadge(state, entity, id)
            }
        }
        Text("Nur für Sie – erscheint nie auf dem Dokument, im PDF oder im Export.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ================================================================================================ receipts
private data class ReceiptForm(
    val date: String = "", val supplier: String = "", val gross: String = "", val taxRate: String = "STANDARD",
    val category: String = ExpenseCategory.OTHER.name, val paidWith: String = PaidWith.CASH.name,
    val receiptNumber: String = "", val note: String = "", val fileName: String? = null,
) {
    fun values(): Map<String, Any?> = mapOf(
        "date" to Values.parseDate(date), "supplier" to supplier.trim(), "gross" to Values.parseMoney(gross), "taxRate" to taxRate,
        "category" to category, "paidWith" to paidWith, "receiptNumber" to receiptNumber.trim(), "note" to note.trim(), "fileName" to fileName,
    )
    fun errors(): Map<String, String> = buildMap {
        if (Values.parseDate(date) == null) put("date", "Datum wie 08.12.2026")
        if (supplier.isBlank()) put("supplier", "bitte eintragen")
        val g = Values.parseMoney(gross)?.toBigDecimal()
        if (g == null || g.signum() <= 0) put("gross", "Betrag wie 12,50")
    }
}

/** Edit an existing receipt, or turn an incoming file into a new one. Booking changes after an export need a reason. */
@Composable
fun ReceiptDialog(state: AppState, platform: Platform) {
    val incoming = state.receiptForm
    val editId = state.editExpense
    if (incoming == null && editId == null) return
    val logic = state.logic ?: return
    val session = state.session ?: return
    val existing = editId?.let { id -> logic.stand.data.expenses.firstOrNull { it.id == id } }
    val original = editId?.takeIf { it > 0 }?.let { id -> session.original.data.expenses.firstOrNull { it.id == id } }
    val key = incoming ?: editId
    var f by remember(key) {
        mutableStateOf(existing?.let { e ->
            ReceiptForm(Values.dateText(e.date.toString()), e.supplier, Values.moneyText(Values.toJson(e.gross)), e.taxRate.name, e.category,
                e.paidWith, e.receiptNumber, e.note, e.fileName)
        } ?: ReceiptForm(date = state.today.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))))
    }
    var newFile by remember(key) { mutableStateOf<Pair<String, ByteArray>?>(incoming?.let { it.name to it.bytes }) }
    var reason by remember(key) { mutableStateOf("") }
    var tried by remember(key) { mutableStateOf(false) }
    val close = { if (incoming != null) state.later() else state.editExpense = null }
    val locked = original?.exportedAt != null
    fun bookingChanged(): Boolean {
        val o = original ?: return false
        val v = f.values() + (if (newFile != null) mapOf("fileName" to "neu") else emptyMap())
        return ChangeSession.BOOKING_FIELDS.any { k -> k in v && (v[k] ?: "").toString() != (Values.get(o, k) ?: "").toString() }
    }
    fun save() {
        tried = true
        if (f.errors().isNotEmpty()) return
        if (locked && bookingChanged() && reason.isBlank()) return
        state.change { s ->
            val file = newFile?.let { (n, b) -> s.storeFile(n, b) }
            val v = f.values().let { if (file != null) it + ("fileName" to file) else it }
            when {
                incoming != null -> { val t = s.create(Entity.EXPENSE, v); state.selectedExpense = -t.removePrefix("pc-").toLong() }
                editId != null && editId < 0 -> s.editCreated("pc-${-editId}", v)
                editId != null -> s.edit(Entity.EXPENSE, editId, v, reason)
            }
        }
        if (incoming != null) state.incomingDone(incoming) else state.editExpense = null
    }
    val err = if (tried) f.errors() else emptyMap()
    AlertDialog(
        onDismissRequest = close, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false), modifier = Modifier.padding(24.dp).widthIn(min = 760.dp, max = 1000.dp),
        title = { Text(if (incoming != null) "Neuer Beleg" + (if (state.receiptInbox.size > 1) " (1 von ${state.receiptInbox.size})" else "") else "Beleg bearbeiten") },
        text = {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f).heightIn(max = 600.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (incoming != null) Text("Aus: ${incoming.source} · ${incoming.name}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextIn("Datum *", f.date, { f = f.copy(date = it) }, Modifier.weight(1f), error = err["date"])
                        TextIn("Betrag (€) *", f.gross, { f = f.copy(gross = it) }, Modifier.weight(1f), error = err["gross"])
                    }
                    TextIn("Lieferant *", f.supplier, { f = f.copy(supplier = it) }, error = err["supplier"])
                    Text("MwSt.-Satz", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Belege.RATES.forEach { r -> FilterChip(f.taxRate == r.name, { f = f.copy(taxRate = r.name) }, label = { Text("${(r.rate * 100).toInt()} %") }) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pick("Kategorie", ExpenseCategory.entries.map { it.name to it.label }, f.category, Modifier.weight(1f)) { f = f.copy(category = it) }
                        Pick("Bezahlt mit", PaidWith.entries.map { it.name to it.label }, f.paidWith, Modifier.weight(1f)) { f = f.copy(paidWith = it) }
                    }
                    TextIn("Belegnummer", f.receiptNumber, { f = f.copy(receiptNumber = it) })
                    TextIn("Notiz", f.note, { f = f.copy(note = it) })
                    if (incoming == null) OutlinedButton({ platform.pickReceiptFiles(false).firstOrNull()?.let { newFile = it.name to it.readBytes() } }) {
                        Icon(Icons.Outlined.AttachFile, null); Spacer(Modifier.width(6.dp)); Text(if (f.fileName == null && newFile == null) "Foto/PDF anhängen…" else "Andere Datei wählen…")
                    }
                    if (locked) {
                        Text("Dieser Beleg ist schon an den Steuerberater gegangen. Datum, Lieferant, Betrag, Steuersatz, Kategorie, Zahlungsart, " +
                            "Belegnummer und Datei ändern Sie nur mit Begründung – das Tablet hält die Korrektur fest.",
                            style = MaterialTheme.typography.bodySmall, color = K.colors.warning)
                        if (bookingChanged()) TextIn("Begründung der Korrektur *", reason, { reason = it },
                            error = if (tried && reason.isBlank()) "bitte kurz begründen" else null)
                    }
                }
                Column(Modifier.weight(1f).heightIn(max = 600.dp)) {
                    val bytes = newFile?.second ?: f.fileName?.let { n -> logic.stand.file("belege/$n") ?: session.file(n) }
                    val name = newFile?.first ?: f.fileName
                    if (bytes != null && name != null) ImageOrPdf(bytes, name) else EmptyHint("Kein Foto / keine Datei.")
                }
            }
        },
        confirmButton = { Button({ save() }) { Text(if (incoming != null) "Als Beleg speichern" else "Speichern") } },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (incoming != null) {
                    TextButton({ state.incomingDone(incoming) }) { Text("Nicht übernehmen") }
                    TextButton(close) { Text("Später") }
                } else TextButton(close) { Text("Abbrechen") }
            }
        },
    )
}

@Composable
fun Pick(label: String, options: List<Pair<String, String>>, value: String, modifier: Modifier = Modifier, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        OutlinedButton({ open = true }, Modifier.fillMaxWidth()) { Text(options.firstOrNull { it.first == value }?.second ?: value, Modifier.weight(1f)) }
        DropdownMenu(open, { open = false }) {
            options.forEach { (k, l) -> DropdownMenuItem(text = { Text(l) }, onClick = { onPick(k); open = false }) }
        }
    }
}

/** The four receipt ways: pick a file, drag & drop, watched folder, scan. */
@Composable
fun ReceiptIntakeCard(state: AppState, platform: Platform) {
    if (state.session == null) return
    val scope = rememberCoroutineScope()
    var scanning by remember { mutableStateOf(false) }
    Card(title = "Neuer Beleg") {
        Text("Datei wählen, Datei hierher ins Fenster ziehen, Ordner überwachen lassen oder direkt scannen. Der Beleg geht mit der nächsten Änderungsdatei ans Tablet.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ state.addIncoming(platform.pickReceiptFiles(true).map { IncomingFile(it.name, it.readBytes(), "Datei") }) }) {
                Icon(Icons.Outlined.AttachFile, null); Spacer(Modifier.width(6.dp)); Text("Datei wählen…")
            }
            OutlinedButton({
                if (!Scanner.available) state.message = Scanner.unavailableText()
                else if (!scanning) {
                    scanning = true
                    scope.launch {
                        val stamp = java.time.LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmmss"))
                        val r = withContext(Dispatchers.IO) { Scanner.scan(state.store.tmpDir, stamp) }
                        scanning = false
                        when (r) {
                            is Scanner.Result.Ok -> state.addIncoming(listOf(IncomingFile(r.fileName, r.bytes, "Scanner")))
                            is Scanner.Result.Failed -> state.message = r.message
                        }
                    }
                }
            }) { Icon(Icons.Outlined.DocumentScanner, null); Spacer(Modifier.width(6.dp)); Text(if (scanning) "Scanne …" else "Scannen") }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(state.watchFolder?.let { "Überwachter Ordner: $it" } ?: "Kein Ordner überwacht.", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            TextButton({ platform.pickFolder("Ordner für neue Belege")?.let { state.setWatchFolder(it); state.pollWatchFolder() } }) {
                Icon(Icons.Outlined.FolderOpen, null); Spacer(Modifier.width(4.dp)); Text(if (state.watchFolder == null) "Ordner überwachen…" else "Anderer Ordner…")
            }
            if (state.watchFolder != null) TextButton({ state.setWatchFolder(null) }) { Text("Nicht mehr überwachen") }
        }
        if (state.receiptInbox.isNotEmpty()) {
            Text("Noch nicht erfasst: ${state.receiptInbox.size}", style = MaterialTheme.typography.titleSmall)
            for (i in state.receiptInbox) ListRow(false, { state.receiptForm = i }) { TwoLines(i.name, "aus: ${i.source}"); Text("Erfassen →", color = MaterialTheme.colorScheme.primary) }
        }
    }
}

// ================================================================================================ locked pending changes
/** The backup password was changed on the tablet: the PC's open changes are still sealed with the old one. */
@Composable
fun PendingLockedDialog(state: AppState) {
    if (!state.pendingLocked) return
    var pw by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    var confirmWipe by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = {},
        title = { Text(if (confirmWipe) "Offene Änderungen wirklich verwerfen?" else "Offene Änderungen mit altem Passwort gesichert") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (confirmWipe) Text("Die Änderungen, die Sie am PC gemacht und noch nicht ans Tablet gegeben haben, gehen verloren.")
                else {
                    Text("Am Tablet wurde das Passwort der Datensicherung geändert. Ihre noch nicht gesendeten Änderungen am PC sind mit dem " +
                        "bisherigen Passwort gesichert. Geben Sie das bisherige Passwort ein, dann übernimmt Kontor sie.")
                    OutlinedTextField(pw, { pw = it; wrong = false }, Modifier.fillMaxWidth(), label = { Text("Bisheriges Passwort") }, singleLine = true,
                        isError = wrong, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
                    if (wrong) Text("Dieses Passwort passt nicht.", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            if (confirmWipe) Button({ state.wipePending() }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text("Verwerfen") }
            else Button({ wrong = !state.unlockPending(pw) }) { Text("Übernehmen") }
        },
        dismissButton = { TextButton({ confirmWipe = !confirmWipe }) { Text(if (confirmWipe) "Zurück" else "Passwort unbekannt – verwerfen…") } },
    )
}

// ================================================================================================ decision on a newer Stand
@Composable
fun DecisionDialog(state: AppState, platform: Platform) {
    if (!state.decisionDue) return
    val s = state.session ?: return
    var confirmDrop by remember { mutableStateOf(false) }
    val base = runCatching { java.time.LocalDateTime.parse(s.pending.base.createdAt).format(DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm")) }
        .getOrDefault(s.pending.base.createdAt)
    AlertDialog(
        onDismissRequest = {},
        title = { Text(if (confirmDrop) "Änderungen wirklich verwerfen?" else "Neuer Stand – Ihre Änderungen sind noch nicht am Tablet") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (confirmDrop) Text("${s.pending.unsent} Änderungen vom PC gehen verloren. Das lässt sich nicht rückgängig machen.")
                else {
                    Text("Sie haben am PC ${s.pending.unsent} ${if (s.pending.unsent == 1) "Änderung" else "Änderungen"} auf Basis des Stands vom $base gemacht. " +
                        "Jetzt ist ein neuerer Stand geöffnet. Was soll damit passieren?")
                    for (r in s.pending.records.filter { it.sentIn == null }.take(8)) Text("• " + s.describe(r), style = MaterialTheme.typography.bodySmall)
                    Text("Senden: Änderungsdatei jetzt speichern und ans Tablet bringen – das Tablet prüft jede Angabe.\n" +
                        "Behalten: Änderungen auf den neuen Stand übertragen und später senden.\n" +
                        "Verwerfen: Änderungen löschen.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = {
            if (confirmDrop) Button({ state.change { it.dropAll() }; state.decisionDue = false }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text("Verwerfen") }
            else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({
                    var dropped = emptyList<String>()
                    state.change { dropped = it.rebase() }
                    state.decisionDue = false
                    if (dropped.isNotEmpty()) state.message = "Am Tablet inzwischen gelöscht, daher nicht übernommen:\n" + dropped.joinToString("\n") { "• $it" }
                }) { Text("Behalten") }
                Button({ if (saveChangeFile(state, platform)) state.decisionDue = false }) { Text("Senden…") }
            }
        },
        dismissButton = { TextButton({ confirmDrop = !confirmDrop }) { Text(if (confirmDrop) "Zurück" else "Verwerfen…") } },
    )
}

/** Writes the change file (encrypted with the Stand's password) and lets the user save it. True when saved. */
fun saveChangeFile(state: AppState, platform: Platform): Boolean {
    val s = state.session ?: return false
    if (s.pending.isEmpty) { state.message = "Es gibt keine Änderungen fürs Tablet."; return false }
    return try {
        val w = ChangeFile.write(s, PcDevice.label(), "Kontor ${BuildInfo.APP} ${BuildInfo.VERSION}", state.standPassword)
        val f = platform.saveBytes(w.fileName, w.bytes) ?: return false
        state.lastChangeFile = w.bytes
        state.change { it.markSent(w.id) }
        // Logged on this PC only: forwarding it would put a new line "for the tablet" after every save.
        state.logLocally("Änderungsdatei gespeichert (PC)", "${w.fileName} → ${f.absolutePath} · ${w.changes} Änderungen", w.bytes)
        state.message = "Änderungsdatei gespeichert:\n${f.absolutePath}\n\nBringen Sie sie wie den Stand zum Tablet und spielen Sie sie dort unter " +
            "Optionen → PC → „Änderungen vom PC übernehmen“ ein. Danach einen neuen Stand fürs Büro bereitstellen."
        true
    } catch (e: Exception) {
        state.message = "Die Änderungsdatei konnte nicht geschrieben werden: ${e.message}"; false
    }
}

// ================================================================================================ Änderungen screen
@Composable
fun ChangesScreen(state: AppState, platform: Platform) {
    @Suppress("UNUSED_VARIABLE") val tick = state.changeTick
    val s = state.session ?: return
    val p = s.pending
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScreenTitle("Änderungen fürs Tablet", when {
            p.count == 0 && p.logLines.isEmpty() -> "Keine offenen Änderungen"
            else -> "${p.unsent} noch nicht gesendet · ${p.count} insgesamt"
        }) {
            Button({ saveChangeFile(state, platform) }, enabled = !p.isEmpty,
                colors = ButtonDefaults.buttonColors(containerColor = K.colors.accentFill, contentColor = K.colors.onAccent)) {
                Icon(Icons.Outlined.Save, null); Spacer(Modifier.width(6.dp)); Text("Änderungsdatei speichern…")
            }
        }
        ScreenHelp(state, "Was Sie am PC ändern, gilt hier sofort. Ans Tablet kommt es mit der Änderungsdatei – das Tablet prüft jede Angabe und hat bei Widersprüchen das letzte Wort.")
        Card(title = "Offen") {
            if (p.records.isEmpty() && p.exportedIds.isEmpty() && p.exportedTempIds.isEmpty() && p.logLines.isEmpty())
                Text("Nichts offen. Ändern können Sie Kunden (Kontaktdaten, neue Kunden), interne Notizen und Belege.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            for (r in p.records.sortedBy { it.at }) ListRow(false, { jump(state, r) }) {
                TwoLines(s.describe(r), fieldSummary(r) + (if (r.reason.isNotBlank()) " · Begründung: ${r.reason}" else ""))
                StatusLabel(Status.CONFIRMED, badgeText(r, r.entity))
                TextButton({ state.change { it.discard(r.key) } }) { Text("Verwerfen") }
            }
            if (p.exportedIds.isNotEmpty() || p.exportedTempIds.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
                TwoLines("${p.exportedIds.size + p.exportedTempIds.size} Beleg(e) am PC an den Steuerberater gegeben", "Das Tablet sperrt sie dann wie eigene exportierte Belege.")
            }
            if (p.logLines.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
                TwoLines("${p.logLines.size} Zeilen Export-Protokoll", "Drucken, Speichern, Versenden am PC – das Tablet nimmt sie in sein Protokoll auf.")
            }
            if (!p.isEmpty) TextButton({ state.change { it.discardAll() } }) { Text("Alle offenen Änderungen verwerfen") }
        }
        Card(title = "So kommt es ans Tablet") {
            Text("1. „Änderungsdatei speichern…“ – z. B. auf den USB-Stick oder in den Ordner, den Sie für den Stand nutzen.\n" +
                "2. Am Tablet: Optionen → PC → „Änderungen vom PC übernehmen“ und die Datei wählen.\n" +
                "3. Am Tablet einen neuen Stand fürs Büro bereitstellen und hier öffnen. Dann sehen Sie, was übernommen wurde.",
                style = MaterialTheme.typography.bodyMedium)
            Text("Die Datei ist mit dem Passwort Ihrer Datensicherung verschlüsselt.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val settings = state.stand?.settings
        if (settings != null && TabletSimulator.isTest(settings.businessName)) SimulatorCard(state, platform) { state.simRun = it }
    }
    state.simRun?.let { SimulatorDialog(state, it) { state.simRun = null } }
}

private fun fieldSummary(r: RecordEdit): String = r.fields.entries.take(4).joinToString(" · ") { (k, e) ->
    val v = when (k) {
        "gross" -> Values.moneyText(e.new) + " €"; "date" -> Values.dateText(e.new)
        "isDraft" -> if (e.new == true) "Entwurf" else "vollständig"; "noHouseNumber" -> if (e.new == true) "ja" else "nein"
        "postalConfirmed" -> if ((e.new as? String).isNullOrBlank()) "–" else "ja"
        "fileName" -> "neue Datei"; "taxRate" -> Belege.RATES.firstOrNull { it.name == e.new }?.let { "${(it.rate * 100).toInt()} %" } ?: e.new.toString()
        "category" -> ExpenseCategory.parse(e.new.toString()).label; "paidWith" -> PaidWith.parse(e.new.toString()).label
        else -> (e.new ?: "").toString().ifBlank { "(leer)" }
    }
    ChangeSession.label(k) + ": " + v.take(60)
} + if (r.fields.size > 4) " · …" else ""

private fun jump(state: AppState, r: RecordEdit) {
    val id = r.id ?: -(r.tempId!!.removePrefix("pc-").toLong())
    when (r.entity) {
        Entity.CUSTOMER -> state.goCustomer(id)
        Entity.EXPENSE -> { state.area = Area.BELEGE; state.selectedExpense = id }
        Entity.INVOICE -> state.goInvoice(id)
        Entity.OFFER -> state.goOffer(id)
        Entity.ORDER -> state.goOrder(id)
    }
}

// ================================================================================================ TEST tablet simulator
class SimRun(val sim: TabletSimulator, val content: ChangeFile.Content, val steps: List<TabletSimulator.Step>)

@Composable
private fun SimulatorCard(state: AppState, platform: Platform, onRun: (SimRun) -> Unit) {
    var conflict by remember { mutableStateOf(false) }
    Card(title = "TEST-Tablet-Simulator") {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.Science, null, tint = K.colors.warning)
            Text("Nur für Testdaten (Firmenname beginnt mit „TEST“). Spielt eine Änderungsdatei so ein, wie es das Tablet tun wird, " +
                "und öffnet danach den neuen Stand – zum Ausprobieren des ganzen Wegs ohne Tablet.", style = MaterialTheme.typography.bodySmall)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(conflict, { conflict = it })
            Text("Konflikt nachstellen: Das Tablet hat dieselben Textfelder inzwischen selbst geändert")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ startSim(state, state.lastChangeFile, conflict)?.let(onRun) }, enabled = state.lastChangeFile != null) { Text("Zuletzt gespeicherte Änderungsdatei einspielen") }
            OutlinedButton({ platform.pickChangeFile()?.let { f -> startSim(state, f.readBytes(), conflict)?.let(onRun) } }) { Text("Änderungsdatei wählen…") }
        }
    }
}

/** Prepares a simulator run. With [conflict] the simulated tablet first changes every text field of the file itself. */
internal fun startSim(state: AppState, fileBytes: ByteArray?, conflict: Boolean): SimRun? {
    val bytes = state.standBytes ?: return null.also { state.message = "Der Stand liegt nicht mehr im Speicher – bitte neu öffnen." }
    fileBytes ?: return null
    val pw = state.standPassword
    return try {
        val content = ChangeFile.read(fileBytes, pw)
        var standBytes = bytes
        if (conflict) {
            val stand = state.session!!.original
            val dir = File(state.store.tmpDir, "sim-tablet-" + System.nanoTime())
            val tablet = ChangeSession(stand, PendingStore(dir), "tablet-sim")
            var any = false
            for (ch in content.changes.filter { it.op == "update" }) {
                val entity = Entity.entries.first { it.json == ch.entity }
                val texts = ch.fields.keys.filter { k -> k != "postalConfirmed" && k != "fileName" && k != "postalCode" && (ch.fields[k]?.old is String || ch.fields[k]?.new is String) && !k.endsWith("Rate") && k !in setOf("date", "gross", "category", "paidWith", "taxRate") }
                if (texts.isNotEmpty()) { any = tablet.edit(entity, ch.id!!, texts.associateWith { "TEST Tablet-Änderung" }) || any }
            }
            if (!any) { state.message = "In dieser Änderungsdatei gibt es kein Textfeld eines vorhandenen Eintrags – dafür lässt sich kein Konflikt nachstellen."; return null }
            val w = ChangeFile.write(tablet, "TEST-Tablet", "Simulator", pw)
            standBytes = TabletSimulator(bytes, pw, state.store.tmpDir).apply(ChangeFile.read(w.bytes, pw), emptySet()).standBytes
            dir.deleteRecursively()
        }
        val sim = TabletSimulator(standBytes, pw, state.store.tmpDir)
        SimRun(sim, content, sim.analyze(content))
    } catch (e: ChangeFile.NotAChangeFile) {
        state.message = e.message; null
    } catch (e: Exception) {
        state.message = "Der Simulator konnte die Datei nicht einspielen: ${e.message}"; null
    }
}

@Composable
private fun SimulatorDialog(state: AppState, run: SimRun, close: () -> Unit) {
    val takePc = remember(run) { mutableStateMapOf<String, Boolean>() }
    AlertDialog(
        onDismissRequest = close, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false), modifier = Modifier.padding(24.dp).widthIn(min = 720.dp, max = 960.dp),
        title = { Text("TEST-Tablet: Änderungen vom PC übernehmen") },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("So würde das Tablet die Datei einspielen. Bei einem Konflikt entscheiden Sie pro Feld.", style = MaterialTheme.typography.bodySmall)
                for (st in run.steps) {
                    val what = when (st.kind) {
                        TabletSimulator.Kind.APPLY -> "wird übernommen"; TabletSimulator.Kind.SAME -> "schon gleich"
                        TabletSimulator.Kind.CONFLICT -> "Konflikt"; TabletSimulator.Kind.DELETED -> "am Tablet gelöscht – verworfen"
                        TabletSimulator.Kind.CREATE -> "wird neu angelegt"; TabletSimulator.Kind.EXPORTED -> "Sperre wie exportiert"
                        TabletSimulator.Kind.LOG -> "ins Protokoll"
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(st.title + (st.field?.let { " · " + ChangeSession.label(it) } ?: ""), Modifier.weight(1f))
                        StatusLabel(if (st.kind == TabletSimulator.Kind.CONFLICT) Status.OVERDUE else Status.INFO, what)
                    }
                    if (st.kind == TabletSimulator.Kind.CONFLICT) {
                        val k = "${st.seq}:${st.field}"
                        Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(takePc[k] != true, { takePc[k] = false }); Text("Tablet behalten: „${st.tabletValue ?: ""}“", Modifier.weight(1f))
                            RadioButton(takePc[k] == true, { takePc[k] = true }); Text("PC übernehmen: „${st.pcValue ?: ""}“", Modifier.weight(1f))
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button({
                try {
                    val r = run.sim.apply(run.content, takePc.filterValues { it }.keys)
                    close()
                    state.openBytes(r.fileName, r.standBytes, state.standPassword)
                    val after = state.message
                    state.message = "TEST-Tablet hat eingespielt und einen neuen Stand erzeugt:\n" + r.summary.joinToString("\n") { "• $it" } +
                        (after?.let { "\n\n$it" } ?: "")
                } catch (e: Exception) {
                    state.message = "Der Simulator ist gescheitert: ${e.message}"; close()
                }
            }) { Text("Einspielen und neuen Stand öffnen") }
        },
        dismissButton = { TextButton(close) { Text("Abbrechen") } },
    )
}
