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
