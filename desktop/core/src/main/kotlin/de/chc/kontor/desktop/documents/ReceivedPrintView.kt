package de.chc.kontor.desktop.documents

import de.chc.kontor.desktop.data.DesktopSettings
import de.chc.rechnung.domain.PostalDirectory
import de.chc.rechnung.einvoice.EInvoicePlausibility
import de.chc.rechnung.einvoice.EInvoiceReader
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDFont
import org.apache.pdfbox.pdmodel.font.PDType0Font
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.format.DateTimeFormatter

/** The tablet's e-invoice check on the PC (D-W13): PLZ data loaded once from the classpath. */
object EInvoiceCheck {
    @Synchronized fun ensurePlz() {
        if (PostalDirectory.isLoaded) return
        val streams = listOf("DE", "AT", "CH").mapNotNull { cc -> javaClass.getResourceAsStream("/plz/$cc.tsv")?.let { cc to it } }.toMap()
        PostalDirectory.initFrom(streams)
    }

    fun findings(inv: EInvoiceReader.Invoice, own: DesktopSettings?): List<EInvoicePlausibility.Finding> {
        ensurePlz()
        return EInvoicePlausibility.check(inv, own)
    }
}

/**
 * DESKTOP PORT (D-W13) of app/…/print/ReceivedInvoicePdfRenderer.kt (build 722): the "Lesefassung" of a received
 * e-invoice. Same content, order, wording, file name and page geometry (mm); Android's Canvas is replaced by PDFBox and
 * the system font by DM Sans. ContractTest checks that the texts used here still match the tablet's file.
 */
object ReceivedPrintView {
    private val df = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    const val HEADER = "Lesefassung einer E-Rechnung – erstellt von Kontor. Maßgeblich ist die Originaldatei."

    fun fileName(originalStoredName: String) = originalStoredName.substringBeforeLast('.') + "_Lesefassung.pdf"

    fun renderBytes(inv: EInvoiceReader.Invoice, originalName: String, findings: List<EInvoicePlausibility.Finding>): ByteArray =
        PDDocument().use { doc ->
            val w = Writer(doc, originalName)
            draw(w, inv, findings)
            w.finish()
            ByteArrayOutputStream().also { doc.save(it) }.toByteArray()
        }

