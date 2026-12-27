package de.chc.rechnung.print

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.pdf.PdfDocument
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.MediaStore
import androidx.core.content.FileProvider
import de.chc.rechnung.data.InvoiceTemplate
import java.io.File
import java.io.FileOutputStream

/**
 * Bridges our [PdfDocument] renderer to Android's system print dialog. The
 * user picks the physical printer/tray there — including, for the overlay
 * mode, the tray already loaded with pre-printed Vordruck paper.
 */
class InvoicePrintDocumentAdapter(
    private val jobName: String,
    private val buildDocument: () -> PdfDocument
) : PrintDocumentAdapter() {

    private var cachedFile: File? = null

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback,
        extras: android.os.Bundle?
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback.onLayoutCancelled()
            return
        }
        val info = PrintDocumentInfo.Builder("$jobName.pdf")
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(1)
            .build()
        callback.onLayoutFinished(info, oldAttributes != newAttributes)
    }

    override fun onWrite(
        pages: Array<out PageRange>,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback
    ) {
        try {
            val document = buildDocument()
            try {
                FileOutputStream(destination.fileDescriptor).use { out ->
                    document.writeTo(out)
                }
            } finally {
                document.close()
            }
            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (e: Exception) {
            callback.onWriteFailed(printProblem(e))
        }
    }
}

/** Shown by the phone's print page, so in words of this app. */
private fun printProblem(e: Exception) =
    de.chc.rechnung.ui.components.ownReason(e) ?: "Das Dokument ließ sich nicht drucken. Bitte versuchen Sie es noch einmal."

/** 727: prints finished PDF bytes (an archived invoice) unchanged. */
class BytesPrintDocumentAdapter(private val jobName: String, private val bytes: ByteArray) : PrintDocumentAdapter() {
    override fun onLayout(oldAttributes: PrintAttributes?, newAttributes: PrintAttributes, cancellationSignal: CancellationSignal?,
                          callback: LayoutResultCallback, extras: android.os.Bundle?) {
        if (cancellationSignal?.isCanceled == true) { callback.onLayoutCancelled(); return }
        callback.onLayoutFinished(PrintDocumentInfo.Builder("$jobName.pdf").setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).build(), oldAttributes != newAttributes)
    }

    override fun onWrite(pages: Array<out PageRange>, destination: ParcelFileDescriptor, cancellationSignal: CancellationSignal?, callback: WriteResultCallback) {
        try {
            FileOutputStream(destination.fileDescriptor).use { it.write(bytes) }
            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (e: Exception) {
            callback.onWriteFailed(printProblem(e))
        }
    }
}

object InvoicePrinting {

    fun printBytes(context: Context, jobName: String, bytes: ByteArray) {
        de.chc.rechnung.domain.ExportLog.record(context, "Drucken (Archivfassung)", jobName, bytes)
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        val attributes = PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .setMinMargins(PrintAttributes.Margins(0, 0, 0, 0)).build()
        printManager.print(jobName, BytesPrintDocumentAdapter(jobName, bytes), attributes)
    }

    fun print(context: Context, jobName: String, template: InvoiceTemplate, buildDocument: () -> PdfDocument) {
        de.chc.rechnung.domain.ExportLog.record(context, "Drucken", jobName)
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        val attributesBuilder = PrintAttributes.Builder()
            .setMediaSize(if (template.pageWidthMm > template.pageHeightMm) PrintAttributes.MediaSize.ISO_A4.asLandscape() else PrintAttributes.MediaSize.ISO_A4)
            .setResolution(PrintAttributes.Resolution("pdf", "pdf", 300, 300))
            .setMinMargins(PrintAttributes.Margins(0, 0, 0, 0))
        printManager.print(jobName, InvoicePrintDocumentAdapter(jobName, buildDocument), attributesBuilder.build())
    }

