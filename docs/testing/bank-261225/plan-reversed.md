# Plan: a bank payment waits again after its booking was reversed (772 or later, no code yet)

**Today (tried in a test):** booked, then reversed on the invoice: the bank line stays "booked", waits nowhere, and reading the file again changes nothing. The same when an old invoice taken over from a list is deleted: the line is booked to an invoice that no longer exists.

**Suggestion:** ask, never do it by itself. After „Storno“ of a payment that came from the bank, one question: „Soll die Zahlung vom Konto wieder auf eine Rechnung warten?“ with „Wieder prüfen“ and „Nein“. It must be a question, because a payment is also reversed when the bank took the money back; then it must not wait. If he says nothing or leaves: as today. The same step later from the list „Eingelesene Zahlungen“, which also covers old cases.

**How:** one new step in Kontor, in one transaction: only if the line is still booked to this invoice and its payment is reversed, it becomes "waiting" again. **No change of the database.**

**Finding the line without a link** (payments of 770 and 771 name no bank line): same invoice, same day, the text the booking writes, amount not above the line. Exactly one line fits: ask. None or several: no question, only the list. Text or day are not changed afterwards by the app, so the rule also finds old bookings.

| Case | What happens |
|---|---|
| Part amounts | The page always books the whole payment. If a part was booked, the whole line waits again; the reversed part is zero, so nothing counts twice. |
| One payment on several invoices | Not possible today: a line knows one invoice. Not part of this; it needs a table like `bank_line_links`, so a change of the database. |
| Reading the file again | Stays „schon vorhanden“, no second line, whatever its state. |
| Belege as its own app | The reversal happens in Kontor only; Belege then shows the line as waiting. **Trap:** handing back an older state from Belege sets a waiting line to "booked" again (`KontorBelegeHandlers`, "a booking made in the Belege app is kept"). It then has to check that the payment is on the invoice and not reversed. |
| Late repeat of the first booking | A lost answer repeated after the reversal would book again. Such a repeat has to be refused once a reversed payment for this line exists, unless the user chose the invoice anew. |
| Two equal payments on one invoice, same text | Two lines fit: no question, choose in the list. |

**For M:** (1) question after the reversal, yes or no? (2) „Wieder prüfen“ in the list for reversed ones as well as for ignored ones? My advice: yes to both, in that order after the list. **Effort:** one step, one question, the check at the hand-back, tests for every row above.
