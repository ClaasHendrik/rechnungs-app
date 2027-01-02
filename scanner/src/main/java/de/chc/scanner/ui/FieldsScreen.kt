package de.chc.scanner.ui

import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.selection.toggleable
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import de.chc.rechnung.ui.components.FieldPair
import de.chc.rechnung.ui.components.FitText
import de.chc.scanner.core.Fields
import de.chc.scanner.core.Fields.Role
import de.chc.verbund.ScannerHandover
import de.chc.verbund.ScannerHandover.Art
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

val Art.label: String get() = when (this) {
    Art.RECHNUNG_ALT -> "Eigene alte Rechnung"
    Art.BELEG -> "Beleg / Quittung"
    Art.KUNDEN -> "Kundenliste"
    Art.ARTIKEL -> "Preisliste"
}

private val dmy = DateTimeFormatter.ofPattern("dd.MM.yyyy")

/** ISO date → „TT.MM.JJJJ“ for the form, and back (lenient: „3.11.26“ works too). */
fun deDate(iso: String?): String = iso?.let { runCatching { LocalDate.parse(it).format(dmy) }.getOrNull() }.orEmpty()
fun isoDate(de: String): String? {
    val m = Regex("""^\s*(\d{1,2})\.(\d{1,2})\.(\d{2}|\d{4})\s*$""").find(de) ?: return null
    val (d, mo, y) = m.destructured
    return runCatching { LocalDate.of(if (y.length == 2) 2000 + y.toInt() else y.toInt(), mo.toInt(), d.toInt()).toString() }.getOrNull()
}
/** „1234.50“ ↔ „1234,50“ (German decimal comma in the form). */
fun deMoney(s: String?): String = s?.replace('.', ',').orEmpty()
fun plainMoney(de: String): String? = Fields.amounts(de.trim().let { if (Regex("""^-?\d+$""").matches(it)) "$it,00" else it })
    .firstOrNull()?.let { Fields.money(it) }

/** Editable copy of the header fields of a document suggestion. */
class DocForm(h: ScannerHandover) {
    var name by mutableStateOf(h.party?.name.orEmpty())
    var street by mutableStateOf(h.party?.street.orEmpty())
    var plz by mutableStateOf(h.party?.postalCode.orEmpty())
    var city by mutableStateOf(h.party?.city.orEmpty())
    var phone by mutableStateOf(h.party?.phone.orEmpty())
    var email by mutableStateOf(h.party?.email.orEmpty())
    var vatId by mutableStateOf(h.party?.vatId.orEmpty())
    var iban by mutableStateOf(de.chc.verbund.Iban.grouped(h.party?.iban.orEmpty()))
    /** The Kontor contact the user confirmed in the match card (M #48.2). */
    var contactId by mutableStateOf<Long?>(null)
    var number by mutableStateOf(h.number.orEmpty())
    var date by mutableStateOf(deDate(h.date))
    var serviceDate by mutableStateOf(deDate(h.serviceDate))
    var dueDate by mutableStateOf(deDate(h.dueDate))
    var net by mutableStateOf(deMoney(h.net))
    var gross by mutableStateOf(deMoney(h.gross))
    var paid by mutableStateOf(h.paid ?: false)
    var vat by mutableStateOf(h.vat)
    var lines by mutableStateOf(h.lines)

    fun result(art: Art, pages: Int, handwriting: Boolean) = ScannerHandover(
        art = art, pages = pages, handwriting = handwriting,
        party = name.trim().takeIf { it.isNotEmpty() }?.let {
            ScannerHandover.Party(it, street.trim(), plz.trim(), city.trim(), phone.trim(), email.trim(), vatId.trim(), iban.replace(" ", "").uppercase(), contactId)
        },
        date = isoDate(date), number = number.trim().ifEmpty { null },
        dueDate = isoDate(dueDate), serviceDate = isoDate(serviceDate),
        net = plainMoney(net), gross = plainMoney(gross), vat = vat, paid = paid, lines = lines,
    )
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun FieldsScreen(
    text: String, pages: Int, handwriting: Boolean, firstPage: File?, initialArt: Art, status: String?, kontor: Boolean,
    onTake: (ScannerHandover) -> Unit, onBack: () -> Unit,
    /** Kontor's record matching; null = none (no Kontor). Tests pass a fake. */
    matching: de.chc.scanner.core.Matching? = null,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val match = matching ?: remember(kontor) { if (kontor) de.chc.scanner.core.Matching.Kontor(context.applicationContext) else null }
    var art by remember { mutableStateOf(initialArt) }
    // Handwriting: no suggestions (they would mostly be wrong) – the photo sits above an empty form (M #28 point 3).
    val suggestion = remember(art) { if (handwriting || art == Art.KUNDEN || art == Art.ARTIKEL) ScannerHandover(art, pages) else Fields.document(text, art, pages) }
    val form = remember(art) { DocForm(suggestion) }
    var table by remember(art) { mutableStateOf(if (art == Art.KUNDEN || art == Art.ARTIKEL) Fields.table(text, art) else null) }

    Scaffold(topBar = { ScannerBar("Werte übernehmen", onBack) }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Was ist das?", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Art.entries.forEach { a -> FilterChip(selected = art == a, onClick = { art = a }, label = { Text(a.label) }) }
                }
                if (handwriting) {
                    HandwritingNote()
                    firstPage?.let { PagePhoto(it) }
                } else if (table == null) {
                    Text("Vorschläge aus dem gelesenen Text – bitte prüfen. Leere Felder wurden nicht gefunden.", style = MaterialTheme.typography.bodySmall)
                }
                val t = table
                if (t != null) TableForm(t, art) { table = it } else DocumentForm(form, art, match)
            }
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(12.dp)) {
                Text(status ?: if (kontor) "„Übernehmen“ gibt die Werte als Entwurf an Kontor – dort prüfen und speichern Sie."
                    else "Kontor ist auf diesem Gerät nicht installiert. „Übernehmen“ bietet " + (if (table != null) "die Tabelle (CSV)" else "das PDF") + " zum Teilen an.",
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 6.dp))
                Button(onClick = {
                    val t = table
                    onTake(if (t != null) Fields.fromTable(t, art, pages) else form.result(art, pages, handwriting))
                }, modifier = Modifier.fillMaxWidth()) { Text("Übernehmen") }
            }
        }
    }
}

