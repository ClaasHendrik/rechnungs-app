# Zeiten & Projekte — requests to the main session

> Written by the Zeiten session (side developer, see `docs/handover-zeiten-projekte.md` §5). Each item is a request,
> not a task already done. The main session decides if and when. Status is updated by whoever does the work.

| # | Request | Why | Status |
|---|---|---|---|
| Z1 | When menu option B (15.12.2026) is built: put „Zeiten & Projekte“ under **Verkauf** and remove the NavCard in Optionen → App. | Planned place; Optionen is a stopgap. | open |
| Z2 | Customer screen: show the customer's projects (use `ZeitenSource.forCustomer(app, customerId)`). | Information entered once, visible everywhere. | done in 737 (Rechnungshistorie) |
| Z3 | Order screen (Aufträge): button „Zeiten erfassen“ that creates/opens a project for the order (an `orderId` column would be added by the Zeiten session on request). | Same as from an offer. | open, needs Claas |
| Z4 | Abschlags-/Schlussrechnung: offer the project name as „Vorhaben“ (`advanceLabel`). | Same job, entered twice today. | open, needs Claas |
