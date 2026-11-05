# Business process map — archetypes → processes → modules

> Input to the "one main app vs. several" question (see `docs/decisions-log.md`, 04.11.–05.11.2026 entries). Classifies at the *process* level, not the *business* level — a real business is a mix of archetype-shaped processes, not a single archetype (see §4, the bakery case).

## 1. Archetypes

| # | Name | Status | Exemplar |
|---|---|---|---|
| 1 | **Lieferhandel** | Descriptive label, not an official German trade category — "Großhandel" was considered and rejected (means B2B wholesale specifically; this group is mostly B2C). Open to a better name. | Brennholzhandel |
| 2 | **Handwerk** | Standard, regulated German trade category | Electrician, carpenter, plumber |
| 3 | **Einzelhandel** | Standard German retail category | Hofladen, Kiosk |

## 2. Processes per archetype

**Lieferhandel** (confirm → deliver → invoice is the core loop): maintain price list, manage customers, take orders, plan delivery tours, deliver, invoice, record payments, track stock (often raw → finished, e.g. wood drying/splitting), purchase raw material, tax/accounting export, backup.

**Handwerk** (quote → work → invoice is the core loop): receive inquiries, create quotes, follow up on quotes, schedule jobs/technicians, procure materials per job, perform work and track hours, document the job (notes/photos), invoice from hours + materials, record payments, warranty/follow-up work, tax/accounting export, backup.

**Einzelhandel** (stock → checkout → reconcile is the core loop): purchase/receive goods, price goods, **checkout at a till**, handle cash/card payment, daily till close/reconciliation, stock/inventory, reorder from suppliers, waste/shrinkage (perishables), occasional B2B invoice for a larger customer, tax/accounting export, backup.

## 3. Cross-archetype classification

