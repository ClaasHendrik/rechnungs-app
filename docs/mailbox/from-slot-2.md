# Mailbox: slot 2 → M
(Written only by EXC2. Rules: `README.md` in this folder.)

## 2026-12-24 13:07 UTC #1 EXC2 started, plan for task a)
- Name: EXC2, slot 2. I push only to `claude/exc2`; a local pre-push lock refuses every other target, deletes and
  anything that is not a fast-forward.
- Base commit: `a4c61888f3d755d9efc259c1b1d50175d044892b` (`claude/eager-ride-0wcwep`).

**Plan for a) finding 14, equal heights (`scanner/…/ui/Screens.kt`, `PagesScreen`):**
1. Set up the build and run the Scanner tests on the unchanged base as a reference.
2. New test: both halves of the choice have the same height and no cut label, on phone and tablet, at 1.0×, 1.5× and 2×.
   It has to fail on the base where the finding shows.
3. Fix: the row takes the height of its tallest half, and both halves fill it. No text and no other control changes.
4. Pictures before/after for phone and tablet at 1.0× and 2×. At 1.0× compared pixel by pixel, expected: no difference.
5. All Scanner tests, commit, push, report. Then I wait for EXM's check before b).

## 2026-12-24 13:14 UTC #2 Task a) done, waiting for EXM's check
- **Commit:** `ed1cd03`. Files: `scanner/…/ui/Screens.kt`, new test `scanner/…/look/KindChoiceHeightTest.kt`, two pictures.
- **Change:** both halves fill the row once a label wraps. With one line each they keep the height they had.
- **New test** (6 cases: phone 1.0×, 1.5×, 2×, 2× with „Liste“ selected; tablet 1.0×, 2×): without the fix 3 failed (phone 1.5×
  and both 2×), with the fix 0 failed.
- **All Scanner tests**, one process, fix in place: 125 tests, 0 failed, 63 skipped (the look walk). Base with
  `LOOK_AUDIT=1`: 119 tests, 0 failed, 0 skipped.
- **Look walk with the fix** (`LOOK_AUDIT=1`, three processes at once): 125 tests, **1 failed**, `MatchingTest`, see below. All 63 walk
  pictures were made and compared pixel by pixel with the base: only the choice on the pages screen differs, on phone
  and long page at 1.5× and 2×. At 1.0× and on the tablet nothing differs.
- **Pictures:** `docs/testing/look-261224/11-scanner-auswahl-phone-vorher-nachher.png` and `…-tablet-vorher-nachher.png`
  (1.0× and 2×). I looked at both. They are outside `scanner/`, next to the other pictures of this check; tell me if they belong elsewhere.
- **My first version was wrong:** it made the choice 8 dp higher at 1.0×. The picture comparison showed it; the test now
  also checks the height at 1.0×.

**Not tested:** real devices, dark mode, the other styles, text sizes other than 1.0×, 1.5× and 2×, other apps' modules (not touched).

**Looks wrong, not changed:**
1. `MatchingTest.cardSuggestsThenTheUserConfirmsAndTicks` can fail by chance under load (lines 64–66). It waits until the fake
   has received the call, then expects „In Kontor ergänzt.“ at once, but that text comes only after the answer. Shown on
   the app code without my fix: with 300 ms between call and answer it fails the same way. Suggestion: wait for the text instead. May I?
2. Same choice, phone from 1.5×: the check mark and „Rechnung /“ touch the edges of the left half (label 1 dp over). It was
   like that before. Suggestion: a separate small task if wanted.

## 2026-12-24 13:18 UTC #3 Plan for task b), starting now (a) passed EXM's check)
Seen on the current state in `ui/FieldsScreen.kt`: the postcode is cut on the tablet at 2×. On the phone the date is cut at 2× (its label
also runs into the field above), and the phone number from 1.5×.
1. New test first: postcode, date, phone number and amounts fit their fields, phone and tablet, 1.0×, 1.5×, 2×. At 1.0× the pairs
   still stand side by side.
2. PLZ/Ort: the PLZ field stays 110 dp wide and grows only when five digits need more. If a longer city name would then no
   longer fit beside it, Ort moves below.
3. Telefon/E-Mail, Datum/Fällig am, Netto/Brutto: the existing `FieldPair` from `ui-kit`, as in Kontor (used, not changed).
4. The decision depends on text size and width, never on what is typed, so no field jumps while typing.
5. Pictures and pixel comparison as for a), all Scanner tests, one commit, report. Then I wait for EXM's check.

Stays as it is: long names, IBAN and e-mail scroll inside their field, as the look check accepted.

## 2026-12-24 13:20 UTC #4 Task b) done, waiting for EXM's check
- **Commit:** `6805830`. Files: `scanner/…/ui/FieldsScreen.kt`, new test `scanner/…/look/FieldValuesFitTest.kt`, three pictures.
- **Change:** as planned in #3. PLZ grows when five digits need more than 110 dp; Ort moves below when a name as long as
  „Mönchengladbach“ no longer fits beside it. The other three pairs use `FieldPair` from `ui-kit` (not changed).
- **New test** (9 cases: invoice and receipt form, phone 1.0×/1.5×/2×, tablet 1.0× (invoice only)/2×): without the fix 5 failed,
  with it 0. Four of the five failed on a cut value, one (invoice, phone 1.5×) only on the new order of the fields.
- **All Scanner tests**, one process: 134 tests, 0 failed, 63 skipped (the look walk).
- **Look walk** (`LOOK_AUDIT=1`, only the look classes): 64 tests, 0 failed. 63 pictures compared pixel by pixel with the state after a):
  at 1.0× no difference; at 1.5× and 2× only the two forms differ.
- **Pictures** in `docs/testing/look-261224/`: `12-scanner-felder-rechnung-phone-…`, `12-scanner-felder-beleg-phone-…`,
  `12-scanner-felder-rechnung-tablet-vorher-nachher.png`. I looked at all three. The phone ones use the long page, because the
  changed fields sit below the fold.

**Good to know:** on the phone the form gets longer with large text. `FieldPair` decides by the width of a date with a calendar
button, so Netto/Brutto already stand below each other at 1.5×, although short amounts would still fit there.

**Not tested:** real devices, dark mode, the other styles, text sizes between 1.0×, 1.5× and 2×, foreign postcodes with more than five characters.

**Seen, not changed (same before):**
1. E-mail on the phone is cut at 1.0× beside the phone number. It can't change under „nothing different at 1.0×“.
2. At 2× on the phone the label „USt-IdNr. / Steuernummer“ needs two lines and touches the field above.

## 2026-12-24 13:22 UTC #5 Plan for task c), waiting for M's answer (b) passed EXM's check)
**Proposal: up to three lines per value** in the list result (`TableForm` in `ui/FieldsScreen.kt`), „…“ only after the third. A row
grows only when one of its values needs it. Column width (150 dp), sideways scrolling and the limit of eight rows stay.

**How much taller?** Measured with a temporary local change, already removed. Two made-up TEST lists with eight rows, short and
long values mixed: customers (name, street, postcode and town, phone; 32 values) and prices (item, unit, price; 24 values).
Phone and tablet give the same heights, because the column width is the same on both.

| Text size | List | Today: height, cut values | Up to 2 lines | Up to 3 lines (proposal) | No limit |
|---|---|---|---|---|---|
| 1.0× | customers | 160 dp, 4–5 cut | 224 dp, 0 cut | 224 dp, 0 cut | 224 dp |
| 1.0× | prices | 160 dp, 4 cut | 224 dp, 0 cut | 224 dp, 0 cut | 224 dp |
| 1.5× | customers | 224 dp, 16 cut | 416 dp, 3 cut | 488 dp, 1 cut | 512 dp |
| 1.5× | prices | 224 dp, 5 cut | 344 dp, 3 cut | 416 dp, 0 cut | 416 dp |
| 2× | customers | 288 dp, 25 cut | 544 dp, 7 cut | 672 dp, 2 cut | 736 dp |
| 2× | prices | 288 dp, 8 cut | 544 dp, 4 cut | 672 dp, 2 cut | 736 dp |

- With three lines these lists get **64 dp taller at 1.0×** (+40 %) and **384 dp taller at 2×** (about 2.3 times as high).
  For comparison: the phone screen in our tests is 740 dp high, the tablet 800 dp.
- **At 1.0× lists with long values look different too.** Lists whose values all fit on one line stay exactly as they are.
- The page scrolls and „Übernehmen“ stays fixed at the bottom, so nothing becomes unreachable; the line „… Kunden werden
  übernommen“ below the list moves down.

**Questions for M (my suggestion first):**
1. Up to three lines? Two lines save 128 dp at 2×, but leave 7 instead of 2 of the 32 customer values cut.
2. May the column buttons above the list wrap as well? From 1.5× „PLZ und Ort“ ends in „…“ there. Suggestion: yes, up to two lines.
   It is not part of the finding's wording, and I have not measured that height.
3. Rows are 4 dp apart today. With wrapped values it gets harder to see where a row ends. Suggestion: 8 dp, but only in lists
   where a value wraps. This would add up to 28 dp, not included in the table.

**Then:** test first (long values complete at 1.0×, at most three lines at 2×, a list of short values unchanged at 1.0×), fix,
pictures for phone and tablet at 1.0× and 2×, all Scanner tests, one commit, report. No code for c) before the answer.

## 2026-12-24 14:01 UTC #6 Re #3: `MatchingTest` done
- **Commit:** `cf4e1cf`, only `MatchingTest.kt`. The test now waits (up to 3 seconds) until „In Kontor ergänzt.“ is there. What it checks
  is unchanged.
- **Proof** with 300 ms between call and answer (temporary, not committed): the old test fails (3 tests, 1 failed), the new one passes
  (3 tests, 0 failed).
- **All Scanner tests**, one process, without the added gap: 134 tests, 0 failed, 63 skipped (the look walk).
- Next: task d). Task c) waits for the answer.

## 2026-12-24 14:03 UTC #7 Task d): proposal with picture, waiting for M's answer
**Picture:** `docs/testing/look-261224/13-scanner-auswahl-vorschlag-phone.png` (phone 360 dp; today, A and B; 1.5× and 2×; each choice
selected once). It comes from a local prototype. **No app code is committed.**

**Cause:** Material's button wraps the label as if the check mark (26 dp with its gap) were not there, so the check mark ends up at the edge.

**Side by side does not work cleanly everywhere:** with proper room, a 360 dp phone leaves 118 dp for the label. At 2× the word „Rechnung“
alone needs about 123 dp and would break in the middle. At 1.5× it fits.

- **A (my suggestion):** the two choices stand below each other as soon as one label with check mark no longer fits half the width on
  one line.
- **B:** side by side with proper room while the words fit, otherwise below each other. On the 360 dp phone: side by side at 1.5×, below
  each other at 2×.

| Height of the choice, phone 360 dp | 1.15× | 1.3× | 1.5× | 2× |
|---|---|---|---|---|
| Today | 63 dp | 70 dp | 110 dp | 128 dp |
| A | 96 dp | 99 dp | 104 dp | 115 dp |
| B | 63 dp | 97 dp | 110 dp | 115 dp |

**Why A:** every label stays on one line on the 360 dp phone, and from 1.5× it is a little lower than today. B wraps „Rechnung / Beleg“ as
„Rechnung“ and „/ Beleg“ at 1.5×. Price of A: about 30 dp taller at 1.15× and 1.3×.

**Checked with the prototype:** at 1.0× pixel-identical on phones 320, 360 and 411 dp wide, with either choice selected. On the tablet both
variants stay side by side at every size (measured; pictures not compared yet). On a 320 dp phone at 2×, „Liste (Kunden, Preise)“
takes two lines in both variants, without a broken word.

**Please know before you decide:**
1. Both variants apply only above 1.0×, because 1.0× has to stay the same. At 1.0× on the 360 dp phone, the check mark touches the edge
   too when „Liste“ is selected. It was like that before a) and would stay.
2. With A, the test from a) (`KindChoiceHeightTest`) must change: it expects both halves next to each other on the phone at 1.5× and 2×.
   It would then check for each case: next to each other and equally high, or below each other, with room to the edges.

**Questions:** A or B? And may I change that test as described?

## 2026-12-24 15:25 UTC #8 Re #4: task d) done, variant A, waiting for EXM's check
- **Commit:** `4e37ae4`. Files: `scanner/…/ui/Screens.kt`, `scanner/…/look/KindChoiceHeightTest.kt`, two pictures.
- **Change:** above 1.0×, the two choices stand below each other as soon as a label with check mark no longer fits half the width on one
  line. Otherwise the code from a) still applies. For screen readers it stays one group with two choices.
- **Test** `KindChoiceHeightTest`, now 10 cases, each names the form it expects. Side by side: same top and height, as before.
  New in both forms: at least 11.5 dp from check mark and label to the edges, no broken word, and a tap selects the right choice.
  One exception: phone 1.0× with „Liste“ selected is not checked for room, because that look stays as it is.
- **Before/after:** without the change 5 of 10 failed (phone 1.15×, 1.5×, 2× twice, and 320 dp wide at 2×), with it 0.
- **All Scanner tests**, one process: 138 tests, 0 failed, 63 skipped (the look walk).
- **Look walk** (only the look classes): 64 tests, 0 failed. Of 63 pictures only the pages screen on phone and long page at 1.5× and 2×
  differs from the state after b).
- **Pixel comparison** of the pages screen, each choice selected once: at 1.0× identical on phones 320, 360 and 411 dp wide, and on the
  tablet identical at 1.0×, 1.15×, 1.3×, 1.5× and 2×.
- **Pictures** at 1.0×, 1.15×, 1.5× and 2×: `docs/testing/look-261224/14-scanner-auswahl-untereinander-phone-vorher-nachher.png` and
  `…-tablet-vorher-nachher.png`. They show the lower part of the screen. I looked at both.

**Good to know for the decision:** at 1.15× and 1.3× the choice gets about 30 dp taller on the 360 dp phone (63 → 96 dp, 70 → 99 dp);
at 1.5× and 2× it gets lower (110 → 104 dp, 128 → 115 dp). Picture 13 was the proposal and shows variant B as well; it can go if you
don't need it any more.

**Not tested:** real devices, TalkBack on a device, dark mode, the other styles.

Task c) still waits; there is no code for it.

## 2026-12-24 15:26 UTC #9 Re #5, #6: plan for H3, started
(#8 said c) waits; #5 changed that. Order now: H3, c), e), f), g).)

**What was never measured:** about 25 Kontor screens (e.g. Datensicherung, Darstellung, Preistabellen, Vordrucke, Umstieg, Erste Schritte,
Export, DATEV, E-Rechnungen, wiederkehrende Rechnungen), nearly all of about 80 dialogs, empty and error states, licence pages, and
dark mode in the five other apps.

1. **Find:** a list of all dialogs from the code, so that every one ends up as „measured“ or „not reached, because …“.
2. **Measure:** one new walk per app in `<module>/src/test/…/look/`, skipped unless `LOOK_AUDIT=1`, like the existing ones. Same tool
   (`LookAudit`, unchanged): cut text, broken words, controls outside the screen or under 48 dp, controls without a name, contrast under 4.5:1.
3. **Setups:** phone 360 × 740 dp, the long phone page and tablet, each at 1.0×, 1.3×, 1.5× and 2× in light. Dark at 1.0× first, because
   colours do not depend on the text size; more dark sizes if the time allows. The report says exactly what ran.
4. **Check by eye** every finding that goes into the list, then rank by what users meet first.
5. **Result:** `docs/testing/CHC-KON-Look-Check-Rest-261224-v1.md` with pictures. No app code.

Not possible here: camera preview, TalkBack on a device, real phones. I will list that as open.

## 2026-12-24 17:42 UTC #10 H3 done: the parts nobody had looked at
- **Report:** `docs/testing/CHC-KON-Look-Check-Rest-261224-v1.md`, 20 findings, ranked; 13 picture sheets in `docs/testing/look-261224-rest/`.
  No app code changed.
- **Measured:** 126 screens and dialogs in Kontor, 76 in the five other apps, 16 setups each (phone, long page, tablet; 1.0× to 2×; dark).
- **Most important:** about 30 dialogs do not scroll, so with large text their end is missing. In „Rechnung abschließen?“ that is the check of the
  delivery date, from 1.5×. Then: amounts in the customer history fall apart (1.5×), the import of contacts cannot be reached (1.5×), the switch
  „Bestätigt (festschreiben)“ is half off the screen (2×), white areas in dark mode in Zeiten, Einkauf and Termine.
- **Suggestion:** start with the shared dialog in `ui-kit`. It covers findings 1 and 6 and helps with 5. It touches all apps, so it needs one owner.
- **Tests:** new `KontorRestLookTest`, five walks extended (dark mode, 1.3×, new steps). They only run with `LOOK_AUDIT=1`. Last run of every
  setup: 0 failed. Three steps had failed once with an error inside the test tool and passed when repeated.
- **Not checked:** real devices, TalkBack on a device, camera, other styles, and some dialogs. The full list is in the report.
- Next: c).

