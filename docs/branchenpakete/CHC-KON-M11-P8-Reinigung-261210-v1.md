# CHC-KON-M11-P8-Reinigung – package P8 „Reinigung & Gebäudeservice“, complete

Status: 10.12.2026, v1 · Basis: CHC-KON-M11-IndustryPackages v3, P1 spec v2 / P2 / P6 spec v1 (structure and rules), main app **0.9.13 (commit „729“ `b905f4a`, branch `claude/eager-ride-0wcwep`)** · From: Claude · **Specs only, no screens.**

**Who it is for (Berufsgruppe G10):** small cleaning businesses (1–10 people): Unterhaltsreinigung of offices, practices and stairwells, Glasreinigung, Grund- and Sonderreinigung, Bauendreinigung; also solo cleaners for private households. Customers: property managers (Hausverwaltung, WEG), offices and practices, landlords, private households, other cleaning firms (as subcontractor). Billing: monthly flat fee per object under a contract, plus extra work by the hour.

**Shared rules (as P1):** packages are free; no real prices; setup questions decide the defaults; every legal/tax point goes to the experts before publication and is recorded; all UI and package texts German. **Own content:** nothing taken over from P2/P3 – the § 13b and § 35a topics are similar, but questions and texts are this trade's.

---

## 0. What writing P8 showed (findings, checked against 0.9.13 / „729“)

