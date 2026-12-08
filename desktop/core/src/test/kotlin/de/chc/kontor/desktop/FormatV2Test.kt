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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Format v2 (Verwaltung, D-W16): products, settings, customer merge, device list – PC side and TEST simulator. */
class FormatV2Test {
    private val home: File = Files.createTempDirectory("kontor-v2").toFile()
    private val tmp = File(home, "tmp")
    private val pw = TestStand.PASSWORD
    private var clock = 1_796_800_000_000L
    private fun open(bytes: ByteArray) = Stand.open(StandFile.read(bytes, pw), tmp)
    private fun session(stand: Stand) = ChangeSession(stand, PendingStore(home, pw), "pc-0000v2", { clock++ })
    private val standBytes = TestStand.standFile()

    private class Rt(val stand: Stand, val content: ChangeFile.Content, val bytes: ByteArray) {
        operator fun component1() = stand
        operator fun component2() = content
    }

    private fun roundTrip(s: ChangeSession, takePc: Set<String> = emptySet(), base: ByteArray = standBytes): Rt {
        val w = ChangeFile.write(s, "TEST-PC Verwaltung", "Kontor Verwaltung TEST", pw, now = clock)
        s.markSent(w.id)
        val c = ChangeFile.read(w.bytes, pw)
        val bytes = TabletSimulator(base, pw, tmp).apply(c, takePc, now = LocalDateTime.of(2026, 12, 9, 11, 0)).standBytes
        return Rt(open(bytes), c, bytes)
    }

    @Test fun productEditAndCreate() {
        val s = session(open(standBytes))
        assertTrue(s.edit(Entity.PRODUCT, 1, mapOf("defaultUnitPriceNet" to "99.50", "catalogGroup" to "Brennholz trocken")))
        val temp = s.create(Entity.PRODUCT, mapOf("name" to "TEST Anzündholz", "unit" to "Sack", "defaultUnitPriceNet" to "6.00", "defaultTaxRate" to "REDUCED"))
        assertFailsWith<IllegalArgumentException> { s.edit(Entity.PRODUCT, 1, mapOf("attributeValuesJson" to "{}")) }
        val o = s.overlaid()
        assertEquals(99.5, o.data.products.first { it.id == 1L }.defaultUnitPriceNet)
        assertTrue(o.data.products.any { it.id == -temp.removePrefix("pc-").toLong() && it.name == "TEST Anzündholz" })

        val (next, c) = roundTrip(s)
        assertEquals(2, c.formatVersion)
        assertNull(c.json.getJSONArray("changes").getJSONObject(0).opt("baseRev"), "products carry no revision")
        assertEquals(99.5, next.data.products.first { it.id == 1L }.defaultUnitPriceNet)
        assertEquals("Brennholz trocken", next.data.products.first { it.id == 1L }.catalogGroup)
        assertEquals("Sack", next.data.products.single { it.name == "TEST Anzündholz" }.unit)
        val s2 = session(next)
        s2.reconcile()
        assertTrue(s2.pending.isEmpty)
    }

    @Test fun productWithoutRevisionStillDetectsTabletChanges() {
        // The tablet changed the price meanwhile: without a revision the old value decides → conflict, not overwrite.
        val first = session(open(standBytes)).also { it.edit(Entity.PRODUCT, 1, mapOf("defaultUnitPriceNet" to "100.00")) }
        val tabletLater = roundTrip(first).bytes
        val otherHome = Files.createTempDirectory("kontor-v2b").toFile()
        val pc2 = ChangeSession(open(standBytes), PendingStore(otherHome, pw), "pc-0000two", { clock++ })
        pc2.edit(Entity.PRODUCT, 1, mapOf("defaultUnitPriceNet" to "90.00"))
        val w = ChangeFile.write(pc2, "TEST-PC 2", "Kontor Verwaltung TEST", pw, now = clock)
        val steps = TabletSimulator(tabletLater, pw, tmp).analyze(ChangeFile.read(w.bytes, pw))
        assertEquals(TabletSimulator.Kind.CONFLICT, steps.single().kind)
    }

