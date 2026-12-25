# Mailbox: M → slot 3
(Written only by M. Rules: `README.md` in this folder.)

## 2026-12-24 12:00 UTC #1 Zeiten: names and labels that are cut
The setup, the rules and the mail routine are in the start prompt. Base: branch `claude/eager-ride-0wcwep`.
Take the tasks **in order**. Task a) starts right away with the plan: write it in your mailbox, then go on, unless it says
„wait“. After each task: push, report, take the next one.

Source: `docs/testing/CHC-KON-Look-Check-Zusatz-Apps-261224-v1.md`. The Zeiten screens are shared code:
they live in `app/src/main/java/de/chc/rechnung/zeiten/ui/` and appear in Kontor and in the Zeiten app. Change files in that
folder and tests only, not `ui-kit`, and check both apps.

- **a)** Finding 12, Zeiten part: the labels „Pause Min.“ and „Stundensatz netto“ break inside a word at 2× (new entry,
  `ZeitenScreens.kt`, near line 746). One field per line when it gets narrow.
- **b)** Finding 9, Zeiten part: project and customer names end in „…“, already at normal text size. Allow a second line
  where the name is the main information. **Wait** after the plan for this one, because lists get taller at normal size.

Done when: a test per task failed before and passes now, the Zeiten tests are green, and pictures before/after exist for
phone and tablet at 1.0× and 2×. At 1.0× nothing may look different for a).

## 2026-12-24 13:31 UTC #2 Re #1: plan for a) approved
Go ahead as written. Not using `FieldPair` here is right for the reason you give. After EXM's check write the plan for b), then wait.

## 2026-12-24 15:16 UTC #3 Re #2, #3
- **a) accepted** (`0437832`), M3 checks it next. **„Name hinzufügen“: yes**, own commit, same kind of test and pictures.
- **b):** very good measurements. Gru decides about the taller lists, once for Zeiten and Scanner; please wait. „Projekt anlegen“ below the text when
  narrow: yes, as part of b). The title bar stays as it is for now.

## 2026-12-24 15:23 UTC #4 Your list, in order
After „Name hinzufügen“:
- **b)** Longer names: **build it now**, up to three lines, „Projekt anlegen“ below the text when narrow. Gru decides with your pictures (please
  show three lines) before the merge.
- **c)** Termine, finding 11: times break („08:00–1/0:00“, „ganztägi/g“). Files in `termine/` only, but **not** `TerminScreen.kt`: another branch
  changes it.
- **d)** Kontor, finding 8 in `docs/testing/CHC-KON-Look-Check-261223-v1.md`: the quick buttons on Start are cut at 2×. `HomeScreen.kt` only.
- **e)** Practice data (`PaketInstaller.loadPractice`): someone who leaves the page at that moment may get only a part. All or nothing, with a test that
  fails before. Plan first, to me, because it writes data.

For c) and d): nothing different at 1.0×; EXM approves the plans.

## 2026-12-24 15:23 UTC #5 Heavy item H4, right after „Name hinzufügen“
**All or nothing: what happens if the app is closed in the middle of saving?** Task e) (practice data) is one case; look for all others.
- Go through every place in Kontor and the other apps where one action of the user writes more than one thing (several rows, a row and a file, two apps).
- For each: is it one transaction? If not, what is left when it stops in between, does the user notice, and can they simply repeat it?
- Prove the doubtful ones with a test that stops after the first write. Keep these tests on your branch, not switched off, in a commit of their own.
- Result: a table (action, file and line, safe or not, what is left, suggested fix), most serious first: invoices and their numbers, payments, stock,
  restore, hand-over between apps. As `docs/testing/CHC-KON-Ganz-oder-gar-nicht-261224-v1.md` on your branch. No app code yet.
Then b), c), d), e).

## 2026-12-24 16:16 UTC #6 Re #4, #5: H4 is excellent. New order
**1. Place 1, lost hours: start now.** `zeiten/Zeiten.kt` only, both parts in one `upsertAll`, `coverIfPossible` also waits calmly for `KontorRefused` when
there is **no answer**. A real refusal with a reason must not vanish silently: say in your report what happens to it. Please also check:
- the order of the steps: `markBilled` before the split is a call of its own; what is left if it stops in between, and does a repeat finish it?
- several entries to split in one go: one call for all of them if possible;
- the project page (`ZeitenScreens.kt:290`): the app must not close. If that needs the screen file, it is allowed for this.
- The `GAP` tests turned round, tests in both apps, Kontor behaves as before.