    /** Writes an XML e-invoice to the cache for sharing (0.9.1). */
    fun exportXmlToUri(context: Context, fileName: String, xml: String): Uri {
        de.chc.rechnung.domain.ExportLog.record(context, "E-Rechnung (XML) zum Teilen", "$fileName.xml", xml.toByteArray(Charsets.UTF_8))
        val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
        val file = File(dir, "$fileName.xml").apply { writeText(xml, Charsets.UTF_8) }
        return FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
    }

    /** Saves an XML e-invoice into Downloads (0.9.1). */
    fun saveXmlToDownloads(context: Context, fileName: String, xml: String): Uri {
        de.chc.rechnung.domain.ExportLog.record(context, "E-Rechnung (XML) in Downloads gespeichert", "$fileName.xml", xml.toByteArray(Charsets.UTF_8))
        val safeName = "$fileName.xml"
        val bytes = xml.toByteArray(Charsets.UTF_8)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/xml")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("Konnte die Datei nicht im Downloads-Ordner anlegen.")
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            return uri
        }
        @Suppress("DEPRECATION")
        val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).apply { mkdirs() }
        val file = File(dir, safeName).apply { writeBytes(bytes) }
        MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf("application/xml"), null)
        return FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
    }

    /** Like [exportToUri] for PDF bytes (e.g. a ZUGFeRD e-invoice, 0.9.0). */
    fun exportBytesToUri(context: Context, fileName: String, bytes: ByteArray): Uri {
        de.chc.rechnung.domain.ExportLog.record(context, "PDF zum Teilen/Senden", "$fileName.pdf", bytes)
        val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
        val file = File(dir, "$fileName.pdf")
        file.writeBytes(bytes)
        return FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
    }

    /** Like [saveToDownloads] for PDF bytes. */
    fun saveBytesToDownloads(context: Context, fileName: String, bytes: ByteArray): Uri {
        de.chc.rechnung.domain.ExportLog.record(context, "PDF in Downloads gespeichert", "$fileName.pdf", bytes)
        val safeName = "$fileName.pdf"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("Konnte die Datei nicht im Downloads-Ordner anlegen.")
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            return uri
        }
        @Suppress("DEPRECATION")
        val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).apply { mkdirs() }
        val file = File(downloadsDir, safeName).apply { writeBytes(bytes) }
        MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf("application/pdf"), null)
        return FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
    }

    /** Writes the invoice PDF to the app's cache and returns a content:// Uri suitable for sharing/viewing. Closes [document], also when writing fails. */
    fun exportToUri(context: Context, fileName: String, document: PdfDocument): Uri {
        val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
        val file = File(dir, "$fileName.pdf")
        try { FileOutputStream(file).use { document.writeTo(it) } } finally { document.close() }
        de.chc.rechnung.domain.ExportLog.record(context, "PDF zum Teilen/Senden", "$fileName.pdf", file)
        return FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
    }

    /**
     * Saves the invoice PDF into the device's public "Downloads" folder, so
     * it shows up in Files/Downloads apps and survives even if the app is
     * later uninstalled — unlike [exportToUri], which only writes to the
     * app's private cache for a one-off share/print. Returns the resulting
     * Uri (mainly useful for logging; there is no need to keep it around).
     * Closes [document], also when writing fails.
     */
    fun saveToDownloads(context: Context, fileName: String, document: PdfDocument): Uri =
        try { writeToDownloads(context, fileName, document) } finally { document.close() }

    private fun writeToDownloads(context: Context, fileName: String, document: PdfDocument): Uri {
        de.chc.rechnung.domain.ExportLog.record(context, "PDF in Downloads gespeichert", "$fileName.pdf")
        val safeName = "$fileName.pdf"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("Konnte die Datei nicht im Downloads-Ordner anlegen.")
            resolver.openOutputStream(uri)?.use { out -> document.writeTo(out) }
            return uri
        } else {
            // Pre-Android-10 devices need the legacy public-storage path plus
            // the WRITE_EXTERNAL_STORAGE permission (declared in the manifest
            // with maxSdkVersion="28" — it's a no-op, and unnecessary, on
            // newer Android versions where scoped storage/MediaStore applies).
            @Suppress("DEPRECATION")
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            downloadsDir.mkdirs()
            val file = File(downloadsDir, safeName)
            FileOutputStream(file).use { out -> document.writeTo(out) }
            // Without this, the new file wouldn't show up in Files/Downloads
            // apps until the next full media scan (e.g. a reboot).
            MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf("application/pdf"), null)
            return FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        }
    }

    /**
     * Builds a "send email" intent with the invoice PDF attached, prefilled
     * subject/body, and one or more recipients. This opens the user's own
     * mail app (Gmail, etc.) with everything ready — there is no in-app SMTP
     * sending, which would need stored mail-account credentials and a
     * network permission this local-only app deliberately doesn't have.
     */
    fun buildEmailIntent(recipients: List<String>, subject: String, body: String, pdfUri: Uri): Intent =
        Intent(Intent.ACTION_SEND).apply {
            type = "message/rfc822"
            if (recipients.isNotEmpty()) putExtra(Intent.EXTRA_EMAIL, recipients.toTypedArray())
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            putExtra(Intent.EXTRA_STREAM, pdfUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

    // ------------------------------------------------------------- backups

    /**
     * Saves a full-database backup JSON (see [de.chc.rechnung.domain.BackupManager])
     * into "Download/RechnungsApp_Backups" — same MediaStore-vs-legacy-path
     * split as [saveToDownloads] above, and for the same reason: it survives
     * even if the app is later uninstalled, and shows up for the user in any
     * Files/Downloads app on the device. This is the automatic, on-device
     * half of the backup story (see README "Backup"); it alone is NOT
     * sufficient as a real backup, since it doesn't protect against loss or
     * damage of the device itself — [buildBackupShareIntent] below covers
     * getting a copy onto a second device.
     */
    fun saveJsonToDownloads(context: Context, fileName: String, json: String): Uri {
        de.chc.rechnung.domain.ExportLog.record(context, "Daten (JSON) in Downloads gespeichert", "$fileName.json", json.toByteArray())
        val safeName = "$fileName.json"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/RechnungsApp_Backups")
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("Konnte das Backup nicht speichern.")
            resolver.openOutputStream(uri)?.use { out -> out.write(json.toByteArray()) }
            return uri
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "RechnungsApp_Backups")
            dir.mkdirs()
            val file = File(dir, safeName)
            FileOutputStream(file).use { out -> out.write(json.toByteArray()) }
            MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf("application/json"), null)
            return FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        }
    }

    /** Writes a backup JSON to the app's cache and returns a content:// Uri suitable for sharing (e.g. via [buildBackupShareIntent]). */
    fun exportJsonToCacheUri(context: Context, fileName: String, json: String): Uri {
        de.chc.rechnung.domain.ExportLog.record(context, "Daten (JSON) zum Teilen", "$fileName.json", json.toByteArray())
        val dir = File(context.cacheDir, "backups").apply { mkdirs() }
        val file = File(dir, "$fileName.json")
        file.writeText(json)
        return FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
    }

    /**
     * Hands the backup JSON to Android's generic share sheet rather than
     * committing to one specific transport: the user picks whatever is
     * installed and makes sense to them (email to themselves, a cloud-drive
     * app that will sync it off-device, a chat app, etc.), which sidesteps
     * both the "needs stored mail credentials" problem of true automatic
     * emailing and the "which cloud provider" question of a hard-coded
     * synced folder.
     */
    fun buildBackupShareIntent(subject: String, jsonUri: Uri): Intent =
        Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, "Vollständiges Backup der Rechnungs-App (JSON) im Anhang.")
            putExtra(Intent.EXTRA_STREAM, jsonUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
}
