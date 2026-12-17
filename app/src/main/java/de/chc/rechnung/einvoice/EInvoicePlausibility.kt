package de.chc.rechnung.einvoice

import de.chc.rechnung.data.BusinessSettings
import de.chc.rechnung.domain.PostalDirectory
import de.chc.rechnung.domain.Validation
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Plausibility check of a received e-invoice (build 722, Claas 07.12.2026). Warnings only – never blocks, never
 * changes the file. It is NOT a formal validation (no KoSIT/Schematron): it answers "do the figures add up, are the
 * § 14 Abs. 4 UStG details there, is it addressed to me?" in plain German.
 */
object EInvoicePlausibility {

    enum class Level { WARNING, HINT }

    data class Finding(val level: Level, val text: String)

    /** Rounding tolerance per comparison (one cent, two for sums of several rounded amounts). */
    private val CENT = BigDecimal("0.01")
    private val TWO_CENTS = BigDecimal("0.02")

    /** Gross amount up to which a "Kleinbetragsrechnung" (§ 33 UStDV) needs fewer details. */
    val SMALL_INVOICE_LIMIT = BigDecimal("250")

    fun check(inv: EInvoiceReader.Invoice, own: BusinessSettings?): List<Finding> {
        val out = mutableListOf<Finding>()
        fun warn(t: String) { out += Finding(Level.WARNING, t) }
        fun hint(t: String) { out += Finding(Level.HINT, t) }
        fun eur(v: BigDecimal) = v.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',') + " " + inv.currency.ifBlank { "EUR" }
        fun differs(a: BigDecimal?, b: BigDecimal?, tol: BigDecimal = CENT) = a != null && b != null && (a - b).abs() > tol

        // ------------------------------------------------------------- figures
        val lineSum = inv.lines.mapNotNull { it.lineTotal }.takeIf { it.size == inv.lines.size && it.isNotEmpty() }?.fold(BigDecimal.ZERO, BigDecimal::add)
        if (differs(lineSum, inv.lineTotal, TWO_CENTS)) warn("Die Positionen ergeben ${eur(lineSum!!)}, die Rechnung nennt als Summe ${eur(inv.lineTotal!!)}.")
        inv.lines.forEach { l ->
            val q = l.quantity; val p = l.netPrice; val t = l.lineTotal
            if (q != null && p != null && t != null && (q * p - t).abs() > TWO_CENTS && (q * p).signum() != 0)
                hint("Position ${l.position.ifBlank { l.name }}: Menge × Preis = ${eur(q * p)}, angegeben sind ${eur(t)}. " +
                    "Das kann an einer Preiseinheit (z. B. Preis je 100 Stück) liegen – bitte kurz prüfen.")
        }
        val expectedBasis = inv.lineTotal?.let { it - (inv.allowanceTotal ?: BigDecimal.ZERO) + (inv.chargeTotal ?: BigDecimal.ZERO) }
        if (differs(expectedBasis, inv.taxBasisTotal)) warn("Summe netto passt nicht: Positionen minus Rabatte plus Zuschläge = ${eur(expectedBasis!!)}, angegeben ${eur(inv.taxBasisTotal!!)}.")
        inv.taxes.forEach { t ->
            val pct = t.percent; val basis = t.basis; val amount = t.amount
            if (pct != null && basis != null && amount != null) {
                val expected = (basis * pct).divide(BigDecimal(100), 2, RoundingMode.HALF_UP)
                if ((expected - amount).abs() > CENT) warn("USt ${pct.stripTrailingZeros().toPlainString().replace('.', ',')} %: ${eur(basis)} × Satz = ${eur(expected)}, angegeben ${eur(amount)}.")
            }
            if (t.category == "E" && t.reason.isBlank()) warn("Steuerfreie Rechnung ohne Begründung (z. B. „Kleinunternehmer gem. § 19 UStG“).")
        }
        val taxSum = inv.taxes.mapNotNull { it.amount }.takeIf { it.size == inv.taxes.size && it.isNotEmpty() }?.fold(BigDecimal.ZERO, BigDecimal::add)
        if (differs(taxSum, inv.taxTotal, TWO_CENTS)) warn("Die Steuerbeträge ergeben ${eur(taxSum!!)}, die Rechnung nennt ${eur(inv.taxTotal!!)}.")
        val expectedGross = inv.taxBasisTotal?.let { b -> inv.taxTotal?.let { b + it } ?: if (inv.taxes.all { it.amount == null || it.amount.signum() == 0 }) b else null }
        if (differs(expectedGross, inv.grandTotal)) warn("Gesamtbetrag passt nicht: netto + USt = ${eur(expectedGross!!)}, angegeben ${eur(inv.grandTotal!!)}.")
        val expectedDue = inv.grandTotal?.let { it - (inv.prepaid ?: BigDecimal.ZERO) }
        if (differs(expectedDue, inv.duePayable)) warn("Zahlbetrag passt nicht: Gesamt minus bereits bezahlt = ${eur(expectedDue!!)}, angegeben ${eur(inv.duePayable!!)}.")

