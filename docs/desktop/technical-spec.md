# Kontor for Windows: technical spec, App 1 "Büro", step W1

> Status: **draft v1, 06.12.2026, waiting for Claas's "Go"**. Nothing is built yet.
> Based on: product spec `docs/spec/CHC-KON-Spezifikation-Windows-App-261206-v1.md`, handover
> `docs/handover-desktop-app.md`, main decisions log up to 06.12.2026 (app 0.9.6 / build 719, DB schema 24,
> backup format 2). Decisions behind this draft: `docs/desktop/decisions-log-desktop.md` (D-W1 … D-W5).

## 0. Executive summary

- **What W1 does:** opens a Stand on Windows (a `.rabk` file plus its password), shows how old the data is,
  lets the user look up and search customers, invoices, offers, orders, delivery notes, payments, receipts,
  bank statements and received e-invoices, print and e-mail the **tablet's own PDFs**, and produce the
  tax-advisor ZIP (incl. DATEV). It makes **no edits**. Edits and the change file come in W2.
- **How:** Kotlin + Compose for Desktop (JVM 17) in a new Gradle module `desktop/`. The SQLite database from
  the backup is read through sqlite-jdbc, not Room. Pure-Kotlin logic (tax, payments, DATEV) is
  **compiled from `app/src` as-is** (list in §4.3). Nothing in `app/` is moved or edited.
- **Needs from the tablet (main session):** a "Für den PC bereitstellen" export that adds the PDFs of every
  finalised document, plus a small index, to the normal backup (§9). **Without it, W1 can show data but
  cannot print, send or export PDFs.**
- **Builds:** an unsigned portable ZIP with its own Java runtime, built on a GitHub Actions Windows runner.
  Claas signs and distributes it. No installer or Store in W1.
- **Effort (W1, desktop side only):** low 8 · central 12 · high 18 session-days. The tablet part is extra
  (§11).

## 1. Scope of W1

| In W1 | Not in W1 (step) |
|---|---|
| Open a Stand: file picker, password, checks, data-age band | Any edit, change file, conflict dialog (W2) |
| Keep the last 5 Stände, encrypted, and reopen one | New customers from a PC range (W2) |
| Home: "Zu erledigen" + "Dieses Jahr" + § 19 card | Recording payments (W2 candidate, open) |
| Lists, search, filters, sorting, detail for every area in §6 | Wi-Fi sync (W3), App 2 (W4), cloud folder (W5) |
| Show, print (several at once) and e-mail the tablet's PDFs; "Speichern unter…" | Drawing PDFs on the PC; printing drafts |
| Tax-advisor ZIP for a period, with completeness check and DATEV | Lists to Excel/CSV (cheap, W1.1 if wanted) |
| Help text per screen (German, "Sie") | Installer, Store, auto-update, licensing |

## 2. Module layout

```
desktop/
  build.gradle.kts            Kotlin JVM + Compose Multiplatform (desktop target only)
  src/main/kotlin/de/chc/kontor/desktop/
    Main.kt                   window, theme, navigation shell
    stand/                    open .rabk, decrypt, verify, store, list of kept Stände
    data/                     read-only SQLite access (sqlite-jdbc), row mappers -> desktop models
    domain/                   desktop-side ports (Home to-dos, completeness check, export assembly)
    documents/                PDF index, PDF viewer (PDFBox render), print, mail, save-as
    ui/                       screens and components (Nordlicht II tokens, same names as the tablet)
    help/                     help texts
  src/test/kotlin/...         unit tests + headless screenshot tests
  src/test/resources/         TEST .rabk fixtures (TEST data only)
```

Root changes (the only ones allowed by handover §5): `include(":desktop")` in `settings.gradle.kts`, and the
Compose Multiplatform / Kotlin JVM plugins declared `apply false` in the root `build.gradle.kts`.
Kotlin stays on **2.0.21** (same as `app/`), so the shared source files compile with the same compiler.

Workflow file `.github/workflows/desktop-windows.yml` sits outside `desktop/**` and is agreed as an
exception (D-W3).

## 3. Reading a Stand (Phase 1, file)

### 3.1 Steps when the user clicks "Stand öffnen"

1. **Pick the file** (`.rabk`; `.zip` also accepted for unencrypted backups, with a warning that the file is
   not protected).
2. **Decrypt** exactly as in `BackupArchive.kt`: magic `RAPPBAK1` | iterations (int, big-endian) | salt (16)
   | IV (12) | ciphertext+tag; PBKDF2-HMAC-SHA256, AES-256-GCM, header authenticated (AAD). Same limits as
   the tablet: refuse more than 2,000,000 iterations and more than 500 MB unpacked; reject `..` and absolute
   paths. Wrong password and a damaged file both show "Passwort falsch oder Datei beschädigt."
