# Rechnungen — Android-Rechnungs-App

Eine native Android-App (Kotlin + Jetpack Compose) zum Ausstellen von Rechnungen
für ein Einzelunternehmen. Kernidee: Ein Vordruck (Layout) legt fest, *wo* auf
der Seite Kundenname, Rechnungsnummer, Positionen und Summen erscheinen.
Beim Ausstellen einer Rechnung wählst du Kunde, Positionen und Vordruck aus —
die App berechnet Netto/USt./Brutto und druckt bzw. exportiert das Ergebnis
als PDF.

## Neu in 0.9.56 (27.12.2026, Build 772) — Raten, Tastatur, Dateien aus anderen Apps

- **Raten:** Überfällig ist nur, was wirklich schon fällig war, auf der Startseite, unter „Offene Posten“ und im Mahnbrief. Jede neu
  verpasste Rate beginnt wieder mit der Zahlungserinnerung. Die E-Rechnung nennt alle Raten mit Betrag und Datum.
- **Mahnbriefe:** Zahlungserinnerung und 1. Mahnung haben einen klareren ersten Satz. Briefe werden beim Öffnen neu gezeichnet: Auch
  schon verschickte zeigen in der App den neuen Satz; Beträge, Daten und Fristen bleiben.
- **Zu viel bezahlt:** „Überzahlt“ steht bei der Rechnung, beim Kunden und im Export, nie bei einer Rechnung mit Minusbetrag.
- **Tastatur:** Sie verdeckt den unteren Teil eines Formulars nicht mehr, in allen sechs Apps.
- **Dateien aus anderen Apps:** kommen in Kontor an, ob Kontor offen, geschlossen oder noch in der Einrichtung ist.
- **Angefangene Eingaben:** werden je Eintrag gemerkt, und nur, wenn etwas eingegeben wurde.
- **Erste Einrichtung:** „Ja – ich bin umsatzsteuerbefreit“ statt zweier sehr ähnlicher Antworten.
- **Wichtig:** Eine Sicherung aus Build 772 lässt sich in Build 771 nicht wiederherstellen. Datenbank: Version 45.
- **Versionen:** Belege 0.1.11 (16), Zeiten 0.1.2 (9), Einkauf 0.1.2 (11), Scanner 0.1.2 (14), Termine 0.1.2 (8).

## Neu in 0.9.55 (Build 771) — Kontoauszug der üblichen Banken, nichts doppelt, klarere Antworten

- **Kontoauszug:** Kontor schlägt für die Dateien der üblichen Banken die richtigen Spalten vor; die eigene Bank steht nicht mehr als
  Zahler da. Passt eine Auswahl nicht, fragt Kontor noch einmal. Eine selbst hinzugefügte Zahlung lässt sich wieder entfernen.
- **Nichts doppelt, nichts halb:** Termine, Lieferanten, Bestellungen und Stunden werden genau einmal gespeichert, auch wenn Sie das
  Gerät dabei drehen. Belege, Preistabellen und alte Rechnungen kommen ganz an oder gar nicht.
- **Klare Antworten:** Antwortet Kontor einer Zusatz-App nicht, steht das ruhig auf der Seite. Fehlermeldungen sind an vielen
  Stellen verständliche deutsche Sätze.
- **Kunden:** Beim Kunden sehen Sie seine Angebote und Aufträge.
- **Scanner:** Kurze Zeilen einer Liste werden übernommen; was nicht sicher zu lesen ist, wird genannt.
- **Aussehen:** Uhrzeit und Akku bleiben in allen Apps lesbar, im dunklen Aussehen gibt es keine hellen Flächen mehr. Bei großer
  Schrift liegen die Antworten einer Rückfrage nie übereinander.
- Einzelheiten und bekannte Einschränkungen: `docs/testing/CHC-KON-Versionshinweise-261225-v6.md`.

## Neu in 0.9.54 (24.12.2026, Build 770) — Angebote zu Aufträgen, Ausgaben vom Konto, sichere Daten

- **Angebote:** Aus einem Angebot wird ein Auftrag oder eine Rechnung, nicht beides. Ein Projekt geht zum Auftrag mit, wenn
  daraus noch nichts abgerechnet ist. Stunden werden nur einmal abgerechnet.
- **Kontoauszug:** Ausgaben lassen sich einem Beleg oder einer Lieferantenrechnung zuordnen und wieder lösen. Zwei gleiche
  Zahlungen an einem Tag werden beide gezählt; was schon gespeichert ist, steht unter „Schon vorhanden“.
- **Unmögliche Zahlen:** Eine viel zu große Menge oder ein viel zu hoher Preis wird nicht gespeichert; Kontor nennt die Stelle.
- **E-Rechnung über „Teilen“:** Kann Kontor sie nicht übernehmen, steht dort jetzt der Grund.
- **Zusatz-Apps:** Eingaben bleiben beim Drehen des Geräts erhalten, lange Listen kommen vollständig an, und wenn Kontor
  nicht antwortet, sagen sie es ruhig. Bestellungen behalten beim Ändern die angekommene Ware.
- **Große Schrift:** Bei Rückfragen bleiben beide Knöpfe erreichbar.
- Einzelheiten und bekannte Einschränkungen: `docs/testing/CHC-KON-Versionshinweise-261224-v5.md`.

## Neu in 0.9.53 (22.12.2026, Build 769) — mehr „Rückgängig“, klarere Texte

- **Rückgängig:** Eine entfernte Position holen Sie in Rechnung, Angebot und Auftrag mit einem Tipp zurück. Auch
  „Unterwegs“ und „Geliefert“ beim Auftrag sowie eine ignorierte Zahlung aus dem Kontoauszug lassen sich direkt danach
  zurücknehmen. Die Bestätigung eines Auftrags bleibt endgültig.
- **Artikel löschen:** Kontor fragt vorher nach. Vorhandene Rechnungen, Angebote und Aufträge behalten ihre Positionen.
- **Rechnungsliste:** Sie sehen nur Filter, in denen es Rechnungen gibt; „Alle“ und der gewählte Filter bleiben immer da.
- **Leere Listen:** Kunden, Angebote, Aufträge und Rechnungen haben einen Knopf für den ersten Eintrag.
- **Texte:** „Kunden“ statt „Kundendatenbank“, „Entwurf – Vorschau“ für Rechnungen ohne Nummer, „1 Rechnung“ und
  „3 Rechnungen“ statt „Rechnung(en)“.

## Neu in 0.9.52 (22.12.2026, Build 768) — Eingaben erleichtert, klarer beim Abschließen

- **Hausnummer:** Das Feld „Nr.“ öffnet die Zahlentastatur. Buchstaben und Bereiche (z. B. „a“ oder „-5“) gehören in das
  kleine Feld „Zusatz“ daneben.
- **Zahlungen:** Bei der ersten Zahlung ist der offene Betrag schon eingetragen. Ab der zweiten ist das Feld „Betrag“
  leer; mit „Offen: … – übernehmen“ tragen Sie den Rest mit einem Tipp ein.
- **Firmendaten:** Felder, die jede Rechnung braucht, sind mit * markiert, auch die Hausnummer. „Vollständig“ heißt: Bei Ihren Firmendaten fehlt
  nichts, was zum Abschließen nötig ist. Die Telefonnummer geben Sie wie beim Kunden ein; das Wort davor auf der Rechnung ist ein eigenes,
  freiwilliges Feld.
- **Rechnung abschließen:** Fehlen noch Pflichtangaben, ist der Knopf ausgegraut, lässt sich aber
  antippen und zeigt dann, was fehlt. Fehlt etwas bei Ihren Firmendaten, führt „Zu den Firmendaten“ Sie dorthin und nach dem
  Speichern zurück zur Rechnung.
- **Untere Leiste:** Der Bereich heißt jetzt „Rechnungen“, die Seite dazu „Angebote & Rechnungen“.
- **Tastatur:** Namen, Straßen und Orte beginnen automatisch groß; bei E-Mail-Adressen gibt es keine Autokorrektur.
- **Zusatz-Apps:** Im Scanner holen Sie eine entfernte Seite mit „Rückgängig“ zurück. Knöpfe sagen, was passiert
  („Bestellung stornieren“). „Unter dem Mindestbestand“ steht in der Warnfarbe. „Termine“ zeigt ohne Kontor nur noch den
  Hinweis, Kontor zu installieren.

## Neu in 0.9.51 (20.12.2026, Build 767) — Kontakte erkennen, mehrere Adressen, IBAN

- **Scanner und E-Rechnungen:** Kontor erkennt, zu welchem Kunden oder Lieferanten ein gescanntes Dokument oder eine
  E-Rechnung gehört (Steuernummer/USt-IdNr., IBAN, E-Mail, Telefon, Name mit PLZ, Straße). Ergänzt wird nur nach
  Rückfrage. Eine bestätigte Zuordnung („Das ist es“) merkt sich Kontor für die nächste Rechnung (TF 169).
- **Kunden mit mehreren Adressen:** beliebig viele weitere Adressen, jeweils als Lieferadresse markierbar; genau eine ist
  die Rechnungsadresse. Beim Auftrag lassen sich gespeicherte Lieferadressen auswählen. Optionale IBAN bei Kunden und
  Lieferanten. Änderungen der Rechnungsadresse werden im Hintergrund festgehalten (nicht sichtbar). „Kontaktdaten löschen
  (Datenschutz)“ entfernt auch IBAN und weitere Adressen (TF 170).
- **Kundenseite:** Karte „Adressen“ mit Rechnungsadresse und weiteren Adressen. IBAN-Hilfe beim Eintippen (eingefügte
  IBAN in Vierergruppen, Hinweis sobald vollständig).
- **Termine:** Unter „Ort“ werden die Lieferadressen des Kunden angeboten.
- **Einkauf & Lager:** Lieferanten mit optionaler IBAN.
- **Datenbank:** Version 43 (neue Spalten und Tabellen; bestehende Daten bleiben unverändert).
- **App-Kennungen** endgültig festgelegt (bleiben wie bisher; nichts neu installieren).
- **Versionen:** Scanner 9, Einkauf 6, Termine 4. Belege und Zeiten unverändert (0.1.7 (11), 5).

## Neu in 0.9.50 (20.12.2026, Build 766) — Bestellvorschlag, Termine-Reihen, Kontor ↔ Termine

- **Einkauf & Lager:** Bei einer Lieferantenrechnung schlägt Kontor die passende offene Bestellung vor
  (gleiche Artikelnummern des Lieferanten oder gleiche Positionen). Abweichungen bei Menge und Preis
  stehen ruhig darunter. Zugeordnet wird erst mit „Übernehmen“ und „Speichern“ – nie von selbst (TF 166).
- **Termine:** Einzelne Tage einer Reihe lassen sich als erledigt markieren; die übrigen Tage bleiben offen (TF 167).
- **Kontor ↔ Termine:** Ist die App „Termine“ installiert, zeigt Kontor „Termine“ auf der Startseite und
  „Termin planen (in Termine)“ beim Kunden und beim Auftrag – Termine öffnet sich mit Kunde bzw. Auftrag vorausgefüllt.
  In Termine führt „Kontor“ zurück. Ohne Termine zeigt Kontor nichts davon (TF 168).
- **Datenbank:** Version 42 (neue Tabelle für erledigte Tage einer Reihe; bestehende Daten bleiben unverändert).
- **Versionen:** Einkauf 5, Termine 3. Belege, Scanner und Zeiten unverändert (0.1.7 (11), 8, 5).

## Neu in 0.9.49 (20.12.2026, Build 765) — Feinschliff Termine, Zeiten, Bedienung mit Vorlesefunktion

- **Termine:** Bei einem abgesagten Tag einer Serie „Findet doch statt“ (TF 163). Bilder in den Testfällen.
- **Zeiten:** Speichern ganz oder gar nicht – eine Mannschaftsbuchung und „Rechnungsentwurf aus Stunden“ werden in einem
  Schritt gespeichert, nichts bleibt halb. Hinweis über „Speichern“; ruhige Meldungen statt technischer Fehler (TF 164).
- **Vorlesefunktion (TalkBack):** Termine, Zeiten, Scanner und Einkauf lesen Knöpfe und Karten verständlich vor (TF 165);
  in Belege ist der Steuersatz eine einzige Auswahl. Alle Farben aller Stile in den Zusatz-Apps geprüft.
- **Versionen:** Belege 0.1.7 (11), Scanner 8, Zeiten 5, Einkauf 4, Termine 2.

## Neu in 0.9.48 (19.12.2026, Build 764) — Neue Zusatz-App „Termine“

- **Termine & Einsatzplanung (neue Zusatz-App, Claas 19.12.):** Termine und Einsätze planen – Woche oder pro
  Mitarbeiter, Termin auch ohne Kunde (nur Titel und Datum), wiederkehrende Termine mit einzeln absagbaren Tagen.
  „Erledigt“ bei einem Auftrag fragt, ob er als geliefert gilt, und legt den Rechnungsentwurf mit dem Leistungsdatum an.
  Die Daten liegen in Kontor (eine Sicherung). Ohne Kontor zeigt die App einen ruhigen Hinweis. TF 156–160.
- **Termine – Telefon-Kalender und Erinnerungen (Claas 19.12.):** jeweils „aus / bei jedem Termin fragen / immer“,
  Standard aus. Berechtigungen (Kalender, Benachrichtigungen) fragt die App erst, wenn Sie die Einstellung einschalten.
  Erinnerungen kommen ungefähr zur gewählten Zeit (kein Wecker-Recht nötig). TF 161, 162.
- **Kontor:** Termine erscheint unter „Mehr › Zusatz-Apps“ und bei den Zusatzbereichen; Änderungen aus der Termine-App
  sind sofort sichtbar. Termine-Symbol: Kirsche.
- **Hilfe-Export:** Termine werden darin anonymisiert (Titel, Notizen, Adresse, Namen).

## Neu in 0.9.47 (19.12.2026, Build 763) — Alle Daten in Kontor, Startseite, Zusatz-Apps besser verbunden

- **Alle Daten in Kontor (Claas 19.12.):** Belege & Ausgaben und Zeiten & Projekte speichern jetzt direkt in Kontors
  Datenbank (wie Einkauf & Lager). Eine Datensicherung, ein Steuerberater-Export. Hatte eine App eigene Daten, bietet
  sie einmal „Daten an Kontor zurückgeben“ an (wird geprüft; doppelt übernehmen geht nicht). TF 146, 147, 149, 150.
- **Startseite:** „Neue Rechnung“ über die ganze Breite, darunter vier gleiche Knöpfe (Zahlung erfassen, Neues Angebot,
  Neuer Auftrag, Neuer Kunde). TF 148.
- **Zusatz-Apps (Storyboard 1–5):** „Beleg erfassen“/„Zeit erfassen“ öffnen die installierte App (Einstellung „in der
  App öffnen / in Kontor bleiben“); „Zurück“ führt dorthin, woher man kam; ein gemeinsamer „ohne Kontor“-Hinweis;
  installierte Zusatz-Apps direkt unter „Mehr“; Einkauf: „In Kontor öffnen“ für Lieferantenrechnungen. TF 151–155.
- **Lager:** Wareneingang in Packungen bucht jetzt die richtige Menge (4 Kanister à 5 l = 20 l).

## Neu in 0.9.46 (19.12.2026, Build 762) — Untere Leiste: „Mehr“ statt „Betrieb“

- **„Mehr“:** Der fünfte Punkt der unteren Leiste heißt jetzt „Mehr“ (Symbol: drei Punkte) statt „Betrieb“; die Seite
  dahinter ebenso. Inhalt unverändert. Der Reiter „Betrieb“ unter Firmendaten & Steuer bleibt. Hilfetexte und
  Testfälle sagen jetzt „Mehr → …“. Testfall TF 141.

## Neu in 0.9.45 (19.12.2026, Build 761) — Alle Zusatz-Apps, Testseite mit App-Auswahl

- Von M zusammengestellt: Kontor mit Einkauf & Lager, Belege, Scanner, Zeiten; Testseite mit App-Chips.

## Neu in 0.9.44 (19.12.2026, Build 760) — Lieferanten, Einkaufsartikel, App „Einkauf & Lager“

- **Kunde, Lieferant oder beides:** Jeder Kontakt hat jetzt eine Rolle. In der Kundenliste erscheint der Filter
  „Alle · Kunden · Lieferanten“, sobald es einen Lieferanten gibt. Reine Lieferanten stehen nicht in der Kundenauswahl
  von Rechnungen, Angeboten und Aufträgen und zählen nicht zu den drei kostenlosen Kunden.
- **Artikel für Verkauf, Einkauf oder beides:** Reine Einkaufsartikel (z. B. Kettenöl) erscheinen nicht in der
  Artikelauswahl von Rechnungen, Angeboten und Aufträgen. Für Einkaufsartikel kann ein Einkaufspreis (netto) stehen.
- **Empfangene E-Rechnungen:** Doppelte erkennt Kontor jetzt an Rechnungsnummer und USt-IdNr./Steuernummer des
  Absenders (sonst wie bisher am Namen).
- **App „Einkauf & Lager“ (Vorbereitung):** Lieferanten, Bezugsquellen, Bestellungen (als PDF im Kontor-Aussehen),
  Lieferantenrechnungen und Lagerbestand. Die Daten liegen in Kontor und sind in der Kontor-Datensicherung. Unter
  „Zusatzbereiche“ steht die App bei den Zusatz-Apps.
- **Belege-App:** „Open-Source-Lizenzen“ unten auf der Übersicht.

## Neu in 0.9.43 (19.12.2026, Build 759) — Vorhaben aus Projekten, Zeiten nach dem Umzug

- **Vorhaben aus Projekten:** Bei einer neuen Abschlagsrechnung schlägt Kontor die offenen Projekte des Kunden aus
  „Zeiten & Projekte“ als Vorhaben vor – ein Tipp trägt den Namen ein, er bleibt änderbar.
- **Art der Rechnung auf dem Handy:** „Abschlagsrechnung“ wird nicht mehr abgeschnitten; auf schmalen Bildschirmen
  rutscht „Schlussrechnung“ in die nächste Zeile.
- **Zeiten & Projekte als eigene App (Vorbereitung):** Sind die Zeiten in die App „Zeiten & Projekte“ umgezogen, zeigt
  Kontor sie nur noch zum Ansehen und liest sie direkt aus der App. Vor einer Sicherung legt Kontor eine Kopie ab.

## Neu in 0.9.42 (19.12.2026, Build 758) — Wiederkehrend alle 2 Wochen, Zusatz-Apps

