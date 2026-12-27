package de.chc.rechnung.print

import android.graphics.Canvas
import android.graphics.pdf.PdfDocument

/**
 * A new document, filled by [fill] and handed out open: whoever gets it closes it. When filling it fails, nobody gets it,
 * so it is closed here.
 */
internal inline fun newPdf(fill: (PdfDocument) -> Unit): PdfDocument {
    val document = PdfDocument()
    try {
        fill(document)
    } catch (e: Throwable) {
        document.close()
        throw e
    }
    return document
}

/** One page. It is finished also when drawing fails: Android refuses to close a document with an open page. */
internal inline fun PdfDocument.page(widthPt: Int, heightPt: Int, number: Int, draw: (Canvas) -> Unit) {
    val page = startPage(PdfDocument.PageInfo.Builder(widthPt, heightPt, number).create())
    try { draw(page.canvas) } finally { finishPage(page) }
}