    private fun money(v: BigDecimal?, cur: String) = if (v == null) "–" else
        v.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',').let { s ->
            val neg = s.startsWith("-"); val (i, d) = s.removePrefix("-").split(',')
            (if (neg) "-" else "") + i.reversed().chunked(3).joinToString(".").reversed() + "," + d
        } + " " + cur.ifBlank { "EUR" }

    private fun pct(v: BigDecimal?) = v?.stripTrailingZeros()?.toPlainString()?.replace('.', ',')?.let { "$it %" } ?: "–"

    // Same sequence as the tablet's draw().
    private fun draw(w: Writer, inv: EInvoiceReader.Invoice, findings: List<EInvoicePlausibility.Finding>) {
        val cur = inv.currency
        w.text(inv.title + " " + inv.number, w.title)
        w.gap(2f)
        w.columns(listOf("Von", inv.seller.name) + party(inv.seller), listOf("An", inv.buyer.name) + party(inv.buyer))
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
        val prepaid = inv.prepaid
        if (prepaid != null && prepaid.signum() != 0) w.row("Bereits bezahlt", money(prepaid, cur))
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

    private fun mmToPt(mm: Float) = mm * 72f / 25.4f

    private class Style(val font: PDFont, val size: Float, val grey: Boolean)

    /** Top-to-bottom page writer with automatic page breaks, positions in mm from the top-left (as on the tablet). */
    private class Writer(val doc: PDDocument, val originalName: String) {
        private fun load(name: String): PDFont = javaClass.getResourceAsStream("/fonts/$name")!!.use { PDType0Font.load(doc, it) }
        private val regular = load("dm_sans_regular.ttf"); private val boldFont = load("dm_sans_bold.ttf")
        val normal = Style(regular, 10f, false); val bold = Style(boldFont, 10f, false)
        val small = Style(regular, 8.5f, true); val title = Style(boldFont, 15f, false)
        private val left = 20f; private val right = 190f; private val top = 28f; private val bottom = 280f
        private val height = PDRectangle.A4.height
        private var pageNo = 0
        private var cs: PDPageContentStream? = null
        var y = 0f

        init { newPage() }

        /** Characters the font lacks (e.g. ⚠ in DM Sans) are replaced, so a supplier's text can never break the PDF. */
        private fun safe(s: String, f: PDFont): String = buildString {
            s.codePoints().forEach { cp ->
                val ch = String(Character.toChars(cp))
                append(if (runCatching { f.encode(ch) }.isSuccess) ch else if (ch == "⚠") "!" else "?")
            }
        }
        private fun width(s: String, st: Style) = st.font.getStringWidth(safe(s, st.font)) / 1000f * st.size

        private fun draw(s: String, xPt: Float, yMm: Float, st: Style) {
            val c = cs!!
            c.beginText(); c.setFont(st.font, st.size)
            if (st.grey) c.setNonStrokingColor(0.27f, 0.27f, 0.27f) else c.setNonStrokingColor(0f, 0f, 0f)
            c.newLineAtOffset(xPt, height - mmToPt(yMm)); c.showText(safe(s, st.font)); c.endText()
        }

        private fun newPage() {
            cs?.close()
            pageNo++
            val page = PDPage(PDRectangle.A4); doc.addPage(page)
            cs = PDPageContentStream(doc, page)
            draw(HEADER, mmToPt(left), 12f, small)
            draw("Original: $originalName · Seite $pageNo", mmToPt(left), 16f, small)
            y = top
        }

        private fun need(mm: Float) { if (y + mm > bottom) newPage() }
        private fun lineMm(st: Style) = st.size * 0.45f + 1.2f

        fun gap(mm: Float) { y += mm }
        fun text(s: String, st: Style = normal) { need(lineMm(st)); draw(s, mmToPt(left), y, st); y += lineMm(st) }
        fun kv(k: String, v: String) { need(lineMm(normal)); draw(k, mmToPt(left), y, small); draw(v, mmToPt(left + 45f), y, normal); y += lineMm(normal) }
        fun row(l: String, r: String, bold: Boolean = false) {
            val st = if (bold) this.bold else normal
            need(lineMm(st))
            val maxL = mmToPt(right - left - 40f)
            var label = l
            while (width(label, st) > maxL && label.length > 4) label = label.dropLast(2) + "…"
            draw(label, mmToPt(left), y, st)
            draw(r, mmToPt(right) - width(r, st), y, st)
            y += lineMm(st)
        }
        fun rule() {
            need(2f)
            val c = cs!!; val yy = height - mmToPt(y - 2.5f)
            c.setStrokingColor(0.27f, 0.27f, 0.27f); c.setLineWidth(0.5f)
            c.moveTo(mmToPt(left), yy); c.lineTo(mmToPt(right), yy); c.stroke()
            y += 1.5f
        }
        fun para(s: String, st: Style = normal) {
            for (raw in s.split("\n")) {
                var line = ""
                for (word in raw.split(" ")) {
                    val cand = if (line.isEmpty()) word else "$line $word"
                    if (width(cand, st) > mmToPt(right - left) && line.isNotEmpty()) { text(line, st); line = word } else line = cand
                }
                if (line.isNotEmpty()) text(line, st)
            }
        }
        fun columns(a: List<String>, b: List<String>) {
            for (i in 0 until maxOf(a.size, b.size)) {
                val st = if (i == 0) small else if (i == 1) bold else normal
                need(lineMm(st))
                a.getOrNull(i)?.let { draw(it.take(48), mmToPt(left), y, st) }
                b.getOrNull(i)?.let { draw(it.take(48), mmToPt(left + 88f), y, st) }
                y += lineMm(st)
            }
        }
        fun finish() { cs?.close(); cs = null }
    }
}
