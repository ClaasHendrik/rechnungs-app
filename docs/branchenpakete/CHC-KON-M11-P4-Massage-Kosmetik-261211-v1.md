# CHC-KON-M11-P4-Massage-Kosmetik – package P4 „Massage & Kosmetik“, complete

Status: 11.12.2026, v1 · Basis: CHC-KON-M11-IndustryPackages v3, P1 spec v2 and wave-2 specs (structure and rules), main app **0.9.13 (commit „729“ `b905f4a`, branch `claude/eager-ride-0wcwep`; versionCode 728)** · From: Claude · **Specs only, no screens.**

**Who it is for (Berufsgruppe G04):** cosmetics studios, wellness massage, cosmetic foot care and nail studios, mostly solo or 1–3 people, many Kleinunternehmer; some state-certified masseurs who also treat on a private prescription. Customers are private, pay right after the appointment (cash or card), buy products and vouchers. (Physiotherapy practices billing health insurers are **not** the target – see limits.)

**Shared rules (as P1):** packages are free; no real prices; setup questions decide the defaults; every legal/tax point goes to the experts before publication and is recorded; all UI and package texts German. **Own content:** nothing taken over from other packages.

**Honest fit statement (Bruce):** this is the package where the app fits least. A studio's daily work is selling at the counter; what it needs most is a cash record, not invoices – private customers rarely ask for one. The app is deliberately **not a cash register**. P4 is useful for studios that want proper receipts, cards and vouchers, invoices on request and a clean hand-over to the tax advisor – and it must say clearly what it is not (K1).

---

## 0. What writing P4 showed (findings, checked against 0.9.13 / „729“)

| # | Finding | Where | Proposal |
|---|---|---|---|
| K1 | **Cash-register question (whole app, not only P4).** If the app records cash payments at the point of sale, is it an „elektronisches Aufzeichnungssystem mit Kassenfunktion“ under § 146a AO / KassenSichV (certified security module TSE, receipt duty, registration)? The app records cash payments today (P1 „Barzahlung erfassen“, PaymentType CASH). The answer decides how P4 may describe cash sales at all | P4-05, FAQ, all packages | **Expert item 1, top priority. Blocks the P4 ship set** until answered. Until then the guides record cash only as „Zahlung zu einer Rechnung erfasst“, never as a till workflow |
| K2 | **Every invoice needs a customer record** (`Invoice.customerId` not null). A walk-in customer paying 45 € does not want to give a name; a small-amount invoice (≤ 250 €) does not need one (verify § 33 UStDV). Data minimisation (GDPR) says: don't collect what you don't need | P4-01 | Main-app gap: „Laufkundschaft“ / Barverkauf without personal data (one built-in customer, never printed as an address). DATEV already has a „Sammeldebitor“ for this |
| K3 | **No payment type „Karte“** (EC/credit card, card terminal). PaymentType is Überweisung / Bar / Sonstiges | P4-01 | Main-app gap (tiny): add „Karte (EC/Kredit)“ |
| K4 | **Gross prices are off by 1 cent on the invoice.** Consumer prices are end prices (Preisangabenverordnung). The product editor accepts a gross price and stores net (4 decimals), but the invoice rounds net per line and then adds VAT: a 45,00 € treatment prints **45,01 €**; at 19 %, 24 of 141 whole-euro prices from 10 € to 150 € are off by ±1 cent | P4-TC2, all packages with private customers | **Main-app gap (affects P4, P7, private customers of P3/P5/P8):** an invoice mode „Endpreise (brutto)“ that keeps the gross amount and takes VAT out of it (verify that this is allowed – expert item 6) |
| K5 | **Vouchers do not exist** (sale, code, remaining value, redemption, expiry). VAT depends on single- vs multi-purpose voucher (§ 3 Abs. 13–15 UStG) | P4-03 | Main-app gap, blocks guide P4-03 (shared with P5-09) |
| K6 | **Multi-visit cards do not exist** (10er-Karte: paid in advance, visits counted down) | P4-02 | Main-app gap, blocks guide P4-02 |
| K7 | **No exemption note on the PDF** for rate ZERO (= cross-cutting X1). Treatments on a private prescription by a certified masseur may be exempt (§ 4 Nr. 14 a UStG, verify) – the invoice must name the exemption | P4-04 | Shared gap X1 |
| K8 | **Unit „Behandlung“ is missing** (UnitSeeds) | part 2 | Add (tiny) |
| K9 | **Health data in the customer card.** Studios note allergies, skin conditions, contraindications. That is health data (Art. 9 GDPR, special category). The app stores it only on the device, but the package must not invite it into printed or exported fields | part 9, FAQ | Content rule: no health fields in the package; FAQ + expert item 8 (data protection) |
| K10 | **Tips** go to the owner or to staff; for the owner they may be part of the taxable fee (verify) | FAQ | Text/FAQ only; expert item 5 |
| K11 | **No-show fee** (Ausfallgebühr) is common; VAT treatment unclear (as P5 V6) | later P4-07 | Expert item 4; one line, no feature |
| K12 | **Product sales work today** (products with Warengruppe, gross entry); stock only with Lager (M7) | P4-06 | — |
| K13 | **Insurance billing** (prescriptions paid by health insurers, § 302 SGB V data exchange) is out of scope | limits | Limit, no feature |

