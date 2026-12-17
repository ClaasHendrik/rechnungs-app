# Zeiten & Projekte — requests to the main session

> Written by the Zeiten session (side developer, see `docs/handover-zeiten-projekte.md` §5). Each item is a request,
> not a task already done. The main session decides if and when. Status is updated by whoever does the work.

| # | Request | Why | Status |
|---|---|---|---|
| Z1 | When menu option B (15.12.2026) is built: put „Zeiten & Projekte“ under **Verkauf** and remove the NavCard in Optionen → App. | Planned place; Optionen is a stopgap. | open |
| Z2 | Customer screen: show the customer's projects (use `ZeitenSource.forCustomer(app, customerId)`). | Information entered once, visible everywhere. | done in 737 (Rechnungshistorie) |
| Z3 | Order screen (Aufträge): button „Zeiten erfassen“ that creates/opens a project for the order (an `orderId` column would be added by the Zeiten session on request). | Same as from an offer. | done in 738 (Claas: yes); double billing note, see main log 15.12. "Build 738" |
| Z4 | Abschlags-/Schlussrechnung: offer the project name as „Vorhaben“ (`advanceLabel`). | Same job, entered twice today. | open, needs Claas |
| Z5 | Brand Nordlicht II (section 06): module tiles next to the modules in Optionen / the new menu, and a 3 px bar in the module colour on the active navigation item. Zeiten = Purple (`AppPalette.moduleZeiten`), tile `zeiten/ui/ZeitenBrand.kt › ZeitenTile`. | One look for all modules; not only for Zeiten, so not done by the Zeiten session. | open |
| Z6 | Make `R095BegleitendTest` stable (fails now and then with "ActiveParent with no focused child" while typing into the customer form; also on a clean build 738). Details: main log, entry 15.12. "Note for the main session: flaky test". | Full test runs fail without a real error. | open |
| Z7 | **Hide Zeiten & Projekte in v1.0** (Claas 17.12.: v1.0 without it). Suggestion: one switch (for example a `BuildConfig` field or a setting) that hides every entry point — Home (tile „Zeit erfassen“, line „… noch nicht abgerechnet“), Optionen → App, the button on offers, the button on orders, projects in the Rechnungshistorie. Code and tables stay, so switching it on later needs no migration. The Zeiten session builds it on Claas's go; new Zeiten entry points in main-app screens go behind the same switch. Details: main log 17.12. "Roll-out decisions". | v1.0 scope. | taken over by the main session for build 741 (sprint plan 17.12.) |
