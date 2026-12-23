# Bruce suite map (C-8, 23.12.2026)

**Executive summary (all four parts):** most daily jobs inside Kontor work from start to end in the code. The breaks are
mainly where a job changes app or document: an offer can't become an order, outgoing payments can't be matched to
receipts or supplier invoices, and values confirmed in the Scanner are not reused. Between the apps the main open points
are repeated actions (first the double-booked payment, which M is fixing) and older or unreachable Kontor.

**Method and limits:** read from code and existing test names on the M branch merged on 23.12. No Gradle run, no device.
Test bodies were read only for a few tests; otherwise a test is listed by its name, so „tested“ means „a test with this
name exists“, not that I checked every assertion. **works** = handled and a test exists, **gap** = a problem seen in the
code, **untested** = handled in the code (or looks so) without a test I found.

## Parts 1 and 2: daily jobs

One table for both parts. ⇄ = the job crosses apps. **HR** = the HR check applies (records who, or creates time,
absence or expense); unmarked rows have nothing for HR. „Test“ names existing tests; I did not run them, and nothing was
checked on phone or tablet layouts. **works** here means: the path exists in the code and a test with a matching name
exists. K = Kontor.

| # | Job | Apps and screens | Break or detour | Test | Mark |
|---|---|---|---|---|---|
| 1 | Set up the business | K: first start, Basisdaten | – | `ErsterStartTest` | works |
| 2 | Add or import customers ⇄ | K: Kunden, Tabellenimport; Scanner → K | – | `CustomerAddressesTest`, `TabellenImportTest`, `KontorVerbundTest.customerListBecomesAnIncomingCsv` | works |
| 3 | Keep articles and prices | K: Artikel, price tables, bulk change | – | `PriceTablesTest`, `BulkPriceChangeTest` | works |
| 4 | Write and send an offer | K: offer editor, PDF | – | `OfferUiTest.writeFinalizeAndConvertAnOffer` | works |
| 5 | Accepted offer becomes an order | K: offer editor → order editor | The offer only converts into an invoice (`OfferEditorScreen.kt:311`); an order is typed again | none | gap |
| 6 | Plan the appointment ⇄ **HR** | K: order editor, customer page → Termine | Termine must be installed; who is planned is free text | `TermineLinksTest.planOpensTermineInKontorsTaskWithCustomerAndOrder` | works |
| 7 | Deliver and mark delivered ⇄ **HR** | K: delivery note; Termine: „erledigt“ | – | `DeliveryNoteTest`, `KontorTermineHandlersTest.doneMarksOrderDeliveredAndTakesTheDateOnlyWhenAsked` | works |
| 8 | Invoice from the order | K: order editor → draft invoice | – | `OrderUiTest.createConfirmAndOpenTheLinkedInvoice`, `OrderRepositoryTest.confirmingTwiceNeverCreatesASecondInvoice` | works |
| 9 | Write, finalise, send an invoice (PDF, E-Rechnung) | K: invoice editor | – | `InvoiceRules061Test`, `ZugferdTest`, `PdfLayoutTest` | works |
| 10 | Record hours ⇄ **HR** | Zeiten | Person is free text, no staff list | `ZeitenTest`, `ZeitenAppTest.dataInKontorReadsAndDraftInvoice` | works |
| 11 | Hours become an invoice ⇄ **HR** | Zeiten → K draft | In the main app, Kontor's own time and project screens are off (`app/build.gradle.kts:37`) | `KontorDraftInvoiceTest`, `ZeitenDraftLinksHoursTest` | works (see part 3 on repeats) |
| 12 | Take a payment, cash | K: invoice, payment dialog | – | `Round071Test.finalizeRecordsCashPayment`, `PaymentDialogPhoneTest` (opens only) | works |
| 13 | Match customer payments from a bank statement ⇄ | K or Belege: bank lines | Repeat can book twice (gap 1, M) | `BankImportTest.importSuggestBook`, `KontorBankProviderTest` | gap |
| 14 | Remind overdue invoices | K: Offene Posten, reminder card | – | `RemindersTest.threeStages` (rules; no screen walk found) | works |
| 15 | Recurring invoices | K: recurring screens | – | `RecurringInvoicesTest`, `BiweeklyRecurringTest` | works |
| 16 | Cancel or correct an invoice | K: Storno | – | `InvoiceRules061Test.stornoInvoiceGetsOwnNumberAndCancelsTheOriginal`, `ZeitenStornoTest` | works |
| 17 | Capture a receipt ⇄ **HR** (later: paid by staff) | Scanner → K or Belege | Values confirmed in the Scanner are not reused; only the PDF is read again (`ScannerHandoverActivity.kt:16-18`, `lastHandover` has no reader) | `HandoverTest`, `BelegeSplitTest` | gap |
| 18 | Receive a supplier e-invoice ⇄ | K: received invoices; Einkauf | – | `EInvoiceReaderTest.storeAndDuplicate`, `EinkaufInvoicesTest` | works |
| 19 | Pay a supplier invoice or receipt and tick it off | K: bank lines, received invoices | Outgoing bank lines get no suggestion and can only be matched to customer invoices or ignored (`BankImport.kt:208`); „Habe ich bezahlt“ is a manual note (`ReceivedInvoiceScreens.kt:213`) | none | gap |
| 20 | Order goods ⇄ | Einkauf: orders, PDF | – | `EinkaufOrdersTest.newOrderFromSupplierPrefilledFromSource` | works |
| 21 | Goods arrive: receipt, stock, supplier invoice ⇄ | Einkauf | – | `EinkaufOrdersTest.goodsReceivedPartlyThenFully`, `LagerTest`, `OrderMatchingTest` | works |
| 22 | Count stock, reorder ⇄ | Einkauf: Lager | – | `LagerProviderTest.stockMovementsReorderAndCorrection` | works |
| 23 | Hand over to the tax advisor ⇄ | K: export, handover check | – | `DatevExportTest`, `BelegeExportTest`, `HandoverCheckTest` | works |
| 24 | Back up, restore, new phone ⇄ | K: backup | New phone with extra apps not covered (part 3, 3.6) | `SafeRestoreTest`, `CrossApp*Test` | untested (new phone) |
| 25 | Look up what happened with a customer | K: customer page | – | `TermineLinksTest.planButtonOnlyWithTermineInstalled` (page only) | untested |

