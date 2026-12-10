# CHC-KON-M11-P3-Garten-Hausmeister – package P3 „Garten & Hausmeister“, complete

Status: 10.12.2026, v1 · Basis: CHC-KON-M11-IndustryPackages v3, P1 spec v2 / P2 / P6 spec v1, P8 spec v1 (same day), main app **0.9.13 (commit „729“ `b905f4a`, branch `claude/eager-ride-0wcwep`)** · From: Claude · **Specs only, no screens.**

**Who it is for (Berufsgruppe G03):** caretaker services (Hausmeisterservice), garden care and winter service, mostly solo or 1–3 people, often Kleinunternehmer. Customers: private homeowners, property managers (Hausverwaltung, WEG), small landlords, businesses. Billing: monthly flat fee per object (often only in the season), winter service per call-out or per season, extra work by the hour, plants and disposal as material.

**Shared rules (as P1):** packages are free; no real prices; setup questions decide the defaults; every legal/tax point goes to the experts before publication and is recorded; all UI and package texts German. **Own content:** P3 shares main-app gaps with P8 (recurring invoices, period, units, § 35a) but has its own items, questions and texts. Garden **construction** (Pflasterarbeiten, Neuanlage) is out of scope for v1 – it is construction work (§ 13b question, partial invoices = P2).

---

## 0. What writing P3 showed (findings, checked against 0.9.13 / „729“)

| # | Finding | Where | Proposal |
|---|---|---|---|
| G1 | **No recurring invoices** (= P8 R1). P3 needs more than P8: **seasonal** contracts (garden care April–October, winter service November–March) – the recurring rule must allow „only in these months“ | P3-01 | Main-app gap, **blocks the P3 ship set**; requirement for the M12 spec |
| G2 | **Units „Monat“ and „Einsatz“ missing** (= P8 R3). „m³“ for green waste exists | part 2 | Add both (tiny) |
| G3 | **No service period** (= P6 I1, P8 R2) – monthly fee and „Winterdienst Dezember“ | P3-01, P3-04 | Shared gap |
| G4 | **§ 35a labour share** for private customers (household services and craftsman services) and for property managers (tenants) – no printed note, no automatic line (= P2 H2/H4, P8 R5) | P3-03 | Shared gap; workaround today: material/disposal as separate lines, labour share in the description |
| G5 | **Photos as proof** of extra work (before/after) cannot be attached to an outgoing invoice; Baustellendoku (M10) not built | P3-02 | Later (M10 or ZUGFeRD attachment, = P6 I8); until then photos go by e-mail separately |
| G6 | **Winter-service call-outs** (date, time, what was done) can be listed as invoice lines today – one line per call-out with the date in the description | P3-04 | — (works today) |
| G7 | **Plants 7 % + planting 19 % on one invoice** work today (rate per line) – whether the split is right is an expert question | P3-05 | No app gap; verify (V3) |
| G8 | **Trade-law boundary for caretakers:** work that belongs to a licensed craft (e.g. electrical work, plumbing) may not be offered as a caretaker service; only simple tasks („einfache Tätigkeiten“). The package must not suggest such items | part 4, FAQ | Content rule: items limited to simple tasks; expert question (Handwerksrecht) |
| G9 | **SEPA direct debit** for monthly fees (= P8 R8) | P3-01 | Shared gap |
| G10 | **Garden construction is § 13b territory** when done for a construction firm; care work is not (verify). v1 leaves construction out | part 8 V4 | Limit for v1; later as an option with P2's mechanism |
| G11 | **E-invoice output exists** – P3-03 to property managers recordable today | P3-03 | — |
| G12 | **v3 price table „Leistung × Fläche (klein/mittel/groß)“** is too vague to price: lawns are priced per m², hedges per hour or metre, care per hour. Proposal: hourly rates (Tätigkeit × Zeit) + single items with their own unit | part 3 | Decision 2 |

---

## Part 8 · VAT and legal defaults – setup questions

### 8.1 Setup questions