3. **Check versions** from `manifest.json`: `formatVersion` must be ≤ 2 and `dbVersion` ≤ 24 (the highest
   the desktop build knows). If either is newer: "Dieser Stand ist neuer als Kontor für Windows. Bitte
   aktualisieren Sie Kontor für Windows." Older schema versions: only **22–24** are supported in W1.
   Anything older gets "Bitte erstellen Sie den Stand mit der aktuellen Tablet-App neu." (Reason: Room
   migrations only run on Android. Supporting old schemas would need per-version mappers, which is not
   worth it for a file the user can simply create again.)
4. **Check content:** the database exists and opens. `PRAGMA integrity_check` passes. The tables needed for
   that schema version exist.
5. **Store it** in the per-user app folder (§3.3) and open it read-only.
6. **Data-age band:** "Stand vom 05.12.2026, 18:40 – vom Tablet „Hauptgerät“". The time comes from
   `manifest.createdAt`. The device name comes from the PC-export index (§9), with a fallback to "vom
   Tablet". Older than 7 days → amber band "Neuen Stand vom Tablet holen".

### 3.2 Read-only database access

- Library `org.xerial:sqlite-jdbc` (Apache 2.0). The DB file is extracted into memory and then into the
  encrypted store, and opened with `?mode=ro&immutable=1` from a temporary decrypted copy that is deleted on
  close (§3.3).
- **Own row mappers** (`data/`) read the columns listed in `app/schemas/.../24.json` into desktop data
  classes. A **schema-contract test** loads `22.json`–`24.json` and fails if a column the desktop reads is
  missing or has changed type. That test is the early warning when the main session moves the schema.
- Money is stored as `REAL` (Double) on the tablet. The desktop reads it the same way and does all sums with
  the shared `TaxCalculator` / `PaymentEvaluator`, so totals match the tablet to the cent.
- `settings.json` (DataStore export, flat key/value) is read into a typed `DesktopSettings` for the keys the
  desktop needs: business name, address, tax status, number-series code, DATEV keys (`datev_*`). Unknown
  keys are ignored. Missing keys fall back to the tablet's defaults, read from the shared source where
  possible.

### 3.3 Keeping Stände on the PC (spec 4.4 and 7)

