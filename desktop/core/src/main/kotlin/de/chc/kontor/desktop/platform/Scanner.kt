package de.chc.kontor.desktop.platform

import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Direct scanning (Level B, receipt way 4). Linux: SANE's `scanimage` (package `sane` / `sane-utils`).
 * Windows (WIA) comes with the Windows port of Level B – until then [available] is false there.
 */
object Scanner {
    sealed interface Result {
        class Ok(val bytes: ByteArray, val fileName: String) : Result
        class Failed(val message: String) : Result
    }

    fun tool(): File? = if (Os.kind == Os.Kind.LINUX) Os.which("scanimage") else null

    val available: Boolean get() = tool() != null

    /** Why scanning is not offered – shown instead of the button's action. */
    fun unavailableText(): String = when (Os.kind) {
        Os.Kind.LINUX -> "Zum Scannen braucht Kontor das Programm „scanimage“ (Paket „sane“ bzw. „sane-utils“). " +
            "Unter Manjaro: Paket „sane“ installieren, Scanner anschließen, dann Kontor neu starten."
        else -> "Direktes Scannen kommt für Windows mit einer der nächsten Versionen. Bis dahin: mit dem Scanprogramm " +
            "speichern und die Datei hierher ziehen oder „Datei wählen…“."
    }

    /** Scans one page as PNG (blocking, up to 2 minutes). Run off the UI thread. */
    fun scan(tmpDir: File, stamp: String): Result {
        val exe = tool() ?: return Result.Failed(unavailableText())
        val out = File(tmpDir.apply { mkdirs() }, "scan-$stamp.png")
        val err = File(tmpDir, "scan-$stamp.err")
        return try {
            val p = ProcessBuilder(exe.absolutePath, "--format=png", "--mode", "Color", "--resolution", "200")
                .redirectOutput(out).redirectError(err).start()
            if (!p.waitFor(120, TimeUnit.SECONDS)) { p.destroyForcibly(); return Result.Failed("Der Scanner hat nicht innerhalb von 2 Minuten geantwortet.") }
            val bytes = out.takeIf { it.exists() }?.readBytes() ?: ByteArray(0)
            if (p.exitValue() != 0 || bytes.size < 100) {
                val why = err.takeIf { it.exists() }?.readText()?.lines()?.lastOrNull { it.isNotBlank() }.orEmpty()
                Result.Failed("Scannen hat nicht geklappt" + (if (why.isNotBlank()) ": $why" else ".") +
                    " Ist der Scanner eingeschaltet und angeschlossen? (Test im Terminal: scanimage -L)")
            } else Result.Ok(bytes, "Scan_$stamp.png")
        } catch (e: Exception) {
            Result.Failed("Scannen hat nicht geklappt: ${e.message}")
        } finally {
            out.delete(); err.delete()
        }
    }
}
