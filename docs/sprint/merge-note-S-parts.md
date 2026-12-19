# Merge note – S's parts (for Z to fold into merge-note-261221.md; handover to M from Thursday, M #47)

As of 19.12.2026 21:15 UTC, branch `claude/eloquent-sagan-kr435w` at e78b0d5 (or later: every later S commit is listed in
mailbox-S-to-Z.md). Everything below is pushed and tested; nothing of S is half-done.

## 1. Apps (version, done, known gaps)

| App | Package (working id) | Version | Module |
|---|---|---|---|
| Scanner | de.chc.scanner | 0.1.0 / versionCode 7 | `:scanner` |
| Zeiten & Projekte | de.chc.zeiten | 0.1.0 / versionCode 4 | `:zeiten` |
| Einkauf & Lager | de.chc.einkauf | 0.1.0 / versionCode 3 | `:einkauf` |
| Termine | de.chc.termine | 0.1.0 / versionCode 1 | `:termine` |

Kontor parts by S: the Verbund contract module `:verbund`; Kontor handlers for Zeiten (`verbund/KontorZeitenHandlers.kt`),
Lager (`KontorLagerHandlers.kt`), Termine (`KontorTermineHandlers.kt`); navigation storyboard proposals 1–5
(`verbund/ModuleApps.kt`, `OpenRecordActivity.kt`, Mehr › Zusatz-Apps in `MainActivity.kt`, setting in `UmstiegScreens.kt`).
Einkauf's Kontor handlers are Z's (`KontorEinkaufHandlers.kt`).

