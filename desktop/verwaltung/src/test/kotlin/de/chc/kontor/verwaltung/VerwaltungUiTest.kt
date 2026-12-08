package de.chc.kontor.verwaltung

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import de.chc.kontor.desktop.TestStand
import de.chc.kontor.desktop.changes.ChangeSession
import de.chc.kontor.desktop.changes.Entity
import de.chc.kontor.desktop.domain.CustomerImport
import de.chc.kontor.desktop.stand.StandStore
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import java.nio.file.Files
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Kontor Verwaltung: every screen and dialog (shots V01–V20) and the whole way through the TEST tablet simulator
 * with format-v2 changes (customers in bulk, CSV import, merge, product, settings) → new Stand → nothing pending.
 */
class VerwaltungUiTest {
    private val shots = File(System.getProperty("kontor.shotsDir") ?: "build/shots", "1366x768")
    private val out = Files.createTempDirectory("kontor-v-out").toFile()

    private inner class FakePlatform : VPlatform {
        var csv: File? = null
        override fun pickCsvFile() = csv
        override fun saveBytes(suggestedName: String, bytes: ByteArray): File = File(out, suggestedName).also { it.writeBytes(bytes) }
    }

    private val home = Files.createTempDirectory("kontor-v").toFile()
    private val platform = FakePlatform()

    private fun state(): VState = VState(StandStore(home), fixedNow = LocalDateTime.of(2026, 12, 6, 9, 15))
        .also { it.pick("TEST-Stand.rabk", TestStand.standFile()); assertTrue(it.open(TestStand.PASSWORD)) }

