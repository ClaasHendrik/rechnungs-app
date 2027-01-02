package de.chc.rechnung.ui.components

import android.content.Context
import android.util.Xml
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.DialogProperties
import org.xmlpull.v1.XmlPullParser
import java.io.File

/**
 * A small file of the app that can't be read (empty, cut off, garbage) is set aside before anything else opens it (773,
 * M 02.01.2027). Android reads such a preferences file as empty and overwrites it with the next write, and the same
 * happened to unfinished input. The file is kept in `files/damaged`, and the user is told once. [setAside] runs first in
 * every app's Application.onCreate.
 *
 * Covered: SharedPreferences and the unfinished input. Not covered: the DataStore settings files (they hold values an
 * invoice is calculated with, so their repair is a decision of its own) and the database.
 */
object DamagedFiles {
    private const val FOLDER = "damaged"
    private const val PENDING = "to-tell"

    fun setAside(context: Context) {
        runCatching {
            val prefs = File(context.applicationInfo.dataDir, "shared_prefs").listFiles().orEmpty()
            // After an interrupted write Android itself takes „name.xml.bak“ instead of „name.xml“: that is no damage.
            val bad = prefs.filter { it.name.endsWith(".xml.bak") && !readablePrefs(it) } +
                prefs.filter { it.name.endsWith(".xml") && !readablePrefs(File(it.path + ".bak")) && !readablePrefs(it) } +
                File(context.filesDir, "unfinished").listFiles().orEmpty().filter { !it.name.endsWith(".tmp") && !Unfinished.isReadable(it) }
            if (bad.isEmpty()) return
            val folder = folder(context).apply { mkdirs() }
            for (file in bad) {
                if (file.renameTo(File(folder, "${System.currentTimeMillis()}-${file.name}"))) File(folder, PENDING).appendText(file.name + "\n")
            }
        }
    }

    /** The names of the files set aside that the user has not been told about yet. */
    fun pending(context: Context): List<String> =
        runCatching { File(folder(context), PENDING).takeIf { it.exists() }?.readLines()?.filter { it.isNotBlank() } }.getOrNull().orEmpty()

    fun told(context: Context) { File(folder(context), PENDING).delete() }

    /** One sentence: what happened and what to check. */
    fun message(names: List<String>): String = when {
        names.any { it.startsWith("backup_config.") } ->
            "Eine Einstellungsdatei war beschädigt: Bitte prüfen Sie, ob Ihre Datensicherung noch eingerichtet ist."
        names.any { it.startsWith("verbund.") } ->
            "Eine Einstellungsdatei war beschädigt: Falls Sie die Apps Belege oder Zeiten nutzen, prüfen Sie dort bitte, ob alles vorhanden ist."
        names.any { ".xml" in it } ->
            "Eine Einstellungsdatei war beschädigt, dafür gilt wieder die Grundeinstellung: Bitte prüfen Sie Ihre Einstellungen."
        else -> "Eine zwischengespeicherte Eingabe war beschädigt: Bitte prüfen Sie, ob Ihnen ein Eintrag fehlt."
    }

    private fun folder(context: Context) = File(context.filesDir, FOLDER)

    /**
     * A preferences file Android can load: well-formed, with its outer „map“ closed. What can't be judged is left where
     * it is: a file that can't be opened right now, and Android's binary XML.
     */
    private fun readablePrefs(file: File): Boolean {
        if (!file.exists()) return false
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return true
        if (bytes.size >= 3 && String(bytes, 0, 3) == "ABX") return true
        return runCatching {
            val parser = Xml.newPullParser().apply { setInput(bytes.inputStream(), null) }
            var closed = false
            while (parser.next() != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType == XmlPullParser.END_TAG && parser.depth == 1 && parser.name == "map") closed = true
            }
            closed
        }.getOrDefault(false)
    }

    /** The sentence of [message] on top of the app, until the user has read it. */
    @Composable
    fun Notice() {
        val context = LocalContext.current
        var names by remember { mutableStateOf(pending(context)) }
        if (names.isEmpty()) return
        val close = { told(context); names = emptyList() }
        AlertDialog(
            onDismissRequest = close,
            title = { Text("Hinweis") },
            text = { Text(message(names), Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton(close) { Text("OK") } },
            properties = DialogProperties(dismissOnClickOutside = false),
        )
    }
}
