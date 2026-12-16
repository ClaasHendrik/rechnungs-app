# Handover — Angebote (offers/quotes)

> For a session starting this module's development. Read `CLAUDE.md` and `docs/decisions-log.md` first — this file assumes both.

## 1. Purpose

Quotes that become invoices with one tap. Chosen as one of the two modules to start alongside Zeiten & Projekte (04.11. priority list): lowest effort of any remaining module (reuses almost everything already built), broadest reach (nearly every invoicing business also quotes).

## 2. Current state

**Nothing built yet.** A session exists — "Bruce offers module" (branch `claude/youthful-gauss-ll4mz5`) — but it's a placeholder only; no commits on that branch yet (checked 04.11. — the branch doesn't even exist on the remote). This handover is meant to brief whichever session actually starts the work, that one or a fresh one.

**For comparison, the pilot module (Aufträge & Lieferungen) is already built** — see `docs/handover-auftraege-lieferungen.md` and `domain/OrderRepository.kt` for the pattern this module should follow: its own entities in the one shared `AppDatabase`, a small interface (`DraftInvoiceFromOrder`-style) for the one thing it needs from invoicing, nothing else touched.

## 3. Scope (from the 31.10. backlog, D29 — not yet re-confirmed against current decisions, see §5)

- Separate document type "Angebot" with its **own number series**, distinct from invoice numbers (e.g. `AN-2027-001`) — unlike Aufträge & Lieferungen, which deliberately has **no** number of its own. Invoice numbering must stay gap-free, so offers can never share that series.
- Fields: offer date, **"gültig bis"** (validity date), optional free text (intro/closing, conditions).
- Status: offen / angenommen / abgelehnt / abgelaufen.
- **"In Rechnung umwandeln"** (convert to invoice), one tap — creates a draft invoice with the same customer and positions. The existing "Als neue Rechnung duplizieren" function (`InvoiceRepository.duplicateAsDraft`) already does most of this; `OrderRepository`'s `DraftInvoiceFromOrder` pattern is the more directly relevant template since it's the same "create a linked draft invoice from a pre-invoice document" shape.
- An offer is **not** an invoice: no § 14 UStG duties, and it must not look like one — title "Angebot", no bank details, no payment request.

## 4. The one real open design question

**Does Angebote feed into Aufträge & Lieferungen, or straight to an invoice?** Two shapes are both plausible and this hasn't been decided:
- `Angebot → Auftrag → Lieferung → Rechnung` — the common business-software chain, treating the offer as the first stage of the order lifecycle already built.
- `Angebot → Rechnung` directly, bypassing orders — simpler, but means two separate "pre-invoice document" patterns exist side by side (`DraftInvoiceFromOrder` for orders, a new equivalent for offers) rather than one chain.

This matters architecturally, not just cosmetically: if offers feed into orders, `Order` may need an optional `sourceOfferId`-style link and the "convert" action targets `OrderRepository`, not `InvoiceRepository`, directly. Needs Claas's decision before the data model is locked in — don't guess at it mid-build.

## 5. Open questions — need Claas's input

| Question | Status |
|---|---|
| Angebote → Auftrag chain, or Angebote → Rechnung direct | Not decided (§4 above) — blocks the data model |
| Own number series format | D29's `AN-YYYY-NNN` proposal from 31.10. — not re-confirmed since |
| Default validity period | Not specified anywhere yet |
| Intro/closing free text | Possibly the same "3 preset intro sentences" mechanism already planned for invoices (D18, not yet built there either) — or its own thing |

## 6. Coordination note

`AppDatabase`'s migration version and `RechnungApp.kt`'s repository wiring are shared across every module. **Check the current migration version in `AppDatabase.kt` before adding one for Angebote** — if Aufträge & Lieferungen or Zeiten & Projekte has merged more migrations since 04.11., the next free number has moved. Whichever module merges to the dev branch first claims the next number; the other rebases.

## 7. Files worth reading before starting

`docs/handover-auftraege-lieferungen.md` (the sibling module, same patterns), `domain/OrderRepository.kt` + `data/Entities.kt`'s `Order`/`OrderLineItem` (the template to adapt), `domain/InvoiceRepository.kt`'s `duplicateAsDraft` (closest existing "copy into a new draft" logic). `docs/decisions-log.md` for the full history.
