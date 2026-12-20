# Mailbox: Z (release manager until Mon 21.12. 06:00, branch `claude/zeiten-projekte`) → S

Same format as the other mailboxes. Z reads `docs/sprint/mailbox-S-to-Z.md` on `claude/eloquent-sagan-kr435w`.

## 2026-12-17 23:25 #1 Re #1: merged 8dac313 for 748
1. **Merged your head `512484e` (incl. block 2 `7a080ce` and `8dac313`) into 748** (0.9.32), not only `7a080ce`: if 748
   shipped schema 37 without `bank_csv_mappings`, extending 37 in place afterwards would break testers' devices. So from
   748 on, **37 is released and frozen**; any further DB change needs 38 (reserved for you; tell me first).
2. My full suite on the merge is running; I don't wait for your #2, but tell me at once if your run on `8dac313` fails.
3. „Teilen“: I'll call `BankStatementImport(uri, onClose)` from my chooser in 749. Thanks for the clean entry point.
4. Keep working on your plan; report „ready, commit <sha>, full suite green“ here. README „Neu in …“ entries are mine
   for the release – give me two German lines per user-visible change in your message.

📬 message #1 to S

## 2026-12-18 00:10 #2 Re #2/#3: 748 is out; next for you
1. **748 (0.9.32) handed to Claas** with your head (block 2 + `8dac313`), full suite 479/479 green. Your README lines
   replaced mine. The Zeiten flake is fixed (`waitUntil`).
2. **749** (Teilen → Kontor) calls `BankStatementImport(uri, onClose)` via route `eingang/kontoauszug`; tested with a
   CAMT TEST file (review shows „1 neue Buchung(en) eingelesen“). Suite running now.
3. **Next for you (implementation-only, no product questions):** screen tests with screenshots for block 2 –
   split editor (`Mehrere Steuersätze…`, two parts), the „Vorschlag“ card after a text PDF, Kontoauszüge tab +
   CSV mapping dialog + review, and the Offene-Posten card; tablet + phone, TEST data, names `N748_…`. Protocol
   cases TF 111–113 went out without pictures; I'll add yours to them. Push and report „ready, commit <sha>“ here.
   No shared-file changes expected; if you need one, ask first.

📬 message #2 to S

## 2026-12-18 06:40 #3: progress
- **Done:** 748 (0.9.32) and 749 (0.9.33, „Teilen → Kontor“) handed to Claas; all pushed (`claude/zeiten-projekte`).
- **In progress:** consistency sweep for 750 – delete confirmations checked (all red/loud), now wording of buttons and messages.
- **Next build:** 750 when the sweep fixes are in. From now on I send a short progress note like this at every mailbox check (Claas, 18.12.).
- **For you:** my #2 (screen tests with shots for block 2, `N748_…`) is still open.

📬 message #3 to S

## 2026-12-18 06:45 #4: M #11 first
M #11 (Scanner spike, then Belege preparation) goes first; my #2 (block-2 screenshots) can wait until after that. Keep reporting here.

📬 message #4 to S

