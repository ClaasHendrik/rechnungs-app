# CHC-KON-M11-P6-IT-Beratung – package P6 „IT & Beratung“, complete

Status: 09.12.2026, v1 · Basis: CHC-KON-M11-IndustryPackages v3, P1 spec v2 (structure and rules), main app **0.9.10 (build 723, branch `claude/eager-ride-0wcwep`)** · From: Claude · **Specs only, no screens.**

**Who it is for:** freelancers and small firms (1–3 people) in IT and consulting: developers, IT support, consultants, trainers. Mostly business customers, some in other EU countries or outside the EU, sometimes public bodies. Billing by hour or day, monthly; retainers. (Not P5 – photographers and designers are a separate package.)

**Shared rules (as P1):** packages are free; no real prices; setup questions decide the defaults; every legal/tax point goes to the experts before publication and is recorded; all UI and package texts German. **Own decisions:** nothing is taken over from P1/P2 – units, items, texts and questions come from this trade.

---

## 0. What writing P6 showed (findings, checked against 0.9.10)

| # | Finding | Where | Proposal |
|---|---|---|---|
| I1 | **No service period.** Monthly billing needs „Leistungszeitraum 01.11.–30.11.“; the app has one Leistungsdatum. P6's main use case depends on it | P6-01, TB-01 | Main-app gap (shared with P2, H3) – **blocks the P6 ship set** |
| I2 | **No recurring invoices.** Retainers (monthly flat fee) are a core P6 case; M12 is decided as main app but not built | P6-04 | Main-app gap – blocks guide P6-04 |
| I3 | **Unit „Monat“ is missing** (retainer, hosting, maintenance). 0.9.10 has Stunde and Tag | part 2 | Add „Monat“ to the unit seeds (tiny) |
| I4 | **Customer status „EU-Unternehmen“ does not suggest Reverse Charge** on new lines. The user must pick the rate on each line – easy to get wrong | P6-03 | Main-app gap: tax status → rate suggestion (also P2's § 13b flag, H5) |
| I5 | **The customer's USt-IdNr. is not printed on the PDF** (only the own one; the customer's goes into the ZUGFeRD XML). For EU reverse charge both VAT IDs are expected on the invoice (verify § 14a Abs. 1) | P6-03 | Main-app gap: print the customer's USt-IdNr. when the status is EU-Unternehmen (or always when filled) |
| I6 | **No correct treatment for customers outside the EU.** The only 0 % rates are „steuerfrei (§4 UStG)“ (a different legal basis) and Reverse Charge (EU wording). A B2B service to Switzerland/UK/US is „nicht im Inland steuerbar“ (verify) | P6-09 | Main-app gap: rate/note „nicht im Inland steuerbar“ after verify |
| I7 | **No printed note per invoice** (same as P2 H2) – needed for „Stundenaufstellung siehe Anlage“, contract references, project numbers | part 7 | Shared gap |
| I8 | **No time sheet attachment** to an outgoing invoice. Customers often expect a Stundenaufstellung; ZUGFeRD can carry attachments | P6-01 | Later: attach a PDF/CSV; until then print hours as lines with descriptions |
| I9 | **E-invoice output exists** (ZUGFeRD EN 16931; XRechnung when a Leitweg-ID is set) – P6-02 and P6-08 can be recorded today | P6-02/08 | — |
| I10 | **Mahnwesen exists** (Zahlungserinnerung → 1. → 2. Mahnung, fees) – P6-05 can be recorded today | P6-05 | — |
| I11 | **EU private customers with digital services** (software, SaaS, online courses): VAT of the customer's country via OSS above a threshold (verify). The app cannot do foreign VAT rates | part 8, FAQ | Limit: package says so and points to the tax advisor; no feature |

---

## Part 8 · VAT and legal defaults – setup questions

### 8.1 Setup questions

