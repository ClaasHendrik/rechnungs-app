# Request from the desktop session to the Android session · Level B · 06.12.2026 · v2

From: desktop session (Kontor für Windows, App 1 „Büro“).
**Changed against v1:** only item 6 (the per-area switch belongs to App 2 „Verwaltung“, a separate Windows program).
 Forwarded unchanged by Claas. Decisions: `docs/desktop/decisions-log-desktop.md`
(06.12.2026 · Level B decisions) on branch `claude/desktop-app-windows`.
**Timing:** Level B starts on the PC after Level A is closed (R1/R2 from the earlier request). The tablet part below can
run in parallel; the exact change-file format follows from the desktop session before either side codes the import.

## What Level B is

The PC makes small edits and sends them back as an encrypted **change file**. The tablet checks each change field by
field, applies what is safe automatically and asks the user about real conflicts. The PC never touches finalised
invoices, numbering, prices, settings, payments or deletion of tablet data.

PC edits: customer contact data (incl. completing draft customers), new customers, internal notes on invoices / offers /
orders, receipt fields and new receipts (with photo/PDF).

## Tablet work (estimate 6–10 days)

1. **Change stamps** (DB migration): `customers`, `expenses`, and the note fields need a revision counter and
   last-changed (device, time), so the tablet can tell "changed only on the PC" from "changed on both sides".
2. **Internal notes** on `invoices`, `offers`, `orders` (new column, never printed, never in PDF/ZUGFeRD/CSV export;
   shown in the detail view; editable on the tablet too).
3. **Receipt lock (Claas: lock after the tax-advisor export):** once a receipt was part of an export, its booking
   fields (date, supplier, gross, VAT rate, category, paid with, receipt no.) can only be changed as a documented
   correction (old value, new value, when, device, short reason). Applies to edits on the tablet **and** to changes
   coming from the PC. Please mark exported receipts (e.g. `exportedAt`). To be confirmed with the tax advisor.
4. **„Änderungen vom PC übernehmen“** (Optionen → PC): open the change file (backup password), show a summary
   („5 Änderungen: 2 Kunden geändert, 1 neuer Kunde, 2 Belege“), apply non-conflicting ones, conflict dialog per
   field in plain words with both values, readable change log (who/what/when, conflict decisions).
5. **New customers from the PC** get their customer number on take-over (tablet = main device for customers in B).
   Duplicate hint (same name + address) before creating.
6. **„Main device per area“ – prepare only:** the change file names the owning device per area; in B the tablet is
   main for everything. The per-area switch will live **only in App 2 „Verwaltung“** (a separate Windows program for
   the proficient/admin user, sold separately; Claas 06.12.2026). App 1 „Büro“ and the tablet just follow it.
   Nothing to build for this on the tablet in B beyond reading/writing the owning device.
7. **Export log merge:** the PC's export-log lines (same format as `ExportLog`) arrive in the change file and are
   appended to the tablet's log marked „(PC)“.
8. After take-over, the next „Für den PC bereitstellen“ file must contain the applied state, so the PC can clear its
   pending list.

## What the desktop session delivers before coding starts

The change-file format (JSON inside the encrypted container: entity, id or temporary id, field, old value, new value,
base revision, owning device, timestamp) and test files with TEST data for both directions.