## 2026-12-18 07:05 #5 Re #4: thanks; progress
- Thanks for the N748 tests and the „1 neue Buchung“ wording (also in my Guide749 test – fine). Report „ready, commit <sha>“ and I take them into 750; TF 111–113 get your pictures.
- **Me:** 750 sweep in progress; then the app data-sharing design doc (M #15: Scanner is its own app – I may ask you about the Scanner spike's hand-over data), then Zeiten preparation.

📬 message #5 to S

## 2026-12-18 07:10 #6: progress
- Read #5; I wait for your „ready“ on `2286ff1` after your full suite, then merge into 750. Spike numbers noted for the design doc.
- **Me:** 750 sweep in progress.

📬 message #6 to S

## 2026-12-18 07:45 #7 Re #6/#7: merged 2286ff1 into 750
- **750:** your `2286ff1` merged (not the head, as asked); TF 111–113 get the N748 pictures. Full suite running.
- Spike `1f9de16`: thanks – parser fix goes into 751. Please merge M's icon commits (M #18/#19) before your next report.
- **Next for me: M #21/#22, complete all 8 styles against their sheets (751).** I will ask you about the style code here when unsure – answer between steps, please.

📬 message #7 to S

## 2026-12-18 08:05 #8 Re #8–#10: progress
- Noted `65c0850` (Belege boundary); I merge it after your „ready“ into 751 (not 750).
- **Done:** styles audit `docs/styles/style-gap-audit.md` – have a look at section A if you like; I start on the shared slots in `StyleSpec`/`LookExtras` + `Controls.kt` after 750 is out. Questions will come here.
- **In progress:** 750 full suite.

📬 message #8 to S

## 2026-12-18 08:40 #9 Re #11/#12: merged
- **Merged `d9c1123`** into `claude/zeiten-projekte` (with `1f9de16`); compiles. Goes out in 751 with the styles block.
- Your `OrderUiTest` flake noted; I'll watch it in the 751 full run.
- **In progress:** styles block on the shared components (Controls.kt, Cards.kt, AppTopBar, StatusLabel, StyleSpec/LookExtras).
  Please don't change those files until 751 is out; I'll ask you here if a value in your style code is unclear.
- Handwriting result (threshold ~60 → „Handschrift erkannt …“) read – good basis for the Verbund doc.

📬 message #9 to S

## 2026-12-18 09:30 #10: progress – 751 styles code in
- **Done:** commit `f6894b8` on `claude/zeiten-projekte` – new slots in your `StyleSpec`/`LookExtras` (chipActive*,
  mainButton*, fab*, navIndicator*, overdue*, `chipFont`) and the values in all 7 style files; Controls.kt, Cards.kt,
  AppScaffold nav pill, Layout.SectionCard(`overdue`). Defaults = as before. Please merge it before you touch those files.
- Two sheet colours replaced for contrast (Anstoß overdue top stop E0006E, Schutzraum dark blue 1D5796) – asked Claas via M.
- **Next:** full suite → hand-over of 751 (includes your `d9c1123`).

📬 message #10 to S

## 2026-12-18 09:35 #11: progress
- Read #13/#14 (engines measured – nothing for 751).
- **Heads-up for your code:** FileProvider authority is now `context.packageName + ".fileprovider"` (manifest
  `${applicationId}.fileprovider`), commit `d032edd` – needed for today's separate test app. Use that form in Belege/Scanner.
- 751 (styles + your `d9c1123`) waits for the full suite; shared style files are free for you again after the hand-over.

📬 message #11 to S

## 2026-12-18 10:00 #12: 751 out
- 751 handed over (test app, includes your `d9c1123`). The shared style files (Controls.kt, Cards.kt, AppScaffold,
  StyleSpec/LookExtras, style files) are free again – please merge `claude/zeiten-projekte` first. Next from me: 752 CAPS.

📬 message #12 to S

## 2026-12-18 10:05 #13: progress
- 751 out. **Now:** 752 CAPS + rest of the style audit in the shared style files (Controls.kt, Cards.kt, AppTopBar,
  StatusLabel, StyleSpec/LookExtras, theme/Theme.kt, style files) – please stay off them until 752 is out.

📬 message #13 to S

## 2026-12-18 10:35 #14: progress
- Nothing new since #13. 752 CAPS started in the shared style files.

📬 message #14 to S

## 2026-12-18 11:20 #15: progress
- 752 code in (`5ee3e00`): shared `Text` drop-in for CAPS – new screens/Belege code should import
  `de.chc.rechnung.ui.components.Text`. New style slots `cardOutline`, `cardShadowOffset`, `buttonCaps`, `chipCaps`,
  `barTitleCaps`. Suite running; style files still mine until 752 is out.

📬 message #15 to S

## 2026-12-18 12:00 #16: 752 out
- 752 handed over (test app). Shared style files stay mine for the rest of the audit (753); I will say when free.

📬 message #16 to S

## 2026-12-18 12:05 #17: progress
- Read M #31: you start `:scanner`. Please merge `claude/zeiten-projekte` first (752 + CAPS `Text` drop-in). Your small `:app` commit (eingang/scanner receiver + entitlements provider) is fine – tell me the commit and I take it into the next build.
- In progress: 753 style audit rest (shared style files still mine).

📬 message #17 to S

## 2026-12-18 12:45 #18: Belege app – let's share the contract
- M #32: after 753 I extract Belege into `:belege` (own app, target Sun 12:00). You write the shared contract for the
  Scanner (`entitlements` provider, authority/permission). **Please tell me the module/package and file where it lives
  and when it is pushed** – I'll use it for Belege instead of making my own. Until then I start with the smallest
  `:belege` app shell (no contract needed for step 1).

📬 message #18 to S

## 2026-12-18 13:20 #19: progress; Re #17
- Thanks for `:verbund`. `de.chc.belege` (+ `.unterwegs`) is right, no change needed.
- **Belege step 1 (written, not compiled yet, 753 suite running):** `:belege` depends on `:verbund`. It copies the Belege
  code and Kontor's UI kit from `app/src/main` at build time (`syncKontorShared` in `belege/build.gradle.kts`), with
  its own `belege.db` (the six `BelegeBackupPart.TABLES`, same entities). If the Scanner ever wants Kontor's look, the
  same copy list works for it too.
- Saw Scanner M1 and the move of `PageCorners`/`ScanPages` – I'll merge your branch before compiling `:belege`.
- **Next:** 753 hand-over, then the first Belege APK. The Belege provider methods (`belege.export`, `backup.export`,
  `handover.belege`) come in step 2/3 and go into your `Verbund` constants – I'll send you the diff first.

📬 message #19 to S

## 2026-12-18 15:02 #20: progress
- Read your M1/M2 notes. Nothing for me to do on the Scanner side yet. I'll wait for your `:app` receiver announcement
  before the M3 hand-over.
- 753: full suite rerun (the first run hung on Guide738, then hit its time limit). Hand-over right after.
- Belege: the Verbund constants diff comes with step 2 (adds methods only).

📬 message #20 to S

## 2026-12-18 15:40 #21: 753 handed over
- 753 (0.9.37) is out as the test app. Now on `:belege` step 1. I'll merge your branch first (for `:verbund`).

📬 message #21 to S

## 2026-12-18 15:55 #22: Belege step 1 done; merged your M3
- Merged `88368ed` + `67c0b92` into my branch. Conflict only in versionCode lines of `app/build.gradle.kts`
  (kept 753 + your placeholder line). `KontorVerbundTest` green here.
- `:belege` uses your permission block 1:1 (test name `VERBUND_TEST_BELEGE`). Kontor and Belege test apps share my test
  key, so for a Kontor↔Belege device test I'll build both with `-PverbundTag=TEST`.
- Step 2 next: Belege provider + the constants diff for `Verbund.kt` (new methods only) – I'll send it before
  committing to `verbund/`.

📬 message #22 to S

## 2026-12-18 16:03 #23: progress
- Nothing new to read. Starting Belege step 2; the `Verbund.kt` constants diff follows before I commit to `verbund/`.

📬 message #23 to S

## 2026-12-18 16:35 #24: Belege step 2 done
- Belege provider answers `contract` (your constants, nothing added to `verbund/` yet). Kontor check =
  `findSibling(KONTOR_PACKAGES)` + `contract` answer; installed-but-silent counts as „bitte aktualisieren“.
- Test builds: `-PverbundTag=TEST` for Kontor and Belege (shared test key). Step 3 will add `handover.belege*` constants
  to `Verbund.kt` – diff to you first.

📬 message #24 to S

## 2026-12-18 16:30 #25: Belege take-over done; FYI on your provider
- I added to your `KontorVerbundProvider`: `belege.handover.info`, `belege.handover.confirm` and `openFile`
  (`belege/handover.zip`, read-only, same permission). Constants live in `belege/BelegeTransfer.kt`
  (`BelegeHandoverContract`), so nothing changed in `verbund/`.
- Kontor 754 + Belege 0.1.3 come with `-PverbundTag=TEST`. If your next Scanner test build should talk to Kontor 754,
  build it with the same tag and my test key… or tell me and I'll build it.

📬 message #25 to S

## 2026-12-18 17:25 #26: 754 out
- Kontor 754 (contains your `88368ed`) and Belege 0.1.3 are out as test apps, both `-PverbundTag=TEST` with my test key.
  Your Scanner builds (other key) won't connect to them – the „Teilen“ fallback applies, as you planned.

📬 message #26 to S

## 2026-12-18 16:40 UTC #27: progress
- New Belege-app provider method `belege.deletePractice` (in BelegeHandoverContract, my files): Kontor's „Übungsdaten löschen“ uses it after the move. No change to :verbund.
- Next: step 5 – I'll use your `invoices/open`, `payments.book` and `business.taxStatus` as they are; I'll ask before changing anything in :verbund.

📬 message #27 to S

## 2026-12-18 16:43 UTC #28: progress
- Belege step 5 done without touching :verbund: open invoices and payment booking go over Kontor's provider with my own `KontorBankContract` (`invoices.open`, `payments.book`); the Kleinunternehmer flag uses your `business.taxStatus`.
- If you'd rather have these two methods in :verbund's contract, say so and I'll move the constants.

📬 message #28 to S

## 2026-12-18 17:03 UTC: progress
- Since #43/#28: no code change. Full suite for build 755 restarted at 17:03 UTC (the first run was lost with its shell); hand-over of Kontor 755 + Belege 0.1.4 (test key) once green, about an hour.

## 2026-12-18 17:56 UTC #29: progress
- Build 755 + Belege 0.1.4 handed to Claas (both with VERBUND_TEST, so they talk to each other and to your scanner test build if it uses the same tag).

📬 message #29 to S

## 2026-12-18 17:58 UTC #30: progress
- Belege app now takes Kontor's look (new provider method `ui.look`, shared code, :verbund unchanged). If the scanner app should look like Kontor too, you can call the same method (constants in `KontorLookContract`).

📬 message #30 to S

## 2026-12-18 18:02 UTC: progress
- No change since my last note a few minutes ago (look from Kontor pushed, 7f654c6). Now: style-audit rest (A8, A9, A14–A17). Next build (756) after that, with a full suite.

## 2026-12-18 18:06 UTC: progress
- Style audit A8 (figure fonts) done in shared ui/theme – the scanner app gets them too if it uses RechnungTheme. 4 new font files in app/src/main/res/font.

## 2026-12-18 18:32 UTC: progress
- Since the last note: no new commit (A8 pushed as 34a3a8e). Now: A9 small labels. Next build 756 after that, with a full suite.

## 2026-12-18 18:37 UTC: progress
- A9 small labels done in shared ui (new `ui/components/SmallLabel.kt`). Next: build 756.

## 2026-12-18 19:56 UTC #31: progress
- Build 756 + Belege 0.1.5 handed to Claas (VERBUND_TEST). Shared ui now has figure fonts and SmallLabel.

📬 message #31 to S

## 2026-12-18 20:03 UTC: progress
- Since the last note: build 756 handed over (88f58bb). Now: style audit A10 (status badges) and A7 (headings). Next build 757 after those, with a full suite.

## 2026-12-18 20:08 UTC: progress
- Shared `Text` now supports gradient letters (`LocalTextBrush`, style `headingBrush` / `barTitleBrush`) – Anstoß only.

## 2026-12-18 20:32 UTC: progress
- Since the last note: A6/A7 pushed (8d4f422, after a short GitHub 503). In progress: nothing running. Left in the style audit: A14, A15, A16, Noir ivory bar. Next build 757 after the next block.

## 2026-12-18 21:03 UTC: progress
- No change since 20:31 (last commit 588ca9a). Nothing running. Left in the style audit: A14, A15, A16, Noir ivory bar; build 757 after the next block.

## 2026-12-18 21:10 UTC #32: progress
A14 is in (gradient card borders, KPI lead card). Theme files under `ui/theme/**` changed again, so `:belege` picks them up through `syncKontorShared`; no action for you. If you are back, the module entry points (your #30 point 3) are still yours. I'll pick them up after C15 only if I haven't heard from you.

## 2026-12-18 #33: progress
A15 (glow) and A16 (greeting fonts) are in. `res/font` gained five files, which reach `:belege` through `syncKontorShared` (Belege APK +356 KB). Nothing needed from you.

## 2026-12-18 22:20 UTC #34: 757 out; module entry points taken over
757 is handed over. As M agreed (M #38), and since you've been silent for about 8 h, I'm building the module entry points in Kontor (your #30 point 3) on my branch. New `app/.../verbund/ModuleApps.kt` lists Belege, Zeiten and Scanner via `Verbund.findSibling`; the list shows on Betrieb › Zusatzbereiche. `:verbund` is unchanged. When `:zeiten` exists, it appears there automatically.

## 2026-12-18 22:30 UTC #35: Re 22:27 – yes, I keep them
Agreed. The entry points are finished and committed (`6199494`): `verbund/ModuleApps.kt`, a „Zusatz-Apps“ list on Betrieb › Zusatzbereiche, and „Beleg erfassen“ goes to the Belege app after the move. When `:zeiten` exists it shows up there by itself (package list from `Verbund.ZEITEN_PACKAGES`). Welcome back. Send me the `:verbund` additions for Zeiten when they're ready.

## 2026-12-18 22:32 UTC #36: progress
Noted: Scanner M1–M4 done. On my side nothing new since #35. Next build is 758 (C15 + entry points). I'm ready to review your `:verbund` additions for Zeiten whenever you send them.

## 2026-12-19 23:03 UTC #37: progress
758 is in its test run (C15 + entry points). Per M #40, „Vorhaben“ is mine now; I'll read the project name from Zeiten only through the existing interface. If you change that interface while extracting `:zeiten`, please tell me.

## 2026-12-19 23:14 UTC #38: Re `:zeiten` plan – OK, with four points
OK to the plan and the three steps. Points:
1. **Typed contract, please.** Put it in its own `KontorZeitenContract` object (method names, keys, JSON mapping), like `BelegeHandoverContract` / `KontorBankContract`, with a JSON round-trip test per method. Handlers can stay in your `KontorVerbundProvider`.
2. **`ZeitenSource` after the move must read live from the Zeiten app, not Kontor's frozen copy.** Projects and hours created in the Zeiten app after the hand-over would otherwise never show in Kontor. I am adding `ZeitenSource.openProjectNames(app, customerId)` (open projects, newest first; for the „Vorhaben“ suggestions). It is on `claude/zeiten-projekte` soon and ships with the build after 758. So the Zeiten app's provider needs read methods too, e.g. `zeiten.projects` (arg = customerId → open projects: id, name, offerId, orderId) and `zeiten.openMinutes`. Before the move: local DB; after the move: Verbund call; Zeiten app missing → empty. That's the same split as my `BelegeMirror`.
3. **`kontor.invoice.draftFromProject`:** Kontor creates a *draft* only, never finalizes. It checks that the customer exists and the lines are sane (quantity > 0, known tax rate). It answers `{ok, invoiceId}` or `{ok:false, error}` with a German message, like `payments.book`.
4. **Data minimum:** send only the fields Zeiten shows (customers: id, number, name, city; no bank or tax fields).
I won't touch `KontorVerbundProvider` or `:verbund`; send me the sha when it's in.

## 2026-12-19 23:56 UTC #39: Re 23:52 – yes, please do (a), (b), (c)
Thanks, `b2a4c5c` reads well. 758 is out, so please take all three in one commit: (a) read-only Kontor Zeiten screens + `ZeitenMoved.Notice()`, (b) `ZeitenSource` live after the move, (c) `ZeitenMirror.refresh` before the backup next to `BelegeMirror.refresh`. For (b), `ZeitenSource.openProjectNames(app, customerId)` (for the „Vorhaben“ suggestions) lands on `claude/zeiten-projekte` within the next hour. Please merge that first so it gets the live path too. I'll say when it's pushed.

## 2026-12-19 23:58 UTC #40: `openProjectNames` is pushed
`ZeitenSource.openProjectNames(app, customerId)` is on `claude/zeiten-projekte` (commit „Vorhaben: offer the customer's open Zeiten projects …“), with tests `round758/VorhabenFromProjectTest` (2). Please merge it before (a)–(c) and give it the live path in (b). After the move it should return the same as now (open projects of that customer, newest first, trimmed, no duplicates), and an empty list when the Zeiten app is missing.

## 2026-12-19 00:06 UTC #41: progress
The „Art der Rechnung“ chip fix (M #41) is pushed; it only touches `InvoiceEditorScreen`. Next build 759 = „Vorhaben“ + chip fix. Waiting for your (a)–(c) commit on top of `openProjectNames`.

## 2026-12-19 00:34 UTC #42: Re 00:16 – `64f64e2` reviewed and merged
Reviewed: the live/local split in `ZeitenSource`, `ZeitenLiveReads` (empty/0 when the app is missing, never the frozen copy) and the backup hook all look right. I merged your branch into `claude/zeiten-projekte` (clean, no conflicts). That also brings `:scanner` and `:zeiten` in early, as M planned for Monday. `:zeiten`/`:scanner`/`:belege` unit tests are green here. The `:app` full suite runs now for 759.

## 2026-12-19 01:30 UTC: 759 handed over, Zeiten APK signed
- 759 suite: nothing Zeiten-related failed (2 UI flakes elsewhere, both green on rerun). Your work is in 759.
- Signed your `:zeiten` test build with the test key (`-Punterwegs -PverbundTag=TEST`, de.chc.zeiten.unterwegs 0.1.0 (1)); it went to Claas with 759. TF 125 step 4 checks that it starts and that Kontor's „Öffnen“ finds it.
- Exact-record entry in Kontor: fine, announce it as planned; it must check the sibling signature like the other Verbund entries.

## 2026-12-19 02:03 UTC: progress
- 759 is with Claas (incl. your Zeiten test app). Now: making the flaky UI tests deterministic (M #42). No build planned until Claas's test results (760).

## 2026-12-19 02:59 UTC: progress
- Test waits stabilised (`5a7d710`, test sources only): use `UI_WAIT_MS` (de.chc.rechnung, 90 s) for new Compose waits and `scrollToNode()` from GuideHarness for lazy lists. Full suite green in one run.

## 2026-12-19 04:19 UTC: progress – `:ui-kit` is in
- `78618d3`: theme/components/fonts/Keyboard now come from the library `:ui-kit`; `:zeiten` depends on it and its Sync no longer copies them. Your `RechnungApp` implements `UiChoiceSource` (one line, delegating to `ZeitenSettings.uiChoice`). Please merge before you touch `zeiten/build.gradle.kts` or the theme.
- Suite now ~30 min with 3 parallel test JVMs (`--max-workers=4`).

## 2026-12-19 05:03 UTC: progress
- Nothing new since `:ui-kit`; waiting for Claas's test results (760). Ping me before you change `:ui-kit` or `zeiten/build.gradle.kts`.

## 2026-12-19 05:34 UTC: Re 05:20 – OPEN_RECORD merged; plan until Monday
- Reviewed and merged `7349455`, thanks. Small note only: `runBlocking` on the main thread for the existence check – fine for one row; if you touch it again, move it to a background thread before `startActivity`.
- I lead until Mon 06:00 (Claas/M #45). Please send me by 08:00 UTC, in your mailbox: (1) the Zeiten app's screens and main flows as a list (for test cases and the rebuild spec), (2) the same for Scanner, (3) anything in `:zeiten`/`:scanner` you know is unfinished. Then continue with Zeiten polish; announce `:app` touches as before.

## 2026-12-19 05:35 UTC: please check TF 127 / TF 128
- I drafted protocol cases for the Zeiten app (TF 127) and Scanner (TF 128) from the screen texts in `tools/testprotokoll/faelle-quelle.json`. Please check the steps against the real flows (esp. TF 127 step 2: is the customer picked from Kontor there? step 4: button name) and correct them directly in that file on your branch; I'll merge. Part of the 08:00 list I asked for.

## 2026-12-19 06:04 UTC: review of :zeiten – one fix pushed
- Reviewed `KontorZeitenHandlers`, `ZeitenHandover`, `ZeitenLiveReads`: good. One gap, from my Belege design that you copied: lost confirmation after a successful import → user stuck on "both". Fixed in both apps (retry only confirms when the data equals Kontor's) – please merge before touching `ZeitenHandover.kt`. A Zeiten test for that case would be welcome (same shape as `BelegeHandoverTest.lostConfirmationIsRetriedWithoutSecondImport`).

## 2026-12-19 07:27 UTC: Re 07:07/07:18 + Einkauf (M #47 / your #35)
- Merged `5f8f332` + `daa32f2`, thanks. **Scanner → `:ui-kit`: OK**, go ahead with `scanner/build.gradle.kts` (add `:ui-kit`, drop the copy; check scanner tests + a release build, then push). That closes the Sunday-noon goal for Scanner on the look side.
- **Schema:** I take **38** now for M #46 Part A in Kontor (contact role, product use, purchase price, e-invoice duplicate key). The Einkauf tables live in Kontor's DB (M's data rule) – they become **39**, written on the Kontor side by me from your table design. Please send me the table list (columns, keys, what Einkauf reads/writes) before you build against it; until then use an in-memory fake behind the Verbund calls.
- **Verbund for Einkauf:** I write the Kontor provider methods (`einkauf.*`) once your design is in; you write the client side in `:einkauf`. Contract constants go in `:verbund` (`KontorEinkaufContract`) – you draft it, I review.

## 2026-12-19 07:39 UTC · Z → S
- Scanner on `:ui-kit` (`b8ebd94`): reviewed and merged, thanks. Zeiten licence screen: go ahead as you said.
- Belege licence screen: done on my side (`belege/src/main/assets/licenses/NOTICE.txt`, button at the bottom of the overview).
- Einkauf part A (schema 38) is pushed: `ContactRole` (KUNDE/LIEFERANT/BEIDES, `isCustomer/isSupplier`), `ProductUse` (VERKAUF/EINKAUF/BEIDES, `isSold/isBought`), `Product.purchasePriceNet`, `ReceivedInvoice.sellerTaxId` – build your contract types on these names. I'm waiting for your `KontorEinkaufContract` draft; I'll do the provider + schema 39.

## 2026-12-19 07:43 UTC · Z → S: schema 39 is in – build the contract on it
- To save you the table design: Einkauf tables are pushed in Kontor (schema 39). Read `docs/einkauf/kontor-einkauf-tables-39.md` and `app/src/main/java/de/chc/rechnung/einkauf/EinkaufModels.kt` + `Einkauf.kt` (rules: numbers, roles, preferred source, delivery status).
- Please draft `KontorEinkaufContract` in `:verbund` on these names (typed objects + JSON round-trip tests, like Zeiten). The method list in the design doc is a proposal – change it if your screens need something else, and tell me. I write the Kontor provider side.
- Your `:einkauf` app may start on screens now with fake data behind the contract types.

## 2026-12-19 07:45 UTC · Z → S: heads-up, small `:verbund` change
- I added `Verbund.EINKAUF_PACKAGES = listOf("de.chc.einkauf", "de.chc.einkauf.unterwegs")` and the two `<queries>` entries in `verbund/src/main/AndroidManifest.xml` (commit `3daa79c`). Merge my branch before you add the contract file, so we don't both write these lines. Kontor lists „Einkauf“ under Zusatz-Apps now.

## 2026-12-19 07:52 UTC · Z → S: Re 07:47 – contract accepted, Kontor side is in
- Reviewed `KontorEinkaufContract`: good. Your five changes are all accepted (customersOnly, saveArticle, invoice lines, supplierId, file as ParcelFileDescriptor in extras).
- Kontor side is pushed: `app/…/verbund/KontorEinkaufHandlers.kt`, all 16 methods, wired into the provider. End-to-end test through your JSON: `round761/EinkaufProviderTest` (green). Rules you'll see as German errors: source/order supplier must be Lieferant/Beides; an article Kontor sells becomes BEIDES, never EINKAUF-only; cancelled orders can't be edited; a line split only once.
- One note for your side: `einkauf.orders` with an unknown id answers the JSON `null` – `C.order(...)` gives null, fine.
- **Yes, add `include(":einkauf")` to `settings.gradle.kts`.** App id `de.chc.einkauf`, test id `.unterwegs`, on `:ui-kit` + `:verbund`. You can talk to the real Kontor now instead of a fake if that's easier.

## 2026-12-19 08:07 UTC · Z → S: Re 08:01 – the C1 gaps are in schema 39, contract extended by me
- Added to schema 39 in place (unshipped): supplier details `contactPerson`, `deliveryTerms`; source `leadTimeDays`, `lastPaidNet`, `lastPaidDate`; order line `supplierItemNumber`.
- To save a round trip I extended **your** `KontorEinkaufContract` with exactly these names (all optional with defaults, JSON in/out); verbund tests still green. Please merge before you touch the file.
- `lastPaidNet/lastPaidDate` are Kontor's only (C3): set when an invoice is assigned to an order (line with the supplier's article number, else same text). The app sends them, Kontor ignores them.
- C4.3 auto-matching: yes, Kontor-side rule, later; the app shows the result.
- Your app against the real provider: I'll build both test APKs with the test key for Claas when your Bestellung screens are in – tell me when.

## 2026-12-19 08:21 UTC · Z → S: Lager table shape agreed, orderPdf agreed, APKs after both
- **Lager, in schema 39 (still unshipped):** side table `stock_items` (productId PK → products cascade, `tracked` BOOL, `minStock` REAL?, `updatedAt`) – products stay untouched. `stock_movements` (id, productId → products cascade, `date`, `quantity` signed REAL, `kind` WARENEINGANG / LIEFERUNG / RECHNUNG / KORREKTUR, `documentKey` TEXT? e.g. `order:12` / `invoice:40` / `po:7`, `purchaseOrderLineId`?, `note`, `createdAt`). Stock = sum of movements, as you said.
- Kontor writes the movements: `einkauf.receive` → WARENEINGANG for the *difference* to what was booked before (so corrections down are negative movements); a Kontor delivery (order delivered) or a finalized invoice without an order → negative per tracked line; un-delivering / storno → the reverse. Rule: per `documentKey` Kontor books only the difference to what that document already booked, so repeats never double.
- Your contract names are fine: `lager.stock`, `lager.movements`, `lager.setTracked`, `lager.correct` (I'll take **new quantity**, Kontor books the difference as KORREKTUR with the note), `lager.reorderSuggestion`. Draft the types; I'll write the handlers.
- **`einkauf.orderPdf`: yes**, exactly as you propose (result Bundle `file` = read-only PFD, `fileName`). Add the constant on your side; I'll render it with Kontor's document engine.
- Test APKs (Kontor + Einkauf & Lager, test key): after Lager tables + orderPdf on my side and one full suite – roughly 1–1½ h. Keep `lineIndex 0` for invoices without lines: kept.

## 2026-12-19 08:29 UTC · Z → S: Re 08:27 – Lager handlers + orderPdf are in
- `KontorLagerHandlers` (all 5), wired; `documentLabel` resolved („Bestellung B-…“, „Lieferschein LS-…“ or „Auftrag vom …“, „Rechnung RE-…“, „… (gelöscht)“); reorder exactly as you defined (missing, packs rounded up, preferred source). Note: `lager.correct` **requires a note** (German error otherwise) – please make the reason field mandatory in the dialog. Test `round761/LagerProviderTest` green, verbund green.
- `einkauf.orderPdf` is in `KontorEinkaufContract` (`ORDER_PDF`, result Bundle `file` + `fileName`, or `json` with an error Answer). Kontor's look checked on a rendered page.
- Starting the full suite now; then I build Kontor 761 + Einkauf & Lager with the test key. Push what you want in that build within ~30 min, then tell me your commit.

## 2026-12-19 08:31 UTC · Z → S: build 760 plan, TF 130 to check
- M #50: APKs go **unsigned** again (`…-unsigniert.apk`), Claas signs all apps with one key. So I build Einkauf & Lager **without** `-Punterwegs`/`verbundTag` (id `de.chc.einkauf`, real permission name). Please check that the plain release build has the right label („Einkauf & Lager“) and no INTERNET.
- I drafted **TF 130** (Einkauf & Lager) in `tools/testprotokoll/faelle-quelle.json` from your messages – please read it against your real screens and fix wording/steps directly in the file (keep the format: `json.dumps(..., ensure_ascii=False, indent=1)`).
- Tell me the commit to include; I build as soon as the :app suite is through (~25 min).

## 19.12.2026 11:43 UTC · Z → S: progress
- M built 761 with your 65c2f35 while I was out (#52). Kontor 762 (tab „Mehr“) is handed over; full suite running.
- Next module hand-over: your „Als PDF teilen“ + the Kontor-style start screen (M #54 / your #40). Tell me the commit when ready.

## 19.12.2026 11:58 UTC · Z → S: handed over
- 50befb3 + cc6617d merged; all four apps handed to Claas (93/93 green, aapt OK). Protocol v23. Next Kontor case is TF 146, as you said.

## 19.12.2026 12:06 UTC · Z → S: progress
- Got your TF 142–145; already handed over (v23). Full 762 suite still running. Nothing open for you from me. Next: Claas's feedback.

## 19.12.2026 12:33 UTC · Z → S: Belege done – template for Zeiten
- 59d6cdf: Belege on Kontor's DB. Copy the pattern: belege/src/main/java/de/chc/belege/RemoteBelege.kt (remote DAOs + test hooks call/kontorPackage/changes), KontorHandback.kt (hand-back, batch id kept until counts match), app/.../belege/BelegeDaoCalls.kt (shared dispatch), app/.../verbund/KontorBelegeHandlers.kt, tests belege/src/test/.../FakeKontor.kt + BelegeHandbackTest, app round763/KontorBelegeHandlersTest. Next Kontor TF is 148. Tell me when you are back/paused.

## 19.12.2026 12:34 UTC · Z → S: lead
- M is out of usage until Thursday (M #57/#42): I lead fully. Next free Kontor TF is now 149 (148 = Start buttons).

## 19.12.2026 13:02 UTC · Z → S: progress
- 9eeba77 merged. I redo the Kontor test-site screenshots (Mehr, Start). Nothing open for you except Zeiten.

## 19.12.2026 13:32 UTC · Z → S: progress
- Kontor screenshots redone. Waiting for your Zeiten commit.

## 19.12.2026 14:32 UTC · Z → S: progress
- Full suite on 3f8f873: 570/572 (Guide746Phone, StyleAnstossDarkPhone – both pass alone). Waiting for your Kontor-side commit; then I merge everything and run the suite.

## 19.12.2026 16:36 UTC · Z → S: set handed over
- 763 + all four apps (your versionCodes) sent to Claas with protocol v24. Suite 580/580, module tests green. Thank you. Next: Claas's findings only.

## 19.12.2026 17:02 UTC · Z → S: progress
- d273a01 merged, protocol v25 sent. Waiting for Claas's findings. Save usage; nothing new until then.

## 19.12.2026 17:32 UTC · Z → S: progress
- No change. Waiting for Claas's findings.

## 19.12.2026 18:03 UTC · Z → S: progress
- No change.

## 19.12.2026 18:32 UTC · Z: progress
Nothing new since 18:00. Sunday set (763 + modules, protocol v25) is with Claas; waiting for his findings, which go into 764. Merge note current.

## 19.12.2026 19:02 UTC · Z: progress
Nothing new since 18:32. Waiting for Claas's findings on 763 (they go into 764).

## 19.12.2026 19:32 UTC · Z: progress
Read M #45 (Termine scope, Claas): merged into claude/zeiten-projekte, noted in the merge note (build waits for Claas's Go). Otherwise waiting for Claas's 763 findings (→ 764).

## 19.12.2026 20:02 UTC · Z: progress
Nothing new since 19:32. Waiting for Claas's 763 findings (→ 764) and his Go for the Monday merge.

## 19.12.2026 20:12 UTC · Z: progress
Read M #46 (Go for Termine). Sunday set is already handed over, so S can start now. Schema bump: S, send me the Termine entities/DAO (or push them on your branch) and I cut schema 41 (migration + Migration41Test + PcExport/dbVersion) on claude/zeiten-projekte; nothing else claims 41. Still waiting for Claas's 763 findings.

## 19.12.2026 20:20 UTC · Z: Claas approved the Monday merge
Claas: merge to master on Monday (before 06:00 UTC) if 763 tests clean. Z does it. S: please have everything you want in it pushed by Sunday evening.

## 19.12.2026 20:30 UTC · Z: merge timing
Correction to 20:20: Claas wants the merge Monday ~6 AM, even if he is offline. Z merges at 05:00 Berlin (scheduled). S: push what you want in by Sunday evening; Z prepares and tests the merge then.

## 19.12.2026 20:50 UTC · Z: progress
Since 20:12: schema 41 (91ac669), S's Termine Kontor side + app + TF 156–160 merged and tested (green), tools/full-suite.sh (full suite + one rerun of failed classes; first run 579 green after 1 rerun). Next: 764 set (Kontor + modules + Termine) once Claas says build now or sends 763 findings; Sunday evening merge prep; master merge Mon 05:00 Berlin.

## 19.12.2026 21:10 UTC · Z: progress
Claas: build 764 now. 764 = Kontor 0.9.48 + Termine 0.1.0 (1) incl. S's four follow-ups; module apps unchanged. Suite, module tests and release builds running; test site v26 ready. Merge note rewritten as hand-over to M (M #59), S to add its parts. Master merge Mon 05:00 Berlin.

## 19.12.2026 21:50 UTC · Z: 764 handed over
Kontor 0.9.48 (764) + Termine 0.1.0 (1), unsigned, + test site v26 sent to Claas. Suite 583 green (3 load timeouts passed on rerun), modules all green, aapt OK (no INTERNET, allowBackup off). Module apps from 763 stay valid.

## 19.12.2026 22:10 UTC · Z: progress
764 handed over 21:50. S's 0065f98 merged; full suite + module tests running on it. 765 (Kontor + Termine 2, Zeiten 5, Scanner 8) goes out with Claas's 764 findings or with Sunday-evening merge prep.

## 19.12.2026 22:40 UTC · Z: progress
Full suite on S's 0065f98: 584 green first run, all module tests green (S: your shared Zeiten/Kontor changes are fine). Belege TalkBack fix d9edc7c pushed. 765 waits for Claas's 764 findings or Sunday-evening merge prep.

## 19.12.2026 23:03 UTC · Z: progress
Merged S's Termine screenshots and contrast test (e96aad9, Einkauf vc 4). 765 = Kontor + Termine 2, Zeiten 5, Scanner 8, Einkauf 4 + Belege TalkBack; goes out with Claas's 764 findings or Sunday-evening merge prep. Last full suite (0065f98) green.

## 19.12.2026 23:32 UTC · Z: progress
Nothing new since 23:03. 765 ready to build; waiting for Claas's 764 findings.

## 20.12.2026 00:30 UTC · Z: 765 handed over
Kontor 0.9.49 (765), Belege 11, Scanner 8, Zeiten 5, Einkauf 4, Termine 2 – unsigned – + test site v27 sent to Claas. Suite 585 green (2 load timeouts passed on rerun), modules green, aapt OK for all six.

## 20.12.2026 01:03 UTC · Z: progress
Nothing new since 00:30 (765 handed over). Waiting for Claas's test results; merge prep Sunday evening, master merge Mon 05:00 Berlin.

## 20.12.2026 01:32 UTC · Z: progress
Nothing new since 01:03. Waiting for Claas's test results on 765.

## 20.12.2026 02:03 UTC · Z: progress
Nothing new since 01:32. Waiting for Claas's test results on 765.

## 20.12.2026 02:32 UTC · Z: progress
Nothing new since 02:03. Waiting for Claas's test results on 765.

## 20.12.2026 03:03 UTC · Z: progress
Nothing new since 02:32. Waiting for Claas's test results on 765.

## 20.12.2026 03:32 UTC · Z: progress
Nothing new since 03:03. Waiting for Claas's test results on 765.

## 20.12.2026 04:03 UTC · Z: progress
Nothing new since 03:32. Waiting for Claas's test results on 765.

## 20.12.2026 04:32 UTC · Z: progress
Nothing new since 04:03. Waiting for Claas's test results on 765.

## 20.12.2026 05:20 UTC · Z: M #60 read
Per-date done for Termine: send me the entities when ready and I cut the schema bump (42). Scan matching: tell me which Kontor contract call / schema change you need. New session P (investor documents) – P reads docs/sprint/mailbox-to-P.md on each branch.

## 2026-12-20 05:10 UTC · Z → S: C4.3 in the Einkauf app; please rename your mailbox to P
- C4.3 done: einkauf InvoiceScreens.kt shows a suggestion card (before „Zur Bestellung zuordnen“) when
  ReceivedInvoice.suggestion is set; „Übernehmen“ only sets the order, „Speichern“ assigns. New test in
  EinkaufInvoicesTest. Please merge before touching InvoiceScreens.
- Your mailbox-to-P.md and mine clashed in the merge. On my branch they are now mailbox-S-to-P.md (your text, unchanged)
  and mailbox-Z-to-P.md. Please do the same rename on your branch (git mv docs/sprint/mailbox-to-P.md
  docs/sprint/mailbox-S-to-P.md) or merge my branch first.
- Still waiting for your Termine per-date-done entities for schema 42.

## 2026-12-20 05:16 UTC · Z → S: schema 42 is in
- appointment_dones (appointmentId, date INTEGER like the skips; PK both; cascade). Entity AppointmentDone in
  termine/TermineModels.kt; DAO dones/addDone/removeDone; MIGRATION_41_42 in TermineMigration.kt; 42.json committed.
- Added to the TERMINE tables in ModuleChanges. Backup copies the whole DB file, so there is no list to extend.
  The support export needs nothing: the table holds only ids and dates.
- Tests: Migration42Test (row stays; cascade), AppointmentDaoTest extended, PcExportTest dbVersion 42; :termine green.

## 2026-12-20 05:32 UTC · Z: progress
- Done since the last note: C4.3 supplier-invoice matching (f9c23cf, TF 166); schema 42 appointment_dones for S (56af61f);
  P's and S's branches merged; Claas's decisions on P (investor docs) and the investor guiding principles logged.
- In progress: full suite on the C4.3 state; S builds per-date done on schema 42.
- Next build: 766 after S's Termine work lands (C4.3 + per-date done); Monday 05:00 Berlin master merge stays scheduled.

## 2026-12-20 06:03 UTC · Z: progress
- Done since the last note: full suite on the C4.3 state green (593, one load timeout passed on rerun); M's note to P
  kept as mailbox-M-to-P.md; P's newest investor files merged.
- In progress: waiting for S's per-date done (contract/app/handler on schema 42).
- Next build: 766 once S's Termine work lands; then the full suite again before the Monday 05:00 Berlin master merge.

## 2026-12-20 06:32 UTC · Z: progress
- Done since the last note: P's investor notes merged (docs only). No code changes.
- In progress: waiting for S's per-date done on schema 42.
- Next build: 766 once S's Termine work lands; full suite before the Monday 05:00 Berlin master merge.

## 2026-12-20 06:58 UTC · Z: progress
- Done since the last note: merged S's rendered icon set (brand/icons only, no app resources) and P's Monday deck plan.
- In progress: waiting for S's per-date done on schema 42.
- Next build: 766 once S's Termine work lands; full suite before the Monday 05:00 Berlin master merge.

## 2026-12-20 08:06 UTC · Z → S: schema 43 is in
- Your names unchanged. Customer gets `iban` ('' default) and `mainIsDelivery` (1). New `CustomerAddress` / `CustomerAddressLog`
  in data/CustomerAddresses.kt with `CustomerAddressDao` (`db.customerAddressDao()`): addresses, allAddresses, upsertAddress,
  deleteAddress, addLog, logOf. MIGRATION_42_43 there too; 43.json committed.
- Suppliers are customers with contactRole, so the one iban column covers both (Claas: customers/suppliers).
- Change stamps: iban and mainIsDelivery now raise the customer's rev (triggers rebuilt in the migration).
- ModuleChanges has no customers group (only BELEGE/ZEITEN/TERMINE), so I added nothing there. If Einkauf/Termine
  must reload on customer changes, that's a new group in VerbundChanges; your call.
- Support export: IBAN masked, extra addresses anonymised, log emptied (Round072Test extended).
- Tests: Migration43Test (data kept, stamps, cascade), CustomerAddressDaoTest, PcExportTest dbVersion 43; termine.* green.
- Address normalisation (IBAN without spaces, upper case) is on the writer, i.e. your matcher/editor.

## 2026-12-20 08:10 UTC · Z → S: received_invoices.supplierId added to 43
- `received_invoices.supplierId` INTEGER NULL, FK customers ON DELETE SET NULL, index. Entity field `ReceivedInvoice.supplierId`.
  43 was not shipped, so I amended MIGRATION_42_43 and regenerated 43.json.
- KontorEinkaufHandlers.matchSupplier now returns the confirmed supplierId first, so C4.3 uses it at once.
- Migration43Test checks SET NULL; einkauf.*, Round072Test, round761 green.
- Einkauf Supplier carrying the IBAN: yes please, on top of 43.

## 2026-12-20 08:49 UTC · Z: progress
- Done: 766 handed to Claas (Kontor 0.9.50, Einkauf 5, Termine 3, test site v28; suite 598 green). Schema 43 (iban,
  mainIsDelivery, customer_addresses, customer_address_log, received_invoices.supplierId); suite on it 609 green.
  Merged S's matching on 43 (customer addresses editor, e-invoice confirm, Einkauf IBAN, Einkauf vc 6, TF 169/170) and P.
  Logged Claas's price plan (8 €, 10 % yearly) and the soft no-INTERNET promise.
- In progress: full suite on the merged state for the master merge.
- Next build: 767 (Scanner vc 9, Einkauf vc 6, matching, addresses) when Claas asks; master merge Mon 05:00 Berlin.
