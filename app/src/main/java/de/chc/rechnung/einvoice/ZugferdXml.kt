package de.chc.rechnung.einvoice

import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.PaymentTerms
import de.chc.rechnung.data.PaymentType
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.AttributeFormatter
import de.chc.rechnung.domain.InstallmentPlan
import de.chc.rechnung.domain.TaxCalculator
import de.chc.rechnung.domain.Validation
import de.chc.rechnung.print.InvoicePdfRenderer
import de.chc.rechnung.print.InvoiceRenderData
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * ZUGFeRD 2.x / Factur-X XML (UN/CEFACT CII D16B, semantic model EN 16931), 0.9.0.
 *
 * Profile EN 16931 by default; XRECHNUNG (German CIUS) when the buyer has a Leitweg-ID.
 * The element order follows the CII schema strictly — do not reorder.
 *
 * Mapping decisions (see docs/decisions-log.md, 01.12.2026):
 * - Kleinunternehmer (§ 19 UStG): every line VAT category E, 0 %, reason "Kleinunternehmer gemäß § 19 UStG".
 * - 19 % / 7 % → S; "0 % steuerfrei (§ 4 UStG)" → E; reverse charge (§ 13b) → AE.
 * - Whole-invoice discount → one document-level allowance per VAT category (exactly the
 *   difference [TaxCalculator] computes, so all totals match the printed invoice to the cent).
 * - Stornorechnung → type code 384 (corrected invoice) with negative quantities and a
 *   reference to the cancelled invoice (BT-25/BT-26).
 * - Cash on delivery → payment means 10 (cash), amount fully prepaid; otherwise 58 (SEPA transfer).
 */
object ZugferdXml {

    enum class Profile(val guideline: String) {
        EN16931("urn:cen.eu:en16931:2017"),
        XRECHNUNG("urn:cen.eu:en16931:2017#compliant#urn:xeinkauf.de:kosit:xrechnung_3.0")
    }

    /** Extra data the render data doesn't carry. */
    data class Extras(
        /** Leitweg-ID / buyer reference (BT-10); non-blank selects the XRechnung profile. */
        val buyerReference: String = "",
        /** Already paid at issue (cash on delivery); reduces the amount due (BT-113). */
        val prepaid: BigDecimal = BigDecimal.ZERO
    )

    private val d102 = DateTimeFormatter.BASIC_ISO_DATE

    fun profileFor(extras: Extras) = if (extras.buyerReference.isNotBlank()) Profile.XRECHNUNG else Profile.EN16931

    /** UN/ECE Recommendation 20 unit code for our unit labels; unknown units count as "one" (C62). */
    fun unitCode(label: String): String = when (label.trim().lowercase()) {
        "stück", "stk", "stk.", "st" -> "H87"
        "sack", "palette", "karton", "paket" -> "C62"
        "stunde", "std", "std.", "h" -> "HUR"
        "tag", "tage" -> "DAY"
        "woche" -> "WEE"
        "monat" -> "MON"
        "m", "meter", "lfm" -> "MTR"
        "km" -> "KMT"
        "m²", "m2", "qm" -> "MTK"
        "m³", "m3", "ster", "rm", "raummeter", "srm", "schüttraummeter", "fm", "festmeter", "cbm" -> "MTQ"
        "l", "liter" -> "LTR"
        "kg" -> "KGM"
        "t", "tonne" -> "TNE"
        "pauschal", "psch", "psch." -> "LS"
        else -> "C62"
    }

    private data class Category(val code: String, val percent: BigDecimal, val reason: String?)

    private fun category(rate: TaxRateType, ku: Boolean): Category = when {
        ku -> Category("E", BigDecimal.ZERO, "Kleinunternehmer gemäß § 19 UStG")
        rate == TaxRateType.STANDARD -> Category("S", BigDecimal("19"), null)
        rate == TaxRateType.REDUCED -> Category("S", BigDecimal("7"), null)
        rate == TaxRateType.ZERO -> Category("E", BigDecimal.ZERO, "Steuerfrei gemäß § 4 UStG")
        else -> Category("AE", BigDecimal.ZERO, "Steuerschuldnerschaft des Leistungsempfängers (§ 13b UStG)")
    }

