package de.chc.rechnung.print

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import de.chc.rechnung.einvoice.EInvoicePlausibility
import de.chc.rechnung.einvoice.EInvoiceReader
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.format.DateTimeFormatter

/**
 * Print view ("Lesefassung") of a received e-invoice (build 722, Claas 07.12.2026). An XRechnung is pure XML that a
 * person cannot read; this renders its content on DIN A4 pages – for printing, and next to the original in the
 * tax-advisor ZIP. The page header says plainly that the XML original is the legally relevant document.
 */
object ReceivedInvoicePdfRenderer {
    private val df = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    const val HEADER = "Lesefassung einer E-Rechnung – erstellt von Kontor. Maßgeblich ist die Originaldatei."

    fun fileName(originalStoredName: String) = originalStoredName.substringBeforeLast('.') + "_Lesefassung.pdf"

    fun renderBytes(inv: EInvoiceReader.Invoice, originalName: String, findings: List<EInvoicePlausibility.Finding>): ByteArray {
        val doc = render(inv, originalName, findings)
        return try { ByteArrayOutputStream().also { doc.writeTo(it) }.toByteArray() } finally { doc.close() }
    }

    fun render(inv: EInvoiceReader.Invoice, originalName: String, findings: List<EInvoicePlausibility.Finding>): PdfDocument = newPdf { doc ->
        val w = Writer(doc, originalName)
        // The page is finished also when drawing fails (see [page]).
        try { w.newPage(); draw(w, inv, findings) } finally { w.finish() }
    }

