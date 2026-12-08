package de.chc.kontor.desktop

import de.chc.kontor.desktop.changes.ChangeSession
import de.chc.kontor.desktop.changes.Entity
import de.chc.kontor.desktop.changes.PendingStore
import de.chc.kontor.desktop.stand.Stand
import de.chc.kontor.desktop.stand.StandFile
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 0.3.0-pre2: the PC's open changes and receipt files are encrypted at rest (D-W15). */
class PendingCryptoTest {
    private val home: File = Files.createTempDirectory("kontor-crypt").toFile()
    private val pw = TestStand.PASSWORD
    private val stand = Stand.open(StandFile.read(TestStand.standFile(), pw), File(home, "tmp"))
    private val key = ChangeSession.tabletKeyOf(stand)
    private val dir get() = File(home, "Aenderungen/" + key.replace(Regex("[^A-Za-z0-9_.-]"), "_"))
    private val secret = "geheim@linde.example"
    private val photo = "TEST-FOTO-INHALT".toByteArray()

    private fun edit(store: PendingStore): String {
        val s = ChangeSession(stand, store, "pc-crypt")
        s.edit(Entity.CUSTOMER, 2, mapOf("email" to secret))
        return s.storeFile("quittung.jpg", photo)
    }

    private fun anyFileContains(text: ByteArray): Boolean =
        dir.walkTopDown().filter { it.isFile }.any { f -> String(f.readBytes(), Charsets.ISO_8859_1).contains(String(text, Charsets.ISO_8859_1)) }

    @Test fun nothingReadableOnDisk() {
        val name = edit(PendingStore(home, pw))
        assertTrue(File(dir, PendingStore.PENDING_FILE).exists())
        assertFalse(File(dir, PendingStore.LEGACY_FILE).exists())
        assertFalse(anyFileContains(secret.toByteArray()), "e-mail must not be on disk in clear text")
        assertFalse(anyFileContains(photo), "receipt file must not be on disk in clear text")
        // …but a new store with the password reads it all back.
        val again = ChangeSession(stand, PendingStore(home, pw), "pc-crypt")
        assertEquals(secret, again.pending.record(Entity.CUSTOMER, 2)!!.fields.getValue("email").new)
        assertTrue(photo.contentEquals(again.file(name)!!))
    }

    @Test fun pre1PlainFilesAreEncryptedOnFirstLoad() {
        edit(PendingStore(home, null))   // what pre1 wrote
        assertTrue(File(dir, PendingStore.LEGACY_FILE).exists())
        assertTrue(anyFileContains(secret.toByteArray()))
        val s = ChangeSession(stand, PendingStore(home, pw), "pc-crypt")
        assertEquals(1 + 0, s.pending.records.size)
        assertFalse(File(dir, PendingStore.LEGACY_FILE).exists())
        assertFalse(anyFileContains(secret.toByteArray()))
        assertFalse(anyFileContains(photo))
    }

    @Test fun changedPasswordLocksUntilTheOldOneIsGiven() {
        edit(PendingStore(home, pw))
        assertFailsWith<PendingStore.Locked> { ChangeSession(stand, PendingStore(home, "TEST-neu"), "pc-crypt") }
        assertFalse(PendingStore(home, "TEST-neu").unlock(key, "falsch"))
        assertTrue(PendingStore(home, "TEST-neu").unlock(key, pw))
        val s = ChangeSession(stand, PendingStore(home, "TEST-neu"), "pc-crypt")
        assertEquals(secret, s.pending.record(Entity.CUSTOMER, 2)!!.fields.getValue("email").new)
    }

    @Test fun wipeWhenOldPasswordUnknown() {
        edit(PendingStore(home, pw))
        PendingStore(home, "TEST-neu").wipe(key)
        val s = ChangeSession(stand, PendingStore(home, "TEST-neu"), "pc-crypt")
        assertTrue(s.pending.isEmpty)
        assertNull(s.pending.record(Entity.CUSTOMER, 2))
    }

    /** Changes written by a newer Kontor are refused, never read as "nothing pending" and overwritten. */
    @Test fun newerStoreIsRefusedNotOverwritten() {
        val store = PendingStore(home, null)
        val s = ChangeSession(stand, store, "pc-0000test")
        s.edit(de.chc.kontor.desktop.changes.Entity.CUSTOMER, 2, mapOf("phone" to "0000"))
        val f = File(dir, PendingStore.LEGACY_FILE)
        f.writeText(org.json.JSONObject(f.readText()).put("storeVersion", PendingStore.STORE_VERSION + 1).toString())
        val before = f.readText()
        kotlin.test.assertFailsWith<PendingStore.Unreadable> { ChangeSession(stand, PendingStore(home, null), "pc-0000test") }
        kotlin.test.assertEquals(before, f.readText())
    }

    /** Büro and Verwaltung open at the same time: both write into the same store, nothing gets lost. */
    @Test fun twoAppsShareOneStore() {
        val buero = ChangeSession(stand, PendingStore(home, pw), "pc-crypt")
        val verwaltung = ChangeSession(stand, PendingStore(home, pw), "pc-crypt")
        buero.edit(Entity.CUSTOMER, 2, mapOf("email" to secret))
        verwaltung.edit(Entity.CUSTOMER, 1, mapOf("phone" to "+49 6201 999"))
        buero.edit(Entity.INVOICE, 2, mapOf("internalNote" to "TEST Notiz"))
        val again = ChangeSession(stand, PendingStore(home, pw), "pc-crypt")
        assertEquals(3, again.pending.records.size)
        buero.reload(); assertEquals(3, buero.pending.records.size)
    }
}
