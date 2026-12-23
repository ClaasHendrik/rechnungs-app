package de.chc.rechnung.round770

import de.chc.rechnung.belege.Belege
import de.chc.rechnung.domain.ExportLog
import de.chc.rechnung.domain.IssuedArchive
import de.chc.rechnung.domain.ReceivedInvoices
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 770: a move from phone to phone takes every folder with user data along. A new folder makes this test fail on purpose. */
class Round770TransferTest {
    private val rules = File("src/main/res/xml/data_extraction_rules.xml").readText()
    private val moved = Regex("domain=\"file\" path=\"([^\"/]+)/\"").findAll(rules).map { it.groupValues[1] }.toSet()

    /** Stay behind on purpose: made again on the new phone, or copies of what moves anyway. */
    private val exceptions = setOf("crash", "backups", "pc_pdf_cache", "restore_tmp")

    @Test fun everyFolderWithUserDataMoves() {
        listOf(Belege.DIR, IssuedArchive.DIR, ReceivedInvoices.DIR, ExportLog.DIR, "imported_invoices", "vordruck_backgrounds", "unfinished", "datastore")
            .forEach { assertTrue("$it is missing in the transfer rules", it in moved) }
    }

    @Test fun noFolderIsForgotten() {
        val sources = File("src/main/java").walk().filter { it.extension == "kt" }.map { it.readText() }.toList()
        val named = sources.flatMap { Regex("filesDir, \"([a-z_]+)\"").findAll(it).map { m -> m.groupValues[1] } }
        val constants = sources.filter { "filesDir" in it }.flatMap { Regex("const val [A-Z_]*DIR = \"([a-z_]+)\"").findAll(it).map { m -> m.groupValues[1] } }
        assertEquals(emptySet<String>(), (named + constants).toSet() - moved - exceptions)
    }
}
