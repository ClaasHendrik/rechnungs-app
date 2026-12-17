package de.chc.rechnung.pakete

import de.chc.rechnung.data.PaymentTerms
import de.chc.rechnung.data.TaxRateType

/**
 * The industry packages built into this version of the app. Launch set (S2, confirmed by the main session 17.12.):
 * neutral + P2 Handwerk + P1 Brennholz. Content follows the specs in docs/branchenpakete
 * (P2: CHC-KON-M11-P2-Handwerk-261209-v1); all texts German, no real prices.
 */
object PaketKatalog {

    // Shared question: does the business speak as „ich“ or „wir“ in its texts? Decides the variant of every text block.
    private const val FORM = "form"
    private val formQuestion = SetupFrage(
        id = FORM,
        text = "Wie sprechen Ihre Angebote und Rechnungen von Ihrem Betrieb?",
        options = listOf(SetupFrage.Option("ich", "„Ich“ (ich arbeite allein)"), SetupFrage.Option("wir", "„Wir“ (Betrieb mit Mitarbeitern)")),
        default = "wir"
    )
    private val ich: (Antworten) -> Boolean = { it[FORM] == "ich" }
    private val wir: (Antworten) -> Boolean = { it[FORM] != "ich" }

    /** Q1 of every package (spec 8.1): must be answered, there is no safe default. */
    const val KU = "ku"
    private val kuQuestion = SetupFrage(
        id = KU,
        text = "Sind Sie Kleinunternehmer nach § 19 UStG?",
        options = listOf(SetupFrage.Option("ja", "Ja – ich berechne keine Umsatzsteuer"), SetupFrage.Option("nein", "Nein – ich berechne Umsatzsteuer")),
        default = null,
        help = "Wenn Sie unsicher sind, fragen Sie Ihren Steuerberater. Sie können das später unter Einstellungen ändern."
    )

    val NEUTRAL = Branchenpaket(
        id = "de.coors.kontor.paket.neutral",
        name = "Allgemein (ohne Branche)",
        shortText = "Neutrale Texte und Warengruppen für jeden Betrieb – passt immer, wenn keine Branche zutrifft.",
        version = "1.0.0",
        rechtsstand = null,
        keywords = listOf("allgemein", "neutral", "sonstiges", "andere", "dienstleistung", "dienstleister", "selbstständig", "selbststaendig",
            "freiberufler", "freelancer", "nebengewerbe", "kleingewerbe", "händler", "handel", "verkauf", "einzelunternehmen"),
        questions = listOf(kuQuestion, formQuestion),
        units = listOf("Stück", "Stunde", "pauschal"),
        catalogGroups = listOf("Dienstleistung", "Lieferung"),
        texts = listOf(
            Textbaustein("N-01", TextZiel.INVOICE_INTRO, "Für meine Leistungen berechne ich Ihnen:", showIf = ich),
            Textbaustein("N-01", TextZiel.INVOICE_INTRO, "Für unsere Leistungen berechnen wir Ihnen:", showIf = wir),
            Textbaustein("N-02", TextZiel.INVOICE_CLOSING, "Vielen Dank für Ihren Auftrag."),
            Textbaustein("N-03", TextZiel.OFFER_INTRO, "Vielen Dank für Ihre Anfrage. Gerne biete ich Ihnen Folgendes an:", showIf = ich),
            Textbaustein("N-03", TextZiel.OFFER_INTRO, "Vielen Dank für Ihre Anfrage. Gerne bieten wir Ihnen Folgendes an:", showIf = wir),
            Textbaustein("N-04", TextZiel.OFFER_CLOSING, "Dieses Angebot ist unverbindlich und bis zum angegebenen Datum gültig.\nÜber Ihren Auftrag würde ich mich freuen.", showIf = ich),
            Textbaustein("N-04", TextZiel.OFFER_CLOSING, "Dieses Angebot ist unverbindlich und bis zum angegebenen Datum gültig.\nÜber Ihren Auftrag würden wir uns freuen.", showIf = wir)
        ),
        customers = Kundenvorgaben(paymentTermsDays = 14),
        practice = Uebungsdaten(listOf(
            UebungsKunde("TEST Familie Beispiel", street = "Musterweg", houseNumber = "1", postalCode = "10115", city = "Berlin"),
            UebungsKunde("TEST Muster GmbH", business = true, street = "Hauptstraße", houseNumber = "10", postalCode = "50667", city = "Köln")
        ), documents = listOf(
            UebungsBeleg(UebungsBeleg.Art.RECHNUNG, "TEST Familie Beispiel", listOf(
                UebungsPosition("Beratung", 2.0, "Stunde", 60.0),
                UebungsPosition("Anfahrt", 1.0, "pauschal", 20.0)
            )),
            UebungsBeleg(UebungsBeleg.Art.ANGEBOT, "TEST Muster GmbH", listOf(
                UebungsPosition("Leistung laut Absprache", 1.0, "pauschal", 450.0),
                UebungsPosition("Material", 10.0, "Stück", 12.5)
            ))
        ))
    )

