# Kontor – Module status (strategy view)

*CHC-KON-Modulstatus-261201-v1 · 01.12.2026 · internal (Claas) · source of truth for module status until replaced*

## Executive summary

- **Three sources describe the modules differently:** the dev decisions log (10 modules, 03./04.11.),
  the website (9 modules, 28.11.) and the deck (app + 12 modules, Nordlicht II). Names, grouping and
  status labels do not match.
- **The app has overtaken all three:** E-Rechnung, Angebote, Mahnwesen (basic) and Lieferschein are
  built, but the website and deck still call them "in Entwicklung" or "geplant".
- **Five strategy decisions are needed** (section 4) before website, deck and backlog can be aligned.
  Nothing in this file is a development task yet.

## 1 · What is actually in the app (0.9.0, 01.12.2026)

| Area | Status in the app | Notes |
|---|---|---|
| Kunden & Rechnungen (core) | **Built** | Customers, catalogue "Artikel & Leistungen", price tables, invoices, payments, PDF/print, backup, tax-advisor export (CSV + PDF) |
| E-Rechnung (send) | **Built (0.9.0/0.9.1)** | ZUGFeRD EN 16931; XRechnung profile with Leitweg-ID; XML-only export; missing-field hints; one device check pending |
| E-Rechnung (receive / viewer) | **Built (0.9.1)** | CII + UBL, XML and ZUGFeRD PDF; original kept, in tax-advisor ZIP |
| Angebote | **Built** | Create, PDF, duplicate, convert to invoice |
| Aufträge & Lieferungen | **Largely built** | Orders, stages, auto-draft invoice, Lieferschein (customer version). Open: internal driver list, order numbers, signature on tablet |
| Mahnwesen | **Basic version built (0.8.0)** | Zahlungserinnerung + 1./2. Mahnung as letters; no interest, no payment matching |
| Home (current state, To Do) | **Built (0.7.2)** | Deliberately not the Auswertungen module |
| Hand-over to tax advisor (assistant, completeness check, DATEV) | In progress | Completeness check next; DATEV after the advisor's answers |
| Everything else | Not started | See section 2 |

## 2 · All modules across the three sources

| Topic | Dev log (03./04.11.) | Website (28.11.) | Deck (Nordlicht II) | Built? |
|---|---|---|---|---|
| Customers & invoices | Rechnungen (core) | Kunden & Rechnungen – zum Start | Kunden & Rechnungen – in der App | Yes |
| E-invoice | – (not listed) | E-Rechnung – in Entwicklung | E-Rechnung – in der App, in Entwicklung | **Yes (send)** |
| Offers | Angebote – priority 1 | Angebote – in Entwicklung | Angebote – in der App, in Entwicklung | **Yes** |
| Orders & deliveries | Aufträge & Lieferungen – pilot | Aufträge & Lieferungen – in Entwicklung | Aufträge & Lieferscheine – Modul, in Entwicklung | **Largely** |
| Time & projects | Zeiten & Projekte – priority 1 (parallel) | Zeiten & Projekte – geplant | Zeiterfassung + Projekt- & Baustellendoku (two modules) | No |
| Scheduling | Termine & Einsatzplanung – priority 2 | Termine & Einsatzplanung – geplant | – (missing) | No |
| Stock & purchasing | Lager & Einkauf – priority 3 | Lager & Einkauf – geplant | Lager & Bestand + Einkauf & Lieferanten (two modules) | No |
| Team / multi-device | Team & Abgleich – priority 4 | – (missing) | Team & Sync | No |
| Receipts & expenses | Belege & Ausgaben – after go-live, placement open | Belege & Ausgaben – geplant | Belege, Ausgaben & Steuerexport | No |
| Reporting | Auswertungen – last; 28.11.: moved up, "in Entwicklung" | Auswertungen – in Entwicklung | – (missing) | No (Home covers the current state) |
| Archive | Archiv – undecided | – | – | No |
| Dunning | – | – | Mahnwesen & Zahlungsabgleich – geplant | **Basic version in the app** |
| Recurring invoices | – | – | Wiederkehrende Rechnungen – geplant | No |
| Desktop | – (Windows/Linux mentioned elsewhere) | – | Desktop-Begleiter – geplant | No |
| Contacts & notes | – | – | Kontakte & Kundennotizen – geplant | Partly (customers, notes, phone contacts import) |
| Industry packages | – | – | Branchenpakete – geplant | No (idea: loadable guides per business type) |

## 3 · Inconsistencies to resolve

1. **Status labels are behind the app:** E-Rechnung, Angebote, Mahnwesen (basic), Lieferschein.
2. **Different cuts of the same topic:** Zeiten & Projekte (1 module) vs. Zeiterfassung + Projekt-/Baustellendoku (2); Lager & Einkauf (1) vs. Lager & Bestand + Einkauf & Lieferanten (2).
3. **Topics in only one source:** Termine & Einsatzplanung, Auswertungen (missing in the deck); Team (missing on the website); Mahnwesen, Wiederkehrende Rechnungen, Desktop, Kontakte, Branchenpakete (only in the deck); Archiv (only in the dev log).
4. **Naming:** "Aufträge & Lieferungen" vs. "Aufträge & Lieferscheine"; "Team & Abgleich" vs. "Team & Sync".
5. **Priority order:** the 04.11. order (Angebote + Zeiten → Termine → Lager → Team) was overridden on 28.11. for E-Rechnung and Auswertungen; Belege & Ausgaben is still unplaced.
6. **What is "in the app" vs. a paid module:** the deck says E-Rechnung and Angebote are part of the app; Mahnwesen is listed as a module although a basic version is now in the app.

## 4 · Decisions needed (strategy)

1. **One module list:** which cut and which names (proposal: the deck's finer list as the master, since it is the most recent and most concrete).
2. **App vs. module line:** what is always included (core) and what is unlocked per module — especially Mahnwesen (basic in core, "& Zahlungsabgleich" as module?) and Aufträge & Lieferungen.
3. **Order after go-live:** where Auswertungen, Belege & Ausgaben, Zeiterfassung and Team go.
4. **Status wording on website/deck:** "in der App" for what is built; "in Entwicklung" only for what is actually being worked on.
5. **Where this list lives:** one master file (this one, kept updated) from which website, deck and backlog are derived.

## 5 · Related, not modules

- **Export formats** (DATEV CSV/XML, GoBD, e-invoice): research overview https://claude.ai/artifact/W6xT8NNfqbQ1oRTZrCp89j
- **Strategy ideas:** tax advisors and franchise systems as multipliers; loadable guides per business type (decisions log, 29.11.).
- **Pricing model:** still open (one-off vs. free tier with upgrade; deck: free test, basic licence, modules).
