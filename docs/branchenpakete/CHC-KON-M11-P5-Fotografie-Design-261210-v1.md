# CHC-KON-M11-P5-Fotografie-Design – package P5 „Fotografie & Design“, complete

Status: 10.12.2026, v1 · Basis: CHC-KON-M11-IndustryPackages v3, P1 spec v2 / P6 spec v1 (structure and rules), main app **0.9.13 (commit „729“ `b905f4a`, branch `claude/eager-ride-0wcwep`; versionCode still 728)** · From: Claude · **Specs only, no screens.**

**Who it is for (Berufsgruppe G05):** photographers (weddings, portraits, business, products, events) and designers (graphic, web, illustration), mostly solo, many Kleinunternehmer. Private customers (weddings, families) and business customers (agencies, companies, sometimes public bodies). Billing per job or package, often with a deposit at booking; for business customers the usage rights are a priced part of the job. (Not P6 – IT and consulting is a separate package.)

**Shared rules (as P1):** packages are free; no real prices; setup questions decide the defaults; every legal/tax point goes to the experts before publication and is recorded; all UI and package texts German. **Own content:** nothing is taken over from P1/P2/P6 – units, items, texts and questions come from this trade.

---

## 0. What writing P5 showed (findings, checked against 0.9.13 / „729“)

| # | Finding | Where | Proposal |
|---|---|---|---|
| D1 | **No deposit invoice and no final invoice that deducts it.** A wedding is booked months ahead against a deposit; the final invoice must deduct the deposit and its VAT. The app has neither (same base gap as P2 H1) | P5-02, P5-03 | Main-app gap (= P2 H1), **blocks the P5 ship set** |
| D2 | **7 % and 19 % on one invoice work today.** The VAT rate is set per line (`InvoiceLineItem.taxRateType`), 7 % exists. **But** whether a job may be split into „Fotografie 19 %“ + „Nutzungsrechte 7 %“ is the core expert question (single supply, main performance) – v3's test case „invoice with mixed VAT rates“ assumes a split that may not be allowed | P5-04, part 8 | No app gap. Package sets **no rate** for usage rights until the experts answer (V2/V3) |
| D3 | **No printed note per invoice** (= P2 H2, P6 I7). The usage-rights clause (what, where, how long, exclusive or not) belongs on the invoice | part 7 TB-03 | Shared gap. **Workaround today:** the clause goes into the line description of „Nutzungsrechte“ (printed) |
| D4 | **Intro text is one global text** (`BusinessSettings.introText`), no placeholders. „Für das Shooting am {Datum} berechne ich:“ needs per-invoice text + {Datum}/{Anlass} | part 7 TB-01 | Shared gap (placeholders, handover list) |
| D5 | **Leistungsdatum fits** for a shooting day; design projects over weeks need a period (= P6 I1) | P5-05 | Shared gap, not blocking (shooting = one date) |
| D6 | **Cancellation fee (Ausfallhonorar)** is common when a couple cancels; VAT treatment unclear (compensation or taxable fee?) | P5-07, part 8 V6 | Verify; app needs nothing (one line, rate per expert answer) |
| D7 | **Weddings abroad / events abroad.** For an artistic or event-related service to a private customer the place of supply may be where the event happens → foreign VAT (verify). The app can only do German rates | FAQ, limits | Limit: package says so and points to the tax advisor |
| D8 | **Gift vouchers (Fotogutschein)** sell well before Christmas; vouchers do not exist (= P4 base gap) | later P5-09 | Later, with P4 |
| D9 | **Künstlersozialkasse (KSK):** many photographers/designers are insured via the KSK; business customers may owe the Künstlersozialabgabe on the fee. Information only; the app computes nothing | FAQ | Information only, no feature |
| D10 | **E-invoice output exists** (ZUGFeRD; XRechnung with Leitweg-ID) – B2B case P5-06 recordable today | P5-06 | — |
| D11 | **Units: no new unit needed.** A package price is „pauschal“, images are „Stück“. v3's „Paket“ unit is dropped (the package name goes into the item name) | part 2 | — (proposal, decision 3) |
| D12 | **Price table v3 „Anlass × Umfang (S/M/L)“** fits weddings/portraits/events; product photography is priced per image, design per hour or project – they stay single entries | part 3 | Provisional, waits for the price-table decision |