**Universal** (all three need it, similarly): backup, some form of contact/master data, product/price catalog (though Einzelhandel's is typically much larger — more SKUs), tax/accounting export.

**Segment-specific** (only some need it, or need it differently):
| Process | Lieferhandel | Handwerk | Einzelhandel |
|---|---|---|---|
| Angebot (quote) | rare/light | core | essentially never |
| Zeiterfassung per job | — | core | — |
| Liefertour/delivery status | core | occasional (delivering materials) | rare |
| Lagerbestand/stock | moderate (raw→finished) | light (per-job materials) | core, SKU-level, with waste/shrinkage |
| Gapless numbered invoice | core | core | rare (only the occasional B2B case) |

**Conflicting** — this is the important bucket, and it's small:
- **The primary-loop UX.** An invoice-first workflow ("pick a customer, build a document") is actively the wrong shape for a till — a checkout needs zero customer interaction and a sub-5-second transaction. This isn't a difference in degree, it's close to mutually exclusive as a *primary screen*. This is the concrete mechanism behind the earlier "Einzelhandel might need a different main app" intuition — and it sharpens it: see §5.
- **TSE/Kassensicherung scope.** If the checkout process is ever built as a real till, it imports a German regulatory certification requirement that touches none of the other two archetypes at all. A scope risk, not a process conflict per se, but it behaves like one at the product-strategy level — it has to stay cleanly isolated from the rest if it's ever built.

## 4. Handling "in-between" businesses (the bakery case)

A bakery is formally Handwerk (Bäckerhandwerk is a Meisterbrief trade) but its daily sales process is pure Einzelhandel (walk-in, counter, cash, no invoice). It also runs a genuinely Handwerk-shaped process alongside that (a custom cake order, catering, standing B2B supply to a café — quote → produce → invoice/deliver). **Don't assign the business one archetype label — describe it as a mix of archetype-shaped processes** (here: mostly Einzelhandel-shaped daily retail + a Handwerk-shaped custom-order sideline). This is what the modular-suite approach is already for.

## 5. What this means for the module list / "one app vs. several" question

Mapping processes onto the existing/planned module list:

| Process | Module |
|---|---|
| Price list, customers, invoices, payments | Rechnungen (core) |
| Orders, delivery tours, delivery status | Aufträge & Lieferungen (built) |
| Quotes | Angebote (starting) |
| Scheduling jobs/technicians | Termine & Einsatzplanung (planned) |
| Time per job | Zeiten & Projekte (starting) |
| Stock, purchasing | Lager & Einkauf (planned) |
| Receipts/expenses | Belege & Ausgaben (planned, expense-tracking scope — see 04.11. decisions log entry) |
| Tax export, backup | already built (core) |
| **Checkout / till / daily reconciliation** | **no module covers this** |

**The gap is narrower than "Einzelhandel needs a whole separate app."** Everything Einzelhandel needs *except the checkout loop itself* — supplier ordering, inventory, the occasional B2B invoice — fits the existing core fine; a Hofladen's non-counter needs aren't in conflict with anything built so far. It's specifically the **checkout/till process** that both (a) conflicts with the invoice-first primary loop and (b) risks pulling in TSE certification. That's a much more precise thing to decide about than "a separate main app for retail" — it isolates the actual hard problem to one process, not a whole business segment.

**Resolved (Claas, 05.11.2026): not a capability goal at all.** Running an actual till/register is explicitly out of scope — "keep the actual register operation separate from this app... not a goal at all, to serve as a register substitute." What *is* wanted: **import the standard records/exports a cash register already produces** (the legally mandated format is DSFinV-K; a given register's own native export may be a more practical near-term starting point), to process for tax/reporting purposes — so the "all electronic legal requirements are easy" premise holds without Bruce ever touching TSE/Kassensicherungsverordnung obligations, which stay entirely on the certified register.

This dissolves the "conflicting process" finding above — the conflict was specifically about *running* the checkout loop; an import-only capability never does that. It reads as a reporting/import feature closer to `Belege & Ausgaben` or `Auswertungen` than a new standalone module, scoped narrowly and explicitly as "import only, never record" so it doesn't drift into POS territory later.

(Aside, logged for someday, not scoped now: a genuinely separate register-substitute app, possibly paired with a WiFi receipt printer — Claas's own idea, bracketed as future/separate.)

## 6. One level deeper: where "who" or "how" varies within a process

Decomposing each top-level process from §2 surfaces the same two axes of variation almost everywhere — worth naming explicitly rather than treating each case as a one-off:

- **WHO performs it**: solo owner, vs. owner + helper(s), vs. a dedicated role (dispatcher, bookkeeper, foreman), vs. an external/third party. This is the actual reason **Team & Abgleich** matters — not just "sync for convenience," but load-bearing for several processes below to work realistically at all (a foreman logging hours *for a whole crew*, a dispatcher scheduling *other people's* jobs, a bookkeeper invoicing *in batch, after the fact*).
- **WHEN it's captured relative to the real-world event**: real-time/in-the-moment entry, vs. after-the-fact/batched entry (from memory or a paper note), vs. external-event-only-the-result-recorded. This isn't a module — it's a UX requirement that should apply *within* most editor screens, and the app's current default (one full editor screen per record, entered close to the event) hasn't been validated against genuine catch-up/batch workflows.

**Not every process shows this** — backup and tax export are uniform regardless of business type; worth noting as the contrast, not everything needed this deeper pass.

Where it does show up, with the concrete product implication:

| Process | WHO varies | HOW/WHEN varies | Implication |
|---|---|---|---|
| Order/inquiry intake (Lieferhandel, Handwerk) | owner vs. office staff vs. voicemail | live app entry vs. paper-then-batch vs. WhatsApp/voice message | Needs a genuinely fast batch/backdated entry path, not just a "create new" form that assumes live entry |
| Quote creation (Handwerk) | field tech on-site vs. office afterward | on-site assessment required vs. quote-from-description only | Angebot creation may need to work disconnected/offline on-site, or be an explicit two-step (field notes → office finalizes) |
| Scheduling/dispatch (Handwerk) | owner vs. dedicated dispatcher | fixed calendar vs. reactive/emergency insert | Termine & Einsatzplanung needs both a planned view and a fast reactive-insert path |
| Time tracking (Handwerk) | each worker logs own vs. foreman logs for the whole crew | real-time timer vs. end-of-day/week reconstruction; per-task vs. per-day granularity | Sharpens the existing Zeiten & Projekte open question: must support one person entering for several workers, not just self-entry |
| Delivery/fulfillment (Lieferhandel) | owner/employee driver vs. third-party Spedition | route-planned batch vs. reactive one-at-a-time; proof of delivery varies (signature/photo/none/cash-on-delivery) | A third-party-carrier handoff may need a different document entirely (waybill-like), not the customer-facing Lieferschein; COD needs to feed straight into payment recording |
| Invoicing cadence (all) | owner vs. bookkeeper, often after the fact in batch | per-transaction (today's default) vs. periodic/consolidated billing of a running account | **Real gap:** the app assumes one invoice per order/sale; periodic invoicing across several orders for one regular customer isn't supported anywhere yet |
| Payment reconciliation (all) | owner manually matching the bank statement | immediate (cash/card) vs. delayed bank-transfer matching vs. informal/untracked ("trust") entirely | "Untracked/informal" is real for very small, very local, highly-trusted customer relationships — worth being aware the current payment model assumes someone *will* formally record it |
| Procurement/restocking (all, different weight) | owner vs. dedicated purchaser | reactive-as-needed vs. scheduled restock vs. per-job spot-buy (paid cash on the spot, no account) | The Handwerk "bought what I needed for this job, paid cash at the Baumarkt" case is quite different from "scheduled restock on account" — may need two flows inside Lager & Einkauf, not one |
| Job documentation (Handwerk) | field tech vs. none at all | optional vs. required for insurance/liability; shared with customer vs. internal-only | The strongest concrete use case for Archiv found so far — its scope is still "we'll see" (§1), this gives it a real anchor |
| Cash-register import (Einzelhandel, resolved 05.11. as import-only) | — | which register brand's native export vs. the standard DSFinV-K | Concrete follow-up decision whenever that feature is actually scoped: which brands to support natively, if any, beyond DSFinV-K |

None of these are decided — they're surfaced so a module's first build doesn't quietly assume the wrong one (e.g. building Zeiten & Projekte as self-entry-only, then discovering foremen need to log for a crew).
