package de.chc.rechnung

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast

/**
 * „Öffnen mit“ and „Teilen“ from another app (Drive, „Dateien“, mail). Shows nothing itself: it hands the file to Kontor's own
 * window. Until 771 Android opened a second Kontor inside the window of the other app, next to the one with the user's input.
 */
class OpenFileActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri = IncomingFiles.fileOf(intent)
        // Refused if the other app gave no right to read the file: Kontor then opens and says that it can't be read.
        if (savedInstanceState == null && runCatching { startActivity(ownWindow(this, uri, grant = true)) }.isFailure)
            runCatching { startActivity(ownWindow(this, uri, grant = false)) }
                .onFailure { Toast.makeText(this, "Die Datei konnte nicht geöffnet werden.", Toast.LENGTH_LONG).show() }
        finish()
    }

    companion object {
        /**
         * Kontor as the app symbol opens it, plus the file. It has to look like that start: a window opened with any other
         * request gets a second Kontor on top at the next tap on the symbol. The file as clip data takes the right to read it along.
         */
        internal fun ownWindow(context: Context, uri: Uri?, grant: Boolean): Intent =
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClass(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP).apply {
                    if (uri == null) return@apply
                    putExtra(IncomingFiles.EXTRA_FILE, uri)
                    if (grant) { clipData = ClipData.newRawUri(null, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                }
    }
}
