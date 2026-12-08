package de.chc.kontor.verwaltung

import androidx.compose.ui.res.loadSvgPainter
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

/** File dialogs (AWT); everything else is in the screens. */
class DesktopVPlatform(private val frame: () -> Frame?) : VPlatform {
    private fun load(title: String, exts: Set<String>): File? {
        val d = FileDialog(frame(), title, FileDialog.LOAD)
        d.setFilenameFilter { _, name -> name.substringAfterLast('.', "").lowercase() in exts }
        d.isVisible = true
        return d.file?.let { File(d.directory, it) }
    }

    override fun pickStandFile() = load("Stand vom Tablet öffnen", setOf("rabk", "zip"))
    override fun pickCsvFile() = load("Kundenliste (CSV) wählen", setOf("csv", "txt"))
    override fun pickChangeFile() = load("Änderungsdatei wählen", setOf("kaen"))

    override fun saveBytes(suggestedName: String, bytes: ByteArray): File? {
        val d = FileDialog(frame(), "Speichern unter", FileDialog.SAVE)
        d.file = suggestedName
        d.isVisible = true
        return d.file?.let { File(d.directory, it) }?.also { it.writeBytes(bytes) }
    }
}

fun main() {
    val state = VState()
    application {
        val win = rememberWindowState(placement = WindowPlacement.Maximized, size = DpSize(1366.dp, 768.dp))
        var frame: Frame? = null
        val platform = DesktopVPlatform { frame }
        val icon = Thread.currentThread().contextClassLoader.getResourceAsStream("logos/kontor-icon.svg")?.use { loadSvgPainter(it, Density(1f)) }
        Window(onCloseRequest = ::exitApplication, state = win, title = "Kontor ${BuildInfo.APP} ${BuildInfo.VERSION}", icon = icon) {
            frame = window
            window.minimumSize = java.awt.Dimension(1100, 700)
            VerwaltungApp(state, platform)
        }
    }
}
