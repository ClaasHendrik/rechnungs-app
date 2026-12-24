package de.chc.rechnung.verbund

import de.chc.rechnung.data.FileLimits
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.core.content.FileProvider
import de.chc.rechnung.MainActivity
import de.chc.rechnung.belege.BelegeEntry
import de.chc.verbund.ScannerHandover
import java.io.File

/**
 * App-Verbund decision 9 (S, 18.12.2026): receives a scan from the Scanner app. Exported, but only to apps holding
 * the signature permission (same key as Kontor). It keeps no data itself: the scan becomes an ordinary incoming file
 * for Kontor's „In Kontor übernehmen“ flow (Z 749) – lists as CSV (customer / product import with its preview), invoices
 * and receipts as the searchable PDF (Belege / old invoice, whose PDF-text reader suggests the fields again).
 * For a receipt the confirmed values also go to Belege ([BelegeEntry]), so the receipt form is prefilled with them.
 */
class ScannerHandoverActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val h = ScannerHandover.fromJson(intent?.getStringExtra(ScannerHandover.EXTRA_JSON))
        val staged = h?.let { runCatching { stage(it) } }
        val file = staged?.getOrNull()
        if (h == null || file == null) {
            // Sharing has the same limit, so it is no advice for a file that is too large.
            val text = if (staged?.exceptionOrNull() is TooLarge) "Die Datei vom Scanner ist zu groß (mehr als ${FileLimits.DOCUMENT / (1024 * 1024)} MB). Bitte scannen Sie weniger Seiten auf einmal."
                else "Die Übergabe vom Scanner konnte nicht gelesen werden. Bitte teilen Sie das PDF stattdessen."
            Toast.makeText(this, text, Toast.LENGTH_LONG).show()
            finish(); return
        }
        // Receipt: the confirmed values wait for the form that opens exactly this file (map job 17).
        if (h.art == ScannerHandover.Art.BELEG) runCatching { BelegeEntry.rememberScanned(file.readBytes(), h) }
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
        startActivity(Intent(this, MainActivity::class.java).setAction(Intent.ACTION_SEND)
            .setType(if (file.extension == "csv") "text/csv" else "application/pdf")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_GRANT_READ_URI_PERMISSION))
        finish()
    }

    /** Copies what Kontor needs into its own cache now – the Scanner's read grant ends with this activity. */
    private fun stage(h: ScannerHandover): File? {
        val dir = File(cacheDir, "exports/scanner").apply { deleteRecursively(); mkdirs() }
        h.toCsv()?.let { csv ->
            val name = if (h.art == ScannerHandover.Art.ARTIKEL) "Preisliste_Scanner.csv" else "Kundenliste_Scanner.csv"
            return File(dir, name).apply { writeText("\uFEFF" + csv, Charsets.UTF_8) }
        }
        val src = intent?.data ?: return null
        val out = File(dir, if (h.art == ScannerHandover.Art.BELEG) "Beleg_Scanner.pdf" else "Rechnung_Scanner.pdf")
        val whole = contentResolver.openInputStream(src)?.use { i -> out.outputStream().use { FileLimits.copyCapped(i, it, FileLimits.DOCUMENT) } } ?: return null
        if (!whole) { out.delete(); throw TooLarge() }
        return out.takeIf { it.length() > 0 }
    }

    private class TooLarge : RuntimeException()
}
