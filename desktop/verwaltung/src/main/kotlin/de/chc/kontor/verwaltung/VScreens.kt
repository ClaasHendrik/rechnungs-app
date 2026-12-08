package de.chc.kontor.verwaltung

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import de.chc.kontor.desktop.changes.Entity
import de.chc.kontor.desktop.changes.RecordEdit
import de.chc.kontor.desktop.changes.TabletSimulator
import de.chc.kontor.desktop.changes.Values
import de.chc.kontor.desktop.domain.DataCheck
import de.chc.kontor.desktop.ui.Card
import de.chc.kontor.desktop.ui.Chips
import de.chc.kontor.desktop.ui.Divider
import de.chc.kontor.desktop.ui.EmptyHint
import de.chc.kontor.desktop.ui.K
import de.chc.kontor.desktop.ui.LazyList
import de.chc.kontor.desktop.ui.Pick
import de.chc.kontor.desktop.ui.ScreenTitle
import de.chc.kontor.desktop.ui.SearchField
import de.chc.kontor.desktop.ui.SectionHeader
import de.chc.kontor.desktop.ui.Status
import de.chc.kontor.desktop.ui.StatusLabel
import de.chc.kontor.desktop.ui.TextIn
import de.chc.rechnung.data.DatevSettings
import de.chc.rechnung.data.Product
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.Validation
import java.time.format.DateTimeFormatter

