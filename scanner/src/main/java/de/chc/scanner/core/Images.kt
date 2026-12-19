package de.chc.scanner.core

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.InputStream
import kotlin.math.max
import kotlin.math.roundToInt

/** Image steps between the camera/file and OCR: decode (EXIF-upright, bounded size), grey, find the page, straighten. */
object Images {
    /** Long side of a stored page: ~150–200 dpi on A4, enough for OCR and small in the PDF (spike: 27–41 KB/page). */
    const val PAGE_MAX = 2200

    /** Decodes [file] upright (EXIF) with its long side at most [maxSide]. */
    fun decode(file: File, maxSide: Int = 3000): Bitmap? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, o)
        if (o.outWidth <= 0) return null
        var sample = 1
        while (max(o.outWidth, o.outHeight) / (sample * 2) >= maxSide) sample *= 2
        val bmp = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val rot = runCatching { ExifInterface(file.path).rotationDegrees }.getOrDefault(0)
        return scale(rotate(bmp, rot), maxSide)
    }

    fun decode(stream: InputStream, maxSide: Int = 3000): Bitmap? =
        BitmapFactory.decodeStream(stream)?.let { scale(it, maxSide) }

    fun rotate(b: Bitmap, degrees: Int): Bitmap =
        if (degrees % 360 == 0) b else Bitmap.createBitmap(b, 0, 0, b.width, b.height, Matrix().apply { postRotate(degrees.toFloat()) }, true)

    fun scale(b: Bitmap, maxSide: Int): Bitmap {
        val m = max(b.width, b.height)
        if (m <= maxSide) return b
        val f = maxSide.toDouble() / m
        return Bitmap.createScaledBitmap(b, (b.width * f).roundToInt().coerceAtLeast(1), (b.height * f).roundToInt().coerceAtLeast(1), true)
    }

    /** Luma 0..255 per pixel. */
    fun grey(b: Bitmap): IntArray {
        val px = IntArray(b.width * b.height)
        b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
        for (i in px.indices) {
            val c = px[i]
            px[i] = ((c shr 16 and 0xFF) * 299 + (c shr 8 and 0xFF) * 587 + (c and 0xFF) * 114) / 1000
        }
        return px
    }

    fun fromGrey(g: IntArray, w: Int, h: Int): Bitmap {
        val px = IntArray(g.size) { val v = g[it].coerceIn(0, 255); (0xFF shl 24) or (v shl 16) or (v shl 8) or v }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }

    /** Result of [straighten]: the page (grey) and whether its edges were found (else the whole photo, grey). */
    class Page(val bitmap: Bitmap, val edgesFound: Boolean)

    /**
     * Finds the sheet in a photo and straightens it (own corner detection, spike: ~50 ms per A4 page on the JVM).
     * If no sheet is found, the whole photo is used – the user can still retake it.
     */
    fun straighten(photo: Bitmap): Page {
        val w = photo.width; val h = photo.height
        val g = grey(photo)
        val q = PageCorners.detect(g, w, h)
        if (q == null) return Page(fromGrey(g, w, h).let { scale(it, PAGE_MAX) }, false)
        var outW = max(q.tl.dist(q.tr), q.bl.dist(q.br)).roundToInt()
        var outH = max(q.tl.dist(q.bl), q.tr.dist(q.br)).roundToInt()
        val f = PAGE_MAX.toDouble() / max(outW, outH)
        if (f < 1) { outW = (outW * f).roundToInt(); outH = (outH * f).roundToInt() }
        return Page(fromGrey(PageCorners.warp(g, w, h, q, outW, outH), outW, outH), true)
    }

    private fun PageCorners.Point.dist(o: PageCorners.Point) = kotlin.math.hypot(x - o.x, y - o.y)

    fun saveJpeg(b: Bitmap, file: File, quality: Int = 70) {
        file.parentFile?.mkdirs()
        file.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, quality, it) }
    }
}
