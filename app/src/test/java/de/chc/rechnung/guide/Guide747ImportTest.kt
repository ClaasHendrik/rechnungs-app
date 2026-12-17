package de.chc.rechnung.guide

import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.Customer
import de.chc.rechnung.round747.TestXlsx
import de.chc.rechnung.umstieg.ui.TabellenImportTestHook
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 747 (module session, block 1): Umstieg level B – customers from a CSV list and open old invoices from an Excel
 * file, through the real screens. The file picker is replaced by [TabellenImportTestHook]. TEST data only.
 */
abstract class Guide747ImportBase : GuideHarness() {
    protected abstract val phone: Boolean
    private fun n(name: String) = if (phone) "phone__$name" else name

    private fun openImport(button: String) {
        goTo("Umstieg auf Kontor")
        waitForText("Aus Excel oder CSV übernehmen")
        scrollTo(text(button)); tap(text(button))
        waitForText("Datei wählen")
    }

    @Test fun kundenAusCsv() {
        seedBase()
        runBlocking { app.database.customerDao().upsert(Customer(name = "TEST Schmidt GmbH", street = "Weg", houseNumber = "1", postalCode = "11111", city = "TEST Ort")) }
        startApp()
        openImport("Kunden aus Liste übernehmen")
        shot(n("N747_01_import_datei"), 1, text("Datei wählen"))
        TabellenImportTestHook.nextFile = "kunden.csv" to (
            "Firma;Straße;PLZ;Ort;E-Mail\n" +
                "TEST Schmidt GmbH;Neue Str. 2;22222;TEST Neustadt;\n" +
                "TEST Gärtnerei Grün;Lindenweg 4;12345;TEST Köln;test@example.invalid\n" +
                "TEST Hof Sommer;;;;\n"
            ).toByteArray(charset("windows-1252"))
        tap(text("Datei wählen"))
        waitForText("Welche Spalte enthält was?")
        shot(n("N747_02_import_spalten"), 1, text("Weiter zur Vorschau"))
        scrollTo(text("Weiter zur Vorschau")); tap(text("Weiter zur Vorschau"))
        waitForText("Vorschau")
        waitForText("Doppelt:", substring = true)
        shot(n("N747_03_import_vorschau"), 1, text("Trotzdem als neuen Eintrag übernehmen"))
        scrollTo(text("2 übernehmen")); tap(text("2 übernehmen"))
        waitForText("Übernommen")
        shot(n("N747_04_import_fertig"))
        val all = runBlocking { app.database.customerDao().getAll() }
        assertEquals(1, all.count { it.name == "TEST Schmidt GmbH" })
        assertEquals("Lindenweg", all.single { it.name == "TEST Gärtnerei Grün" }.street)
        assertTrue(all.single { it.name == "TEST Hof Sommer" }.isDraft)
    }

    @Test fun offeneRechnungenAusExcel() {
        seedBase()
        startApp()
        openImport("Offene Rechnungen aus Liste übernehmen")
        TabellenImportTestHook.nextFile = "rechnungen.xlsx" to TestXlsx.build(listOf(
            listOf("Re-Nr.", "Datum", "Kunde", "Betrag brutto", "Bezahlt"),
            listOf("TEST-2026-031", 46300, "TEST Kunde Excel", 595.0, 0),
            listOf("TEST-2026-032", "02.11.2026", "TEST Kunde Excel", "1.190,00", "500,00")
        ))
        tap(text("Datei wählen"))
        waitForText("Welche Spalte enthält was?")
        scrollTo(text("Weiter zur Vorschau")); tap(text("Weiter zur Vorschau"))
        waitForText("Vorschau")
        waitForText("ist neu", substring = true)
        scrollTo(text("2 übernehmen")); tap(text("2 übernehmen"))
        waitForText("Übernommen")
        waitForText("Offene Posten ansehen")
        shot(n("N747_05_import_rechnungen"), 1, text("Offene Posten ansehen"))
        val imported = runBlocking { app.database.invoiceDao().observeAll().first().filter { it.isImported } }
        assertEquals(setOf("Alt TEST-2026-031", "Alt TEST-2026-032"), imported.mapNotNull { it.invoiceNumber }.toSet())
        tap(text("Offene Posten ansehen"))
        waitForText("Alt TEST-2026-032", substring = true)
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class Guide747ImportTabletTest : Guide747ImportBase() { override val phone = false }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h740dp-xhdpi")
class Guide747ImportPhoneTest : Guide747ImportBase() { override val phone = true }
