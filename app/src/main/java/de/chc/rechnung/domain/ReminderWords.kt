package de.chc.rechnung.domain

import de.chc.rechnung.data.Reminder
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Every sentence of the reminder letters, for all stages, with one payment and in instalments. Only here, so that a change of words
 * is a change of this file. A letter is drawn afresh each time it is opened: other words also change the letters already sent.
 */
object ReminderWords {
    private val eur = NumberFormat.getCurrencyInstance(Locale.GERMANY)
    private val df = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    /** @param previous the letters this one refers to, oldest first; without any, the letter refers to none. @param dueDates of all instalments; needed for a letter about instalments. */
    fun body(r: Reminder, invoiceNumber: String, invoiceDate: String, previous: List<Reminder>, dueDates: List<LocalDate>): String {
        val despite = if (previous.isEmpty()) null else "trotz unserer " + previous.joinToString(" und unserer ") { "${it.title} vom ${it.date.format(df)}" }
        val bill = "die Rechnung Nr. $invoiceNumber vom $invoiceDate"
        val until = r.deadline.format(df)
        val amount = if (r.firstInstallment == null) "den offenen Betrag" else "den fälligen Betrag"
        val plan = r.firstInstallment?.let { " " + missed(it, dueDates.filter { d -> d.isBefore(r.date) }) }.orEmpty()
        val later = if (r.firstInstallment != null && r.laterAmount > 0) " " + later(r.laterAmount, dueDates.first { !it.isBefore(r.date) }) else ""
        return when (r.level) {
            1 -> "sicher ist es Ihrer Aufmerksamkeit entgangen: Für unsere Rechnung Nr. $invoiceNumber vom $invoiceDate ist bis heute " +
                "keine vollständige Zahlung eingegangen.$plan Bitte überweisen Sie $amount bis zum $until.$later\n"
            2 -> "leider konnten wir ${despite?.plus(" ").orEmpty()}noch keinen vollständigen Zahlungseingang für $bill feststellen.$plan Bitte überweisen Sie $amount bis spätestens $until.$later\n"
            // What follows later stands last: „bis dahin“ must mean the deadline.
            else -> (if (despite != null) "$despite ist $bill" else "$bill ist") + " weiterhin nicht vollständig bezahlt.$plan " +
                "Wir bitten Sie dringend, $amount bis spätestens $until zu überweisen. " +
                "Sollte bis dahin keine Zahlung eingehen, behalten wir uns weitere Schritte vor.$later\n"
        } + "Sollten Sie die Zahlung inzwischen veranlasst haben, betrachten Sie dieses Schreiben bitte als gegenstandslos."
    }

    /** The missed instalments, from number [first] to the last of [due], the due dates that have passed. */
    private fun missed(first: Int, due: List<LocalDate>): String {
        val numbers = (first..due.size).toList(); val dates = numbers.map { "am ${due[it - 1].format(df)}" }
        val which = when {
            numbers.size == 1 -> "Die $first. Rate war ${dates[0]} fällig und ist"
            numbers.size < 4 -> "Die ${listed(numbers.map { "$it." }, "die ")} Rate waren ${listed(dates)} fällig und sind"
            else -> "Die $first. bis ${due.size}. Rate waren bis zum ${due.last().format(df)} fällig und sind"
        }
        return "Vereinbart ist die Zahlung in Raten. $which noch nicht vollständig eingegangen."
    }

    private fun listed(l: List<String>, each: String = "") = l.dropLast(1).joinToString(", $each") + " und $each" + l.last()

    private fun later(amount: Double, next: LocalDate) =
        "Weitere ${eur.format(amount)} sind nach dem Ratenplan später fällig, die nächste Rate am ${next.format(df)}."

    fun amountLabel(r: Reminder, invoiceNumber: String) = (if (r.firstInstallment == null) "Offener" else "Fälliger") + " Betrag aus Rechnung $invoiceNumber"

    /** In the list of letters on the invoice page. */
    fun amountInList(r: Reminder) = (if (r.firstInstallment == null) "offen " else "fällig ") + eur.format(r.openAmount)

    /** Instead of a letter, as long as no instalment is overdue. */
    fun notYet(next: LocalDate) = "Es ist noch keine Rate überfällig. Die nächste ist am ${next.format(df)} fällig."
}
