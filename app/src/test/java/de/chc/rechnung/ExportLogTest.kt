package de.chc.rechnung

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.domain.ExportLog
import de.chc.rechnung.domain.ReceivedInvoices
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime

/** 0.9.2 export log: append-only lines with file hash and a chain hash that reveals later edits. */
@RunWith(AndroidJUnit4::class)
class ExportLogTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun recordVerifyAndDetectTampering(): Unit = runBlocking {
        val t = LocalDateTime.of(2026, 12, 2, 10, 0)
        ExportLog.record(app, "PDF zum Teilen/Senden", "Rechnung_2026-001.pdf", "pdf".toByteArray(), t)
        ExportLog.record(app, "Steuerberater | Export", "Zeitraum\nNovember", null, t.plusMinutes(1))
        ReceivedInvoices.add(app, javaClass.classLoader!!.getResourceAsStream("einvoice/ubl-xrechnung-sample.xml")!!.readBytes(), "re.xml")
        val e = ExportLog.entries(app)
        assertEquals(3, e.size)
        assertEquals(ExportLog.sha256("pdf".toByteArray()), e[0].fileHash)
        assertEquals("Steuerberater / Export", e[1].action)   // separator and line breaks cannot break the format
        assertEquals("Zeitraum November", e[1].detail)
        assertEquals("-", e[1].fileHash)
        assertTrue(e[2].action == "E-Rechnung empfangen" && e[2].detail.contains("TEST-RE-4711"))
        assertNull(ExportLog.verify(app))
        // Change one detail afterwards: the chain no longer fits from that line on.
        val f = ExportLog.file(app)
        f.writeText(f.readText().replace("Rechnung_2026-001.pdf", "Rechnung_2026-002.pdf"))
        assertEquals(1, ExportLog.verify(app))
        // Deleting a line in the middle is detected too.
        ExportLog.file(app).delete()
        ExportLog.record(app, "A", "1"); ExportLog.record(app, "B", "2"); ExportLog.record(app, "C", "3")
        val lines = f.readLines().filter { it.isNotBlank() }
        f.writeText(lines[0] + "\n" + lines[2] + "\n")
        assertEquals(2, ExportLog.verify(app))
    }
}
