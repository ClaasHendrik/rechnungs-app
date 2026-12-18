# Belege & Ausgaben as its own app: steps and status (Z, from 18.12.2026)

M #32: the separate app `:belege`, target Sun 20.12. 12:00. Design: `CHC-KON-App-Verbund-261218-v1.md` (S).
Contract module: `:verbund` (S, 75bca91). App id `de.chc.belege` (+ `.unterwegs` for test builds), own versionCodes from 1.

## How the code is shared (step 1)

- Nothing moves out of `:app`. `:belege` copies the Belege code and the shared UI kit from `app/src/main` at build time
  (Gradle task `syncKontorShared`, the list is in `belege/build.gradle.kts`). Both apps build from the same files, so a
  fix in Kontor's Belege code is in the next Belege build too.
- The few host parts are replaced by small files in `belege/src/main/java/de/chc/rechnung/` with the same names:
  `RechnungApp` (own database + settings), `BelegeHost`, `OpenInvoiceList` / `PaymentBooking` (empty / not
  available until the Verbund channel), `InfoNote` / `DatePickerField` (copies; M asked to move them to ui/components).
- The R class keeps the namespace `de.chc.rechnung`, so the copied code compiles unchanged.
- Own database `belege.db`, version 1, only the six Belege tables (`BelegeBackupPart.TABLES`), same entities and
  column types as in Kontor: the hand-over can copy rows with stable ids.
- Later, when the Scanner needs the same UI kit, the copy list can become a real library module (`:ui-kit`). That moves
  M's files and is M's call; the copy list keeps it out of the way until then.

## Steps

| # | Step | Status |
|---|---|---|
| 1 | Smallest working app: own module, own database, the three Belege screens, launcher icon (family rule, orange), no INTERNET, APK | in progress |
| 2 | Verbund: provider in Belege (`contract`, `belege.export`, `backup.export`); Kontor reads export parts from it; „Kontor installieren“ when Kontor is missing | open |
| 3 | Hand-over Kontor → Belege (design §8): `handover.belege` in Kontor (repeatable), import + count/sum check in Belege, Kontor keeps a read-only copy | open |
| 4 | Gesamtsicherung: Kontor's backup pulls the Belege part, restore hands it back | open |
| 5 | Bank matching over Verbund (`invoices/open`, `payments.book`), Kleinunternehmer and look from Kontor | open |

The in-app Belege in Kontor stays as it is until the separate app is proven (M #32).
