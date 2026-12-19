package de.chc.scanner.core

import android.content.Context
import android.graphics.Bitmap
import com.googlecode.leptonica.android.ReadFile
import com.googlecode.tesseract.android.TessBaseAPI
import com.googlecode.tesseract.android.TessPdfRenderer
import java.io.File

/** Text of one page and Tesseract's mean word confidence (0–100). */
data class PageText(val text: String, val confidence: Int) {
    /** Handwriting gate (spike: handwriting 36–39, printed 81–92; M #28 point 3). */
    val looksHandwritten: Boolean get() = text.isNotBlank() && confidence < HANDWRITING_BELOW

    companion object { const val HANDWRITING_BELOW = 60 }
}

/**
 * Tesseract 5 on the device (vendored Tesseract4Android 4.9.0, tessdata_fast deu+eng). Not thread-safe: one call at
 * a time (callers use a single background dispatcher).
 */
class Ocr(private val context: Context) {
    private val base = File(context.filesDir, "ocr")
    private val tessdata = File(base, "tessdata")

    /** Copies the models (and pdf.ttf for the PDF text layer) from the APK once. */
    fun prepare() {
        tessdata.mkdirs()
        for (name in context.assets.list("tessdata").orEmpty()) {
            val target = File(tessdata, name)
            val size = context.assets.openFd("tessdata/$name").use { it.length }
            if (target.length() == size) continue
            context.assets.open("tessdata/$name").use { i -> target.outputStream().use { i.copyTo(it) } }
        }
    }

    private fun <T> withApi(psm: Int, block: (TessBaseAPI) -> T): T {
        prepare()
        val api = TessBaseAPI()
        check(api.init(base.path, LANGS, TessBaseAPI.OEM_LSTM_ONLY)) { "OCR konnte nicht gestartet werden" }
        api.pageSegMode = psm
        try { return block(api) } finally { api.recycle() }
    }

    fun read(page: Bitmap, list: Boolean = false): PageText = withApi(if (list) PSM_BLOCK else PSM_AUTO) { api ->
        api.setImage(page)
        PageText(api.utF8Text.orEmpty(), api.meanConfidence())
    }

    /**
     * Writes one PDF with the page images (as stored JPEGs, so the file stays small) and an invisible text layer, and
     * returns the text per page from the same pass. [out] gets the ".pdf" name; Tesseract appends the extension itself.
     */
    fun pdf(pages: List<File>, out: File, title: String, list: Boolean = false, progress: (Int) -> Unit = {}): List<PageText> =
        withApi(if (list) PSM_BLOCK else PSM_AUTO) { api ->
            out.parentFile?.mkdirs()
            val baseName = out.path.removeSuffix(".pdf")
            val renderer = TessPdfRenderer(api, baseName)
            val texts = mutableListOf<PageText>()
            try {
                check(api.beginDocument(renderer, title)) { "PDF konnte nicht begonnen werden" }
                pages.forEachIndexed { i, f ->
                    progress(i)
                    val pix = ReadFile.readFile(f)
                    try {
                        api.addPageToDocument(pix, f.path, renderer)
                        // The page's recognition result is still loaded after addPageToDocument.
                        texts += PageText(api.utF8Text.orEmpty(), api.meanConfidence())
                    } finally { pix.recycle() }
                }
                api.endDocument(renderer)
            } finally { renderer.recycle() }
            texts
        }

    companion object {
        const val LANGS = "deu+eng"
        const val PSM_AUTO = 3   // receipts, invoices
        const val PSM_BLOCK = 6  // lists (spike: 26/65 → 62/65 rows)
    }
}