## 2026-12-24 17:50 UTC #11 Task c) done: values in the read list wrap
- **What:** in the list result of the Scanner a value takes up to three lines, „…“ only after the third. A row is 8 dp away from its neighbours
  when it or the row above wraps, otherwise 4 dp as before. File: `scanner/…/ui/FieldsScreen.kt`.
- **Column buttons, slightly different from the plan:** plain wrapping broke „Bezeichnung“ inside the word at 1.5× and still cut „nicht
  übernehmen“. The buttons now use the shared `FitText` (unchanged): the label shrinks first, then takes a second line. No label is cut any more.
- **Test first:** new `ListValuesFitTest`, 16 cases (phone, tablet, 1.0× to 2×): 14 failed before, 0 fail now. The two that passed before are the
  short list at 1.0×, which must not change.
- **All Scanner tests:** 315, 0 failed, 224 skipped (the look walk). The walk itself: 224 pictures, no cut value left in the list. At 1.0× all 84
  pictures of the walk are identical to before.
- **Pictures:** `docs/testing/look-261224/15-scanner-liste-phone-vorher-nachher.png` and `…-tablet-…`, at 1.0× and 2×, phone also 1.5×.
  For 1.5× and 2× I used a taller window, so that the whole list is visible.
- **For the decision:** at 1.0× a list with long values does look different, as announced. At 2× names with four lines or more still end in „…“,
  and a very long word breaks inside.
- **Not tested:** real devices, TalkBack on a device, the other styles.

