package de.chc.rechnung.belege

import de.chc.rechnung.ui.components.FormPart
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A receipt as its form holds it. [newPhoto]: a photo or file was chosen that is not stored yet. */
internal data class ReceiptRecord(val expense: Expense, val lines: List<ExpenseLine>, val newPhoto: Boolean = false)

/**
 * 773: a receipt in parts, so that its form saves only what the user has changed. Export mark, tax deduction at entry and change stamps
 * are never the form's. Amount, rate, category and the split are one part: only together they can be booked.
 */
internal object ExpenseParts {
    private fun part(key: String, label: String, show: (Expense) -> String, value: (Expense) -> String = show, take: (Expense, Expense) -> Expense) =
        FormPart<ReceiptRecord>(key, label, { value(it.expense) }, { show(it.expense) }) { a, b -> a.copy(expense = take(a.expense, b.expense)) }

    private fun booked(r: ReceiptRecord) = r.lines.takeIf { it.size >= 2 }
        ?: listOf(ExpenseLine(expenseId = 0, taxRate = r.expense.taxRate, gross = r.expense.gross, category = r.expense.category))

    val all: List<FormPart<ReceiptRecord>> = listOf(
        part("date", "Datum auf dem Beleg", { it.date.format(DateTimeFormatter.ofPattern("dd.MM.yyyy")) }) { a, b -> a.copy(date = b.date) },
        part("supplier", "Lieferant / Geschäft", { it.supplier }) { a, b -> a.copy(supplier = b.supplier) },
        FormPart("amount", "Betrag, MwSt. und Kategorie",
            { r -> booked(r).joinToString("|") { "${it.taxRate.name};${it.gross};${it.category}" } },
            { r ->
                val parts = booked(r)
                parts.joinToString("\n") { Belege.splitText(listOf(it)) } + if (parts.size < 2) "" else "\nSumme: " + "%.2f €".format(Locale.GERMANY, r.expense.gross)
            }
        ) { a, b -> a.copy(lines = b.lines, expense = a.expense.copy(gross = b.expense.gross, taxRate = b.expense.taxRate, category = b.expense.category)) },
        part("paidWith", "Bezahlt mit", { it.paidWithEnum.label }) { a, b -> a.copy(paidWith = b.paidWith) },
        part("receiptNumber", "Belegnummer", { it.receiptNumber }) { a, b -> a.copy(receiptNumber = b.receiptNumber) },
        part("note", "Notiz", { it.note }) { a, b -> a.copy(note = b.note) },
        FormPart("photo", "Foto/Datei", { if (it.newPhoto) "neu" else it.expense.fileName.orEmpty() },
            { if (it.newPhoto) "das Foto oder die Datei, die Sie gerade gewählt haben" else if (it.expense.fileName == null) "kein Foto" else "das inzwischen gespeicherte Foto" }
        ) { a, b -> a.copy(newPhoto = b.newPhoto) },
    )
}
