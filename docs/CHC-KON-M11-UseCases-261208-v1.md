# CHC-KON-M11-UseCases – use cases, guides and trade knowledge for wave 1 (P1, P2, P6)

Status: 08.12.2026, v1 · Basis: CHC-KON-M11-IndustryPackages v3, CHC-KON-ModuleProfiles v7, app code 0.6.2 (branch state 08.12.) · From: Claude · **Specs only, no screens.**

**Purpose:** collect the use cases that become the guides, test cases and training material of the first three packages, plus the trade-specific information that ships with each package. This turns parts 11 (guides) and 12 (test cases) of the package standard structure into concrete content and adds what else a package should carry.

**How to read:**
- **One use case = one guide = one test case** ("test = training = guide"). Each use case follows the T-series pattern in the app (`app/src/test/.../guide/`): numbered steps, one action per step, a screenshot per step with the target circled in red, invented data only, customers named "TEST …".
- **Needs** says what the app must have before the guide can be recorded:
  - **today** = works in 0.6.x;
  - **main app: X** = a main-app feature not built yet;
  - **M1/M2/M5** = needs that module (the guide ships with the package but is shown only when the module is active).
- **Ship set** = the 3–5 guides each package carries at publication (rule from v3). **Later** = after first feedback.
- **verify** = legal/tax point not yet checked against the primary source. It goes into the expert batch (Dr. Henke and others) and is not written into any guide text before it is checked. Where Claude names a paragraph, that is a pointer to what to check, not a statement of the rule.

---

## 1. What a package ships besides guides

The v3 standard structure covers units, price table, items, texts, VAT defaults, guides and tests. For training and documentation, each package should also carry the content types below. All are files inside the package (local, no server) and all texts are German.

| # | Content type | What it is | Where it appears | Proposed part no. |
|---|---|---|---|---|
| A | **Guides** (Anleitungen) | Step-by-step, with pictures, one task each | Guide viewer | 11 (exists) |
| B | **Use-case story** („So arbeitet …“) | Half a page: one day/week of a typical business, and which app steps it uses. Links to the guides | Package selection at first start, website per trade | new 14 |
| C | **Glossary** (Fachbegriffe) | Trade term ↔ app term, with a one-line explanation (e.g. Raummeter, Abschlagsrechnung, Leistungszeitraum) | Help tab of the package, tooltips in product editor | new 15 |
| D | **Checklists** | Short lists for recurring moments: first setup, season start, month end, year end | Guide viewer (as a guide without screenshots) | part of 11 |
| E | **FAQ** („Darf ich …? Muss ich …?“) | Typical trade questions with a short answer **only after verify**, otherwise "ask your tax advisor" | Help tab | new 16 |
| F | **Limits** („Was die App nicht ist“) | What the app deliberately does not do in this trade, and what to use instead | Help tab, one guide | part of 16 |
| G | **Practice data** (Übungsdaten) | TEST customers, sample products **with invented practice prices**, one or two drafts. Removed by „Übungsdaten löschen“ | Loaded with the package on request; used by the guide tests | new 17 |

Note on G: the rule "no prices in packages" applies to the real catalogue (part 4). Practice data needs prices so the guides show real totals. It is stored separately and is removed completely by „Übungsdaten löschen“ (PracticeData already removes TEST customers and all app invoices). **Decision for Claas:** practice products must also be removable (today PracticeData keeps products), or they get a "TEST" prefix as customers do.

---

## 2. Common guides (all packages)

These exist or are base-app guides. Packages refer to them instead of repeating them; the package version only swaps in trade data (product, customer).

| ID | Guide | Needs | Note |
|---|---|---|---|
| T01 | Die App kennenlernen | today | exists |
| T04 | Eine Rechnung schreiben (Entwurf) | today | exists; package version uses the trade's typical item |
| T05 | Rechnung abschließen und als PDF speichern | today | exists |
| T06 | Eine Zahlung eintragen | today | exists |
| T18 | Rechnung stornieren | today | exists |
| B-01 | Paket laden und Einrichtung bestätigen (KU, Steuersätze, Texte) | main app: package mechanism | the first guide every package shows |
| B-02 | Eigene Preise eintragen („– fehlt –“ abarbeiten) | main app: 0.7 price table | depends on open decision 5 (matrix vs. single entry) |
| B-03 | Übungsdaten löschen und echt starten | today | exists as a function, guide missing |
| B-04 | Daten sichern | today | guide missing |
| B-05 | Export für den Steuerberater | today | guide missing; link to the multiplier idea |

