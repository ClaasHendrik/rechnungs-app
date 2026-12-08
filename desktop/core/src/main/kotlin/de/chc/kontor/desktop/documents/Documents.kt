package de.chc.kontor.desktop.documents

import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.Structure
import com.sun.jna.WString
import de.chc.kontor.desktop.platform.Os
import de.chc.kontor.desktop.stand.StandStore
import org.apache.pdfbox.Loader
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.font.PDType1Font
import org.apache.pdfbox.pdmodel.font.Standard14Fonts
import org.apache.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import org.apache.pdfbox.printing.PDFPageable
import org.apache.pdfbox.rendering.ImageType
import org.apache.pdfbox.rendering.PDFRenderer
import java.awt.image.BufferedImage
import java.awt.print.PrinterJob
import java.io.ByteArrayOutputStream
import java.io.File
import javax.print.attribute.HashPrintRequestAttributeSet

/** One document as the tablet produced it (D-W1). [isFinalInvoice] decides the "Kopie" stamp on paper (D-W4). */
data class Doc(val fileName: String, val bytes: ByteArray, val isFinalInvoice: Boolean, val mailTo: String = "", val subject: String = "")

object Documents {

    // ------------------------------------------------------------ view
    fun pageCount(bytes: ByteArray): Int = Loader.loadPDF(bytes).use { it.numberOfPages }

    fun renderPage(bytes: ByteArray, page: Int, dpi: Float = 110f): BufferedImage =
        Loader.loadPDF(bytes).use { PDFRenderer(it).renderImageWithDPI(page, dpi, ImageType.RGB) }

    fun renderAll(bytes: ByteArray, dpi: Float = 110f): List<BufferedImage> =
        Loader.loadPDF(bytes).use { doc -> val r = PDFRenderer(doc); (0 until doc.numberOfPages).map { r.renderImageWithDPI(it, dpi, ImageType.RGB) } }

    // ------------------------------------------------------------ "Kopie" (D-W4)
    /**
     * A copy of [bytes] with "Kopie" on every page (top right, grey). Only for paper: the stamped file is never
     * saved or sent, because it would no longer be the PDF/A-3 / ZUGFeRD original.
     */
    fun stampCopy(bytes: ByteArray): ByteArray = Loader.loadPDF(bytes).use { doc ->
        val font = PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD)
        for (page in doc.pages) {
            val box = page.mediaBox
            PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                cs.setGraphicsStateParameters(PDExtendedGraphicsState().apply { nonStrokingAlphaConstant = 0.55f })
                cs.setNonStrokingColor(0.35f, 0.35f, 0.35f)
                cs.beginText(); cs.setFont(font, 18f)
                val text = "Kopie"
                val w = font.getStringWidth(text) / 1000f * 18f
                cs.newLineAtOffset(box.upperRightX - w - 40f, box.upperRightY - 34f)
                cs.showText(text); cs.endText()
            }
        }
        ByteArrayOutputStream().also { doc.save(it) }.toByteArray()
    }

    // ------------------------------------------------------------ print (Ctrl+P)
    /** One print dialog for all [docs]; returns false if the user cancelled. */
    fun print(docs: List<Doc>): Boolean {
        if (docs.isEmpty()) return false
        val attrs = HashPrintRequestAttributeSet()
        val first = PrinterJob.getPrinterJob()
        first.setJobName(if (docs.size == 1) docs[0].fileName else "Kontor – ${docs.size} Dokumente")
        if (!first.printDialog(attrs)) return false
        val service = first.printService
        for (d in docs) {
            val bytes = if (d.isFinalInvoice) stampCopy(d.bytes) else d.bytes
            Loader.loadPDF(bytes).use { pdf ->
                val job = PrinterJob.getPrinterJob()
                job.printService = service
                job.setJobName(d.fileName)
                job.setPageable(PDFPageable(pdf))
                job.print(attrs)
            }
        }
        return true
    }

    // ------------------------------------------------------------ e-invoice XML (A5)
    /**
     * The XML embedded in a ZUGFeRD / Factur-X PDF (`factur-x.xml`, `zugferd-invoice.xml`, `xrechnung.xml`, or any
     * embedded `.xml`), or null. Offered only under "Speichern unter…" (Claas, 06.12.), never as a mail attachment.
     */
    fun embeddedXml(bytes: ByteArray): Pair<String, ByteArray>? = runCatching {
        Loader.loadPDF(bytes).use { doc ->
            val tree = doc.documentCatalog.names?.embeddedFiles ?: return@use null
            val found = linkedMapOf<String, ByteArray>()
            fun collect(node: org.apache.pdfbox.pdmodel.common.PDNameTreeNode<org.apache.pdfbox.pdmodel.common.filespecification.PDComplexFileSpecification>) {
                node.names?.forEach { (name, spec) ->
                    val ef = spec.embeddedFileUnicode ?: spec.embeddedFile
                    if (ef != null && (spec.filename ?: name).lowercase().endsWith(".xml")) found[spec.filename ?: name] = ef.toByteArray()
                }
                node.kids?.forEach { collect(it) }
            }
            collect(tree)
            val preferred = listOf("factur-x.xml", "zugferd-invoice.xml", "xrechnung.xml")
            (found.entries.firstOrNull { it.key.lowercase() in preferred } ?: found.entries.firstOrNull())?.let { it.key to it.value }
        }
    }.getOrNull()

    // ------------------------------------------------------------ save as
    fun saveTo(target: File, d: Doc) { target.parentFile?.mkdirs(); target.writeBytes(d.bytes) }

    // ------------------------------------------------------------ e-mail
    sealed interface MailResult {
        /** The mail program opened a new message with the attachment. */
        data object Opened : MailResult
        /** No MAPI mail program (webmail, new Outlook): the files were saved to [folder], Explorer shows them. */
        data class Saved(val folder: File) : MailResult
    }

    /**
     * "Per E-Mail senden": Windows – Simple MAPI (classic Outlook, Thunderbird, …); Linux – Thunderbird, else the
     * default mail program via xdg-email (D-W9). The original PDF is attached; otherwise
     * save the file and open its folder (technical spec §5). The attachment must exist as a file for MAPI, so it is
     * written to <data folder>/Versand (emptied at every start).
     */
    fun mail(docs: List<Doc>, store: StandStore = StandStore()): MailResult {
        val folder = File(store.home, "Versand").apply { mkdirs() }
        val files = docs.map { d -> File(folder, d.fileName).also { it.writeBytes(d.bytes) } }
        val to = docs.first().mailTo; val subject = docs.first().subject
        val opened = when (Os.kind) {
            Os.Kind.WINDOWS -> runCatching { Mapi.send(to, subject, files) }.getOrDefault(false)
            Os.Kind.LINUX -> Os.mailLinux(to, subject, files)
            Os.Kind.MAC -> false
        }
        if (opened) return MailResult.Opened
        Os.openFolder(folder)
        return MailResult.Saved(folder)
    }

    fun cleanOutbox(store: StandStore = StandStore()) { File(store.home, "Versand").listFiles()?.forEach { it.delete() } }
}

