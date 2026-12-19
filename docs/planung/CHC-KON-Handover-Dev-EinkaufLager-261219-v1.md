# CHC-KON-Handover-Dev-EinkaufLager – module „Einkauf & Lager“ and the main-app preparation

Status: 19.12.2026, v1 · From: strategy chat · To: dev chat · Basis: Claas's decisions of 19.12.2026 (recorded in CHC-KON-Modulstruktur v1.1) · App texts German, „Sie“ form; this file English.

## 0. What to do with this file

| Part | When | What |
|---|---|---|
| **A – Main-app preparation** | **Before launch (January)** | Small database and inbox preparation in the main app. The only pre-launch work in this file. |
| B – Rules for all apps | Now, as design rules | One database, signing key, backup, opening modules |
| C – Einkauf (stage 1) | **After launch** | Build the module app |
| D – Lager (stage 2) | Later, same app | Outline only |
| E – Incoming invoices | With C | Which app does what with supplier invoices |

Do not start C or D before launch: January is the biggest risk in the critical path (CHC-KON-CriticalPath).

## 1. Decisions (Claas, 19.12.2026)

1. **One module app „Einkauf & Lager“**, built in two stages: Einkauf first, Lager later inside the same app.
2. **One source of truth:** one database for all Kontor apps, kept by the main app. No module keeps copies of customers, products, invoices or documents.
3. **Receive once, show where needed:** e-invoices are received and viewed in the main app (one inbox). Einkauf shows the supplier invoices that belong to its purchase orders; Belege & Ausgaben files them.
4. **One contact list** with the roles Kunde / Lieferant / beides. No separate supplier list.
5. **One catalogue:** each product is marked „verkaufen“, „einkaufen“ or both, with sale price and purchase price.
6. **Purchase orders** are created in Einkauf (PDF / e-mail to the supplier), own number range `B-YYYY-NNN`, simple running number per device. No legal numbering rules, no cross-device check.
7. **Supplier invoices** are split per **line** by what was bought (goods/material vs. running costs), not by the app they were entered in (rules in part E).
8. **Without the Einkauf app** every supplier invoice stays in Belege & Ausgaben.
9. **Order of modules after launch:** decided after launch.
10. **Pilot:** Steven (firewood business) tests Einkauf.

## A. Main-app preparation (before launch)

Goal: the fields exist from the first public version, so Einkauf and Belege & Ausgaben can use them later without changing customers' data. Not a launch blocker if it slips; a routine migration would also work.

| # | Change | Details |
|---|---|---|
| A1 | Contact role | Field `role`: KUNDE (default) / LIEFERANT / BEIDES. Shown in the contact editor as „Kunde · Lieferant · beides“. Filter in the contact list. |
| A2 | Product use | Field `use`: VERKAUF (default) / EINKAUF / BEIDES. Products marked EINKAUF only do not appear in the invoice item picker. |
| A3 | Purchase price | Field `purchasePriceNet` (optional, net, per product unit). Shown in the product editor only when `use` is EINKAUF or BEIDES. |
| A4 | E-invoice inbox | Receive and view incoming e-invoices in the main app (decided 06.12.). If the sender matches a contact, set or suggest role LIEFERANT. |
| A5 | Duplicate check | Key: supplier (contact or seller VAT-ID / tax number from the e-invoice) + invoice number. A second copy is rejected with „Diese Rechnung ist bereits vorhanden“ and a link to the existing one. |
| A6 | Reserved | Leave room for module tables (Einkauf, later Belege & Ausgaben as its own app) in the same database; no tables needed yet. |

Acceptance:
- A contact can be both customer and supplier; it exists once.
- An EINKAUF-only product never shows up on an invoice.
- The same e-invoice imported twice is stored once.

## B. Rules for all Kontor apps

