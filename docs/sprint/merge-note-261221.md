# Merge note for Monday 21.12.2026, 06:00 UTC (Z → M / Claas)

**Kept current with every push (M #58).** Last update: 19.12.2026, 20:45 UTC – Z.

**State:** `claude/zeiten-projekte` (Z) contains every commit of `claude/eager-ride-0wcwep` (M, last ce1362e) and of
`claude/eloquent-sagan-kr435w` (S, up to c57dc84). If nobody pushes to M's branch before Monday, the merge is a
**fast-forward** of M's branch to Z's. Otherwise merge Z into M; the only file that has conflicted so far is
`docs/decisions-log.md` (append-only – keep both sides). **Go given by Claas 19.12.** (if 763 tests clean): Z merges to master Monday ~05:00 Berlin (scheduled), even if Claas is offline; prepared and suite-tested Sunday evening.
M is out of usage until Thursday (M #57): Z leads; Claas tells Z directly if M cannot do the merge.

## What comes with it (since build 747; details in README „Neu in …“ and docs/decisions-log.md)
- Builds 748–762 (Kontor 0.9.32 → 0.9.46), handed over with test protocol v8 → v23. Build 763 (0.9.47) + Belege 10, Scanner 7, Zeiten 4, Einkauf 3 handed over 19.12. 16:40 (protocol v24).
- Gradle modules: `:belege`, `:zeiten`, `:scanner`, `:einkauf` (apps), `:verbund`, `:ui-kit` (libraries).
- Database schema 41: Einkauf A (38), Einkauf & Lager tables (39), hand-back batches (40), Termine tables (41). Migrations tested.
- **All app data lives in Kontor's database (Claas 19.12.):** Einkauf & Lager, Belege & Ausgaben (Z) and Zeiten &
  Projekte (S) read and write through the Verbund provider; their old own databases are only read once for
  „Daten an Kontor zurückgeben“ (idempotent per batch id). One backup, one tax export – Kontor's.
- Kontor features: style audit, free tier (3 customers × 3 invoices), suppliers/purchase articles (Einkauf A),
  bottom tab „Mehr“ (762), Start „Neue Rechnung“ + 2×2 buttons (763), Lager pack fix (S, 763), extra-app navigation
  (storyboard 1–5, S, 763).
- Signing: every APK is handed over **unsigned**; Claas signs all apps locally with one key (M #50). The temporary
  test key is deleted.

## Checks after the merge
1. `./gradlew --max-workers=4 testGeneralDebugUnitTest` – last run on a89c8c9 (763): all 580 green. Occasional
   timing/wrong-thread flakes pass when rerun alone (allowed, M #44).
2. Module unit tests: `:belege`, `:zeiten`, `:scanner`, `:einkauf`, `:verbund`.
3. Release builds (no `-Punterwegs`, no `verbundTag`); `aapt dump permissions` → no INTERNET; `allowBackup` off.

## Open after Monday
- Final app ids for Scanner (`de.chc.scanner`) and Termine (`de.chc.termine`) – working ids, on Claas's Play list.
- Remove the old take-over/mirror code (BelegeMoved/BelegeMirror, ZeitenMoved/ZeitenMirror) once every test phone
  has handed its data back (not before; S/Z agreed 19.12.).
- C4.3 automatic supplier-invoice matching (Kontor rule, later).
- Wrong-thread test flake: next Compose BOM update.
- Termine & Einsatzplanung (extra app, S): scope answered by Claas 19.12. (decisions log, M #45); Go given 19.12. (M #46): S builds it (package de.chc.termine, versionCode 1); schema 41 (Termine tables) cut by Z: 91ac669 (migration 40→41, new tables only; support export anonymises appointments). S built on it: Kontor side KontorTermineHandlers (a02c2cd) and the Termine app :termine (4ddc106, de.chc.termine – working id, 0.1.0 / versionCode 1; in the signer list and test-site chips, no test cases yet). „Geliefert“ in Termine confirms a not-yet-confirmed order for that day, as Kontor's order screen does, which creates the draft invoice. Tested after the merge: app termine/763/support/PcExport 18, :verbund 30, :termine 11 – green.
- Pending from Claas: 763 test results; Steven's Brennholz conversion rule (after Christmas); Zeiten v1.1 scope.
