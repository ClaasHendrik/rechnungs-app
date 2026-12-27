# Second package for 772: what changes after the first one

For the owners to read. Ready on `claude/exm` as `aafc5bb8`; the tested code is the same, file by file. It contains the first package (`package-1-772.md`). TEST data only.
**This is not 772 yet:** the keyboard (`docs/testing/keyboard-261227.md`) is on the branch on top of it; „file opened from another app“ and two texts come from M.
**It changes the database (schema 44 to 45):** two new columns for the reminder letters. After this update version 771 can no longer read a backup made with it; backups of 768 to 771 can still be read.

## A. Payment in instalments
| | Before | Now | Picture |
|---|---|---|---|
| 1 | One missed instalment: start page and „Offene Posten“ called the whole open amount overdue | only what is due by now is overdue, with „(offen …)“ behind it where it is less than the open amount | P2 |
| 2 | The letter asked for the whole open amount | it names the missed instalments, asks only for them and says what follows later by plan | P1 |
| 3 | The stages counted for the whole invoice | every instalment starts with the friendly „Zahlungserinnerung“ | P1 |
| 4 | Nothing overdue yet: a letter could be made | „Es ist noch keine Rate überfällig. Die nächste ist am 18.02.2027 fällig.“ | none |
| 5 | Invoice page: an overdue instalment paid in part still showed its full amount | „noch 10,00 € von 110,00 € · überfällig“, and one line says that payments count for the oldest instalment first | P2 |
| 6 | The e-invoice named one date | it names every instalment with amount and date | none |

**With one payment everything stays as it was:** 1,352 pieces compared (e-invoice, PDF, letters, pages, CSV), only „Überzahlt“ is new. **Changed afterwards (27.12.):** „Zahlungserinnerung“ and „1. Mahnung“ have a new first sentence, with and without instalments; pictures and `exc2-checks/one-payment/files.txt` still show the old one.

## B. Paid too much
„Überzahlt: 10,00 €“ on the invoice page, in the customer's history and as a new last column in `Rechnungen.csv`; one sentence in `Liesmich.txt` explains it (P3). For the tax adviser: the columns before it did not move.

## C. Words instead of a crash or lost input
- A PDF or another file can't be written: Kontor says so and stays open. „Im Downloads-Ordner gespeichert“ appears only when the file is complete.
- Invoice or offer finished or deleted elsewhere meanwhile: the older form says so and keeps the input; it doesn't bring the deleted one back.
- Hours for a deleted order: refused in words. A cancelled order takes no further step, gets no draft invoice, and cancelling makes one copy.
- A new offer tapped twice quickly: one offer, one number (it could be two).
- An invoice without a number opens in the editor from a customer's history, too.

## D. Known and not in this package
- The e-invoice of a **final invoice** can ask for one cent more or less than the PDF (61 of 200 made-up ones). Older than this package; the owner's decision is open.
- A **cancelled** invoice that was paid too much says „Überzahlt“ on its page, but 0,00 in the CSV.
- After several letters a „1. Mahnung“ can say „trotz unserer 2. Mahnung vom …“. Rare.
- The two paper forms print neither the instalments nor the terms of payment.
- „Überzahlt“ in the overview of the history stands on the left, the other amounts on the right (P3). Looks only.

## E. Tests
| Run | Result |
|---|---|
| Update from 768, 769, 770 and 771 and restoring their backups, business of ten years | 13 tests, 0 failed; every row, figure and file as before. „Überzahlt“ is calculated once more by the test itself and agrees |
| Kontor, complete | 1,638 tests, 0 failed, 29 of them skipped: 26 look walks and three others |
| The look walks, afterwards on the same code | 29 (26 walks, 3 other tests), 0 failed; 2,380 pictures; the changed pages looked at on phone and tablet and at 200 %: nothing new |
| The apps together | 38, 0 failed |
| Second check by another session | every change; 400 made-up invoices with 1,439 letters: 0 differences; 52 kinds of amounts agree on all pages |

The update test was red the first time, only because it did not know the new column yet.
**Not run again:** the small apps; their code is the same as in the first package. **Skipped and not repeated:** ten years of data as a speed test, the backup size test, a reading rate that needs files we do not have.
**Not tested at all:** a real phone, the e-invoice with instalments in a tax adviser's or customer's program.

## Pictures
**P1** The letters for instalments, without and with a fee
<img src="instalments-261227/letters_1_2_5_missed_without_and_with_fee.png" width="1000">

**P2** Invoice page and „Offene Posten“ before and after, phone and tablet
(„before“ already has the corrected sums of row 1)
<img src="instalments-261227/phone100_before_after.png" width="900"> <img src="instalments-261227/tablet100_before_after.png" width="1000">

**P3** Paid too much: invoice page and customer history
<img src="instalments-261227/overpaid_page_and_history.png" width="600">
