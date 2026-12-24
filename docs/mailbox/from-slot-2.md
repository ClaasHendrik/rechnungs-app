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
