# Merge note – S's parts (for Z to fold into merge-note-261221.md; handover to M from Thursday, M #47)

As of 20.12.2026 ~21:30 UTC (final, §8), branch `claude/eloquent-sagan-kr435w`; first version 19.12. at e78b0d5 (or later: every later S commit is listed in
mailbox-S-to-Z.md). Everything below is pushed and tested; nothing of S is half-done.

## 1. Apps (version, done, known gaps)

| App | Package (working id) | Version | Module |
|---|---|---|---|
| Scanner | de.chc.scanner | 0.1.0 / versionCode 10 | `:scanner` |
| Zeiten & Projekte | de.chc.zeiten | 0.1.0 / versionCode 5 | `:zeiten` |
| Einkauf & Lager | de.chc.einkauf | 0.1.0 / versionCode 7 | `:einkauf` |
| Termine | de.chc.termine | 0.1.0 / versionCode 4 | `:termine` |

Kontor parts by S: the Verbund contract module `:verbund`; Kontor handlers for Zeiten (`verbund/KontorZeitenHandlers.kt`),
Lager (`KontorLagerHandlers.kt`), Termine (`KontorTermineHandlers.kt`); navigation storyboard proposals 1–5
(`verbund/ModuleApps.kt`, `OpenRecordActivity.kt`, Mehr › Zusatz-Apps in `MainActivity.kt`, setting in `UmstiegScreens.kt`).
Einkauf's Kontor handlers are Z's (`KontorEinkaufHandlers.kt`).