    // --- P2 Handwerk -----------------------------------------------------------------------------------------------
    private const val GEWERK = "gewerk"
    private const val SUB = "sub13b"
    private const val PRIVAT = "privat"
    private const val ANFAHRT = "anfahrt"
    private fun gewerk(vararg ids: String): (Antworten) -> Boolean = { it[GEWERK] in ids }

    val HANDWERK = Branchenpaket(
        id = "de.coors.kontor.paket.handwerk",
        name = "Handwerk & Bau",
        shortText = "Für Ausbau- und Bauhandwerk: Angebot, Aufmaß, Abschläge, Arbeitskosten für Privatkunden und § 13b.",
        version = "1.0.0",
        rechtsstand = null,
        keywords = listOf("handwerk", "handwerker", "handwerksbetrieb", "meisterbetrieb", "elektro", "elektriker", "elektroinstallateur",
            "elektroinstallation", "elektrotechnik", "maler", "lackierer", "anstreicher", "malerbetrieb", "tapezierer", "sanitär", "sanitaer",
            "heizung", "installateur", "klempner", "shk", "gas wasser", "tischler", "schreiner", "möbelbau", "fliesen", "fliesenleger",
            "bodenleger", "trockenbau", "trockenbauer", "maurer", "bau", "baustelle", "renovierung", "sanierung", "ausbau", "montage",
            "photovoltaik", "solar", "dachdecker", "dach", "zimmerer", "zimmerei", "holzbau", "glaser", "raumausstatter", "betonbauer", "beton",
            "rohbau", "hochbau", "bauunternehmen", "bauunternehmer", "gerüstbau", "straßenbau", "estrich", "abbruch"),
        questions = listOf(
            kuQuestion,
            SetupFrage(GEWERK, "Welches Gewerk?", listOf(
                SetupFrage.Option("elektro", "Elektro"), SetupFrage.Option("shk", "Sanitär / Heizung"),
                SetupFrage.Option("maler", "Maler & Lackierer"), SetupFrage.Option("tischler", "Tischler / Schreiner"),
                SetupFrage.Option("fliesen", "Fliesen"), SetupFrage.Option("maurer", "Maurer & Beton"),
                SetupFrage.Option("zimmerer", "Zimmerer"), SetupFrage.Option("dachdecker", "Dachdecker"),
                SetupFrage.Option("anderes", "Anderes Gewerk")
            ), default = "anderes", help = "Für die genannten Gewerke außer Fliesen legt das Paket typische Artikel an. Für Fliesen und andere Gewerke folgen die Listen mit einem Update."),
            SetupFrage(SUB, "Arbeiten Sie als Subunternehmer für andere Baufirmen?", listOf(
                SetupFrage.Option("nein", "Nein"), SetupFrage.Option("ja", "Ja")
            ), default = "nein", help = "Dann schuldet oft der Auftraggeber die Umsatzsteuer (§ 13b UStG). Den Steuersatz „Reverse Charge“ wählen Sie je Rechnung.",
                showIf = { it[KU] == "nein" }),
            SetupFrage(PRIVAT, "Haben Sie Privatkunden (Hausbesitzer, Mieter)?", listOf(
                SetupFrage.Option("ja", "Ja"), SetupFrage.Option("nein", "Nein")
            ), default = "ja", help = "Privatkunden können Arbeitskosten von der Steuer absetzen. Dafür stehen Arbeitszeit, Anfahrt und Material getrennt auf der Rechnung."),
            SetupFrage(ANFAHRT, "Wie berechnen Sie die Anfahrt?", listOf(
                SetupFrage.Option("pauschal", "Pauschal"), SetupFrage.Option("zonen", "Nach Zonen (1–3)"), SetupFrage.Option("keine", "Gar nicht")
            ), default = "pauschal"),
            formQuestion
        ),
        units = listOf("Stunde", "Stück", "m", "m²", "m³", "t", "pauschal", "Tag"),
        catalogGroups = listOf("Arbeitszeit", "Material", "Anfahrt", "Entsorgung", "Fremdleistung"),
        items = listOf(
            // All trades (part 4). Labour rates come from the price table (part 3, provisional): one entry per role for now.
            PaketArtikel("Arbeitszeit Meister", "Stunde", "Arbeitszeit", practicePrice = 65.0),
            PaketArtikel("Arbeitszeit Geselle", "Stunde", "Arbeitszeit", practicePrice = 52.0),
            PaketArtikel("Arbeitszeit Helfer", "Stunde", "Arbeitszeit", practicePrice = 38.0),
            // Claas 17.12.: apprentice hours as a fourth role (P2 decision 5).
            PaketArtikel("Arbeitszeit Auszubildender", "Stunde", "Arbeitszeit"),
            PaketArtikel("Anfahrtspauschale", "pauschal", "Anfahrt", practicePrice = 35.0, showIf = { it[ANFAHRT] == "pauschal" }),
            PaketArtikel("Anfahrt Zone 1", "pauschal", "Anfahrt", showIf = { it[ANFAHRT] == "zonen" }),
            PaketArtikel("Anfahrt Zone 2", "pauschal", "Anfahrt", showIf = { it[ANFAHRT] == "zonen" }),
            PaketArtikel("Anfahrt Zone 3", "pauschal", "Anfahrt", showIf = { it[ANFAHRT] == "zonen" }),
            PaketArtikel("Kleinmaterial", "pauschal", "Material", practicePrice = 15.0),
            PaketArtikel("Material laut Aufstellung", "pauschal", "Material"),
            PaketArtikel("Entsorgung", "pauschal", "Entsorgung", practicePrice = 25.0),
            PaketArtikel("Fremdleistung", "pauschal", "Fremdleistung"),
            // Elektro
            PaketArtikel("Steckdose setzen", "Stück", "Elektroinstallation", practicePrice = 28.0, showIf = gewerk("elektro")),
            PaketArtikel("Schalter setzen", "Stück", "Elektroinstallation", showIf = gewerk("elektro")),
            PaketArtikel("Leitung verlegen", "m", "Elektroinstallation", practicePrice = 12.0, showIf = gewerk("elektro")),
            PaketArtikel("Sicherungsautomat tauschen", "Stück", "Elektroinstallation", practicePrice = 45.0, showIf = gewerk("elektro")),
            PaketArtikel("FI-Schutzschalter einbauen", "Stück", "Elektroinstallation", showIf = gewerk("elektro")),
            PaketArtikel("Leuchte montieren", "Stück", "Elektroinstallation", showIf = gewerk("elektro")),
            PaketArtikel("E-Check / Prüfung nach DGUV V3", "pauschal", "Elektroinstallation", showIf = gewerk("elektro")),
            PaketArtikel("Photovoltaik-Anlage", "pauschal", "Elektroinstallation", showIf = gewerk("elektro"), needsCheck = "P2-7"),
            // Sanitär / Heizung – priority-one trade (Claas 17.12.); draft list, to be reviewed by someone from the trade.
            PaketArtikel("Wartung Gasheizung", "pauschal", "Sanitär & Heizung", showIf = gewerk("shk")),
            PaketArtikel("Wartung Ölheizung", "pauschal", "Sanitär & Heizung", showIf = gewerk("shk")),
            PaketArtikel("Hydraulischer Abgleich", "pauschal", "Sanitär & Heizung", showIf = gewerk("shk")),
            PaketArtikel("Heizkörper montieren", "Stück", "Sanitär & Heizung", showIf = gewerk("shk")),
            PaketArtikel("Thermostatkopf / Heizkörperventil tauschen", "Stück", "Sanitär & Heizung", showIf = gewerk("shk")),
            PaketArtikel("Rohrleitung verlegen", "m", "Sanitär & Heizung", showIf = gewerk("shk")),
            PaketArtikel("WC montieren", "Stück", "Sanitär & Heizung", showIf = gewerk("shk")),
            PaketArtikel("Waschtisch montieren", "Stück", "Sanitär & Heizung", showIf = gewerk("shk")),
            PaketArtikel("Armatur montieren", "Stück", "Sanitär & Heizung", showIf = gewerk("shk")),
            PaketArtikel("Verstopfung beseitigen", "pauschal", "Sanitär & Heizung", showIf = gewerk("shk")),
            PaketArtikel("Notdienstpauschale", "pauschal", "Sanitär & Heizung", showIf = gewerk("shk")),
            // Tischler / Schreiner – priority-one trade (Claas 17.12.); draft list, to be reviewed by someone from the trade.
            PaketArtikel("Innentür einbauen", "Stück", "Tischlerarbeiten", showIf = gewerk("tischler")),
            PaketArtikel("Türzarge einbauen", "Stück", "Tischlerarbeiten", showIf = gewerk("tischler")),
            PaketArtikel("Fenster einstellen", "Stück", "Tischlerarbeiten", showIf = gewerk("tischler")),
            PaketArtikel("Schloss / Beschlag tauschen", "Stück", "Tischlerarbeiten", showIf = gewerk("tischler")),
            PaketArtikel("Arbeitsplatte zuschneiden und montieren", "m", "Tischlerarbeiten", showIf = gewerk("tischler")),
            PaketArtikel("Sockelleiste montieren", "m", "Tischlerarbeiten", showIf = gewerk("tischler")),
            PaketArtikel("Dielen / Parkett verlegen", "m²", "Tischlerarbeiten", showIf = gewerk("tischler")),
            PaketArtikel("Einbauschrank nach Maß", "pauschal", "Tischlerarbeiten", showIf = gewerk("tischler")),
            PaketArtikel("Möbel nach Maß", "pauschal", "Tischlerarbeiten", showIf = gewerk("tischler")),
            // Bau (Claas 17.12.: package widened to „Handwerk & Bau“); draft lists, to be reviewed by someone from each trade.
            PaketArtikel("Gerüst stellen und vorhalten", "m²", "Baustelle", showIf = gewerk("maurer", "zimmerer", "dachdecker")),
            PaketArtikel("Container stellen", "Stück", "Entsorgung", showIf = gewerk("maurer", "zimmerer", "dachdecker")),
            PaketArtikel("Bauschutt entsorgen", "t", "Entsorgung", showIf = gewerk("maurer", "dachdecker")),
            PaketArtikel("Mauerwerk erstellen", "m²", "Maurer- und Betonarbeiten", showIf = gewerk("maurer")),
            PaketArtikel("Fundament herstellen", "m³", "Maurer- und Betonarbeiten", showIf = gewerk("maurer")),
            PaketArtikel("Beton einbringen", "m³", "Maurer- und Betonarbeiten", showIf = gewerk("maurer")),
            PaketArtikel("Wanddurchbruch herstellen", "Stück", "Maurer- und Betonarbeiten", showIf = gewerk("maurer")),
            PaketArtikel("Innenputz aufbringen", "m²", "Maurer- und Betonarbeiten", showIf = gewerk("maurer")),
            PaketArtikel("Abbrucharbeiten", "Stunde", "Maurer- und Betonarbeiten", showIf = gewerk("maurer")),
            PaketArtikel("Dachstuhl erstellen", "m²", "Zimmerarbeiten", showIf = gewerk("zimmerer")),
            PaketArtikel("Holzbalken einbauen", "m", "Zimmerarbeiten", showIf = gewerk("zimmerer")),
            PaketArtikel("Holzrahmenwand erstellen", "m²", "Zimmerarbeiten", showIf = gewerk("zimmerer")),
            PaketArtikel("Dämmung einbauen", "m²", "Zimmerarbeiten", showIf = gewerk("zimmerer")),
            PaketArtikel("Carport errichten", "pauschal", "Zimmerarbeiten", showIf = gewerk("zimmerer")),
            PaketArtikel("Kranstunde", "Stunde", "Zimmerarbeiten", showIf = gewerk("zimmerer")),
            PaketArtikel("Dach eindecken", "m²", "Dacharbeiten", showIf = gewerk("dachdecker")),
            PaketArtikel("Dachrinne montieren", "m", "Dacharbeiten", showIf = gewerk("dachdecker")),
            PaketArtikel("Fallrohr montieren", "m", "Dacharbeiten", showIf = gewerk("dachdecker")),
            PaketArtikel("Dachfenster einbauen", "Stück", "Dacharbeiten", showIf = gewerk("dachdecker")),
            PaketArtikel("Dachreparatur", "pauschal", "Dacharbeiten", showIf = gewerk("dachdecker")),
            PaketArtikel("Dach dämmen", "m²", "Dacharbeiten", showIf = gewerk("dachdecker")),
            // Maler & Lackierer
            PaketArtikel("Wand streichen", "m²", "Malerarbeiten", practicePrice = 9.5, showIf = gewerk("maler")),
            PaketArtikel("Decke streichen", "m²", "Malerarbeiten", practicePrice = 11.0, showIf = gewerk("maler")),
            PaketArtikel("Abkleben / Abdecken", "m", "Malerarbeiten", practicePrice = 2.2, showIf = gewerk("maler")),
            PaketArtikel("Spachteln", "m²", "Malerarbeiten", showIf = gewerk("maler")),
            PaketArtikel("Tapezieren", "m²", "Malerarbeiten", showIf = gewerk("maler")),
            PaketArtikel("Tür lackieren", "Stück", "Malerarbeiten", showIf = gewerk("maler")),
            PaketArtikel("Fassade streichen", "m²", "Malerarbeiten", showIf = gewerk("maler"))
        ),
        texts = listOf(
            Textbaustein("TB-01", TextZiel.INVOICE_INTRO, "Für die ausgeführten Arbeiten erlauben wir uns zu berechnen:", showIf = wir),
            Textbaustein("TB-01", TextZiel.INVOICE_INTRO, "Für die ausgeführten Arbeiten erlaube ich mir zu berechnen:", showIf = ich),
            Textbaustein("TB-02", TextZiel.OFFER_INTRO, "Gerne bieten wir Ihnen die folgenden Arbeiten an:", showIf = wir),
            Textbaustein("TB-02", TextZiel.OFFER_INTRO, "Gerne biete ich Ihnen die folgenden Arbeiten an:", showIf = ich),
            Textbaustein("TB-03", TextZiel.OFFER_CLOSING, "Dieses Angebot gilt 30 Tage ab Datum."),
            Textbaustein("TB-05", TextZiel.NOTE, "Bei Zahlung innerhalb von 7 Tagen gewähren wir 2 % Skonto."),
            Textbaustein("TB-07", TextZiel.NOTE, "In diesem Rechnungsbetrag sind Arbeits- und Fahrtkosten von {Betrag} € (inkl. USt.) enthalten.", needsCheck = "P2-4",
                showIf = { it[PRIVAT] == "ja" }),
            Textbaustein("TB-08", TextZiel.NOTE, "Sie sind gesetzlich verpflichtet, diese Rechnung zwei Jahre lang aufzubewahren.", needsCheck = "P2-5",
                showIf = { it[PRIVAT] == "ja" }),
            Textbaustein("TB-09", TextZiel.NOTE, "Steuerschuldnerschaft des Leistungsempfängers (§13b UStG).", needsCheck = "P2-2", showIf = { it[SUB] == "ja" }),
            Textbaustein("TB-10", TextZiel.NOTE, "Eine Freistellungsbescheinigung nach § 48b EStG liegt Ihnen vor.", needsCheck = "P2-6", showIf = { it[SUB] == "ja" }),
            Textbaustein("TB-12", TextZiel.NOTE, "Schlussrechnung für {Bauvorhaben}. Bereits gezahlte Abschläge sind abgezogen.", needsCheck = "P2-3"),
            Textbaustein("TB-14", TextZiel.INVOICE_CLOSING, "Vielen Dank für Ihren Auftrag.")
        ),
        documents = Dokumente(advanceInvoices = true, eInvoice = true, offerValidityDays = 30),
        customers = Kundenvorgaben(paymentTermsDays = 14),
        practice = Uebungsdaten(listOf(
            UebungsKunde("TEST Familie Sommer", street = "Lindenweg", houseNumber = "4", postalCode = "68519", city = "Viernheim"),
            UebungsKunde("TEST Bau GmbH", business = true, street = "Industriestraße", houseNumber = "22", postalCode = "68167", city = "Mannheim"),
            UebungsKunde("TEST Hausverwaltung Ost GmbH", business = true, street = "Ostring", houseNumber = "7", postalCode = "69115", city = "Heidelberg")
        ), documents = listOf(
            // P2-TC1: the offer the story converts into the invoice (netto 761,00 · USt. 144,59 · brutto 905,59).
            UebungsBeleg(UebungsBeleg.Art.ANGEBOT, "TEST Familie Sommer", listOf(
                UebungsPosition("Wand streichen", 42.0, "m²", 9.5),
                UebungsPosition("Arbeitszeit Geselle", 6.0, "Stunde", 52.0),
                UebungsPosition("Anfahrtspauschale", 1.0, "pauschal", 35.0),
                UebungsPosition("Kleinmaterial", 1.0, "pauschal", 15.0)
            )),
            UebungsBeleg(UebungsBeleg.Art.RECHNUNG, "TEST Hausverwaltung Ost GmbH", listOf(
                UebungsPosition("Arbeitszeit Geselle", 3.0, "Stunde", 52.0),
                UebungsPosition("Kleinmaterial", 1.0, "pauschal", 15.0),
                UebungsPosition("Anfahrtspauschale", 1.0, "pauschal", 35.0)
            ))
        )),
        walkthrough = mapOf(
            "angebot" to "Ein Angebot schreiben Sie wie eine Rechnung. Sagt der Kunde zu, machen Sie mit einem Tipp eine Rechnung daraus und passen nach dem Aufmaß nur noch die Mengen an.",
            "rechnung" to "Kunde wählen, Arbeitszeit und Material getrennt hinzufügen, prüfen. Bei größeren Aufträgen schreiben Sie Abschlags- und Schlussrechnungen."
        ),
        checks = listOf(
            Pruefpunkt("P2-1", "Regelsteuersatz 19 % für Arbeitszeit, Material, Anfahrt, Entsorgung im Handwerk – Ausnahmen?", "§ 12 UStG"),
            Pruefpunkt("P2-2", "§ 13b bei Bauleistungen: Voraussetzungen beim Kunden, Nachweis (USt 1 TG), Maler- und Elektroarbeiten im Bestand; Wortlaut des Hinweises", "§ 13b Abs. 2 Nr. 4, Abs. 5; § 14a Abs. 5 UStG"),
            Pruefpunkt("P2-3", "Abschlags- und Schlussrechnung: Pflichtangaben, Abzug der Abschläge samt Umsatzsteuer", "§ 14 Abs. 5 UStG; § 632a BGB"),
            Pruefpunkt("P2-4", "§ 35a EStG: Angaben auf der Rechnung, Barzahlung schädlich?, Wortlaut des Hinweises", "§ 35a EStG, BMF-Schreiben"),
            Pruefpunkt("P2-5", "Privatkunden, Leistungen an einem Grundstück: Rechnung binnen sechs Monaten; Wortlaut des Aufbewahrungshinweises", "§ 14 Abs. 2 Nr. 1, Abs. 4 Nr. 9 UStG"),
            Pruefpunkt("P2-6", "Bauabzugsteuer und Freistellungsbescheinigung: Hinweis auf der Rechnung sinnvoll oder nötig?", "§§ 48, 48b EStG"),
            Pruefpunkt("P2-7", "Photovoltaik: 0 % für Lieferung und Installation, Voraussetzungen und Hinweis", "§ 12 Abs. 3 UStG"),
            Pruefpunkt("P2-8", "Kostenvoranschlag vs. Angebot; zulässige Überschreitung", "§ 649 BGB"),
            Pruefpunkt("P2-9", "E-Rechnung an Geschäftskunden: ab wann Pflicht; Kleinunternehmer ausgenommen?", "§ 14 UStG, BMF-Schreiben"),
            Pruefpunkt("P2-10", "Hinweis bei Kleinunternehmern nach der Reform 2025", "§ 19 UStG, § 34a UStDV"),
            Pruefpunkt("P2-11", "Abrechnung „je angefangene 15 Minuten“ zulässig?", "BGB, AGB-Recht")
        ),
        limits = listOf(
            "Hinweise je Rechnung (Arbeitskosten, Aufbewahrung, § 13b, Freistellung) kommen, sobald die App einen Hinweis je Rechnung drucken kann und die Fachleute den Wortlaut geprüft haben.",
            "Leistungszeitraum von–bis: noch nicht in der App, bitte im Text der Position angeben.",
            "Artikelliste für Fliesen folgt mit einem Update."
        )
    )

