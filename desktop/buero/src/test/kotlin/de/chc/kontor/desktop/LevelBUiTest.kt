package de.chc.kontor.desktop

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import de.chc.kontor.desktop.changes.ChangeFile
import de.chc.kontor.desktop.changes.Entity
import de.chc.kontor.desktop.changes.TabletSimulator
import de.chc.kontor.desktop.stand.StandStore
import de.chc.kontor.desktop.ui.AppState
import de.chc.kontor.desktop.ui.Area
import de.chc.kontor.desktop.ui.DocAction
import de.chc.kontor.desktop.ui.IncomingFile
import de.chc.kontor.desktop.ui.KontorApp
import de.chc.kontor.desktop.ui.Platform
import de.chc.kontor.desktop.ui.SimRun
import de.chc.kontor.desktop.ui.saveChangeFile
import de.chc.kontor.desktop.ui.startSim
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import java.nio.file.Files
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Level B in the Büro app: the whole way through the app state (edit → change file → TEST tablet → new Stand →
 * reconcile; newer Stand → decision), plus screenshots of every new screen and dialog (shots 30–45).
 */
class LevelBUiTest {
    private val shots = File(System.getProperty("kontor.shotsDir") ?: "build/shots", "1366x768")

    private class FakePlatform(val dir: File) : Platform {
        val saved = mutableListOf<File>()
        override fun pickStandFile(): File? = null
        override fun runDocAction(action: DocAction) {}
        override fun saveBytes(suggestedName: String, bytes: ByteArray): File = File(dir, suggestedName).also { it.writeBytes(bytes); saved += it }
    }

    private val home = Files.createTempDirectory("kontor-b").toFile()
    private val platform = FakePlatform(Files.createTempDirectory("kontor-b-out").toFile())

    private fun state(): AppState = AppState(StandStore(home), fixedToday = TestStand.TODAY, fixedNow = LocalDateTime.of(2026, 12, 6, 9, 15))
        .also { it.pick("TEST-Stand.rabk", TestStand.standFile()); assertTrue(it.open(TestStand.PASSWORD)) }

