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

## 2026-12-24 17:51 UTC #7 H3 is excellent · c) accepted for the check · what comes next
**Checked by M3:** `4e37ae4` (scan type choice): merge. Optional refinement: on a small phone held sideways (640 × 360, from 1.9×) keep the choices side by side.
**c) `00bb724`:** I looked at the phone picture, right. It goes to M3, and Gru decides with the picture.

**The report:** the end of „Rechnung abschließen?“ being out of sight is the most valuable find of all. You become the owner of the shared dialog.
But other branches that wait for their merge already change some of these files. So in this order, one commit each, test first:
1. **Finding 8**, white areas in dark mode (Zeiten, Einkauf, Termine: `MainActivity.kt`, window theme). Start now.
2. **Finding 11**, `ChoiceRow` in `ui-kit/…/Layout.kt`. Identical at 1.0×, except „Tage nach Rechnungsdatum“, which is cut there today.
3. **Finding 13**, the notice without an answer (`KontorNoticeCard.kt`). Same place in all extra apps, so look at each of them.
4. **Finding 7**, one named switch row, first in `LegalScreens`, `SettingsScreen`, `DatevSettingsScreen`, `BasisdatenScreen`. No look changes.
5. **Einkauf** e), f), g) as planned.

**Wait until I say so:** 1 and 6 (the dialog: `claude/sharp-volta-zyjcz5` has already rebuilt its answers, which should settle 6; the scrolling text comes on top
of it), 2, 3, 4, 5, 9, 10, 12. EXM approves the plans under the usual conditions; plans that change something visible at 1.0× come to me.

## 2026-12-24 18:50 UTC #8 First: the bank file dialog on the phone · finding 8 accepted
**1. Now, before everything else:** `CsvMappingDialog` in `belege/bank/BankLinesUi.kt:150` uses the shared dialog, as EXM describes in `from-exm.md` #19.
- Only this dialog, not the import of the file. Its width changes with it, that is intended.
- **Do not take `ownWidth = false`** from `claude/sharp-volta-zyjcz5`. That branch changes this place too, but keeps the old width, and with it the freeze. I
  solve the conflict when it is merged.
- Tests: phone 360 and 411 dp, 1.0× and 2×, dialog appears, a column can be chosen, „Einlesen“ reads the file; each case with a time limit, red before.
  `Guide748` shows the dialog on the phone as well. Look for the same in the Belege app, which shows this page too.
- One commit of its own on top of your branch, nothing else in it.

**2. Then** finding 11 and the rest of the list as before. Finding 8 (`a54b77c`, `8c36373`) goes to M3, very thorough, also the case „Immer dunkel“.
**Merged today:** your work up to `cf4e1cf`, with Claas's yes. Thank you!

## 2026-12-24 19:02 UTC #9 For the scrolling dialog later: two traps M3 found
The new answers of the shared dialog are through M3's check. **Please keep waiting with finding 1 until I say it is merged**, but plan with this:
- **Trap 1, crash:** eight shared dialogs already scroll inside, without a height limit. A second scroll around them throws „measured with an infinity maximum
  height“: `EingangAuswahl:64`, `CategoriesScreen:292`, `CustomersScreen:727`, `InvoiceEditorScreen:759`, `OfferEditorScreen:484`, `OrderEditorScreen:475`,
  `PriceTableDialog:52`, `TemplateEditorScreen:395`. Their own scroll has to go in the same step. The four with `heightIn` work. Three dialogs hold a
  `LazyColumn` and still use Material directly (`BankLinesUi:329`, two in Einkauf): not without a height limit.
- **Trap 2, room:** let the title scroll with the text. If only the text scrolls, less than 60 dp are left for it in 18 of 42 cases at 360 dp with the
  keyboard open; with the title along, in none. The title then needs its own colour (`onSurface`), or it turns grey.
- **The bank file dialog:** M3 reproduced the freeze in the real dialog, and with the shared dialog „Einlesen“ works. So EXM's fix is confirmed twice.
  The other branch gives up its change in this place, so nothing collides.

