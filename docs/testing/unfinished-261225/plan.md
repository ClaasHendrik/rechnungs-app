# Plan: unfinished input (to-exm #88 A, topic 2 of 772)

State: plan only, nothing built. Read from the code of `claude/exc1` with 771 in it.
**Order:** A1 → A2 with the line of #86.1 → A3 → pictures → A4 (own step, own second check) → A5. A4 stays in 772; if time gets short, A2 and A3 wait (#91).

## What the code does today, and what the plan has to repair
| | Finding | Where |
|---|---|---|
| F1 | One file per form type, the newest wins without a word | `Unfinished.file` |
| F2 | Input for a record that is locked or deleted meanwhile is thrown away silently | `DraftScope`, `stillEditable` false → `clear`, `forgetRefused` |
| F3 | Every form writes the whole record as it stood when the form was opened. This also happens without unfinished input: article open, prices raised elsewhere, „Speichern“ → old price is back | table under A4 |
| F4 | Saving an order that was fixed meanwhile writes nothing, returns the id, so the form reports success. Read from the code, not tried | `OrderRepository.save`, l. 162 |
| F5 | Restoring a backup leaves kept input in place, but the record numbers go back. Input for customer 57 can then meet another customer 57. Read from the code, not tried | `BackupService`; no mention of `unfinished/` |