    // --- P1 Brennholz (spec CHC-KON-M11-P1-Brennholz-261208-v2) -----------------------------------------------------
    // Decision S3: no VAT rate is preset. Businesses that charge VAT pick 7 % or 19 % per group at setup; the help text
    // says the expert check (P1-1 … P1-4) is still open. Kleinunternehmer are not asked; their rate is irrelevant until
    // they switch, and then the existing F14 card („7 % für Brennholz?“) asks once.
    const val SORTIMENT = "sortiment"
    private const val LIEFERN = "liefern"
    private const val ZAHLUNG = "zahlung"
    const val UST_HOLZ = "ust_holz"
    private const val UST_BRIKETT = "ust_brikett"
    private const val UST_LIEFERUNG = "ust_lieferung"
    private const val UST_DIENST = "ust_dienst"
    private fun sells(option: String): (Antworten) -> Boolean = { it.has(SORTIMENT, option) }
    private val vatAsked: (Antworten) -> Boolean = { it[KU] == "nein" }
    private val rateOptions = listOf(SetupFrage.Option("7", "7 %"), SetupFrage.Option("19", "19 %"))
    private const val RATE_HELP = "Der Satz wird gerade von Fachleuten geprüft. Bis dahin entscheiden Sie selbst – im Zweifel fragen Sie Ihren Steuerberater. Sie können den Satz später bei jedem Artikel ändern."
    private fun rateQuestion(id: String, text: String, showIf: (Antworten) -> Boolean = vatAsked) =
        SetupFrage(id, text, rateOptions, default = null, help = RATE_HELP, showIf = showIf)

