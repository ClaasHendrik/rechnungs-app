package de.chc.kontor.desktop.stand

import org.json.JSONObject
import java.io.File
import java.time.LocalDateTime

/**
 * The PC keeps the last [KEEP] Stände (technical spec §3.3): the original file, unchanged (still encrypted
 * with the backup password), plus a small sidecar with what the start screen lists. The password is never
 * stored (D-W5). This doubles as an extra copy of the tablet's backup.
 *
 * Location: %LOCALAPPDATA%\Kontor (per user, no admin rights); tests set `kontor.home`.
 */
class StandStore(val home: File = defaultHome()) {

    data class Entry(val file: File, val createdAt: LocalDateTime?, val deviceLabel: String, val invoices: Int, val customers: Int, val originalName: String, val hasDocuments: Boolean)

    val standDir: File get() = File(home, "Staende").apply { mkdirs() }
    val tmpDir: File get() = File(home, "tmp").apply { mkdirs() }

    /** Removes leftovers of a crash (decrypted temp files) – called at every start. */
    /** Small PC-only preferences (e.g. the font switch), one key=value per line in `einstellungen.txt`. */
    private val prefsFile get() = File(home, "einstellungen.txt")
    fun readPref(key: String): String? = prefsFile.takeIf { it.exists() }?.readLines()?.firstOrNull { it.startsWith("$key=") }?.substringAfter('=')
    fun writePref(key: String, value: String?) {
        val lines = prefsFile.takeIf { it.exists() }?.readLines().orEmpty().filterNot { it.startsWith("$key=") } + listOfNotNull(value?.let { "$key=$it" })
        home.mkdirs(); prefsFile.writeText(lines.joinToString("\n"))
    }

    fun cleanTmp() { tmpDir.listFiles()?.forEach { it.deleteRecursively() } }

    fun list(): List<Entry> = standDir.listFiles { f -> f.name.endsWith(".json") }.orEmpty()
        .mapNotNull { side ->
            val o = runCatching { JSONObject(side.readText()) }.getOrNull() ?: return@mapNotNull null
            val f = File(standDir, o.optString("file"))
            if (!f.exists()) return@mapNotNull null
            Entry(f, runCatching { LocalDateTime.parse(o.optString("createdAt")) }.getOrNull(), o.optString("deviceLabel"),
                o.optInt("invoices"), o.optInt("customers"), o.optString("originalName"), o.optBoolean("hasDocuments"))
        }
        .sortedByDescending { it.createdAt ?: LocalDateTime.MIN }

    /** Stores [bytes] of an opened Stand (unchanged) and drops the oldest beyond [KEEP]. Same file twice = one entry. */
    fun keep(bytes: ByteArray, stand: Stand, originalName: String): File {
        val hash = Stand.sha256(bytes).take(12)
        val stamp = (stand.createdAt?.toString() ?: "unbekannt").replace(":", "-")
        val ext = if (StandFile.isEncrypted(bytes)) "rabk" else "zip"
        val name = "Stand_${stamp}_$hash.$ext"
        val f = File(standDir, name)
        if (!f.exists()) f.writeBytes(bytes)
        File(standDir, "$name.json").writeText(JSONObject()
            .put("file", name)
            .put("createdAt", stand.createdAt?.toString() ?: "")
            .put("deviceLabel", stand.deviceLabel)
            .put("invoices", stand.manifest.invoices)
            .put("customers", stand.manifest.customers)
            .put("originalName", originalName)
            .put("hasDocuments", stand.hasDocuments)
            .toString(2))
        prune()
        return f
    }

    private fun prune() {
        list().drop(KEEP).forEach { e -> e.file.delete(); File(e.file.path + ".json").delete() }
    }

    companion object {
        const val KEEP = 5

        fun defaultHome(): File {
            System.getProperty("kontor.home")?.let { return File(it) }
            val base = System.getenv("LOCALAPPDATA")?.let(::File) ?: File(System.getProperty("user.home"), ".kontor-desktop")
            return File(base, "Kontor")
        }
    }
}
