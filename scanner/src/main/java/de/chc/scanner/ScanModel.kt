package de.chc.scanner

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.chc.scanner.core.Images
import de.chc.scanner.core.Ocr
import de.chc.scanner.core.PageText
import de.chc.scanner.core.ScanStore
import de.chc.scanner.ui.Kind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Screens of the scanner flow (simple state machine, no navigation library). */
sealed interface Screen {
    data object Start : Screen
    data class Camera(val retake: Int? = null) : Screen
    data object Pages : Screen
    data class Working(val done: Int, val total: Int) : Screen
    data class Result(val scan: File) : Screen
    data class Fields(val scan: File) : Screen
    data object Licenses : Screen
}

/**
 * Holds the scan in progress. Pages are straightened JPEGs in the scan folder; the finished scan keeps the PDF,
 * the page JPEGs and `text.txt` (pages separated by form feeds) plus `meta.txt` (kind and confidences).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ScanModel(app: Application) : AndroidViewModel(app) {
    private val store = ScanStore(app)
    private val ocr = Ocr(app)
    private val quotaStore = de.chc.scanner.core.QuotaStore(app)

    /** Quota shown on the start screen; refreshed on the start screen and after each scan. */
    var quota by mutableStateOf(de.chc.scanner.core.Quota.fresh(java.time.LocalDate.now()))
        private set
    var unlimited by mutableStateOf<de.chc.scanner.core.Unlimited?>(de.chc.scanner.core.Unlimited.TEST)
        private set
    var kontorPaid by mutableStateOf(false)
        private set
    /** Set when a scan was not read because the month's scans are used up (calm dialog). */
    var quotaBlocked by mutableStateOf(false)
    var tryQuota by mutableStateOf(quotaStore.tryQuota)
        private set
    fun changeTryQuota(v: Boolean) { quotaStore.tryQuota = v; tryQuota = v; refreshQuota() }

    fun refreshQuota() {
        viewModelScope.launch {
            val (q, u, paid) = withContext(Dispatchers.IO) { Triple(quotaStore.load(), quotaStore.unlimited(), quotaStore.kontorPaid()) }
            quota = q; unlimited = u; kontorPaid = paid
        }
    }

    /** Starts the 7-day window on [start] – once, and only with a paid Kontor (asked again now). */
    fun startWindow(start: java.time.LocalDate) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { quotaStore.kontorPaid() }
            if (!ok) { note = "Die Umstiegs-Woche gibt es mit einem bezahlten Kontor auf diesem Gerät."; return@launch }
            val q = withContext(Dispatchers.IO) { quotaStore.load().takeIf { it.windowStart == null }?.copy(windowStart = start.toString())?.also { quotaStore.save(it) } }
            if (q != null) quota = q
        }
    }
    /** One OCR/image job at a time (Tesseract is not thread-safe). */
    private val worker = Dispatchers.IO.limitedParallelism(1)

    private val screenState = mutableStateOf<Screen>(Screen.Start)
    var screen: Screen
        get() = screenState.value
        set(value) { if (value != Screen.Pages) expireDeletion(); screenState.value = value }
    var scans by mutableStateOf(listScans())
        private set

    init { refreshQuota() }
    val pages = mutableStateListOf<File>()
    var kind by mutableStateOf(Kind.DOKUMENT)
    var busy by mutableStateOf(false)
        private set
    var note by mutableStateOf<String?>(null)
    private var scan: File? = null

    private fun listScans() = store.finished().sortedByDescending { it.name }
        .map { d -> d to d.listFiles().orEmpty().count { it.name.startsWith("page_") } }

    fun refresh() { scans = listScans() }

    private fun currentScan(): File = scan ?: store.newScan().also { scan = it }

    fun startCamera() { newScanIfFinished(); note = null; screen = Screen.Camera() }

    private fun newScanIfFinished() {
        if (screen is Screen.Start || screen is Screen.Result) { scan = null; pages.clear(); kind = Kind.DOKUMENT; store.dropUnfinished() }
    }

    /** A raw camera file arrived: straighten it and put it at the end, or in place of the page being retaken. */
    fun addPhoto(raw: File, retake: Int?) {
        busy = true
        viewModelScope.launch {
            val result = withContext(worker) {
                try {
                    val photo = Images.decode(raw) ?: return@withContext null
                    val page = Images.straighten(photo)
                    val f = store.pageFile(currentScan(), pages.size + 1)
                    Images.saveJpeg(page.bitmap, f)
                    f to page.edgesFound
                } finally { raw.delete() }
            }
            busy = false
            if (result == null) { note = "Das Foto konnte nicht gelesen werden. Bitte noch einmal."; return@launch }
            val (f, edges) = result
            note = if (edges) null else "Blattränder nicht gefunden – das ganze Foto wird verwendet. Sie können die Seite neu aufnehmen."
            if (retake != null && retake in pages.indices) { pages[retake].delete(); pages[retake] = f; screen = Screen.Pages }
            else pages += f
        }
    }

    /** Photos (each one page, straightened) or PDFs (each page rendered) picked from the device. */
    fun addFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        newScanIfFinished()
        busy = true
        viewModelScope.launch {
            val cr = getApplication<Application>().contentResolver
            var failed = 0
            withContext(worker) {
                for (uri in uris) try {
                    val type = cr.getType(uri).orEmpty()
                    if (type == "application/pdf" || uri.path.orEmpty().endsWith(".pdf", true)) {
                        cr.openFileDescriptor(uri, "r")?.use { renderPdf(it) }
                    } else {
                        val photo = cr.openInputStream(uri)?.use { Images.decode(it) } ?: run { failed++; null } ?: continue
                        val page = Images.straighten(photo)
                        val f = store.pageFile(currentScan(), pages.size + 1)
                        Images.saveJpeg(page.bitmap, f)
                        withContext(Dispatchers.Main) { pages += f }
                    }
                } catch (e: Exception) { failed++ }
            }
            busy = false
            note = when (failed) { 0 -> null; 1 -> "Eine Datei konnte nicht geöffnet werden."; else -> "$failed Dateien konnten nicht geöffnet werden." }
            if (pages.isNotEmpty()) screen = Screen.Pages
        }
    }

    private suspend fun renderPdf(fd: ParcelFileDescriptor) {
        PdfRenderer(fd).use { r ->
            for (i in 0 until r.pageCount) r.openPage(i).use { p ->
                // ~200 dpi for A4: enough for OCR, small enough for memory.
                val scale = 2200f / maxOf(p.width, p.height)
                val bmp = Bitmap.createBitmap((p.width * scale).toInt(), (p.height * scale).toInt(), Bitmap.Config.ARGB_8888)
                bmp.eraseColor(Color.WHITE)
                p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                val f = store.pageFile(currentScan(), pages.size + 1)
                Images.saveJpeg(bmp, f, 80)
                withContext(Dispatchers.Main) { pages += f }
            }
        }
    }

    fun move(from: Int, to: Int) { if (from in pages.indices && to in pages.indices) pages.add(to, pages.removeAt(from)) }

    /** A removed page while „Rückgängig“ is still offered: [file] is already renamed, [original] is its old name. */
    class Removed(val index: Int, val file: File, val original: File)
    var removed by mutableStateOf<Removed?>(null)
        private set

    /**
     * Removes a page. The photo is only set aside under another name (so no list of pages ever sees it again, also
     * not after a restart) and really deleted when the undo expires or the pages screen is left.
     */
    fun deletePage(i: Int) {
        if (i !in pages.indices) return
        expireDeletion()
        val original = pages.removeAt(i)
        val aside = File(original.parentFile, "removed_" + original.name)
        if (original.renameTo(aside)) removed = Removed(i, aside, original) else original.delete()
    }

    fun undoDeletion() {
        val r = removed ?: return
        removed = null
        if (r.file.renameTo(r.original)) pages.add(r.index.coerceAtMost(pages.size), r.original)
    }

    fun expireDeletion() { removed?.file?.delete(); removed = null }

    override fun onCleared() { expireDeletion() }

    fun read() {
        val s = currentScan()
        val list = kind == Kind.LISTE
        val files = pages.toList()
        viewModelScope.launch {
            // Quota (M4): lists per page, documents once; in the 7-day window documents are free (they may be old
            // invoices – generosity). Counted only after the scan is saved.
            val today = java.time.LocalDate.now()
            val (q, unl) = withContext(Dispatchers.IO) { quotaStore.load(today) to quotaStore.unlimited() }
            val cost = if (unl != null || (!list && q.inWindow(today))) 0 else de.chc.scanner.core.Quota.cost(list, files.size)
            if (cost > q.left) { quota = q; unlimited = unl; quotaBlocked = true; return@launch }
            note = null
            screen = Screen.Working(0, files.size)
            val texts = try {
                withContext(worker) {
                    ocr.pdf(files, store.pdfFile(s), "Scan", list) { i -> viewModelScope.launch(Dispatchers.Main) { screen = Screen.Working(i, files.size) } }
                }
            } catch (e: Exception) {
                note = "Das Lesen hat nicht geklappt. Bitte versuchen Sie es noch einmal."
                screen = Screen.Pages
                return@launch
            }
            withContext(Dispatchers.IO) {
                save(s, texts, kind)
                if (cost > 0) quotaStore.save(quotaStore.load(today).take(cost))
            }
            refreshQuota()
            refresh()
            screen = Screen.Result(s)
        }
    }

    fun open(dir: File) { scan = dir; handoverStatus = null; screen = Screen.Result(dir) }

    fun deleteScan(dir: File) { store.delete(dir); scan = null; pages.clear(); refresh(); screen = Screen.Start }

    fun back() {
        screen = when (val s = screen) {
            is Screen.Camera -> if (s.retake != null || pages.isNotEmpty()) Screen.Pages else Screen.Start
            is Screen.Fields -> Screen.Result(s.scan)
            Screen.Pages, is Screen.Result, Screen.Licenses -> Screen.Start
            else -> s
        }
        if (screen == Screen.Start) { note = null; refresh(); refreshQuota() }
    }

    fun pdfOf(dir: File) = store.pdfOf(dir)

    fun firstPage(dir: File): File? = dir.listFiles().orEmpty().filter { it.name.startsWith("page_") }.minByOrNull { it.name }

    /** „Übernehmen“: the confirmed values are kept with the scan (M3 hands them to Kontor). */
    var handoverStatus by mutableStateOf<String?>(null)
        private set
    fun take(context: android.content.Context, dir: File, h: de.chc.verbund.ScannerHandover) {
        handoverFile(dir).writeText(h.toJson())
        handoverStatus = when (val o = de.chc.scanner.core.Handover.send(context, h, pdfOf(dir), dir)) {
            de.chc.scanner.core.Handover.Outcome.SentToKontor -> "An Kontor übergeben. Bitte prüfen und speichern Sie den Entwurf dort."
            de.chc.scanner.core.Handover.Outcome.Shared -> "Gespeichert. Kontor ist nicht installiert – die Datei wurde zum Teilen angeboten."
            is de.chc.scanner.core.Handover.Outcome.Failed -> o.message
        }
    }
    fun handoverFile(dir: File) = File(dir, "handover.json")

    companion object {
        fun save(dir: File, texts: List<PageText>, kind: Kind) {
            File(dir, "text.txt").writeText(texts.joinToString("\u000C") { it.text })
            File(dir, "meta.txt").writeText("kind=${kind.name}\nconfidence=" + texts.joinToString(",") { it.confidence.toString() } + "\n")
        }

        fun load(dir: File): Pair<List<PageText>, Kind> {
            val text = File(dir, "text.txt").takeIf { it.exists() }?.readText().orEmpty().split('\u000C')
            val meta = File(dir, "meta.txt").takeIf { it.exists() }?.readLines().orEmpty()
                .mapNotNull { l -> l.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] } }.toMap()
            val conf = meta["confidence"].orEmpty().split(',').map { it.toIntOrNull() ?: 100 }
            val kind = Kind.entries.firstOrNull { it.name == meta["kind"] } ?: Kind.DOKUMENT
            return text.mapIndexed { i, t -> PageText(t, conf.getOrElse(i) { 100 }) } to kind
        }
    }
}