| # | Finding | Where | Proposal |
|---|---|---|---|
| R1 | **No recurring invoices.** v3 says „recurring invoices already in the main app“ – **not true at 0.9.13**: there are only instalments on one invoice (`installmentCount`/`InstallmentInterval`). The monthly contract invoice per object is P8's core case | P8-01, P8-05 | Main-app gap (M12; = P6 I2), **blocks the P8 ship set** |
| R2 | **No service period.** „Unterhaltsreinigung November 2026“ needs „Leistungszeitraum 01.11.–30.11.“ (= P6 I1, P2 H3) | P8-01 | Shared gap |
| R3 | **Units „Monat“ and „Einsatz“ are missing** (UnitSeeds: Stück … pauschal) | part 2 | Add both to the unit seeds (tiny; = P6 I3) |
| R4 | **§ 13b for cleaning subcontracts works with the rate „Reverse Charge“** and the printed § 13b note. Missing: a customer flag „Gebäudereiniger (§ 13b)“ that suggests the rate (same mechanism as P2 H5, P6 I4) | P8-04 | Shared gap (flag), not blocking |
| R5 | **§ 35a labour share.** Private households and property managers (for the tenants' Nebenkostenabrechnung) need the labour costs shown separately. App has no printed note per invoice (= P2 H2) and no automatic labour-cost line (= P2 H4) | P8-03, TB-06 | Shared gap; **workaround today:** material as a separate line, labour share written in the line description |
| R6 | **Object address works today** via „abweichende Lieferadresse“ on the invoice. The label says „Lieferadresse“; for cleaners it is the „Objekt“ / „Leistungsort“ | P8-01/03 | Small: package-specific label „Objektadresse“ (later) |
| R7 | **Leistungsnachweis with signature:** the delivery note with signature exists, but only from an order and named „Lieferschein“. Cleaners need a signed hours sheet for Sonderreinigung | P8-02 | Later: „Leistungsnachweis“ as a package label for the delivery note; until then the hours go on the invoice lines |
| R8 | **SEPA direct debit** is common for monthly contracts. Payment types are cash/transfer/other – no Lastschrift, no mandate reference, no pre-notification text | P8-01, TB-05 | Main-app gap (shared with P3, P7): payment type „Lastschrift“ + mandate reference + text; SEPA file later |
| R9 | **Price increase for all contracts** (e.g. after the industry minimum wage rises): the bulk price change (F12, 723) covers catalogue prices – recurring-invoice templates must be included once R1 exists | P8-05 | Requirement for R1 |
| R10 | **Price reduction for a missed cleaning** (complaint, holidays): only a full Storno exists, no partial correction | later P8-08 | Workaround today: Storno + new invoice. Verify (L5) whether a credit line on the next invoice is allowed |
| R11 | **E-invoice output exists** (ZUGFeRD, XRechnung with Leitweg-ID) – P8-06 recordable today | P8-06 | — |
| R12 | **Team hours (M4/M5) not built** – not needed for v1; hours are typed in | P8-02 | No gap for publication |
| R13 | **v3 price table „Objektart × Turnus“ does not match practice:** a contract price depends on m², frequency and object, so each contract has its own monthly price. Proposal: price table for **hourly rates** (Leistung × Zeit), contract fees as one item per object | part 3 | Decision 2 |

---

## Part 8 · VAT and legal defaults – setup questions

### 8.1 Setup questions

| # | Question (German) | Answer → effect | Default |
|---|---|---|---|
| Q1 | „Sind Sie Kleinunternehmer nach § 19 UStG?“ | Ja → § 19 on. Nein → Q2 | **none** (must be answered) |
| Q2 | (if Nein) „Bitte prüfen Sie die vorgeschlagenen Steuersätze.“ | confirms 8.2 | 19 % |
| Q3 | „Für wen reinigen Sie?“ (several) – Hausverwaltungen/Vermieter · Büros und Praxen · Privathaushalte · andere Reinigungsfirmen (als Subunternehmer) | customer defaults, guides P8-03/04, § 35a texts, § 13b flag | first two ticked |
| Q4 | „Welche Leistungen bieten Sie an?“ (several) – Unterhaltsreinigung · Glasreinigung · Grund-/Sonderreinigung · Bauendreinigung | items of part 4 | first three ticked |
| Q5 | „Rechnen Sie Verträge monatlich mit einer festen Pauschale ab?“ | Ja → guide P8-01, TB-01 (after R1) | Ja |
| Q6 | „Ziehen Sie Beträge per Lastschrift ein?“ | Ja → TB-05 (after R8) | Nein |

### 8.2 VAT per case (only if Q1 = Nein) – expert input

| Case | Proposal | Expert question | Pointer |
|---|---|---|---|
| V1 Reinigungsleistungen (all kinds) | 19 % | confirm | § 12 Abs. 1 UStG |
| V2 Reinigung für eine andere Reinigungsfirma (Subunternehmer) | Reverse Charge, note | conditions (customer itself provides building cleaning sustainably; proof USt 1 TG), wording of the note; also for window cleaning? | § 13b Abs. 2 Nr. 8, Abs. 5 S. 5 UStG, § 14a Abs. 5 UStG |
| V3 Material/Reinigungsmittel weiterberechnet | 19 % | confirm | — |
| V4 Bauendreinigung für eine Baufirma | 19 % or Reverse Charge? | is final cleaning after construction a building cleaning service under § 13b Nr. 8 (or a construction service)? | § 13b Abs. 2 Nr. 4/8 UStG |

### 8.3 Mandatory-fields check
As P1. **Plus P8:** contract invoice with Leistungszeitraum (after R2) and object address (abweichende Lieferadresse filled when the object differs from the billing address); § 13b invoice: rate Reverse Charge on all lines, note printed.

### 8.4 Other legal points (FAQ)

| # | Topic | Expert question | Pointer |
|---|---|---|---|
| L1 | § 35a household services | What must the invoice show (labour incl. VAT separate from material)? Transfer required? How do property managers pass it to tenants (Nebenkostenabrechnung)? | § 35a Abs. 2, Abs. 5 EStG, BMF letter |
| L2 | Leistungszeitraum | Is „01.11.–30.11.2026“ enough as the time of supply for a monthly contract? | § 14 Abs. 4 Nr. 6 UStG |
| L3 | Contract as invoice? | Can a cleaning contract with monthly payments serve as the invoice (Dauerrechnung) instead of monthly invoices? | § 14 UStG, UStAE 14.5 |
| L4 | E-Rechnung | as P6 item 1; are WEGs and private landlords e-invoice recipients? | § 14 UStG, § 27 Abs. 38 UStG |
| L5 | Price reduction | Reduction for missed cleanings: correction of the original invoice or a minus line on the next one? | § 17 UStG, § 31 Abs. 5 UStDV |
| L6 | § 19 note | wording after the 2025 reform | § 19 UStG, § 34a UStDV |

---

## Part 7 · Text blocks

| ID | Where | Text (German) | Status |
|---|---|---|---|
| TB-01 | Einleitung (Vertrag) | „Reinigungsleistungen für das Objekt {Objekt} im {Monat} gemäß Vertrag vom {Datum}:“ | free; needs R1/R2 + placeholders |
| TB-02 | Einleitung (Sonderreinigung) | „Für die Sonderreinigung am {Datum} berechnen wir laut Stundennachweis:“ | free; needs placeholders |
| TB-03 | Zahlung | „Zahlbar innerhalb von {Tage} Tagen ohne Abzug.“ | free |
| TB-04 | § 13b | printed by the app: „Steuerschuldnerschaft des Leistungsempfängers (§13b UStG).“ | **verify** (V2) |
| TB-05 | Lastschrift | „Der Betrag wird am {Datum} mit der Mandatsreferenz {Mandat} von Ihrem Konto eingezogen.“ | free; needs R8 |
| TB-06 | § 35a | „In diesem Betrag sind Arbeitskosten von {Betrag} € (inkl. USt.) enthalten.“ | **verify** (L1); needs R5 |
| TB-07 | Preisanpassung | „Ab {Datum} gilt die neue Monatspauschale von {Betrag} € netto (Anpassung an den Branchenmindestlohn).“ | free; text only |
| TB-08 | § 19 note | as P1 | **verify** (L6) |
| TB-09 | Angebot | „Angebot für die Unterhaltsreinigung laut Leistungsverzeichnis. Gültig 30 Tage.“ | free |
| TB-10 | Schlusstext | „Vielen Dank für die gute Zusammenarbeit.“ | free |

## Part 2 · Units
Stunde (default) · **Monat (new, R3)** · **Einsatz (new, R3)** · m² · Stück (windows) · pauschal.

## Part 5 · Warengruppen
Unterhaltsreinigung · Sonderreinigung · Glasreinigung · Material · Anfahrt. (Material separate because of § 35a, R5.)

## Part 4 · Typical items (no prices)

| Item | Unit | Warengruppe | Case | Shown if |
|---|---|---|---|---|
| Stundensätze (price table, part 3) | Stunde | Sonderreinigung | V1 | always |
| Unterhaltsreinigung Objekt … (Monatspauschale, one per contract) | Monat | Unterhaltsreinigung | V1 | Q5 Ja |
| Treppenhausreinigung (Monatspauschale) | Monat | Unterhaltsreinigung | V1 | Q3 Hausverwaltung |
| Unterhaltsreinigung je Einsatz | Einsatz | Unterhaltsreinigung | V1 | Q5 Nein |
| Grundreinigung | Stunde | Sonderreinigung | V1 | Q4 Grund-/Sonder |
| Glasreinigung | m² | Glasreinigung | V1 | Q4 Glas |
| Fensterreinigung je Fenster | Stück | Glasreinigung | V1 | Q4 Glas |
| Bauendreinigung | Stunde | Sonderreinigung | V4 | Q4 Bauend |
| Reinigungsmittel/Material | pauschal | Material | V3 | always |
| Anfahrt | pauschal | Anfahrt | V1 | always |
| Reinigung für Subunternehmer-Auftrag | Stunde | Unterhaltsreinigung | V2 | Q3 andere Reinigungsfirmen |

## Part 6 · Document settings
Angebot on (with Leistungsverzeichnis in the text) · Rechnung, Storno on · **Wiederkehrende Rechnung on (core; after R1)** · Auftrag → Lieferschein **as „Leistungsnachweis“ later (R7)**, hidden in v1 · Abschlag/Schluss hidden · E-Rechnung on for business customers · Layout Vollständiges Layout.

## Part 9 · Customer defaults
Steuerstatus „Unternehmen (Inland)“ (most customers are property managers/offices; private households switch to „Privatperson“) · Zahlungsart Überweisung · Zahlungsziel 14 Tage · new flag „Gebäudereiniger (§ 13b)“ (R4) · fields stressed: Objektadresse (abweichende Lieferadresse), E-Mail für Rechnungen, Ansprechpartner, Leitweg-ID (public bodies).

## Part 1 · Identity
ID `de.coors.kontor.paket.reinigung` · „Reinigung & Gebäudeservice“ · short: „Für Reinigungsbetriebe: Monatsrechnungen je Objekt, Sonderreinigung nach Stunden, § 13b und Arbeitskosten für Hausverwaltungen.“ · Berufsgruppe G10 · 1.0.0 · Rechtsstand + verification record.

---

## Part 11 · Guides

**P8-01 „Monatsrechnungen für alle Objekte“** – blocked by R1 (+ R2, R3)
1. Je Vertrag einmal: Kunde → „Wiederkehrende Rechnung“: Objekt, Monatspauschale, monatlich zum Monatsende. 2. Am Monatsende liegen Entwürfe für alle Objekte bereit. 3. Durchsehen, Sonderleistungen ergänzen. 4. Alle abschließen und senden.

**P8-02 „Sonderreinigung mit Stundennachweis“** – today (signature later, R7)
1. Neue Rechnung, Kunde TEST Zahnarztpraxis Am Markt, Objektadresse. 2. Aus Katalog „Grundreinigung, werktags“, 6 Std.; Beschreibung: Datum, Mitarbeiter, Tätigkeiten. 3. Material pauschal. 4. Abschließen und senden.

**P8-03 „Rechnung an die Hausverwaltung mit Arbeitskosten“** – works in part (R5)
1. Kunde TEST Hausverwaltung Ost GmbH, Objektadresse Lindenweg 4. 2. Treppenhausreinigung November. 3. Material als eigene Position. 4. Arbeitskosten für § 35a angeben (after R5 automatisch; heute in der Beschreibung). 5. Als E-Rechnung senden.

**P8-04 „Rechnung als Subunternehmer (§ 13b)“** – today with rate „Reverse Charge“; wording verify
1. Kunde TEST Glanz Gebäudedienste GmbH (after R4: Merkmal „Gebäudereiniger (§ 13b)“). 2. Positionen, Steuersatz „Reverse Charge“. 3. Vorschau: keine USt., Hinweis. 4. Abschließen.

**P8-05 „Preiserhöhung für alle Verträge“** – blocked by R1 (+ R9)
1. Einstellungen → „Alle Preise ändern“: Warengruppe Unterhaltsreinigung, + 3 %. 2. Vorschau alt/neu, auch für wiederkehrende Rechnungen. 3. Bestätigen; fertige Rechnungen bleiben. 4. Kunden mit TB-07 informieren.

**Later:** P8-06 E-Rechnung an eine Behörde (today) · P8-07 Privathaushalt mit Arbeitskosten (§ 35a; as P8-03) · P8-08 Minderung für ausgefallene Reinigung (R10, after L5) · P8-09 Lastschrift einziehen (R8) · P8-10 Stunden aus Team & Zeiten (modules).

**Checklists:** „Neuer Vertrag“ (Objektadresse, Leistungsverzeichnis, Turnus, Monatspauschale, Ansprechpartner, Zahlungsweg, bei Subunternehmer-Auftrag: Nachweis USt 1 TG) · „Monatsende“ (alle Objekte abgerechnet, Sonderleistungen ergänzt, offene Posten) · „Jahresanfang“ (Preisanpassung prüfen, § 35a-Angaben für Hausverwaltungen).

## Part 12 · Test cases (practice prices, 19 %)

| TC | Covers | Data | Expected |
|---|---|---|---|
| P8-TC1 | P8-01 | Three contracts at month end: Treppenhaus Lindenweg 4 280,00 · Treppenhaus Birkenallee 9 340,00 · TEST Zahnarztpraxis Am Markt 690,00 | three drafts: 333,20 · 404,60 · 821,10 brutto; Leistungszeitraum 01.11.–30.11. on each (R2) |
| P8-TC2 | P8-02 | Grundreinigung 6 Std. × 38,00 = 228,00 + Material 25,00 | Netto 253,00 · USt. 48,07 · Brutto 301,07 |
| P8-TC3 | P8-04 | TEST Glanz Gebäudedienste GmbH: 40 Std. × 32,00 | 1.280,00 €, **no VAT**, § 13b note printed, XML category AE |
| P8-TC4 | P8-03 | Treppenhaus Lindenweg 4: 280,00 (labour) + Material 12,00 | Netto 292,00 · USt. 55,48 · Brutto 347,48 · Arbeitskosten 333,20 inkl. USt. (after R5) |

## Part 14 · Story
> Am Monatsende liegen die Rechnungen für alle Objekte als Entwürfe bereit – mit Objektadresse und Leistungszeitraum. Die Grundreinigung in der Zahnarztpraxis kommt mit Stunden und Material dazu. Die Hausverwaltung bekommt ihre E-Rechnung mit den Arbeitskosten für die Nebenkostenabrechnung, die Partnerfirma ihre Rechnung ohne Umsatzsteuer nach § 13b. Steigt im Januar der Mindestlohn, ändern Sie alle Pauschalen in einem Schritt.

## Part 15 · Glossary
Unterhaltsreinigung · Grundreinigung · Sonderreinigung · Glasreinigung · Bauendreinigung · Turnus · Objekt · Leistungsverzeichnis („Liste, was wie oft gereinigt wird“) · Leistungsnachweis · Monatspauschale · § 13b / Steuerschuldnerschaft des Leistungsempfängers (**verify**) · Haushaltsnahe Dienstleistung (§ 35a) (**verify**) · Hausverwaltung / WEG · Lastschrift / Mandatsreferenz.

## Part 16 · FAQ and limits
FAQ: Wann gilt § 13b für Reinigungsarbeiten? · Was braucht die Hausverwaltung für die Nebenkostenabrechnung? · Darf der Vertrag die Monatsrechnung ersetzen? · Eine Reinigung ist ausgefallen – wie mindere ich die Rechnung? · Muss ich ab 2027 E-Rechnungen schreiben? · Wie kündige ich eine Preiserhöhung an?
**Limits:** keine Dienstplanung und keine Lohnabrechnung, keine Zeiterfassung ohne die Module Team und Zeiten & Projekte, kein Lastschrifteinzug bei der Bank (die App erstellt keine SEPA-Datei, R8), keine Objektverwaltung mit Grundrissen oder Flächen.

## Part 17 · Practice data
Customers: TEST Hausverwaltung Ost GmbH (Unternehmen Inland, two objects: Lindenweg 4, Birkenallee 9) · TEST Zahnarztpraxis Am Markt (Unternehmen Inland) · TEST Glanz Gebäudedienste GmbH (Unternehmen Inland, Gebäudereiniger § 13b) · TEST Familie Muster (Privat, § 35a).
Practice prices (net): Unterhaltsreinigung 32,00 / 40,00 · Grundreinigung 38,00 / 47,50 · Bauendreinigung 36,00 / 45,00 (werktags / Sa., So., Feiertag, per hour) · Treppenhaus 280,00 and 340,00 / Monat · Praxis 690,00 / Monat · Glasreinigung 3,50 / m² · Fenster 6,00 / Stück · Material 25,00 pauschal · Anfahrt 15,00.

---

## Part 3 · Price table – provisional
Group „Stundensätze“: **Leistung** (Unterhaltsreinigung, Grundreinigung, Bauendreinigung) × **Zeit** (werktags, Sa./So./Feiertag), unit Stunde, 6 entries. Monthly contract fees are single items, one per object (R13). Waits for the price-table decision.

## Part 10 · Module suggestions – provisional
Team & Abgleich (who cleaned where) · Zeiten & Projekte (hours per object) · Termine & Einsatzplanung (cleaning plan) · Belege (material receipts – main app).

## Part 13 · Dashboard – provisional
Fällige Vertragsrechnungen (needs R1) · offene Zahlungen · Umsatz je Monat · nicht abgerechnete Stunden (needs Zeiten).

---

## Prüfliste für die Fachleute (P8, German)

| Nr. | Frage | Fundstelle (Hinweis) |
|---|---|---|
| 1 | § 13b bei Gebäudereinigung: Voraussetzungen beim Kunden (nachhaltig selbst Gebäudereiniger, Nachweis USt 1 TG), gilt das auch für Glasreinigung? Wortlaut des Hinweises | § 13b Abs. 2 Nr. 8, Abs. 5 S. 5 UStG, § 14a Abs. 5 UStG |
| 2 | Bauendreinigung für eine Baufirma: Gebäudereinigung (§ 13b Nr. 8), Bauleistung (Nr. 4) oder normal 19 %? | § 13b Abs. 2 Nr. 4, Nr. 8 UStG |
| 3 | § 35a EStG: Pflichtangaben auf der Rechnung (Arbeitskosten inkl. USt. getrennt vom Material), unbare Zahlung, Weitergabe über die Nebenkostenabrechnung | § 35a Abs. 2, Abs. 5 EStG, BMF-Schreiben |
| 4 | Monatsrechnung mit Leistungszeitraum „01.11.–30.11.2026“ ausreichend? | § 14 Abs. 4 Nr. 6 UStG |
| 5 | Vertrag als Dauerrechnung statt Monatsrechnungen – Voraussetzungen? | § 14 UStG, UStAE 14.5 |
| 6 | Minderung für ausgefallene Reinigung: Korrektur der Rechnung oder Minusposition in der nächsten? | § 17 UStG, § 31 Abs. 5 UStDV |
| 7 | E-Rechnung: Sind WEG und private Vermieter Empfänger, für die die Pflicht gilt? Wer muss ab 2027/2028 ausstellen? | § 14 UStG, § 27 Abs. 38 UStG |
| 8 | Hinweis bei Kleinunternehmern nach der Reform 2025 | § 19 UStG, § 34a UStDV |

---

## Decisions for Claas (P8)

1. **Correction to v3:** recurring invoices are **not** in the main app at 0.9.13 (only instalments). P8, P3, P6-04 and P7 all wait for them. Put recurring invoices (M12) on the main-app list next, with R9 (bulk price change includes them) and seasonal months (P3 G1)?
2. Price table: hourly rates (Leistung × Zeit) instead of v3's „Objektart × Turnus“; contract fees one item per object (R13). Agree?
3. Main-app list for P8: **R1 (blocks)**, R2 period, R3 units Monat/Einsatz, R4 customer flag § 13b (with P2 H5), R5 § 35a line (with P2 H2/H4), R8 Lastschrift. R6/R7 labels later. Agree?
4. Default customer status „Unternehmen (Inland)“ for this package (like P6)?