| # | Question (German) | Answer → effect | Default |
|---|---|---|---|
| Q1 | „Sind Sie Kleinunternehmer nach § 19 UStG?“ | Ja → § 19 on. Nein → Q2 | **none** (many caretakers are KU – must be answered) |
| Q2 | (if Nein) „Bitte prüfen Sie die vorgeschlagenen Steuersätze.“ | confirms 8.2 | 19 %; plants „– bitte prüfen –“ |
| Q3 | „Was bieten Sie an?“ (several) – Gartenpflege · Hausmeisterdienste · Winterdienst · Pflanzen liefern und setzen | items of part 4, guides | first three ticked |
| Q4 | „Für wen arbeiten Sie?“ (several) – Privatkunden · Hausverwaltungen/Vermieter · Firmen | customer defaults, § 35a texts, e-invoice | first two ticked |
| Q5 | „Haben Sie Verträge mit einer festen Monats- oder Saisonpauschale?“ | Ja → guide P3-01, TB-01 (after G1) | Ja |
| Q6 | „Ziehen Sie Beträge per Lastschrift ein?“ | Ja → TB-05 (after G9) | Nein |

### 8.2 VAT per case (only if Q1 = Nein) – expert input

| Case | Proposal | Expert question | Pointer |
|---|---|---|---|
| V1 Garten-, Hausmeister-, Winterdienstleistungen | 19 % | confirm | § 12 Abs. 1 UStG |
| V2 Grünschnitt-Entsorgung, Streumittel, Material | 19 % | confirm | — |
| V3 Pflanzen liefern (und einpflanzen) | **– bitte prüfen –** (7 % for plants?) | Plants 7 % and planting 19 % as separate supplies, or one 19 % service? | § 12 Abs. 2 Nr. 1, Anlage 2 UStG; single supply |
| V4 Gartenbau für eine Baufirma (later) | Reverse Charge? | when is garden/landscape work construction work under § 13b? | § 13b Abs. 2 Nr. 4 UStG |

### 8.3 Mandatory-fields check
As P1. **Plus P3:** contract invoice with Leistungszeitraum (after G3) and object address (abweichende Lieferadresse) when it differs from the billing address; winter-service invoice: each call-out with its date.

### 8.4 Other legal points (FAQ)

| # | Topic | Expert question | Pointer |
|---|---|---|---|
| L1 | § 35a household services / craftsman services | Which P3 services count as household services, which as craftsman services? Invoice content (labour incl. VAT separate from material/disposal), transfer required? Winter service on the public pavement in front of the house? | § 35a Abs. 2, 3, 5 EStG, BMF letter |
| L2 | Trade law | Which caretaker tasks are „einfache Tätigkeiten“ without a craft registration; where is the line (small repairs)? | § 1 HwO, Anlage A HwO |
| L3 | Leistungszeitraum / season | „Winterdienst 01.12.–31.12.2026“ and a seasonal fee: enough as time of supply? | § 14 Abs. 4 Nr. 6 UStG |
| L4 | E-Rechnung | as P6 item 1; WEG and private landlords as recipients? | § 14 UStG, § 27 Abs. 38 UStG |
| L5 | § 19 note | wording after the 2025 reform | § 19 UStG, § 34a UStDV |

---

## Part 7 · Text blocks

| ID | Where | Text (German) | Status |
|---|---|---|---|
| TB-01 | Einleitung (Vertrag) | „Wir berechnen Ihnen die vereinbarte Pauschale für das Objekt {Objekt}, {Monat}:“ | free; needs G1/G3 + placeholders |
| TB-02 | Einleitung (Winterdienst) | „Winterdienst im {Monat} – Einsätze laut Aufstellung:“ | free; needs placeholders |
| TB-03 | Zusatzarbeit | „Zusätzliche Arbeiten nach Ihrem Auftrag vom {Datum}. Fotos vorher/nachher haben wir Ihnen per E-Mail gesendet.“ | free |
| TB-04 | Zahlung | „Zahlbar innerhalb von {Tage} Tagen ohne Abzug.“ | free |
| TB-05 | Lastschrift | as P8 TB-05 | free; needs G9 |
| TB-06 | § 35a | „In diesem Betrag sind Arbeitskosten von {Betrag} € (inkl. USt.) enthalten.“ | **verify** (L1); needs G4 |
| TB-07 | § 19 note | as P1 | **verify** (L5) |
| TB-08 | Saisonende | „Mit dieser Rechnung endet die Gartensaison {Jahr}. Wir melden uns im März für die neue Saison.“ | free |
| TB-09 | Schlusstext | „Vielen Dank für Ihren Auftrag.“ | free |

## Part 2 · Units
Stunde (default) · **Monat (new, G2)** · **Einsatz (new, G2)** · m² (lawn) · m (hedge, linear metre) · m³ (green waste) · Sack (grit) · Stück (plants) · pauschal · km.

