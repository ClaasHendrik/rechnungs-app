# Plan: „Eingelesene Zahlungen“ (#55, 2)

Picture: `plan-list-phone.png` (trial build with invented data, not on the branch).

**What:** a plain list of all incoming payments read from bank files, newest first. Day, amount, payer, text, and the state in bold: „wartet“, „gebucht auf Rechnung 2026-0029“, „ignoriert“. Read only: no buttons, nothing to tap.

**Way there:** a text button „Eingelesene Zahlungen“ on the card „Zahlungseingänge aus dem Kontoauszug“, in Kontor and Belege, only when at least one was read. The same button at the end of „Zahlungseingänge prüfen“.

**No change of the database:** all states are stored already. The list reads page by page and has to stay quick with some thousand payments; a search field only if the owner misses it.

**Three points for M:**
1. **„gebucht auf Rechnung …“ can be wrong.** If a payment is deleted on the invoice, the bank line stays booked, by reading. It then waits nowhere, and reading the file again calls it „schon vorhanden“. Suggestion: the list asks the invoice and says „war gebucht, die Zahlung wurde auf der Rechnung gelöscht“. Letting it wait again would be better, but that is a repair of its own.
2. **An ignored payment cannot be fetched back** once „Rückgängig“ is gone from the screen. Read only means the user sees it here and can do nothing. Suggestion: one button „Wieder prüfen“ on ignored ones. If not wanted: strictly read only.
3. **Money going out** is not in this list, because it has its own page with its own states. Suggestion: leave it so.

**Effort:** one page, one test class, pictures on phone and tablet. No new library.