- **Wiederkehrende Rechnungen „Alle 2 Wochen“:** Der Zeitraum beginnt an einem beliebigen Tag (z. B. Freitag bis
  Donnerstag) und läuft dann immer 14 Tage weiter. Fällig ist die Zahlung am nächsten gewählten Wochentag nach dem
  Zeitraum (vorgeschlagen: Donnerstag, Wochenende und Feiertage verschieben auf den nächsten Werktag) oder eine
  Anzahl Tage nach Rechnungsdatum.
- **Zusatz-Apps:** Unter Betrieb › Zusatzbereiche stehen jetzt die eigenen Apps, die mit Kontor zusammenarbeiten
  (Belege & Ausgaben, Zeiten & Projekte, Scanner) – mit „Öffnen“, wenn sie installiert sind. Keine Werbung, keine
  Hinweise auf der Startseite.
- **„Beleg erfassen“** auf der Startseite öffnet die App „Belege & Ausgaben“, sobald die Belege dorthin umgezogen sind –
  auch wenn der Bereich in Kontor ausgeschaltet ist.

## Neu in 0.9.41 (18.12.2026, Build 757) — Stile näher an ihren Vorlagen

- **Begrüßung auf der Startseite:** „Guten Morgen!“, „Guten Tag!“ oder „Guten Abend!“ über dem Firmennamen, in der
  Zierschrift des Stils (z. B. Schreibschrift in Drive-In, Leuchtschrift in Neon Nights). Nordlicht II bleibt ohne.
  „Besonders gut lesbar“ zeigt die Begrüßung in der normalen Schrift.
- **Anstoß:** Karten mit Rahmen im Farbverlauf Cyan → Pink, die erste Kennzahl als goldene „Spielerkarte“, Seitentitel
  in Gold. **Nordlicht Noir:** erste Kennzahl auf einer dunkelblauen Karte mit goldener Beschriftung.
- **Leuchten im Dunkeln:** In Neon Nights leuchten auch Karten, Rahmen-Schaltflächen, die aktive Navigation und die
  Linie unter der Titelleiste; in Anstoß Rahmen-Schaltflächen und Titelleiste.
- Fünf neue Schriften (Comic Neue, Cinzel, Saira Stencil One, Monoton, Yellowtail) sind unter „Open-Source-Lizenzen“
  aufgeführt.

## Neu in 0.9.40 (18.12.2026, Build 756) — Schriften für Beträge und Beschriftungen

- **Beträge und Kennzahlen** erscheinen in den Zusatz-Stilen in der Zahlenschrift ihrer Stil-Vorlage (Drive-In,
  Schutzraum, Werk 17, Anstoß, Klare Linie): Startseite, Rechnungsliste, Offene Posten, Kundenverlauf, Belege.
- **Kleine Beschriftungen** („Umsatz … bisher“, „Zahlungsart“, „Preise als“) in Schrift, Farbe und Großbuchstaben des
  Stils; in „Schutzraum“ auf einem Stahlschild. „Besonders gut lesbar“ bleibt überall bei Atkinson.
- **„Belege & Ausgaben“ sieht aus wie Kontor:** Stil, Hell/Dunkel und Schrift werden aus Kontor übernommen; ohne Kontor
  gilt Nordlicht II.

## Neu in 0.9.39 (18.12.2026, Build 755) — Zahlungen aus „Belege & Ausgaben“ buchen

- **Zahlungseingänge in „Belege & Ausgaben“:** Die App zeigt beim Prüfen eingelesener Kontoauszüge die offenen Rechnungen
  aus Kontor und bucht die Zahlung in Kontor. Kontor prüft vorher, ob die Rechnung noch offen ist; lehnt es ab, steht der
  Grund auf der Seite.
- **Kleinunternehmer:** „Belege & Ausgaben“ übernimmt die Einstellung aus Kontor.
- **Übungsdaten löschen** entfernt nach dem Umzug auch die TEST-Belege in „Belege & Ausgaben“. Die App hat dafür auch einen
  eigenen Knopf „Übungsbelege löschen“ am Ende der Belegliste.

## Neu in 0.9.38 (18.12.2026, Build 754) — Zusammenarbeit mit der App „Belege & Ausgaben“

- **Belege umziehen:** Ist die neue App „Belege & Ausgaben“ installiert, bietet sie an, die Belege und Kontoauszüge aus
  Kontor zu übernehmen. Sie werden vollständig und geprüft übertragen; Kontor behält eine Kopie zum Ansehen.
- **Nach dem Umzug** zeigt Kontor unter „Belege & Ausgaben“ einen Hinweis mit „Belege & Ausgaben öffnen“; „Beleg
  erfassen“ auf der Startseite öffnet die neue App. Der Export für den Steuerberater und die Datensicherung holen sich
  die aktuellen Belege aus der neuen App.
- **Scanner:** Kontor nimmt Ergebnisse aus der Scanner-App entgegen (Vorbereitung, noch ohne sichtbare Änderung).

## Neu in 0.9.37 (18.12.2026, Build 753) — Status-Kästchen und Überschriften in den Zusatz-Stilen

- **Status** („Abgeschlossen“, „Zum Prüfen“, „Offen: …“) in allen Zusatz-Stilen als umrandetes Kästchen in
  Großbuchstaben, wie in den Stil-Vorlagen; „Überfällig“ bleibt gefüllt.
- **Überschriften** in Werk 17 und Anstoß in Großbuchstaben.
- **Schutzraum:** Seitentitel, Knöpfe und Filter in Großbuchstaben.
- **Nordlicht Noir hell:** obere Leiste elfenbeinfarben mit goldbraunem Titel und doppelter Goldlinie.

## Neu in 0.9.36 (18.12.2026, Build 752) — Großbuchstaben in drei Zusatz-Stilen

- **Anstoß, Werk 17 und Neon Nights:** Seitentitel und Knöpfe in Großbuchstaben wie in den Stil-Vorlagen, in Anstoß und
  Werk 17 auch die Filter. Die Sprachausgabe liest weiter normal vor; „Besonders gut lesbar“ schaltet die
  Großbuchstaben aus.
- **Kartenränder:** Werk 17 mit gelbem, Neon Nights mit violettem bzw. cyanfarbenem Rand; Drive-In mit etwas tieferem
  Schatten unter den Karten.

## Neu in 0.9.35 (18.12.2026, Build 751) — Zusatz-Stile näher an ihren Vorlagen

- **Überfällige Rechnungen** sind in allen Zusatz-Stilen jetzt ganz gefüllte Karten in der Warnfarbe des Stils – auf der
  Startseite und unter Geld › Offene Posten, hell und dunkel gleich (Nordlicht Noir mit feiner rosa Innenlinie).
- **Filter, Hauptknopf, „+“ und untere Leiste** in den Farben und Formen der Stil-Vorlagen: z. B. Anstoß mit goldenen,
  schräg gestellten Filtern, goldenem Hauptknopf und cyanfarbener Raute; Nordlicht Noir mit Goldknopf und Goldmünze;
  Schutzraum mit blauem Knopf, gelber Schrift und gelbem Streifen. Aktive Filter haben überall einen Haken.
- Nordlicht II (Standard) bleibt unverändert.
- Belege: Vorbereitung für eine spätere eigene Belege-App (intern, ohne sichtbare Änderung bis auf die Zahlungen-Karte
  unter Offene Posten, nur wenn Belege eingeschaltet ist).

## Neu in 0.9.34 (18.12.2026, Build 750) — Neues App-Symbol

- **Neues App-Symbol:** das Kontor-Zeichen mit korallfarbenem unterem Teil – so sehen künftig auch die Symbole der
  Zusatz-Apps aus, jeweils in ihrer Farbe.
- Kontoauszüge: Texte jetzt in Einzahl und Mehrzahl richtig („1 neue Buchung eingelesen“, „1 Zahlung“).

## Neu in 0.9.33 (18.12.2026, Build 749) — Dateien mit „Teilen“ an Kontor senden

- **„Teilen“ oder „Öffnen mit“ → Kontor:** Eine Datei aus Mail, Dateien-App oder Cloud direkt an Kontor senden. Kontor
  erkennt, was es ist, und schlägt den passenden Ort vor; Sie bestätigen mit „Weiter“:
  Excel/CSV → Kunden, Artikel & Leistungen oder offene alte Rechnungen übernehmen (gleich bei der Spaltenzuordnung);
  Kontoauszug (CAMT oder CSV) → Zahlungseingänge prüfen; E-Rechnung → wie bisher speichern; PDF → als Beleg oder als
  alte Rechnung, mit schon angehängtem PDF. Gespeichert wird erst, wenn Sie es gesehen haben. Ist „Belege & Ausgaben“
  ausgeschaltet, sagt Kontor, wo man es einschaltet.
- Eine geteilte Datei kommt jetzt zuverlässig an (vorher konnte sie in seltenen Fällen unterwegs verloren gehen).

## Neu in 0.9.32 (18.12.2026, Build 748) — Belege & Ausgaben: Steuersätze, Kontoauszüge

- **Mehrere Steuersätze auf einem Beleg:** Enthält ein Beleg z. B. 7 % und 19 %, teilen Sie ihn in Teile auf.
  Der Export für die Steuerberatung bucht jeden Teil einzeln.
- **Mehr Ausgaben-Kategorien:** Porto, Telefon/Internet, Reisekosten, Werbung, Versicherungen, Miete und Bankgebühren
  sind neu – jeweils mit passendem Konto für SKR03 und SKR04.
- **Vorschlag aus PDF-Belegen:** Hängen Sie ein PDF an, liest die App Lieferant, Datum, Nummer und Beträge heraus.
  Übernommen wird erst, wenn Sie auf „Übernehmen“ tippen.
- **Kontoauszug einlesen:** Unter Belege › Kontoauszüge lesen Sie eine CAMT- oder CSV-Datei aus dem Online-Banking
  ein. Die App schlägt vor, welche Zahlung zu welcher Rechnung gehört – Sie bestätigen jede Buchung.
- **Zahlungen prüfen bei Offene Posten:** Erkennt die App Zahlungseingänge, erscheint dort eine Karte
  „Kontoauszug: … Zahlungen erkannt“. Jede Bank fragt nur einmal nach ihren Spalten – auch nach einer Datensicherung.
- Einheitlichere Texte und Rückfragen: Im Verlauf eines Kunden heißt es jetzt „Zum Prüfen“ wie in der
  Rechnungsliste; Kategorien, Optionen und Einträge in den Basisdaten werden mit der roten Rückfrage gelöscht.

## Neu in 0.9.31 (17.12.2026, Build 747) — Stile in voller Ansicht, Excel-Import, kostenlose Version

- **Stile in voller Ansicht** (Betrieb › Einstellungen › Darstellung): Die sieben wählbaren Stile zeigen jetzt ihr
  ganzes Aussehen – Formen von Knöpfen, Karten und Filtern, Umrisse, Schatten oder Leuchten, Titelleiste und eigene
  Schriften. Überfällige Beträge sind in jedem Stil gefüllt hervorgehoben. Nordlicht II bleibt unverändert.
- **Aus Excel oder CSV übernehmen** (Betrieb › Umstieg auf Kontor): Kunden, Artikel & Leistungen und offene alte
  Rechnungen aus einer Tabelle übernehmen. Kontor erkennt die Spalten, Sie prüfen die Zuordnung und sehen vorher,
  was übernommen wird. Vorhandenes wird nie überschrieben; doppelte Einträge werden übersprungen.
- **Kostenlose Version:** Kontor ist ohne Abo nutzbar bis 3 Kunden und 3 Rechnungen je Kunde. Übungsdaten,
  übernommene alte Rechnungen und Stornos zählen nicht mit. Nichts wird gesperrt oder versteckt. (Zum Testen: Betrieb ›
  Testbereich › „Abo (zum Testen)“.)
- **Zeiten & Projekte** (für Tester, wenn eingeschaltet): angefangene Projekte und Zeiteinträge kommen wieder.
- Kleinere Vereinheitlichungen in Texten und Rückfragen (z. B. lautes Rot beim Löschen von Projekten).

## Neu in 0.9.30 (17.12.2026, Build 746) — Offene Posten, Bereichsleiste, Titelleiste

- **Offene Posten** (Geld › Offene Posten) ist jetzt eine eigene Seite: alle noch nicht bezahlten Rechnungen nach
  Fälligkeit, oben die Summe „Offen“ und „Davon überfällig“. Überfällige stehen zuerst, mit „Zahlung erfassen“ und
  „Mahnen“ (Zahlungserinnerung, 1. und 2. Mahnung direkt darunter). Der frühere Eintrag „Mahnungen“ ist darin
  aufgegangen. Die Rechnungsliste unter Verkauf behält dabei ihre eigene Ansicht – sie springt nicht mehr von selbst
  auf „Offen“ oder „Überfällig“.
- **Bereiche in der unteren Leiste** öffnen immer ihre Startseite. Hatten Sie dort zuletzt eine Unterseite offen,
  erscheint „Zurück zu: …“ – ein Tipp bringt Sie genau dorthin zurück, mit allen Eingaben.
- **Titelleiste auf kleinen Telefonen** (z. B. Galaxy A13): Symbole und Pfeil zurück überlappen nicht mehr, der Titel
  bleibt sichtbar.
- **Erste Schritte** (Betrieb › Hilfe): Rundgang, Üben mit Beispieldaten und Einrichten beim ersten Start.

## Neu in 0.9.29 (17.12.2026, Build 745) — Umstieg auf Kontor

- **Umstieg auf Kontor** (Betrieb › Umstieg auf Kontor, Hinweis auch auf der Startseite): für alle, die mitten im Jahr
  von Papier, Word, Excel oder einem anderen Programm wechseln. Drei Schritte:
  1. **Rechnungsnummern fortsetzen:** laufende Nummer der letzten Rechnung eintragen – Kontor zählt ab der nächsten
     weiter und zeigt vorher, welche Nummer die nächste Rechnung bekommt.
  2. **Umsatz vor Kontor:** Summe der Rechnungen ohne Kontor für dieses und letztes Jahr. Sie zählt zur
     Kleinunternehmer-Grenze dazu; importierte alte Rechnungen desselben Jahres zählen dann nicht doppelt.
  3. **Offene alte Rechnungen übernehmen:** beim Import alter Rechnungen gibt es jetzt „Speichern und nächste“ – so
     tragen Sie einen ganzen Stapel nacheinander ein. Datum und Zahlungsziel bleiben stehen.
- **Zusatzbereiche** (Betrieb › Einstellungen › Zusatzbereiche): „Belege & Ausgaben“ lässt sich aus- und einschalten.
  Ausgeschaltet verschwinden „Beleg erfassen“ auf der Startseite und der Eintrag unter Geld. Vorhandene Belege bleiben
  gespeichert, sind in der Datensicherung und gehen weiter in den Export für den Steuerberater. Wer schon Belege hat,
  behält den Bereich eingeschaltet, bis er ihn selbst ausschaltet.

## Neu in 0.9.28 (17.12.2026, Build 744) — Angefangenes kommt wieder

- **Nichts geht verloren:** Wenn Sie eine neue Rechnung, ein Angebot, einen Auftrag, einen Kunden, einen Artikel oder
  einen Beleg anfangen und die Seite verlassen – auch mit dem Pfeil zurück oder weil das Telefon die App schließt –,
  merkt sich die App Ihre Eingaben. Beim nächsten Öffnen fragt sie: „Weiter bearbeiten“ oder „Neu beginnen“.
  Pro Art wird eine angefangene Eingabe gemerkt (die neueste). Einen Bereich „Entwürfe“ gibt es nicht.
- **Nicht gespeicherte Änderungen** an einem vorhandenen Kunden, Artikel, Beleg oder einer Rechnung ohne Nummer kommen
  ebenso zurück („Weiter bearbeiten“ oder „Änderungen verwerfen“).
- **Kein „Entwurf speichern“ mehr** bei neuen Rechnungen und Angeboten: Eine Nummer bekommt das Dokument erst beim
  Abschließen. Rechnungen, die die App vorbereitet hat („Zum Prüfen“), können Sie weiter mit „Änderungen speichern“
  ablegen.
- **Kunden: „Unvollständig speichern“** (vorher „Als Entwurf speichern“). Solche Kunden heißen „Unvollständig“ und
  stehen auf der Startseite zum Vervollständigen.
- **Rote Warnung** jetzt auch vor dem Löschen von Rechnungen ohne Nummer, Angeboten, Aufträgen, Kunden, Kontaktdaten,
  Belegen, Kontoauszügen, Preistabellen, wiederkehrenden Rechnungen, E-Rechnungen, Importen, dem Test-Protokoll und
  vor dem Wiederherstellen eines Backups.
- **Branchenpaket „Brennholz & Heizmaterial“** und weitere wählbare Stile unter Betrieb › Darstellung.
- **Keine Google-Sicherung mehr, auch nicht auf älteren Geräten (Android 8–11):** Die App-Daten verlassen das Gerät
  nur über Ihre eigene Datensicherung in der App. Ab Android 12 bleibt der direkte Umzug auf ein neues Gerät möglich.
- Hinweis: Angefangene Eingaben sind nicht Teil der Datensicherung. Ein angefangener Beleg merkt sich das Foto nicht –
  bitte nach „Weiter bearbeiten“ neu aufnehmen.

## Neu in 0.9.27 (17.12.2026, Build 743) — Neue Menüleiste

- **Fünf Bereiche:** unten (Telefon) bzw. links (Tablet) stehen jetzt immer „Start“, „Verkauf“, „Kunden“, „Geld“ und
  „Betrieb“. „Mehr“ und „Optionen“ gibt es nicht mehr.
  - **Verkauf:** Angebote, Aufträge & Lieferungen, Rechnungen, Wiederkehrende Rechnungen.
  - **Geld:** Offene Posten & Zahlungen, Mahnungen, Belege & Ausgaben, Empfangene E-Rechnungen, Export für Steuerberater.
  - **Betrieb:** Einstellungen (Firmendaten & Steuer, Branchenpaket, Nummernformate, Darstellung), Artikel & Leistungen,
    Vordrucke & Texte, Datensicherung, DATEV, Kontor am PC, Kontakte, Rechtliches.
- **Zweimal tippen:** ein Bereich zeigt die zuletzt geöffnete Seite; nochmal tippen führt zur Übersicht des Bereichs.
  Jede Unterseite hat oben links einen Pfeil zurück.
- **Deutliche Warnung:** vor dem Stornieren einer Rechnung oder Zahlung erscheint eine rote Warnung „Das lässt sich
  nicht rückgängig machen.“
- **„Zum Prüfen“ statt „Entwurf“:** Rechnungen ohne Nummer (z. B. von wiederkehrenden Rechnungen) stehen oben in der
  Liste und auf der Startseite unter „Rechnungen zum Prüfen“. Der Filter „Entwürfe“ entfällt.