        // ------------------------------------------------------------- § 14 Abs. 4 UStG details
        val gross = inv.grandTotal ?: inv.duePayable
        val small = gross != null && gross.abs() <= SMALL_INVOICE_LIMIT
        val s = inv.seller
        if (s.name.isBlank()) warn("Name des Rechnungsstellers fehlt.")
        if (s.street.isBlank() || s.postalCode.isBlank() || s.city.isBlank()) warn("Anschrift des Rechnungsstellers ist unvollständig.")
        if (!small && s.vatId.isBlank() && s.taxNumber.isBlank()) warn("Steuernummer oder USt-IdNr. des Rechnungsstellers fehlt.")
        if (!small) {
            val b = inv.buyer
            if (b.name.isBlank()) warn("Name des Empfängers fehlt.")
            if (b.street.isBlank() || b.postalCode.isBlank() || b.city.isBlank()) warn("Anschrift des Empfängers ist unvollständig.")
        }
        if (inv.number.isBlank()) warn("Rechnungsnummer fehlt.")
        if (inv.issueDate == null) warn("Rechnungsdatum fehlt.")
        if (inv.deliveryDate == null) hint("Kein Liefer-/Leistungsdatum in den Daten. Erlaubt, wenn es dem Rechnungsdatum entspricht und das auf der Rechnung steht (oft in den Hinweisen).")
        if (inv.lines.isEmpty()) warn("Keine Positionen: Menge und Art der Leistung fehlen.")
        inv.lines.filter { it.name.isBlank() }.forEach { warn("Position ${it.position}: Bezeichnung fehlt.") }
        if (inv.taxes.isEmpty() && !small) warn("Keine Angaben zur Umsatzsteuer (Steuersatz und -betrag oder Hinweis auf Steuerbefreiung).")
        if (inv.iban.isNotBlank()) Validation.iban(inv.iban)?.let { warn("IBAN des Rechnungsstellers: $it. Vor dem Überweisen bitte beim Absender nachfragen.") }

        // ------------------------------------------------------------- addressed to me?
        if (own != null) {
            val ownNames = listOf(own.businessName, own.ownerName).map(::nameKey).filter { it.length >= 3 }
            val buyerName = nameKey(inv.buyer.name)
            val nameFits = ownNames.isEmpty() || buyerName.isEmpty() || ownNames.any { buyerName.contains(it) || it.contains(buyerName) }
            val plzFits = own.postalCode.isBlank() || inv.buyer.postalCode.isBlank() || own.postalCode.trim() == inv.buyer.postalCode.trim()
            if (!nameFits && !plzFits) warn("Die Rechnung scheint nicht an Sie adressiert zu sein (Empfänger: ${inv.buyer.name.ifBlank { "–" }}, ${inv.buyer.postalCode} ${inv.buyer.city}).")
            else if (!nameFits) hint("Empfängername „${inv.buyer.name}“ weicht von Ihrem Namen unter Betrieb → Firmendaten & Steuer ab.")
            else if (!plzFits) hint("Empfänger-PLZ ${inv.buyer.postalCode} weicht von Ihrer PLZ ${own.postalCode} ab.")
            if (own.vatId.isNotBlank() && inv.buyer.vatId.isNotBlank() && own.vatId.replace(" ", "").uppercase() != inv.buyer.vatId.replace(" ", "").uppercase())
                warn("Die USt-IdNr. des Empfängers (${inv.buyer.vatId}) ist nicht Ihre (${own.vatId}).")
        }
        // Seller address against the PLZ directory (only when it is loaded – never a reason to doubt the invoice by itself).
        val r = PostalDirectory.check(s.country.ifBlank { "DE" }, s.postalCode, s.city)
        if (r is PostalDirectory.Result.Mismatch || r is PostalDirectory.Result.UnknownPostalCode)
            hint("Anschrift des Rechnungsstellers: " + PostalDirectory.message(r, s.postalCode).orEmpty())
        return out
    }

    private fun nameKey(s: String) = PostalDirectory.normalize(s)
        .split(' ').filter { it !in setOf("gmbh", "ug", "kg", "co", "ohg", "gbr", "e", "k", "ek", "inh", "inhaber", "und", "haftungsbeschraenkt") }
        .joinToString(" ")
}
