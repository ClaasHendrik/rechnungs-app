package de.chc.rechnung.domain

import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.InvoiceStatus
import kotlinx.coroutines.flow.first

/**
 * 747 (Claas 17.12.2026): the free version of Kontor. Up to [KUNDEN] customers and [RECHNUNGEN_JE_KUNDE] finalised
 * invoices per customer; everything else (offers, orders, articles, exports, backup, modules) is unlimited.
 * The subscription lifts both limits. An ended subscription falls back to this free version – never read-only.
 *
 * Counted generously („generosity over strictness“, 17.12.): practice data (TEST…), drafts and „Zum Prüfen“,
 * imported old invoices, cancellation invoices and cancelled invoices do not count. A limit never deletes or hides
 * anything, and typed input is never lost: a draft can always be saved; only finalising waits for the subscription.
 */
object Kostenlos {
    const val KUNDEN = 3
    const val RECHNUNGEN_JE_KUNDE = 3

    /** True while limits apply: free version, or subscription ended. */
    val aktiv: Boolean get() = Abo.stand != Entitlement.Stand.AKTIV

    suspend fun kunden(app: RechnungApp): Int =
        app.database.customerDao().getAll().count { zaehlt(it) }

    /** Practice data (TEST…) and pure suppliers (Einkauf A1) do not count towards the free limit. */
    fun zaehlt(c: de.chc.rechnung.data.Customer): Boolean = c.contactRole.isCustomer && !PracticeData.isTestCustomer(c.name)

    suspend fun rechnungen(app: RechnungApp, customerId: Long): Int =
        app.database.invoiceDao().observeAll().first().count {
            it.customerId == customerId && it.status == InvoiceStatus.FINALIZED && !it.isImported && !it.isStornoInvoice
        }

    /** Customers that may still be created (Int.MAX_VALUE with the subscription). */
    suspend fun freieKunden(app: RechnungApp): Int = if (!aktiv) Int.MAX_VALUE else (KUNDEN - kunden(app)).coerceAtLeast(0)

    suspend fun kundeMoeglich(app: RechnungApp): Boolean = freieKunden(app) > 0

    /** Whether an invoice to this customer may be finalised. Practice customers never count. */
    suspend fun rechnungMoeglich(app: RechnungApp, customerId: Long): Boolean {
        if (!aktiv) return true
        val c = app.database.customerDao().getById(customerId) ?: return true
        if (PracticeData.isTestCustomer(c.name)) return true
        return rechnungen(app, customerId) < RECHNUNGEN_JE_KUNDE
    }

    /** The calm explanations; one wording everywhere. */
    const val KUNDEN_TEXT = "Mit dem kostenlosen Kontor können Sie $KUNDEN Kunden anlegen – die haben Sie schon. " +
        "Mit dem Kontor-Abo legen Sie so viele Kunden an, wie Sie möchten. Alles Gespeicherte bleibt, wie es ist."
    const val RECHNUNGEN_TEXT = "Mit dem kostenlosen Kontor schließen Sie je Kunde $RECHNUNGEN_JE_KUNDE Rechnungen ab – " +
        "für diesen Kunden sind sie schon geschrieben. Ihre Rechnung bleibt gespeichert (unter „Zum Prüfen“); " +
        "mit dem Kontor-Abo schließen Sie sie ab und schreiben so viele Rechnungen, wie Sie möchten."
}
