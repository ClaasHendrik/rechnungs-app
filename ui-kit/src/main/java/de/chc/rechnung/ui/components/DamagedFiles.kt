package de.chc.rechnung.ui.components

import android.content.Context
import android.util.Xml
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
 * Covered here: SharedPreferences and the unfinished input. The settings files have a second copy of their own
 * (CheckedPreferences), which reports through [keep] and [tell]. The database is not touched.
 */
object DamagedFiles {
    private const val FOLDER = "damaged"
    private const val PENDING = "to-tell"
    const val SETTINGS_RESTORED = "settings.restored"
    const val SETTINGS_LOST = "settings.lost"
    const val APP_SETTINGS_RESTORED = "app-settings.restored"
    const val APP_SETTINGS_LOST = "app-settings.lost"

    /** Counts up with everything to be told, so a notice already on screen looks again. */
    private var news by mutableIntStateOf(0)

    /** Keeps a copy of [file] in files/damaged; the file itself stays where it is. */
    fun keep(context: Context, file: File) {
        runCatching { if (file.exists()) file.copyTo(free(context, file.name)) }
    }

    /** Notes something the user is to be told, once. */
    fun tell(context: Context, what: String) {
        runCatching { File(folder(context).apply { mkdirs() }, PENDING).appendText(what + "\n") }
        news++
    }

    /** A name in files/damaged that no kept file has yet. */
    private fun free(context: Context, name: String): File {
        val folder = folder(context).apply { mkdirs() }
        val at = System.currentTimeMillis()
        return generateSequence(0) { it + 1 }.map { File(folder, if (it == 0) "$at-$name" else "$at-$it-$name") }.first { !it.exists() }
    }

    fun setAside(context: Context) {
        runCatching {
            val prefs = File(context.applicationInfo.dataDir, "shared_prefs").listFiles().orEmpty()
            // After an interrupted write Android itself takes „name.xml.bak“ instead of „name.xml“: that is no damage.
            val bad = prefs.filter { it.name.endsWith(".xml.bak") && !readablePrefs(it) } +
                prefs.filter { it.name.endsWith(".xml") && !readablePrefs(File(it.path + ".bak")) && !readablePrefs(it) } +
                File(context.filesDir, "unfinished").listFiles().orEmpty().filter { !it.name.endsWith(".tmp") && !Unfinished.isReadable(it) }
            if (bad.isEmpty()) return
            for (file in bad) if (file.renameTo(free(context, file.name))) tell(context, file.name)
        }
    }

    /** The names of the files set aside that the user has not been told about yet. */
    fun pending(context: Context): List<String> =
        runCatching { File(folder(context), PENDING).takeIf { it.exists() }?.readLines()?.filter { it.isNotBlank() } }.getOrNull().orEmpty()

    fun told(context: Context) { File(folder(context), PENDING).delete() }

    /** One sentence: what happened and what to check. */
    fun message(names: List<String>): String = when {
        SETTINGS_LOST in names ->
            "Ihre Einstellungen waren beschädigt und ließen sich nicht wiederherstellen: Bitte prüfen und speichern Sie " +
                "„Mehr → Firmendaten & Steuer“ (auch die Rechnungsnummer), bevor Sie das nächste Dokument abschließen."
        SETTINGS_RESTORED in names ->
            "Ihre Einstellungen waren beschädigt, deshalb gelten jetzt die zuletzt gesicherten: Bitte prüfen Sie kurz „Mehr → Firmendaten & Steuer“."
        APP_SETTINGS_LOST in names ->
            "Die Einstellungen dieser App waren beschädigt, deshalb gilt wieder die Grundeinstellung: Bitte prüfen Sie kurz, ob alles so aussieht wie gewohnt."
        APP_SETTINGS_RESTORED in names ->
            "Die Einstellungen dieser App waren beschädigt und wurden wiederhergestellt: Bitte prüfen Sie kurz, ob alles so aussieht wie gewohnt."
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
        var names by remember(news) { mutableStateOf(pending(context)) }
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