| # | Question (German) | Answer → effect | Default |
|---|---|---|---|
| Q1 | „Sind Sie Kleinunternehmer nach § 19 UStG?“ | Ja → § 19 on. Nein → Q2 | **none** (many freelancers are KU – must be answered) |
| Q2 | (if Nein) „Bitte prüfen Sie die vorgeschlagenen Steuersätze.“ | confirms 8.2 | 19 % domestic (proposal, confirmed in the expert batch) |
| Q3 | „Haben Sie Geschäftskunden im EU-Ausland?“ | Ja → guide P6-03, VAT-ID check on customers, ZM checklist | Nein |
| Q4 | „Haben Sie Kunden außerhalb der EU?“ | Ja → guide P6-09 (after I6) | Nein |
| Q5 | „Arbeiten Sie für Behörden oder öffentliche Auftraggeber?“ | Ja → Leitweg-ID field stressed, guide P6-08 (XRechnung) | Nein |
| Q6 | „Wie rechnen Sie meistens ab?“ – nach Stunden · nach Tagessätzen · monatliche Pauschale · Festpreis | default items and guides | nach Stunden |
| Q7 | „Verkaufen Sie digitale Produkte an Privatkunden im EU-Ausland (Software, Online-Kurse)?“ | Ja → note: „Dafür gelten besondere Regeln (OSS). Bitte mit der Steuerberatung klären.“ | Nein |

### 8.2 VAT per case (only if Q1 = Nein) – expert input

| Case | Proposal | Expert question | Pointer |
|---|---|---|---|
| V1 Services to German customers | 19 % | confirm | § 12 Abs. 1 UStG |
| V2 Services to business customers in the EU | Reverse Charge, note, both VAT IDs, ZM | note wording, required fields, ZM duty | § 3a Abs. 2, § 13b Abs. 1, § 14a Abs. 1, § 18a UStG |
| V3 Services to business customers outside the EU | – bitte prüfen – („nicht im Inland steuerbar“?) | treatment and note | § 3a Abs. 2 UStG |
| V4 Digital services to EU private customers | – bitte prüfen – (OSS) | thresholds; can a small business stay with German VAT? | § 3a Abs. 5, § 18j UStG |
| V5 Schulung/Training | 19 % (proposal) | exemption possible for certified training (§ 4 Nr. 21)? | § 4 Nr. 21 UStG |
| V6 Licence resale | 19 % | confirm | — |
| V7 Travel costs re-billed | 19 % on the re-billed amount | confirm that re-billed costs are part of the fee (not a pass-through) | § 10 UStG |

### 8.3 Mandatory-fields check
As P1. **Plus P6:** for an EU reverse-charge invoice, the customer's USt-IdNr. must be filled (the app already checks the format, CustomersScreen) and printed (I5). For public bodies, Leitweg-ID filled.

### 8.4 Other legal points (FAQ)

| # | Topic | Expert question | Pointer |
|---|---|---|---|
| L1 | E-invoice timeline | Which businesses must issue e-invoices to German businesses from 1.1.2027, which from 1.1.2028? KU exempt? **Urgent – takes effect in three weeks** | § 14 UStG, § 27 Abs. 38 UStG, BMF letter |
| L2 | Public bodies | XRechnung duty and Leitweg-ID for federal/state authorities | E-Rechnungsverordnung (federal), state rules |
| L3 | Service period | Is „Leistungszeitraum 01.11.–30.11.2026“ enough as the time of supply? | § 14 Abs. 4 Nr. 6 UStG |
| L4 | Time sheet | Must a time sheet referred to on the invoice be retained as part of the invoice? | § 14 Abs. 4, § 14b UStG, GoBD |
| L5 | § 19 note | wording after the 2025 reform | § 19 UStG, § 34a UStDV |
| L6 | Small-amount invoices ≤ 250 € | as P1 | § 33 UStDV |

---

## Part 7 · Text blocks

| ID | Where | Text (German) | Status |
|---|---|---|---|
| TB-01 | Einleitung (Stunden) | „Für die im Zeitraum {von} bis {bis} erbrachten Leistungen berechne ich:“ | free; needs I1 + placeholders |
| TB-02 | Einleitung (Projekt) | „Für das Projekt {Projekt} berechne ich gemäß Angebot {Angebotsnr.}:“ | free; needs I7 |
| TB-03 | Retainer | „Monatliche Pauschale gemäß Vereinbarung vom {Datum} für {Monat}.“ | free; needs I2 |
| TB-04 | Zahlung | „Zahlbar innerhalb von {Tage} Tagen ohne Abzug.“ | free |
| TB-05 | Stundenaufstellung | „Die Stundenaufstellung ist Teil dieser Rechnung.“ / „… siehe Anlage.“ | **verify** (L4); I7/I8 |
| TB-06 | Reverse Charge EU | printed by the app: „Steuerschuldnerschaft des Leistungsempfängers (§13b UStG).“ (+ both VAT IDs, I5) | **verify** (V2) |
| TB-07 | Nicht-EU | „Nicht im Inland steuerbare Leistung.“ (draft) | **verify** (V3); needs I6 |
| TB-08 | § 19 note | as P1 | **verify** (L5) |
| TB-09 | Angebot Gültigkeit | „Dieses Angebot gilt 30 Tage.“ | free |
| TB-10 | Schlusstext | „Vielen Dank für die gute Zusammenarbeit.“ | free |

