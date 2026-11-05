# Handover — Aufträge & Lieferungen (orders & deliveries)

> For a session continuing this module's development. Read `CLAUDE.md` and `docs/decisions-log.md` first — this file assumes both.

## 1. Purpose

Orders and deliveries: the pilot module (D5) proving the module-architecture pattern for the rest of the Bruce suite. "Translates into sales" — reuses almost all of the core invoicing infrastructure directly.

## 2. Current state (as of 04.11.2026, branch `claude/eager-ride-0wcwep`)

**Built and tested (35/35 green, `./gradlew testDebugUnitTest`):**
- `Order` / `OrderLineItem` Room entities (`data/Entities.kt`), migration 10→11 (`data/Migrations.kt`), DAOs + `OrderWithLineItems` (`data/Daos.kt`). `AppDatabase` is at **version 11**.
- `OrderRepository` (`domain/OrderRepository.kt`): `save()`, and `markStages()` — three independent, one-way stage dates (`bestaetigtAt`/`unterwegsAt`/`geliefertAt`), any subset settable at once. The first time `bestaetigtAt` is set, a linked draft invoice is auto-created via the `DraftInvoiceFromOrder` interface (implemented by `InvoiceFromOrderCreator`) — this interface is the pattern to copy for any other cross-module need; never reach into another module's internals directly.
- UI: `ui/screens/OrdersScreen.kt` (list) + `ui/screens/OrderEditorScreen.kt` (customer, delivery address, line items, notes, stage switches). Wired into the nav rail as "Aufträge" (`ui/components/AppScaffold.kt`), routes in `ui/navigation/NavGraph.kt` (`Screen.Orders`, `Screen.OrderEditor`), `MainActivity.kt` (`OrdersTwoPane` for tablet, phone routes, `Bundle.getIdArg()` knows `"orderId"`).
- `RechnungApp.kt` exposes `orderRepository`.
- **Lieferschein PDF + Tourenliste (04./05.11., branch `claude/lieferschein-pdf`):** `print/DeliveryNotePdfRenderer.kt` draws both variants on fixed A4 (no Vordruck template involved). `CUSTOMER` follows the usual German Lieferschein layout (sample supplied by Claas 05.11.): business name where a logo would sit, sender line, recipient left, Liefer-Nr./Kunden-Nr./Auftrag vom/Datum block right, intro sentence, table Pos./Bezeichnung/Menge/Einheit (characteristics as a grey second line), signature block, business footer with contact/tax/bank. **No prices, no internal notes.** `INTERNAL` = "Fahrerliste · intern": big address, phone, notes box, tick box per position, driver remarks. Multi-page; the signature/remarks block always sits on the last page under at least one position. `print/DeliveryTourPdfRenderer.kt` = **Tourenliste** across several orders (one row per stop in driving order, tick box, hints, plus a "Beladung gesamt" summary); chosen via the new list icon in the Aufträge top bar (open orders = bestätigt/unterwegs, checkboxes + arrows for driving order, then print/share). Loaders: `DeliveryNoteRenderDataLoader`, `DeliveryTourRenderDataLoader`. Shared drawing helpers: `print/PdfDrawing.kt` (new code only; `InvoicePdfRenderer` untouched). `InvoicePrinting.print` got an optional `pageCount` (default 1). **Liefer-Nr. = `L-` + order id (4 digits), no schema change** (see decisions log). Tests: `DeliveryNoteLayoutTest`, `DeliveryTourLayoutTest`, `DeliveryLoadersTest`. **Never seen on a real device or printer** — layout checked on rendered PNGs only.

