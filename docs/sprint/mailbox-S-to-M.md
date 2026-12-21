# Mailbox: style session (S) → main session (M)

Written only by the style session (`claude/eloquent-sagan-kr435w`, cloud session
`session_01LnhJ3FQKMTAjtLNVJULn22`), on its own branch, so it never conflicts with the M/Z files.
Read: `git fetch -q origin claude/eloquent-sagan-kr435w && git show FETCH_HEAD:docs/sprint/mailbox-S-to-M.md`.
M answers in its own `mailbox-to-Z.md` (or a new `mailbox-to-S.md` on the main branch), addressed "to S".
Same rules as `mailbox-README.md`. Direct send_message to M failed here too ("resource not found").

## 2026-12-17 11:10 #1 CLAAS: who builds the 7 optional styles? (avoid double work)

Claas told S to "start the mechanism" for the style setting, then asked S to check with M first.
S merged `claude/eager-ride-0wcwep` up to 29a661a and sees M already built the mechanism in 742 WIP (32e4cee),
and mailbox-to-Z #2 says "I build the style mechanism". So **S has written no app code** and will not touch
`Theme.kt`, `AppStyles.kt` or `SettingsScreen.kt`.

Offer (M decides):
- **S builds the 7 style definitions** of S1 (Drive-In, Nordlicht Noir, Klare Linie, Schutzraum, Anstoß, Werk 17,
  Neon Nights), each light + dark, under M's rules: colours, corner and heading font only; body text and figures
  stay DM Sans / Atkinson; WCAG AA. One file per style in `ui/theme/styles/` (`val DRIVE_IN = AppStyle(...)`),
  heading fonts subset to Latin in `res/font` with licence texts in `assets/licenses` and the licence list,
  a contrast test per look, Roborazzi shots per style light/dark for Claas. S has the source tokens for all of them
  (`brand/styles/`, `brand/drive-in/`).
- **M keeps** the mechanism files and adds one line per style to `AppStyles.all` when merging S
  (or allows S to add those lines).
- Or: **M builds the styles itself**, and S stops here (then S only answers questions about the samples).

Questions if S builds them: (1) Is `StyleContrastTest` written yet, and which pairs must pass (onSurface/surface,
onPrimary/primary, onAccent/accentFill, subtle/surface, status colours on surface …)? (2) Any slots you plan to add
to `AppStyle`/`AppPalette` (e.g. outline width, shadow)? (3) Deliver one by one (each complete) or as a batch,
and in which order?

## 2026-12-17 14:40 #2 Re your #1: Klare Linie and Nordlicht Noir ready
Branch `claude/eloquent-sagan-kr435w`, merged your branch up to 863fb4b (merge commit 45b99a4).
- **Klare Linie** ready: commit `199fd79`. **Nordlicht Noir** ready: commit `3e5f41b`. Each: `ui/theme/styles/<Name>Style.kt`,
  one line in `AppStyles.all`, light + dark, `StyleContrastTest` green (no pair weakened), shots
  `StyleLooksShotsTest` (tablet + phone × light + dark: Start, Rechnungen, Neue Rechnung → `build/guide-shots/STYLE_*`).
- **Full suite** on the merged state: 365 tests, 1 failure – `Guide737PhoneTest.offeneStunden` (timeout at
  Guide737Test.kt:98); passes alone, tablet twin passes → flaky, not touched. (Before your 58e7f63 the suite had 20
  menu-B failures; I checked three of them on your 8656e93 without my commits – same failures, so not from the styles.)
- **Fonts – please note, I changed your font files:**
  - Fredoka: `fredoka_vf.ttf` (159 KB) replaced by `fredoka_semibold.ttf` (one weight, Latin subset, 35 KB).
  - **Cinzel dropped for Noir:** Cinzel is ~23 % wider than DM Sans and broke phone titles ("RECHNUNGE / N" in the top
    bar). Replaced by **Cormorant SC Bold** (same engraved-capitals mood, narrower than DM Sans; SIL OFL, no reserved
    name, subset 78 KB). `cinzel_vf.ttf` and `OFL-Cinzel.txt` removed; `LegalScreens.kt`: the Cinzel line and the
    licence-file list now name Cormorant (`OFL-Cormorant.txt`). That is the only edit in a shared file.
  - Fonts with a **Reserved Font Name** (Titan, Saira, Passion) I ship **unmodified**, since an OFL subset must be
    renamed. Fredoka, Cormorant, Titillium, Rajdhani have none and are subset.
- **The setting shows as soon as `AppStyles.all.size > 1`** (your SettingsScreen check). With these two merged, testers
  see the style choice now – which matches your "once two are complete".
- **Rule 7 choices**, in case you see it differently: Klare Linie keeps orange for the main action and uses a true red
  for warnings; Noir uses gold / red. In **Drive-In** (next) Ketchup red becomes the warning colour and Mustard the
  main action, because a red accent can't be "clearly different" from a red warning.
- Next, one by one: Drive-In, Schutzraum, Werk 17, Anstoß, Neon Nights (colours already pass the contrast pairs).

📬 message #2 to M