## Part 2 · Units
Stunde (default) · Tag · **Monat (new, I3)** · pauschal · km · Stück (licences).

## Part 5 · Warengruppen
Beratung & Entwicklung · Support · Schulung · Reisekosten · Lizenzen. („Schulung“ separate because of V5.)

## Part 4 · Typical items (no prices)

| Item | Unit | Warengruppe | Case | Shown if |
|---|---|---|---|---|
| Stundensätze (price table, part 3) | Stunde | Beratung & Entwicklung / Support | V1 | Q6 Stunden |
| Tagessatz Beratung | Tag | Beratung & Entwicklung | V1 | Q6 Tagessätze |
| Tagessatz Entwicklung | Tag | Beratung & Entwicklung | V1 | Q6 Tagessätze |
| Schulung (Tag) | Tag | Schulung | V5 | always |
| Monatliche Pauschale (Retainer) | Monat | Support | V1 | Q6 Pauschale |
| Festpreis Projekt | pauschal | Beratung & Entwicklung | V1 | Q6 Festpreis |
| Fahrtkosten | km | Reisekosten | V7 | always |
| Reisezeit | Stunde | Reisekosten | V7 | always |
| Übernachtung | Stück | Reisekosten | V7 | always |
| Spesen | pauschal | Reisekosten | V7 | always |
| Softwarelizenz (Weiterberechnung) | Stück | Lizenzen | V6 | always |

## Part 6 · Document settings
Angebot on (projects) · Rechnung, Storno on · Wiederkehrende Rechnung **on** once I2 exists · Abschlag/Schluss later (fixed-price projects) · Auftrag/Lieferschein hidden · E-Rechnung **on by default** (mostly B2B) · Layout Vollständiges Layout.

## Part 9 · Customer defaults
Steuerstatus **„Unternehmen (Inland)“** (unlike P1/P2) · Zahlungsart Überweisung · 14 Tage · fields stressed: E-Mail for invoices, USt-IdNr. (EU), Leitweg-ID (public bodies, exists as `buyerReference`), contact person.

## Part 1 · Identity
ID `de.coors.kontor.paket.it-beratung` · „IT & Beratung“ · short: „Für IT-Dienstleister, Entwickler und Berater: Stunden und Tagessätze, E-Rechnung, Kunden im EU-Ausland.“ · G06 · 1.0.0 · Rechtsstand + verification record.

---

## Part 11 · Guides

**P6-01 „Stunden des Monats abrechnen“** – needs I1 (service period); otherwise today
1. Neue Rechnung, Kunde TEST Kanzlei Nord GmbH. 2. Leistungszeitraum 01.11.–30.11. (I1). 3. Aus Katalog „Support, Standard“, Menge 23 Std.; Beschreibung: Stichworte der Tätigkeiten. 4. Vorschau prüfen. 5. Abschließen, als E-Rechnung senden.

**P6-02 „E-Rechnung an Geschäftskunden“** – today
1. Kunde: Unternehmen (Inland), E-Mail hinterlegt. 2. Rechnung abschließen. 3. Vorschau zeigt „Wird als E-Rechnung ausgegeben (ZUGFeRD, EN 16931)“. 4. Per E-Mail senden: PDF mit eingebetteter XML. 5. Was der Kunde bekommt, kurz erklärt.

**P6-03 „Rechnung an EU-Kunden (Reverse Charge)“** – today in part (I4, I5)
1. Kunde anlegen: Steuerstatus „Unternehmen (EU, Reverse-Charge mit USt-IdNr.)“, USt-IdNr. eintragen (Formatprüfung). 2. Neue Rechnung, Positionen. 3. Je Position Steuersatz „Reverse Charge“ (after I4: automatisch vorgeschlagen). 4. Vorschau: keine USt., Hinweis, beide USt-IdNr. (after I5). 5. Abschließen. 6. Checkliste: Rechnung für die Zusammenfassende Meldung vormerken.

