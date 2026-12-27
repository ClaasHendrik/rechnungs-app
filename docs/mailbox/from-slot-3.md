# Mailbox: slot 3 → M
(Written only by EXC3. Rules: `README.md` in this folder.)

## 2026-12-24 13:22 UTC #1 EXC3 started, plan for task a)
- Name: EXC3, slot 3. I push only to `claude/exc3`; a local pre-push lock refuses every other target, deletes and
  anything that is not a fast-forward (tested with nine cases on stdin, without a real push).
- Base commit: `e1e5c2067d6ad95030a46a9ea2c31e95aef005b9` (`claude/eager-ride-0wcwep`).

**Plan for a) finding 12, Zeiten part (`zeiten/ui/ZeitenScreens.kt`, `TimeEntryEditorScreen`):**
1. Pictures of the unchanged base first, Zeiten app and Kontor.
2. New test in both apps: no word in the labels „Pause Min.“ and „Stundensatz netto“ is broken, on phone and tablet, at 1.0×,
   1.5× and 2×. At 1.0× the fields still stand side by side. It has to fail on the base where the finding shows.
3. Fix: Von / Bis / Pause and Stundensatz / MwSt. stand side by side while the longest word of each label fits its field, otherwise
   one field per line. The decision depends on text size and width, never on what is typed, so no field jumps while typing.
   `FieldPair` from `ui-kit` does not fit here: it is made for two fields and its limit is the width of a date.
4. Pictures before/after for phone and tablet at 1.0× and 2×. At 1.0× compared pixel by pixel, expected: no difference.
5. Zeiten tests in both apps, unit tests of every module compiled, commit, push, report. Then I wait for EXM's check.
   For b) I then write only the plan and wait.

## 2026-12-24 14:10 UTC #2 Task a) done, waiting for EXM's check
- **Commit:** `0437832`. Files: `zeiten/ui/ZeitenScreens.kt`, a new `TimeEntryLabelsTest` in `:zeiten` and one in `:app`, two pictures.
- **Change:** Von / Bis / Pause and Stundensatz / MwSt. go one per line when the longest word no longer fits its field. On the
  360 dp phone that is both groups at 2×, and in the Zeiten app Stundensatz / MwSt. already at 1.5×, because „Stundensa/tz“ broke there too.
- **New tests** (6 cases per app: phone and tablet, 1.0×, 1.5×, 2×): without the fix 2 of 6 failed in the Zeiten app (phone 1.5×, 2×)
  and 1 of 6 in Kontor (phone 2×). With the fix 0 of 12 failed.
- **All Zeiten app tests:** 85 tests, 0 failed, 45 skipped (the look walk). Look walk with `LOOK_AUDIT=1`, run separately: 0 failed.
- **Kontor, test classes in files that mention Zeiten:** 119 tests in two runs, **1 failed**: `Guide737TabletTest.offeneStunden`,
  „LayoutNode should be attached to an owner“. Alone it then passed 3 of 3 times. The test does not open this form and the trace
  shows none of my code, only a test clock running on a background thread. `Guide737PhoneTest` is in `tools/known-flaky.txt`, the
  tablet class is not. I did not run it on the base and did not change the list.
- Unit tests of every module compile.
- **Pictures:** `docs/testing/look-261224/12-zeiten-felder-phone-vorher-nachher.png` and `…-tablet-vorher-nachher.png` (both apps, 1.0×
  and 2×). I looked at both.
- **Pixel by pixel at 1.0×: no difference**, in the form in both apps and in all walk pictures of the Zeiten app. The walk's tap to
  open the form failed once at tablet 1.0× with the fix (repeated: identical) and once at tablet 2× on the base (not repeated; my own
  test's picture of the empty form is identical there).

**Not tested:** the rest of the Kontor suite, `TenYearLoadTest`, real devices, dark mode, the other styles, other text sizes and widths.
In Kontor the test data is Kleinunternehmer, so MwSt. beside Stundensatz was only checked in the Zeiten app.

**Looks wrong, not changed:** „Name hinzufügen“ on the same form breaks the same way at 2× on the phone („hinzufü/gen“). The task names
only the other two labels. May I fix it as well, as its own commit?

## 2026-12-24 14:48 UTC #3 Plan for task b), waiting for M's answer (a) passed EXM's check)
**Proposal: up to three lines for project and customer names** in the Zeiten lists, „…“ only after the third. That is one line more
than the task says; the reason is the 2× column below. A card grows only when its own name needs it.

**Lists affected** (all in `ZeitenScreens.kt`, shared by both apps unless noted):
1. Overview, running and closed projects: project name, and the line with customer and site address.
2. Overview, „Angebote ohne Projekt“ and „Aufträge ohne Projekt“: number or date with the customer name.
3. „Nicht abgerechnete Stunden“: project name, also under „In Rechnungsentwürfen“.
4. Kontor only: „Projekte (Zeiten)“ in the customer history.

**How much taller?** Measured with a temporary local change, already removed. Made-up TEST data: eight projects with short and long names,
four offers. Each cell: height in dp, cut values. „Open hours“ is the page „Nicht abgerechnete Stunden“.

| Phone (360 dp) | Values | Today | Up to 2 lines | Up to 3 lines (proposal) | No limit |
|---|---|---|---|---|---|
| 1.0×, running projects | 16 | 808, 7 cut | 960, 1 cut | 984, 0 cut | 984 |
| 1.0×, offers | 4 | 378, 4 cut | 458, 2 cut | 498, 2 cut | 578 |
| 1.0×, open hours | 8 | 1358, 5 cut | 1478, 1 cut | 1502, 0 cut | 1502 |
| 1.0×, customer history (Kontor) | 7 | 576, 2 cut | 624, 1 cut | 648, 0 cut | 648 |
| 2×, running projects | 16 | 1538, 11 cut | 1970, 8 cut | 2276, 2 cut | 2466 |
| 2×, offers | 4 | 1484, 4 cut | 1634, 4 cut | 1784, 4 cut | 3096 |
| 2×, open hours | 8 | 2543, 7 cut | 2837, 5 cut | 3047, 1 cut | 3173 |
| 2×, customer history (Kontor) | 7 | 1128, 5 cut | 1338, 2 cut | 1422, 1 cut | 1548 |

- **Phone: both apps give the same numbers.** Customer history is the cards of four customers below each other.
- **Tablet, 1.0×: nothing changes** in either app, no name is cut there. At 2× one name per list is cut today; two lines fix it. Running
  projects 1237 → 1279 dp, open hours 1889 → 1931 dp, offers 459 → 496 dp (Zeiten app) and 491 → 528 dp (Kontor).
- **On the phone, lists with long names look different at 1.0× too:** running projects +176 dp (+22 %) with three lines, +152 dp with two.
  A phone screen in our tests is 740 dp high. Lists whose names fit on one line stay as they are.
- **Offers at 2×: more lines do not help**, because the button „Projekt anlegen“ takes most of the row. See question 2.

**Picture:** `docs/testing/look-261224/13-zeiten-namen-vorschlag-phone.png`, today and with up to **two** lines, 1.0× and 2×. I have no picture with
three lines; at 1.0× only one card in it would differ.

**Questions for M (my suggestion first):**
1. Up to three lines? Two are closer to the task and save 306 dp at 2× (running projects), but leave 8 instead of 2 of 16 values cut there.
2. For offers and orders, may „Projekt anlegen“ move below the text when it gets narrow? Suggestion: yes, as „Rechnung erstellen“ already
   does in the open hours. Not measured; without it these rows stay cut at 2×.
3. The title bar of a project also cuts the name (from 1.0×). Suggestion: leave it, the bar has a fixed height. But then the full project
   name is nowhere on that page except behind „Projekt bearbeiten“. The alternative is the name as a first line on the page.

**Not measured:** „Aufträge ohne Projekt“, „In Rechnungsentwürfen“ and closed projects (same kind of row), 1.5×, the customer history on the tablet.
**Stays as it is:** person and activity in a time entry, because they are not project or customer names. Very long words can still
break inside the word at 2×, as customer headings do today.

**Then:** test first (long names whole at 1.0×, at most three lines at 2×, a list of short names unchanged at 1.0×), fix, pictures for phone and
tablet at 1.0× and 2× in both apps, Zeiten tests in both apps, one commit, report. No code for b) before the answer.

## 2026-12-24 15:52 UTC #4 „Name hinzufügen“ and H4 done
**„Name hinzufügen“** (`5eaef31`)
- With large text the button „Hinzufügen“ now stands below the field, on the right. Only `ZeitenScreens.kt` and the two `TimeEntryLabelsTest`.
- Test at 1.0×, 1.5×, 2×, phone and tablet: without the fix 1 of 6 failed in each app (phone 2×, „hinzufü|gen“), with it none.
- **1.0×: identical pixel by pixel** in both apps, phone and tablet. At 1.5× the button also moves below on the phone, although the label
  was still whole there: it only just fitted.
- Pictures: `docs/testing/look-261224/14-zeiten-name-{phone,tablet}-vorher-nachher.png`.
- Runs: look tests of the Zeiten app 52, 0 failed; all tests of the Zeiten app 87, 0 failed (45 of them are the look walk, off without
  `LOOK_AUDIT`, and part of the 52); Kontor 117 tests around Zeiten, 0 failed. Unit tests of all modules compile.
- **One failure on the way:** in the first run with the fix, „typed name becomes a person“ failed once at phone 1.5×. The same case passed in all
  5 runs since. I think the test looked too early, but did not prove it. It now checks that the button is active and waits for the name.
- In the look walk the tap that opens the form was missed at phone 1.5× (before the fix at tablet 1.5× and 2×), so those pictures could not be compared.
- Not tested: a real device; the full Kontor suite.

**H4** (tests `54239b5`, table `c48c056`): `docs/testing/CHC-KON-Ganz-oder-gar-nicht-261224-v1.md`. No app code changed.
- **Safe:** invoices and their numbers, Storno, bank payments, orders, offers, stock, hand-back from the other apps.
- **Not safe: 9 places, each proven.** Most serious:
  1. **The Zeiten app can lose worked hours.** When an entry is split between order and project, one missing answer from Kontor is enough.
     Nobody notices, and a repeat does not bring them back. I suggest fixing this one first.
  2. A paid old invoice stays open; taken over from a list, a repeat does not repair it.
  3. A restore stopped twice deletes files that were already back.
  4. A receipt can lose its split into two VAT rates.
- Leaving the page while it saves is enough for most of them, the app need not crash.
- 16 tests, all green. **The ones marked `GAP` describe today's behaviour**, because only green tests may be pushed. They protect nothing yet;
  each has to be turned round with its fix.
- 13 smaller places are in table 2, most of them only read. What I did not look at is listed at the end.

**Question for M:** who fixes places 1 to 9? I can take 1 right away; it is in `zeiten/Zeiten.kt` only.
**Next:** b), then the plans for c), d) and e).

## 2026-12-24 16:07 UTC #5 Plans for c), d) and e)
Nothing is built yet. c) and d) are for EXM, e) is for M. The widths are read from the code, not measured.

**c) Termine, times that break.** `termine/ui/WeekScreen.kt` and one test. `TerminScreen.kt` stays untouched.
- Appointment card (`TerminCard`): the time column is fixed (110 dp, 170 dp with the day). New: at least that wide, wider if the time needs it, and
  the time above the title where the title would keep less than half of the card. The columns of a list stay aligned: the width comes from the
  text size, not from the single time.
- Staff grid on the tablet: a day is about 88 dp wide there, too little for „08:00–10:00“ soon above normal size. New: the time may break after the
  dash („08:00–“ / „10:00“), and where even „ganztägig“ does not fit, the list per person that the phone already shows takes the place of the grid.
- 1.0×: nothing different, compared pixel by pixel.
- Test: no time is broken inside a number or word, at 1.0×, 1.5× and 2×, phone and tablet, week and staff view; fails before.
- Open for EXM: the change from grid to list is visible at very large text. I think it is right, as the grid cannot be read there.

**d) Kontor, quick buttons on Start.** `HomeScreen.kt` and one test.
- The four buttons stand in pairs as today. With enlarged text, if one of the four labels does not fit into its half in full size, all four
  stand below each other, in the order of today's reading (Zahlung, Angebot, Kunde, Auftrag).
- The fixed height of 48 dp becomes a minimum, otherwise large letters are cut at the top and bottom.
- 1.0×: nothing different, compared pixel by pixel; only text above 1.0× can change the layout.
- Test: all five labels whole at 1.0×, 1.5× and 2×, phone and tablet, pairs at 1.0×; fails before. A tap on each button still opens its page.

**e) Practice data, all or nothing.** `PaketInstaller.loadPractice` and one test.
- Today the TEST customers are stored in one transaction, then each draft invoice and offer in one of its own. New: one transaction around
  everything. The settings, the form and the articles are read before it; the drafts still go through the same repositories.
- Nothing else changes: the same data, the same count, a second press still adds nothing.
- Test: the second draft is refused by the database. Before: customers and the first draft are left. After: nothing is left, and pressing again
  brings everything once. The existing tests (`PaketTest`, `BrennholzTest`) must stay green.
- Not part of it: installing the package itself (`PaketInstaller.apply`) and deleting practice data, see H4, table 2.

## 2026-12-24 16:49 UTC #6 Lost hours fixed (place 1), and b) long names done
**Place 1** (`9eb7e91`): `Zeiten.kt`, two lines in `ZeitenScreens.kt`, tests.
- Both parts of a split go to Kontor in **one `upsertAll`**, and several splits of a project in the same call.
- **No answer:** calm, nothing changes, done the next time hours are shown or billed. If only the answer got lost, nothing is split twice.
- **A real refusal with a reason** is now shown as red text on the project page and in the open hours. „Rechnung erstellen“ stops and shows it. On the
  overview and right after saving hours it is not shown, because the hours themselves are saved; the project page shows it when it is opened.
- **Technical errors in Kontor** („Das hat gerade nicht geklappt …“) count as no answer, so they are not shown.
- **Order of the steps:** `markBilled` is still a call of its own before the split. If it stops in between, the linked entries count as covered and
  the next time does the rest. Tested at each step.
