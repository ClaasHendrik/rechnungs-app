package de.chc.rechnung.domain

import android.content.Context
import java.io.File
import java.security.MessageDigest
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Export log (0.9.2, Claas: "emergency or even forensic tool", deliberately hidden three levels
 * deep in Optionen). Records every file the app hands out (PDF, e-invoice, XML, ZIP, backup, vCard …)
 * and every received e-invoice added or deleted, append-only, in `filesDir/protokoll/`.
 *
 * Each line carries a SHA-256 of the file content (if any) and a **chain hash** over the previous
 * line, so later editing or deleting lines is detectable ([verify]). This is tamper-*evident*, not
 * tamper-proof: someone with root access could rewrite the whole file. Not a GoBD "Verfahrensdoku"
 * on its own, but a solid source for one.
 *
 * Included in backups, never overwritten by a restore (restore appends a line instead).
 */
object ExportLog {
    const val DIR = "protokoll"
    const val FILE = "export-protokoll.txt"
    private const val SEP = " | "
    private val ts = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    private val lock = Any()

    data class Entry(val time: String, val action: String, val detail: String, val fileHash: String, val chain: String)

    fun file(context: Context): File = File(File(context.filesDir, DIR).apply { mkdirs() }, FILE)

    fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    /** Appends one line. Never throws — logging must not break an export. */
    fun record(context: Context, action: String, detail: String, content: ByteArray? = null, now: LocalDateTime = LocalDateTime.now()) =
        write(context, action, detail, now) { content?.let { sha256(it) } }

    /** Large files (backups) are read in small pieces. */
    fun record(context: Context, action: String, detail: String, file: File?) =
        write(context, action, detail, LocalDateTime.now()) { file?.takeIf { it.exists() }?.let { f -> de.chc.rechnung.domain.backup.sha256Of(f) } }

    private fun write(context: Context, action: String, detail: String, now: LocalDateTime, hash: () -> String?) {
        runCatching {
            synchronized(lock) {
                val f = file(context)
                val prev = f.takeIf { it.exists() }?.useLines { lines -> lines.lastOrNull { it.isNotBlank() } }?.let { parse(it)?.chain } ?: "0"
                val clean = { s: String -> s.replace("\n", " ").replace("\r", " ").replace(SEP, " / ") }
                val body = listOf(now.format(ts), clean(action), clean(detail), hash() ?: "-").joinToString(SEP)
                val chain = sha256((prev + SEP + body).toByteArray(Charsets.UTF_8)).take(16)
                f.appendText(body + SEP + chain + "\n", Charsets.UTF_8)
                // 727 (review H5): the newest chain value is kept a second time, outside the log file, so cutting
                // off the last lines is noticed ([missingTail]).
                context.getSharedPreferences(HEAD_PREFS, Context.MODE_PRIVATE).edit().putString(HEAD_KEY, chain).apply()
            }
        }
    }

    fun parse(line: String): Entry? {
        val p = line.split(SEP)
        return if (p.size == 5) Entry(p[0], p[1], p[2], p[3], p[4]) else null
    }

    fun entries(context: Context): List<Entry> =
        file(context).takeIf { it.exists() }?.readLines(Charsets.UTF_8)?.filter { it.isNotBlank() }?.mapNotNull { parse(it) }.orEmpty()

    private const val HEAD_PREFS = "export_log"
    private const val HEAD_KEY = "head"

    /**
     * 727 (review H5): true when the newest entry this app wrote is no longer in the file – the end of the log was cut
     * off (or the file replaced). False when nothing was recorded on this installation yet.
     */
    fun missingTail(context: Context): Boolean {
        val head = context.getSharedPreferences(HEAD_PREFS, Context.MODE_PRIVATE).getString(HEAD_KEY, null) ?: return false
        return entries(context).lastOrNull()?.chain != head
    }

    /** Null when the chain is intact, otherwise the 1-based number of the first line that does not fit. */
    fun verify(context: Context): Int? {
        val lines = file(context).takeIf { it.exists() }?.readLines(Charsets.UTF_8)?.filter { it.isNotBlank() } ?: return null
        var prev = "0"
        lines.forEachIndexed { i, line ->
            val e = parse(line) ?: return i + 1
            val body = listOf(e.time, e.action, e.detail, e.fileHash).joinToString(SEP)
            if (sha256((prev + SEP + body).toByteArray(Charsets.UTF_8)).take(16) != e.chain) return i + 1
            prev = e.chain
        }
        return null
    }
}