- **Wiederkehrend einrichten** öffnet jetzt eine eigene Seite statt eines Fensters.

## Neu in 0.9.26 (17.12.2026, Build 742) — Branchenpaket und Hell/Dunkel

- **Branchenpaket:** unter Optionen → App → „Branchenpaket“ geben Sie Ihren Beruf ein (z. B. „Malermeister“); die App
  schlägt passende Pakete vor. Ein Paket bringt Texte, Warengruppen, typische Artikel (ohne Preise) und Einstellungen
  mit. Vor dem Übernehmen zeigt die App, was sich ändert. Was Sie selbst eingetragen haben, bleibt unverändert.
  Zum Ausprobieren können Übungskunden mit „TEST“ im Namen angelegt werden. Verfügbar: „Allgemein“ und „Handwerk“;
  weitere Branchen folgen.
- **Hell oder dunkel:** unter Optionen → App → „Darstellung“ wählen Sie „Wie Android“ (wie bisher), „Immer hell“ oder
  „Immer dunkel“.
- **Storno mit Projektstunden:** wird eine Rechnung storniert, werden darauf abgerechnete Stunden aus „Zeiten &
  Projekte“ wieder abrechenbar (das Modul ist in dieser Version noch ausgeblendet).

## Neu in 0.9.25 (17.12.2026, Build 741) — Testversion nur mit der Haupt-App

- **„Zeiten & Projekte“ ausgeblendet:** das Modul ist noch in Entwicklung. In dieser Version gibt es keinen Weg dorthin
  (Startseite, Optionen, Angebot, Auftrag, Kundenhistorie). Daten und Datenbank bleiben unverändert; das Modul wird
  später mit einer neuen Version wieder eingeblendet.
- **Telefon: Kopfzeile einzeilig:** auf schmalen Bildschirmen zeigt die Kopfzeile nur Symbole statt „Drucken“ mit Text,
  damit „Rechnung“ und Nummer nicht mitten im Wort umbrechen.
- **Auswahlknöpfe mit zwei Zeilen:** z. B. „Winter“ mit „Okt–März“ darunter – gleich große Schrift wie „Ganzjährig“,
  nichts abgeschnitten.

## Neu in 0.9.24 (15.12.2026, Build 740) — Zeiten & Projekte im Markenauftritt

- **Modulfarbe Lila und Modul-Kachel:** „Zeiten & Projekte“ zeigt oben die Kachel des Moduls (Uhr auf Midnight, Ecken
  in Lila) – wie im Markenhandbuch Nordlicht II festgelegt.
- **Stunden-Balken:** bei Projekten mit Angebot oder Auftrag zeigt ein schmaler lila Balken, wie viel der angebotenen
  bzw. beauftragten Stunden schon erfasst ist.

## Neu in 0.9.23 (15.12.2026, Build 739) — Zeiten & Projekte: Auftragsstunden nicht doppelt

- **Nur Mehrstunden aus dem Projekt:** ein bestätigter Auftrag rechnet seine Stunden-Positionen selbst ab (über seinen
  Rechnungsentwurf). Erfasste Zeiten im Projekt füllen diese Stunden zuerst auf – die ältesten zuerst, je Artikel –
  und gelten damit als über den Auftrag abgerechnet. „Rechnung erstellen“ im Projekt nimmt nur, was darüber hinausgeht.
  Ein Eintrag, der über die Grenze geht, wird geteilt (Dauer bleibt, Uhrzeiten entfallen).
- Solange die Rechnung des Auftrags ein Entwurf ist, lassen sich diese Einträge noch ändern oder löschen; die Verteilung
  wird dann neu berechnet.

## Neu in 0.9.22 (15.12.2026, Build 738) — Zeiten & Projekte: Aufträge

- **Projekt zum Auftrag:** im Auftrag „Zeiten erfassen – Projekt anlegen“ (bzw. „Projekt öffnen (Zeiten)“). Kunde,
  Lieferadresse und Notiz kommen aus dem Auftrag, nichts wird neu eingetippt. Beim Bearbeiten eines Projekts lässt sich
  ein Auftrag auch nachträglich wählen.
- **Stunden laut Auftrag:** das Projekt zeigt, heller, die Stunden-Positionen des Auftrags neben den erfassten Stunden.
  In der Übersicht stehen „Aufträge ohne Projekt“ (Aufträge mit Stunden, nicht storniert, noch nicht geliefert).
- **Nichts doppelt berechnen:** ein bestätigter Auftrag hat schon einen eigenen Rechnungsentwurf mit seinen Positionen.
  Das Projekt und „Rechnung erstellen“ weisen darauf hin, wenn darin Stunden stehen.

## Neu in 0.9.21 (15.12.2026, Build 737) — Zeiten & Projekte: offene Stunden

- **Nicht abgerechnete Stunden:** eine Liste aller Projekte mit abrechenbaren Zeiten, die noch auf keiner Rechnung
  stehen – nach Kunde, die am längsten wartenden zuerst, mit Stunden, Betrag netto und „Seit …“. Jeweils mit
  „Rechnung erstellen“. Darunter, heller, Stunden, die schon in einem Rechnungsentwurf stehen, der noch nicht
  abgeschlossen ist. Zu öffnen über die Zeile „… noch nicht abgerechnet“ auf der Startseite oder „Alle ansehen ›“ in
  „Zeiten & Projekte“.
- **Projekte beim Kunden:** die Rechnungshistorie eines Kunden zeigt seine Projekte mit erfassten und noch nicht
  abgerechneten Stunden; ein Tipp öffnet das Projekt.

## Neu in 0.9.20 (15.12.2026, Build 736) — Modul „Zeiten & Projekte“

- **Zeiten & Projekte:** Arbeitszeiten je Projekt, Baustelle oder Objekt erfassen – unter Optionen → App →
  „Zeiten & Projekte“ oder auf der Startseite mit „Zeit erfassen“.
- **Nichts doppelt eintippen:** Kunde, Adresse und Stundensätze kommen aus dem, was schon in der App steht. Stundensätze
  legen Sie einmal unter „Artikel & Leistungen“ mit der Einheit „Stunde“ an (z. B. „Geselle“ 55 €). Aus einem
  abgeschlossenen Angebot entsteht das Projekt mit einem Tipp („Zeiten erfassen – Projekt anlegen“), mit Kunde und
  Baustellenadresse aus dem Angebot.
- **Angeboten und erfasst nebeneinander:** Im Projekt stehen die Stunden laut Angebot in heller Schrift neben den
  erfassten Stunden. Angebote ohne Projekt erscheinen in der Übersicht ebenfalls hell, darunter.
- **Für mehrere Personen auf einmal:** Wer für die Kolonne erfasst, wählt mehrere Namen – die App speichert einen Eintrag
  je Person. Früher verwendete Namen stehen zum Antippen bereit.
- **Von–Bis mit Pause oder nur die Dauer** („2,5“ oder „2:30“). Interne Zeit (Werkstatt, Verwaltung) wird erfasst,
  aber nie abgerechnet.
- **Rechnung erstellen:** Ein Tipp macht aus allen offenen abrechenbaren Zeiten einen normalen Rechnungsentwurf –
  zusammengefasst je Tätigkeit und Satz oder jeder Eintrag einzeln. Leistungszeitraum und Baustellenadresse werden
  übernommen. Abgerechnete Zeiten sind gesperrt; löschen Sie den Entwurf, sind sie wieder frei.
- **Kunden mit Projekten** können – wie Kunden mit Rechnungen, Angeboten oder Aufträgen – nicht gelöscht werden.

## Neu in 0.9.19 (12.12.2026) — Fälligkeitstag, Feiertage, Endpreise

- **Wiederkehrende Rechnungen – Monate wählen:** Ganzjährig, Winter (Okt–März), Sommer (Apr–Sep) oder eigene Monate.
  Darunter sehen Sie, für welche Monate die nächsten Entwürfe entstehen.
- **Wann ist die Zahlung fällig?** Neu: „Am 1. des Monats“ (Standard), ein genauer Tag (z. B. der 15.) oder ein
  Wochentag (z. B. „2. Donnerstag“, „letzter Freitag“) – oder wie bisher „Tage nach Rechnung“. Fällt der Tag auf ein
  Wochenende oder einen Feiertag, gilt der nächste Werktag.
- **Feiertage:** Unter Einstellungen → Feiertage wählen Sie das Bundesland Ihres Betriebs. Für Bayern, Sachsen und
  Thüringen gibt es Häkchen für örtliche Feiertage (z. B. Mariä Himmelfahrt, Augsburger Friedensfest). Auf Wunsch
  gelten die Feiertage am Ort des Kunden.
- **Fälligkeit vor heute:** Liegt ein Fälligkeitstag schon in der Vergangenheit, fragt die App nach, bevor sie den Plan
  speichert, und legt die Entwürfe dafür sofort an.
- **Keine doppelten Rechnungen:** Für einen Zeitraum, den ein Plan schon berechnet hat, entsteht kein zweiter Entwurf.
  Nach dem Wiederherstellen einer Sicherung tragen neue Entwürfe einen Prüfhinweis.
- **Ein Build für alle (Build 735):** Es gibt keine Sonderfassung mit vorgeladener Kundenliste mehr. Ihre
  vorhandenen Kunden bleiben beim Update erhalten.
- **Endpreise (brutto):** Wer Preise inklusive Umsatzsteuer nennt (z. B. 45,00 €), kann unter Einstellungen
  „Endpreise (brutto) auf der Rechnung“ einschalten. Dann steht auf der Rechnung genau dieser Betrag – ohne
  Cent-Abweichung –, darunter „darin netto“ und „darin 19 % USt.“. Standard: aus. Für Kleinunternehmer ohne Wirkung.

## Neu in 0.9.18 (12.12.2026) — Schlussrechnung übersichtlicher, Abschläge nur bei Bedarf

- **Nur bei Bedarf sichtbar:** Abschlags- und Schlussrechnungen erscheinen im Rechnungsentwurf erst, wenn Sie sie unter
  Optionen → „Abschlags- und Schlussrechnungen verwenden“ einschalten. Bereits angelegte bleiben immer sichtbar.
- **Neue Schlussrechnung:** Oben steht die gesamte Leistung mit voller Umsatzsteuer. Darunter folgen die Abschläge
  (netto, USt, brutto) und zum Schluss „Noch zu zahlen“. Pro Schlussrechnung wählen Sie, ob die Abschläge
  **einzeln** (Standard) oder **zusammengefasst** in einer Zeile stehen.
- **Abschlagsrechnung:** Das Datum heißt jetzt „Voraussichtliches Leistungsdatum“ bzw. „Voraussichtlicher
  Leistungszeitraum“ – so verlangt es die Finanzverwaltung für Rechnungen vor der Leistung.
- **Vordruck (Druck auf Ihr Papier):** Über den Positionen steht eine Titelzeile, z. B. „2. Abschlagsrechnung ·
  Vorhaben: Badsanierung“.
- **Rechnungsliste:** Unter Kunde und Datum steht „2. Abschlag · …“ bzw. „Schlussrechnung · …“.
- **Ruhigere Auswahl:** Die Monate bei wiederkehrenden Rechnungen und weitere Auswahlfelder sind jetzt gleich groß
  und in Reihen ausgerichtet.
- **Seitenumbruch:** Passt die Summe nicht mehr auf die Seite, kommt sie vollständig auf eine eigene Seite, statt in
  die Bankverbindung zu laufen.

## Neu in 0.9.17 (12.12.2026) — Abschlags- und Schlussrechnungen

- **Art der Rechnung:** Im Rechnungsentwurf wählen Sie „Rechnung“, „Abschlagsrechnung“ oder „Schlussrechnung“.
  Alle laufen über denselben Nummernkreis wie Ihre übrigen Rechnungen.
- **Abschlagsrechnung:** Geben Sie dem Vorhaben einen Namen (z. B. „Badsanierung Lindenweg 8“) oder wählen Sie ein
  laufendes Vorhaben. Den Betrag tragen Sie frei ein – oder lassen ihn mit „Betrag aus Angebot berechnen …“ als
  Prozentsatz eines Angebots ausrechnen. Die App nummeriert mit: „1. Abschlagsrechnung“, „2. Abschlagsrechnung“ …
- **Schlussrechnung:** Vorhaben wählen, die gesamte Leistung eintragen und „Abschläge abziehen“ tippen. Jede
  Abschlagsrechnung wird mit Nummer, Datum, Nettobetrag und Umsatzsteuer abgezogen. Stornierte Abschläge zählen nicht.
- **Schutz vor Fehlern:** Die App lässt eine Schlussrechnung nur abschließen, wenn alle Abschläge abgezogen sind,
  kein Entwurf einer Abschlagsrechnung mehr offen ist und das Ergebnis nicht negativ ist.
- **E-Rechnung:** Abschlagsrechnungen tragen den Code 326 („Teilrechnung“), Schlussrechnungen den normalen Code 380.

## Neu in 0.9.16 (11.12.2026) — Eigener Einleitungstext, Platzhalter, neue Einheiten

- **Einleitungstext je Rechnung:** In der Rechnung „Eigener Einleitungstext für diese Rechnung“ anhaken und z. B.
  „Pflege für das Objekt Lindenweg 8 im {Monat}:“ schreiben. Ohne Häkchen gilt wie bisher der Standardtext aus den
  Optionen.
- **Platzhalter, die die App selbst füllt:** {Monat} (z. B. „Mai 2027“), {von} und {bis} (Leistungszeitraum),
  {Leistungsdatum}, {Rechnungsdatum}, {Tage} (Zahlungsziel). Das gilt auch für den Standard- und den Schlusstext.
- **Eigene Platzhalter** wie {Objekt} oder {Anlass} ersetzen Sie selbst – solange einer im Text steht, lässt sich die
  Rechnung nicht abschließen. So landet nie „{Objekt}“ auf einer Rechnung.
- **Wiederkehrende Rechnungen** übernehmen den Einleitungstext; {Monat} wird in jedem Entwurf passend gefüllt.
- **Neue Einheiten:** „Monat“ und „Einsatz“.

## Neu in 0.9.15 (10.12.2026) — Wiederkehrende Rechnungen

- **Wiederkehrende Rechnungen:** Rechnung öffnen → ⋮ → „Als wiederkehrend einrichten“. Kunde, Positionen, Preise und
  Zahlungsart werden übernommen; Sie wählen monatlich, vierteljährlich, halbjährlich oder jährlich, den ersten
  Zeitraum, die Monate (z. B. nur Oktober–März) und auf Wunsch einen letzten Monat.
- **Nur Entwürfe:** Am Ende jedes Zeitraums legt die App einen Entwurf an. Sie prüfen ihn und schließen ihn ab –
  einzeln oder mit „Alle abschließen“. Es geht nichts von allein hinaus.
- **Verpasste Monate:** War die App länger nicht geöffnet, werden die fehlenden Zeiträume beim nächsten Start
  nachgeholt, mit Hinweis.
- **Leistungszeitraum:** Auf der Rechnung steht z. B. „Leistungszeitraum: 01.05.2027 – 31.05.2027“; auch in jeder
  normalen Rechnung können Sie jetzt statt eines Tages einen Zeitraum angeben. Die E-Rechnung enthält ihn ebenfalls.
- **Preise ändern:** Bei „Preise anpassen“ sehen Sie, welche wiederkehrenden Rechnungen den Artikel enthalten, und
  entscheiden per Häkchen, ob sie den neuen Preis bekommen. Wiederkehrende Rechnungen mit eigenem (Vertrags-)Preis
  sind zunächst nicht angehakt.
- Übersicht unter Rechnungen → Symbol „Wiederkehrende Rechnungen“ (oben rechts): Entwürfe zum Prüfen, Pläne
  bearbeiten, pausieren oder löschen. Bereits erstellte Rechnungen bleiben beim Löschen erhalten.

## Neu in 0.9.14 (10.12.2026) — Sicherer wiederherstellen, ehrlichere Support-Kopie

- **Wiederherstellen:** Die App prüft eine Sicherung jetzt zuerst vollständig. Ist sie beschädigt, verändert oder
  stammt sie aus einer neueren App-Version, wird nichts angefasst und Sie erhalten eine klare Meldung.
- **Support-Kopie heißt jetzt „Geschwärzte Kopie“:** Zusätzlich entfernt werden DATEV-Berater- und Mandantennummer,
  Lieferanten empfangener E-Rechnungen, Leitweg-IDs, Angebotstexte und frei eingetippte Positionstexte. Beträge,
  Daten und Rechnungsnummern bleiben – ganz anonym ist die Kopie damit nicht, das steht jetzt auch so da.
- **Größenbegrenzung:** Eingangsrechnungen bis 20 MB, Sicherungen bis 200 MB – größere Dateien lehnt die App mit
  Hinweis ab, statt abzustürzen.
- **Datenschutzhinweis:** ergänzt um das GoBD-Protokoll und den Fehlerbericht.
- **Lizenzen:** vollständige Hinweise für PdfBox-Android (Apache-NOTICE, Adobe-Schriftmaße, Unicode-Daten,
  Schrift Liberation Sans).

## Neu in 0.9.13 (10.12.2026) — Rechnungen sicher aufbewahrt (GoBD)

- **Archiv:** Beim Abschließen legt die App die Rechnung als PDF (und als E-Rechnung) unveränderlich ab. Erneutes
  Teilen oder Drucken liefert genau diese Fassung – auch wenn Sie später Vordruck oder Firmendaten ändern. Ältere
  Rechnungen werden beim nächsten Start einmal nachträglich abgelegt.
- **Abgeschlossen heißt abgeschlossen:** Eine abgeschlossene Rechnung, ihre Positionen und ihre Zahlungen lassen sich
  nicht mehr ändern oder löschen – auch nicht über Umwege. Korrigieren Sie mit einer Stornorechnung.
- **Zahlungen stornieren statt löschen:** Eine falsch erfasste Zahlung wird mit Grund storniert. Die App bucht einen
  Gegenbetrag; beide Einträge bleiben sichtbar.
- **Leistungsdatum:** Beim Abschließen zeigt die App das Leistungsdatum an und fragt, ob es stimmt. Rechnungen aus
  einem Auftrag übernehmen das Lieferdatum.
- **Steuerberater-Export:** Stornierte Rechnungen und Stornorechnungen werden jeweils in ihrem eigenen Zeitraum
  gezählt; die Übersicht weist sie getrennt aus.
- **Datensicherung:** Kann das Sicherungs-Passwort nicht gelesen werden, sichert die App nur noch auf dem Gerät und
  meldet das – nie mehr unverschlüsselt in die Cloud.
