package de.chc.rechnung.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/**
 * Makes a PDF ([what]: or another file) and hands it on. When that fails (storage full, no app for it), [say] gets one sentence,
 * the page stays and Kontor goes on. „Teilen“, „Drucken“, „Per E-Mail“ and the delivery note all go through here.
 */
internal inline fun pdfOrSay(say: (String) -> Unit, what: String = "PDF", make: () -> Unit) {
    try { make() } catch (e: kotlin.coroutines.cancellation.CancellationException) { throw e } catch (e: Throwable) {
        say(de.chc.rechnung.ui.components.failureText(e, "$what konnte nicht erstellt werden", "$what konnte nicht erstellt werden. Bitte versuchen Sie es noch einmal."))
    }
}

/** Hands a generated file (backup, contacts, Steuerberater export) to Android's share sheet. */
object ShareHelper {

    fun cacheFile(context: Context, fileName: String): File =
        File(File(context.cacheDir, "exports").apply { mkdirs() }, fileName)

    fun uriFor(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)

    fun share(context: Context, file: File, mimeType: String, subject: String, text: String? = null) {
        de.chc.rechnung.domain.ExportLog.record(context, "Datei zum Teilen", "${file.name} ($subject)", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_SUBJECT, subject)
            if (text != null) putExtra(Intent.EXTRA_TEXT, text)
            putExtra(Intent.EXTRA_STREAM, uriFor(context, file))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, subject))
    }

    /** Copies [file] to a location the user picked with ACTION_CREATE_DOCUMENT. */
    fun copyTo(context: Context, file: File, target: Uri) {
        de.chc.rechnung.domain.ExportLog.record(context, "Datei gespeichert (Ort gewählt)", file.name, file)
        (context.contentResolver.openOutputStream(target, "w") ?: error("Ziel kann nicht geschrieben werden")).use { out ->
            file.inputStream().use { it.copyTo(out) }
        }
    }
}
