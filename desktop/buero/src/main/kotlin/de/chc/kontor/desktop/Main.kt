package de.chc.kontor.desktop

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.loadSvgPainter
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import de.chc.kontor.desktop.documents.Documents
import de.chc.kontor.desktop.platform.Os
import de.chc.kontor.desktop.ui.AppState
import de.chc.kontor.desktop.ui.DocAction
import de.chc.kontor.desktop.ui.KontorApp
import de.chc.kontor.desktop.ui.Platform
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

/** Desktop-side actions: file dialogs, print, mail (technical spec §5); OS differences live in core `Os`. */
class DesktopPlatform(private val state: AppState, private val frame: () -> Frame?) : Platform {

    override fun pickStandFile(): File? {
        val d = FileDialog(frame(), "Stand vom Tablet öffnen", FileDialog.LOAD)
        d.setFilenameFilter { _, name -> name.lowercase().let { it.endsWith(".rabk") || it.endsWith(".zip") } }
        d.isVisible = true
        return d.file?.let { File(d.directory, it) }
    }

    private fun load(title: String, multiple: Boolean, exts: Set<String>): List<File> {
        val d = FileDialog(frame(), title, FileDialog.LOAD)
        d.isMultipleMode = multiple
        d.setFilenameFilter { _, name -> name.substringAfterLast('.', "").lowercase() in exts }
        d.isVisible = true
        return d.files.orEmpty().toList()
    }

    override fun pickReceiptFiles(multiple: Boolean): List<File> = load("Beleg wählen (Foto oder PDF)", multiple, setOf("jpg", "jpeg", "png", "pdf"))

    override fun pickChangeFile(): File? = load("Änderungsdatei wählen", false, setOf("kaen")).firstOrNull()

    override fun pickFolder(title: String): File? {
        val c = javax.swing.JFileChooser().apply { dialogTitle = title; fileSelectionMode = javax.swing.JFileChooser.DIRECTORIES_ONLY }
        return if (c.showOpenDialog(frame()) == javax.swing.JFileChooser.APPROVE_OPTION) c.selectedFile else null
    }

    override fun saveBytes(suggestedName: String, bytes: ByteArray): File? = saveDialog(suggestedName)?.also { it.writeBytes(bytes) }

    private fun saveDialog(suggested: String): File? {
        val d = FileDialog(frame(), "Speichern unter", FileDialog.SAVE)
        d.file = suggested
        d.isVisible = true
        return d.file?.let { File(d.directory, it) }
    }

    override fun runDocAction(action: DocAction) {
        val log = state.exportLog
        try {
            when (action) {
                is DocAction.Print -> if (Documents.print(action.docs))
                    action.docs.forEach { log.record("Gedruckt (PC)", it.fileName + if (it.isFinalInvoice) " – Vermerk Kopie" else "", it.bytes) }
                is DocAction.Mail -> {
                    val r = Documents.mail(action.docs, state.store)
                    action.docs.forEach { log.record(if (r is Documents.MailResult.Opened) "Per E-Mail übergeben (PC)" else "Für E-Mail abgelegt (PC)", it.fileName + (it.mailTo.takeIf { m -> m.isNotBlank() }?.let { m -> " an $m" } ?: ""), it.bytes) }
                    if (r is Documents.MailResult.Saved) state.message =
                        "Es wurde kein E-Mail-Programm gefunden, das Anhänge übernehmen kann. Die Datei liegt im geöffneten Ordner – " +
                            "ziehen Sie sie in Ihre E-Mail.\n\n" + mailTip() + "\n\n${r.folder.absolutePath}"
                }
                is DocAction.SaveAs -> saveDialog(action.doc.fileName)?.let {
                    Documents.saveTo(it, action.doc)
                    log.record(if (action.csv) "Liste gespeichert (PC)" else "Datei gespeichert (PC)", action.doc.fileName + " → " + it.absolutePath, action.doc.bytes)
                    state.message = "Gespeichert: ${it.absolutePath}"
                }
                is DocAction.SaveExport -> saveDialog(action.suggestedName)?.let { f ->
                    val bytes = java.io.ByteArrayOutputStream().also { action.write(it) }.toByteArray()
                    f.writeBytes(bytes)
                    log.record("Steuerberater-Export (PC)", f.name + " → " + f.absolutePath, bytes)
                    action.onSaved()
                    state.message = "Export gespeichert: ${f.absolutePath}"
                }
            }
        } catch (e: Exception) {
            state.message = "Das hat nicht geklappt: ${e.message}"
        }
    }
}

/** OS-specific hint when no mail program took the attachment. */
private fun mailTip(): String = when (Os.kind) {
    Os.Kind.LINUX -> "Tipp: Ist Thunderbird installiert, öffnet Kontor die E-Mail dort direkt. Sonst wird das " +
        "Standard-E-Mail-Programm aus den Systemeinstellungen verwendet."
    else -> "Tipp für Thunderbird: In Thunderbird unter Einstellungen → Allgemein „Als Standard festlegen“ wählen, " +
        "dann öffnet Kontor die E-Mail direkt."
}

fun main() {
    val state = AppState()
    runCatching { state.store.cleanTmp() }
    runCatching { Documents.cleanOutbox(state.store) }
    application {
        val win = rememberWindowState(placement = WindowPlacement.Maximized, size = DpSize(1366.dp, 768.dp))
        var frame: Frame? = null
        val platform = DesktopPlatform(state) { frame }
        val icon = Thread.currentThread().contextClassLoader.getResourceAsStream("logos/kontor-icon.svg")
            ?.use { loadSvgPainter(it, Density(1f)) }
        Window(
            onCloseRequest = ::exitApplication, state = win, title = "Kontor ${BuildInfo.APP} ${BuildInfo.VERSION}", icon = icon,
            onPreviewKeyEvent = { e ->
                if (e.type != KeyEventType.KeyDown) false
                else if (!e.isCtrlPressed) when (e.key) {
                    Key.DirectionDown -> state.moveSelection(1)
                    Key.DirectionUp -> state.moveSelection(-1)
                    else -> false
                }
                else when (e.key) {
                    Key.O -> { platform.pickStandFile()?.let(state::pick); true }
                    Key.F -> { state.searchRequest++; true }
                    Key.P -> { if (state.currentDocs.isNotEmpty()) platform.runDocAction(DocAction.Print(state.currentDocs)); true }
                    else -> false
                }
            },
        ) {
            frame = window
            window.minimumSize = java.awt.Dimension(1100, 700)
            KontorApp(state, platform)
        }
    }
}