---

## Part 8 · VAT and legal defaults – setup questions

### 8.1 Setup questions

| # | Question (German) | Answer → effect | Default |
|---|---|---|---|
| Q1 | „Sind Sie Kleinunternehmer nach § 19 UStG?“ | Ja → § 19 on. Nein → Q2 | **none** (very frequent in this trade – must be answered) |
| Q2 | (if Nein) „Bitte prüfen Sie die vorgeschlagenen Steuersätze.“ | confirms 8.2 | 19 % |
| Q3 | „Was bieten Sie an?“ (several) – Kosmetik · Massage (Wellness) · Fußpflege (kosmetisch) · Nageldesign | items of part 4 | first two ticked |
| Q4 | „Behandeln Sie auch auf ärztliche Verordnung (Privatrezept)?“ | Ja → guide P4-04, rate „steuerfrei“ only after expert item 2 and X1 | Nein |
| Q5 | „Verkaufen Sie Gutscheine oder 10er-Karten?“ | Ja → guides P4-02/03 (after K5/K6) | Ja |
| Q6 | „Wie zahlen Ihre Kunden meistens?“ – bar · Karte · beides | default payment type (after K3) | beides |

### 8.2 VAT per case (only if Q1 = Nein) – expert input

| Case | Proposal | Expert question | Pointer |
|---|---|---|---|
| V1 Kosmetik, Wellness-Massage, Fußpflege, Nägel | 19 % | confirm | § 12 Abs. 1 UStG |
| V2 Behandlung auf ärztliche Verordnung (Privatrezept) | **– bitte prüfen –** (steuerfrei?) | exempt as Heilbehandlung? Which qualification (masseur, physiotherapist, podiatrist)? Required note | § 4 Nr. 14 a UStG |
| V3 Produkte (Öle, Cremes) | 19 % | confirm | — |
| V4 Gutscheine | **– bitte prüfen –** | single-purpose (VAT at sale) or multi-purpose (VAT at redemption)? Does a studio with only 19 % services issue single-purpose vouchers? | § 3 Abs. 13–15 UStG |
| V5 10er-Karte | 19 % at payment (proposal) | VAT due when paid in advance? | § 13 Abs. 1 Nr. 1 a S. 4 UStG |
| V6 Ausfallgebühr | **– bitte prüfen –** | taxable fee or compensation? | as P5 V6 |

### 8.3 Mandatory-fields check
As P1. **Plus P4:** small-amount invoice ≤ 250 € may omit the customer (after K2, verify § 33 UStDV); invoice above 250 € or on request: full customer name and address; exempt treatment: exemption note printed (X1).

### 8.4 Other legal points (FAQ)

| # | Topic | Expert question | Pointer |
|---|---|---|---|
| L1 | Cash register | Does recording cash payments in the app make it a recording system with cash function (TSE, receipt duty, registration)? What must a studio with an „offene Ladenkasse“ keep? | § 146a AO, KassenSichV, AEAO zu § 146a |
| L2 | Receipts | Must a studio hand out a receipt without a cash register? | § 146a Abs. 2 AO |
| L3 | Gross invoice | May an invoice show the gross price and VAT taken out of it (instead of net + VAT)? | § 14 Abs. 4 UStG, § 33 UStDV |
| L4 | Voucher expiry | How long must a voucher be valid; are short expiry dates void? | § 195 BGB, case law (information only) |
| L5 | § 19 note | wording after the 2025 reform | § 19 UStG, § 34a UStDV |

---

## Part 7 · Text blocks