    val BRENNHOLZ = Branchenpaket(
        id = "de.coors.kontor.paket.brennholz",
        name = "Brennholz & Heizmaterial",
        shortText = "Für den Verkauf von Brennholz, Anzündholz und Briketts – mit Preistabelle nach Holzart, Trocknung und Lieferung.",
        version = "1.0.0",
        rechtsstand = null,
        keywords = listOf("brennholz", "feuerholz", "kaminholz", "ofenholz", "scheitholz", "holzhandel", "holzhändler", "brennholzhandel",
            "brennholzverkauf", "anzündholz", "anzuendholz", "briketts", "holzbriketts", "pellets", "holzpellets", "heizmaterial", "forst",
            "forstwirt", "forstbetrieb", "waldbesitzer", "wald", "landwirt", "landwirtschaft", "holz"),
        questions = listOf(
            kuQuestion,
            SetupFrage(SORTIMENT, "Was verkaufen Sie außer Brennholz?", listOf(
                SetupFrage.Option("anzuend", "Anzündholz"), SetupFrage.Option("briketts", "Holzbriketts"),
                SetupFrage.Option("pellets", "Holzpellets"), SetupFrage.Option("dienst", "Arbeiten beim Kunden (Sägen, Stapeln)")
            ), default = "anzuend,dienst", multi = true),
            SetupFrage(LIEFERN, "Liefern Sie aus?", listOf(SetupFrage.Option("ja", "Ja"), SetupFrage.Option("nein", "Nein, nur Abholung")), default = "ja"),
            SetupFrage(ZAHLUNG, "Wie bezahlen Ihre Kunden meistens?", listOf(
                SetupFrage.Option("bar", "Bar bei Lieferung oder Abholung"), SetupFrage.Option("ueberweisung", "Per Überweisung")
            ), default = "bar"),
            rateQuestion(UST_HOLZ, "Umsatzsteuer für Brennholz und Anzündholz?"),
            rateQuestion(UST_BRIKETT, "Umsatzsteuer für Holzbriketts und Pellets?") { vatAsked(it) && (sells("briketts")(it) || sells("pellets")(it)) },
            rateQuestion(UST_LIEFERUNG, "Umsatzsteuer für die Lieferung?") { vatAsked(it) && it[LIEFERN] != "nein" },
            rateQuestion(UST_DIENST, "Umsatzsteuer für Sägen und Stapeln beim Kunden?") { vatAsked(it) && sells("dienst")(it) },
            formQuestion
        ),
        units = listOf("Ster", "Raummeter", "Schüttraummeter", "Festmeter", "Sack", "Paket", "Palette", "Stunde", "pauschal", "Stück"),
        catalogGroups = listOf("Brennholz", "Anzünden & Briketts", "Lieferung", "Dienstleistung"),
        items = listOf(
            PaketArtikel("Anzündholz", "Sack", "Anzünden & Briketts", TaxRateType.REDUCED, practicePrice = 6.0, showIf = sells("anzuend"), taxFrom = UST_HOLZ),
            PaketArtikel("Holzbriketts (Paket)", "Paket", "Anzünden & Briketts", TaxRateType.REDUCED, practicePrice = 4.5, showIf = sells("briketts"), taxFrom = UST_BRIKETT),
            PaketArtikel("Holzbriketts (Palette)", "Palette", "Anzünden & Briketts", TaxRateType.REDUCED, practicePrice = 290.0, showIf = sells("briketts"), taxFrom = UST_BRIKETT),
            PaketArtikel("Holzpellets", "Sack", "Anzünden & Briketts", TaxRateType.REDUCED, practicePrice = 7.0, showIf = sells("pellets"), taxFrom = UST_BRIKETT),
        ) + de.chc.rechnung.domain.Lieferzonen.ZONES.mapIndexed { i, zone ->
            PaketArtikel(zone, "pauschal", "Lieferung", TaxRateType.REDUCED, practicePrice = listOf(15.0, 25.0, 35.0, 45.0)[i],
                showIf = { it[LIEFERN] != "nein" }, taxFrom = UST_LIEFERUNG)
        } + listOf(
            PaketArtikel("Sägen vor Ort", "Stunde", "Dienstleistung", practicePrice = 45.0, showIf = sells("dienst"), taxFrom = UST_DIENST),
            PaketArtikel("Stapeln beim Kunden", "pauschal", "Dienstleistung", practicePrice = 30.0, showIf = sells("dienst"), taxFrom = UST_DIENST),
            PaketArtikel("Palettenpfand", "Stück", "Anzünden & Briketts", needsCheck = "P1-5", showIf = sells("briketts"))
        ),
        priceTables = listOf(PaketPreistabelle(
            name = "Brennholz",
            unit = "Ster",
            axes = listOf(
                "Holzart" to listOf("Buche", "Eiche", "Esche", "Birke", "Nadelholz", "Mischholz"),
                "Trocknungsgrad" to listOf("frisch", "luftgetrocknet", "kammergetrocknet")
            ),
            taxRate = TaxRateType.REDUCED,
            taxFrom = UST_HOLZ
        )),
        texts = listOf(
            Textbaustein("TB-01", TextZiel.INVOICE_INTRO, "Für geliefertes Holz berechne ich Ihnen wie folgt:", showIf = ich),
            Textbaustein("TB-02", TextZiel.INVOICE_INTRO, "Vielen Dank für Ihren Auftrag. Wir berechnen Ihnen wie folgt:", showIf = wir),
            Textbaustein("TB-04", TextZiel.NOTE, "Betrag bar erhalten.", showIf = { it[ZAHLUNG] == "bar" }),
            Textbaustein("TB-05", TextZiel.NOTE, "Bitte überweisen Sie den Betrag innerhalb von 14 Tagen.", showIf = { it[ZAHLUNG] == "ueberweisung" }),
            Textbaustein("TB-08", TextZiel.NOTE, "Gemäß § 19 UStG wird keine Umsatzsteuer berechnet.", needsCheck = "P1-6", showIf = { it[KU] == "ja" }),
            Textbaustein("TB-09", TextZiel.NOTE, "Mengenangabe in Raummeter (Ster), gesetzt.", needsCheck = "P1-9"),
            Textbaustein("TB-10", TextZiel.NOTE, "Restfeuchte bei Lieferung unter 20 %.", needsCheck = "P1-10"),
            Textbaustein("TB-11", TextZiel.NOTE, "Das Holz wurde beim Kunden gestapelt.", showIf = sells("dienst"))
        ),
        customersBy = { a ->
            if (a[ZAHLUNG] == "ueberweisung") Kundenvorgaben(paymentTermsDays = 14, paymentTerms = PaymentTerms.DAYS)
            else Kundenvorgaben(paymentTerms = PaymentTerms.CASH_ON_DELIVERY)
        },
        practice = Uebungsdaten(listOf(
            UebungsKunde("TEST Maria Beispiel", street = "Hauptstraße", houseNumber = "1", postalCode = "67471", city = "Elmstein"),
            UebungsKunde("TEST Familie Schneider", street = "Waldweg", houseNumber = "7", postalCode = "67468", city = "Frankenstein"),
            UebungsKunde("TEST Gasthof Zur Linde GmbH", business = true, street = "Dorfplatz", houseNumber = "3", postalCode = "67471", city = "Elmstein")
        ), documents = listOf(
            // P1-TC1: 2 Ster Buche luftgetrocknet + Lieferung Stufe 2 + 1 Sack Anzündholz = 211,00 € (Kleinunternehmer).
            UebungsBeleg(UebungsBeleg.Art.RECHNUNG, "TEST Maria Beispiel", listOf(
                UebungsPosition("Brennholz Buche, luftgetrocknet", 2.0, "Ster", 90.0, product = "Buche · luftgetrocknet",
                    taxRate = TaxRateType.REDUCED, taxFrom = UST_HOLZ),
                UebungsPosition(de.chc.rechnung.domain.Lieferzonen.ZONES[1], 1.0, "pauschal", 25.0, showIf = { it[LIEFERN] != "nein" },
                    taxRate = TaxRateType.REDUCED, taxFrom = UST_LIEFERUNG),
                UebungsPosition("Anzündholz", 1.0, "Sack", 6.0, showIf = sells("anzuend"), taxRate = TaxRateType.REDUCED, taxFrom = UST_HOLZ)
            )),
            UebungsBeleg(UebungsBeleg.Art.ANGEBOT, "TEST Gasthof Zur Linde GmbH", listOf(
                UebungsPosition("Brennholz Buche, kammergetrocknet", 10.0, "Ster", 110.0, product = "Buche · kammergetrocknet",
                    taxRate = TaxRateType.REDUCED, taxFrom = UST_HOLZ),
                UebungsPosition(de.chc.rechnung.domain.Lieferzonen.ZONES[2], 1.0, "pauschal", 35.0, showIf = { it[LIEFERN] != "nein" },
                    taxRate = TaxRateType.REDUCED, taxFrom = UST_LIEFERUNG),
                UebungsPosition("Holzbriketts (Palette)", 1.0, "Palette", 290.0, showIf = sells("briketts"), taxRate = TaxRateType.REDUCED, taxFrom = UST_BRIKETT)
            ))
        )),
        walkthrough = mapOf(
            "rechnung" to "Kunde wählen, das Holz aus der Preistabelle und die Lieferung hinzufügen, prüfen. Erst beim Abschließen bekommt die Rechnung ihre Nummer – bis dahin können Sie alles ändern.",
            "zahlungen" to "Zahlt der Kunde bar bei der Lieferung, tragen Sie das gleich beim Abschließen ein. Kontor zeigt Ihnen, was noch offen ist."
        ),
        glossary = listOf(
            Begriff("Ster / Raummeter", "Ein Würfel von 1 × 1 × 1 m mit geschichtetem Holz samt Zwischenräumen.", needsCheck = "P1-9"),
            Begriff("Gesetzter und geschütteter Ster", "Gesetzt heißt ordentlich gestapelt, geschüttet heißt lose. Geschüttet braucht mehr Platz für dieselbe Holzmenge."),
            Begriff("Schüttraummeter", "1 m³ lose geschüttetes Holz."),
            Begriff("Festmeter", "1 m³ reine Holzmasse ohne Zwischenräume."),
            Begriff("Trocknungsgrad", "Frisch: gerade geschlagen. Luftgetrocknet: lange im Freien gelagert. Kammergetrocknet: in der Trockenkammer getrocknet."),
            Begriff("Ofenfertig", "Auf Ofenlänge gesägt, gespalten und trocken genug zum Verfeuern.", needsCheck = "P1-10"),
            Begriff("Leistungsdatum", "Der Tag der Lieferung oder Abholung. Er gehört auf jede Rechnung."),
            Begriff("Zum Prüfen", "Eine Rechnung ohne Nummer, die Sie angefangen oder Kontor vorbereitet hat. Sie können sie noch ändern oder löschen; erst „Abschließen“ gibt ihr die Rechnungsnummer."),
            Begriff("Kleinunternehmer", "Wer unter den Umsatzgrenzen des § 19 UStG bleibt, berechnet keine Umsatzsteuer.", needsCheck = "P1-6")
        ),
        checks = listOf(
            Pruefpunkt("P1-1", "Umsatzsteuer für Brennholz und Anzündholz: 7 % oder 19 %?", "§ 12 Abs. 2 Nr. 1 UStG, Anlage 2 Nr. 48"),
            Pruefpunkt("P1-2", "Umsatzsteuer für Holzbriketts und Pellets", "§ 12 Abs. 2 Nr. 1 UStG, Anlage 2 Nr. 48"),
            Pruefpunkt("P1-3", "Lieferung als Nebenleistung: gleicher Satz wie das Holz?", "Abschn. 3.10 UStAE"),
            Pruefpunkt("P1-4", "Sägen und Stapeln beim Kunden: eigene Leistung mit 19 %?", "§ 12 UStG, Abschn. 3.10 UStAE"),
            Pruefpunkt("P1-5", "Palettenpfand: Entgelt oder durchlaufender Posten, welcher Satz?", "Abschn. 10.1 UStAE"),
            Pruefpunkt("P1-6", "Wortlaut des Hinweises für Kleinunternehmer", "§ 19 UStG, § 34a UStDV"),
            Pruefpunkt("P1-7", "Pflichtangaben der Rechnung", "§ 14 Abs. 4 UStG"),
            Pruefpunkt("P1-8", "Kleinbetragsrechnung bis 250 €", "§ 33 UStDV"),
            Pruefpunkt("P1-9", "Ster und Raummeter als Mengenangabe zulässig?", "Mess- und Eichrecht, Fertigpackungsverordnung"),
            Pruefpunkt("P1-10", "Angaben zur Restfeuchte und „ofenfertig“: Haftung bei falscher Angabe?", "BGB, UWG"),
            Pruefpunkt("P1-11", "Barverkauf: Kassenbuch oder Einzelaufzeichnung nötig?", "§ 146a AO, GoBD"),
            Pruefpunkt("P1-12", "E-Rechnung an Geschäftskunden (z. B. Gasthof)", "§ 14 UStG, BMF-Schreiben")
        ),
        limits = listOf(
            "Keine Kasse: Barverkäufe werden als Rechnung erfasst.",
            "Keine Lagerverwaltung und keine Tourenplanung.",
            "Keine Buchhaltung: Die Rechnungen gehen an Ihren Steuerberater.",
            "Umrechnung zwischen Ster, Schüttraummeter und Festmeter folgt mit einem Update."
        )
    )

    /** Order in „Alle Pakete ansehen“: trades first, the neutral package last. */
    val ALL: List<Branchenpaket> = listOf(HANDWERK, BRENNHOLZ, NEUTRAL)

    fun byId(id: String?): Branchenpaket? = ALL.firstOrNull { it.id == id }
}