---

## Part 8 · VAT and legal defaults – setup questions

### 8.1 Setup questions

| # | Question (German) | Answer → effect | Default |
|---|---|---|---|
| Q1 | „Sind Sie Kleinunternehmer nach § 19 UStG?“ | Ja → § 19 on. Nein → Q2 | **none** (many in this trade are KU – must be answered) |
| Q2 | (if Nein) „Bitte prüfen Sie die vorgeschlagenen Steuersätze.“ | confirms 8.2 | 19 % for services; usage rights „– bitte prüfen –“ |
| Q3 | „Was machen Sie hauptsächlich?“ (several) – Fotografie · Grafik-/Webdesign | items of part 4 and guides | Fotografie ticked |
| Q4 | „Für wen arbeiten Sie hauptsächlich?“ – Privatkunden · Unternehmen · beides | customer default status, e-invoice default, guides P5-06 | beides |
| Q5 | „Verlangen Sie bei der Buchung eine Anzahlung?“ | Ja → deposit guides P5-02/03 (after D1), TB-05 | Ja |
| Q6 | „Berechnen Sie Nutzungsrechte gesondert?“ | Ja → item „Nutzungsrechte“, TB-03, guide P5-04 | Nein |
| Q7 | „Fotografieren Sie auch im Ausland (z. B. Hochzeiten)?“ | Ja → note: „Für Aufträge im Ausland können andere Steuerregeln gelten. Bitte mit der Steuerberatung klären.“ | Nein |

### 8.2 VAT per case (only if Q1 = Nein) – expert input

| Case | Proposal | Expert question | Pointer |
|---|---|---|---|
| V1 Fotografie/Design als Dienstleistung (Shooting, Bearbeitung, Entwurf) | 19 % | confirm | § 12 Abs. 1 UStG |
| V2 Nutzungsrechte an Unternehmen (Werbung, Website, Print) | **– bitte prüfen –** (7 %?) | Is granting usage rights 7 %? When is it the main performance, when only part of a 19 % service? May one invoice show both rates? | § 12 Abs. 2 Nr. 7 Buchst. c UStG, single-supply principle (UStAE 3.10) |
| V3 Bilder an Privatkunden (Hochzeit, Familie – digital oder als Abzug) | **– bitte prüfen –** (19 %?) | Is a private wedding job one 19 % service even if „Nutzungsrechte“ are mentioned? Prints/albums: delivery at 19 %? | § 12 Abs. 1 / Abs. 2 Nr. 7 c UStG |
| V4 Abzüge, Alben, Leinwände | 19 % | confirm (art photographs signed/numbered as Kunstgegenstand: 7 %? rare, info only) | § 12 Abs. 2 Nr. 13, Anlage 2 UStG |
| V5 Reisekosten weiterberechnet | 19 % on the re-billed amount | confirm: part of the fee, not a pass-through | § 10 UStG |
| V6 Ausfallhonorar bei Absage | **– bitte prüfen –** | taxable fee or non-taxable compensation? | § 1 Abs. 1 Nr. 1 UStG, BMF letter on cancellation fees |
| V7 Nutzungsrechte an Unternehmen im EU-Ausland | Reverse Charge, note, both VAT IDs, ZM | as P6 V2 | § 3a Abs. 2, § 13b, § 14a, § 18a UStG |

### 8.3 Mandatory-fields check
As P1. **Plus P5:** on a deposit invoice (after D1): the deposit amount and its VAT; on the final invoice: the deducted deposits with their VAT (verify L2). Usage-rights line: description not empty (clause, TB-03).