    private fun shoot(name: String, s: AppState, height: Int = 768) {
        val scene = ImageComposeScene(1366 * 2, height * 2, Density(2f)) { KontorApp(s, platform) }
        try {
            repeat(3) { scene.render(it * 50_000_000L) }
            val png = scene.render(200_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes
            shots.mkdirs(); File(shots, "$name.png").writeBytes(png)
            assertTrue(png.size > 1000)
        } finally { scene.close() }
    }

    @Test fun editCustomerNoteAndReceiptThenRoundTrip() {
        val s = state()
        s.message = null
        // Customer: edit dialog, then the change.
        s.area = Area.CUSTOMERS; s.selectedCustomer = 2; s.editCustomer = 2
        shoot("30-kunde-bearbeiten", s)
        s.editCustomer = null
        s.change { it.edit(Entity.CUSTOMER, 2, mapOf("email" to "buero@linde.example", "phone" to "+49 6201 123456")) }
        assertEquals("buero@linde.example", s.logic!!.stand.data.customerById.getValue(2).email)
        shoot("31-kunde-geaendert", s)
        // New customer.
        s.editCustomer = 0; shoot("32-neuer-kunde", s); s.editCustomer = null
        s.change { it.create(Entity.CUSTOMER, mapOf("name" to "TEST Neukunde Büro", "street" to "Hauptstraße", "houseNumber" to "5",
            "postalCode" to "69469", "city" to "Weinheim", "country" to "Deutschland", "isDraft" to false)) }
        s.selectedCustomer = -1
        assertEquals("TEST Neukunde Büro", s.logic!!.stand.data.customerById.getValue(-1).name)
        shoot("33-neuer-kunde-nummer-folgt", s)
        // Internal note.
        s.change { it.edit(Entity.INVOICE, 2, mapOf("internalNote" to "TEST: Am PC ergänzt – Rückruf am Montag.")) }
        s.area = Area.INVOICES; s.selectedInvoice = 2
        shoot("34-interne-notiz-bearbeitet", s, 1500)
        // Receipt from a file (all four ways end in the same form).
        s.addIncoming(listOf(IncomingFile("TEST-Quittung.jpg", TestStand.receiptJpeg, "hereingezogen")))
        assertEquals(Area.BELEGE, s.area); assertNotNull(s.receiptForm)
        shoot("35-neuer-beleg", s)
        val incoming = s.receiptForm!!
        var temp = ""
        s.change { sess ->
            val name = sess.storeFile(incoming.name, incoming.bytes)
            temp = sess.create(Entity.EXPENSE, mapOf("date" to "2026-12-04", "supplier" to "TEST Sägewerk", "gross" to "119.00", "taxRate" to "STANDARD",
                "category" to "MATERIAL", "paidWith" to "BANK", "fileName" to name))
        }
        s.incomingDone(incoming)
        val tempId = -temp.removePrefix("pc-").toLong()
        s.selectedExpense = tempId
        assertNotNull(s.logic!!.stand.file("belege/" + s.logic!!.stand.data.expenses.first { it.id == tempId }.fileName))
        shoot("36-beleg-vom-pc", s)
        // Exported receipt: the form asks for a reason.
        s.selectedExpense = 1; s.editExpense = 1
        shoot("37-beleg-exportiert-bearbeiten", s)
        s.editExpense = null
        s.change { it.edit(Entity.EXPENSE, 1, mapOf("gross" to "80.90"), "TEST Tippfehler im Betrag") }
        // The list of changes and the TEST simulator.
        s.area = Area.CHANGES
        shoot("38-aenderungen", s, 1100)
        assertEquals(5, s.session!!.pending.unsent)
        assertTrue(saveChangeFile(s, platform))
        assertEquals(1, platform.saved.size)
        assertTrue(platform.saved.single().name.endsWith(".kaen"))
        assertEquals(0, s.session!!.pending.unsent)
        val content = ChangeFile.read(platform.saved.single().readBytes(), TestStand.PASSWORD)
        assertTrue(content.changes.none { it.op == "logLines" }, "nothing printed yet – no log lines")
        assertTrue(s.exportLog.entries().last().action.startsWith("Änderungsdatei gespeichert"), "logged on the PC")
        assertEquals(0, s.session!!.pending.logLines.size, "…but not sent to the tablet")
        // Simulator with a conflict on the customer's e-mail/phone.
        val run: SimRun = assertNotNull(startSim(s, s.lastChangeFile, conflict = true))
        assertTrue(run.steps.any { it.kind == TabletSimulator.Kind.CONFLICT })
        s.simRun = run; s.message = null
        shoot("39-simulator-konflikt", s, 1000)
        val r = run.sim.apply(run.content, setOf(run.steps.first { it.kind == TabletSimulator.Kind.CONFLICT && it.field == "email" }.let { "${it.seq}:email" }))
        s.simRun = null
        s.openBytes(r.fileName, r.standBytes, TestStand.PASSWORD)
        // Back from the tablet: everything applied or decided, nothing pending any more.
        val d = s.stand!!.data
        assertEquals("buero@linde.example", d.customerById.getValue(2).email)
        assertEquals("TEST Tablet-Änderung", d.customerById.getValue(2).phone, "conflict kept the tablet's value")
        assertNotNull(d.customers.firstOrNull { it.name == "TEST Neukunde Büro" }?.customerNumber)
        assertEquals("TEST Tablet-Änderung", d.invoiceById.getValue(2).internalNote, "conflict on the note: tablet kept (default)")
        assertTrue(d.expenses.any { it.supplier == "TEST Sägewerk" && it.fileName != null })
        assertEquals(80.9, d.expenses.first { it.id == 1L }.gross)
        assertTrue(s.session!!.pending.isEmpty, "all reconciled: " + s.session!!.pending.records.map { s.session!!.describe(it) })
        assertNotNull(s.message)
        assertTrue(s.message!!.contains("übernommen"))
        assertTrue(s.message!!.contains("Gasthaus Linde GmbH: Telefon"), s.message)
        assertTrue(s.message!!.contains("Rechnung 2026-002: Interne Notiz"), s.message)
        shoot("40-zurueck-vom-tablet", s)
    }

    @Test fun newerStandAsksWhatToDo() {
        val s = state()
        s.change { it.edit(Entity.CUSTOMER, 2, mapOf("email" to "neu@linde.example")) }
        // A newer Stand from the tablet (simulated, no change file of this PC in it).
        val newer = TestStand.standFile(createdAt = "2026-12-07T08:00:00")
        s.pick("TEST-Stand-neu.rabk", newer); assertTrue(s.open(TestStand.PASSWORD))
        assertTrue(s.decisionDue)
        shoot("41-neuer-stand-entscheiden", s)
        s.change { it.rebase() }; s.decisionDue = false
        assertEquals("2026-12-07T08:00:00", s.session!!.pending.base.createdAt)
        assertEquals("neu@linde.example", s.logic!!.stand.data.customerById.getValue(2).email)
        // Reopening the same Stand asks no more.
        s.pick("TEST-Stand-neu.rabk", newer); assertTrue(s.open(TestStand.PASSWORD))
        assertFalse(s.decisionDue)
    }

    @Test fun watchedFolderPicksUpNewFilesOnce() {
        val s = state()
        val dir = Files.createTempDirectory("kontor-watch").toFile()
        s.setWatchFolder(dir)
        File(dir, "scan1.pdf").apply { writeBytes(TestStand.receiptJpeg); setLastModified(System.currentTimeMillis() - 10_000) }
        File(dir, "notiz.txt").apply { writeText("x"); setLastModified(System.currentTimeMillis() - 10_000) }
        s.pollWatchFolder()
        assertEquals(listOf("scan1.pdf"), s.receiptInbox.map { it.name })
        s.pollWatchFolder()
        assertEquals(1, s.receiptInbox.size, "not twice")
        s.incomingDone(s.receiptInbox.single())
        s.pollWatchFolder()
        assertTrue(s.receiptInbox.isEmpty(), "done files are remembered")
        s.setWatchFolder(null)
        assertNull(s.watchFolder)
    }
}
