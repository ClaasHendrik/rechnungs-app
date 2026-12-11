# Handover — Branchenpakete (M11, industry packages): main-app gaps

From: the industry-package session (branch `claude/sharp-ride-u4hvcl`), 08.12.2026. Checked against this branch at commit 8258f81 (0.9.9, build 722).
Full package spec: `docs/strategy/CHC-KON-M11-P1-Brennholz-261208-v2.md` (copied here; section 0 = findings, end = expert sheet).

**Decided by Claas (08.12.2026): F2, F6 and F12 go on the main-app list. P1 Brennholz (the first industry package) cannot be published before they exist.** Packages are free and are the onboarding (M11, ModuleProfiles v7).

## 1. Gaps still open in 0.9.9 (decided)

| ID | Gap | Why | Code in 0.9.9 |
|---|---|---|---|
| F2 | Catalogue category on products (e.g. Brennholz · Anzünden & Briketts · Lieferung · Dienstleistung) | Package part 5; reports | `Product` has no category; „Kategorien“ in the app are attribute categories (axes) |
| F6 | „Übungsdaten löschen“ also removes practice products (name prefix „TEST“) | Packages ship practice data with invented prices for guides/tests | `PracticeData` keeps prices/products |
| F12 | Bulk price change: „Alle Preise ändern“ (+ % or + € per unit, per price table/category, preview old/new, finished invoices unchanged) | Season price change; P1 = 18 wood entries + 4 delivery zones + items | none (one-by-one edit) |

## 2. Risk to fix before any non-KU user gets P1 (F14)

`PriceMatrixGroups.ensureBrennholz` and `Lieferzonen.migrate` default to `TaxRateType.REDUCED` (7 %) for firewood and the four delivery zones. The firewood VAT rate (and whether delivery follows it) is **not verified** – it is item 1 and 3 on the expert sheet (Dr. Henke, Jens and others). No effect under § 19 (Steven), but a wrong default for every non-KU seller, and Claas ranks a wrong VAT default as the biggest trust risk. Proposal: no preset rate for non-KU users until verified; the package asks at setup (P1 part 8, question Q2). **Needs Claas's decision; nothing changed here.**

## 3. Already in 0.9.9 (my earlier list was based on 0.6.2 – no action)

