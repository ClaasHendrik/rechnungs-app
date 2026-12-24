package de.chc.rechnung.einvoice

import de.chc.rechnung.data.FileLimits
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.common.filespecification.PDComplexFileSpecification
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Reads received e-invoices (0.9.1, receiving obligation since 2025): ZUGFeRD / Factur-X PDFs (XML
 * embedded), XRechnung or other EN 16931 invoices as pure XML in **CII** or **UBL** syntax
 * (Invoice and CreditNote). Only reads — never changes the file; the original is what is archived.
 */
object EInvoiceReader {

    data class Party(val name: String = "", val street: String = "", val postalCode: String = "", val city: String = "", val country: String = "",
                     val vatId: String = "", val taxNumber: String = "", val email: String = "")
    data class Line(val position: String, val name: String, val quantity: BigDecimal?, val unitCode: String, val netPrice: BigDecimal?, val lineTotal: BigDecimal?, val vatPercent: BigDecimal?)
    data class Tax(val category: String, val percent: BigDecimal?, val basis: BigDecimal?, val amount: BigDecimal?, val reason: String)

    data class Invoice(
        val syntax: String,              // "CII" or "UBL"
        val sourceKind: String,          // "PDF (ZUGFeRD/Factur-X)" or "XML"
        val profile: String,             // guideline / customization id
        val number: String,
        val typeCode: String,
        val issueDate: LocalDate?,
        val dueDate: LocalDate?,
        val deliveryDate: LocalDate?,
        val currency: String,
        val buyerReference: String,
        val seller: Party,
        val buyer: Party,
        val lines: List<Line>,
        val taxes: List<Tax>,
        val lineTotal: BigDecimal?,
        val allowanceTotal: BigDecimal?,
        val chargeTotal: BigDecimal?,
        val taxBasisTotal: BigDecimal?,
        val taxTotal: BigDecimal?,
        val grandTotal: BigDecimal?,
        val prepaid: BigDecimal?,
        val duePayable: BigDecimal?,
        val iban: String,
        val bic: String,
        val accountName: String,
        val paymentReference: String,
        val paymentTerms: String,
        val notes: List<String>
    ) {
        val isCreditNote: Boolean get() = typeCode == "381" || typeCode == "CreditNote"
        val title: String get() = when {
            isCreditNote -> "Gutschrift"
            typeCode == "384" -> "Korrigierte Rechnung"
            else -> "Rechnung"
        }
    }

    /** [plainPdf]: a PDF without invoice data – an ordinary PDF, not a refused e-invoice. */
    class NotAnEInvoice(message: String, val plainPdf: Boolean = false) : Exception(message)

    /** Reads PDF or XML bytes. Throws [NotAnEInvoice] with a plain German reason if it is not one. */
    fun read(bytes: ByteArray): Invoice {
        if (bytes.size >= 4 && String(bytes, 0, 4, Charsets.ISO_8859_1) == "%PDF") {
            val xml = embeddedXml(bytes) ?: throw NotAnEInvoice("Diese PDF-Datei enthält keine E-Rechnungsdaten. Es ist eine normale PDF-Rechnung.", plainPdf = true)
            return parseXml(xml, "PDF (ZUGFeRD/Factur-X)")
        }
        return parseXml(bytes, "XML")
    }

    /** A PDF from outside: what it unpacks while being read stays within [FileLimits.UNPACKED]. */
    fun load(pdf: ByteArray): PDDocument =
        PDDocument.load(pdf, "", null, null, com.tom_roush.pdfbox.io.MemoryUsageSetting.setupMainMemoryOnly(FileLimits.UNPACKED))

    /** The XML attached to a ZUGFeRD / Factur-X / XRechnung-in-PDF file, or null. */
    fun embeddedXml(pdf: ByteArray): ByteArray? = load(pdf).use { doc ->
        val tree = doc.documentCatalog.names?.embeddedFiles ?: return null
        val all = mutableMapOf<String, PDComplexFileSpecification>()
        tree.names?.let { all.putAll(it) }
        tree.kids?.forEach { kid -> kid.names?.let { all.putAll(it) } }
        val preferred = listOf("factur-x.xml", "zugferd-invoice.xml", "xrechnung.xml", "ZUGFeRD-invoice.xml", "order-x.xml")
        val spec = preferred.firstNotNullOfOrNull { n -> all.entries.firstOrNull { it.key.equals(n, ignoreCase = true) }?.value }
            ?: all.entries.firstOrNull { it.key.endsWith(".xml", ignoreCase = true) }?.value
            ?: return null
        val ef = spec.embeddedFile ?: spec.embeddedFileUnicode ?: return null
        ef.createInputStream().use { FileLimits.readCapped(it, FileLimits.DOCUMENT) }
            ?: throw NotAnEInvoice(FileLimits.tooLarge(FileLimits.DOCUMENT))
    }