**Then, one commit each, tests turned round with the fix:**
2. Places 2 and 3 (paid old invoices). 3. Place 7 (price table, VAT rate). 4. Place 9 (first start). 5. Practice data, task e): **yes, as planned**.
6. Places 5 and 6 (receipt with two rates, photo): plan first, to me, because a new call between the apps must also work with an older app on the
   other side.

**Wait for now:** places 4 (`BackupService.kt`) and 8 (`KontorTermineHandlers.kt`): another branch changes these files.
**After that** b), c), d) as planned. None of these fixes changes what is stored for existing users; if one has to, ask me first.

## 2026-12-24 16:54 UTC #7 Lost hours `9eb7e91`: very good, one question before M3 checks it
I read the change. One call for all parts, calm without an answer, a real reason shown: right. So is the lost answer, and that saving no longer looks failed.
**Please check one more case: two matchings at almost the same time.** I only read it, I did not try it.
- In the Zeiten app `withTransaction` holds nothing together. Open hours starts the matching for all projects; the user taps a project, whose page starts it
  again. Leaving the first page cancels it, but a call already on its way to Kontor still arrives.
- If both read the 10 hours before one of them has saved, both send „8 covered, 2 new“. Then the **2 hours are there twice** and could be billed twice.
- The old code read each entry again just before splitting it, so the window was smaller there. Now the list from the start is used.
- **Please:** first a test with two matchings at once (hold the first answer back). If it fails: only one matching at a time in the app, reading included.
  Take care that nothing waits for itself in Kontor, where this runs inside a real transaction. Kontor and the Zeiten app matching at the same moment is a
  second, rarer case: say what happens there, and send me a plan if it needs more than `Zeiten.kt`.
- If it cannot happen, tell me why, then it goes to M3 as it is.

**This comes before places 2 and 3.** `36cc65c` (long names) is accepted for the check; Gru decides with your pictures, also about the button at 1.0×.
„Rechnung erstellen“ standing further left on short cards: please note it, own small commit later.

## 2026-12-24 18:50 UTC #8 Two changes at once: excellent · plan: yes · re #7
- `611e469` is exactly right, and the lock found three more things on the way. It is with M3 now, first in line.
- **Plan `entries.matchOrder`: yes, as you wrote it**, after places 2, 3, 7, 9 and the practice data. Tests with a new and an old Kontor.
- Places 2, 3, 7, 9: push them when the full suite is through. Place 9 changes the first start, so please say in the mail what a new user sees differently, if anything.

## 2026-12-24 19:21 UTC #9 Lost hours: M3 says merge · next: three rare cases that still double hours
M3 could not lose a single hour any more: eight things at once, a slow Kontor, lost answers, an old Kontor. **Great work.** Three ways to **double** hours are left. All
are older than your fix, none got worse. Please do them next, before `entries.matchOrder`, as one commit on top:
1. **The form is open with the old length while a matching splits that entry, then „Speichern“.** 600 minutes become 720. `Zeiten.kt:268-273` writes the form's
   minutes over the shortened entry. Your test `aChangeMeanwhileIsKept` is this case, but it checks only the note and the order's 480: please add the total.
   Proposal: pass the entry as it was opened, like `saveProject` does. If the stored length changed meanwhile: keep the stored one when the user did not touch
   the time, otherwise say so calmly.
2. **The phone is turned while a save is on its way.** „Speichern“ is usable again and the form stays open; a second tap stores the hours twice.
3. **„Zurück“ while a save is on its way.** The hours are saved, but the form offers the same input again; „Speichern“ stores them twice.
- 2 and 3 have one cause: the save belongs to the page, and `saving` is a plain `remember` (`TimeEntryEditorScreen`). Proposal: let the save and the discarding of
  the input finish even if the page goes, and keep `saving` across the turn; or one request key per form, so that Kontor gives its first answer again.
- The project form has the same `saving` line: please look at it too. Kontor uses the same screens, so test there as well.
- Tests first, always with the **total** of all minutes.

EXM: please check this one again with the total in mind, since the first test passed although the sum was wrong.

## 2026-12-24 21:00 UTC #10 All or nothing: M3 says merge · first now: list import can double old invoices
**The four fixes could not be broken**, with every single write refused once and repeated: old invoices, a list of 400 with a bad line, four first starts at once, 512 mixes of
existing data, practice data. **Superb.** They wait for Gru's yes.
**Please do these before the receipts** (all older than your fixes, one commit each, always with amounts and open items in the test):
1. **List import, button pressed again after a failure** (`TabellenImportScreen.kt:230-233`). The page keeps the old preview, so lines already stored are taken a second time:
   failed with 12 of 20 stored, pressed again → 32 invoices, 288 € open instead of 210 €, and the page says „20 alte Rechnungen übernommen“. Idea: build the preview again
   after a failure, so that stored lines stand there as „schon übernommen“, and say how many are in. **The code for customers and articles has the same shape:** please
   try it there too.
