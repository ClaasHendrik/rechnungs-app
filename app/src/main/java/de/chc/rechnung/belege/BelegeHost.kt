package de.chc.rechnung.belege

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.room.withTransaction

/**
 * Separate-app preparation (M #11.2): the helpers Belege borrows from the host app's non-UI code, in one place.
 * A standalone Belege app replaces only this file (and the shared UI kit / core types, see
 * docs/planung/belege-eigene-app.md).
 */
internal object BelegeHost {
    /** Photo or first PDF page as a preview bitmap (reuses the Vordruck image loader). */
    fun loadBitmap(context: Context, uri: Uri, isPdf: Boolean, maxDimension: Int): Bitmap? =
        de.chc.rechnung.print.VordruckBackgroundImport.loadBitmap(context, uri, isPdf, maxDimension)

    /** A content Uri the camera app can write a photo to (host FileProvider). */
    fun cameraCaptureUri(context: Context): Uri = de.chc.rechnung.print.VordruckBackgroundImport.createCameraCaptureUri(context)

    /** Preview bitmap of a stored file (photo or PDF) – reuses the imported-invoice preview. */
    fun loadPreview(path: String): Bitmap? = de.chc.rechnung.domain.ImportedInvoices.loadPreview(path)

    /** German amount input ("12,50", "1.234,5") → number, null if not a number. */
    fun parseAmount(text: String): Double? = de.chc.rechnung.domain.Amounts.parse(text)

    /** An amount from a bank file; the app-wide limit applies ([de.chc.rechnung.domain.Amounts.LIMIT]). */
    fun fileAmount(text: String?): Double? = de.chc.rechnung.domain.Amounts.fromWire(text)
    fun isPlausibleAmount(value: Double): Boolean = de.chc.rechnung.domain.Amounts.isPlausible(value)

    /** The Belege app: Kontor's own words when it refused or did not answer. Kontor itself has nobody to ask. */
    @Suppress("UNUSED_PARAMETER") fun refusal(e: Throwable?): String? = null

    /** Removes a payment added by hand, checked in one step with the match. Returns the reason when it stays. */
    suspend fun removeAddedPayment(app: de.chc.rechnung.RechnungApp, bankLineId: Long): String? = app.database.withTransaction {
        BelegeDaoCalls.removeAdded(app.database.bankLineDao(), bankLineId) { app.database.outgoingDao().linksOfPayment(it).isNotEmpty() }
    }

    /** Kontor keeps the file where it is. */
    @Suppress("UNUSED_PARAMETER") suspend fun handOver(app: de.chc.rechnung.RechnungApp, name: String): String = name

    /** Receipt, split and corrections together or not at all. Returns the id. */
    @Suppress("UNUSED_PARAMETER")
    suspend fun saveReceipt(app: de.chc.rechnung.RechnungApp, save: ReceiptSave, newFile: String?): Long = app.database.withTransaction {
        val answer = BelegeDaoCalls.saveReceipt(app.database.expenseDao(), app.database.expenseLineDao(), save)
        if (answer.optBoolean(de.chc.verbund.KontorBelegeContract.CHANGED)) throw Belege.ChangedMeanwhile()
        if (answer.has("error")) throw Belege.Locked(answer.getString("error"))
        answer.getLong("ok")
    }

    /** This device's id for level-B correction records. */
    fun deviceId(context: Context): String = de.chc.rechnung.data.ChangeStamps.deviceId(context)

    /** Outgoing bank payments (Kontor only for now, the Belege app shows nothing): „Kontoauszüge“ tab and receipt. */
    @androidx.compose.runtime.Composable fun OutgoingCard() = de.chc.rechnung.ausgang.OutgoingCard()
    @androidx.compose.runtime.Composable fun ReceiptPayments(expenseId: Long) =
        de.chc.rechnung.ausgang.LinkedPaymentsCard(de.chc.rechnung.ausgang.OutgoingMatch.Kind.EXPENSE, expenseId)
}