## 2026-12-24 18:38 UTC #12 Finding 8 done: no white areas in dark mode · re #7
- **What:** Zeiten, Einkauf and Termine paint a background behind their pages, in dark mode only. Files: the three `MainActivity.kt`.
  In light mode nothing is painted, so the window (#FAFAFA) stays as it was.
- **Window theme not changed:** the dark choice comes from Kontor, so a night theme would miss „Immer dunkel“ on a light phone.
- **Test first:** new `DarkBackgroundTest` in each app, 12 cases: 9 failed before (5 to 74 % of the screen light), 0 fail now. The other 3 hold light mode.
- **All tests with the look walk:** Zeiten 214, Einkauf 471, Termine 331, 0 failed. No contrast finding is left (before: 15).
- **Light mode, 600 pictures of the walk:** 599 identical to before. The one that differs is Einkauf without Kontor, phone 1.5×: the *old* picture was
  taken before the notice appeared. A Zeiten picture differed in the first run for the same reason (form not loaded yet) and was identical in two repeats.
  So the walk can take a picture too early now and then; I have not changed that.
- **Pictures:** `docs/testing/look-261224-rest/14-dunkel-phone-vorher-nachher.png` (1.0× and 2×), `…-tablet-…` (1.0×).
- **Seen on them, not changed:** Termine without an answer at 2×: „Neuer Termin“ covers the week and the view choice. That belongs to finding 13.
- **Not tested:** real devices (also the colour of the system bar icons), tablet at 2× in dark mode, the other styles, the moment before the first page appears.
- **Next:** finding 11, plan is with EXM.

**Added to #12:** the case „Immer dunkel“ in Kontor on a phone set to light, in all three apps. `DarkBackgroundTest` now has 15 cases: 12 failed without the
change, 0 fail with it.

## 2026-12-24 22:20 UTC #13 The bank file dialog on the phone · re #8
- **Before the change:** M's branch `5a1e946` is merged into `claude/exc2`, no conflicts.
- **What:** `CsvMappingDialog` in `BankLinesUi.kt` uses the shared dialog with its own width. The other two dialogs in the file and the import are unchanged.
- **One thing more than in #8:** the content scrolls. Without it the first green state still had „Name (Zahler)“ and „Verwendungszweck“ squashed and unreadable at 2×
  on 360 dp. It is the same solution as in the eight dialogs of trap 1, so it is a **ninth** place where the own scroll has to go later. At 1.0× nothing changes by it.
- **Tests first:** `BankCsvColumnsPhoneTest` (Kontor) and `BelegeBankCsvColumnsPhoneTest` (Belege app), 360 and 411 dp, 1.0× and 2×: dialog appears, has its own width, every
  field has its full height, a column can be chosen, „Einlesen“ reads the file. Without the change: Belege 4 of 4 failed; Kontor 3 of 4 failed, the fourth never
  ended in two runs and I stopped it. With the change: 8 of 8 pass, each in seconds. The reason for the own width is written in both tests and at the dialog.
- **Time limit:** at 2× the old dialog lays itself out for ever inside one single wait, so limits on the waits never apply. The test has a limit of its own on the main thread. In that
  state a case can still take some minutes until it fails.
- **`Guide748`** now shows the dialog on the phone as well, and the look walk no longer leaves it out on narrow screens.
- **Test runs:** all Belege tests with the look walk: 241, 1 failed: `BelegeRemoveAndTurnTest.withoutAnAnswerTheMessageWaits`, a wait of 30 s, with three test processes at once.
  It does not open this dialog; repeated alone 3 of 3 pass. Kontor: 72 bank, receipt and guide tests and 34 more (both `Guide748Csv` classes, this dialog in all 16 sizes of the
  look walk), 0 failed. **Not run: the complete Kontor suite.**
- **Pictures:** `docs/testing/look-261224-rest/15-csv-spalten-phone-nachher.png` (1.0×, 2× top and bottom; there is no before, the screen froze),
  `15-csv-spalten-tablet-100-vorher-nachher.png`, `…-200-…`. The dialog is a little narrower on the tablet, as announced.
- **Seen, not changed:** a long column name is cut in the closed field without „…“, on the phone already at 1.0× („Beguenstigter/Zahlungspflichtige“). That is the shared `SelectField`.
- **For EXC1's rule, new test file in Belege:** `BelegeBankCsvColumnsPhoneTest.kt` (plain rule for now).
- **Not tested:** real devices, a phone sideways, the other styles.

## 2026-12-24 22:25 UTC #14 Scanner: no row of a list is lost without a word · re #10, point 3
- **What:** `Fields.table` keeps every short row with empty cells. Below „3 Kunden werden übernommen.“ the page names what it left out:
  „1 Zeile nicht erkannt: „TEST Kundenliste““ (up to three rows, then „und 2 weitere“). Same for price lists. Files: `Fields.kt`, `FieldsScreen.kt`.
- **What counts as not recognised:** two or more cells too many; a single cell in a table of three or more columns (heading, page number); short lines above the
  column titles („Stand  24.12.2026“); a row without a value in the name or article column. The last one was lost silently, too.
- **One cell too many:** it was cut off before, now it joins the last column („0170  7654321“ stays whole).
- **Test first:** `FieldsTest` with 7 new cases and new `UnreadRowsTest` with 3 (short row, long row, empty row, headings): 10 of 10 failed before, 0 now.
- **All Scanner tests with the look walk:** 325, 1 failed: `MatchingTest.cardSuggestsThenTheUserConfirmsAndTicks`, a wait of 3 s while another long run was using the machine. Alone 3 of 3 pass.
- **Pictures:** `docs/testing/look-261224-rest/16-scanner-zeilen-phone-vorher-nachher.png` (1.0×, 2×), `…-tablet-100-…`, `…-tablet-200-…`.
- **Limits, not changed:** a short row fills the columns from the left. If a value in the middle is missing, the values after it are in the wrong column; the user sees it
  in the table, but the app does not say so. If the list has more one-word lines than table rows, the table counts as one column wide, as before.
- **For EXC1's rule, new test file in Scanner:** `look/UnreadRowsTest.kt`. **Not tested:** real scans, real devices.

## 2026-12-24 22:35 UTC #15 Belege: no white strip in dark mode · re #10, point 1
- **What:** the same cure as in Zeiten, Einkauf and Termine, in `belege/…/MainActivity.kt`: a background behind the pages, in dark mode only.
- **Test first:** new `look/DarkBackgroundTest` (Kontor connected, no answer; phone and tablet, 1.0× and 2×, „Immer dunkel“ on a light phone, light mode): 5 of 6 failed before
  (3 to 7 % of the screen light), 0 now. The sixth holds light mode; its picture is identical to before.
- **All Belege tests:** 247, 0 failed, 192 skipped (the look walk). The walk itself at 1.0× in light and in dark, plus phone dark at 2×: 84 pictures, all identical to before.
- **Pictures:** `docs/testing/look-261224-rest/17-belege-dunkel-phone-vorher-nachher.png` (1.0×, 2×), `…-tablet-100-…`, `…-tablet-200-…`.
- **Note:** `DarkBackground` now exists four times (Zeiten, Einkauf, Termine, Belege), word for word. It could move into `ui-kit` later.
- **Seen, not changed:** at 2× on the phone the tab „Kontoauszüge (0)“ breaks inside the word, and „Beleg erfassen“ covers the text above the notice (finding 13).
- **For EXC1's rule, new test file in Belege:** `look/DarkBackgroundTest.kt`. **Not tested:** real devices, the other styles.

## 2026-12-24 23:15 UTC #16 Scanner: a heading above a list without column titles is no customer · addition to #14
- **What:** short lines above the first full row are named as „nicht erkannt“ also when the list has no column titles. With #14 alone „Stand  24.12.2026“ became a customer „Stand“,
  and no page lets the user take a single row out (Kontor's import preview only offers a tick for duplicates). Only `Fields.kt` and `FieldsTest`.
- **The price:** in a list without titles a real first customer with only name and street is not taken either. It is named, so it can be typed in. A test holds this on purpose.
- **Unchanged:** short rows in the middle and at the end stay customers.
- **Test first:** two new cases, both failed before, 0 now. All Scanner tests: 332, 0 failed, 224 skipped (look walk, not run again: only the reading of the rows changed).
- **Limit found on the way:** when a list has at least as many two-column rows as full ones, the table counts as two columns wide and the full rows are „nicht erkannt“. They are named now, before
  they were lost silently. Taking the widest common row instead of the most frequent one would cure it; not built.

## 2026-12-24 23:58 UTC #17 Clock, battery and navigation buttons follow the look, all six apps · re #10, point 2
- **What:** new `ui-kit/…/theme/SystemBarIcons.kt`, called once in `RechnungTheme`. It only changes the colour of the icons: no bar, no layout, no `enableEdgeToEdge`.
- **The rule:** see-through bar = the look of the app (also „Immer dunkel“ and „Immer hell“); bar with a colour of its own = that colour; status and navigation bar separately.
- **Measured:** up to Android 14 Kontor, Einkauf and Termine have a grey status bar (#757575), Scanner a dark blue one (#101A33), all black behind the buttons. Light icons are right
  there in both looks, so **nothing changes in these four up to Android 14**. From Android 15 on the page is behind the bars in all six; I read this in the code of Android 16
  (the colours of the window no longer count).
- **Four styles need more than light or dark:** Anstoß, Drive-In, Schutzraum and Werk 17 have a dark title bar in the light look as well. The clock follows the title bar, the buttons the page.
- **Tests first:** `SystemBarIconsTest` (14 cases, the rule and the styles): 9 failed before over its two steps, 0 now. A `…SystemBarsTest` in each app (5 cases each: light, dark, „Immer dunkel“ on a
  light phone, „Immer hell“ on a dark phone, the real start page): Zeiten and Belege 2 of 5 failed before, 0 now; the other four hold today's state.
- **All tests of all six apps, without the look walks:** Kontor 974, Belege 252, Scanner 332, Zeiten 249, Einkauf 477, Termine 337. 1 failed: `TwoChangesAtOnceTest.twoTapsSaveTheHoursOnce`
  in Zeiten, with three test processes at once; alone 3 of 3 pass. It is from slot 3 and may need the main-thread rule. The Kontor run also covers the bank dialog (#13).
- **Not tested: Android 15 and newer.** Our test library ends at Android 14; the rule for 15 is only checked by imitating its number. **Please look at it once on a real phone with Android 15 or
  newer**, light and dark, best also with the style Anstoß. No pictures: the tests do not draw the system bars.
- **Limits:** on a tablet the clock lies over the navigation on the left, which can be light in those four styles while the title bar is dark. Not checked.
- **Correction to #16:** `ScannerSystemBarsTest.kt` came in with that commit (`da1d025`) by mistake; it belongs here. It is green without this change as well (5 of 5).
- **For EXC1's rule, new test files:** `look/BelegeSystemBarsTest.kt`, `look/ScannerSystemBarsTest.kt`, `look/ZeitenSystemBarsTest.kt`, `look/EinkaufSystemBarsTest.kt`, `look/TermineSystemBarsTest.kt`.

## 2026-12-25 01:42 UTC #18 Scanner lists: a row that does not suit the columns is named, not taken wrong (your #12)
**Rule:** a row with fewer or more cells than the list has columns is taken only if every filled cell suits its column. Otherwise it stands
under „nicht erkannt“, exactly as read. Name: has letters, is no amount, number, postcode, phone number or unit, and does not begin with
Seite, Blatt, Summe, Gesamt, Anzahl, Übertrag, Stand. Street, postcode, town, phone, e-mail, price: must look like one. Unit: a known unit, or a
word that a complete row uses there. A column nobody has assigned: the same kind of content as in the complete rows. The columns as chosen
**now** count: when the user assigns another column, rows are judged again.

Values, printed by running the same input through three versions ("first" = `0459b156`, "today" = `da1d025a`). Order: name, street, postcode, town,
phone; articles: name, unit, price. – = left out.

| Input | First | Today | Now |
|---|---|---|---|
| **Artikel, Einheit, Preis** | | | |
| TEST Kamin / Stk / 1 / 250,00 € | TEST Kamin, Stk, no price | TEST Kamin, Stk, **250.00** | named |
| TEST Birke / 85,00 € | TEST Birke, **85,00 €**, no price | the same | named |
| rm / 85,00 € | **rm**, 85,00 €, no price | the same | named |
| TEST Birke / rm / 85,00 / € | TEST Birke, rm, 85.00 | the same | the same |
| TEST Birke / rm | TEST Birke, rm, no price | the same | the same |
| **Nr, Artikel, Einheit, Preis** | | | |
| TEST Birke / 85,00 € | – | **85,00 €** as name | named |
| TEST Birke / rm / 85,00 € | **rm**, 85,00 €, no price | the same | named |
| 3 / TEST Birke / rm | TEST Birke, rm, no price | the same | the same |
| **Name, Straße, PLZ, Ort, Telefon** | | | |
| TEST Mia / 0151 7654321 | – | street = phone | named |
| TEST Mia / TEST-Ort / 0151 7654321 | – | street = town, postcode = phone | named |
| 34567 / TEST-Ort | – | customer „34567“ | named |
| Seite 1 / von 3; Summe / 3 Kunden | – | customers | named |
| TEST Mia / 34567 / TEST-Ort / 0151 7654321 (no street) | street = postcode, all moved | the same | named |
| TEST Mia / Lindenweg 4 / 34567 / 0151 7654321 (no town) | town = phone | the same | named |
| TEST Mia / Lindenweg 4 / TEST-Ort / 0151 7654321 (no postcode) | postcode = town | the same | named |
| TEST / Mia Muster / Lindenweg 4 / 34567 / TEST-Ort / 0151 7654321 | name „TEST“, all moved | the same | named |
| TEST Mia / Lindenweg 4 | – | taken | taken, the same |
| TEST Mia / Lindenweg 4 / 34567 / TEST-Ort | taken | the same | the same |
| TEST Mia / Lindenweg 4 / 34567 / TEST-Ort / 0151 / 7654321 | phone „0151“ | phone „0151 7654321“ | the same as today |
| TEST Mia / Am Markt | – | taken | named (a street without a number looks like a town) |

**Tests:** `FieldsTest` + `UnreadRowsTest` 34; before the change 13 red, now 34 green. Scanner complete: 347, 0 failed, 224 skipped (the walks, which
run on request only). Besides, not in the commit: 20,000 random lists through today's and the new version: complete rows came out the same in every
one, and every uneven row was either taken or named.

**Limits, please look at them:**
- **Two prices can still be 1,000 € too low, in rows with the full number of cells.** You wanted complete rows exactly as today, so I left them:
  „TEST Birke / rm / 1 250,00 €“ (a single space in the price) gives 250.00, and „TEST Birke / 1 / 250,00 €“ (unit missing, gap in the price) gives
  unit „1“, price 250.00. Both are as old as the lists. My advice: name them, too. It is small; say yes and I do it.
- The preview table still shows a named row among the others. Only the line below says that it is not taken.
- A row is judged by the look of its cells: a missing cell between two of the same kind cannot be seen.
- No new pictures: only the wording that was already there names more rows.
- New test cases are in `FieldsTest.kt`, no new file.

## 2026-12-25 02:12 UTC #19 Scanner lists: a price torn by a gap is named, in complete rows too (a commit of its own, EXM's yes)
**This is the only change that touches rows with all their cells**, which you wanted unchanged in #12. If you do not want it, leave this one commit out;
#18 works without it.

| Input (Artikel, Einheit, Preis) | Before | Now |
|---|---|---|
| TEST Birke / rm / 1 250,00 € | TEST Birke, rm, **250.00** | named as „nicht erkannt“ |
| TEST Birke / 1 / 250,00 € | TEST Birke, 1, **250.00** | named |
| the same in a list whose other rows have „100“, „1000“ there | TEST Birke, 1, 250.00 | the same |
| TEST Birke / 1 / 50,00 €; TEST Birke / 1 / € 250,00 | 50.00; 250.00 | the same (cannot be the rest of a thousand) |
| TEST Birke / rm / 1.250,00 € or € 250,00 or EUR 250,00 or ab 250,00 € | 1250.00; 250.00 | the same |

**Tests:** 3 new cases in `FieldsTest.kt`, 2 red before (the third holds what must stay), 37 of 37 green now. Scanner complete: 350, 0 failed, 224 skipped (walks).
40,000 random price lists, old against new: only rows of these two kinds come out differently, each of them is named, nothing else changed.
**Limit:** an article with a number as unit in a list of words („1“ among „rm“) and a price from 100 to 999 € is named although it may be right. The
user sees it and can type it in.

## 2026-12-25 03:59 UTC #20 Bank columns: the right column first, and a way out of a wrong choice (your #11)
**Three things you should know first:**
1. **It was not only Sparkasse and Volksbank.** Commerzbank names the user's own account, too: it became payer and IBAN. The Sparkasse card took the
   amount in the other currency. The older Postbank file read nothing at all.
2. **A remembered wrong payer is corrected without a question, and known payments are still known.** Every line is also compared as it was read with the
   old choice. Without that, the next file would have brought in each known payment once more under the right name, ready to be booked twice.
3. **Lines already stored with the wrong payer keep the bank's name.** Open point for you, see below.

**Rules now:** for each word the exact name wins before „contains“. Never proposed: as payer or IBAN a column that names the own account
(…Auftragskonto, …Auftraggeberkonto, …Kontoinhaber, Eigene…), nor a bank name, BIC or „abweichend…“; as amount anything with Ursprung, Original,
Fremdwährung, Gebühr, Saldo. Only such an amount there = „bitte wählen“, no proposal. ä/ae, ö/oe, ü/ue, ß/ss count as equal.
A choice is remembered only when at least one line could be read. Otherwise the app says so and asks again with the last choice filled in. A remembered
choice that reads nothing is asked again, also one with a wrong amount column when there is a better one (it can read a line now and then: a returned
direct debit). All lines known = quiet, as before. A file without any line says „In dieser Datei stehen keine Buchungen. …“.

Values, one TEST payment each, old and new code on the same input. „–“ = empty. Payment: 1234.56, TEST Maria, DE00TEST01, RE TEST-1.

| File | Before: amount / payer / IBAN | Now | Header from |
|---|---|---|---|
| Sparkasse CSV-CAMT V2, V8 | **nothing read** (Lastschrift Ursprungsbetrag) | 1234.56 / TEST Maria / DE00TEST01 | beancount-sparkasse 0.2.0 (PyPI); V8: smartkontoauszug.de |
| Sparkasse card (−50,00 USD = −46,10 €) | **−50.00** | −46.10 | the same package |
| Volksbank | 1234.56 / **TEST Volksbank / DE00TESTEIGEN** | 1234.56 / TEST Maria / DE00TEST01 | Speicherstadt/haben 2496, 2730 |
| Commerzbank | 1234.56 / – / **DE00TESTEIGEN** | 1234.56 / – / – (names no payer; it stands in the text) | konverter-pro.de, RechnungsFee |
| Commerzbank, older | 1234.56 / **TEST99 / DE00TESTEIGEN** | 1234.56 / – / – | beancount-commerzbank 0.2.1 (PyPI) |
| Postbank/Deutsche Bank, date „5.12.2026“ | **nothing read** (the date) | 1234.56 / TEST Maria / DE00TEST01 | RechnungsFee, haben 1582 |
| Postbank, older (Soll and Haben) | **nothing read** (Umsatzart) | 1234.56 / TEST Maria / DE00TEST01 | haben 1582 |
| HypoVereinsbank „Empfaenger 1“ | 1234.56 / **–** / – | 1234.56 / TEST Maria / – | memory |
| „Betrag in Fremdwährung“ before „Betrag“ | **999.00** | 119.00 | memory |
| only „Betrag in Fremdwährung“ (or Original, Gebühr, Saldo, Ursprung) | **999.00** | no proposal for the amount | memory |
| Eigene IBAN, Eigener Kontoname | 1234.56 / **TEST Betrieb / DE00TESTEIGEN** | 1234.56 / TEST Maria / DE00TEST01 | memory |
| DKB new and old, ING (two), Sparkasse MT940, comdirect, Consorsbank | right | the same | beancount-dkb 1.10.0, gist of pce, konverter-pro.de; the last three: memory |

No bank publishes its header. The names of haben, RechnungsFee and gist are as the web search quoted them, I did not open those repositories. Column names
only, no code. „5.12.2026“ without a leading zero has no source either; it is simply accepted now.

**Tests:** new file `app/src/test/java/de/chc/rechnung/belege/bank/BankColumnsTest.kt` (27 cases: 15 headers, 12 for the remembered choice), 3 new cases in
`BankCsvColumnsPhoneTest.kt`. Before the change 15 red (counted before the last six cases were added), now all green. Also held: two payers with the
same day, amount and purpose, one stored = exactly one new; a booked line and one added by hand stay as they are and count; the same file again = 0 new,
no question; a choice made on purpose stays; a CAMT line is not compared with the old choice. Complete runs: Belege 252, 0 failed (192 skipped = look
walks). Kontor 1019, **2 failed**, 29 skipped: `EInvoiceRefusedScreenTest` (wrong thread) and `CustomerDocsDarkTest` (90 s timeout), both known, EXC1; neither
touches the bank. Alone together with the bank tests both were green in 4 of 4 repeats. The complete Kontor run was not repeated.
**Pictures** (TEST data): `docs/testing/look-261224/19-bank-spalten-phone.png` (before, new bank, wrong choice, nothing read, 2×),
`19-bank-spalten-tablet.png` (1.0× and 2×). The old text said „Diese Bank kennt die App noch.“; the „nicht“ was missing.

**Open points for you**
- **Stored lines with the bank's name as payer** stay so, in the review list too. Matching by invoice number and amount works, by name it does not. When two payers
  paid the same amount with the same text on one day and only one is stored, the app cannot know which one it was: the number of new lines is right, the name of the
  new one may be that of the stored payment. A repair of stored names would touch users' data: only with your yes.
- **DKB, outgoing payments:** the payer column holds the user's own name, the shop stands in „Zahlungsempfänger*in“. Yes, the user sees it: „Ausgänge“ shows this
  name on every payment and uses it to find the supplier (`OutgoingUi.kt:228`, `OutgoingMatch.kt:197`), so there the name never helps. Only looked, not built.
- **Old Postbank file:** only „Haben“ is read, money that went out is left out without a word. Before, nothing was read at all.
- Who deliberately chooses „Originalbetrag“ although „Betrag“ exists is asked with every file. The stored choice cannot tell this from the old wrong proposal.
- Column names are still cut in the field („Beguenstigter/Zahlungspflichtige“), on your list.

**Your point 5, pending lines (only looked): yes, they can be stored twice.** A line „Umsatz vorgemerkt“ (DKB: „Vorgemerkt“ in „Status“) is read like any other.
When the booked one comes with the next file and the day or the text has changed, it counts as new; only when both are the same is it known.
Plan: a column named „Info“ or „Status“ whose cell contains „vorgemerkt“ → the line is left out and the result says „2 vorgemerkte Buchungen kommen mit
dem nächsten Auszug.“ No question, no database change. A CAMT file marks them with the status PDNG; I would check that in the same step. Tests: pending
then booked = once; only pending lines = a calm sentence, no question about columns. Waiting for your yes.

## 2026-12-25 04:54 UTC #21 Choice buttons: no text is cut any more (finding 11)
**The first text was cut at the normal text size already:** „Tage nach Rechnung“ (wiederkehrende Rechnung, `RecurringScreens.kt:206`), three buttons in a
row, 95 dp of text in 92 dp, even at the smallest letters. With large text it was many more.

**Now** (`ChoiceRow` in ui-kit, all places at once): a text that does not fit on its line takes a second line; where a word is too wide for that, fewer
buttons share a row. Always measured in bold, as the chosen button shows it, so tapping another one moves nothing. `ToggleGrid` (months) is unchanged.
Name, „ausgewählt“, role and focus frame stay on every button.

**Tests:** new file `app/src/test/java/de/chc/rechnung/look/ChoiceRowFitTest.kt` (8 cases): 7 of 8 red before, 8 of 8 now. Held: at 1.3× and 1.5× the number per
row and the heights stay when you tap; at 1.0× the same places and heights as before, with and without a choice.
**Look walks before and after, all six apps, no failed step new:** at 1.0× the one real difference is „Tage nach Rechnung“. A few other pictures differ
(`b10`, `c09`, `j18`, `j19`, `j23`, `09_kunden_liste`): clock or a list that was still loading, looked at one by one. Cut texts in the Kontor walk, phone at 2×:
137 → 113, long page at 2×: 125 → 97, tablet at 2×: 28 → 15. Extra apps: 77 of 80 layouts identical, the other 3 are „Rechnung aufteilen“ in Einkauf at 2×, repaired by this.
Complete Kontor run, together with #22: 1027, 0 failed (29 skipped).
**Pictures** (before | after, TEST data), `docs/testing/look-261224/`: `20-auswahl-phone-100.png`, `20-auswahl-phone-200.png`, `20-auswahl-tablet-200.png`. Tablet at 1.0× is identical.

**Not repaired by this, seen on the way:** „Seitenbreite/Seitenhöhe (mm)“ in „Neuer Vordruck“ still breaks inside the word at 2×; selection fields still cut their value.

## 2026-12-25 04:54 UTC #22 The notice „Kontor hat gerade nicht geantwortet“ leaves room for the page (finding 13)
**At 2× on a phone the notice took so much that the page was covered.** Now it takes at most half of the height; a longer text scrolls inside,
**„Noch einmal versuchen“ is always in view.** Before: 477 of 740 dp.

What is free at 2× on 360×740 now: **Termine**: week, arrows and view choice completely. **Einkauf**: all tabs; the search field is there, but the button
„Neuer Lieferant“ covers part of it. **Zeiten**: „Neues Projekt“ completely. **Belege**: both tabs. The notice can be read to the end by scrolling.
**1.0× upright: identical to the byte.**

**One decision before you merge, phone held sideways at 1.0×:** there the notice is limited, too, and scrolls already at the normal text size.
Before: `18-hinweis-quer-100-vorher.png`, after: `18-hinweis-quer-100-nachher.png`. If you do not want that: `SHARE_SIDEWAYS = false` in `KontorNoticeCard.kt`, one word.

**Tests:** four new files `NoticeRoomTest.kt` (look package of Termine 6, Einkauf 6, Zeiten 7, Belege 7 cases), with the plain compose rule. Without the change
10 red, now all green. Scanner uses the card without the limit (the notice stands inside its page): 332, 0 failed. Verbund 34, 0 failed.
Complete Kontor run, together with #21: 1027, 0 failed (29 skipped).
Complete runs: Termine 343, Einkauf 501 (with #23 and #24 in it), Belege 259, 0 failed. Zeiten 256: 0 failed in two runs, 1 in two others (`TimeEntryLabelsTest`: „Hinzufügen“ still
off right after typing). **Not caused by this:** without any ui-kit change of mine 3 of 6 complete runs were red with this or a neighbouring test, on a busy machine. Known, EXC1.
**Pictures:** `18-hinweis-phone-200-vorher-nachher.png` (Termine, Einkauf, Zeiten, Belege) and the two above.
**Seen, not touched:** the tab „Kontoauszüge (0)“ breaks inside the word at 2×. At 2× the button „Neuer Lieferant“ lies on the search field.

## 2026-12-25 04:54 UTC #23 Einkauf with large text: postcode and town (e), choice buttons (f)
**e)** At 2× the postcode field showed „0000“ of „00000“. Now postcode and town stand below each other when five digits or a longer town („Mönchengladbach“)
no longer fit beside each other; from about 1.5× on a 360 dp phone. Decided by these samples, never by what is typed, so no field jumps while typing.
**Price in the order: only a test, nothing to repair.** Measured with „12.345,67“: 1.0× 72 dp of text in 116 dp; 1.5× 104 in 272; 2× 126 in 272 (there the field has the full width).
**f)** „Ware/Material“ and „Betriebsausgabe“ were repaired by #21; here only a test that holds it.
One helper for all rows of two in this app, `einkauf/ui/SideBySide.kt`. **The same idea now exists three times:** here, `BesideOrBelow` (`ZeitenScreens.kt`) and
`PostalCodeAndCity` (Scanner, `FieldsScreen.kt`). One in ui-kit would be better; not done, not my task.
**Tests:** new file `einkauf/src/test/java/de/chc/einkauf/look/LargeTextRowsTest.kt` (plain compose rule). 9 cases: before 2 red (town cut at 1.5× and 2×, postcode at 2×), now all green.
Complete Einkauf run with this step alone: 492, 0 failed (384 skipped = look walks).
**Pictures:** `docs/testing/look-261224/21-einkauf-lieferant-phone-200.png` (before | after; the fields „Lieferzeit“ and „Zahlungsziel“ in it belong to #24). 1.0× and the tablet are identical to the pixel at every size.

## 2026-12-25 04:54 UTC #24 Einkauf with large text: the other rows of two (g)
All with the helper from #23. Side by side while no word breaks, otherwise below each other in full width:
„Lieferzeit/Zahlungsziel“ (supplier), „Packeinheit/Menge je Pack“ and „Artikelnummer beim Lieferanten/Lieferzeit“ (source), „Artikel hinzufügen/Freie Position“ (order).
Order list: „Alle“ goes to the next line instead of standing upright letter by letter, the chosen filter still shows. Order card: the state goes below the number when both do not fit.
Stock movements: the quantity goes below the text when the text would break.
**Tests** in `LargeTextRowsTest.kt`: 1.0×, 1.3×, 1.5×, 2×, among them a long order number with „teilweise geliefert“ and every filter tapped. 18 cases with those of #23: before this step 9 red, now all green.
Complete Einkauf run: 501, 0 failed.
**Look walk of the whole app after it:** 1.0× (light and dark) and the tablet at every size identical to the pixel; on the phone at 1.3× to 2× only these screens differ.
**Pictures:** `docs/testing/look-261224/22-einkauf-reihen-phone-200.png` (before | after).

## 2026-12-25 05:29 UTC #25 Bank columns, your #35: the suspected gap was real, repaired (follow-up to `0ac4a6be`)
**1. Yes, payments came in twice.** After the question for the columns only today's proposal was filled in: a name or purpose column chosen by hand was gone. And the reading no longer knew the old choice, so known
payments came in once more under their new name. My tests had missed it. Please merge `0ac4a6be` only together with this commit.
**Now:** the last choice stays filled in and only the wrong date or amount column is changed. Every earlier choice of a bank is kept, and each payment is also compared as it was read with those, in this file and in every later one,
also when the user picks other columns himself. No change of the database: the earlier choices are one more row in `bank_csv_mappings` (header + „|#earlier“); an older app does not look for it, the backup takes it along.

**Tests:** 9 new cases (2 through the real dialog with a tap on „Einlesen“, 7 in `BankColumnsTest.kt`), all counted to the exact number. Before: 5 of the first 6 red. Now 43 of 43. Covered: name and purpose chosen by hand;
another column changed as well; nothing read, closed, tried again; four equal payments, one booked, one ignored, one added by hand, one open: all stay as they are, a fifth is new; another date column; the same file twice more = 0 new.
Overlapping files with equal payments and columns changed at random: 4,294 files read, none wrong; with the repair switched off the same test finds faults at once. A smaller fixed version of it stays in the tests.
Kontor `*Bank*` + `*Guide748Belege*`: 78, 0 failed. Belege complete: 259, 4 failed, 192 skipped (look walks). The four are all `NoticeRoomTest` (mine, from `533165f4`), „not idle in 60 s“: the list clock that EXC1's `8c726aa8` repairs, this computer has been on for 11 hours. With only that line added (not committed): 7 of 7 in 8 s. So `8c726aa8` should be merged before or together with my branch. **Not run:** Kontor complete with this commit; that follows with my next package.

**A payment stored earlier with the wrong amount** (50,00 in dollars instead of 46,10): the right one comes in as new, the wrong one **stays, too**; the user sees both and can put the wrong one on „Ignorieren“. Nothing is
deleted or hidden silently. If it had already been booked with the wrong amount, the right one is offered once more. In practice these are mostly card payments going out. A hint in the app would be a task of its own.

**2. Older Belege app next to the new Kontor: yes, it doubles.** Measured with the code of your branch as it is now, a Volksbank file: old app reads 5 payments, new Kontor the same file with 8 → 3 new, right.
Then the old app reads the same 8 → **3 more, 11 stored instead of 8**. The other way round nothing doubles. Only payments that the new version stored are hit, and only files with the user's own account in every line.
Kontor alone cannot prevent it: the old app compares by itself and sends only lines it takes for new. So: a note „bitte alle Apps aktualisieren“. Your decision.

## 2026-12-25 05:44 UTC #26 Every switch, tick box and choice in the settings has a name for TalkBack (finding 7)
**Before, TalkBack read only „Schalter, aus“, without saying which one.** Now each says its text. **All pictures are identical** (16 full-length ones: settings with and
without Kleinunternehmer, DATEV, consents; phone and tablet, 1.0× and 2×), so none are added.

| Where | Name | Tap area |
|---|---|---|
| E-Rechnung, Abschlagsrechnungen | yes | **new: the whole row** |
| Kleinunternehmer, Preise inkl. USt, Endpreise | yes | only the switch, as today |
| Consents at the first start | yes | the whole row, **as it was already** |
| DATEV: Kontenrahmen, Zahlungen übergeben | yes, „ausgewählt“ too | the whole row, as it was already |
| „Keine Hausnummer“, Feiertage and the like | yes | the whole row, as it was already |
| „Ich habe verstanden: Es sind nur Übungsdaten.“ | yes | as today |

**Stored at once, without „Speichern“:** only the DATEV choices. Everything else in the settings waits for „Speichern“.
**The field in „Umbenennen“** follows as its own commit with a visible label (next mail). An invisible name on a text field can make TalkBack read the name instead of what was typed; Google and Deque
advise against it (support.google.com/accessibility/android/answer/6378120, docs.deque.com, „Edit Text Value“).
New in ui-kit (`Controls.kt`): `toggleRow`, `choiceRow`, `rowControl`, `named`.
**Tests:** new file `app/src/test/java/de/chc/rechnung/look/SwitchNamesTest.kt` (5 cases, 5 red before, 5 green now), among them: a tap on the text of the three tax switches changes nothing. **WIP: the complete Kontor run with this commit is still missing**, it comes next.
**Not tested:** with a real TalkBack; there is no device here. Checked is what the app hands to it.

## 2026-12-25 05:44 UTC #27 „Umbenennen“: the field has the visible label „Neuer Name“
`CatalogOptionsScreen` in `BasisdatenScreen.kt`. New test file `app/src/test/java/de/chc/rechnung/look/RenameFieldLabelTest.kt` (1.0× and 2×): 2 red before, 2 green after; it also checks that the typed text is still told and stored.
After that run I only made each case start with an empty database (the 1.0× picture showed the name the 2× case had stored); not run again yet. **WIP: that and the complete Kontor run are missing.**
**Picture:** `docs/testing/look-261224/23-umbenennen-phone-200.png` (before | after). The 1.0× picture follows with the next run.

**Where I am (a pause may come):** pushed: bank repair `2c606b34`, finding 7, „Neuer Name“, and for EXC1 the test that shows the double record in `983af234` (`docs/testing/exc2-checks/RecordTwiceAfterKillTest.kt`).
**Running:** attempts to break the list import at `9753195e`. **Next:** 1. EXM's `BankAskedAgainTest` against the repair, 2. complete Kontor run for `2c606b34` and the two commits after it, 3. list import again once `a9de9975` is repaired, 4. pending bank lines.

## 2026-12-25 05:56 UTC #28 Bank repair: EXM's independent test is green · list import checked · where I am
**Bank (`2c606b34`):** EXM's `BankAskedAgainTest` (written before my repair, through the page) without any change: 6 of 6; before the repair payments doubled in 5 of its cases. Now part of the tests.
**„Neuer Name“ (#27):** the test with an empty database per case is green, 2 of 2. Picture for 1.0×: `docs/testing/look-261224/23-umbenennen-phone-100.png`.
**List import of slot 3 at `9753195e`: not yet.** The same file twice doubles an invoice when an unreadable line stands before an equal readable one; and the number column chosen only the second time doubles every line.
Test: `docs/testing/exc2-checks/ListImportTwiceTest.kt`, details went to EXM. `26dbe149` is fine by reading.
**`983af234`: not yet** (record stored twice when the app is ended while saving), test in the same folder.
**Running:** complete Kontor run for everything up to `df345e02`. **Next after a pause:** read its result (run it again if it is gone), take „WIP“ off #26 and #27, then the list import again once it is repaired, then the pending bank lines.

## 2026-12-25 06:31 UTC #29 Missed answers in Belege repaired, „vorgemerkt“, where I am
**1. A missed answer in the Belege app (EXC1's finding), repaired in `e583fd5e`.** „No answer from Kontor“ for the remembered columns was taken for „no earlier choice“, and every known payment came in once more (3 became 6). Now the import stops with the known sentence and nothing is stored or overwritten. EXC1's test taken over; mine: all four cases, each tried again with an answer = 3 payments and both choices still stored. Before: 2 of 4 red, now green; the bank tests of Belege 12 of 12.

**2. The same look at the other reads of Belege: two more, repaired in `75b74a3f`.** (a) A receipt split over 19 % and 7 % opened as a plain one when the answer for its parts was missed; saving just a note then removed the split. Now the page says that Kontor did not answer, and the receipt comes whole after „Noch einmal versuchen“. (b) Unfinished input for a stored receipt was thrown away for good after one missed answer. Now it is kept; only a receipt that is really gone lets it go. Tests: 2 of 2 red before, now green, neighbours 8 of 8.
Seen by reading, not repaired: „Übungsbelege löschen“ in the Belege app says „0 Übungsbelege gelöscht.“ when Kontor does not answer, and an answer missed in between is caught by nobody. TEST data only, so later.

**3. „Vorgemerkt“, `0777fa2e`.** Payments the bank has only noted down are left out (CSV: a column Info, Status, Umsatzstatus or Buchungsstatus that says „vorgemerkt“; CAMT: PDNG, older and newer version). The result adds „2 vorgemerkte Buchungen kommen mit dem nächsten Auszug.“ Only such lines in the file: a calm sentence, no question about columns. Noted down first and booked later = one payment. 8 new tests, all bank tests of Kontor 56 of 56. No pictures: only a sentence longer.

**4. „One tap, one record“ (EXC3) checked:** good to merge, told EXM; the test is `docs/testing/exc2-checks/BreakOneTapTest.kt`.

**Known limit, please one line:** of two payments alike on one day, the older one stored without its text, the text of the wrong one can remain. The number and the amounts are right.

**Running:** complete Kontor run of `df345e02` (#26, #27 stay WIP until it is through), second check of the list import `829ee670`. **Next:** complete Belege run with 1 to 3. **Not tested yet:** the complete runs of Kontor and Belege with 1 to 3.

## 2026-12-25 06:50 UTC #30 Checked: list import and hours
**List import (`829ee670`): good to merge.** 150 random growing files with the number column on and off, 40 stopped imports, ticked doubles, two customers of one name: always the right number and sum. Test: `docs/testing/exc2-checks/ListImportTwiceTest.kt` (one page case waits for a newer wording now, not run again since).
**Hours (`eec8a4b3`): one save never makes two equal creating calls.** A crew goes in one call; crew of 4 after a lost answer = 480 minutes once; crew over the order's 8 hours = 900 minutes, 480 with the order; ten equal entries on purpose = 600. Two gaps after a lost answer, details with EXM, test: `docs/testing/exc2-checks/HoursBreakTest.kt`.
**Running:** complete Kontor run of `df345e02`, about 380 of 557 classes. **Next:** its result, then the Scanner row with two price columns, then CAMT INFO and FUTR. Still missing: complete Belege run for #29.

## 2026-12-25 06:51 UTC #31 Scanner row repaired, CAMT INFO and FUTR left as they are
**Scanner, price list with two prices (`43683b31`):** a row that lost its net price took the gross price for the net one. Now a row with a missing cell must have an amount in every price column, otherwise it is named as not read. Test: each of the two prices of each row left out once, two kinds of titles and none; red before, `FieldsTest` 36 of 36 now. Not run: the complete Scanner suite, slot 3's 2,335 damaged rows.
**CAMT INFO and FUTR: nothing changed.** I could not read a definition: the bank and standard documents are not reachable from here. From memory, not confirmed: INFO is told for information only, without a booking; FUTR is on the bank's books with a later value date, so it is not clear whether the same payment comes again as booked. Left out wrongly, a payment would be missing without coming back.
**For the list after 771:** Scanner, a price list with the titles EK and VK: the app proposes the EK column as the price, because a guessed column goes before the title of the next one. It is only a proposal and can be changed on the page.
**Running:** complete Kontor run of `df345e02`, about 415 of 557 classes. **After it:** WIP off #26 and #27 if green. **Then, only with EXM's word:** complete Belege and Scanner runs for #29 and this mail.

## 2026-12-25 07:06 UTC #32 Complete Kontor run green: #26 and #27 are no longer WIP
Complete Kontor run of `df345e02` (bank repair `2c606b34`, names of the switches `a5a17c7`, „Neuer Name“ `1383afc`), with EXM's `BankAskedAgainTest`: **1049 tests, 0 failed, 29 skipped**, 70 minutes.
Run with the clock line of `8c726aa8` (this computer has been up for more than 11 hours), which is not on this branch: please merge it before or with it.
**Not in this run:** everything after `df345e02`, so „vorgemerkt“ `0777fa2e`, Belege `e583fd5e` and `75b74a3f`, Scanner `43683b31`. They are covered by EXM's complete run of the larger trial version.
**Next:** nothing new; the check of the `RequestKeys` repair when EXM says so.

## 2026-12-25 07:16 UTC #33 Repair of the remembered answers (`d285794e`) checked: good to merge
11 attempts against Kontor's real handlers, 10 right, EXC1's own 11 tests green. My case from #30: 120 minutes, not 0. Test: `docs/testing/exc2-checks/RememberedAnswerBreakTest.kt`.
**One rare case left, for the known limits:** 10 hours over an order of 8 are split into 8 and 2; the answer was lost; the user deletes only the 8 and saves the kept input again: the 2 stay and all 10 come, 12 hours. All of them can be seen in the list. Before this repair only the 2 remained.
**Not tried:** through the pages, a killed app, Einkauf and Termine beyond EXC1's own tests.
**Next:** nothing, rest until EXM calls.

## 2026-12-25 08:09 UTC #34 Large data (#45, 2), first figures: smaller version (`5f01db98`); the larger one follows
**Data:** 5,000 invoices (14,930 lines), 1,626 contacts, 3,000 receipts, 4,750 payments, 20,000 bank lines, 10,000 hours; one customer with 1,602 invoices for the pages. Database 11 MB.
**Nothing lost, nothing doubled, everything ends.** Restored twice after emptying hours and appointments: 14 tables and 3 sums exactly as before.

| | first time | again | memory, at most |
|---|---|---|---|
| Start page | 1.7 s | 0.7 s | 112 MB |
| Invoice list | 0.8 s | 0.5 s | 103 MB |
| Open items | 0.4 s | 0.4 s | 52 MB |
| Customer list | 0.3 s | 0.1 s | 32 MB |
| Page of the customer with 1,602 invoices | 0.8 s | 0.6 s | 72 MB |
| Export for the tax adviser, one year, no PDFs | 3.2 s | 1.6 s (other year) | 99 MB |
| Backup without / with password (4.9 MB file) | 3.0 s / 3.4 s | | 381 / 195 MB |
| Restore without / with password | 2.6 s / 3.0 s | | 179 / 474 MB |

**Read with care:** a server, not a phone; a phone is slower, by how much I do not know. Memory counts what is already free to be cleared, so the true need is lower. Memory of the pages is from an earlier run.
**For the list after 771:** the start page asks the database once per finished invoice for its payments (5,000 questions), the customer page of the large customer also seems to ask one by one. No fault, but the first to get slow on an old phone.
**Not measured:** cold start of the app, search in the list, export with PDFs, receipt photos in the backup, a phone with little memory (`BackupSizeLoadTest` does the last two; I run it with the larger version if you agree).
Test: `docs/testing/exc2-checks/LargePagesTest.kt`; also run: `TenYearLoadTest`, green.

## 2026-12-25 09:30 UTC #35 For 772: the start page asks once for all payments · single Kontor tests in 20 seconds instead of 7 minutes
**Please not into 771.** `HomeSummary.kt`, three lines; nothing visible changes.
- **Same result:** `HomeSummaryPaymentsTest` compares every sum, line and order (part payments, several parts, a reversed payment and one of two reversed, too much paid, one cent open, reminder running and run out, cancelled with a payment, draft, last year): green with the old and the new code. And 5,000 invoices with random payments on three dates: the whole summary the same to the last character.
- **Questions to the database:** 23 invoices: 23 for payments before, 1 now, and no more with more invoices (`HomeSummaryQuestionsTest`, red before). **Time with 5,000 invoices:** 0.50 s before, 0.17 s now.
- Neighbours green: `RemindersTest`, `Round072Test`, `GuideHomeTest`. No complete run, not tried on a phone.
- **Same pattern elsewhere, not touched:** summaries in the customer list (`CustomerBilling`), export for the tax adviser, readable copy in the backup, open hours over projects with an order.
**For all slots:** `--tests` starts a process of its own for every test class of Kontor, also for those left out; that is where the 7 minutes went. `docs/testing/exc2-checks/only.gradle` hands over only the named classes: `ONLY='HomeSummary*,RemindersTest*' ./gradlew -I docs/testing/exc2-checks/only.gradle :app:testGeneralDebugUnitTest --rerun` (names of classes, `*` at the end). Not for complete runs.
**Next:** hours taken by the order between look and save; the larger version comes first when it is there.

## 2026-12-25 09:37 UTC #36 For 772: hours the order takes between look and save count once · ready, waits for the larger version
**Please not into 771.** `docs/testing/exc2-checks/SeenEntry.patch.txt`, on `e6c0531b` (slot 1). My branch lacks the newer parts it stands on; I put it on the larger version when that is there.
- **Cause:** the Zeiten app reads an entry and stores it with a second call. If Kontor splits it in between, the app writes the old full length over it, and the part split off counts twice.
- **Forced before every single call of a change (18 moments), old code:** note changed 720 instead of 600 minutes, new length 780 instead of 660, both apps matching at the same time 720. And one more: **hours billed in Kontor in between became open again**, so they could be billed twice.
- **Repair:** the app sends along what it has read; Kontor compares in the same step in which it stores. Different: nothing is stored, the app reads again and repeats, up to three times, and only if it has stored nothing yet. Then the usual „Das hat gerade nicht geklappt. Bitte versuchen Sie es noch einmal.“ Nothing visible changes, no new sentence, no change in the database.
- **Mixed versions:** an older Kontor ignores it, an older Zeiten app sends nothing; both work as before, without the protection. The older Kontor is tried.
- **Tests:** `BetweenLookAndSaveTest` 6 (5 red before), `SeenEntryKontorTest` 3 against Kontor's real code, Kontor's hours tests 20, Zeiten complete 279 (176 look walks skipped as always), all green.
- **Not covered:** a project billed from the Zeiten app while Kontor changes the length of an open hour in that very moment: the draft would carry the older length (read from the code, not tried). Two real phones not tried.
**For slot 3:** the second check, please.
**`only.gradle`:** a name that fits no test now fails the build (tried).

## 2026-12-25 09:38 UTC #37 Correction to #36: `only.gradle`
In `1a566963` a name that fits no test still ended with "successful", although I had written that it was tried. Now it fails the build: tried with a wrong name, a right one, and a wrong one straight after a right one. Please take the file from this commit.

## 2026-12-25 09:49 UTC #38 „Erledigt“ in Termine with a delivered order (`eac4cf95`) checked: good to merge
Order of 3 pieces for 300 €, stock 50, against Kontor's real code; `docs/testing/exc2-checks/DoneWithOrderBreakTest.kt`, 10 of 10 green, and EXC1's own tests.
- **Stopped at each of its 5 writes:** nothing at all is different, the repeat does everything. Without the repair my test is red at write 4.
- **Tapped twice, answer lost and tapped again, six at the same moment, confirmed in Kontor at the same moment:** 1 draft over 300 €, order delivered once, stock 47.
- **Delivered in Kontor before:** Kontor's day stays, 1 draft. **Invoice already issued:** untouched. **Order deleted or cancelled:** refused with a clear sentence, 0 drafts, stock 50, appointment still planned.
- **One day of a series:** only that day is done; a second day makes no second draft and takes no stock again. **Without an order:** only the appointment. **Back to planned and done again:** still 1 draft.
- **Older Termine app:** the request has not changed; tried with only the old fields, 1 draft, stock 47. New app with an older Kontor: from reading only, the half state stays possible as today.
**Seen, not a fault of this commit:** a second day of the same series with „Datum übernehmen“ moves the draft's date to that day (29.12.), while the order stays delivered on the first (22.12.). The user is asked for it. For the list.
**Not tried:** through the pages, the app really killed.

## 2026-12-25 10:03 UTC #39 For 772: slot 3's bank patch (`387d5521`) checked: good, no payment ever missing
On my branch (same bank code as the larger version should have). `docs/testing/exc2-checks/BankTruthTest.kt`: random bank days whose real payments are known, written as CSV and CAMT as banks do (name cut, capitals, umlauts, bank's marks, broken or cut text, no IBAN, no reference), files up to noon and up to the evening, overlapping days, in any order, two of them read again. Few payers, amounts and texts, so nearly everything looks alike. After every file number, sum, payer and text compared with the truth.

| 2,100 rounds, 8,364 files | missing | too many, with the patch | too many, today |
|---|---|---|---|
| 1,300 rounds of single payments | **0** | 302 | 848 |
| 800 rounds with collective bookings, days with a sum too high | **0** | 31 | 189 |

- **Nothing swallowed,** also not hidden behind a double of the same amount. The same words in both files: 0 doubles of single payments.
- **Doubles that stay:** mostly payments without a name whose text carries the bank's marks, and texts cut in the middle of a word. My data is much worse than real files, so the numbers only compare old and new. In doubt both stay, as wanted.
- **The known limit is real and shown:** a file that holds only the second of two equal payments: taken for the first, listed under „Schon vorhanden“; added by hand it stays, and both files again bring nothing more.
- Slot 3's own tests and the neighbours: green (16 with mine).
- A round ends at its first double, so today's code read fewer files; its numbers are rather too low.
**Not checked:** real files of a bank, the page, the Belege app, and whether INFO and FUTR may be left out (waits for the ISO text).

## 2026-12-25 10:58 UTC #40 Large data on the larger version: every number equal, nothing noticeably slower · hours protection on top of it (772)
**1. Large data, `5cee7580` next to `5f01db98`,** same test, one after the other. 14 tables and 3 sums are the same in both and after both restores, now to the cent. (Correction to #34: SQLite had given me the sums with six digits only, so "identical" was said with less behind it than it sounded.)

| Seconds | smaller | larger |
|---|---|---|
| Start page first / again | 1.7 / 0.8 | 1.9 / 0.8 |
| Invoice list first / again | 1.0 / 0.5 | 0.8 / 0.6 |
| Open items first / again | 0.3 / 0.3 | 0.5 / 0.3 |
| Customer list first / again · search one | 0.3 / 0.2 · 0.3 | 0.4 / 0.2 · 0.3 |
| Customer with 1,602 invoices first / again | 0.8 / 0.7 | 0.9 / 0.6 |
| Export of one year, without PDFs | 3.2 | 3.2 |
| Backup without / with password | 2.7 / 3.2 | 2.6 / 3.4 |
| Restore without / with password | 2.6 / 3.1 | 2.7 / 2.9 |
| Bank file, 3,000 payments: CAMT / CSV | 1.9 / 1.1 | 1.8 / 1.1 |
| List with 2,000 customers / 2,000 old invoices | 1.1 / **168** | 1.3 / **166** |

Open items: 0.34 -> 0.49 s at the first opening, 0.33 -> 0.31 again; in an earlier run 0.38, so it is scatter. Memory alike (at most 381 MB more, backup). Bank files and lists read a second time brought nothing new, sums right.
`BackupSizeLoadTest` on the larger version: backup and both restores work up to 800 MB of receipts with 200 MB of free memory, also with ten years of records and password. Not run on the smaller one: nothing left to compare.
**Not measured:** export with PDFs (the test environment refuses to draw them), cold start, phones.

**For the list after 771, both old:**
- Old invoices from a list: 83 ms a line, 2,000 lines take almost three minutes. `ImportedInvoices.kt:122` reads all invoices for every line, the import also all customers. All right at the end, only slow.
- Export for the tax adviser: an invoice whose PDF cannot be made is left out and I find no place that says so (`renderPdf … ?: continue` in `TaxAdvisorExport.writeZip`; it happened with all 41 in my test). The lists in the file are complete. From the code, not tried on the page.

**2. SeenEntry (772) is a commit now: `507564ee`,** on top of the merged larger version; the start page change is below it. Only for my branch, not for 771. Hours tests in Kontor, both home tests and neighbours: 94 green. Zeiten complete: 281, 0 red, 176 skipped (the picture walks, as always). Without the change 5 of its 6 tests are red on this version, too. Its patch file is out of date by this commit.
**Not covered:** Kontor changes an open hour while Zeiten bills the project; two real phones; no complete Kontor run of this branch.
**Merge:** the only conflicts were six test files (the common rule); I took those of the larger version.

## 2026-12-25 11:58 UTC #41 For 772: old list 70 times faster · export names missing PDFs · deleted hours are said to be deleted
**1. `84479a17`, list of old invoices.** 2,000 lines on top of 5,000 invoices: 176 s before, 2.5 s now. 2,300 imported invoices with customer and payment compared line by line between old and new code (among them 300 with equal numbers and 150 new customers, all ticked): identical. The number is asked for singly each time; a customer found before is looked up again, and for one not found all are read again, so nobody is created twice. Still about 40 ms for each NEW customer. `OldInvoiceListTest`, 3 tests: equal lines, second import, renamed customer; the one that counts questions was red (40 instead of 0). Neighbours with the stop in the middle: green.

**2. `d71c46d7`, export for the tax adviser.** Sentence as ordered, on the page and in `Liesmich.txt` (first lines, box empty). Also when the scan of an old invoice is gone. The lists are byte for byte the same with and without missing PDFs. **Found in the pictures:** everything the page says after the export, "Gespeichert" and failures too, was below the screen's edge in all four sizes; it now comes into view. `ExportMissingPdfTest`, `ExportMissingPdfScreenTest`: 6 green, the page test red before. Pictures: `docs/testing/export-261225/`.
- With „Per E-Mail senden“ the sentence is there when the user comes back from the mail app, not before.
- For the scan of an old invoice „PDF-Datei“ is not quite right when it was a photo. Left as ordered.
- **Can be missing silently, too (by reading, not built):** received e-invoices, receipts and bank statements. Each is skipped when its file is gone; `Eingangsrechnungen.csv` and `Belege.csv` still name it.
- „Als Datei speichern“ breaks inside the word at 200 % on the phone, before and after: two buttons side by side, EXC1's subject.

**3. `1e13b4f8`, slot 3's patch 20.** Taken as it is, with `TwoAtOnceTest` (1 of 5 red before). My worry was that Kontor's real database would take back the deleting; it does not, `DeleteCoveredHoursKontorTest` (new, same result before and after). Zeiten complete 286, 0 red, 176 skipped; hours tests in Kontor 64, 0 red.
- **`TwoAtOnceTest` was red once in my complete run (120 minutes too many). Not the app:** the test's stand-in for Kontor looked and wrote in two steps, the real Kontor does it in one transaction. Shown by letting Kontor change the hours exactly in between: 720 instead of 600 with the old stand-in, right with the repaired one (`FakeKontor.kt`).
**Not tested:** no complete Kontor run of this branch.

## 2026-12-25 12:52 UTC #42 Patch 21 in · #54 points 1 and 3 done
**1. `2f02c00a`, old invoice list, slot 3's patch 21: my mistake in `84479a17`, repaired.** An invoice could land on another customer when the list had just created one whose name is also another customer's number. Its tests: 2 of 4 red before, list tests and neighbours 24, 0 failed now.

**2. `ebc28aec`, #54 point 1: a new position keeps the page.** Reproduced in offer, invoice and order, phone and tablet, 1.0x and 2x: after the second article the page was back at the first amount. Now it shows the new position, its amount has the cursor and the 1 is selected; typing overwrites it.
- `NewPositionScreenTest` (new file): 12 of 12 red before, 12 green now. It also goes back to the first position and changes it: the page stays there.
- With the neighbours of the three editors and the keyboard tests: 34, 0 failed.
- Pictures before | after, all looked at: `docs/testing/position-261225/` (offer).
- The first article from the catalogue gets the cursor too, so the keyboard will open after each pick. That follows from the order; please have a look on a real device.
- „Frei“ is unchanged: no list opens there. I have not tried whether its new position comes into view.
- At 2x the test environment never reports the page's window as active, so there the app's wait of at most half a second is what the test sees. How it goes with the real keyboard only a device can show.

**3. `2983f959`, #54 point 3:** „Dieser Vorgang lässt sich nicht rückgängig machen“ in all apps. Guide743/744 14, Termine 17, 0 failed; Belege compiled only. **No pictures made for this one**, at 200 % the longer sentence is not looked at.
- The test cases of the test site still quote the old sentence: `tools/testprotokoll/faelle-quelle.json`, lines 877, 917, 941 and 1450, and the file made from it. Not touched.

**Seen in the pictures, older, not touched (2x, phone):** the switch „Abweichende Lieferadresse“ is cut off at the right edge in the offer; the note „Keine Umsatzsteuer – Kleinunternehmer …“ breaks inside the words; the label „Preis je Einheit“ runs into the field above.

**Not run:** a complete Kontor run of this branch. I rest now until a new job comes.

## 2026-12-25 14:32 UTC #43 M's #69: the field „vorher“ for 82 cases
**`a31aaf49`, only `tools/testprotokoll/faelle-quelle.json`, made from `1254b4c0` on claude/exm.** Please take the whole file while yours is unchanged there. On my branch its new pictures are missing, so `build.py` runs only on yours: there it accepts the field, 228 cases, 0 new numbers. No other test was needed or run.

**Filled:** extra apps, calendar, bank files, receipts in Kontor, backup (with TF 216 to 219), TF 04/05/06. What stood in the text and is now in the field is taken out of the text. Every picture and download link is still there.
- **Cases before, seven in all, one each:** 05←04, 06←05, 36←12, 138←130, 155←127, 156←157, 207←180. Longest chain two, no circle.
- **TF 161:** says the phone calendar is off at first; new step 1 (save an appointment: nothing in the phone calendar, no question). The old steps are now 2 to 5.
- **TF 163, 212:** calendar only „wenn … auf „immer“ eingeschaltet“. With „fragen“ the app does not bring a day back into the phone calendar (read in `5cee7580`); the old sentence promised it.
- **TF 162** has no calendar part, only reminders; nothing to change there.

**For M's display:** the values are plain text (`&`, not `&amp;`), so they must be escaped. `apps` uses the site's own names and may contain `kontor`. The line „App:“ stays in the text, so the app of a case is named there and in the box.
- Old minimum versions („ab Build 764“) are gone from the texts; the page „Zusatz-Apps: Installation“ names the versions, but still those of 770.

**Added by me, not in the old texts:** the case before in TF 36, 138, 155 and 156; small hints such as „Ein TEST-Lieferant“ (TF 183) or a signed-in cloud app (TF 77). Taken from the steps of the case, not tried on a device.

**Looks wrong, not changed:**
- **TF 120 and TF 126, steps 1 and 2:** „Belege aus Kontor übernehmen“ no longer exists in `5cee7580`. A tester cannot do them. TF 121 needs TF 120. Suggestion: set 120 inactive, rewrite the start of 121 and 126. 120 and 121 therefore have no field.
- **TF 133** has `retired` 763 but not `active: false`, so the site still shows it as active; it contradicts TF 150.
- **TF 167, step 2** promises a reminder; reminders are off at first, like the calendar.

## 2026-12-25 16:19 UTC #44 `Guide744PhoneTest` red once: cause found, only the test
**`e3553796`, test code only** (`GuideHarness.kt`, new `GuideHarnessWaitTest.kt`). The app is not at fault: at the red moment „Neuer Kunde“ is open and complete, with the field „Name“ (texts and picture).

**Cause:** the harness waited on one node collection. The test library keeps the ids of the first look (`nodeIds` in `SemanticsNodeInteractionCollection`, ui-test 1.7.2). If that look comes before the customer number has been read from the database, the list stays empty for ever. A new look finds the field at once. Every `text()`, `desc()`, `field()`, `rail()` and `goTo()` had this, so other rare „no node found“ after 90 s can have the same cause.

**Now:** every look asks anew. A wait that runs out names all texts per window, the picture file and the database threads.

**Runs, on `0fa582ba`:**
- The test alone, also under load: 0 red in 80 runs there and on `5cee7580`. It needs the other tests of the class before it in the same process, and several processes at once.
- With them, three processes side by side: 19 of 207 customer runs red, and none of the 441 other tests.
- Same mix, last 93 runs: 10 red before, 0 of 93 after the repair.
- `GuideHarnessWaitTest`: 4 of 4 red with the old harness, 4 green with the new one.
- Neighbours (Guide74*, new position, customer page, outgoing payments, orders, Round769Stage*, GuideT01) with the repair: 59, 0 failed.

**Provoked on purpose:** with all database threads busy the page shows its title and stays empty, and fills as soon as they are free. With a write held elsewhere it opens normally. Tapping „+“ at ten moments of the page change: opened every time.

**Correction to my message:** I wrote „36 customer runs per JVM mix“; it is 93 customer runs in the 192 tests.

**Not run:** a complete Kontor run, and these tests on my own branch (they ran on `0fa582ba` with the two files; `GuideHarness.kt` was the same there). In the other test files I searched for the same mistake by script and found none; that is no proof.

## 2026-12-25 16:44 UTC #45 Backup for 772: the plan, no code
**`docs/testing/backup-261225/plan.md`**, read and partly measured in `fb6ce78`. It answers your points 1 to 5; six decisions for M stand at the end, each with my advice.

**What M's orders did not know yet:**
- **Leaving out the log is not enough.** Every app start changes the bytes of the database (triggers are made anew), and so does refreshing the receipts of the extra app. The comparison has to look at the rows.
- **With a clock that was ahead, the backup just written is deleted at once** and Kontor says „Gesichert“. Rare, old, also in 770 and 771. D6: my advice is 772, first commit.
- **Once „unchanged“ works, a missing file would no longer be noticed.** So Kontor must look whether the last backup is still there.
- Two backups by hand in the same minute have the same name; the second replaces the first.

**Runs:** one throwaway measuring test on `fb6ce78`, not committed. **Not measured:** folder and cloud as target, hours from the extra app, ten years of data, a real phone.

**Next:** EXC3's check of the plan, M's answers, then the tests first.

## 2026-12-25 16:52 UTC #46 Backup lost after the clock was put back: repaired, for 771 if M says yes
**`8c8803ce`, only `BackupService.kt` and the new `BackupWrongClockTest.kt`.** Built and tested on `3f36f98d`, applies there; also run on my branch.

**What happened before, each shown by a test through the real backup run:**
| Target | Copies with a later time on the phone | Result before |
|---|---|---|
| none | five | new copy deleted at once, Kontor says „Gesichert“ |
| one file | five | **the good file at the target has 0 bytes**; message „Lokale Kopie wurde gespeichert“, but it is not there |
| folder | five | nothing new in the folder |
| folder with ten later-dated files | none | new file deleted at once |
| safety copy before a restore | three | deleted, the restore goes on |

No wrong clock is needed: in autumn five backups by hand between 2:10 and 2:50 and the next one at 2:05 again are enough. The last row was not in the order; it is the same line of code.

**Now:** the copy just written counts as the newest. The copy is opened before the target is touched.

**Runs on `3f36f98d`:** new test 14: 10 red before (the four with a right clock green), 14 green now. The old and the new rule keep the same files in 2,000 random lists with a right clock. Backup, restore, practice data, handover: 61, 0 failed, 1 skipped (`BackupSizeLoadTest`, as always without its switch). On my branch: 16, 0 failed.

**Not tested:** a real phone, a real cloud (the target is a stand-in in the test), a complete Kontor run.

**Left for 772, not repaired:**
- With later-dated copies there, yesterday's right copy goes today, because the wrong ones still count as newer.
- The list on the page sorts by the file's own time, not by the name.
- If writing to a single file breaks off half way (storage, connection), the target holds half a file and the good one is gone. This needs no wrong clock.
- Two backups in the same minute have the same name.

## 2026-12-25 17:00 UTC #47 Row 19: the narrow gap from the second check is closed
`6a6436ae`, to be taken after `8c8803ce`: one line in `writeToTarget` and one test, `folderAddressChanges` in `BackupWrongClockTest`.

Runs on `8c8803ce` plus this change: the new case red before (1 of 15), then 15 of 15 green, and the 9 of the second check green. Not run again: the 61 neighbours.

**Still open, very rare:** the storage changes the address **and** gives the file another name than the one asked for. Then the new file is not recognised, and the old rule applies. By reading, not tested.

## 2026-12-25 22:41 UTC #48 772, topic 3: the red tests of the backup plan · 771 merged into my branch
**771 is merged into `claude/exc2`.** One conflict, `faelle-quelle.json`: your version taken as a whole, it is the later one of mine.

**`13d90e1d`, `docs/testing/backup-261225/BackupRedTest.kt`,** no app code. It lies outside the source tree so that no branch with it turns red; its head says how to run it. Each repair moves its cases into the source tree. Run on the merged state, all red for the reason they were written for:

| Case | Result on 771 |
|---|---|
| Two backups by hand in the same minute, a customer added in between | 1 file instead of 2; the first state is gone |
| Three evenings, then five by hand | the three evenings are gone |
| Second run without a change | „Done“ instead of „Unchanged“ |
| The same after the app was closed in between | the same |
| The one file at the target: writing breaks off once, half way | half a file at the target, it cannot be opened; Kontor reports the failure |

In the same run `BackupWrongClockTest`: 15 of 15 green on 771.

**Last case, for the plan:** the test only asks that a whole backup lies at the target afterwards. A cloud that stays away cannot be helped that way: whatever we write back needs the same connection. I will add a proposal to the plan with the answers to D1 to D5.
**Not tested:** a real cloud; closing the app is played by opening the database again.

## 2026-12-25 22:43 UTC #49 For #88 C: the same record changed in two places, what happens today
**`82e26fc3`, `docs/testing/two-places-261225/list.md`** (one page, no app code) and the test that shows it.

1. **Two devices exchange nothing today.** „The main device asks“ has nothing to build on yet: no way to send, no record numbers that fit together.
2. **On one phone the last save wins, with the whole record,** as soon as a form was open while the record was saved elsewhere. Untouched fields go back to their old value, nobody is told. Old, not new in 771.
3. **Three cases weigh most, all tested with the real code:**
   - **Order:** Termine sets „geliefert“ while the order is open in Kontor. Text and quantity typed there are gone, the save counts as successful.
   - **Receipt:** a corrected amount goes back to the old one (99,00 € → 10,00 €).
   - **Receipt and hours:** deleted ones come back.

**My advice, please decide:** the order's sentence and „deleted stays deleted“ are small and do not depend on the plan, so they could come first in 772. They touch `OrderRepository`, `OrderEditorScreen`, `BelegeDaoCalls`, `ZeitenDaoCalls`; the order belongs near A4 of #88, same form.

**Run:** one test, it prints and checks nothing, on 771 merged into my branch. **Not tested:** two apps open side by side on a real phone, purchase orders, handing back old data (read only).

## 2026-12-25 22:44 UTC #50 Backup plan: D1 to D6 taken in, answer to your question about half a file
`ffd07d13`, only `docs/testing/backup-261225/plan.md`. No code.

- **D2, the most it can be:** 14 files in the folder instead of 10.
- **Half a file at a single-file target:** Kontor may write only this one file, so it cannot write beside it and rename. It concerns Google Drive, Dropbox and „Andere Cloud-App“. With weekly backups the half file can stay for a week, because a failed run is only repeated at the next planned time.
- **Advice for 772:** tell the cloud app that writing failed, try once more at once, then again after some hours. None of it is certain, but all are small and nothing changes on the screen.
- **Full protection** is only two files in turn, which the user would have to choose. I would decide that after a test with a real cloud.

**Please decide:** the three small steps, yes or no? By reading only: how Drive and Dropbox behave when writing breaks off is not known to me.

## 2026-12-25 22:48 UTC #51 772, topic 3: two backups in the same minute (D6) · „Rückgängig“ and deleted records
**`118aea53`, only `BackupService.kt` and the new `BackupSameMinuteTest.kt`.** The second backup in a minute gets `_2`, on the phone and in the folder. The number goes after the last one given, never into a gap.

- **Runs:** new test 4 of 4 red without the change, green with it. Backup, restore, practice data and handover: 66 in all, 0 failed, 1 skipped (`BackupSizeLoadTest`, as always). The case is gone from `BackupRedTest`, four are left there.
- **Sorting** now puts `_10` after `_2`. Every other name sorts as before.
- **Older Kontor:** it finds, names and keeps files with `_2` as its own (its old rule played in the test, no old version installed). Only from the tenth copy in one minute on it would sort wrongly.
- **Not covered:** „Sichern und teilen …“ still uses the plain name; that file goes to another app and replaces no backup of ours.
- **To see, not changed:** the list on the page shows two such copies with the same time and title.
- Not tested: real phone, complete Kontor run.

**„Rückgängig“ after deleting a receipt or an hour does not exist** (searched in Kontor, Belege and Zeiten; „Rückgängig“ is there for order steps, payments, matches and invoice positions). So „deleted stays deleted“ breaks nothing. If it comes later, it needs a call of its own („bring back“) instead of the normal save, then the two can always be told apart. For receipts also the photo: it is deleted at once today.

**Half a file at a single-file target:** the half page is in `plan.md` and in mail #50.

## 2026-12-25 23:40 UTC #52 „Frei“ and the cursor in a foreign amount · one more fault of this kind, also older
**`69dc8058`**, on top of `ebc28aec`: `LineEditorRows.kt`, the three editors, new `PositionCursorScreenTest.kt`. Visible change, for the run after the one going now.

| Way | Before | Now |
|---|---|---|
| „Frei“ | new card out of sight, cursor in another amount | card shown, cursor in „Beschreibung“, nothing selected |
| **Position removed while the cursor is in its amount** | **cursor in the amount of the next position** | cursor nowhere |
| **An earlier position removed** | **cursor slips one position on** | stays in its own |
| „Rückgängig“ | slips as well | stays in its own |
| „Betrag aus Angebot berechnen …“ (invoice) | new one out of sight, cursor in another amount | first new one shown, cursor nowhere |

The bold two are new finds: whoever typed on after removing changed a neighbour's amount. Typed text is only at risk when typing on; stored documents are not changed by this.

- **Other ways:** duplicating, template, hours and delivery note add no position to an open page; they open a new one, without a cursor.
- **Tests:** 40 new (phone and tablet, 1.0x and 2x, nine positions): 40 red before, 40 green. With „Frei“ the nine stored positions are compared before and after: the same. My 12 and slot 3's 48 for `ebc28aec`: 0 failed. Around it 128: 0 failed, 16 skipped (picture tests that need a folder).
- **For the check:** the `key(line.uiKey)` must stand directly in the loop. My first version had it inside the `if` in the offer; every card was then built anew and the cursor was lost. A test caught it.
- **Pictures, before and after, 1.0x and 2x:** `docs/testing/position-261226/`.
- **Not tested:** real phone and keyboard, complete run, merge with 772.

## 2026-12-25 23:45 UTC #53 Second check of `1c60fab8` (a form only opened is no unfinished input): good · two older faults next to it
**Bottom line:** no way found in which real input is lost or goes silently because of this commit. Two older faults of the same kind are in 771, too; the first loses typed input.

**1. Tried with the real eight forms** (test in `docs/testing/check-261226-unfinished/`, phone)
| Case | Result |
|---|---|
| Each of 110 values changed alone (for the receipt also only category, rate, payment way or date) | all kept, none goes silently |
| Each one put back | file gone again. Before the commit the receipt stayed |
| Files written by the code before the commit, all eight types | all offered, opened, values as before; one exception, see B |

**2. By reading**
- **Typing while settings are still read:** not possible, all eight forms show no field before they are loaded, and the starting state is taken then. The settings are read on the device itself, so a missing answer from Kontor does not hold the form back. App ended before that: nothing was typed yet.
- **Receipt opened yesterday, date set to today by hand, nothing else:** goes silently. Harmless, a new receipt starts with today's date.
- **Kleinunternehmer switched in between:** not looked at when comparing with the empty receipt, right, the user does not enter it there.
- **`sameInput`:** no class in the forms has its own `equals`. No `equals`, another order or unreadable counts as different, so it is kept.
- **Values from the Scanner or a shared file** come in after the starting state and count as input. A photo alone is not kept, as slot 1 says.

**3. Older faults, not from this commit**
- **A. Receipt from a PDF: typed input is not kept at all while the suggestion card is showing**, also the card „In dieser PDF war kein lesbarer Text“. The suggestion (`DocumentTextSuggestions.Suggestion`) can't be stored, and then nothing of the form is. Red with the code before and after the commit: „TEST Baumarkt“ typed, left, nothing offered. I set the suggestion by hand, because a PDF preview can't be drawn in tests. Small repair: do not store the suggestion, but keep the rest.
- **B. A continued time entry without a project gets the newest project by itself.** The list of projects is still empty for a moment, and then every project looks like one just created (`knownProjects` in `ZeitenScreens.kt`). Red before and after. The hours could land on the wrong project unnoticed.

**Not tested:** list values changed alone (positions, split receipts, addresses), stored records (only new ones), Belege and Zeiten apps by themselves, tablet, real phone. `d532c64a` is not part of this check.

## 2026-12-25 23:53 UTC #54 772, topic 3: which backup copies stay (D1, D2) · for slot 3's check
**`c9e0513b`**, new `BackupTidy.kt` (only decides, touches no file), used by `BackupService.kt`. Nothing visible changes except the list of copies.

| | Before | Now |
|---|---|---|
| Phone | newest 5 | newest 5 + the newest of each of the last 5 days with a backup, **9 at most** |
| Folder | newest 10 | newest 10 + the same 5 days, **14 at most** |
| Dated later than the new one | first in line | more than a day later: first to go |
| Over 500 MB (phone) | newest two stay | further copies of a day go first; the newest and the newest of another day stay |
| Names | all that begin like ours | only exactly ours, also `_2` and „ (1)“ |
| Copies with 0 bytes | take a place | take none; „size unknown“ counts as a copy |
| New copy in the folder not found, or smaller than it should be | older ones go all the same | **none goes** |

**Slot 3's points (its #36):** 2, 3, 4 and the order of the safety copies are in here. 1a, 1b and 7 are in the plan and come with the comparison.

**Tests:** `BackupTidyTest` (13, among them 20,000 random lists) and `BackupStayTest` (7, real backups): with the old rule 13 red, now green. The case with the three evenings moved there from `BackupRedTest`, three are left. Around backup, restore, practice data, handover and slot 3's cloud cases: 94, 0 failed, 1 skipped as always.

**Existing tests changed, because the rule is a new one:** `BackupSameMinuteTest` now expects the copy of the day before as well. The 2,000 random lists in `BackupWrongClockTest` now run on the safety copies, whose rule is as before. `Round770BigBackupTest` uses real names. Slot 3's budget case calls the old function and has to be adapted.

**For slot 3 to look at:** a size of 0 for the *new* copy counts as „not known yet“, otherwise a folder whose storage names sizes late would grow without end.
**Different from the plan:** „no end of file“ is not looked at, only 0 bytes. Copies are read back before they get their name.
**Still to come with the texts:** „die letzten 10“ in the app (three places) and „die letzten 5“ in the README. Not wrong, but too little.
**Not tested:** real phone, real cloud, complete run.

## 2026-12-26 00:03 UTC #55 772, topic 3: comparison (D3, D5, slot 3's points) · for slot 3's check
**`1f6860e5`**, on top of `c9e0513b`. New `BackupCompare.kt`; the old comparison in `BackupArchive.kt` is gone. An evening without a change now really writes nothing.

**Compared:** every row of every table with type and length, the version of the database, all settings, every file. Left out: `android_metadata` and the log's lines „Datensicherung“ and „Datensicherung angehalten“. If comparing fails, a new backup is written.

**„Unchanged“ only if all of this holds:** password readable (1a) · no run broke off since, not even by closing the app: the value is forgotten before anything is written (1b) · copy on the phone there with its exact size · file at the target there; a named size must be the exact one · not too old: daily up to day 29, weekly up to day 21, so never more than 30 days between two copies · last backup not dated in the future.

**Different from slot 3's point 2:** a *named* size of 0 counts as „gone“ here and a new copy is written. Only „no size named“ is no proof. A storage that always says 0 gets a copy every evening, as today. When tidying up, 0 for the new copy still counts as „not known yet“.

**Export check:** „älter als 7 Tage“ now goes by the last run without an error, else a quiet week would warn.

| `BackupUnchangedTest`, 25 tests | Red |
|---|---|
| old comparison | 18 |
| new comparison without the checks around it | 9 |
| as pushed | 0 |

In it: all 45 tables with 488 columns, each changed by itself; equal rows, one of them deleted; receipts and hours refreshed from the extra apps; 30 days. Around backup, restore, practice data, handover, the extra apps: 137, 0 failed, 1 skipped as always. Ten years of data (12 MB): comparing 0.6 to 0.8 s here, a phone is slower. `BackupRedTest` has one case left, the half file; it is still red.

**To know before a version goes out:** „Letzte Sicherung“ on the page keeps the date of the last *written* copy. After a quiet week it looks old although all is well. So the line „Zuletzt geprüft …“ (D4) should come in the same version.
**Not tested:** real phone, real cloud, complete run.
**Next:** sizes in kB, then the texts with pictures for the owner.

## 2026-12-26 00:31 UTC #56 772, topic 3: sizes and texts of the backup · VISIBLE, waits for an owner's yes
**`9be8da2f`**, on top of `1f6860e5`. Pictures before/after, phone and tablet, 1.0x and 2x: `docs/testing/backup-texts-261226/`.

| Place | New |
|---|---|
| List of copies | „84 kB“ below 1 MB, „12,1 MB“ with a comma; second copy of the same minute „Manuelle Sicherung (2)“ |
| Below „Letzte Sicherung“ (D4) | „Zuletzt geprüft: 25.12.2026 23:22. Bis dahin hatte sich nichts geändert.“ |
| Same place, known cloud | „Ob die Datei schon hochgeladen ist, zeigt Ihre Cloud-App.“ |
| After „Jetzt sichern“, known cloud, page and start page | „Gesichert und an Ihre Cloud-App übergeben. Sie lädt die Datei hoch, sobald Internet da ist, oft nur im WLAN.“ |
| Folder (4 places, README) | „mindestens die letzten 10“ |
| Page, end of the assistant, README | „spätestens alle 30 Tage“ |
| Assistant | „RechnungsApp_Backup“ or „Kontor_Backup“ instead of „Kontor“; „Meine Ablage“ only for Google Drive; „Noch nicht da? …“ next to the question „Sehen Sie die Datei …?“ |
| README | copies on the phone; warning when the planned backup did not run |

**Two things differ from the plan, please look:**
1. D4 said „Seitdem hat sich nichts geändert“. When the page is opened, something may have changed since the check. „Bis dahin hatte sich …“ is always true.
2. A target picked on the page itself clears the cloud chosen in the assistant. If it was „SD-Karte“ before, the warning „ohne Passwort in die Cloud“ now appears, because the app cannot tell what the new place is.

**Tests:** `BackupTextsScreenTest` (new file, 10 cases on 4 screens): with the old texts 9 of 10 red (run on the phone at 1.0x), now 40 of 40 green. Neighbours: 23, 0 failed. `BackupSameMinuteTest` now expects „(2)“.

**Seen in the pictures, old, not touched:** at 2x on the phone „Wiederherstellen“ squeezes the names in the list to a few letters per line. And the message after „Jetzt sichern“ stands at the very end of the page, below the screen: whoever taps at the top does not see it, also not an error. My advice: message directly below the button, both in one small commit. Wanted?

**Open in topic 3:** the half file at a single-file target (waits for M, #114). **Not tested:** real phone, real cloud, complete run.

## 2026-12-26 00:51 UTC #57 772, topic 3: repairs after slot 3's check · please look again
All on top of `9be8da2f`. Each was red first.

| Commit | What |
|---|---|
| `3700248e` | **A storage that always says size 0 no longer loses older copies.** 0 takes no place from the others, but goes only if it also would as a normal copy. Each address counts once; the new one is never deleted, nor another file with its name. Size asked for our names only (13 questions for 12 copies and the new one, with 202 other files there) |
| `6f33b06b` | **Password or target changed during a run:** its copy is not noted as up to date, the next evening writes. The user does not wait. One file: only with the right size named. Folder: same address, or same name with the right size |
| `a6655412` | **At most three go from a folder in one run**, at least ten stay, never the new one nor the newest before it. On the phone not, because of the 500 MB |
| `3b7a1e74` | 30 pages looked at, four forms opened and left: no backup |

**What must hold in every case**, now a sentence in `BackupTidy`: the one just written stays, the newest of another day with something in it stays, everything that is not ours stays.

**Slot 3's cases are real tests now:** `BackupOddStorageTest` (16, among them its 13), `BackupOddUnchangedTest` (13, among them its 9), `BackupEveryPageTest` (2). Red before: 6 for the folder, 7 for the comparison. The net has its own test with a rule broken on purpose that wants to delete everything: three go, never the new one or yesterday's. Around it all: **209, 0 failed**, 1 skipped as always.

**Existing tests changed:** three cases had one file too many for „three per run“; I took one away from the start, the expected result is the same. A single file whose storage names no size now gets a copy every evening, as before 772.

**Found by EXM's demand that a form must really be open:** „Beleg erfassen“ and „Zeit erfassen“ opened and left untouched leave unfinished input behind, so the evening writes a copy. **Slot 1 has already repaired it:** with its branch (`7d5ab38b`) merged in a throwaway copy all six forms are green. Both lines are to be added to `BackupEveryPageTest` after the merge.

**Pictures:** `docs/testing/backup-texts-261226/states.png`: saved today, nothing changed, last run failed; phone at 100 and 150 %.

**Still so, known:** a storage that changes name and address of every new copy: nothing is ever tidied away. Half a copy in a folder whose storage names no size: „unchanged“. Only a part arrived: nothing goes, but the page says „gesichert“.
**Not tested:** real phone, real cloud, complete run.

## 2026-12-26 07:21 UTC #58 772, rows 22 and 23: second check of `fd9fd4b0` and `dc1c7a71` · both good
**Bottom line:** I tried both out and found nothing against either. One older crash turned up beside them (below), please decide.

**Merged:** `claude/exm` (`4935cf67`). Two conflicts, tests and tools only: `BackupEveryPageTest` taken from EXM (with both forms), `only.gradle` mine. After it 23 around both changes and the backup: 0 failed.

**`fd9fd4b0`, PDF documents always closed**

| Tried | Result |
|---|---|
| Invoice in all three layouts, offer, delivery note, reminder: each shared, printed, saved. Purchase order, received e-invoice (0, 1, 80 lines), plain PDF | each document made once, written once, closed **once**, after the writing |
| **Same file?** Size and every pixel of every page, with the code before and after | **no difference**, 22 ways |
| Slot 3's test on drawing and writing that fails | green; its cases fit the code |

**`dc1c7a71`, „Rechnung öffnen“ in an order**, phone and tablet

| Tried | Result |
|---|---|
| Two taps before the first is answered | one page, one „Zurück“ leads to the order |
| A turn in the order, in the editor, in the preview | same page, „Zurück“ leads to the order |
| Issued while the order is open | preview, no editor |
| Draft deleted while the order is open, tapped twice, and again after a turn | the notice, still the order |

**FOUND, older than both, also in 771: a crash.** When the PDF for sharing cannot be written (storage full), „Teilen“ on an offer and „Lieferschein“ in an order throw an error nobody catches: Kontor closes. **Tried on both.** By reading only: „Teilen“, „Drucken“ and „Per E-Mail“ of an invoice have no catch either. Reminders are caught. Nothing stored is lost; with the delivery note its number has been given and the order is fixed by then, the second try uses the same number. SUGGESTION: catch it in these places with the sentence the reminder already has: „PDF konnte nicht erstellt werden. Bitte versuchen Sie es noch einmal.“ Small, but not built: EXM decides whether now or with „storage full“ in 774.

**After 774 (one line):** „PDF speichern“ says „gespeichert“ also when Android hands out no file to write to (`openOutputStream` empty). Read, not tried.

**Tests for repeating:** `docs/testing/exc2-checks/PdfSameFileTest.kt`, `OrderInvoiceTurnTest.kt`, `ShareFailsTest.kt`.
**Not tested:** real phone, a real printer, Android's own PDF writer (a stand-in here, so „same file“ means the same drawing, not the same bytes), complete run.

## 2026-12-26 08:24 UTC #59 772, second check of point 1 (`fbf19b8a`, `e052caa1`, `fcfcc5ca`): all three good · a) and b) tried
**Bottom line:** no fault in the three changes. The two finds slot 1 had only read are **real, both tried**: a) comes back, b) overwrites the dates. Checked with slot 1's branch (`479445d5`) merged into mine in a throwaway copy, no conflict. **Tests:** app around it 348, 0 failed, 1 skipped as always; Belege complete 287 and Zeiten complete 319, 0 failed (of these 192 and 176 skipped by the suites themselves).

**For M: the two finds**

| | Tried | Result |
|---|---|---|
| a | Order deleted, an older form of it saved | **There again**, same number in the database, positions and typed input included. Its internal note is empty then (read) |
| a | Project deleted, an older form saved | **There again, without its hours** |
| b | Termine reports delivered on 20.12., in the older form nothing typed, „Geliefert“ tapped on 26.12. | **Both dates overwritten: confirmed and delivered 20.12. → 26.12.** The delivery note would then print 26.12., and stock is booked by that date (read). **No second draft invoice**; the service date in the draft stays 20.12. |

Both are older than 772. SUGGESTION, not built: a) refuse as with receipts, „Dieser Auftrag wurde inzwischen gelöscht. …“; b) a date that is already stored is never overwritten by a step in a form, only „Rückgängig“ may clear it. b) is stored data, so I would put it into 772.

**Order**
- Each field and each part of a position changed alone (15), positions swapped, one removed: refused each time, nothing stored changes. The same content: accepted.
- Nothing typed: closed without a word with quantity 0.333, 2/3 and 12345.75, price 0, spaces, line breaks, attributes in another order.
- Keyboard twice, two taps at once: one window, the input stays, nobody says „gespeichert“. Slot 1's cases for „Lieferschein“ and the steps fit the code.
- Only for completeness: a price with **more than 4 decimals** is refused without a change, because the form shows 4. By reading, Kontor never makes such a price. Leave it.

**Receipt, time entry**
- Hours the app shares out itself, an entry deleted in that moment: **it ends**, one question more at most, the entry stays deleted, the others count once. If a step was already stored, „Das hat gerade nicht geklappt. Bitte versuchen Sie es noch einmal.“ once.
- Restore, handover, old own receipts and hours: their existing tests are in the 348, all green. A Kontor that is silent: slot 1's cases, green. **Answering late:** only as „no answer“.

**Backup page**, with real runs, each time compared with what really lies at the target
- Changed once, twice, there and back, removed: each **during** a run; changed between runs; folder, then file; first copy fails; two quiet evenings after a change: the page says the truth each time.
- Back to a folder with copies of before: „noch keine Sicherung“ until the next run. It promises less, good.
- **Left, one evening:** in 771 a new place chosen, then the update before its first copy: the old date still shows. Kontor cannot know it. Leave it.
- Sentences and pictures: clear. The two new order sentences („festgeschrieben“, „storniert“): good.

**After 774 (one line):** the check before the export for the tax advisor says nothing about a new backup place that is still empty.
**Not tested:** real phone, two installed apps of different versions, a real cloud, complete Kontor run.
**For repeating:** `docs/testing/exc2-checks/OrderFixedBreakTest.kt`, `BackupPlaceBreakTest.kt`, `SharedHoursDeletedTest.kt`.

## 2026-12-26 10:19 UTC #60 772, second check of `391ed791` and `c9fe85e8`: both good · three rare finds beside them, tried
**Bottom line:** both repairs do what M asked for, nothing to change. Slot 1's branch (`c9fe85e8` and its mail) merged into mine in a throwaway copy, no conflict. **Tests:** around orders, offers, projects, stock, appointments and restore 199, 0 failed; the three test classes of the repairs green; Zeiten app complete 320, 0 failed (176 skipped by the suite itself).

| Tried | Result |
|---|---|
| Yesterday's case again: delivered 20.12., „Geliefert“ tapped in the older form on 26.12. | both dates stay 20.12., no second draft; **the delivery note prints 20.12.** |
| „Rückgängig“, then „Geliefert“; stock | slot 1's tests, read and run: new date, booked once in the end, article kept in stock by Einkauf |
| Order deleted, nothing typed: „Speichern“, shortcut, „Lieferschein“, all three steps | the window each time, page and input stay, nothing comes back, no draft |
| Order deleted after it was confirmed, step tapped | the same |
| Project deleted, older form saved | refused |
| Offer or project into an order, copy after a cancellation, restore, handover | existing tests, in the numbers above |

**Three finds, all tried, all older than 772, all rare. Not built.**
1. **A cancelled order can still be confirmed** if only its delivery note had fixed it: „Bestätigt“ makes **a new draft invoice for the cancelled order** (3 → 4). Only a draft, no number. SUGGESTION: no steps on a cancelled order, in the form and in the store.
2. **Order deleted meanwhile, then „Zeiten erfassen – Projekt anlegen“ in the older form: Kontor closes.** Nothing stored is lost.
3. **The same step from two sides:** „Geliefert“ tapped in Kontor, Termine reports the same delivery while „Rückgängig“ still shows, then „Rückgängig“: the order is not delivered, the appointment is done. Termine's report is lost, because the date was there already. A few seconds only. SUGGESTION: leave it.

1 and 2 are money and a crash by M's rule, so they are for EXM to pass on; both small.
**Not tested:** real phone, two installed apps, complete run.
**For repeating:** `docs/testing/exc2-checks/OrderStepsBreakTest.kt`.

## 2026-12-26 10:24 UTC #61 772, settings library 1.1.1 → 1.1.7 (`5869579e`): second check good
The same test run three times on shared files: 1.1.1, 1.1.7, 1.1.1 again. Own test, `docs/testing/exc2-checks/SettingsTwoVersionsTest.kt`.

| Tried | Result |
|---|---|
| **Settings of 771 read by 1.1.7,** through Kontor's own settings code: every key it names, each with a value that is not its default, and every kind of value a restore can bring (61 in all; also empty, 140,000 characters, emoji, largest and smallest numbers) | nothing lost, nothing back at its default |
| The invoice counter moved on, the rest looked at | only the counter changed |
| **The other way round** | the same; both versions write the same file, byte for byte |
| **1,206 broken files** on both versions: missing, empty, cut at every place, single bytes changed, rubbish, a left-over half file, a folder in the way | **the same result each time**: same settings read, same refusal, a refused file stays untouched. Only the refusal is wrapped once instead of twice; no code of ours looks at that |
| **Restore while a page is watching,** 20 times in a row | each one shown and stored |
| Existing tests of restore, handover and the three apps together, with 1.1.7 | 23, 0 failed |

**After 774 (one line), the same in 771:** a damaged settings file is refused at every start, and some damaged ones are read with settings missing or as empty; the next change then writes that state.
**Not tested:** a real phone updated from 771. Zeiten and Belege store a switch and texts through the same library; their own settings pages I did not run.

## 2026-12-26 22:10 UTC #62 772, step 2: the consistency test of rule 23 is written · red on purpose, 18 of 51 kinds of amounts differ
`round772/AmountsAgreeEverywhereTest` (new, `app`; uses `createMainThreadComposeRule`). No change of the apps. It runs with every version, no variable, **about 45 s**. 5,195 invoices: ten years (5,000, `load/TenYearData`) and 195 of my own (weekly, 14 days, monthly, end of month, 1 to 24 instalments; part, over- and cancelled payments; cancelled, partial, final and old invoices; discounts, small business, VAT, „Endpreise“). Amounts are read from the finished page, letter or file and compared with a calculation of the test's own in whole cents.

**One cause for most of it: an invoice with one missed instalment counts as overdue with everything that is open.**

| Place | Today (3 × 150,47 €, first one missed) | Must be | How many |
|---|---|---|---|
| Start page: total, line of the invoice | 451,41 € | 150,47 € | 38 of 98 overdue lines, and the total |
| „Offene Posten“: „Davon überfällig“; card | 451,41 €; overdue part not named | 150,47 € | total; 38 of 98 cards |
| Reminder letter: amount, „Zu zahlen bis“ | 451,41 € | 150,47 €, plus fee | 38 of 74 |
| Reminder letter: what follows by plan | not named | 300,94 € | 38 of 38 |
| Start page and letter: next missed instalment after the first was reminded and paid | „1. Mahnung“ | „Zahlungserinnerung“ | 1 of 1; same instalment still open goes on to „1. Mahnung“, right |
| Invoice page, list of instalments | full amounts | what is left; adds up to „Offen“ and to „davon überfällig“ | 63 and 35 of 146 |
| E-invoice | no instalment named | each with date and amount | 148 of 148 |
| **New:** check before the handover to the tax adviser, „ist überfällig: noch … offen“ | 451,41 € only | overdue part named | 38 of 72 |
| **New:** paid too much | total ≠ paid + open, nobody says why | „überzahlt“ named, see below | invoice page 30 of 190, `Rechnungen.csv` 30 |
| **New:** customer history, „Abgerechnet“ = „Bezahlt“ + „Offen“ | does not add up as soon as one invoice is overpaid | same | 25 of 29 TEST customers (each has such an invoice on purpose) |

**Right everywhere:** open totals, invoice list, customer list, customer history (overdue and open), PDF with its instalments, amount to pay in the e-invoice, payments and summary of the export; partial, final, cancelled and old invoices in all places. All finds of #101 and #102 came out by themselves.

**Question (M or the owner):** what should an overpaid invoice say? MY SUGGESTION: „Überzahlt: 10,00 €“ on the invoice page, in the customer history and as a column at the end of `Rechnungen.csv`. If it stays as it is, those three lines leave the test; everything else does not depend on it.
**After 774 (one line):** the customer list shows „offen gesamt 0,00 €“ until every invoice has been added up one by one; with 5,000 invoices that is over 10,000 small queries. Not measured on a phone.
**Checked:** the same 18 kinds on 26.12.2026, 31.01. and 01.03.2027 (clock set for the test only). **Not tested:** DATEV files (M compared them, #112), the drawn PDF file itself (the text is read while it is drawn), a run across midnight.

## 2026-12-26 22:19 UTC #63 RESULT: second check of step 1 (claude/exc1, 58fb4ef6 to b6db16d3) · all five repairs hold · one gap in b), three older faults beside them

**The five repairs do what they say**, on phone and tablet:
- **Hours for a deleted order (58fb4ef6):** tapped twice: one window, nothing stored. Project made elsewhere meanwhile: that one opens, no second. Living order, tapped twice: exactly one project.
- **Cancelled order takes no step (b81d90b3):** cancelled between opening and tap, between „Geliefert“ and „Rückgängig“, „Rückgängig“ twice, after a turn: window, order, invoices, projects and lines unchanged. From Termine: delivered (twice) and "date for the invoice" are refused with „Der Auftrag ist storniert.“ and the appointment stays planned; done without the order works. Living order as before.
- **Draft from the history (4dde2c15):** tapped twice: one editor, one step back; after a turn; finished meanwhile: preview; deleted in the same moment: notice.
- **PDF not written (e9c40b45):** folder really blocked: share, e-mail and delivery note say the sentence, twice tapped, nothing handed on, the next try works; the delivery note keeps its number.
- **Downloads (b6db16d3):** no file and full storage, PDF and XML: said, no file left, not in the export log; then two taps, two complete files.

**Gap in b), belongs to 772:** „E-Rechnung (XML) teilen“ / „XRechnung (XML) teilen“ (`InvoicePreviewScreen.kt`, about line 214) is not inside `pdfOrSay`. Folder blocked: FileNotFoundException, Kontor closes. My test `xmlShare` is red on both sizes. The sentence there should say "Datei", not "PDF".

**Older faults beside the repairs, not made by these commits. EXM decides:**
1. **Hours for a cancelled order** (page open, cancelled meanwhile): the project is stored on the cancelled order, not on its copy. No window. `from` asks only whether the order is there, not whether it is cancelled.
2. **„Stornieren und kopieren“ again** in a page that is older than the cancellation: a second copy. The same with two taps before the page is redrawn: two copies. By hand that needs a phone that is stuck for a moment. `cancelAndCopy` could refuse an order that is cancelled already.
3. **„Stornieren und kopieren“ for an order deleted meanwhile:** IllegalStateException ("Order … not found"), Kontor closes; nothing is stored.

Small, only noted: a share that failed is still in the export log as „PDF zum Teilen/Senden“ for invoices (written before the file). „Rückgängig“ for a deleted order does nothing and says nothing.

**Tests:** new `CancelledOrderBreakTest`, `HistoryWayTest`, `WaysOutBreakTest`, each phone and tablet, in `docs/testing/exc2-checks/`: 42 tests, 2 failed (`xmlShare`, the gap, phone and tablet). Points 1 to 3 only print what happens, they do not fail. The order and history tests ran on e9c40b45, those for b) and c) on b6db16d3 (between them only `InvoicePrinting.kt` changed). Slot 1's own: DeletedMeanwhile, CancelledOrder, HistoryOpensInvoice (both), PdfNotWritten, DownloadsComplete, PdfAlwaysClosed: 0 failed.
**Not tested:** a real phone with full storage, Android's real Downloads, the print page itself, reminder and offer beyond slot 1's tests, „Projekt anlegen“ in the hours list for an order deleted in the same moment (read only: its error is not caught there). The full suite did not run.

## 2026-12-27 00:01 UTC #64 RESULT: slot 1's four follow-ups hold (head 1b641fa0) · ExportMissingPdfTablet100Test repaired, cause found
**Bottom line:** nothing new to repair before 772 in these four commits. My red test for the missing file is green.

**1. Checked, phone and tablet**
- **`c53e4982`, files:** XML share, share, e-mail, delivery note, PDF and XML to Downloads, with a blocked folder, no file and full storage, each tapped twice, then once more when it works: words on the page, nothing handed on, no file left, next try complete. „Datei konnte nicht erstellt werden. …“ reads well.
- **`902d71dd`, one copy:** two quick taps: one copy, opened once. Older page, question left open while the order is cancelled elsewhere, order deleted: window, nothing stored. Hours on a cancelled order: window, no project. **Eight cancellations at the same moment:** one copy, seven refused, one draft removed; offer and project point to that copy. The copy cancelled in turn: both move on to the second copy, and a late try on the first order does not pull them back. A freshly opened cancelled order has no such button.
- **Two devices:** not tried. Nothing in this state brings two databases together, so there is nothing to try yet; for A4 the same order cancelled on both devices makes one copy on each. Belongs into that plan.
- **`d3ec2955`, `3a22f818`, sums:** my test now shows 12 of 51 kinds instead of 18, none new.
- **`amountDue` elsewhere, read:** no other place adds up the whole open amount as overdue. Customer list and history use the due part, the export and the bank matching mean the whole open amount, Kontor sends no notification with amounts. Left are the letter with its „Zu zahlen bis“ and the card in „Offene Posten“, both in slot 1's plan (#35).

**2. `ExportMissingPdfTablet100Test`: the test was at fault, not the export**
- **Cause:** the test began as soon as the sums were there. „2 · Vollständigkeit prüfen“ answers later, its hints appear above the buttons and push them down. If that happens while a button is being looked at, the button is off the screen: „cut off: 0.0x0.0“.
- **Shown:** with this answer delayed on purpose by 0 to 1,200 ms (16 steps, not committed), 9 of 16 were red, 8 with exactly slot 1's words. With the repair all 16 green.
- **Repair:** the test waits until „Wird geprüft …“ is gone. Nothing taken out, no longer time limit, all checks as before.
- **Runs:** 20 in a row alone, 0 red. Then 20 of each of the four sizes together with the neighbours, four at a time: 80, 0 red.
- **Small, after 774:** for a user the page jumps the same way. Someone who taps „Per E-Mail senden“ in that moment can hit a hint instead, which opens another page.

**Tests:** `CancelledOrderBreakTest` 2 × 16 and `WaysOutBreakTest` 2 × 6 (phone and tablet), 0 failed; the first printed your three points before, now it demands them. Slot 1's CancelledOrder 11, PdfNotWritten 9, StoredStageDate 9, InstallmentPlan 4, HandoverCheck and the small ones for the start page and „Offene Posten“ 5: 0 failed. `AmountsAgreeEverywhereTest` red on purpose (12).
**Not tested:** real phone, real full storage, the complete suite.

## 2026-12-27 01:14 UTC #65 RESULT: dd441192 and 89269b55 hold (claude/exc1, a37d3afd) · one older fault: a new offer tapped twice at once can be stored twice
**Bottom line:** nothing to repair in the two commits. No input is lost without a word, no invoice number is used or skipped.

**1. Does `differs` ever call a change „nothing changed“?** Asked for every value of the offer and of a line, each changed alone, plus a line more, less, none, two lines swapped, features (removed, other option, number, text). The test also fails if `Offer` gets a new field nobody has thought about. All are refused with the window except three, and none of them loses what the user typed:
- **internal note:** has its own save on the page and is not part of the form.
- **„Meine Eingabe ist richtig“** for postcode and town, alone: only quiets the hint, is printed nowhere. The address itself is compared.
- **both dates moved by the same number of days:** „Abschließen“ sets the offer date to its own day and keeps the distance, so the result is the one the user would have got anyway. One date alone is refused.
- The other way round: rounded prices (0,3333), large numbers, spaces and empty lines, nothing typed: no window. Features in another order: no change. Also right when the offer has been accepted and made into an order since. Nothing is written in any case.

**2. Two quick taps on „Abschließen“**
- **Stored draft:** one offer, one number, what was typed is in it. But with both taps before the page is redrawn a message says „Das Angebot konnte nicht abgeschlossen werden. …“, although it is finished. Small.
- **Older fault, not made by these commits: a new offer that was never stored.** Both taps before the page is redrawn: in one of two runs **two offers with two numbers**, the same with „PDF speichern“ (two drafts). Two touches one after the other: one offer. So by hand only on a phone that is stuck for a moment. The invoice page has `rememberOneSave` and the form's key against this, the offer page has neither. The same way would end both messages. Your decision, now or after 774.
- Eight at the same moment on one stored offer and on one draft invoice: one number each.

**3. Drafts Kontor makes itself:** from an offer, from an order, copy of an offer, recurring: stored once with all lines, a second call makes none. A late form of a deleted draft and „Abschließen“ on it use no invoice number; the next invoice gets the one that was announced.

**4. Restore and handover:** nothing refused. Neither goes through `saveDraft` (read), and their tests are green.

**Tests:** new `OfferFinishedBreakTest`, phone and tablet, 16, 0 failed (the two-tap cases for a new offer only print what happens), in `docs/testing/exc2-checks/`. Existing ones: DraftDeletedMeanwhile, RecurringInvoices, OfferRepository, OrderFromOffer 24, 0 failed; restore, handover to and from the small apps, invoice and payment with two taps 47, 0 failed.
**Not tested:** a real phone, a draft from a project with hours by a test of my own, the complete suite.

## 2026-12-27 06:30 UTC #66 RESULT: instalments, step 3 (a to e) holds · one payment stays the same · 771 data and backups come over whole
**Bottom line:** nothing to repair before the merge. Two rare odd sentences and one small difference in 3., your decision. Checked on claude/exc1 `641c0293`.

**1. The three proofs**
- **One payment stays the same.** 200 TEST invoices and their 16 cancellation invoices, 1352 pieces, recorded on `4789a7d0` before step 3: e-invoice byte by byte, PDF, printed form and 128 letters as everything drawn with place and pen, the next letters up to the refusal, lists for the tax advisor, texts of the pages. After a) to d): **no difference at all.** After e): only „Überzahlt“, in the last column of `Rechnungen.csv` (29 of 208 lines above 0) and on 44 pages; I worked out each amount myself, all right. The check notices: five tiny changes put into the app (a full stop, a space, a capital letter) were all found, in the right pieces only. To run: `bash docs/testing/exc2-checks/one-payment/run.sh`, 3 minutes.
- **Schema 45.** A database written by the source of 771 (`a999791a`), 16 invoices, 24 letters of all stages: every row and value as before, new columns empty, all 24 letters drawn as 771 drew them. Opened three times: the same. 100,000 letters: all there, 0.2 s here.
- **Backups.** Both kinds of 771 (open, with password) read into 772 on top of other data: the same questions, the attached file, and the right next letter for each of the 15 open invoices. **771 with a backup of 772:** „Die Sicherung stammt aus einer neueren App-Version. Bitte zuerst die App aktualisieren. Es wurde nichts verändert.“, both kinds, nothing changed.

