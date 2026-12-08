package de.chc.kontor.desktop.domain

import java.io.File
import java.security.MessageDigest
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * The PC's own export log (Level A, A9; Claas 06.12.: PC log now, merged with the tablet's in Level B).
 * Line format and chain hash are identical to the tablet's `ExportLog` (0.9.2) so the two can be merged later:
 * `time | action | detail | sha256-or-dash | chain16`. Append-only, tamper-evident (not tamper-proof).
 * Location: `%LOCALAPPDATA%\Kontor\protokoll\export-protokoll.txt`.
 */
class PcExportLog(home: File) {
    private val file = File(File(home, "protokoll").apply { mkdirs() }, "export-protokoll.txt")
    private val ts = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    /** Level B: called with every line written, so the PC's lines can travel to the tablet in the change file. */
    @Volatile var listener: ((String) -> Unit)? = null

    data class Entry(val time: String, val action: String, val detail: String, val fileHash: String, val chain: String)

    /** Never throws – logging must not break an export. */
    fun record(action: String, detail: String, content: ByteArray? = null, now: LocalDateTime = LocalDateTime.now()) {
        runCatching {
            synchronized(LOCK) {
                val prev = file.takeIf { it.exists() }?.useLines { l -> l.lastOrNull { it.isNotBlank() } }?.let { parse(it)?.chain } ?: "0"
                val clean = { s: String -> s.replace("\n", " ").replace("\r", " ").replace(SEP, " / ") }
                val body = listOf(now.format(ts), clean(action), clean(detail), content?.let { sha256(it) } ?: "-").joinToString(SEP)
                val line = body + SEP + sha256((prev + SEP + body).toByteArray(Charsets.UTF_8)).take(16)
                file.appendText(line + "\n", Charsets.UTF_8)
                line
            }
        }.getOrNull()?.let { line -> runCatching { listener?.invoke(line) } }
    }

    fun entries(): List<Entry> =
        file.takeIf { it.exists() }?.readLines(Charsets.UTF_8)?.filter { it.isNotBlank() }?.mapNotNull { parse(it) }.orEmpty()

    /** Null when the chain is intact, otherwise the 1-based number of the first line that does not fit. */
    fun verify(): Int? {
        val lines = file.takeIf { it.exists() }?.readLines(Charsets.UTF_8)?.filter { it.isNotBlank() } ?: return null
        var prev = "0"
        lines.forEachIndexed { i, line ->
            val e = parse(line) ?: return i + 1
            val body = listOf(e.time, e.action, e.detail, e.fileHash).joinToString(SEP)
            if (sha256((prev + SEP + body).toByteArray(Charsets.UTF_8)).take(16) != e.chain) return i + 1
            prev = e.chain
        }
        return null
    }

    companion object {
        private const val SEP = " | "
        private val LOCK = Any()
        fun sha256(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
        fun parse(line: String): Entry? = line.split(SEP).let { p -> if (p.size == 5) Entry(p[0], p[1], p[2], p[3], p[4]) else null }
    }
}
