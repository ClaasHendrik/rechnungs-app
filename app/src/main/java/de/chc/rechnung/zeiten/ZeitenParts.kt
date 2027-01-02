package de.chc.rechnung.zeiten

import de.chc.rechnung.domain.Address
import de.chc.rechnung.domain.Amounts
import de.chc.rechnung.ui.components.FormPart
import java.time.format.DateTimeFormatter

/** What the user reads for the records a project names. */
internal class ProjectNames(val customer: Map<Long, String> = emptyMap(), val offer: Map<Long, String> = emptyMap(), val order: Map<Long, String> = emptyMap())

/**
 * 773: a project in parts, so that its form saves only what the user has changed. Customer, offer and order are one part: another
 * customer empties the other two. Closing a project has its own way.
 */
internal object ProjectParts {
    fun all(names: ProjectNames = ProjectNames()): List<FormPart<Project>> = listOf(
        FormPart("name", "Name des Projekts", { it.name.trim() }, { it.name.trim() }) { a, b -> a.copy(name = b.name) },
        FormPart("customer", "Kunde, Angebot und Auftrag", { "${it.customerId},${it.offerId},${it.orderId}" }, { p ->
            listOf(
                p.customerId?.let { names.customer[it] ?: "Kunde" } ?: "ohne Kunde",
                p.offerId?.let { names.offer[it] ?: "mit Angebot" } ?: "kein Angebot",
                p.orderId?.let { names.order[it] ?: "mit Auftrag" } ?: "kein Auftrag",
            ).joinToString(", ")
        }, "where") { a, b -> a.copy(customerId = b.customerId, offerId = b.offerId, orderId = b.orderId) },
        FormPart("site", "Eigene Adresse (Baustelle / Objekt)",
            { p -> listOf("${p.siteAddressEnabled}", p.siteStreet, p.siteHouseNumber, p.sitePostalCode, p.siteCity).toString() },
            { p -> if (!p.siteAddressEnabled) "keine, Adresse des Kunden" else p.siteLine.ifBlank { "noch ohne Adresse" } }, "where"
        ) { a, b -> a.copy(siteAddressEnabled = b.siteAddressEnabled, siteStreet = b.siteStreet, siteHouseNumber = b.siteHouseNumber, sitePostalCode = b.sitePostalCode, siteCity = b.siteCity) },
        FormPart("notes", "Notiz (intern)", { it.notes }, { it.notes }) { a, b -> a.copy(notes = b.notes) },
    )
}

/**
 * 773: a time entry in parts. [TIME] is never answered with „mine“: if it was shortened meanwhile, the rest is an entry of its own, and the
 * old length would count it twice ([Zeiten.TimeChanged]). The link to an invoice has its own ways.
 */
internal object EntryParts {
    const val TIME = "time"

    fun all(projectNames: Map<Long, String> = emptyMap(), kleinunternehmer: Boolean = false): List<FormPart<TimeEntry>> = listOf(
        FormPart("project", "Projekt", { "${it.projectId}" }, { projectNames[it.projectId] ?: "ein anderes Projekt" }) { a, b -> a.copy(projectId = b.projectId) },
        FormPart("date", "Datum", { "${it.date}" }, { it.date.format(DateTimeFormatter.ofPattern("dd.MM.yyyy")) }) { a, b -> a.copy(date = b.date) },
        FormPart(TIME, "Arbeitszeit", { listOf(it.startMinute, it.endMinute, it.breakMinutes, it.minutes).toString() }, { "${Zeiten.clock(it.minutes)} Std." }) { a, b ->
            a.copy(startMinute = b.startMinute, endMinute = b.endMinute, breakMinutes = b.breakMinutes, minutes = b.minutes)
        },
        FormPart("worker", "Wer?", { it.worker }, { it.worker }) { a, b -> a.copy(worker = b.worker) },
        FormPart("rate", "Tätigkeit und Stundensatz",
            // Without „Abrechenbar“ there is no rate to speak of; the tax rate is not shown to a Kleinunternehmer, but still counts.
            { listOf(it.productId, it.activity, it.billable, if (it.billable) it.hourlyRateNet else 0.0, it.taxRateType).toString() },
            { e ->
                e.activity.ifBlank { "ohne Tätigkeit" } + ", " + if (!e.billable) "nicht abrechenbar"
                    else Amounts.euro(e.hourlyRateNet) + "/Std." + if (kleinunternehmer) "" else " netto, ${(e.taxRateType.rate * 100).toInt()} % MwSt."
            }
        ) { a, b -> a.copy(productId = b.productId, activity = b.activity, billable = b.billable, hourlyRateNet = b.hourlyRateNet, taxRateType = b.taxRateType) },
        FormPart("description", "Was wurde gemacht?", { it.description }, { it.description }) { a, b -> a.copy(description = b.description) },
    )
}
