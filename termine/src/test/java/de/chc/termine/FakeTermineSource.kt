package de.chc.termine

import java.time.LocalDate
import de.chc.verbund.KontorTermineContract as C

/** Kontor stand-in for tests: TEST data in memory, the display fields filled the way Kontor fills them. */
class FakeTermineSource(var answering: Boolean = true) : TermineSource {
    val kunden = mutableListOf(
        C.Kunde(1, "K-1", "TEST Kunde Holzbau", "TEST-Weg 1, 00000 TEST-Dorf", listOf(C.Place("Lager Nord", "TEST-Lagerweg", "9", "00002", "TEST-Stadt"))),
        C.Kunde(2, "K-2", "TEST Familie Muster", "TEST-Straße 5, 00000 TEST-Stadt"),
    )
    val links = mapOf(1L to C.Links(orders = listOf(C.Link(7, "AU-2026-012 vom 03.12.2026"))))
    val termine = mutableListOf(
        C.Termin(1, "TEST Brennholz liefern", "LIEFERUNG", "2026-12-22", startMinute = 8 * 60, endMinute = 10 * 60,
            customerId = 1, orderId = 7, workers = listOf("TEST Anna")),
        C.Termin(2, "TEST Betriebsurlaub Büro", "SONSTIGES", "2026-12-22", addressMode = "OWN"),
        C.Termin(3, "TEST Kaminholz stapeln", "EINSATZ", "2026-12-21", startMinute = 13 * 60, repeatRule = "WEEKLY",
            customerId = 2, workers = listOf("TEST Ben")),
    )
    val skips = mutableListOf<C.Skip>()
    val done = mutableListOf<C.Done>()
    val deleted = mutableListOf<Long>()

    private fun filled(t: C.Termin): C.Termin {
        val k = kunden.firstOrNull { it.id == t.customerId }
        val place = when (t.addressMode) {
            "CUSTOMER" -> k?.address.orEmpty()
            "OWN" -> ""
            else -> listOf("${t.street} ${t.houseNumber}".trim(), "${t.postalCode} ${t.city}".trim()).filter { it.isNotBlank() }.joinToString(", ")
        }
        return t.copy(customerName = k?.name.orEmpty(), place = place,
            linkLabel = t.orderId?.let { o -> links[t.customerId]?.orders?.firstOrNull { it.id == o }?.label?.let { "Auftrag $it" } }.orEmpty())
    }
    private fun <T> no(): C.Answer<T> = C.Answer(null, C.NO_ANSWER)

    /** Reads that get no answer although the rest does, by function name. */
    val silent = mutableSetOf<String>()
    /** As the real source: a read without an answer is reported (the retry notice). */
    private fun <T> read(name: String, value: () -> T): T? =
        if (answering && name !in silent) value() else { de.chc.verbund.KontorConnection.reportFailedRead(); null }

    override suspend fun week(from: LocalDate, to: LocalDate) = read("week") { C.Week(termine.map(::filled), skips.toList()) }
    // A gone appointment is an answer (without a report), as in Kontor.
    override suspend fun find(id: Long): Found = read("get") { termine.firstOrNull { it.id == id }?.let(::filled)?.let(Found::There) ?: Found.Gone }
        ?: Found.NoAnswer
    override suspend fun customers() = read("customers") { kunden.toList() }
    override suspend fun links(customerId: Long) = read("links") { links[customerId] ?: C.Links() }
    override suspend fun workers() = read("workers") { termine.flatMap { it.workers }.distinct().sorted() }
    override suspend fun save(t: C.Termin): C.Answer<C.Termin> {
        if (!answering) return no()
        val stored = if (t.id == 0L) t.copy(id = (termine.maxOfOrNull { it.id } ?: 0) + 1) else t
        termine.removeAll { it.id == stored.id }; termine += stored
        return C.Answer(filled(stored))
    }
    override suspend fun delete(id: Long): C.Answer<Long> { termine.removeAll { it.id == id }; deleted += id; return C.Answer(id) }
    override suspend fun skip(s: C.Skip): C.Answer<C.Termin> { skips.removeAll { it.id == s.id && it.date == s.date }; if (s.skipped) skips += s; return C.Answer(filled(termine.first { it.id == s.id })) }
    override suspend fun done(d: C.Done): C.Answer<C.Termin> {
        done += d
        val i = termine.indexOfFirst { it.id == d.id }
        val x = termine[i]
        termine[i] = if (x.isSeries) x.copy(doneDates = (x.doneDates - d.date).let { if (d.done) it + d.date else it }.sorted())
        else x.copy(status = if (d.done) "ERLEDIGT" else "GEPLANT", doneAt = if (d.done) d.date else null)
        return C.Answer(filled(termine[i]))
    }
}