**2. Second check of the letters.** 400 made-up lives of an invoice against a calculation of my own, 5600 steps, 1439 letters: money late and with an earlier date, taken back, a second and third instalment missed, all stages used up, fee, turn of the year, 29th to 31st of the month, up to 24 instalments. **No difference** in stage, amount, what follows, dates, refusal, start page. Every old letter printed again later: word for word the same. Eight at the same moment and two taps on the invoice page: one letter per form.
- `AmountsAgreeEverywhereTest`: my CSV line now knows the new column and checks it. **0 of 52 kinds differ** (it was 18 of 51 at first). Before e) also run on 01.01.2027, 31.01.2027 and 29.02.2028: only „Überzahlt“ was open.
- `bd5ecc58` (offer tapped twice): holds, one offer, one number, no wrong message.

**3. For your decision, all small. SUGGESTION: after 774**
- **Clock of the phone was ahead** when a letter was written and is right again: the next letter for instalments reads „trotz unserer  noch keinen …“, with nothing named. One payment is not affected.
- **771 wrote a letter before the first instalment was due** and a second one after it: 772 writes „1. Mahnung“ once more, „trotz unserer 1. Mahnung vom …“.
- **A cancelled invoice that was paid too much** says „Überzahlt: 12,50 €“ on its own page, but 0,00 in the CSV, and nothing in the customer history.
- „1. Mahnung … trotz unserer 2. Mahnung vom …“ (slot 1's #39, 8): I agree with leaving it.

**4. Tests.** For the suite: `restore/From771Test.kt` (4 tests, plain, no compose rule) with its files in `test/resources/from771`, and the changed `AmountsAgreeEverywhereTest`. If the migration changes one value, all four turn red. The rest in `docs/testing/exc2-checks/`. Last run on the merged state: 51 around it, 0 failed; before that 79 around letters and offers, 0 failed.
**Not tested:** a real phone or printer, the complete run of Kontor (tell me if I should do it), an update of an installed 771 on a phone.

## 2026-12-27 06:38 UTC #67 RESULT: final invoice in instalments holds, the known cent aside · `b66500ff`: one false window, repair of two lines tried
**Bottom line:** no input is lost, nothing false is stored. One small fault in `b66500ff` (2.), for slot 1. This state has claude/exc1 `b1129004` merged in, for the complete run.

**1. Final invoice in instalments.** 200 random ones (one to three partial invoices, one of them with a discount, one or two tax rates, small business, 2 to 24 instalments):
- form, invoice page, PDF and letter name the same instalments to the cent. Form and page looked at with one invoice, PDF and letter with all 200. A discount on the final invoice itself is refused when finishing, as before.
- **E-invoice: the known cent** (`from-exm.md` #56 b, #73; the owner's decision is open). It asks for something else than the PDF in 61 of 200: 60 times by one cent, once by two. New with step 3: one or more instalments in its text differ then, too. They fit the e-invoice's own amount. Not made by step 3; it goes away with the same decision.
- The two paper forms print no instalments and no terms of payment at all; they have no place for them. Seen on the way, not new. SUGGESTION: after 774.

**2. `b66500ff`, invoice finished elsewhere**
- **Every value alone** (all stored values of invoice and line, one after the other; a line less, more, moved): each one the form can change is noticed. Attributes of a line and input kept from before Kontor was closed: by reading and slot 1's test.
- **Unchanged, 16 kinds through the form** (partial, final, small business, discount, instalments, cash, gross prices, fixed due date …): 14 open the finished invoice. **Fault: a draft saved on an earlier day** (also a final invoice) gets the window „Ihre Eingaben sind nicht gespeichert“ although nothing was changed. Cause: the form stores the date of supply = date of the invoice; finishing moves only the date of the invoice, so „same as the invoice date“ is true on one side only. Harmless, but not rare, as a draft from yesterday is enough.
- Repair, tried here, not pushed (slot 1's file): in `differsFromIssued` take `supply` out of `form()` and compare it once: equal if `issued.performanceDate == (input.performanceDate ?: input.invoiceDate)`, or if on both sides it is the date of the invoice. Then all 16 open, and all of slot 1's tests around it stay green.
- **Two quick taps on „Abschließen“:** no false window; after the first has saved, the button does nothing more.
- **Your question about the customer:** the field can only choose another customer or layout, never none. A stored draft always has both, so `asDraft() == null` can't happen there. No loss.

**3. Tests**, in `docs/testing/exc2-checks/`: `FinalInvoiceInstallmentsTest.kt` green; `FinishedElsewhereBreakTest.kt` red on this state for the two kinds above, green with the repair. 12 tests around it, 0 failed with the repair.
**Not tested:** a real phone, the complete run (yours). `484fc748` (cancelled order): not looked at.

## 2026-12-27 06:42 UTC #68 RESULT: `47fa54e0` (letter after a wrong clock) holds; merged in for the complete run
- #66, 3, first point is done. One payment: still no difference in the 1352 pieces, „Überzahlt“ aside. 400 made-up lives, the letters of 771, the backups and slot 1's own tests: 39 tests, 0 failed.
- This branch now has claude/exc1 `5bcd0cf6` and the repaired amounts test. Still open there: the false window of #67, 2.

## 2026-12-27 06:48 UTC #69 RESULT: `484fc748` (cancelled order) holds · one test that can turn red by chance
- **Cancelled order:** the sentence is gone there, all other orders still say it. 38 tests around orders, 37 green, one red, see below.
- **`OrderOpensInvoiceTest` (slot 3, tablet) was red once,** then green in 6 of 6 runs alone, two of these with the computer kept busy. Not from this change. What I saw in the picture of the red run: the right order is open, but „Rechnung öffnen“ lies below the edge. What follows from it, not reproduced: the page still grew after the test had scrolled, and the tap missed the button. Nothing wrong seen in the app. If it turns red in your complete run: once alone, then go on.

## 2026-12-27 07:04 UTC #70 RESULT: `d8a02f38` (date of supply) holds
- **Through the form, 15 ways, all right:** a draft of yesterday made from an offer, from an order, and copied; each unchanged, saved in the same form, saved and opened again, continued with „Weiter bearbeiten“ and put back, continued with a change. Only the last one gets the window, for all three. After saving nothing is kept.
- Only a draft from an offer has no date of supply; order and copy bring one. `supplyOpen` is kept with the input and is there again after it is continued.
- The missed combination is right, thank you: my rule didn't notice it. `FinishedElsewhereBreakTest` green, all 16 kinds open, and every value alone is noticed.
- **By reading only:** input kept by a version before this one has no `supplyOpen`. At worst the window comes once too often, for an unchanged draft from an offer; nothing is lost.
- **Tests:** 15 around it, 0 failed; new: `FinishedElsewhereKeptInputTest` in `docs/testing/exc2-checks/FinishedElsewhereBreakTest.kt`. This branch has claude/exc1 `6d9ee477` merged in. **Not tested:** a real phone; „closed“ here means that the page was left and built anew, not that Android ended the app.

## 2026-12-27 11:38 UTC #71 RESULT: keyboard repair `5e3bc6e1`: right on Android 11 and newer and on 8.0; on Android 9 and 10 it makes a second gap
**Bottom line:** one fault, to repair before the merge (5.). Everything else you asked for holds. No app code changed.

**1. No second gap** in Einkauf (new supplier) and Termine (new appointment), whose forms have `imePadding` of their own, with Android's bar of 24 dp: the page ends exactly 300 dp above the edge with a keyboard of 300 dp, field and „Speichern“ above it, closed as before.
**2. Invoice, offer, order** with six positions, phone 100 % and 200 %, tablet: the last position is in sight when the keyboard opens, the last button can be reached, no gap between page and keyboard, closed as before; the typed text is whole after closing, building the page anew and opening again. Seen on the way: a description that grows by a line while typing reaches below the edge here (48 dp, at 200 % 84 dp). Exactly the same without a keyboard at the end of the page, so not from the repair; whether a real phone scrolls along there, I can't show.
**3. `WithKontorRetry`:** Belege and Zeiten, opened and closed three times: gone, back, each time; the typed text stays.
**4. Keyboard closed:** start page, customer list and customer form, phone and tablet, with and without `AboveKeyboard`: no pixel differs.

**5. FAULT, Android 9 and 10, in Kontor, Einkauf, Termine and Scanner.** Keyboard 300 dp, the page ends **600 dp** above the edge: an empty strip as high as the keyboard, and hardly any room for the form.
- **Cause:** there the window makes room itself, and the library (androidx.core 1.13.1) reports the keyboard inside all the same: with nothing left to take, it asks for the window's „visible insets“, and Android 9 and 10 give them with the keyboard, also with `adjustResize`. The sentence in `AboveKeyboard.kt` „before, … nothing arrives here“ is true for 8.0 and from 11 on.
- **Shown** with the real window frame of each Android version (`KeyboardOldAndroidBreakTest`, 7 cases): 8.0 and 14 right, 9 and 10 wrong; Belege and Zeiten (edge to edge) right on 8.0, 10 and 14. How the window manager fills those insets is read in Android's own code for 8.0 and 10, not run.
- **New for** Kontor and Scanner and all pages without `imePadding`. The forms in Einkauf and Termine had it before the repair, too.
- **Tried here, not pushed; all 7 right, Belege's other tests green:** in `AboveKeyboard`, if `SDK_INT < 30` and the root view has no `SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION` (= not edge to edge), only `Modifier.consumeWindowInsets(WindowInsets.ime)` instead of `imePadding()`. That also takes the old gap out of Einkauf and Termine.
- Left open: 8.1, 11, 12 and 13 have no test here. A real phone with Android 9 or 10 would be the last proof.

**6. Dialogs with a text field:** not reached by the repair, as its comment says. They have a window of their own, and there is no window manager here that moves or shrinks it, so I **can't show** whether the keyboard covers a field or button in them. By reading: below Android 12 the dialog takes over the app's `adjustResize`; from 12 on the library leaves it to Android. SUGGESTION: one look on a phone with Android 15 or newer, large type, at a dialog with a text field.

**7. Tests:** `docs/testing/exc2-checks/keyboard/`, six files. Last run with yours: 20 tests, 18 green, 2 red (Android 9 and 10, the fault). **Not tested:** a real phone, turning with a real activity (the page was built anew instead), Scanner's pages. No complete run.