- **Cloud ohne Passwort:** Sie entscheiden weiterhin selbst. Wählen Sie eine Cloud ohne Passwort, weist die App
  einmal deutlich auf das Risiko hin, und auf der Seite „Datensicherung“ bleibt ein Hinweis stehen, bis ein Passwort
  gesetzt ist.
- **Lizenzen:** Die Liste „Open-Source-Lizenzen“ ist jetzt vollständig.
- **Nummernkreis bleibt beim Gerät:** Eine Sicherung von einem anderen Gerät übernimmt dessen Rechnungsnummern nicht.
- **Empfangene E-Rechnungen:** Die App fragt nach, bevor sie eine geöffnete Datei übernimmt, und lehnt verdächtig
  aufgebaute Dateien ab.
- **Protokoll:** Fehlen die letzten Einträge im Export-Protokoll, weist die App darauf hin.

## Neu in 0.9.12 (10.12.2026) — Klare Ordnung auf allen Seiten

- **Gemeinsame Kanten:** Felder, Karten und Knöpfe beginnen und enden auf derselben Linie – auf Telefon und Tablet.
- **Gleich große Auswahlfelder:** Zahlungsart, Netto/Brutto, Einheiten, Ratenabstand und Vordruck-Art stehen in gleich
  breiten Feldern nebeneinander statt in unterschiedlich langen Knöpfchen.
- **Gleich große Knöpfe:** Untereinander stehende Knöpfe (z. B. „Entwurf speichern“) sind gleich breit und gleich hoch,
  ihre Beschriftung bleibt einzeilig.
- **Adressen:** Straße/Hausnummer und PLZ/Ort teilen sich die Zeile immer im gleichen Verhältnis.
- **Startseite:** Die Schnellaktionen stehen in einem gleichmäßigen Raster, die Kennzahlen-Karten sind gleich hoch.
- **Angebot:** Der Status („Entwurf“, „Offen“ …) ist so groß wie die übrige Schrift.

## Neu in 0.9.11 (10.12.2026) — Fehlerbericht, Aufträge, besser lesbar auf kleinen Telefonen

- **Fehlerbericht nach einem Absturz:** Wird die App unerwartet beendet, fragt sie beim nächsten Start, ob Sie einen
  Fehlerbericht teilen möchten (z. B. per Telegram oder E-Mail). Sie können ihn vorher ansehen. Ohne Ihr Zutun
  verlässt nichts das Gerät.
- **Aufträge:** „Unterwegs“ oder „Geliefert“ bei einem noch nicht bestätigten Auftrag fragt zuerst, ob der Auftrag
  festgeschrieben werden soll. In der Auftragsliste ist „Offen“ jetzt farbig markiert.
- **Kleine Telefone:** Datumsfelder, „Anzahl Raten“, die Leiste unten und die Knöpfe unter dem Angebot werden nicht
  mehr abgeschnitten.
- **Rechnung abschließen:** Fehlende Angaben stehen nur noch einmal da; ein Knopf führt direkt zu den Betriebsdaten.
- **Vordruck-Auswahl:** Die Möglichkeiten sind deutlicher voneinander getrennt.
- **Angebote:** Die Einleitung lautet jetzt „Gerne biete ich Ihnen Folgendes an:“ (eigene Texte bleiben).
- **Artikel wählen:** Hat eine Preistabelle noch keine Einträge, steht dort ein Hinweis, statt dass sie fehlt.
- **Leiste unten:** Die kleinen farbigen Punkte an den Symbolen sind weg – sie sahen aus wie ungelesene Nachrichten.
- **Schneller** auf älteren Geräten: einige Listen und Eingabeseiten rechnen beim Anzeigen weniger.

## Neu in 0.9.10 (08.12.2026) — Warengruppen, alle Preise auf einmal ändern, Steuersatz Brennholz

- **Alle Preise ändern:** Unter Artikel & Leistungen ändern Sie zum Saisonwechsel viele Preise auf einmal – alle,
  eine Preistabelle oder eine Warengruppe, um % oder um € je Einheit. Vorher sehen Sie für jeden Artikel alt → neu.
  Bereits geschriebene Rechnungen, Angebote und Aufträge ändern sich nicht. Preise von 0,00 € (z. B. freie Lieferung)
  bleiben, wie sie sind.
- **Warengruppen:** Jeder Artikel kann eine Warengruppe bekommen (z. B. Lieferung, Dienstleistung, Anzünden &
  Briketts). Die Liste ist danach geordnet. Die vier Lieferzonen stehen schon in „Lieferung“.
- **Steuersatz für Brennholz prüfen:** Wer Umsatzsteuer ausweist (keine Kleinunternehmer-Regel), wird einmal gefragt,
  ob die vorbelegten 7 % für Brennholz und die Lieferzonen stimmen – „7 % bestätigen“ oder „Auf 19 % ändern“.
- **Übungsdaten löschen** entfernt jetzt auch Artikel, deren Name mit „TEST“ beginnt.

## Neu in 0.9.9 (07.12.2026) — PLZ-Prüfung, Einrichtungs-Assistent, Prüfung empfangener E-Rechnungen

- **PLZ-Verzeichnis für Deutschland, Österreich und die Schweiz:** Überall, wo Sie eine Adresse eingeben (Kunden,
  Ihr Betrieb, Lieferadressen in Rechnungen, Aufträgen und Angeboten), prüft die App, ob PLZ und Ort zusammenpassen.
  Ist das Feld „Ort“ leer, trägt sie den Ort ein – gibt es mehrere Orte zu einer PLZ, können Sie einen antippen.
  Passt etwas nicht, sehen Sie, welcher Ort laut Verzeichnis dazugehört. Stimmt Ihre Eingabe trotzdem, tippen Sie
  „Meine Eingabe ist richtig“ – die App merkt sich das für genau diese Adresse. Die App überschreibt nie etwas, das
  Sie eingetippt haben. Das Verzeichnis ist in der App enthalten; sie geht dafür nicht ins Internet.
- **Datensicherung einrichten – Schritt für Schritt:** Unter Optionen → Datensicherung und über den Hinweis auf der
  Startseite führt ein Assistent durch die Einrichtung: Cloud oder SD-Karte wählen, prüfen, ob die App der Cloud
  installiert ist, Passwort ja oder nein, Speicherort wählen (mit Anleitung), Test-Sicherung und zum Schluss die
  Frage „Sehen Sie die Datei in Ihrer Cloud?“.
- **Empfangene E-Rechnungen werden geprüft:** Die App rechnet nach (Positionen, Umsatzsteuer, Gesamt- und
  Zahlbetrag), prüft die Pflichtangaben einer Rechnung und ob die Rechnung an Sie adressiert ist. Auffälligkeiten
  erscheinen als Hinweis – die Rechnung bleibt unverändert. Neu ist außerdem eine **Lesefassung als PDF** zum
  Ausdrucken (Symbol „Drucken“ oben). Im Paket für die Steuerberatung liegt sie neben jeder reinen XML-Rechnung.

## Neu in 0.9.8 (07.12.2026) — Navigation, Datensicherung, Nummernformat, interne Notizen

- **„Home“ heißt Startseite:** Ein Tipp auf „Home“ zeigt immer die Startseite. Was Sie von der Startseite aus öffnen
  (z. B. einen Rechnungsentwurf), gehört zu seinem Bereich (hier „Rechnungen“). Die anderen Bereiche öffnen dort, wo Sie
  zuletzt waren; ein zweiter Tipp auf den aktiven Bereich führt zu dessen Anfang. Nach einem Neustart der App beginnt
  alles auf der jeweiligen Startseite.
- **Eingaben bleiben erhalten:** Was Sie in Rechnungen, Kunden, Angeboten, Aufträgen, Artikeln, Belegen oder den
  Firmendaten eingetippt, aber noch nicht gespeichert haben, bleibt beim Wechseln in einen anderen Bereich und im
  Hintergrund erhalten – bis Sie den Eintrag schließen oder die App ganz schließen.
- **Einstellungen:** oben links jetzt ein Zurück-Pfeil.
- **Datensicherung übersichtlicher:**
  - Sie wählen, wie oft gesichert wird (täglich, wöchentlich, oder täglich und zusätzlich nach jeder abgeschlossenen
    Rechnung) und ungefähr wann („gegen 21 Uhr“). Android startet die Sicherung ungefähr zu dieser Zeit.
  - Fällt eine geplante Sicherung aus, erscheint ein Hinweis auf der Startseite, in „Rechnungen“ und in der
    Datensicherung – mit „Jetzt sichern“.
  - Sicherungen auf dem Gerät heißen jetzt richtig „Manuelle Sicherung“ oder „Automatische Sicherung“.
  - Das Passwort ist freiwillig: Nach der Wahl des Ziels fragt die App „Mit Passwort“ oder „Ohne Passwort“.
  - Cloud (Google Drive, OneDrive, Dropbox …): über „Als Datei speichern“; erscheint die Cloud-App dort nicht,
    über „Einmalig sichern über Teilen“ – dort erscheinen alle installierten Apps. Die App selbst geht nie ins Internet.
- **Nummernformat (neu):** Unter Optionen → Betrieb → „Nummernformat …“ legen Sie fest, wie Rechnungs-, Angebots- und
  Lieferscheinnummern aussehen (Präfix, Jahr, Trennzeichen, Stellen, jährlich neu oder fortlaufend). Die Vorgabe bleibt
  wie bisher. Sind schon Nummern vergeben, braucht eine Änderung drei Bestätigungen und wird im Protokoll vermerkt.
- **Interne Notizen (neu):** Rechnungen, Angebote und Aufträge haben ein Feld „Interne Notiz“, das nie gedruckt wird.
- **Belege nach dem Steuerberater-Export:** Ein Beleg, der schon an den Steuerberater ging, lässt sich nicht mehr
  löschen; Änderungen daran brauchen einen Grund und werden in `Belege_Korrekturen.csv` aufgeführt.

## Neu in 0.9.7 (06.12.2026) — Startbildschirm, neues Symbol, Daten für den PC

- **Neues App-Symbol und Startbildschirm:** Das Symbol „Kunden & Rechnungen“ im Kontor-Stil. Beim Start der App
  erscheint kurz (ca. ¾ Sekunde) ein Startbildschirm mit dem Rechnungen-Symbol und dem Kontor-Schriftzug – nur beim
  echten Start, nicht beim Zurückwechseln in die App.
- **Name:** Auf dem Startbildschirm des Geräts heißt die App kurz „Rechnungen“, in den Einstellungen des Geräts
  „Kontor – Kunden & Rechnungen“.
- **Für den PC bereitstellen (neu):** Unter Optionen → App → „PC“ erstellt die App eine Datei mit allen Daten und allen
  fertigen Dokumenten als PDF (Rechnungen, Stornorechnungen, Angebote, Lieferscheine, Mahnungen) – für das kommende
  Kontor für Windows. Die Datei ist wie ein Backup mit dem Backup-Passwort geschützt und zugleich eine vollständige
  Datensicherung. Fertige PDFs werden einmal erzeugt und dann wiederverwendet; sie sind nicht Teil normaler Backups.
- **Wortwahl:** „Handy“ heißt in den letzten drei Stellen jetzt ebenfalls „Gerät“.

## Neu in 0.9.6 (05.12.2026) — DATEV-Format (Vorschau), Belege & Ausgaben

- **Belege & Ausgaben (neu):** Auf der Startseite „Beleg erfassen“: Tankquittung, Baumarkt-Bon oder Rechnung eines
  Lieferanten fotografieren (oder als PDF wählen), dazu Datum, Lieferant, Betrag, MwSt.-Satz, Kategorie und „Bezahlt mit“.
  Unter „Belege & Ausgaben ansehen“ stehen alle Belege und – im zweiten Reiter – die Kontoauszüge: je Monat das PDF aus dem
  Online-Banking oder ein Foto des Papierauszugs.
- **Alles im Steuerberater-Export:** Der ZIP enthält jetzt auch `Belege/` (Fotos/PDFs), `Belege.csv`, `Kontoauszuege/`
  und – mit DATEV-Einstellungen – die Ausgaben als DATEV-Buchungen. „Liesmich.txt“ beginnt mit einer Inhaltsübersicht
  zum Abhaken (was drin ist, was fehlt). Die Prüfung vor dem Export meldet fehlende Kontoauszüge und Belege ohne Foto.
- **Kleinunternehmer:** Die MwSt. auf dem Beleg wird nur notiert, keine Vorsteuer gebucht.

- **DATEV-Dateien im Steuerberater-Export:** Unter Optionen → „DATEV-Einstellungen“ einmal Berater- und Mandantennummer
  eintragen (Kontenrahmen SKR 03 ist vorgewählt, Konten sind übliche Standardwerte – bitte vom Steuerberater bestätigen
  lassen). Danach enthält der „Export für Steuerberater“ zusätzlich einen Ordner `DATEV/` mit Buchungen je Monat
  (Rechnungen inkl. Stornorechnungen) und den Kundenstammdaten (Debitoren, ohne Telefon/E-Mail). Zahlungen gehen nur
  mit, wenn Sie das einstellen („Nein“ / „Nur Barzahlungen“ / „Alle“); in `Zahlungen.csv` stehen sie immer.
- Ohne Berater-/Mandantennummer funktioniert der Export wie bisher – nur ohne DATEV-Ordner, mit Hinweis.
- **Vorschau:** bis der Steuerberater eine Datei testweise eingelesen hat, bitte die erste Datei gemeinsam prüfen.

## Neu in 0.9.5 (05.12.2026)

- **Mehr Geräte möglich:** Jedes Gerät bekommt ein eigenes Kürzel für die Rechnungsnummern – jetzt A–Z und 0–9 ohne die leicht
  verwechselbaren O, I und 1 (33 Geräte). Mit nur einem Gerät bleibt es bei 2027-001; bei mehreren Geräten nimmt das Hauptgerät „A“.
- **Hausnummer:** Beim Kunden und in den eigenen Firmendaten ist die Hausnummer jetzt Pflicht – außer Sie kreuzen
  „Keine Hausnummer“ an (z. B. Hof, „Am Sportplatz“). Straße und Hausnummer dürfen jede Form haben, z. B. „N6“ und „3“.
- **Kundenanschrift:** Straße, PLZ und Ort sind beim Speichern eines Kunden Pflicht.
- **Rechnung abschließen:** Fehlt etwas Vorgeschriebenes, nennt die App jetzt alle fehlenden Angaben auf einmal.
- **„Noch offen“ unter „Speichern“:** Eine Zeile direkt unter dem Knopf nennt, was noch fehlt. Solange etwas
  fehlt, wirkt der Knopf blass – antippen springt zum ersten fehlenden Feld.
- **Kunde als Entwurf speichern:** Fehlt noch etwas, lässt sich ein neuer Kunde mit „Als Entwurf speichern
  (später vervollständigen)“ sichern. Entwürfe stehen mit „Entwurf“ in der Liste und auf Home unter „Zu erledigen“,
  sind aber für Rechnungen, Angebote und Aufträge erst wählbar, wenn sie vollständig sind.
- **Testbereich (für Tester):** ganz unten unter Optionen → App. Dort lässt sich einstellen, wie streng die App prüft
  und wie sie auf Fehlendes hinweist; die App merkt sich, welche Hinweise erschienen sind und was damit geschah
  (nur Feldnamen, keine Inhalte). Ist er aus, verhält sich die App wie gewohnt.

## Neu in 0.9.4 (03.12.2026)

- **Mehrseitige Dokumente:** Rechnungen (alle Vordruck-Arten), Angebote und Lieferscheine laufen über
  so viele Seiten wie nötig – mit „Seite 1 von 2“. Summen, Zahlungs- und Bankangaben stehen auf der
  letzten Seite. Die Vorschau zeigt alle Seiten.
- **Aufträge festschreiben:** Mit „Bestätigt“ wird ein Auftrag festgeschrieben und kann nicht mehr
  geändert werden – Rechnung und Lieferschein zeigen immer genau diesen Stand. Muss doch etwas anders
  sein: „Stornieren und als neuen Auftrag kopieren“.
- **Export für Steuerberater in drei Schritten:** Zeitraum wählen → Vollständigkeit prüfen (Entwürfe,
  Nummernlücken, fehlende E-Rechnungsangaben, Überfälliges, Datensicherung) → senden.
- **E-Rechnungen direkt öffnen:** Im E-Mail-Programm den Anhang antippen → „Öffnen mit“ → Kontor.
- **Datenschutz-Anfrage eines Kunden:** E-Mail, Telefon und Notizen mit einem Tipp löschen; Rechnungen
  bleiben erhalten.

## Neu in 0.9.3 (02.12.2026)

- **Keine abgeschnittenen Rechnungen mehr:** Lange Rechnungen wurden vorher still abgeschnitten; in 0.9.3
  ließen sie sich nicht abschließen, seit 0.9.4 laufen sie über mehrere Seiten.
- **Lieferscheine** haben jetzt eine eigene, lückenlose Nummer pro Jahr: LS-2026-001, LS-2026-002 …
- **Angebote** merken sich beim Abschließen, ob Sie Kleinunternehmer sind – wie Rechnungen.
- **Export für Steuerberater:** die Option „Nur steuerrelevante Rechnungen“ entfällt; es kommen immer
  alle Rechnungen des Zeitraums mit.

## Neu in 0.9.2 (02.12.2026)

- **Export-Protokoll (für Notfälle):** Die App hält fest, wann sie welche Datei herausgegeben hat
  (Rechnungen, E-Rechnungen, XML, Exporte, Sicherungen) und welche E-Rechnungen empfangen oder gelöscht
  wurden – mit Prüfsumme je Datei. Bewusst versteckt: Optionen → App → Datensicherung → ganz unten
  „Export-Protokoll (für Notfälle)“. Im Alltag nicht nötig; hilfreich bei Rückfragen vom Finanzamt oder
  wenn unklar ist, welche Fassung einer Rechnung verschickt wurde.

## Neu in 0.9.1 (01.12.2026)

- **E-Rechnungen empfangen:** Optionen → App → „Empfangene E-Rechnungen“. Mit „+“ öffnen Sie eine
  E-Rechnung von einem Lieferanten (XRechnung als XML-Datei oder ZUGFeRD-PDF). Die App zeigt sie in
  Klarschrift (Absender, Positionen, Beträge, Bankverbindung) und bewahrt die Originaldatei unverändert
  auf – sie ist Teil der Datensicherung und kommt in den Export für den Steuerberater
  (Ordner „Eingangsrechnungen“). Seit 2025 muss jeder Betrieb E-Rechnungen empfangen können.
- **E-Rechnung als XML-Datei:** In der Rechnungsvorschau (Menü) lässt sich die E-Rechnung zusätzlich als
  reine XML-Datei teilen oder speichern – für Behördenportale, die nur XRechnung-XML annehmen.