// ================================================================================================ Prüfen
@Composable
fun CheckScreen(state: VState) {
    @Suppress("UNUSED_VARIABLE") val t = state.tick
    var area by remember { mutableStateOf<DataCheck.Area?>(null) }
    val all = state.checks
    val shown = all.filter { area == null || it.area == area }
    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Prüfen", if (all.isEmpty()) "Alles in Ordnung" else "${all.count { it.level == DataCheck.Level.WARNING }} wichtig · ${all.count { it.level == DataCheck.Level.HINT }} Hinweise")
        ScreenHelp(state, "Was im Stand einen Blick wert ist. „Wichtig“ bald erledigen, Hinweise bei Gelegenheit. Ein Klick auf einen Kunden-Hinweis öffnet die betroffenen Kunden.")
        Chips(listOf<DataCheck.Area?>(null) + DataCheck.Area.entries.filter { a -> all.any { it.area == a } }, area,
            { a -> (a?.label ?: "Alle") + " (" + all.count { a == null || it.area == a } + ")" }) { area = it }
        if (shown.isEmpty()) EmptyHint("Keine Auffälligkeiten.")
        LazyList(Modifier.weight(1f).padding(top = 8.dp)) {
            items(shown) { f ->
                Row(Modifier.fillMaxWidth().clickable(enabled = f.customerIds.isNotEmpty()) { state.goCustomers(f.customerIds) }.padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatusLabel(if (f.level == DataCheck.Level.WARNING) Status.OVERDUE else Status.INFO, if (f.level == DataCheck.Level.WARNING) "wichtig" else "Hinweis")
                    Text(f.area.label, Modifier.width(96.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(f.text, Modifier.weight(1f))
                    if (f.customerIds.isNotEmpty()) Text("Öffnen →", color = MaterialTheme.colorScheme.primary)
                }
                Divider()
            }
        }
    }
}

// ================================================================================================ Artikel
/** Price-table cells carry attribute values; they are kept on the tablet's price-table editor. */
private fun Product.isPlain() = attributeValuesJson.isBlank() || attributeValuesJson.trim() == "{}"

private fun money(d: Double) = Values.moneyText(Values.toJson(d)) + " €"

@Composable
fun ProductsScreen(state: VState) {
    @Suppress("UNUSED_VARIABLE") val t = state.tick
    val v = state.view ?: return
    var query by remember { mutableStateOf("") }
    val plain = v.data.products.filter { it.isPlain() }
    val cells = v.data.products.size - plain.size
    val shown = plain.filter { query.isBlank() || it.name.contains(query, true) || it.catalogGroup.contains(query, true) }
        .sortedWith(compareBy({ it.catalogGroup.ifBlank { "￿" } }, { it.name.lowercase() }))
    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Artikel & Leistungen", "${plain.size} Artikel" + if (cells > 0) " · $cells Preistabellen-Felder (am Tablet pflegen)" else "") {
            Button({ state.editProduct = 0L }) { Text("Neuer Artikel") }
        }
        ScreenHelp(state, "Name, Preis, Einheit, Steuersatz und Warengruppe. Preistabellen (z. B. Holzart × Länge) ändern Sie weiterhin am Tablet.")
        SearchField(query, { query = it }, "Suchen: Name oder Warengruppe", modifier = Modifier.width(360.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val st = MaterialTheme.typography.labelMedium
            Text("Name", Modifier.weight(3f), style = st); Text("Warengruppe", Modifier.weight(2f), style = st); Text("Einheit", Modifier.weight(1.2f), style = st)
            Text("Preis netto", Modifier.weight(1.2f), style = st); Text("Steuer", Modifier.weight(1f), style = st); Text("", Modifier.width(150.dp))
        }
        Divider()
        LazyList(Modifier.weight(1f)) {
            items(shown, key = { it.id }) { p ->
                Row(Modifier.fillMaxWidth().clickable { state.editProduct = p.id }.padding(horizontal = 8.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(3f)) {
                        Text(p.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (p.description.isNotBlank()) Text(p.description, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(p.catalogGroup.ifBlank { "–" }, Modifier.weight(2f)); Text(p.unit, Modifier.weight(1.2f)); Text(money(p.defaultUnitPriceNet), Modifier.weight(1.2f))
                    Text("${(p.defaultTaxRate.rate * 100).toInt()} %", Modifier.weight(1f))
                    Row(Modifier.width(150.dp)) {
                        val r = state.session?.recordFor(Entity.PRODUCT, p.id)
                        if (r != null) StatusLabel(Status.INFO, if (r.isNew) "neu am PC" else "am PC geändert")
                    }
                }
                Divider()
            }
        }
    }
}

@Composable
fun ProductDialog(state: VState) {
    val id = state.editProduct ?: return
    val v = state.view ?: return
    val p = if (id != 0L) v.data.products.firstOrNull { it.id == id } else null
    var name by remember(id) { mutableStateOf(p?.name ?: "") }
    var desc by remember(id) { mutableStateOf(p?.description ?: "") }
    var unitId by remember(id) { mutableStateOf(p?.unitId ?: 0L) }
    var unit by remember(id) { mutableStateOf(p?.unit ?: "Stück") }
    var price by remember(id) { mutableStateOf(p?.let { Values.moneyText(Values.toJson(it.defaultUnitPriceNet)) } ?: "") }
    var rate by remember(id) { mutableStateOf(p?.defaultTaxRate?.name ?: TaxRateType.STANDARD.name) }
    var group by remember(id) { mutableStateOf(p?.catalogGroup ?: "") }
    var tried by remember(id) { mutableStateOf(false) }
    val close = { state.editProduct = null }
    val units = v.data.units
    val groups = v.data.products.map { it.catalogGroup }.filter { it.isNotBlank() }.distinct().sorted()
    val priceJson = Values.parseMoney(price)
    AlertDialog(
        onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false), modifier = Modifier.padding(24.dp).widthIn(min = 560.dp, max = 680.dp),
        title = { Text(if (p == null) "Neuer Artikel" else "Artikel bearbeiten") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextIn("Name *", name, { name = it }, error = if (tried && name.isBlank()) "bitte eintragen" else null)
                TextIn("Beschreibung", desc, { desc = it }, singleLine = false)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (units.isNotEmpty()) Pick("Einheit", units.map { it.id.toString() to it.label } + ("0" to "andere: $unit"), unitId.toString(), Modifier.weight(1f)) { k ->
                        unitId = k.toLong(); units.firstOrNull { it.id == unitId }?.let { unit = it.label }
                    }
                    if (units.isEmpty() || unitId == 0L) TextIn("Einheit (Text)", unit, { unit = it }, Modifier.weight(1f))
                    TextIn("Preis netto (€)", price, { price = it }, Modifier.weight(1f), error = if (price.isNotBlank() && priceJson == null) "z. B. 95,00" else null)
                }
                Pick("Steuersatz", TaxRateType.entries.map { it.name to it.label }, rate) { rate = it }
                if (v.settings.isKleinunternehmer) Text("Als Kleinunternehmer stellt das Tablet keine Umsatzsteuer in Rechnung; der Steuersatz gilt erst, wenn sich das ändert.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextIn("Warengruppe", group, { group = it })
                if (groups.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { groups.take(6).forEach { g -> OutlinedButton({ group = g }) { Text(g) } } }
            }
        },
        confirmButton = {
            Button({
                tried = true
                if (name.isBlank() || priceJson == null && price.isNotBlank()) return@Button
                val values = mapOf("name" to name.trim(), "description" to desc.trim(), "unit" to unit.trim(), "unitId" to unitId,
                    "defaultUnitPriceNet" to (priceJson ?: "0.00"), "defaultTaxRate" to rate, "catalogGroup" to group.trim())
                state.change { s ->
                    when {
                        p == null -> s.create(Entity.PRODUCT, values)
                        id < 0 -> s.editCreated("pc-${-id}", values)
                        else -> s.edit(Entity.PRODUCT, id, values)
                    }
                }
                close()
            }) { Text("Speichern") }
        },
        dismissButton = { TextButton(close) { Text("Abbrechen") } },
    )
}

// ================================================================================================ Einstellungen
private val SECTIONS = listOf(
    "Firma" to listOf("businessName", "ownerName", "street", "houseNumber", "postalCode", "city", "country", "email", "phone"),
    "Steuer & Bank" to listOf("taxNumber", "vatId", "iban", "bic", "bankName"),
    "DATEV (Steuerberater)" to listOf("datev_beraterNr", "datev_mandantNr", "datev_skr", "datev_fiscalYearStartMonth", "datev_accountLength"),
)

private fun fieldError(k: String, v: String, country: String): String? = when (k) {
    "businessName" -> if (v.isBlank()) "bitte eintragen" else null
    "iban" -> Validation.iban(v); "bic" -> Validation.bic(v); "taxNumber" -> Validation.taxNumber(v); "vatId" -> Validation.vatId(v)
    "postalCode" -> Validation.postalCode(v, country.ifBlank { "Deutschland" })
    "datev_beraterNr" -> if (v.isNotBlank() && !v.matches(Regex("""\d{4,7}"""))) "4 bis 7 Ziffern" else null
    "datev_mandantNr" -> if (v.isNotBlank() && !v.matches(Regex("""\d{1,5}"""))) "1 bis 5 Ziffern" else null
    else -> null
}

@Composable
fun SettingsScreen(state: VState) {
    @Suppress("UNUSED_VARIABLE") val t = state.tick
    val v = state.view ?: return
    val base = v.settingsValues
    val form = remember(state.tick) { mutableStateOf(ChangeSession.SETTINGS_FIELDS.associateWith { k -> base[k]?.toString() ?: defaultOf(k) }) }
    val f = form.value
    fun set(k: String, value: String) { form.value = f + (k to value) }
    val errors = f.mapValues { (k, x) -> fieldError(k, x, f["country"].orEmpty()) }.filterValues { it != null }
    val changed = f.filter { (k, x) -> x != (base[k]?.toString() ?: defaultOf(k)) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenTitle("Einstellungen", "Firmendaten, Bank und DATEV – wie am Tablet unter Optionen") {
            OutlinedButton({ form.value = ChangeSession.SETTINGS_FIELDS.associateWith { k -> base[k]?.toString() ?: defaultOf(k) } }, enabled = changed.isNotEmpty()) { Text("Zurücksetzen") }
            Button({ state.change { it.edit(Entity.SETTINGS, ChangeSession.SETTINGS_ID, changed) }; state.message = "Einstellungen vorgemerkt. Sie gelten am Tablet, sobald Sie die Änderungsdatei dort einspielen." },
                enabled = changed.isNotEmpty() && errors.isEmpty()) { Text("Übernehmen") }
        }
        ScreenHelp(state, "Rechnungsnummern, Kleinunternehmer-Regelung und App-Optionen ändern Sie am Tablet – dort hängt mehr daran (Nummernfolge, Steuer auf Rechnungen).")
        state.session?.recordFor(Entity.SETTINGS, ChangeSession.SETTINGS_ID)?.let { r ->
            Text("Am PC geändert, noch nicht am Tablet: " + r.fields.keys.joinToString(", ") { ChangeSession.label(it) }, color = K.colors.warning)
        }
        for ((title, keys) in SECTIONS) {
            SectionHeader(title)
            Card(Modifier.widthIn(max = 900.dp)) {
                for (row in keys.chunked(2)) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (k in row) when (k) {
                        "datev_skr" -> Pick(ChangeSession.label(k), DatevSettings.Skr.entries.map { it.name to it.label }, f[k] ?: "SKR03", Modifier.weight(1f)) { set(k, it) }
                        "datev_fiscalYearStartMonth" -> Pick(ChangeSession.label(k), (1..12).map { it.toString() to java.time.Month.of(it).getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.GERMAN) },
                            f[k] ?: "1", Modifier.weight(1f)) { set(k, it) }
                        "datev_accountLength" -> Pick(ChangeSession.label(k), (4..8).map { it.toString() to "$it Stellen" }, f[k] ?: "4", Modifier.weight(1f)) { set(k, it) }
                        else -> TextIn(ChangeSession.label(k), f[k].orEmpty(), { set(k, it) }, Modifier.weight(1f), error = errors[k])
                    }
                    if (row.size == 1) Column(Modifier.weight(1f)) {}
                }
            }
        }
        Text("Kleinunternehmer: ${if (v.settings.isKleinunternehmer) "ja" else "nein"} · Nummernkreis: ${v.settings.numberSeriesCode.ifBlank { "A" }} – nur am Tablet änderbar.",
            Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun defaultOf(k: String) = when (k) {
    "country" -> "Deutschland"; "datev_skr" -> "SKR03"; "datev_fiscalYearStartMonth" -> "1"; "datev_accountLength" -> "4"; else -> ""
}

// ================================================================================================ Geräte
@Composable
fun DevicesScreen(state: VState) {
    val v = state.view ?: return
    val idx = v.pcIndex
    val iso = { s: String -> runCatching { java.time.OffsetDateTime.parse(s).format(DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm")) }.getOrDefault(s) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScreenTitle("Geräte", "Wer mit diesem Tablet arbeitet")
        ScreenHelp(state, "Das Tablet ist das Hauptgerät: Es entscheidet bei jeder Änderung vom PC. Die Liste kommt mit jedem Stand vom Tablet.")
        Card(Modifier.widthIn(max = 900.dp), title = "Geräte") {
            val devices = idx?.devices.orEmpty()
            if (devices.isEmpty()) {
                Text("Dieser Stand enthält noch keine Geräteliste. Die Tablet-App liefert sie, sobald sie Änderungen vom PC einspielen kann (Format 2). " +
                    "Bekannt sind: das Tablet „${v.deviceLabel}“ und dieser PC.", style = MaterialTheme.typography.bodyMedium)
            }
            for (d in devices.sortedBy { if (it.kind == "tablet") 0 else 1 }) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatusLabel(if (d.kind == "tablet") Status.PAID else Status.INFO, if (d.kind == "tablet") "Tablet" else "PC")
                Column(Modifier.weight(1f)) {
                    Text(d.label.ifBlank { d.deviceId } + if (d.deviceId == state.pcDeviceId) " (dieser PC)" else "", fontWeight = FontWeight.Medium)
                    Text(listOf(d.app, d.seriesCode.takeIf { it.isNotBlank() }?.let { "Nummernkreis $it" }, "zuletzt ${iso(d.lastSeen)}").filterNotNull().filter { it.isNotBlank() }
                        .joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                }
            }
            if (devices.none { it.deviceId == state.pcDeviceId }) Text("Dieser PC (${state.pcDeviceId}) ist dem Tablet noch nicht bekannt – er erscheint nach der ersten eingespielten Änderungsdatei.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Card(Modifier.widthIn(max = 900.dp), title = "Hauptgerät je Bereich") {
            val owners = idx?.owners.orEmpty().ifEmpty { TabletSimulator.DEFAULT_OWNERS }
            val names = mapOf("customers" to "Kunden", "receipts" to "Belege", "notes" to "Interne Notizen", "products" to "Artikel", "settings" to "Einstellungen")
            for ((k, o) in owners) Row { Text(names[k] ?: k, Modifier.width(200.dp)); Text(if (o == "tablet") "Tablet „${v.deviceLabel}“" else o) }
            Text("Heute ist das Tablet für alles Hauptgerät. Ob später ein PC Hauptgerät für einzelne Bereiche werden kann, ist eine offene Frage an die Tablet-App.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ================================================================================================ Änderungen
private fun summary(r: RecordEdit): String = if (r.isMerge) "" else r.fields.entries.take(4).joinToString(" · ") { (k, e) ->
    ChangeSession.label(k) + ": " + when (k) {
        "defaultUnitPriceNet", "gross" -> Values.moneyText(e.new) + " €"
        "defaultTaxRate", "taxRate" -> TaxRateType.entries.firstOrNull { it.name == e.new }?.let { "${(it.rate * 100).toInt()} %" } ?: e.new.toString()
        "unitId" -> "Liste"
        else -> (e.new ?: "").toString().ifBlank { "(leer)" }.take(50)
    }
} + if (r.fields.size > 4) " · …" else ""

@Composable
fun ChangesScreen(state: VState, platform: VPlatform) {
    @Suppress("UNUSED_VARIABLE") val t = state.tick
    val s = state.session ?: run { EmptyHint("Die offenen Änderungen sind gesperrt."); return }
    val p = s.pending
    var conflict by remember { mutableStateOf(false) }
    var confirmAll by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScreenTitle("Änderungen fürs Tablet", if (p.count == 0) "Keine offenen Änderungen" else "${p.count} offen · ${p.unsent} noch nicht gespeichert") {
            Button({ state.saveChangeFile(platform) }, enabled = !p.isEmpty) { Text("Als Datei speichern…") }
            OutlinedButton({ confirmAll = true }, enabled = p.count > 0) { Text("Alle verwerfen…") }
        }
        ScreenHelp(state, "Hier stehen alle Änderungen dieses PCs – auch die aus Kontor Büro. Speichern Sie sie als Datei und spielen Sie sie am Tablet ein.")
        if (p.records.isEmpty()) EmptyHint("Nichts offen.")
        for (r in p.records.sortedBy { it.at }) Row(Modifier.fillMaxWidth().widthIn(max = 1100.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) {
                Text(s.describe(r), fontWeight = FontWeight.Medium)
                summary(r).takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
            StatusLabel(if (r.sentIn == null) Status.OPEN else Status.INFO, if (r.sentIn == null) "noch nicht gespeichert" else "gespeichert, wartet aufs Tablet")
            TextButton({ state.change { it.discard(r.key) } }) { Text("Verwerfen") }
        }
        if (de.chc.kontor.desktop.changes.TabletSimulator.isTest(s.original.settings.businessName)) Card(Modifier.widthIn(max = 1100.dp), title = "TEST-Tablet-Simulator") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Science, null, tint = K.colors.warning)
                Text("Nur für Testdaten. Spielt eine Änderungsdatei so ein, wie es das Tablet künftig tun soll – auch Artikel, Einstellungen und Zusammenführen –, " +
                    "und öffnet danach den neuen Stand.", style = MaterialTheme.typography.bodySmall)
            }
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(conflict, { conflict = it }); Text("Konflikt nachstellen: Das Tablet hat dieselben Textfelder inzwischen selbst geändert") }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ state.startSim(state.lastChangeFile, conflict) }, enabled = state.lastChangeFile != null) { Text("Zuletzt gespeicherte Änderungsdatei einspielen") }
                OutlinedButton({ platform.pickChangeFile()?.let { state.startSim(it.readBytes(), conflict) } }) { Text("Änderungsdatei wählen…") }
            }
        }
    }
    if (confirmAll) AlertDialog(
        onDismissRequest = { confirmAll = false }, title = { Text("Alle Änderungen verwerfen?") },
        text = { Text("${p.count} Änderungen dieses PCs gehen verloren – auch die aus Kontor Büro.") },
        confirmButton = { Button({ state.change { it.discardAll() }; confirmAll = false }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text("Verwerfen") } },
        dismissButton = { TextButton({ confirmAll = false }) { Text("Abbrechen") } },
    )
}
