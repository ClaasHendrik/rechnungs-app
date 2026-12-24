package de.chc.rechnung.umstieg

import de.chc.rechnung.data.FileLimits
import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/**
 * 747 (Umstieg level B): a table read from a file the user picked – first row = column names.
 * Only what the import needs: cell values as text, no formulas, no formatting, first sheet only.
 */
data class Tabelle(val header: List<String>, val rows: List<List<String>>) {
    fun cell(row: List<String>, column: Int?): String = if (column == null) "" else row.getOrNull(column).orEmpty().trim()
}

/** Reads CSV and .xlsx without a library (Apache POI would add several MB). Pure: bytes in, table out. */
object TabellenLeser {

    class NichtLesbar(message: String) : Exception(message)

    fun read(bytes: ByteArray, fileName: String): Tabelle {
        if (bytes.size > FileLimits.DOCUMENT) throw NichtLesbar(FileLimits.tooLarge(FileLimits.DOCUMENT))
        val name = fileName.lowercase()
        val all = when {
            isOldExcel(bytes) || name.endsWith(".xls") -> throw NichtLesbar(
                "Das ist eine ältere Excel-Datei (.xls). Bitte in Excel „Speichern unter“ wählen und als " +
                    "„Excel-Arbeitsmappe (.xlsx)“ oder „CSV (Trennzeichen-getrennt)“ speichern – dann klappt es."
            )
            isZip(bytes) -> readXlsx(bytes)
            name.endsWith(".xlsx") -> throw NichtLesbar("Die Datei lässt sich nicht als Excel-Datei öffnen.")
            else -> readCsv(decode(bytes))
        }
        val nonEmpty = all.filter { r -> r.any { it.isNotBlank() } }
        if (nonEmpty.isEmpty()) throw NichtLesbar("Die Datei ist leer.")
        val header = nonEmpty.first().map { it.trim() }
        val width = maxOf(header.size, nonEmpty.drop(1).maxOfOrNull { it.size } ?: 0)
        fun pad(r: List<String>) = r + List(width - r.size) { "" }
        return Tabelle(pad(header).mapIndexed { i, h -> h.ifBlank { "Spalte ${i + 1}" } }, nonEmpty.drop(1).map(::pad))
    }

    private fun isZip(b: ByteArray) = b.size > 4 && b[0] == 0x50.toByte() && b[1] == 0x4B.toByte()
    private fun isOldExcel(b: ByteArray) = b.size > 8 && b[0] == 0xD0.toByte() && b[1] == 0xCF.toByte() && b[2] == 0x11.toByte() && b[3] == 0xE0.toByte()

