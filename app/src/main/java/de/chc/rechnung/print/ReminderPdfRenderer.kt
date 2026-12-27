package de.chc.rechnung.print

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Reminder
import de.chc.rechnung.domain.InstallmentPlan
import de.chc.rechnung.domain.ReminderWords
import de.chc.rechnung.domain.Reminders
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The reminder letter (0.8.0): DIN A4, sender line, recipient, date, title, text by stage,
 * amounts, new deadline, bank details. Uses the invoice's frozen customer/issuer data, so the
 * letter shows the same addresses as the invoice it refers to.
 */
object ReminderPdfRenderer {
    private val eur = NumberFormat.getCurrencyInstance(Locale.GERMANY)
    private val df = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    fun fileName(reminder: Reminder, invoiceNumber: String?) =
        "${reminder.title.replace(".", "").replace(" ", "_")}_${invoiceNumber ?: reminder.invoiceId}"

    /** The letter's text ([ReminderWords]); [previous] as from [load]. */
    fun bodyText(r: Reminder, invoiceNumber: String, invoiceDate: String, previous: List<Reminder>, dueDates: List<LocalDate> = emptyList()): String =
        ReminderWords.body(r, invoiceNumber, invoiceDate, if (r.firstInstallment == null) previous.filter { it.level < r.level } else previous, dueDates)

    private fun plan(data: InvoiceRenderData) = InstallmentPlan.schedule(BigDecimal.ZERO, data.installmentCount, data.installmentInterval, data.effectiveFirstDue)

    val pageWidthPt get() = mmToPt(210f).toInt()
    val pageHeightPt get() = mmToPt(297f).toInt()

    suspend fun render(app: RechnungApp, reminder: Reminder): PdfDocument {
        val (data, previous) = load(app, reminder)
        return newPdf { doc -> doc.page(pageWidthPt, pageHeightPt, 1) { draw(it, reminder, data, previous) } }
    }

    suspend fun load(app: RechnungApp, reminder: Reminder): Pair<InvoiceRenderData, List<Reminder>> {
        val (_, data) = InvoiceRenderDataLoader.load(app, reminder.invoiceId) ?: throw de.chc.rechnung.ui.components.Refusal("Rechnung nicht gefunden.")
        val all = app.database.reminderDao().getForInvoice(reminder.invoiceId)
        if (data.installmentCount <= 1) return data to all
        // In instalments a later letter can have a lower stage: only what was sent before, and only about the same instalment.
        val before = all.filter { Reminders.inOrder.compare(it, reminder) < 0 }.sortedWith(Reminders.inOrder)
        val first = reminder.firstInstallment?.let { plan(data)[it - 1] } ?: return data to before
        return data to before.filter { Reminders.isAbout(it, first) }
    }

    /** Draws the letter onto any canvas in PDF points (tests use a bitmap). */
    fun draw(cv: Canvas, reminder: Reminder, data: InvoiceRenderData, previous: List<Reminder>) {
        val b = data.business; val c = data.customer
        fun p(size: Float, bold: Boolean = false, grey: Boolean = false) = Paint().apply {
            isAntiAlias = true; textSize = size; color = if (grey) Color.DKGRAY else Color.BLACK
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, if (bold) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
        }
        fun t(text: String, x: Float, y: Float, paint: Paint) = cv.drawText(text, mmToPt(x), mmToPt(y), paint)
        fun tr(text: String, xRight: Float, y: Float, paint: Paint) = cv.drawText(text, mmToPt(xRight) - paint.measureText(text), mmToPt(y), paint)
        /** Word-wrapped paragraph; returns the y after it. */
        fun para(text: String, x: Float, y0: Float, widthMm: Float, paint: Paint, lineMm: Float = 5.2f): Float {
            var y = y0
            for (raw in text.split("\n")) {
                var line = ""
                for (w in raw.split(" ")) {
                    val cand = if (line.isEmpty()) w else "$line $w"
                    if (paint.measureText(cand) > mmToPt(widthMm) && line.isNotEmpty()) { t(line, x, y, paint); y += lineMm; line = w } else line = cand
                }
                if (line.isNotEmpty()) { t(line, x, y, paint); y += lineMm }
            }
            return y
        }
        // Letterhead
        t(b.businessName, 25f, 22f, p(14f, true))
        listOfNotNull(b.ownerName.ifBlank { null }, b.streetLine.ifBlank { null }, "${b.postalCode} ${b.city}".trim().ifBlank { null }).forEachIndexed { i, s -> t(s, 25f, 28f + i * 4.6f, p(9.5f)) }
        listOfNotNull(b.phone.ifBlank { null }?.let { "${b.phoneLabel.ifBlank { "Tel." }} $it" }, b.email.ifBlank { null }).forEachIndexed { i, s -> tr(s, 185f, 28f + i * 4.6f, p(9.5f)) }
        // Recipient (window position)
        t("${b.businessName} · ${b.streetLine} · ${b.postalCode} ${b.city}", 25f, 50f, p(7f, grey = true))
        listOfNotNull(c.name, de.chc.rechnung.domain.Address.streetLine(c.street, c.houseNumber).ifBlank { null }, "${c.postalCode} ${c.city}".trim().ifBlank { null })
            .forEachIndexed { i, s -> t(s, 25f, 57f + i * 5f, p(11f)) }
        tr(reminder.date.format(df), 185f, 92f, p(10.5f))
        // Title + body
        t(reminder.title, 25f, 105f, p(15f, true))
        var y = 117f
        t("Sehr geehrte Damen und Herren,", 25f, y, p(10.5f)); y += 8f
        y = para(bodyText(reminder, data.invoiceNumberOrDraftLabel, data.invoiceDate.format(df), previous, plan(data).map { it.dueDate }), 25f, y, 160f, p(10.5f))
        y += 6f
        // Amounts
        val rows = mutableListOf(ReminderWords.amountLabel(reminder, data.invoiceNumberOrDraftLabel) to reminder.openAmount)
        if (reminder.fee > 0) rows += "Mahngebühr" to reminder.fee
        rows.forEach { (label, v) -> t(label, 25f, y, p(10.5f)); tr(eur.format(v), 185f, y, p(10.5f)); y += 6f }
        cv.drawLine(mmToPt(120f), mmToPt(y - 3.5f), mmToPt(185f), mmToPt(y - 3.5f), p(10f))
        t("Zu zahlen bis ${reminder.deadline.format(df)}", 25f, y + 1f, p(11f, true)); tr(eur.format(reminder.openAmount + reminder.fee), 185f, y + 1f, p(11f, true))
        y += 12f
        if (b.iban.isNotBlank()) {
            y = para("Bankverbindung: ${listOf(b.accountHolder.ifBlank { b.businessName }, b.bankName, "IBAN ${b.iban}", b.bic.ifBlank { null }?.let { "BIC $it" }).filterNotNull().filter { it.isNotBlank() }.joinToString(" · ")}" +
                "\nVerwendungszweck: Rechnung ${data.invoiceNumberOrDraftLabel}", 25f, y, 160f, p(10f))
            y += 4f
        }
        t("Mit freundlichen Grüßen", 25f, y + 4f, p(10.5f))
        t(b.ownerName.ifBlank { b.businessName }, 25f, y + 16f, p(10.5f))
        // Footer
        val tax = listOfNotNull(b.taxNumber.ifBlank { null }?.let { "Steuernummer $it" }, b.vatId.ifBlank { null }?.let { "USt-IdNr. $it" }).joinToString(" · ")
        if (tax.isNotBlank()) t(tax, 25f, 285f, p(8f, grey = true))
    }
}