## Part 5 · Warengruppen
Gartenpflege · Hausmeisterdienst · Winterdienst · Pflanzen & Material · Entsorgung. (Pflanzen & Material and Entsorgung separate because of V3 and § 35a.)

## Part 4 · Typical items (no prices)

| Item | Unit | Warengruppe | Case | Shown if |
|---|---|---|---|---|
| Stundensätze (price table, part 3) | Stunde | Gartenpflege / Hausmeisterdienst | V1 | always |
| Monatspauschale Objektbetreuung (one per object) | Monat | Hausmeisterdienst | V1 | Q5 Ja |
| Monatspauschale Gartenpflege (Saison) | Monat | Gartenpflege | V1 | Q5 Ja + Q3 Garten |
| Rasenmähen | m² | Gartenpflege | V1 | Q3 Garten |
| Heckenschnitt | Stunde | Gartenpflege | V1 | Q3 Garten |
| Laub entfernen | Stunde | Gartenpflege | V1 | Q3 Garten |
| Winterdienst je Einsatz | Einsatz | Winterdienst | V1 | Q3 Winter |
| Winterdienst Saisonpauschale | pauschal | Winterdienst | V1 | Q3 Winter |
| Streumittel | Sack | Pflanzen & Material | V2 | Q3 Winter |
| Kleinreparatur (einfache Tätigkeiten) | Stunde | Hausmeisterdienst | V1 | Q3 Hausmeister |
| Grünschnitt-Entsorgung | m³ | Entsorgung | V2 | Q3 Garten |
| Pflanzen | Stück | Pflanzen & Material | V3 | Q3 Pflanzen |
| Pflanzarbeiten | Stunde | Gartenpflege | V1 | Q3 Pflanzen |
| Maschineneinsatz (Vertikutierer, Häcksler) | Stunde | Gartenpflege | V1 | Q3 Garten |
| Anfahrt | pauschal | Hausmeisterdienst | V1 | always |

## Part 6 · Document settings
Angebot on · Rechnung, Storno on · **Wiederkehrende Rechnung on (core; after G1, with season months)** · Auftrag/Lieferschein hidden · Abschlag/Schluss hidden (garden construction out of scope) · E-Rechnung on for property managers and firms · Layout Vollständiges Layout.

## Part 9 · Customer defaults
Steuerstatus „Privatperson (Inland)“ (Q4 Privatkunden) or „Unternehmen (Inland)“ (Hausverwaltungen/Firmen only) · Zahlungsart Überweisung (cash breaks § 35a, L1) · Zahlungsziel 14 Tage · fields stressed: Objektadresse (abweichende Lieferadresse), E-Mail, Ansprechpartner bei der Hausverwaltung.

## Part 1 · Identity
ID `de.coors.kontor.paket.garten-hausmeister` · „Garten & Hausmeister“ · short: „Für Hausmeister- und Gartendienste: Monats- und Saisonpauschalen, Winterdienst, Arbeitskosten für Privatkunden und Hausverwaltungen.“ · Berufsgruppe G03 · 1.0.0 · Rechtsstand + verification record.

---

## Part 11 · Guides

**P3-01 „Vertrag mit Monatspauschale anlegen“** – blocked by G1 (+ G2, G3)
1. Kunde TEST Hausverwaltung Ost GmbH, Objekt Lindenweg 4. 2. „Wiederkehrende Rechnung“: Monatspauschale Objektbetreuung, monatlich, ab Januar; Gartenpflege nur April–Oktober. 3. Am Monatsende liegt der Entwurf bereit. 4. Prüfen, abschließen, als E-Rechnung senden.

**P3-02 „Zusatzarbeit abrechnen“** – today (photos separately, G5)
1. Neue Rechnung, Kunde, Objektadresse. 2. Laub entfernen 3 Std., Grünschnitt-Entsorgung 2 m³. 3. Text TB-03. 4. Abschließen, senden; Fotos per E-Mail.

**P3-03 „Rechnung an Privatkunden mit Arbeitskosten“** – works in part (G4)
1. Kunde TEST Familie Muster (Privatperson). 2. Heckenschnitt 5 Std. 3. Grünschnitt-Entsorgung als eigene Position. 4. Arbeitskosten für § 35a angeben (after G4 automatisch; heute in der Beschreibung). 5. Zahlung per Überweisung.

