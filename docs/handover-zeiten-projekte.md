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

**Update 15.12.2026 – ownership (Claas):** the Zeiten session is a **side developer**. It works on this module only;
all main-app development is done by the **main session**, which is never overruled. Rules:

| Area | Owner |
|---|---|
| `app/src/main/java/de/chc/rechnung/zeiten/**`, `domain/InvoiceFromProjectCreator.kt`, `app/src/test/**/round736/**` and later `roundNNN` Zeiten tests, `docs/handover-zeiten-projekte.md`, `docs/zeiten/**` | **Zeiten session** |
| Everything else in `app/**` – including the 736 wiring in `MainActivity.kt`, `NavGraph.kt`, `HomeScreen.kt`, `HomeSummary.kt`, `SettingsScreen.kt`, `OfferEditorScreen.kt`, `CustomersScreen.kt`, `PracticeData.kt`, `SupportExport.kt`, `RechnungApp.kt`, `AppDatabase.kt` –, `versionCode`/`versionName`, `README.md`, `CLAUDE.md`, `docs/decisions-log.md` | **Main session** |

- **Branch:** from now on the Zeiten session works on its own branch `claude/zeiten-projekte` (based on
  `claude/eager-ride-0wcwep`) and does not push to `claude/eager-ride-0wcwep`. The main session merges it when it
  suits; the Zeiten session merges `claude/eager-ride-0wcwep` into its branch regularly. Build 736 (`5dfadae`) and the
  docs commit recording these rules were the only pushes to the main branch.
- **Build numbers and versions belong to the main session.** The Zeiten session does not bump them; 736 was the one
  exception. The main session continues with 737.
- **Schema:** module tables (`projects`, `time_entries`) are designed by the Zeiten session, but a new DB version and
  its registration in `AppDatabase.kt` are done by the main session (the Zeiten session supplies the migration SQL and
  a test). Schema now: **34**.
- **Main-app needs go as requests** to `docs/zeiten/requests-main.md` (precise, one per item); Claas passes them on.
  The main session decides if and when. The Zeiten session does not build them itself.
- **Zeiten decisions** go to `docs/zeiten/decisions-log-zeiten.md`; the main log only gets a pointer.
- **Nothing for the main session to do now:** build 736 is complete and tested (314 tests green); continue as usual.

**Update 15.12.2026, build 737 (Claas):** main-app work the module needs may be done by the Zeiten session as well,
but only on `claude/eager-ride-0wcwep` (fast-forward on top of the newest state, never over the main session's
work), with the next build number and an entry in `docs/decisions-log.md`. Module-only work stays on
`claude/zeiten-projekte`.

### Original note (05.11.)

Same as the other two handovers: **check the current migration version in `AppDatabase.kt` before adding one.** As of 05.11. (after merging Angebote), the database is at **v12** — this module's migration would be v13, *unless* another module has merged in the meantime. Don't assume; check.

## 6. Files worth reading before starting

`domain/OrderRepository.kt` and `domain/OfferRepository.kt` (`domain/OfferRepository.kt` especially — the most recently built cross-module-interface example), `docs/handover-auftraege-lieferungen.md` and `docs/handover-angebote.md` for the pattern these handovers follow. `docs/decisions-log.md` for the full history.
