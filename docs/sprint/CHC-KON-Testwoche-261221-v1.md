# Testwoche 21.–24.12.2026 – Plan für Claas

Stand: Build 767 (Kontor 0.9.51), Testprotokoll v29. Erstellt von Z (20.12.), für Claas und M.
Ab Montag arbeitet M allein. M wertet jeden Abend Ihre Einträge aus und bereitet den nächsten Build vor.

## Kurz gesagt

- **Pro Tag ein Block von 1–2 Stunden.** Reihenfolge = Wichtigkeit. Was nicht fertig wird, rutscht auf den nächsten Tag.
- **Zuerst das Neue seit Build 763:** Belege und Zeiten speichern in Kontor, Daten zurückgeben, Navigation,
  Termine, Lieferantenrechnungen zuordnen, mehrere Adressen.
- **Jeden Abend:** im Testprotokoll (Admin-Link) „Alle Einträge als CSV“ laden und M schicken (siehe unten).
- Ergebnis je Testfall: „Bestanden“, „Teilweise“, „Nicht bestanden“ oder „Offen“. Bei „Teilweise“ und „Nicht bestanden“
  bitte kurz schreiben, was passiert ist und was Sie erwartet haben.

## Vorher (einmal, ca. 15 Minuten)

1. Den 767-Satz installieren: **zuerst Kontor**, dann die Zusatz-Apps (Belege, Scanner, Zeiten, Einkauf & Lager,
   Termine). Nichts deinstallieren – alle Apps sind mit demselben Schlüssel signiert.
2. In Kontor eine Datensicherung machen (Mehr › Datensicherung), bevor Sie mit TEST-Daten anfangen.
3. Nur TEST-Daten verwenden (Namen mit „TEST“ am Anfang), keine echten Kunden.

## Montag 21.12. – Zusatz-Apps in Kontor (ca. 2 Stunden)

| Reihenfolge | Testfall | Worum es geht |
|---|---|---|
| 1 | TF 148, 153, 154 | Startseite und „Mehr“: „Neue Rechnung“, „Beleg erfassen“, „Zeit erfassen“, Zusatz-Apps oben |
| 2 | TF 142, 146 | Belege & Ausgaben: Startbildschirm, speichert in Kontor |
| 3 | TF 147, 149 | „Daten an Kontor zurückgeben“ (Belege, Zeiten) – nur auf Geräten mit alten Daten |
| 4 | TF 144, 150, 155, 164 | Zeiten: Startbildschirm, dieselben Daten in App und Kontor, Hin und Zurück, nur Vollständiges |
| 5 | TF 143, 145, 151, 152 | Scanner und Einkauf: Startbildschirm; ohne Kontor ruhiger Hinweis; „In Kontor öffnen“ |

## Dienstag 22.12. – Termine (ca. 1,5 Stunden)

| Reihenfolge | Testfall | Worum es geht |
|---|---|---|
| 1 | TF 156, 157 | Wochen- und Mitarbeiter-Ansicht; neuer Termin mit nur Titel und Datum |
| 2 | TF 168 | Kontor und Termine: direkt hin und zurück |
| 3 | TF 158, 163, 167 | Wiederkehrende Termine: Tag fällt aus, Tag zurückholen, einen Tag als erledigt markieren |
| 4 | TF 159 | Erledigt mit Auftrag → „geliefert“ und Leistungsdatum in Kontor |
| 5 | TF 160, 161, 162 | Ohne Kontor; Handy-Kalender; Erinnerungen |

## Mittwoch 23.12. – Einkauf, Scanner, Kunden (ca. 1,5 Stunden)

| Reihenfolge | Testfall | Worum es geht |
|---|---|---|
| 1 | TF 170 | Kunden mit mehreren Adressen, eine Rechnungsadresse, IBAN |
| 2 | TF 166 | Lieferantenrechnung: Vorschlag für die passende Bestellung (nur Vorschlag, Sie bestätigen) |
| 3 | TF 169 | Scanner und E-Rechnung: Absender einem Kontakt in Kontor zuordnen |
| 4 | TF 165 | TalkBack in Termine, Zeiten und Scanner (wenn Zeit ist) |

## Donnerstag 24.12. – Nachtesten und Fragen (ca. 1 Stunde)

1. Alles, was Montag bis Mittwoch „Teilweise“ oder „Nicht bestanden“ war, **im neuesten Build von M** noch einmal.
2. Die „Allgemeinen Fragen“ im Testprotokoll (frage1–frage8), vor allem „Ihr Gesamteindruck“.
3. Wenn noch Zeit ist: der Grundablauf Kunde → Rechnung → Zahlung (TF 1–6) als Gegenprobe.

## Jeden Abend an M schicken (ca. 5 Minuten)

1. Testprotokoll mit Ihrem **Admin-Link** öffnen und „Alle Einträge als CSV“ laden.
2. Die CSV-Datei im Chat mit M hochladen, dazu ein Satz: welche Geräte (Telefon/Tablet) und welcher Build.
3. Bei Abstürzen: den Absturzbericht aus der App („Fehlerbericht teilen“) dazulegen.

M antwortet am nächsten Morgen mit dem Stand: was behoben ist, was im nächsten Build kommt und was Sie nachtesten sollten.

## Fragen an Claas (mit Vorschlag, gilt ohne Antwort)

- **Reihenfolge Mo/Di:** Zusatz-Apps vor Termine? *Vorschlag: ja, weil „Daten zurückgeben“ die alten Daten betrifft.*
- **Tablet oder Telefon zuerst?** *Vorschlag: Telefon am Montag und Dienstag, Tablet am Mittwoch für TF 170 und TF 166.*
- **Feiertage:** Ist der 24.12. ein Testtag? *Vorschlag: nur der kurze Nachtest-Block; sonst rutscht er auf Montag 28.12.*
