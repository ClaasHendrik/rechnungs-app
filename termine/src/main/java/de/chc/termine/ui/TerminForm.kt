package de.chc.termine.ui

import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import de.chc.rechnung.ui.components.OpenPoint
import de.chc.rechnung.ui.components.openPoints
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import de.chc.rechnung.ui.components.DatePickerField
import de.chc.rechnung.ui.components.FilterChip
import de.chc.rechnung.ui.components.RadioButton
import de.chc.rechnung.ui.components.Switch
import de.chc.rechnung.ui.components.TextButton
import java.time.LocalDate
import de.chc.verbund.KontorTermineContract as C

/**
 * New or changed appointment. Only a title and a date are needed (Claas Q2: also without a customer); everything else
 * is optional. Times are typed („8“, „8:30“); empty start = ganztägig.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TerminEditScreen(id: Long, day: LocalDate, onBack: () -> Unit, onSaved: (Long) -> Unit,
                     /** From Kontor's „Termin planen“ (new appointment only): customer and/or order already chosen. */
                     presetCustomerId: Long? = null, presetOrderId: Long? = null) {
    val app = termineApp()
    var base by remember { mutableStateOf<C.Termin?>(null) }
    var title by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf("EINSATZ") }
    var date by rememberSaveable { mutableStateOf(day) }
    var severalDays by rememberSaveable { mutableStateOf(false) }
    var endDate by rememberSaveable { mutableStateOf(day) }
    var start by rememberSaveable { mutableStateOf("") }
    var end by rememberSaveable { mutableStateOf("") }
    /** null = not read (yet): never the same as „there are no customers“. */
    var customers by remember { mutableStateOf<List<C.Kunde>?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var customerId by rememberSaveable { mutableStateOf<Long?>(null) }
    var customerQuery by rememberSaveable { mutableStateOf("") }
    var links by remember { mutableStateOf(C.Links()) }
    var linksMissing by remember { mutableStateOf(false) }
    /** "O:<id>" order, "A:<id>" offer, "P:<id>" project, null = none. */
    var link by rememberSaveable { mutableStateOf<String?>(null) }
    var addressMode by rememberSaveable { mutableStateOf("CUSTOMER") }
    var street by rememberSaveable { mutableStateOf("") }
    var houseNumber by rememberSaveable { mutableStateOf("") }
    var postalCode by rememberSaveable { mutableStateOf("") }
    var city by rememberSaveable { mutableStateOf("") }
    var known by remember { mutableStateOf<List<String>?>(null) }
    var workers by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var newWorker by rememberSaveable { mutableStateOf("") }
    var repeat by rememberSaveable { mutableStateOf<String?>(null) }
    var hasUntil by rememberSaveable { mutableStateOf(false) }
    var until by rememberSaveable { mutableStateOf(day.plusMonths(3)) }
    var notes by rememberSaveable { mutableStateOf("") }
    /** Own reminder: null = none („fragen“) or as set („immer“); 0 = none; else minutes before. */
    var reminderMinutes by rememberSaveable { mutableStateOf<Int?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val form = de.chc.rechnung.ui.components.rememberKontorSave(id == 0L)
    var saving by form
    /** The fields are filled once; a rebuilt screen (rotation, background) keeps what was typed. */
    var filled by rememberSaveable { mutableStateOf(false) }

    val retries = kontorRetries()
    LaunchedEffect(id, retries) {
        app.source.customers()?.let { customers = it }
        app.source.workers()?.let { known = it }
        if (id != 0L) app.source.get(id)?.let { t ->
            base = t
            if (filled) return@let
            filled = true
            title = t.title; kind = t.kind; date = t.day; severalDays = t.endDate != null; endDate = t.lastDay ?: t.day
            start = t.startMinute?.let(C::clock).orEmpty(); end = t.endMinute?.let(C::clock).orEmpty()
            customerId = t.customerId; customerQuery = ""
            link = t.orderId?.let { "O:$it" } ?: t.offerId?.let { "A:$it" } ?: t.projectId?.let { "P:$it" }
            addressMode = t.addressMode; street = t.street; houseNumber = t.houseNumber; postalCode = t.postalCode; city = t.city
            workers = t.workers; repeat = t.repeatRule; hasUntil = t.repeatUntil != null; until = t.until ?: until; notes = t.notes
            reminderMinutes = t.reminderMinutes
        } else if (!filled) {
            filled = true
            customerId = presetCustomerId
            presetOrderId?.let { link = "O:$it" }
        }
        loaded = true
    }
    LaunchedEffect(customerId, retries) {
        val read = customerId?.let { app.source.links(it) }
        linksMissing = customerId != null && read == null
        links = read ?: C.Links() // never another customer's orders
    }

    val startMin = start.takeIf { it.isNotBlank() }?.let(C::parseClock)
    val endMin = end.takeIf { it.isNotBlank() }?.let(C::parseClock)
    val timeError = when {
        start.isNotBlank() && startMin == null -> "Bitte die Uhrzeit wie „8:30“ eingeben."
        end.isNotBlank() && endMin == null -> "Bitte die Uhrzeit wie „12:00“ eingeben."
        end.isNotBlank() && start.isBlank() -> "Bitte auch den Beginn eintragen."
        !severalDays && startMin != null && endMin != null && endMin <= startMin -> "Das Ende liegt vor dem Beginn."
        severalDays && endDate.isBefore(date) -> "Der letzte Tag liegt vor dem ersten."
        else -> null
    }

    LaunchedEffect(saving) {
        if (!saving) return@LaunchedEffect
        val (o, a, p) = Triple(link?.takeIf { it.startsWith("O:") }, link?.takeIf { it.startsWith("A:") }, link?.takeIf { it.startsWith("P:") })
        val t = (base ?: C.Termin(title = title, date = date.toString())).copy(
            title = title.trim(), kind = kind, date = date.toString(), endDate = if (severalDays && endDate.isAfter(date)) endDate.toString() else null,
            startMinute = startMin, endMinute = if (startMin == null) null else endMin,
            customerId = customerId, orderId = o?.drop(2)?.toLong(), offerId = a?.drop(2)?.toLong(), projectId = p?.drop(2)?.toLong(),
            addressMode = if (customerId == null && addressMode == "CUSTOMER") "OTHER" else addressMode,
            street = street.trim(), houseNumber = houseNumber.trim(), postalCode = postalCode.trim(), city = city.trim(),
            workers = workers, repeatRule = repeat, repeatUntil = if (repeat != null && hasUntil) until.toString() else null, notes = notes.trim(),
            reminderMinutes = reminderMinutes,
        )
        val r = form.ask { app.source.save(t) }
        saving = false
        // The page is told first: nothing it would wait for (Kontor again, the calendar) may come between.
        if (r.ok) { onSaved(r.value!!.id); app.calendarFollows(r.value!!.id); app.rescheduleReminders() } else error = r.error
    }

    // Changing an appointment: no form before its content is there.
    if (id != 0L && !filled) {
        WaitingScreen("Termin ändern", onBack, if (loaded) "Diesen Termin gibt es nicht mehr – oder Kontor hat gerade nicht geantwortet." else null)
        return
    }

    val titleFocus = remember { FocusRequester() }
    FormScreen(
        title = if (id == 0L) "Neuer Termin" else "Termin ändern", onBack = onBack,
        saveEnabled = timeError == null && !saving && (id == 0L || base != null), error = timeError ?: error,
        open = openPoints(title.isBlank() to OpenPoint("Titel", titleFocus)),
        onSave = { error = null; saving = true },
    ) {
        Field("Titel *", title, Modifier.fillMaxWidth().focusRequester(titleFocus)) { title = it }
        Section("Art")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            C.KINDS.forEach { k -> FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(C.kindLabel(k)) }) }
        }

        Section("Wann")
        DatePickerField("Datum", date, enabled = true, modifier = Modifier.fillMaxWidth()) { date = it; if (endDate.isBefore(it)) endDate = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field("Beginn", start, Modifier.weight(1f), supporting = "leer = ganztägig") { start = it }
            Field("Ende", end, Modifier.weight(1f), supporting = "optional") { end = it }
        }
        SwitchRow("Über mehrere Tage", severalDays) { severalDays = it }
        if (severalDays) DatePickerField("Letzter Tag", endDate, enabled = true, modifier = Modifier.fillMaxWidth()) { endDate = it }
        Text("Wiederholung", style = MaterialTheme.typography.labelLarge)
        // Wraps, so no choice sits outside the screen.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(null, "WEEKLY", "BIWEEKLY", "MONTHLY").forEach { r ->
                FilterChip(selected = repeat == r, onClick = { repeat = r }, label = { Text(C.repeatLabel(r)) })
            }
        }
        if (repeat != null) {
            SwitchRow("Endet an einem Datum", hasUntil) { hasUntil = it }
            if (hasUntil) DatePickerField("Letzter Termin spätestens", until, enabled = true, modifier = Modifier.fillMaxWidth()) { until = it }
        }

        Section("Kunde (optional)")
        val chosen = customers?.firstOrNull { it.id == customerId }
        // Chosen, but the list did not come: still shown as chosen, never as an empty search field.
        val chosenName = chosen?.let { c -> c.name + c.address.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty() }
            ?: (base?.takeIf { it.customerId == customerId }?.customerName?.ifBlank { null } ?: "Kunde gewählt – der Name folgt")
                .takeIf { customerId != null && customers == null }
        if (chosenName != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(chosenName, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                TextButton(onClick = { customerId = null; link = null }) { Text("Kunde entfernen") }
            }
        } else {
            Field("Kunde suchen", customerQuery) { customerQuery = it }
            if (customers == null && loaded) Text("Ihre Kunden erscheinen hier, sobald Kontor antwortet.", style = MaterialTheme.typography.bodySmall)
            if (customerQuery.isNotBlank()) customers.orEmpty().filter { it.name.contains(customerQuery, true) || it.number.contains(customerQuery, true) }.take(6).forEach { k ->
                Text(k.name + k.address.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty(),
                    Modifier.fillMaxWidth().clickable(onClickLabel = "auswählen") { customerId = k.id; customerQuery = "" }.padding(vertical = 10.dp), style = MaterialTheme.typography.bodyLarge)
            }
        }
        val options = links.orders.map { "O:${it.id}" to "Auftrag ${it.label}" } + links.offers.map { "A:${it.id}" to "Angebot ${it.label}" } +
            links.projects.map { "P:${it.id}" to "Projekt ${it.label}" }
        if (linksMissing) Text("Aufträge und Angebote dieses Kunden erscheinen, sobald Kontor antwortet.", style = MaterialTheme.typography.bodySmall)
        if (options.isNotEmpty()) {
            Text("Gehört zu", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = link == null, onClick = { link = null }, label = { Text("nichts") })
                options.forEach { (k, label) -> FilterChip(selected = link == k, onClick = { link = k }, label = { Text(label) }) }
            }
        }

        Section("Ort")
        val places = customers?.firstOrNull { it.id == customerId }?.places.orEmpty()
        fun isPlace(p: C.Place) = addressMode == "OTHER" && street == p.street && houseNumber == p.houseNumber && postalCode == p.postalCode && city == p.city
        val placeChosen = places.any(::isPlace)
        listOfNotNull("CUSTOMER".takeIf { customerId != null }?.let { it to "beim Kunden" }, "OTHER" to "anderer Ort", "OWN" to "im Betrieb").forEach { (m, label) ->
            val on = (addressMode == m && !(m == "OTHER" && placeChosen)) || (m == "OTHER" && addressMode == "CUSTOMER" && customerId == null)
            // One TalkBack stop per choice (label + state), not two.
            Row(Modifier.fillMaxWidth().selectable(selected = on, role = androidx.compose.ui.semantics.Role.RadioButton, onClick = { addressMode = m }),
                verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = on, onClick = null)
                Text(label)
            }
        }
        // Schema 43: the customer's further delivery addresses – one tap makes one the place.
        places.forEach { p ->
            val on = isPlace(p)
            val text = listOf("${p.street} ${p.houseNumber}".trim(), "${p.postalCode} ${p.city}".trim()).filter { it.isNotBlank() }.joinToString(", ")
            Row(Modifier.fillMaxWidth().selectable(selected = on, role = androidx.compose.ui.semantics.Role.RadioButton, onClick = {
                addressMode = "OTHER"; street = p.street; houseNumber = p.houseNumber; postalCode = p.postalCode; city = p.city
            }), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = on, onClick = null)
                Text(if (p.label.isBlank()) "Lieferadresse: $text" else "${p.label}: $text")
            }
        }
        if ((addressMode == "OTHER" && !placeChosen) || (addressMode == "CUSTOMER" && customerId == null)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("Straße", street, Modifier.weight(3f)) { street = it }
                Field("Nr.", houseNumber, Modifier.weight(1f)) { houseNumber = it }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("PLZ", postalCode, Modifier.weight(1f)) { postalCode = it }
                Field("Ort", city, Modifier.weight(2f)) { city = it }
            }
        }

        Section("Mitarbeiter (optional)")
        if (known == null && loaded) Text("Die bekannten Namen erscheinen, sobald Kontor antwortet.", style = MaterialTheme.typography.bodySmall)
        val names = (known.orEmpty() + workers).distinct().sortedBy { it.lowercase() }
        if (names.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            names.forEach { n -> FilterChip(selected = n in workers, onClick = { workers = if (n in workers) workers - n else workers + n }, label = { Text(n) }) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Field("Name hinzufügen", newWorker, Modifier.weight(1f)) { newWorker = it }
            TextButton(onClick = { newWorker.trim().takeIf { it.isNotEmpty() }?.let { if (it !in workers) workers = workers + it }; newWorker = "" },
                enabled = newWorker.isNotBlank()) { Text("Hinzufügen") }
        }

        val mode = app.reminderMode
        if (mode != de.chc.termine.Reminders.OFF) {
            Section("Erinnerung")
            val options = (if (mode == de.chc.termine.Reminders.ALWAYS)
                listOf<Int?>(null, 0) else listOf<Int?>(null)) + de.chc.termine.Reminders.LEADS
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { m ->
                    val label = when (m) {
                        null -> if (mode == de.chc.termine.Reminders.ALWAYS) "wie eingestellt (${de.chc.termine.Reminders.leadLabel(app.reminderLead)})" else "keine"
                        0 -> "keine"
                        else -> de.chc.termine.Reminders.leadLabel(m)
                    }
                    FilterChip(selected = reminderMinutes == m, onClick = { reminderMinutes = m }, label = { Text(label) })
                }
            }
        }
        Field("Notizen", notes, singleLine = false) { notes = it }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(value = checked, role = androidx.compose.ui.semantics.Role.Switch, onValueChange = onChange)
        .padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = null)
    }
}