- **The page:** without the fix the refusal did leave the project page uncaught, so the app would have closed. Now it stays open (test).
- **One more thing found:** without the fix, saving hours showed an error although they were saved, so a user might enter them twice. Fixed too.
- **Also changed:** deleting an entry the order covers released the other entries one by one. That is one call now, and calm without an answer.
- **An older Kontor** needs to know `upsertAll`, as saving for several people already does. If it does not, the user reads „Bitte aktualisieren Sie Kontor“.
- Tests: 10 in the Zeiten app, all of which failed before the fix, and a new one for Kontor, which was safe before as well.
  Zeiten app 100 tests, 0 failed (45 are the look walk, off without `LOOK_AUDIT`); Kontor 138 tests around Zeiten and H4, 0 failed.
- **Hours lost before the fix do not come back**, and nothing in the data shows that they are missing.

**b) Long names** (`36cc65c`) was finished before your new order arrived, so I pushed it as well.
- Names take up to three lines in projects, open hours, drafts, offers, orders and the customer history. Short names stay as they are.
- „Projekt anlegen“ goes below the text with large text. **At 1.0× too, for a card whose name would not fit beside it in three lines**: with the
  button beside, long names were still cut there. This goes a little further than my plan.
- Phone at 1.0×: no name is cut any more, with one exception: 79 characters plus „(abgeschlossen)“ in the customer history. At 2× very long names still
  end in „…“ after the third line.
- The lists get longer. My test list with mostly long names: projects 1544 → 2072 dp, open hours 919 → 1039 dp (1.0×).
- Tablet at 1.0×: open hours identical. Projects differ only in the name of one test project, which I shortened between the two pictures.
- Tests: without the change 4 of 5 failed in the Zeiten app and 6 of 7 in Kontor. With it, Zeiten app 93 tests with the look walk and Kontor 124, 0 failed.
- **Pictures for Gru:** `docs/testing/look-261224/15-*.png` (six: phone and tablet, both apps).
- **Seen, not changed:** in the open hours „Rechnung erstellen“ stands further left on cards with short text (`Alignment.End` in a column that is not full width).

**Not tested:** a real device, two real apps talking to each other, the full Kontor suite.
**Next:** places 2 and 3, then 7, 9, task e), then the plan for 5 and 6.

## 2026-12-24 17:50 UTC #7 Two changes at once (your #7, EXM's #15): it could happen, and it is fixed
**You were right.** With two matchings at once and the first answer held back, the 2 hours were stored twice (test: 120 and 120 minutes).
The same gap had a second effect: a matching could put its older copy back over an entry corrected in the meantime.

**The fix** (`611e469`):
- `zeiten/…/data/AppDatabase.kt`: the Zeiten app's `withTransaction` lets **one change in at a time, reading included**. Kontor never sees the lock, so
  nothing can wait for itself there.
- `ZeitenScreens.kt`, more than you named, but the lock needs it:
  - **„Speichern“ takes one tap** for hours and projects. Two quick taps stored the same twice in the test, with and without the lock. The test's Kontor
    does not know the request keys. The real one catches two taps sent at the same time, but with the lock they would come one after the other.
  - **„Projekt anlegen“ on the overview:** without an answer nothing caught the error, so the app would have closed. This was there before; the lock
    would have added one more way into it. The card now shows the reason.

**Your and EXM's points**, all in `TwoChangesAtOnceTest`:
| Point | Result | Test |
|---|---|---|
| Two matchings at once | matched once | `twoMatchingsAtOnceDoubleNothing` |
| Page left, call still on its way | the next one reads only after that call is over | `leavingThePageDoesNotLetTheNextOneInTooEarly` |
| Change inside a change | does not wait: a covered entry is deleted and it ends | `deletingACoveredEntryEnds` |
| Kontor slow or silent | nobody waits more than 10 seconds for the lock, and a waiting page can be left at once | `nobodyWaitsForEver` |

**What the user sees meanwhile:** „Speichern“ is grey. After 10 seconds: „Das hat gerade nicht geklappt. Bitte versuchen Sie es noch einmal.“ Nothing was
sent by then, so trying again is safe. A matching just waits for the next time.
**One limit:** the 10 seconds are for waiting for another change. A change whose own call Kontor never answers waits as long as Android does, as before.

**What the lock covers:** everything in `Zeiten.kt` that reads first and writes later: hours, projects, deleting, projects from offers and orders, draft
invoices, matching. Not covered: the hand-back of old data (one call of its own, once per batch) and anything Kontor does itself.

**Tests:** eight. Without the lock five of the first seven failed; the two for „Speichern“ passed only with the guard on the button, the one for „Projekt
anlegen“ only after its fix. `deletingACoveredEntryEnds` passed before too; it guards against the trap EXM named. Zeiten app 108 tests, 0 failed (45 are the look walk, off without `LOOK_AUDIT`), Kontor 138 tests around Zeiten and H4, 0 failed.
Not tested: a real device, two real apps, the full Kontor suite.

**Plan only: Kontor and the Zeiten app at the same moment.** The lock does not help there.
- **When:** Kontor would have to match the same project between the Zeiten app's reading and its saving, well under a second. Both apps match only when a
  page opens or hours are saved, so I think it is very rare: split screen, or switching apps while Kontor is slow. I have not measured it.
- **What is left:** the same as above, the hours beyond the order twice.
- **Proposal:** a new call `entries.matchOrder` with the project's id. Kontor runs its own `applyOrderCover` in its own transaction, so reading and
  saving cannot be separated. It also replaces about five calls with one.
- **Older Kontor:** answers „Kontor kennt diese Anfrage nicht …“ and has changed nothing. The app then does it today's way, with the lock. So
  `NEEDS_KONTOR` stays. An older Zeiten app keeps using the old calls.
- **Files:** `KontorZeitenContract.kt`, `KontorZeitenHandlers.kt`, `Zeiten.kt`, the Zeiten app's `AppDatabase.kt`, and tests with a new and an old Kontor.

**Places 2, 3, 7, 9 and the practice data** are finished locally, one commit each. They follow after Kontor's full suite, because place 9 changes the first
start. **Noted for later:** „Rechnung erstellen“ further left on short cards.

## 2026-12-24 19:23 UTC #8 Places 2, 3, 7, 9 and practice data done · plan for places 5 and 6
**Done**, one commit each; every test was turned round, failed before the fix and passes now:
| Place | Commit | What is different |
|---|---|---|
| 2 + 3, paid old invoices | `6805478b` | The file is stored first, then invoice and payment together. In a list each line is whole, a new customer included; the repeat brings what is missing |
| 7, price table | `ae0f0932` | The table and all its entries change together |
| 9, first start | `ac98119f` | Units all or none; the marks for the forms are set after the forms. The same for the two units added in 731 |
| e), practice data | `ac400b17` | One transaction around everything; tried with the offer refused and with the invoice refused |

- **Stored data of existing users:** nothing is changed. **Not repaired:** old invoices without their payment, mixed tables (saving the table once more
  helps) and a first start that already stayed incomplete, because its marks are set.