@Composable
private fun PagePhoto(file: File) {
    val bmp by produceState<Bitmap?>(null, file) { value = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = 2 }) } }
    bmp?.let { Image(it.asImageBitmap(), "Foto der Seite", Modifier.fillMaxWidth().heightIn(max = 420.dp), contentScale = ContentScale.Fit) }
}

@Composable
private fun Field(label: String, value: String, number: Boolean = false, modifier: Modifier = Modifier.fillMaxWidth(), onChange: (String) -> Unit) {
    OutlinedTextField(value, onChange, label = { Text(label) }, singleLine = true, modifier = modifier,
        keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Decimal) else KeyboardOptions.Default)
}

/**
 * PLZ and Ort: a narrow postcode field that grows with the text size, Ort takes the rest. Ort moves below where the rest is
 * too narrow for a longer city name. Decided by sample values, not by what is typed, so no field jumps while typing.
 */
@Composable
private fun PostalCodeAndCity(content: @Composable () -> Unit) {
    val measurer = rememberTextMeasurer()
    val style = LocalTextStyle.current // the style of the value inside an OutlinedTextField
    Layout(content, Modifier.fillMaxWidth()) { fields, constraints ->
        fun widthFor(sample: String) = measurer.measure(sample, style, maxLines = 1).size.width + 34.dp.roundToPx() // padding and cursor
        val gap = 8.dp.roundToPx()
        val full = constraints.maxWidth
        val postcode = maxOf(110.dp.roundToPx(), widthFor("44444")) // 4 is the widest digit
        val stacked = full - gap - postcode < widthFor("Mönchengladbach")
        val (plz, city) = fields.mapIndexed { i, field ->
            field.measure(Constraints.fixedWidth(if (stacked) full else if (i == 0) postcode else full - gap - postcode))
        }
        layout(full, if (stacked) plz.height + gap + city.height else maxOf(plz.height, city.height)) {
            plz.placeRelative(0, 0)
            if (stacked) city.placeRelative(0, plz.height + gap) else city.placeRelative(postcode + gap, 0)
        }
    }
}

@Composable
private fun DocumentForm(f: DocForm, art: Art, matching: de.chc.scanner.core.Matching? = null) {
    val own = art == Art.RECHNUNG_ALT
    Field(if (own) "Kunde" else "Lieferant / Geschäft", f.name) { f.name = it }
    if (own) {
        Field("Straße", f.street) { f.street = it }
        PostalCodeAndCity {
            Field("PLZ", f.plz, true) { f.plz = it }
            Field("Ort", f.city) { f.city = it }
        }
    } else {
        // M #48.2: what identifies the supplier – used to find it in Kontor, and offered there to complete the contact.
        Field("USt-IdNr. / Steuernummer", f.vatId) { f.vatId = it }
        Field("IBAN", f.iban) { f.iban = de.chc.verbund.Iban.onType(f.iban, it) }
        FieldPair {
            Field("Telefon", f.phone) { f.phone = it }
            Field("E-Mail", f.email) { f.email = it }
        }
    }
    if (matching != null && f.name.isNotBlank()) {
        // On an own old invoice the tax id / IBAN printed are the business's own – only name and address count there.
        val q = de.chc.verbund.KontorKontakteContract.Query(
            name = f.name.trim(), street = f.street.trim(), postalCode = f.plz.trim(), city = f.city.trim(),
            phone = if (own) "" else f.phone.trim(), email = if (own) "" else f.email.trim(),
            vatId = if (own) "" else f.vatId.trim(), iban = if (own) "" else f.iban.trim(), role = if (own) "CUSTOMER" else "SUPPLIER")
        MatchCard(q, matching, f.contactId) { f.contactId = it }
    }
    Field(if (own) "Rechnungsnummer" else "Belegnummer", f.number) { f.number = it }
    FieldPair {
        Field("Datum (TT.MM.JJJJ)", f.date) { f.date = it }
        if (own) Field("Fällig am", f.dueDate) { f.dueDate = it }
    }
    if (own) Field("Leistungsdatum", f.serviceDate) { f.serviceDate = it }
    FieldPair {
        Field("Netto €", f.net, true) { f.net = it }
        Field("Brutto €", f.gross, true) { f.gross = it }
    }
    if (f.vat.isNotEmpty()) Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(10.dp)) {
            Text("Umsatzsteuer", style = MaterialTheme.typography.labelLarge, modifier = Modifier.semantics { heading() })
            f.vat.forEach { v ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${v.rate} %: netto ${deMoney(v.net)} €, Steuer ${deMoney(v.vat)} €", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    IconButton(onClick = { f.vat = f.vat - v }) { Icon(Icons.Filled.Close, "Steuersatz ${v.rate} % entfernen") }
                }
            }
        }
    }
    // One TalkBack stop: label + state.
    Row(Modifier.fillMaxWidth().toggleable(f.paid, role = androidx.compose.ui.semantics.Role.Switch, onValueChange = { f.paid = it }), verticalAlignment = Alignment.CenterVertically) {
        Text(if (f.paid) "Bezahlt" else "Noch offen", Modifier.weight(1f))
        Switch(f.paid, null)
    }
    if (f.lines.isNotEmpty()) Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(10.dp)) {
            Text("Positionen (${f.lines.size})", style = MaterialTheme.typography.labelLarge, modifier = Modifier.semantics { heading() })
            f.lines.forEach { l ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${l.quantity.orEmpty()} ${l.unit.orEmpty()} ${l.description} – ${deMoney(l.total)} €".trim(), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    IconButton(onClick = { f.lines = f.lines - l }) { Icon(Icons.Filled.Close, "Position „${l.description}“ entfernen") }
                }
            }
        }
    }
}

