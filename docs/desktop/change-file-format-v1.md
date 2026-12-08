# Change file „Änderungen vom PC“ — format v1 (Level B)

Owner: desktop session. Status: **draft v1, 08.12.2026**. The tablet import (Android session, request Level B v3, items 4–8)
and the PC writer (Büro 0.3.0-preN) both implement exactly this.
Decisions: `decisions-log-desktop.md` (06.12. Level B decisions; 08.12. Level B and App 2).

## 1. Principles

- **The tablet stays master** (option B, Claas 08.12.2026). The PC never writes into a Stand. It writes a separate
  change file. The tablet checks every change field by field, applies the safe ones automatically and asks the user
  about real conflicts.
- **What the PC may change (B):**
  - customer contact data, including completing draft customers;
  - new customers;
  - internal notes on invoices, offers and orders;
  - receipt fields and new receipts (with photo/PDF).
- **What the PC never changes:**
  - finalised documents and numbers;
  - prices and settings;
  - payments;
  - deletion of tablet data.
- The PC's export-log lines and its tax-advisor exports travel along, so the tablet can merge its log and lock
  receipts (`exportedAt`).
- One change file holds **all** of a PC's pending changes against **one** Stand. Changes are listed in the order they
  were made. A later change to the same field replaces the earlier one on the PC before writing (last value wins);
  `old` is always the value **in the Stand**.

## 2. Container

| Item | Value |
|---|---|
| File name | `Kontor_Aenderungen_vom_PC_<yyyy-MM-dd_HHmm>.kaen` |
| Encrypted | `RAPPBAK1` container of `BackupArchive.encrypt` (PBKDF2-HMAC-SHA256, AES-256-GCM), **backup password of the Stand it is based on**. |
| Not encrypted | Plain ZIP, only if the Stand itself was a plain ZIP (tablet without backup password). |
| Inside (ZIP) | `aenderungen.json` (UTF-8) and `files/belege/<name>` per new or replaced receipt file. |

**Flag:** the tablet must refuse a `.kaen` file in „Sicherung wiederherstellen“ with a clear message
(„Das ist eine Änderungsdatei vom PC – bitte unter Optionen → PC → Änderungen vom PC übernehmen öffnen.“). The other
way round, a backup picked in „Änderungen übernehmen“ needs the same kind of message.

## 3. `aenderungen.json`

```json
{
  "kind": "kontor-aenderungen",
  "formatVersion": 1,
  "id": "6d1f0a52-…",                  // UUID of this file; the tablet reports it back (§6)
  "createdAt": "2026-12-08T15:30:00+01:00",
  "pc": { "deviceId": "pc-3fa81c09", "label": "Büro-PC", "app": "Kontor Büro 0.3.0-pre1" },
  "base": {                             // the Stand the PC worked on
    "createdAt": "2026-12-05T18:40:00+01:00",   // pc/index.json createdAt
    "tabletDeviceId": "android-1a2b3c4d",       // device_info.deviceId inside the Stand
    "deviceLabel": "Hauptgerät",
    "dbVersion": 27
  },
  "owners": { "customers": "tablet", "receipts": "tablet", "notes": "tablet" },
  "changes": [ … ]
}
```