---

## 3. P1 · Brennholz & Heizmaterial (G01) – template package

**Persona:** small firewood seller, 1–2 people, mostly private customers in the region, orders by phone, delivery with trailer, payment cash on delivery or by transfer, often Kleinunternehmer (Steven's case). Season: orders Aug–Feb, price change before the season.

**Use-case story (draft):** „Im September ruft Frau Beispiel an und bestellt 2 Raummeter Buche, luftgetrocknet, geliefert. Sie tippen die Bestellung im Telefonat ein. Am Samstag liefern Sie, Frau Beispiel unterschreibt auf dem Tablet und zahlt die Hälfte bar. Am Abend schließen Sie die Rechnung ab; den Rest überweist sie in der Woche darauf.“

### 3.1 Use cases

| ID | Use case (German guide title) | Situation | Needs | Set |
|---|---|---|---|---|
| P1-01 | **Preistabelle einrichten** | Season start: enter own prices for Holzart × Trocknung × Lieferart | main app: 0.7 price table (decision 5) | Ship |
| P1-02 | **Bestellung am Telefon aufnehmen** | Customer calls; record items while talking; save as draft (without M1) or as order (with M1) | today (as draft) / M1 | Ship |
| P1-03 | **Barzahlung bei Lieferung erfassen** | Deliver, receive cash, finalize, record payment „bar“ | today | Ship |
| P1-04 | **Teilzahlung: Rest per Überweisung** | Half cash at the door, rest by transfer later; check what is open | today (T06 pattern) | Ship |
| P1-05 | **Preise zum Saisonstart erhöhen** | All prices +x % or per Holzart; old invoices stay unchanged (snapshot) | main app: bulk price change | Ship |
| P1-06 | Lieferung mit Unterschrift (Lieferschein) | Delivery note on the tablet, signature, then invoice | M1 | Later (with M1) |
| P1-07 | Lieferpauschale und Mehr-km | Flat fee up to 20 km + km beyond | today | Later |
| P1-08 | Abholung ab Hof | Same item, pickup price, cash at the yard | today | Later |
| P1-09 | Stammkunde bestellt wie letztes Jahr | Duplicate last year's invoice, adjust quantity, new prices | today (duplicate) | Later |
| P1-10 | Zubehör mit anderem Steuersatz | Logs and briquettes/kindling on one invoice when not KU (if their VAT rates differ, see verify) | today (rate per line) | Later, **after verify** |
| P1-11 | Kleinunternehmer-Grenze im Blick | § 19 counter on the dashboard, what to do when it gets close | main app: dashboard | Later |

**Test cases (3, from v3):** P1-02 → P1-03 (phone order → invoice → cash) · P1-04 (part cash, rest transfer) · P1-05 (season price change, old invoice unchanged).

### 3.2 Trade knowledge to ship

**Glossary (draft, values marked "Richtwert" are rules of thumb, not legal units):**
- **Raummeter (rm) / Ster:** 1 m³ of stacked logs including air gaps. "Ster" is the traditional name. **verify:** whether "Ster" may be used in trade on its own or "Raummeter" must appear (units law, Einheiten- und Zeitgesetz / Mess- und Eichgesetz).
- **Schüttraummeter (srm):** 1 m³ of loose, poured split wood.
- **Festmeter (fm):** 1 m³ of solid wood without gaps (forestry unit).
- **Conversion, Richtwert only:** 1 fm ≈ 1.4 rm (1 m logs) ≈ 2–2.5 srm (split, short pieces). Shown in the glossary as orientation; the app does not convert automatically.
- **frisch / luftgetrocknet / kammergetrocknet / ofenfertig:** drying states; "ofenfertig" commonly means ready to burn (moisture below a limit, see verify).

**Checklists:**
- *Vor dem Saisonstart:* check prices (P1-05), check delivery fee, check KU status, make a backup.
- *Nach jedem Liefertag:* finalize all drafts of the day, record cash payments, check open items.
- *Jahresende:* export for the tax advisor (B-05), check the § 19 counter.

**FAQ / verify batch for P1:**
1. VAT rate for firewood (logs, split wood) vs. briquettes, pellets, kindling: reduced or regular rate, and since when? (UStG Anlage 2, check the current version; there were changes in recent years). **No rate is suggested in the package until this is checked.**
2. § 19 note wording after the KU reform 2025 (the app currently prints „Gemäß § 19 Abs. 1 UStG wird keine Umsatzsteuer berechnet.“).
3. Small-amount invoices up to 250 € (§ 33 UStDV): which fields may be left out for a single sack of kindling sold at the yard.
4. Moisture limit for firewood in private stoves (1. BImSchV): is any statement on the invoice or delivery note required or advisable? (README already notes this as unresolved.)
5. Cash at the door: the app is not a cash register. Does a firewood seller with a cash box need a cash book (Kassenbuch) or a certified cash system (§ 146a AO)? → becomes the "limits" text, not a feature.

**Limits (draft):** no cash register function, no stock keeping (→ M7 later), no route planning (→ M1 later).

---

## 4. P2 · Elektro-/Malerhandwerk (G02) – „Handwerker“ in general

**Scope note:** the package is named Elektro/Maler, but the use cases below are written for **craft trades in general** (Elektro, Maler, Sanitär, Tischler, Fliesenleger …). The trade-specific part is only the example items (Steckdose setzen, Wand streichen). Proposal: rename the package to „Handwerk (Elektro, Maler & Co.)“ and ship trade examples as optional item lists. **Decision for Claas.**

**Persona:** master craftsman with 1–5 employees, mix of private customers (house owners) and business customers (property managers, general contractors), works from quotes, bills large jobs in parts.

**Use-case story (draft):** „Familie Sommer will das Bad neu streichen und zwei Steckdosen versetzen lassen. Sie schreiben vor Ort ein Angebot auf dem Tablet. Nach der Zusage arbeiten Sie drei Tage; Arbeitszeit und Material stehen getrennt auf der Rechnung, damit die Familie die Arbeitskosten bei der Steuer angeben kann. Für die Bau GmbH arbeiten Sie als Subunternehmer: dort steht auf der Rechnung keine Umsatzsteuer, sondern der Hinweis auf die Steuerschuld des Kunden.“

### 4.1 Use cases

| ID | Use case (German guide title) | Situation | Needs | Set |
|---|---|---|---|---|
| P2-01 | **Angebot schreiben und in Rechnung umwandeln** | Quote on site, customer accepts, quote → invoice without retyping | main app: quotes (B2) | Ship |
| P2-02 | **Arbeitskosten für Privatkunden ausweisen** | Private customer: labour, travel and material on separate lines so the customer can claim labour costs | today (separate lines); text block after verify | Ship |
| P2-03 | **Abschlagsrechnung und Schlussrechnung** | Large job: 1–2 partial invoices, final invoice deducts them with their VAT | main app: partial/final invoices (**blocks release**) | Ship |
| P2-04 | **Rechnung mit § 13b an einen Bauunternehmer** | Subcontractor work for a construction company: no VAT, mandatory note | main app: § 13b variant (note text per case) | Ship |
| P2-05 | **Stundenzettel abrechnen** | Hours per person (Meister/Geselle/Helfer) from the price table → invoice | today (manual) / M5 | Ship |
| P2-06 | Kleinauftrag sofort abrechnen | Replace one socket: invoice on site, customer pays by transfer | today | Later |
| P2-07 | Material mit Aufschlag weiterberechnen | Purchased material billed with a markup | today (manual price) / M8 later | Later |
| P2-08 | Rechnung an Hausverwaltung (E-Rechnung) | B2B customer wants an e-invoice | main app: e-invoice output (B1) | Later |
| P2-09 | Nachtrag zum Angebot | Extra work agreed during the job, added to the final invoice | main app: quotes | Later |
| P2-10 | Zahlungserinnerung bei offener Schlussrechnung | Final invoice overdue → reminder | M2 | Later (with M2) |
| P2-11 | Baustellenfotos zur Rechnung | Photo proof of work done | M10 | Later (with M10) |

**Test cases (3, from v3):** P2-01 (quote → final invoice) · P2-03 (partial + final invoice with deduction) · P2-04 (§ 13b invoice to a contractor).

**Release blocker:** P2-03 and P2-04 need main-app features that do not exist in 0.6.x (no partial/final invoice, § 13b only as a VAT rate without a case-specific note). P2-01 needs quotes (B2). **Only P2-02 and P2-05 can be recorded today.**

### 4.2 Trade knowledge to ship

**Glossary (draft):** Angebot / Kostenvoranschlag (difference: binding vs. estimate, **verify**) · Abschlagsrechnung · Schlussrechnung · Aufmaß (measured quantities as basis for the invoice) · Regiearbeit / Stundenlohnarbeit · Leistungszeitraum · Nachtrag · Subunternehmer · Freistellungsbescheinigung.

**Checklists:**
- *Vor dem Angebot:* customer private or business? Construction company as customer (→ § 13b check)?
- *Bei Auftragsende:* all partial invoices recorded, Aufmaß/hours complete, final invoice deducts all partial payments.
- *Privatkunde:* labour shown separately, payment by transfer.

**FAQ / verify batch for P2 (all wave 1, from v3 plus additions):**
1. **§ 13b for construction services:** conditions (customer is itself a construction business, proof e.g. form USt 1 TG), mandatory note wording (§ 13b Abs. 2 Nr. 4, § 14a Abs. 5 UStG). Does painting/electrical work in an existing building count as a construction service?
2. **Partial/final invoice rules:** how the final invoice must show the deducted partial payments and their VAT (§ 14 Abs. 5 UStG); contractual basis for partial payments (§ 632a BGB).
3. **§ 35a EStG labour costs:** what must be on the invoice (labour/travel separate from material?), and that the customer must pay by transfer, not cash. Affects the payment-type default for private customers.
4. **Invoices to private customers for work on a property:** obligation to invoice within six months and the note about the customer's two-year retention duty (§ 14 Abs. 2 Nr. 1, § 14 Abs. 4 Nr. 9 UStG). **New item, not in v3.** If confirmed, this is a mandatory text block for P2.
5. **Bauabzugsteuer (§ 48 EStG):** business customers may withhold 15 % unless the craftsman hands over a Freistellungsbescheinigung. **New item.** Proposal: FAQ entry plus an optional text block „Freistellungsbescheinigung nach § 48b EStG liegt vor / anbei“.
6. Kostenvoranschlag: how far may the final invoice exceed it (§ 649 BGB)? → FAQ only.

**Limits (draft):** no calculation/estimating software (no Kalkulation with material lists), no construction diary (→ M10), no payroll.

---

## 5. P6 · IT & Beratung (G06) – IT and service providers

**Persona:** freelancer or small firm (1–3 people): developer, IT support, consultant, trainer. Mostly business customers, some in other EU countries, sometimes public bodies. Bills by hour or day, monthly; some retainers.

**Use-case story (draft):** „Am Monatsende schreiben Sie für die Kanzlei Nord eine Rechnung über 23 Stunden Support im November, als E-Rechnung. Ein Kunde in Frankreich bekommt seine Rechnung ohne deutsche Umsatzsteuer mit dem Hinweis auf Reverse Charge. Der Retainer für die Stadtwerke läuft jeden Monat von selbst als Entwurf auf.“

### 5.1 Use cases

| ID | Use case (German guide title) | Situation | Needs | Set |
|---|---|---|---|---|
| P6-01 | **Stunden des Monats abrechnen** | Monthly invoice over hours/days, with service period „01.11.–30.11.“ | today (manual lines); **main app: service period (from–to)** and placeholders {von}/{bis} | Ship |
| P6-02 | **E-Rechnung an Geschäftskunden** | German B2B customer, invoice as e-invoice | main app: e-invoice output (B1) | Ship |
| P6-03 | **Rechnung an EU-Kunden (Reverse Charge)** | Business customer in another EU country, both VAT IDs, no German VAT, note | today in part (rate „Reverse Charge“ exists); main app: check of customer VAT ID + note text | Ship |
| P6-04 | **Monatlicher Retainer** | Fixed monthly fee, invoice comes up as draft each month | main app: recurring invoices (M12) | Ship |
| P6-05 | **Zahlungserinnerung Stufe 1** | Invoice overdue 14 days → friendly reminder | M2 (or manual today) | Ship (from v3 test cases) |
| P6-06 | Reisekosten und Spesen weiterberechnen | km and expenses on the invoice | today | Later |
| P6-07 | Lizenzen weiterberechnen | Software licence bought and resold, possibly another rate or markup | today | Later |
| P6-08 | Rechnung an öffentliche Auftraggeber (XRechnung, Leitweg-ID) | Public body requires XRechnung with a routing ID | main app: e-invoice + Leitweg-ID field | Later |
| P6-09 | Kunde außerhalb der EU | Customer in Switzerland/UK/US: no German VAT, different note | today in part | Later, **after verify** |
| P6-10 | Projekt mit Festpreis und Anzahlung | Fixed-price project: deposit + final invoice | main app: partial/final invoices (same feature as P2-03) | Later |
| P6-11 | Stunden mit Zeiterfassung | Hours recorded in M5 → invoice lines | M5 | Later (with M5) |

**Test cases (3, from v3):** P6-01 (monthly hours → invoice) · P6-03 (EU reverse charge) · P6-05 (reminder level 1).

**Gaps found in the code (08.12.):** the invoice has one **Leistungsdatum**, not a service period. Monthly billing (P6-01) and retainers (P6-04) need „Leistungszeitraum von–bis“. This is a small main-app gap and should join the wave-1 base list (v3 section 4 lists only the placeholders). Also: the customer's tax status („EU-Unternehmen“) is not yet used to suggest „Reverse Charge“ on new lines (README, known gaps). P6-03 should have that suggestion, otherwise the guide has to teach a manual step that is easy to get wrong.

### 5.2 Trade knowledge to ship

**Glossary (draft):** Stundensatz / Tagessatz · Leistungszeitraum · Retainer (monthly flat fee) · Reverse Charge / Steuerschuldnerschaft des Leistungsempfängers · USt-IdNr. · Zusammenfassende Meldung (ZM) · E-Rechnung, XRechnung, ZUGFeRD · Leitweg-ID.

**Checklists:**
- *Neuer Geschäftskunde:* full company name and address, VAT ID (EU customers: check validity), e-invoice wanted? which format? Leitweg-ID (public bodies)?
- *Monatsende:* bill all hours, check retainer drafts, send reminders.
- *Quartalsende (EU customers):* list of reverse-charge invoices for the ZM (the app does not file the ZM; an export list would help, see later).

**FAQ / verify batch for P6:**
1. **EU reverse charge for services** (§ 3a Abs. 2, § 13b Abs. 1 UStG): mandatory note wording, both VAT IDs on the invoice (§ 14a Abs. 1 UStG), ZM duty.
2. **E-invoice timeline for issuing B2B invoices in Germany:** which businesses must send e-invoices from 1.1.2027 and which from 1.1.2028, and does Kleinunternehmer status exempt from issuing? This is the main marketing message of P6 and must be exactly right. **Check the current BMF guidance, as today is 08.12.2026 and the next step takes effect in three weeks.**
3. Non-EU customers: note wording („nicht im Inland steuerbar“ or similar), § 3a Abs. 2 UStG.
4. Licence resale: same rate as the service, or separate treatment? → FAQ, low priority.
5. Travel cost re-billing: free agreement with the customer, with no link to the tax-free km allowance. → FAQ only, no verify needed if worded as "agree with your customer".

**Limits (draft):** no project management, no ticket system, no time tracking without M5, no ZM filing (export only, later).

---

## 6. Summary: what can be recorded when

| | Recordable **today** (0.6.x) | Needs **main-app** feature | Needs **module** |
|---|---|---|---|
| **P1** | P1-02 (as draft), P1-03, P1-04, P1-07, P1-08, P1-09 | P1-01 (price table 0.7), P1-05 (bulk price change), P1-11 (dashboard) | P1-06 (M1) |
| **P2** | P2-02, P2-05 (manual), P2-06, P2-07 | P2-01 (quotes), **P2-03 (partial/final)**, **P2-04 (§ 13b note)**, P2-08 (e-invoice), P2-09 | P2-10 (M2), P2-11 (M10) |
| **P6** | P6-06, P6-07 | **P6-01 (service period)**, **P6-02 (e-invoice)**, P6-03 (VAT-ID/note), **P6-04 (recurring)**, P6-08, P6-10 | P6-05 (M2), P6-11 (M5) |

**Consequence:** P1 can be built almost completely now (except the price-table guide, which waits for decision 5). **P6 depends on more main-app features than v3 assumed:** e-invoice output, recurring invoices and the service period. In v3 the stated build order is P1 → P6 → P2 because "P1 and P6 need no new base features". That holds for the package mechanism, but not for the P6 ship-set guides. This is a fact for planning, not a proposal to change the order.

**Main-app features needed by wave-1 guides (merged list):**
1. Package mechanism (load, confirm setup) – all.
2. 0.7 price table – P1, P2.
3. Bulk price change – P1.
4. Quotes (B2) – P2.
5. Partial/final invoices – P2 (blocks release), P6 later.
6. § 13b note per case (construction vs. EU) – P2, P6.
7. Service period from–to + placeholders – P6.
8. E-invoice output (B1) – P6, P2 later.
9. Recurring invoices (M12, main app) – P6.
10. Customer tax status → VAT suggestion on the line – P6.

---

## 7. Merged verify batch for the experts (wave 1)

One list for Dr. Henke and the other experts, combining v3 section 4 with the additions in this file (**new** = not in v3):

| # | Package | Question | Source to check |
|---|---|---|---|
| 1 | P1 | VAT rate firewood vs. briquettes/pellets/kindling, current version | UStG § 12, Anlage 2 |
| 2 | all | § 19 note wording after the KU reform 2025 | UStG § 19, § 34a UStDV |
| 3 | P1 | Small-amount invoice ≤ 250 € **(new)** | § 33 UStDV |
| 4 | P1 | „Ster“ vs. „Raummeter“ in trade **(new)** | Einheiten- und Zeitgesetz, Mess- und Eichgesetz |
| 5 | P1 | Moisture statement on invoice/delivery note **(new)** | 1. BImSchV |
| 6 | P1 | Cash book / cash register duty for cash at the door **(new)**, information only | § 146a AO, GoBD |
| 7 | P2 | § 13b construction services: conditions + wording | § 13b Abs. 2 Nr. 4, Abs. 5; § 14a Abs. 5 UStG |
| 8 | P2/P6 | Partial/final invoice rules | § 14 Abs. 5 UStG; § 632a BGB |
| 9 | P2 | § 35a labour cost line + payment by transfer | § 35a EStG, BMF letter |
| 10 | P2 | Six-month invoice duty + retention note for private customers **(new)** | § 14 Abs. 2 Nr. 1, Abs. 4 Nr. 9 UStG |
| 11 | P2 | Bauabzugsteuer / Freistellungsbescheinigung **(new)** | §§ 48, 48b EStG |
| 12 | P6 | EU reverse charge for services: note, VAT IDs, ZM | § 3a Abs. 2, § 13b Abs. 1, § 14a Abs. 1, § 18a UStG |
| 13 | P6 | E-invoice issuing timeline 2027/2028, KU exemption **(new, urgent)** | § 14 UStG, § 27 Abs. 38 UStG, BMF letter on e-invoicing |
| 14 | P6 | Non-EU customers: note wording **(new)** | § 3a UStG |

---

## 8. Proposed next steps

1. **Claas:** decide the open points below.
2. **Claude:** write the ship-set guides of P1 in full (steps + texts, in the T-series format) and the P1 practice data set. P1 is the template, and four of its five ship-set guides can be recorded today.
3. **Claude:** draft the JSON structure for parts 14–17 (story, glossary, FAQ, practice data) next to the Testprotokoll format, so P1 content can be stored as a package file.
4. **Expert batch:** send section 7 as one list.
5. P2 and P6 content (texts, glossary, stories) can be written in parallel. Recording their guides waits for the main-app features in section 6.

## 9. Decisions for Claas

1. Add content types B–G (story, glossary, checklists, FAQ, limits, practice data) to the package standard structure as parts 14–17?
2. Practice data: may packages ship practice products with invented prices (removed by „Übungsdaten löschen“)? Today PracticeData keeps products, so this needs a small change.
3. Rename P2 to „Handwerk (Elektro, Maler & Co.)“ with trade examples as optional lists?
4. Add „Leistungszeitraum von–bis“ and „Steuerstatus → Steuersatz-Vorschlag“ to the wave-1 main-app gaps?
5. Send the e-invoice timeline question (verify item 13) to the experts now, before 1.1.2027?