### 8.4 Other legal points (FAQ)

| # | Topic | Expert question | Pointer |
|---|---|---|---|
| L1 | Deposit and VAT | VAT due when the deposit is received (also without an invoice)? What must a deposit invoice show? | § 13 Abs. 1 Nr. 1 a S. 4, § 14 Abs. 5 UStG |
| L2 | Final invoice | How must deposits and their VAT be deducted? | § 14 Abs. 5 S. 2 UStG |
| L3 | Events abroad | Place of supply for a wedding/event shoot abroad (private customer)? | § 3a Abs. 3 Nr. 3 a UStG |
| L4 | KSK | Information text: who pays the Künstlersozialabgabe, does it belong on the invoice? | KSVG |
| L5 | § 19 note | wording after the 2025 reform | § 19 UStG, § 34a UStDV |
| L6 | E-Rechnung | as P6 item 1 (who from 2027/2028, KU exempt?) | § 14 UStG, § 27 Abs. 38 UStG |

---

## Part 7 · Text blocks

| ID | Where | Text (German) | Status |
|---|---|---|---|
| TB-01 | Einleitung (Shooting) | „Für das Shooting am {Datum} ({Anlass}) berechne ich Ihnen:“ | free; needs D4 |
| TB-02 | Einleitung (Design) | „Für das Projekt {Projekt} berechne ich gemäß Angebot {Angebotsnr.}:“ | free; needs D3/D4 |
| TB-03 | Nutzungsrechte (line description) | „Einfaches Nutzungsrecht für {Nutzungsart} ({Medium}), Gebiet {Gebiet}, Dauer {Dauer}. Weitergabe an Dritte nur nach Absprache.“ | **verify** (V2); today in the line description |
| TB-04 | Zahlung | „Zahlbar innerhalb von {Tage} Tagen ohne Abzug.“ | free |
| TB-05 | Anzahlung | „Mit der Anzahlung ist der Termin verbindlich reserviert. Die Anzahlung wird mit der Schlussrechnung verrechnet.“ | free; needs D1 |
| TB-06 | Schlussrechnung | „Abzüglich Anzahlung vom {Datum}: {Betrag} € (darin USt. {USt} €).“ | **verify** (L2); needs D1 |
| TB-07 | Lieferung | „Die Bilder erhalten Sie als Download-Link.“ | free |
| TB-08 | § 19 note | as P1 | **verify** (L5) |
| TB-09 | Angebot Gültigkeit | „Dieses Angebot gilt 14 Tage. Der Termin ist erst mit der Anzahlung reserviert.“ | free |
| TB-10 | Schlusstext | „Vielen Dank für Ihr Vertrauen – ich freue mich auf die Bilder mit Ihnen.“ | free |

## Part 2 · Units
Stunde (default) · Tag · pauschal (packages) · Stück (images, prints) · km. **No new unit** (D11).

## Part 5 · Warengruppen
Shooting & Gestaltung · Bildbearbeitung · Nutzungsrechte · Abzüge & Produkte · Reisekosten. („Nutzungsrechte“ separate because of V2.)

## Part 4 · Typical items (no prices)

