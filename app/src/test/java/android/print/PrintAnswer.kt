package android.print

/** What a print adapter answers; the system's class can only be extended from its own package. */
class PrintAnswer : PrintDocumentAdapter.WriteResultCallback() {
    var failed: CharSequence? = null
    var finished = false
    override fun onWriteFailed(error: CharSequence?) { failed = error }
    override fun onWriteFinished(pages: Array<out PageRange>?) { finished = true }
}