| # | Rule |
|---|---|
| B1 | **One database, kept by the main app.** Modules read and write through the main app (mechanism: dev chat's choice, e.g. a content provider protected by a signature permission). Each fact is stored once. |
| B2 | **Same app signing key for all Kontor apps.** Main app: upload the existing key (chc-release, so Steven's installed app can update to the Play version). Every module: „use the same app signing key as another app in this developer account“. Google now auto-enrols new apps in Google-generated hybrid keys – choose the own key actively when creating each app. Decision date: first upload, 14.01.2027. |
| B3 | **One backup** covers the data of all apps. |
| B4 | **Modules need the main app.** Opening a module without the main app shows a short German message and a link to install the main app. |
| B5 | **Uninstall warning:** the main app warns that all data (incl. modules) goes with it and offers a backup first (as far as Android allows; otherwise in Einstellungen and in the help). |
| B6 | **Opening modules:** tab „Mehr“ in the main app: tile per module. Installed → open the module app (back returns to Kontor). Not installed → „Im Play Store ansehen“ opens the module's Play listing. |
| B7 | **Desktop app** works on the same data (e.g. by transferring the database), never on its own copy. |
| B8 | **No internet** in the modules; data never leaves the device. |

## C. Einkauf – stage 1 (after launch)

**Purpose:** know where to buy what at which price, order from the phone, see what is still on its way, and match supplier invoices to orders.

### C1. Data (Einkauf tables in the shared database)

| Entity | Fields |
|---|---|
| Supplier details (extends a contact with role LIEFERANT/BEIDES) | contact person, customer number at the supplier, payment terms, minimum order value, delivery terms, note |
| Source (Bezugsquelle) per product | product, supplier, supplier article number, purchase price net, pack size + unit, lead time (days), last price paid + date, preferred yes/no |
| Purchase order | number `B-YYYY-NNN`, supplier, date, requested delivery date, lines (product, supplier article no., quantity, unit, price), note, status |
| Order status | `bestellt` → `teilweise geliefert` → `geliefert`; also `storniert` |
| Link order ↔ supplier invoice | order, invoice (from the main-app inbox / Belege), matched lines |

### C2. Screens (phone first, tablet two-pane)

| Screen | Content |
|---|---|
| Produkte & Bezugsquellen | Product with its suppliers and prices; mark preferred source; price comparison between suppliers; margin hint (sale vs. purchase price) |
| Lieferanten | Contacts with role Lieferant/beides plus supplier details; open orders per supplier |
| Bestellung | Create from a supplier or from products; prefilled with source data; send as PDF via the device's mail app, or print |
| Offene Bestellungen | List by status; mark delivered (fully/partly) |
| Lieferantenrechnungen | Supplier invoices from the main-app inbox that belong to Einkauf's suppliers; „Zur Bestellung zuordnen“; per-line classification (part E) |

### C3. Behaviour

- Purchase-order numbers per device, yearly restart (`B-2027-001` …). Year = year of creating.
- PDF in the main app's document look (logo, company data), title „Bestellung“.
- „Last price paid“ updates from matched supplier invoices.
- Price comparison only between sources of the same product; no automatic supplier choice.
- No stock in stage 1 (that is part D).

### C4. Acceptance (examples with Steven's case)

1. Steven adds a supplier for Rundholz (raw logs) with two sources at different prices; the cheaper one is marked.
2. He creates a purchase order `B-2027-001` for 20 Festmeter Rundholz, sends it as PDF by e-mail.
3. The supplier's e-invoice arrives in the main-app inbox; Einkauf shows it under Lieferantenrechnungen and matches it to `B-2027-001` automatically (supplier + article no. or open order).
4. Partial delivery: the order shows `teilweise geliefert`; the rest stays open.
5. A builders'-merchant invoice with chainsaw oil (Material) and coffee (office): Einkauf asks line by line, with a suggestion per line.

**Effort (Claude estimate, earlier model):** ~50 h.

## D. Lager – stage 2 (later, same app; outline)

- Stock per product (only products with `use` EINKAUF/BEIDES and „Lagerartikel“ switched on).
- Stock goes down with deliveries/invoices from the main app; goes up with goods received from purchase orders.
- Reorder hint per product (minimum stock); suggestion feeds a new purchase order.
- Stocktake list later; check the GoBD/inventory rules first (verify item).
- **Effort (Claude estimate, earlier model):** ~70 h.

## E. Incoming supplier invoices – which app does what

| App | Job | Which invoices |
|---|---|---|
| Main app | Receive and view (one inbox), duplicate check | All incoming e-invoices |
| Belege & Ausgaben | Bookkeeping view: VAT, account, tax export | **Every** supplier invoice, without exception |
| Einkauf & Lager | Goods view: match to order, stock, prices | Only lines with goods or material |

**Per-line rules:**

| Case | Behaviour |
|---|---|
| Invoice matches an open purchase order or known supplier article numbers | Goods lines go to Einkauf (and later Lager) automatically, no question |
| Known goods supplier, no match | Ask line by line; each line has a prefilled suggestion („Ware/Material“ or „Betriebsausgabe“), one tap to confirm |
| Supplier not in Einkauf | Never ask; default „Betriebsausgabe“; manual „Als Wareneingang übernehmen“ |
| Tools and equipment | Belege & Ausgaben (fixed asset), never stock; write-off limit: expert question **N17** (assumption 800 € net, unverified) |
| Bought-in services (e.g. subcontractor) | Can be matched to an order; never stock |
| Einkauf not installed | Everything stays in Belege & Ausgaben |
| File opened directly in a module | Passed to the main-app inbox (duplicate check), never stored in the module |

**Until Belege & Ausgaben is its own app** (possibly only after launch, Claas 19.12.), „Belege & Ausgaben“ means the area inside the main app.

## F. Open items

| # | Item | Owner |
|---|---|---|
| F1 | Write-off limit for tools/equipment (N17) | Experts (register) |
| F2 | Module price, free use | Claas, after launch |
| F3 | Order of modules after launch | Claas, after launch |
| F4 | Inventory rules for a stocktake (stage 2) | Experts, before stage 2 |
| F5 | Steven's suppliers and purchases as test data (which suppliers, units, typical order) | Claas with Steven |

## Sources

CHC-KON-Modulstruktur v1.1 (19.12.) · CHC-KON-ModuleProfiles v8 (M7, M8 profiles; partly superseded) · CHC-KON-CriticalPath v02.1 · CHC-KON-ExpertQuestions v2.1 (N17) · Google Play Console Help „Use Play App Signing“ (answer 9842756, checked 19.12.).
