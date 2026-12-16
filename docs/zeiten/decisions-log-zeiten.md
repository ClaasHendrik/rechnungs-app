# Decisions log — Zeiten & Projekte (module session)

> Same style as `docs/decisions-log.md`: append, don't rewrite. Decisions up to build 736 are in the main log
> (entries of 15.12.2026).

## 2026-12-15 — Zeiten session is a side developer (Claas)

- Works on the module only; main-app development is done by the main session, which is never overruled.
- Own branch `claude/zeiten-projekte`; no further pushes to `claude/eager-ride-0wcwep`.
- Main-app needs go to `docs/zeiten/requests-main.md`. Ownership table: `docs/handover-zeiten-projekte.md` §5.

## 2026-12-15 — Build 737: open hours over all projects (Claas: Go)

- „Nicht abgerechnete Stunden“: grouped by customer, longest waiting first; drafts not issued yet shown apart.
- Main-app wiring allowed on `claude/eager-ride-0wcwep` (fast-forward only); details in the main log, entry 15.12. "Build 737".

## 2026-12-15 — Build 738: projects for orders (Claas: "Yes, link orders")

- `projects.orderId` (schema 35). Order hours shown with less weight; red note against billing an order's hours twice.
- Open: how an order project's hours and the order's own draft invoice should work together (options in the main log).

## 2026-12-15 — Build 739: only extra hours (Claas: option (a))

- Order hours are billed by the order; the project's time fills them first and only the rest is billed from the project.

## 2026-12-15 — Build 740: brand Nordlicht II

- Module colour Purple `#B6A7F2` (graphic only), module tile with clock and Purple ticks, Purple hours bars.
