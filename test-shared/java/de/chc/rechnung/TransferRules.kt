package de.chc.rechnung

import java.io.File

/** Reads an app's `data_extraction_rules.xml` the way Android does for a move from phone to phone. Run from the app's own folder. */
class TransferRules {
    private val xml = File("src/main/res/xml/data_extraction_rules.xml").readText().replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), "")
    val manifest = File("src/main/AndroidManifest.xml").readText()
    val cloud = "<cloud-backup" in xml
    private fun rules(kind: String) = Regex("<$kind domain=\"(\\w+)\" path=\"([^\"]+)\"").findAll(xml).map { it.groupValues[1] to it.groupValues[2] }.toList()
    private val includes = rules("include")
    private val excludes = rules("exclude")

    /** [path] inside its domain: "belege/a.jpg", "zeiten.db-wal", "quota.xml". */
    fun moves(domain: String, path: String): Boolean {
        fun hit(r: Pair<String, String>) = r.first == domain && (r.second == "." || path == r.second || path.startsWith(r.second.trimEnd('/') + "/"))
        return includes.any(::hit) && excludes.none(::hit)
    }

    /** Copies what moves from [dataDir] to [to], as the new phone would get it. */
    fun copy(dataDir: File, to: File) {
        for ((domain, dir) in listOf("database" to "databases", "sharedpref" to "shared_prefs", "file" to "files")) {
            val from = File(dataDir, dir)
            from.walk().filter { it.isFile && moves(domain, it.relativeTo(from).path) }.forEach { it.copyTo(File(File(to, dir), it.relativeTo(from).path), overwrite = true) }
        }
    }

    /** Folders in filesDir and databases the app's own sources name; a new one has to be put into the rules or on the test's list of exceptions. */
    fun namedInSources(): Set<String> {
        val src = File("src/main/java").walk().filter { it.extension == "kt" }.map { it.readText() }.toList()
        return (src.flatMap { s -> Regex("filesDir, \"([a-z_]+)\"").findAll(s).map { it.groupValues[1] + "/x" } } +
            src.flatMap { s -> Regex("\"([a-z_]+\\.db)\"").findAll(s).map { it.groupValues[1] } }).toSet()
    }
}