    private fun money(v: BigDecimal) = v.setScale(2, RoundingMode.HALF_UP).toPlainString()
    private fun pct(v: BigDecimal) = v.stripTrailingZeros().let { if (it.scale() < 0) it.setScale(0) else it }.toPlainString()
    private fun qty(v: Double) = BigDecimal.valueOf(v).stripTrailingZeros().let { if (it.scale() < 0) it.setScale(0) else it }.toPlainString()
    private fun price(v: Double) = BigDecimal.valueOf(v).setScale(4, RoundingMode.HALF_UP).stripTrailingZeros()
        .let { if (it.scale() < 2) it.setScale(2) else it }.toPlainString()
    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
    private fun date(d: LocalDate) = d.format(d102)
    private fun countryCode(name: String) = Validation.country(name).isoCode.ifBlank { "DE" }

    /** [toPay] is what the PDF divides, too: a final invoice without what was billed before. */
    private fun installments(data: InvoiceRenderData, toPay: BigDecimal): String {
        val eur = java.text.NumberFormat.getCurrencyInstance(java.util.Locale.GERMANY); val df = DateTimeFormatter.ofPattern("dd.MM.yyyy")
        return "Zahlbar in ${data.installmentCount} ${data.installmentInterval.adjective} Raten ohne Abzug:" +
            InstallmentPlan.schedule(toPay, data.installmentCount, data.installmentInterval, data.effectiveFirstDue)
                .joinToString("") { "\n${it.number}. Rate: ${eur.format(it.amount).replace('\u00a0', ' ')} fällig am ${it.dueDate.format(df)}" }
    }

