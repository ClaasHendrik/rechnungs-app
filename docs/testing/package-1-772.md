# First package for 772: what changes

For the owners to read. Ready on `claude/exm` as `b96a9f24`; the tested code is the same, file by file. TEST data only.
**This is not 772 yet.** Still to come before a user gets it: the coloured line and the reminder for unfinished input, „save only what was changed“,
two small pieces for the backup, then topics 4 to 6. The number after each line is the row in the full list (mails #121, #129 and the table at the end). The pictures are at the end, too.

## A. What you will see (please look at these)
| | Before | Now | Picture |
|---|---|---|---|
| 1 | An article from the catalogue: the page jumped | the page stays, the amount is selected (14) | P1 |
| 2 | „Frei“ put the new position out of sight | the page goes there, the cursor stands in the description (21) | P2 |
| 3 | „Rechnung öffnen“ in an order showed a draft in the preview, with no way to finish it | the draft opens in the editor; a deleted one: „Diese Rechnung gibt es nicht mehr.“ (23) | P3 |
| 4 | Unfinished input: only one per kind of form, and the question came after just looking | one for each record, and only if something was typed (15, 16) | none |
| 5 | | „Einzelne Angaben konnten nicht gemerkt werden. Bitte prüfen Sie alle Felder.“ and „Die Positionen konnten nicht gemerkt werden. Bitte geben Sie sie neu ein.“ (16) | none |
| 6 | Bank file: known payments between the new ones | „Schon vorhanden“ folded at the top; what is not booked is named; a hint for two payments that look the same (10, 11, 24) | P4 |
| 7 | Export for the tax adviser: a missing PDF was not mentioned | one sentence names the invoices (8) | P5 |
| 8 | Backup page: texts promised more than was sure | new texts, „Zuletzt geprüft“, „Am neuen Speicherort liegt noch keine Sicherung.“ (20, 27) | P6 |
| 9 | An order reported as delivered elsewhere: saving closed the page, the input was gone | „Nicht gespeichert“ with the reason, the input stays (25) | P7 |
| 10 | Receipt, time entry, order, project deleted elsewhere: saving brought it back | it stays deleted, the page says so, the input stays (26, 29) | P7, P8 |
| 11 | „Das lässt sich nicht rückgängig machen.“ | „Dieser Vorgang lässt sich nicht rückgängig machen.“ (9) | none |
| 12 | A new project made from the time entry form was not selected | it is selected (18) | none |
| 13 | Contacts on Android 17: our own list with a permission | Android's own picker, no permission (4) | only on a real phone |
| 14 | Licence pages: three parts were not named | named with their text (30) | none |

## B. Repaired, nothing to see
- **Stored dates of an order** are never overwritten by a step; „Rückgängig“ takes back only its own step (28).
- **Backups:** two in the same minute no longer overwrite each other, the evenings before stay, an evening without a change writes none (at the latest after 30 days),
  never more than 3 old copies deleted per run (19). Usually up to 14 copies in the folder.
- **Storage full while saving:** a message instead of a crash (17). · **Very first start:** the app can no longer close because of the settings (30).
- **Two places at once:** old hours and receipts from two phones count once (3), hours changed in two places (6), internal note when the page is left (12), a turned page offers no stored entry again (1).
- **Faster:** a list of 2,000 old invoices in 2.5 s instead of 176 (7), start page (5). · PDF documents are always closed (22). · Small apps say what moves to a new phone (2). · Test pictures (13).

## C. Known and not in this package
Decided by M, these two come first in the rest of 772. Both are rare, older than 772, and nothing stored gets lost:
- **Kontor closes** when you make a project from an order that has just been deleted on the other device.
- **A cancelled order can still be confirmed** if it had only a delivery note. Kontor then makes a draft invoice from it, without a number.

Also known:
- Kontor closes when a PDF can't be written („Teilen“, „Lieferschein“, „Drucken“, „Per E-Mail“): decided, right after those two.
- A bank payment that is already booked or ignored gives no hint when it comes again in another kind of file: decided, topic 5.
- A settings file that is damaged on the phone is refused at every start, so the app would not open; some damaged ones are read as empty. Very rare, because the file
  is always replaced as a whole. The same in 771; only seen with files damaged on purpose. For M to place.
- „Geliefert“ in Kontor and in Termine within the same few seconds, then „Rückgängig“: the order is open again. Leave it.

## D. Tests
| Run | Result |
|---|---|
| Update from 768, 769, 770 and 771 and restoring their backups, business of ten years, unfinished input of 771 in it | 13 tests, 0 failed; every row, figure and file as before, the unfinished input is offered |
| Kontor, complete | 1,538 tests, 0 failed, 29 of them skipped: 26 look walks and three others |
| Kontor's 26 look walks, afterwards on the same code | 26, 0 failed; 2,380 pictures; the changed pages looked at on phone and tablet and at 200 %: nothing new, only flaws known from the look checks |
| Termine, Zeiten, Scanner, Belege, Einkauf with their look walks | 1,915 (405, 321, 356, 287, 546), 0 failed. Belege at first 192 failed, see below |
| The apps together | 38, 0 failed |

**Belege, 192 failed at first:** one cause, in the test only. The walk made its sample receipts with a number of its own, and since row 26 Kontor refuses a number it does
not know. No path in the apps stores a receipt that way. The test is corrected (`6f6f6cd3`); then all of Belege again: 287, 0 failed.

**Skipped and not repeated:** ten years of data as a speed test, the backup size test (last on `892f283c`), a reading rate that needs files we do not have.

**Not tested at all:** a real phone, a real keyboard, a real cloud, files of real banks, two installed apps of different versions, the contact picker on Android 17.

## E. Rows 25 to 30 of the full list
| # | Commits | In one line | Tried by |
|---|---|---|---|
| 25 | `fbf19b8a` | order fixed elsewhere: nothing typed gets lost | slot 1, slot 2 |
| 26 | `e052caa1` | receipt and time entry deleted elsewhere stay deleted | slot 1, slot 2 |
| 27 | `fcfcc5ca` | backup page: new place without a copy, no cloud named for a place on the phone | slot 1, slot 2 |
| 28 | `391ed791` | a stored date of an order is never overwritten | slot 1, slot 2 |
| 29 | `c9fe85e8` | order and project deleted elsewhere stay deleted | slot 1, slot 2 |
| 30 | `5869579e` `07728221` | settings library 1.1.7, licence texts | EXM, slot 2: 61 settings both ways, 1,206 broken files |

## Pictures
**P1** An article from the catalogue, phone and tablet
<img src="position-261225/phone_100.png" width="440"> <img src="position-261225/tablet_100.png" width="800">

**P2** „Frei“, phone and tablet
<img src="position-261226/free_phone.png" width="800"> <img src="position-261226/free_tablet.png" width="900">

**P3** „Rechnung öffnen“ in an order, before and after
<img src="order-invoice-261226/phone_before_after.png" width="560"> <img src="order-invoice-261226/tablet_before_after.png" width="900">

**P4** Bank file: known payments folded and open · what is not booked · two that look the same
<img src="bank-261225/known-folded-phone.png" width="260"> <img src="bank-261225/known-open-phone.png" width="260"> <img src="bank-261225/left-out-phone.png" width="260"> <img src="bank-261225/pair-phone.png" width="260">

**P5** Export for the tax adviser, before and after
<img src="export-261225/phone_100-before.png" width="300"> <img src="export-261225/phone_100-after.png" width="300">

**P6** Backup page: the texts, what it says when, and a new place without a backup
<img src="backup-texts-261226/phone.png" width="900"> <img src="backup-texts-261226/states.png" width="400"> <img src="backup-texts-261226/new-place-phone.png" width="800">

**P7** Changed or deleted elsewhere meanwhile
<img src="two-places-refused.png" width="800">

**P8** A project deleted elsewhere, text size 200 %
<img src="project-deleted-phone-200.png" width="300">