**P3-04 „Winterdienst-Einsätze des Monats abrechnen“** – today (period: G3)
1. Neue Rechnung, Kunde TEST Hausverwaltung Ost GmbH, Objektadresse. 2. Je Einsatz eine Position „Winterdienst je Einsatz“, Beschreibung: Datum, Uhrzeit, geräumt/gestreut. 3. Streumittel in Sack. 4. Abschließen.

**P3-05 „Pflanzen liefern und einsetzen“** – today technically; rates wait for V3
1. Neue Rechnung, Privatkunde. 2. Pflanzen 3 Stück (Steuersatz laut Prüfung). 3. Pflanzarbeiten 2 Std. (19 %). 4. Vorschau: zwei Steuersätze getrennt ausgewiesen. 5. Abschließen.

**Later:** P3-06 E-Rechnung an eine Hausverwaltung mit mehreren Objekten (today) · P3-07 Lastschrift (G9) · P3-08 Fotos als Nachweis (G5) · P3-09 Saisonpauschale Winterdienst (after G1) · P3-10 Gartenbau für Baufirma (§ 13b, after V4 and P2 mechanism).

**Checklists:** „Neues Objekt“ (Objektadresse, Ansprechpartner, Leistungen und Turnus, Saisonmonate, Zahlungsweg) · „Monatsende“ (Verträge abgerechnet, Winterdienst-Einsätze erfasst, Zusatzarbeiten) · „Saisonwechsel“ (Gartenverträge pausieren/aufnehmen, Winterdienst-Verträge, Preise prüfen) · „Privatkunde“ (Arbeitskosten getrennt, Überweisung).

## Part 12 · Test cases (practice prices, 19 %)

| TC | Covers | Data | Expected |
|---|---|---|---|
| P3-TC1 | P3-01 | TEST Hausverwaltung Ost GmbH, Lindenweg 4: Objektbetreuung 220,00 / Monat; Gartenpflege 150,00 / Monat April–Oktober | November draft: 220,00 netto, 41,80 USt., **261,80** brutto (no garden line); May draft: 370,00 / 70,30 / **440,30** (after G1) |
| P3-TC2 | P3-04 | Winterdienst Dezember: 4 Einsätze × 45,00 + Streumittel 2 Sack × 9,00 | Netto 198,00 · USt. 37,62 · Brutto 235,62 |
| P3-TC3 | P3-03 | TEST Familie Muster: Heckenschnitt 5 Std. × 42,00 + Grünschnitt-Entsorgung 1 m³ × 35,00 | Netto 245,00 · USt. 46,55 · Brutto 291,55 · Arbeitskosten 249,90 inkl. USt. (after G4) |
| P3-TC4 | P3-05 | Pflanzen 3 × 24,00 (7 % if V3 confirms) + Pflanzarbeiten 2 Std. × 42,00 (19 %) | Netto 156,00 · USt. 5,04 + 15,96 = 21,00 · Brutto 177,00 |

## Part 14 · Story
> Für die Hausverwaltung laufen die Objekte jeden Monat als Entwurf auf – die Gartenpflege nur von April bis Oktober, der Winterdienst nur im Winter. Nach einer Frostnacht tragen Sie den Einsatz mit Datum ein; am Monatsende ist die Winterdienst-Rechnung fertig. Familie Muster bekommt ihre Rechnung für den Heckenschnitt mit den Arbeitskosten, die sie in der Steuererklärung angeben kann.

## Part 15 · Glossary
Objektbetreuung · Monatspauschale / Saisonpauschale · Winterdienst, Einsatz · Grünschnitt · Haushaltsnahe Dienstleistung / Handwerkerleistung (§ 35a) (**verify**) · Hausverwaltung / WEG · Verkehrssicherungspflicht („Pflicht, Wege sicher zu halten – z. B. im Winter räumen und streuen“) · einfache Tätigkeiten (Handwerksrecht, **verify**).

## Part 16 · FAQ and limits
FAQ: Welche Arbeiten kann mein Kunde nach § 35a absetzen? · Darf ich als Hausmeister kleine Reparaturen machen? · Pflanzen mit 7 %? · Winterdienst auf dem Gehweg vor dem Haus – zählt das für § 35a? · Muss ich ab 2027 E-Rechnungen schreiben? · Darf der Privatkunde bar zahlen?
**Limits:** kein Einsatzplan für Winterdienst-Touren (Modul Termine, geplant), kein Räumprotokoll mit Uhrzeit für die Haftung (nur in der Rechnungsbeschreibung), keine Fotos an der Rechnung (G5), kein Gartenbau mit Abschlagsrechnungen in v1, keine handwerklichen Arbeiten, für die eine Eintragung nötig ist.

