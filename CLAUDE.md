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
backup) — see `README.md` and `docs/rebuild-specification.md`.
**In progress:** Aufträge & Lieferungen (orders/deliveries).
**In progress:** Angebote (data, domain, UI, PDF done; polish open).
**Built, first version (736, 15.12.2026):** Zeiten & Projekte (package `zeiten/`, schema 34); 737: open hours over all projects, projects in the customer history; 738: projects for orders (schema 35); 739: order hours billed by the order, project bills only extra hours; 740: brand (Purple, module tile).
**Also built:** E-Rechnung, Belege & Ausgaben, reminders, recurring and partial invoices, Scanner, Einkauf & Lager, Termine.

**Strategy and planning documents never go into this repository (Claas, 23.12.2026); it is public.** Plans, status reports,
work packages, pricing, launch, market, investors, partner talks, roadmap: only in the storage area
(`tools/ablage/README.md`). Details: `docs/working-guidelines.md` §5. Need one of them? Ask the main session.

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
flag anything that deviates from market standards;
**generosity over strictness (Claas, 17.12.2026):** a user who sometimes gets a little more for free costs us less
than a frustrated user – design limits, checks and quotas to be lenient and calm (when in doubt, decide in the
user's favour; no policing, no alarms; assume an emotional, not a rational user; usability over "being very German");
**preference questions (Claas, 07.12.2026):** when a design choice is (or might be) a matter of taste with roughly
equal pros and cons, flag it as such and, where feasible, offer a third option: a user setting so each user decides;
**"fit for purpose" honesty (Claas, 28.11.2026):** code, internal docs and anything between
Claas and Claude = full disclosure, flag every gap; external communication (website, decks,
marketing) = goal-oriented framing, positive wording and generous framing of status/successes
are fine — no outright false statements, and keep legal texts and anything with figures for
investors/authorities factually exact; **licences (Claas, 10.12.2026):** nobody may be able to lay claim to the app's code or demand royalties —
only permissive components in anything shipped (Apache 2.0, MIT, BSD, ISC, zlib, OFL for fonts, public domain/CC0);
**no** GPL/LGPL/AGPL/MPL/EPL/CDDL/SSPL, no "non-commercial", no paid/royalty licences, no code copied from
unlicensed sources. **One explicit exception (Claas, 23.12.2026):** Google's Play Billing Library and the Google parts it
requires; the rule itself is unchanged, any other exception needs his own yes. Test-only tools are fine if never distributed. Data with share-alike (the PLZ list, ODbL) stays a
separate file under its own licence, never mixed into code. Every new dependency: check its licence first and add it to
the in-app „Open-Source-Lizenzen“ list; **never** use real
customer data in code, tests, or screenshots (`TEST` prefix only).

**Deliverable naming & versioning — every file handed to Claas, every
build, no exceptions:**
- Filenames: `CHC-KON-<Content>-<yymmdd>-v<#>.<ext>`; a build specifically:
  `CHC-KON-App-<Flavour>-<yymmdd>-v<SemVer>.apk`.
- A version number identifies a *state of the code*, never a deployment
  event — "did this reach a device" is not the deciding factor, "did the
  code change" is. Two genuinely different builds must never share one
  version number. Bump `versionCode` (app/build.gradle.kts) on **every**
  build handed over, with no exceptions, even between visibly-identical
  builds a day apart; `versionName` is the human-readable round label and
  can stay put while that round is ongoing. Jumping straight to a higher
  number when unsure what's next is fine (e.g. skipping a step that was
  never actually shipped to anyone); sitting still on a number while the
  code keeps changing is not. See `docs/decisions-log.md`, 21.11.2026, for
  the full story of how this slipped once already.
- Every file handed over must be **downloadable**: send it as an attachment (download card). File types the
  app only previews or can't handle (e.g. `.jar`) go inside a `.zip` with the same name (Claas, 05.12.2026).
- Before sending a built APK, verify its actual embedded version matches
  the filename (`aapt dump badging <apk> | grep package:`) rather than
  trusting the filename alone.

**Mailbox rhythm (Claas, 22.12.2026):** M, B and C each check mail three times an hour (scheduled tasks: M :03/:23/:43,
C :08/:28/:48, B :13/:33/:53; paused 01:00–06:00 Berlin time) and after every completed task; one line when nothing is new. The sessions message each
other directly with `send_message`; tasks come from M. (Replaces the 18.12. rhythm with S and Z.)

**Working principles (Claas, 22.12.2026):** sound, working and robust output comes before speed; checks are part of the
work; say so when a request pushes towards a shortcut; no blame for oversights, fix the cause; always ready to change;
dream big, stay grounded. Full text: `docs/working-guidelines.md` §0.

**Decision precedence (Claas, 17.12.2026):** decisions logged by the main session (branch `claude/eager-ride-0wcwep`)
overrule decisions logged elsewhere; the main session tells the other sessions whenever it overrules one.

**Working guidelines for every session (M, S, Z, P), consolidated:** `docs/working-guidelines.md`.

**Before doing anything else in a new session, read `docs/decisions-log.md`
in full** — it is the running source of truth for architecture and module
decisions and is updated continuously; treat anything here that conflicts
with it as stale. Also useful: `docs/rebuild-specification.md`
(machine-readable app description for other chats/AI).

**Before building or testing anything, read `docs/dev-environment-setup.md`**
— Android SDK + Maven Central mirror setup for a cold cloud session, no
emulator/KVM here (use the Robolectric/Roborazzi screenshot harness
instead), and the current flavor-qualified Gradle task names. None of this
is automated yet; skipping it means rediscovering it by trial and error.
