package de.chc.kontor.desktop

import de.chc.kontor.desktop.domain.StandLogic
import de.chc.kontor.desktop.stand.Stand
import de.chc.kontor.desktop.stand.StandFile
import de.chc.rechnung.domain.TaxAdvisorExport
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.time.LocalDate
import java.util.zip.ZipInputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Real output of tablet build 720 (resources/tablet-720): the PC must read the „Für den PC bereitstellen“ file (R1)
 * and produce the same tax-advisor ZIP as the tablet from it (R2 parity) – apart from creation timestamps.
 */
class TabletFixtureTest {
    private fun res(name: String) = javaClass.getResourceAsStream("/tablet-720/$name")!!.readBytes()
    private val stand by lazy {
        Stand.open(StandFile.read(res("Kontor_fuer_PC_TEST.rabk"), "TEST-Passwort-2026"), Files.createTempDirectory("t720").toFile())
    }
    private val nov = TaxAdvisorExport.Period(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), "11/2026")

    private fun entries(b: ByteArray): Map<String, ByteArray> {
        val m = sortedMapOf<String, ByteArray>()
        ZipInputStream(b.inputStream()).use { z -> while (true) { val e = z.nextEntry ?: break; if (!e.isDirectory) m[e.name] = z.readBytes() } }
        return m
    }

    /** Creation times differ by nature: DATEV header field 6, „Erstellt …“ lines. */
    private fun normalise(name: String, b: ByteArray): String {
        if (!(name.endsWith(".csv") || name.endsWith(".txt"))) return Stand.sha256(b)
        return String(b, Charsets.ISO_8859_1).lines().joinToString("\n") { l ->
            when {
                l.startsWith("\"EXTF\"") -> l.split(';').toMutableList().also { it[5] = "TS" }.joinToString(";")
                l.contains("Erstellt") -> "ERSTELLT"
                else -> l
            }
        }
    }

    @Test fun readsTheTabletsPcFile() {
        assertNotNull(stand.pcIndex)
        assertEquals(7, stand.pcIndex!!.documents.size)
        // Every indexed PDF is found and matches its hash (build 720 writes bare file names in the index).
        stand.pcIndex!!.documents.forEach { assertNotNull(stand.document(it.type, it.id), "${it.type} ${it.id}") }
        assertEquals(1, stand.data.received.size)
    }

    @Test fun taxAdvisorZipMatchesTheTablet() {
        val out = ByteArrayOutputStream()
        TaxAdvisorExport.writeZip(StandLogic(stand, LocalDate.of(2026, 12, 6)).exportSource, nov, TaxAdvisorExport.Options(), out)
        val pc = entries(out.toByteArray()).toMutableMap(); val tablet = entries(res("Steuerberater_TEST_2026-11.zip"))
        // The fixture is from tablet 720; 722 added a "Lesefassung" PDF per XML e-invoice and one README sentence
        // (D-W13). Until the Android session regenerates the fixture, exactly that addition is allowed – nothing else.
        val since722 = " Zu reinen XML-Rechnungen liegt jeweils eine Lesefassung (…_Lesefassung.pdf) zum Ausdrucken bei – maßgeblich bleibt die Originaldatei."
        if (tablet.keys.none { it.endsWith("_Lesefassung.pdf") }) {
            val added = pc.keys.filter { it.endsWith("_Lesefassung.pdf") }
            assertEquals(1, added.size, "one XML e-invoice in the fixture → one Lesefassung")
            added.forEach { pc.remove(it) }
            pc["Liesmich.txt"] = String(pc.getValue("Liesmich.txt"), Charsets.UTF_8).also { assertTrue(since722 in it) }.replace(since722, "").toByteArray(Charsets.UTF_8)
        }
        assertEquals(tablet.keys, pc.keys)
        assertTrue(tablet.keys.any { it.startsWith("PDF/") })
        tablet.forEach { (k, v) -> assertEquals(normalise(k, v), normalise(k, pc.getValue(k)), k) }
    }
}
