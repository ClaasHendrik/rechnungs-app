# Outgoing payments ↔ receipts and supplier invoices – design, phase 1 (M2, 23.12.2026)

**Summary.** An outgoing bank line suggests the fitting receipt (`Expense`) or supplier invoice (`ReceivedInvoice`). The
user confirms every match; it happens once, both or nothing, and can be undone. A match is a **link, not a booking**: it
changes no amount, date, tax rate, category or „Bezahlt mit“, so the DATEV bookings stay the same. Kontor only.
**One point needs M before schema 44 leaves the house: question 1.**

## Matching rules (first hit wins; amounts compared in cents against what is still unpaid on the document)
| Rule | Condition | Shown as |
|---|---|---|
| A | Document number in the reference, same amount | „Rechnungsnummer … im Verwendungszweck“ |
| B | Document number in the reference, other amount | the same, plus „Betrag weicht ab“ and the difference |
| C | Same amount, name or known IBAN fits, date fits | „gleicher Betrag, Empfänger passt“ |
| D | Same amount, document at most 7 days older than the payment, name not recognised, only one candidate and only one such payment | „Könnte passen: gleicher Betrag, Datum passt“ |

- A number needs four characters and a digit, and must not be part of a longer number. In rule B a number of fewer than
  six characters also needs the fitting name.
- Name: whole words, without legal forms and general words („GmbH“, „Tankstelle“), searched in payee and reference (card
  payments name the shop there). Known IBAN = the IBAN of an earlier confirmed payment to the same supplier.
- Date for C: document from 60 days before (supplier invoice: 120) to 10 days after the payment.
- **Several fit equally well → no suggestion**, „Mehrere passen – bitte wählen“. Monthly bills of the same amount: the
  nearest one, only when it is clearly nearer (14 days or more).
- Never suggested: receipts paid „Bar“ or „Privat“, credit notes, other currencies than euro, fully paid documents. An
  invoice only marked „Habe ich bezahlt“ by hand is still suggested: the bank line is the missing proof.

## Cases
| Case | Phase 1 |
|---|---|
| Part payments, several payments for one document | yes: the document stays open until the sum is reached („300,00 € von 500,00 € bezahlt“) |
| Less paid (Skonto) | user ticks „Damit ist die Rechnung bezahlt“. The receipt's amount and tax stay as they are (question 3) |
| One payment for several documents (collective transfer, credit card bill) | **not possible with one id per line → question 1** |
| Private withdrawal, bank fee, wages, tax, loan, transfer between own accounts | „Ohne Beleg erledigt“ (status IGNORED) with „Rückgängig“; no tax statement by us |
| The same purchase stored as receipt and as e-invoice | both fit → the user chooses, no guess |
| Money back from a supplier | not in phase 1 (incoming line) |
| Collective line in a CAMT file | the import reads only the first payee; the amount then differs, so at most rule B |

## Safety
- One transaction: read the line again, check, link, set `paid`. A repeat or double tap gets its OK and changes nothing;
  a line linked elsewhere is refused in plain words. A failure leaves everything as before.
- **After the tax export:** linking and undoing stay allowed, because no booking field changes; no correction entry,
  `exportedAt` untouched.
- `ReceivedInvoice.paid` is set when the sum is reached or the user says so. This shows in two existing places: „Bezahlt
  (Merker)“ in `Eingangsrechnungen.csv` and the hint in the export check, exactly as if ticked by hand (question 2).
- Undo at once restores the earlier state exactly. Later („Zuordnung lösen“) a small dialog asks whether the invoice
  stays marked as paid.
- A linked document that is deleted: the line counts as open again (the query checks that the document still exists), so
  the delete code needs no change.
- **Old lines:** outgoing lines have been stored since 747 without being shown. So no „214 Zahlungen prüfen“: the card
  counts only lines with a suggestion; the rest is folded under „Ohne Vorschlag“.

## Files
New Kontor-only package `de.chc.rechnung.ausgang`: `OutgoingMatch` (rules, plain functions), `OutgoingDao`,
`OutgoingBooking`, `OutgoingUi`. `belege/**` is compiled into the Belege app too, and new methods in `BankLineDao` would
break `RemoteBelege`; hence a separate DAO.
**Needed from M (outside my files):** (1) one line in `AppDatabase` for `OutgoingDao`; (2) a slot in `BelegeHost` and its
twin in `:belege` (empty there), so the card can stand on the „Kontoauszüge“ tab; (3) one line each in
`ExpenseEditorScreen` and `ReceivedInvoiceScreen` for the card „Bezahlt laut Kontoauszug“.

## Questions to M (my default is used until you answer)
1. **Link table instead of two columns?** Two ids on `bank_lines` allow one document per payment. Collective transfers and
   credit card bills are everyday cases, and adding a table later leaves two sources of truth. Recommendation, as 44 is
   not handed out yet: `bank_line_links(id, bankLineId, expenseId?, receivedInvoiceId?, amount)` instead of the columns.
   Default if you keep the columns: one document per payment, collective payments „Ohne Beleg erledigt“.
2. Set `paid` through a confirmed match, although it shows in the CSV? Default: yes, format unchanged.
3. Skonto on a receipt lowers the input tax; we only link. Default: hint „Betrag auf dem Beleg prüfen“, no
   calculation. Worth a question to the tax advisor.
