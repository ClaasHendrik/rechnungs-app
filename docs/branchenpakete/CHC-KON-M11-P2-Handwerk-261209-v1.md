# CHC-KON-M11-P2-Handwerk – package P2 „Handwerk (Elektro, Maler & Co.)“, complete

Status: 09.12.2026, v1 · Basis: CHC-KON-M11-IndustryPackages v3, P1 spec v2 (structure and rules), main app **0.9.10 (build 723, branch `claude/eager-ride-0wcwep`)** · From: Claude · **Specs only, no screens.**

**Purpose:** P2 written out in all 17 parts, in Claas's priority order: VAT/legal defaults and text blocks (8, 7) → items, units, Warengruppen (4, 2, 5) → documents (6) → customers and identity (9, 1) → guides, tests, story, glossary, FAQ, practice data (11, 12, 14–17) → provisional: price table (3), modules (10), dashboard (13).

**Shared rules (as P1):** packages are free; no real prices; setup questions decide the defaults; every legal/tax point goes to the experts before publication and is recorded (verification record, Rechtsstand); all UI and package texts German.

**Own decisions:** P2 does **not** reuse P1's content. Units, items, price structure, texts and setup questions come from the craft trades. Section „Decisions for Claas“ at the end lists what is open for P2.

---

## 0. What writing P2 showed (findings, checked against 0.9.10)