- **Hinweise auf fehlende Angaben:** Fehlt etwas, das eine E-Rechnung braucht (z. B. Steuernummer,
  IBAN, bei XRechnung die E-Mail des Kunden), zeigt die Vorschau einen Hinweis.

## Neu in 0.9.0 (01.12.2026)

- **E-Rechnung (ZUGFeRD):** Jede abgeschlossene Rechnung, die Sie teilen, speichern oder per E-Mail
  senden, ist jetzt eine E-Rechnung: ein normales PDF mit eingebetteten Rechnungsdaten (ZUGFeRD,
  Profil EN 16931) für die Buchhaltungssoftware Ihres Kunden. Für Rechnungen an Behörden: Leitweg-ID
  beim Kunden eintragen, dann wird die E-Rechnung als XRechnung ausgegeben. Abschaltbar unter
  Optionen → Betrieb. Gedruckte Rechnungen bleiben wie bisher.

## Neu in 0.8.2 (30.11.2026)

- **Neues Aussehen** nach dem Kontor-Markenstil: ruhige Flächen, dunkle Schrift, Akzentfarbe
  Koralle; Dunkelmodus folgt der Geräte-Einstellung. Status (bezahlt, überfällig …) immer mit
  Symbol und Wort.
- **Schrift wählbar:** Optionen → App → „Schrift“: Standard oder **„Besonders gut lesbar“**.
- Große Schrift (Android-Einstellung) wird durchgehend unterstützt; Titelzeilen bleiben lesbar.

## Neu in 0.8.1 (29.11.2026)

- „Produkte“ heißt jetzt **„Artikel & Leistungen“**: Waren und Leistungen wie Lieferung oder
  Anfahrt gehören gleichermaßen in den Katalog. Artikel ohne Preis (0,00 €) sind markiert, die
  Auswahl „Aus Katalog“ zeigt Preise, und bei einer freien Zeile wie „Lieferung“ gibt es einmalig
  einen Tipp zu „Als Artikel speichern“.

## Neu in 0.8.0 (29.11.2026)

Davor (0.7.1/0.7.2): Zahlungsziel sofort/bar/nach Erhalt, Preise brutto oder netto, Lieferzonen,
Zoom, Beispieldaten, Home-Seite, anonymisierte Support-Kopie – Details im `docs/decisions-log.md`.

- **Optionen** in zwei Reitern: „Betrieb“ und „App“. Unter „App“ lässt sich die **Startseite**
  wählen (Home oder Rechnungen).
- **Sortieren und Filtern** in den Listen (Rechnungen mit Filtern Offen/Überfällig/Bezahlt/…);
  die Auswahl bleibt gespeichert.
- **Preistabellen** für beliebige Artikel: „Neue Preistabelle“ mit 1–3 Merkmalen, bearbeiten,
  löschen, „Neue Tabelle aus dieser“. Ein Merkmal gehört höchstens zu einer Tabelle.
- **Zahlungserinnerung, 1. und 2. Mahnung** aus der Rechnung heraus: neue Frist (Vorschlag
  10 Tage), freiwillige Mahngebühr, Brief als PDF. Keine Zinsberechnung. Home zeigt, welche Stufe
  fällig ist.
- **Lieferschein** aus einem Auftrag: Positionen und Mengen ohne Preise, mit Unterschriftsfeld.

## In Arbeit für 0.7 (noch nicht veröffentlicht) — Produkt- und Preiserfassung

- **Einheiten** (F5): Produkte verweisen jetzt auf eine Einheiten-Tabelle (Anzahl/Zeit/Länge/Fläche/
  Volumen/Gewicht/Pauschal) statt auf freien Text; vorbelegt mit den gängigen deutschen Einheiten
  (Stück, Sack, Palette, Stunde, Tag, m, km, m², m³, Ster, Raummeter, Schüttraummeter, l, kg, t,
  pauschal). Im Produkt-Editor: zwei Chip-Reihen (Typ, dann Einheit dieses Typs) plus „+ eigene“.
  Bestehende Produkte werden beim Update automatisch zugeordnet (Migration 12 → 13); ein unbekanntes
  Einheiten-Kürzel wird zu einer neuen eigenen Einheit statt die Migration scheitern zu lassen.
- **Preismatrix ist jetzt generisch** (F1): Die Holzart-/Qualität-/Lieferart-Matrix ist kein fest
  programmierter Sonderfall mehr, sondern die erste von künftig beliebig vielen benannten
  „Preistabellen-Gruppen“ über 1–3 frei wählbaren Merkmal-Kategorien (Migration 13 → 14 erkennt die
  bestehenden drei Kategorien automatisch und legt dafür eine Gruppe „Brennholz“ an — alle
  vorhandenen Preise und Produkt-IDs bleiben erhalten). Eine Oberfläche, um *weitere* Gruppen anzulegen
  oder ihre Kategorien nachträglich zu ändern, gibt es noch nicht — Werte (z. B. neue Holzarten)
  lassen sich wie bisher über Basisdaten → Holzarten/Qualitäten/Lieferarten verwalten.
- **Preise per Tastatur eintragen** (F2): Tab/Umschalt+Tab und Enter springen jetzt über die
  gesamte Matrix hinweg von Zelle zu Zelle (Tab nach rechts, dann in die nächste Zeile, dann in die
  nächste Holzart-Karte; Enter eine Zeile tiefer) — ohne den Bildschirm zu berühren, mit der
  Bluetooth-Tastatur. Eine wirklich fehlende Zelle (normalerweise nur kurz, bis die Matrix
  nachgezogen hat) zeigt „– fehlt –“ statt „…“.
- **Produkt duplizieren** (F3): „⋮“ in der Produktliste → „Duplizieren“ öffnet den Editor mit einer
  neuen, noch nicht gespeicherten Kopie (Name + „ (Kopie)“, Bezeichnung fokussiert und markiert);
  „Abbrechen“/Zurück hinterlässt keinen Eintrag. Eine Matrix-Preiszelle wird dabei zu einer
  gewöhnlichen freien Position, nicht zu einer zweiten Zelle derselben Kombination.
- **Freie Rechnungsposition als Produkt speichern** (F4): bei einer freien Position im
  Rechnungsentwurf öffnet „Als Produkt speichern“ einen Dialog mit Bezeichnung/Einheit/Preis,
  vorbelegt aus der Position; die Rechnung selbst bleibt unverändert. Ein Namens-/Einheiten-Konflikt
  fragt vor dem Überschreiben noch einmal nach. (Nur im Entwurf — bei einer bereits abgeschlossenen
  Rechnung zeigt die Vorschau die fertige Seite als Zeichnung, keine einzeln antippbaren Positionen.)
- Nicht Teil dieser Runde: „Alle Preise ändern“ (F6, Massenänderung mit %/€ und Rundung) — verschoben
  auf 0.7.1.

## In Arbeit für 0.6.2 (noch nicht veröffentlicht)
- **Angebote (neues Modul)**: Tab „Angebote“ (auf dem Telefon bleiben vier Tabs sichtbar, der Rest steht unter „Mehr“).
  Ein Angebot hat eine eigene Nummer `AN-2027-001` (getrennt von den Rechnungsnummern, vergeben erst beim Abschließen),
  „Gültig bis“ (Standard 30 Tage, einstellbar unter Optionen → Angebote), Einleitung, Schlusstext und Bedingungen.
  Nach dem Abschließen ist es gesperrt und kann angenommen, abgelehnt oder mit **„In Rechnung umwandeln“** in einen
  Rechnungsentwurf (gleicher Kunde und Positionen) übernommen werden. **„Als neues Angebot duplizieren“** erzeugt einen neuen Entwurf.
  Das PDF heißt „Angebot“ und enthält weder Bankverbindung noch Zahlungsaufforderung; Drucken, Teilen und „PDF speichern“ stehen im Angebot.
  Technik: Datenbank Version 12 (Migration 11 → 12, geprüft mit `MigrationTest`); Tests `OfferRepositoryTest`, `OfferRulesTest`,
  `OfferPdfLayoutTest`, `OfferUiTest`, `PhoneNavUiTest`. „Übungsdaten löschen“ entfernt auch Angebote.
- **Vorschau zeigt die Rechnung selbst** als Seite (gleiche Zeichnung wie das PDF), auf dem Tablet links die Seite, rechts Status und Zahlungen. Hinweistext auf eine Zeile gekürzt.
- **Durchgehend „Sie“** in allen App-Texten (vorher an 8 Stellen „du“).
- Entwurf zeigt den Kunden im Titel („Entwurf · Name“).
- „Zahlung erfassen“ schlägt kein Datum vor dem Rechnungsdatum vor.
- Für Marketing-Bildschirmfotos: `LocalScreenshotMode` blendet lange Hinweise aus (nur im Test, nie in der App);
  `MarketingShotsTest.kt` erzeugt die Bilder (Brief vom 02.11.2026).

## Neu in 0.6.1 (31.10.2026) — Ergebnisse der ersten Beta-Sitzung

**Tastatur und Lesbarkeit**
- **Enter springt ins nächste Feld** (D30). Fast alle Felder sind einzeilig. Der Kundenname
  darf bis zu 3 Zeilen umbrechen (neue Zeile dort mit Umschalt + Enter). Notizen bleiben
  mehrzeilig (Enter = neue Zeile, Strg + Enter = weiter). Pfeil ↓ / ↑ gehen ein Feld vor / zurück.
- **Auswahllisten mit der Tastatur** (D31): Enter öffnet die Liste, ↑ ↓ wählen, Enter übernimmt
  und **bleibt im Feld**. Erst ↓ oder Tab geht weiter. Ein Buchstabe springt zum passenden Eintrag
  (z. B. Kundenliste), Esc schließt die Liste.
- **Sichtbarer Fokus** (D32): ein dicker oranger Rahmen zeigt, wo die Tastatur gerade steht.
- **Zahlenfelder markieren ihren Inhalt beim Hineingehen** (D33): „2“ tippen ersetzt die „1“.
- **Mehr Kontrast** (D34): Ausgewählte Optionen sind dunkelgrün gefüllt mit Häkchen.
  „Entwurf speichern (noch keine Nummer)“ ist ein umrandeter Knopf, „Rechnung abschließen“
  ein gefüllter. Spaltenüberschriften der Preismatrix dürfen bis zu 3 Zeilen haben (D25).
- **Zurück-Pfeil** auf „Produkte“ und „Vordrucke“, wenn sie aus Optionen → Basisdaten geöffnet
  werden (D26/D40).

**Richtig rechnen und prüfen**
- **Einheitliche Zahleneingabe** (D27): „1.250“ = 1.250,00 €, „1.234,50“ geht, „12.5“ = 12,50.
  Bei Punkten zeigt die App unter dem Feld, was sie verstanden hat („= 1.250,00 €“).
- **Zahlung erfassen** (D39): Der Dialog zeigt den offenen Betrag und schlägt ihn vor. Ein höherer
  Betrag muss bestätigt werden („Betrag höher als offener Betrag – trotzdem speichern?“).
- **Eingaben werden geprüft** (D20): PLZ je Land (DE 5 Ziffern, AT/CH 4 …), IBAN mit Prüfziffer,
  BIC, Steuernummer, USt-IdNr., Kundennummer. Fehler stehen rot unter dem Feld, dann wird nicht
  gespeichert. E-Mail und Telefon geben nur einen Hinweis. Das Land ist eine Auswahlliste.
- **§ 19 UStG** (D35): Im Kleinunternehmer-Modus steht an jeder Position
  „Steuer: steuerfrei – Kleinunternehmer (§ 19 UStG)“. Die Netto/Brutto-Auswahl entfällt dort,
  weil beides gleich ist.

**Kunden**
- **Kundennummer** (D15): Neue Kunden bekommen die nächste freie Nummer vorgeschlagen (ab 10001;
  10000 = „Barverkauf“). Sie ist Pflicht vor dem Abschließen einer Rechnung. Fehlt sie, fragt der
  Abschluss-Dialog direkt danach. Sie wird beim Abschließen auf die Rechnung kopiert und gedruckt.
  Die Suche findet auch Kundennummern.
- **Straße und Hausnummer getrennt** (D36), auch bei Lieferadresse und eigener Firma.
  Vorhandene Einträge werden beim Update automatisch geteilt („Hauptstraße 1a“ → „Hauptstraße“ / „1a“).
- **Telefon international** (D37): „0123 456789“ wird als „+49 123 456789“ gespeichert
  (Vorwahl nach Land). Man muss „+49“ nicht selbst tippen.

**Rechnung und PDF**
- **Mehr Abstand in der Positionstabelle** (D38): Eine Zeile wird so hoch wie ihr längster Eintrag,
  mit feinen Trennlinien.
- **Entwurf mit dem Kunden prüfen** (D28): Ein Entwurf trägt im PDF groß „ENTWURF“, den Titel
  „Rechnungsentwurf – keine gültige Rechnung“ und den Satz „Dies ist keine Rechnung …“; ohne
  Bankverbindung und Zahlungsaufforderung. Dateiname `Entwurf_<Kunde>_<Datum>.pdf`.
- **Klare Layout-Namen** (D16): „Komplette Rechnung auf weißem Papier“, „Papier-Vordruck ausfüllen
  (2026)“, „Papier-Vordruck ausfüllen (ab 2027, ohne Jahr)“, jeweils mit einer Zeile Erklärung.
  **PDF, Teilen und E-Mail zeigen immer die komplette Rechnung**, auch wenn ein Papier-Vordruck
  gewählt ist. Drucken nutzt weiter das gewählte Layout.
- **Abgeschlossene Rechnungen öffnen direkt in der Vorschau** (D11) mit Zahlungen, PDF und Teilen.
  Die gesperrten Details sind über ⋮ → „Rechnungsdetails ansehen“ erreichbar. Neuer Hinweistext
  in der Vorschau (D12).

**Vor dem Echtstart**
- **Storno** (D2): Vorschau → ⋮ → „Stornieren …“ erstellt eine **Stornorechnung** mit eigener
  Nummer aus derselben Reihe, negativen Mengen und dem Bezug „Storno zur Rechnung Nr. … vom …“.
  Die ursprüngliche Rechnung wird „Storniert“. Beide zählen nicht mehr zu den offenen Beträgen.
  Korrektur danach über „Als neue Rechnung duplizieren“. Im Steuerberater-Export stehen beide mit
  Status, die PDFs heißen `…_STORNIERT` / `…_STORNORECHNUNG`.
- **Übungsdaten löschen** (D3): Optionen → ganz unten. Löscht alle in der App geschriebenen
  Rechnungen samt Zahlungen und gespeicherten PDFs sowie Kunden, deren Name mit „TEST“ beginnt.
  Echte Kunden, importierte Altrechnungen, Preise, Layouts und Einstellungen bleiben. Vorher wird
  automatisch gesichert. Klappt die Sicherung nicht, wird nichts gelöscht. Danach beginnt die
  Nummerierung wieder bei 001.
- **Entwurf löschen fragt nach** (D4).
- **Nummernkreis je Gerät** (D13): Optionen → „Nummernkreis dieses Geräts“. Hauptgerät: leer
  (2027-001). Ein zweites Gerät bekommt „B“ (2027-B-001), ein drittes „C“. Jede Reihe zählt für
  sich, zwei Geräte vergeben also nie dieselbe Nummer.

**Technik:** Datenbank Version 10 (Migration 9 → 10, geprüft mit `MigrationTest`).
Neue Tests: `RulesTest` (Zahlen, Prüfregeln, Telefon, Adresse, Nummern),
`StornoInvoiceTest`, `NumberSeriesTest`, `CustomerNumberRequiredTest`, `PracticeDataTest`,
`PdfLayoutTest` (zeichnet Entwurf, Rechnung und Stornorechnung als Bild nach
`build/guide-shots/pdf/`).

## Neu in 0.6.0-beta.2 (29.10.2026) — Fehlerbehebungen vor dem Beta-Start

- **Entwurf ein zweites Mal speichern stürzte ab.** Wurde ein bereits gespeicherter
  Entwurf wieder geöffnet und erneut gespeichert oder abgeschlossen („Entwurf speichern“,
  „Rechnung abschließen“), schlug das Speichern fehl. Ursache: Room meldet bei einer
  Aktualisierung die Nummer −1 statt der Rechnungsnummer zurück. Behoben; ein automatischer
  Test prüft das jetzt (`DraftSaveTest`).
- **Rechnungsliste aktualisiert sich sofort.** Auf dem Tablet bleibt die Liste neben der
  Rechnung sichtbar. Bisher zeigte sie nach einer Zahlung oder einer geänderten Menge noch
  die alten Werte („Offen: …“, Betrag). Jetzt ändern sich Betrag und Zahlstatus sofort.
- **Drucken:** Solange kein Drucker eingerichtet ist, wird jede Rechnung über
  ⋮ → „Als PDF speichern“ (Ordner „Downloads“) gespeichert. Die Einrichtung eines
  Druckers ist für eine der nächsten Versionen geplant.
- **Bildschirmfotos für Kurzanleitung und Handbuch** entstehen automatisch
  (siehe „Tests und Bildschirmfotos“ unten).

## Tests und Bildschirmfotos

- `./gradlew testDebugUnitTest` führt alle automatischen Tests aus (Robolectric).
  Die Tests liegen ab 0.6.0-beta.2 im Projekt (`app/src/test`).
- `app/src/test/java/de/chc/rechnung/guide/`: Die Bildschirmfoto-Tests spielen die
  Testfälle T01–T06 und T18 (Storno) in der echten App durch (Tablet quer, 2000 × 1200 Pixel, nur
  ausgedachte Beispieldaten). Je Schritt entsteht ein Bild in `build/guide-shots/`;
  das Element, das man antippen soll, ist rot eingekreist und mit der Schrittnummer
  versehen. Diese Bilder gehören in `bilder/` neben `testfaelle.json` (PDF-Heft) und in die
  Testprotokoll-App.

## Neu in 0.6.0 — Tablet, Rechnungsnummer JJJJ-NNN, Tastatur, rechtliche Hinweise

### Rechnungsnummer im Format Jahr-Nummer (z. B. 2027-001)

- Die Nummer wird weiterhin **erst beim Abschließen** vergeben und **nie wiederverwendet**
  (auch stornierte Nummern bleiben belegt).
- Das Jahr in der Nummer ist das Jahr des Abschließens. Gleichzeitig wird das
  **Rechnungsdatum auf den Tag des Abschlusses** gesetzt — Nummer und Datum passen so immer
  zusammen. Ein Entwurf vom 30.12., der am 02.01. abgeschlossen wird, wird also 2027-001 vom
  02.01.2027; eine im Entwurf gewählte Fälligkeit behält ihren Abstand zum Rechnungsdatum.
