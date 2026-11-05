# Bruce — project primer

"Bruce" is the internal working name for this app suite (Bruce Springsteen —
honesty, humility, adaptability, consideration for people, respect,
consistent delivery, "working man attitude", fairness; **not** the public
product name — that's still open, see D46 in the decisions log).

Offline Android app suite for German/DACH micro businesses (≤10 people)
still running on paper/Word/Excel. Core promise: all data stays on the
device — no account, no cloud required, simple enough for non-technical
users. First user: a firewood dealer (Brennholzhandel), Kleinunternehmer
§19 UStG.

**Shipped:** Rechnungen (invoicing, customers, products, payments, PDF,
backup) — see `README.md` and `docs/system-description.md`.
**In progress:** Aufträge & Lieferungen (orders/deliveries).
**In progress:** Angebote (data, domain, UI, PDF done; polish open).
**Planned, priority order as of 04.11.2026:** Angebote + Zeiten & Projekte
(parallel) → Termine & Einsatzplanung → Lager & Einkauf → Team & Abgleich →
Archiv (tbd). Belege & Ausgaben / Auswertungen placement: still open.

**Architecture:** one shared Room `AppDatabase` for every module (not one
DB per module). Modules are Gradle feature modules designed so one could
later be extracted into its own standalone app (e.g. a future driver app).
A cross-module need is built as an explicit interface owned by the module
that has the data — never a direct dependency on another module's
internals (see `OrderRepository`/`DraftInvoiceFromOrder` for the pattern).

**Working style:** chat in English; app UI, README and end-user text in
German ("Sie" form), plain language; code comments/tech docs in English;
short answers, executive summary first for complex ones; ask up to ~4
clarifying questions before building anything non-trivial, wait for "Go";
flag anything that deviates from market standards; **never** use real
customer data in code, tests, or screenshots (`TEST` prefix only).

**Before doing anything else in a new session, read `docs/decisions-log.md`
in full** — it is the running source of truth for architecture and module
decisions and is updated continuously; treat anything here that conflicts
with it as stale. Also useful: `docs/system-description.md`
(machine-readable app description for other chats/AI).