    fun build(data: InvoiceRenderData, extras: Extras = Extras()): String {
        val ku = data.kleinunternehmer
        val b = data.business
        val c = data.customer
        // 733 (layout B): a final invoice carries the whole job as lines and totals; the partial invoices already
        // billed go into TotalPrepaidAmount (BT-113), so DuePayableAmount is what is still owed.
        val items = data.tableItems
        val totals = TaxCalculator.calculateInvoiceTotals(items, ku, data.discountPercent)
        val deducted = if (data.isFinalWithDeductions) InvoicePdfRenderer.deductionRows(data.copy(deductionsCombined = false)).fold(BigDecimal.ZERO) { a, r -> a + r.gross } else BigDecimal.ZERO
        val prepaid = (extras.prepaid + deducted).min(totals.grossTotal).max(BigDecimal.ZERO)
        val profile = profileFor(extras)
        val sb = StringBuilder()
        fun t(s: String) { sb.append(s) }

        t("""<?xml version="1.0" encoding="UTF-8"?>""")
        t("""<rsm:CrossIndustryInvoice xmlns:rsm="urn:un:unece:uncefact:data:standard:CrossIndustryInvoice:100" xmlns:qdt="urn:un:unece:uncefact:data:standard:QualifiedDataType:100" xmlns:ram="urn:un:unece:uncefact:data:standard:ReusableAggregateBusinessInformationEntity:100" xmlns:udt="urn:un:unece:uncefact:data:standard:UnqualifiedDataType:100">""")
        t("<rsm:ExchangedDocumentContext>")
        if (profile == Profile.XRECHNUNG) t("<ram:BusinessProcessSpecifiedDocumentContextParameter><ram:ID>urn:fdc:peppol.eu:2017:poacc:billing:01:1.0</ram:ID></ram:BusinessProcessSpecifiedDocumentContextParameter>")
        t("<ram:GuidelineSpecifiedDocumentContextParameter><ram:ID>${profile.guideline}</ram:ID></ram:GuidelineSpecifiedDocumentContextParameter>")
        t("</rsm:ExchangedDocumentContext>")

        // --- document header
        t("<rsm:ExchangedDocument>")
        t("<ram:ID>${esc(data.invoiceNumberOrDraftLabel)}</ram:ID>")
        t("<ram:TypeCode>${when { data.isStorno -> "384"; data.kind == de.chc.rechnung.data.InvoiceKind.PARTIAL -> "326"; else -> "380" }}</ram:TypeCode>")
        t("<ram:IssueDateTime><udt:DateTimeString format=\"102\">${date(data.invoiceDate)}</udt:DateTimeString></ram:IssueDateTime>")
        if (ku) t("<ram:IncludedNote><ram:Content>Gemäß § 19 UStG wird keine Umsatzsteuer berechnet.</ram:Content><ram:SubjectCode>REG</ram:SubjectCode></ram:IncludedNote>")
        if (data.isStorno) t("<ram:IncludedNote><ram:Content>${esc("Stornorechnung zu Rechnung ${data.stornoOfNumber}")}</ram:Content></ram:IncludedNote>")
        if (data.isFinalWithDeductions) {
            val eur = java.text.NumberFormat.getCurrencyInstance(java.util.Locale.GERMANY)
            val text = "Schlussrechnung. Abgezogen: " + InvoicePdfRenderer.deductionRows(data.copy(deductionsCombined = false)).joinToString("; ") {
                "${it.label}: netto ${eur.format(it.net)}, USt ${eur.format(it.tax)}, brutto ${eur.format(it.gross)}"
            }
            t("<ram:IncludedNote><ram:Content>${esc(text)}</ram:Content></ram:IncludedNote>")
        }
        t("</rsm:ExchangedDocument>")

        t("<rsm:SupplyChainTradeTransaction>")
        // --- lines
        items.forEachIndexed { i, item ->
            val line = TaxCalculator.calculateLine(item, ku)
            val cat = category(item.taxRateType, ku)
            t("<ram:IncludedSupplyChainTradeLineItem>")
            t("<ram:AssociatedDocumentLineDocument><ram:LineID>${i + 1}</ram:LineID></ram:AssociatedDocumentLineDocument>")
            t("<ram:SpecifiedTradeProduct><ram:Name>${esc(lineName(item, data))}</ram:Name></ram:SpecifiedTradeProduct>")
            t("<ram:SpecifiedLineTradeAgreement><ram:NetPriceProductTradePrice><ram:ChargeAmount>${price(item.unitPriceNet)}</ram:ChargeAmount></ram:NetPriceProductTradePrice></ram:SpecifiedLineTradeAgreement>")
            t("<ram:SpecifiedLineTradeDelivery><ram:BilledQuantity unitCode=\"${unitCode(item.unit)}\">${qty(item.quantity)}</ram:BilledQuantity></ram:SpecifiedLineTradeDelivery>")
            t("<ram:SpecifiedLineTradeSettlement>")
            t("<ram:ApplicableTradeTax><ram:TypeCode>VAT</ram:TypeCode><ram:CategoryCode>${cat.code}</ram:CategoryCode><ram:RateApplicablePercent>${pct(cat.percent)}</ram:RateApplicablePercent></ram:ApplicableTradeTax>")
            t("<ram:SpecifiedTradeSettlementLineMonetarySummation><ram:LineTotalAmount>${money(line.netTotal)}</ram:LineTotalAmount></ram:SpecifiedTradeSettlementLineMonetarySummation>")
            t("</ram:SpecifiedLineTradeSettlement>")
            t("</ram:IncludedSupplyChainTradeLineItem>")
        }

        // --- parties
        t("<ram:ApplicableHeaderTradeAgreement>")
        if (extras.buyerReference.isNotBlank()) t("<ram:BuyerReference>${esc(extras.buyerReference.trim())}</ram:BuyerReference>")
        t("<ram:SellerTradeParty>")
        // BR-CO-26: without a VAT ID the seller needs an identifier; Kleinunternehmer usually only have a
        // tax number, which (as scheme FC) does not count — so it is also given as seller identifier BT-29.
        if (b.vatId.isBlank() && b.taxNumber.isNotBlank()) t("<ram:ID>${esc(b.taxNumber)}</ram:ID>")
        t("<ram:Name>${esc(b.businessName.ifBlank { b.ownerName })}</ram:Name>")
        val contactName = b.ownerName.ifBlank { b.businessName }
        if (profile == Profile.XRECHNUNG || b.phone.isNotBlank() || b.email.isNotBlank()) {
            t("<ram:DefinedTradeContact><ram:PersonName>${esc(contactName)}</ram:PersonName>")
            if (b.phone.isNotBlank()) t("<ram:TelephoneUniversalCommunication><ram:CompleteNumber>${esc(b.phone)}</ram:CompleteNumber></ram:TelephoneUniversalCommunication>")
            if (b.email.isNotBlank()) t("<ram:EmailURIUniversalCommunication><ram:URIID>${esc(b.email)}</ram:URIID></ram:EmailURIUniversalCommunication>")
            t("</ram:DefinedTradeContact>")
        }
        address(sb, b.postalCode, b.streetLine, b.city, countryCode(b.country))
        if (b.email.isNotBlank()) t("<ram:URIUniversalCommunication><ram:URIID schemeID=\"EM\">${esc(b.email)}</ram:URIID></ram:URIUniversalCommunication>")
        if (b.vatId.isNotBlank()) t("<ram:SpecifiedTaxRegistration><ram:ID schemeID=\"VA\">${esc(b.vatId.replace(" ", ""))}</ram:ID></ram:SpecifiedTaxRegistration>")
        if (b.taxNumber.isNotBlank()) t("<ram:SpecifiedTaxRegistration><ram:ID schemeID=\"FC\">${esc(b.taxNumber)}</ram:ID></ram:SpecifiedTaxRegistration>")
        t("</ram:SellerTradeParty>")
        t("<ram:BuyerTradeParty>")
        data.customerNumber?.takeIf { it.isNotBlank() }?.let { t("<ram:ID>${esc(it)}</ram:ID>") }
        t("<ram:Name>${esc(c.name)}</ram:Name>")
        address(sb, c.postalCode, c.streetLine, c.city, countryCode(c.country))
        if (c.email.isNotBlank()) t("<ram:URIUniversalCommunication><ram:URIID schemeID=\"EM\">${esc(c.email)}</ram:URIID></ram:URIUniversalCommunication>")
        if (c.vatId.isNotBlank()) t("<ram:SpecifiedTaxRegistration><ram:ID schemeID=\"VA\">${esc(c.vatId.replace(" ", ""))}</ram:ID></ram:SpecifiedTaxRegistration>")
        t("</ram:BuyerTradeParty>")
        t("</ram:ApplicableHeaderTradeAgreement>")

        // --- delivery
        t("<ram:ApplicableHeaderTradeDelivery>")
        if (data.deliveryAddressEnabled && (data.deliveryCity.isNotBlank() || data.deliveryStreet.isNotBlank())) {
            t("<ram:ShipToTradeParty><ram:Name>${esc(data.deliveryName.ifBlank { c.name })}</ram:Name>")
            address(sb, data.deliveryPostalCode, de.chc.rechnung.domain.Address.streetLine(data.deliveryStreet, data.deliveryHouseNumber), data.deliveryCity, countryCode(c.country))
            t("</ram:ShipToTradeParty>")
        }
        // 730: a Leistungszeitraum goes into BillingSpecifiedPeriod (BG-14) instead of a single delivery date.
        if (data.performanceEndDate == null) t("<ram:ActualDeliverySupplyChainEvent><ram:OccurrenceDateTime><udt:DateTimeString format=\"102\">${date(data.performanceDate ?: data.invoiceDate)}</udt:DateTimeString></ram:OccurrenceDateTime></ram:ActualDeliverySupplyChainEvent>")
        t("</ram:ApplicableHeaderTradeDelivery>")

        // --- settlement
        t("<ram:ApplicableHeaderTradeSettlement>")
        t("<ram:PaymentReference>${esc(data.invoiceNumberOrDraftLabel)}</ram:PaymentReference>")
        t("<ram:InvoiceCurrencyCode>EUR</ram:InvoiceCurrencyCode>")
        val cash = data.paymentTerms.isCash || data.paymentType == PaymentType.CASH
        if (cash || b.iban.isBlank()) {
            t("<ram:SpecifiedTradeSettlementPaymentMeans><ram:TypeCode>${if (cash) "10" else "1"}</ram:TypeCode></ram:SpecifiedTradeSettlementPaymentMeans>")
        } else {
            t("<ram:SpecifiedTradeSettlementPaymentMeans><ram:TypeCode>58</ram:TypeCode><ram:PayeePartyCreditorFinancialAccount><ram:IBANID>${esc(b.iban.replace(" ", ""))}</ram:IBANID>")
            val holder = b.accountHolder.ifBlank { b.businessName }
            if (holder.isNotBlank()) t("<ram:AccountName>${esc(holder)}</ram:AccountName>")
            t("</ram:PayeePartyCreditorFinancialAccount>")
            if (b.bic.isNotBlank()) t("<ram:PayeeSpecifiedCreditorFinancialInstitution><ram:BICID>${esc(b.bic.replace(" ", ""))}</ram:BICID></ram:PayeeSpecifiedCreditorFinancialInstitution>")
            t("</ram:SpecifiedTradeSettlementPaymentMeans>")
        }

        // Per VAT category (code + rate): line sum, allowance, basis, tax — the same buckets as TaxCalculator.
        data class Bucket(val cat: Category, var lines: BigDecimal = BigDecimal.ZERO, var allowance: BigDecimal = BigDecimal.ZERO, var basis: BigDecimal = BigDecimal.ZERO, var tax: BigDecimal = BigDecimal.ZERO)
        val buckets = linkedMapOf<String, Bucket>()
        val factor = BigDecimal.ONE - BigDecimal.valueOf(data.discountPercent.toLong(), 2)
        val rawByRate = linkedMapOf<TaxRateType, BigDecimal>()
        items.forEach { rawByRate[it.taxRateType] = (rawByRate[it.taxRateType] ?: BigDecimal.ZERO) + TaxCalculator.calculateLine(it, ku).netTotal }
        for ((rate, raw) in rawByRate) {
            val cat = category(rate, ku)
            // „Endpreise“: the discounted net comes from the discounted gross, so the allowance is whatever closes the gap.
            val discounted = totals.netByRate[rate] ?: raw.multiply(factor).setScale(2, RoundingMode.HALF_UP)
            val bucket = buckets.getOrPut(cat.code + "|" + pct(cat.percent)) { Bucket(cat) }
            bucket.lines += raw
            bucket.allowance += raw - discounted
            bucket.basis += discounted
            bucket.tax += (totals.taxByRate[rate] ?: BigDecimal.ZERO)
        }
        for (bk in buckets.values) {
            t("<ram:ApplicableTradeTax><ram:CalculatedAmount>${money(bk.tax)}</ram:CalculatedAmount><ram:TypeCode>VAT</ram:TypeCode>")
            bk.cat.reason?.let { t("<ram:ExemptionReason>${esc(it)}</ram:ExemptionReason>") }
            t("<ram:BasisAmount>${money(bk.basis)}</ram:BasisAmount><ram:CategoryCode>${bk.cat.code}</ram:CategoryCode>")
            if (bk.cat.code == "AE") t("<ram:ExemptionReasonCode>VATEX-EU-AE</ram:ExemptionReasonCode>")
            t("<ram:RateApplicablePercent>${pct(bk.cat.percent)}</ram:RateApplicablePercent></ram:ApplicableTradeTax>")
        }
        data.performanceEndDate?.let { end ->
            t("<ram:BillingSpecifiedPeriod><ram:StartDateTime><udt:DateTimeString format=\"102\">${date(data.performanceDate ?: data.invoiceDate)}</udt:DateTimeString></ram:StartDateTime>")
            t("<ram:EndDateTime><udt:DateTimeString format=\"102\">${date(end)}</udt:DateTimeString></ram:EndDateTime></ram:BillingSpecifiedPeriod>")
        }
        for (bk in buckets.values) if (bk.allowance.signum() != 0) {
            t("<ram:SpecifiedTradeAllowanceCharge><ram:ChargeIndicator><udt:Indicator>false</udt:Indicator></ram:ChargeIndicator>")
            t("<ram:CalculationPercent>${data.discountPercent}</ram:CalculationPercent><ram:BasisAmount>${money(bk.lines)}</ram:BasisAmount>")
            t("<ram:ActualAmount>${money(bk.allowance)}</ram:ActualAmount><ram:Reason>Rabatt ${data.discountPercent} %</ram:Reason>")
            t("<ram:CategoryTradeTax><ram:TypeCode>VAT</ram:TypeCode><ram:CategoryCode>${bk.cat.code}</ram:CategoryCode><ram:RateApplicablePercent>${pct(bk.cat.percent)}</ram:RateApplicablePercent></ram:CategoryTradeTax>")
            t("</ram:SpecifiedTradeAllowanceCharge>")
        }
        val due = data.firstDueDate ?: data.invoiceDate.plusDays(data.paymentTermsDays.toLong())
        val termsText = when (data.paymentTerms) {
            PaymentTerms.IMMEDIATE -> "Zahlbar sofort ohne Abzug."
            PaymentTerms.ON_RECEIPT -> "Zahlbar nach Erhalt der Rechnung."
            PaymentTerms.CASH_DUE -> "Zahlbar bar bei Lieferung."
            PaymentTerms.CASH_ON_DELIVERY -> "Betrag bar bei Lieferung erhalten."
            // One due date only is allowed here, so the instalments stand in the text, as printed on the PDF.
            PaymentTerms.DAYS -> if (data.installmentCount > 1) installments(data, totals.grossTotal - prepaid) else "Zahlbar bis ${due.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))} ohne Abzug."
        }
        t("<ram:SpecifiedTradePaymentTerms><ram:Description>${esc(termsText)}</ram:Description>")
        t("<ram:DueDateDateTime><udt:DateTimeString format=\"102\">${date(if (data.paymentTerms == PaymentTerms.DAYS || data.paymentTerms == PaymentTerms.CASH_DUE) due else data.invoiceDate)}</udt:DateTimeString></ram:DueDateDateTime></ram:SpecifiedTradePaymentTerms>")

        val lineTotal = buckets.values.fold(BigDecimal.ZERO) { a, bk -> a + bk.lines }
        val allowanceTotal = buckets.values.fold(BigDecimal.ZERO) { a, bk -> a + bk.allowance }
        t("<ram:SpecifiedTradeSettlementHeaderMonetarySummation>")
        t("<ram:LineTotalAmount>${money(lineTotal)}</ram:LineTotalAmount>")
        if (allowanceTotal.signum() != 0) t("<ram:AllowanceTotalAmount>${money(allowanceTotal)}</ram:AllowanceTotalAmount>")
        t("<ram:TaxBasisTotalAmount>${money(totals.netSubtotal)}</ram:TaxBasisTotalAmount>")
        t("<ram:TaxTotalAmount currencyID=\"EUR\">${money(totals.taxTotal)}</ram:TaxTotalAmount>")
        t("<ram:GrandTotalAmount>${money(totals.grossTotal)}</ram:GrandTotalAmount>")
        if (prepaid.signum() != 0) t("<ram:TotalPrepaidAmount>${money(prepaid)}</ram:TotalPrepaidAmount>")
        t("<ram:DuePayableAmount>${money(totals.grossTotal - prepaid)}</ram:DuePayableAmount>")
        t("</ram:SpecifiedTradeSettlementHeaderMonetarySummation>")
        if (data.isStorno) {
            t("<ram:InvoiceReferencedDocument><ram:IssuerAssignedID>${esc(data.stornoOfNumber!!)}</ram:IssuerAssignedID>")
            data.stornoOfDate?.let { t("<ram:FormattedIssueDateTime><qdt:DateTimeString format=\"102\">${date(it)}</qdt:DateTimeString></ram:FormattedIssueDateTime>") }
            t("</ram:InvoiceReferencedDocument>")
        }
        t("</ram:ApplicableHeaderTradeSettlement>")
        t("</rsm:SupplyChainTradeTransaction>")
        t("</rsm:CrossIndustryInvoice>")
        return sb.toString()
    }

    private fun address(sb: StringBuilder, postal: String, line: String, city: String, country: String) {
        sb.append("<ram:PostalTradeAddress>")
        if (postal.isNotBlank()) sb.append("<ram:PostcodeCode>${esc(postal)}</ram:PostcodeCode>")
        if (line.isNotBlank()) sb.append("<ram:LineOne>${esc(line)}</ram:LineOne>")
        if (city.isNotBlank()) sb.append("<ram:CityName>${esc(city)}</ram:CityName>")
        sb.append("<ram:CountryID>$country</ram:CountryID></ram:PostalTradeAddress>")
    }

    /** The printed line text: description plus attribute summary (e.g. "Buche · ofenfertig"). */
    private fun lineName(item: InvoiceLineItem, data: InvoiceRenderData): String {
        val values = de.chc.rechnung.data.AttributeJson.decode(item.attributeValuesJson)
        val summary = if (values.isEmpty()) "" else AttributeFormatter.compactSummary(values, data.attributeCategories, data.attributeOptionsByCategory)
        return AttributeFormatter.describe(item.description, summary).ifBlank { "Position" }
    }
}
