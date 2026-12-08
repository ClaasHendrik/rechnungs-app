# Handover: main-app gaps from the industry packages (08.12.2026)

For: the instance working on the main app (Android, 0.7 and later). Source: CHC-KON-M11-P1-Brennholz v2 (section 0) and CHC-KON-M11-UseCases v1 (section 6), both in `docs/` on branch `claude/sharp-ride-u4hvcl`.

**Decided by Claas (08.12.): these go on the main-app list. P1 Brennholz cannot be published before F2, F6, F12 and F13 exist.**

| ID | Gap | Why | Code today |
|---|---|---|---|
| F2 | Category field on products (catalogue category: Brennholz, Lieferung, Dienstleistung …) | Package part 5, reports | `Product` has no category; the app's „Kategorien“ are attribute categories |
| F6 | „Übungsdaten löschen“ also removes practice products (prefix „TEST“) | Packages ship practice data with invented prices | `PracticeData` keeps products |
| F12 | Bulk price change („Alle Preise ändern“: + % or + € per unit, by group, preview, old invoices unchanged) | Season price change; P1 has 18 wood entries + 4 delivery tiers | none; one-by-one edit only |
| F13 | Price table with 1–3 dimensions (P1 now uses 2: Holzart × Trocknungsgrad) | Delivery is a separate item (Claas, 08.12.) | `PriceMatrix` / Basisdaten require exactly three lists (Holzart, Qualität, Lieferart) |

**Also needed by wave-1 packages (from UseCases v1, section 6; not yet confirmed as a list by Claas):**
package mechanism (load file, setup questions, verification record) · quotes (B2) · partial/final invoices · § 13b note per case (construction vs. EU) · service period „Leistungszeitraum von–bis“ + text placeholders ({Tage}, {von}, {bis}, {Monat}) · e-invoice output (B1) · recurring invoices (M12) · customer tax status → VAT suggestion on new lines · payment type per payment instead of per invoice (F5, later).

**Content decisions that affect the app (Claas, 08.12.):** default unit „Ster“ (as today) · the package replaces the button „Beispielkategorien für Brennholz laden“ (which still creates „Stücklänge“) · Stapeln is a flat fee · delivery = four flat-rate tiers, no km billing.
