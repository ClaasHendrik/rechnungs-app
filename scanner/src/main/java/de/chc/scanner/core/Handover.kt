package de.chc.scanner.core

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import de.chc.verbund.KontorClient
import de.chc.verbund.ScannerHandover
import java.io.File

/**
 * M3: hands confirmed values to Kontor (Verbund decision 9). With a trusted Kontor (same signing key) the values go
 * as JSON to Kontor's signature-protected activity together with the scan PDF; Kontor opens them as a draft. Without
 * one, the public „Teilen“ is the fallback: the PDF for documents, a CSV of the mapped rows for lists.
 */
object Handover {

    sealed interface Outcome {
        data object SentToKontor : Outcome
        data object Shared : Outcome
        data class Failed(val message: String) : Outcome
    }

    fun kontorAvailable(context: Context): Boolean = KontorClient.kontorPackage(context) != null

    fun intentForKontor(context: Context, kontor: String, h: ScannerHandover, pdf: File?): Intent =
        Intent(ScannerHandover.ACTION).setPackage(kontor).putExtra(ScannerHandover.EXTRA_JSON, h.toJson()).apply {
            pdf?.let {
                val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", it)
                setDataAndType(uri, "application/pdf")
                clipData = ClipData.newRawUri("scan", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }

    fun send(context: Context, h: ScannerHandover, pdf: File?, csvDir: File): Outcome {
        val kontor = KontorClient.kontorPackage(context)
        if (kontor != null) {
            try {
                context.startActivity(intentForKontor(context, kontor, h, pdf))
                return Outcome.SentToKontor
            } catch (e: ActivityNotFoundException) {
                // Older Kontor without the receiver: fall through to „Teilen“.
            } catch (e: SecurityException) {
                return Outcome.Failed("Kontor hat die Übergabe abgelehnt. Bitte teilen Sie das PDF stattdessen.")
            }
        }
        val (file, mime) = when (h.art) {
            ScannerHandover.Art.KUNDEN, ScannerHandover.Art.ARTIKEL -> File(csvDir, csvName(h)).also { it.writeText("\uFEFF" + csv(h), Charsets.UTF_8) } to "text/csv"
            else -> (pdf ?: return Outcome.Failed("Kein PDF vorhanden.")) to "application/pdf"
        }
        val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, "Teilen").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK.takeIf { context !is android.app.Activity } ?: 0))
        return Outcome.Shared
    }

    private fun csvName(h: ScannerHandover) = if (h.art == ScannerHandover.Art.ARTIKEL) "Preisliste.csv" else "Kundenliste.csv"

    /** The mapped list as CSV (semicolon, German Excel), header row in German. */
    fun csv(h: ScannerHandover): String {
        fun row(vararg c: String) = c.joinToString(";") { v ->
            val s = if (v.isNotEmpty() && v[0] in "=+@") "'$v" else v
            if (s.any { it == ';' || it == '"' }) "\"" + s.replace("\"", "\"\"") + "\"" else s
        }
        val rows = if (h.art == ScannerHandover.Art.ARTIKEL)
            listOf(row("Bezeichnung", "Einheit", "Preis")) + h.products.map { row(it.name, it.unit, it.price?.replace('.', ',').orEmpty()) }
        else listOf(row("Name", "Straße", "PLZ", "Ort", "Telefon", "E-Mail")) + h.customers.map { row(it.name, it.street, it.postalCode, it.city, it.phone, it.email) }
        return rows.joinToString("\r\n", postfix = "\r\n")
    }
}
