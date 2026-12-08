package de.chc.kontor.desktop

import de.chc.kontor.desktop.changes.ChangeFile
import de.chc.kontor.desktop.changes.ChangeSession
import de.chc.kontor.desktop.changes.Entity
import de.chc.kontor.desktop.changes.PendingStore
import de.chc.kontor.desktop.changes.TabletSimulator
import de.chc.kontor.desktop.stand.Stand
import de.chc.kontor.desktop.stand.StandFile
import java.io.File
import java.nio.file.Files
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Level B (D-W14): PC edits → change file → (TEST tablet simulator) → new Stand → PC clears what the tablet confirmed. */
class LevelBTest {
    private val home: File = Files.createTempDirectory("kontor-b").toFile()
    private val tmp = File(home, "tmp")
    private val pw = TestStand.PASSWORD
    private var clock = 1_796_700_000_000L
    private fun open(bytes: ByteArray) = Stand.open(StandFile.read(bytes, pw), tmp)
    private fun session(stand: Stand) = ChangeSession(stand, PendingStore(home, pw), "pc-0000test", { clock++ })

    private val standBytes = TestStand.standFile()

    @Test fun editsAreStoredAndShownButNeverWrittenIntoTheStand() {
        val stand = open(standBytes)
        val s = session(stand)
        assertTrue(s.edit(Entity.CUSTOMER, 2, mapOf("email" to "rechnung@linde.example", "phone" to "")))
        s.edit(Entity.INVOICE, 2, mapOf("internalNote" to "TEST: neue Notiz"))
        val temp = s.create(Entity.CUSTOMER, mapOf("name" to "TEST Neukunde", "city" to "Weinheim", "isDraft" to true))
        assertEquals("pc-1", temp)
        val o = s.overlaid()
        assertEquals("rechnung@linde.example", o.data.customerById.getValue(2).email)
        assertEquals("TEST: neue Notiz", o.data.invoiceById.getValue(2).internalNote)
        assertTrue(o.data.customers.any { it.id == -1L && it.name == "TEST Neukunde" && it.isDraft && it.customerNumber == null })
        // The Stand itself is untouched.
        assertEquals("TEST: Zahlt meist nach Erinnerung – anrufen statt mahnen.", stand.data.invoiceById.getValue(2).internalNote)
        assertTrue(stand.data.customerById.getValue(2).email != "rechnung@linde.example")
        // Kept across restarts.
        val again = session(open(standBytes))
        assertEquals(3, again.pending.count)
        assertFalse(again.needsDecision)
        // Setting a value back to the Stand's drops the change.
        again.edit(Entity.CUSTOMER, 2, mapOf("email" to stand.data.customerById.getValue(2).email))
        assertNull(again.pending.record(Entity.CUSTOMER, 2))
        assertEquals(2, again.pending.count)
    }

    @Test fun onlyEditableFieldsAreAccepted() {
        val s = session(open(standBytes))
        assertFailsWith<IllegalArgumentException> { s.edit(Entity.CUSTOMER, 2, mapOf("customerNumber" to "99999")) }
        assertFailsWith<IllegalArgumentException> { s.edit(Entity.INVOICE, 2, mapOf("status" to "DRAFT")) }
        assertFalse(s.edit(Entity.CUSTOMER, 4711, mapOf("email" to "x@example.test")))
    }