| ID | Where | Text (German) | Status |
|---|---|---|---|
| TB-01 | Einleitung | „Vielen Dank für Ihren Besuch.“ | free |
| TB-02 | Zahlung | „Betrag dankend erhalten ({Zahlungsart}).“ | free; needs K3 for „Karte“ |
| TB-03 | Gutschein | „Gutschein Nr. {Nr.} über {Betrag} €, gültig bis {Datum}. Einlösbar für alle Behandlungen und Produkte.“ | **verify** (V4, L4); needs K5 |
| TB-04 | 10er-Karte | „10er-Karte {Behandlung}: {Rest} von 10 Behandlungen offen.“ | free; needs K6 |
| TB-05 | Privatrezept | „Heilbehandlung auf ärztliche Verordnung vom {Datum}. Steuerfrei nach § 4 Nr. 14 a UStG.“ | **verify** (V2); needs X1 |
| TB-06 | Ausfall | „Ausfallgebühr für den nicht abgesagten Termin am {Datum}.“ | **verify** (V6) |
| TB-07 | § 19 note | as P1 | **verify** (L5) |
| TB-08 | Schlusstext | „Wir freuen uns auf Ihren nächsten Besuch.“ | free |

## Part 2 · Units
Behandlung (default, **new K8**) · Stück (products, vouchers, cards) · pauschal.

## Part 5 · Warengruppen
Behandlungen · Heilbehandlungen (Rezept) · Produkte · Gutscheine & Karten. (Heilbehandlungen separate because of V2; Gutscheine & Karten because of V4/V5.)

## Part 4 · Typical items (no prices; prices in this trade are end prices – see K4)

| Item | Unit | Warengruppe | Case | Shown if |
|---|---|---|---|---|
| Behandlungen (price table, part 3) | Behandlung | Behandlungen | V1 | Q3 Kosmetik/Massage |
| Fußpflege (kosmetisch) | Behandlung | Behandlungen | V1 | Q3 Fußpflege |
| Maniküre / Nageldesign | Behandlung | Behandlungen | V1 | Q3 Nägel |
| Klassische Massage auf Verordnung | Behandlung | Heilbehandlungen (Rezept) | V2 | Q4 Ja |
| Pflegeprodukt | Stück | Produkte | V3 | always |
| Massageöl | Stück | Produkte | V3 | Q3 Massage |
| Gutschein (Wert) | Stück | Gutscheine & Karten | V4 | Q5 Ja |
| 10er-Karte | Stück | Gutscheine & Karten | V5 | Q5 Ja |
| Ausfallgebühr | pauschal | Behandlungen | V6 | always |

## Part 6 · Document settings
Rechnung (quick receipt) and Storno on · Angebot, Auftrag, Lieferschein **hidden** · Abschlag, wiederkehrende Rechnung hidden · E-Rechnung off by default (private customers) · Layout: short receipt layout (Kleinbetragsrechnung) after K2, else Vollständiges Layout.

## Part 9 · Customer defaults
„Laufkundschaft“ as default customer (after K2); regular customers: Steuerstatus „Privatperson (Inland)“ · Zahlungsart from Q6 (Bar / Karte after K3) · Zahlungsziel „sofort“ · fields stressed: Name, Telefon, E-Mail (for vouchers and reminders). **No health fields** (K9).

## Part 1 · Identity
ID `de.coors.kontor.paket.massage-kosmetik` · „Massage & Kosmetik“ · short: „Für Kosmetik-, Massage- und Fußpflegestudios: schnelle Belege, Gutscheine und 10er-Karten, Rechnungen auf Wunsch – keine Kasse.“ · Berufsgruppe G04 · 1.0.0 · Rechtsstand + verification record.

---

## Part 11 · Guides

**P4-01 „Beleg in unter einer Minute“** – works today with a customer record; walk-in needs K2, card needs K3
1. Neue Rechnung, Kunde „Laufkundschaft“ (K2) oder Stammkundin. 2. Aus Katalog „Gesichtsbehandlung, 60 min“. 3. Zahlungsart Karte (K3). 4. Abschließen, Beleg zeigen oder per E-Mail senden.

**P4-02 „10er-Karte verkaufen und einlösen“** – blocked by K6
1. Kundin kauft 10er-Karte Massage 60 min. 2. Beleg über die Karte. 3. Bei jedem Besuch: Karte wählen → eine Behandlung abbuchen (0 €). 4. Rest wird angezeigt.

