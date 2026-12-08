package de.chc.kontor.desktop

import de.chc.kontor.desktop.domain.CustomerImport
import de.chc.kontor.desktop.domain.DataCheck
import de.chc.kontor.desktop.domain.Duplicates
import de.chc.kontor.desktop.stand.Stand
import de.chc.kontor.desktop.stand.StandFile
import de.chc.rechnung.data.Customer
import java.io.File
import java.nio.file.Files
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class DataCheckTest {
    private val tmp: File = Files.createTempDirectory("kontor-check").toFile()
    private val stand = Stand.open(StandFile.read(TestStand.standFile(), TestStand.PASSWORD), tmp)

    @Test fun findsDraftsAndOldStand() {
        val f = DataCheck.run(stand, now = LocalDateTime.of(2027, 1, 20, 9, 0))
        assertTrue(f.any { it.area == DataCheck.Area.CUSTOMERS && it.text.startsWith("TEST Neukunde Entwurf: Entwurf") }, f.joinToString("\n"))
        assertTrue(f.any { it.area == DataCheck.Area.SYNC && it.level == DataCheck.Level.WARNING }, "old Stand")
        assertEquals(DataCheck.Level.WARNING, f.first().level, "warnings first")
    }

    @Test fun duplicateRules() {
        val a = Customer(id = 1, name = "TEST Gasthaus Linde GmbH", phone = "+49 6201 123456")
        val b = Customer(id = 2, name = "Test Gasthaus Linde", email = "x@example.test")
        val c = Customer(id = 3, name = "TEST Anderer", phone = "06201 123456")
        val d = Customer(id = 4, name = "TEST Ganz anders", street = "Waldweg", houseNumber = "3", postalCode = "68519")
        assertEquals("gleicher Name", Duplicates.reason(a, b))
        assertEquals("gleiche Telefonnummer", Duplicates.reason(a, c))
        assertEquals(null, Duplicates.reason(b, d))
        val g = Duplicates.groups(listOf(a, b, c, d))
        assertEquals(1, g.size)
        assertEquals(setOf(1L, 2L, 3L), g.single().customers.map { it.id }.toSet())
    }

    @Test fun csvImportPreview() {
        val csv = "Kundennummer;Name;Straße;PLZ;Ort;E-Mail;Telefon;Farbe\r\n" +
            "4711;TEST Bäckerei Korn;Hauptstraße 12a;69469;Weinheim;info@korn.example;06201 555;rot\r\n" +
            ";TEST Gasthaus Linde GmbH;Marktplatz 7;69469;Weinheim;;;\r\n" +
            ";\"TEST Schmidt; Hans\";;;;kaputt@;;\r\n" +
            ";TEST Falsche PLZ;Weg 1;1234;Weinheim;;;\r\n"
        val p = CustomerImport.preview(csv.toByteArray(Charsets.ISO_8859_1).let { String(it, Charsets.ISO_8859_1) }.toByteArray(Charset1252), stand.data.customers)
        assertEquals("Windows-1252", p.charset)
        assertEquals(';', p.separator)
        assertEquals(listOf("Farbe"), p.unknownColumns)
        val (korn, linde, schmidt, plz) = p.rows
        assertEquals("Hauptstraße", korn.form.street); assertEquals("12a", korn.form.houseNumber)
        assertTrue(korn.importable && !korn.asDraft); assertEquals("4711", korn.oldNumber)
        assertTrue(linde.duplicates.any { it.contains("gleicher Name") }, linde.duplicates.toString())
        assertEquals("TEST Schmidt; Hans", schmidt.form.name)
        assertTrue(schmidt.importable && schmidt.asDraft && schmidt.hints.isNotEmpty())
        assertTrue(!plz.importable)
        assertEquals(3, p.importable)
        assertFailsWith<CustomerImport.NotReadable> { CustomerImport.preview("A;B\n1;2".toByteArray(), emptyList()) }
    }

    private val Charset1252 = charset("windows-1252")
}