| Item | Unit | Warengruppe | Case | Shown if |
|---|---|---|---|---|
| Pakete (price table, part 3) | pauschal | Shooting & Gestaltung | V3 | Q3 Fotografie |
| Fotografie nach Stunden | Stunde | Shooting & Gestaltung | V1 | Q3 Fotografie |
| Produktfoto je Bild | Stück | Shooting & Gestaltung | V1 | Q3 Fotografie |
| Gestaltung/Entwurf nach Stunden | Stunde | Shooting & Gestaltung | V1 | Q3 Design |
| Festpreis Design-Projekt | pauschal | Shooting & Gestaltung | V1 | Q3 Design |
| Zusätzliche Korrekturschleife | Stunde | Shooting & Gestaltung | V1 | Q3 Design |
| Bildbearbeitung je Bild | Stück | Bildbearbeitung | V1 | always |
| Nutzungsrechte | pauschal | Nutzungsrechte | V2 | Q6 Ja |
| Abzug/Print | Stück | Abzüge & Produkte | V4 | Q3 Fotografie |
| Fotoalbum | Stück | Abzüge & Produkte | V4 | Q3 Fotografie |
| Fahrtkosten | km | Reisekosten | V5 | always |
| Übernachtung | Stück | Reisekosten | V5 | always |
| Ausfallhonorar | pauschal | Shooting & Gestaltung | V6 | always |

## Part 6 · Document settings
Angebot on (packages, projects) · Rechnung, Storno on · **Anzahlungsrechnung + Schlussrechnung on once D1 exists** · Wiederkehrende Rechnung off (on for designers with a retainer, later) · Auftrag/Lieferschein hidden · E-Rechnung on for business customers (Q4) · Layout Vollständiges Layout.

## Part 9 · Customer defaults
Steuerstatus from Q4: Privatkunden → „Privatperson (Inland)“, Unternehmen → „Unternehmen (Inland)“, beides → „Privatperson (Inland)“ · Zahlungsart Überweisung · Zahlungsziel 7 Tage (deposit: on booking) · fields stressed: E-Mail, Telefon, for weddings both names in the customer name („TEST Anna und Ben Beispiel“), for companies contact person and e-mail for invoices.

## Part 1 · Identity
ID `de.coors.kontor.paket.fotografie-design` · „Fotografie & Design“ · short: „Für Fotografen und Designer: Pakete mit Anzahlung, Nutzungsrechte, Privat- und Firmenkunden.“ · Berufsgruppe G05 · 1.0.0 · Rechtsstand + verification record.

---

## Part 11 · Guides

**P5-01 „Paketangebot für eine Hochzeit“** – today
1. Neues Angebot, Kunde TEST Anna und Ben Beispiel. 2. Aus Katalog „Hochzeit, M“ (Paket). 3. Fahrtkosten 60 km. 4. Text TB-09. 5. Als PDF senden.

**P5-02 „Anzahlung bei der Buchung“** – blocked by D1
1. Angebot angenommen → „Anzahlungsrechnung“ (30 %). 2. Vorschau: Anzahlung und USt. 3. Abschließen, senden. 4. Zahlung erfassen – Termin reserviert.

**P5-03 „Schlussrechnung abzüglich Anzahlung“** – blocked by D1
1. Nach der Hochzeit: Angebot → Schlussrechnung. 2. Zusatzleistungen ergänzen (Album, Mehrstunden). 3. Die App zieht die Anzahlung mit USt. ab. 4. Abschließen, senden.

**P5-04 „Nutzungsrechte separat ausweisen“** – today technically; rate waits for V2
1. Rechnung an TEST Agentur Blickpunkt GmbH. 2. Position „Business-Shooting, halber Tag“. 3. Position „Nutzungsrechte“, Beschreibung mit TB-03 (Nutzungsart, Medium, Gebiet, Dauer). 4. Steuersatz je Position laut Prüfung (V2). 5. Abschließen, als E-Rechnung senden.

**P5-05 „Design-Projekt nach Angebot abrechnen“** – today (period: D5)
1. Angebot „Logo und Geschäftsausstattung“ → Rechnung. 2. Zusätzliche Korrekturschleife 2 Std. 3. Nutzungsrechte wie P5-04. 4. Abschließen.

**Later:** P5-06 E-Rechnung an eine Agentur (today) · P5-07 Absage mit Ausfallhonorar (after V6) · P5-08 Kunde im EU-Ausland (Reverse Charge, as P6-03) · P5-09 Fotogutschein (after vouchers, P4) · P5-10 Abzüge und Album nachbestellen (today).

