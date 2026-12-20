# Play Store listing texts – draft (P, 20.12.2026)

Chunk 4 of M's list (#5). Notes in English; the store texts themselves are German, „Sie“ form.
Status: **draft for Claas**. Needed first for Kontor (first upload planned for 14.01.2027); the five extra apps
follow after launch (working assumption of 20.12.), so their texts are an early draft.

## Summary
- **Six listings:** app name (max. 30 characters), short description (max. 80), long description (max. 4,000),
  plus the answers to the data safety form. Character counts checked by script (§7).
- **App names** follow the proposal `CHC-KON-App-Namen-Vorschlag-261220-v1.md` (Termine and Scanner names are
  still open there).
- **Rules applied:** no price argument (website rule 3, also for the store); extra apps never „im Test“; calm data
  message (guideline #15: no fears named, never „100 % sicher“); no „zertifiziert“, no competitor names, no DATEV
  logo (the word „DATEV-Format“ is used as on the website); numbers below twelve as words (guideline #16).
- **Data safety:** for all six apps „Es werden keine Daten erhoben“ and „Es werden keine Daten weitergegeben“ –
  true as long as the apps have no internet permission (today: none of the six). With Play Billing this may change
  (soft promise, decision D-8): then the form has to be answered again before that upload (§6).

---

## 1. Kontor (main app) – `de.chc.rechnung`

**Name (28):** Kontor – Kunden & Rechnungen

**Short description:**
> Angebote, Aufträge und Rechnungen samt E-Rechnung – ohne Konto, ohne Cloud.

**Long description:**
> Kontor ist die Büro-App für kleine Betriebe: Angebote, Aufträge und Rechnungen schreiben Sie direkt auf dem Handy oder Tablet – im Büro, im Auto oder beim Kunden.
>
> **Alles an einem Ort**
> • Kundschaft, Artikel und Leistungen mit Preistabellen
> • Angebote schreiben und mit einem Tippen in eine Rechnung übernehmen
> • Aufträge und Lieferscheine – daraus die Rechnung, ohne doppelte Eingabe
> • Rechnungen als PDF, zum Drucken oder Versenden; Teil-, Schluss- und Stornorechnungen
> • Wiederkehrende Rechnungen für Wartungs-, Pflege- oder Mietverträge
> • Zahlungen eintragen, offene Posten im Blick, Zahlungserinnerung und Mahnung
>
> **E-Rechnung inklusive**
> E-Rechnungen als ZUGFeRD und XRechnung erstellen – und empfangene E-Rechnungen lesen und ablegen.
>
> **Für Ihre Steuerberatung**
> Export als CSV, PDF und im DATEV-Format, mit Prüfung auf Vollständigkeit vor der Übergabe.
>
> **Ihre Daten bleiben bei Ihnen**
> Kontor arbeitet ohne Konto und ohne Cloud. Ihre Daten liegen auf Ihrem Gerät, nicht bei uns. Die Datensicherung schützen Sie mit einem Passwort – und Sie können ruhig schlafen.*
>
> **Einfach umsteigen**
> Von Papier, Excel oder anderer Software: Rechnungsnummern fortführen, alte Rechnungen übernehmen, mit Übungsdaten in Ruhe ausprobieren.
>
> **Wächst mit Ihrem Betrieb**
> Weitere Aufgaben übernehmen eigene, schlanke Apps, die auf Ihrem Gerät mit Kontor zusammenarbeiten – Sie installieren nur, was Sie brauchen.
>
> Kontor entsteht gemeinsam mit echten Betrieben aus Handwerk und Handel. Fragen und Wünsche: [Kontaktadresse].
>
> *Kontor braucht für die Arbeit kein Internet. Ihre Geschäftsdaten werden nie automatisch übertragen.

Notes:
- The footnote is the „soft promise“ wording (20.12.): it does not say „no internet permission“, so it stays true if
  Play Billing needs a narrow connection later.
- „Teil-, Schluss- und Stornorechnungen“: the final invoice with deduction of partial invoices is in the app
  (BT-113 question for Jens still open – the PDF is fine either way). **Frage an Claas:** keep „Schluss-“?
  **Default: yes.**
- Contact address: Claas fills it in (never put into the repo by P).
- „Recurring invoices“ and the Mahnung are in the app (website v27 shows them as „In Testversion“).

## 2. Belege – `de.chc.belege`

**Name (26):** Kontor – Belege & Ausgaben

**Short description:**
> Belege und Ausgaben per Foto oder PDF erfassen – passend zu Kontor, offline.

**Long description:**
> Mit Kontor – Belege & Ausgaben halten Sie Quittungen, Tankbelege und Eingangsrechnungen fest, sobald Sie sie in der Hand haben.
>
> • Belege mit Foto oder als PDF erfassen
> • Kategorien mit SKR03- oder SKR04-Konten
> • Mehrere Steuersätze auf einem Beleg
> • Kontoauszüge als Datei einlesen – passende Zahlungen werden Ihren Rechnungen in Kontor vorgeschlagen
> • Alles fließt in die Datensicherung und den Export für Ihre Steuerberatung
>
> Die App arbeitet mit Kontor auf demselben Gerät zusammen. Ohne Konto, ohne Cloud – Ihre Daten bleiben bei Ihnen.
>
> Voraussetzung: Kontor – Kunden & Rechnungen auf demselben Gerät.

Note: **Frage an Claas:** does Belege work without Kontor (standalone)? Today the store text says Kontor is required
(matches the 06.12. decision „module apps require the main app“). **Default: keep „Voraussetzung“.**

## 3. Scanner – `de.chc.scanner`

**Name (27):** Kontor – Dokumenten-Scanner

**Short description:**
> Rechnungen und Belege fotografieren – die Angaben kommen als Vorschlag zu Ihnen.

**Long description:**
> Fotografieren Sie eine Rechnung oder einen Beleg – der Scanner liest Lieferant, Datum, Beträge, Steuer und Rechnungsnummer und schlägt sie vor. Sie prüfen und bestätigen, nichts wird ohne Sie übernommen.
>
> • Auch mehrseitige Dokumente
> • Die Texterkennung läuft auf Ihrem Gerät – kein Hochladen, kein Konto
> • Erkannte Firmen werden mit Ihren Kunden und Lieferanten in Kontor abgeglichen: zuordnen, neu anlegen oder ergänzen – Sie entscheiden
>
> Voraussetzung: Kontor – Kunden & Rechnungen auf demselben Gerät.

Notes:
- Price plan for scans (some free per month, then a tariff) is still open; no price in the store text until decided.
- The matching line (decision 20.12., S) is only partly built today: remove it if it is not in the first store build.
- „Kamera“ is the only permission; the store shows it automatically.

## 4. Zeiten – `de.chc.zeiten`

**Name (26):** Kontor – Zeiten & Projekte

**Short description:**
> Arbeitszeiten und Projekte erfassen, offene Stunden als Rechnungsentwurf.

**Long description:**
> Mit Kontor – Zeiten & Projekte geht keine Stunde verloren.
>
> • Projekte und Baustellen je Kunde, aus einem Angebot oder Auftrag
> • Arbeitszeiten mit Beginn, Ende, Pausen, Person und Stundensatz
> • Offene Stunden über alle Projekte im Blick
> • Mit einem Tippen als Rechnungsentwurf in Kontor übernehmen
>
> Ohne Konto, ohne Cloud – Ihre Daten bleiben auf Ihrem Gerät.
>
> Voraussetzung: Kontor – Kunden & Rechnungen auf demselben Gerät.

Note (legal memo, part A): do **not** call it „Arbeitszeiterfassung nach MiLoG/ArbZG“ – the app does not yet cover
everything the rules ask (see gaps A4). Neutral wording only.

## 5. Einkauf & Lager – `de.chc.einkauf`

**Name (24):** Kontor – Einkauf & Lager

**Short description:**
> Lieferanten, Bestellungen und Lagerbestand – an einem Ort, passend zu Kontor.

**Long description:**
> Mit Kontor – Einkauf & Lager haben Sie Lieferanten, Bestellungen und Bestand im Blick.
>
> • Lieferanten an einem Ort
> • Bestellungen anlegen und den Wareneingang abhaken
> • Lieferantenrechnungen der passenden Bestellung zuordnen
> • Immer sehen, was noch auf Lager ist
>
> Ohne Konto, ohne Cloud – Ihre Daten bleiben auf Ihrem Gerät.
>
> Voraussetzung: Kontor – Kunden & Rechnungen auf demselben Gerät.

Note: „Lieferantenrechnungen zuordnen“ = C4.3 (Z, in progress 20.12.). Remove that line if it is not in the first
store build.

## 6. Termine – `de.chc.termine`

**Name (27):** Kontor – Termine & Einsätze

**Short description:**
> Termine und Einsätze planen – direkt mit Ihren Kunden und Aufträgen aus Kontor.

**Long description:**
> Mit Kontor – Termine & Einsätze planen Sie Termine bei Ihren Kunden in der Wochen- und Mitarbeiteransicht.
>
> • Termine und Serien, einzelne Termine einer Serie als erledigt markieren
> • Aus Kontor heraus planen: Kunde und Auftrag sind schon eingetragen
> • Auf Wunsch Erinnerung vor dem Termin
> • Auf Wunsch Übernahme in den Kalender Ihres Handys
>
> Ohne Konto, ohne Cloud – Ihre Daten bleiben auf Ihrem Gerät.
>
> Voraussetzung: Kontor – Kunden & Rechnungen auf demselben Gerät.

Notes:
- „Ist ein Einsatz erledigt, liegt der Rechnungsentwurf schon bereit“ (website) is left out until it is built in
  Termine; add it then.
- Calendar and notification permissions are asked only when the user turns them on (decision 20.12.).

---

## 6a. Data safety form – answers for all six apps

Google's definitions: „erheben“ (collect) means data leaves the device; data that stays on the device and is
processed there is not collected.

| Question | Answer | Basis |
|---|---|---|
| Does the app collect or share any of the required user data types? | **No** | No internet permission in any of the six apps (checked 20.12. in the manifests) |
| Data encrypted in transit? | not applicable (nothing transmitted) | – |
| Can users request deletion? | not applicable (nothing collected); all data can be deleted in the app or by uninstalling | – |
| Permissions shown in the store | Kontor: Kontakte (import, only on request), Speicher (older Android versions, for exports); Scanner: Kamera; Termine: Kalender, Benachrichtigungen (only when switched on) | manifests |

**Must be re-checked** before the upload that adds Play Billing (decision D-8): the billing library pulls in
Google's usage-log upload with the internet permission. If the permission stays, the form must say what is sent.
Lawyer to see the final answers.

## 7. Character counts (checked)
| App | Name (max. 30) | Short (max. 80) | Long (max. 4,000) |
|---|---|---|---|
| 1. Kontor (main app) | 28 | 75 | 1594 |
| 2. Belege | 26 | 76 | 607 |
| 3. Scanner | 27 | 80 | 505 |
| 4. Zeiten | 26 | 73 | 425 |
| 5. Einkauf & Lager | 24 | 77 | 390 |
| 6. Termine | 27 | 79 | 469 |