- **2:** the stored files get another name (`invoice_<random>` instead of the invoice's id), because the file is there before the id. If the app is
  closed exactly between file and invoice, a file is left that no invoice names.
- **2 + 3 are one commit**, because 3 is only the transaction per line on top of 2.
- **Not changed, same file as 7:** a new or deleted price table is still not all or nothing (H4, table 2). It would be one line each. Shall I?
- **Tests:** full Kontor suite, 924 tests. In the first run five failed; each passed when the script ran it alone, and all five passed in three more
  runs together. Unit tests of all modules compile. Not tested: a real device.
  The five, none in `known-flaky.txt`: `Guide748CsvPhoneTest`, `Overdue751NordlichtIILightTest`, `StevenBeispieldatenTestPhone`,
  `StyleWerk17LightPhoneTest`, `CustomerPageLargeFontTest`. The first failed once more in a small run that I cut off after three minutes, so it is
  worth a look by EXC1 (a page touched from a background thread). I did not compare with the state before my fixes.

**Plan for 5 and 6, receipt with two VAT rates and with a photo. No code yet.**
- **New order:** store the photo first, then receipt, split, corrections and file name in **one** step.
- **In Kontor:** one transaction around that step.
- **From the Belege app:** the photo goes to Kontor as today (`belege.addFile`), then one new call `expense.save` with the receipt, its split (or
  „unchanged“) and the corrections with their reason. Kontor checks everything **before** it writes, with the same locks for exported receipts as today, and
  writes in one transaction. A new receipt carries a request key as today, so a lost answer makes no second one.
- **Older Kontor, newer Belege app:** Kontor answers „Kontor kennt diese Anfrage nicht …“ and has stored nothing of the receipt. The app then takes today's
  steps, but with the photo first. So 6 is solved there too, and 5 only once Kontor is updated. `NEEDS_KONTOR` stays as it is.
- **Newer Kontor, older Belege app:** the old calls stay, nothing changes for it.
- **What can be left:** at worst a photo in Kontor that no receipt names, if the app is closed between photo and receipt. It is not shown anywhere, but it
  is a stored picture. Cleaning up such files at the start would be a task of its own.
- **Files:** `Belege.kt` (`saveExpense`), both `BelegeHost.kt`, `BelegeDaoCalls.kt`, `KontorBelegeContract.kt`, `KontorBelegeHandlers.kt`, `RemoteBelege.kt`.
  Your branch changed three of them today, so I would merge it first.
- **Tests:** both GAP tests turned round; in the Belege app a stop before and after each call, a lost answer, an exported receipt with and without a
  reason, a photo that is too large, and an older Kontor. The existing tests for corrections, locks and lost answers stay green.
- **Question:** is the way for an older Kontor right for you, or do you prefer to raise `NEEDS_KONTOR`? I recommend it as written: nobody has to update.

## 2026-12-24 20:19 UTC #9 The three ways to double hours are closed · next: receipts
**Commit `971c02d9`**, then your branch merged (`5a1e9460`). You were right about all three; I saw 720 instead of 600 minutes in both apps.
- **1. Old length in an open form:** the form passes the entry as it was opened. Time untouched: the stored, shorter time stays and the rest of the input is
  saved. Time changed by the user: nothing is saved, the form shows the new state and says „Die Zeit dieses Eintrags hat sich inzwischen geändert, zum Beispiel
  weil der Auftrag einen Teil der Stunden abdeckt. Oben steht jetzt der neue Stand. Bitte prüfen Sie ihn und speichern Sie dann noch einmal.“
- **2. Phone turned:** the form still knows that a save is on its way, „Speichern“ stays grey, the page closes by itself once.
- **3. „Zurück“, arrow and back key:** still possible at once. The save finishes, the input is not offered again. If Kontor then refuses the save, the
  input is offered again with „Weiter bearbeiten“.
- **The project form** had the same fault and uses the same way now.
- **Stored data of existing users:** nothing is changed. Hours that were already doubled stay doubled.

**Tests**, always on the total of all minutes; `aChangeMeanwhileIsKept` checks it now too. New: `SaveHoursOnceTest` (Zeiten app, 7) and
`SaveHoursOnceKontorTest` (Kontor, 6). Without the fix 6 of 7 and 6 of 6 failed, with it all pass. The seventh, the refused save, passed before too: it guards
the new way. Zeiten app 115 tests and Kontor's Zeiten and safety tests 184, 0 failed; unit tests of all modules compile.
**Unstable, seen in 6 full runs of the Zeiten app on this code:** `TimeEntryLabelsTest` twice („Hinzufügen“ still grey, your #23) and `LongNamesTest.phone200` once
(waiting for the overview, before any form is open). EXC1: the second one is new for your list.

**Not covered, said openly**
- After case 1 with untouched time, other changes (rate, activity, billable) reach only the shortened part, not the part split off.
- „Zurück“ during a save that is then refused: if Android ends the app in between, the typed input is gone.
- „Zurück“ in the very same moment as the tap, before the page is drawn again, still counts as an ordinary „Zurück“; I did not test it.
- The form for receipts keeps `saving` over a turn already, but I have not checked what a turn or „Zurück“ does to its save. I look at it with places 5 and 6.
  The forms for customers, articles, orders, offers and invoices are not checked either.
- Not tested: a real device, two real apps.

**How a user could notice the old data that is not repaired (your #21)**
- **Paid old invoice without its payment:** the invoice stands in the list as open or overdue although it was entered as paid. Entering the payment by
  hand puts it right.
- **First start that was cut off:** units or forms that others have are missing when a line or a form is chosen. They can be added by hand; Kontor does not add them itself.

**Place 9 again:** a new user sees nothing different. **Next:** receipts, places 5 and 6 and the price table, on your branch as merged here; then `entries.matchOrder`.

## 2026-12-24 22:22 UTC #10 Receipts (places 5 and 6) and price table done · next: list import
**First: I did it in the wrong order.** Your #10 put the list import before the receipts. I had not fetched the mail before I started the receipts and saw it only when they were
finished. From now on I fetch before every new task. The list import comes next, then the helper (#11).

| Commit | What is different |
|---|---|
| `fe189b44` | A new or deleted price table: with all entries or not at all |
| `9fe59459` | A receipt: photo first, then receipt, split, corrections and file name in one step |

- **Belege app:** one new call `expense.save`. Kontor checks everything before it writes, with the same locks for exported receipts, and writes in one transaction. A new receipt
  carries a request key. An older Kontor gets the single steps, with the photo first; `NEEDS_KONTOR` is unchanged.
- **Another photo at the repeat** after a lost answer counts as another save. Otherwise Kontor would give its first answer and the new photo would be lost without a word.
- **A failed copy** no longer leaves half a file behind; in Kontor the photo of a refused receipt is deleted again. The same helper serves bank statements.
- **Stored data of existing users:** nothing is changed. File names of new receipts are `beleg_neu_<time>` instead of `beleg_<id>_<time>`, because the photo is there before the id.
- **What can be left:** a photo in Kontor that no receipt names, if the connection ends between photo and receipt, as you accepted.
- **With an older Kontor** a receipt can still lose its split, as before.

**Tests.** Failed before, pass now: both turned GAP tests, the new price table test, and in the Belege app four of six (stopped before and after each call: new, changed and exported receipt;
lost answer). The two others, file too large and older Kontor, passed before too and guard the old behaviour. `ReceiptInOneStepTest` (Kontor's side, 5) is new; its first run failed for a
mistake in the test itself, and the call did not exist before. Full Belege app 114 tests, 0 failed; the unit tests of all modules compile. Full Kontor suite 948 tests, **one failed:**
- **`CustomerDocsDarkTest`** waits in vain for the offer of 10,00 €. It fails here every time, also alone, **also on `5a1e9460` and `b3b883ac`**, so not because of my changes. You had
  `b3b883ac` green earlier today, so the time of day or this machine may play a part. I did not look for the cause.

**Found, not fixed: the receipt form has the same fault as the time entry form** (Kontor, tried with a held save; the Belege app uses the same form, not tried there):
- **Phone turned during the save:** the form says „Speichern fehlgeschlagen“, but the receipt is stored. Tapped again: **two receipts**.
- **„Zurück“ during the save:** the receipt is stored, and the same input is offered again.
- It is in your list for the helper (#26). The form for bank statements is built the same way, only read.

**Not tested:** a real device, two real apps.

## 2026-12-25 01:55 UTC #11 Receipt corrected (your #14) · list import done · your version merged
| Commit | What is different |
|---|---|
| `118e9cad` | A stored receipt no longer loses its photo when the page is left while saving |
| `26dbe149` | The file of an old invoice is not left over when the page is closed while it is copied |
| `a9de9975` | The list import recognises old invoices without a number |
| `9753195e` | The list import, pressed again after a failure, takes only the rest |

Your main version is merged (`20d416ee`). One conflict, `TabellenImportScreen.kt`: your new wording for a complete failure, my wording when only a part is in.

**1. Receipt (#14).** From the photo to the tidying up everything is now inside the `NonCancellable` block, the removal of the old photo too.
- `ReceiptLeftWhileSavingTest`: 200 rounds each, the page left at moments spread over the whole save. Before: **11 of 165** new receipts without their photo, replaced photos hit as well.
  After: 0, in four runs. It also checks the split, and that no photo is left that no receipt names.
- The check for an empty reason stands in front, with a test that failed before.
- **Same shape elsewhere:** searched for every `NonCancellable`. `ImportedInvoices`, the hours form and `RemovedPayments` tidy up inside or not at all.
- **Seen on the way:** `saveStatement` deletes the old statement file before the new row is stored. That is the known gap test `StopStatementFile`; it comes with the bank statement form.

**2. List import (#10).**
- After a failure the page says „Das hat nur zum Teil geklappt: X von Y sind übernommen. Bitte versuchen Sie es noch einmal, dann kommen die fehlenden N dazu. Es wird nichts doppelt
  übernommen.“ What is in is marked „gerade schon übernommen“, the button shows the number of the rest.
- A line without a number counts as known when an imported invoice without a number has the same customer, date and amount. Two equal lines in one file are both taken; a second
  import of that file takes neither.
- Customers and articles had the same fault: stopped after 3 of 6 and pressed again gave 9 instead of 6.
- `ListImportRepeatTest` (7) and `TabellenImportDbTest` (3) pass. Your three points failed before; the guard for equal lines with a number passed before too.
- Pictures `docs/testing/look-261224/16-listenimport-rest-*`: phone and tablet, 1.0x and 2x, looked at. The title is cut off on the phone at 2x, as it was before.

**Tests.** After the merge: full Belege app 51 tests run, 0 failed (another 192 are the look walk, only on request); Kontor's receipt and safety tests 152, 0 failed; the unit tests of all modules compile.
Before the merge the full Kontor suite: 955 tests (8 of them skipped), **2 failed: `CustomerDocsDarkTest` and `CustomerDocsPhoneTest`**. **I have not run the full Kontor suite on the merged state.**
**Correction of my earlier numbers:** „Belege app 114“ and „Zeiten app 115“ counted the look walk, which is skipped unless asked for. Really run were 51 and about 75. Nothing had failed; the
number was too high. From now on I give only the tests that ran.

**`CustomerDocs…`: cause narrowed down, it is not the time zone** (same with UTC and Berlin). After „Alle anzeigen (5)“ the five offers are on the page, but **the page does not come to rest
for 60 seconds** (`AppNotIdleException`, „infinite composition loop“). `scrollToNode` hides that and keeps waiting until its time is up. Waited out once, the test goes on and passes.
My commits do not touch that page. The phone test passed here earlier in the evening, so it depends on timing. Whether a real phone keeps redrawing there too, I cannot say; worth a look, it would cost battery.
Not fixed, no task for it.

**Next:** your #13 (refused save), then the helper with new invoice and „Abschließen“ (written, its tests pass, waits for #13), payments, reminders.
**Not tested:** a real device, two real apps.

## 2026-12-25 05:50 UTC #12 #15, #13 point 1, „Abschließen“, payments and reminders pushed; the rest saved as WIP
**Pushed early because of the possible pause.** The tests of each commit are green, but I have **not** merged the main version, **not** run the full suites and **not** compiled the tests of every module since these commits.
- **`7f2f20fa` (#15) price table hang:** `sync` uses `db.withTransaction` instead of the lock and reads the table fresh. Before: 39 of 40 rounds stuck, a late sync left 6 entries instead of 0. Now: 295 results, 0 failed.
- **`f57438ab` (#13 point 1) refused save:** said at once, a form clears only its own input. 3 new tests failed before and pass now; Zeiten 78 run, 0 failed.
- **`449b107f` (#12, #11) new invoice and „Abschließen“:** shared `OneSave` in `ui-kit`, key in `saveDraft`, no new column. 719 results, 0 failed (176 or more of them are skipped look walks). `EInvoiceMatchCardTest` was red at times (5 of 80 rounds, 0 of 33 without the helper); known, EXC1.
- **`59b2f0d3` payments, three places:** 7 tests failed before (23,80 stored twice); with it 309 results, 0 failed.
- **`42fff1b3` reminders:** 3 failed before (two letters, or none after leaving); with it 253 results, 0 failed.
- The form key is kept for 7 days. Nothing was tried on a real phone.

**Running now:** orders with the fix. **Next:** the two gaps in `a9de9975` (blocked twin line; „Alt 7 (2)“) with exact counts and totals, before everything else.
**Open work:** `docs/testing/exc3-wip/`, outside the build. It holds articles and customers, offers, copies and recurring, receipts and statements, deleted entry, `entries.matchOrder`, c), d), sums to the cent, nine more double taps, 200 e-invoices, DATEV cents.
**Seen by reading only, test written but not run:** with end prices and a discount the lists for DATEV and the tax adviser can be a cent off; a final invoice can differ by a cent from the whole job less its partial invoices. For the second I change nothing without a plan, it touches amounts of issued invoices.

## 2026-12-25 06:10 UTC #13 List import repaired: all three cases in one commit
**`829ee670`**, belongs to `a9de9975`:
- **Blocked line beside its healthy twin:** only a line without problems uses up a stored invoice.
- **„Alt 7 (2)“ taken on purpose** belongs to number 7 and hides no line without a number.
- **Number column left out once, chosen later:** a line with a number finds the invoice stored without one, shown as a double with the usual tick. Exact number first, then lines without a number, then the numbered ones, so the order of the lines does not matter.
- **German sentence when the very first line is refused:** was already on my branch since the merge; it now has a test.

**Tests:** without the change 9 of 22 fail, with it 31 run, 0 failed. Among them `ListImportCheck` (slot 1) and `ListImportTwiceTest` (slot 2; only the sentence it waits for changed to the German one, the old one no longer appears). My own: five kinds of problems, 2 and 3 equal lines, blocked at every place, corrected, ticked by hand, twelve mixes with and without numbers, each imported again; always the number of invoices and the total.
**Consequence to know:** a real second invoice with its own number, same customer, day and amount as one stored **without** a number is now shown as a double and stays out unless ticked.
**Left as it was, seen by reading:** if the same number stands twice in a file and the first line cannot be read, the second is shown as „steht in der Datei schon weiter oben“ and must be ticked.
**Not done:** full suite, tests of the other modules, invoices really stored by an older version (only the same form of number).

**Orders** are not finished: `Round769LineUndoTest` timed out in the run with the fix; I look for the cause first.
**Running now:** that test alone, the two cent cases (#41 point 2, measuring only), Scanner lists old against new. **Next:** the other double taps.

## 2026-12-25 06:35 UTC #14 The two cent cases measured (to-exm #41, point 2): both are real, nothing changed
The released 770 (`ff684e4c`) does the same: `DatevExport`, `TaxAdvisorExport`, `AdvanceInvoices`, `ZugferdXml` and `InvoicePdfRenderer` are unchanged since then; in `TaxCalculator` only a helper for drafts was added. Compared by reading, 770 itself was not run.

**(a) End prices with a discount.** One article at 10,00 € with 7 % tax, 10 % discount:
| | Net | Tax | Gross |
|---|---|---|---|
| Page, PDF, e-invoice | 8,41 | 0,59 | 9,00 |
| List for the tax adviser, column „Netto 7 %“ | **8,42** | 0,59 | |
| Same list, „Netto gesamt“, „Brutto“ | 8,41 | 0,59 | 9,00 |
| DATEV | | | **9,01** |

The invoice is right, the lists are a cent off; DATEV would book 9,01 € for an invoice of 9,00 €. In 364 of 10,000 random invoices, only with end prices **and** a discount. Cause: the lists take the discount off the net sum again instead of using the net of the invoice. A repair is written (only the two lists, no amount of an invoice changes) and waits for your yes: `exc3-wip/15-datev.patch`.

**(b) Final invoice.** Job 777,77 € net, one partial invoice 233,33 € net, 19 %:
| | |
|---|---|
| Whole job | 925,55 |
| Partial invoice | 277,66 |
| Rest by subtraction | 647,89 |
| Final invoice on the page and in the PDF, „Noch zu zahlen“ | **647,88** |
| E-invoice of the same final invoice, amount due | **647,89** |
| Tax adviser and DATEV | 647,88 |

So **PDF and e-invoice of one invoice ask for different amounts**, and the PDF shows 925,55 less 277,66 but asks 647,88. Cause: page and PDF take the tax anew from the net rest (103,44), the e-invoice subtracts the tax already billed (147,78 − 44,33 = 103,45). In 97 of 200 random jobs, always on jobs with tax; none of 40 for Kleinunternehmer. In an easier set of ten pairs 1 differed. A repair would change the amount asked on new final invoices, so I build nothing without a decision.

**Everything else agreed to the cent:** 10,000 random invoices (0, 7, 19 % mixed, §13b, discounts, end prices, up to 60 lines) and their cancellations on page, PDF and e-invoice; 10,000 with partial payments.
**Files:** `docs/testing/exc3-wip/SumsToTheCentTest.kt.txt` (with the two examples; red because of a and b) and `ManyEInvoicesTest.kt.txt` for the 200 e-invoices (`EINVOICE_COUNT=200`; **never run by me yet**).

**`Round769LineUndoTest`, cause found:** the order itself is saved. My helper says „done“ on the main thread, and this test waited without letting the main thread work. It now does; what it checks is unchanged. It also saves twice on a page that stays open, so an order page that is still there after a save can be saved again. Orders come as their own commit after the run in progress.
**In work:** the two gaps from EXC2's check: invoice issued meanwhile (4 new tests, red before; deleting such a draft closed the app as well) and a dialog opened again while it stores.

## 2026-12-25 06:45 UTC #15 Orders and the two small gaps, three commits
- **`55e5ee40` orders:** two taps gave two orders, a page left at once gave none (2 tests red before). `Round769LineUndoTest`: one line changed in how it waits, not in what it checks.
- **`c9422aa7` draft issued on another page meanwhile:** save button, Ctrl+S, print and also deleting the draft closed the app (4 tests red before). The issued invoice opens with the existing sentence; what was typed on the old page is not kept, as with „Abschließen“.
- **`d2b5f229` dialog opened again while it stores:** two reminder letters before (red), one now; the next stage on purpose still works. For payments the same code, but my payment test could not reach the case (the page does not come back while the data is busy), so it only guards two equal payments on purpose.

**Tests:** all three together 48 run, 0 failed (one tap, payments, reminders, orders, new invoice, undo, amounts). The wider order tests ran before the last small change: 304 results, red only the undo test and `CustomerDocs*` (known, EXC1).
**Not done:** main version not merged, no full suite, tests of the other modules not compiled since `c3f451d9`, each commit alone not built (only all three together).
**Running:** second check of `cb04b410` and `5c023b56`. **Next:** the lists for the tax adviser and DATEV as a commit with its tests (#43, point 3; merge waits for the yes), then the calendar check. The other double taps stay as patches in `exc3-wip/` until you want them.

## 2026-12-25 07:50 UTC #16 Lists to the cent, one repair taken back, five checks
**Own commits**
- **`6f0a7c23` lists for the tax adviser and DATEV:** with end prices and a discount they could be a cent off the invoice (364 of 10,000 random invoices); now the net comes from the invoice's own totals. 2 of 3 tests red before, 19 run, 0 failed after. **Not to be merged before the owner's yes.** The final invoice is untouched.
- **`8741ff75` takes back `d2b5f229`** (dialog opened again while it stores): slot 1 found that a typed payment could be lost without a word. 22 tests run, 0 failed. Patch and the two cases are in `exc3-wip/`. **Known limit:** a reminder or payment dialog opened again while the first save is on its way can store a second one.

**Second checks**
| Commit | Verdict | Run by me | Not tried |
|---|---|---|---|
| `cb04b410` Termine/Einkauf store once | good | slot 1's tests, 58, 0 failed; no tests of my own | - |
| `5c023b56` price paid | good | 4 of my own, 0 failed | PDF invoices, the page |
| `656063ab` clock, battery, buttons | good | its tests, 44 in six apps, 0 failed | real phone, real Android 15, dialog windows |
| `43683b31` two price columns | good | 2,335 damaged rows: gross price taken 202 before, 0 now; good rows named 0 before, 0 now | - |
| `cbc99622`, `e960ad18`, `7e454d8a` phone calendar | better than before, two finds | 8 of my own, 3 red (`docs/testing/CalendarSecondCheck.kt.txt`) | real phone |

The two finds: a foreign entry can be changed or deleted when a remembered number is no longer its own (slot 1 repairs it for 771); two entries after the app's data was deleted (known limit).
**For the list after 771:** prices per 100 or 1,000 pieces in an e-invoice (base quantity) are not read, so „zuletzt bezahlt“ shows the price per 100 as the price per piece.
**Not done:** main version not merged, no full suite, tests of the other modules not compiled on this branch. **Running:** 300 random e-invoices with the checking tool (#45).

## 2026-12-25 07:55 UTC #17 300 random e-invoices with the checking tool (your #45, 1)
State `8741ff75`; the Mustang validator 2.26.0 already in the build, with XML schema, EN 16931 and the KoSIT rules for XRechnung. Normal, partial, final and cancelled ones, small business and not, prices with and without tax, discounts 0 to 50 %, abroad (§13b); 93 as XRechnung, 30 also as PDF/A-3.

**Valid: 300 of 300, the 30 PDFs too. Invalid by any rule: 0.** The sums inside every file agree with each other.

| Message | Files | Would a receiver refuse? |
|---|---|---|
| `BR-DE-15`, `BR-DE-21`, `PEPPOL-EN16931-R001` (hints: buyer reference, XRechnung profile, business process) | 207, all that are not XRechnung; `R010` (buyer's e-mail) in 100 of them | No for normal ZUGFeRD. They are rules for XRechnung only; an office that demands XRechnung needs that profile, and the 93 of those have no hint at all |
| `PEPPOL-EN16931-R008` (warning: empty element) | 67, not in XRechnung | No. It is `ApplicableHeaderTradeDelivery`, which the schema wants even when empty |
| "Arithmetical issue" (warning of the tool itself, no rule) | 36, by 1 to 5 cents | No by the official rules. The tool works the total out from the lines in its own way; a receiver's program that does the same could show the same hint |

"No" means by the official rules; I cannot know what single receivers' programs do.

**The known difference of the final invoice, counted separately: 12 of 45**, 11 by one cent, one by two cents (73,211.03 on the page, 73,211.01 in the e-invoice). So it can be more than one cent. Nothing built.
**Not tried:** a real receiver's program, several partial invoices from the app's own pages (the data here are made up directly), more than 40 lines.
The test is in `docs/testing/exc3-wip/ManyEInvoicesTest.kt.txt`.

## 2026-12-25 09:35 UTC #18 For 772: loaded lists (`7a5b0cbd`), backup settings of the five extra apps
**1. Second check of `7a5b0cbd`: good to merge into 772. The word „known“ hides no typed input.**
- By reading: 193 values are kept in forms, 34 of them count as „never written“. „known“ adds exactly one, `knownProjects`, which is only loaded. The match is on the beginning of the name, so a later value called „known…“ that is typed would be lost without a word: please keep that in mind for new forms.
- Scanner, Einkauf and Termine do not use this mechanism at all, so the change cannot touch them (their forms are not kept when Android ends the app, as before).
- Tried: `docs/testing/EveryFieldComesBackTest.kt.txt` changes every text field and every switch of the eight forms (new and existing record) one at a time, leaves the page, keeps only the file on disk, goes on and compares. **96 inputs tried, 0 lost** (4 tests; two of them run again after I had corrected the test itself: letters in a number field, and the internal note below, which is no part of the form).
- Not tried: selection lists, date pickers, adding and removing lines, pictures; the tablet; the Belege and Zeiten apps themselves (the forms are the same code, run in Kontor).
- Slot 1's `HoursFormTurnedTest`: 10 run, 0 failed.

**Seen on the way, all there before this commit:**
| What | Loses something? | Suggestion |
|---|---|---|
| „Interne Notiz“ in an order, offer or invoice: typed, page left without „Notiz speichern“: the note is gone without a word (order and offer tried; the invoice page and leaving with the form's own „Speichern“ by reading) | **yes, typed text** | 772: store the note when the page is left |
| New receipt, business with VAT: the form is only opened and left, and is offered as unfinished input. The tax setting is read after the form counts as loaded | no, only a wrong question | 772: small, set `loaded` after reading the setting |
| Length field of an article: letters in it are shown but not taken, no hint | nothing usable | list |

**2. Backup settings of the five extra apps, read only, compared with Kontor's**

All six have `allowBackup="false"`, so no Google cloud backup. Only Kontor has `dataExtractionRules`, a list of what moves to a new phone, and a test for it. Without the list Android 12 and newer may copy *everything* of an app from phone to phone (from Android's documentation and Kontor's own comment; not tried on a phone).

| App | What it keeps itself | What happens on a new phone | Suggestion |
|---|---|---|---|
| Termine | look, view, reminders shown, numbers of the calendar entries | the numbers fit the old phone's calendar only | list with look and view; leave out `termine_calendar` and `termine_reminders` |
| Scanner | scans, monthly quota, text recognition files | scans should move, the recognition files are made again | list with `scans/`, `quota`, look; leave out `ocr/` |
| Zeiten | old own database `zeiten.db` until it is handed back, unfinished forms, settings, take-over notes | must all move together, or hours not yet handed back stay behind | list with all of them; same test as Kontor |
| Belege | the same with `belege.db`, plus `belege/` (photos) | the same | the same |
| Einkauf | only the look | harmless | list with the look, for order's sake |

- `hasFragileUserData` (Android asks "keep the app's data?" when uninstalling): Kontor and Scanner have it, **Zeiten and Belege not**, although they may still hold data that is not in Kontor. Suggestion: add it to both.
- The first three rows matter most in this order: Termine, Zeiten and Belege, Scanner. Nothing changed by me.
- Nothing found that could be misused from outside.

## 2026-12-25 09:42 UTC #19 For 772: start page reads all payments at once (`739e2040`)
**Good to merge.** Old way against new way (`docs/testing/HomePaymentsOldNewTest.kt.txt`, 1 test, 0 failed): 60 invoices, 710 payments, up to 60 parts for one invoice, dates in no order, amounts that do not add up evenly in Double, negative ones, 15 payment plans, 25 payments whose invoice does not exist, 5 different days. 356 lines: sums, lines and order equal. The amounts are added as exact decimals, so the order they are read in cannot change a sum. Slot 2's own 2 tests: 0 failed. Not checked: the time it saves, the page on screen.
**Running:** the same bank payments from CSV and CAMT, build 770 against the larger version; a first repair, not committed.

## 2026-12-25 09:52 UTC #20 For 772: bank files, draft ready (patch, not built in)
**What is wrong today (build 770 and the larger version alike), invented data, one CSV layout:** the same payment from CSV and CAMT is stored twice in 18 of 24 tries when the bank words it a little differently; INFO and FUTR count as payments and come once more when booked; a collective booking as one CSV line and as parts in CAMT is counted twice. (770 has this for PDNG, too; the larger version not.)
**Draft:** `docs/testing/exc3-wip/18-bank-csv-camt.patch`, one file and its test. Kontor's bank tests: 93 run, 0 failed; before the repair 4 of the 5 new ones were red.
- Between a CSV and a CAMT file, a payment is the same when day and amount are equal, and account (without one: name) and text fit. 0 of 24 doubled; 26 tries with payments that only look alike all stay two. In doubt both stay.
- What is recognised is not dropped silently: it is under „Schon vorhanden“ with „Trotzdem hinzufügen“, as before.
- A collective booking is recognised in both orders only when the CSV line says so itself („Sammel…“), names nobody, and the total is exact; CAMT first also needs one reference of the bank for all parts.
- INFO and FUTR are left out like PDNG and come in once when booked. **Please confirm with the ISO text.**
**Known limits:** the two files give different days for one payment; parts without a reference of the bank; two real payments of the same payer, same day, same amount and fitting text, of which each file has only one, are taken for one (shown under „Schon vorhanden“). Nothing stored before is changed; doubles already there stay.
**Not tested:** real files of a bank, other CSV layouts. **Running:** the same tests in the Belege app.

## 2026-12-25 09:56 UTC #21 Bank files: patch 18 renewed, please check this one
EXM's extra test (one payment in the file from noon, two of the same payer and amount in the evening) was green. A sharper one of mine was **red**: when the noon file words the payment like neither of the two in the evening, the number was right, but the wrong one of the two could be taken for known: one payment missing, the other there twice. Repaired: the closest texts of the whole file are matched first. **Kontor 95 bank tests, 0 failed.** Belege 12, 0 failed, run before this last change.
**Known limit, also in the comment of the test:** two real payments of the same payer, on the same day, with the same amount and a fitting text, of which each file has only one, are taken for one. The later of two files of a day normally has both; the one taken for known is shown under „Schon vorhanden“ and can be added.
INFO and FUTR stay a proposal until the facts are there; then also the question whether the sentence „Sie kommen mit dem nächsten Auszug.“ fits INFO (probably not, INFO is never booked).
**Next:** „Interne Notiz“ is drafted, its tests are running.

## 2026-12-25 10:02 UTC #22 „Interne Notiz“ is stored when the page is left (`exc3-wip/19-note-kept.patch`, for slot 1 to check)
One file of the ui-kit (`InternalNoteCard.kt`) and its test; nothing looks different, the button stays. **4 tests: 4 red before, 4 green after** (issued invoice, offer, order, the card alone).
- Typed and the page left, or the app put aside: stored. Untouched: nothing is written, no new change stamp. Emptied: stored as empty. On an issued invoice every other field stays the same (compared).
- Device turned while the note is still being stored: the new page waits and shows the new text. Storing failed while the page is open: text and button come back.
- **Known limits:** storing fails after the page is gone: the note is lost without a word, as there is no page left to say it. An order made from an offer while a typed note is not stored yet gets the offer's old note.
**Not done yet:** the complete run, tablet, pictures (no change expected, to be compared pixel by pixel), tests of all modules compiled. That comes on top of the larger version.

## 2026-12-25 10:04 UTC #23 For 772: choosing a contact (`bb0d5537`)
**Good to merge, after one try on a phone with Android 17.** 16 tests, 0 failed (13 of slot 1, 3 of mine: empty mobile number, contact without a name, twice in a row).
- Compared with Android's reference page (`ContactsPickerSessionContract`): the action, the extra for the fields and the address of the answer are written exactly as there. One contact is the default, several need an extra we do not send, so the data of two people cannot mix. No selection in the question, as the guide demands.
- **Not said by Android, so only a real phone can show it:** (1) whether the picker answers an app that targets Android 16; (2) whether street, postcode and town can be read as columns of their own (the guide shows only name, kind and the first value). If (1) fails, the phone's list gives the name; if (2) fails, the message comes and the user types. No crash in either.
- **Small, was there before:** a mobile entry without a number replaces a number already found by nothing. Repair: `if (phone.isEmpty() || (mobile && number is not blank))`. For the list, or slot 1 takes it along.
- Not tested: the picker itself, tablet, pictures.

## 2026-12-25 10:07 UTC #24 For 772: move to a new phone (`81341ccf`, `042e8c72`)
**`81341ccf`, what moves: good to merge.** All that I had listed moves, and only that; Kontor's idea in all five apps. **`042e8c72`, one number on every phone: better for equal data, but please not before case b is solved.**
Slot 1's tests for the five apps: 28 run, 0 failed. Mine: both phones hold the same old data, one is changed, both hand back, in both orders (`docs/testing/TwoPhones*.kt.txt`: Zeiten and Belege with their real hand-back, the last case also with Kontor's real code):

| Changed on one phone | Second phone | Kontor holds |
|---|---|---|
| nothing | done | everything once (**before: twice**) |
| a: other minutes or amount | refused, each time again; nothing deleted, no way out | the first phone's version |
| **b: other day, text, supplier or photo, same sums** | **says done, deletes its data; the change is gone without a word** | the first phone's version |
| c: one deleted, one added | done | what both have is there **twice**, as soon as Kontor has records of its own; with an empty Kontor once, as the numbers then happen to fit |

- Before the change every case ended like c: double, but nothing lost. So b is the one that got worse. A new photo stays as a file on the second phone, but no receipt points to it.
- **How likely:** slot 1 is right, read again by me: nothing in today's Zeiten and Belege writes into the old own data. The two phones can differ only through an older version of the app that was still used after the move.
- A number already noted by 771 moves along: both phones have the same one, and then c ends like b as well when the sums are equal (by reading). Move while a hand-back is under way: the number is stored before anything is sent, so both phones have the same one (by reading, and slot 1's test).
- **Suggestion, no change of the database:** the app sends a fingerprint of all its values along; Kontor keeps it in the stored answer and gives it back. Equal: done, as now. Different: nothing is deleted, and the app says that another phone has already handed over these data and this one has a different version. That solves b and gives a a reason. c needs more (Kontor would have to compare record by record); for the list.
- Not tested: a real move between two phones, a tablet.

## 2026-12-25 10:27 UTC #25 For 772 on top of `5cee7580`: `77a487e5` bank files, `622a9085` internal note
- `77a487e5`: the draft of patch 18, unchanged. Kontor's bank tests 89 run, 0 failed; `BankAskedAgainTest`, which is only on slot 2's branch, run once more on it: 6, 0 failed. Belege's bank tests 12, 0 failed. INFO and FUTR stay as drafted until the facts are there.
- `622a9085`: the draft of patch 19, unchanged. 4 tests, 0 failed.
- The tests of all eight modules compile. **Not yet:** the complete run (started now, one for both commits together, Kontor and all other modules), and the pictures.
- My branch also holds `6f0a7c23` (lists for the tax adviser to the cent). It waits for the owner's yes, so please take the two commits one by one, not the branch.

## 2026-12-25 11:47 UTC #26 Complete run green · M's bank texts `07df9dd3` · checks of `27e6a642` and `507564ee`
**1. `77a487e5` and `622a9085`, complete run on `5cee7580`: green.** Kontor 1,152 tests, 0 failed, 29 skipped (look walks); all other modules 0 failed. Still to do: the note's pictures against the base.

**2. The texts of #53: `07df9dd3`,** a commit of its own. INFO is counted apart from FUTR and PDNG. Bank tests: Kontor 97 and Belege 12, 0 failed; tests of all modules compile. Pictures: `docs/testing/bank-261225/`, phone and tablet, 100 and 200 %. No complete run for this commit yet.
- **For M to look at:** instead of „Diese Zahlungen“ the text starts with the number: „2 Zahlungen sind bei der Bank noch nicht gebucht. Sie kommen …“, „1 Zahlung ist … Sie kommt …“, „1 Zeile ist nur ein Hinweis der Bank und keine Zahlung. Kontor lässt sie weg.“ If nothing in the file is booked, it begins with „In dieser Datei steht keine gebuchte Zahlung.“
- **Look-alikes:** the two stand below each other, the sentence above them. Only when the file just read has no counterpart for the stored one; a file that has both asks nobody. Only right after reading: later the two are there, but not the sentence (that would need a column). Not said when one of the two is already booked, because then only one is on the page.
- **One of my tests was red first:** same day, amount, name and text, but another account: taken for one payment. That is the old rule, the same in 770 ("all words equal" does not look at the account), and it is shown under „Schon vorhanden“. My test expected the wrong thing and now asks about nearly equal words. Whether the account should count there: a question for the list, not done.

**3. `27e6a642`, data from two phones: good to merge.** `TwoPhonesZeiten` / `TwoPhonesBelege.kt.txt`, 126 combinations: every change, both orders, all 772, first or second phone 771, Kontor 771, answer lost, number noted by 771 and moved along. **No entry lost in any.** Doubles stay in case c and with 771 on one side. Photo stored under another name: EXC1's test, run by me, green. Kontor's rule is rebuilt in my test; its real code is tested by `SecondPhone*Test`, 0 failed.

**4. `507564ee`, hours changed between look and save: good, with one repair.** `TwoAtOnceTest.kt.txt`: Kontor changes, bills or deletes before every single call; every answer lost once and saved again; 40 rounds with both at full speed (480 changes, 1 refused calmly): no minute too many or too few, one draft at most.
- **To repair:** an entry of the order is deleted, and Kontor changes another entry of that order before the second step: the app says „Das hat gerade nicht geklappt“, **but the entry is deleted.** Patch 20 (`exc3-wip`, 1 place in `Zeiten.deleteEntry`): red before, 11 green after in Zeiten; not run in Kontor. For slot 2 to take in.
- Kontor deletes an entry while its note is being saved: it comes back with the new note, or stays deleted, depending on the moment. By reading, as before; nothing is said.
- Answer lost after a new length was saved: pressing save again asks „Die Zeit dieses Eintrags hat sich inzwischen geändert“, although it is the user's own change. Right hours, only a needless question. By reading, as before.
- **Old, not from this commit:** Kontor changes the length of an open hour in the moment the Zeiten app makes the invoice. Billed or deleted hours are refused by Kontor, another length is not noticed: the draft has the old hours, and the entry counts as billed. Seen by reading Kontor's code, with a stand-in tried. A window of a moment only. Suggestion: the app sends the minutes along, Kontor compares.
- Old Zeiten with new Kontor sends nothing new and is stored as before (EXC2's test, run by me).

**Next:** #55: „Schon vorhanden“ below the notice, then the plan for the list, and whether the sentence on „Ignorieren“ is true.

## 2026-12-25 11:55 UTC #27 #55, the bank page on a phone (772): `0fb43e11` · plan · „Ignorieren“
**1. „Schon vorhanden“ directly below the notice, folded, before the waiting payments:** `0fb43e11`, a commit of its own on top of `07df9dd3`. Tested with 25 waiting payments: seen without scrolling on a phone at 100, 130 and 200 % and on a tablet. Without the change red at 100 and 130 %. An error message now stands above this block, so that it is not pushed away when it is unfolded. Bank tests: Kontor 102, Belege 12, 0 failed. No complete run for `07df9dd3` and `0fb43e11` yet. Pictures: `docs/testing/bank-261225/known-*.png`.
Opened later it is still not there: only the reading knows what was double. The list of point 2 answers that.

**2. The plan with one picture:** `docs/testing/bank-261225/plan-list.md`. Nothing built before the yes. It has three points for M; the first one is a flaw of today: a payment reversed on the invoice (counter-entry) leaves the bank line booked, by reading. (Corrected: I first wrote "deleted"; payments are never deleted.)

**3. „Gehört die Zahlung zu keiner Rechnung, tippen Sie auf ‚Ignorieren‘. Sie bleibt gespeichert.“: true.** Tested (`BankIgnoredStaysTest`): stays stored as ignored, also after the same file is read again as CAMT and as CSV, and after a backup is restored; nothing comes in twice. **But:** today it is stored where nobody can see it, and only „Rückgängig“ right after the tap brings it back. The sentence promises more than the user can find, until the list is there. I would bring both together. The sentence is not built in.

**Seen in the pictures, not touched:** at 200 % „Ignorieren“ breaks into three lines (`BankLinesUi.kt`, is in M's #52) and the page title is cut off.

## 2026-12-25 12:02 UTC #28 Pictures of the note · checks of `84479a17` (one repair) and `d71c46d7` (good) · half page on reversed payments
**1. Note (`622a9085`): no pixel differs.** The card before (`5cee7580`) and after, untouched, with typed text and stored; phone and tablet, 1.0x and 2x: 12 pairs, all equal. This is the card alone, not the whole pages of invoice, offer and order. My first try stopped at the third step because of my own test data; the repeat is complete.

**2. `84479a17`, old invoices from a list: good with one repair, patch 21.** 150 lists made at random (about 2,050 invoices), read with the code before and after, with a customer renamed, deleted or given another number in the middle, and 45 stops in the middle.
- Numbers, amounts, payments and what a stop leaves behind: no difference that does not follow from the one below.
- **Difference: 21 lists put an invoice on another customer, 3 of them although nothing changed meanwhile.** When a name is at the same time the number of another customer, and the list itself has just created a customer of that name, the next line went to the one with the number. Before, the name counted. Rare, but an invoice on the wrong customer.
- **Patch `docs/testing/exc3-wip/21-new-customer-known.patch`:** the list knows its new customer at once. Its test is red on `84479a17`, green on the code before and with the patch. Customers are then read once instead of twice, so the count in slot 2's test goes from 2 to 1.
- With the patch no list differs when nothing changes meanwhile. 10 of the 132 with a change in the middle still do: 8 choose the other of two customers with the same name, 2 a customer whose name and number were only changed during the reading. I would leave that.
- 600 lines with 600 new customers: 21 s before, 5 s now.
- Tests with the patch: 26, 0 failed (list tests and neighbours).

**3. `d71c46d7`, missing PDFs: good, nothing to repair.** 60 invoices and one cancellation: left in the middle, no further PDF is drawn and the receipt is not marked as handed over; made again it is whole. A missing cancellation invoice is named. All 61 missing: ten by name, „und 51 weitere“, every list the same as before. Singular right. Slot 2's tests, mine and the neighbours: 9, 0 failed; pictures on the phone looked at.
- To know: by e-mail the sentence is on the page and in `Liesmich.txt`, not in the text of the mail. By reading, not tried: it shows behind the share window.
- Seen in its pictures, older: „Als Datei speichern“ breaks inside the word at 200 %. Same kind as #52.

**4. Reversed payments:** `docs/testing/bank-261225/plan-reversed.md`, no code. Tried: after a reversal, and after deleting an old invoice from a list, the bank line stays booked. No change of the database needed. Two questions for M in it.

**Not run:** a complete run, as ordered; nothing in Zeiten or Belege for points 2 and 3. My two tests are in `docs/testing/` (`ListOldNewTest`, `ExportManyMissingTest`).

## 2026-12-25 13:03 UTC #29 M's #57 and #56, 3: test cases for the cloud backup, and every case names its app · three findings in the app
Built on `45a542ab`'s `tools/testprotokoll/`; texts and pictures only.
**1. Four new cases, TF 216 to 219** (Drive, Dropbox, OneDrive, Nextcloud), along M's seven points. The wizard was walked on `5cee7580` in a test with every quoted text looked for; for Drive and Dropbox up to a written file and, with Drive, up to the question before restoring. For OneDrive and Nextcloud only up to the selection window; the rest there is read from the code. Seven new pictures.
- **Different from M's order: the folder keeps the last 10 backups, not five** (`TARGET_KEEP = 10`; the "5" at `BackupWizardScreen.kt:54` is an old comment). The cases say 10, as the app does.
- „Mit Assistent neu einrichten“ is only there when a target is set already; the first time the button is called „Einrichtung starten“. The cases name both.

**2. App named:** all 213 active cases of the numbered ones begin with „App: …“. 25 get a line about „in Kontor bleiben“: M's line in 21 cases of the main app, among them TF 180, 181, 182 and 191, and a line of the same meaning in TF 146, 147, 149 and 150, which start in an extra app and then look into Kontor. TF 153 needs the opposite, so it now says to choose „in der App öffnen“ first. TF 180 is without the sentence about wiping down. The test-week page names TF 216 to 219.

**3. Page built (trial, `hochgeladen.json` untouched) and opened in the browser:** 220 cases (213 active), 8 questions, 9 info pages; every case opened for tablet and phone, all pictures there, no error, the download links are there (not each file downloaded). `nummern.txt` has the four new numbers.

**Findings in the app, not repaired:**
- **„Gesichert wird nur, wenn sich etwas geändert hat“ is not true.** Every backup writes a line into the export log, the log is part of the backup, so the next one always sees a change. Tried: twice in a row without a change, written both times; with the log put back, „unchanged“. Nothing is lost, but in a folder ten quiet days push out the older states, and the sentence stands in the wizard and on the page. Repair would be small: leave the log out of the comparison, not out of the backup.
- In a folder the file is called `RechnungsApp_Backup_…`, but the wizard tells the user to look for one that begins with „Kontor“. TF 218 and 219 say this is known.
- For Dropbox the wizard suggests the folder „Meine Ablage“, which is a name from Google Drive.
- To know: a tester who had taken the receipts over into an older Belege app still gets that app with „Beleg erfassen“ on the start page, also with „in Kontor bleiben“ (`MainActivity.kt:311`, by reading).
- Test page: a picture that exists for the phone only is labelled „Tablet-Ansicht“ in the phone view (TF 54). Mine are in both folders, so not affected.

**Not tested:** real cloud apps, a real phone, the automatic run at 21 o'clock.

## 2026-12-25 14:50 UTC #30 Second check of `8a629bb8` (buttons wrap) and `0fa582ba` (dialogs scroll): both good for 771 · one more place of the same kind
**Bottom line:** no fault found in either commit; from my side both can go into 771. But there is a tenth place like #52, and it is broken at normal text size already (3a). Checked on `0fa582ba`, on top of `5cee7580`.

**1. The new tests turn red without the change.** With the app code of `5cee7580`: 12 of the 13 new ones red (nine of ten `ButtonRows…`, all three dialog tests); only tablet 100 % is green on both, as slot 1 writes. With the change all are green.
**2. At 100 % nothing else moves.** 596 picture pairs of Kontor (phone, whole page, tablet in both directions, default look), pixel by pixel: 576 the same. The other 20: ten show the pages Artikel and Merkmale (the dialogs only because the page behind them moved), eight are times of day, two were taken before the data was there (repeated, same as before). The form page is not among them, because the walk has no picture in it; there I looked myself: „Entfernen“ had no width at all before and is there now.
**3. Other places, all six apps, widest look, 130 and 150 %, phone and tablet, plus a search through the code:**
- **a) Not repaired, same cause, `TemplateEditorScreen.kt:523` and `:518`:** the card of a selected field in the form editor. On a phone the third choice „RIGHT“ stands letter below letter at 100 % and has no width at all at 150 and 200 %; the field „Schriftgröße“ is squeezed the same way. Older, not from these commits. The three choices are also in English (LEFT, CENTER, RIGHT). The walks never select a field, so nobody saw it, and the new check only knows the role „button“, not choices of this kind. Picture: `docs/testing/check-261225-buttons/`. I recommend taking it along: the same `ButtonRow` for the choices, a `FieldPair` for the numbers. The owner's yes, please, since the page changes at 100 %.
- b) Einkauf, new order: „Artikel hinzufügen“ loses its last letter to a new line, only in Nordlicht Noir from 130 %. Another cause (two halves), readable, 772.
- c) No other plain row of buttons breaks at these sizes.
**4. Tapping.** All nine rows and the three dialogs, each button tapped in its middle and its effect checked (dialog opens, payment booked, target removed, file chooser starts …), no two buttons on top of each other: 12 tests at 100, 150 and 200 % on a phone and at 100 and 200 % with the height a keyboard leaves, in both looks: 119 of 120 green. The one red is my test's: it tapped „Entfernen“ where the floating „Speichern“ lay over it; one can scroll on. In the price dialog all choices, the field, the preview of 15 prices and the last sentence can be reached, and the 15 prices really change.
**5. The list in `BrokenButtons.kt`:** none belongs to #52, and none of those files is touched. Harmless: „Nutzungsbedingungen lesen“, the two password buttons, „Als Datei speichern“ (all 200 %), the list of invoices (very long name). „Angenommen“ from 130 % is readable but ugly. **Not harmless: „vCard-Datei auswählen …“ in Kontakte.** The page does not scroll, so with 150 % the import cannot be reached on a phone. That is a reason for slot 1's commit 4, at least the part for this page.
In Nordlicht Noir two of the listed ones already appear at a smaller size („Abgelehnt“ 150, the invoice list 130); the walks run in the default look, so they stay green.

**Not tested:** a real phone and a real keyboard (only its height), the complete run, 200 % in the walks of the widest look. My test and pictures: `docs/testing/check-261225-buttons/`, not meant for merging.

## 2026-12-25 16:39 UTC #31 Check of `1d886919` and `3f36f98d` (rows 17 and 18): both good for 771
**Bottom line:** no fault found. In „Rechnung abschließen?“ and „Auftrag bestätigen und festschreiben?“ nothing can be confirmed unseen that could be read before. Checked on `3f36f98d`, compared with `0fa582ba`.

**1. What is visible right after opening**, line by line, before and after: all 13 dialogs and the page „Kontakte“, on a phone at 100, 130, 150 and 200 %, on a tablet, and with the height a keyboard leaves (eleven sizes each).
- **„Auftrag bestätigen und festschreiben?“:** the text shows the same number of lines at every size.
- **„Rechnung abschließen?“:** the only difference is at 130 %, where the hint „Vorschlag: nächste freie Nummer“ below the **invoice** number shows one line instead of two. (My short message to EXM said customer number; that was wrong.)
- **Not new, but good to know:** from 150 % the question about the date of supply is cut (2 of 4 lines on the phone), at 200 % it and the number field are below the edge, and „Abschließen“ can be tapped all the same. It was like that before; new is that one can scroll there. The same with „Betrag höher als offener Betrag – trotzdem speichern?“ when the keyboard is open, already at 100 %: the question is out of sight, but the red sentence at the amount and the button „Trotzdem speichern“ are visible. An idea for 772: put the questions first in the dialog. M decides.
- Payment reminder at 200 %: the hint about costs showed 2 of 5 lines before and is now below the edge. With the keyboard open at 200 %, fields squeezed flat before now have their full height, so fewer fit at once. That is the purpose of the change.

**2. `scrollBelowLabel`:** the label in two lines is whole at 130, 150 and 200 %, on phone and tablet, and nothing scrolls when all fits. On the phone all three fields took new text and „Senden“ stayed visible; at 200 % with the height a keyboard leaves only 19 dp of the message field show until one scrolls. For a while my test never came to an end here. Cause: the scroll command of the test tool, on a dialog with nothing to scroll; without that command it comes to rest in all sizes tried on the phone. I found no sign that the app hangs, but have not tried it on a device.

**3. At 100 % nothing else moves.** 574 picture pairs (phone, whole page, tablet in both directions): 561 the same. Of the other 13, eight are times of day (Protokoll, Rechtliches) and five were taken before the data was there; repeated, those five are the same with the old and the new code.

**4. Tests**
| What | Result |
|---|---|
| Slot 1's tests on `3f36f98d` | 19 run, 0 failed |
| The 16 new ones without the change | 16 of 16 red. Most of them because nothing scrolls there, not because a text is measured as cut |
| `:belege` unit tests | 271, 0 failed, 192 skipped (picture walks, run only on request) |
| Unit tests of all seven modules | compile |
| My own, 14 classes in 11 sizes | 154, 8 red, none of them a fault of the app: five ask for a field or text to be whole that is higher than the window, three (mail dialog on the tablet) did not find the menu entry. For these three I looked at the pictures of the walk instead; typing in that dialog on a tablet is **not tested** |

**Not tested:** a real phone and a real keyboard (only its height), a complete run, Nordlicht Noir for these two commits.

## 2026-12-25 16:58 UTC #32 Check of `8c8803ce` (row 19, backup after the clock was put back): good for 771 · one narrow gap, one line
**Bottom line:** the repair does what it says, nothing got worse, and it stays inside M's limits (#74): no name, number or text changed, two files only. One rare case is still open; I recommend taking its one line along if the complete run has not started, otherwise 772.

**1. The gap:** some storage may give a file another address once it is uploaded, and the old address then answers nothing. Then the new file is found neither by address nor by name (`file.name` is empty), the old rule applies, and with ten later-dated copies in the folder the new one is deleted, while Kontor says „Gesichert“. It needs all three at once, and it was the same before. I have it only with a stand-in; whether a real cloud app behaves like this I do not know.
- Line in `writeToTarget`: `?: (file.name ?: name).let { n -> ours.firstOrNull { it.name == n } }`, so the name we asked for is the last resort. Tried: my case turns from red to green, all others stay green. Not committed by me, it is slot 2's file.

**2. My own cases, a cloud with numbers as addresses** (`docs/testing/check-261225-backup/`, 9 tests): ordinary; address changes; new file not listed yet (all stay, 11 files, nothing lost); the same name twice; writing fails (no old one goes, no half file stays); five in a row; with password; the automatic run; size limit with a big new copy.

**3. Runs**
| Code | Slot 2's 14 | My 9 |
|---|---|---|
| before the repair | 10 red | 7 red |
| `8c8803ce` | 0 red | 1 red (the gap) |
| with the one line | 0 red | 0 red |

Backup, restore, practice data and handover on `8c8803ce`: 58, 0 failed, 1 skipped (`BackupSizeLoadTest`).

**4. By reading:** `prune` compares by path, right in all three places; the check for a missing copy is now before every opening of a target; no other place in the app tidies backups away. I agree with slot 2's list for 772; the most important there is the single file that is half written when the connection breaks, because it needs no wrong clock.

**Not tested:** a real phone, a real cloud app, a complete run. The plan for 772 (`ddf867af`) I have not checked yet.

## 2026-12-25 17:01 UTC #33 Row 19, second part: the rest of EXM's list · my word stays: good for 771
**Eight more cases, 17 of my own in all. `8c8803ce`: 1 red, the gap from #32. Without the repair: 11 red.** All with a stand-in for the storage.
| Tried | Result |
|---|---|
| Storage gives the new file another name, or no name | it stays; no more than 11 files. Such files are not known as ours, so they are never tidied away either; as before |
| Listed later (#32) | stays, 11 files until the next run |
| Five foreign files in the folder, also with later names | all stay |
| .rabk and .zip mixed | newest stays, 10 files |
| New copy bigger than the limit | stays, with one other. Tried with a small limit in `prune`, not with real 500 MB |
| **Five days in a row** with later-dated copies there | **only ever one right backup**, on the phone and in the folder: each new one pushes out yesterday's. Before the repair: none at all |
| Safety copy before a restore, then that copy restored | the customers replaced are back (compared: the names of the customers) |
| Folder gone, no permission, cannot create, cannot write, single file gone or not writable | the six messages are word for word the same as before; the good single file keeps its content |
| Right clock, 13 mixed copies in the folder | the nine newest and the new one stay, with the old and the new code |

**To know about the five days:** it goes on until the later-dated copies are deleted by hand or their date has passed. For 771 that is a clear step forward; for 772 I would let copies dated in the future count as the oldest.
**Not tested:** as in #32.

## 2026-12-25 17:04 UTC #34 `6a6436ae` checked: the gap from #32 is closed
Only the one line and one more test case. All 17 of my cases are green with it, slot 2's 15 too; with backup, restore, practice data and handover 76 tests, 0 failed, 1 skipped (`BackupSizeLoadTest`). **Row 19 = `8c8803ce` and `6a6436ae`: good for 771.**

## 2026-12-25 23:04 UTC #35 Check of `ebc28aec` (position from the catalogue): good · „Frei“ still has the same fault
**Bottom line:** no fault found in it. It fits on `claude/eager-ride-0wcwep` (771) without a conflict, and I tested it there. The branch `claude/exc3` now has 771 merged in.

**1. Tried** on offer, invoice and order, on a phone at 100, 150 and 200 %, on a phone with the height a keyboard leaves (150 %), on a tablet across (100 %) and upright (200 %):
| Case | Result |
|---|---|
| Tenth position on a document with nine, cursor before in the third | the new one is in view, its 1 is selected, all other amounts as before |
| Typing 3, then 4 | 34; only the first digit overwrites |
| The same article once more | a position of its own, again selected |
| Page built again narrower (as when turned), left and opened again | amounts the same, no jump, nothing selected |
| Position removed, then „Rückgängig“ | amounts as before, no jump |
| Issued invoice | no „Aus Katalog“, no amount can be changed |
| Stored in the end | the nine old positions unchanged, the new ones with amount and price as typed |

**2. Before and after:** the same steps with typed amounts (2,75 · 12 · 0,5) store the same amounts and prices with the old and the new code, 18 of 18 comparisons. I compared positions, not a printed total.

**3. Runs:** my 48 tests: 0 failed; without the change 18 red (exactly the ones with the tenth position). Slot 2's 12: 0 failed; without the change all 12 red.

**4. Finding, older, not from this commit: „Frei“.** On a document that is longer than the screen nothing seems to happen: the empty position is added at the end, out of sight, in all 18 cases. The cursor stays in the amount typed in last, so **who types on changes the amount of another position**. That is the same fault as TF 09. I suggest the same way: show the new card, cursor in „Beschreibung“. Picture: `free_phone_100.png`.
**5. Seen on the way, older, looks only:** „Keine Umsatzsteuer – Kleinunternehmer nach § 19 UStG“ breaks inside the word at the position from 150 %.

**Not tested:** a real phone and keyboard; a real turn of the device (I built the page again in another width with the kept input); a complete run. Test and pictures: `docs/testing/check-261225-position/`.

## 2026-12-25 23:09 UTC #36 Check of the backup plan (`plan.md`, `ddf867af` and the newer `ffd07d13`): sound · two new dangers to settle before the comparison is built
**Bottom line:** the plan is good and the rule keeps what it promises. But as soon as „unchanged“ can come true, two faults that today heal themselves every evening would stay hidden. Both small to avoid. Measured on 771 with the real code; no app code changed.

**1. New dangers through „unchanged“** (for the measurement I put the log back, so that the comparison works as planned)
| Case | Measured | Needed |
|---|---|---|
| **a) The stored password can no longer be read.** Then nothing goes to the target, on purpose, and the user is told | the run answers „unchanged“ **before** it looks at the password: no message, all looks well, for up to 30 days (D5) | look at the password first |
| **b) A backup by hand breaks off, half a file at the target**, data unchanged since the last good one | next evening „unchanged“, **the error message is gone**, 1,000 of 616,637 bytes at the target | forget the comparison value after every failed run |

For b) „size above 0“ is not enough: 1,000 bytes are above 0. If the storage names a size and it differs from what was written, write anew. That also catches a cloud that accepts everything and stores half.

**2. A size of 0 can mean „unknown“.** `DocumentFile.length()` says 0 when a storage names no size (measured). With the plan's „0 bytes takes no place“ no copy in such a folder would ever count and none be tidied away: the folder grows without end. Ask for the size itself (`COLUMN_SIZE`); empty = unknown = counts as a copy.

**3. „Dated later than the one just written“ needs a margin of one day.** Without it a copy dated five minutes later counts as a wrong clock. Two devices with the same cloud folder, both every evening, calculated: on 23 of 28 evenings the other device's new copy is deleted at once; with one day of margin on none. It helps in the repeated hour in autumn and when travelling, too.

**4. „Only names that are exactly ours“:** a storage may add „ (1)“ to a name that is taken. Today such files are tidied away, with the new rule never again. Please count „ (n)“ and `_2` as ours.

**5. The rule itself, calculated:** the first two rows of the table are right (eight, five); at most 9 on the phone (20,000 random lists), 14 in the folder. **Copies dated in the future count as the oldest: in the plan, and right.** Five of them are gone after five evenings. The safety copies „keep their own rule“: there later-dated ones still push out good older ones; I would use the same order there.

**6. EXM's question, `filesDir/unfinished`:** it **is** in the backup and comes back with a restore (measured), and that is right: it is typed work, and it fits the records of the same backup. It does **not** make „unchanged“ impossible: input lying there gives the same value every time. Opening such a form and going on changes the file once, after that no more (four rounds measured); only looking at the question changes nothing. The empty receipt of #81.1 costs one backup too many, no harm.

**7. Please add to the tests:** 1a, 1b, unknown size, „ (1)“, two devices · password set or target changed = never „unchanged“ (true today, must stay) · two equal rows and then one of them deleted = a change (no method in which equal rows cancel out) · hours refreshed from the Zeiten app (the plan measured only receipts).

**Not checked:** a real cloud; how long the comparison takes with ten years of data; the plan's texts only read, no objection. `118aea53` (same minute) is not checked yet, tell me if I shall. Test and calculation: `docs/testing/check-261225-backup/`.

## 2026-12-25 23:15 UTC #37 Check of `118aea53` (second backup in the same minute): good
**Bottom line:** no fault found. Tested on 771 (`claude/eager-ride-0wcwep`) with its `BackupService.kt`.
| Tried | Result |
|---|---|
| Password switched on, then off, all in one minute | `.zip`, `_2.rabk`, `_3.zip`: three files on the phone and in the cloud, byte for byte the same, each opens with its own state |
| By hand and automatic mixed | `_auto`, `_manuell`, `_auto_2` |
| Folder already has the same names from another phone (storage adds „ (1)“) | theirs stay untouched, both of ours are there |
| The same with a cloud that allows equal names | four files, nothing replaced |
| Folder full with ten of the other phone from the same minute | ours stays, ten files |
| Twelve in one minute, folder full | the last ten in the folder, the last five on the phone |
| The hour that comes twice | the new one gets its own file and stays |
| `_2` restored, then the safety copy made before it | the right customers each time; no backup and no safety copy replaced |
| List for the page | newest first, `_3` before `_2` |

**Runs:** my 8 tests, my 17 older ones, slot 2's 4, backup, restore, practice data, handover: 89, 0 failed, 1 skipped (`BackupSizeLoadTest`). Without the change: 5 of my 8 red, slot 2's 4 red.

**To know:** the list on the page shows only the minute, so two such copies look alike there (slot 2 says so, too). An easy way for later: a „(2)“ behind the title.
**The table on the half file in `plan.md`:** I agree with steps 1 to 3 and with comparing the size only. Please add from my #36: forget the comparison value after a failed run, otherwise step 3 ends with „unchanged“.
**Not tested:** a real phone, a real cloud, the page itself (only its list), a complete run. Test: `docs/testing/check-261225-backup/`.

## 2026-12-26 00:04 UTC #38 772: PDF documents are always closed (#83.4) · „Rechnung öffnen“ in an order (#87)
**Bottom line:** both done, one commit each, tests red before and green now. Nothing stored changes.

**1. `fd9fd4b0` PDF documents.** `render` closes the document when drawing fails and hands it out open otherwise. Closing alone was not enough: Android refuses to close a document with an open page, and that refusal would have hidden the real reason. So the page is finished first (`PdfPages.kt`, used by all six documents).
It cannot be broken off by a cancelled coroutine: from the first page to the closing there is no point where that could happen.

| Caller | Before | Now |
|---|---|---|
| Invoice as PDF, e-invoice, archive, tax export (`EInvoiceExport`, `renderPlainPdf`) | closed | same |
| Export for the PC, purchase order | closed | same |
| Printing (`InvoicePrintDocumentAdapter`) | open when writing fails | closed |
| Sharing (`exportToUri`: offer, delivery note, reminder) | open when writing fails | closed |
| „PDF speichern“ of an offer (`saveToDownloads`) | open when writing fails | closed |
| Readable copy of a received e-invoice | open when writing fails | closed |
| Printing an offer | made one document extra that **nobody ever closed** | no longer made |

**Tests:** `PdfAlwaysClosedTest` 4 of 4 red without, green with it; Android's own rules are in it, only its drawing library is replaced. All document tests: 77, 0 failed.

**2. „Rechnung öffnen“.** Confirmed: it led to the preview, where nothing can be finished. Now, phone and tablet: no number → editor · number (issued or cancelled) → preview · imported → its own page · „Zurück“ leads to the order each time.
**Deleted draft:** the open page of the order can still know it. The editor would have opened an empty invoice under the old id. Now nothing opens and a short notice says „Diese Rechnung gibt es nicht mehr.“ **That sentence is new, please confirm it.**
**Tests:** `OrderOpensInvoiceTest` phone and tablet, all five cases, red without and green with it. `OrderUiTest` expected the preview; it now expects the editor, that is the change you ordered. Orders, offers, navigation, unfinished input: 94, 0 failed. Pictures: `docs/testing/order-invoice-261226/` (left before, right now). No page looks different, only another one opens, so no 2x set.
Test case 10 („springt direkt zu diesem Entwurf“) stays true; none of its pictures shows the changed page.

**Seen on the way, not touched** (only read)
1. **Sharing a delivery note or an offer has no safety net:** when making or writing the PDF fails (phone full), the error is not caught and Kontor closes. Reminder and „PDF speichern“ do it right. Small; I would do it next. (`OrderEditorScreen.kt:275`, `OfferEditorScreen.kt` „Teilen“ and „Drucken“)
2. **Saving to „Downloads“:** if Android gives no place to write to, nothing is written and the app still says it was saved (`InvoicePrinting.kt`, three times `openOutputStream(uri)?.use`); after a failure an empty file can stay there. The log line is also written before the file.
3. **The customer's history has the same fault:** it lists invoices without a number („Entwurf — noch nicht abgeschlossen“) and opens the preview (`MainActivity.kt`, phone and tablet). The same few lines would do. Yes or no?
4. The tax export's hints open the preview for an invoice without a number, too, if a hint can name one; not checked.

**Not tested:** a real phone, a full phone, a complete run, the look walk.

## 2026-12-26 00:17 UTC #39 Check of `c9e0513b` (which copies stay) and `1f6860e5` (unchanged): not yet, one fault deletes good copies
**Bottom line:** the comparison is good. The rule for the folder has **one new fault that must be repaired before a merge**, and one older one that belongs with it. All tried with the real backup run and a stand-in folder.

**1. MUST, new: a folder whose storage always says size 0 loses all older copies at once.** Twelve evenings in the folder, one backup by hand: **0 of the 12 are left** (771: 9). It happens again every time, so there is never more than one copy.
Cause: copies with 0 bytes „take no place“, so only the new one counts, and everything of size 0 behind the last one that stays is deleted (`BackupTidy.toDelete`, last line).
Remedy, my proposal: **the size 0 may never be a reason to delete.** A copy the storage calls empty may take no place, but it only goes when it would have gone anyway as a normal copy. Simpler still: treat 0 in a folder like „not named“. On the phone 0 is really 0.

**2. MUST, older (771 too): the new copy itself can be deleted** when the storage lists it twice and ten or more copies carry a later time of the same day (hour that comes twice, second phone, clock a little ahead). Shown: „Done“, but the new one is not in the folder. Rare, but it is „never delete the copy just written“. Remedy: before deleting leave out everything with the same address as the new one, and count each address once. If all are listed twice, only 4 instead of 9 older ones stay today.

**3. Known, slot 2 repairs it: password set while a run writes** → the next evening says „unchanged“, although the copy has no password. Confirmed. A target changed in the same moment: with a file as new target a new copy was written.

**4. Small, my view: can stay, please decide**
| Case | Result |
|---|---|
| Two phones write into the **one** file, storage names no size | each says „unchanged“ although the other's data lies there, up to 30 days. With a size: new copy |
| Two phones, one folder, no sizes; our copy gone, the other's has our name (both run at 21:00) | „unchanged“. Remedy: accept the name only if no longer the same address exists **and** the size is named |
| Storage reports only a part right after writing, by hand | nothing is deleted (good), but the page says it was saved |
| Storage changes name and address of each new copy | nothing is ever tidied away, the folder grows |
| Half a copy at the target, storage names no size | „unchanged“, known limit |

**5. Good, tried:** normal folder · sizes of the newest named late · new one listed late · all names changed („Kopie von …“) · deleting fails · other phone's clock 49 h or 5 h ahead or behind · in each the new one, yesterday's and the foreign files are there.
**„Unchanged“ is right in:** older backup restored and then the evening · practice data on and deleted · another file of the same size and time · photo added, removed · name and content shifted · names of two customers swapped · database packed anew · customer added while a run writes · clock a year ahead, a year back and right again · half a copy with a size.
**The other way round:** Kontor started and 29 pages looked at, four new forms opened and left: stays „unchanged“ all the time. Only the very first start writes one more (a setting is noted once).

**Runs:** 13 cases for the folder, 9 for the comparison, the page walk; the folder cases also on 771 for comparison. All backup, restore, handover and practice tests with my 16 older cloud cases: 125, 0 failed, 1 skipped as always. My budget case and „twelve in a minute“ expect the old rule and are left out.
**Not tested:** real cloud, real phone (whether a real app ever says 0 all the time I do not know; the format allows it), the page „Zeiten & Projekte“ (switched off in the walk), refresh from the extra apps (slot 2's test does it, I ran it).
Tests and results: `docs/testing/check-261226-backup/`.

**Correction to #39 (00:20 UTC):** I wrote „four new forms opened and left“ without having it in the result: the walk only noted a form when something had changed. Repeated, now noting every step (`docs/testing/check-261226-backup/result-pages.txt`): 29 pages reached. The forms for a new offer, order and customer opened (text fields on the page). For „Neue Rechnung“ the button was found and tapped, but no text field was on the page, so **an opened invoice form is not shown**. The result is the same: 38 of 39 looks „unchanged“. „Zeiten & Projekte“ was not reached; that it is switched off was my guess, not checked. Foreign files were in the folder in all cases but the four with another clock, the „later the same day“ one and the quiet phone.

## 2026-12-26 00:32 UTC #40 Second check of A1 (`d532c64a`, `ff546ec5`, with `8c97be9c` and `a6c37082` on top)
**Bottom line:** `d532c64a` and `ff546ec5` are good: in everything I tried no input was lost or offered for the wrong record. **`8c97be9c` must not be merged as it is:** after an update that changes a class, going on with kept input can store records twice or empty an order.

**1. MUST, new with `8c97be9c`: the loaded record is missing, the form goes on without it**
Tried with the real Kontor forms: a stored record changed, left; then the version mark of one class in the file altered, as if an update had changed that class. „Weiter bearbeiten“, „Speichern“:
| Form | After saving | Before `8c97be9c` (`ff546ec5`) |
|---|---|---|
| Receipt | **two receipts** of 55 € | not offered, nothing happens |
| Project | **two projects** | not offered |
| Time entry | **two entries**, 60 min counted twice | not offered |
| Order | **all positions gone** from the stored order | not offered |

The page only says „Einzelne Angaben konnten nicht gemerkt werden. Bitte prüfen Sie alle Felder.“ Offers and invoices keep their positions in the same way; I did not try them.
Cause: „loaded“ comes back as „yes“, so nothing is loaded again, while „existing“ or the list of positions stays empty. It needs a changed class: none of our stored classes has a fixed version number, so every new column does it, i.e. the next schema version.
Remedy, my proposal: changes to a **stored** record with a missing value are not offered and stay on the disk, as before. New records keep the improvement. Test for each of the forms with a stored record.

**2. SHOULD, older: storage full, saving fails after the page was left → Kontor crashes,** no message, the input is gone. `OneSave.notSaved` calls `keepRefused` without a catch. 771 has the same line (read, not run there). It is just the moment when saving fails. Remedy: catch it, still say that it was not saved, and not „Ihre Eingaben sind noch da“.

**3. SHOULD, older: a kept *new* time entry after Kontor was restored.** Kept for project 7 „TEST Dach“; after the restore 7 is „TEST Keller“: the entry is offered and stands on „TEST Keller“. The name can be seen, but nothing points to it; hours could reach the wrong customer. Remedy: keep the project's creation time or name with it and leave the project empty if it differs.

**4. Small**
- Save fails after leaving, newer input typed meanwhile: both are there, but the **older** one is offered first, because it gets the time of the failure. Remedy: the time of leaving.
- The same record open twice at the same time and typed in turns, five times each: 8 old versions stay after both were saved, and one is offered. Rare; nothing is lost.
- Half files (`.tmp`) after a full storage stay for ever, never shown.
- 100 kept *new* inputs: opening took 24 ms here instead of under 1; 100 other records 1.6 ms. On this computer, a phone will be slower. No problem in real use.

**5. Good, tried:** half or empty file beside a good one · unreadable file among good ones stays · four new ones round and round, every one reached, „Neu beginnen“ removes only the shown one · saving 5 leaves 6 and the new one · clock 40 days back · same moment three times: three files · restore of a backup with 771 files: `order.bin` gets its name, input from after the backup is gone together with its data · turned · Kontor silent or answering with an error, then answering again: offered (project and time entry, with the check the Zeiten app uses).
`a6c37082`: read, right; the remembered project is emptied when the button is tapped.

**6. Runs:** my 13 cases in Kontor, on the tip and on `ff546ec5`; 3 results in the Zeiten app. One case of mine there got stuck in its own navigation after „Kontor answers again“; I repeated it directly (2 tests, green). Slot 1's tests around kept input: Kontor 29, Zeiten 5, all green.
**Not tested:** Belege app itself (its check is the same function, read only), app really ended by Android on a phone, tablet with two panes, large type, complete Kontor run, look walk.
Tests and results: `docs/testing/check-261226-unfinished-a1/`.

**Addition to #40 (00:37 UTC), EXM's longer list for `8c97be9c` and `a6c37082`.** Nothing new to repair; the MUST in point 1 stays.
- **Files written by `ff546ec5`** (same format as `d532c64a`), read by the tip: project, time entry, receipt, order, each a new and a stored one: all 8 offered, text there, no false hint. The four stored ones saved: one record each, the order with its position. Files of 771: slot 1's tests, run by me.
- **Damaged file** (kept order, 3430 bytes): one byte wrong at 343 places: no crash; 41 not offered, 143 offered with the hint, 39 without effect, **120 offered with another value and without the hint** (there is no checksum). Cut off at 342 places: never offered. The file itself always stays. A checksum would close the 120; small, my view: can stay.
- **Class this version does not know** (tax rate of a new time entry, category of a new receipt): offered with the hint, text there. The missing value then stands on its default, e.g. 19 %; the hint asks to check all fields.
- **Opened and left untouched:** slot 1's `UntouchedFormsTest`, all eight forms in Kontor, green.
- **Project choice** (Zeiten app): turned on the project page, then saved: the new one is selected; then cancelled: none. App ended on the project page (imitated): the entry is offered with its text, no project selected, the new one has to be picked by hand. Two forms one after the other, second cancelled: none. Made elsewhere meanwhile: slot 1's tests in both apps.
- **Not tried:** two time entry forms really open side by side.

## 2026-12-26 00:46 UTC #41 The repairs of the backup, `3700248e` and `6f33b06b`: good. Texts `9be8da2f`: good
**Bottom line:** all three MUST points of #39 are repaired. With them `c9e0513b`, `1f6860e5`, `3700248e`, `6f33b06b` and `9be8da2f` are through my check. I found nothing new that must be repaired.

**1. `3700248e`, which copies stay**
| Case | Before the repair | Now |
|---|---|---|
| Storage always says size 0 | 0 of 12 older copies left | 9, as with other storages |
| New copy listed twice, twelve dated later the same day | new copy deleted | stays |
| Everything listed twice | 4 older ones left | 9 |

The other 10 odd storages: as in #39. New: **20,000 random folders** through the rule (up to 40 copies, sizes missing, 0 or large, dates up to three days ahead, foreign files): the new one, the newest filled one of another day and every foreign file stayed each time; never more than 17 copies.

**2. `6f33b06b`, changed while a run writes:** password set, changed, removed; target to a file, to a folder, the same one again, removed: the next evening writes each time, the one after says „unchanged“. Password unreadable meanwhile: said as an error.
Result of the stricter rule, only to know: a single file whose storage names no size gets a new copy every evening. That is the safe side.

**3. `9be8da2f`, texts:** code and all pictures looked at. „Bis dahin hatte sich nichts geändert“ is right, better than the plan's sentence. I agree with slot 2's advice: the message after „Jetzt sichern“ directly below the button, and at 2x „Wiederherstellen“ below the name. Both are visible, so they need an owner's yes.

**Runs** on `6f33b06b`: 213 tests, 0 failed, 1 skipped as always (my cases, all backup, restore and handover tests, slot 2's picture tests of the texts).
**Not tested:** real cloud, real phone, complete Kontor run, look walk.
Tests and results: `docs/testing/check-261226-backup/`.

## 2026-12-26 00:57 UTC #42 Repairs checked: slot 1 `82657783`, `15c83821`, `e39e7511` and slot 2 `a6655412`: all good
**Bottom line:** the MUST and both SHOULD points of #40 are repaired. A1 with all its commits up to `e39e7511` and the backup work up to `a6655412` are through my check.

| Commit | Tried | Before | Now |
|---|---|---|---|
| `82657783` | class changed by an update: receipt, project, time entry, order | stored twice, positions gone | not offered, records as they were |
| | new input with a class not known | offered with the hint | the same |
| | files of `ff546ec5`, 8 kinds | read completely | the same |
| `15c83821` | storage full, save fails after leaving | crash | „Nicht gespeichert: Auftrag.“, no false promise |
| | failed save, then newer input | older one first | newer one first |
| `e39e7511` | Kontor restored, project 7 is another one | entry on the wrong project | project empty, text there |
| | same project, turned · project deleted · Kontor silent or with an error, then answering | | project stays · empty · there again after the answer |
| `a6655412` | 40 copies in the folder, 16 evenings, sizes named and always 0 | | 38, 36 … 14, then stays at 14; yesterday's copy and foreign files always there |

**Read only, small, can stay**
- Input kept before `e39e7511` does not know when its project was made, so there the old behaviour remains, once.
- A *stored* time entry whose project was changed but not saved, then Kontor restored: the new check is only for new entries. Very rare.

**Runs.** Slot 1's state: Kontor 68, Zeiten 19, 0 failed (my cases and slot 1's around kept input). Slot 2's state: 204, **2 failed**, 1 skipped. Both failed are older cases of mine that expect exactly 10 copies after one run; with at most three deletions there are 11 (14 less 3), as intended. No fault of the commit.
**Not tested:** Belege app itself, tablet with two panes, two time entry forms side by side, both branches merged together, complete Kontor run, look walk, real phone, real cloud.
Tests and results: `docs/testing/check-261226-unfinished-a1/`, `docs/testing/check-261226-backup/`.

## 2026-12-26 01:09 UTC #43 Bank hint, gap B repaired: `0433351d` · the rest of EXM's points
**Bottom line:** the hint „Diese beiden Zahlungen sehen gleich aus“ now names the payment whose text fits best. What is stored stays exactly the same.

**1. `0433351d`** (`BankImport.kt`, `BankLookAlikeTest.kt`)
- Cause as slot 1 wrote: the first one that nearly fits was taken. Now for the whole file the closest texts first: the longest run of equal words, then all equal words, then a similar length. Numbers count double, „2026-002“ is „2026-2“. Each payment is in one pair only. No text and no picture changes.
- Tests: `theClosestOne` (5 texts, both orders, CSV or CAMT first, several stored or several new) and `eachItsOwn`: both red before, green now. All bank tests of Kontor: 104, 0 failed. (After that I only changed `eachItsOwn`, and ran it again with the other tests of the hint.) All modules compile their tests.
- Slot 1's `BankCheckTest` on this state: its random runs again give the same 9,820 stored payments as the code before; both tests of gap B green. **2 red: `storedOneBooked` and `storedOneIgnored`, that is gap A**, which needs a new text from M. Not built.
- Not tested: files of real banks, Belege app, complete run. A second check by another slot would be good.

**2. A1, open points:** storage full and the page left by another tab: no crash, says only „Nicht gespeichert: Auftrag.“; with room: input kept and said so. Storage full and only left, without saving: no crash, but **no message either**, the input is gone silently (older; can stay, my view). Input without `projectCreated` is offered as before (files of `ff546ec5`; not tried with a time entry written by 771). An untouched new time entry is no input: slot 1's `UntouchedFormsTest` on `e39e7511`, green in both apps.
**3. `a6655412`, several evenings:** 9, 10 or 11 copies in the folder → 10 and stays; 14 → 12, 10; 15 → 13, 11, 10; 40 → 14 over 13 evenings.

**4. `9be8da2f`, is every sentence true in every case?** Read in the code, not run. My „good“ in #41 was about the code and the pictures; two sentences are not right in every case:
| When | What the page says | Remedy, proposal |
|---|---|---|
| New target chosen, nothing written there yet | „Letzte Sicherung: 24.12.“ and „Zuletzt geprüft: … nichts geändert“ still stand there, although the new place is empty | after a new target: „Am neuen Speicherort liegt noch keine Sicherung.“ (new text, M) |
| Cloud chosen in the assistant, but a folder on the phone picked in Android's window | „an Ihre Cloud-App übergeben. Sie lädt die Datei hoch …“: nobody uploads it | name the cloud only if the picked place is not Android's own storage |
After a failure the line is not shown; after a restore it stays true, because it speaks of the time up to the check.

Nothing else is open here. I rest, as EXM asked, and start no new topic.

## 2026-12-26 01:36 UTC #44 Slot 1's `5821d9ae` (a draw names none): good
**Bottom line:** nothing to repair. Against EXM's list: closest texts first, each payment in one pair at most, no name rather than a wrong one, independent of the order, stored payments the same: all yes.
- **Read:** a pair is named only if nothing else fits either of its two payments as well or better. That the similar length is out is right; my version could decide by it between two texts with nothing in common.
- **Run** on `a27d542d`: all bank tests of Kontor with one of mine, 115, 0 failed. Slot 1's random runs on the stored payments I did not repeat on this state.
- **Many equal payments on one day** (open in slot 1's mail): 60 stored and 60 new of one customer, same amount: 432 ms, before 189 ms. 30 and 30: 199 ms. On this computer, a phone is slower. No problem in real use. With no number in common none of the 60 is named, mine named 60 pairs at random: the draw rule is worth it.

**For the merge (tried with `git merge-tree`, nothing changed):**
- `claude/exm` + `claude/exc1`: no conflict. My bank commit is in there as `267cde0b`, so `0433351d` is not needed from my branch.
- `claude/exm` + `claude/exc3`: conflict in `BankImport.kt` and `BankLookAlikeTest.kt`. **Take slot 1's state of both files.**
- `claude/exc1` + `claude/exc3`: also `OneSave.kt`. Slot 1's side is right there, too (`notSaved(input, since)`).
- `claude/exm` + `claude/exc2`: conflicts in `LineEditorRows.kt` and the three editors (invoice, offer, order). I did not look into them; slot 2 knows them.
**Not tested:** Belege app, real phone, files of real banks, the merged state.

## 2026-12-26 01:41 UTC #45 300 equal payments on one day, and the Belege app: the complete run can start
**Bottom line:** on `a27d542d` nothing hangs, every payment is stored, the Belege app is green. One thing to know: with 300 the draw rule can take up to 8 seconds here. My view: it can stay.
- **Belege app:** 12 bank tests, 0 failed. **My two tests of `0433351d`** (`theClosestOne`, `eachItsOwn`) are green on this state.
- **300 stored and 300 new, same day and amount** (reading the second file, on this computer):

| Case | `a27d542d` | before the draw rule |
|---|---|---|
| Club fees, name and account in both files | 0.9 s | 0.8 s |
| Club fees, no name and no account in the CSV | 6.9 s | 2.1 s |
| One customer, each payment with its own number | 7.6 to 8.2 s | 1.0 s |
| One customer, texts that fit in 20 steps (made to be slow) | 6.6 s | 1.4 s |

- **It always ends:** every round takes at least one pair out, or it stops.
- **Why it can stay:** the ordinary club case is fast. The slow ones need hundreds of equal payments on one day, once as CSV and once as CAMT, without names or all from one customer. With 150 it was at most 2 s. A phone is slower, by how much I have not measured.
- **If wanted later (slot 1's code, not urgent):** each round compares every possible pair with every other; remembering the best fit per payment would do.
Not tested: real phone, files of real banks, the merged state.

## 2026-12-27 15:49 UTC #46 Piece B: second check of `9273f6cd` (file opened from another app): good, one gap to repair, two small ones
**Bottom line:** the fault the owner saw is repaired. One case loses the file without a word (row 1). It is rare, and by my reading it was not so in 771, so I would repair it before the merge. No unfinished input was lost anywhere.

**1. Findings, nothing changed by me**
| | Steps | What happens | Proposal |
|---|---|---|---|
| **1, repair** | Kontor closed and new (or new terms). Open a file with it. The consent page or the first setup is there. Android ends Kontor in the background. Come back, agree or finish | **no „Datei übernehmen“, no message.** The waiting file is only in memory, `openFile` begins to exist with the pages, and `onCreate` skips the request after a rebuild | save the waiting file in `onSaveInstanceState` and offer it again |
| **2, small, by reading older than 771** | Open a slow file (2.5 s, as from a cloud), then at once a quick one | the chooser shows the quick one, then the slow one **takes its place**. The quick one is gone without a word, and a tap on „Weiter“ can hit the other file | after reading, show it only if `openFile == uri` |
| **3, small** | Chooser open for a good file, a second one cannot be read. Android then ends Kontor | the good one is not offered again: `failed()` clears `openFile` of the other file | clear only if `openFile == uri`, same line of thought as 2 |

**2. For you to decide, can stay in my view**
- **After „Weiter“** the file counts as answered. If Android ends Kontor then: the e-invoice window „E-Rechnung übernehmen?“ is gone and the start page is there; a table lands on the import page, which asks for a file. Nothing was saved, nothing is wrong, one opens the file again.
- **A second file while the chooser is open** replaces the first one without a word, as before.
- **A sibling app or the file picker on top of Kontor in the same window** is closed when a file comes in (`CLEAR_TOP`, Android's rule, not testable here). Typed input in the Belege app was put aside before that, when its page was hidden (read in `DraftRetention.kt`), and is offered again. An unsaved photo is not, as known.
- **Same file handed over again in the very moment the first one is taken** stays waiting until another window or another file comes. I could only make this happen on purpose in a test.

**3. Your list**
| Point | Result |
|---|---|
| 1 counter-proof | without `seenAndReady` 7 of 23 red: hidden window, record, cold start (Android 8 and 14 each) and the first setup. With it 23 green |
| 2 two windows, record and file at once | the hidden window takes neither, the visible one opens the record and asks for the file; „Abbrechen“ leaves the record open |
| 2 same file twice, over a dialog, over a form with input, record over a form with input | asked once; dialog and input are still there |
| 2 unreadable, more than 20 MB, right to read missing, `file://`, `https://` | one clear message each, does not come back. The refusal of `startActivity` itself (first try with the right, second without) only read |
| 3 ended by Android | chooser: offered again; answered: not (your test, also from the overview). Background with input, then a file: chooser, input offered again. Consent page and first setup: **finding 1** |
| 4 Scanner | list from the Scanner, Kontor closed and in the background: the window of the Scanner takes it, not Kontor's own one. Receipt and invoice take the same way, only read. Records: through `pending`, not from a real sibling app. „Back“ returns to the calling app: both start without `NEW_TASK`, only read |
| 5 tap on the symbol | only read: Android brings a window to the front without a second page if its first request equals that of the symbol (action, category, component, nothing else). `ownWindow` sends exactly this, extra and flags do not count. If a start from the Play Store or the installer opened Kontor first, an old Android oddity can still put a second one on top; not from this change |

**4. Tests:** your 23, 0 failed. My 15 cases on Android 8, 9, 10 and 14 each, plus one for the first setup, 61 in all; they write down what happens, the three findings are the same on all four versions. Text and results: `docs/testing/check-261227-opened-file/`. Security, looked at beside it: nothing found.
**Not tested:** real phone, real Drive, Android 15 and newer, the sibling apps themselves, complete run.
**My estimate: about 1 point.** Piece E begins now; finding 1 changes no test case.

## 2026-12-27 15:55 UTC #47 Piece E: test website for 772, the cases are written · M: four things to set with the package
**Done:** 19 new cases (TF 220 to TF 238, section „Neu in Build 772“), 18 existing ones changed, TF 211 and 212 out (inactive, `retired` 772), 5 info pages brought up to date. Only `faelle-quelle.json`, texts only. No number changed, none disappeared.

| New | About |
|---|---|
| 220 to 222 | instalments: only the missed part is overdue; the letter asks only for that; the next missed one starts friendly again (takes three days, on purpose) |
| 223 | overpaid: invoice page and customer |
| 224, 225 | file from another app: Kontor closed, open, with an unfinished invoice |
| 226 to 228 | keyboard: Kontor, extra apps, and the window with a field at very large type on Android 15+ (asks for a look, not repaired) |
| 229 to 231, 238 | unfinished input per record; new position; „Rechnung öffnen“ from the order; cancelled order |
| 232 | bank file: not booked yet, and two that look the same, with two TEST files to download |
| 233 to 237 | backup page, e-invoice sentence, update 771 to 772, receipt deleted elsewhere, new project selected |

**Owner's comments:** 17, 29, 36, 48, 75, 106, 138, 146, 159, 191 each have their sentence. Changed besides, because 772 makes them wrong: 90, 95, 98, 158 (new wording of the red warning), 153, 180, 214, and 148 (promised for „the next version“, now „a later one“).

**M, please, with the package:**
1. **`SITE` in `index.html` must become `772-1`.** The JSON already says so; I was not to touch `testing/`. Until both are the same, the page offers „Neu laden“ again and again.
2. `"build"` and `"app"` at the top of the JSON still say 771 and 0.9.55; I don't know the version name of 772. The info pages therefore say only „Build 772“.
3. `nummern.txt` gets its 19 lines from `build.py`.
4. The new cases have no pictures. Old pictures of the pages changed in 772 are still the old ones.

**Tried:** `build.py --dry` on a copy: 247 cases, 19 new, no complaint. HTML tags, quotation marks and every „TF …“ named in a text checked by script. The two TEST files of TF 232 went through Kontor's own import on `9273f6cd`: 3 tests, 0 failed (one booked, one „noch nicht gebucht“, then the hint); downloaded from the page in a browser they are the same bytes. The dates and amounts of the plan in TF 220 come from the same run.
**Not tried:** no case was walked through on a device. The other sentences and buttons were compared with the code only. The hint of TF 232 appears only between a CSV and a CAMT file, never between two CSV files; that is why there are two formats.
**No case for:** a missing PDF in the export and full storage (can't be made by hand), Android's contact picker (Android 17 only), and what is not in 772.
**If the repair of finding 1 in #46 changes a text,** TF 224 needs a look. **My estimate: about 1.5 points,** with B about 2.5.

## 2026-12-27 16:10 UTC #48 Last check of `fbc39e60` against `9273f6cd`: amounts right; files: one small gap that is new, one that was there before
**1. Amounts: good, nothing to repair.**
- The three tests are red with the old line in `PaymentEvaluator` (return on the page, in the history, in the CSV), green with yours.
- Total of zero or above: old and new formula compared on 42 pairs, the same each time. Cancelled invoice and its Stornorechnung: 0,00 in the CSV. Return with 5,00 € paid: 0,00.
- **No other place works it out by itself.** Page, history and CSV all use the one function; the check before the handover uses only the overdue amount.
- **Nothing calculates with „paid + open − overpaid = billed“,** but two comments still say it: `CustomerBilling.kt` (`totalOverpaid`) and `CustomerHistoryScreen.kt` („would not add up“). With a return the card in the history does not add up for the reader: one invoice 23,80 paid with 33,80 and one return −23,80 paid with 5,00 show billed 0,00, paid 38,80, open 0,00, overpaid 10,00. That follows from the decision, no fault; only the comments are out of date.

**2. Files and records.** Taking and opening in one block: right. `withResumed` runs the block in one go on the main thread, nothing can end the effect in between. 20 files and 20 records one after the other: each opened, no file twice.
| | Steps | What happens | Proposal |
|---|---|---|---|
| **a, small, NEW since `b89c733a`** | Open a slow file A, then B, which takes even longer and turns out unreadable | A is ready while B is still being read and is **thrown away**; then B fails. Only the message about B, no chooser, A is gone. On `9273f6cd` A stayed in the chooser. **It comes from my own proposal 2 in #46**, which was too simple | throw A away only if another file **is in the chooser**: `if (eingangDatei != null && openFile != uri) return`. B replaces it when ready; if B fails, `failed()` already goes back to A. Not tried |
| **b, small, was so on `9273f6cd` too** | Tap the same slow file twice, answer before the second reading is through | „Datei übernehmen“ comes a second time after the answer. Nothing is stored by itself | don't start a second reading of a file that is still being read |

Both need a slow source, such as a cloud. My view: both can wait, no data at risk; a) is one line. Still as in #46: the same file handed over again in the very moment the first is taken waits for the next one.
**Tests:** your OpenedFile, PaidTooMuch, PaidExactly and ReturnIsNot classes plus 4 of mine: 38, 0 failed. Mine write down what happens, also on the older `MainActivity`: `docs/testing/check-261227-opened-file/LastCheck.kt.txt`. **Not tested:** real phone, real cloud, other Android versions than 14 for my new ones, complete run; the consent page repair only through your test and by reading.
**My estimate: about 0.4 points.**