@Composable
private fun TableForm(t: Fields.Table, art: Art, onChange: (Fields.Table) -> Unit) {
    if (t.rows.isEmpty()) { Text("In dem gelesenen Text wurde keine Tabelle gefunden."); return }
    val roles = if (art == Art.ARTIKEL) Fields.PRODUCT_ROLES else Fields.CUSTOMER_ROLES
    Text("Bitte ordnen Sie jeder Spalte zu, was darin steht.", style = MaterialTheme.typography.bodySmall)
    Row(Modifier.toggleable(t.header, role = androidx.compose.ui.semantics.Role.Checkbox, onValueChange = { onChange(t.copy(header = it)) }), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(t.header, null)
        Text("Erste Zeile ist eine Überschrift")
    }
    Box(Modifier.horizontalScroll(rememberScrollState())) {
        Column {
            Row {
                t.roles.forEachIndexed { c, r ->
                    RolePicker(r, roles, Modifier.width(150.dp).padding(end = 6.dp)) { nr ->
                        onChange(t.copy(roles = t.roles.mapIndexed { i, old -> if (i == c) nr else if (old == nr && nr != Role.IGNORE) Role.IGNORE else old }))
                    }
                }
            }
            // Long values wrap instead of ending in „…“. Next to a wrapped row there is more room, so it stays clear where a row ends.
            val rows = t.body.take(8)
            val wrapped = remember(rows) { mutableStateMapOf<Pair<Int, Int>, Boolean>() }
            fun wraps(row: Int) = wrapped.any { (at, more) -> more && at.first == row }
            rows.forEachIndexed { i, row ->
                Row(Modifier.padding(top = if (wraps(i) || wraps(i - 1)) 8.dp else 4.dp)) {
                    row.forEachIndexed { c, cell ->
                        Text(cell, Modifier.width(150.dp).padding(end = 6.dp), maxLines = 3, overflow = TextOverflow.Ellipsis,
                            onTextLayout = { wrapped[i to c] = it.lineCount > 1 }, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (t.body.size > 8) Text("… und ${t.body.size - 8} weitere Zeilen", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
        }
    }
    val n = Fields.fromTable(t, art).let { if (art == Art.ARTIKEL) it.products.size else it.customers.size }
    Text(if (art == Art.ARTIKEL) "${de.chc.rechnung.ui.components.counted(n, "Artikel wird", "Artikel werden")} übernommen." else "${de.chc.rechnung.ui.components.counted(n, "Kunde wird", "Kunden werden")} übernommen.", fontWeight = FontWeight.SemiBold)
    val unread = Fields.unread(t, art)
    if (unread.isNotEmpty()) Text(
        (if (unread.size == 1) "1 Zeile nicht erkannt: " else "${unread.size} Zeilen nicht erkannt: ") +
            unread.take(3).joinToString { "„$it“" } + (if (unread.size > 3) " und ${unread.size - 3} weitere" else ""),
        style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun RolePicker(role: Role, roles: List<Role>, modifier: Modifier, onPick: (Role) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        // The column has a fixed width: less space at the sides leaves large text more room, the centred label stays where it is.
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) { FitText(role.label) }
        DropdownMenu(open, { open = false }) {
            roles.forEach { r -> DropdownMenuItem(text = { Text(r.label) }, onClick = { open = false; onPick(r) }) }
        }
    }
}

