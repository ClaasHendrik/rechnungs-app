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
- **Lieferschein PDF, first version (04.11., branch `claude/lieferschein-pdf`, 41/41 green):** `print/DeliveryNotePdfRenderer.kt` draws both variants on fixed A4 (no Vordruck template involved) — `CUSTOMER` (letterhead, customer + optional delivery address, positions/quantities, no prices, **no internal notes**, signature block) and `INTERNAL` ("Fahrerliste · intern": big address, phone, notes box, tick box per position, driver remarks, delivered-at line). Multi-page; the signature/remarks block always sits on the last page under at least one position. `print/DeliveryNoteRenderDataLoader.kt` assembles the data from an order. `OrderEditorScreen` has a "Lieferschein" section (Drucken / Teilen per variant; saves the order first). `InvoicePrinting.print`/`InvoicePrintDocumentAdapter` got an optional `pageCount` (default 1, no change for invoices). Test: `DeliveryNoteLayoutTest` (draws onto a recording canvas; writes PNGs to `build/guide-shots/pdf`). **Never seen on a real device or printer** — layout was checked on rendered PNGs only.

**Not built yet:**
- **Tour list across several orders** — the "internal" variant is one sheet per order. A day/tour overview (one row per stop, several orders) is not built; see Open Questions.
- **Navigation from the order editor to its linked invoice** — `OrderEditorScreen` shows a text note once `invoiceId` is set, but there's no tap-through to actually open it. Small addition once there's an established pattern for crossing from the Aufträge tab into the Rechnungen tab's detail stack.
- **Order numbering** — currently none. An order is identified by customer + date only (see Open Questions).
- **Visual verification** — everything above is build- and Robolectric-unit-test-verified only. Nobody has looked at these screens rendered on an actual device or emulator yet.

## 3. Conventions that matter here specifically

- **One test per class.** The database is a process singleton and Gradle's `forkEvery = 1` forks per *class*, not per method — multiple `@Test` methods in one class share a stale cached `AppDatabase` across Robolectric's per-method Application reset and fail with foreign-key errors. Already hit this once (see `OrderRepositoryTest.kt`'s current shape — one class per test, mirroring `InvoiceRules061Test.kt`). Don't reintroduce it.
- **Additive-only changes to shared files.** `AppDatabase.kt`'s entity/DAO lists and `RechnungApp.kt`'s repository wiring are shared across every module. If another module (Angebote, Zeiten & Projekte) is being built in a parallel session, **check the current migration version in `AppDatabase.kt` before adding a new one** — don't assume v11→v12 is free; whoever merges to the dev branch first claims the next number, the other rebases.
- Build environment: Android SDK + `~/.gradle/init.d/mirror.gradle` (Maven Central mirror, needed if you hit `429 Too Many Requests` on a cold Gradle run) aren't committed to the repo — a fresh session has to redo that setup itself. `scripts/cloud-setup.sh` referenced in old docs doesn't exist in this repo; nothing automates it yet.

## 4. Open questions — need Claas's input before finishing this module

| Question | Current assumption (flagged, not confirmed) |
|---|---|
| Order numbering | None — identified by customer + date like a draft invoice. "Reduce complexity" was the stated reasoning (03.11.), but never explicitly confirmed as final. |
| Order/invoice sync after the initial link | One-time only — editing the order after `bestaetigtAt` is set does **not** update the already-created invoice. Known gap, not yet decided whether more sync is wanted. |
| Lieferschein content | Both customer-facing (positions/quantities, no prices, signable) and internal (driver/tour list) — confirmed 04.11.; first version built (see section 2). No visual reference/example exists — if Claas has used paper Lieferscheine before, an example would help ground the layout, same way the paper invoice form grounded `InvoicePdfRenderer`. |
| Lieferschein details I chose (not confirmed) | Customer variant has **no Lieferschein number** (consistent with "no order numbering"; a legal/B2B customer may expect one), shows **no order notes** (they may be internal), wording "Die Ware wurde vollständig und ohne erkennbare Mängel erhalten.", "Lieferdatum" = `geliefertAt` or today. Internal variant = one sheet per order; whether a multi-order tour overview is wanted is open. |

## 5. Files worth reading before starting

`data/Entities.kt` (Order/OrderLineItem), `domain/OrderRepository.kt`, `ui/screens/OrderEditorScreen.kt`, `domain/InvoiceRepository.kt` (the pattern Order's repository mirrors), `print/InvoicePdfRenderer.kt` (the pattern a Lieferschein renderer should follow). `docs/decisions-log.md` has the full decision history; nothing here should contradict it — if it does, the log wins.