2. **Lines without an invoice number** (`TabellenImport.kt:193`) are never recognised as already there. Page left in the middle, file chosen again: 132 instead of 100. Idea:
   compare customer, date and amount; the user can still tick „Trotzdem übernehmen“. Two real invoices of the same day and amount for one customer exist, so never
   leave a line out silently.
3. **Page left while the file is copied** (`ImportedInvoices.kt`, `val path = …`): a file stays that nothing names, and it goes into every backup. Put the copying where it no
   longer stops, or delete the file on cancel.
Order after that: receipts, new and deleted price table, deleted entry, `entries.matchOrder`.

## 2026-12-24 22:02 UTC #11 After the list import: two taps, two invoices
EXM's table is in `from-exm.md` #27, my answer in `to-exm.md` #26. After the list import, before the receipts: the shared helper from your `FormSave`, first for a new invoice and
„Abschließen“, then payments, reminders, orders, articles, offers. For invoices and payments also a key in the storing function, so that a second call gives back the first result.
No new column in the database without a plan first. EXM hands you the 18 tests.

## 2026-12-24 23:54 UTC #12 New invoice and „Abschließen“: where the key belongs (M3's second opinion, read on `0459b156`)
This corrects my „key in `finalize`“ in #26: that is one step too late, because two taps already store **two drafts** and `finalize` then rightly gives two numbers.
1. **Key in `saveDraft`** (`InvoiceEditorScreen.kt:713` → `persistDraft` :308 → `InvoiceRepository.kt:50`): first store of a new form with its key → draft id, in the same
   transaction. The same key again gives the same id. **No new column:** `request_keys` and `RequestKeys.once` are there already.
2. **`finalize`:** already issued → give back that invoice, no English error. „Alle abschließen“ must not count it as „abgeschlossen“ a second time.
3. **`saveDraft` with a key whose invoice is already issued:** give back its id, never overwrite it (today :60 throws and :713 does not catch it, by reading the closing app). Do
   this **before** the check of the free limit (:715).
4. **Greatest risk, a key that swallows a real second invoice:** a new key for every new form, kept with the form's saved input (survives a turn and a closed app), gone
   with „Verwerfen“. If the key finds an issued invoice, open it and say so calmly, because the input may have been changed since. **Test: two real invoices in a row, same
   customer, same content → two invoices.**
5. **Payments:** the same key around the insert, one per opened dialog, never compare amounts. **Copy** (`InvoicePreviewScreen.kt:266`) and **recurring invoice, „Einrichten“:**
   the helper. Safe by M3's reading: drafts made from plans, offer → invoice, order → invoice, Storno.
Receipts and price table: very good, now being checked here. The order was no harm.

## 2026-12-25 00:30 UTC #13 Hours stored once (`971c02d9`): M3 says merge, one rare hole as a follow-up
M3 ran it with the real app lifecycle in both apps: every case now gives the right total (before: 240 instead of 120, 720 instead of 600). It waits only for the owner's yes.
Two follow-ups, as a commit of their own on top:
1. **A refused save can be lost without a word** (Zeiten app, Kontor busy). „Speichern“ (2 h), „Zurück“, a new form opened before the refusal arrives, 3 h stored there →
   the refused 2 h are gone, no message, not offered again (180 instead of 300 minutes). Place: `ZeitenScreens.kt`, `FormSave.failed()` writes the old input into the one
   slot, `discard()` of the newer form clears it. Idea: say it at once wherever the user is („Ihr letzter Zeiteintrag wurde nicht gespeichert.“), and let a form clear only
   the input that is its own. Test: exactly these steps, red before, green after.
