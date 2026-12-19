package de.chc.scanner.core

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Files of the scans on this device: one folder per scan (`filesDir/scans/<id>/`) with the straightened pages
 * (`page_<n>.jpg`), the PDF with text layer (`Scan_<date>.pdf`) and the recognised text (`text.txt`).
 * The Scanner holds no business data (Verbund design); results are handed over or shared, then the user may delete.
 */
class ScanStore(private val context: Context) {
    val root: File get() = File(context.filesDir, "scans").apply { mkdirs() }

    fun newScan(): File = File(root, System.currentTimeMillis().toString()).apply { mkdirs() }

    fun pageFile(scan: File, n: Int): File = File(scan, "page_%03d_%d.jpg".format(n, System.nanoTime() % 100000))

    fun pdfFile(scan: File): File = File(scan, "Scan_" + SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.GERMANY).format(Date(scan.name.toLongOrNull() ?: 0)) + ".pdf")

    fun textFile(scan: File) = File(scan, "text.txt")

    /** Finished scans (have a PDF), newest first. */
    fun finished(): List<File> = root.listFiles().orEmpty().filter { d -> d.isDirectory && d.listFiles().orEmpty().any { it.extension == "pdf" } }
        .sortedByDescending { it.name.toLongOrNull() ?: 0 }

    fun pdfOf(scan: File): File? = scan.listFiles().orEmpty().firstOrNull { it.extension == "pdf" }

    /** Unfinished scans (pages but no PDF) are cleaned up at start – nothing was saved yet, so nothing is lost. */
    fun dropUnfinished(keep: File? = null) {
        root.listFiles().orEmpty().filter { it.isDirectory && it != keep && pdfOf(it) == null }.forEach { it.deleteRecursively() }
    }

    fun delete(scan: File) { scan.deleteRecursively() }
}
