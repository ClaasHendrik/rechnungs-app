/* One test per class: the app keeps database and settings store per process (forkEvery = 1 gives each class a fresh one). */
package de.chc.rechnung.pc

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.domain.backup.BackupArchive
import de.chc.rechnung.domain.backup.BackupService
import de.chc.rechnung.domain.backup.PcExport
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.File
import java.util.zip.ZipInputStream

/**
 * Build 720 "Für den PC bereitstellen": the file is a normal backup plus pc/index.json and the PDFs,
 * with matching hashes; restoring it equals restoring a normal backup (pc/ ignored); the PDF cache
 * keeps hashes stable and stays out of backups. TEST data only.
 */
@RunWith(AndroidJUnit4::class)
class PcExportTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    private fun entries(zip: ByteArray): Map<String, ByteArray> {
        val out = linkedMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(zip)).use { z -> while (true) { val e = z.nextEntry ?: break; out[e.name] = z.readBytes() } }
        return out
    }

    @Test fun pcFileIndexHashesRestoreAndCache(): Unit = runBlocking {
        val ids = PcFixtureSeed.seed(app)
        var renders = 0
        val counting = PcExport.Renderer { a, d -> renders++; PcFixtureSeed.PlaceholderRenderer.render(a, d) }

        val first = PcExport.create(app, PcFixtureSeed.PASSWORD, counting)
        assertTrue(first.file.name, first.file.name.startsWith("Kontor_fuer_PC_") && first.file.name.endsWith(".rabk"))
        assertTrue(first.missing.isEmpty())
        val zip = BackupArchive.decrypt(first.file.readBytes(), PcFixtureSeed.PASSWORD)
        val e = entries(zip)

        // Index: version, device, every finished document once, hashes match the PDF entries.
        val index = JSONObject(String(e.getValue(PcExport.ENTRY_INDEX)))
        assertEquals(1, index.getInt("pcExportVersion"))
        assertEquals("Hauptgerät", index.getString("deviceLabel"))
        assertEquals(45, index.getInt("dbVersion")) // schema 45 (a letter knows its instalments)
        val docs = index.getJSONArray("documents").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }
        val keys = docs.map { it.getString("type") + ":" + it.getLong("id") }.toSet()
        assertEquals(keys.toString(), setOf(
            "INVOICE:${ids.kuInvoice}", "INVOICE:${ids.vatInvoice}", "INVOICE:${ids.cancelled}", "STORNO:${ids.storno}",
            "OFFER:${ids.offer}", "DELIVERY_NOTE:${ids.order}", "REMINDER:${ids.reminder}"
        ), keys)
        assertFalse("imported old invoice has no entry", docs.any { it.getLong("id") == ids.imported && it.getString("type") == "INVOICE" })
        for (d in docs) {
            val pdf = e[d.getString("file")] ?: error("missing ${d.getString("file")}")
            assertEquals(d.getString("file"), PcExport.sha256(pdf), d.getString("sha256"))
            assertEquals("pc/pdf/${d.getString("type").lowercase()}-${d.getLong("id")}.pdf", d.getString("file"))
        }
        assertTrue(docs.first { it.getString("type") == "INVOICE" }.has("zugferd"))
        assertEquals(1, docs.first { it.getString("type") == "REMINDER" }.getInt("level"))
        assertEquals(7, renders)

        // Restore: the backup part reads like a normal backup; pc/ is ignored.
        val normal = BackupService.collect(app)
        val back = BackupArchive.read(zip)
        assertArrayEquals(normal.database.bytes(), back.database.bytes())
        assertEquals(normal.files.keys, back.files.keys)
        assertFalse(back.files.keys.any { it.startsWith("pc") || it.startsWith(PcExport.CACHE_DIR) })
        assertEquals(JSONObject(normal.settingsJson).toString(), JSONObject(back.settingsJson).toString())

        // Cache: a second export renders nothing and keeps every hash.
        val second = entries(BackupArchive.decrypt(PcExport.create(app, PcFixtureSeed.PASSWORD, counting).file.readBytes(), PcFixtureSeed.PASSWORD))
        assertEquals(7, renders)
        assertEquals(String(e.getValue(PcExport.ENTRY_INDEX)).substringAfter("\"documents\""), String(second.getValue(PcExport.ENTRY_INDEX)).substringAfter("\"documents\""))
        assertTrue(File(app.filesDir, PcExport.CACHE_DIR).list()!!.isNotEmpty())

        // Without a backup password: plain ZIP, same content.
        val plain = PcExport.create(app, null, counting)
        assertTrue(plain.file.name.endsWith(".zip"))
        assertTrue(PcExport.ENTRY_INDEX in entries(plain.file.readBytes()))

        // Restoring the PC file works like a normal restore and clears the cache.
        BackupService.restore(app, back)
        assertFalse(File(app.filesDir, PcExport.CACHE_DIR).exists())
    }
}