## Part 3: connections between Kontor and the extra apps

Since 19.12. all app data lives in Kontor's database. Extra apps call Kontor's provider
(`app/.../verbund/KontorVerbundProvider.kt`). The exceptions are data not yet handed back (Zeiten, Belege) and the older
„moved“ state, where Kontor holds a mirror of the app's data.

### 3.1 Zeiten

| Case | What happens | Proof | Mark |
|---|---|---|---|
| Kontor missing | Read-only with „Kontor installieren“; writes refused („Kontor ist nicht erreichbar. Bitte installieren oder aktualisieren Sie Kontor.“) | `ZeitenAppTest.withoutKontor`, `KontorDraftInvoiceTest.noKontorIsACalmSentence` | works |
| Kontor not answering | Drafting an invoice: calm sentence. Reading: a failed call gives empty lists (`zeiten/.../data/KontorData.kt`, `json()`), which looks like „no data“ | `AllOrNothingTest.crewEntryIsOneStepAndARefusalIsCalm`, `KontorDraftInvoiceTest.aCrashInTheCallIsTreatedLikeNoKontor` | gap (reading) |
| Kontor older or newer | The app only checks `contract >= 1` (`KontorStatus.kt:26`). A method Kontor does not know answers nothing: empty lists, no „bitte aktualisieren“ | `KontorZeitenContractTest.brokenJsonGivesEmptyLists` (tolerance only) | gap |
| App uninstalled | Data in Kontor stays. Lost: data still in the app's own database that was not handed back. In the „moved“ state Kontor shows empty lists, not its copy (`Zeiten.kt`, `ZeitenSource.Live`) | none | gap (legacy state) |
| Sent twice | Hand-back: once per batch id. Invoice draft: the handler does not check whether the hours are already billed (`KontorZeitenHandlers.kt`, `draft`); a re-read after the first answer prevents it, two calls close together would not | `HandbackTest.sameBatchImportsOnce`, `KontorZeitenHandlersTest.handbackImportsOnceWithNewIdsAndDropsUnknownLinks` | hand-back works, draft gap |
| Backup restored | The backup refreshes the mirror first. Restore after a move is tested on one device | `CrossAppZeitenTest.moveThenBackupWithAndWithoutTheZeitenAppThenRestore` | works; see 3.6 |

### 3.2 Belege

