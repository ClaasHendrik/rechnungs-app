package de.chc.rechnung.print

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.media.ExifInterface
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

/**
 * Imports a photographed or scanned Vordruck (camera photo, image file, or
 * the first page of a PDF) as a calibration background for a template — see
 * [de.chc.rechnung.data.InvoiceTemplate.backgroundImagePath]. Whatever the
 * user picked is decoded down to a single [Bitmap], downscaled to a sane
 * maximum size (keeps on-disk size and the blank-area scan fast), and
 * written into the app's own private storage (`filesDir`) — never left in
 * shared storage, since it's only ever used inside this app and is purely a
 * calibration aid (it is never printed or included in an exported invoice).
 */
object VordruckBackgroundImport {

    private const val MAX_DIMENSION = 1600

    /** A fresh content:// Uri (backed by a cache file) for the camera app to write a full-resolution photo into. */
    fun createCameraCaptureUri(context: Context): Uri {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
    }

    /** Loads whatever the user picked (an image Uri, or a PDF Uri — only its first page is used) as one downscaled Bitmap. */
    fun loadBitmap(context: Context, uri: Uri, isPdf: Boolean, maxDimension: Int = MAX_DIMENSION): Bitmap? {
        val raw = if (isPdf) loadFirstPdfPage(context, uri) else loadImage(context, uri, maxDimension)
        return raw?.let { downscale(it, maxDimension) }
    }

    /**
     * Decodes subsampled (a 12–50 MP camera photo would otherwise risk running
     * out of memory) and upright (phone cameras store rotation as an EXIF tag
     * instead of rotating the pixels — ignoring it gives a sideways page).
     */
    private fun loadImage(context: Context, uri: Uri, maxDimension: Int): Bitmap? = runCatching {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxDimension) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            ?: return@runCatching null

        val degrees = runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                when (ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        }.getOrDefault(0f)

        if (degrees == 0f) decoded
        else Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, Matrix().apply { postRotate(degrees) }, true)
    }.getOrNull()

    private fun loadFirstPdfPage(context: Context, uri: Uri): Bitmap? =
        runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount == 0) return@use null
                    renderer.openPage(0).use { page ->
                        // ~200dpi: sharp enough to see field outlines, without being huge.
                        val scale = 200f / 72f
                        val bitmap = Bitmap.createBitmap(
                            (page.width * scale).toInt().coerceAtLeast(1),
                            (page.height * scale).toInt().coerceAtLeast(1),
                            Bitmap.Config.ARGB_8888
                        )
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            }
        }.getOrNull()

    private fun downscale(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val maxSide = maxOf(bitmap.width, bitmap.height)
        if (maxSide <= maxDimension) return bitmap
        val scale = maxDimension.toFloat() / maxSide
        return Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true)
    }

    /** Writes the bitmap into app-private storage for this template; returns the absolute path to store on [de.chc.rechnung.data.InvoiceTemplate.backgroundImagePath]. */
    fun saveForTemplate(context: Context, templateId: Long, bitmap: Bitmap): String {
        val dir = File(context.filesDir, "vordruck_backgrounds").apply { mkdirs() }
        val file = File(dir, "template_$templateId.png")
        FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
        return file.absolutePath
    }

    fun deleteForTemplate(context: Context, templateId: Long) {
        File(File(context.filesDir, "vordruck_backgrounds"), "template_$templateId.png").delete()
    }
}
