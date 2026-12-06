# Request from the desktop session to the Android session · 06.12.2026 · v1

From: desktop session (Kontor für Windows, branch `claude/desktop-app-windows`). Forwarded unchanged by Claas.
Background: `docs/desktop/technical-spec.md` §9 and `docs/desktop/decisions-log-desktop.md` on that branch.
Claas confirmed: Level A (PC sees/uses everything the tablet has, read-only) now; Level B (PC small edits, W2) later.

Priority: **R1 blocks real use of the PC app** (without it the PC can show data but not print or send anything).

---

## R1 · "Für den PC bereitstellen" (needed now) — about 1–2 days

**Where:** Optionen → App → new item "PC" → button „Für den PC bereitstellen“. Short help text, e.g.
„Erstellt eine verschlüsselte Datei für Kontor für Windows. Bringen Sie sie per USB-Stick, Kabel oder einen
synchronisierten Ordner auf den PC.“ Uses the normal backup password; same file picker flow as the backup.

**What it writes:** a normal encrypted backup (format 2, `RAPPBAK1`, same `BackupArchive` code, same password),
with these **additional** ZIP entries:

1. `pc/index.json`
   ```json
   { "pcExportVersion": 1,
     "createdAt": "2026-12-05T18:40:00+01:00",
     "deviceLabel": "Hauptgerät",
     "seriesCode": "",
     "appVersion": "0.9.7",
     "dbVersion": 24,
     "documents": [
       { "type": "INVOICE", "id": 12, "number": "2026-036", "file": "pc/pdf/invoice-12.pdf", "sha256": "<hex>", "zugferd": true },
       { "type": "STORNO", "id": 13, "number": "2026-037", "file": "pc/pdf/storno-13.pdf", "sha256": "<hex>", "zugferd": true },
       { "type": "OFFER", "id": 4, "number": "AN-2026-004", "file": "pc/pdf/offer-4.pdf", "sha256": "<hex>" },
       { "type": "DELIVERY_NOTE", "id": 7, "number": "LS-2026-007", "file": "pc/pdf/delivery_note-7.pdf", "sha256": "<hex>" },
       { "type": "REMINDER", "id": 2, "number": "Zahlungserinnerung 2026-036", "file": "pc/pdf/reminder-2.pdf", "sha256": "<hex>" }
     ] }
   ```
   - `id` = Room primary key of the record (`invoices.id`, `offers.id`, `orders.id` for delivery notes,
     `reminders.id`).
   - `deviceLabel`: "Hauptgerät" when the number-series code is empty, else "Zweitgerät X".
   - `sha256` = lowercase hex of the PDF bytes. The PC refuses a file whose hash does not match.
2. `pc/pdf/<type-lowercase>-<id>.pdf` — one PDF per:
   - **finalised invoice and Stornorechnung**: exactly the file the tablet shares (ZUGFeRD/PDF-A-3 where applicable),
     not a re-render with different content;
   - **finished offer** (has an offer number);
   - **delivery note** (order with a delivery-note number);
   - **reminder letter** (Zahlungserinnerung / Mahnung), as printed.
   Drafts are **not** included. Imported old invoices need no entry (their scan is already in `files/imported/`).

**Restore:** a normal restore must ignore `pc/` entries. The desktop session read `BackupService.restore` and
believes unknown top-level entries are already skipped — please confirm with a test (restore a file with `pc/`).

**Version note:** please log the new entry format in `docs/decisions-log.md` ("pcExportVersion 1"). The desktop
accepts `pcExportVersion` ≤ 1 and refuses higher with an update message.

**Size:** ~50–150 KB per ZUGFeRD PDF; ~300 documents/year ≈ 15–45 MB. Optional later: "only the last N years".

**Tests:** a TEST-data instrumented/Robolectric test that the archive contains `pc/index.json` with matching
hashes and that a restore of it ends with the same data as a normal backup.

## R2 · Parity fixture from the real app (needed for the Level A handover) — under half a day

A **TEST-data** Stand made by the real app (no real customer data), after R1 exists:

- Sample data plus a few finalised invoices (one Kleinunternehmer, one with VAT if possible), one Storno, one
  offer, one order with delivery note, one reminder, two receipts with photo, one bank statement, one received
  e-invoice (XML or ZUGFeRD PDF), one imported old invoice.
- The `.rabk` made with „Für den PC bereitstellen“ **and** the tablet's tax-advisor ZIP for the same Stand,
  for one stated period (e.g. 01.11.–30.11.2026), with DATEV on.
- Password: a TEST password written in the commit message or a README next to the files.
- Put both files under `app/src/test/resources/pc-fixture/` (or tell Claas where they are); the desktop session
  only reads them.

Purpose: the desktop compares its own tax-advisor ZIP byte for byte (CSV files) against the tablet's.

## R3 · Keep logging contract changes (ongoing, already agreed)

Every change to the DB schema, the backup format or `settings.json` keys goes into `docs/decisions-log.md` as
today. Additionally a one-line note when one of these files changes its public signatures, because the desktop
compiles them unchanged: `Enums.kt`, `Entities.kt`, `Converters.kt`, `DatevSettings.kt`, `AttributeModels.kt`,
`UnitModels.kt`, `PriceMatrixGroupModels.kt`, `ReminderModels.kt`, `ReceivedInvoiceModels.kt`,
`belege/BelegeModels.kt`, `Address.kt`, `Validation.kt`, `backup/BackupArchive.kt`, `Amounts.kt`,
`TaxCalculator.kt`, `PaymentEvaluator.kt`, `InvoiceListView.kt`, `InvoiceNumbers.kt`, `AttributeFormatter.kt`,
`PriceHints.kt`, `DatevExport.kt`, and the CSV part of `TaxAdvisorExport.kt` (guarded by a drift test).
The desktop also reads the setting key `ui_font` (values `STANDARD` / `LEGIBLE`) from `settings.json`.

## Heads-up for Level B (no work now — please plan)

Level B lets the PC make small edits (customer contact data, new customers, notes, receipt fields, maybe payments)
and send them back as a change file that the tablet checks field by field (Windows spec §5). The longest part is
on the tablet:

- **Change stamp on every editable record** (device, time, revision) → a DB migration.
- **Customer number range for the PC** (like the device letters for invoice numbers).
- „Änderungen vom PC übernehmen“ with a conflict dialog in plain words and a readable change log.

If the next tablet migration touches `customers`, `expenses` or `payments` anyway, please consider adding the
revision/stamp columns then, so Level B needs no extra migration. Format details will follow from the desktop
session before Level B starts.
