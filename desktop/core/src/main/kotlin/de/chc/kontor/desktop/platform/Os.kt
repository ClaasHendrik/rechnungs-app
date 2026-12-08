package de.chc.kontor.desktop.platform

import java.awt.Desktop
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * The few things that differ per operating system (D-W9, Linux build): data folder, opening a folder, e-mail
 * hand-off. Everything else (UI, PDFs, printing via the Java print service) is the same code on Windows and Linux.
 */
object Os {
    enum class Kind { WINDOWS, LINUX, MAC }

    val kind: Kind = System.getProperty("os.name").lowercase().let {
        when {
            it.contains("win") -> Kind.WINDOWS
            it.contains("mac") -> Kind.MAC
            else -> Kind.LINUX
        }
    }

    /** For user-facing text: „für Windows“ / „für Linux“. */
    val displayName: String get() = when (kind) { Kind.WINDOWS -> "Windows"; Kind.LINUX -> "Linux"; Kind.MAC -> "macOS" }

    /** Per-user data folder, no admin rights: %LOCALAPPDATA%\Kontor, $XDG_DATA_HOME/Kontor (~/.local/share/Kontor). */
    fun dataHome(env: (String) -> String? = System::getenv, userHome: String = System.getProperty("user.home"), k: Kind = kind): File =
        when (k) {
            Kind.WINDOWS -> File(env("LOCALAPPDATA")?.let(::File) ?: File(userHome, "AppData/Local"), "Kontor")
            Kind.MAC -> File(userHome, "Library/Application Support/Kontor")
            Kind.LINUX -> File(env("XDG_DATA_HOME")?.takeIf { it.isNotBlank() }?.let(::File) ?: File(userHome, ".local/share"), "Kontor")
        }

    /** First executable named [name] on PATH, or null. */
    fun which(name: String, path: String? = System.getenv("PATH")): File? =
        path.orEmpty().split(File.pathSeparator).filter { it.isNotBlank() }.map { File(it, name) }.firstOrNull { it.isFile && it.canExecute() }

    /** Shows [folder] in the file manager (Explorer, Dolphin, Nautilus …). Never throws. */
    fun openFolder(folder: File) {
        runCatching {
            if (kind == Kind.LINUX && which("xdg-open") != null) start(listOf("xdg-open", folder.absolutePath))
            else if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(folder)
        }
    }

    /** Starts a program detached (its output is discarded). */
    fun start(cmd: List<String>): Process =
        ProcessBuilder(cmd).redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start()

    /** Runs a short-lived helper (xdg-email) and reports whether it succeeded within [seconds]. */
    fun run(cmd: List<String>, seconds: Long = 15): Boolean {
        val p = start(cmd)
        return p.waitFor(seconds, TimeUnit.SECONDS) && p.exitValue() == 0
    }

    // ------------------------------------------------------------ e-mail on Linux (Claas 08.12.: Thunderbird first)

    /**
     * Thunderbird's `-compose` argument: `to='…',subject='…',attachment='file:///a.pdf,file:///b.pdf'`.
     * Values are single-quoted, so single quotes and commas in them are replaced; file names become file URIs.
     */
    fun thunderbirdCompose(to: String, subject: String, files: List<File>): String {
        fun clean(s: String) = s.replace('\'', '’').replace(",", " ").replace("\n", " ").trim()
        val parts = mutableListOf<String>()
        if (to.isNotBlank()) parts += "to='${clean(to)}'"
        if (subject.isNotBlank()) parts += "subject='${clean(subject)}'"
        parts += "attachment='" + files.joinToString(",") { it.absoluteFile.toPath().toUri().toASCIIString() } + "'"
        return parts.joinToString(",")
    }

    /** The desktop's default mail program via xdg-email (attachments work with KMail, Evolution, Thunderbird …). */
    fun xdgEmail(to: String, subject: String, files: List<File>): List<String> =
        listOf("xdg-email") + (if (subject.isNotBlank()) listOf("--subject", subject) else emptyList()) +
            files.flatMap { listOf("--attach", it.absolutePath) } + (if (to.isNotBlank()) listOf(to) else emptyList())

    /**
     * Linux: Thunderbird (or Betterbird) if installed, else the default mail program. True when a mail window was
     * asked to open. Thunderbird keeps running as the mail program, so it is started detached, not awaited.
     */
    fun mailLinux(to: String, subject: String, files: List<File>, path: String? = System.getenv("PATH")): Boolean {
        val tb = listOf("thunderbird", "betterbird").firstNotNullOfOrNull { which(it, path) }
        if (tb != null && runCatching { start(listOf(tb.absolutePath, "-compose", thunderbirdCompose(to, subject, files))) }.isSuccess) return true
        val xdg = which("xdg-email", path)
        if (xdg != null) return runCatching { run(listOf(xdg.absolutePath) + xdgEmail(to, subject, files).drop(1)) }.getOrDefault(false)
        return false
    }
}