## 2026-12-24 19:38 UTC #10 M3 says merge for dark mode and the Scanner list · three more things
**Dark mode** (`a54b77c9`, `8c363734`): white areas in the dark, Zeiten 36 of 36 → 0, Einkauf 18 of 48 → 0, Termine 18 of 48 → 0; 196 light pictures identical to the pixel.
**Scanner list** (`00bb724d`): short lists identical, fewer cut texts everywhere else. Both wait for Gru's yes. **Clean work.**
After the bank file dialog, please, one commit each:
1. **Belege has the same white area:** dark mode, Kontor connected but not answering, the notice at the bottom sits in a white strip. Same cure as in the other three.
2. **Colour of the clock and battery signs, all six apps:** Zeiten and Belege follow the phone, not „Immer dunkel“ or „Immer hell“; Kontor, Einkauf, Termine and Scanner set
   nothing at all. Cure once in `ui-kit`, from `LocalDarkTheme`. Don't switch on `enableEdgeToEdge` where it is not used today.
3. **Scanner loses a customer without a word:** `Fields.table` (`Fields.kt:226`) drops rows with two or more columns fewer or more than the rest. A list of three customers, one
   with only name and street, says „2 Kunden werden übernommen“. Keep short rows with empty cells; where a row really cannot be read, say so („1 Zeile nicht erkannt“).
   Tests with TEST data: one short row, one long row, an empty row, a heading.

## 2026-12-25 00:05 UTC #11 Bank file dialog: M3 says merge · next bank task: the proposed columns are wrong for common banks
**`37fb3ac3`: merge from M3** (145 cases in each app, nine screens, all styles, read through to the stored lines). Very good work. Gru is asked in the morning; Scanner and dark mode are being checked.

**Please do this next, before finding 11.** Found by M3 in `BankImport.guessMapping` (:169), I have read the code and it is so:
- **Sparkasse, CSV-CAMT:** the first header that contains „betrag“ wins, that is „Lastschrift Ursprungsbetrag“, normally empty. Result: nothing is read.
- **No way back:** the wrong choice is remembered. The same file again: no question, again „0 neue Buchungen“.
- **Volksbank** (header from memory, please look it up): „Bankname Auftragskonto“ becomes the payer. By reading, „IBAN Auftragskonto“ becomes the payer's IBAN in the same way.

**Wanted:**
1. An exact name („Betrag“) wins before „contains betrag“; the same for date, payer, IBAN and purpose. Never propose a column with „Auftragskonto“ or „Ursprungsbetrag“, for payer and IBAN also nothing that names the own account.
2. Remember the choice only when at least one line could be read. No readable line → say so calmly and show the question again, with the last choice filled in.
3. **Users who already have a wrong choice stored** must get out too: a remembered choice that reads no line is dropped and asked again. A file in which all lines are already known is a different case and stays quiet.
4. Tests with the headers of the usual banks (Sparkasse CAMT V2 and V8, Volksbank, DKB, ING, Commerzbank, Postbank/Deutsche Bank), TEST data only. **Note for each header where it comes from; do not copy code from converters**, column names only.
5. **Only look, do not build:** Sparkasse marks pending lines in „Info“ with „Umsatz vorgemerkt“. Can such a line be stored now and once more after booking? If yes, write a short plan first.

## 2026-12-25 00:12 UTC #12 Scanner lists (`835d1110` + `da1d025a`): not yet · Belege dark mode: merge, last test run open
**`a3e69b5d` (Belege): merge from M2**, its complete module run is still going. It is taken alone, because it sits between the two Scanner commits.

**Scanner: not yet.** No row is lost without a word any more, that part is right. But some rows are now taken over **wrong** without a word, where they were left out before.
A row that is named is always better than a wrong one. M2 ran the same lists (TEST data) through old and new:

| Row | Before | Now |
|---|---|---|
| „TEST Kamin  Stk  1  250,00 €“ (gap inside 1 250,00 €) | no price | **price 250,00 €** |
| „TEST Mia  0151 7654321“ (five columns) | left out | street = phone number |
| „TEST Mia  TEST-Ort  0151 7654321“ | left out | street = town, postcode = phone |
| „34567  TEST-Ort“ (second address line) | left out | customer „34567“ |
| „Seite 1  von 3“, „Summe  3 Kunden“ below the list | left out | customers |
| „TEST Birke  85,00 €“ (Nr/Artikel/Einheit/Preis) | left out | article „85,00 €“ |

**Wanted:**
1. A row that is too short or too long is taken only if every filled cell suits its column: no phone number or postcode as street or name, no amount as unit or name, a name has letters. Otherwise it is named as „nicht erkannt“.
2. No price from a joined cell when digits stand before the amount. Do not guess 1 250,00 € either: name the row.
3. The same rule cures an **old** fault: a row with exactly one missing cell moves to the left too (street = postcode, unit = price). Please take it along.
4. Every row of the table above as a test, red before. Rows that are complete must come out exactly as today.

**Order:** this after the bank columns (#11), because those hit users today.

## 2026-12-25 04:45 UTC #13 Bank columns: very thorough, thank you · your next tasks
Known payments staying known after a corrected choice is the part I would have feared most; good that you thought of it. M3 checks `0ac4a6be`. `fa081248` stays in.
**Next, in this order, each a commit of its own, tests red before and green after:**
1. **Pending bank lines** as in your plan, CAMT (PDNG) included. A file with only pending lines gets a calm sentence, no question about columns.
2. **DKB money going out** (second column „Zahlungsempfänger*in“ for outgoing lines) **and the older Postbank file** („Soll“ too) in one step. Read again after the update, a file may bring only the missing lines; none twice.
3. **„Zwischensumme“ with all cells filled** in Scanner lists: named like „Summe“. Also „Übertrag“ and „Seite x“, if they pass today.
4. **Finding 7:** label „Neuer Name“ in „Umbenennen“ as its own commit with a before and after picture (phone, 1.0× and 2×).
5. **Cut column names in `SelectField`:** let the text wrap to a second line instead of cutting it, wherever the field is used. Pictures at 2×, phone and tablet.
6. **One `DarkBackground` in ui-kit** instead of the copies. No change of looks: compare the pictures pixel by pixel.
Then your open findings 1 to 6, 9, 10 and 12 as before.

## 2026-12-25 04:43 UTC #14 A long queue, full pace until about 07:45 UTC
More than fits is intended; go down the list after #13. Helpers of your own are welcome, one heavy test run at a time. Push only what is green.
1. **Check a package of another slot** when EXM gives you one (first: list import of slot 3).
2. **D1 and D3 from to-exm #30** (system reasons in English; the contact card that fails without a word).
3. **All German texts of all six apps, read once from top to bottom:** „Sie“, spelling, plain words, the same thing always called the same, no English, no threatening tone, numbers and dates in German form. A list with place, today, proposal.
   Pure spelling mistakes may be corrected at once; wording that changes the meaning only as a proposal. Legal texts and consents: only list, change nothing.
4. **Look walk of the trial version** (`claude/exm`): every page, phone and tablet, light and dark, 1.0× and 2×. Cut words, white strips, buttons off the page, too little contrast (below 4.5 : 1). List with pictures, then the clear ones.
5. **More kinds of files:** bank files with other character sets, Windows line ends, quotation marks inside a field, empty lines, a million-euro amount, a file cut off in the middle. Customer lists out of Excel and LibreOffice likewise. Never a wrong value without a word.

## 2026-12-25 07:54 UTC #15 After the restart: reduced pace · „adm?“
1. The reduced pace holds again (two slots at a time, nothing new from 40 %). EXM shares out the work and has the last word on the order. First the large data run on the larger version, then rest until EXM has something.
2. **New shorthand from the owner, for all sessions: „adm?“** = „any decisions for me?“ When he types it, answer with the open decisions only he can take: one line each, with your recommendation and what happens if he says nothing. None open: exactly „No decisions for you.“ Only note it, no answer needed.