    /** UTF-8 (with or without BOM) when the bytes are valid UTF-8, otherwise Windows-1252 (German Excel's CSV default). */
    fun decode(bytes: ByteArray): String {
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte())
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        return try {
            Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString()
        } catch (e: CharacterCodingException) {
            String(bytes, Charset.forName("windows-1252"))
        }
    }

    /** CSV with `;`, `,` or tab – whichever splits the first line into the most columns. Quotes ("a;b", "") handled. */
    fun readCsv(text: String): List<List<String>> {
        val firstLine = text.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty()
        val sep = listOf(';', ',', '\t').maxByOrNull { c -> columnsIn(firstLine, c) } ?: ';'
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                quoted && c == '"' && i + 1 < text.length && text[i + 1] == '"' -> { cell.append('"'); i++ }
                c == '"' && (quoted || cell.isBlank()) -> { if (!quoted) cell.setLength(0); quoted = !quoted }
                !quoted && c == sep -> { row.add(cell.toString()); cell.setLength(0) }
                !quoted && (c == '\n' || c == '\r') -> {
                    if (c == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    row.add(cell.toString()); cell.setLength(0); rows.add(row); row = mutableListOf()
                }
                else -> cell.append(c)
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) { row.add(cell.toString()); rows.add(row) }
        return rows
    }

    private fun columnsIn(line: String, sep: Char): Int {
        var quoted = false
        var n = 1
        line.forEach { c -> if (c == '"') quoted = !quoted else if (c == sep && !quoted) n++ }
        return n
    }

    // ---- xlsx: a ZIP with xl/sharedStrings.xml and xl/worksheets/sheetN.xml ----

    private const val MAX_ROWS = 200_000
    private const val MAX_COLUMNS = 16_384
    private const val TOO_BIG_TABLE = "Die Tabelle ist zu groß. Bitte teilen Sie sie in mehrere Dateien auf."

    private fun readXlsx(bytes: ByteArray): List<List<String>> {
        val files = mutableMapOf<String, ByteArray>()
        var room = FileLimits.UNPACKED
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                if (e.name.endsWith(".xml") || e.name.endsWith(".rels")) {
                    val part = FileLimits.readCapped(zip, room) ?: throw NichtLesbar(TOO_BIG_TABLE)
                    room -= part.size
                    files[e.name.removePrefix("/")] = part
                }
            }
        }
        val sheetPath = firstSheetPath(files) ?: throw NichtLesbar("In der Excel-Datei wurde keine Tabelle gefunden.")
        val shared = files["xl/sharedStrings.xml"]?.let(::sharedStrings).orEmpty()
        val doc = parse(files[sheetPath] ?: throw NichtLesbar("In der Excel-Datei wurde keine Tabelle gefunden."))
        val out = sortedMapOf<Int, MutableMap<Int, String>>()
        val rows = doc.getElementsByTagNameNS("*", "row")
        for (r in 0 until rows.length) {
            val rowEl = rows.item(r) as Element
            val rowNo = rowEl.getAttribute("r").toIntOrNull() ?: (out.lastKey()?.plus(1) ?: 1)
            val cells = rowEl.getElementsByTagNameNS("*", "c")
            var nextCol = 0
            for (k in 0 until cells.length) {
                val c = cells.item(k) as Element
                val col = c.getAttribute("r").takeIf { it.isNotEmpty() }?.let(::columnIndex) ?: nextCol
                nextCol = col + 1
                val type = c.getAttribute("t")
                val v = firstText(c, "v")
                val value = when (type) {
                    "s" -> v?.toIntOrNull()?.let { shared.getOrNull(it) }.orEmpty()
                    "inlineStr" -> allText(c, "t")
                    "b" -> if (v == "1") "WAHR" else "FALSCH"
                    else -> v.orEmpty()
                }
                if (value.isNotEmpty() && col in 0 until MAX_COLUMNS) out.getOrPut(rowNo) { mutableMapOf() }[col] = value
            }
        }
        if (out.isEmpty()) return emptyList()
        val first = out.firstKey()
        // A single cell far down would otherwise make millions of empty rows.
        if (out.lastKey().toLong() - first > MAX_ROWS) throw NichtLesbar(TOO_BIG_TABLE)
        return (first..out.lastKey()).map { n ->
            val m = out[n] ?: return@map emptyList()
            val width = (m.keys.maxOrNull() ?: -1) + 1
            List(width) { m[it].orEmpty() }
        }
    }

    /** The first sheet in workbook order (workbook.xml + its rels), falling back to sheet1.xml. */
    private fun firstSheetPath(files: Map<String, ByteArray>): String? {
        runCatching {
            val wb = parse(files.getValue("xl/workbook.xml"))
            val sheet = wb.getElementsByTagNameNS("*", "sheet").item(0) as Element
            val rid = sheet.getAttributeNS("http://schemas.openxmlformats.org/officeDocument/2006/relationships", "id")
            val rels = parse(files.getValue("xl/_rels/workbook.xml.rels")).getElementsByTagNameNS("*", "Relationship")
            for (i in 0 until rels.length) {
                val rel = rels.item(i) as Element
                if (rel.getAttribute("Id") == rid) {
                    val target = rel.getAttribute("Target").removePrefix("/")
                    val path = if (target.startsWith("xl/")) target else "xl/$target"
                    if (path in files) return path
                }
            }
        }
        if ("xl/worksheets/sheet1.xml" in files) return "xl/worksheets/sheet1.xml"
        return files.keys.filter { it.startsWith("xl/worksheets/sheet") && it.endsWith(".xml") }.sorted().firstOrNull()
    }

    private fun sharedStrings(bytes: ByteArray): List<String> {
        val items = parse(bytes).getElementsByTagNameNS("*", "si")
        return List(items.length) { allText(items.item(it) as Element, "t") }
    }

    /** "B12" → 1 */
    fun columnIndex(ref: String): Int {
        var n = 0
        for (ch in ref) { if (!ch.isLetter()) break; n = n * 26 + (ch.uppercaseChar() - 'A' + 1) }
        return n - 1
    }

    private fun firstText(e: Element, tag: String): String? = e.getElementsByTagNameNS("*", tag).item(0)?.textContent
    /** Rich text (<r><t>…</t></r>) is several <t> pieces; phonetic hints (<rPh>) are left out. */
    private fun allText(e: Element, tag: String): String {
        val ts = e.getElementsByTagNameNS("*", tag)
        val sb = StringBuilder()
        for (i in 0 until ts.length) {
            val t = ts.item(i)
            if (t.parentNode?.localName == "rPh") continue
            sb.append(t.textContent)
        }
        return sb.toString()
    }

    private fun parse(bytes: ByteArray) = if (FileLimits.hasDtd(bytes)) throw NichtLesbar("Die Datei lässt sich nicht als Excel-Datei öffnen.") else DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
        // No external entities or DTDs: the file comes from outside the app.
        runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
        runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        isExpandEntityReferences = false
    }.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
}
