# Handover — Aufträge & Lieferungen (orders & deliveries)

> For a session continuing this module's development. Read `CLAUDE.md`,
> `docs/decisions-log.md` (in full) and `docs/dev-environment-setup.md` first —
> this file assumes all three and only adds what's specific to this module.
> Treat `docs/decisions-log.md` as the source of truth if anything here
> conflicts with it; this file is a snapshot, the log is the running history.

## 1. Purpose

Orders and deliveries: the pilot module (D5) proving the module-architecture
pattern for the rest of the Bruce suite. "Translates into sales" — reuses
almost all of the core invoicing infrastructure directly.

## 2. Current state (as of 23.11.2026, branch `claude/eager-ride-0wcwep`, Room schema v15)

**Built and tested (full suite green via `./gradlew testGeneralDebugUnitTest`):**
- `Order` / `OrderLineItem` Room entities (`data/Entities.kt`), migration
  10→11 (`data/Migrations.kt`), DAOs + `OrderWithLineItems` (`data/Daos.kt`).
- `OrderRepository` (`domain/OrderRepository.kt`): `save()`, and
  `markStages()` — three independent, one-way stage dates
  (`bestaetigtAt`/`unterwegsAt`/`geliefertAt`), any subset settable at once.
  The first time `bestaetigtAt` is set, a linked draft invoice is
  auto-created via the `DraftInvoiceFromOrder` interface (implemented by
  `InvoiceFromOrderCreator`) — this interface is the pattern to copy for any
  other cross-module need; never reach into another module's internals
  directly.
- UI: `ui/screens/OrdersScreen.kt` (list) + `ui/screens/OrderEditorScreen.kt`
  (customer, delivery address, line items, notes, stage switches). Wired
  into the nav rail/phone bottom bar as "Aufträge", routes in
  `ui/navigation/NavGraph.kt` (`Screen.Orders`, `Screen.OrderEditor`),
  `MainActivity.kt` (`OrdersTwoPane` for tablet, phone routes).
- **Tap-through from the order editor to its linked invoice** (built
  23.11.): once `invoiceId` is set, a "Rechnung öffnen" button opens the
  invoice preview, crossing from the Aufträge tab into the Rechnungen tab's
  detail stack via the shared `NavController` — same cross-tab pattern
  `CustomerHistoryScreen` already used for its own invoice links.
- **Visual/UI test**: `app/src/test/java/de/chc/rechnung/guide/OrderUiTest.kt`
  — drives the real app (tablet layout) through create → add line item →
  save (Ctrl+S) → confirm (Bestätigt switch, auto-creates the draft invoice)
  → tap "Rechnung öffnen" → lands on the invoice preview. Uses the project's
  Robolectric/Roborazzi screenshot harness (see
  `docs/dev-environment-setup.md` for why — no real emulator in this
  environment, and this is the established substitute, confirmed with
  Claas).
- `RechnungApp.kt` exposes `orderRepository`.

**Not built yet:**
- **Lieferschein (delivery note) PDF** — both variants wanted
  (customer-facing, signable, no prices; internal driver/tour list). Needs
  its own renderer, similar in spirit to `print/InvoicePdfRenderer`'s
  multi-mode design. Still blocked on a visual reference — see Open
  Questions.
- **Order/invoice change note** — decided in principle (23.11., see below),
  not built: a snapshot of the order's state at invoice-creation time, a
  diff function, a migration adding the snapshot field, and a UI surface for
  the resulting note on `OrderEditorScreen`.
- **Order numbering** — decided not to build (see below): stays
  customer+date, no separate number.
- **Real-device visual pass** — everything is Robolectric/Roborazzi-screenshot-verified only; nobody has looked at these screens on an actual
  device or emulator yet (not specific to this module — true of the whole
  app in this environment, see `docs/dev-environment-setup.md`).

## 3. Conventions that matter here specifically

- **One test per class.** The database is a process singleton and Gradle's
  `forkEvery = 1` forks per *class*, not per method — multiple `@Test`
  methods in one class share a stale cached `AppDatabase` across
  Robolectric's per-method Application reset and fail with foreign-key
  errors. Already hit this once (see `OrderRepositoryTest.kt`'s current
  shape — one class per test, mirroring `InvoiceRules061Test.kt`). Don't
  reintroduce it.
- **Additive-only changes to shared files.** `AppDatabase.kt`'s entity/DAO
  lists and `RechnungApp.kt`'s repository wiring are shared across every
  module. **Check the current migration version in `AppDatabase.kt` before
  adding a new one** (it's v15 as of this writing, claimed most recently by
  the F1–F5/H1 work — see `docs/decisions-log.md`, 20.11./21.11.) — don't
  assume the next number is free; whoever merges to the dev branch first
  claims it, the other rebases.
- Build environment, Maven Central mirror, no-emulator workaround, current
  Gradle task names: all moved to `docs/dev-environment-setup.md` (not
  Aufträge-specific, applies to any module work in this environment).

## 4. Open questions — status as of 23.11.2026

| Question | Status |
|---|---|
| Order numbering | **Decided, final (23.11.)**: stays as-is — identified by customer + date, no separate Auftragsnummer. |
| Invoice/order sync after the initial link | **Decided (23.11.)**: invoice amount stays frozen at whatever it was when auto-created; a plain-language **internal-only** change note is generated by diffing the order's current state against a snapshot taken at invoice-creation time (covers line items, delivery address, notes — generic over `Order`/`OrderLineItem`, no per-attribute special-casing needed since wood type/quality/delivery type are already generic `AttributeValue`s). Visible on the Auftrag screen only, never on the customer-facing invoice PDF. **Not built yet** — full reasoning and the effort trade-off that led here in `docs/decisions-log.md`, 23.11.2026. |
| Lieferschein content | **Still open.** Both customer-facing (positions/quantities, no prices, signable) and internal (driver/tour list) confirmed wanted (04.11.), not yet built. No visual reference/example exists — if Claas has used paper Lieferscheine before, an example would help ground the layout, same way the paper invoice form grounded `InvoicePdfRenderer`. |

## 5. Files worth reading before starting

`data/Entities.kt` (Order/OrderLineItem), `domain/OrderRepository.kt`,
`ui/screens/OrderEditorScreen.kt`, `domain/InvoiceRepository.kt` (the
pattern Order's repository mirrors), `print/InvoicePdfRenderer.kt` (the
pattern a Lieferschein renderer should follow),
`app/src/test/java/de/chc/rechnung/guide/OrderUiTest.kt` (the UI-flow test,
and a model for any new screenshot test in this module).
`docs/decisions-log.md` has the full decision history; nothing here should
contradict it — if it does, the log wins.
