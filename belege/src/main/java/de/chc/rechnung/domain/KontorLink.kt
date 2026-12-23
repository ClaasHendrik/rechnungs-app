package de.chc.rechnung.domain

import android.content.Context
import android.os.Bundle
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BelegeEntry
import de.chc.rechnung.belege.KontorBankContract
import de.chc.verbund.KontorClient
import de.chc.verbund.Verbund
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * Bank matching in the Belege app (step 5): open invoices and payments live in Kontor, so they are asked for over
 * Kontor's Verbund provider. Same names as Kontor's objects, so the shared Belege code is unchanged.
 * Without Kontor the list is empty and imported bank lines wait.
 */
object KontorLink {
    /** Test hook (Robolectric has no second app): one call into Kontor, null if Kontor is missing or refuses. */
    @Volatile var call: (Context, String, Bundle?) -> Bundle? = { ctx, method, extras ->
        KontorClient.kontorPackage(ctx)?.let { Verbund.call(ctx, it, method, null, extras) }
    }

    /** Kontor's look (style, dark mode, font) as key → value, or null if Kontor does not answer (M #37). */
    fun look(ctx: Context): Map<String, String>? = call(ctx, de.chc.rechnung.belege.KontorLookContract.METHOD, null)?.let { b ->
        de.chc.rechnung.belege.KontorLookContract.CHOICES.mapValues { (key, default) -> b.getString(key) ?: default }
    }

    /** Kontor's Kleinunternehmer flag (`business.taxStatus`), or null if Kontor does not answer. */
    fun kleinunternehmer(ctx: Context): Boolean? =
        call(ctx, Verbund.METHOD_TAX_STATUS, null)?.takeIf { it.containsKey(Verbund.KEY_KLEINUNTERNEHMER) }?.getBoolean(Verbund.KEY_KLEINUNTERNEHMER)
}

object OpenInvoiceList {
    data class Entry(val invoiceId: Long, val number: String, val customerName: String, val open: Double)

    @Suppress("UNUSED_PARAMETER")
    suspend fun load(app: RechnungApp, today: LocalDate = LocalDate.now()): List<Entry> = withContext(Dispatchers.IO) {
        val json = KontorLink.call(app, KontorBankContract.METHOD_OPEN_INVOICES, null)?.getString(KontorBankContract.KEY_JSON)
        if (json == null) de.chc.verbund.KontorConnection.reportFailedRead()
        KontorBankContract.fromJson(json)
    }
}

object PaymentBooking {
    suspend fun book(app: RechnungApp, invoiceId: Long, amount: Double, date: LocalDate, note: String) { send(app, null, invoiceId, amount, date, note) }

    /** 770: Kontor books the bank line [lineId] once and marks it in the same step, so asking again is safe. */
    suspend fun bookBankLine(app: RechnungApp, lineId: Long, invoiceId: Long, amount: Double, date: LocalDate, note: String) {
        val answer = send(app, lineId, invoiceId, amount, date, note)
        // A Kontor before 770 books without marking the line.
        if (!answer.getBoolean(KontorBankContract.KEY_LINE_MARKED)) BelegeEntry.markBankLineBooked(app.database.bankLineDao(), lineId, invoiceId)
    }

    private suspend fun send(app: RechnungApp, lineId: Long?, invoiceId: Long, amount: Double, date: LocalDate, note: String): Bundle = withContext(Dispatchers.IO) {
        val answer = KontorLink.call(app, KontorBankContract.METHOD_BOOK_PAYMENT, Bundle().apply {
            putLong(KontorBankContract.KEY_INVOICE_ID, invoiceId)
            putDouble(KontorBankContract.KEY_AMOUNT, amount)
            putLong(KontorBankContract.KEY_DATE, date.toEpochDay())
            putString(KontorBankContract.KEY_NOTE, note)
            lineId?.let { putLong(KontorBankContract.KEY_LINE_ID, it) }
        }) ?: error("Kontor antwortet nicht. Bitte Kontor öffnen und es noch einmal versuchen.")
        if (!answer.getBoolean(KontorBankContract.KEY_OK)) error(answer.getString(KontorBankContract.KEY_ERROR) ?: "Kontor konnte die Zahlung nicht buchen.")
        answer
    }
}