- Die Zählung beginnt jedes Jahr am 1. Januar neu bei 001. Mindestens drei Ziffern, über 999
  geht es mit 1000 weiter. Listen und Exporte sortieren nach Zahlen, nicht nach Text.
- Die nächste Nummer ermittelt die App beim Abschließen aus der Datenbank (höchste Nummer des
  Jahres + 1). Der Zähler in den Optionen ist nur noch eine Untergrenze („Nächste laufende Nr.
  für 2027 (mindestens)“) — nötig nur, wenn im Jahr schon Rechnungen außerhalb der App
  geschrieben wurden. Nach dem Wiederherstellen einer älteren Sicherung geht der Zähler nie
  zurück.
- Vorhandene Nummern im Format „2026-0003“ werden beim Update übernommen; die Jahresreihe
  läuft darüber weiter (Datenbank-Version 9). Übungsdaten vor dem Echtstart löschen, damit
  2027 sauber mit 2027-001 beginnt.

### Papiervordruck ab 2027

Die bisherigen Formulare haben „2026“ bei Datum und Rechnungsnummer vorgedruckt — die App
druckt dort nur Tag/Monat und die laufende Nummer. **Ab 2027 bitte neue Formulare ohne
vorgedrucktes Jahr verwenden.** Dafür gibt es den neuen Vordruck **„Brennholz-Vordruck ohne
Jahr (ab 2027 – Positionen prüfen)“**: er druckt die volle Nummer (2027-001) und das volle Datum.
Die Positionen sind vom alten Formular übernommen und müssen auf dem neuen Formular einmal per
Testdruck kalibriert werden (Vordruck-Editor). Ist das Nummernfeld zu schmal für 8 Zeichen,
dort das Feld „Rechnungsnr. kurz (27-001)“ verwenden — PDF und Exporte enthalten immer die
volle Nummer. Der alte Vordruck bleibt für Rechnungen in 2026 erhalten.

### Tablet (z. B. PEAQ PET 11080, 10,95″) und Bluetooth-Tastatur

- Auf Tablets (kleinste Bildschirmbreite ab 600 dp) gibt es links eine Navigationsleiste und
  **zwei Spalten**: Liste links, geöffneter Eintrag rechts — bei Rechnungen (Editor, Vorschau,
  importierte Rechnungen), in der Kundendatenbank (Kunde, Rechnungshistorie) und bei Produkten
  (Preismatrix links, Position rechts). Der Vordruck-Editor zeigt im Querformat die
  Einstellungen links und das Kalibrierungsbild rechts. Das Handy-Layout bleibt unverändert.
- Die zweispaltige Ansicht bleibt in beiden Ausrichtungen bestehen; **beim Drehen und beim
  An-/Abkoppeln der Tastatur geht nichts verloren**, was gerade eingetippt wird (die App
  wird dabei nicht neu gestartet).
- Tastatur: **Enter** springt ins nächste Feld (in mehrzeiligen Feldern neue Zeile,
  **Strg + Enter** weiter), **Tab / Umschalt + Tab** vor/zurück. Kürzel: **Strg + S**
  speichern, **Strg + N** neu (Rechnung/Kunde/Produkt/Vordruck je nach Liste), **Strg + P**
  Vorschau bzw. Drucken, **Strg + F** Kundensuche, **Esc** zurück bzw. rechte Spalte
  schließen (beendet die App nie). Übersicht auch unter Optionen → Rechtliches & Über die App.
- Behoben: „Entwurf speichern“ bei einer neuen Rechnung zweimal gedrückt legte bisher einen
  zweiten Entwurf an.

### Rechtliche Hinweise (Entwurfstexte)

- **Beim ersten Start** drei Bestätigungen: Nutzung als Unternehmer (§ 14 BGB),
  Nutzungsbedingungen inkl. Haftungsbegrenzung, Eigenverantwortung (Rechnungsinhalt,
  Aufbewahrung, Datenschutz, Gerätesicherheit, Datensicherung). Datum und Textfassung werden
  lokal gespeichert (und mit gesichert). Bei geänderten Bedingungen wird erneut gefragt.
- **Optionen → Rechtliches & Über die App:** Nutzungsbedingungen, Datenschutzhinweis,
  Impressum/Anbieter, Open-Source-Lizenzen, Version, Supportzeitraum, Sicherheitskontakt,
  Datum der Zustimmung, Tastenkürzel.
- Kurze Hinweise dort, wo Verantwortung entsteht: Firmendaten, Abschließen einer Rechnung,
  Kunde anlegen / Kontaktimport, Datensicherung (mit Warnung bei unverschlüsselter Sicherung
  in einen Ordner/eine Datei), Steuerberater-Export, E-Rechnung.
- Alle Texte sind als **ENTWURF** markiert und liegen gesammelt in
  `ui/legal/LegalTexts.kt`. Nach der anwaltlichen Prüfung: Texte ersetzen, Anbieterdaten
  eintragen, `IS_DRAFT = false`, `VERSION` erhöhen.
- Unverändert: Die App hat **keine Internetberechtigung**; alle Daten bleiben auf dem Gerät.

## Die zwei Druck-Modi

- **"Auf Vordruck drucken" (Overlay)** — für dein vorhandenes, vorgedrucktes
  Papierformular. Es wird *ausschließlich* der variable Text gezeichnet
  (kein Rahmen, keine Linien), sodass das Blatt durch den Drucker läuft und
  exakt in die vorgedruckten Felder trifft. Dazu kalibrierst du einmalig pro
  Formular die Position jedes Feldes (siehe unten).
- **"Eigenes Layout" (Full Layout)** — die App gestaltet die komplette
  Rechnung selbst (Kopf, Tabelle, Summen, Fußzeile) für normales, leeres
  Papier. Keine Kalibrierung nötig.

Du kannst beide Vordruck-Typen parallel anlegen und pro Rechnung auswählen —
das deckt "jetzt auf die vorhandenen Formulare drucken, später eigenes Design"
genau ab.

## Steuerlogik

- In den **Einstellungen** gibt es einen Schalter **"Kleinunternehmer
  (§19 UStG)"**. Ist er aktiv, wird auf *jeder neuen* Rechnung keine
  Umsatzsteuer berechnet — unabhängig vom Steuersatz, der bei einer
  Position hinterlegt ist. Der gesetzlich vorgeschriebene Hinweistext
  ("Gemäß § 19 Abs. 1 UStG wird keine Umsatzsteuer berechnet.") wird
  automatisch mitgedruckt.
- Ist der Schalter aus, wird pro Position der gewählte Steuersatz (19 %,
  7 %, 0 % oder Reverse-Charge/§13b UStG für EU-B2B-Kunden mit USt-IdNr.)
  angewendet und aufgeschlüsselt ausgewiesen.
- Jeder Kunde hat einen **Steuerstatus** (Privat/Inland, Unternehmen/Inland,
  EU-Unternehmen mit Reverse-Charge, EU-Privat, Nicht-EU) — das ist aktuell
  informativ/für die USt-IdNr.-Erfassung gedacht; welcher Steuersatz
  tatsächlich gezogen wird, legst du weiterhin pro Position fest (siehe
  "Nächste Schritte" unten für eine mögliche Automatisierung).
- **Rechnungsnummern** werden fortlaufend vergeben (Format Jahr-Nummer,
  z. B. 2027-001, jedes Jahr neu ab 001 — siehe „Neu in 0.6.0“) und zwar *nur* beim
  endgültigen Abschließen einer Rechnung, nie beim Speichern eines Entwurfs.
  Einmal vergebene Nummern werden nie wiederverwendet — eine abgeschlossene
  Rechnung lässt sich nicht mehr bearbeiten oder löschen, nur stornieren.
  Das ist bewusst so gebaut, damit die Nummerierung lückenlos bleibt
  (unterstützt eine GoBD-gerechte Arbeitsweise; keine Zertifizierung).
- **Preis netto oder brutto eingeben:** Bei jeder Position (und beim
  Preislisten-Preis eines Produkts) lässt sich per Umschalter "Netto"/"Brutto"
  wählen, ob der eingetragene Preis netto ist (wie bisher) oder der Preis, den
  der Kunde tatsächlich zahlen soll (inkl. Steuer) — im zweiten Fall rechnet
  die App den Nettobetrag automatisch zurück und zeigt ihn zur Kontrolle an
  ("→ Netto: X"). Gespeichert wird immer der Nettobetrag; der Umschalter ist
  reine Eingabehilfe. Ändert sich danach der Steuersatz einer Position im
  Brutto-Modus, bleibt der Kundenpreis fest und nur die Netto/Steuer-Aufteilung
  passt sich an.
- **Rabatt auf die gesamte Rechnung:** Über der Positionsliste lässt sich ein
  Rabatt von 0–50 % (in 5-%-Schritten) für die ganze Rechnung wählen. Er wird
  auf die Netto-Summe jeder Steuersatz-Gruppe angewendet, bevor die Steuer
  berechnet wird — rechnerisch identisch damit, ihn erst auf den Bruttopreis
  anzuwenden, das Ergebnis ist also unabhängig davon, "ob mit oder ohne
  Steuer" gerechnet wird. Auf der Rechnung erscheint er als eigene Zeile
  ("Zwischensumme" → "Rabatt (X %): -Y €" → "Netto"). Das ist zusätzlich zur
  bestehenden Möglichkeit, den Preis einer einzelnen Position manuell zu
  überschreiben (für Einzelfall-Nachlässe) — beides kann gleichzeitig genutzt
  werden. Im Overlay-Modus (Druck auf vorgedrucktes Formular) wird die
  Rabattzeile nur gedruckt, wenn dafür ein Feld "Rabatt" auf dem jeweiligen
  Vordruck kalibriert wurde (Vordrucke → Vordruck öffnen → "+" → "Rabatt")
  — ohne pre-gedruckte Zeile dafür auf dem Papier gibt es sonst keine sinnvolle
  Stelle, sie zu platzieren; Netto- und Gesamtbetrag-Felder zeigen aber auch
  ohne diese Kalibrierung automatisch schon die rabattierten Werte.

## Frei konfigurierbare Merkmale (Kategorien) & Produkte als Preisliste

Ein **Produkt** (Menü "Produkte & Leistungen") ist gleichzeitig ein
Preislisten-Eintrag: Name, Einheit, Netto-Preis, Steuersatz — plus beliebig
viele **Merkmale** (z. B. bei einem Brennholz-Betrieb: Holzart, Trocknungsgrad,
Lieferart, Stücklänge). Diese Merkmal-**Kategorien** sind nicht fest
programmiert, sondern selbst in der App unter dem Regler-Symbol
("Merkmale/Kategorien verwalten", oben rechts auf der Produktliste) frei
anlegbar, umbenennbar und löschbar:

- Pro Kategorie legst du einen **Typ** fest: Auswahlliste (z. B. Holzart mit
  Optionen "Buche", "Eiche", …), Zahl mit optionaler Einheit (z. B. Stücklänge
  in cm) oder freier Text.
- Bei einer Auswahlliste-Kategorie pflegst du die möglichen Optionen direkt in
  der Kategorie-Karte (hinzufügen/löschen).
- Ist noch keine Kategorie angelegt, bietet die (leere) Kategorien-Übersicht
  einen Button "Beispielkategorien für Brennholz laden", der die vier oben
  genannten Kategorien inkl. sinnvoller Optionen als Startpunkt anlegt — rein
  als Beispiel, jederzeit änderbar oder löschbar.

**Auf einer Rechnung** wählst du bei einer Position entweder ein Produkt aus
dem Katalog ("Aus Katalog" — übernimmt Beschreibung, Preis, Steuersatz und
Merkmalswerte automatisch als Vorschlag) oder trägst alles frei ein. Der
übernommene **Preis bleibt danach pro Position frei überschreibbar** (z. B.
für einen Rabatt) — die Positions-Daten werden beim Hinzufügen einmalig vom
Produkt "kopiert" (Snapshot), spätere Änderungen am Produkt wirken sich also
nicht rückwirkend auf bereits erstellte Rechnungen aus.

Auf dem gedruckten/exportierten PDF erscheinen die gesetzten Merkmalswerte in
Klammern hinter der Positionsbeschreibung (z. B. "Brennholz (Buche,
ofenfertig, Lieferung, 33 cm)"). Es gibt aktuell **keine** separaten, frei
konfigurierbaren Spalten in der Positionstabelle für einzelne Merkmale — das
wäre ein möglicher, deutlich aufwändigerer nächster Ausbauschritt (siehe
"Bekannte Lücken" unten).

**Für den Brennholz-Fall konkret** (Stand der zuletzt geklärten Details) —
das ist eine Einrichtungs-Empfehlung, kein Zwang; alles davon legst du selbst
unter "Merkmale/Kategorien verwalten" an:

- **Holzart** — Auswahlliste (Buche, Eiche, Birke, …).
- **Stücklänge** — Zahl mit Einheit "cm", frei eingebbar (nicht auf feste
  Werte wie 25/30/33/50/90/100 beschränkt, auf ausdrücklichen Wunsch).
- **Zustand** — Auswahlliste ("ganzer Stamm" / "gespalten"). Falls der
  Trocknungsgrad (frisch/lagernd/ofenfertig) für die Preisgestaltung auch
  eine Rolle spielt, lohnt sich dafür eine eigene, zweite Kategorie — das ist
  in der Praxis oft der größere Preistreiber, und möglicherweise relevant für
  die Vorgaben zu zulässiger Restfeuchte beim Verbrennen in privaten
  Feuerstätten (1. BImSchV); ob daraus eine Pflicht zur Angabe auf der
  Rechnung selbst folgt, wurde hier nicht abschließend geklärt — im Zweifel
  kurz gegenprüfen.