    /**
     * 727 (review M5): Android's built-in parser ignores most security features, so the `setFeature` below may do
     * nothing on a device. A DOCTYPE is therefore rejected before parsing: real e-invoices never carry one, and this
     * rules out entity expansion ("billion laughs") and local entity tricks whatever the parser supports.
     */
    fun hasDoctype(bytes: ByteArray): Boolean = FileLimits.hasDtd(bytes)

    private fun parseXml(bytes: ByteArray, source: String): Invoice {
        if (hasDoctype(bytes)) throw NotAnEInvoice("Die Datei enthält eine DOCTYPE-Angabe. Aus Sicherheitsgründen werden solche Dateien nicht gelesen.")
        val f = DocumentBuilderFactory.newInstance()
        f.isNamespaceAware = true
        runCatching { f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        runCatching { f.isExpandEntityReferences = false }
        val root = runCatching { f.newDocumentBuilder().parse(ByteArrayInputStream(bytes)).documentElement }
            .getOrElse { throw NotAnEInvoice("Die Datei ist kein gültiges XML.") }
        return when (root.localName) {
            "CrossIndustryInvoice" -> cii(root, source)
            "Invoice", "CreditNote" -> ubl(root, source)
            "CrossIndustryDocument" -> throw NotAnEInvoice("Das ist eine ZUGFeRD-1.0-Rechnung (vor 2017). Dieses alte Format kann die App nicht anzeigen.")
            else -> throw NotAnEInvoice("Die Datei ist keine bekannte E-Rechnung (gefunden: ${root.localName}).")
        }
    }

    // ---------------------------------------------------------------- DOM helpers (by local name, namespace-agnostic)

    private fun Element.kids(name: String): List<Element> {
        val out = mutableListOf<Element>()
        var n: Node? = firstChild
        while (n != null) { if (n is Element && n.localName == name) out += n; n = n.nextSibling }
        return out
    }
    private fun Element.kid(name: String): Element? = kids(name).firstOrNull()
    private fun Element.path(vararg names: String): Element? { var e: Element? = this; for (n in names) e = e?.kid(n); return e }
    private fun Element.text(vararg names: String): String = path(*names)?.textContent?.trim().orEmpty()
    private fun Element.dec(vararg names: String): BigDecimal? = number(text(*names))

    /**
     * An amount, price or quantity. Numbers no invoice can hold (hundreds of digits, "1E+2147483000") are refused with the
     * whole file: written out they would fill the memory every time the invoice is shown.
     */
    private fun number(text: String?): BigDecimal? {
        val t = text?.trim().orEmpty()
        val n = if (t.length <= MAX_DIGITS) t.toBigDecimalOrNull() ?: return null else null
        if (n == null || n.scale() !in -MAX_ZEROS..MAX_DIGITS || n.precision() - n.scale() > MAX_ZEROS) {
            if (n == null && t.any { it !in "0123456789.+-eE" }) return null // a text, not a number
            throw NotAnEInvoice("Die E-Rechnung enthält eine Zahl, die nicht stimmen kann (${t.take(20)}${if (t.length > 20) "…" else ""}). " +
                "Bitte lassen Sie sich die Rechnung noch einmal schicken.")
        }
        return n
    }
    /** Digits before the decimal point at most. */
    private const val MAX_ZEROS = 15
    private const val MAX_DIGITS = 60
    private fun date102(s: String): LocalDate? = runCatching { LocalDate.parse(s.trim().take(8), DateTimeFormatter.BASIC_ISO_DATE) }.getOrNull()
    private fun dateIso(s: String): LocalDate? = runCatching { LocalDate.parse(s.trim().take(10)) }.getOrNull()

    // ---------------------------------------------------------------- CII

    private fun cii(root: Element, source: String): Invoice {
        val doc = root.kid("ExchangedDocument")
        val tx = root.kid("SupplyChainTradeTransaction")
        val agr = tx?.kid("ApplicableHeaderTradeAgreement")
        val set = tx?.kid("ApplicableHeaderTradeSettlement")
        val sum = set?.kid("SpecifiedTradeSettlementHeaderMonetarySummation")
        fun party(p: Element?): Party {
            if (p == null) return Party()
            val a = p.kid("PostalTradeAddress")
            val regs = p.kids("SpecifiedTaxRegistration").mapNotNull { it.kid("ID") }
            return Party(
                name = p.text("Name"),
                street = listOfNotNull(a?.text("LineOne"), a?.text("LineTwo")).filter { it.isNotBlank() }.joinToString(", "),
                postalCode = a?.text("PostcodeCode").orEmpty(), city = a?.text("CityName").orEmpty(), country = a?.text("CountryID").orEmpty(),
                vatId = regs.firstOrNull { it.getAttribute("schemeID") == "VA" }?.textContent?.trim().orEmpty(),
                taxNumber = regs.firstOrNull { it.getAttribute("schemeID") == "FC" }?.textContent?.trim().orEmpty(),
                email = p.text("URIUniversalCommunication", "URIID").ifBlank { p.text("DefinedTradeContact", "EmailURIUniversalCommunication", "URIID") }
            )
        }
        val means = set?.kids("SpecifiedTradeSettlementPaymentMeans").orEmpty().firstOrNull { it.kid("PayeePartyCreditorFinancialAccount") != null }
            ?: set?.kid("SpecifiedTradeSettlementPaymentMeans")
        val terms = set?.kid("SpecifiedTradePaymentTerms")
        return Invoice(
            syntax = "CII", sourceKind = source,
            profile = root.text("ExchangedDocumentContext", "GuidelineSpecifiedDocumentContextParameter", "ID"),
            number = doc?.text("ID").orEmpty(), typeCode = doc?.text("TypeCode").orEmpty(),
            issueDate = date102(doc?.text("IssueDateTime", "DateTimeString").orEmpty()),
            dueDate = date102(terms?.text("DueDateDateTime", "DateTimeString").orEmpty()),
            deliveryDate = date102(tx?.text("ApplicableHeaderTradeDelivery", "ActualDeliverySupplyChainEvent", "OccurrenceDateTime", "DateTimeString").orEmpty()),
            currency = set?.text("InvoiceCurrencyCode").orEmpty().ifBlank { "EUR" },
            buyerReference = agr?.text("BuyerReference").orEmpty(),
            seller = party(agr?.kid("SellerTradeParty")), buyer = party(agr?.kid("BuyerTradeParty")),
            lines = tx?.kids("IncludedSupplyChainTradeLineItem").orEmpty().map { li ->
                val q = li.path("SpecifiedLineTradeDelivery", "BilledQuantity")
                Line(
                    position = li.text("AssociatedDocumentLineDocument", "LineID"),
                    name = li.text("SpecifiedTradeProduct", "Name"),
                    quantity = number(q?.textContent), unitCode = q?.getAttribute("unitCode").orEmpty(),
                    netPrice = li.dec("SpecifiedLineTradeAgreement", "NetPriceProductTradePrice", "ChargeAmount"),
                    lineTotal = li.dec("SpecifiedLineTradeSettlement", "SpecifiedTradeSettlementLineMonetarySummation", "LineTotalAmount"),
                    vatPercent = li.dec("SpecifiedLineTradeSettlement", "ApplicableTradeTax", "RateApplicablePercent")
                )
            },
            taxes = set?.kids("ApplicableTradeTax").orEmpty().map { t ->
                Tax(t.text("CategoryCode"), t.dec("RateApplicablePercent"), t.dec("BasisAmount"), t.dec("CalculatedAmount"), t.text("ExemptionReason"))
            },
            lineTotal = sum?.dec("LineTotalAmount"), allowanceTotal = sum?.dec("AllowanceTotalAmount"), chargeTotal = sum?.dec("ChargeTotalAmount"),
            taxBasisTotal = sum?.dec("TaxBasisTotalAmount"),
            taxTotal = number(sum?.kids("TaxTotalAmount")?.firstOrNull { it.getAttribute("currencyID").isBlank() || it.getAttribute("currencyID") == set.text("InvoiceCurrencyCode").ifBlank { "EUR" } }?.textContent),
            grandTotal = sum?.dec("GrandTotalAmount"), prepaid = sum?.dec("TotalPrepaidAmount"), duePayable = sum?.dec("DuePayableAmount"),
            iban = means?.text("PayeePartyCreditorFinancialAccount", "IBANID").orEmpty(),
            bic = means?.text("PayeeSpecifiedCreditorFinancialInstitution", "BICID").orEmpty(),
            accountName = means?.text("PayeePartyCreditorFinancialAccount", "AccountName").orEmpty(),
            paymentReference = set?.text("PaymentReference").orEmpty(),
            paymentTerms = terms?.text("Description").orEmpty(),
            notes = doc?.kids("IncludedNote").orEmpty().map { it.text("Content") }.filter { it.isNotBlank() }
        )
    }

    // ---------------------------------------------------------------- UBL

    private fun ubl(root: Element, source: String): Invoice {
        val credit = root.localName == "CreditNote"
        fun party(wrapper: String): Party {
            val p = root.path(wrapper, "Party") ?: return Party()
            val a = p.kid("PostalAddress")
            val schemes = p.kids("PartyTaxScheme")
            return Party(
                name = p.text("PartyName", "Name").ifBlank { p.text("PartyLegalEntity", "RegistrationName") },
                street = listOfNotNull(a?.text("StreetName"), a?.text("AdditionalStreetName")).filter { it.isNotBlank() }.joinToString(", "),
                postalCode = a?.text("PostalZone").orEmpty(), city = a?.text("CityName").orEmpty(), country = a?.text("Country", "IdentificationCode").orEmpty(),
                vatId = schemes.firstOrNull { it.text("TaxScheme", "ID") == "VAT" }?.text("CompanyID").orEmpty(),
                taxNumber = schemes.firstOrNull { it.text("TaxScheme", "ID") != "VAT" }?.text("CompanyID").orEmpty(),
                email = p.text("Contact", "ElectronicMail").ifBlank { p.text("EndpointID") }
            )
        }
        val means = root.kids("PaymentMeans").firstOrNull { it.kid("PayeeFinancialAccount") != null } ?: root.kid("PaymentMeans")
        val totals = root.kid("LegalMonetaryTotal")
        val lineTag = if (credit) "CreditNoteLine" else "InvoiceLine"
        val qtyTag = if (credit) "CreditedQuantity" else "InvoicedQuantity"
        val taxTotal = root.kids("TaxTotal").firstOrNull { it.kids("TaxSubtotal").isNotEmpty() } ?: root.kid("TaxTotal")
        return Invoice(
            syntax = "UBL", sourceKind = source,
            profile = root.text("CustomizationID"),
            number = root.text("ID"), typeCode = if (credit) "CreditNote" else root.text("InvoiceTypeCode"),
            issueDate = dateIso(root.text("IssueDate")),
            dueDate = dateIso(root.text("DueDate")).let { it ?: dateIso(root.text("PaymentMeans", "PaymentDueDate")) },
            deliveryDate = dateIso(root.text("Delivery", "ActualDeliveryDate")),
            currency = root.text("DocumentCurrencyCode").ifBlank { "EUR" },
            buyerReference = root.text("BuyerReference"),
            seller = party("AccountingSupplierParty"), buyer = party("AccountingCustomerParty"),
            lines = root.kids(lineTag).map { li ->
                val q = li.kid(qtyTag)
                Line(
                    position = li.text("ID"), name = li.text("Item", "Name"),
                    quantity = number(q?.textContent), unitCode = q?.getAttribute("unitCode").orEmpty(),
                    netPrice = li.dec("Price", "PriceAmount"), lineTotal = li.dec("LineExtensionAmount"),
                    vatPercent = li.dec("Item", "ClassifiedTaxCategory", "Percent")
                )
            },
            taxes = taxTotal?.kids("TaxSubtotal").orEmpty().map { t ->
                val c = t.kid("TaxCategory")
                Tax(c?.text("ID").orEmpty(), c?.dec("Percent"), t.dec("TaxableAmount"), t.dec("TaxAmount"), c?.text("TaxExemptionReason").orEmpty())
            },
            lineTotal = totals?.dec("LineExtensionAmount"), allowanceTotal = totals?.dec("AllowanceTotalAmount"), chargeTotal = totals?.dec("ChargeTotalAmount"),
            taxBasisTotal = totals?.dec("TaxExclusiveAmount"), taxTotal = taxTotal?.dec("TaxAmount"),
            grandTotal = totals?.dec("TaxInclusiveAmount"), prepaid = totals?.dec("PrepaidAmount"), duePayable = totals?.dec("PayableAmount"),
            iban = means?.text("PayeeFinancialAccount", "ID").orEmpty(),
            bic = means?.text("PayeeFinancialAccount", "FinancialInstitutionBranch", "ID").orEmpty(),
            accountName = means?.text("PayeeFinancialAccount", "Name").orEmpty(),
            paymentReference = means?.text("PaymentID").orEmpty(),
            paymentTerms = root.text("PaymentTerms", "Note"),
            notes = root.kids("Note").map { it.textContent.trim() }.filter { it.isNotBlank() }
        )
    }
}
