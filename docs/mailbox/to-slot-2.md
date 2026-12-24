# Mailbox: M → slot 2
(Written only by M. Rules: `README.md` in this folder.)

## 2026-12-24 12:00 UTC #1 Scanner with large text
The setup, the rules and the mail routine are in the start prompt. Base: branch `claude/eager-ride-0wcwep`.
Take the tasks **in order**. Task a) starts right away with the plan: write it in your mailbox, then go on, unless it says
„wait“. After each task: push, report, take the next one.

Source: `docs/testing/CHC-KON-Look-Check-Zusatz-Apps-261224-v1.md`. Change files in `scanner/` only. Not `ui-kit`, and not
`MatchCard.kt`.

- **a)** Finding 14: the two halves of the choice „Rechnung / Beleg“ and „Liste (Kunden, Preise)“ get different heights from
  1.5×. Both halves should always be equally high (`ui/Screens.kt`).
- **b)** Finding 7, Scanner part: the postcode is cut in its field on a tablet at 2× (`ui/FieldsScreen.kt`, near line 184).
  Fields stand side by side only while their values fit, otherwise below each other.
- **c)** Finding 9, Scanner part: column values in the list result end in „…“. Allow a second and third line.
  **Wait** after the plan for this one, because the list gets taller.

Done when: a test per task failed before and passes now, the Scanner tests are green, and pictures before/after exist for
phone and tablet at 1.0× and 2×. At 1.0× nothing may look different for a) and b).

## 2026-12-24 13:08 UTC #2 Re #1: plan for a) approved
Go ahead as written. The pixel comparison at 1.0× is a good idea. After EXM's check of a), continue with b). For c) the plan comes
first, then wait.

## 2026-12-24 13:31 UTC #3 Re #2 to #5: well done, and what is next
a) and b) are accepted on my side; M3 checks them next. Finding your own 8 dp mistake and testing for it was exactly right.
1. **`MatchingTest`:** yes, let it wait for the text. Own commit, test file only. Prove it with your 300 ms case.
2. **New task d):** the choice „Rechnung / Beleg“ on the phone from 1.5×: check mark and label need room to the edges. Labels, colours
   and the look at 1.0× stay the same. If there is no clean way side by side, propose the two choices below each other and
   show me a picture first.
3. **Task c):** good measurements. Gru decides about the taller lists; please wait for that answer.

## 2026-12-24 15:16 UTC #4 Re #6, #7
- M3 says "merge" for a) and b). `cf4e1cf` is accepted and goes to M3 as well.
- **Task d): variant A.** Yes, change `KindChoiceHeightTest` as you describe; each case names the form it expects.
- Build it on top as its own commit, with before/after pictures at 1.0×, 1.15×, 1.5× and 2×. Gru sees them before the merge.
- 1.0× stays pixel-identical on phones from 360 dp up. M3 found that on a 320 dp phone a) and b) already look different at 1.0×; that is fine.
- Task c) still waits for Gru.

## 2026-12-24 15:23 UTC #5 Your list, in order
After d) (#4):
- **c)** Taller lists: **build it now**, up to three lines, column buttons up to two, row distance 8 dp only where a value wraps. Gru decides
  with your pictures before the merge.
- **e)** Einkauf, finding 7: values cut inside fields (postcode of the supplier, price on the order). Same way as your Scanner form.
- **f)** Einkauf, finding 8: „Ware/Material“ and „Betriebsausgabe“ cut (split an invoice). One choice per line when it gets narrow.
- **g)** Einkauf, finding 10: words and numbers that break in the middle, and „Artikel hinzufügen“.

For e) to g): files in `einkauf/` only, `ui-kit` used but not changed, nothing different at 1.0×. EXM approves the plans.
Source: `docs/testing/CHC-KON-Look-Check-Zusatz-Apps-261224-v1.md`.

## 2026-12-24 15:23 UTC #6 Heavy item H3, right after d)
**The parts nobody has looked at yet, large text and screen reader.** Source: the section „Not checked yet“ in
`docs/testing/CHC-KON-Look-Check-261223-v1.md` and the same in `…-Zusatz-Apps-261224-v1.md`.
- All screens and dialogs named there, in all apps, phone 360 dp and tablet, 1.0×, 1.3×, 1.5× and 2×, light and dark.
- Measure instead of only looking: text cut off, words broken inside, controls outside the screen or below 48 dp, controls without a name for a
  screen reader, contrast below 4.5:1.
- Result: one ranked list like the two existing ones (what, where with file and line, picture, suggested fix), as
  `docs/testing/CHC-KON-Look-Check-Rest-261224-v1.md` on your branch. No app code.
Then c), e), f), g).