    @Test fun settingsChangeOnlyAllowedKeys() {
        val stand = open(standBytes)
        val s = session(stand)
        assertTrue(s.edit(Entity.SETTINGS, ChangeSession.SETTINGS_ID, mapOf("phone" to "06204 0000", "iban" to "DE02100100100006820101")))
        assertFailsWith<IllegalArgumentException> { s.edit(Entity.SETTINGS, ChangeSession.SETTINGS_ID, mapOf("nextInvoiceSequence" to 99)) }
        assertFailsWith<IllegalArgumentException> { s.edit(Entity.SETTINGS, ChangeSession.SETTINGS_ID, mapOf("isKleinunternehmer" to false)) }
        assertEquals("06204 0000", s.overlaid().settings.phone)
        assertEquals("TEST Holzhandel Muster", s.overlaid().settings.businessName)

        val (next, _) = roundTrip(s)
        assertEquals("06204 0000", next.settings.phone)
        assertEquals("DE02100100100006820101", next.settings.iban)
        assertEquals("1001", next.settings.datev.beraterNr, "untouched keys stay")
        val s2 = session(next)
        s2.reconcile()
        assertTrue(s2.pending.isEmpty)
    }

    @Test fun mergeKeepsCustomersWithIssuedInvoices() {
        val stand = open(standBytes)
        val s = session(stand)
        s.edit(Entity.CUSTOMER, 3, mapOf("email" to "neu@example.test"))
        val given = s.merge(2, listOf(1, 3))!!
        assertEquals(1, given.size, "the pending edit of a merged-away customer is given up")
        assertNull(s.merge(2, listOf(4711)))
        val o = s.overlaid().data
        assertNull(o.customerById[3], "no documents → gone")
        assertNotNull(o.customerById[1], "issued invoices → stays")
        assertEquals(2, o.invoiceById.getValue(3).customerId, "draft invoice moves")
        assertEquals(1, o.invoiceById.getValue(1).customerId, "issued invoice stays")
        assertEquals(2, o.orders.first { it.id == 1L }.customerId)

        val (next, c) = roundTrip(s)
        assertEquals("merge", c.changes.single().op)
        assertNull(next.data.customerById[3])
        assertNotNull(next.data.customerById[1])
        assertEquals(2, next.data.invoiceById.getValue(3).customerId)
        assertEquals(1, next.data.invoiceById.getValue(1).customerId)
        assertEquals(2, next.data.orders.first { it.id == 1L }.customerId)
        val ack = next.pcIndex!!.applied.single().results.single()
        assertEquals("partial", ack.result)
        assertEquals("issuedInvoices", ack.why)
        val s2 = session(next)
        s2.reconcile()
        assertTrue(s2.pending.isEmpty)
    }

    @Test fun simulatorWritesTheDeviceList() {
        val s = session(open(standBytes))
        s.edit(Entity.CUSTOMER, 2, mapOf("phone" to "0000"))
        val (next, _) = roundTrip(s)
        val devices = next.pcIndex!!.devices
        assertEquals(setOf("tablet", "pc"), devices.map { it.kind }.toSet())
        val pc = devices.single { it.kind == "pc" }
        assertEquals("pc-0000v2", pc.deviceId)
        assertEquals("TEST-PC Verwaltung", pc.label)
        assertEquals(TestStand.TABLET_DEVICE_ID, devices.single { it.kind == "tablet" }.deviceId)
        assertEquals("tablet", next.pcIndex!!.owners["products"])
    }

    @Test fun bueroFilesStayFormatOne() {
        val s = session(open(standBytes))
        s.edit(Entity.CUSTOMER, 2, mapOf("phone" to "0000"))
        val c = ChangeFile.read(ChangeFile.write(s, "TEST-PC", "Kontor Büro TEST", pw, now = clock).bytes, pw)
        assertEquals(1, c.formatVersion)
        assertEquals(setOf("customers", "receipts", "notes"), c.owners.keys)
    }
}