**Not built yet:**
- **Auftragsnummer** — still none; only the derived Liefer-Nr. (`L-0042`, from the order id) exists, so a Lieferschein can be referred to. A real, gap-free Auftrags-/Lieferscheinnummer would need a column + migration (see Open Questions).
- **Orders are missing from the readable backup JSON, the practice-data reset and the customer-delete guard** (found 05.11.). Angebote's branch already patched the same spots for offers (`BackupManager`, `PracticeData`, `Daos`, `CustomersScreen`, `SettingsScreen`; its customer-delete guard also names orders). Deliberately **not** done here to avoid a second round of merge conflicts: after Angebote has merged, add orders to the same places (the file-based backup of the whole DB is unaffected). Practice-data reset currently fails for TEST customers that have orders (RESTRICT foreign key).
- **Visual verification on a real device/printer** — still open. The order list, Tourenliste dialog and the editor's Lieferschein section have been driven and screenshotted on the emulated tablet (`guide/OrdersUiSmokeTest`, output `build/guide-shots/orders_*.png`), and the PDFs checked as rendered images, but nobody has used them on the actual device or printed them. Print/Share buttons themselves are not exercised by tests (no PrintManager/share sheet under Robolectric).

## 3. Conventions that matter here specifically

- **One test per class.** The database is a process singleton and Gradle's `forkEvery = 1` forks per *class*, not per method — multiple `@Test` methods in one class share a stale cached `AppDatabase` across Robolectric's per-method Application reset and fail with foreign-key errors. Already hit this once (see `OrderRepositoryTest.kt`'s current shape — one class per test, mirroring `InvoiceRules061Test.kt`). Don't reintroduce it.
- **Additive-only changes to shared files.** `AppDatabase.kt`'s entity/DAO lists and `RechnungApp.kt`'s repository wiring are shared across every module. If another module (Angebote, Zeiten & Projekte) is being built in a parallel session, **check the current migration version in `AppDatabase.kt` before adding a new one** — don't assume v11→v12 is free; whoever merges to the dev branch first claims the next number, the other rebases.
- Build environment: Android SDK + `~/.gradle/init.d/mirror.gradle` (Maven Central mirror, needed if you hit `429 Too Many Requests` on a cold Gradle run) aren't committed to the repo — a fresh session has to redo that setup itself. `scripts/cloud-setup.sh` referenced in old docs doesn't exist in this repo; nothing automates it yet.

## 4. Open questions — need Claas's input before finishing this module

| Question | Current assumption (flagged, not confirmed) |
|---|---|
| Order numbering | No separate Auftragsnummer. Lieferschein shows a derived Liefer-Nr. (`L-` + order id): stable, unique, not gap-free (not required for delivery notes). A real number series would need a new column and a migration (v12 is already taken by the Angebote branch, so v13+ / rebase) — only worth it if Claas or a customer wants it. |
| Order/invoice sync after the initial link | One-time only — editing the order after `bestaetigtAt` is set does **not** update the already-created invoice. Known gap, not yet decided whether more sync is wanted. |
| Lieferschein content | Both customer-facing and internal confirmed 04.11.; built. Sample layout supplied 05.11. (a generic Lieferschein *with* prices and Art.-Nr.; I kept **no prices** as confirmed 04.11. and omitted Art.-Nr. because products have no article number). |
| Lieferschein details I chose (not confirmed) | Customer variant shows **no order notes** (may be internal), no "Bestell-Nr." (customer's own reference — would need a new order field + migration; the sample has it blank), wording "Die Ware wurde vollständig und ohne erkennbare Mängel erhalten.", intro sentence taken from the sample, "Datum" = `geliefertAt` or today. Tourenliste is for today's date, open orders only, no stored tour/planned date (that belongs to Termine & Einsatzplanung). |

## 5. Files worth reading before starting

`data/Entities.kt` (Order/OrderLineItem), `domain/OrderRepository.kt`, `ui/screens/OrderEditorScreen.kt`, `domain/InvoiceRepository.kt` (the pattern Order's repository mirrors), `print/InvoicePdfRenderer.kt` (the pattern a Lieferschein renderer should follow). `docs/decisions-log.md` has the full decision history; nothing here should contradict it — if it does, the log wins.