**Scanner** – photograph paper, printed-text OCR (Tesseract via tesseract4android, Apache 2.0, on the device), field suggestions, hand-over to Kontor or Belege,
PDF/CSV share, free quota. Gaps: no handwriting (research: docs/planung, M #24); works without Kontor (by design).

**Zeiten & Projekte** – projects, time entries, open hours, draft invoice from project hours (Kontor creates it, never
final). Data in Kontor's DB through `KontorZeitenContract.DAO` (M #41); old own DB read once for „Daten an Kontor
zurückgeben“. All-or-nothing (Claas 19.12., TF 164): a crew entry is one Kontor call (`entry.upsertAll`, Room list
upsert); „Rechnung erstellen“ sends the hours with the draft request (`DraftRequest.entryIds`) and Kontor makes the
draft and links them in one transaction (`KontorZeitenHandlers.draft`); every other save is a single call. The forms
say so above „Speichern“ (`SAVE_HINT` in `ZeitenScreens.kt`). Refusals and garbled answers reach the user as a calm
sentence (`KontorZeitenContract.calm`, used on both ends). Gap: `applyOrderCover` (order hours vs. project hours)
runs as a follow-up after a save; if the connection breaks just then, it is redone on the next save or delete.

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
- A series cannot be marked erledigt as a whole or per date (only single appointments). A cancelled date can be
  brought back: the series page lists „Ausgefallene Tage“ with „Findet doch statt“ (TF 163).
- Kontor itself has no Termine screen (Claas 20.12., option „D“): only direct buttons – Home „Termine“ and „Termin planen“ on customer/order pages, shown only with Termine installed; the data is in Kontor's DB and backup.
- The phone-calendar link (appointment → calendar entry) is stored on the phone (`termine_calendar` prefs), not in
  Kontor; the DB columns `phoneCalendar`/`phoneCalendarEventId` are unused. After reinstalling Termine with „immer“,
  entries already in the calendar are written again once (duplicates possible).
- Reminders: one inexact alarm; appointments made in Kontor while Termine is closed are picked up within 6 hours.

## 2. Open / parked work (next step, where)
- Record matching (M #48.2, Claas 20.12.): matcher, Verbund call and Scanner card (TF 169); on schema 43 (Z): IBAN
  compare/supplement, „Adresse hat sich geändert“ (new Rechnungsadresse + background log) / „Zusätzliche Adresse“
  (further delivery address). Customer editor: optional IBAN, any number of further addresses (Lieferadresse switch,
  exactly one Rechnungsadresse box, the others greyed; a chosen further address swaps into the customer's columns on save,
  logged SWAP/EDIT) – `ui/screens/CustomerAddressesEditor.kt`; order editor: „Gespeicherte Lieferadressen“ (TF 170).
  Received e-invoices: the card „Lieferant in Kontor“
  on the e-invoice page (`ContactMatchCard`) is in; „Das ist es“ stores `received_invoices.supplierId` (Z, schema 43),
  „Doch nicht zuordnen“ clears it; C4.3 uses it first.
  Customer page („Kundenhistorie“): card „Adressen“ when there are further addresses (`CustomerAddressesCard`).
  Termine: `KontorTermineContract.Kunde.places` (the customer's delivery addresses; older apps ignore it) offered under
  „Ort“ in the appointment form. Termine's „Kontor“ button appears only once Kontor is known (no flash; vc 4).
  Customer IBAN field: live hint once complete („Die IBAN sieht richtig aus.“ / check-digit hint), a pasted IBAN is grouped
  in fours (`IbanInput` in CustomersScreen). TF 170 screenshots: `guide/Guide767AdressenTest` → N767_01–03.
  IBAN shown in fours everywhere: `de.chc.verbund.Iban` (grouping, paste, calm check) in Scanner fields and the Einkauf
  supplier form; Kontor's match differences send the IBAN grouped (supplement still normalises). Scanner vc 10, Einkauf vc 7.
  Customer list search also finds further addresses („Gefunden über: …“).
  New customer: calm duplicate hint from the record matching (`ui/screens/DuplicateHint.kt`), never blocks saving.
  Einkauf supplier form: optional IBAN (`KontorEinkaufContract.Supplier.iban`, null = older app, Kontor keeps it).
- M #41.3 done for S's apps (19.12.): TalkBack (TF 165) in Termine, Zeiten, Scanner, Einkauf (cards „öffnen“); contrast:
  `ExtraAppContrastTest` checks the plain Material parts the extra apps use (Card, dialog, page background, tertiary)
  in all 8 styles light/dark – all pass, no colour changed. Belege is Z's.
- Remove old take-over code (ZeitenMoved/ZeitenMirror; Z: BelegeMoved/BelegeMirror) once every test phone has handed
  its data back.
- Storyboard proposal 2: a record opened in Kontor from an extra app opens in the caller's task, so a second Kontor
  window can exist next to Kontor's own task – accepted for now; next step only if Claas finds it confusing.
- Final app ids (Scanner, Termine) on Claas's Play list.
- M #51 (remaining capacity, 20.12.): 1. Personal (HR record) scoping, no code – `docs/planung/CHC-KON-Scoping-Personal-261220-v1.md`
  (ten questions for Claas with defaults; §8 legal requirements = placeholder for P's research).
  2. Zeiten v1.1 proposal to tick off – `docs/planung/CHC-KON-Vorschlag-Zeiten-v1.1-261220-v1.md` (12 points with effort;
  S's pick for Steven: 1, 2, 3, 5, 12). Scope waits for Claas.
  3. Scanned-data matching in Belege: **not built** – not cheap. A Beleg has only a free-text supplier (no supplierId),
  so a match could only tidy the name; it needs a new call from the shared Belege screen (Z's code, synced into the
  Belege app) to `kontakte.match` on both hosts, plus TF. Proposal for later: same `ContactMatchCard` under
  „Lieferant / Geschäft“ after „Übernehmen“ of the receipt suggestion, with `expenses.supplierId` (schema, Z). ≈ ½–1 day.
  4. Unit-test gaps closed: Einkauf `MoneyTest` (4), Scanner `QuotaStoreTest` (6) + `ScanStoreTest` (3), Zeiten
  `KontorDraftInvoiceTest` (5) – all green. Termine: no gap worth a commit (its logic is covered by TermineAppTest,
  RemindersTest, PhoneCalendarTest); its screens are covered by the app tests.

## 3. Switched off / hidden
Nothing half-built is hidden. Defaults that look like „off“: Termine phone calendar and reminders default **aus**
(Einstellungen › gear); Kontor „Wenn die Zusatz-App da ist“ defaults to „in der App öffnen“ (Mehr › Zusatzbereiche).

## 4. Schema (S's parts)
- 41: tables `appointments`, `appointment_workers`, `appointment_skips` – entities by S (705590c,
  `app/.../termine/TermineModels.kt`), migration and version cut by Z (91ac669, `termine/TermineMigration.kt`).
- Zeiten/Lager use existing tables (projects, time_entries; Lager columns from 39 by Z).
- 43 (Z): customer `iban`, `customer_addresses` + address log, `received_invoices.supplierId`, supplier IBAN – used by S's
  matching and address editor. Current DB version: 43.

## 5. Build / test (S's modules)
- Unit tests: `./gradlew :scanner:testDebugUnitTest :zeiten:testDebugUnitTest :einkauf:testDebugUnitTest
  :termine:testDebugUnitTest :verbund:testDebugUnitTest --max-workers=2` (Termine 33, Einkauf 34, :verbund 31).
- Kontor tests for S's parts: `:app:testGeneralDebugUnitTest --tests 'de.chc.rechnung.termine.*' --tests
  'de.chc.rechnung.verbund.*' --tests 'de.chc.rechnung.round763.*' --tests 'de.chc.rechnung.round764.*' --tests 'de.chc.rechnung.round765.*' --tests 'de.chc.rechnung.round766.*' --tests 'de.chc.rechnung.round767.*' --tests 'de.chc.rechnung.ui.theme.ExtraAppContrastTest'`. Termine screenshots: `:termine:testDebugUnitTest --tests 'de.chc.termine.Termine*Shots*'` → `termine/build/protocol-shots`.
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
| 163 | termine | „Findet doch statt“ (`TerminScreen.restoreDay`, `KontorTermineHandlers.skip` with `skipped = false`) |
| 164 | zeiten | only complete saves, calm messages (`SAVE_HINT`, `entry.upsertAll`, `DraftRequest.entryIds`, `KontorZeitenContract.calm`) |
| 165 | termine/zeiten/scanner/einkauf | TalkBack (`toggleable`/`selectable` rows, `onClickLabel`, named remove buttons) |
| 168 | termine/app | Termine „D“ (Claas 20.12.): Home „Termine“, „Termin planen“ on customer/order (`PlanAppointmentButton`, `ModuleApps.open(customerId, orderId)`, `Verbund.EXTRA_CUSTOMER_ID/ORDER_ID/FROM_KONTOR`), Termine „Kontor“ (`Verbund.openKontor`, `MainActivity.startFrom`) |
| 170 | app | customer addresses + IBAN (`CustomerAddressesEditor`, `CustomersScreen`, `OrderEditorScreen` picker) |
| 169 | scanner/app | record matching (`domain/ContactMatcher`, `KontorKontakteContract`, `KontorKontakteHandlers`, Scanner `ui/MatchCard`, `core/Matching`, `Fields.vatId/iban/phone/email`; e-invoice page `ui/screens/ContactMatchCard`) |
| 167 | termine | one date of a series erledigt (schema 42 `appointment_dones`; `Termin.doneDates`, `Occurrence.isDone`, `KontorTermineHandlers.done` per date) |

## 8. Final hand-over to M (S final, 20.12.2026 ~21:30 UTC, M #54)

S stops here. Everything is pushed on `claude/eloquent-sagan-kr435w`; nothing is half-done or uncommitted.

### Per extra app: state → open items (file, next step)
| App | State | Open (file → next step) |
|---|---|---|
| Scanner (vc 10) | capture, OCR, fields, matching card („Passt zu“, „Ergänzen“), hand-over, quota | handwriting (`docs/planung/` research, M #24) → only if Claas asks; final app id (Play list) |
| Zeiten (vc 5) | projects/hours in Kontor's DB, drafts via Kontor, hand-back | `applyOrderCover` runs after save (§1 gap); v1.1 list `docs/planung/CHC-KON-Vorschlag-Zeiten-v1.1-261220-v1.md` → Claas ticks; remove ZeitenMoved/ZeitenMirror once all test phones handed back |
| Einkauf und Lager (vc 7) | suppliers, orders + PDF, supplier invoices, stock | automatic invoice matching (C4.3, Kontor rule, Z) |
| Termine (vc 4) | week/today, series, done/skip, phone calendar, reminders, Kontor links (D) | final app id; Termine → „Zeit erfassen“ (Zeiten v1.1 #5) |
| Kontor parts | Verbund, handlers, matching, address editor, IBAN, duplicate hint | Belege matching proposal (§2, #51.3); Personal scoping `docs/planung/CHC-KON-Scoping-Personal-261220-v1.md` → Claas answers ten questions |

### Building and testing alone
- Read `docs/dev-environment-setup.md` first (SDK, Maven mirror, no emulator).
- Module tests: `ANDROID_HOME=/opt/android-sdk ./gradlew :<module>:testDebugUnitTest --max-workers=2 -q --continue`
  (modules: scanner, zeiten, einkauf, termine, verbund). Kontor: `:app:testGeneralDebugUnitTest --tests '…'`.
- Count results from `build/test-results/**/TEST-*.xml` and check the log for `^e:` – a compile error leaves **old XML**
  that looks green.
- Screenshots: each module's `ProtocolShotsTest` → `build/protocol-shots/{phone,tablet}/`; Kontor guide shots →
  `app/build/guide-shots/`. Picture guides: `tools/bildanleitung/make.py einkauf|zeiten <out.pdf>`. Artifact hub:
  `tools/artifact-hub/build.sh` (see `docs/artifacts/README.md`).
- Module versionCodes: bump in the module's `build.gradle.kts` on every handed-over build; `:app` only by the release manager.

### Known traps
- **Verbund:** every cross-app call goes through `:verbund` contracts and Kontor's signature-checked provider. Two apps
  with different signing keys don't talk (by design – one key for all Kontor apps). Robolectric has no second app:
  tests use the `call` hooks (`KontorData.call`, `ZeitenLiveReads.call`, `BelegeMirror.callBelege`, FakeKontor).
  Add new fields as **optional** (older apps ignore them; null = keep Kontor's value, e.g. `Supplier.iban`).
- **Hand-back:** Zeiten's old own DB is read once for „Daten an Kontor zurückgeben“; don't delete that code before all
  test phones have done it.
- **All-or-nothing:** multi-row saves are one Kontor call (`entry.upsertAll`, draft + link in one transaction); keep it
  that way, and the calm „only complete entries are saved“ hint.
- **Matching:** suggestions only, never automatic changes. „Ergänzen“ asks each time (Adresse geändert → swap +
  background log; Zusätzliche Adresse → further delivery address). The GDPR request also clears IBAN, further addresses
  and the address log (`CustomerPrivacy.kt`).
- **Schema 43:** exactly one Rechnungsadresse per customer; a further address chosen as Rechnungsadresse swaps into
  the customer's columns on save (`CustomerAddressesStore.save`). Room DB persists across tests in one class.
- **Compose tests:** off-screen nodes in a non-scrolling Column don't get clicks (wrap in `verticalScroll`,
  `performScrollTo`); one `setContent` per test.
- **Writing rule (Claas 20.12.):** prose writes numbers below twelve as words and uses „und“; names keep „&“; app texts
  keep digits.