    private fun money(v: BigDecimal?, cur: String) = if (v == null) "–" else
        v.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',').let { s ->
            val neg = s.startsWith("-"); val (i, d) = s.removePrefix("-").split(',')
            (if (neg) "-" else "") + i.reversed().chunked(3).joinToString(".").reversed() + "," + d
        } + " " + cur.ifBlank { "EUR" }

    private fun pct(v: BigDecimal?) = v?.stripTrailingZeros()?.toPlainString()?.replace('.', ',')?.let { "$it %" } ?: "–"

    private fun draw(w: Writer, inv: EInvoiceReader.Invoice, findings: List<EInvoicePlausibility.Finding>) {
        val cur = inv.currency
        w.text(inv.title + " " + inv.number, w.title)
        w.gap(2f)
        w.columns(
            listOf("Von", inv.seller.name) + party(inv.seller),
            listOf("An", inv.buyer.name) + party(inv.buyer)
        )
        w.gap(3f)
        w.kv("Rechnungsnummer", inv.number)
        inv.issueDate?.let { w.kv("Rechnungsdatum", it.format(df)) }
        inv.deliveryDate?.let { w.kv("Lieferung/Leistung", it.format(df)) }
        inv.dueDate?.let { w.kv("Fällig am", it.format(df)) }
        if (inv.buyerReference.isNotBlank()) w.kv("Ihre Referenz", inv.buyerReference)
        w.kv("Format", "${if (inv.profile.contains("xrechnung", true)) "XRechnung" else "EN 16931"} · ${inv.syntax} · ${inv.sourceKind}")
        w.gap(4f)
        w.text("Positionen", w.bold)
        w.rule()
        inv.lines.forEach { l ->
            w.row(l.name.ifBlank { "Position ${l.position}" }, money(l.lineTotal, cur))
            val qty = l.quantity?.stripTrailingZeros()?.toPlainString()?.replace('.', ',')
            val detail = listOfNotNull(
                qty?.let { "$it ${l.unitCode}".trim() },
                l.netPrice?.let { "je " + money(it, cur) + " netto" },
                l.vatPercent?.let { "USt " + pct(it) }
            ).joinToString(" · ")
            if (detail.isNotBlank()) w.text(detail, w.small)
        }
        w.rule()
        w.row("Summe netto", money(inv.taxBasisTotal ?: inv.lineTotal, cur))
        inv.allowanceTotal?.takeIf { it.signum() != 0 }?.let { w.row("Rabatte", "-" + money(it, cur)) }
        inv.chargeTotal?.takeIf { it.signum() != 0 }?.let { w.row("Zuschläge", money(it, cur)) }
        inv.taxes.forEach { t ->
            val label = when (t.category) {
                "E" -> "Steuerfrei" + (t.reason.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: "")
                "AE" -> "Steuerschuldnerschaft des Leistungsempfängers"
                "Z" -> "Nullsatz"
                else -> "USt ${pct(t.percent)} auf ${money(t.basis, cur)}"
            }
            w.row(label, money(t.amount, cur))
        }
        w.row("Gesamt", money(inv.grandTotal, cur), bold = true)
        if (inv.prepaid != null && inv.prepaid.signum() != 0) w.row("Bereits bezahlt", money(inv.prepaid, cur))
        if (inv.duePayable != null && inv.duePayable != inv.grandTotal) w.row("Zu zahlen", money(inv.duePayable, cur), bold = true)
        if (inv.iban.isNotBlank() || inv.paymentTerms.isNotBlank()) {
            w.gap(4f); w.text("Bezahlen", w.bold)
            if (inv.iban.isNotBlank()) w.kv("IBAN", inv.iban.chunked(4).joinToString(" "))
            if (inv.bic.isNotBlank()) w.kv("BIC", inv.bic)
            if (inv.accountName.isNotBlank()) w.kv("Kontoinhaber", inv.accountName)
            if (inv.paymentReference.isNotBlank()) w.kv("Verwendungszweck", inv.paymentReference)
            if (inv.paymentTerms.isNotBlank()) w.para(inv.paymentTerms, w.small)
        }
        if (inv.notes.isNotEmpty()) {
            w.gap(4f); w.text("Hinweise auf der Rechnung", w.bold)
            inv.notes.forEach { w.para(it, w.small) }
        }
        w.gap(4f)
        w.text("Plausibilitätsprüfung durch Kontor (keine formale Prüfung)", w.bold)
        if (findings.isEmpty()) w.para("Beträge und Pflichtangaben sind plausibel.", w.small)
        else findings.forEach { f -> w.para((if (f.level == EInvoicePlausibility.Level.WARNING) "⚠ " else "• ") + f.text, w.small) }
    }

    private fun party(p: EInvoiceReader.Party): List<String> = listOfNotNull(
        p.street.ifBlank { null },
        "${p.postalCode} ${p.city}".trim().ifBlank { null },
        p.country.takeIf { it.isNotBlank() && it != "DE" },
        p.vatId.ifBlank { null }?.let { "USt-IdNr. $it" },
        p.taxNumber.ifBlank { null }?.let { "Steuernummer $it" },
        p.email.ifBlank { null }
    )

    /** Simple top-to-bottom page writer with automatic page breaks (all positions in mm). */
    private class Writer(val doc: PdfDocument, val originalName: String) {
        private fun paint(size: Float, bold: Boolean = false, grey: Boolean = false) = Paint().apply {
            isAntiAlias = true; textSize = size; color = if (grey) Color.DKGRAY else Color.BLACK
            typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
        val normal = paint(10f); val bold = paint(10f, bold = true); val small = paint(8.5f, grey = true); val title = paint(15f, bold = true)
        private val left = 20f; private val right = 190f; private val top = 28f; private val bottom = 280f
        private var pageNo = 0
        private var page: PdfDocument.Page? = null
        private val cv: Canvas get() = page!!.canvas
        var y = 0f

        fun newPage() {
            page?.let { doc.finishPage(it) }
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(mmToPt(210f).toInt(), mmToPt(297f).toInt(), pageNo).create())
            cv.drawText(HEADER, mmToPt(left), mmToPt(12f), small)
            cv.drawText("Original: $originalName · Seite $pageNo", mmToPt(left), mmToPt(16f), small)
            y = top
        }

        private fun need(mm: Float) { if (y + mm > bottom) newPage() }
        private fun lineMm(p: Paint) = p.textSize * 0.45f + 1.2f

        fun gap(mm: Float) { y += mm }
        fun text(s: String, p: Paint = normal) { need(lineMm(p)); cv.drawText(s, mmToPt(left), mmToPt(y), p); y += lineMm(p) }
        fun kv(k: String, v: String) { need(lineMm(normal)); cv.drawText(k, mmToPt(left), mmToPt(y), small); cv.drawText(v, mmToPt(left + 45f), mmToPt(y), normal); y += lineMm(normal) }
        fun row(l: String, r: String, bold: Boolean = false) {
            val p = if (bold) this.bold else normal
            need(lineMm(p))
            val maxL = mmToPt(right - left - 40f)
            var label = l
            while (p.measureText(label) > maxL && label.length > 4) label = label.dropLast(2) + "…"
            cv.drawText(label, mmToPt(left), mmToPt(y), p)
            cv.drawText(r, mmToPt(right) - p.measureText(r), mmToPt(y), p)
            y += lineMm(p)
        }
        fun rule() { need(2f); cv.drawLine(mmToPt(left), mmToPt(y - 2.5f), mmToPt(right), mmToPt(y - 2.5f), small); y += 1.5f }
        fun para(s: String, p: Paint = normal) {
            for (raw in s.split("\n")) {
                var line = ""
                for (word in raw.split(" ")) {
                    val cand = if (line.isEmpty()) word else "$line $word"
                    if (p.measureText(cand) > mmToPt(right - left) && line.isNotEmpty()) { text(line, p); line = word } else line = cand
                }
                if (line.isNotEmpty()) text(line, p)
            }
        }
        fun columns(a: List<String>, b: List<String>) {
            val rows = maxOf(a.size, b.size)
            for (i in 0 until rows) {
                val p = if (i == 0) small else if (i == 1) bold else normal
                need(lineMm(p))
                a.getOrNull(i)?.let { cv.drawText(it.take(48), mmToPt(left), mmToPt(y), p) }
                b.getOrNull(i)?.let { cv.drawText(it.take(48), mmToPt(left + 88f), mmToPt(y), p) }
                y += lineMm(p)
            }
        }
        fun finish() { page?.let { doc.finishPage(it) }; page = null }
    }
}