    @Test fun changeFileFollowsTheFormat() {
        val stand = open(standBytes)
        val s = session(stand)
        s.edit(Entity.CUSTOMER, 2, mapOf("email" to "rechnung@linde.example"))
        val file = s.storeFile("TEST-quittung.jpg", byteArrayOf(1, 2, 3))
        s.create(Entity.EXPENSE, mapOf("date" to "2026-12-01", "supplier" to "TEST Sägewerk", "gross" to "120.00", "taxRate" to "STANDARD",
            "category" to "MATERIAL", "paidWith" to "BANK", "fileName" to file))
        s.edit(Entity.EXPENSE, 1, mapOf("gross" to "80.90"))
        s.markExported(listOf(1L, 2L, -1L))   // 1 was already exported on the tablet → only 2 and the new one
        s.addLogLines(listOf("TEST-Zeile"))
        val w = ChangeFile.write(s, "TEST-PC", "Kontor Büro TEST", pw, now = clock)
        assertTrue(w.fileName.startsWith("Kontor_Aenderungen_vom_PC_") && w.fileName.endsWith(".kaen"))
        assertTrue(de.chc.rechnung.domain.backup.BackupArchive.isEncrypted(w.bytes))
        val c = ChangeFile.read(w.bytes, pw)
        assertEquals(w.id, c.id)
        assertEquals("pc-0000test", c.pcDeviceId)
        assertEquals(stand.manifest.createdAt, c.baseCreatedAt)
        assertEquals(TestStand.TABLET_DEVICE_ID, c.json.getJSONObject("base").getString("tabletDeviceId"))
        assertEquals(mapOf("customers" to "tablet", "receipts" to "tablet", "notes" to "tablet"), c.owners)
        val ch = c.changes
        assertEquals(listOf("update", "create", "update", "exported", "logLines"), ch.map { it.op })
        assertEquals(listOf(1, 2, 3, 4, 5), ch.map { it.seq })
        val cust = ch[0]
        assertEquals(stand.data.customerById.getValue(2).email, cust.fields.getValue("email").old)
        assertEquals("rechnung@linde.example", cust.fields.getValue("email").new)
        assertEquals("80.50", ch[2].fields.getValue("gross").old)
        assertEquals(listOf(2L), ch[3].ids); assertEquals(listOf("pc-1"), ch[3].tempIds)
        assertTrue(ChangeFile.FILES_PREFIX + file in c.files)
        // Everything is now "saved for the tablet" but still pending.
        s.markSent(w.id)
        assertEquals(0, s.pending.unsent); assertEquals(4, s.pending.count)
        // A wrong password fails cleanly.
        assertFailsWith<Exception> { ChangeFile.read(w.bytes, "falsch") }
        // A Stand is not a change file.
        assertFailsWith<ChangeFile.NotAChangeFile> { ChangeFile.read(standBytes, pw) }
    }

    @Test fun roundTripThroughTheTabletSimulator() {
        val stand = open(standBytes)
        val s = session(stand)
        s.edit(Entity.CUSTOMER, 2, mapOf("email" to "rechnung@linde.example"))
        s.edit(Entity.ORDER, 1, mapOf("internalNote" to "TEST: Hintereingang benutzen"))
        s.create(Entity.CUSTOMER, mapOf("name" to "TEST Neukunde", "street" to "Weg", "houseNumber" to "1", "postalCode" to "69469", "city" to "Weinheim"))
        val f = s.storeFile("TEST.pdf", "%PDF-TEST".toByteArray())
        s.create(Entity.EXPENSE, mapOf("date" to "2026-12-01", "supplier" to "TEST Sägewerk", "gross" to "120.00", "taxRate" to "STANDARD",
            "category" to "MATERIAL", "paidWith" to "BANK", "fileName" to f))
        s.markExported(listOf(2L))
        val w = ChangeFile.write(s, "TEST-PC", "Kontor Büro TEST", pw, now = clock)
        s.markSent(w.id)

        val sim = TabletSimulator(standBytes, pw, tmp)
        val c = ChangeFile.read(w.bytes, pw)
        val steps = sim.analyze(c)
        assertTrue(steps.none { it.kind == TabletSimulator.Kind.CONFLICT }, steps.toString())
        val r = sim.apply(c, emptySet(), now = LocalDateTime.of(2026, 12, 9, 10, 0))
        val next = open(r.standBytes)
        assertEquals("rechnung@linde.example", next.data.customerById.getValue(2).email)
        assertEquals("TEST: Hintereingang benutzen", next.data.orders.first { it.id == 1L }.internalNote)
        val neu = next.data.customers.single { it.name == "TEST Neukunde" }
        assertNotNull(neu.customerNumber)
        val beleg = next.data.expenses.single { it.supplier == "TEST Sägewerk" }
        assertEquals(120.0, beleg.gross)
        assertEquals("%PDF-TEST", String(next.file("belege/${beleg.fileName}")!!))
        assertNotNull(next.data.expenses.first { it.id == 2L }.exportedAt)
        assertEquals(stand.data.customerById.getValue(2).rev + 1, next.data.customerById.getValue(2).rev)
        val ack = next.pcIndex!!.applied.single()
        assertEquals(w.id, ack.id)
        assertEquals(neu.id, ack.results.first { it.cid == c.changes[2].cid }.newId)

        // The PC opens the new Stand: everything confirmed → nothing pending any more.
        val s2 = session(next)
        val rec = s2.reconcile()
        assertEquals(4, rec.applied)
        assertTrue(s2.pending.isEmpty, s2.pending.toString())
        assertFalse(s2.needsDecision)
    }