- `owners` names the main device per area (prepared, decided 06.12.). In B it is always `"tablet"`. App 2 will later
  write other values. A tablet that reads anything other than `"tablet"` refuses the file ("Diese Änderungsdatei
  erwartet ein anderes Hauptgerät").
- `base.tabletDeviceId` lets the tablet warn if the file comes from a Stand of another tablet.

### 3.1 A change

```json
{ "seq": 3, "at": 1796736000000, "entity": "customer", "op": "update", "id": 12, "baseRev": 4,
  "fields": { "email": { "old": "alt@example.test", "new": "neu@example.test" } } }
```

| Field | Meaning |
|---|---|
| `seq` | 1, 2, 3 … in the order the user made the changes. |
| `at` | Epoch ms UTC of the user's last edit of this record. |
| `entity` | `customer`, `invoice`, `offer`, `order`, `expense`. |
| `op` | `update`, `create`, `exported` (expense only), `logLines` (no entity). |
| `id` | The tablet's row id (update / exported). |
| `tempId` | `create` only: `pc-<n>`, unique in this file. Other changes in the same file may reference it, e.g. `customerTempId` is reserved for later. |
| `baseRev` | `update` only: `rev` (customer/expense) or `internalNoteRev` (invoice/offer/order) in the Stand when the PC read it. |
| `fields` | Column name → `{ "old": v, "new": v }` (`old` omitted for `create`). Only fields that differ. |
| `reason` | `expense` `update` of a booking field when `exportedAt` is set in the Stand: required short reason (goes into `expense_corrections.reason`). |

### 3.1a Change id (`cid`, added 08.12.2026)

Every entry in `changes` has `"cid"`: a UUID for `update`/`create`, `"exported-<file id>"` and `"log-<file id>"` for
the special changes. The tablet copies it into its acknowledgement (section 6).

### 3.2 Fields and value encoding

Column names and encodings are those of the tablet's database (schema 27). In JSON: text as string, Boolean as `true`/`false`, `LocalDate` as ISO
`"2026-11-08"` (the DB stores the epoch day), money as a decimal **string** `"12.34"` (no floating point in JSON),
enums by `name`.

| Entity | `update` may carry | `create` |
|---|---|---|
| `customer` | `name`, `street`, `houseNumber`, `noHouseNumber`, `postalCode`, `city`, `country`, `email`, `phone`, `vatId`, `buyerReference`, `notes`, `isDraft` (only `true → false`), `postalConfirmed` (722 key `"DE|12345|ort"` or empty) | same fields; **never** `customerNumber` (the tablet assigns it on take-over, decided 06.12.) |
| `invoice` / `offer` / `order` | `internalNote` only | – |
| `expense` | `date`, `supplier`, `receiptNumber`, `gross`, `taxRate`, `category`, `paidWith`, `note`, `fileName` (new file in `files/belege/`) | same; `fileName` points into `files/belege/` |

- Not editable on the PC: `taxStatus`, `taxRelevant`, `customerNumber`, `inputTaxDeductible` (frozen at entry by the
  tablet from its own setting), `exportedAt`, stamps.
- A new customer is created with `isDraft = true` if mandatory address fields are missing. This is the same rule as
  the tablet's.

### 3.3 Special changes

```json
{ "seq": 9, "cid": "exported-<file id>", "at": …, "entity": "expense", "op": "exported", "ids": [3, 4, 7], "exportedAt": 1796736000000, "tempIds": ["pc-2"] }
{ "seq": 10, "cid": "log-<file id>", "at": …, "op": "logLines", "lines": [ "<line in ExportLog format>", … ] }
```

- `tempIds` in `exported` are receipts created on the PC in the same file (`create` with that `tempId`); the tablet
  maps them to the ids it assigned while applying.
- `exported`: receipts that went into a tax-advisor ZIP made **on the PC**. The tablet sets `exportedAt` if it is still
  null (the lock then applies from now on). This closes the D-W13 gap.
- `logLines`: the PC's export-log lines since the last take-over, in the tablet's `ExportLog` line format. The tablet
  appends them marked „(PC)“. The PC keeps its own hash chain; the tablet starts a new chain segment at the merge point
  (to be agreed in detail with the Android session if needed).

## 4. Checking on the tablet (field level)

For `update`, per field, against the current row:

| Current value | Rule |
|---|---|
| row's rev == `baseRev` | Nobody changed it on the tablet → apply. |
| == `old` | Tablet did not touch this field → apply (no conflict, even if rev moved). |
| == `new` | Same result on both sides → nothing to do, counts as applied. |
| anything else | **Conflict** → ask: „Am Tablet: X · Vom PC: Y – welchen Wert behalten?“ |
| row deleted on tablet | Show as „Kunde/Beleg wurde am Tablet gelöscht – Änderung verworfen.“ |

- `expense` with `exportedAt` set in the tablet's DB: booking fields need a reason. If the PC already sent one, it is
  used. Otherwise the tablet asks, as for its own edits. `note` stays free.
- `create customer`: duplicate hint (same name + address) before creating. The tablet assigns the customer number.
- Applying writes with `device_info.writingAs = pc.deviceId`, so the triggers stamp the PC as author.

## 5. Summary screen (tablet)

Example: „5 Änderungen vom PC: 2 Kunden geändert, 1 neuer Kunde, 2 Belege – 1 braucht Ihre Entscheidung“. The tablet
applies the non-conflicting changes, then shows one dialog per conflict and a readable change log
(who / what / when / decision).

## 6. Acknowledgement back to the PC (optional field, pcExportVersion stays 1)

The next „Für den PC bereitstellen“ file reports in `pc/index.json`:

```json
"appliedChangeFiles": [
  { "id": "6d1f0a52-…", "pcDeviceId": "pc-3fa81c09", "appliedAt": "…",
    "results": [ { "cid": "…", "seq": 1, "result": "applied" },
                 { "cid": "…", "seq": 2, "result": "applied", "newId": 41, "customerNumber": "10045" },
                 { "cid": "…", "seq": 3, "result": "keptTablet" }, { "cid": "…", "seq": 4, "result": "tookPc" },
                 { "cid": "…", "seq": 5, "result": "discarded", "why": "deleted" } ] }
]
```

**Results are matched by `cid`** (added 08.12., see 3.1a): every change carries a `cid` (UUID) that stays the same
while the PC resends an unchanged record, and changes when the PC edits the record again after sending. The PC clears
every pending change whose `cid` appears, so a resent file or a later edit can never be cleared by an older
acknowledgement. `seq` is informational. For a record with several conflicting fields the result is per record
(`keptTablet` only if the tablet kept every conflicting field); the PC therefore compares field by field with the new
Stand when it tells the user which values the tablet kept. It also shows which ones the tablet kept its own
value for. The field is **optional and additive**: `pcExportVersion` stays 1, and Büro 0.2.x ignores unknown index
fields. A version bump would make every installed 0.2.x refuse the tablet's next Stand. The tablet keeps the last 20
entries.

## 7. PC-side rules (Büro)

- **Pending changes** are stored on the PC under `<data>/Aenderungen/<tablet device id>/offen.json` (receipt files
  next to it in `dateien/`), per tablet, so they survive a restart and a newer Stand. Badges: „geändert – noch nicht
  am Tablet“, „neu – Nummer folgt“, „gesendet – wartet aufs Tablet“.
- **Newer Stand opened while changes are pending:** ask „senden / behalten / verwerfen“ (decided 06.12.). „Behalten“
  re-bases the changes: `old`/`baseRev` are taken from the new Stand, and changes the tablet already made identically
  are dropped.
- **One PC sends changes per tablet in B.** A second PC can view only. This is checked by `pc.deviceId` in the tablet's
  take-over log: the tablet warns if a second PC id appears.
- **TEST simulator** (Büro, TEST Stände only): applies a change file to the TEST Stand with the rules of §4. It writes
  the acknowledgement of §6 into a new TEST Stand, so the round trip can be tested before the tablet import exists.
  The simulator is not the reference: the tablet's import is. Its behaviour is pinned by `desktop/core/src/test/.../LevelBTest.kt` and `desktop/buero/src/test/.../LevelBUiTest.kt`.

## 8. Test files

**Status 08.12.: not created yet** (open item for the Android import; Büro 0.3.0-pre1 is tested with the TEST
simulator and the unit tests named in §7). Planned under `docs/desktop/tests/aenderungen/` (TEST data only):
- one change file per case (update without conflict, update with conflict, new customer, new receipt with photo,
  correction of an exported receipt, exported, log lines);
- the expected tablet result per case (JSON).

Both sides test against them.

## 9. Format v2 (Kontor Verwaltung, 08.12.2026)

`formatVersion: 2` is written only when a file contains one of the changes below; otherwise the PC keeps writing 1.
A tablet that only knows v1 refuses a v2 file as a whole (it never applies part of it). `owners` additionally lists
`products` and `settings` (always `"tablet"` under option B).

### 9.1 `entity: "product"` – update and create
Fields: `name`, `description`, `unit`, `unitId`, `defaultUnitPriceNet` (decimal string), `defaultTaxRate` (enum name),
`catalogGroup`. `unit` and `unitId` travel together (the tablet keeps the text label in step with its unit list).
Products have **no revision**: an update carries no `baseRev`, and the tablet decides per field by `old` (equal to the
tablet's value → apply; else conflict). Price-table cells (products with attribute values) are not sent.

### 9.2 `entity: "settings"` – update
One virtual record, `id: 1`, no `baseRev`. Field names are the keys of the backup's `settings.json`:
`businessName, ownerName, street, houseNumber, postalCode, city, country, email, phone, taxNumber, vatId, iban, bic,
bankName, datev_beraterNr, datev_mandantNr, datev_skr, datev_fiscalYearStartMonth, datev_accountLength` (all text).
Never sent: number series and counters, `isKleinunternehmer`, app options (`ui_font` etc.). Checked like 9.1.

### 9.3 `op: "merge"` (customers)
```json
{ "seq": 3, "cid": "…", "at": 1796…, "entity": "customer", "op": "merge", "id": 1, "baseRev": 0, "mergeIds": [3, 7] }
```
`id` = the customer that stays; `mergeIds` = customers merged into it. Proposed tablet behaviour (as simulated):
offers, orders and **draft** invoices of the `mergeIds` move to `id` (every table with a `customerId` column; invoices
only while `status = DRAFT`); a merged customer without issued invoices is deleted; one with issued invoices stays,
because an issued invoice's address must not change. Ack: `applied`, or `partial` with `why: "issuedInvoices"` and
`keptIds`; `discarded` / `why: "deleted"` when the kept customer or all `mergeIds` are gone. Pending PC edits of a
merged customer are dropped on the PC when the merge is made.

### 9.4 Device list in `pc/index.json`
```json
"devices": [
  { "deviceId": "…", "label": "Hauptgerät", "kind": "tablet", "app": "Kontor 0.9.x", "seriesCode": "A", "lastSeen": "2026-12-08T20:46:00+01:00" },
  { "deviceId": "pc-1a2b3c4d", "label": "Büro-PC", "kind": "pc", "app": "Kontor Verwaltung 0.1.0-pre1", "seriesCode": "", "lastSeen": "…" }
],
"owners": { "customers": "tablet", "receipts": "tablet", "notes": "tablet", "products": "tablet", "settings": "tablet" }
```
The tablet adds/updates a PC entry (label and app from the change file's `pc` block) whenever it applies a file from
it. `owners` values are `"tablet"` or a device id; today always `"tablet"`.

### 9.5 PC side
The PC's pending store (`offen.kpen`) carries `storeVersion: 2`; an older Kontor refuses a newer store instead of
treating it as empty.