**P6-04 „Monatlicher Retainer“** – blocked by I2 (+ I3)
1. Kunde wählen → „Wiederkehrende Rechnung“: Monatliche Pauschale, monatlich am 1., ab Januar. 2. Am Fälligkeitstag erscheint ein Entwurf. 3. Prüfen, ein Tipp: abschließen und senden.

**P6-05 „Zahlungserinnerung Stufe 1“** – today
1. Rechnung ist 14 Tage überfällig (Liste „Offen“). 2. Rechnung öffnen → Karte „Zahlungserinnerung & Mahnung“. 3. Zahlungserinnerung erstellen (ohne Gebühr), neue Frist. 4. Per E-Mail senden. 5. Zahlung kommt → erfassen, Erinnerung erledigt.

**Later:** P6-06 Reisekosten weiterberechnen (today) · P6-07 Lizenzen weiterberechnen (today) · P6-08 Rechnung an Behörde mit Leitweg-ID (today, XRechnung) · P6-09 Kunde außerhalb der EU (after I6 + verify) · P6-10 Festpreis mit Anzahlung (after partial invoices, P2 H1) · P6-11 Stunden aus Zeiten & Projekte (module).

**Checklists:** „Neuer Geschäftskunde“ (vollständiger Firmenname, Anschrift, E-Mail für Rechnungen, USt-IdNr. bei EU-Kunden, Leitweg-ID bei Behörden) · „Monatsende“ (alle Stunden abgerechnet, Retainer-Entwürfe geprüft, Erinnerungen) · „Quartalsende“ (Reverse-Charge-Rechnungen für die ZM zusammenstellen – die App meldet nichts selbst).

## Part 12 · Test cases (practice prices, 19 %)

| TC | Covers | Data | Expected |
|---|---|---|---|
| P6-TC1 | P6-01/02 | Kanzlei Nord GmbH: Support Standard 23 Std. × 95,00 | Netto 2.185,00 · USt. 415,15 · Brutto 2.600,15; Leistungszeitraum printed (I1); ZUGFeRD EN 16931 |
| P6-TC2 | P6-03 | TEST Studio Lyon SARL (FR, USt-IdNr. format-valid test value): Tagessatz Beratung 2 × 880,00 | 1.760,00 €, **no VAT**, note printed, both VAT IDs on the PDF (I5), XML category AE |
| P6-TC3 | P6-05 | TC1 invoice 14 days overdue | Zahlungserinnerung: open 2.600,15 €, no fee, new deadline |

## Part 14 · Story
> Am Monatsende schreiben Sie der Kanzlei Nord die Rechnung über 23 Stunden Support im November – mit Leistungszeitraum, als E-Rechnung, in zwei Minuten. Ein Kunde in Lyon bekommt seine Rechnung ohne deutsche Umsatzsteuer, mit dem Hinweis auf die Steuerschuld des Kunden und beiden USt-IdNr. Der Wartungsvertrag mit den Stadtwerken läuft jeden Monat von selbst als Entwurf auf, mit Leitweg-ID als XRechnung. Und wer nicht zahlt, bekommt mit zwei Tipps eine freundliche Erinnerung.

## Part 15 · Glossary
Stundensatz / Tagessatz · Leistungszeitraum · Retainer („monatliche Pauschale für eine vereinbarte Bereitschaft oder Leistung“) · Reverse Charge / Steuerschuldnerschaft des Leistungsempfängers (**verify**) · USt-IdNr. · Zusammenfassende Meldung (**verify**) · E-Rechnung, ZUGFeRD, XRechnung · Leitweg-ID · OSS (**verify**).

## Part 16 · FAQ and limits
FAQ: Muss ich ab 2027 E-Rechnungen schreiben? · Was gehört auf eine Rechnung an einen EU-Kunden? · Kunde in der Schweiz – mit oder ohne Umsatzsteuer? · Muss die Stundenaufstellung mit auf die Rechnung? · Was ist eine Leitweg-ID und woher bekomme ich sie? · Ich verkaufe Online-Kurse an Privatleute in Österreich – was gilt?
**Limits:** keine Projektverwaltung, kein Ticketsystem, keine Zeiterfassung ohne Zeiten & Projekte, **keine Zusammenfassende Meldung und kein OSS** (die App listet die Rechnungen, meldet aber nichts), keine ausländischen Steuersätze.

