package de.chc.rechnung.onboarding

import de.chc.rechnung.ui.navigation.Screen

/**
 * Stream D: every text of the first start in one file (M's rule: step texts live in one place; steps point to
 * screens by route, never to menu positions, so a later menu change does not break them). German, „Sie“.
 */
object ErsterStartTexte {

    /** One point of the walkthrough (S5: seven points; a package may change the wording, not the number). */
    data class Punkt(val id: String, val title: String, val text: String, val route: String, val screen: String)

    val RUNDGANG = listOf(
        Punkt("start", "Start",
            "Auf der Startseite sehen Sie, was ansteht: Entwürfe zum Prüfen, offene Rechnungen und fällige Zahlungen.",
            Screen.Home.route, "Start"),
        Punkt("kunden", "Kunden",
            "Jeden Kunden legen Sie einmal an. Danach setzt Kontor Name und Anschrift in Angebote und Rechnungen von selbst ein.",
            Screen.Customers.route, "Kunden"),
        Punkt("angebot", "Angebot schreiben",
            "Ein Angebot schreiben Sie wie eine Rechnung. Sagt der Kunde zu, machen Sie mit einem Tipp eine Rechnung daraus – nichts wird doppelt eingegeben.",
            Screen.Offers.route, "Angebote"),
        Punkt("rechnung", "Rechnung schreiben",
            "Kunde wählen, Artikel und Leistungen hinzufügen, prüfen. Erst beim Abschließen bekommt die Rechnung ihre Nummer – bis dahin können Sie alles ändern.",
            Screen.Invoices.route, "Rechnungen"),
        Punkt("senden", "Rechnung senden",
            "Eine abgeschlossene Rechnung senden Sie als PDF per E-Mail oder Messenger. Geschäftskunden können sie auch als E-Rechnung bekommen.",
            Screen.Invoices.route, "Rechnungen"),
        Punkt("zahlungen", "Zahlungen",
            "Tragen Sie ein, wenn ein Kunde bezahlt hat – auch Teilbeträge. Kontor zeigt Ihnen, was noch offen ist.",
            Screen.Geld.route, "Geld"),
        Punkt("sicherung", "Sicherung",
            "Ihre Daten liegen nur auf diesem Gerät. Richten Sie deshalb die tägliche Sicherung ein, zum Beispiel auf einen USB-Stick oder in einen Ordner Ihrer Wahl.",
            Screen.Backup.route, "Datensicherung")
    )

    /** The walkthrough with a package's own wording (same seven points). */
    fun rundgang(overrides: Map<String, String>): List<Punkt> = RUNDGANG.map { p -> overrides[p.id]?.let { p.copy(text = it) } ?: p }

    // --- Welcome (full screen, before the app shell) -----------------------------------------------------------------
    const val WILLKOMMEN_TITEL = "Willkommen bei Kontor"
    const val WILLKOMMEN_TEXT = "In wenigen Minuten ist Kontor für Ihren Betrieb eingerichtet."
    val WILLKOMMEN_SCHRITTE = listOf(
        "Ihre Branche wählen – Kontor passt Texte und typische Artikel an.",
        "Kurzer Rundgang: die sieben wichtigsten Stellen.",
        "Üben mit Beispieldaten – nichts davon zählt.",
        "Eigene Daten eintragen und die Sicherung einrichten."
    )
    const val WILLKOMMEN_HINWEIS = "Rundgang, Üben und Einrichten finden Sie jederzeit wieder auf der Seite „Erste Schritte“."
    const val LOS = "Einrichtung beginnen"
    const val UEBERSPRINGEN_ALLES = "Überspringen – ich richte alles selbst ein"
    const val OHNE_PAKET = "Ohne Branchenpaket weiter"

    // --- Training ----------------------------------------------------------------------------------------------------
    data class Aufgabe(val id: String, val title: String, val text: String, val route: String, val button: String)

