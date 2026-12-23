# Outgoing payments ↔ receipts and supplier invoices – design, phase 1 (M2, 23.12.2026)

**Summary.** An outgoing bank line suggests the fitting receipt (`Expense`) or supplier invoice (`ReceivedInvoice`). The
user confirms every match; it happens once, both or nothing, and can be undone. A match is a **link, not a booking**: it
changes no amount, date, tax rate, category or „Bezahlt mit“, so the DATEV bookings stay the same. Kontor only.
**Answered by M the same day; the decisions are at the end.**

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
| Less paid (Skonto) | user ticks „Damit ist die Rechnung bezahlt“. The receipt's amount and tax stay as they are (decision 3) |
| One payment for several documents (collective transfer, credit card bill) | yes, through `bank_line_links`: the user picks the documents; the payment stays open until the sum is reached |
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
  (Merker)“ in `Eingangsrechnungen.csv` and the hint in the export check, exactly as if ticked by hand (decision 2).
- Undo („Rückgängig“ or later „Zuordnung lösen“) takes the link away, and `paid` only if this match had set it.
- A match does not write `bank_lines.status`. A payment is open while its links add up to less than its amount and it is
  not IGNORED. A deleted document takes its links along (cascade), so the payment is open again without extra code.
- **Belege data moved to the Belege app (old installs, `BelegeMoved`):** Kontor's tables are a copy there, and every
  refresh deletes and rewrites them, which would delete the links too. Kontor offers no matching in that state.
- **Old lines:** outgoing lines have been stored since 747 without being shown. So no „214 Zahlungen prüfen“: the card
  counts only lines with a suggestion; the rest is folded under „Ohne Vorschlag“.

## Files
New Kontor-only package `de.chc.rechnung.ausgang`: `OutgoingMatch` (rules, plain functions), `OutgoingDao`,
`OutgoingPayments`, `OutgoingUi`. Payments and receipts come through `belege/BelegePaymentSource`, an interface owned by
Belege (`BelegeBoundaryTest`). `belege/**` is compiled into the Belege app too, and new methods in `BankLineDao` would
break `RemoteBelege`; hence a separate DAO.
Small edits outside the package, made by M2 with M's agreement: (1) one line in `AppDatabase` for `OutgoingDao`; (2) a
slot in `BelegeHost` and its empty twin in `:belege`, so the card can stand on the „Kontoauszüge“ tab; (3) one line each
in `ExpenseEditorScreen` and `ReceivedInvoiceScreen` for the card „Bezahlt laut Kontoauszug“.

## Decisions (M, 23.12.2026)
1. Schema 44 gets the table `bank_line_links` (id, bankLineId, expenseId?, receivedInvoiceId?, amount, createdAt; unique per
   line and document; cascade on delete) instead of two columns. Exactly one document per link, and links not above the
   payment, are checked in the transaction. Column `setPaid` added at M2's request.
2. A confirmed match sets `ReceivedInvoice.paid`; undoing takes it back only if the match had set it.
3. Skonto: a hint only, no calculation. On M's list for the tax advisor.

## Built (M2, 23.12.2026) – situations it touches (`docs/testing/situations-checklist.md`)
| # | Answer |
|---|---|
| A2 update | Handled: schema 44 only adds tables (`Migration44Test`); old outgoing lines are not presented as open tasks |
| B1, B3 other apps missing or silent | Does not apply: Kontor only |
| B4, D1 sent twice, double tap, change of mind | Handled: `OutgoingLinkOnceTest`, `OutgoingPaidMarkTest`, `OutgoingUi*Test` |
| B7 Belege moved, mirror rewrites the tables | Handled by offering no matching: `OutgoingMovedBelegeTest` (shows that links would be lost). It goes through the real hand-back call; matching works again afterwards |
| C1 rotation | The chosen receipts survive; the question about a rest closes and has to be opened again (not tested) |
| C2 stopped in between | Handled: one transaction |
| C7 large font, tablet | Handled: `OutgoingUiLargeFontTest`, `OutgoingUiTabletTest`. Dark mode and screen reader: not checked |
| D4 ten years | 5,000 payments × 5,000 receipts: 1.4 s for the rules on the build machine; not measured on a phone |

**Known limits:** money back from suppliers, credit notes and other currencies are not matched. A collective line in a CAMT
file shows only its first payee. The card on the supplier invoice is the same component as on the receipt, but was not
walked through on that screen.
