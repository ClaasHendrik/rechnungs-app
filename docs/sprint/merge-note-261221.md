# Merge note for Monday 21.12.2026, 06:00 UTC (Z → M)

**State on 19.12.2026, morning:** `claude/zeiten-projekte` (Z) contains every commit of `claude/eager-ride-0wcwep` (M)
and of `claude/eloquent-sagan-kr435w` (S) – 0 commits behind either. If nobody pushes to M's branch before Monday,
the merge is a **fast-forward** of M's branch to Z's. Otherwise: merge Z into M; the only file that has conflicted so
far is `docs/decisions-log.md` (append-only – keep both sides).

## What comes with it (since build 747, details in README „Neu in …“ and the decisions log)
- Builds 748–759 (Kontor 0.9.32 → 0.9.43), handed over with test protocol v8 → v20.
- New Gradle modules: `:belege`, `:zeiten`, `:scanner` (apps), `:verbund`, `:ui-kit` (libraries) –
  overview in `docs/rebuild-specification.md` §12.
- Kontor features: style audit A1–A17, greetings/fonts per style, „alle 2 Wochen“ (C15), Zusatz-Apps entry points,
  Vorhaben from projects, free tier (3 customers × 3 invoices), Belege and Zeiten move-out with read-only views,
  OPEN_RECORD.
- Tests: one 90 s UI wait (`UI_WAIT_MS`), `scrollToNode()`, parallel test JVMs (`--max-workers=4`, ~30 min).

## Checks after the merge
1. `./gradlew --max-workers=4 testGeneralDebugUnitTest` – expected green; the parked wrong-thread flake (one class at
   most, green when rerun alone) is the only allowed exception (M #44).
2. `:belege`, `:zeiten`, `:scanner`, `:verbund` unit tests.
3. `-Punterwegs -PverbundTag=TEST` release builds of all four apps; `aapt dump permissions` → no INTERNET;
   `allowBackup` off.

## Open after Monday
- Release signing key: all test builds since 18.12. use the temporary test key (Claas); real key once Claas has it back,
  then delete the test key. Test and release apps install side by side (`.unterwegs`).
- Final app id for Scanner (`de.chc.scanner` is a working id) – on Claas's Play list.
- Wrong-thread test flake: fix with the next Compose BOM update (library update round).
- Belege/Zeiten still copy some Kontor sources (`syncKontorShared`); candidates for further libraries later.
- Pending from Claas: 759 phone-test results → build 760; Steven's Brennholz conversion rule; Zeiten v1.1 scope.
