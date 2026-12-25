# All or nothing: what is left when a save stops half way (H4)

State of the code: `e1e5c20` plus the commits on `claude/exc3`, 24.12.2026. **No app code was changed for this.**

## Short answer

- **Safe:** issuing an invoice with its number, Storno, bank payments, orders, offers, purchase orders, stock and the hand-back from the
  other apps are one step each: all or nothing.
- **Not safe:** 9 places leave something wrong behind (table 1), each proven by a test. The worst three: the Zeiten app can **lose worked
  hours**, a paid old invoice can **stay open for good**, and a restore that is stopped twice can **lose files**.
- Another 13 places are small or only read, not proven (table 2).

**It does not take a crash.** Nearly every save runs in the page it was started from (`rememberCoroutineScope`). Leaving the page with „Zurück“
at that moment stops it in the same way. Only saves that another app sends into Kontor do not depend on a page of Kontor.

**Update, same day:** places 1, 2, 3, 7 and 9 and „Load practice data“ are fixed on this branch, their tests are turned round. In place 1 the page did
close without the fix: that is proven now. Two matchings at once could also store hours twice, fixed as well (`TwoChangesAtOnceTest`).

## How it was proven

- A database trigger refuses the second write, so only the first is stored. For files, the reading of the file ends the save. In the Zeiten app
  the call before the second write never reaches Kontor.
- Tests: `app/src/test/java/de/chc/rechnung/safety/StoppedHalfwayTest.kt` (13 classes, 13 tests) and
  `zeiten/src/test/java/de/chc/zeiten/StoppedHalfwayZeitenTest.kt` (3 tests). All 16 pass.
- **Please note:** the tests for the gaps describe what happens **today** (marked `GAP`), so they are green now. Whoever fixes a place turns its
  test round. They do not protect anything until then. The three `…WholeTest` classes are normal tests for places that are safe.
- **One limit:** a real end of the process was not tried on a device. Whether data already written survives a power cut was not looked at.

## Table 1: not safe, proven by a test

Paths without a folder are below `app/src/main/java/de/chc/rechnung/`.

| # | Action | Place | What is left | Does the user notice? Can they repeat it? | Suggested fix |
|---|---|---|---|---|---|
| 1 | **Fixed.** **Zeiten app:** hours of a project are matched with its order. Happens by itself after saving hours and when the project or the open hours are opened | `zeiten/Zeiten.kt:384` (`applyOrderCover`, split) | An entry of 10 h, 8 of them ordered, becomes 8 h. **The other 2 h are gone** and are never billed. **One missing answer from Kontor is enough**, the app need not be closed | Not the loss. A repeat does not bring them back | Send both parts in one call (`upsertAll`), as for a crew. In Kontor itself this is one step already |
| 2 | **Fixed.** Old invoice taken over as **paid** | `domain/ImportedInvoices.kt:44` | Invoice without its payment: listed as open, later overdue | Only by looking. A repeat makes a second one, „Alt … (2)“ | Invoice, payment and file name in one transaction; store the file first, remove it on failure |
| 3 | **Fixed.** Old invoices from a **list** | `umstieg/TabellenImport.kt:219` | The rest of the list is missing, and the last invoice can be without its payment | A repeat brings the rest, but skips the half one as „schon übernommen“. **It stays open for good** | Solved by 2; one transaction per line is enough |
| 4 | **Restore** stopped, and the next start stopped too while it puts the old files back | `domain/backup/BackupService.kt:543` (`putBack`) | The start after that **deletes the files that were already back**. They are only left in the safety copy | No. The rows are there, the files are missing | Remove the mark `placing` as soon as the backup's files are gone, before the old ones are moved |
| 5 | **Fixed** (Belege app: once Kontor is updated too). **Receipt with two VAT rates**, new or changed | `belege/Belege.kt:83` (`saveExpense`) | Receipt without its split: **the whole amount counts with one rate**. When changing, the old split is lost | Hardly. Repeating a new one makes a second receipt; for a changed one the split can be entered again | One transaction for receipt, split and corrections in Kontor; one call into Kontor for the Belege app |
| 6 | **Fixed.** New receipt with **photo** | `belege/Belege.kt:83` | Receipt without its photo | Yes, the list says „ohne Foto“. A repeat makes a second receipt | Store the photo first, then the row with its file name |
| 7 | **Fixed.** Price table gets another **VAT rate** or unit | `domain/PriceTables.kt:45` (`update`) | The table shows the new rate, some of its entries keep the old one, and **new invoices take the wrong rate** | No. Saving the table once more puts it right | One transaction |
| 8 | **Fixed.** **Termine app:** „Erledigt“ with order delivered and date for the invoice | `verbund/KontorTermineHandlers.kt:181` (`done`) | Order delivered, the draft still has the old service date, appointment still open | Yes, the appointment is open. A repeat puts it right | One transaction |
| 9 | **Fixed.** **Very first start:** units and forms | `domain/UnitSeeds.kt:40`, `domain/DefaultTemplates.kt:58` | Only some units, no default form. Without one, **an order cannot be confirmed** | Yes, but the user cannot know why. The next start adds nothing | One transaction for the units; set the marks for the forms after the rows, not before |
| 10 | **Fixed.** **Einkauf app:** supplier e-invoice assigned to an order | `verbund/KontorEinkaufHandlers.kt` (`ASSIGN_INVOICE`) | Assigned, but the price paid is not remembered with the article's source, or only for some of them | No, the app said it worked | One transaction for both |

**The small apps as a whole:** `EveryWriteStoppedTest` stops every save, change and delete of Termine, Einkauf & Lager, Zeiten and Scanner at each of its
writes in Kontor and compares the whole database. Only places 8 and 10 were not whole. Not covered: Belege, and what an app does with several calls.

