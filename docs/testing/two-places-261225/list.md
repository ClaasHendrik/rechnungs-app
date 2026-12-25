# The same record changed in two places: what happens today (771)

**Bottom line**
- **Between two devices there is no exchange at all.** No app may use the internet. Restoring a backup replaces everything on the second device; contacts can be sent as a file by hand and arrive as new customers.
- **On one phone there is one copy:** the extra apps read and write in Kontor's database. Two versions only exist while a form is open in one app and the record is saved in the other.
- **Then the last save wins, with the whole record.** Fields the user never touched go back to their old value too. Nobody is told, except where the table says so.

„Tested“ = run with the real code (`TwoPlacesTest.kt`), the rest is read. Lines as in the shared branch.

| Record, changed in | What wins today | Lost without a word? | Where | What it would need |
|---|---|---|---|---|
| **Customer, address:** Kontor, Einkauf (as supplier), Scanner | Last save, whole form. Scanner: only the ticked fields | **Yes** (tested: Einkauf's new street and phone went back, Kontor's new note was gone). Old addresses are logged by Kontor and Scanner, **not by Einkauf**, and no page shows the log | `CustomersScreen.kt:226, 484` · `KontorEinkaufHandlers.kt:202` · `KontorKontakteHandlers.kt:85, 94` | Send the opened state along and write only changed fields. The change counter `rev` exists already |
| **Appointment:** only Termine | Last save, whole form; „erledigt“ and cancelled dates are kept. Deleted meanwhile: refused with a sentence | Only with two forms in the same app (tested by two saves) | `KontorTermineHandlers.kt:143` | Same comparison, low priority. There is no counter yet |
| **Order:** Kontor; Termine sets „geliefert“ | Termine. The order is then fixed, and Kontor keeps the stored one | **Yes, the worst case** (tested: new text and quantity gone, the save counts as successful and the page closes) | `KontorTermineHandlers.kt:193` · `OrderRepository.kt:162` · `OrderEditorScreen.kt:217` | Kontor must say that the order was fixed meanwhile and keep the input on the screen. Small, does not depend on the rest |
| **Hours:** Kontor and Zeiten | Last save, whole form. Hours on an issued invoice are refused. A duration changed meanwhile is noticed, the user is asked to check it | **Yes** (tested: a new hourly rate went back). **A deleted entry comes back** (tested) | `ZeitenDaoCalls.kt:45, 55` · `Zeiten.kt:281` | Comparison in Kontor. A part of it (duration and billing) is on my branch, not in 771; rate and text are missing there too |
| **Receipt:** Kontor and Belege | Last save, whole form. After the export to the tax advisor: only with a reason | **Yes, also the amount** (tested: 99,00 € went back to 10,00 €). **A deleted receipt comes back** (tested) | `BelegeDaoCalls.kt:58, 70` | `rev` is sent already, Kontor only has to compare it. Deleted: refuse, as Termine does |
| **Purchase order:** only Einkauf | Last save; number, status and arrived goods are kept | Only with two forms in the same app | `Einkauf.kt:77` | As appointment |

**Older installations** whose receipts or hours still lie in the extra app: Kontor's copy is read-only, so there is nothing to decide (`BelegeMirror.kt:32`). When they are handed back, the receipt changed last wins, and for hours Kontor's version (`KontorBelegeHandlers.kt:147`, `KontorZeitenHandlers.kt:148`). Nobody is told.

**For the plan**
- One phone and two devices are two jobs. The first is a comparison when saving, the second needs an exchange that does not exist yet, so „the main device asks“ has nothing to build on today.
- For two devices the record numbers are missing: both count 1, 2, 3 …, so the same number means different customers. `rev`, time and device are stored for customers and receipts only.
