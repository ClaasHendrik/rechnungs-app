package de.chc.rechnung.guide

import android.net.Uri
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import de.chc.rechnung.belege.bank.BankImport
import de.chc.rechnung.belege.bank.BankStatementImport
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Build 748 (S, Belege block 2): screenshots for the protocol cases TF 111–113 – split receipt, „Vorschlag“ from a
 * text PDF, Kontoauszüge with the review, the card on Offene Posten, and the CSV column dialog. TEST data only.
 * Shots: N748_NN_* (phone: phone__N748_NN_*).
 */
abstract class Guide748BelegeBase : GuideHarness() {
    protected abstract val phone: Boolean
    protected fun n(name: String) = if (phone) "phone__$name" else name

    /** Regular VAT (the split is hidden for Kleinunternehmer), start page Start, one open invoice. */
    protected fun seed(): String = runBlocking {
        GuideSeed.base(app)
        app.settingsRepository.saveConsent(de.chc.rechnung.ui.legal.LegalTexts.VERSION)
        app.settingsRepository.save(app.settingsRepository.settingsFlow.first().copy(landingPage = "HOME", isKleinunternehmer = false))
        val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        app.invoiceRepository.finalize(GuideSeed.draft(app, c)).invoiceNumber!!
    }

    protected fun textPdf(): File {
        PDFBoxResourceLoader.init(app)
        val f = File(app.cacheDir, "TEST-baumarkt.pdf")
        PDDocument().use { doc ->
            val page = PDPage(); doc.addPage(page)
            PDPageContentStream(doc, page).use { cs ->
                cs.beginText(); cs.setFont(PDType1Font.HELVETICA, 12f); cs.setLeading(16f); cs.newLineAtOffset(50f, 750f)
                listOf("TEST Baumarkt Sommer", "Bon-Nr. 4711-22", "Datum 03.12.2026", "Akkuschrauber 40,00", "Blumenerde 10,70",
                    "MwSt 19 % Netto 33,61 Steuer 6,39 Brutto 40,00", "MwSt 7 % Netto 10,00 Steuer 0,70 Brutto 10,70", "SUMME EUR 50,70")
                    .forEach { cs.showText(it); cs.newLine() }
                cs.endText()
            }
            doc.save(f)
        }
        return f
    }
}

abstract class Guide748BelegeWalk : Guide748BelegeBase() {
    private fun camt(amount: String, number: String) = """<?xml version="1.0" encoding="UTF-8"?>
<Document xmlns="urn:iso:std:iso:20022:tech:xsd:camt.053.001.08">
 <BkToCstmrStmt><Stmt><Id>TEST-748</Id>
  <Ntry><Amt Ccy="EUR">$amount</Amt><CdtDbtInd>CRDT</CdtDbtInd><BookgDt><Dt>2026-12-05</Dt></BookgDt><AcctSvcrRef>TEST-748-1</AcctSvcrRef>
   <NtryDtls><TxDtls><RltdPties><Dbtr><Pty><Nm>TEST Maria Beispiel</Nm></Pty></Dbtr></RltdPties>
    <RmtInf><Ustrd>Rechnung $number</Ustrd></RmtInf></TxDtls></NtryDtls></Ntry>
  <Ntry><Amt Ccy="EUR">35.00</Amt><CdtDbtInd>CRDT</CdtDbtInd><BookgDt><Dt>2026-12-06</Dt></BookgDt><AcctSvcrRef>TEST-748-2</AcctSvcrRef>
   <NtryDtls><TxDtls><RltdPties><Dbtr><Pty><Nm>TEST Unbekannt</Nm></Pty></Dbtr></RltdPties>
    <RmtInf><Ustrd>Spende Kita</Ustrd></RmtInf></TxDtls></NtryDtls></Ntry>
 </Stmt></BkToCstmrStmt></Document>""".toByteArray()