| Case | What happens | Proof | Mark |
|---|---|---|---|
| Kontor missing | Read-only with install hint; bank booking refused | `BelegeAppStartTest.withoutKontorReadOnlyWithInstallHint`, `realCheckWithoutKontorSaysMissing`, `BelegeKontorBankTest.withoutKontorNothingIsBooked` | works |
| Kontor not answering | „Kontor antwortet nicht. Bitte Kontor öffnen und es noch einmal versuchen.“ (`KontorLink.kt:50`); writes show Kontor's refusal | `BelegeKontorBankTest.asksKontorAndShowsItsRefusal` | works |
| Kontor older or newer | As Zeiten: only `contract >= 1` | none | untested |
| App uninstalled | As Zeiten; in the „moved“ state the mirror stays and is used for export and backup | `BelegeTransferTest.anotherBelegeAppNeverOverwritesKontorsCopy` | works (not handed-back data: as Zeiten) |
| Sent twice | Hand-back once per batch. **Bank payment:** Kontor books again while the invoice is still open (`BelegeBankBooking.kt`, `InvoiceRepository.addPayment` has no check). A full payment is refused the second time, a partial one is booked twice; if the answer is lost, the bank line also stays open (`BankImport.kt:224`) | `KontorBelegeHandlersTest.handbackImportsOnceWithNewIds`; bank: none | gap (money) |
| Backup restored | Tested with and without the Belege app | `CrossAppBelegeTest.moveThenBackupWithAndWithoutTheBelegeAppThenRestore` | works; see 3.6 |

### 3.3 Einkauf & Lager

| Case | What happens | Proof | Mark |
|---|---|---|---|
| Kontor missing | Nothing read or written; „Bitte installieren Sie Kontor“ | `CrossAppEinkaufTest.kontorMissing`, `kontorWithAnotherKeyAnswersNothing` | works |
| Kontor not answering | „Kontor hat gerade nicht geantwortet“ | `EinkaufAppTest.kontorNotAnsweringIsSaidCalmly`, `EinkaufOrdersTest.orderPdfWhenKontorDoesNotAnswer` | works |
| Kontor older or newer | No version check; an unknown method reads as „no answer“ | `KontorEinkaufContractTest.partialAndBrokenInput` (tolerance only) | untested |
| App uninstalled | Nothing lost: all data is in Kontor | by design | untested |
| Sent twice | Goods receipt, status, assignment and splits set values, so a repeat is harmless (receipt takes totals, `Einkauf.kt:78`). A file twice is refused („Diese Rechnung ist schon gespeichert.“). **New** supplier, article, source or order (id 0) would be created twice; the save button is disabled while saving | `EinkaufProviderTest.fullRoundTrip` (no repeat case found) | gap (small) |
| Backup restored | Part of Kontor's backup | `CrossAppEinkaufTest.supplierArticleOrderStockReorderPdfAndBackup` | works |

### 3.4 Termine

| Case | What happens | Proof | Mark |
|---|---|---|---|
| Kontor missing | Calm notice, no „Kontor“ button | `TermineAppTest.withoutKontorACalmNotice`, `noKontorButtonWhileKontorIsMissing` | works |
| Kontor not answering | Reads and saves return nothing; screen message not checked by me | none found | untested |
| Kontor older or newer | No version check | `KontorTermineContractTest.roundTrips` (same version only) | untested |
| App uninstalled | Nothing lost: appointments are in Kontor; the plan button disappears | `TermineLinksTest.planButtonOnlyWithTermineInstalled` | works |
| Sent twice | A **new** appointment (id 0) is created twice. Links to deleted records are dropped on purpose | none | gap (small) |
| Backup restored | Part of Kontor's backup; I found no test with appointments in it. Phone reminders and calendar entries after a restore: not checked | none | untested |

### 3.5 Scanner