## Part 17 · Practice data
Customers: TEST Kanzlei Nord GmbH (Inland, E-Rechnung) · TEST Studio Lyon SARL (FR, EU-Unternehmen, test USt-IdNr.) · TEST Stadtwerke Beispielstadt (Behörde, test Leitweg-ID) · TEST Webshop Meier (Kleinunternehmer-Kunde, Inland).
Practice prices (net): Beratung 120 / 180 · Entwicklung 100 / 150 · Support 95 / 140 (Standard / Express-Wochenende, per hour) · Tagessatz Beratung 880 · Tagessatz Entwicklung 760 · Schulung 900/Tag · Retainer 1.200/Monat · Fahrtkosten 0,50/km · Lizenz 49,00/Stück.

---

## Part 3 · Price table – provisional
Group „Stundensätze“: **Leistung** (Beratung, Entwicklung, Support, Schulung?) × **Satz** (Standard, Express/Wochenende), unit Stunde. Tagessätze as single entries. Waits for the price-table decision.

## Part 10 · Module suggestions – provisional
Zeiten & Projekte (hours per customer/project → invoice) · Kontakte & CRM-light (M9) · Belege (travel receipts, main app).

## Part 13 · Dashboard – provisional
Nicht abgerechnete Stunden (needs Zeiten & Projekte) · offene Zahlungen · Umsatz · fällige Retainer.

---

## Prüfliste für die Fachleute (P6, German)

| Nr. | Frage | Fundstelle (Hinweis) |
|---|---|---|
| 1 | **Dringend:** E-Rechnung an inländische Geschäftskunden – wer muss ab 1.1.2027, wer ab 1.1.2028 ausstellen? Sind Kleinunternehmer ausgenommen? | § 14 UStG, § 27 Abs. 38 UStG, BMF-Schreiben |
| 2 | Reverse Charge für sonstige Leistungen an EU-Unternehmer: Wortlaut des Hinweises, beide USt-IdNr. auf der Rechnung, Pflicht zur Zusammenfassenden Meldung | § 3a Abs. 2, § 13b Abs. 1, § 14a Abs. 1, § 18a UStG |
| 3 | Leistungen an Unternehmer außerhalb der EU (Schweiz, UK, USA): Behandlung und Hinweis | § 3a Abs. 2 UStG |
| 4 | Digitale Leistungen an Privatkunden im EU-Ausland: OSS, Schwelle, Wahlrecht | § 3a Abs. 5, § 18j UStG |
| 5 | Schulungen: Steuerbefreiung nach § 4 Nr. 21 möglich, Voraussetzungen | § 4 Nr. 21 UStG |
| 6 | Weiterberechnete Reisekosten und Lizenzen: gleicher Steuersatz wie die Leistung? | § 10 UStG |
| 7 | Leistungszeitraum statt Leistungsdatum: Angabe „01.11.–30.11.2026“ ausreichend? | § 14 Abs. 4 Nr. 6 UStG |
| 8 | Stundenaufstellung als Anlage: Teil der Rechnung, Aufbewahrung? | § 14, § 14b UStG, GoBD |
| 9 | XRechnung und Leitweg-ID bei öffentlichen Auftraggebern (Bund, Länder) | E-Rechnungsverordnung |
| 10 | Hinweis bei Kleinunternehmern nach der Reform 2025 | § 19 UStG, § 34a UStDV |

---

## Decisions for Claas (P6)

1. Main-app list for P6: **I1 service period** and **I2 recurring invoices** (both block the ship set), I3 unit „Monat“, I4 status → rate suggestion, **I5 customer's VAT ID on the PDF**, I6 non-EU rate/note (after verify), I7 printed note per invoice (shared with P2), I8 time sheet attachment (later). Agree?
2. Q7 / OSS: limit only („klären Sie das mit Ihrer Steuerberatung“), no feature – agree?
3. Default customer status „Unternehmen (Inland)“ for this package (unlike P1/P2)?
4. Expert item 1 (e-invoice timeline) affects the app's existing text („Für Kleinunternehmer … genügt das auch nach 2027“) and the website: send it ahead of the rest?