Price tables with 1–3 axes (F13) · delivery as its own line with four zones (Lieferzonen, matches Claas's decision for P1) · e-invoice output ZUGFeRD / XRechnung with buyer reference · Angebote and Aufträge (in progress) · EU VAT-ID check on customers.

## 4. Also needed by wave-1 packages (P1, P2, P6) – not yet confirmed as a list by Claas

Package mechanism (load file, setup questions, verification record per package) · partial/final invoices (P2 release blocker) · § 13b note per case (construction vs. EU) · „Leistungszeitraum von–bis“ + text placeholders ({Tage}, {von}, {bis}, {Monat}) · recurring invoices (M12, main app) · customer tax status → VAT suggestion on new lines · payment type per payment rather than per invoice (F5, later).

## 5. Content decisions that touch the app (Claas, 08.12.2026)

Default unit „Ster“ · Stapeln as flat fee · delivery = four flat-rate zones, no km billing · general terms in the package (frisch / luftgetrocknet / kammergetrocknet; Nadelholz, Mischholz) – Steven keeps his own · the package replaces the button „Beispielkategorien für Brennholz laden“ · setup questions + verification record for all packages.


---

# Update 09.12.2026 — P2 Handwerk and P6 IT & Beratung (checked against 0.9.10, build 723)

Thanks for 723: F2 (Warengruppe), F6, F12 and F14 (option b) close all P1 gaps. Specs: `docs/branchenpakete/` on branch `claude/sharp-ride-u4hvcl` (this branch merges `claude/eager-ride-0wcwep`; nothing is pushed to the dev branch any more).

**Not yet decided by Claas** – these are the gaps the two specs found; Claas confirms the list per package (decisions at the end of each spec).

| ID | Gap | Packages | Blocks | Code in 0.9.10 |
|---|---|---|---|---|
| H1 | Abschlags- und Schlussrechnung (final invoice deducts partial invoices incl. VAT) | P2 (P6 later) | **P2 release** | none |
| H3 = I1 | „Leistungszeitraum von–bis“ instead of / besides Leistungsdatum | P2, P6 | **P6 ship set** | `Invoice.performanceDate` only |
| I2 | Wiederkehrende Rechnungen (M12, decided as main app 06.12.) | P6 | guide P6-04 | none |
| H2 = I7 | Printed note per invoice („Hinweis auf der Rechnung“), filled from package text blocks | P2, P6 | several guides | `Invoice.notes` is internal only |
| I5 | Print the **customer's** USt-IdNr. on the PDF (EU reverse charge) | P6 | correct RC invoice (verify § 14a) | only in ZUGFeRD XML (`ZugferdXml.kt:155`) |
| I4 / H5 | Customer status → VAT suggestion on new lines (EU-Unternehmen → Reverse Charge; new flag „Bauleistender Unternehmer (§ 13b)“) | P6, P2 | — | status is informational |
| I3 | Unit „Monat“ in `UnitSeeds` (+ migration seed list) | P6 | retainer items | missing |
| H4 | Automatic line „Enthaltene Arbeitskosten: … €“ from Warengruppen Arbeitszeit + Anfahrt (§ 35a) | P2 | — | builds on F2 |
| I6 | Rate/note „nicht im Inland steuerbar“ for non-EU B2B services | P6 | after expert check | ZERO is labelled „§4 UStG“ |
| H8 | Rate „0 % (§ 12 Abs. 3 UStG)“ for photovoltaic installations | P2 (Elektro) | after expert check | — |
| H9 | Check: does the app compute Skonto? | P2 | — | unknown |
| I8 | Time-sheet attachment to an outgoing invoice (later) | P6 | — | — |

Placeholders in text blocks ({Tage}, {von}, {bis}, {Monat}) and the package mechanism (load file, setup questions, verification record) remain as listed above.

# Update 10.12.2026 — P5 Fotografie & Design, P8 Reinigung, P3 Garten & Hausmeister (checked against 0.9.13, commit „729“, versionCode 728)

Specs: `docs/branchenpakete/CHC-KON-M11-P5-Fotografie-Design-261210-v1.md`, `…-P8-Reinigung-261210-v1.md`, `…-P3-Garten-Hausmeister-261210-v1.md`. Builds 724–729 added no package features; every gap above is still open. **Not yet decided by Claas.**

**Correction to IndustryPackages v3:** v3 says recurring invoices are „already in the main app“ (reason for P8 in wave 2). They are not: 0.9.13 has instalments on one invoice (`installmentCount`, `InstallmentInterval`), no recurring invoices.

| ID | Gap | Packages | Blocks | Code in 0.9.13 |
|---|---|---|---|---|
| R1 = G1 = I2 | Wiederkehrende Rechnungen (M12) **with season months** (only April–October etc.), drafts at month end, end date; bulk price change (F12) must include them (R9) | P8, P3, P6, P7 | **P8 and P3 ship sets**, P6-04 | none |
| D1 = H1 | Anzahlungsrechnung + Schlussrechnung that deducts deposits incl. VAT | P5, P2, P6 later | **P5 ship set**, P2 release | none |
| R3 = G2 (+ I3) | Units „Monat“ and „Einsatz“ in `UnitSeeds` | P8, P3, P6 | contract items | missing |
| R8 = G9 | Payment type „Lastschrift“ + SEPA mandate reference + pre-notification text (SEPA file later) | P8, P3, P7 | — | cash / transfer / other |
| R4 | Customer flag „Gebäudereiniger (§ 13b)“ → Reverse Charge suggested (same mechanism as H5/I4) | P8 | — | rate and note exist |
| R5 = G4 | § 35a labour-cost line (= H4) and printed note per invoice (= H2) – also for property managers (tenants) | P8, P3, P2 | — | — |
| D4 | Intro text per invoice + placeholders ({Datum}, {Anlass}, {Objekt}, {Monat}) – today one global `introText` | P5, P8, P3 | — | `BusinessSettings.introText` |
| R6/R7 | Package labels: „Objektadresse“ for the delivery address, „Leistungsnachweis“ for the delivery note | P8, P3 | — | later |
| G5 | Photos as proof on an outgoing invoice (or M10) | P3 | — | later |
| X1 | **Exemption note missing on the PDF:** rate ZERO („0 % steuerfrei (§4 UStG)“) prints no note; `taxNote()` covers only § 19 and § 13b. An exempt invoice must name the exemption (verify § 14 Abs. 4 Nr. 8 UStG). Matters for P6 V5 (training), P4 (§ 4 Nr. 14), P7 (§ 4 Nr. 21) | P6, P4, P7 | correct exempt invoices | `InvoicePdfRenderer.taxNote()` |
| X2 | Skonto on outgoing invoices: not computed (only in Belege/DATEV) – answers H9 | P2 | — | text block only |

**Decided by Claas (10.12.2026):**
1. **Recurring invoices (M12) go next on the main-app list** – with season months (only April–October etc., P3 G1), drafts at month end, an end date, and the bulk price change (F12) covering them (P8 R9).
2. **Price tables for P8 and P3: hourly rates** (Leistung/Tätigkeit × Zeit); monthly contract fees are one item per object, not a matrix.
3. **The app is likely to adapt to the chosen Berufsgruppe** (Claas is weighing it; plan as if it will happen). If so, **units and related points come first**: units „Monat“ and „Einsatz“ (R3 = G2 = I3), unit seeds per Berufsgruppe, and the related labels („Objektadresse“, „Leistungsnachweis“, R6/R7).
4. „Berufsgruppe“ is the German term for G01–G13 in all package texts (P1 v3, P2 v2, P6 v2 rebuilt on the package branch).

5. **P5 usage rights:** no preset VAT rate until the experts answer (shown „– bitte prüfen –“); afterwards a setup question „Berechnen Sie Nutzungsrechte mit 7 %? (mit Ihrer Steuerberatung geklärt)“ with the experts' answer as the default.

**Requests to the dev session (Claude's recommendations, Claas: go 10.12.2026):**
- `docs/strategy/CHC-KON-M11-P1-Brennholz-261208-v2.md` is an older P1 copy with the same name and version as the package-branch file but without the 09.12. update. Remove it (the package branch is the source).
- Commit „729“ (`b905f4a`) left `versionCode = 728`. Bump it before any 729 APK is handed over.
- X1: rate ZERO prints no exemption note on the PDF (`InvoicePdfRenderer.taxNote()`); please check against § 14 Abs. 4 Nr. 8 UStG when the exemption cases come (P6 V5, P4, P7).

# Update 11.12.2026 — P4 Massage & Kosmetik, P7 Musik- & Nachhilfeunterricht (P4 checked against 0.9.13; P7 v2 and this section re-checked against 0.9.15, build 730 `f70b32f`)

Specs: `docs/branchenpakete/CHC-KON-M11-P4-Massage-Kosmetik-261211-v1.md`, `…-P7-Unterricht-261211-v2.md`.

**Build 730 closes package gaps – thank you.** Recurring invoices close R1 = G1 = I2 = U1 in large part: monthly plans, season months, end date, month-end drafts, „Alle abschließen“, bulk price change for plans. `performanceEndDate` closes R2 = I1 (Leistungszeitraum, also in the XRechnung). Still open for the packages:
- **U1a – bill at the start of the period** (option per plan). Lesson fees (P7) and many contracts are paid in advance; today a draft appears on the period's last day.
- **Proration of a shortened last period:** the end date shortens the Leistungszeitraum but not the price, with no hint (Claude's review of 730, R2).
- **Double-billing guard:** nothing checks whether an invoice for a period already exists, e.g. after restoring an older backup or on a second device (review of 730, R1). Please fix this before the catch-up is relied on.
- Editing a plan cannot add lines (your gap list); bulk price change covers only lines linked to a product.
- Units „Monat“/„Einsatz“/„Einheit“/„Behandlung“ (R3 = G2 = I3 = U7 = K8) and the exemption note X1 are unchanged in 730. With these, all eight packages are specified. **Not yet decided by Claas** – the decisions at the end of each spec are open.

**Two cross-cutting findings (all packages, not only P4/P7):**
- **K1 – cash-register question.** The app records cash payments (PaymentType CASH, P1 „bar bei Lieferung“). Whether that makes it an „elektronisches Aufzeichnungssystem mit Kassenfunktion“ under § 146a AO / KassenSichV (TSE, receipt duty, registration) is P4 expert item 1 and goes to the experts first. No code change until answered – but if the answer is „yes“, the main app must react, not only P4.
- **K4 – gross prices off by 1 cent.** The product editor accepts a gross price and stores net with 4 decimals; the invoice rounds net per line to cents and then adds VAT. A 45,00 € gross price prints 45,01 €; at 19 %, 24 of 141 whole-euro prices from 10 € to 150 € are off by ±1 cent (e.g. 13 → 12,99, 24,90 → 24,89). Proposal: invoice mode „Endpreise (brutto)“ that keeps the gross line amount and takes VAT out of it (expert item P4-6 checks it is allowed). Matters for every package with private customers.

| ID | Gap | Packages | Blocks | Code in 0.9.13 |
|---|---|---|---|---|
| K1 | Cash-register question (§ 146a AO) – expert answer first | all, P4 | **P4 ship set** | PaymentType CASH exists |
| K4 | Invoice mode „Endpreise (brutto)“ | P4, P7, private customers of P3/P5/P8 | — | gross entry in the product editor only |
| K2 | Walk-in customer („Laufkundschaft“) without personal data, never printed as an address (small-amount invoice ≤ 250 €, verify § 33 UStDV) | P4 | P4-01 in part | `Invoice.customerId` not null |
| K3 | Payment type „Karte (EC/Kredit)“ | P4 | — | TRANSFER / CASH / OTHER |
| K5 | Vouchers (sale, number, remaining value, redemption, expiry; single- vs multi-purpose VAT) | P4, P5-09 | P4-03 | none |
| K6 | Multi-visit cards (10er-Karte, counted down) | P4 | P4-02 | none |
| K8 / U7 | Units „Behandlung“ (P4), „Einheit“ = 45 min lesson (P7), „Monat“ (= R3) | P4, P7 | — | missing |
| U1a | Recurring invoices: bill at the start of the period; proration; double-billing guard | P7 (and P8/P3 contracts paid in advance) | — | recurring invoices since 730 (drafts at period end) |
| U3 | Pupils as persons under a customer (payer ≠ participant) – later; workaround: name in the line text | P7 | — | — |
| X1 | Exemption note for rate ZERO – now also P4 (§ 4 Nr. 14 a, prescriptions) and P7 (§ 4 Nr. 21, teaching) | P4, P6, P7 | P4-04, P7-05 | `taxNote()` § 19/§ 13b only |
| H2 | Printed note per invoice – P7 needs it for the approval reference (Bildung und Teilhabe) | P2, P7 | — | — |

**Good news found while writing P7 (U2):** one annual invoice with 12 monthly instalments (`installmentCount` 12, monthly) already covers the most common music-school model. P7's main guide works today. With recurring invoices in 730 the stop-gap role for P8/P3 is no longer needed; for fees paid in advance it stays the way until U1a.

**Content rules (no code):** P4 adds no health-data fields (Art. 9 GDPR, K9); P7 stores no data about children beyond the name on the line (U11).
