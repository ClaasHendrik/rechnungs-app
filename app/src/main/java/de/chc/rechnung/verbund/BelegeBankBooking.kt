package de.chc.rechnung.verbund

import android.os.Bundle
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.KontorBankContract
import de.chc.rechnung.domain.OpenInvoiceList
import de.chc.rechnung.domain.PaymentBooking
import kotlinx.coroutines.runBlocking
import java.time.LocalDate

/**
 * A payment the Belege app matched from a bank statement (step 5). Kontor checks it against its own open items before
 * booking: the invoice must be open and the amount positive. More than the open amount is allowed, as in Kontor itself
 * (a customer can overpay; the invoice then shows it). Anything else is refused with a German message the Belege app
 * shows as it is.
 */
object BelegeBankBooking {
    fun book(app: RechnungApp, extras: Bundle?): Bundle = Bundle().apply {
        val error = runCatching {
            val e = extras ?: error("Keine Angaben.")
            val id = e.getLong(KontorBankContract.KEY_INVOICE_ID)
            val amount = e.getDouble(KontorBankContract.KEY_AMOUNT)
            val date = LocalDate.ofEpochDay(e.getLong(KontorBankContract.KEY_DATE))
            val note = e.getString(KontorBankContract.KEY_NOTE).orEmpty()
            runBlocking {
                OpenInvoiceList.load(app).firstOrNull { it.invoiceId == id } ?: error("Diese Rechnung ist in Kontor nicht mehr offen.")
                require(amount > 0.0) { "Der Betrag muss größer als 0 sein." }
                PaymentBooking.book(app, id, amount, date, note)
            }
        }.exceptionOrNull()
        if (error == null) putBoolean(KontorBankContract.KEY_OK, true)
        else putString(KontorBankContract.KEY_ERROR, error.message ?: "Kontor konnte die Zahlung nicht buchen.")
    }
}