    private fun shoot(name: String, s: VState, height: Int = 768) {
        val scene = ImageComposeScene(1366 * 2, height * 2, Density(2f)) { VerwaltungApp(s, platform) }
        try {
            repeat(3) { scene.render(it * 50_000_000L) }
            val png = scene.render(200_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes
            shots.mkdirs(); File(shots, "$name.png").writeBytes(png)
            assertTrue(png.size > 1000)
        } finally { scene.close() }
    }

    @Test fun welcome() {
        val s = VState(StandStore(home))
        shoot("V01-willkommen", s)
    }

    @Test fun everyScreenAndTheWholeWayThroughTheSimulator() {
        val s = state()
        s.message = null
        assertEquals(VArea.CHECK, s.area)
        assertTrue(s.checks.isNotEmpty())
        shoot("V02-pruefen", s)

        // Customers: list, select, edit, bulk edit.
        s.area = VArea.CUSTOMERS
        shoot("V03-kunden", s)
        s.selected = setOf(1L, 2L)
        s.bulkEdit = true; shoot("V04-mehrere-aendern", s); s.bulkEdit = false
        s.change { it.edit(Entity.CUSTOMER, 2, mapOf("buyerReference" to "TEST-LEITWEG-1")) }
        s.editCustomer = 2; shoot("V05-kunde-bearbeiten", s); s.editCustomer = null

        // CSV import with preview.
        val csv = File(out, "TEST-Kunden.csv").apply {
            writeText("Name;Straße;PLZ;Ort;Telefon\nTEST Bäckerei Korn;Hauptstraße 12;69469;Weinheim;06201 555\nTEST Gasthaus Linde GmbH;Marktplatz 7;69469;Weinheim;\n;Ohne Namen;;;\n")
        }
        val preview = CustomerImport.preview(csv.readBytes(), s.view!!.data.customers)
        s.importPreview = preview
        shoot("V06-csv-vorschau", s)
        s.importPreview = null
        s.change { sess -> preview.rows.filter { it.importable && it.duplicates.isEmpty() }.forEach { r -> sess.create(Entity.CUSTOMER, r.form.values(r.asDraft)) } }
        assertTrue(s.view!!.data.customers.any { it.name == "TEST Bäckerei Korn" && it.id < 0 })

        // Merge: TEST Neukunde Entwurf (3) into TEST Maria Muster (1).
        s.selected = setOf(1L, 3L)
        s.mergeDialog = true; shoot("V07-zusammenfuehren", s); s.mergeDialog = false
        s.change { it.merge(1, listOf(3)) }
        assertNull(s.view!!.data.customerById[3])

        // Product and settings.
        s.area = VArea.PRODUCTS
        shoot("V08-artikel", s)
        s.editProduct = 1; shoot("V09-artikel-bearbeiten", s); s.editProduct = null
        s.change { it.edit(Entity.PRODUCT, 1, mapOf("defaultUnitPriceNet" to "99.00")) }
        s.change { it.create(Entity.PRODUCT, mapOf("name" to "TEST Anzündholz", "unit" to "Sack", "defaultUnitPriceNet" to "6.00", "defaultTaxRate" to "REDUCED")) }
        s.area = VArea.SETTINGS
        s.change { it.edit(Entity.SETTINGS, ChangeSession.SETTINGS_ID, mapOf("phone" to "+49 6204 0000", "datev_mandantNr" to "2")) }
        shoot("V10-einstellungen", s, 1100)
        assertEquals("+49 6204 0000", s.view!!.settings.phone)

        s.area = VArea.DEVICES; shoot("V11-geraete-ohne-liste", s)
        s.area = VArea.CHANGES; shoot("V12-aenderungen", s, 1000)

        // Save → TEST tablet → new Stand → nothing pending.
        assertTrue(s.saveChangeFile(platform))
        s.message = null
        s.startSim(s.lastChangeFile, conflict = false)
        val run = assertNotNull(s.simRun, s.message)
        shoot("V13-simulator", s, 1000)
        s.finishSim(run, emptySet())
        shoot("V14-nach-simulator", s)
        s.message = null
        val v = s.view!!
        assertEquals(99.0, v.data.products.first { it.id == 1L }.defaultUnitPriceNet)
        assertTrue(v.data.products.any { it.name == "TEST Anzündholz" && it.id > 0 })
        assertEquals("+49 6204 0000", v.settings.phone)
        assertNull(v.data.customerById[3])
        assertTrue(v.data.customers.any { it.name == "TEST Bäckerei Korn" && it.customerNumber != null })
        assertEquals("TEST-LEITWEG-1", v.data.customerById.getValue(2).buyerReference)
        assertEquals(0, s.session!!.pending.count, s.session!!.pending.toString())
        s.area = VArea.DEVICES; shoot("V15-geraete", s)
        assertTrue(v.pcIndex!!.devices.any { it.deviceId == s.pcDeviceId })
    }

    @Test fun conflictOnSettingsIsDecidedPerField() {
        val s = state(); s.message = null
        s.change { it.edit(Entity.SETTINGS, ChangeSession.SETTINGS_ID, mapOf("bankName" to "TEST Bank PC")) }
        assertTrue(s.saveChangeFile(platform)); s.message = null
        s.startSim(s.lastChangeFile, conflict = true)
        val run = assertNotNull(s.simRun, s.message)
        assertEquals(de.chc.kontor.desktop.changes.TabletSimulator.Kind.CONFLICT, run.steps.single().kind)
        shoot("V16-konflikt", s)
        s.finishSim(run, setOf("${run.steps.single().seq}:bankName"))
        assertEquals("TEST Bank PC", s.view!!.settings.bankName)
    }

    @Test fun bueroAndVerwaltungShareTheOpenChanges() {
        val s = state(); s.message = null
        s.change { it.edit(Entity.CUSTOMER, 2, mapOf("phone" to "+49 6201 999")) }
        // A second app on the same PC (Büro) opens the same Stand and sees the change; its own change is seen here too.
        val other = VState(StandStore(home)).also { it.pick("TEST-Stand.rabk", TestStand.standFile()); assertTrue(it.open(TestStand.PASSWORD)) }
        assertEquals("+49 6201 999", other.view!!.data.customerById.getValue(2).phone)
        other.change { it.edit(Entity.CUSTOMER, 1, mapOf("phone" to "+49 6204 111")) }
        s.change { it.edit(Entity.PRODUCT, 1, mapOf("catalogGroup" to "TEST")) }
        assertEquals(3, s.session!!.pending.count)
    }
}