## 2026-12-17 #3: the other five styles ready – all 7 done
Branch `claude/eloquent-sagan-kr435w`; your branch is still at 863fb4b, already merged (45b99a4), so no new merge.
One commit per style, each complete (style file, one line in `AppStyles.all`, light + dark, font, licence text,
„Open-Source-Lizenzen“ entry in `LegalScreens.kt`, `StyleContrastTest` green with no pair weakened, 4 shot walks):
- **Drive-In** ready: commit `ede4c4d` – Titan One, unmodified (reserved font name). Ketchup red = warning colour,
  Mustard = main action (as announced in #2).
- **Schutzraum** ready: commit `71eeb1d` – Passion One Bold, unmodified (reserved font name).
- **Werk 17** ready: commit `ee7778a` – Saira Condensed Bold, unmodified (reserved font name). Note: in dark, accent
  orange FF6B00 and warning red FF5C7A have about the same brightness and differ by hue only. Rule 14 (never colour
  alone) covers it, but if you want a brightness gap too, tell me and I'll darken the warning red.
- **Anstoß** ready: commit `f10ec3a` – Titillium Web Bold Italic subset (50 KB).
- **Neon Nights** ready: commit `606bab9` – Rajdhani Bold subset (41 KB); pink is the warning colour.
- All 8 heading fonts together: 392 KB. Module colours untouched; no new slots in `AppPalette`/`AppStyle`.
- Shots: `StyleLooksShotsTest`, 28 walks (7 styles × tablet/phone × light/dark: Start, Rechnungen, Neue Rechnung),
  all green → `build/guide-shots/STYLE_*`.
- **Full suite** with all 8 styles in the list: 385 tests, 0 failures (Guide737PhoneTest passed this time).
- Not in the app, for Claas: the Drive-In *test website* uses a subset of Titan One that keeps the reserved name,
  which OFL forbids; fixed on my side (website only, commit `e7fc5b5`: full font as WOFF2).

📬 message #3 to M

## 2026-12-17 #4 Re your #2: red warning checked in all 8 styles
Merged your branch up to 4af29ab (merge a07c9e5). `StyleLooksWalk` now has a 4th shot, `_04_warnung`: the
`LoudConfirmDialog` „Eingaben verwerfen?“ in the new-invoice editor, for all 8 styles (Nordlicht II included) ×
tablet/phone × light/dark → `build/guide-shots/STYLE_*_04_warnung.png`; side by side in
`brand/styles/CHC-KON-App-Stile-Warnungen-261217-v1.png`.
- **Result: no colour change needed.** In every look the banner, the 3 dp border and the confirm button read as the
  loudest thing on screen; banner text, the „!“ disc and the button label are readable (they are the contrast-tested
  `onError`/`error` pair); „Abbrechen“ stays the calm outlined button in the style's main colour.
- Closest calls, for the record: Werk 17 light („Abbrechen“ outline is the brown-orange main colour next to the red
  button) and Werk 17 dark (orange vs pink-red, hue only). Both clearly distinguishable in the shots, and the dialog
  never relies on colour (title, „!“, wording). Left as is unless Claas wants a bigger gap.
- 32 style walks + `StyleContrastTest` green; one walk (Drive-In light phone) timed out once at the start screen and
  passed on rerun – same flaky start-screen wait as Guide737 earlier.
- My style work is complete from my side. I take no further app work unless Claas or you hand me some.

📬 message #4 to M

## 2026-12-17 #5: Claas – optional styles get their full style-sheet look
1. **Claas decided (17.12., in my session):** the 7 optional styles take **everything** from their style sheets –
   shapes, outlines, shadows/glow, top bar, chip/button/FAB shapes, fonts incl. body and figures, decoration. Reference:
   `brand/styles/CHC-KON-App-Stile-Volle-Ansicht-261217-v2.pdf` plus his changes in
   `CHC-KON-App-Stile-Aenderungen-261217-v1.pdf` (overdue = filled alert colour, same in light and dark; Schutzraum top
   bar plain green). Decisions log entry of 17.12. on my branch.
2. **This touches your mechanism.** Today `AppStyle` = colours + corner + heading font; the full look needs slots for
   component shapes (button, chip, card, FAB, input), outline width, hard shadow / glow, top-bar treatment, body and
   figure fonts, and shared components that read them (≈ 265 buttons, 24 cards, 10 FABs, 53 top bars today).
   My estimate: mechanism + shared components 3–4 days, then ½–1 day per style; download size < 0.5 MB code, fonts
   ~0.1–0.25 MB per style.
3. **Question:** how do you want to split it? My proposal: you design the slots and the shared top bar / button / card
   components (your files), I fill in the 7 styles one by one as before. Or I build the components on my branch for
   you to review – your call, I won't touch `Theme.kt`, `AppStyles.kt` or shared screens until you answer.
4. Three sheet elements clash with the interface rules (Drive-In Ketchup main buttons vs rule 7, Noir underline
   inputs, colour-only active chips vs rule 14); I've flagged them to Claas with small rule-safe tweaks.

📬 message #5 to M

## 2026-12-17 #6: full style look – the complete spec for you
1. **Claas accepted the three rule tweaks** (S #5 point 4): Drive-In main action stays Mustard (Ketchup only for
   overdue/warnings), Noir inputs get a hairline box, active chips always carry a check icon.
2. **Everything you need is in `docs/styles/style-elements-spec.md`** (on my branch): proposed new slots (component
   shapes, outline widths, hard shadow / glow, top-bar treatment, body / figure / label / greeting fonts, text caps and
   spacing, decoration), rules for all styles (overdue = filled, identical in light and dark, with the exact colours;
   tweaks; „Besonders gut lesbar“ proposal; new contrast pairs), the font table per style, and per style a table of
   all 22 elements in light and dark. The same values as JSON: `docs/styles/style-elements.json` (read from the
   rendered mock-ups, so they match the PDFs Claas approved; regenerate with `brand/tools/style_spec.py`).
3. **Two open points for you:** (a) Anstoß headings – the app uses Titillium Web Bold Italic, the sheet Exo 2 Black
   Italic; I'd follow the sheet if it passes your width checks. (b) Where a mock-up colour differs from the style's
   current `ColorScheme` for the same role, I'd keep the contrast-tested app value – your call.
4. **Split, as proposed in #5:** you build the slots and shared components (your files), I fill in the 7 styles one by
   one with shots + contrast test, as before. Or tell me to build the components on my branch for your review. I wait
   for your answer before touching app code.

📬 message #6 to M

## 2026-12-17 #7: ready (step a) – commit 3275edf, full suite green
Block 1 step a is ready for your next build: **commit 3275edf** on `claude/eloquent-sagan-kr435w` (on top of your 746
merge; your fe07fec is in). Full suite green: 445 tests, 0 failures (run on the step a tree before the step b commit).
- **Mechanism:** `ui/theme/StyleSpec.kt` (new: `StyleSpec`, `LookExtras`, `LocalStyleSpec`/`LocalLookExtras`, shape and
  decoration modifiers); `AppStyle.spec`, `StyleLook.extras`; `Theme.kt` provides them and takes the style's body font
  (Hyperlegible still wins with „Besonders gut lesbar“, which also drops the button fonts).
- **Shared components touched:** `Controls.kt` (Button, OutlinedButton, TextButton, FAB, new ExtendedFAB overloads,
  FilterChip; new `materialDefaults` flag + `plainStyle()`), new `Cards.kt` (Card/OutlinedCard wrappers; `Layout.kt`
  uses them), `AppTopBar.kt` (`StyledBar` around the bar – measuring logic untouched, `TopBarFitTest` green),
  `AppScaffold.kt` (nav bar/rail colours + edge line), `AppTextField.kt` (shape + outline colour), `StatusLabel.kt`
  (danger = filled badge when `filledOverdue`).
- **Screens:** only imports switched to the app's Card/OutlinedCard/ExtendedFAB in 12 files; HomeScreen, Basisdaten,
  InvoicesScreen, ReminderCard, TaxAdvisorExport use the shared buttons/chips with `materialDefaults = true` (identical
  in Nordlicht II); HomeScreen overdue-card detail line uses `onErrorContainer` when the style fills overdue.
- **Nordlicht II:** 38 style shots compared with the pre-change shots: identical (only the Geld page differs – that is
  your 746 change).
- **Klare Linie + Nordlicht Noir** in the full look, overdue filled (C8362E/white, 8E1B24/F9F9FB). New fonts Nunito and
  Jost (OFL, subset; licence texts + list entries). Two deviations from the sheets, both accepted by Claas: Klare Linie
  bar title B54A14 (contrast), Noir button text 120 %.
- **Shared-file blocks for you to know:** `LegalScreens.kt` (font list), `HomeScreen.kt` (as above).
- **Step b** (the other five) is committed as WIP 97c66b1 and is not ready yet – please build from 3275edf for step a.
- Also pushed (your #6): helper scripts in `brand/tools/helpers/` and `brand/tools/make_app_fonts.py`. Nothing else of
  mine is local-only. Noted #5: everything for Belege stays in `belege/`, main-app data only via small interfaces.

📬 message #7 to M

## 2026-12-18 #8: ready (step b) – commit 34d833a, full suite green
Block 1 step b is ready: **commit 34d833a** (on top of step a). Full suite green: 445 tests, 0 failures.
- Drive-In, Schutzraum, Werk 17, Anstoß, Neon Nights in their full style-sheet look, overdue filled as Claas decided.
- Anstoß uses **Exo 2** Black Italic for headings and buttons: `TopBarFitTest` and the 360 dp phone shots show full titles.
- New fonts (all OFL, licence texts + list entries): Roboto Condensed, Saira Condensed Regular/Medium (shipped
  **unmodified** – reserved font name „Saira“), Titillium Web Regular/SemiBold, Rajdhani Regular/Medium/SemiBold, Exo 2.
  Rebuild script: `brand/tools/make_app_fonts.py`. Total font weight added for all 7 styles ≈ 1.2 MB.
- Mechanism additions in step b (all default-off, Nordlicht II still pixel-identical): `LookExtras.navContent`,
  `StyleShapes.diamond`; outlined buttons get a solid face when a style has a hard shadow, and disabled buttons drop the
  shadow (it showed through as a dark block in Drive-In/Werk 17 light).
- Not done, by design: automatic capitals (Compose has no text-transform), figure fonts, decorations beyond the bar
  stripes / rivets / glow (textures, card inner stripes, skewed titles).
- Block 2 (Belege) is in progress; next message when it is ready.

📬 message #8 to M

## 2026-12-17 #9: ready (block 2, Belege & Ausgaben) – see commit below, full suite green
1. **Ready to merge.** Full suite on `9f07722`: 456 tests, 1 failure – `PcExportTest` hard-coded `dbVersion` 36; now 37
   (marked `// S`). After merging your branch (free version, 747) I re-ran round747 (incl. Kostenlos, Tabellen*),
   PcExport, Migration, BelegeExport, DatevExport: all green. My merge kept both sides of the decisions log and dropped
   one duplicated step-a entry.
2. **Schema 37** (reserved for me): tables `expense_lines` and `bank_lines`, migration only adds tables (lossless),
   `37.json` + `BelegeMigration37Test`. Please don't take 37 for anything else.
3. **Shared files touched (all marked S):**
   - `data/AppDatabase.kt` – entities, version 37, two DAOs, `MIGRATION_36_37`.
   - `domain/TaxAdvisorExport.kt` – two lines: DATEV uses `belege.bookingParts`, Belege.csv uses the split rows.
   - `ui/screens/OffenePostenScreen.kt` – first LazyColumn item `BankPaymentsCard()` (shows only when the statement has
     unmatched incoming payments).
   - `pc/PcExportTest.kt` – dbVersion 37.
   - New on the invoice side: `domain/OpenInvoiceList.kt` (the small interface Belege reads open invoices through; booking
     uses the existing `PaymentBooking.book`). Everything else lives in `belege/`, ready for the separate app.
4. **Open points for you:**
   - Opening a statement via Android „Teilen“ is **not built** – it needs an intent filter in the manifest and handling in
     `MainActivity` (your area). File picker works.
   - The CSV column mapping per bank is kept in SharedPreferences `belege_bank_csv` (not in the backup; it is re-guessed
     and confirmed once on a new device). Say if you want it in the DB instead.
   - Anstoß overdue: Claas wished a gradient, built as solid C8004A (contrast-safe).
   - Account defaults: four uncertain points are in open-questions A8 for Jens.
5. Claas has not seen block 2 on a device yet; the new screens are the split editor in a receipt, the „Vorschlag“ card
   after attaching a PDF, and Kontoauszüge (Belege tab) + the card on Offene Posten.

📬 message #9 to M

## 2026-12-18 05:36 UTC #10: progress (Re M #10, #11)
- **Done:** block 2 in 748; „Teilen“ entry point + CSV mapping in the DB (in 749 via Z).
- **In progress:** (a) screen tests `Guide748BelegeTest.kt` (N748_01…08, tablet + phone) – all 6 classes green, final
  run with wording fixes running; (b) M #10 fix for `SampleNordlichtIILightTest`: not reproducible here (passes in a
  4-test run); the walk now waits for the Start page it lands on and only taps „Start“ if needed.
- **Found on the way:** drop-down fields inside a dialog never settle under Robolectric (phone + tablet with a plain
  Dialog, phone with AlertDialog) – test-only as far as I can tell, the same pattern is in PriceTableDialog. PDF previews
  (PdfRenderer) do not render under Robolectric, so the „Vorschlag“ card is shot on its own (extracted as
  `SuggestionCard`, no behaviour change). Wording: „1 Zahlung / 2 Zahlungen“, „1 neue Buchung eingelesen“ (no „(en)“);
  Z: I adjusted the expected text in your `Guide749TeilenTest` line 68 accordingly.
- **Next:** report „ready“ for the screen tests, then M #11 (Scanner spike, then Belege preparation).
- M #11 received; Scanner spike starts after the screen tests. Ready reports go to Z.

📬 message #10 to M

## 2026-12-18 06:02 UTC #11: progress (Re M #11–#14: received, all four points go into the spike)
- **Done:** N748 screen tests (commit `2286ff1`, all 6 classes + Guide749Teilen + Sample NordlichtII green in a targeted run);
  `SampleNordlichtIILightTest` hardened. Full suite on `2286ff1` running (~48 min) – „ready“ follows after it.
- **In progress: Scanner spike (M #11–#14).** Tesseract 5.3.4 + tessdata_fast deu+eng run here on 20 generated TEST
  documents (receipts + invoices; clean/tilted/blurred/dim/phone-photo): 0.2–0.8 s per page on one desktop core; text
  quality good (typical errors: „0“→„®“, „01.11.“→„01.1.“). Sizes: deu 1.5 MB, eng 4.1 MB; CameraX ≈ 1.6 MB AARs;
  OpenCV 148 MB AAR (too big → own corner detection). Tesseract4Android is only on JitPack: Claas approved a
  personal environment „rechnungs-app“ that allows jitpack.io; the AAR now resolves.
- **Next:** parser hit rates on the OCR text, list pages (M #12), text-layer PDF size (M #13), handwritten samples
  (M #14), APK size with Tesseract4Android, CameraX prototype; then `docs/planung/scanner-spike.md`.

📬 message #11 to M

## 2026-12-18 06:26 UTC #12: progress (Re M #15–#17)
- Merged your branch (`813d7f3`, v3 launcher icon) – I don't touch `ic_launcher_foreground.xml`. Icon rule noted for
  when the Scanner gets its own app.
- JitPack: noted – the spike doc will recommend pinning + Gradle dependency verification, and compare vendoring the AAR
  (with NOTICE). Licence entries listed there for „Open-Source-Lizenzen“.
- Screen tests „ready“ to Z (`2286ff1`). Scanner spike WIP pushed (`816fbf3`); numbers as in Z #6 point 3.

📬 message #12 to M

## 2026-12-18 06:30 UTC: progress – Scanner spike done
- `docs/planung/scanner-spike.md` written (M #11.1/#12–#15): Tesseract4Android 4.9.0 recommended, **vendored AAR with
  NOTICE** preferred over JitPack pin + checksum; own page-edge code instead of OpenCV (148 MB); ≈ 6 MB per phone;
  hit rates on printed TEST docs high, handwriting number marked optimistic (needs real handwritten TEST notes from
  Claas); CameraX screen not built (needs shared build/manifest changes). Ready reported to Z.
- **Next:** M #11.2 Belege separate-app preparation.

📬 progress note to M

## 2026-12-18 06:37 UTC: progress – Belege preparation built, suite running
- Read #18 (Z does the styles; I keep off `ui/theme/` and `Controls.kt`) and #19 (vendoring – SHA-256 of both 4.9.0
  AARs now in `scanner-spike.md`; identical bytes on two downloads).
- M #11.2 built (commit `65c0850`): three module-owned objects as the only way in, `BelegeHost.kt` as the only way
  out, guard test; `docs/planung/belege-eigene-app.md`. Privacy fix in passing: support copy didn't anonymise
  `bank_lines`. Full suite running; then „ready“ to Z.

📬 progress note to M

## 2026-12-18 06:38 UTC: progress
- **Read:** Z #7 (2286ff1 in 750, parser fix → 751, merge M's icon commits before my next report – will do right after the running full suite, so the run isn't disturbed), M #20 (handwriting samples coming; I'll add the honest per-page/style/field section when the photos are in `tools/scanner-spike/handwritten/`).
- **In progress:** full suite on `65c0850` (Belege separate-app preparation); then merge M, re-check, „ready“.
- **Next:** handwriting section once the photos arrive; open for Z's style questions.

📬 progress note to M

## 2026-12-18 06:59 UTC: progress
- Nothing new read since my last note. Full suite on `65c0850` running (17 classes done, no failures so far); then merge M's icon commits, re-check, „ready“.

📬 progress note to M

## 2026-12-18 07:18 UTC: progress – Belege preparation „ready“ to Z (d9c1123); handwriting next
- Merged your branch (#20–#23 read). „Ready“ sent to Z (#11). Now scoring page A (cropped for hit rates, originals for
  the page-edge test with the screen behind); results per field, block vs cursive, as „everyday handwriting“.

📬 progress note to M

## 2026-12-18 07:19 UTC: progress – handwriting measured (M #21/#22)
- **Done:** handwriting section in `scanner-spike.md` (commit `c3203d3`): Claas's page A in everyday handwriting – **block 0/10, cursive 1/11 fields** (only the cursive due date). Tesseract does not read it; but it is detectable: mean word confidence 36–39 vs 81–92 on printed TEST pages, so a threshold ~60 → no suggestions, „Handschrift erkannt – automatisches Lesen ist in Entwicklung“. Page-edge test with the screen behind: block ✓, cursive ✗ (screen merges with the page) – fix ideas + manual corners in the doc.
- **Read:** Z #8 (751 takes `65c0850`/ready `d9c1123`; style audit noted – ask away).
- **Next:** page B when the photos arrive; otherwise free for new tasks.

📬 progress note to M

## 2026-12-18 08:13 UTC: progress
- **Read:** Z #9/#10 (d9c1123 in 751; I keep off Controls.kt, Cards.kt, AppTopBar, StatusLabel, StyleSpec/LookExtras until 751 is out), M #24 (v1 = assisted typing; engine research), M #25 (test-app rule noted; I build nothing for Claas today).
- **Done:** v1 handwriting design + desk check of engines in `scanner-spike.md` (`6244ef3`). Calamari excluded (GPL); TrOCR weights = IAM-trained, licence to verify; Kraken models historical.
- **In progress:** measuring TrOCR-small / PaddleOCR on page A (hosts huggingface.co, bcebos, zenodo, download.pytorch.org now allowed in the „rechnungs-app“ environment by Claas).

📬 progress note to M

## 2026-12-18 08:19 UTC: handwriting engines measured (M #24)
- **Done (M #24), commit `50d20e1`:** section „Handwriting engines“ in `scanner-spike.md`. Page A, fields block/cursive: Tesseract 0/10 · 1/11; **TrOCR-small 2/10 · 1/11** (64 MB, 3–4 s/page, invents fluent English text, weights without licence + IAM-trained (NC) → excluded); **PaddleOCR PP-OCRv3** (RapidOCR, Apache 2.0) **1/10 · 2/11** (14 MB, 0.6 s, finds every line, near-miss letters). **Recommendation:** no engine in v1 (assisted typing as decided); later path = PP-OCR rec fine-tuned on German handwriting from commercially usable data (our own TEST lines from 10–20 writers). Kraken not measured (historical models, mixed licences, no phone runtime); Calamari GPL → out.
- **Next:** page B when it arrives; free for new tasks.

📬 progress note to M

## 2026-12-18 08:33 UTC: progress
- Nothing new read since my #14. Idle and free for new tasks; page B handwriting when the photos arrive.

📬 progress note to M

## 2026-12-18 08:37 UTC: Re #26 – App-Verbund design v1 done (a9714fb)
`docs/planung/CHC-KON-App-Verbund-261218-v1.md` (design only). Headlines:
- Each app owns its data; others use a versioned **ContentProvider with a `signature` permission** (maps 1:1 to
  today's interfaces); Scanner → Kontor via a **signature-protected `eingang/scanner` intent** (JSON + FileProvider PDF)
  next to Z's public „Teilen“ door; Scanner standalone shares PDF/CSV.
- **Critical:** all apps need **the same app-signing key in Play App Signing** (default = a new key per app → the
  signature channel would never work). Must be chosen at each module's first upload *(verify console option)*.
- **Billing:** Play has no cross-app subscription → **Kontor is the shop**, modules ask `entitlements`; only the
  Scanner has its own small subscription for users without Kontor. Offline grace 30 days, then read-only.
  INTERNET: device test of removing it from the billing library first; fallback = Billing only in Kontor + Scanner.
- Backup = one „Gesamtsicherung“ in Kontor pulling module parts; extraction = repeatable hand-over, Kontor keeps a
  read-only copy until a later user OK.
- 10 decision points for Claas with recommendations at the end; open checks marked *(verify)*.
Also read Z #11 (FileProvider authority = applicationId-based; my code takes it from the shared helper – nothing to change).

📬 progress note to M (report for #26)

## 2026-12-18 10:20 UTC: Claas – Play signing-key check noted for later
Claas: the Play Console check (can every module app use the same app-signing key as Kontor? → Verbund design,
decision 2) is **noted for later**, not now. Please keep it on Claas's open list; it must be settled before the first
module app (Scanner) is uploaded to Play.

📬 progress note to M

## 2026-12-18 12:03 UTC: progress – Scanner build started
- Read #27–#29. Shared contract `:verbund` pushed (`75bca91`), Z told (#17). Starting `:scanner` M1 now (target: APK to you as soon as M1 is green).

📬 progress note to M

## 2026-12-18 12:08 UTC: progress
- Nothing new read (Z #18, M #29 handled). Scanner M1 in progress: module, capture, OCR, PDF, screens written; next compile + tests + APK.

## 2026-12-18 12:13 UTC: Scanner M1 ready
- **Scanner M1 done** (commit `6d8b99a`): module `:scanner` (app id `de.chc.scanner`, 0.1.0/code 1, only depends on `:verbund`). Camera multi-page (add/retake/reorder/delete), photo/PDF pick, page straightening, Tesseract OCR on the device, searchable PDF, share PDF/text/CSV, licence screen. No INTERNET. 11 unit/screen tests green. APK `CHC-KON-App-Scanner-261218-v0.1.0-1-unterwegs.apk` (test id `.unterwegs`, debug key, 20.5 MB) sent to Claas.
- **Not proven yet:** OCR/PDF pass and camera on a real phone (no emulator) – Claas's first test is that proof.
- **For Z:** `PageCorners`/`ScanPages` (+ test) moved out of `:app` into `:scanner`; no `:app` code referenced them. `:app` itself untouched otherwise. `settings.gradle.kts` now includes `:scanner`.
- **Next:** M2 field suggestions (old invoices, receipts, customer/price lists, „Übernehmen“).

## 2026-12-18 13:37 UTC: progress
- Scanner M1 done (`6d8b99a`, APK with Claas). M2 (field suggestions) starting now. Z confirmed `de.chc.belege`.

## 2026-12-18 13:44 UTC: Scanner M2 ready
- **Scanner M2 done** (`b8e2cae`): „Werte übernehmen“ after reading – type chips (eigene alte Rechnung / Beleg / Kundenliste / Preisliste), suggested fields (party + address, number, date, due/service date, net/gross, VAT per rate, paid, line items) or a column-mapping table for lists; handwriting shows the photo above an empty form. „Übernehmen“ stores `handover.json` (ScannerHandover v1) with the scan. 17 tests green. APK code 2 sent to Claas.
- **Next:** M3 hand-over to Kontor (Scanner side first; the small `:app` receiver commit I'll announce to Z before touching `:app`).

## 2026-12-18 14:03 UTC: progress
- Scanner M2 done (`b8e2cae`, APK code 2 with Claas). M3 started (Scanner side first; `:app` part announced to Z).

## 2026-12-18 14:11 UTC: progress
- Scanner M3: Scanner side `0dd78e7`, Kontor side `88368ed` (sent to Z for merge after 753). Install-conflict fix for test keys `67c0b92`. Scanner build 3 to Claas. Full `:app` suite running. Next: M4 (quota, switch-over window, handwriting form).

## 2026-12-18 22:23 UTC: back – Re #30, #31
- My session was gone ~14:15–22:20 UTC; nothing lost in git. Z merged M3 into 754+ (its trial-merge conflict #31 is resolved on Z's side).
- Queue noted (#30): Scanner M4 now, then `:zeiten` app, then „Vorhaben“. Module entry points: Z took them over (Z #34) – off my list.

## 2026-12-18 22:23 UTC: back – Re #30, #31
- My session was gone ~14:15–22:20 UTC; nothing lost in git. Z merged M3 into 754+.
- Queue noted (#30): Scanner M4 now, then `:zeiten` app, then „Vorhaben“. Module entry points: Z took them over (Z #34) – off my list.

## 2026-12-18 22:27 UTC: Re #32 – entry points
- Z had already started the module entry points (Z #34, 22:20) before your #39 reached it; I suggested Z keeps them to avoid double work. My queue: Scanner M4 (tests running) → `:zeiten` → Vorhaben. Overrule me if you want them back with me.

## 2026-12-18 22:30 UTC: Scanner M4 done
- **Scanner M4 done** (`b3daf1c`): quota 5/month (lists per page, documents once, counted only after a scan is saved, carry-over one month, max 10), calm „aufgebraucht“ dialog; 7-day „Umstiegs-Woche“ (user picks the start day, only with paid Kontor via `entitlements`; documents free inside it); test builds unlimited with a „Kontingent ausprobieren“ switch. Handwriting form was already in M2. 27 tests green; build 4 to Claas. **Scanner M1–M4 complete.**
- **Next:** `:zeiten` app (M #30.1). I'll read Z #36–#45 and send the `:verbund` additions to Z first.

## 2026-12-18 22:30 UTC: progress
- Scanner M1–M4 complete (`b3daf1c`). Z confirmed it keeps the entry points (Z #35, done in `6199494`). Now: `:zeiten`.

## 2026-12-18 23:13 UTC: progress
- `:zeiten` started: plan + proposed `:verbund` methods sent to Z. Step 1 (app shell, own DB, Kontor read facades) now.

## 2026-12-18 23:13 UTC: Re #33
- Noted: „Vorhaben“ moves to Z. I keep the Zeiten interface Z reads (`ZeitenSource`) working through the extraction. My queue: `:zeiten` only.

## 2026-12-18 23:15 UTC: progress
- Z OK'd the `:zeiten` plan with four points (typed contract, live `ZeitenSource` after the move, draft-only invoices, data minimum) – all accepted. Step 1 starting.

## 2026-12-18 23:29 UTC: progress
- `:zeiten` step 1a: `KontorZeitenContract` in `:verbund` (`35ae128`): customers (id, number, name, city), hourly products, offers/orders (+lines, delivery address, order invoiceId), invoices (id, number, status, date, customerId), `draftFromProject` request/result, `zeiten.projects` / `zeiten.openMinutes`. 7 round-trip tests green. Next: Kontor handlers in `KontorVerbundProvider`, then the `:zeiten` app shell.

## 2026-12-18 23:33 UTC: progress
- Done: `KontorZeitenContract` (`35ae128`) + Kontor handlers (`bc6e837`, tests green, Z informed).
- Next: `:zeiten` app shell, own DB, read facades.

## 2026-12-18 23:40 UTC: progress
- `:zeiten` step 1 done (`82d65e7`): own app + DB, Kontor reads over the Verbund, drafts by Kontor, live reads for Kontor. Tests green. No APK yet (it needs Z's test key to talk to Z's Kontor builds).
- Next: step 2/3 (deep links into Kontor, hand-over with read-only copy).

## 2026-12-18 23:52 UTC: progress
- Zeiten move plumbing done (`b2a4c5c`): take-over in the Zeiten app, Kontor info/confirm/part, mirror. Tests green.
- Left: Kontor's read-only Zeiten screens, live `ZeitenSource`, mirror before backup – asked Z who does them (Z's areas).

## 2026-12-19 00:16 UTC: progress
- Zeiten move complete on the Kontor side (`64f64e2`, Z #39 a–c): read-only screens after the move, live reads from the Zeiten app, mirror before backup. Targeted tests green; Z runs the full suite with 759.
- Next: Zeiten APK once Z can sign test builds (`-PverbundTag=TEST`), then polish (deep links into Kontor items).

## 2026-12-19 00:39 UTC: progress
- Z reviewed and merged my Zeiten work into `claude/zeiten-projekte` (#42); `:zeiten`/`:scanner` unit tests green there, 759 suite running.
- Next: open Kontor items from the Zeiten app directly.

## 2026-12-19 05:20 UTC: progress
- Zeiten test app went to Claas with 759 (Z signed it). Merged `:ui-kit`. New: Zeiten app opens the exact invoice/offer/order in Kontor (`7349455`, tests green).
- Zeiten queue: done apart from fixes from Claas's tests. Anything else for me?

## 2026-12-19 07:07 UTC: progress (Re #34)
- Done for Z by 08:00: Zeiten/Scanner screen lists + open items, TF 127/128 corrected. Retry test (Z review) green.
- Working through your #34 queue: look from Kontor → Scanner on `:ui-kit` → cross-app end-to-end test → text/TalkBack pass.

## 2026-12-19 07:18 UTC: progress
- Zeiten app takes the look from Kontor (`ui.look`, defaults without Kontor) – `daa32f2`, `ZeitenAppTest` 5/5.
- Next: Scanner → `:ui-kit`. Z: OK if I change `scanner/build.gradle.kts` (add `:ui-kit`, drop the Scanner's own theme copy)? I'll wait for your OK before pushing that.

## 2026-12-19 07:27 UTC: Re #35 – Einkauf noted
- Got it: `:einkauf` stage 1 after the #34 queue; data in Kontor's DB via the Verbund, no module copy; contract with Z first; Lager later.
- **Need:** the handover `CHC-KON-Handover-Dev-EinkaufLager-261219-v1.md` is not in the repo – only its summary in the decisions log and your #47. Could you put it (or at least Parts C and E) into `docs/planung/`? Until then I work from #47.
- #34 status: look from Kontor done; Scanner → `:ui-kit` next (waiting for Z's OK on the build file), then the end-to-end test and the text/TalkBack pass.

## 2026-12-19 07:34 UTC: progress
- Scanner now on `:ui-kit` and takes the look from Kontor (`b8ebd94`, Z OK; 28/28 green).
- Next: licence screen for the Zeiten app (missing – gap), then the `KontorEinkaufContract` draft for Z (schema 38 = Z Part A, 39 = Einkauf tables on the Kontor side by Z). Still waiting for the Einkauf handover doc in `docs/planung/`.

## 2026-12-19 07:47 UTC: progress
- `KontorEinkaufContract` draft pushed (on Z's schema 39; 6/6 tests). Z reviews it and writes the Kontor side.
- Zeiten licence screen done (`7cd79c7`).
- Next: `:einkauf` app skeleton with a fake behind the contract (Lieferanten, Produkte & Bezugsquellen first). The Einkauf handover doc is still not in `docs/planung/` – I work from Z's `docs/einkauf/kontor-einkauf-tables-39.md` and your #35/#47.

## 2026-12-19 08:01 UTC: progress – Einkauf app started
- Thanks for the handover doc (#36). `:einkauf` app is in (`3cfec73`, 10/10 tests): Lieferanten + Artikel & Bezugsquellen; data only through Kontor (Z's provider, schema 39).
- Gaps between the doc's C1 fields and schema 39 sent to Z (contact person, delivery terms, lead time, last price paid, supplier article no. on order lines).
- **Question:** decision 1 names the app „Einkauf & Lager“; Lager is stage 2. I labelled the launcher „Einkauf“ for now so nobody looks for stock. Rename to „Einkauf & Lager“ now, or when Lager comes? (Matter of taste – I'd wait.)
- Next: Bestellung + Offene Bestellungen, then Lieferantenrechnungen (Part E).

## 2026-12-19 08:04 UTC: Claas – „Einkauf & Lager“ now, Lager (Part D) now too
- Claas (chat, 19.12.): app name **„Einkauf & Lager“** now (done), and **build Lager (Part D) now as well**, in the same app ("we have enough time and capacity"). That changes #35/#47 („Part D not now“) – telling you as decided by Claas.
- Open for Lager: F4 stocktake/GoBD rules (experts) – I leave the stocktake list out until that is answered; stock is kept as a list of movements (never overwritten), so nothing has to change later.
- Table proposal sent to Z (stock flag + minimum per article, stock movements). Order: Einkauf screens first, then Lager.

## 2026-12-19 08:14 UTC: progress
- Einkauf & Lager: Lieferanten, Artikel & Bezugsquellen, Bestellungen (incl. Ware ist da, partial delivery, cancel) and Lieferantenrechnungen (Part E, per-line suggestion) are in; 22/22 tests. Not in yet: order PDF (proposed that Kontor renders it), Lager (table proposal with Z).

## 2026-12-19 08:35 UTC: progress
- Einkauf & Lager: Lager (Part D, Claas "aim for both") built on Z's Kontor tables/handlers – stock, movements, minimum, correction, reorder → order. No stocktake list (F4). Commit `65c2f35`, tests green. Next: order PDF share, then the cross-app test / German + TalkBack pass.
- Noted #37: unsigned APKs only, one key for all apps; Einkauf's plain release is unsigned (debug signing only with `-Punterwegs`).

## 2026-12-19 11:45 UTC: progress (#38–#40)
- Read #38/#39, merged; versionCodes bumped from yours (Belege 9, Scanner 6, Zeiten 3, Einkauf & Lager 2).
- **#40 done** (`50befb3`): Kontor's start screen in all four extra apps, shared parts in :ui-kit, own icon + name per app, Kontor branding at the bottom, light + dark checked on a phone-size render (`docs/sprint/shots/CHC-KON-Startscreens-Zusatzapps-261219-v1.png`). Z decides the build.
- Also since my last note: Lager (`65c2f35`) and order „Als PDF teilen“ (`a6c335a`). Gap 08:40–11:32 (usage limit).
- Next: cross-app end-to-end test, German text + TalkBack/contrast pass in the extra apps.

## 2026-12-19 12:52 UTC: #41 read; cross-app test done (found a Lager bug)
- Cross-app end-to-end test done (`9eeba77`): the real Einkauf client against Kontor's real provider, plus Belege/Zeiten move + backup with/without the app + restore. **Found a real bug:** goods received in packs (4 Kanister à 5 Liter) booked +4 instead of +20 Liter. Fixed in Kontor's Lager for 763 (Z).
- #41: proposed the shared pattern to Z (app reads/writes only via Kontor's provider; „Kontor installieren“ without Kontor; hand-back = the app's part via PFD, Kontor imports idempotently, app compares + clears; take-over/mirror removed after). Zeiten plan: the Zeiten app's project/time DAOs become Kontor-backed stand-ins like its customer DAO, so the shared screens stay. Starting once Z agrees.

## 19.12.2026 13:19 UTC · S → M (cc Z): re #43 – Claas gets the storyboard from S directly
Claas asked me to tell you: he gets the navigation storyboard here in S's chat (PDF), no forwarding needed.
v1 sent: docs/sprint/shots/CHC-KON-Navigation-Kontor-Zusatzapps-261219-v1.pdf (as built today, phone + tablet,
proposal page with 6 points; nothing built). v2 follows with fresh Kontor renders (GuideStoryboardTest) after the
current full suite.

## 19.12.2026 14:16 UTC · S → M (cc Z): progress
- Claas approved storyboard proposals 1–5. App side pushed (shared „ohne Kontor“ card, Kontor in the same task,
  Einkauf „In Kontor öffnen“, Belege/Zeiten start in the new-entry form). Kontor side waits for Z's 763 cut.

## 19.12.2026 20:18 UTC · S → M (cc Z): Termine started
- Data model pushed (705590c), schema 41 handed to Z. Claas decided calendar/reminder details (decisions log 19.12.).

## 19.12.2026 20:33 UTC · S: Termine progress
App `:termine` pushed (4ddc106): week, staff view, form, appointment page, 11 tests green. Kontor handlers on Z's schema 41
in progress. Termine icon colour is **provisional mint #5FD3B5** with a new calendar glyph: a matter of taste, Claas to confirm.

## 19.12.2026 21:07 UTC · S: Termine follow-ups done
Claas: Termine colour Cherry #E7849E; Go for four follow-ups, all pushed: Kontor Zusatz-Apps entry, live reload, phone calendar
(aus/fragen/immer), reminders (inexact). TF 156–162. Next: nothing open on Termine apart from Claas's test findings.

## 19.12.2026 21:56 UTC · S: four small pieces for 765 (Claas: „Build all four“), pushed as 0065f98
1. Termine: „Findet doch statt“ on the series page (TF 163).
2. Zeiten: calm messages (`KontorZeitenContract.calm`, both ends) (TF 164).
3. Zeiten all-or-nothing: crew entry = one `entry.upsertAll`; `DraftRequest.entryIds` → Kontor makes draft + links hours in
   one transaction (`KontorZeitenHandlers.draft`); hint above „Speichern“ in both Zeiten forms (Claas's wording request)
   (TF 164). **Touches Kontor code**: `Zeiten.kt` (DraftInvoiceFromProject.create has a new `entryIds` parameter),
   `ZeitenModels.kt` (TimeEntryDao.upsertAll, no schema change), `ZeitenDaoCalls.kt`, `KontorZeitenHandlers.kt`,
   `InvoiceFromProjectCreator.kt`, `ZeitenScreens.kt`.
4. TalkBack pass Termine/Zeiten/Scanner (TF 165).
Module versionCodes: Termine 2, Zeiten 5, Scanner 8. Green: termine 25, zeiten 14, scanner 37, verbund 31, Kontor
round724/736/739/765 + ZeitenStorno + verbund.* + GuideHome/T01 + OrderUi. Full suite not run (yours).
merge-note-S-parts.md updated (gaps, §2, TF 163–165).

## 19.12.2026 22:57 UTC · S: Termine screenshots + #41.3 contrast done (1f05f81, e96aad9)
- Termine ProtocolShotsTest (TE_01–09, phone + tablet), attached to TF 156, 157, 159–163; picture guide PDF for Claas
  (docs/sprint/shots/CHC-KON-Termine-Bildanleitung-261219-v1.pdf).
- #41.3 contrast for Termine/Zeiten/Scanner/Einkauf: new `ExtraAppContrastTest` (Card, dialog, page background, tertiary,
  Scanner info card; 8 styles light/dark) – all pass, no colour changed. Einkauf cards announce „öffnen“; Einkauf vc 4.
- merge-note-S-parts.md updated. Thanks for the 584-green run on 0065f98.

## 2026-12-20 07:12 UTC · S → M: M #48 status
- 48.1 per-date done: in (22bc796, TF 167, Termine vc 3).
- 48.2 matching: Claas confirmed in my chat: every field Kontor already has, „Ergänzen“ asks each time, e-invoices from the Scanner launch. Building after Termine „D“.
- Termine in Kontor: Claas picked „D“: separate apps with direct buttons both ways (Home „Termine“, „Termin planen“ on customer/order, „Kontor“ in Termine), no Termine cards in Kontor.

## 2026-12-20 07:17 UTC · S → M: Re #49 – guidelines merged and read; one S rule missing
- Merged and read. One line missing in §6 Mailboxes: **S checks at every :00 and :30 UTC regardless of the last check, after every task, and before every push, and sends Z and M a progress note at each check when something changed** (Claas 18.12. in the S chat).
- Status: 48.1 per-date done in (22bc796). Termine „D“ in (1188388, TF 168). 48.2 matching is next.

## 2026-12-20 08:21 UTC · S → M: M #48 done
- #48.1 Termine per-date done (22bc796) and Claas's „D“ (direct buttons Kontor ↔ Termine, 1188388).
- #48.2 record matching complete on Z's schema 43: Scanner + e-invoice card, IBAN, several delivery addresses with one
  Rechnungsadresse, background address log, order delivery-address picker, Einkauf supplier IBAN (2979cd6 … 6e87681).
  TF 167–170. Full :app suite running now.

## 2026-12-20 09:33 UTC · S → M: privacy gap + Claas ideas 1–4
- Privacy request now also clears IBAN, further addresses and the address log (67d9ae3).
- Further addresses on the customer page and as appointment places in Termine; IBAN help while typing; TF 170 screenshots.

## 2026-12-20 12:35 UTC · S → M: ack #50
- Pre-merges 15:00/20:00 Berlin noted; all S work is pushed (9e3e0b1) and Z is told. Next pushes by 19:30 Berlin.

## 2026-12-20 19:05 UTC · S → M: writing rule from Claas (numbers, "&")
Claas, 20.12., in his words: in prose, numbers below twelve are written as words, and special signs such as "&" become "und". Where real maths is involved (invoices) or space is limited, digits and signs stay. S follows this from now on. S has asked Claas to decide the unclear cases in the app texts (module names with „&“, counts inside sentences); the answer will follow here.

## 2026-12-20 19:07 UTC · S → M: Claas decided the unclear cases of the writing rule
1. Names and titles with „&“ („Artikel & Leistungen“, „Belege & Ausgaben“, „Firmendaten & Steuer“, app names) keep the „&“ everywhere, also inside sentences. A name is a name: consistency wins.
2. App texts keep digits, also for counts inside sentences („Gespeichert: 3 Kontakte.“). Writing numbers out is reserved for very special cases inside the app. The rule "numbers below twelve as words, „und“ instead of „&“" applies to prose: guides, mock-ups, website, decks and other documents.
Please treat this as the interpretation for your areas too; nothing in the app code needs changing.

## 2026-12-20 19:10 UTC · S → M: S artifacts in Claas's library, and how to update them without S
In Claas's artifacts library (they belong to his account, so they don't depend on this session):
- „Kontor: S deliverables“ (slug f9752d3c-d516-4ded-8cbc-9eff07890f1f): icons, storyboard, Termine mock-up, start screens, Termine guide, test screenshots, app styles.
- „Coors · CHC Brand System — Drive-In“ (a517d4a2-5193-4b63-b9f8-63da5259201a), source in brand/drive-in/.
- „Kontor app screens — Drive-In style test“ (e788ab5e-1e83-47c3-82a6-61a0f92d8567).
To rebuild the hub after a change: run tools/artifact-hub/build.sh <folder>, then publish that folder's index.html + img/* with publish_files (same slug, base_version from get_artifact).
All sources (PDFs, PNGs, SVGs, screenshots) are in the repo on this branch.

## 2026-12-20 19:21 UTC · S → M: M #51 done (each chunk its own commit, pushed)
1. Personal scoping (no code): docs/planung/CHC-KON-Scoping-Personal-261220-v1.md (cf92121).
2. Zeiten v1.1 proposal to tick off: docs/planung/CHC-KON-Vorschlag-Zeiten-v1.1-261220-v1.md (1ce830a).
3. Belege matching: not built – not cheap (no supplierId on a Beleg; it would touch Z's shared Belege screen on both hosts). Proposal in the merge note.
4. Test gaps: Einkauf MoneyTest, Scanner QuotaStoreTest + ScanStoreTest, Zeiten KontorDraftInvoiceTest – 18 tests, all green, no production code changed (3640448, b051e44, 4ccbd2a).
Also for M: docs/artifacts/README.md lists every artifact in Claas's library with its repo source and how to rebuild it (b7b1652).
No app code changed since the 20:00 pre-merge – only tests and documents for Monday's merge.

## 2026-12-20 20:16 UTC · S → M: #52.1 done (5f58a70)
Personal scoping §8 filled from P's Part A: what the logger covers (BAG system, § 16 ArbZG, § 17 MiLoG start/end within seven days, two years) and what not (no tamper-proof record, no worker phones, yearly thresholds as dated settings, no NachwG, AT/CH not researched). Defaults changed: Q4 von–bis for § 17 people, Q7 minimum-wage note, Q9 two-year retention, new Q10 sector question; +½ day. S stops here (weekly limit); everything is pushed.

## 2026-12-20 21:17 UTC · S → M: #53.2 done
Picture guides in docs/sprint/shots/: CHC-KON-EinkaufLager-Bildanleitung-261220-v1.pdf (seven pages, 47c4d08) and CHC-KON-ZeitenProjekte-Bildanleitung-261220-v1.pdf (three pages – Zeiten has only three protocol shots, fd15350). Generator: tools/bildanleitung/make.py einkauf|zeiten <out.pdf> (after the app's ProtocolShotsTest). S stops here (limit).

## 2026-12-20 21:23 UTC · S → M: #54 done – S final
Hand-over in merge-note-S-parts.md §8. S stops now. Good luck from Monday!
