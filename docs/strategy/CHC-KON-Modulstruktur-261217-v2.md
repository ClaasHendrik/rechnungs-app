# Kontor – module structure (as of 17.12.2026, v1, work in progress)

> **Status: WIP, subject to change.** This reflects the current agreement between Claas and the development team.
> Names, splits and timing can still change. "Kontor" is the working name in the app; the public product name is open.
> For the website: describe planned items as planned, nothing as available that isn't (see the status column).

## Terms

| Term | Meaning |
|---|---|
| **Main app** | The Kontor app: invoicing and everything around it. Free of extras, works fully offline. |
| **Modul** | A **separate app** with its own icon and its own Play Store entry. It works together with the main app on the same device (offline, no cloud). The main app can open it with a button (planned under the „Mehr“ menu tab, if that name wins the tester vote). Modules are the way to add features, and the way to buy them. |
| **Zusatzbereich** (add-on area) | An area *inside* the main app that the user can switch on or off. Used so far for Belege & Ausgaben; it is being phased out in favour of Module (see below). |

## Main app (all offline, no account, no cloud)

| Area | Status |
|---|---|
| Rechnungen (invoices, PDF, e-invoice ZUGFeRD/XRechnung, recurring, partial invoices) | available in test builds |
| Kunden (customers) | available in test builds |
| Angebote (quotes) | available in test builds |
| Aufträge & Lieferungen (orders, delivery notes) | available in test builds |
| Offene Posten (open items, payments, reminder letters) | available in test builds |
| Export for the tax advisor (incl. DATEV format), backup | available in test builds |
| Umstieg (switching from paper/Excel/other software) | available in test builds; Excel/CSV import in development |
| Erste Schritte (first start, walkthrough, practice data) | in development (in test builds) |
| Industry packages (e.g. firewood, trades) | in development (in test builds) |
| Styles (8 looks for the app) | available in test builds; full looks in development |

## Module (separate apps)

| Modul | What it does | Status | Notes |
|---|---|---|---|
| **Belege & Ausgaben** | Receipts, expenses, bank statements; later: reading text from PDFs, bank statement import with payment matching | built **inside** the main app today; will be moved into its own app | Further development (several VAT rates per receipt, PDF text reading, statement file import) under way now |
| **Zeiten & Projekte** | Working hours per project/site, billed via invoices | first version built **inside** the main app (hidden); will be moved into its own app | |
| **Scanner (OCR)** | Read text from photographed receipts and documents | planned | Multi-page scanning of invoices sent and received. Idea: 5 invoices/bills per month free (any number of pages each; lists count per page), more with a paid plan; pricing open |
| **Bank** | Fetch bank statements directly from the bank (FinTS), payments matched automatically | **parked** (later) | The only part that would go online, by the user's choice; the main app stays offline |
| **Personal (HR)** | Working-time recording, staff records, holidays/absences; hand-over to payroll | idea | Full payroll only via partner/hand-over (certification, online reporting) |
| **Fahrer-App** (driver app) | Deliveries on the road | idea | |

Not yet assigned (main app, add-on or Modul): Termine & Einsatzplanung, Lager & Einkauf, Team & Abgleich, Archiv, Auswertungen.

## Principles (safe to communicate)

- Data stays on the device. The main app has no internet access at all.
- Modules work together with the main app on the same device; nothing is sent to us or to a cloud.
- Only permissive open-source components; nobody can claim royalties on the app.
- Pricing: open. Main app plus some free use of modules is the current direction; no figures yet.
