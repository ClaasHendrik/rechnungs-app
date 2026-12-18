# Belege & Ausgaben as its own app: steps and status (Z, from 18.12.2026)

M #32: the separate app `:belege`, target Sun 20.12. 12:00. Design: `CHC-KON-App-Verbund-261218-v1.md` (S).
Contract module: `:verbund` (S, 75bca91). App id `de.chc.belege` (+ `.unterwegs` for test builds), own versionCodes from 1.

## How the code is shared (step 1)

- Nothing moves out of `:app`. `:belege` copies the Belege code and the shared UI kit from `app/src/main` at build time
  (Gradle task `syncKontorShared`, the list is in `belege/build.gradle.kts`). Both apps build from the same files, so a
  fix in Kontor's Belege code is in the next Belege build too.
- The few host parts are replaced by small files in `belege/src/main/java/de/chc/rechnung/` with the same names:
  `RechnungApp` (own database + settings), `BelegeHost`, `OpenInvoiceList` / `PaymentBooking` (empty / not
  available until the Verbund channel).
- The R class keeps the namespace `de.chc.rechnung`, so the copied code compiles unchanged.
- Own database `belege.db`, version 1, only the six Belege tables (`BelegeBackupPart.TABLES`), same entities and
  column types as in Kontor: the hand-over can copy rows with stable ids.
- Later, when the Scanner needs the same UI kit, the copy list can become a real library module (`:ui-kit`). That moves
  M's files and is M's call; the copy list keeps it out of the way until then.

## Steps

| # | Step | Status |
|---|---|---|
| 1 | Smallest working app: own module, own database, the three Belege screens, launcher icon (family rule, orange), no INTERNET, APK | **done 18.12.** – `de.chc.belege(.unterwegs)` 0.1.0 (1); start test green; sent to Claas as test app |
| 2 | Verbund: provider in Belege (`contract`); Kontor check on every resume; without Kontor read-only + „Kontor installieren“ (Claas 18.12.) | **done 18.12.** – 0.1.1 (2), 3 tests green |
| 2b | Kontor's export, export check and backup use current Belege data after the move | **done 18.12.** – Kontor mirrors the paired Belege app (below) |
| 3 | Hand-over Kontor → Belege (design §8): part from Kontor (repeatable), import + count/sum check in Belege, confirm, Kontor keeps a read-only copy | **done 18.12.** (code + tests; needs Kontor 754 on the phone) |
| 4 | Gesamtsicherung: Kontor's backup holds the Belege data | **done 18.12.** via the mirror (refreshed before every backup). Restore: Kontor gets the mirror back; an empty Belege app offers the take-over again |
| 5 | Bank matching over Verbund (`invoices/open`, `payments.book`), Kleinunternehmer and look from Kontor | open |

The in-app Belege in Kontor stays as it is until the separate app is proven (M #32).

## Step 1 notes

- Practice data (M #36, done): Kontor's „Übungsdaten löschen“ also clears the paired Belege app (`belege.deletePractice`); the Belege app has its own „Übungsbelege löschen“ at the end of the list.
- Step 5 (done, 18.12.): bank matching asks Kontor for open invoices (`invoices.open`) and books through Kontor (`payments.book`, Kontor checks: invoice open, amount > 0; overpayment allowed as in Kontor). Refusals and „Kontor antwortet nicht“ are shown on the review page. Without Kontor the list is empty and bank lines wait. Contract: `KontorBankContract` (shared, not in :verbund).
- Kleinunternehmer flag: copied from Kontor (`business.taxStatus`) whenever the Belege app comes to the front with Kontor connected. Look (style, dark mode, font): copied from Kontor the same way (`ui.look`, M #37, done); without Kontor the defaults (Nordlicht II); „Kontor in another version“ keeps the last copy.
- Correction records (level B) carry the Belege app's own device id.
- Test builds of Kontor and Belege are built with `-PverbundTag=TEST` (permission `VERBUND_TEST`), so the two test apps
  (same test key) can talk to each other. Kontor 753 has no Verbund yet: next to it Belege says „Kontor ist installiert,
  antwortet aber nicht“ (read-only) until the next Kontor build.
- Read-only mode is one hook in the shared screens: `BelegeEntry.LocalReadOnlyNotice` (Kontor never sets it).

## Step 3 notes

- Shared code `belege/BelegeTransfer.kt`: one ZIP part (`part.json` with every row of the six tables + `files/…`).
  Rows keep ids and change stamps (stamp triggers paused during the copy, restored after). Check: counts per table,
  gross total in cents, number of files; on a mismatch nothing is confirmed and Kontor stays as it was.
- Kontor (`KontorVerbundProvider`): `belege.handover.info`, `belege.handover.confirm`, part via `openFile`
  (`belege/handover.zip`). After confirm: `BelegeMoved` → Kontor's Belege screens read-only with „Belege liegen jetzt in
  der App Belege & Ausgaben“ + open button. Kontor never deletes its copy (Claas: only later, with the user's OK).
- Belege app: while Kontor holds Belege that are not here, the overview shows „Belege aus Kontor übernehmen“ and new
  entries wait (so ids cannot clash). Reinstalled Belege app with an empty database: offered again.
- The Belege app's database now has the same receipt change stamps as Kontor (`ChangeStamps.receiptTriggers`, object
  moved to `data/ChangeStampsCore.kt` so both apps share it).

## Step 2b/4: Kontor's mirror (Z 18.12.)

- After the move Kontor's Belege tables are a read-only **mirror** of the Belege app (`verbund/BelegeMirror.kt`). It is
  refreshed from the Belege app's part right before the tax-advisor export, the export check and every backup, so the
  export code and the backup stay unchanged and carry current receipts. Deleted receipts go from the mirror too.
- **Pairing:** the Belege app records Kontor's confirm time of its take-over; Kontor mirrors only from a part carrying
  exactly that time. A reinstalled or other Belege app never overwrites Kontor's copy (test
  `anotherBelegeAppNeverOverwritesKontorsCopy`).
- Unreachable Belege app: the last mirror is used, no error.
- Exported receipts are marked in the Belege app too (`belege.markExported`, level B).
- Kontor's start page „Beleg erfassen“ opens the Belege app after the move.
- Checks run inside the transaction: on a mismatch the rows roll back; incoming files are staged on disk first.
- Open: practice-data cleanup („Übungsdaten löschen“) only clears Kontor's mirror, not the Belege app.
