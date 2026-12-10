# Handover — Branchenpakete (M11, industry packages): main-app gaps

From: the industry-package session (branch `claude/sharp-ride-u4hvcl`), 08.12.2026. Checked against this branch at commit 8258f81 (0.9.9, build 722).
Full package spec: `docs/branchenpakete/CHC-KON-M11-P1-Brennholz-261208-v2.md` on branch `claude/sharp-ride-u4hvcl` (the package branch is the source; the stale copy in `docs/strategy/` was removed 10.12.2026). The current version of this handover, incl. the update of 10.12.2026, is on that branch too.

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