**P4-03 „Gutschein verkaufen und einlösen“** – blocked by K5; VAT waits for expert item 3
1. Gutschein über 50 € verkaufen, Nummer und Gültigkeit (TB-03). 2. Beim Einlösen: Gutschein auf der Rechnung anrechnen. 3. Restwert bleibt auf dem Gutschein.

**P4-04 „Behandlung auf Privatrezept“** – blocked by X1 (note) and expert item 2
1. Patientin bringt eine ärztliche Verordnung über 6 × klassische Massage. 2. Rechnung mit Position „Klassische Massage auf Verordnung“, 6 Behandlungen. 3. Steuersatz „steuerfrei“ mit Hinweis (TB-05). 4. Rechnung an die Patientin (sie reicht sie bei ihrer Versicherung ein).

**P4-05 „Was die App nicht ist: keine Kasse“** – content waits for expert item 1
1. Was die App kann: Belege, Rechnungen, Gutscheine, Übergabe an die Steuerberatung. 2. Was sie nicht ist: keine Registrierkasse, keine TSE. 3. Was Sie für Barverkäufe zusätzlich brauchen (nach Antwort der Fachleute).

**Later:** P4-06 Produkt verkaufen (today) · P4-07 Ausfallgebühr berechnen (after V6) · P4-08 Trinkgeld (FAQ) · P4-09 Termine (module Termine & Einsatzplanung).

**Checklists:** „Tagesende“ (alle Behandlungen als Beleg erfasst, Kartenzahlungen mit dem Terminal-Bericht abgeglichen, Barbestand gezählt – außerhalb der App) · „Gutscheine“ (Nummer, Wert, Gültigkeit, Restwert) · „Neue Stammkundin“ (Name, Telefon, E-Mail; **keine** Gesundheitsdaten in Notizen, die gedruckt oder exportiert werden).

## Part 12 · Test cases (practice prices are **end prices**, 19 %)

| TC | Covers | Data | Expected |
|---|---|---|---|
| P4-TC1 | P4-01 | Gesichtsbehandlung 60 min, 69,00 € brutto, Karte | Netto 57,98 · USt. 11,02 · **Brutto 69,00** (works today) |
| P4-TC2 | K4 | Klassische Massage 30 min, 45,00 € brutto | today: Netto 37,82 · USt. 7,19 · **Brutto 45,01** (wrong); after K4: 45,00 with USt. 7,18 |
| P4-TC3 | P4-02 | 10er-Karte Massage 60 min, 675,00 € brutto; then 3 visits | Beleg 675,00 (Netto 567,23 · USt. 107,77); after three visits: 7 of 10 open (after K6) |
| P4-TC4 | P4-04 | Klassische Massage auf Verordnung 6 × 28,00 | 168,00 €, **no VAT**, exemption note printed (after X1, if V2 confirmed) |
| P4-TC5 | K4 | Pflegeprodukt 24,90 € brutto (product with gross entry) | today: Netto 20,92 · USt. 3,97 · **Brutto 24,89** (wrong); after K4: 24,90 |

## Part 14 · Story
> Nach der Gesichtsbehandlung tippen Sie zweimal: Behandlung gewählt, mit Karte bezahlt, Beleg per E-Mail. Die Stammkundin kauft eine 10er-Karte; bei jedem Besuch sehen Sie, wie viele Behandlungen noch offen sind. Kurz vor Weihnachten verkaufen Sie Gutscheine mit Nummer und Gültigkeit. Und weil die App keine Kasse ist, sagt sie Ihnen ehrlich, was Sie für Barverkäufe zusätzlich brauchen.

## Part 15 · Glossary
Beleg / Kleinbetragsrechnung (≤ 250 €) (**verify**) · Endpreis (brutto) · 10er-Karte · Einzweck- / Mehrzweck-Gutschein (**verify**) · Heilbehandlung auf Verordnung (**verify**) · Offene Ladenkasse / Kassenbericht (**verify**) · TSE (technische Sicherheitseinrichtung) (**verify**).

## Part 16 · FAQ and limits
FAQ: Brauche ich eine Kasse mit TSE, wenn ich bar kassiere? · Muss ich jeder Kundin einen Beleg geben? · Wie lange muss ein Gutschein gültig sein? · Wann ist eine Massage steuerfrei? · Darf ich Trinkgeld behalten, und muss ich es versteuern? · Darf ich Allergien und Hautbefunde in der App notieren? · Darf ich eine Ausfallgebühr verlangen?
**Limits:** **keine Registrierkasse und keine TSE**, kein Kassenbuch, kein Terminkalender (Modul Termine, geplant), keine Abrechnung mit Krankenkassen (§ 302 SGB V), keine Gesundheitsakte, kein Online-Gutscheinverkauf.

