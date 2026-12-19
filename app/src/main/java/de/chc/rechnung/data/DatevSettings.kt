package de.chc.rechnung.data

/**
 * DATEV settings for the tax-advisor export (0.9.6, Claas 05.12.2026). Filled in once together with the tax
 * advisor; the defaults are the usual standard accounts and must be confirmed by the advisor.
 * Stored as plain strings in the business-settings DataStore (keys "datev_*"), so they are part of every backup.
 */
data class DatevSettings(
    val beraterNr: String = "",
    val mandantNr: String = "",
    val skr: Skr = Skr.SKR03,
    /** First month of the fiscal year (1 = calendar year). */
    val fiscalYearStartMonth: Int = 1,
    /** GL account length configured for the client in DATEV (usually 4); personal accounts have one digit more. */
    val accountLength: Int = 4,
    val revenueKleinunternehmer: String = Skr.SKR03.revenueKu,
    val revenue19: String = Skr.SKR03.revenue19,
    val revenue7: String = Skr.SKR03.revenue7,
    val revenueTaxFree: String = Skr.SKR03.revenueTaxFree,
    val revenueReverseCharge: String = Skr.SKR03.revenueReverseCharge,
    val payments: PaymentsMode = PaymentsMode.NONE,
    val cashAccount: String = Skr.SKR03.cash,
    val bankAccount: String = Skr.SKR03.bank,
    /** Debtor account used when a customer number does not fit DATEV's debtor range. */
    val fallbackDebtor: String = "10000",
    /** Contra account for expenses paid privately (Privateinlage). */
    val privateAccount: String = Skr.SKR03.privateDeposit,
    /** Expense account per [de.chc.rechnung.belege.BelegeExportSource.AccountCategory] key – only overrides of the chart's default. */
    val expenseAccounts: Map<String, String> = emptyMap(),
) {
    /** Expense account for a category: the user's override or the chart's default. */
    fun expenseAccount(c: de.chc.rechnung.belege.BelegeExportSource.AccountCategory): String =
        expenseAccounts[c.key]?.takeIf { it.isNotBlank() } ?: if (skr == Skr.SKR04) c.skr04 else c.skr03

    /** A DATEV file is only written once the advisor/client numbers are known – they are mandatory in the file header. */
    val isConfigured: Boolean get() = beraterNr.matches(Regex("""\d{4,7}""")) && mandantNr.matches(Regex("""\d{1,5}"""))

    /** Switch the chart of accounts and move every account that still has the old chart's default to the new default. */
    fun withSkr(new: Skr): DatevSettings {
        val old = skr
        fun keep(v: String, oldDefault: String, newDefault: String) = if (v == oldDefault) newDefault else v
        return copy(
            skr = new,
            revenueKleinunternehmer = keep(revenueKleinunternehmer, old.revenueKu, new.revenueKu),
            revenue19 = keep(revenue19, old.revenue19, new.revenue19),
            revenue7 = keep(revenue7, old.revenue7, new.revenue7),
            revenueTaxFree = keep(revenueTaxFree, old.revenueTaxFree, new.revenueTaxFree),
            revenueReverseCharge = keep(revenueReverseCharge, old.revenueReverseCharge, new.revenueReverseCharge),
            cashAccount = keep(cashAccount, old.cash, new.cash),
            bankAccount = keep(bankAccount, old.bank, new.bank),
            privateAccount = keep(privateAccount, old.privateDeposit, new.privateDeposit),
        )
    }

    enum class Skr(
        val code: String, val label: String,
        val revenueKu: String, val revenue19: String, val revenue7: String,
        val revenueTaxFree: String, val revenueReverseCharge: String, val cash: String, val bank: String,
        val privateDeposit: String,
    ) {
        // Standard DATEV accounts; 8400/8300 (4400/4300) are automatic accounts – DATEV derives the VAT from the gross amount.
        SKR03("03", "SKR 03", "8195", "8400", "8300", "8100", "8337", "1000", "1200", "1890"),
        SKR04("04", "SKR 04", "4185", "4400", "4300", "4100", "4337", "1600", "1800", "2180");

        companion object { fun parse(s: String?) = entries.firstOrNull { it.name == s } ?: SKR03 }
    }

    enum class PaymentsMode(val label: String, val hint: String) {
        NONE("Nein", "Nur Rechnungen. Zahlungen holt sich der Steuerberater meist selbst (Bank, Kassenbuch)."),
        CASH("Nur Barzahlungen", "Barzahlungen (z. B. „Bar bei Lieferung“) werden mitgebucht, Überweisungen nicht."),
        ALL("Alle Zahlungen", "Bar und Überweisung – nur, wenn der Steuerberater das ausdrücklich so möchte.");

        companion object { fun parse(s: String?) = entries.firstOrNull { it.name == s } ?: NONE }
    }

    fun toMap(): Map<String, String> = mapOf(
        "beraterNr" to beraterNr, "mandantNr" to mandantNr, "skr" to skr.name,
        "fiscalYearStartMonth" to fiscalYearStartMonth.toString(), "accountLength" to accountLength.toString(),
        "revenueKu" to revenueKleinunternehmer, "revenue19" to revenue19, "revenue7" to revenue7,
        "revenueTaxFree" to revenueTaxFree, "revenueRc" to revenueReverseCharge, "payments" to payments.name,
        "cash" to cashAccount, "bank" to bankAccount, "fallbackDebtor" to fallbackDebtor,
        "privateAccount" to privateAccount,
        "expenseAccounts" to expenseAccounts.entries.sortedBy { it.key }.joinToString(",") { "${it.key}=${it.value}" },
    )

    companion object {
        fun fromMap(m: Map<String, String>): DatevSettings {
            val skr = Skr.parse(m["skr"])
            return DatevSettings(
                beraterNr = m["beraterNr"].orEmpty(), mandantNr = m["mandantNr"].orEmpty(), skr = skr,
                fiscalYearStartMonth = m["fiscalYearStartMonth"]?.toIntOrNull()?.coerceIn(1, 12) ?: 1,
                accountLength = m["accountLength"]?.toIntOrNull()?.coerceIn(4, 8) ?: 4,
                revenueKleinunternehmer = m["revenueKu"] ?: skr.revenueKu, revenue19 = m["revenue19"] ?: skr.revenue19,
                revenue7 = m["revenue7"] ?: skr.revenue7, revenueTaxFree = m["revenueTaxFree"] ?: skr.revenueTaxFree,
                revenueReverseCharge = m["revenueRc"] ?: skr.revenueReverseCharge,
                payments = PaymentsMode.parse(m["payments"]),
                cashAccount = m["cash"] ?: skr.cash, bankAccount = m["bank"] ?: skr.bank,
                fallbackDebtor = m["fallbackDebtor"] ?: "10000",
                privateAccount = m["privateAccount"] ?: skr.privateDeposit,
                expenseAccounts = m["expenseAccounts"].orEmpty().split(',').mapNotNull {
                    val (k, v) = it.split('=', limit = 2).takeIf { p -> p.size == 2 } ?: return@mapNotNull null
                    k to v
                }.toMap(),
            )
        }
    }
}
