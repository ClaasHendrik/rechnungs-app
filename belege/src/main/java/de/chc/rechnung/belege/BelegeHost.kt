package de.chc.rechnung.belege

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.security.SecureRandom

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

    /** This installation's id for level-B correction records (own id per app, same format as Kontor's). */
    fun deviceId(context: Context): String {
        val prefs = context.getSharedPreferences("belege_device", Context.MODE_PRIVATE)
        prefs.getString("id", null)?.let { return it }
        val id = "android-" + ByteArray(4).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
        prefs.edit().putString("id", id).apply()
        return id
    }
}