## Part 17 · Practice data
Customers: TEST Hausverwaltung Ost GmbH (Unternehmen Inland, Objekte Lindenweg 4, Birkenallee 9 – shared with P8 on purpose) · TEST Familie Muster (Privat) · TEST Autohaus Weber (Unternehmen Inland, Winterdienst) · TEST Herr Beispiel (Privat, Vermieter).
Practice prices (net): Gartenpflege 42,00 / 52,00 · Hausmeisterdienst 38,00 / 48,00 (werktags / Wochenende, per hour) · Objektbetreuung 220,00 / Monat · Gartenpflege Saison 150,00 / Monat · Rasenmähen 0,25 / m² · Winterdienst 45,00 / Einsatz · Saisonpauschale Winterdienst 600,00 · Streumittel 9,00 / Sack · Grünschnitt 35,00 / m³ · Pflanzen 24,00 / Stück · Maschineneinsatz 25,00 / Std. · Anfahrt 12,00.

---

## Part 3 · Price table – provisional
Group „Stundensätze“: **Tätigkeit** (Gartenpflege, Hausmeisterdienst) × **Zeit** (werktags, Wochenende/Feiertag), unit Stunde, 4 entries. Lawn (m²), winter service (Einsatz), monthly fees stay single items (G12). Waits for the price-table decision.

## Part 10 · Module suggestions – provisional
Termine & Einsatzplanung (tours, winter call-outs) · Zeiten & Projekte (hours per object) · Baustellendoku/Fotos (M10, G5) · Belege (fuel, plants – main app).

## Part 13 · Dashboard – provisional
Fällige Vertragsrechnungen (needs G1) · Winterdienst-Einsätze diesen Monat · offene Zahlungen · § 19-Zähler (KU).

---

## Prüfliste für die Fachleute (P3, German)

| Nr. | Frage | Fundstelle (Hinweis) |
|---|---|---|
| 1 | § 35a EStG: Welche Leistungen sind haushaltsnahe Dienstleistungen, welche Handwerkerleistungen (Gartenpflege, Hausmeister, Winterdienst, Kleinreparatur)? Pflichtangaben auf der Rechnung, unbare Zahlung | § 35a Abs. 2, 3, 5 EStG, BMF-Schreiben |
| 2 | Winterdienst auf dem öffentlichen Gehweg vor dem Grundstück: begünstigt nach § 35a? | § 35a EStG, BMF-Schreiben |
| 3 | Pflanzen liefern und einsetzen: zwei Leistungen (7 % / 19 %) oder eine einheitliche Leistung zu 19 %? | § 12 Abs. 2 Nr. 1, Anlage 2 UStG; Einheitlichkeit der Leistung |
| 4 | Handwerksrecht: Welche Hausmeistertätigkeiten sind ohne Eintragung erlaubt (einfache Tätigkeiten), wo ist die Grenze? | § 1 HwO, Anlage A HwO |
| 5 | Gartenbau/Pflasterarbeiten für eine Baufirma: Bauleistung nach § 13b? Reine Pflege? | § 13b Abs. 2 Nr. 4 UStG |
| 6 | Leistungszeitraum „01.12.–31.12.2026“ für Monats- und Saisonpauschalen ausreichend? | § 14 Abs. 4 Nr. 6 UStG |
| 7 | E-Rechnung: WEG und private Vermieter als Empfänger? Wer muss ab 2027/2028 ausstellen? | § 14 UStG, § 27 Abs. 38 UStG |
| 8 | Hinweis bei Kleinunternehmern nach der Reform 2025 | § 19 UStG, § 34a UStDV |

---

## Decisions for Claas (P3)

1. Recurring invoices (M12) must support **season months** (G1). Into the M12 spec?
2. Price table: hourly rates (Tätigkeit × Zeit) instead of v3's „Leistung × Fläche“ (G12). Agree?
3. Garden **construction** out of scope for v1 (G10); the package says so. Agree?
4. Trade-law boundary (G8): the package offers only „einfache Tätigkeiten“ and an FAQ entry; expert item 4 is a trade-law question, not tax – who answers it (Handwerkskammer?)?