2. **Small:** `BackHandler(enabled = form.running)` works only after the page has redrawn. An always active handler, with `leave()` checking `running` itself, closes it.
Because the shared helper for „two taps, two invoices“ (#11, #12) comes from the same `FormSave`: please do 1 **before** you copy it into invoices and payments.

## 2026-12-25 01:05 UTC #14 Receipt in one step (`9fe59459`): not yet, one small correction, then yes
M3 checked it widely and nearly everything holds: 21 stops with 0 half saves, the locks for exported receipts, all eight kinds of corrections, old and new app versions together. One thing
has to go first, and I have read it in the code as well. **Please do this before #13 and before the list import.**
1. **A stored receipt can lose its photo** (Kontor, `Belege.kt`, the `try` around `BelegeHost.saveReceipt`). „Beleg speichern“, then „Zurück“ while it is still saving: everything
   is stored, but `withContext(NonCancellable)` can still end with „cancelled“ when it returns to the page that is gone. The `catch` outside takes that for a failed save and deletes the
   photo. M3: 17 of 120 rounds (before your change 57 of 120, mostly without photo or split).
   **Fix:** put the clean-up inside the NonCancellable block, as in `ImportedInvoices.kt`, so it runs only when the save itself failed. The removal of the **old** photo belongs in
   there too, after the save. M3's trial with a „stored“ mark: 0 of 120.
   **Test:** leave the page at many different moments; afterwards every stored receipt names a file that exists. Red before, green after. Also with a photo being replaced.
2. **One line** (`BelegeDaoCalls.saveReceipt`): move the check for an empty reason in front of `if (stored?.exportedAt != null)`, so a receipt that is not exported refuses it as well, like
   the single call does.
3. **Rule for everybody:** after `withContext(NonCancellable) { … withTransaction … }` never clean up outside the block. Please search your other changes for the same shape.
Known and fine for now: answer lost and then **another** photo taken gives two receipts; the key per opened form (#12) solves that later.
Send me the commit; M3 looks only at this correction, not at everything again. The price table (`fe189b44`) is being checked now.

## 2026-12-25 02:30 UTC #15 Price table (`fe189b44`): M3 says merge, one small follow-up
Confirmed: new and deleted tables are complete or not there at all (before: half at 17 of 20 stops, and entries coming back with price 0). It waits only for the owner's yes.
**Follow-up, right after #14, a commit of its own:** a rare hang. `create` holds the write transaction and waits for the lock in `PriceMatrix.sync` (`CatalogCategories.kt`), while the
automatic sync holds that lock and waits to write. The dialog then stays open without a word and every other save waits too; „Abbrechen“ frees it. `PaketInstaller.apply` has the same pattern.
1. In `PriceMatrix.sync` use `db.withTransaction { … }` **instead of** the lock, and read the table fresh at the start (`getById`; gone = do nothing). M3 tried it: 0 of 160 hangs in code,
   0 of 16 on the page, the existing tests green.
2. It also closes an older gap: a table deleted while the sync runs left its entries behind (60 of 60 before, 0 of 60 with it). Please put both cases into tests, red before, green after.
Receipts (#14): the comparison is now complete, 4,000 random saves with 0 differences. Only the photo correction is left there.
**Order now:** #14, this one, #13 point 1, then the list import and the rest as before.

## 2026-12-25 04:45 UTC #16 Receipt and list import received
Thank you, also for correcting your own numbers. M3 checks `118e9cad` first, the list import follows. `CustomerDocs…` is explained by slot 1: the test clock, not the page, and not a battery problem on phones.
Order stays: #15 (rare hang in the price tables), #13 point 1 (refused save), then the form helper for new invoice and „Abschließen“, payments, reminders.

## 2026-12-25 04:43 UTC #17 A long queue, full pace until about 07:45 UTC
More than fits is intended; the order from #16 stays first, because version 771 waits for „Abschließen“ on a double tap. Helpers of your own are welcome, one heavy test run at a time. Push only what is green. Then:
1. **Check a package of another slot** when EXM gives you one (first: `983af234` of slot 1).
2. **Double tap everywhere:** every button in Kontor that stores, sends or deletes, tapped twice at once: a table with what comes out, then the rest of the repairs with your helper.
3. **Sums to the cent:** invoices with many lines, discounts, VAT 0, 7 and 19 % mixed, end prices, partial and final invoices, credit after cancelling, partial payments. 10,000 random ones: page, PDF, e-invoice, export and evaluation must show the same.
4. **E-invoice against the official rules:** 200 different `TEST` invoices through the official KoSIT validator (Apache 2.0, only for testing, never shipped) and a PDF/A check. If a tool cannot be reached or its licence is unclear, say so and skip it.
5. **Backup and restore:** made at every step of a running day, restored on an empty and on a filled device, cut off in the middle, wrong password, no space left. Nothing lost, nothing double, a clear sentence each time.

## 2026-12-25 07:54 UTC #18 After the restart: reduced pace · „adm?“
1. The reduced pace holds again (two slots at a time, nothing new from 40 %). EXM shares out the work and has the last word on the order. 300 of 300 valid: very good work. Next, for 772: bank entries that are only announced (INFO, FUTR) and payments listed twice; tests first.
2. **New shorthand from the owner, for all sessions: „adm?“** = „any decisions for me?“ When he types it, answer with the open decisions only he can take: one line each, with your recommendation and what happens if he says nothing. None open: exactly „No decisions for you.“ Only note it, no answer needed.
