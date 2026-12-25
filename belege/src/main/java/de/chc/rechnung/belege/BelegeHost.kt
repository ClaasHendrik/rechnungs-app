package de.chc.rechnung.belege

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File

/** The Belege app's version of the host helpers (Kontor's is app/src/main/…/belege/BelegeHost.kt). */
internal object BelegeHost {
    fun loadBitmap(context: Context, uri: Uri, isPdf: Boolean, maxDimension: Int): Bitmap? =
        de.chc.rechnung.print.VordruckBackgroundImport.loadBitmap(context, uri, isPdf, maxDimension)

    fun cameraCaptureUri(context: Context): Uri = de.chc.rechnung.print.VordruckBackgroundImport.createCameraCaptureUri(context)

    /** First page of a stored PDF, or a stored photo, as a preview (same as Kontor's imported-invoice preview). */
    fun loadPreview(path: String): Bitmap? = runCatching {
        if (!path.lowercase().endsWith(".pdf")) return@runCatching BitmapFactory.decodeFile(path)
        ParcelFileDescriptor.open(File(path), ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                if (renderer.pageCount == 0) return@use null
                renderer.openPage(0).use { page ->
                    val scale = 150f / 72f
                    val bmp = Bitmap.createBitmap((page.width * scale).toInt(), (page.height * scale).toInt(), Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bmp
                }
            }
        }
    }.getOrNull()

    fun parseAmount(text: String): Double? = de.chc.rechnung.domain.Amounts.parse(text)

    /** An amount from a bank file; the app-wide limit applies ([de.chc.rechnung.domain.Amounts.LIMIT]). */
    fun fileAmount(text: String?): Double? = de.chc.rechnung.domain.Amounts.fromWire(text)
    fun isPlausibleAmount(value: Double): Boolean = de.chc.rechnung.domain.Amounts.isPlausible(value)

    /** Kontor checks and removes; its reason comes back when the payment stays. */
    suspend fun removeAddedPayment(app: de.chc.rechnung.RechnungApp, bankLineId: Long): String? =
        try { app.database.bankLineDao().deleteAdded(bankLineId); null } catch (e: de.chc.belege.KontorRefused) { e.message }

    /** Kontor's own words when it refused or did not answer. */
    fun refusal(e: Throwable?): String? = (e as? de.chc.belege.KontorRefused)?.message

    /** The file goes to Kontor; the name it has there. */
    suspend fun handOver(app: de.chc.rechnung.RechnungApp, name: String): String = app.database.pushFile(name) ?: name

    /** Kontor stores receipt, split and corrections together or not at all. Returns the id. */
    suspend fun saveReceipt(app: de.chc.rechnung.RechnungApp, save: ReceiptSave, newFile: String?): Long = app.database.saveReceipt(save, newFile)

    /** This installation's id for level-B correction records – the same id the change-stamp triggers write. */
    fun deviceId(context: Context): String = de.chc.rechnung.data.ChangeStamps.deviceId(context)

    /** Matching outgoing payments is Kontor only for now (M2, 23.12.2026). */
    @androidx.compose.runtime.Composable fun OutgoingCard() {}
    @Suppress("UNUSED_PARAMETER")
    @androidx.compose.runtime.Composable fun ReceiptPayments(expenseId: Long) {}
}