    @Test fun conflictIsDetectedAndDecidedPerField() {
        val stand1 = open(standBytes)
        // The tablet changes the e-mail itself (played by the simulator with another PC's file) → Stand 2.
        val other = ChangeSession(stand1, PendingStore(File(home, "anderer-pc")), "pc-other", { clock++ })
        other.edit(Entity.CUSTOMER, 2, mapOf("email" to "tablet@linde.example"))
        val stand2Bytes = TabletSimulator(standBytes, pw, tmp).let { sim ->
            val c = ChangeFile.read(ChangeFile.write(other, "x", "x", pw, now = clock).bytes, pw); sim.apply(c, emptySet()).standBytes
        }
        // Meanwhile this PC changed the same field and another one, still based on Stand 1.
        val s = session(stand1)
        s.edit(Entity.CUSTOMER, 2, mapOf("email" to "pc@linde.example", "phone" to "+49 6201 000000"))
        val c = ChangeFile.read(ChangeFile.write(s, "TEST-PC", "x", pw, now = clock).bytes, pw)
        val sim = TabletSimulator(stand2Bytes, pw, tmp)
        val steps = sim.analyze(c)
        val email = steps.single { it.field == "email" }
        assertEquals(TabletSimulator.Kind.CONFLICT, email.kind)
        assertEquals("tablet@linde.example", email.tabletValue)
        assertEquals(TabletSimulator.Kind.APPLY, steps.single { it.field == "phone" }.kind)
        // Keep the tablet's e-mail: phone applied, e-mail stays.
        val kept = open(sim.apply(c, emptySet()).standBytes)
        assertEquals("tablet@linde.example", kept.data.customerById.getValue(2).email)
        assertEquals("+49 6201 000000", kept.data.customerById.getValue(2).phone)
        assertEquals("keptTablet", kept.pcIndex!!.applied.last().results.single().result)
        // Take the PC's e-mail instead.
        val took = open(TabletSimulator(stand2Bytes, pw, tmp).apply(c, setOf("1:email")).standBytes)
        assertEquals("pc@linde.example", took.data.customerById.getValue(2).email)
        assertEquals("tookPc", took.pcIndex!!.applied.last().results.single().result)
    }

    @Test fun newerStandWithUnsentChangesAsksAndCanRebase() {
        val stand1 = open(standBytes)
        val other = ChangeSession(stand1, PendingStore(File(home, "anderer-pc")), "pc-other", { clock++ })
        other.edit(Entity.CUSTOMER, 2, mapOf("phone" to "+49 6201 111111"))
        val stand2 = open(TabletSimulator(standBytes, pw, tmp).let { sim ->
            sim.apply(ChangeFile.read(ChangeFile.write(other, "x", "x", pw, now = clock).bytes, pw), emptySet(), now = LocalDateTime.of(2026, 12, 9, 10, 0)).standBytes
        })
        val s1 = session(stand1)
        s1.edit(Entity.CUSTOMER, 2, mapOf("email" to "neu@linde.example"))
        s1.edit(Entity.EXPENSE, 2, mapOf("note" to "TEST Notiz"))
        val s2 = session(stand2)
        assertTrue(s2.needsDecision)
        assertTrue(s2.rebase().isEmpty())
        assertFalse(s2.needsDecision)
        val r = s2.pending.record(Entity.CUSTOMER, 2)!!
        assertEquals(stand2.data.customerById.getValue(2).rev, r.baseRev)
        assertEquals("neu@linde.example", s2.overlaid().data.customerById.getValue(2).email)
        assertEquals("+49 6201 111111", s2.overlaid().data.customerById.getValue(2).phone)
        // „Verwerfen“
        s2.dropAll()
        assertTrue(s2.pending.isEmpty)
    }

    @Test fun simulatorRefusesRealData() {
        val real = TestStand.standFile(settings = TestStand.settingsJson().replace("TEST Holzhandel Muster", "Holzhandel Muster"))
        assertFailsWith<IllegalArgumentException> { TabletSimulator(real, pw, tmp) }
    }
}
