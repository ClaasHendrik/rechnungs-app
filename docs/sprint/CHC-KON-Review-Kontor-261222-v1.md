# Review of Kontor itself, phone size (C-6, 22.12.2026)

From the phone screenshots of the guide walks (`build/guide-shots`) and from the code; line numbers as of af6ca1e. Not checked: a real
device, TalkBack, tablet, dark mode, and screens without a phone screenshot (backup, settings pages, recurring,
templates) except by searching the code. Effort: S = under an hour, M = a few hours, L = more.
Paths are under `app/src/main/java/de/chc/rechnung/`. New German wording is a proposal for M.

Ranked by importance within each group.

## A. Clear, small, no taste involved (quick to choose)

| # | Where | What the user sees | Proposed fix | Effort | Taste |
|---|---|---|---|---|---|
| 1 | `ui/screens/ProductsScreen.kt:732` | „Artikel löschen“ deletes at once: no question, no „Rückgängig“ (rule 7). | Loud warning as for „Kunde löschen“. | S |  |
| 2 | `ui/screens/OffenePostenScreen.kt:107` | „… finden Sie unter Verkauf › Rechnungen.“ There is no „Verkauf“: the tab is „Rechnungen“. | „… finden Sie unten unter „Rechnungen“.“ | S |  |
| 3 | `ui/screens/CustomersScreen.kt:108`, `:731` | The tab says „Kunden“, the page „Kundendatenbank“ (rule 9, one word per thing). | „Kunden“ in both places. | S |  |
| 4 | `ui/screens/InvoicePreviewScreen.kt:159` | The title of a draft preview is cut off: „Vorschau (noch ohne“. | „Entwurf – Vorschau“; the box below already explains the missing number. | S |  |
| 5 | `ui/screens/HomeScreen.kt:165`, `InvoiceEditorScreen.kt:779`, `CategoriesScreen.kt:163`, `:265`, `PriceToolsUi.kt:181` | „2 Rechnung(en)“, „Kunde(n)“, „Artikel(n)“. The one on Start is seen daily. | Singular and plural written out, as in the extra apps. | S |  |
| 6 | `belege/bank/BankLinesUi.kt:206`, `belege/bank/BankImport.kt:229` | „Ignorieren“ removes a bank payment from the list; there is no way to bring it back. | „Zahlung ignoriert – Rückgängig“. | S |  |
| 7 | `ui/screens/UmstiegScreens.kt:103` (Zusatzbereiche) | The description runs right up to the „Öffnen“ button („… je Projekt erfassen und in“). | Space between text and button, or button below the text. | S |  |
| 8 | `ui/screens/OffersScreen.kt:65`, `InvoicesScreen.kt:100`, `OrdersScreen.kt:67`, `CustomersScreen.kt:125` | An empty list says only „Noch kein … angelegt.“; the way on is an unlabelled „+“ at the bottom (rule 12). | One button under the text, e.g. „Erstes Angebot schreiben“. | S |  |

## B. Need a decision or more work

| # | Where | What the user sees | Proposed fix | Effort | Taste |
|---|---|---|---|---|---|
| 9 | `ui/screens/InvoiceEditorScreen.kt:534`, `OfferEditorScreen.kt:261`, `OrderEditorScreen.kt:333` | The bin beside a line removes the line with its quantity and price at once. It sits next to the line total. | „Position entfernt – Rückgängig“, as now in the Scanner. | M |  |
| 10 | `ui/screens/OrderEditorScreen.kt:351`, `:354` | On a confirmed order, one tap on „Unterwegs“ or „Geliefert“ sets it for good; only the line above says it cannot be taken back. A mis-tap stays. | Short question before setting, or allow taking it back while nothing depends on it. Needs your decision. | S/M |  |

## C. Taste

| # | Where | What the user sees | Proposed fix | Effort | Taste |
|---|---|---|---|---|---|
| 11 | `ui/screens/InvoicesScreen.kt` (filter chips) | „Bez…“ is cut off; the other filters are off screen. | Wrap into two rows, as now in Einkauf. | S | yes |
| 12 | `ui/screens/HomeScreen.kt` (Start with Belege and Zeiten on) | Five buttons, then three red text links („Beleg erfassen“, „Belege & Ausgaben ansehen“, „Zeit erfassen“) in an uneven second row and a half. | One style for all start actions. | M | yes |

## Not findings

- Offer „Angenommen“/„Abgelehnt“ can be taken back („Entscheidung zurücknehmen“), payments are cancelled with a
  question, customers are deleted with the loud warning.
- „Home/Start“ and the heading „To Do“ are decided in the decisions log.

## M's decisions (22.12.2026)
- **Into 769 (C-7):** 1 to 10. No. 6, 9 and 10 as „Rückgängig“ after the tap, not as a question before it (generosity,
  no extra taps on a normal day). No. 1 as a loud warning, because deleting an article is for good.
- **Taste, waits for Claas:** 11 (filter chips in two rows) and 12 (one style for the start actions).
