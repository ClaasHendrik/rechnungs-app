package de.chc.kontor.desktop

import de.chc.kontor.desktop.stand.Stand
import de.chc.kontor.desktop.stand.StandException
import de.chc.kontor.desktop.stand.StandVersions
import de.chc.kontor.desktop.stand.StandFile
import de.chc.kontor.desktop.stand.StandStore
import de.chc.rechnung.data.InvoiceStatus
import de.chc.rechnung.data.PaymentTerms
import de.chc.rechnung.domain.backup.BackupArchive
import java.nio.file.Files
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StandFileTest {
    private val tmp = Files.createTempDirectory("kontor-test").toFile()

    private fun open(bytes: ByteArray, pw: String? = TestStand.PASSWORD) = Stand.open(StandFile.read(bytes, pw), tmp)

    @Test fun opensEncryptedStandAndMapsEverything() {
        val s = open(encrypted)
        assertEquals(3, s.data.customers.size)
        assertEquals(6, s.data.invoices.size)
        val inv1 = s.data.invoiceById.getValue(1)
        assertEquals("2026-001", inv1.invoiceNumber)
        assertEquals(LocalDate.of(2026, 11, 3), inv1.invoiceDate)
        assertEquals(InvoiceStatus.FINALIZED, inv1.status)
        assertEquals(PaymentTerms.DAYS, inv1.paymentTerms)
        assertTrue(s.data.customerById.getValue(3).isDraft)
        assertEquals(1, s.data.expenses.count { it.fileName != null })
        assertEquals("TEST Holzhandel Muster", s.settings.businessName)
        assertEquals("1001", s.settings.datev.beraterNr)
        assertEquals("Stand vom 05.12.2026, 18:40 – vom Tablet „Hauptgerät“", s.bandText())
        // Temp database is gone once the Stand is open.
        assertTrue(tmp.listFiles().orEmpty().isEmpty())
    }

    @Test fun pcDocumentsAreVerifiedByHash() {
        val s = open(encrypted)
        assertTrue(s.hasDocuments)
        assertNotNull(s.document("INVOICE", 1))
        assertNull(s.document("INVOICE", 3)) // draft: never a PDF
    }

    @Test fun absoluteTabletPathMapsIntoFiles() {
        val s = open(encrypted)
        assertNotNull(s.file(s.data.invoiceById.getValue(6).attachmentPath!!))
        assertNotNull(s.file("belege/beleg_1.jpg"))
    }

    @Test fun wrongPasswordIsRejectedClearly() {
        val e = assertFailsWith<StandException> { open(encrypted, "falsch") }
        assertEquals(StandException.Kind.WRONG_PASSWORD, e.kind)
        assertEquals("Passwort falsch oder Datei beschädigt.", e.message)
    }

    @Test fun damagedFileFailsLikeWrongPassword() {
        val broken = encrypted.copyOf().also { it[it.size - 20] = (it[it.size - 20] + 1).toByte() }
        assertEquals(StandException.Kind.WRONG_PASSWORD, assertFailsWith<StandException> { open(broken) }.kind)
    }

    @Test fun newerSchemaOrFormatIsRefused() {
        val e = assertFailsWith<StandException> { open(TestStand.standFile(encrypted = false, dbVersion = StandVersions.MAX_DB_VERSION + 1)) }
        assertEquals(StandException.Kind.TOO_NEW, e.kind)
        assertTrue(e.message!!.contains("Bitte aktualisieren Sie Kontor auf diesem Computer"))
        assertEquals(StandException.Kind.TOO_NEW, assertFailsWith<StandException> { open(TestStand.standFile(encrypted = false, formatVersion = 3)) }.kind)
    }

    /** Tablet 721–723 (schema 25 change stamps, 26 postalConfirmed, 27 catalogGroup) – new columns are not read yet. */
    @Test fun schema25To27Open() {
        for (v in 25..27) assertEquals(6, open(TestStand.standFile(encrypted = false, dbVersion = v)).data.invoices.size, "schema $v")
    }

    @Test fun olderSchemaThan22IsRefused() {
        assertEquals(StandException.Kind.TOO_OLD, assertFailsWith<StandException> { open(TestStand.standFile(encrypted = false, dbVersion = 21)) }.kind)
    }

    @Test fun schema22And23StillOpen() {
        for (v in listOf(22, 23)) {
            val s = open(TestStand.standFile(encrypted = false, dbVersion = v))
            assertEquals(6, s.data.invoices.size, "schema $v")
            if (v == 22) assertFalse(s.data.customerById.getValue(3).isDraft) // column added in 23: default
        }
    }

    @Test fun unencryptedZipOpensWithoutPassword() {
        val s = open(TestStand.standFile(encrypted = false), null)
        assertEquals(3, s.data.customers.size)
    }

    @Test fun notABackupIsRejected() {
        assertFailsWith<StandException> { open("hallo".toByteArray(), null) }
    }

    @Test fun absurdIterationCountIsRejected() {
        val bytes = encrypted.copyOf()
        // iterations sit right after the 8-byte magic
        bytes[8] = 0x7f
        assertFailsWith<StandException> { open(bytes) }
    }

    @Test fun standWithoutPcPartHasNoDocuments() {
        val s = open(TestStand.standFile(encrypted = false, withPc = false))
        assertFalse(s.hasDocuments)
        assertNull(s.document("INVOICE", 1))
    }

    @Test fun ageBand() {
        val s = open(encrypted)
        assertFalse(s.isOld(LocalDateTime.of(2026, 12, 12, 18, 0)))
        assertTrue(s.isOld(LocalDateTime.of(2026, 12, 13, 18, 41)))
    }

    @Test fun storeKeepsFiveAndNeverThePassword() {
        val store = StandStore(Files.createTempDirectory("kontor-home").toFile())
        for (day in 1..7) {
            val bytes = TestStand.standFile(encrypted = false, createdAt = "2026-12-0${day}T10:00:00")
            store.keep(bytes, open(bytes, null), "Stand_$day.zip")
        }
        val list = store.list()
        assertEquals(5, list.size)
        assertEquals(LocalDateTime.of(2026, 12, 7, 10, 0), list.first().createdAt)
        assertTrue(store.standDir.listFiles()!!.none { it.readText(Charsets.ISO_8859_1).contains(TestStand.PASSWORD) })
    }

    companion object {
        val encrypted: ByteArray by lazy { TestStand.standFile() }
        init { check(BackupArchive.FORMAT_VERSION == 2) }
    }
}
