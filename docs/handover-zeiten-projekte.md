# Handover — Zeiten & Projekte (time tracking & projects)

> For whoever starts this module. Read `CLAUDE.md` and `docs/decisions-log.md` first. **Unlike the other two handovers, this module has no real spec yet — this is a draft proposal, not a confirmed scope. Don't start building from it without Claas's "Go" on the open questions below.**

## 1. Purpose

Work hours and projects/Baustellen. One of the two modules chosen to start alongside Angebote (04.11. priority list) — medium effort, fairly self-contained, strong fit for the actual target audience (Handwerk, who track hours per Baustelle constantly). Termine & Einsatzplanung is planned to build on this afterward as its scheduling/dispatch counterpart.

## 2. Current state

**Update 15.12.2026 – first version built (build 736, 0.9.20, schema 34).** Claas gave the "Go" on the proposals
below (manual entry; one person enters for several; optional site address; grouped or per-entry invoice lines;
billable switch; menu place Verkauf › Zeiten & Projekte once the new menu is built). What was built and what is open:
see `docs/decisions-log.md`, entry 15.12.2026 "Build 736". The text below is the original draft of 05.11. and stays
as it was.


**Nothing built.** No session, no branch, no code exists for this module anywhere — confirmed by session/repo scans on 05.11. This is the first real scoping pass.

## 3. Draft proposal (unconfirmed — see open questions before building any of this)

- **Projekt/Baustelle** entity: name, optional customer link, notes, status (active/closed).
- **Zeiteintrag** (time entry): project reference, date, duration (or start/end), description, billable flag, hourly rate (snapshot at entry time, same reasoning as `Invoice.kleinunternehmerAtIssue` snapshotting — a later rate change shouldn't rewrite old entries).
- Billable time aggregates into an invoice via the same cross-module interface pattern as `DraftInvoiceFromOrder`/`InvoiceFromOfferCreator` — e.g. `DraftInvoiceFromProject`.
- UI: project list, project detail showing its time entries, a way to add time (manual entry at minimum).

This is a reasonable-looking shape by analogy with the other two modules, **not a confirmed design** — the open questions below could change it materially.

## 4. Open questions — need Claas's input before starting

| Question | Why it matters |
|---|---|
| Manual time entry (type start/end or duration) vs. an actual timer (tap start, tap stop)? | Different UI entirely; a timer needs foreground-service/notification handling a manual form doesn't. |
| Does a Projekt/Baustelle need its own address/location distinct from the customer's? | Affects the entity shape and whether it reuses the existing delivery-address pattern. |
| How do billable hours become an invoice line — one line per time entry, or aggregated into a single "X hours" line? | Affects both the conversion logic and what the invoice actually shows the customer. |
| Should non-billable time (internal/admin) be tracked too, or is this strictly billable-work tracking? | Changes the entity's scope and whether "billable" is even a meaningful flag or the only case. |

## 5. Coordination note

Same as the other two handovers: **check the current migration version in `AppDatabase.kt` before adding one.** As of 05.11. (after merging Angebote), the database is at **v12** — this module's migration would be v13, *unless* another module has merged in the meantime. Don't assume; check.

## 6. Files worth reading before starting

`domain/OrderRepository.kt` and `domain/OfferRepository.kt` (`domain/OfferRepository.kt` especially — the most recently built cross-module-interface example), `docs/handover-auftraege-lieferungen.md` and `docs/handover-angebote.md` for the pattern these handovers follow. `docs/decisions-log.md` for the full history.