## A1 One per record
**Files:** `DraftRetention.kt`, `OneSave.kt` (`clearSaved`, `keepRefused`), `BackupService.kt` (F5). No screen changes.
**Stored data:** `files/unfinished/<type>.<recordId>.bin`; a new record gets `<type>.new-<time first kept>.bin`, so two new invoices can wait side by side. Added to the content: version, name of the record, the values the form loaded (for A4).
**Files of 771:** `<type>.bin` is read and renamed at the first start, never rewritten before the user acts; `.refused` files stay as they are and are listed too. An unreadable file stays on disk and „To Do“ says so.
**Limit, suggestion:** nothing is deleted by age or number. A file has 1 to 10 KB (measured: receipt 1.5 KB). „To Do“ shows the newest three and „Alle anzeigen“; from 30 days on a line also names the date. Only the user removes something.
**F2:** locked or deleted record: kept until the user has seen one sentence why, with the entered values to read. **F5:** a restore marks all kept input „von vor der Wiederherstellung“; it is then opened only as something to read or as a new record, never on top of a record.
**Risk:** medium, stored data. **Tests:** two orders, two new invoices, update from real 771 files (fixtures exist since #81.1), `.refused`, unreadable file, app ended by Android, restore, move to a new phone (`data_extraction_rules.xml` takes the folder along already).

## A2 Shown at once, line at the top, with #86.1
**Files:** `DraftRetention.kt` (`UnfinishedPrompt` goes), all eight forms (one shared line component in `ui-kit`), guide texts and test cases that name „Weiter bearbeiten“.
**Existing record, drawing in words:** under the title bar a full-width band in the calm information colour, pencil icon. First line „Noch nicht gespeichert, Eingaben von 14:05“ (older than today: with date). Below it „Speichern“ and „Verwerfen“; at 200 % one under the other. „Verwerfen“ asks as today.
**New record, my view:** show the kept input at once too, with the same band and „Neu beginnen“ in place of „Speichern“, as an outlined button of full height. „Neu beginnen“ needs no question, because it deletes nothing: it opens an empty form and the other one stays in „To Do“. „Verwerfen“ deletes and asks. Saving a new one is done with the form's own buttons.
**While typing (#86.1):** the same place shows „Eingaben gemerkt um 14:05“, small, without buttons, only after the file has been written. If writing fails, it says so. The two fixed sentences in invoice and offer go.
**A photo alone:** is not kept (a picked file may not be readable after a restart). Today nothing says so. Suggestion: copy the chosen photo to `files/unfinished/` with the receipt; until then the line says „Das Foto bitte noch einmal auswählen“.
**Risk:** small for data, large for habits and pictures. **Tests:** eight forms, phone and tablet, 100 and 200 %, light and dark, small apps; a new form with nothing entered shows no band (#81.1).

## A3 Reminder in „To Do“
**Files:** `HomeScreen.kt`, `HomeSummary`, a list function in `Unfinished`, routes in `MainActivity.kt`; start pages of the Belege and Zeiten apps.
**Drawing in words:** first group in „To Do“, heading „Eingaben noch nicht gespeichert“; one line each, „Auftrag · TEST Familie Kern“ and below „von 14:05“. A new one: „Neue Rechnung · TEST Familie Kern“, without a customer „Neue Rechnung“. One tap opens the form with the band. „Alles erledigt“ appears only if this group is empty.
**Limit:** Kontor cannot see what waits in the small apps; each app shows its own.
**Risk:** small. Topic 4 works on the same two files afterwards. **Tests:** order of the lines, tap for each type on phone and tablet, line goes after saving and after discarding.

## A4 Save only what the user changed (own step)
**What each form saves today**
| Form | Writes | Protection today |
|---|---|---|
| Invoice | `InvoiceRepository.saveDraft`: `invoiceDao.upsert`, all positions deleted and written again | issued → refused; internal note kept |
| Offer | `OfferRepository.saveDraft`, same way | only a draft; internal note kept |
| Order | `OrderRepository.save`, same way | fixed → nothing written, but F4 |
| Customer | `CustomerAddressesStore.save`: `customerDao.upsert` and addresses | history of addresses, no check of values |
| Article | `productDao.upsert` straight from the screen; price table too (`ProductsScreen.kt:233`) | none |
| Receipt | `Belege.saveExpense` → one step in Kontor | reason needed after export |
| Project | `Zeiten.saveProject` | link to the order only |
| Time entry | `Zeiten.saveEntries` | billed → refused; minutes compared (`TimeChanged`) |

**How:** three values per field: loaded, entered, stored now. One pure function in `ui-kit` decides: entered = loaded → keep stored; stored = loaded or stored = entered → take entered; otherwise ask. The comparison and the write happen in the same transaction. Fields that belong together count as one: street with number, postcode and town; price with VAT rate; from, to, break and minutes. **Positions count as one field**: merging single lines of an invoice is guessing with money.
**The question:** „Der Preis wurde inzwischen geändert: gespeichert 95,00 €, von Ihnen eingegeben 90,00 €.“ Two buttons that name the values. Several fields: one page with all of them.
**Locked records** stay as they are, with one sentence („Diese Rechnung ist abgeschlossen. Ihre Eingaben wurden nicht übernommen.“). F4 is repaired with it.
**Files kept by 771** hold no loaded values. Then every field that differs from the stored record is shown before saving; nothing is taken over unseen.
**Small apps:** they write through Kontor. The loaded values go along with the call and Kontor compares, because reading first and writing later leaves a gap. An older Kontor does not know this: the app then compares itself, as `TimeChanged` does today. `NEEDS_KONTOR` stays. No change to the database schema.
**Risk:** high, all eight ways of saving. Suggested commits: function with tests; article and customer; order and offer; invoice; receipt, project and time entry with Kontor. **Tests per form:** other field changed, same field changed, same value on both sides, locked meanwhile, deleted meanwhile, tapped twice.

## A5 Price change for all articles
**Files:** `PriceToolsUi.kt` (preview), `BulkPriceChange`. The preview counts kept article input whose entered price differs from its loaded price: „Bei 2 Artikeln haben Sie einen Preis eingegeben und noch nicht gespeichert.“ It does not stop the change. On return only A4 asks. **Risk:** small, needs A1 and A4. **Test:** price raised in between, other field changed in between.

## Decisions wanted from M
1. No deletion by age or number, only the user removes (A1)? I recommend yes.
2. „Neu beginnen“ without a question, the other input stays in „To Do“ (A2)? I recommend yes.
3. Keep the photo of an unfinished receipt too (A2)? I recommend yes, as a commit of its own; it can wait for 773.
4. F4 and F5 exist in 771. Repair with A4 and A1, or earlier as a commit of their own? I recommend F5 with A1, F4 at once.
