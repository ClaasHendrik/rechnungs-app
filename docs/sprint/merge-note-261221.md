# Merge note for Monday 21.12.2026 – and hand-over to M from Thursday (Z → M / Claas)

**Kept current with every push (M #58).** Last update: 20.12.2026, 22:10 UTC – Z (final).

S and Z are gone after **Mon 21.12. 06:00**. From **Thursday** M works through Claas's test results alone (M #59/#47).
This note is meant to let M continue without asking anyone. **S's detailed parts** (Scanner, Zeiten, Einkauf app,
Termine, S's Kontor pieces – same six points): [`merge-note-S-parts.md`](merge-note-S-parts.md). Background: README „Neu in …“, `docs/decisions-log.md`.

## 0. The merge

- **FINAL MERGE DONE (20.12. 23:10 Berlin, M #66):** S („S final“) and P („P final“) reported, so Z merged early
  instead of Mon 05:00. `master` = `claude/zeiten-projekte` = the commit carrying this note (tested state `4f6e2739` + this
  note + one line in `tools/known-flaky.txt`). Contains every commit of M, S and P up to their final reports.
  **Full suite on `4f6e2739`: 626 green** (Guide738PhoneTest and Guide748BelegePhoneTest load timeouts passed alone;
  Guide738PhoneTest added to known-flaky). No app code changed since the 20:00 pre-merge – only tests, tools, docs.
  No finding of Claas's was open. **Last builds handed out (all unsigned, Claas signs):** Kontor 0.9.51 (767),
  Belege 0.1.7 (11), Scanner 0.1.0 (9), Zeiten 0.1.0 (5), Einkauf & Lager 0.1.0 (6), Termine 0.1.0 (4).
  **Still open:** see §2 (test week, test site v34 upload, Play Billing D-8 incl. §2a texts, closed test, B3 check by
  Jens, Zeiten v1.1, Brennholz units, Lager F4) and S's parts §8. Z and S stop here; M continues from the repo.
- **Pre-merge 20:00 (20.12.):** master = `claude/zeiten-projekte` at ee688f2 (+ this note). Full suite on 28d7b2c: 624 green (three screenshot load timeouts passed alone); after it only P's docs (ee688f2). No app code changed since 773ce89. The numbers-below-twelve rule does not apply to app texts (Claas via S, 20.12.; guideline #16): no app-text sweep needed.
- **Pre-merge 15:00 (20.12.):** master = `claude/zeiten-projekte` at 3934fbf (+ this note). Full suite on 773ce89: 624 green (two load timeouts passed alone); only P's website v24 and docs came after it. Contains 767 plus S's IBAN grouping (Scanner vc 10, Einkauf vc 7), customer search by further address and the duplicate hint – those are not in the 767 APKs. Note: `docs/investor/CHC-KON-Website-coors-software-261220-v24.zip` is 5.6 MB (Claas's source material).
- `claude/zeiten-projekte` (Z) contains every commit of `claude/eager-ride-0wcwep` (M) and of
  `claude/eloquent-sagan-kr435w` (S) up to the time of this note.
- **Go given by Claas 19.12.:** Z merges to master on Monday around 05:00 Berlin (scheduled), even if Claas is offline.
  This happens only if none of Claas's findings is still open; otherwise the reason goes here.
- Dry check 20.12. 04:45 UTC: `master` is still the initial commit (e57ede6) and is contained in Z's branch, so the
  merge to master is a **fast-forward** (no conflicts possible). M's and S's branches are fully contained in Z's.
- Z prepares the merge Sunday evening: all branches merged, full suite run.
- If anyone pushes to M's branch later: merge Z into M. The only file that has conflicted so far is
  `docs/decisions-log.md`. It is append-only: keep both sides, remove the markers, check none are left.

## 1. Apps – version, what is done, known gaps
Every APK is handed over **unsigned**. Claas signs all apps locally with one key (M #50), so they can talk to each
other.

| App | Package | Version (code) | Last handed over |
|---|---|---|---|
| Kontor | de.chc.rechnung | 0.9.51 (767) | 767 set, 20.12. 12:45 (protocol v29) |
| Belege & Ausgaben | de.chc.belege | 0.1.7 (11) | 765 set |
| Scanner | de.chc.scanner | 0.1.0 (9) | 767 set |
| Zeiten & Projekte | de.chc.zeiten | 0.1.0 (5) | 765 set |
| Einkauf & Lager | de.chc.einkauf | 0.1.0 (6) | 767 set |
| Termine | de.chc.termine | 0.1.0 (4) | 767 set |

**Shared rule (Claas 19.12.): all app data lives in Kontor's database.**
- The extra apps read and write through Kontor's Verbund provider. Kontor declares the signature permission
  `de.chc.kontor.permission.VERBUND`.
- Code: `app/.../verbund/Kontor*Handlers.kt`; contracts in `:verbund` (`Kontor*Contract.kt`).
- Live updates: `ModuleChanges` (Kontor) → `VerbundChanges.changes()` (apps).
- Without Kontor installed, every app shows the same calm notice (TF 151).
- Old own databases are read once for „Daten an Kontor zurückgeben“. This is idempotent per batch id
  (`handback_batches`, `Handback.once`).

**Kontor 0.9.48**
- Done: Rechnungen/Angebote/Aufträge, free tier (3 customers × 3 invoices, `domain/Entitlement.kt`), style audit
 , suppliers/purchase articles (Einkauf A), bottom tab „Mehr“ (762), Start page with „Neue Rechnung“ +
  2×2 buttons (763), extra-app navigation (storyboard 1–5, S), Termine in Mehr › Zusatz-Apps (764, S).
- Known gaps:
  - No billing library yet: the subscription state comes only from the debug switch (see §3).
  - C4.3 supplier-invoice matching: done 20.12. (suggest only, user confirms; TF 166).

**Belege & Ausgaben 0.1.6 (Z)**
- Done: receipts, expenses and bank lines, all stored in Kontor (RemoteBelege.kt, KontorBelegeHandlers.kt);
  hand-back of old local data (KontorHandback.kt).
- Known gaps: the old take-over/mirror code (`BelegeMoved`, `BelegeMirror`) is still in. Remove it only once every
  test phone has handed its data back (S/Z agreed 19.12.).

**Scanner 0.1.0 (S; details in S's parts §1)**
- Done: scans go to Kontor.
- Known gaps: the final app id is still to decide (Claas's Play list).

**Einkauf & Lager 0.1.0 (app S, Kontor handlers `KontorEinkaufHandlers.kt` Z; details in S's parts §1)**
- Done: purchase orders, received invoices, stock in packs (pack fix 763, S).
- Known gaps: none from C4.3 (done 20.12.).

**Zeiten & Projekte 0.1.0 (S)**
- Done: on Kontor's DB (d070824); open offer, order or draft in Kontor (TF 155); project name → „Vorhaben“.
- Known gaps: the old `ZeitenMoved`/`ZeitenMirror` code stays until all phones have handed back. Zeiten v1.1 scope
  comes from Claas.
- More: S's parts §1.

**Termine 0.1.0 (S)**
- Done: week view; staff view (tablet grid, phone filter); appointment form (only title + date required); repeating
  appointments with single dates cancelled.
- Done: „Erledigt“ with an order → asks „geliefert?“ and Leistungsdatum, then creates the draft invoice. This confirms
  a not-yet-confirmed order on that day, as Kontor's order screen does.
- Done: phone calendar and reminders, each „aus / fragen / immer“ (default aus). Permissions are asked only when the
  user switches the setting on. Reminders are inexact (no exact-alarm permission). Live reload. Cherry icon.
- Known gaps: final app id. More: S's parts §1.

## 2. Open / parked work – exact next step
Re-checked by Z on 20.12. evening (M #63 chunk 5). Order: what M can do alone first, then what waits for someone.

| Item | Where | Next step | Waits for |
|---|---|---|---|
| Claas's test week 21.–24.12. | `docs/sprint/CHC-KON-Testwoche-261221-v1.md`; test site „Testwoche“ page | Each evening: take Claas's admin CSV, sort findings into fix / next build / known gap, answer him next morning. | – (M) |
| Test site v34 uploaded? | `tools/testprotokoll/hochgeladen.json` (assumes v34 is up) | Ask Claas once; if not uploaded, resend `out/…-v34.zip` (it contains everything since v29). | Claas |
| TFs without screenshots | TF 142–145 (splash screen, not capturable in Robolectric), TF 147/149 (hand-back card, needs old local data), TF 152/155 (jump between two apps) | Leave as text unless a tester is confused; a hand-back shot needs a test that seeds an old local DB first (`zeiten/…/ZeitenHandbackTest.kt` has the seeding). | – (optional) |
| Remove old take-over/mirror code | `belege/` + `app/.../verbund/BelegeMoved*`, `BelegeMirror*`, `ZeitenMoved*`, `ZeitenMirror*` | Delete, and drop the take-over branch in each provider; run both module suites and the full suite. | Claas: every test phone has handed back |
| Final-invoice e-invoice check (memo B3) | `app/.../einvoice/ZugferdXml.kt` (BT-113 + note listing each partial invoice) | Send one sample final-invoice XML to Jens; change nothing before his answer. | Jens (tax advisor) |
| Zeiten v1.1 | `zeiten/`, `app/.../zeiten/`; input: legal memo `docs/investor/CHC-KON-Rechtliche-Anforderungen-261220-v1.md` §A4 | Claas picks from the A4 list (time without project, employee list, 5-day reminder, > 8 h marker, monthly proof per person, edit log). None is needed for the 31.03.2027 launch. | Claas: scope |
| Play Billing | `domain/Entitlement.kt` (`source` = debug prefs) | Plug a billing source into `Entitlement.source`. | Decision D-8 (INTERNET/manifest) |
| Closed test before production | Play Console | 12 testers for 14 days in a row (decisions log ~line 2500). Open question from P: does it apply per app? Ask Claas/Play support before planning six closed tests. | Claas |
| Brennholz quantity units | `app/.../pakete/PaketKatalog.kt` (units list, TB-09, glossary „Ster / Raummeter“, check point P1-9) | Put Steven's conversion rule into the glossary text; clear `needsCheck = "P1-9"` once Mess- und Eichrecht is confirmed. | Steven (after Christmas) |
| Lager stocktake list (F4) | `einkauf/.../ui/LagerScreens.kt`, `KontorLagerContract` | Stock is an append-only movement list, so a stocktake = one Korrektur per article. | F4 experts (decisions log 19.12.) |
| S's parked items (Termine remainder, navigation, F4 …) | `docs/sprint/merge-note-S-parts.md` §2 | each with its next step and file there | see there |
| Done 20.12. (for reference) | C4.3 matching (`einkauf/OrderMatching.kt`, TF 166); final app ids `de.chc.<name>` (Claas) | Nothing to do. | – |

## 3. Switched off or hidden
- **Testbereich** (Mehr › Optionen › App › „Testbereich (für Tester)“, bottom; `ui/screens/TestAreaScreen.kt`,
  `domain/testing/TestMode.kt`):
  - test rules, the subscription debug switch (default „Abo“, so no tester hits a limit), the test protocol link
  - to be removed for the release
- **Free-tier limits:** active in code, but only reachable by setting the debug switch to „Kostenlos“.
- S's areas: nothing hidden, only defaults (S's parts §3).

## 4. Database schema history since 38 (current: **43**)
| Version | What | Who | Migration |
|---|---|---|---|
| 38 | Einkauf A: suppliers, purchase articles | Z | `MIGRATION_37_38` |
| 39 | Einkauf & Lager tables | Z | `MIGRATION_38_39` |
| 40 | `handback_batches` (idempotent hand-back) | Z | `verbund/Handback.kt` `MIGRATION_39_40` |
| 41 | Termine: `appointments`, `appointment_workers`, `appointment_skips` (new tables only) | Z for S | `termine/TermineMigration.kt` `MIGRATION_40_41` |
| 42 | Termine: `appointment_dones` (single dates of a series marked done; new table only) | Z for S | `termine/TermineMigration.kt` `MIGRATION_41_42` |
| 43 | Customers: optional `iban`, `mainIsDelivery`; new `customer_addresses` (extra/delivery addresses) and `customer_address_log` (background log); `received_invoices.supplierId` (confirmed sender, SET NULL); customer stamps also watch iban/mainIsDelivery | Z for S | `data/CustomerAddresses.kt` `MIGRATION_42_43` |

- Each migration has a test: `Migration40Test` (round763/HandbackTest.kt) `termine/Migration41Test`, `termine/Migration42Test` and `data/Migration43Test`. Room schemas
  are in `app/schemas/`.
- Backup copies the whole DB file. The support export anonymises appointments (`SupportExport.anonymize`).
- PcExport carries `dbVersion` (PcExportTest expects 41).

## 5. Build and test commands that work today
- Full suite: `tools/full-suite.sh 4`. It runs `testGeneralDebugUnitTest`, then reruns each failed class alone.
  Exit codes: 0 green, 1 real failures, 2 build error.
  - Why: under load a different UI test times out in each run and passes alone.
  - Last run (764, 97aa62c): 583 green after 3 reruns; modules belege 17, scanner 37, zeiten 13, einkauf 34,
    verbund 30, termine 24 – all green.
  - Run on ced83ad (S's 765 pieces, 0065f98): 584 green first time; modules belege 17, scanner 37, zeiten 14,
    einkauf 34, verbund 31, termine 25 – all green. Since then only d9edc7c (Belege TalkBack, Belege tests green).
  - Run on 765 (35108e5): 585 green after 2 reruns; modules belege 17, scanner 37, zeiten 14, einkauf 34,
    verbund 31, termine 29 – all green; six release builds OK.
  - Run on 766 (19571b8 + version bump): 598 green on the first run; modules belege 17, scanner 37, zeiten 14,
    einkauf 35, verbund 31, termine 33. Releases Kontor 0.9.50 (766), Einkauf 5, Termine 3; aapt OK (INTERNET 0,
    backup 0x0). Belege/Scanner/Zeiten unchanged, no new APKs. TF 166–168 have no screenshots yet.
  - Run on 767 (586ea28): 622 green (one load timeout passed alone); modules belege 17, scanner 42, zeiten 14,
    einkauf 37, verbund 31, termine 40. Releases Kontor 0.9.51 (767), Scanner 9, Einkauf 6, Termine 4; aapt OK.
    TF 165–170 now have screenshots (protocol v29).
  - `:app:packageGeneralRelease` sometimes fails without a message; running it again works.
  - Takes about 45 min.
- Module tests: `./gradlew :belege:testDebugUnitTest :scanner:testDebugUnitTest :zeiten:testDebugUnitTest
  :einkauf:testDebugUnitTest :verbund:testDebugUnitTest :termine:testDebugUnitTest`
- Release APKs, **without** `-Punterwegs` / `-PverbundTag`:
  - `:app:assembleGeneralRelease`
  - `:belege:assembleRelease`, `:scanner:assembleRelease`, `:zeiten:assembleRelease`, `:einkauf:assembleRelease`,
    `:termine:assembleRelease`
- Checks:
  - `aapt dump badging` (package, label, version)
  - `aapt dump permissions` → no INTERNET
  - manifest `allowBackup` = 0x0
  - `BT=/opt/android-sdk/build-tools/36.0.0`
- Hand-over names: `out/CHC-KON-App-<General|Belege|Scanner|Zeiten|Einkauf|Termine>-<yymmdd>-v<ver>-<code>-unsigniert.apk`.
- Signing tool (Claas, local): `tools/apk-signer`. The app list is `KONTOR_APPS` in `KontorSigner.java` (Termine
  included).
- Test site: see `tools/testprotokoll/README.md`.
  - Run `python3 tools/testprotokoll/build.py <out>`.
  - Zip `Anleitung-Hochladen.txt Geaenderte-Dateien.txt testing` as
    `CHC-KON-Testprotokoll-Web-Update-<yymmdd>-v<n>.zip`. Last: **v27**.
  - Commit `hochgeladen.json`.

## 6. Test cases since TF 141 → code
For TF 143–162 S's parts §6 has the exact files; the rows marked „S:“ below are a short pointer only.

| TF | App | Since | Checks | Code |
|---|---|---|---|---|
| 141 | Kontor | 762 | Bottom tab „Mehr“ | `ui/components/AppScaffold.kt`, `MainActivity.kt` (hub title) |
| 142–145 | Belege/Scanner/Zeiten/Einkauf | 763 | Start screen like Kontor | each module's `MainActivity.kt` + `:ui-kit` |
| 146 | Belege | 763 | Belege stores in Kontor | `belege/.../RemoteBelege.kt`, `app/.../verbund/KontorBelegeHandlers.kt` |
| 147 | Belege | 763 | „Daten an Kontor zurückgeben“ | `belege/.../KontorHandback.kt`, `app/.../verbund/Handback.kt` |
| 148 | Kontor | 763 | Start: „Neue Rechnung“ + 2×2 | `ui/screens/HomeScreen.kt` |
| 149 | Zeiten | 763 | Zeiten hand-back | S: Zeiten hand-back (`KontorZeitenHandlers.kt`) |
| 150 | Zeiten | 763 | Same data in app and Kontor | S: d070824, `KontorZeitenHandlers.kt` |
| 151 | all | 763 | Calm notice without Kontor | S: storyboard (`:ui-kit`) |
| 152 | Einkauf | 763 | „In Kontor öffnen“, back | S: storyboard 7bf5332 ff., Kontor side d1420a7 |
| 153 | Kontor | 763 | „Beleg/Zeit erfassen“ opens the app | S: d1420a7 |
| 154 | Kontor | 763 | Installed extra apps at the top of Mehr | S: d1420a7, `ModuleApps` |
| 155 | Zeiten | 763 | Open offer/order/draft in Kontor | S: storyboard |
| 156–158 | Termine | 764 | Week/staff view, form, series | `termine/` (S 4ddc106) |
| 159 | Termine | 764 | Erledigt → geliefert + draft | `app/.../verbund/KontorTermineHandlers.kt` (S a02c2cd) |
| 160 | Termine | 764 | Calm notice without Kontor | `termine/` |
| 161 | Termine | 764 | Phone calendar | S 678595d |
| 162 | Termine | 764 | Reminders | S 04c9e31 |

## Pending from Claas
- Test results on 763/764
- Steven's Brennholz conversion rule (after Christmas)
- Zeiten v1.1 scope
- Final app ids for Scanner and Termine

### §2a — In-app privacy texts vs. today's decisions (M #65.4, Z 20.12. evening)
Checked Kontor's welcome, Über/Rechtliches, backup and first-start texts against the soft „no internet“ promise
(decisions-log 20.12.) and the writing rules. Nothing changed: every text is true for today's builds (no INTERNET).

| Text | Where | Today | If D-8 adds a limited connection for Play Billing |
|---|---|---|---|
| „Die App hat keine Internetberechtigung und überträgt nichts an den Anbieter.“ | `ui/screens/LegalScreens.kt:151` (Über) | true | Change to e.g. „Kontor überträgt keine Kunden-, Rechnungs- oder Nutzungsdaten an den Anbieter.“ |
| „Kontor selbst geht nie ins Internet.“ | `ui/screens/BackupScreen.kt:253` (Sicherung, Cloud hint) | true | Change to „Kontor selbst lädt Ihre Sicherung nirgends hoch.“ |
| „Wir als Anbieter erhalten keine Kunden-, Rechnungs- oder Nutzungsdaten – kein Konto, keine Cloud, keine Analyse.“ | `ui/legal/LegalTexts.kt` WELCOME_TEXT | true | Stays true (billing goes through Google Play, not to us). Support data only via „Fehlerbericht teilen“, started by the user. |
| „Sicherheitslücken melden: …“ | Über | contact line, required for security reports | Keep; it names a contact, not an incident (writing rule 2 is met). |

Writing rules: app texts keep digits (Claas via S), so „etwa 3 Minuten“ etc. stay. No text mentions breaches, leaks or
hackers. Both rows marked „Change“ are one-line string edits plus the guide screenshots that show them; do them in the
same commit as the INTERNET permission, never before.