- Folder: `%LOCALAPPDATA%\Kontor\Staende\` (per user, no admin rights).
- **The original `.rabk` file is stored unchanged.** It is already AES-256-GCM encrypted with the backup
  password, so the data at rest is protected without a second crypto design. To reopen a Stand, the user
  enters the password again. Spec 7 allows "backup password or a separate PC password". W1 uses the backup
  password and does **not** remember it (flag: one more step each time. A Windows DPAPI-protected "remember
  on this PC" option is a small W1.1 add-on if Claas wants it).
- While a Stand is open, its decrypted DB lives in a temp file in `%LOCALAPPDATA%\Kontor\tmp\` and is deleted
  on close and on the next start (crash case). Flag: a crash leaves plaintext on disk until the next start.
  BitLocker advice goes into the help text, as the spec says.
- Keep the last 5. "Letzte Stände" list on the start screen (date, device, number of invoices from the
  manifest). This is also the "PC copy is an extra backup" from spec 4.4. "Wiederherstellen" on the tablet
  uses this unchanged file.

## 4. Logic reuse

### 4.1 Principle (D-W2)

The desktop compiles a **fixed list of Android-free files directly from `app/src/main/java`** into its own
source set, read-only. Nothing is moved, copied or edited. If the main session changes one of them in a way
that no longer compiles on the JVM, the desktop build fails, which is the warning we want. A proper shared
module (`:core`, with a Room 2.7 upgrade) is a later, coordinated step and not part of W1.

### 4.2 Why not the Room entities or DAOs as they are

`data/Entities.kt` uses `androidx.room` annotations (Room 2.6.1, Android-only runtime), and `domain/*` mostly
takes `RechnungApp` or `AppDatabase` as a parameter. Those classes cannot be compiled on the desktop without
changes in `app/`. So the desktop has its own small data classes and **ports** the few functions that query
the database (Home to-dos, completeness check, export assembly). Each port keeps a comment pointing at the
original. A test compares its output with fixed expectations from the same TEST data (§8).

### 4.3 Candidate list (to be confirmed file by file when building)

Compile from `app/src`, if they turn out to have no Android or Room dependency:
`domain/TaxCalculator.kt`, `domain/PaymentEvaluator.kt`, `domain/Amounts.kt`, `domain/InvoiceNumbers.kt`,
`domain/DatevExport.kt`, `domain/KleinunternehmerLimit.kt` (computation part), plus the plain enums it needs
(`InvoiceStatus`, `PaymentTerms`, `PaymentType`, `TaxRateType`, `CustomerTaxStatus`, `ExpenseCategory`).
**Problem found:** several of these enums sit inside `data/Entities.kt` next to Room entities, and
`DatevExport.kt` imports `data.DatevSettings` (DataStore). Fallback per file, in this order: (a) compile the
file as-is; (b) if it pulls in Room or Android, the desktop provides a same-package stub of the enum or class
with the same members, checked by a reflection test against the Android source; (c) if that gets messy,
ask the main session for a tiny, behaviour-neutral split (e.g. move the enums to `data/Enums.kt`). This needs
Claas's OK, because it touches `app/`.

Ported (desktop-own, mirroring the tablet): `HomeSummary` (to-dos), `HandoverCheck`, `TaxAdvisorExport`
(ZIP layout, CSVs, Liesmich), list filters/sorts (`InvoiceListView` logic).

## 5. Documents: PDFs, print, mail (D-W1, D-W4)

- **Source:** only the PDFs that the tablet put into the PC export (§9), stored as the tablet made them
  (ZUGFeRD PDF/A-3 for invoices issued since 0.9.0). The PC never draws a document. Drafts have no PDF; the
  detail view shows the data and "Entwürfe können nur am Tablet gedruckt werden."
- **Viewer:** Apache PDFBox 3 (Apache 2.0) renders pages to images inside the app (zoom, page through).
- **Drucken (Ctrl+P):** the Windows print dialog via `java.awt.print.PrinterJob` with PDFBox's `PDFPageable`.
  Several documents at once: select them in a list → "Drucken" → one dialog, one job per document.
- **"Kopie" on paper only (D-W4):** when a **finalised invoice** is printed, PDFBox stamps "Kopie" on every
  page of a temporary copy (top margin, grey, 18 pt). The stored original is never changed. E-mail, "Speichern
  unter…" and the tax-advisor ZIP use the **unchanged original**, because stamping would break the PDF/A-3
  and ZUGFeRD content. Offers, delivery notes and reminder letters: no stamp (no § 14c risk). Flag: market
  practice; § 14c to be confirmed with the tax advisor (spec 4.2).
- **Per E-Mail senden:** Windows has no reliable cross-client "new mail with attachment". Approach: (1) try
  Simple MAPI (`MAPISendMailW` through JNA). That covers classic Outlook, Thunderbird and most desktop mail
  programs, with the customer address and subject "Rechnung 2026-036" pre-filled. (2) If there is no MAPI
  client (webmail-only users, and **the new Outlook, which has no MAPI**): save the file to a folder and open
  Explorer on it with the hint "Bitte hängen Sie die Datei in Ihrem E-Mail-Programm an." Flag: this fallback
  is the common case for webmail users and is less convenient than on the tablet.
- **Speichern unter…:** standard Windows save dialog, file name as on the tablet (`Rechnung_2026-036.pdf`).

## 6. Screens (W1)

Navigation on the left is the same as the tablet's rail and naming: Home · Rechnungen · Angebote · Aufträge ·
Kunden · Artikel & Leistungen · Belege & Ausgaben · Empfangene E-Rechnungen. The top band shows the data age.
The centre shows list | detail side by side. Usable from 1366×768; follows Windows display scaling (Compose
uses the system DPI).

| Screen | Content (W1) | Reads |
|---|---|---|
| Willkommen (no Stand) | "Stand vom Tablet öffnen" button, 3-step picture guide, "Letzte Stände" | – |
| Passwort | Password field, "Passwort anzeigen", error text | `.rabk` |
| Home | Zu erledigen (overdue with stage, drafts, draft customers, confirmed but not delivered orders, offers expiring in 7 days), Dieses Jahr (revenue, open amount), § 19 card. Every line opens the record. | invoices, payments, reminders, orders, offers, customers |
| Rechnungen | Filter chips (Alle, Offen, Überfällig, Bezahlt, Entwürfe, Storniert, Importiert) with counts; sort (Datum, Nummer, Kunde, Betrag, Offen); search (number, customer). Detail: header, lines, totals, payments, reminder history, Storno chain, PDF. | invoices, line items, payments, reminders |
| Angebote / Aufträge | List with status, sort Datum/Kunde, search. Detail incl. link to the invoice, delivery note PDF. | offers, orders, line items |
| Kunden | Search across name, number, place, phone, e-mail; sort Name/Nummer/Ort; "Entwurf" label. Detail: contact data and all invoices, offers, orders and payments of the customer. | customers + all of the above |
| Artikel & Leistungen | Catalogue incl. price tables (read-only grid) and "Leistungen & Zusatzkosten" | products, price_matrix_groups, attribute_*, units |
| Belege & Ausgaben | Receipts list (month, category, amount), detail with the photo/PDF large; bank statements by month | expenses, bank_statements, `files/belege/` |
| Empfangene E-Rechnungen | List with status; readable view (sender, lines, VAT, totals, bank details) | received_invoices, `files/received/` |
| Steuerberater-Export | Same 3 steps as on the tablet: period → check → save ZIP (save dialog, folder remembered) | everything |
| Dokumentansicht | PDF pages, Drucken / Per E-Mail senden / Speichern unter… | PC export PDFs |

Keyboard: Ctrl+F focuses search, Ctrl+P prints, Ctrl+O opens a Stand, Enter opens the selected row, Esc
closes the detail. All controls can be reached with Tab.

**Received e-invoices (open point):** the tablet's `EInvoiceReader` uses pdfbox-android and `org.w3c.dom`.
The XML part is plain JVM and can probably be compiled from `app/src`; the PDF attachment extraction needs a
thin PDFBox 3 port. If that turns out bigger than expected, W1 shows the list and the original file only, and
the readable view moves to W1.1.

## 7. Tax-advisor export on the PC

- Same ZIP structure and file names as the tablet's `TaxAdvisorExport.writeZip` (Liesmich with "INHALT AUF
  EINEN BLICK", CSVs, `PDF/`, `PDF/Importiert/`, `Eingangsrechnungen/`, `Belege/`, `Kontoauszuege/`, `DATEV/`).
- Invoice PDFs come from the PC export (§9). If a PDF is missing for an invoice of the period (e.g. a Stand from
  before the tablet feature existed), the check step lists it and the ZIP gets everything else, as on the
  tablet ("never blocks").
- DATEV files are produced by the **shared** `DatevExport.kt` (§4.3), so tablet and PC files are identical for
  the same data. The test in §8 compares them byte for byte.
- Export log: the PC keeps its own `export-protokoll.txt` (same line and chain format as `ExportLog`) in
  `%LOCALAPPDATA%\Kontor\protokoll\`. Merging it into the tablet's log is a W2 topic (change file).

## 8. Test strategy

| Layer | What | How |
|---|---|---|
| Stand reading | decrypt, wrong password, damaged file, too many iterations, zip bomb, path traversal, newer format/schema refused | JUnit with generated TEST files. Encryption is written by a desktop test helper that mirrors `BackupArchive.write`. |
| Schema contract | every column the desktop reads exists with the expected type in 22–24.json | JUnit over `app/schemas/...` |
| Logic parity | totals, open amounts, overdue status, § 19 sum, Home to-dos, completeness check on a fixed TEST database | JUnit with fixed expected values. **Plus a real tablet-made TEST `.rabk`** (requested from the main session, §9) |
| DATEV/export parity | ZIP content and DATEV files equal to the tablet's for the same TEST Stand | needs the tablet's export of the same TEST Stand (requested, §9) |
| UI | every screen at 1366×768 and 1920×1080, 100 % and 150 % scaling, light theme | Compose desktop `ImageComposeScene` / UI test rule under Xvfb, PNGs to `desktop/buero/build/shots/` |
| Print / mail | the "Kopie" stamp is checked in a rendered PDF; `PrinterJob` and MAPI cannot be tested here | **manual check on Windows by Claas** (checklist delivered with each build) |
| Windows build | the app starts on Windows, opens the TEST Stand, a screenshot is taken | GitHub Actions `windows-latest` smoke run |

Test data: TEST prefix only, never real customer data.

## 9. Requests to the Android session (to pass on via Claas)

**R1 · "Für den PC bereitstellen"** (Optionen → App → "PC"). Writes a normal encrypted backup (format 2,
unchanged reader path) with these **extra** entries:

- `pc/index.json`:
  ```json
  { "pcExportVersion": 1, "createdAt": "2026-12-05T18:40:00+01:00",
    "deviceLabel": "Hauptgerät", "seriesCode": "", "appVersion": "0.9.7", "dbVersion": 24,
    "documents": [
      { "type": "INVOICE", "id": 12, "number": "2026-036", "file": "pc/pdf/invoice-12.pdf",
        "sha256": "…", "zugferd": true },
      { "type": "STORNO|OFFER|DELIVERY_NOTE|REMINDER|IMPORTED_SCAN", "id": 3, "number": "…", "file": "…", "sha256": "…" }
    ] }
  ```
- `pc/pdf/…`: one PDF per **finalised** invoice and Stornorechnung (the exact file the tablet would share,
  i.e. ZUGFeRD where applicable), finished offer, delivery note and reminder letter. Imported old invoices are
  already in `files/` and only need an index entry.
- Same encryption and password as the normal backup. A normal restore ignores `pc/` (please confirm that
  `BackupService.restore` skips unknown top-level entries, or add the skip).
- Size: about 50–150 KB per ZUGFeRD PDF. Steven's year ≈ 300 documents ≈ 15–45 MB. Option: only the last N years.

**R2 · A TEST `.rabk` made by the real app** (sample data + a few finished invoices/offers/orders/receipts),
with R1 entries once they exist, plus the tablet's tax-advisor ZIP for the same Stand and period. These are
the parity fixtures for §8. Password documented in the test.

**R3 · Keep logging** every change to DB schema, backup format and `settings.json` keys in
`docs/decisions-log.md` (already agreed). Additionally: when a file on the §4.3 list changes its signature,
a one-line note.

**R4 · (Only if needed, needs Claas's OK)** move the plain enums out of `data/Entities.kt` into their own
file, behaviour-neutral, so the desktop can compile them without Room (§4.3c).

## 10. Packaging and distribution path (D-W3)

- Build: Compose `createDistributable` with jlink (bundled Java runtime, about 60–90 MB unpacked) on a GitHub
  Actions `windows-latest` runner, triggered manually (`workflow_dispatch`) on the desktop branch. Output:
  `CHC-KON-App-Windows-Buero-<yymmdd>-v<SemVer>.zip` (portable folder with `Kontor-Buero.exe`; D-W8), **unsigned**, as a
  workflow artifact that I fetch and send to Claas.
- Own version counter, starting at **0.1.0**, bumped on every build handed over.
- Signing: Claas signs `Kontor.exe` (Authenticode, `signtool` or `osslsigncode` on Manjaro) once he has a
  code-signing certificate. Until then **SmartScreen warns** ("Windows hat den Start … verhindert" → "Weitere
  Informationen" → "Trotzdem ausführen"). Acceptable for testers, not for the target user (cost flag from the spec).
- Later (not W1): per-user MSI (jpackage/WiX), then the Microsoft Store (MSIX; the Store signs, which would
  remove the certificate cost for Store users). This decision is still open (spec question 3).
- Needs from Claas: Actions enabled on the repo (check), no secrets.

## 11. Effort (W1)

Session-days of desktop work, including tests and docs. Not included: the tablet side (R1/R2), Claas's
Windows checks.

| Block | Low | Central | High | Main risk |
|---|---|---|---|---|
| Module setup, Gradle, Compose desktop, CI workflow | 1 | 1.5 | 2.5 | mirror/proxy, first Windows runner build |
| Stand reading, crypto, store, version checks | 1 | 1.5 | 2 | – |
| Data layer + schema contract test | 1 | 1.5 | 2.5 | number of columns (18 tables) |
| Shared-file compilation + ports (Home, check) | 1 | 1.5 | 3 | Room/Android imports in the candidate files (§4.3) |
| Screens (9) + theme + keyboard | 2.5 | 3.5 | 5 | detail views, price-table grid |
| Documents: viewer, print, Kopie stamp, MAPI mail | 1 | 1.5 | 2 | MAPI via JNA, new Outlook |
| Tax-advisor export + parity | 0.5 | 1 | 1.5 | depends on R2 fixture |
| **Total** | **8** | **12** | **18** | |

Tablet side (main session, estimate for Claas's planning only): R1 about 1–2 days, R2 under half a day.

## 12. Deviations and flags (full disclosure)

1. **No editing in W1.** The spec's small edits are W2. W1 is a "read and print" app.
2. **Printing needs the tablet's PDFs.** A Stand from a tablet without R1 opens, but has no documents.
3. **E-mail is weaker than on the tablet** for webmail and new-Outlook users (save + hint).
4. **Password entry on every open** (no "remember" in W1).
5. **Plaintext temp DB while open**, deleted on close and on the next start.
6. **Unsigned builds**, so SmartScreen warns, until a certificate exists.
7. **Old Stände (schema < 22) are refused** and must be made again on the tablet.
8. **Shared code by compiling files from `app/src`** is a pragmatic bridge, not the target architecture.
   It can break the desktop build when `app/` changes. That is intended, but it means merges from
   `claude/eager-ride-0wcwep` can need small desktop fixes.
9. **Market deviation (from the product spec):** file transfer instead of automatic cloud sync.