| Case | What happens | Proof | Mark |
|---|---|---|---|
| Kontor missing | „Übernehmen“ offers „Teilen“ (PDF or CSV); record matching says „Kontor ist auf diesem Gerät nicht installiert.“ | `HandoverTest.noTrustedKontorInTests`, `listCsvHasGermanHeaderAndGuardsFormulas` | works |
| Kontor not answering | Handover is an activity start, not a call; matching: not checked | none | untested |
| Kontor older or newer | No receiver in Kontor: falls back to „Teilen“. Unknown payload: refused with a German toast | `VerbundTest.newerOrForeignPayloadIsRefusedCalmly` | works |
| App uninstalled | Handed-over data is Kontor's own. What stays only in the Scanner: not checked | none | untested |
| Sent twice | Goes through Kontor's import preview; e-invoices have a duplicate check. „Ergänzen“ a second time adds a second further address and a second log line (`KontorKontakteHandlers.kt`, `supplement`). Duplicates for scanned receipts and old invoices: not checked | `KontorKontakteHandlersTest.matchShowsReasonsAndDifferencesAndSupplementWritesOnlyWhatWasTicked` (no repeat) | gap (small) |
| Backup restored | Scanner data is not part of Kontor's backup (`allowBackup="false"`, no hand-over to Kontor's backup) | none | untested |

### 3.6 Across apps

- **Restore and the „moved“ state:** the move flag is kept in the app's preferences, not in the backup's data. On the same
  device a restored older mirror is overwritten by the next refresh from the extra app. So a restore does not roll back
  the extra app's data. On a new phone I did not work out what an app and Kontor show. Untested.
- **Is the move still reachable for new users?** Not checked. If not, the legacy points above matter only for test devices.
- **Versions:** every answer carries `contract` and `appVersion`, but I found no place that compares them beyond
  `contract >= 1`, although `Verbund.kt:16` says a newer caller asks to update.

## Gaps so far (part 3), ranked

| # | Gap | Effort |
|---|---|---|
| 1 | A bank payment sent twice can be booked twice (partial payment or lost answer) | S–M (a request id remembered by Kontor, as in `Handback.once`) |
| 2 | Older Kontor with a newer app: no „bitte aktualisieren“; Zeiten shows empty lists | M |
| 3 | Zeiten shows „no data“ instead of „Kontor antwortet nicht“ when a read fails | S–M |
| 4 | New records sent twice are created twice (Termine, Einkauf; invoice draft from hours without a billed check) | M |
| 5 | Restore with an extra app holding its own or mirrored data: behaviour unclear and untested (new phone, not handed-back data) | M (first a test) |

## M's review of part 3 (23.12.2026, from the code, nothing run)
- **Gap 1 confirmed.** `BelegeBankBooking.book` recognises no repeat. The same weakness is in Kontor itself:
  `BankImport.book` books the payment and marks the bank line in two separate steps, so an app stopped in between leaves
  the line open and it can be booked again. Fix both together: a fixed key per bank line, remembered by Kontor
  (pattern `Handback.once`), payment and line status in one transaction where both live in Kontor. First item of state 2, M.
- **Gap 5 is smaller.** `KontorHandover.take()` in Belege has no caller any more, and the Zeiten app no longer calls
  `zeiten.handover.confirm`. New users can't reach the „moved“ state; only devices that used early test builds can. It
  still needs one test: such a device must be able to hand its data back without loss.
- **Gaps 2 and 3 belong together:** one shared answer type (data / no answer / Kontor too old) instead of empty lists.
- **Gap 4** uses the same request key as gap 1.

## Part 4: all gaps, ranked

Ranked by what it costs the user: money first, then lost or doubled data, then retyping. Effort: S up to a day of work
for a session, M a few, L more. These are estimates from reading, not measured.

| Rank | Gap | From | Effort |
|---|---|---|---|
| 1 | A payment can be booked twice (M is fixing it) | part 3, job 13 | S–M |
| 2 | Older or unreachable Kontor shows empty lists or nothing instead of saying so | part 3 | M |
| 3 | New records sent twice are created twice | part 3 | M |
| 4 | Outgoing payments can't be matched to receipts or supplier invoices | job 19 | M–L |
| 5 | An accepted offer can't become an order | job 5 | S–M |
| 6 | New phone or restore with extra apps: unclear; early test devices must still hand data back | job 24, part 3 | M (test first) |
| 7 | Scanner values are thrown away and read again | job 17 | M |
| 8 | No staff list: who did what is free text in Termine and Zeiten (**HR**) | jobs 6, 10 | M |
| 9 | Time and project screens are off in the main app: decide before release | job 11 | S (decision) |
| 10 | No screen walk for reminders, customer page, payment booking | jobs 12, 14, 25 | S |

**Not checked:** test bodies (mostly names only), phone and tablet layouts, light and dark, large font, real devices,
and whether each screen is reachable without a dead end.