**Checklists:** „Vor dem Shooting“ (Anzahlung eingegangen, Ablauf und Orte, Fahrtstrecke) · „Nach dem Auftrag“ (Bilder geliefert, Schlussrechnung, Nutzungsrechte beschrieben) · „Firmenkunde“ (vollständiger Firmenname, E-Mail für Rechnungen, Nutzungsumfang schriftlich, USt-IdNr. bei EU-Kunden).

## Part 12 · Test cases (practice prices)

| TC | Covers | Data | Expected |
|---|---|---|---|
| P5-TC1 | P5-01 | Angebot TEST Anna und Ben Beispiel: Hochzeit M 2.400,00 + Fahrtkosten 60 km × 0,50 = 30,00 | Netto 2.430,00 · USt. 19 % 461,70 · Brutto 2.891,70 (KU: 2.430,00, § 19 note) |
| P5-TC2 | P5-02/03 | Anzahlung 30 % = 729,00 netto (138,51 USt.); Schluss: 2.430,00 + Album 1 × 180,00 = 2.610,00 netto | Schlussrechnung brutto 3.105,90 − Anzahlung 867,51 = **2.238,39** offen (after D1) |
| P5-TC3 | P5-04 | TEST Agentur Blickpunkt GmbH: Business-Shooting halber Tag 650,00 (19 %) + Nutzungsrechte 400,00 (rate per V2) | if V2 = 7 %: USt. 123,50 + 28,00 = 151,50 · Brutto 1.201,50 ; two VAT lines on the PDF and in the XML |

## Part 14 · Story
> Ein Paar fragt nach einem Termin im Juni. Sie schicken das Angebot „Hochzeit M“ mit Anfahrt in zwei Minuten; mit der Anzahlung ist der Tag fest gebucht. Nach der Hochzeit wird aus dem Angebot die Schlussrechnung – das Album kommt dazu, die Anzahlung ist schon abgezogen. Für die Agentur schreiben Sie Shooting und Nutzungsrechte getrennt auf die Rechnung, mit genauem Nutzungsumfang, als E-Rechnung.

## Part 15 · Glossary
Paket („Festpreis für ein Shooting mit festgelegtem Umfang“) · Anzahlung / Anzahlungsrechnung · Schlussrechnung · Nutzungsrecht (einfach / ausschließlich) (**verify**) · Nutzungsumfang (Medium, Gebiet, Dauer) · Ausfallhonorar (**verify**) · Künstlersozialkasse / Künstlersozialabgabe (**verify**) · E-Rechnung.

## Part 16 · FAQ and limits
FAQ: Nutzungsrechte mit 7 % – wann darf ich das? · Wie hoch darf die Anzahlung sein, und muss ich darauf Umsatzsteuer zahlen? · Das Paar sagt ab – was darf ich berechnen? · Hochzeit in Italien – mit deutscher Umsatzsteuer? · Muss ich als Kleinunternehmer Nutzungsrechte anders schreiben? · Was ist die Künstlersozialabgabe und wer zahlt sie?
**Limits:** keine Bildergalerie und kein Bildversand (Bilder liefern Sie wie gewohnt), kein Terminkalender (Modul Termine & Einsatzplanung, geplant), keine Verträge/AGB-Verwaltung, keine Model-Releases, keine ausländischen Steuersätze, keine Berechnung der Künstlersozialabgabe.

## Part 17 · Practice data
Customers: TEST Anna und Ben Beispiel (Privat, Hochzeit) · TEST Agentur Blickpunkt GmbH (Unternehmen Inland, E-Rechnung) · TEST Bäckerei Korn (Unternehmen Inland, Logo-Projekt) · TEST Familie Muster (Privat, Familienshooting).
Practice prices (net): Hochzeit S/M/L 1.600 / 2.400 / 3.200 · Porträt/Business S/M/L 250 / 450 / 650 · Event S/M/L 500 / 900 / 1.400 · Fotografie 120/Std. · Produktfoto 35/Bild · Gestaltung 85/Std. · Bildbearbeitung 15/Bild · Nutzungsrechte 400 pauschal · Abzug 3,50/Stück · Album 180 · Fahrtkosten 0,50/km.