    const val TRAINING_TITEL = "Üben"
    const val TRAINING_TEXT = "Probieren Sie Kontor mit Beispieldaten aus. Alle Übungskunden heißen „TEST …“. Vor dem echten Start löschen Sie die Übungsdaten mit einem Tipp – auch die Rechnungsnummern beginnen dann wieder bei 001."
    const val TRAINING_ANLEGEN = "Übungsdaten anlegen"
    const val TRAINING_GESPERRT = "Üben ist nur vor der ersten echten Rechnung möglich. Sie haben schon eine echte Rechnung abgeschlossen – Übungsrechnungen würden jetzt echte Nummern verbrauchen."
    val AUFGABEN = listOf(
        Aufgabe("angebot", "Angebot in eine Rechnung umwandeln",
            "Öffnen Sie das Beispielangebot und machen Sie daraus eine Rechnung.", Screen.Offers.route, "Angebote öffnen"),
        Aufgabe("abschliessen", "Rechnung prüfen und abschließen",
            "Öffnen Sie eine Rechnung zum Prüfen, sehen Sie sich das PDF an und schließen Sie sie ab. Erst jetzt bekommt sie ihre Nummer.",
            Screen.Invoices.route, "Rechnungen öffnen"),
        Aufgabe("zahlung", "Zahlung eintragen",
            "Tragen Sie bei der abgeschlossenen Rechnung eine Zahlung ein – gern auch nur einen Teil.", Screen.Invoices.route, "Rechnungen öffnen")
    )
    const val TRAINING_WEITER = "Weiter zum Einrichten"

    // --- Setup part 2 ------------------------------------------------------------------------------------------------
    const val EINRICHTEN_TITEL = "Einrichten"
    const val EINRICHTEN_TEXT = "Diese Angaben braucht Kontor für Ihre echten Rechnungen."
    const val FIRMA_TITEL = "Ihre Firmendaten"
    const val FIRMA_TEXT = "Name, Anschrift und Steuernummer oder USt-IdNr. stehen auf jeder Rechnung. Logo und Bankverbindung tragen Sie dort auch ein."
    const val FIRMA_BUTTON = "Firmendaten eintragen"
    const val NUMMERN_TITEL = "Rechnungen vor Kontor"
    const val NUMMERN_TEXT = "Haben Sie dieses Jahr schon Rechnungen ohne Kontor geschrieben? Dann setzen Sie Ihre Nummern fort und tragen den Umsatz vor Kontor ein."
    const val NUMMERN_BUTTON = "Ja – Umstieg auf Kontor öffnen"
    const val BELEGE_TITEL = "Kassenbons und Quittungen"
    const val BELEGE_TEXT = "Möchten Sie Kassenbons und Quittungen in Kontor sammeln? Sie können das später unter „Zusatzbereiche“ ändern."
    const val BELEGE_JA = "Ja, sammeln"
    const val BELEGE_NEIN = "Nein"
    const val SICHERUNG_TITEL = "Datensicherung"
    const val SICHERUNG_TEXT = "Kontor sichert Ihre Daten täglich an einen Ort Ihrer Wahl – so bleiben sie erhalten, wenn das Gerät verloren geht."
    /** 770: new phone or reinstalled – back to the own data instead of starting empty. */
    const val WIEDERHERSTELLEN = "Ich habe schon eine Datensicherung"
    const val SICHERUNG_BUTTON = "Sicherung einrichten"
    const val UEBUNG_TITEL = "Übungsdaten löschen"
    const val UEBUNG_TEXT = "Löscht alle Rechnungen, Angebote und Projekte, die Sie bisher geschrieben haben, dazu die Kunden und Artikel mit „TEST“ im Namen. Die Rechnungsnummern beginnen wieder bei 001. Vorher wird eine Sicherung angelegt."
    const val UEBUNG_BUTTON = "Übungsdaten löschen"
    const val UEBUNG_NICHT_MEHR = "Nicht mehr nötig: Sie haben schon eine echte Rechnung abgeschlossen."
    const val FERTIG = "Fertig – Kontor ist eingerichtet"
    const val ERLEDIGT = "Erledigt"
    const val OFFEN = "Noch offen"
    const val OPTIONAL = "Nur bei Bedarf"

    // --- Hub (Hilfe) -------------------------------------------------------------------------------------------------
    const val HUB_TITEL = "Erste Schritte"
    const val HUB_TEXT = "Rundgang, Üben und Einrichten – so oft Sie möchten."
    const val RUNDGANG_TITEL = "Rundgang"
}