    @Test fun walk() {
        val number = seed()
        runBlocking {
            val open = de.chc.rechnung.domain.OpenInvoiceList.load(app).single()
            BankImport.importCamt(app, camt("%.2f".format(java.util.Locale.ROOT, open.open), number))
        }
        startApp()

        // TF 111: one receipt, two VAT rates.
        goTo("Belege & Ausgaben")
        tap(compose.onAllNodesWithText("Beleg erfassen", useUnmergedTree = true)[0])
        waitForText("Foto oder PDF des Belegs")
        type(field("Lieferant / Geschäft"), "TEST Baumarkt Sommer")
        val link = text("Mehrere Steuersätze auf dem Beleg?")
        scrollTo(link); tap(link)
        waitForText("Doch nur ein Steuersatz")
        shot(n("N748_01_aufteilung"), 1, text("Doch nur ein Steuersatz"))
        tap(compose.onAllNodes(androidx.compose.ui.test.hasContentDescription("Zurück"))[0])

        // TF 113: statement lines → Kontoauszüge tab → review; card on Offene Posten.
        goTo("Belege & Ausgaben")
        tap(compose.onAllNodes(hasText("Kontoauszüge", substring = true))[0])
        waitForText("Zahlungseingänge aus dem Kontoauszug")
        shot(n("N748_04_kontoauszuege"), 4, text("Umsatz-Datei einlesen"))
        tap(compose.onNode(hasText("prüfen", substring = true) and hasClickAction()))
        waitForText("Zahlungseingänge prüfen")
        shot(n("N748_05_pruefen"), 5, text("Vorschlag: Rechnung", substring = true))
        tap(compose.onAllNodes(androidx.compose.ui.test.hasContentDescription("Zurück"))[0])
        goTo("Offene Posten")
        waitForText("Kontoauszug: 2 Zahlungen erkannt")
        shot(n("N748_06_offene_posten"), 6, text("Zahlungen prüfen"))
    }
}

/**
 * TF 112: the „Vorschlag“ card for a text PDF. Robolectric cannot draw a PDF preview (PdfRenderer), so the editor
 * refuses the hand-over here; the card is shown on its own with the real suggestion read from a TEST PDF.
 */
abstract class Guide748VorschlagWalk : Guide748BelegeBase() {
    @Test fun vorschlag() {
        seed()
        val sg = de.chc.rechnung.belege.text.DocumentTextSuggestions.suggest(app, textPdf())
        compose.setContent {
            RechnungTheme {
                androidx.compose.material3.Surface(androidx.compose.ui.Modifier.fillMaxSize()) {
                    androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(16.dp)) {
                        de.chc.rechnung.belege.ui.SuggestionCard(sg, onTake = {}, onDismiss = {})
                    }
                }
            }
        }
        waitForText("Vorschlag", substring = true)
        shot(n("N748_02_vorschlag"), 2, text("Übernehmen"))
    }
}

/** The CSV column dialog (an unknown bank), shown by the „Teilen“ entry point [BankStatementImport]. */
abstract class Guide748CsvWalk : Guide748BelegeBase() {
    @Test fun csvMapping() {
        val number = seed()
        val open = runBlocking { de.chc.rechnung.domain.OpenInvoiceList.load(app).single().open }
        val amount = "%.2f".format(java.util.Locale.GERMANY, open)
        val csv = File(app.cacheDir, "TEST-umsaetze.csv").apply {
            writeText("\"Buchungstag\";\"Verwendungszweck\";\"Beguenstigter/Zahlungspflichtiger\";\"IBAN\";\"Betrag\"\n" +
                "\"05.12.26\";\"RE $number\";\"TEST Maria Beispiel\";\"DE00TEST0000000001\";\"$amount\"\n")
        }
        // Phone: drop-downs inside a dialog never settle under Robolectric on a narrow screen, so the phone shows the
        // second visit of a known bank (no question); the tablet shows the column dialog.
        if (phone) runBlocking {
            val parsed = BankImport.parseCsv(csv.readBytes())
            BankImport.rememberMapping(app, parsed, BankImport.guessMapping(parsed.header)!!)
        }
        compose.setContent { RechnungTheme { androidx.compose.material3.Surface(androidx.compose.ui.Modifier.fillMaxSize()) { BankStatementImport(Uri.fromFile(csv), onClose = {}) } } }
        if (!phone) {
            waitForText("Spalten der CSV-Datei")
            shot(n("N748_07_csv_spalten"), 7)
            tap(text("Einlesen"))
        }
        waitForText("Zahlungseingänge prüfen")
        shot(n("N748_08_csv_eingelesen"), 8, text("1 neue Buchung eingelesen.", substring = true))
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class Guide748BelegeTabletTest : Guide748BelegeWalk() { override val phone = false }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h740dp-xhdpi")
class Guide748BelegePhoneTest : Guide748BelegeWalk() { override val phone = true }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class Guide748VorschlagTabletTest : Guide748VorschlagWalk() { override val phone = false }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h740dp-xhdpi")
class Guide748VorschlagPhoneTest : Guide748VorschlagWalk() { override val phone = true }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1333dp-h800dp-land-hdpi")
class Guide748CsvTabletTest : Guide748CsvWalk() { override val phone = false }

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h740dp-xhdpi")
class Guide748CsvPhoneTest : Guide748CsvWalk() { override val phone = true }