---

## Part 3 · Price table – provisional
Group „Pakete“: **Anlass** (Hochzeit, Porträt/Business, Event) × **Umfang** (S, M, L), unit pauschal, 9 entries. Product photos and design stay single entries (D12). Waits for the price-table decision.

## Part 10 · Module suggestions – provisional
Termine & Einsatzplanung (shooting dates, planned) · Kontakte (M9) · Belege (equipment, travel receipts – main app).

## Part 13 · Dashboard – provisional
Offene Anzahlungen (needs D1) · kommende Termine (needs Termine) · Umsatz · § 19-Zähler (KU).

---

## Prüfliste für die Fachleute (P5, German)

| Nr. | Frage | Fundstelle (Hinweis) |
|---|---|---|
| 1 | **Kernfrage:** Einräumung von Nutzungsrechten an Unternehmen – 7 %? Wann ist sie Hauptleistung, wann Teil einer Fotografie-/Designleistung zu 19 %? Darf eine Rechnung beides getrennt ausweisen? | § 12 Abs. 2 Nr. 7 Buchst. c UStG; Einheitlichkeit der Leistung (UStAE 3.10) |
| 2 | Hochzeits- und Familienfotografie für Privatkunden: einheitlich 19 %, auch wenn Nutzungsrechte erwähnt werden? Abzüge/Alben als Lieferung? | § 12 Abs. 1, Abs. 2 Nr. 7 c UStG |
| 3 | Anzahlung: Umsatzsteuer bei Zahlungseingang (auch ohne Rechnung)? Pflichtangaben der Anzahlungsrechnung? | § 13 Abs. 1 Nr. 1 a S. 4, § 14 Abs. 5 UStG |
| 4 | Schlussrechnung: Abzug der Anzahlungen samt Umsatzsteuer – Form? | § 14 Abs. 5 S. 2 UStG |
| 5 | Ausfallhonorar bei Absage: steuerbares Entgelt oder nicht steuerbarer Schadensersatz? | § 1 Abs. 1 Nr. 1 UStG, BMF-Schreiben zu Stornogebühren |
| 6 | Hochzeit/Event im EU-Ausland für Privatkunden: Ort der Leistung, ausländische Umsatzsteuer? | § 3a Abs. 3 Nr. 3 a UStG |
| 7 | Nutzungsrechte an Unternehmen im EU-Ausland: Reverse Charge, Hinweis, ZM (wie P6) | § 3a Abs. 2, § 13b, § 14a, § 18a UStG |
| 8 | Weiterberechnete Reisekosten: gleicher Steuersatz wie die Leistung (auch bei 7 %-Nutzungsrechten)? | § 10 UStG |
| 9 | Künstlersozialabgabe: kurzer Informationstext für Fotografen/Designer und ihre Firmenkunden | KSVG |
| 10 | Hinweis bei Kleinunternehmern nach der Reform 2025 | § 19 UStG, § 34a UStDV |

---

## Decisions for Claas (P5)

1. Main-app list for P5: **D1 deposit + final invoice (blocks the ship set, = P2 H1)**, D3 printed note per invoice (= P2 H2, P6 I7), D4 per-invoice intro + placeholders, D5 service period (= P6 I1). Agree?
2. Usage rights: **no VAT preset** until expert item 1 is answered (unlike v3, which assumed 7 %). Agree?
3. Units: no „Paket“ unit – packages are „pauschal“ (D11). Agree?
4. Events abroad (Q7) and KSK: information and limit only, no feature. Agree?