**More on place 1:** `coverIfPossible` (`zeiten/Zeiten.kt:429`) is meant to wait calmly when Kontor does not answer, but it only expects
`Zeiten.Locked`. A missing answer while saving an entry arrives as `KontorRefused` and passes through (proven). After saving hours, the user
then sees an error although the hours were saved. On the project page (`zeiten/ui/ZeitenScreens.kt:290`) nothing catches it, so the app would
probably close (only read, not tried). The fix for 1 should cover this too.

## Table 2: smaller, or only read

„Proven“ is written where a test exists; all others were **only read**.

| Action | Place | What is left | Repeat | Suggested fix |
|---|---|---|---|---|
| Bank statement gets a new file (**proven**) | `belege/Belege.kt:145` | The row names a file that is deleted | Choosing the file again helps | Delete the old file last |
| Delete an old invoice or a receipt (**proven**) | `domain/ImportedInvoices.kt:111`, `belege/Belege.kt:134` | The row is still there, its file is not | Deleting again works | Row first, then the file |
| Delete a received e-invoice or a bank statement | `domain/ReceivedInvoices.kt:107`, `belege/Belege.kt:157` | The same | Works; a second line in the log | The same |
| **Fixed** with 5. Change to a receipt the tax advisor already has | `belege/Belege.kt:83` | The correction is logged, the receipt is unchanged | Works; the correction is logged twice | Solved by 5 |
| Restore fails and not every old file can be moved back | `domain/backup/BackupService.kt:495`, `:80` | The next start takes the restore for finished and deletes the rest | No | Keep the waiting database until all files are back |
| Delete practice data | `domain/PracticeData.kt:45` | Rows are gone; practice receipts, PDFs and the counter may stay | Works, but the page then says 0 invoices | Clean up before the rows, or at the next start |
| **Fixed.** Load practice data (task e) | `pakete/PaketInstaller.kt:200` | Customers without some of their examples | Works, adds what is missing | One transaction |
| Industry package | `pakete/PaketInstaller.kt:161` | Settings changed, items missing, or not recorded as installed | Works | Settings last |
| **Fixed.** New or deleted price table | `domain/PriceTables.kt:27`, `:58` | Table with missing entries. After a stopped delete they come back **with price 0** at the next start | Works | One transaction |
| Another number series | `ui/screens/SettingsScreen.kt:123` | The counter is reset, the series is still the old one. Numbers come from the stored invoices; only a start number set before could be lost | Works | Both in one settings step |
| Export for the tax advisor | `domain/TaxAdvisorExport.kt:355` | File written, receipts not locked | Works | Low priority |
| **Termine app:** entry in the phone's calendar | `termine/…/TermineApp.kt:116` | Entry written, its number not remembered: the next change writes a second entry | No, delete one by hand | Look for the own entry before writing |
| Scanner: reading a scan | `scanner/…/ScanModel.kt` (`read`), `core/Ocr.kt:54` | A scan without text, perhaps an incomplete PDF, listed as finished | Scan again | Write under another name, rename at the end |

## Safe

| Action | Place | Shown by |
|---|---|---|
| Issue an invoice (number, status, cash payment) | `domain/InvoiceRepository.kt:83` | New test: still a draft, no gap in the numbers |
| Storno | `domain/InvoiceRepository.kt:183` | New test |
| Bank payment on an invoice, also from the Belege app | `domain/PaymentBooking.kt` (`bookBankLine`) | Existing test `Round770BankOnceKontorTest` |
| Goods received | `einkauf/Einkauf.kt:118` | New test |
| Draft invoice from the Zeiten app | `verbund/KontorZeitenHandlers.kt` | Existing test `DraftFailsTest` |
| Save and delete drafts, take back a payment | `domain/InvoiceRepository.kt:50`, `:240`, `:266` | Read |
| Orders: save, stages, delivery note number, cancel and copy | `domain/OrderRepository.kt:155` to `:239` | Read |
| Offers: save, number, turn into invoice or order | `domain/OfferRepository.kt:117` to `:228` | Read |
| Recurring invoices | `domain/RecurringInvoices.kt:110` | Read: draft and next date together |
| Purchase orders, sources, suppliers, invoice lines | `einkauf/Einkauf.kt:31`, `:42`, `:77` | Read |
| Stock | `einkauf/Lager.kt:59` | Read: worked out again from the documents each time |
| Outgoing payments and their documents | `ausgang/OutgoingPayments.kt` | Read |
| Receive an e-invoice | `domain/ReceivedInvoices.kt` (`add`) | Read: at worst a file nobody names |
| Import of bank statements | `belege/bank/BankImport.kt` (`store`) | Read: a repeat adds only what is missing |
| Customer with addresses, anonymise, price change for many, firewood VAT | their files | Read |
| Hand-back of data from the Belege and Zeiten apps | `verbund/Handback.kt`, both `KontorHandback.kt` | Read: once per batch, the app empties itself only after Kontor's answer |
| New records from another app after a lost answer | `verbund/RequestKeys.kt`, `PendingRequests.kt` | Read: the same key gives the first answer. It helps while the answer is missing, not between two calls (1, 5, 6) |

After an invoice is issued, the archive copy is written separately. If it is missing, the next start adds it. The line in the export log is not
added later.

## Not looked at

- The screens that change a single row (characteristics, categories, internal notes) were only listed, not read one by one.
- Old one-time changes after an update (`Lieferzonen`, `PriceMatrixGroups`): read briefly, no test.
- The database migrations.

## Suggested order

1, 2 (solves 3), 4, 5 with 6, 7, 9, 8. Places 1, 2, 4, 7, 8 and 9 are small changes in one file (9: two files). Place 5 with 6 also changes the call
between the Belege app and Kontor and should be planned first.