- **Verpackung** — Auswahlliste ("gestapelt im Karton/Box" / "lose im
  Karton/Box" / "ohne Karton/Box, lose").
- **Abholung/Lieferung** — eigene, zweite Auswahlliste, unabhängig von der
  Verpackung (auf ausdrücklichen Wunsch, da beide Kombinationen in der Praxis
  vorkommen können).

Die Datenbank wurde für dieses Feature von Version 1 auf Version 2 angehoben
(`AppDatabase`, neue Tabellen `AttributeCategory`/`AttributeOption`), für den
Rabatt (siehe "Speichern, PDF-Export & E-Mail-Versand" unten) direkt danach
auf Version 3 (`invoices` bekommt die Spalte `discountPercent`), und für
Zahlungsverfolgung, den Steuerrelevanz-Schalter und die abweichende
Lieferadresse (alle drei weiter unten beschrieben) auf Version 4 (neue Tabelle
`payments`; neue Spalten `taxRelevant` auf `customers`/`invoices` sowie
`deliveryAddressEnabled`/`deliveryName`/`deliveryStreet`/`deliveryPostalCode`/
`deliveryCity` auf `invoices`). Alle drei Schritte laufen über **echte,
datenerhaltende Migrationen** (`Migrations.kt`, Schritt-für-Schritt-SQL statt
"Datenbank neu anlegen") — vorhandene Kunden, Produkte und Rechnungen bleiben
beim Update also erhalten. Diese Migrationen wurden von Hand geschrieben und sorgfältig gegen die
Entity-Definitionen geprüft, aber **nicht** an einer echten Android-/Room-
Installation ausgeführt (dazu fehlt in der Cloud-Umgebung, in der sie
entstanden sind, ein Android-SDK). Falls die App direkt nach diesem Update
beim ersten Start abstürzt (Fehlermeldung meist mit "Migration" oder "Room"
im Text): kurz die Fehlermeldung schicken, das lässt sich normalerweise
schnell beheben; im Notfall hilft auch einmalig App-Daten löschen
(Einstellungen → Apps → Rechnungen → Speicher → "Daten löschen") — das ist
nicht schlimmer als das, was vorher ohnehin bei jedem Schema-Update passiert
wäre.

## Speichern, PDF-Export & E-Mail-Versand

- **Rechnungen werden dauerhaft gespeichert** — jede Rechnung (auch als
  Entwurf) liegt in der lokalen Room/SQLite-Datenbank auf dem Gerät und
  bleibt beim Schließen und erneuten Öffnen der App erhalten. Das war schon
  vorher technisch so gebaut; in diesem Update wurden aber zwei konkrete
  Bugs behoben, die dem im Weg standen:
  - Ein bereits gespeicherter **Kunde** (oder ein bereits verwendeter
    **Vordruck**) ließ sich nicht mehr bearbeiten/speichern, sobald er auf
    mindestens einer Rechnung verwendet wurde — die App hätte dabei
    abgestürzt (Ursache: die Datenbankschicht hat ein "Ersetzen" statt eines
    echten "Aktualisieren" verwendet, was mit der Regel "eine Rechnung
    verweist immer gültig auf ihren Kunden/Vordruck" kollidiert ist). Das ist
    jetzt ein echtes Update ohne diese Kollision — Kunden-/Vordruck-Änderungen
    funktionieren jetzt auch nach dem ersten Einsatz.
  - Das Speichern eines Rechnungsentwurfs (Kopfdaten + Positionen) läuft jetzt
    in einer einzigen Datenbank-Transaktion, statt in mehreren Einzelschritten
    — falls die App mittendrin abstürzt oder beendet wird, bleibt entweder der
    alte oder der neue Stand vollständig erhalten, nie ein halb gespeicherter.
  - Der oben beschriebene Datenbank-Umstieg (Version 1 → 2 für das
    Merkmal-System) lief bisher destruktiv; das ist jetzt ebenfalls behoben
    (siehe Abschnitt oben) — Rechnungen gehen bei künftigen Updates dieser
    Art also nicht mehr automatisch verloren.
  - Ein Verlust von Rechnungen beim *normalen* Schließen/Wiederöffnen der App
    (ohne App-Update) war und ist mit dem bisherigen Code eigentlich nicht
    möglich — falls das trotzdem beobachtet wurde, wäre das ein neuer,
    bisher nicht bekannter Fehler; bitte melden, unter welchen genauen
    Umständen es passiert ist (z. B. direkt nach einem "Run" aus Android
    Studio, nach einer Neuinstallation, oder wirklich nur durch Schließen der
    App per Zurück-Taste/Home-Button).

- **Als PDF speichern:** In der Rechnungs-Vorschau legt das Datenträger-Symbol
  die Rechnung als PDF-Datei direkt im öffentlichen **Downloads-Ordner** des
  Geräts ab (sichtbar in jeder Dateien-App, bleibt auch bei einer
  Deinstallation der App erhalten) — unabhängig vom "Drucken"/"Teilen", die
  weiterhin wie bisher funktionieren (Druckdialog bzw. temporäre
  Teilen-Kopie).
- **Per E-Mail senden:** Das neue Brief-Symbol öffnet einen Dialog zur
  Bestätigung/Anpassung von Empfänger(n) — vorbelegt mit der beim Kunden
  hinterlegten E-Mail-Adresse (falls vorhanden), mehrere Adressen durch Komma
  getrennt möglich (z. B. Kunde + eigener Buchhalter) —, Betreff und
  Nachrichtentext. Danach öffnet sich die auf dem Gerät installierte
  E-Mail-App (Gmail o. Ä.) mit allem vorausgefüllt und der Rechnung als
  PDF-Anhang, zum Absenden reicht ein Tipp dort. Es gibt bewusst **keinen**
  direkten, unsichtbaren Versand ohne E-Mail-App (das würde hinterlegte
  Mail-Zugangsdaten und eine Internet-Berechtigung erfordern, die diese
  rein lokale App nicht hat).

## Kundendatenbank & Rechnungsadressen

**Neu in dieser Runde:** Der Tab "Kunden" heißt jetzt "Kundendatenbank" und
hat eine Suche (Name, Ort, PLZ, Straße, E-Mail, Telefon), eine Kopfzeile mit
der Summe aller offenen/überfälligen Beträge und pro Kunde einen roten/grauen
Hinweis "Überfällig/Offen: …". Löschen fragt jetzt vorher nach.

**Rechnungshistorie pro Kunde** (Symbol rechts in der Liste oder Button
"Rechnungshistorie anzeigen" im Kunden): oben die Summen — abgerechnet,
bezahlt, offen, davon überfällig — darunter jede Rechnung mit Betrag,
Zahlungsziel, Fälligkeitsdatum, Status (bezahlt/offen/überfällig), bisher
bezahltem Betrag und allen Zahlungseingängen inkl. Notiz. Antippen öffnet die
Rechnung in der vollen Detailansicht (dort auch Zahlungen erfassen). Nur
abgeschlossene Rechnungen zählen in die Summen; Entwürfe und stornierte
Rechnungen werden gelistet, aber nicht mitgerechnet. Eine eigene "Zahlungsart"
(bar/Überweisung) gibt es noch nicht — bis dahin die Notiz einer Zahlung dafür
nutzen.

Grundfunktionen (schon vorher vorhanden):

Eine Kundendatenbank ist bereits eingebaut (Menü "Kunden"): Name, Adresse
(Straße/PLZ/Ort/Land), E-Mail, Telefon, USt-IdNr., Steuerstatus und die
"Steuerlich relevant"-Einstellung (siehe unten) pro Kunde, beliebig
anlegbar/bearbeitbar/löschbar (löschen ist blockiert, solange der Kunde noch
auf mind. einer Rechnung verwendet wird — bearbeiten funktioniert jetzt aber
immer, siehe Bugfix oben). Eine Rechnung verweist auf genau einen Kunden aus
dieser Datenbank; die Rechnungsadresse ändert sich also automatisch mit, wenn
die Kundenadresse dort korrigiert wird.

**Abweichende Lieferadresse pro Rechnung:** Im Rechnungs-Editor gibt es jetzt
den Schalter "Abweichende Lieferadresse" (Standard: aus — dann wird wie
bisher an die Kundenadresse geliefert). Aktiviert, erscheinen vier zusätzliche
Felder (Name/Straße/PLZ/Ort) nur für diese eine Rechnung, ohne den
Kundendatensatz selbst zu verändern. Ist eine Lieferadresse hinterlegt, wird
sie sowohl in der Vorschau als auch auf der gedruckten Rechnung angezeigt
(im Full-Layout-Modus automatisch unterhalb der Kundenadresse; im
Overlay-Modus optional, sobald das neue Feld "Lieferadresse" im
Vordruck-Editor auf eine Position auf dem Papier kalibriert wurde — wie beim
Rabatt-Feld ist das rein optional und wird einfach übersprungen, wenn nicht
kalibriert).

## Zahlungsverfolgung, Steuerrelevanz & Rechnung duplizieren

**Zahlungen erfassen:** In der Rechnungsvorschau gibt es jetzt eine
"Zahlungen"-Karte. Über "+ Zahlung erfassen" lässt sich ein einzelner
erhaltener Betrag samt Datum und optionaler Notiz (z. B. "1. Rate", "bar")
eintragen. Das ist bewusst ein einfaches, fortlaufendes Zahlungsprotokoll statt
eines vorab festgelegten Ratenplans — das deckt sowohl eine einmalige Zahlung
als auch monatliche/wöchentliche Raten ab (jede Rate wird einfach erfasst,
sobald sie tatsächlich eingegangen ist), ohne dass vorher ein Plan im Detail
feststehen muss. Bezahlter Betrag, offener Betrag und "überfällig" (Fälligkeit
= Rechnungsdatum + Zahlungsziel) werden daraus immer frisch berechnet, nie
separat gespeichert. Die Rechnungsliste (Menü "Rechnungen") zeigt zu jeder
abgeschlossenen Rechnung direkt "Bezahlt" / "Offen: X €" / "Überfällig: X €" —
das ist die im letzten Gespräch gewünschte Übersicht (Datum, Betrag,
bezahlt/offen, mit Link zur jeweiligen Rechnung); es wurde bewusst kein
zusätzlicher, separater Menüpunkt dafür angelegt, um die Navigation nicht
weiter zu überladen — falls eine eigene, von der normalen Rechnungsliste
getrennte Übersicht gewünscht ist, lässt sich das leicht nachrüsten.

**Steuerlich relevant:** Sowohl auf Kundenebene ("Kunden" → Kunde bearbeiten)
als auch pro Rechnung gibt es jetzt den Schalter "Steuerlich relevant"
(Standard: an). Eine neue Rechnung übernimmt die Einstellung des gewählten
Kunden, lässt sich aber pro Rechnung übersteuern. Nicht steuerlich relevante
Rechnungen werden in der Rechnungsliste und in der Vorschau deutlich markiert.
**Wichtig:** Das ist bewusst nur eine Markierung/ein Filter-Flag — es
beeinflusst keine Berechnung (Kleinunternehmerregelung/USt. laufen unverändert
weiter) und es gibt aktuell keine eigene Auswertung/keinen Export, der danach
filtert. Das ist außerdem eine stärkere Aussage als die
Kleinunternehmerregelung (§19 UStG) und sollte vor der ersten echten Nutzung
mit dem Steuerberater abgestimmt werden.

**Rechnung duplizieren:** Das neue Kopier-Symbol in der Rechnungsvorschau legt
sofort einen neuen, frei bearbeitbaren Entwurf an — Kunde, Vordruck, alle
Positionen, Rabatt, Steuerrelevanz und ggf. abweichende Lieferadresse werden
übernommen, nur das Rechnungs- und Leistungsdatum werden auf heute gesetzt
(und sind wie bei jedem Entwurf direkt im Editor änderbar). Es gibt bewusst
keinen separaten Bestätigungsdialog davor — man landet direkt im normalen,
vertrauten Editor.

## Datensicherung & Wiederherstellen (seit 0.5.0)

Optionen → **Datensicherung**.

**Was gesichert wird:** alles — Kunden, Rechnungen mit Positionen und
Zahlungen, Preise/Merkmale, Vordrucke, alle Einstellungen und die Scans alter
Rechnungen bzw. Vordruck-Fotos. Technisch ist eine Sicherung eine ZIP-Datei mit
der Datenbankdatei, den Einstellungen, den Dateien und einer lesbaren Kopie
(`daten_lesbar.json`). Mit Passwort: verschlüsselt (AES-256-GCM, Endung `.rabk`).

**Automatisch:** einmal täglich im Hintergrund (Android WorkManager), aber nur
wenn sich seit der letzten Sicherung etwas geändert hat, spätestens alle
30 Tage. Jede Sicherung landet
1. als Kopie auf dem Gerät (die neuesten 5, dazu die neueste von jedem
   der letzten 5 Tage mit Sicherung) — hilft bei Fehlbedienung, nicht bei
   Verlust des Handys, und
2. im gewählten **Backup-Ziel**:
   - **Ordner** (Handyspeicher, SD-Karte, OneDrive, Nextcloud …): mindestens
     die letzten 10 Sicherungen bleiben dort.
   - **Einzelne Datei**: wird bei jeder Sicherung überschrieben. Das ist der
     Weg für **Google Drive**, das in der Ordnerauswahl von Android oft nicht
     erscheint; Drive bewahrt ältere Versionen der Datei selbst auf.
   - Dropbox bietet in Android meist keine Ordnerauswahl an.
   Die App speichert kein Cloud-Konto und kein Passwort eines Anbieters — die
   Verbindung läuft über die jeweilige App auf dem Handy (Storage Access
   Framework).
Schlägt das Schreiben ins Ziel fehl (oder ist die geplante Sicherung
ausgefallen), erscheint ein roter Hinweis oben in der Rechnungsliste.

**Passwort (optional):** empfohlen, sobald die Sicherung in einer Cloud liegt.
Ohne Passwort kann niemand eine verschlüsselte Sicherung öffnen — auch der
Nutzer nicht. Das Passwort liegt nur im privaten Speicher der App und wird nie
mitgesichert.

**Manuell:** „Jetzt sichern“ und „Backup per E-Mail / Teilen …“
(Android-Teilen-Menü).

**Wiederherstellen:** „Backup-Datei auswählen …“ (aus Downloads, Drive,
E-Mail-Anhang …) oder eine Sicherung aus der Liste auf dem Gerät. Vor dem
Ersetzen zeigt die App Datum, Anzahl Kunden/Rechnungen und letzte
Rechnungsnummer von Backup und Gerät und warnt, wenn das Gerät mehr
abgeschlossene Rechnungen hat. Dann:
- automatische **Sicherheitskopie** des aktuellen Stands (erscheint in der
  Liste, die letzten 3 bleiben),
- **alle Daten werden ersetzt** (kein Zusammenführen — das könnte doppelte
  Rechnungsnummern erzeugen),
- der **Rechnungszähler geht nie zurück**: bereits vergebene Nummern werden
  nicht erneut vergeben,
- die App startet neu.
Backups älterer App-Versionen werden beim Öffnen automatisch auf die aktuelle
Datenbankversion migriert; Backups einer *neueren* App-Version werden
abgelehnt (erst App aktualisieren).

**Alte JSON-Sicherungen (bis 0.4.0)** aus „Download/RechnungsApp_Backups“ sind
eine lesbare Kopie, können aber nicht automatisch wiederhergestellt werden.
Seit 0.5.0 wird beim Abschließen einer Rechnung keine JSON-Datei mehr in
Downloads geschrieben (ersetzt durch die tägliche Sicherung).

**Android-Systemsicherung:** nur noch die direkte Übertragung beim Einrichten
eines neuen Handys (Kabel/WLAN, "Daten vom alten Gerät übernehmen") ist
eingeschaltet — **keine** Sicherung ins Google-Konto/die Cloud mehr (Stand
21.11.2026, vorher wurde das versehentlich zusätzlich erlaubt, was der eigenen
Aussage "alle Daten bleiben auf dem Gerät" widersprach). Auch bei der
Geräteübertragung nicht enthalten: die lokalen Sicherungskopien und die
Backup-Einstellungen (Ordnerberechtigung ist gerätegebunden, Passwort soll
nicht mitreisen).

## Kontakte exportieren / importieren (seit 0.5.0)

Kundendatenbank → Symbol oben rechts, oder Optionen → „Kontakte exportieren /
importieren“. Übertragen werden **nur Kontaktdaten** (Name, Adresse, Telefon,
E-Mail) — keine Rechnungen, Beträge, Steuerstatus oder Notizen.
- **Export** als vCard (.vcf, Version 3.0): „Als Datei speichern“ oder
  „Teilen / E-Mail“. Lässt sich in Google Kontakte, Outlook und Apple
  Kontakte importieren. Firmennamen (GmbH, KG, Hof …) werden als Firma
  exportiert, sonst Vor-/Nachname getrennt.
- **Import** einer .vcf-Datei (Google/Outlook/iPhone; auch Android-Exporte mit
  Umlauten im Format 2.1): Vorschau-Liste mit Häkchen. Wer schon in der
  Kundendatenbank steht (gleicher Name, E-Mail oder Telefonnummer), ist
  markiert und nicht angehakt.
- **Einzelner Kontakt vom Handy:** beim Anlegen/Bearbeiten eines Kunden (und
  im Schnell-Dialog „+ Neuer Kunde“) „Aus Telefonkontakten übernehmen“. Ab
  Android 17 wählen Sie den Kontakt direkt in Android aus, ohne Berechtigung.
  Bis Android 16 wird die Kontakte-Berechtigung erst dabei abgefragt; ohne sie
  wird nur der Name übernommen. Es wird nur der gewählte Kontakt gelesen, nichts im Hintergrund.

## Export für den Steuerberater (seit 0.5.0)

Optionen → „Export für Steuerberater“. Zeitraum wählen (letzter Monat, letztes
Quartal, dieses/letztes Jahr oder frei), dann „Als Datei speichern“ oder „Per
E-Mail senden“. Ergebnis ist eine ZIP-Datei mit:
- `Rechnungen.csv` — Rechnungsausgangsliste: Nummer, Datum, Kunde, Anschrift,
  Steuerrelevant, Kleinunternehmer, Zahlungsart, Raten, Netto/USt je Steuersatz
  (19 %, 7 %, 0 %, §13b), Umsatz §19, Rabatt, Netto/USt/Brutto gesamt, bezahlt
  bis Periodenende, offen, letzte Zahlung,
- `Positionen.csv` — alle Positionen,
- `Zahlungen.csv` — alle Zahlungseingänge im Zeitraum (auch zu älteren Rechnungen),
- `Zusammenfassung.csv` — Summen je Steuersatz, §19-Umsatz, Zahlungseingänge,
- `Liesmich.txt` — Erklärung,
- `PDF/` — jede Rechnung als PDF (Stornos mit Zusatz „_STORNIERT“),
  `PDF/Importiert/` — Scans nachträglich erfasster Altrechnungen.

Enthalten sind abgeschlossene und stornierte Rechnungen mit Rechnungsdatum im
Zeitraum (Stornos gelistet, aber nicht summiert), nie Entwürfe. CSV:
Semikolon, UTF-8 mit BOM, Dezimalkomma — öffnet direkt in Excel/LibreOffice.
Standardmäßig sind **alle** Rechnungen enthalten (Spalte „Steuerrelevant“);
der Schalter „Nur steuerrelevante Rechnungen“ lässt markierte weg — nur nach
Absprache mit dem Steuerberater. **DATEV-Format (ab 0.9.6, Vorschau):** sind unter
„DATEV-Einstellungen“ Berater- und Mandantennummer eingetragen, liegt zusätzlich
`DATEV/` bei: `EXTF_Buchungsstapel_Rechnungen_JJJJ-MM.csv` (je Monat, brutto je
Steuersatz, Debitor an Erlöskonto, Storno als Haben-Buchung), auf Wunsch
`EXTF_Buchungsstapel_Zahlungen_JJJJ-MM.csv` und `EXTF_Debitoren_Kreditoren.csv`
(Kundennummer = Debitorenkonto, z. B. 10001). Zeichensatz Windows-1252, nicht
festgeschrieben. Importierte Altrechnungen sind nicht enthalten (nur Bruttobetrag).

## App-Symbol (seit 0.5.0)

Adaptives Symbol: grüner €-Schriftzug auf grauem Grund (Vektor, bleibt auf
jeder Launcher-Form scharf), dazu ein einfarbiges Symbol für die
„Designfarben“-Icons ab Android 13.

## Projektstruktur

**Seit Dezember 2026 entstehen aus diesem Repository vier Apps** (Einzelheiten: `docs/rebuild-specification.md`, Abschnitt 12):

| Modul | App | Inhalt |
|---|---|---|
| `app` | Kontor | Rechnungen, Angebote, Aufträge, Kunden, Artikel, Zahlungen, Datensicherung |
| `belege` | Belege & Ausgaben | Belege mit Foto/PDF, Kontoauszüge, Zahlungseingänge |
| `zeiten` | Zeiten & Projekte | Projekte und Arbeitszeiten; Kunden, Angebote und Rechnungen kommen aus Kontor |
| `scanner` | Scanner | Mehrseitige Scans, Texterkennung auf dem Gerät, durchsuchbares PDF |
| `verbund` | (Bibliothek) | Absprache zwischen den Apps – nur Apps mit derselben Signatur dürfen Daten austauschen |
| `ui-kit` | (Bibliothek) | Gemeinsames Aussehen: Stile, Farben, Schriften, Bedienelemente |

Alle Apps arbeiten ohne Internet; die Daten bleiben auf dem Gerät.

Aufbau von Kontor (`app`):

```
app/src/main/java/de/chc/rechnung/
├── data/          Room-Entities, DAOs, Datenbank, BusinessSettings (DataStore),
│                  AttributeModels (Kategorien/Optionen/Werte, siehe oben)
├── domain/        TaxCalculator (Netto/USt./Brutto-Logik), InvoiceRepository,
│                  AttributeFormatter (Merkmalswerte → Anzeige-/Drucktext), SeedData,
│                  CatalogCategories (+ PriceMatrixGenerator), CustomerBilling,
│                  BlankAreaDetector, PaymentEvaluator, BackupManager
├── print/         PDF-Rendering (Overlay- & Full-Layout-Modus), Android-Druck,
│                  VordruckBackgroundImport (Kamera/Bild/PDF → Hintergrundbild)
├── ui/
│   ├── screens/   Ein Compose-Screen pro Bildschirm (inkl. CategoriesScreen)
│   ├── components/  Wiederverwendbare Composables (u. a. AttributeValuesEditor)
│   ├── navigation/  Routen
│   └── theme/     Farben/Theme
├── MainActivity.kt
└── RechnungApp.kt   Einfache Dependency-"Injection" (kein Hilt/Dagger)
```

Keine Cloud, kein Server, kein Account — alles liegt lokal in einer SQLite-
Datenbank (Room) auf dem Gerät. Einstellungen liegen in einem separaten
DataStore (Key/Value).

## Einrichtung in Android Studio

1. Dieses Verzeichnis (`rechnungs-app/`) mit Android Studio öffnen ("Open" →
   Ordner auswählen).
2. Gradle-Sync abwarten (lädt Abhängigkeiten herunter — Internetverbindung
   nötig). Falls Android Studio ein Upgrade für Android Gradle Plugin/Kotlin/
   KSP vorschlägt: ruhig annehmen, das sind zum Zeitpunkt der Erstellung
   aktuelle, zueinander passende Versionen, aber es kommen laufend neue
   Patch-Releases heraus.
3. Auf deinem Samsung Galaxy Z Flip 6 (oder einem Emulator) "Run" drücken.
   USB-Debugging muss auf dem Handy aktiviert sein (Einstellungen →
   Über das Telefon → 7× auf Build-Nummer tippen → Entwickleroptionen →
   USB-Debugging).
4. **Wichtig, bevor die App nutzbar ist:** Unter "Einstellungen" in der App
   einmalig Firmenname/Adresse, Steuernummer, Bankverbindung und den
   Kleinunternehmer-Schalter setzen. Danach unter "Vordrucke" mindestens
   einen Vordruck anlegen (Overlay oder eigenes Layout) und als Standard
   markieren.

Diese Version wurde sorgfältig manuell durchgesehen, aber **nicht** in einem
echten Android-Studio/Gradle-Lauf kompiliert (die Cloud-Umgebung, in der das
hier entstanden ist, hat kein Android SDK). Es ist also möglich, dass beim
ersten Sync/Build noch eine Kleinigkeit auffällt — typischerweise eine
fehlende Import-Zeile oder eine leicht abweichende Bibliotheksversion, beides
zeigt Android Studio direkt mit Zeilennummer an und lässt sich in aller Regel
in ein, zwei Minuten fixen. Meld dich einfach mit der Fehlermeldung, dann
schauen wir sie uns zusammen an.

## Kalibrierung eines Vordrucks (Overlay-Modus)

1. "Vordrucke" → "+" → Namen vergeben, Modus "Auf Vordruck drucken" lassen.
2. Feld antippen und auf der Seitenvorschau an die richtige Stelle ziehen
   (grobe Positionierung per Finger).
3. Feld antippen öffnet unten die Feinjustierung (X/Y in mm, Schriftgröße,
   fett, Ausrichtung).
4. Oben rechts auf das Druck-Symbol tippen → Testdruck mit Beispieldaten auf
   ein **leeres** Blatt drucken, dieses Blatt auf dein echtes vorgedrucktes
   Formular legen (gegen das Licht halten oder mit Fenster/Leuchttisch),
   prüfen ob Text und vorgedruckte Linien übereinstimmen, ggf. nachjustieren
   und wiederholen.
5. Wenn alles passt: "Speichern".

## Basisdaten ändern (Einstellungen → "Basisdaten ändern")

Ein Bereich für die Stammdaten, auf denen der Rest der App aufbaut. Bewusst
über die Einstellungen erreichbar statt als sechster Tab unten.

**Vordrucke — Foto/PDF-Import:** Im Vordruck-Editor (Modus "Auf Vordruck
drucken") gibt es den Abschnitt "Vordruck-Foto (optional)":

- "Foto aufnehmen" öffnet die auf dem Gerät installierte Kamera-App; die
  Rechnungs-App selbst braucht dafür keine Kamera-Berechtigung.
- "Datei importieren" nimmt ein Bild (JPG/PNG) oder eine PDF (nur Seite 1).
- Das Bild erscheint blass hinter der Kalibrierungsfläche, damit die Felder
  direkt auf das echte Formular gezogen werden können. Es wird **nie
  mitgedruckt** und liegt nur im privaten App-Speicher.
- Ein neuer Vordruck muss einmal gespeichert sein, bevor ein Foto hinzugefügt
  werden kann.
- Fürs beste Ergebnis: Formular flach, gerade von oben und vollformatig
  fotografieren (Ränder abschneiden). Das Bild wird auf das eingestellte
  Seitenformat gestreckt; ein schräges Foto passt nur ungefähr. Endkontrolle
  immer per Testdruck.

**Automatische Vorschläge für freie Flächen:** Nach dem Import sucht die App
helle, leer wirkende Rechtecke im Foto und markiert sie orange mit "?".
Antippen → Feld auswählen → das Feld springt an diese Stelle. Ehrlich
eingeordnet: das ist eine reine Helligkeits-Heuristik (rasterbasiert, ohne
Bilderkennungs-Bibliothek), **keine Formularerkennung**. Sie weiß nicht,
welches Feld wohin gehört, findet auch leere Ränder, und bei Schatten,
Linienrastern oder farbigem Papier eher unbrauchbare Vorschläge. Gedacht als
Abkürzung, nicht als Ersatz fürs Feinjustieren.

**Holzarten, Qualitäten, Lieferarten:** Drei einfache Listen (hinzufügen,
umbenennen, löschen). Technisch sind es normale Merkmal-Kategorien — sie
erscheinen also auch unter Produkte → Merkmale und umgekehrt. Wurden die
Brennholz-Beispielkategorien geladen, werden die vorhandenen "Holzart",
"Trocknungsgrad" (= Qualität) und "Lieferart" weiterverwendet, statt doppelte
Listen anzulegen.

**Preismatrix → Produkte (seit Version 0.2.0 automatisch):** Jede Kombination
Holzart × Qualität × Lieferart erscheint von selbst als Eintrag unter
"Produkte" — dort als Preistabelle (eine Karte je Holzart, Zeilen = Qualität,
Spalten = Lieferart). Einfach den Preis ins Feld tippen, er wird sofort
gespeichert; wahlweise als Brutto-Endpreis oder netto (bei Kleinunternehmer
ohne Umsatzsteuer). Leere Felder sind rot markiert. Neue Einträge in den
Listen erzeugen sofort die fehlenden Kombinationen, Umbenennen benennt die
passenden Einträge mit um (Preise bleiben), Löschen entfernt sie. Bereits
geschriebene Rechnungen bleiben unverändert, weil jede Rechnungsposition
Beschreibung und Preis selbst speichert. Standard für neue Einträge: Einheit
"Ster", 7 % ermäßigter Steuersatz (Brennholz, Anlage 2 Nr. 48 UStG — bitte mit
dem Steuerberater bestätigen). Einheit und Steuersatz lassen sich je Eintrag
über "Matrix-Einträge einzeln bearbeiten" ändern. Alles außerhalb der Matrix
(Anfahrt, Anzündholz, Sägen vor Ort …) steht darunter als "Weitere
Positionen" und wird mit + angelegt.

## Neuer Kunde direkt aus der Rechnung (seit 0.2.0)

Im Rechnungs-Editor steht im Kunden-Auswahlfeld ganz oben "+ Neuer Kunde".
Es öffnet ein kurzes Formular (Name, Adresse, E-Mail, Telefon, Steuerstatus);
nach "Anlegen" ist der neue Kunde in der Rechnung bereits ausgewählt, nichts
Eingetipptes geht verloren. Weitere Angaben später in der Kundendatenbank.

## Vordrucke nach dem Papierformular (seit 0.4.0)

Beim ersten Start von Version 0.4.0 legt die App zwei Vordrucke an, die dem
bisherigen Papier-Rechnungsformular nachempfunden sind:

1. **"Brennholz-Rechnung (Normalpapier)"** — neuer Modus "Formular-Layout":
   die komplette Rechnung auf normalem Papier im Stil des Formulars
   (Briefkopf links, Kontakt rechts, "Kunde:", "Rechnung" mit Nummer und
   Datum, Einleitungssatz, Tabelle Menge/Sorte/Einzelpreis/Gesamtpreis mit nur
   den tatsächlich verkauften Positionen, Gesamtsumme/Rechnungsbetrag,
   Steuer- und Zahlungshinweise, Schlusstext, Bankverbindung, Zeile
   "Betrag erhalten. / Lieferung erhalten."). **Standard für neue Rechnungen.**
2. **"Brennholz-Vordruck (Überdruck auf Papierformular)"** — füllt nur die
   Lücken des gedruckten Formulars: Kundenzeilen, Datum (nur Tag.Monat, das
   Jahr steht schon auf dem Papier), laufende Rechnungsnummer (das "2026"
   steht schon da), Mengen und Beträge in den vorgedruckten Zeilen
   Nadelholz / Buchenholz / Mischholz / Sonstiges / Lieferung (Zuordnung per
   Stichwort, gleiche Zeile wird addiert; Beträge ohne "€", weil "Euro"
   vorgedruckt ist), Gesamtsumme und Rechnungsbetrag. **Die Positionen sind
   aus einem Foto geschätzt — vor dem ersten echten Einsatz unbedingt einen
   Testdruck auf das echte Formular machen und im Vordruck-Editor
   nachjustieren.**

Name, Adresse, E-Mail, Telefon (mit frei wählbarer Bezeichnung, z. B.
"Tel./WhatsApp"), Zusatzzeile (z. B. Öffnungszeiten), Bank, Kontoinhaber
und die Texte (Einleitung, Schlusstext, Zeile unten rechts) kommen aus
"Optionen" — die Vordrucke selbst enthalten keine Firmendaten.

Rechtliche Korrekturen gegenüber dem Papierformular (keine Rechtsberatung):
der Kleinunternehmer-Hinweis lautet korrekt "Gemäß § 19 Abs. 1 UStG wird
keine Umsatzsteuer berechnet."; die Nummer auf dem Formular ist als
"Ust-Id-NR." beschriftet, hat aber das Format einer Steuernummer
(USt-IdNrn. beginnen mit "DE" und 9 Ziffern) — bitte in "Optionen" ins
richtige Feld eintragen, die App beschriftet sie dann passend.

Offen (bewusst noch nicht umgesetzt): Kundennummern ("Kundennr: 100…") und
das endgültige Format der Rechnungsnummer.

## Zahlung: erste Fälligkeit, Zahlungsart, Ratenzahlung (seit 0.3.0)

Im Rechnungs-Editor gibt es statt "Zahlungsziel (Tage)" den Abschnitt
"Zahlung":

- **Erste Fälligkeit:** das Datum der Zahlung bzw. der ersten Rate.
  Vorbelegt mit Rechnungsdatum + Standard-Zahlungsziel aus "Optionen" und
  wandert mit dem Rechnungsdatum mit, bis es von Hand geändert wird.
- **Anzahl Raten:** 1 = einmalige Zahlung, bis 24 Raten. Bei mehr als einer
  Rate: Abstand wöchentlich, 14-tägig oder monatlich. Die Raten sind gleich
  groß, übrige Cent kommen auf die letzte Rate (1.000 € in 3 Raten =
  333,33 / 333,33 / 333,34 €). Die Liste mit Betrag und Datum je Rate wird
  direkt im Editor angezeigt.
- **Zahlungsart:** Überweisung, Bar oder Sonstiges — gilt für die ganze
  Rechnung.
- **Auf der Rechnung:** "Zahlbar bis zum … ohne Abzug. Zahlungsart: …" bzw.
  "Zahlbar in 3 monatlichen Raten. Zahlungsart: …" plus jede Rate mit Betrag
  und Fälligkeitsdatum (ab 7 Raten platzsparend in zwei, ab 13 in drei
  Spalten). Im Vordruck-Modus erscheint derselbe Text am Feld
  "Zahlungsbedingungen", sofern kalibriert.
- **Überfällig:** Eine Rechnung gilt erst als überfällig, wenn weniger
  bezahlt wurde als die bereits fälligen Raten. Eingehende Zahlungen werden
  der ältesten Rate zugerechnet; die Rechnungs-Vorschau zeigt jede Rate als
  bezahlt / offen / überfällig.
- Bestehende Rechnungen gelten als einmalige Überweisung mit ihrem bisherigen
  Zahlungsziel; nichts ändert sich an ihnen.

## Alte Rechnungen importieren (seit 0.2.0)

Für Rechnungen, die vor der App geschrieben wurden: "Alte importieren" oben in
der Rechnungsliste, oder "Alte erfassen" in der Rechnungshistorie eines Kunden
(Kunde ist dann schon gewählt).

- Original fotografieren oder als PDF/Bild wählen (optional) und die
  wichtigsten Angaben eintragen: Kunde (auch hier "+ Neuer Kunde"),
  Originalnummer, Datum, Zahlungsziel, Bruttobetrag, Bezahlstatus (offen /
  bezahlt / teilweise bezahlt mit Betrag und Datum).
- Die Rechnung erscheint in der Rechnungsliste ("Importiert"), in der
  Rechnungshistorie und in allen offenen/überfälligen Summen. Weitere
  Zahlungen lassen sich wie gewohnt erfassen.
- Die Originalnummer wird als "Alt …" gespeichert und zählt **nicht** zur
  lückenlosen Nummernfolge der App.
- Bewusst ohne automatische Texterkennung: die Angaben werden eingetippt, der
  Scan bleibt als Nachweis angehängt (ansehen und in voller Größe öffnen).
  Alles bleibt auf dem Gerät. Der Scan ist nicht im JSON-Backup enthalten.
- Eine importierte Rechnung kann wieder gelöscht werden (Papierkorb oben),
  eine in der App geschriebene nicht.
- Wichtig: Ein Scan in der App ersetzt nicht die Aufbewahrung der
  Papier-Originale.

## Google Play Store — lohnt sich das?

Kurz zusammengefasst: Für eine App, die nur du bzw. dein Freund fürs eigene
Brennholzgeschäft nutzt, spricht wenig dafür, sie über den offiziellen Play
Store zu vertreiben:

- Der Play Store verlangt eine einmalige Entwickler-Registrierungsgebühr
  (aktuell 25 USD) und für neue/persönliche Entwicklerkonten zusätzlich eine
  verpflichtende **geschlossene Testphase** (mind. 12 Tester, mind. 14 Tage),
  bevor überhaupt eine Produktivveröffentlichung möglich ist.
- Sobald eine App personenbezogene Daten verarbeitet — Kundenname/-adresse
  zählt bereits dazu, auch wenn nur lokal gespeichert und nie übertragen — ist
  eine öffentlich verlinkte Datenschutzerklärung sowie eine ausgefüllte
  "Data Safety"-Deklaration im Play-Console-Eintrag Pflicht.
- Der ganze Prozess (Konto, Tests, Deklarationen, Review) lohnt sich primär,
  wenn die App später von unbekannten Dritten gefunden und installiert werden
  soll. Für den Fall "eine bestimmte Person installiert eine App, die du ihr
  gebaut hast" ist das unnötiger Aufwand.
- **Empfehlung:** Stattdessen die App als selbst-signierte Release-APK direkt
  weitergeben ("Sideloading") — z. B. per Link/Datei-Freigabe, Installation
  erfordert einmalig die Freigabe von "Installation aus unbekannten Quellen"
  für die jeweilige Quelle (App, Dateimanager, Browser) auf dem Zielgerät.
  Kein Konto, keine Wartezeit, keine Deklarationen nötig.
- Eine allgemeine, vom Play Store unabhängige Anmerkung am Rande: Sobald
  Kundendaten (Name, Adresse) gespeichert werden, lohnt sich unabhängig von
  dieser App ein kurzer Blick auf die DSGVO-Pflichten des Brennholz-Betriebs
  selbst (z. B. Aufbewahrungsfristen, Auskunftsrecht) — dazu bin ich kein
  Anwalt, im Zweifel kurz mit einem Steuerberater/Anwalt absprechen.

## Bekannte Lücken / mögliche nächste Schritte

- Die Vorschau zeigt aktuell kein eingebettetes PDF-Preview-Bild — "Drucken"
  öffnet den normalen Android-Druckdialog (dort auch "Als PDF speichern"
  wählbar), "Teilen" exportiert direkt als PDF-Datei. Eine echte
  In-App-Vorschau wäre ein guter nächster Ausbauschritt.
- Die Spaltenbreiten der Positionstabelle (Beschreibung/Menge/Preis/...) sind
  aktuell fest codiert, nicht in der Vordruck-Kalibrierung einstellbar.
  Merkmalswerte erscheinen als Zusatztext in Klammern hinter der
  Beschreibung, nicht als eigene Spalten (siehe oben).
- Der Steuerstatus eines Kunden ist erfasst, wird aber noch nicht automatisch
  auf den Steuersatz einer neuen Position übertragen — das lässt sich leicht
  ergänzen (z. B. "EU-Unternehmen" → Vorschlag Reverse-Charge).
- Kein Umgang mit mehrseitigen Rechnungen im Overlay-Modus (bei sehr vielen
  Positionen); im Full-Layout-Modus ebenfalls nur eine Seite vorgesehen.
- Nicht auf einem echten Gerät geprüft (nur in der Testumgebung): die neue Tastaturbedienung
  (Enter, Pfeiltasten, Auswahllisten) mit der Bluetooth-Tastatur am PEAQ-Tablet, Druck des neuen
  Vordrucks ohne Jahr (Positionen noch nicht kalibriert).
- Ein Backup vom Hauptgerät auf einem zweiten Gerät wiederherstellen übernimmt auch dessen
  (leeren) Nummernkreis. Danach unter Optionen „B“ eintragen.
- Ziel-Android-Version seit 0.7.0: 36 (Play verlangt seit 31.08.2026 mindestens 36 für
  neue Einreichungen/Updates) — noch **nicht** auf einem echten Gerät nachgeprüft, ob
  Edge-to-edge (seit API 36 nicht mehr abschaltbar) und Predictive Back auf allen
  Bildschirmen sauber aussehen. (Der dauerhafte Release-Schlüssel existiert seit 0.6.0-beta.1.)
- Vordruck-Foto wird nicht perspektivisch entzerrt (schräg fotografiert →
  passt nur ungefähr); die Freiflächen-Erkennung ist eine Heuristik, siehe
  Abschnitt "Basisdaten ändern".
- Backup-Ziel Dropbox: Android bietet meist keine Ordnerauswahl dafür an —
  Google Drive (Einzeldatei), OneDrive/Nextcloud (Ordner) oder eine
  Sync-App verwenden.
- Steuerberater-Export ohne DATEV-Format (siehe oben).
- Folgende, im letzten Planungsgespräch besprochene Punkte sind bewusst
  **nicht** Teil dieser Runde und bleiben offen, bis explizit gewünscht:
  eine Windows/Linux-Desktop-App (auch nur als reine Druckstation), eine
  Rohstoff-/Lagerbestandsverwaltung (Holzvorrat, reservierte/bezahlte, noch
  zu liefernde Mengen) — laut letztem Gespräch für eine spätere, zweite oder
  dritte Ausbaustufe vorgesehen, da sie einen ganz anderen Teil des
  Geschäfts betrifft als die Rechnungsstellung.

## Rechtlicher Hinweis

Diese App unterstützt bei der Berechnung und Formatierung, ersetzt aber keine
steuerliche Beratung. Ob die gewählten Steuersätze, die Kleinunternehmer-
Regelung oder die Rechnungsnummerierung in deinem konkreten Fall korrekt
angewendet sind, sollte einmal von einem Steuerberater gegengeprüft werden —
insbesondere bevor die erste "echte" (nicht Test-)Rechnung damit verschickt
wird.
