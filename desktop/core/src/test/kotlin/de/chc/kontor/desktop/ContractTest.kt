package de.chc.kontor.desktop

import de.chc.kontor.desktop.data.RowMapper
import de.chc.kontor.desktop.data.StandData
import de.chc.kontor.desktop.stand.StandVersions
import java.io.File
import java.time.LocalDate
import kotlin.reflect.full.primaryConstructor
import kotlin.reflect.jvm.javaType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Early warning when the main session moves a contract the desktop depends on (handover §5).
 */
class ContractTest {

    /** Every column the desktop reads exists in the Room schema with a matching affinity. */
    @Test fun entityColumnsMatchRoomSchema() {
        val problems = mutableListOf<String>()
        for (v in StandVersions.MIN_DB_VERSION..StandVersions.MAX_DB_VERSION) {
            val entities = TestStand.schemaJson(v).getJSONObject("database").getJSONArray("entities")
            val tables = (0 until entities.length()).map { entities.getJSONObject(it) }.associateBy { it.getString("tableName") }
            for (type in StandData.ENTITY_CLASSES) {
                val table = tables[RowMapper.tableOf(type)]
                if (table == null) { if (v == StandVersions.MAX_DB_VERSION) problems += "v$v: table ${RowMapper.tableOf(type)} missing"; continue }
                val fields = table.getJSONArray("fields").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.associateBy { it.getString("columnName") }
                for (p in type.primaryConstructor!!.parameters) {
                    val col = RowMapper.columnOf(p)
                    val f = fields[col]
                    if (f == null) {
                        // Older schemas may lack newer columns; the property default is used then.
                        if (!p.isOptional || v == StandVersions.MAX_DB_VERSION) problems += "v$v: ${table.getString("tableName")}.$col missing"
                        continue
                    }
                    val expected = when (p.type.javaType) {
                        String::class.java -> "TEXT"
                        java.lang.Double::class.java, Double::class.javaPrimitiveType, java.lang.Float::class.java, Float::class.javaPrimitiveType -> "REAL"
                        LocalDate::class.java -> "INTEGER"
                        else -> if ((p.type.javaType as Class<*>).isEnum) "TEXT" else "INTEGER"
                    }
                    if (f.getString("affinity") != expected) problems += "v$v: ${table.getString("tableName")}.$col is ${f.getString("affinity")}, desktop reads $expected"
                }
            }
        }
        if (problems.isNotEmpty()) fail(problems.joinToString("\n"))
    }

    /** The newest Room schema in the repo is one the desktop knows – otherwise raise MAX_DB_VERSION deliberately. */
    @Test fun newestSchemaIsKnown() {
        val newest = File(TestStand.repoRoot, "app/schemas/de.chc.rechnung.data.AppDatabase").listFiles()!!
            .mapNotNull { it.nameWithoutExtension.toIntOrNull() }.max()
        assertEquals(StandVersions.MAX_DB_VERSION, newest,
            "The tablet is at schema $newest. Check docs/decisions-log.md, adapt the desktop, then raise StandVersions.MAX_DB_VERSION.")
    }

    /** The CSV part of the TaxAdvisorExport port is the tablet's code verbatim (D-W2). */
    @Test fun taxAdvisorExportPortHasNotDrifted() {
        val original = File(TestStand.repoRoot, "app/src/main/java/de/chc/rechnung/domain/TaxAdvisorExport.kt").readText()
        val port = File(TestStand.repoRoot, "desktop/core/src/main/kotlin/de/chc/rechnung/domain/TaxAdvisorExport.kt").readText()
        val from = original.indexOf("object TaxAdvisorExport {")
        val to = original.indexOf("    // ------------------------------------------------------------ build")
        assertTrue(from >= 0 && to > from, "Section markers in the original TaxAdvisorExport.kt changed – update the port.")
        val section = original.substring(from, to).replace("settings: BusinessSettings", "settings: DesktopSettings")
        assertTrue(port.contains(section), "app/…/TaxAdvisorExport.kt changed – copy the section again into the desktop port.")
    }

    @Test fun eInvoiceReaderPortHasNotDrifted() {
        val root = TestStand.repoRoot
        val app = File(root, "app/src/main/java/de/chc/rechnung/einvoice/EInvoiceReader.kt").readText()
        val port = File(root, "desktop/core/src/main/kotlin/de/chc/rechnung/einvoice/EInvoiceReader.kt").readText()
        fun norm(s: String) = s.lines().filterNot { it.isBlank() || it.startsWith("//") || it.contains("pdfbox") || it.contains("PDDocument.load") || it.contains("Loader.loadPDF") }
            .joinToString("\n").trim()
        assertEquals(norm(app), norm(port), "EInvoiceReader.kt changed on the tablet – re-run the port (see header of the desktop copy)")
    }

    /** D-W13: the PC's "Lesefassung" must say what the tablet's says – every text literal of the tablet renderer is in the port. */
    @Test fun receivedPrintViewTextsHaveNotDrifted() {
        val root = TestStand.repoRoot
        val app = File(root, "app/src/main/java/de/chc/rechnung/print/ReceivedInvoicePdfRenderer.kt").readText()
        val port = File(root, "desktop/core/src/main/kotlin/de/chc/kontor/desktop/documents/ReceivedPrintView.kt").readText()
        val literals = Regex("\"([^\"\\\\]|\\\\.)*\"").findAll(app).map { it.value }.filter { it.length > 3 }.toSet()
        val missing = literals.filterNot { port.contains(it) }
        assertTrue(missing.isEmpty(), "ReceivedInvoicePdfRenderer.kt changed on the tablet – update ReceivedPrintView: $missing")
    }
}