| # | Finding | Where | Proposal |
|---|---|---|---|
| H1 | **Partial and final invoices do not exist** (no Abschlagsrechnung, no Schlussrechnung that deducts them) | guide P2-03, TC2 | Main-app gap, **blocks P2 publication** (known since v3) |
| H2 | **No printed note per invoice.** `notes` is internal only; printed texts are global (Einleitung, Schlusstext). P2 needs case-by-case notes: § 35a labour-cost line, retention note for private customers, Freistellungsbescheinigung, Bauabzug | parts 7, 8 | Main-app gap: „Hinweis auf der Rechnung“ per invoice, filled from the package's text blocks. **Shared with P6** |
| H3 | **No service period.** One Leistungsdatum only; craft jobs often run over several days or weeks | part 7, guides | Main-app gap: „Leistungszeitraum von–bis“ (also P6) |
| H4 | **§ 35a labour costs can be computed from the Warengruppe.** Lines in „Arbeitszeit“ and „Anfahrt“ are labour, „Material“ is not. The app could print „Enthaltene Arbeitskosten: … €“ automatically | part 7 TB-07 | Main-app proposal (small, builds on F2). Until then: manual note (H2) |
| H5 | **§ 13b for construction works with the existing rate „Reverse Charge“** and the printed note „Steuerschuldnerschaft des Leistungsempfängers (§13b UStG)“. Correction of v1 use cases: P2-04 is **not** blocked by the app, only by the expert check of conditions and wording | guide P2-04 | Add a customer flag „Bauleistender Unternehmer (§ 13b)“ that suggests the rate on new lines (same mechanism as P6's EU customers, finding I4) |
| H6 | **Time tracking (Zeiten & Projekte) is not built.** Hours are billed from the price table by hand | guide P2-05 | No gap for publication; guide works without the module |
| H7 | **Quotes → invoice exists** (Angebote, own number series AN-…). P2-01 can be recorded today | guide P2-01 | — |
| H8 | **Elektro: photovoltaic installations may have a 0 % rate** (supply and installation for residential buildings, § 12 Abs. 3 UStG since 2023). The app has no 0 % rate with that meaning (ZERO is labelled „steuerfrei (§4 UStG)“, which is a different legal basis) | part 8 V6 | Verify; if confirmed, main-app gap: rate „0 % (§ 12 Abs. 3 UStG)“ with its own note |
| H9 | **Skonto** is common in craft invoices („2 % Skonto bei Zahlung innerhalb 7 Tagen“). Unclear whether the app computes it | part 7 TB-05 | Check in 0.9.10; text block only until then |
| H10 | **Units are complete** in 0.9.10 (Stunde, Stück, m, m², pauschal, km, Tag) | part 2 | — |

---

## Part 8 · VAT and legal defaults – setup questions

### 8.1 Setup questions

| # | Question (German, as shown) | Answer → effect | Default |
|---|---|---|---|
| Q1 | „Sind Sie Kleinunternehmer nach § 19 UStG?“ | Ja → § 19 on, rates ignored. Nein → Q2 | **none** – must be answered (craftsmen with employees are rarely KU) |
| Q2 | (if Nein) „Bitte prüfen Sie die vorgeschlagenen Steuersätze.“ | confirms 8.2 | 19 % for all groups (proposal; confirmed by the experts in the same batch, low risk) |
| Q3 | „Welches Gewerk?“ – Elektro · Maler & Lackierer · Sanitär/Heizung · Tischler · Fliesen · anderes | loads the trade's example items (part 4) | none |
| Q4 | „Arbeiten Sie als Subunternehmer für andere Baufirmen?“ | Ja → customer flag „Bauleistender Unternehmer (§ 13b)“ offered, guide P2-04 shown | Nein |
| Q5 | „Haben Sie Privatkunden (Hausbesitzer, Mieter)?“ | Ja → § 35a labour-cost note and retention note offered (part 7), default payment by transfer | Ja |
| Q6 | „Wie berechnen Sie die Anfahrt?“ – pauschal · nach Zonen · gar nicht | items in part 4 | pauschal |

### 8.2 VAT rate per Warengruppe (only if Q1 = Nein) – expert input

| Group | Items | Proposal | Expert question | Pointer |
|---|---|---|---|---|
| V1 Arbeitszeit | Meister/Geselle/Helfer, Pauschalleistungen | 19 % | confirm | § 12 Abs. 1 UStG |
| V2 Material | Kleinmaterial, Material laut Aufstellung | 19 % | confirm | § 12 Abs. 1 UStG |
| V3 Anfahrt, Entsorgung | Anfahrtspauschale, Entsorgung | 19 % | confirm | — |
| V4 Bauleistung an Bauunternehmer | all lines of such an invoice | Reverse Charge (0 %, note) | conditions (customer itself provides construction services sustainably, proof e.g. USt 1 TG); does painting/electrical work in an existing building count as Bauleistung? | § 13b Abs. 2 Nr. 4, Abs. 5 S. 2 UStG |
| V5 Fremdleistung | subcontractor work billed on | 19 % | confirm | — |
| V6 Photovoltaik (Elektro only) | PV modules + installation for residential buildings | – bitte prüfen – | 0 % since 1.1.2023? conditions, note text | § 12 Abs. 3 UStG |

### 8.3 Mandatory-fields check
Same as P1 (name, address, Steuernummer or USt-IdNr., Leistungsdatum). **Plus for P2:** for work related to a property for a private customer, invoice within six months (reminder in the app?) and a retention note on the invoice – see L4.

### 8.4 Other legal points (FAQ, part 16)

| # | Topic | Expert question | Pointer |
|---|---|---|---|
| L1 | § 13b construction | see V4; wording of the note | § 13b, § 14a Abs. 5 UStG |
| L2 | Partial/final invoices | How the final invoice must show the deducted partial payments and their VAT; contractual basis for partial payments | § 14 Abs. 5 UStG; § 632a BGB |
| L3 | § 35a labour costs | What must the invoice show (labour and travel separate from material, incl. VAT)? Payment by transfer required (no cash)? | § 35a EStG, BMF letter |
| L4 | Private customers, work on a property | Six-month invoicing duty; wording of the note on the customer's two-year retention duty | § 14 Abs. 2 Nr. 1, § 14 Abs. 4 Nr. 9 UStG |
| L5 | Bauabzugsteuer | Business customers withhold 15 % unless a Freistellungsbescheinigung is presented – text for the invoice? | §§ 48, 48b EStG |
| L6 | Kostenvoranschlag | Difference to an Angebot; how far may the final invoice exceed it? | § 649 BGB |
| L7 | E-invoice | From when must a craft business with VAT issue e-invoices to business customers (2027/2028)? KU exempt? | § 14 UStG, BMF letter |
| L8 | § 19 note | wording after the 2025 reform | § 19 UStG, § 34a UStDV |
| L9 | Billing increments | May hours be billed „je angefangene 15 Minuten“? (contract/AGB question) | BGB, AGB law |
| L10 | Photovoltaik 0 % | see V6 | § 12 Abs. 3 UStG |

---

## Part 7 · Text blocks

| ID | Where | Text (German) | Status |
|---|---|---|---|
| TB-01 | Einleitung Rechnung | „Für die ausgeführten Arbeiten erlauben wir uns zu berechnen:“ | free |
| TB-02 | Einleitung Angebot | „Gerne bieten wir Ihnen die folgenden Arbeiten an:“ | free |
| TB-03 | Angebot, Gültigkeit | „Dieses Angebot gilt 30 Tage ab Datum.“ | free |
| TB-04 | Zahlung | „Zahlbar innerhalb von {Tage} Tagen ohne Abzug.“ | free (needs placeholder) |
| TB-05 | Zahlung mit Skonto (optional) | „Bei Zahlung innerhalb von 7 Tagen gewähren wir 2 % Skonto.“ | free; H9 |
| TB-06 | Leistungszeitraum | „Leistungszeitraum: {von} bis {bis}“ | free; needs H3 |
| TB-07 | § 35a (private customers) | „In diesem Rechnungsbetrag sind Arbeits- und Fahrtkosten von {Betrag} € (inkl. USt.) enthalten.“ | **verify** (L3); H2/H4 |
| TB-08 | Aufbewahrung (private customers, property) | „Sie sind gesetzlich verpflichtet, diese Rechnung zwei Jahre lang aufzubewahren.“ | **verify** (L4); H2 |
| TB-09 | § 13b | printed by the app: „Steuerschuldnerschaft des Leistungsempfängers (§13b UStG).“ | **verify** (L1) |
| TB-10 | Freistellung (optional) | „Eine Freistellungsbescheinigung nach § 48b EStG liegt Ihnen vor.“ | **verify** (L5); H2 |
| TB-11 | Abschlagsrechnung | „{n}. Abschlagsrechnung für {Bauvorhaben}, Leistungsstand {Datum}“ | free; needs H1 |
| TB-12 | Schlussrechnung | „Schlussrechnung für {Bauvorhaben}. Bereits gezahlte Abschläge sind abgezogen.“ | **verify** (L2); needs H1 |
| TB-13 | § 19 note | as P1 TB-08 | **verify** (L8) |
| TB-14 | Schlusstext | „Vielen Dank für Ihren Auftrag.“ | free |

---

## Part 2 · Units
Stunde (default for labour) · Stück · m · m² · pauschal · km (only if Q6 = Fahrt nach km, not proposed) · Tag. All exist in 0.9.10. No new units.

## Part 5 · Warengruppen (F2 is done in 0.9.10: „Warengruppe“)
**Arbeitszeit** · **Material** · **Anfahrt** · **Entsorgung** · **Fremdleistung** (+ trade groups, e.g. „Elektroinstallation“, „Malerarbeiten“, as the user likes). Arbeitszeit + Anfahrt = labour share for § 35a (H4).

## Part 4 · Typical items (no prices – „– fehlt –“)

**All trades:**

| Item | Unit | Warengruppe | VAT group | Shown if |
|---|---|---|---|---|
| Arbeitszeit (price table, part 3) | Stunde | Arbeitszeit | V1 | always |
| Anfahrtspauschale | pauschal | Anfahrt | V3 | Q6 pauschal |
| Anfahrt Zone 1–3 | pauschal | Anfahrt | V3 | Q6 Zonen (same mechanism as P1's Lieferzonen) |
| Kleinmaterial | pauschal | Material | V2 | always |
| Material laut Aufstellung | pauschal | Material | V2 | always |
| Entsorgung | pauschal | Entsorgung | V3 | always |
| Fremdleistung | pauschal | Fremdleistung | V5 | always |

**Elektro (Q3):** Steckdose setzen (Stück) · Schalter setzen (Stück) · Leitung verlegen (m) · Sicherungsautomat tauschen (Stück) · FI-Schutzschalter einbauen (Stück) · Leuchte montieren (Stück) · E-Check / Prüfung nach DGUV V3 (pauschal) · Photovoltaik-Anlage (pauschal, V6 – hidden until verified)
**Maler & Lackierer (Q3):** Wand streichen (m²) · Decke streichen (m²) · Abkleben/Abdecken (m) · Spachteln (m²) · Tapezieren (m²) · Lackieren Tür (Stück) · Fassade streichen (m²)
**Sanitär/Heizung, Tischler, Fliesen (Q3):** placeholders – lists to be written with a person from the trade (decision 3).

## Part 6 · Document settings

| Setting | P2 value |
|---|---|
| Angebot | **on** (exists in 0.9.10), first in the order |
| Rechnung, Stornorechnung | on |
| Abschlags-/Schlussrechnung | on once H1 exists |
| Auftrag | optional (job folder), Lieferschein hidden |
| Wiederkehrende Rechnung | hidden (maintenance contracts later) |
| Layout | Vollständiges Layout |
| E-Rechnung | on for business customers (exists) |

## Part 9 · Customer defaults
Steuerstatus „Privatperson (Inland)“ (most common) · Zahlungsart Überweisung (cash breaks § 35a for private customers, L3) · Zahlungsziel 14 Tage · new flag „Bauleistender Unternehmer (§ 13b)“ (H5) · fields stressed: Baustellenadresse (= abweichende Lieferadresse), E-Mail.

## Part 1 · Identity
ID `de.coors.kontor.paket.handwerk` · Name „Handwerk (Elektro, Maler & Co.)“ (decision 1) · short: „Für Handwerksbetriebe: Angebot, Rechnung, Abschläge, Arbeitskosten für Privatkunden und § 13b.“ · G02 · 1.0.0 · Rechtsstand + verification record as P1.

---

## Part 11 · Guides (labels from 0.9.10 where known; checked when recorded)

**P2-01 „Angebot schreiben und in Rechnung umwandeln“** – recordable today
1. Angebote → Neues Angebot. 2. Kunde wählen (TEST Familie Sommer). 3. Aus Katalog: „Wand streichen“ 42 m², „Arbeitszeit Geselle, normal“ 6 Std., Anfahrtspauschale, Kleinmaterial. 4. Angebot speichern, als PDF senden. 5. Kunde sagt zu → Angebot öffnen → „In Rechnung umwandeln“. 6. Leistungsdatum (or period, H3) setzen, Mengen nach Aufmaß anpassen. 7. Rechnung abschließen. Result: invoice with the quote's lines, no retyping.

**P2-02 „Arbeitskosten für Privatkunden ausweisen“** – today with separate lines; automatic line after H4
1. Rechnung an Privatkunden: Arbeitszeit, Anfahrt und Material als eigene Positionen. 2. Warengruppen prüfen (Arbeitszeit / Material). 3. (after H2/H4) Hinweis „Enthaltene Arbeitskosten“ wählen – Betrag kommt von der App. 4. Zahlungsart Überweisung. 5. Abschließen.

**P2-03 „Abschlagsrechnung und Schlussrechnung“** – **blocked by H1**
1. Auftrag/Angebot mit Gesamtsumme. 2. 1. Abschlag über 2.000 € netto. 3. Kunde zahlt. 4. Arbeiten fertig → Schlussrechnung: alle Leistungen, Abschläge mit USt. abgezogen. 5. Restbetrag offen.

**P2-04 „Rechnung mit § 13b an einen Bauunternehmer“** – today with rate „Reverse Charge“; wording verify
1. Kunde TEST Bau GmbH (Unternehmen Inland; after H5: flag „Bauleistender Unternehmer“). 2. Positionen; Steuersatz je Position „Reverse Charge (§13b)“. 3. Vorschau: keine USt., Hinweis „Steuerschuldnerschaft des Leistungsempfängers“. 4. Abschließen, als E-Rechnung senden.

**P2-05 „Stundenzettel abrechnen“** – today, manual
1. Stundenzettel der Woche (Papier) bereitlegen. 2. Neue Rechnung, je Person und Satz eine Position aus der Preistabelle (Meister/Geselle/Helfer × normal/Überstunden). 3. Leistungszeitraum (H3). 4. Abschließen. Later with Zeiten & Projekte: hours are taken over automatically.

**Checklists:** „Vor dem Angebot“ (privat oder Firma? Bauunternehmer → § 13b prüfen; Baustellenadresse) · „Bei Auftragsende“ (Aufmaß vollständig, alle Abschläge erfasst, Schlussrechnung zieht alle ab) · „Privatkunde“ (Arbeitskosten getrennt, Überweisung, Aufbewahrungshinweis).

## Part 12 · Test cases (practice prices, VAT 19 %, KU off)

| TC | Covers | Data | Expected |
|---|---|---|---|
| P2-TC1 | P2-01 | Familie Sommer: Wand streichen 42 m² × 9,50 = 399,00; Geselle 6 Std. × 52,00 = 312,00; Anfahrt 35,00; Kleinmaterial 15,00 | Netto 761,00 · USt. 144,59 · Brutto 905,59; invoice lines = quote lines |
| P2-TC2 | P2-03 (after H1) | Job 5.000,00 netto; 1. Abschlag 2.000,00 netto | Abschlag: 2.380,00 brutto. Schluss: 5.000,00 + 950,00 USt. − Abschlag 2.000,00 + 380,00 USt. = **3.570,00 offen** |
| P2-TC3 | P2-04 | TEST Bau GmbH: Geselle 16 Std. × 52,00 = 832,00; Meister 4 Std. × 65,00 = 260,00; Material 410,00 | 1.502,00 €, **no VAT**, § 13b note printed, e-invoice category AE |

## Part 14 · Story
> Familie Sommer will das Bad streichen und zwei Steckdosen versetzen lassen. Sie schreiben vor Ort das Angebot auf dem Tablet und schicken es als PDF. Nach der Zusage wandeln Sie es mit einem Tipp in die Rechnung um und passen nur die Mengen nach Aufmaß an. Arbeitszeit und Material stehen getrennt, damit die Familie die Arbeitskosten bei der Steuer angeben kann. Für die Bau GmbH arbeiten Sie als Subunternehmer: Dort steht keine Umsatzsteuer auf der Rechnung, sondern der Hinweis, dass der Kunde sie schuldet.

## Part 15 · Glossary
Angebot · Kostenvoranschlag (**verify** L6) · Aufmaß („die tatsächlich ausgeführten Mengen, vor Ort gemessen“) · Regiearbeit / Stundenlohnarbeit · Abschlagsrechnung · Schlussrechnung · Leistungszeitraum · Nachtrag · Subunternehmer · § 13b / Steuerschuldnerschaft des Leistungsempfängers (**verify**) · Freistellungsbescheinigung (**verify**) · Arbeitskosten nach § 35a (**verify**).

## Part 16 · FAQ and limits
FAQ (answers after expert check): Wann gilt § 13b für mich? · Was muss für Privatkunden auf der Rechnung stehen? · Darf der Privatkunde bar zahlen? · Wie hoch dürfen Abschläge sein? · Darf die Rechnung den Kostenvoranschlag übersteigen? · Muss ich E-Rechnungen schreiben? · Darf ich je angefangene Viertelstunde abrechnen?
**Limits:** keine Kalkulationssoftware (keine Materiallisten-Kalkulation), kein Bautagebuch (→ Baustellendoku später), keine Lohnabrechnung, keine Zeiterfassung ohne das Modul Zeiten & Projekte.

## Part 17 · Practice data
Customers: TEST Familie Sommer (privat) · TEST Bau GmbH (Unternehmen, Bauleistender) · TEST Hausverwaltung Ost GmbH (Unternehmen, E-Rechnung).
Practice prices (net): Arbeitszeit Meister 65 / 80 / 95 · Geselle 52 / 65 / 78 · Helfer 38 / 48 / 57 (normal / Überstunden / Wochenende) · Anfahrtspauschale 35,00 · Kleinmaterial 15,00 · Entsorgung 25,00 · Wand streichen 9,50/m² · Decke streichen 11,00/m² · Abkleben 2,20/m · Steckdose setzen 28,00 · Leitung verlegen 12,00/m · Sicherungsautomat tauschen 45,00.

---

## Part 3 · Price table – provisional
Group „Arbeitszeit“: **Tätigkeit** (Meister, Geselle, Helfer, Auszubildender?) × **Zeit** (normal, Überstunden, Wochenende/Feiertag) = 9–12 entries, unit Stunde, Warengruppe Arbeitszeit. Trade items (Wand streichen …) are single entries, not a table. Waits for the price-table decision like P1.

## Part 10 · Module suggestions – provisional
Zeiten & Projekte (hours per Baustelle) · Baustellendoku (photos, report) · Aufträge · Einkauf & Bezugsquellen (material purchasing, M8). Mahnwesen is in the main app since 0.9.x.

## Part 13 · Dashboard – provisional
Offene Angebote (Summe, älter als 14 Tage) · offene Abschläge · Umsatz dieses Monats.

---

## Prüfliste für die Fachleute (P2, German)

| Nr. | Frage | Fundstelle (Hinweis) |
|---|---|---|
| 1 | Regelsteuersatz 19 % für Arbeitszeit, Material, Anfahrt, Entsorgung im Handwerk – Ausnahmen? | § 12 UStG |
| 2 | § 13b bei Bauleistungen: Voraussetzungen beim Kunden, Nachweis (USt 1 TG), zählen Maler- und Elektroarbeiten im Bestand dazu? Wortlaut des Hinweises | § 13b Abs. 2 Nr. 4, Abs. 5; § 14a Abs. 5 UStG |
| 3 | Abschlags- und Schlussrechnung: Pflichtangaben, Abzug der Abschläge samt Umsatzsteuer | § 14 Abs. 5 UStG; § 632a BGB |
| 4 | § 35a EStG: Was muss auf der Rechnung stehen (Arbeits- und Fahrtkosten getrennt, inkl. USt.)? Ist Barzahlung schädlich? Wortlaut des Hinweises | § 35a EStG, BMF-Schreiben |
| 5 | Privatkunden, Leistungen im Zusammenhang mit einem Grundstück: Rechnung binnen sechs Monaten; Wortlaut des Aufbewahrungshinweises | § 14 Abs. 2 Nr. 1, Abs. 4 Nr. 9 UStG |
| 6 | Bauabzugsteuer und Freistellungsbescheinigung: Hinweis auf der Rechnung sinnvoll oder nötig? | §§ 48, 48b EStG |
| 7 | Photovoltaik: 0 % für Lieferung und Installation, Voraussetzungen und Hinweis | § 12 Abs. 3 UStG |
| 8 | Kostenvoranschlag vs. Angebot; zulässige Überschreitung | § 649 BGB |
| 9 | E-Rechnung an Geschäftskunden: ab wann Pflicht für Handwerksbetriebe mit USt.; Kleinunternehmer ausgenommen? | § 14 UStG, BMF-Schreiben |
| 10 | Hinweis bei Kleinunternehmern nach der Reform 2025 | § 19 UStG, § 34a UStDV |
| 11 | Abrechnung „je angefangene 15 Minuten“ zulässig? | BGB, AGB-Recht |

---

## Decisions for Claas (P2)

1. Name and scope: „Handwerk (Elektro, Maler & Co.)“ with trade lists chosen in Q3 – instead of „Elektro-/Malerhandwerk“?
2. Anfahrt: pauschal by default, zones as an option (reusing P1's mechanism)?
3. Trade lists for Sanitär/Heizung, Tischler, Fliesen: write them with someone from the trade (who?), or ship P2 with Elektro and Maler only?
4. Main-app list for P2: **H1 partial/final invoices (blocks)**, **H2 printed note per invoice**, H3 service period, H4 automatic labour-cost line, H5 customer flag § 13b, H8 rate 0 % (§ 12 Abs. 3) after verify, H9 check Skonto. Agree?
5. Price table for labour (Tätigkeit × Zeit) – include „Auszubildender“?
