package de.chc.rechnung.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.InputStream
import java.io.OutputStream

/**
 * Size limits for files coming from outside, checked while reading: never more than the limit is taken into memory.
 * Generous on purpose – normal files stay far below.
 */
object FileLimits {
    /** Files that are read and understood: invoices, bank statements, tables. */
    const val DOCUMENT = 20L * 1024 * 1024
    /** Photos and PDFs that are only kept with a receipt. */
    const val ATTACHMENT = 50L * 1024 * 1024
    /** Everything unpacked from one compressed file (xlsx parts, streams inside a PDF). */
    const val UNPACKED = 60L * 1024 * 1024

    fun tooLarge(max: Long) = "Die Datei ist zu groß (mehr als ${max / (1024 * 1024)} MB). Bitte wählen Sie eine kleinere Datei."

    /** Copies at most [max] bytes; false (stopped early) if the stream is longer. */
    fun copyCapped(input: InputStream, output: OutputStream, max: Long): Boolean {
        val buf = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val n = input.read(buf)
            if (n < 0) return true
            total += n
            if (total > max) return false
            output.write(buf, 0, n)
        }
    }

    /** The whole stream, or null if it is longer than [max]. */
    fun readCapped(input: InputStream, max: Long): ByteArray? =
        java.io.ByteArrayOutputStream().let { out -> if (copyCapped(input, out, max)) out.toByteArray() else null }

    /** The size the other app states for [uri]; null if it says nothing. */
    fun statedSize(context: Context, uri: Uri): Long? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
            ?.use { c -> if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null }
    }.getOrNull()

    /** True if [uri] is longer than [max]: by its stated size, otherwise by counting without keeping anything. */
    fun exceeds(context: Context, uri: Uri, max: Long): Boolean {
        statedSize(context, uri)?.let { if (it > max) return true }
        val nothing = object : OutputStream() {
            override fun write(b: Int) = Unit
            override fun write(b: ByteArray, off: Int, len: Int) = Unit
        }
        return runCatching { context.contentResolver.openInputStream(uri)?.use { !copyCapped(it, nothing, max) } }.getOrNull() ?: false
    }

    /** A document type or entity declaration (also in UTF-16): no file we read needs one, so it is refused. */
    fun hasDtd(bytes: ByteArray): Boolean = listOf("<!doctype", "<!entity").any { word ->
        var matched = 0
        for (b in bytes) {
            if (b == 0.toByte()) continue
            val c = (b.toInt() and 0xFF).toChar().lowercaseChar()
            matched = if (c == word[matched]) matched + 1 else if (c == word[0]) 1 else 0
            if (matched == word.length) return@any true
        }
        false
    }
}