/** Minimal Simple MAPI binding (MAPISendMailW, Windows 8+). Untestable in the Linux container – manual check on Windows. */
internal object Mapi {
    private const val MAPI_LOGON_UI = 0x1
    private const val MAPI_DIALOG = 0x8
    private const val MAPI_TO = 1
    private const val SUCCESS = 0

    @Structure.FieldOrder("ulReserved", "ulRecipClass", "lpszName", "lpszAddress", "ulEIDSize", "lpEntryID")
    class RecipW : Structure() {
        @JvmField var ulReserved = 0; @JvmField var ulRecipClass = 0; @JvmField var lpszName: WString? = null
        @JvmField var lpszAddress: WString? = null; @JvmField var ulEIDSize = 0; @JvmField var lpEntryID: Pointer? = null
    }

    @Structure.FieldOrder("ulReserved", "flFlags", "nPosition", "lpszPathName", "lpszFileName", "lpFileType")
    class FileW : Structure() {
        @JvmField var ulReserved = 0; @JvmField var flFlags = 0; @JvmField var nPosition = -1
        @JvmField var lpszPathName: WString? = null; @JvmField var lpszFileName: WString? = null; @JvmField var lpFileType: Pointer? = null
    }

    @Structure.FieldOrder("ulReserved", "lpszSubject", "lpszNoteText", "lpszMessageType", "lpszDateReceived", "lpszConversationID",
        "flFlags", "lpOriginator", "nRecipCount", "lpRecips", "nFileCount", "lpFiles")
    class MessageW : Structure() {
        @JvmField var ulReserved = 0; @JvmField var lpszSubject: WString? = null; @JvmField var lpszNoteText: WString? = null
        @JvmField var lpszMessageType: WString? = null; @JvmField var lpszDateReceived: WString? = null; @JvmField var lpszConversationID: WString? = null
        @JvmField var flFlags = 0; @JvmField var lpOriginator: Pointer? = null; @JvmField var nRecipCount = 0; @JvmField var lpRecips: Pointer? = null
        @JvmField var nFileCount = 0; @JvmField var lpFiles: Pointer? = null
    }

    interface Mapi32 : Library {
        fun MAPISendMailW(session: Pointer?, uiParam: Pointer?, message: MessageW, flags: Int, reserved: Int): Int
    }

    fun send(to: String, subject: String, files: List<File>): Boolean {
        val lib = Native.load("MAPI32", Mapi32::class.java)
        val msg = MessageW()
        msg.lpszSubject = WString(subject)
        if (to.isNotBlank()) {
            val r = RecipW(); r.ulRecipClass = MAPI_TO; r.lpszName = WString(to); r.lpszAddress = WString("SMTP:$to"); r.write()
            msg.nRecipCount = 1; msg.lpRecips = r.pointer
        }
        if (files.isNotEmpty()) {
            @Suppress("UNCHECKED_CAST") val arr = FileW().toArray(files.size) as Array<FileW>
            files.forEachIndexed { i, f -> arr[i].lpszPathName = WString(f.absolutePath); arr[i].lpszFileName = WString(f.name); arr[i].write() }
            msg.nFileCount = files.size; msg.lpFiles = arr[0].pointer
        }
        return lib.MAPISendMailW(null, null, msg, MAPI_LOGON_UI or MAPI_DIALOG, 0) == SUCCESS
    }
}