## Part 17 · Practice data
Customers: TEST Laufkundschaft (after K2) · TEST Sabine Beispiel (Stammkundin) · TEST Petra Muster (Privatrezept) · TEST Hotel Seeblick GmbH (Unternehmen Inland – Firmen-Wellnesstag, invoice with full data).
Practice prices (**brutto**): Klassische Massage 45 / 75 / 105 · Hot-Stone-Massage 55 / 85 / 120 · Gesichtsbehandlung 39 / 69 / 95 (30 / 60 / 90 min) · Fußpflege 35 · Maniküre 29 · Massage auf Verordnung 28,00 (steuerfrei, if confirmed) · Pflegeprodukt 24,90 · Massageöl 14,90 · 10er-Karte Massage 60 min 675,00.

---

## Part 3 · Price table – provisional
Group „Behandlungen“: **Behandlung** (Klassische Massage, Hot-Stone-Massage, Gesichtsbehandlung) × **Dauer** (30, 60, 90 min), unit Behandlung, 9 entries, **prices entered gross**. Waits for the price-table decision.

## Part 10 · Module suggestions – provisional
Termine & Einsatzplanung (appointments – the most wanted feature in this trade) · Kontakte (M9, customer history) · Lager (M7, products).

## Part 13 · Dashboard – provisional
Umsatz heute / Woche · offene 10er-Karten und Gutscheine (needs K5/K6) · § 19-Zähler (KU).

---

## Prüfliste für die Fachleute (P4, German)

| Nr. | Frage | Fundstelle (Hinweis) |
|---|---|---|
| 1 | **Vorrang (betrifft die ganze App):** Wird die App zum elektronischen Aufzeichnungssystem mit Kassenfunktion (TSE, Belegausgabe, Meldung), wenn Nutzer darin Barzahlungen erfassen – zu Rechnungen oder als Sofortbeleg? Was muss ein Studio mit offener Ladenkasse zusätzlich führen? | § 146a AO, KassenSichV, AEAO zu § 146a |
| 2 | Massage auf ärztliche Verordnung (Privatrezept): steuerfrei als Heilbehandlung? Welche Qualifikation? Wortlaut des Hinweises | § 4 Nr. 14 a UStG |
| 3 | Gutscheine eines Studios mit nur 19 %-Leistungen: Einzweck- oder Mehrzweck-Gutschein? Wann entsteht die Umsatzsteuer? | § 3 Abs. 13–15 UStG |
| 4 | Ausfallgebühr für nicht abgesagte Termine: steuerbar? | § 1 Abs. 1 Nr. 1 UStG, BMF-Schreiben |
| 5 | Trinkgeld an die Inhaberin / an Angestellte: Umsatzsteuer, Einkommensteuer? | § 10 UStG, § 3 Nr. 51 EStG |
| 6 | Rechnung mit Endpreis (brutto) und herausgerechneter Umsatzsteuer – zulässig, auch über 250 €? | § 14 Abs. 4 UStG, § 33 UStDV |
| 7 | Kleinbetragsrechnung ohne Kundenname (≤ 250 €) – Pflichtangaben | § 33 UStDV |
| 8 | Datenschutz: Gesundheitsangaben (Allergien, Hautbefunde) in der Kundenkartei – zulässig mit Einwilligung? | Art. 9 DSGVO |
| 9 | 10er-Karte: Umsatzsteuer bei Zahlung im Voraus? | § 13 Abs. 1 Nr. 1 a S. 4 UStG |
| 10 | Hinweis bei Kleinunternehmern nach der Reform 2025 | § 19 UStG, § 34a UStDV |

---

## Decisions for Claas (P4)

1. **K1 goes to the experts ahead of everything** – it concerns the whole app (cash payments are recorded today, P1 included), not only P4. Agree?
2. **K4 gross prices:** an invoice mode „Endpreise (brutto)“ for businesses with private customers – main-app gap for P4, P7 and the private customers of P3/P5/P8. Onto the list?
3. Main-app list for P4: K2 Laufkundschaft, K3 Karte, K5 vouchers, K6 10er-Karten, K8 unit „Behandlung“, X1 exemption note. Agree?
4. The honest fit statement („keine Kasse“) as part of the package text and the website description of P4?