**Scanner** – photograph paper, printed-text OCR (Tesseract via tesseract4android, Apache 2.0, on the device), field suggestions, hand-over to Kontor or Belege,
PDF/CSV share, free quota. Gaps: no handwriting (research: docs/planung, M #24); works without Kontor (by design).

**Zeiten & Projekte** – projects, time entries, open hours, draft invoice from project hours (Kontor creates it, never
final). Data in Kontor's DB through `KontorZeitenContract.DAO` (M #41); old own DB read once for „Daten an Kontor
zurückgeben“. Gaps: (a) a save that takes several DAO calls (e.g. project + entries) is not one transaction across the
provider – a broken connection mid-way can leave half; (b) some Kontor refusals arrive as raw text, not a calm sentence.

**Einkauf & Lager** – suppliers, articles + sources, orders (PDF in Kontor's look, share), goods received, supplier
invoices (assign to order, per-line split, add file), Lager (stock, movements, minimum, reorder suggestion, correction
with reason). Tablet: list left, page right. Gaps: automatic invoice matching (C4.3, Kontor rule, later); TalkBack
labels done for the main screens only (M #41.3 contrast/TalkBack pass parked).

**Termine** (built 19.12., Claas's Go M #46; decisions in docs/decisions-log.md 19.12.) – week Mon–Sun (whole day first,
then by time), staff filter (phone), „Mitarbeiter“ view (tablet grid), form (only title + date required; times typed;
several days; weekly / 2-weekly / monthly with optional end; customer + its open order/offer/project; place; people;
reminder), appointment page (Erledigt – with an order asks „geliefert?“ then „Datum für die Rechnung?“; back to geplant;
cancel one date of a series; change; delete), settings (gear): phone calendar aus / fragen / immer and reminders aus /
fragen / immer (inexact), live reload on Kontor's change signal, Kontor entry in Mehr › Zusatz-Apps. Icon Cherry #E7849E.
Gaps (all deliberate for v1, none hidden):
- A series cannot be marked erledigt as a whole or per date (only single appointments); a cancelled date cannot be
  restored in the UI („findet doch statt“) – the contract already supports it (`Skip(skipped = false)`).
- Kontor itself has no Termine screen; the data is in Kontor's DB and backup only.
- The phone-calendar link (appointment → calendar entry) is stored on the phone (`termine_calendar` prefs), not in
  Kontor; the DB columns `phoneCalendar`/`phoneCalendarEventId` are unused. After reinstalling Termine with „immer“,
  entries already in the calendar are written again once (duplicates possible).
- Reminders: one inexact alarm; appointments made in Kontor while Termine is closed are picked up within 6 hours.

## 2. Open / parked work (next step, where)
- Termine: series erledigt + restore a cancelled date → add buttons on `termine/.../ui/TerminScreen.kt`; Kontor side
  `KontorTermineHandlers.done` would need a per-date done table (schema change) – ask Claas first.
- Zeiten atomic saves → one contract op per user action (e.g. `project.saveWithEntries`) run in a Kontor transaction
  in `zeiten/ZeitenDaoCalls.kt`.
- M #41.3 contrast/TalkBack pass over the extra apps → per app, screen by screen with the style audit tool.
- Remove old take-over code (ZeitenMoved/ZeitenMirror; Z: BelegeMoved/BelegeMirror) once every test phone has handed
  its data back.
- Storyboard proposal 2: a record opened in Kontor from an extra app opens in the caller's task, so a second Kontor
  window can exist next to Kontor's own task – accepted for now; next step only if Claas finds it confusing.
- Final app ids (Scanner, Termine) on Claas's Play list.

## 3. Switched off / hidden
Nothing half-built is hidden. Defaults that look like „off“: Termine phone calendar and reminders default **aus**
(Einstellungen › gear); Kontor „Wenn die Zusatz-App da ist“ defaults to „in der App öffnen“ (Mehr › Zusatzbereiche).

## 4. Schema (S's parts)
- 41: tables `appointments`, `appointment_workers`, `appointment_skips` – entities by S (705590c,
  `app/.../termine/TermineModels.kt`), migration and version cut by Z (91ac669, `termine/TermineMigration.kt`).
- Zeiten/Lager use existing tables (projects, time_entries; Lager columns from 39 by Z). Current DB version: 41.

## 5. Build / test (S's modules)
- Unit tests: `./gradlew :scanner:testDebugUnitTest :zeiten:testDebugUnitTest :einkauf:testDebugUnitTest
  :termine:testDebugUnitTest :verbund:testDebugUnitTest --max-workers=2` (Termine 24, Einkauf 34, :verbund 30).
- Kontor tests for S's parts: `:app:testGeneralDebugUnitTest --tests 'de.chc.rechnung.termine.*' --tests
  'de.chc.rechnung.verbund.*' --tests 'de.chc.rechnung.round763.*' --tests 'de.chc.rechnung.round764.*'`.
- Release (hand-over): `:termine:assembleRelease` (and :scanner/:zeiten/:einkauf), unsigned, no `-Punterwegs`;
  check `aapt dump badging` → package + versionCode, and no INTERNET.
- Signing tool app list: `tools/apk-signer/src/KontorSigner.java` KONTOR_APPS (Termine added 19.12.).
- Splash icon for a module: `python3 tools/splash/make_splash_icon.py --module <dir> "Line1" ["Line2"]` (needs fonttools).

## 6. Test cases since TF 141 that check S's code
| TF | App | Checks |
|---|---|---|
| 143 | scanner | start screen like Kontor (`installKontorSplash`, `scanner/res/drawable/splash_icon.xml`) |
| 144 | zeiten | start screen like Kontor (`zeiten` splash) |
| 145 | einkauf | start screen like Kontor (`einkauf` splash) |
| 149 | zeiten | „Daten an Kontor zurückgeben“ (`KontorZeitenHandlers.handback`, Zeiten hand-back screen) |
| 150 | zeiten | same data in app and Kontor; calm notice (`KontorZeitenContract.DAO`, `KontorNoticeCard`) |
| 151 | all | calm notice without Kontor (`ui-kit/.../KontorNoticeCard.kt`, `ScannerKontorNotice`) |
| 152 | einkauf | „In Kontor öffnen“ + Back (`KontorClient.openInKontor`, `OpenRecordActivity`) |
| 153 | kontor | Start „Beleg/Zeit erfassen“ open the extra app (`ModuleApps.openIfWanted`, `Verbund.EXTRA_START`) |
| 154 | kontor | Mehr › Zusatz-Apps (`MainActivity` Mehr section, `ModuleApps.all`) |
| 155 | zeiten | open offer/order/draft in Kontor, Back returns (`openInKontor`, `OpenRecordActivity`) |
| 156 | termine | week + staff view (`termine/ui/WeekScreen.kt`, `KontorTermineContract.occurrences/dayOrder`) |
| 157 | termine | form, title + date only (`ui/TerminForm.kt`, `KontorTermineHandlers.save`) |
| 158 | termine | series, cancelled date, delete series (`TerminScreen.cancelDay`, `KontorTermineHandlers.skip/delete`) |
| 159 | termine | erledigt → geliefert + Leistungsdatum (`TerminScreen` DoneStep, `KontorTermineHandlers.done`, `OrderRepository.markStages`) |
| 160 | termine | calm notice without Kontor (`MainActivity` KontorNoticeCard) |
| 161 | termine | phone calendar fragen / immer (`PhoneCalendar.kt`, `TermineApp.syncCalendar`, `ui/SettingsScreen.kt`) |
| 162 | termine | reminders (`Reminders.kt`: `due`, `run`, `ReminderReceiver`, `BootReceiver`) |
