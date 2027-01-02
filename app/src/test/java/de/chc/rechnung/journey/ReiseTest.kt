package de.chc.rechnung.journey

import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.MainActivity
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.ui.legal.LegalTexts
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The test journey for testers, played against the real app from the first start on. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h2400dp-xhdpi")
class ReiseTest {
    @get:Rule val rule = createMainThreadAndroidComposeRule<MainActivity>()
    private val j by lazy { Journey(rule) }

    @Test
    fun theJourneyMatchesTheWrittenChapters() {
        chapter1()
        chapter2()
        chapter3()
    }

    private fun chapter1() {
        // R 1.1
        j.rest()
        listOf(LegalTexts.CONFIRM_BUSINESS, LegalTexts.CONFIRM_TERMS, LegalTexts.CONFIRM_RESPONSIBILITY).forEach { j.tap(it) }
        j.tap("Weiter")
        j.tap("Einrichtung beginnen")
        j.type("Ihr Beruf oder Ihre Branche", "Brennholz")
        j.tap("Brennholz & Heizmaterial")
        j.tap("Ja – ich bin umsatzsteuerbefreit")
        j.tap("ich arbeite allein", substring = true)
        j.tap("Paket übernehmen")
        j.tap("Fertig")
        j.tap("Überspringen")
        j.see("Üben")
        j.tap("Weiter zum Einrichten")
        j.see("Ihre Firmendaten")

        // R 1.2
        j.tap("Firmendaten eintragen")
        j.type("Firmen-/Freiberuflername", "TEST Brennholz Ahrens")
        j.type("Straße", "Bahnhofstraße")
        j.type("Nr. *", "4")
        j.type("PLZ *", "38462")
        j.type("Ort *", "Grafhorst")
        j.type("Steuernummer", "19/123/45678")
        j.tap("Speichern")
        j.see("Datensatz ist vollständig.")
        j.icon("Zurück")
        j.tap("Fertig – Kontor ist eingerichtet")
        j.see("Neue Rechnung")
        j.see("TEST Brennholz Ahrens")

        // R 1.3
        j.tap("Kunden")
        j.tap("Ersten Kunden anlegen")
        newCustomer("TEST Mirko")
        j.icon("Neuer Kunde")
        newCustomer("TEST Janko")
        j.see("2 Kunden · offen gesamt 0,00 €")
        j.see("Nr. 10001")
        j.see("Nr. 10002")

        // R 1.4
        j.tap("Mehr")
        j.tap("Artikel & Leistungen")
        j.type("Preis", "90", index = 6) // Buche, luftgetrocknet
        j.type("Preis", "110", index = 12) // Eiche, kammergetrocknet (the filled 90 field no longer matches)
        price("Anzündholz", "6")
        price("Lieferung bis 25 km", "25")
        j.see("6,00 € netto / Sack")
        j.see("25,00 € netto / pauschal")
        j.see("noch ohne Preis: 16")

        // R 1.5
        j.tap("Rechnungen")
        j.tap("Rechnungen schreiben", substring = true)
        j.see("Noch keine Rechnung angelegt.")
        j.proveChapter(1)
    }

    private fun chapter2() {
        // R 2.1
        j.tap("Start")
        writeInvoice("TEST Mirko", "Buche · luftgetrocknet", "3")
        j.see("Gesamt: 295,00 €")
        j.see("Bar bei Lieferung")
        // R 2.2
        finishInvoice()
        j.see("-001")
        j.see("Offen: 295,00 €")
        // R 2.3
        j.tap("295,00 € bar erhalten")
        j.see("Bezahlt: 295,00 €")
        j.see("Vollständig bezahlt")
        // R 2.4
        j.tap("Kunden")
        j.see("2 Kunden · offen gesamt 0,00 €")
        j.proveChapter(2)
    }

    private fun chapter3() {
        // R 3.1
        j.tap("Start")
        writeInvoice("TEST Janko", "Eiche · kammergetrocknet", "6")
        j.see("Gesamt: 685,00 €")
        // R 3.2
        j.tap("Zahlungsziel", substring = true)
        j.tap("In X Tagen")
        j.tap("Anzahl Raten", substring = true)
        j.tap("2 Raten")
        j.see("342,50 €")
        finishInvoice()
        j.see("-002")
        j.see("Offen: 685,00 €")
        j.see("noch 342,50 € · offen")
        // R 3.3
        j.tap("+ Zahlung erfassen")
        j.type("Betrag (€)", "200")
        j.tap("Speichern")
        j.see("Bezahlt: 200,00 €")
        j.see("Offen: 485,00 €")
        j.see("noch 142,50 € von 342,50 €")
        // R 3.4
        j.tap("Kunden")
        j.see("Offen: 485,00 €")
        j.tap("Geld")
        j.tap("Offene Posten", substring = true)
        j.see("Noch nicht fällig")
        j.see("485,00 €")
        // R 3.5
        j.tap("Mehr")
        j.tap("Firmendaten & Steuer")
        j.see("bisher: 980 €")
        j.proveChapter(3)
    }

    /** One firewood line and the delivery, both from the catalog. */
    private fun writeInvoice(customer: String, wood: String, quantity: String) {
        j.tap("Neue Rechnung")
        j.tap("Kunde auswählen")
        j.tap(customer, substring = true)
        j.tap("Aus Katalog")
        j.tap(wood, substring = true)
        j.type("Menge", quantity)
        j.tap("Aus Katalog")
        j.tap("Lieferung bis 25 km", substring = true)
    }

    private fun finishInvoice() {
        j.tap("Rechnung abschließen (Nummer vergeben)")
        j.see("Rechnung abschließen?")
        j.tap("Abschließen")
        j.see("Zahlungen")
    }

    private fun newCustomer(name: String) {
        j.type("Name", name)
        j.type("Straße", "Dorfstraße")
        j.type("Nr.", "12")
        j.type("PLZ", "38461")
        j.type("Ort", "Danndorf")
        j.tap("Speichern")
    }

    private fun price(article: String, value: String) {
        j.tap(article, substring = true)
        j.type("Preis netto", value)
        j.tap("Speichern")
    }
}
