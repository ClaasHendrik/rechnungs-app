# Belege & Ausgaben as its own app later: preparation (S, 18.12.2026)

M #11.2. Goal: `belege/` could later be lifted into its own app (like the Scanner) without rewriting the rest. No schema
change, no visible change for users (one exception, see "Entry points").

## Rest of the app → Belege: only three objects

Code outside `belege/` uses Belege only through these, all owned by the module:

| Object | For | Used by |
|---|---|---|
| `BelegeEntry` | screens (overview, receipt editor, statement editor, bank statement import, payments card on Offene Posten), `isCamt`, `hasData`, `receiptExists` | MainActivity, Modules, OffenePostenScreen |
| `BelegeExportSource` | export and checks: `forPeriod` → `Bundle` (counts, missing statement months as labels, DATEV `bookings`, `zipParts()` for the ZIP, `receiptIds`), `markExported`, `accountCategories` / `category(key)`, `deletePracticeReceipts` | TaxAdvisorExport, DatevExport, DatevSettings, HandoverCheck, PracticeData |
| `BelegeBackupPart` | the module's tables and files folder; `anonymiseForSupport` | SupportExport |

Removed in this step (were direct uses of internals):

- **DatevExport / DatevSettings:** used `Expense`, `ExpenseCategory`, `PaidWith`. Now `BelegeExportSource.Booking`,
  `AccountCategory` and `Contra`.
- **TaxAdvisorExport:** built `Belege.csv`, `Belege_Korrekturen.csv` and the file names itself and read the corrections
  table. Now it writes `zipParts()` and calls `markExported`.
- **HandoverCheck:** used `monthsWithoutStatement` / `monthLabel` and the internal lists. Now it uses
  `missingStatementMonths`, `receiptsWithoutFile` and `isEmpty`.
- **PracticeData** deleted receipts itself. Now `deletePracticeReceipts`.
- **SupportExport** anonymised Belege tables with its own SQL. Now `BelegeBackupPart.anonymiseForSupport`, which also
  covers the 37 table `bank_lines` (names, IBAN, reference). That table was missing from the support copy before:
  **a privacy gap fixed in passing**.
- **MainActivity:** screens, `isCamt` and the draft check go through `BelegeEntry`. **Modules:** `hasData`.

What stays, by decision: the entity and DAO registration in `data/AppDatabase.kt` and the migrations. There is one
shared database for every module. A Belege app would take its tables along: `BelegeBackupPart.TABLES`.

## Belege → rest of the app

Allowed and listed (a standalone app takes them along as a shared library):

- **Shared UI kit:** `ui.components.*` (incl. `InfoNote` and `DatePickerField`, moved there 18.12.), `ui.theme.*`,
  `ui.rechnungApp`.
- **Core type:** `data.TaxRateType`.
- **Explicit interfaces owned by Rechnungen:** `domain.OpenInvoiceList` and `domain.PaymentBooking` (bank matching).
- **`eingang.Eingang`:** the hand-over of shared files (Z 749).
- **`einvoice.EInvoiceReader`:** reading an e-invoice attached as a receipt.
- **`RechnungApp`:** the app object, for the shared database.

Everything else goes through **`belege/BelegeHost.kt`**, the one file a standalone app replaces:

- the Vordruck image loader and camera Uri;
- the imported-invoice preview;
- `Amounts.parse`;
- `ChangeStamps.deviceId`.

**Guard:** `BelegeBoundaryTest` (unit test, no Robolectric) fails with file and line as soon as code outside `belege/`
uses an internal Belege class, or Belege uses a host part not on the list. It already caught seven
fully-qualified uses I had missed.

## Entry points only while the module is on

| Entry point | State |
|---|---|
| Start page „Beleg erfassen“ | only when on (745) |
| Geld › „Belege & Ausgaben“, export text mentioning receipts | only when on (745) |
| „Teilen“/Eingang: targets Beleg / Kontoauszug | only when on (Z 749; when off, it explains where to switch it on) |
| Export check: receipt findings | only when on, or receipts already exist (745) |
| **Offene Posten: card „Kontoauszug: n Zahlungen erkannt“** | **new: only when on**. Before, it also showed with the module off if imported lines existed. |
| Export ZIP: Belege part | written whenever receipts exist in the period, even with the module off. Data the user entered is never hidden from the tax advisor. |

## Backup

The full backup copies the whole database and `filesDir`, so Belege is always included. `BelegeBackupPart` names the
module's part (`TABLES`, `FILES_DIR = belege`), so a later Belege app knows what to carry over. **Not built** (no
user yet): a Belege-only backup file and importing Belege data into a separate app. That comes with the Belege app
itself, together with Z's data-sharing design.

## Open

- `EInvoiceReader` and the UI kit would move into a shared library module when the first module really becomes its
  own app (Scanner first). That is a build-setup change for M/Z, not done here.
- The data classes (`Expense`, …) stay public in Kotlin terms, because Room and the tests need them. The boundary is
  enforced by the guard test, not by `internal`.
