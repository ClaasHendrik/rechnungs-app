# Functional & Business Specification
## Office App for German Micro-Businesses (working name "Kontor") — Independent Rebuild

*Version 3 · 02.12.2026 · supersedes version 2 of 27.11.2026 · internal, CHC / Coors Software*

---

## Executive summary

- **Purpose:** this document lets a developer or team rebuild the app from scratch in their own
  architecture and compare the result with the reference app (and with other rebuilds) on equal
  terms.
- **Part A (sections 1–7)** specifies what the reference app does **today** (version 0.9.2, build
  712, 02.12.2026). It covers the invoicing core plus offers, orders and delivery notes, dunning,
  e-invoices sent and received, the home screen and the hidden export log.
- **Part B (section 8)** lists what the **final app** should also have: items due before the first
  public release, the suite modules, further file formats, and licensing hooks. Each item is marked
  decided or open.
- **Part C (section 9)** is the **comparison protocol**: what each team delivers, shared test
  files, gate criteria, a weighted scorecard, and the known deviations of the reference app from
  this spec, so nobody is penalised for copying a known flaw.
- **Appendices:** acceptance criteria (now 1–96), a file-format reference, and a legal reference
  list with dates.

## How to read this document

This specification describes **what** a native Android office app for German micro-businesses
must do, and **why**, so a team can build it in its own architecture, language and framework
without needing to ask about intent. It is a clean-room functional specification: no source code
is handed over with it. Any resemblance between an implementation built from it and the reference
app is expected, since both satisfy the same German legal and business requirements.

Where a requirement exists because of German law or accounting practice, the regulation is cited.
This is not legal advice. A tax advisor or lawyer should confirm current requirements before
launch, since tax rates, retention periods and e-invoicing rules change. The law is described as
understood on 02.12.2026.

**Status markers used throughout:**

| Marker | Meaning |
|---|---|
| **[BUILT]** | Exists in the reference app 0.9.2. A rebuild should match or beat it. |
| **[TARGET]** | Not in the reference app yet; part of the final app (section 8). A rebuild may include it and gets credit for it (section 9). |
| **MUST / SHOULD / MAY** | Requirement strength. A MUST failure is a defect; SHOULD is expected unless there is a stated reason; MAY is optional. |

Sections 1–7 describe [BUILT] behaviour unless marked otherwise.

### What changed since version 2

Version 2 covered the invoicing core only. Version 3 adds everything built between 27.11. and
02.12.2026 and the target state.

| Where | Change |
|---|---|
| §1.2 | **New promise 5:** e-invoice ready (send and receive). |
| §2.2 | Catalogue renamed **"Artikel & Leistungen"**; services and extra charges (delivery zones, travel) are catalogue items; missing-price hint; general price tables (1–3 attributes). |
| §2.3.2 | **Payment terms in four modes**; gross price entry is the default (setting); hint for service-like free lines. |
| §2.3.4 | "Bar bei Lieferung" (cash on delivery) records the payment at finalization. |
| §2.6 | Options split into **Betrieb** and **App** (built); start-page choice; device series selection. |
| §2.7 | Export PDFs are e-invoices; received e-invoices included (`Eingangsrechnungen/`). |
| §2.8–§2.19 | **New sections:** Home, list sorting/filtering, offers, orders & delivery notes, dunning, e-invoice issuing, e-invoice receiving, export log, Kleinunternehmer limit counter, appearance & accessibility, sample data & support copy, first start & in-app legal texts. |
| §3 | New entities: offers, orders, reminders, received invoices, price tables, export log. |
| §4.11 | Legal texts for the new payment-terms modes, reminder letters and e-invoice notes. |
| §5 | Navigation with eight areas; sorting/filtering; visual design system; usability over style guide. |
| §7 | Out of scope rewritten: e-invoicing, dunning, offers, orders and delivery notes are now in scope. |
| §8 | **New:** target state of the final app. |
| §9 | **New:** rebuild comparison protocol and scorecard. |
| App. A | Acceptance criteria 49–96 added. |
| App. B, C | **New:** file-format reference; legal reference list. |

---

## 1. Product Overview

### 1.1 Target user

A one-person or very small business (up to roughly 10 people) in Germany or the
German-speaking DACH region, currently invoicing on paper, in Word/Excel, or not at all in any
structured way. Characteristically:

- Not technically sophisticated; may not own a desktop computer, works primarily on a tablet
  or phone.
- Often a **Kleinunternehmer** under § 19 UStG (a simplified German tax status for small
  businesses below a revenue threshold, exempt from charging VAT).
- Needs invoices that are legally valid, not just "a nice-looking document."
- Values simplicity and trust over features — the central promise that must hold is that the
  app does not lose, leak, or silently corrupt their business records.

### 1.2 Core product promise

1. **All data stays on the device.** No user account, no login, no cloud dependency, no
   network calls of any kind for the app's own functioning. This is a structural requirement,
   not a setting: the finished app must declare no internet-access permission at the platform
   level, so the constraint is enforced by the operating system, not merely by the app's own
   code choosing not to make requests.
2. **Simple enough for a non-technical user**, usable with touch alone, but importantly also
   with a **tablet + external Bluetooth keyboard**, which is a common setup for this user base
   (cheaper than a laptop, more portable than a desktop, but still wants fast data entry).
3. **Legally correct output.** Every invoice the app helps produce must, by construction,
   satisfy German invoicing law — the app should make it difficult or impossible to produce an
   invalid invoice, rather than relying on the user to know the rules.
4. **Resilient data.** A small business's entire billing history living on one unattended
   tablet is a real risk; backup and recovery must be a first-class, easy, and trustworthy
   feature, not an afterthought.
5. **E-invoice ready** (new in version 3). The app sends legally valid e-invoices (ZUGFeRD /
   XRechnung) and lets the user receive and read e-invoices from suppliers, entirely offline
   (§2.13, §2.14).

### 1.3 Platform

Native Android application. Must run acceptably on:

- A tablet (the primary expected device, often in landscape orientation, often paired with a
  Bluetooth keyboard).
- A phone (secondary, but must remain fully functional — this is not a "tablet-only" app).

No minimum Android version is mandated by this specification; follow current Google Play
policy at time of development for the minimum/target API level requirement, since that policy
changes over time (it required API level 36 as of September 2026 for new submissions and
updates — verify the current requirement before release).

---

## 2. Functional Scope

### 2.1 Customer management

- Create, edit, and view a customer record with: name, street, house number (as a field
  **separate** from the street name, not concatenated — this matters for sorting/matching and
  for mail-merge-style use elsewhere), postal code, city, country (default: Germany), email,
  phone, VAT ID (USt-IdNr.), a tax status classification (see §4.6), free-text notes, and an
  optional unique customer number.
- A customer list view, searchable/browsable, sorted alphabetically by name by default.
- A per-customer history view: every invoice (and payment) associated with that customer, with
  running totals of open/overdue amounts for that customer specifically.
- Optional: import a customer from the device's phone contacts (reduces manual entry for a
  user who already has the contact saved). If built, request the contacts permission only at
  the moment the user initiates an import, never at app startup, and the app must work fully
  without ever granting it. (Using the system's contact picker, which grants access to the one
  picked contact only, avoids the permission entirely and is preferable.) Map: display name →
  name; postal address → street, house number, postal code, city, country — **split the street
  line into street and house number**, since the platform's contact model stores them as one
  string; phone and email only if the chosen approach can read them without extra permissions.
- Optional: export the customer list (e.g. as vCard or CSV) for backup or migration purposes,
  shareable via the system's normal sharing mechanism.
- **Recommended: anonymise instead of delete during the retention period.** A customer who
  still has invoices cannot be deleted (see §3). If that customer asks for erasure under GDPR
  Art. 17, the business may keep what the retained invoices legally need (Art. 17 Abs. 3 lit. b
  GDPR together with § 147 AO) but should be able to clear everything else — email, phone,
  notes — in one action. The business owner, not the app, is the data controller; the app only
  has to make this easy.

### 2.2 Catalogue: articles and services ("Artikel & Leistungen")

This is the area most worth generalizing rather than hard-coding, because the specific pricing
dimensions genuinely vary business to business (a firewood dealer prices by wood
type × dryness × delivery method; a different trade would use entirely different axes).

- A **product** is a reusable price-list entry: a name/description, a unit of measurement, a
  net price, an applicable tax rate, and optionally a set of attribute values drawn from a
  user-defined, open-ended attribute system (see next point) — **not** a fixed, hard-coded set
  of fields specific to one trade.
- **User-definable product attributes.** The business owner must be able to define their own
  categories of product variation (e.g. "wood type," "dryness level," "delivery method") and,
  within each, their own set of selectable values, without any code change. A product's
  attribute values are then a map from category to a chosen value (or a free-form number/text,
  depending on the category's declared value type).
- Where a business's price list is naturally shaped as a matrix (e.g. 2–3 attribute axes,
  each combination having its own price), the product UI should let the user configure which
  attribute categories form that matrix and present/edit it as a keyboard-navigable grid of
  prices, rather than forcing one record-at-a-time editing for what is conceptually one
  price table. This matrix should support quick, low-friction price updates (tap or keyboard
  focus a cell, type a new number, confirm) since prices change seasonally and a business
  owner will do this often.
- Alongside the matrix, support **free-standing products** that don't fit any configured
  matrix (e.g. a flat delivery fee, "Anfahrt") as an ordinary list.
- A unit of measurement is itself a reusable, user-manageable concept (e.g. "Ster," "kg,"
  "Stück," "pauschal"), not a hard-coded enum — a business should be able to add a custom unit.
- **Duplicate a product** as a starting point for a similar one. If duplicating a matrix cell,
  the duplicate should **not** silently become a second record occupying the same matrix
  position — drop its matrix-axis assignment so it becomes an explicit free-standing position
  the user must re-categorize, rather than creating an ambiguous collision.
- **Promote a one-off invoice line to a catalog product.** When entering an invoice, the user
  may type a line item that isn't in the catalog yet (a one-off service, say); offer a way to
  save that exact line (description, unit, price, tax rate) as a new catalog product for
  future reuse, without altering the invoice being edited.
- **Renaming and reordering** attribute categories and options must be safe and take effect
  everywhere at once: store a product's attribute value as a reference to the option's
  internal identity, never by its label.
- **Deleting an attribute option or category must never silently break existing data.**
  Before deleting, count how many products and invoice lines still use it and show that number
  in the confirmation ("Used by 4 products and 12 invoice lines — delete anyway?"). If nothing
  uses it, a plain confirmation is enough.
- **A category that is an axis of a price matrix cannot be deleted.** Check this before
  attempting the delete and say so plainly, naming the matrix ("Used as a column of the price
  table 'Brennholz' — remove it there first"). It must never surface as a crash or a generic
  database error.
- **Issued documents never change** because of any of the above: a finalized invoice line
  keeps the attribute text exactly as it was printed (see §2.3.3 and §4.2), even after an
  option is renamed or deleted.
- Recommended: show how many cells of a price matrix still have no price, per matrix, so a
  gap is noticed before a customer gets an invoice with a price of zero.

**Added in version 3 [BUILT]:**

- **Naming:** the catalogue is called **"Artikel & Leistungen"** (articles and services) in the
  navigation and all phrases ("Artikel wählen", "Als Artikel speichern"). Users think of delivery,
  travel or working time as something different from what they sell; without a nudge they type
  them as free lines every time or forget to charge them.
- **Services and extra charges are ordinary catalogue items**, shown in their own section
  "Leistungen & Zusatzkosten (z. B. Lieferung, Anfahrt)" with an explanation. Example: delivery
  priced by distance zones ("Lieferung bis 10 km (frei)", "bis 25 km", "bis 50 km", "über 50 km")
  instead of a delivery attribute multiplying every product price.
- **Missing price marker:** an item at 0,00 € shows "Preis noch nicht eingetragen" in the
  catalogue and in every article picker (which also shows the price), unless its name says it is
  free ("frei", "kostenlos", "gratis", "inkl."). It is a hint only.
- **One-time tip** on a free invoice line whose text looks like a service (Lieferung, Anfahrt,
  Arbeitszeit, Entsorgung, Pfand …), pointing to "Als Artikel speichern"; "Verstanden" hides it for
  good.
- **Price tables in general:** the user creates any number of price tables ("Neue Preistabelle":
  name, unit, tax rate, 1–3 attributes, new attribute inline), edits or deletes them. 1 attribute
  = a list of rows; 2 = one grid; 3 = one grid card per value of the first attribute. **Rule: an
  attribute belongs to at most one price table** (otherwise prices would be ambiguous); "Neue
  Tabelle aus dieser" pre-fills a new table instead of duplicating. The wording is "Preistabelle"
  everywhere — never "Matrix" towards the user.
- **Gross prices by default:** a business setting "Preise inklusive USt" (default on, hidden for
  Kleinunternehmer) makes new lines start in gross entry; labels say "enthält 19 % USt" / "zzgl.
  19 % USt" / "ohne USt (§ 19 UStG)". Behind a gross entry the net unit price is stored with
  4 decimals, so 3 × 10,00 € gross is exactly 30,00 €. Applies to invoices, offers and orders.

### 2.3 Invoices

#### 2.3.1 Lifecycle

An invoice has exactly three states: **draft**, **finalized**, **cancelled**.

- A **draft** may be freely created, edited, and deleted. It carries no invoice number.
- **Finalizing** a draft assigns it its permanent invoice number (see §4.1) and transitions it
  to finalized. From this point on the invoice is **immutable**: it must not be possible to
  edit or delete it through any ordinary user action, including by a client holding a stale
  in-memory copy of it from before it was finalized — the immutability check must be enforced
  against the authoritative stored record at the moment of any write, not merely in the UI
  layer, since a UI-only check can be bypassed by a race condition or a bug in another screen.
- To correct a finalized invoice, the only path is **cancellation** (§2.3.5), followed by
  creating a fresh draft (optionally pre-filled by duplicating the cancelled invoice) and
  finalizing that instead.

#### 2.3.2 Creating and editing a draft

- Select a customer (required before the draft can later be finalized, not before it can be
  saved — a user should be able to start typing line items before deciding on the customer).
- Add one or more line items, each with: a description, a quantity, a unit, a net unit price,
  an applicable tax rate, and optionally a reference back to the catalog product it came from
  (informational only — later catalog price changes must never retroactively alter an
  existing line item).
- Line items may be added either by picking from the product catalog (pre-filling
  description/unit/price/tax) or typed freely from scratch.
- **Four tax rates** per line: 19 % (Regelsteuersatz), 7 % (ermäßigt), 0 % (steuerfrei, § 4
  UStG), and 0 % reverse charge (§ 13b UStG, see §4.6). When the business is a
  Kleinunternehmer, the rate choice is irrelevant and should not be offered (§4.4).
- **Net or gross price entry.** The user may type either the net or the gross (tax-included)
  unit price; the other is computed and shown as they type. The stored value is always the
  net price. Rounding follows §4.12.
- **Date of supply (Leistungsdatum)**, a separate field from the invoice date. It defaults to
  the invoice date and may be set earlier, e.g. when goods were delivered before the invoice is
  written. § 14 Abs. 4 Nr. 6 UStG requires it on the invoice; see §4.11 for how it is printed.
- A whole-invoice percentage discount, applied to each line's net amount before tax.
- A delivery address, independent of the customer's own address, used only when explicitly
  enabled for that invoice (defaults to "same as customer," not shown unless turned on).
- **Payment terms in four modes** (version 3): *in X days* (due date = invoice date + X; an
  installment plan may be added: equal payments weekly, every 14 days or monthly, any remainder
  cent on the last one), *immediately without deduction*, *on receipt of the invoice*, and *cash
  on delivery*. The three non-day modes are due on the invoice date, hide the due-date picker and
  installments, and print their own sentence (§4.11). The default mode is a business setting.
- Free-text internal notes, never printed.
- A labelled "Vorschau" (preview) button in the draft editor shows the document as it will print.
- The running total (net, tax by rate, gross) must update live as line items are edited.
- Saving a draft must be atomic: the invoice header and all of its line items must be written
  in a single transaction, so an interruption (app killed mid-save) cannot leave a saved
  invoice with missing or stale line items.

#### 2.3.3 Finalizing

Before allowing finalization, the app must verify every item below and refuse — with a clear,
specific message naming what's missing, not a generic error — if any is absent:

- The issuing business's own name/company name and complete address.
- The issuing business's tax number (Steuernummer) or VAT ID (USt-IdNr.) — at least one of the
  two, which satisfies **§ 14 Abs. 4 UStG**'s mandatory-content requirement for invoices.
- The customer's complete address.
- The customer has an assigned, unique customer number (assign one automatically if the
  business hasn't set one, rather than blocking on this specifically — see §2.1 and §4.5).

On successful finalization:

- Assign the invoice number per the scheme in §4.1.
- **Freeze a copy** of the customer's address/contact details and the business's own
  identifying/address/tax details onto the invoice record itself, as they stood at that
  moment. All future rendering of this invoice (preview, reprint, PDF export) must read from
  this frozen copy, not a live lookup — so that the customer moving, or the business correcting
  its own tax number later, cannot silently change what an already-issued invoice displays.
  (A still-draft invoice has no frozen copy yet and naturally reads live data.)
- Freeze the business's current **Kleinunternehmer** setting (§ 19 UStG, see §4.4) onto the
  invoice at the moment of issue, for the same reason: a later change to that setting must not
  retroactively alter how an already-issued invoice is taxed or printed.
- Record the finalization date as the invoice date (even if the draft was started earlier);
  any due date that was set relative to the invoice date should shift to preserve the same
  interval.

#### 2.3.4 Payments

- A finalized invoice may have zero or more payment records logged against it: an amount, a
  date, and an optional note (e.g. "cash," "bank transfer").
- The invoice's payment status — **open / partially paid / fully paid / overdue** — must
  always be **derived** by summing its logged payments against its total, never stored as a
  separate field that could drift out of sync with the actual payments. "Overdue" additionally
  depends on the current date versus the due date.
- When logging a payment, suggest (but don't force) the currently-open amount as a sensible
  default, to speed up the common case of a single full payment.
- If a user enters a payment amount that exceeds the currently-open amount, ask for explicit
  confirmation before accepting it (a likely data-entry mistake, but not necessarily wrong —
  e.g., a customer overpaying on purpose), rather than silently accepting or silently
  rejecting it.
- Installment plans (§2.3.2) interact with this the same way: the derived status should
  reflect how much of the total installment plan has actually been paid.
- **Cash on delivery** (version 3): finalizing such an invoice records the full payment on the
  invoice date automatically, so it does not show as open.

#### 2.3.5 Cancellation (Storno)

German invoicing practice does not permit deleting or silently voiding an issued invoice; a
correction is itself a separate, numbered legal document.

- Cancelling a finalized invoice creates a **new** invoice document (a "Stornorechnung") in
  the same number series, with the next available number, whose line items mirror the
  original's but with negated quantities (so the two together net to zero), and which
  explicitly references the invoice number and date it cancels.
- Both the original and its cancellation become a distinct "cancelled" status, excluded from
  all open/overdue totals (since together they sum to zero), but **neither is deleted** — both
  remain permanently in the record, satisfying the gapless-numbering requirement.
- Offer a one-step way to produce a corrected replacement: duplicate the original invoice's
  content into a fresh, editable draft (minus its number/status/payment history), so the user
  doesn't have to retype everything to fix one mistake.

#### 2.3.6 Retroactively entering a pre-app invoice

A business adopting this app mid-year will have invoices already issued on paper or another
system before they started using it. These need a path into the app's records (so billing
history and open-amount totals are complete) **without** disturbing the app's own legally
gapless numbering.

- Allow entering: customer, the invoice's original number (as written on the original
  document), its date, its gross total, its payment status (unpaid / fully paid / partially
  paid, with amount and date if relevant), and optionally an attached photo or PDF scan of the
  original document.
- Give the entered record its own number derived from (not replacing) the original number, in
  a way that can never collide with a number this app's own series would ever generate, and
  which is visibly distinguishable as an import, not a number this app itself issued. A proven
  scheme: `"Alt " + original number` (or the original date if no number was given), with
  `" (2)"`, `" (3)"` … appended if that text is already taken.
- Store only what the paper invoice can reliably give: a **gross total** and a payment status
  — no line items and no tax breakdown. In reports and exports it appears with its gross amount
  only.
- It must contribute to billing history and open/overdue totals exactly like a normal invoice,
  but must **never** consume a number from, or otherwise interact with, the app's own gapless
  invoice-number sequence.
- Attaching a photo should hand off to whatever camera capability the device already has
  (e.g. an implicit intent to the system camera app) rather than the invoicing app
  implementing its own camera capture — this avoids the app needing camera access permission
  at all, since it never touches the camera hardware directly.
- **Deletion of one of these retroactively-entered records** must account for Germany's
  statutory retention period for business records (currently 8 years — see §4.9): within that
  window, require an explicit, separate confirmation beyond the normal "are you sure" (e.g. an
  acknowledgement checkbox naming the retention obligation), since deleting it removes the only
  digital copy the app holds of that document. This should be a strong warning, **not an
  absolute block** — a wrongly-entered record must remain correctable.

#### 2.3.7 Practice/test data and the transition to real use

A new user will naturally want to try the app with fake data before trusting it with real
customers. Build this in deliberately rather than leaving it to the user's own discipline:

- Establish a convention (e.g. a reserved name prefix) that marks a customer as
  practice/test data, not a real business relationship.
- Provide a single, clearly-dangerous "delete all practice data" action that removes every
  invoice, payment, and customer marked this way, while leaving any real customer/invoice
  data, product catalog, templates, and settings untouched. Require the user to confirm they
  understand what will happen, and automatically take a backup immediately before doing it
  (abort the whole operation if that backup fails, rather than deleting on top of a failed
  safety net).
- **The moment the first invoice is finalized for a customer that is *not* marked as
  practice data**, treat this as the point the business has gone live for real, and
  **permanently and irreversibly disable** the practice-data-deletion feature from then on —
  not just "until reset," but for the life of that installation. The reasoning: once real
  invoices exist, this feature's blast radius (deleting real invoices, resetting the legally
  gapless number sequence back to 1) becomes a serious, no-longer-acceptable risk, and there is
  no legitimate reason to need it again after go-live.

### 2.4 PDF generation, printing, and templates

- Produce a complete, correctly laid-out PDF for any invoice (draft or finalized) or its
  Stornorechnung, suitable for printing, saving, or emailing.
- Support at least two rendering approaches, since businesses vary in whether they already
  have pre-printed letterhead paper:
  1. **Overlay mode**: print only the variable data (customer, line items, totals, etc.) at
     user-calibrated positions onto a blank page, intended to be fed through a printer loaded
     with the business's own pre-printed letterhead stock.
  2. **Full layout mode**: draw a complete, self-contained invoice (including the business's
     own header/footer information) on plain paper, for a business with no pre-printed stock.
  A given template record's layout mode determines which is used; a business can maintain more
  than one template.
- A **template calibration tool**: let the user define exactly where each field (date,
  customer address, line-item table, totals, etc.) is drawn, in real-world units (e.g.
  millimetres), optionally against a reference photo of their actual blank paper form so they
  can visually align fields to pre-printed labels. A newly-created template needs no printer
  or physical paper on hand to be usable in full-layout mode. A field set that has proven
  sufficient: invoice number (full, without year, compact), invoice date (full, without year),
  date of supply, a small sender line above the address (for window envelopes), customer name,
  customer number, customer address, delivery address (only if set), payment terms, net
  subtotal, discount, tax amount, gross total, tax footnote (§ 19 / § 13b), bank details, and
  the line-item table. The table is placed as one block (anchor point plus row height), but
  each of its columns has its own horizontal offset, width, and alignment.
- **Multi-page invoices are required, in both modes.** An invoice whose line items do not fit
  on one page must continue on further pages — with a page counter ("Seite 1 von 2") and a
  continuation note at the bottom of each non-final page — and must never draw rows past the
  page edge or over other content. Totals, tax footnote and payment details appear once, on the
  last page. In overlay mode, every continuation page is a further sheet of the business's
  pre-printed form. (Version 1 did not state this; an implementation without pagination
  silently produces unreadable invoices once the table is long enough.)
- A document that has not yet been finalized must be visually and unmistakably marked as a
  **draft** wherever it's rendered (e.g. a watermark and a modified title), and — specifically
  for a draft invoice — must **omit** bank/payment details, so a customer cannot mistake a
  draft for a real, payable invoice and pay it prematurely.
- Provide the standard document actions: save as a file, hand off to the operating system's
  print framework, and share via the system's normal share mechanism (e.g. to attach to an
  email). Any file written to shared/external storage (e.g. a Downloads folder) should use the
  platform's modern, permission-free storage API where the OS version supports it, falling
  back to a legacy file-write approach with the corresponding legacy permission only on older
  OS versions that require it.

### 2.5 Backup and restore

This is a safety-critical feature given the "all data stays on the device" promise means there
is, by design, no other copy anywhere unless the user explicitly makes one.

- **Automatic daily backup**, running in the background without user action, writing a
  complete snapshot (database, settings, and any stored attachments such as scanned old
  invoices or template calibration photos) to a destination folder or file the user has
  picked via the OS's standard storage-access mechanism (so it can target a synced cloud
  folder like a Google Drive or OneDrive folder on the device, without the app itself ever
  talking to any cloud API directly). Skip writing a new backup if nothing has changed since
  the last successful one, to avoid needless churn. A proven cadence: a periodic background
  job roughly once every 24 hours, constrained only to "battery not low", with the operating
  system choosing the exact time; registered once and kept (not re-registered on every app
  start).
- Also keep a short rolling history of recent backups in the app's own private storage, as a
  safety net against user error, separate from (and in addition to) the user-chosen external
  destination. A proven retention: the last 5 locally, the last 10 at the external
  destination, oldest removed first.
- **Encryption by default.** The moment a user picks a backup destination, prompt immediately
  for a password and treat the backup as encrypted unless the user deliberately turns
  encryption off (with a clear warning about what that means). Use a modern authenticated
  encryption scheme with a password-derived key (e.g. AES-256-GCM with a password stretched
  through PBKDF2 or an equivalent at a strong, currently-recommended iteration count — treat
  this number as something to review against current guidance at build time, not a one-time
  decision; 600,000 PBKDF2-HMAC-SHA256 iterations matched OWASP's own published guidance as of
  2026). Enforce a sensible minimum password length (at least 10 characters). Also include an
  unencrypted, human-readable copy of the data's key facts (not the full database) alongside
  the encrypted archive, so a person can sanity-check a backup without needing the password.
- **Protect the backup password itself at rest.** If the password must be stored on-device
  (to let the automatic daily backup run unattended), encrypt it using a key held in the
  platform's own secure key storage facility, never as plain text in ordinary app preferences.
- A manual "back up now" action, and a way to share the current backup file directly (e.g.
  via the system share sheet, to attach it to an email to oneself).
- **Restoring**: before replacing anything, show the user what's in the backup (date, counts,
  last invoice number) versus what's currently on the device, and warn clearly if the device
  currently holds more finalized invoices than the backup does (which would be lost). Always
  take an automatic local safety copy of the current state immediately before restoring.
  Restoring replaces all data outright — never attempt to merge two data sets, which risks
  creating duplicate invoice numbers. The invoice-number counter must never move backward as a
  result of a restore (so a number already issued, even after restoring an older backup, is
  never reissued).
- Guard against a maliciously crafted restore file: reject one that claims an implausibly
  high key-derivation iteration count (a denial-of-service vector — tie up the device trying
  to derive a key) and reject one that would decompress to an implausibly large total size (a
  "zip bomb"), enforcing the size check incrementally while reading rather than only after
  fully decompressing the untrusted content into memory.
- Support reading backups made by older versions of the app (migrate forward automatically)
  and clearly refuse — with a message to update the app first — a backup made by a *newer*
  version than the one currently installed.

### 2.6 Settings / business master data

- The business's own identifying details used on every invoice: name, address, tax
  number/VAT ID, bank details for payment, contact details, and the Kleinunternehmer flag
  (§4.4).
- Management of the user-defined product attribute categories and their values (§2.2).
- Management of invoice templates (§2.4).
- Access to backup/restore, practice-data cleanup, and legal/informational text (terms, a
  privacy notice appropriate to an app that stores no data off-device, open-source license
  attributions if applicable, version information, a support contact).
- A number-series identifier letting more than one device used by the same business issue
  invoices concurrently without colliding (see §4.1).
- **Business data and app settings are separate [BUILT in version 3]:** "Optionen" has two tabs,
  **Betrieb** and **App**, rather than one long settings list. *Business* = everything that appears on or shapes a document (company
  details, tax data, bank details, catalog/attributes, templates, default texts and payment
  terms). *App* = everything about this device and the app itself (backup and restore, contact
  import/export, accountant export, the per-device number-series letter, practice-data cleanup,
  legal texts). The per-device series letter belongs on the app side even though the letter
  appears in invoice numbers, because it describes the device, not the business.
- **Added in version 3 [BUILT]:** App tab: start page (Home or invoice list), font ("Standard" or
  "Besonders gut lesbar", §2.17), "Dieses Gerät" (main device or second device B–F, setting the
  series letter), received e-invoices (§2.14). Betrieb tab: default payment terms, gross price
  entry, e-invoice on/off (§2.13), offer validity and default texts, price tables, attributes and
  templates.

### 2.7 Accountant/tax-advisor export

- Produce an export, for a chosen date range, summarizing issued invoices and their totals in
  a form suitable for handing to an accountant or tax advisor. (A specific accounting-software
  interchange format, if later required, is a separate, explicit requirement to scope when
  needed — do not assume one is included by default.)
- A proven shape: one ZIP containing
  - `Rechnungen.csv` — one row per invoice: number, invoice date, date of supply, status,
    customer and address, customer tax status, payment type, **net and tax as a separate column
    pair per tax rate**, gross, paid to date, open amount, date of last payment;
  - `Positionen.csv` — every line item of every included invoice;
  - `Zahlungen.csv` — every payment received within the period;
  - `Zusammenfassung.csv` — business name and tax number, period, totals per rate, gross total,
    total payments received;
  - `Liesmich.txt` — a plain-language explanation of the files;
  - a `PDF/` folder with every included invoice as a PDF, and scans of retroactively entered
    invoices under `PDF/Importiert/`.
- File conventions: semicolon-separated, UTF-8 **with** byte-order mark, German decimal comma,
  dates as `dd.MM.yyyy` — so the files open correctly in Excel or LibreOffice with German
  settings, without an import dialog.
- Inclusion rule: every invoice that is finalized **or** cancelled and whose invoice date lies
  in the period, including Stornorechnungen and retroactively entered invoices; drafts are
  always excluded. Leaving out cancellations would make the totals disagree with the number
  sequence the accountant sees.
- **Added in version 3 [BUILT]:** the PDFs in `PDF/` are e-invoices (§2.13). Received e-invoices
  whose issue date lies in the period are added unchanged under `Eingangsrechnungen/`, with an
  `Eingangsrechnungen.csv` list (date, supplier, number, invoice/credit note, amount, currency,
  due date, "paid" reminder flag, format, file name). The ZIP can be shared (e.g. by e-mail) or
  saved; each hand-over is recorded in the export log (§2.15).
- **[TARGET]** completeness check, hand-over assistant and DATEV format (§8.1 T5–T7).

### 2.8 Home (start screen) [BUILT]

The first navigation entry and, by default, the screen the app opens on. It answers "what is the
state today and what do I have to do", nothing more.

- **Header:** business name, today's date, the next invoice number that would be assigned.
- **Quick actions:** new invoice; record a payment (pick an open invoice first); new customer;
  new offer; new order.
- **"To Do"**, each line opening the record it is about:
  - backup not set up, or the last backup failed (shown first, as a warning);
  - overdue invoices with their total, each showing which reminder stage is due or running (§2.12);
  - unfinished drafts;
  - orders confirmed but not yet delivered;
  - offers that expire within 7 days.
- **"Dieses Jahr" (this year):** turnover of all issued invoices this calendar year, paid or not,
  and the amount still open.
- **Kleinunternehmer card** (§2.16).
- **Empty install:** a short "So fangen Sie an" (how to start) block and an offer to load sample
  data (§2.18).
- **Boundary:** Home shows the current state of this device only. History, trends, comparisons,
  charts and cross-device views belong to the planned "Auswertungen" (reporting) module (§8.2).
  Home may say that this module is in development.
- **Start page setting:** the user can choose Home or the invoice list as the start page (§2.6).

### 2.9 Lists: sorting and filtering [BUILT]

Every list screen offers a sort control (field plus ascending/descending). The invoice list also
offers filters. The user's choice is remembered per list.

| List | Filters | Sort by |
|---|---|---|
| Invoices | All, Open, Overdue, Paid, Drafts, Cancelled, Imported — each with its count | Date, number, customer, amount, open amount |
| Customers | — | Name, customer number, city |
| Offers, orders | — | Date, customer |
| Catalogue (services & extra charges) | — | Name, price |

A **filter** narrows which rows show; a **sort** only changes their order. Keep the two concepts
separate, but use one shared, reusable control rather than a bespoke one per screen. The history
per customer stays in the customer view (§2.1); it is not a filter of the invoice list.

### 2.10 Offers (Angebote) [BUILT]

- **Lifecycle:** draft → finished (numbered) → accepted / rejected, or expired once its validity
  date passes. Only drafts are editable or deletable. "Expired" is derived from the date, not
  stored. An accepted or rejected decision can be undone.
- **Numbering:** own series `AN-YYYY-NNN`, assigned when the offer is **finished**, not when it is
  created, so abandoned drafts leave no gaps. It follows the device series letter like invoices
  (`AN-2027-B-001`).
- **Validity:** default 30 days after the offer date (setting), editable per offer. When a draft
  is finished on a later day, the validity keeps the same distance to the new date.
- **Content:** customer, optional delivery address, line items from the catalogue or free (same
  line editor as invoices, including net/gross entry), intro and closing text (defaults from
  settings), internal notes.
- **Convert to invoice:** one action creates a draft invoice with the same customer, address and
  lines and marks the offer accepted. Converting twice returns the same invoice. A rejected offer
  cannot be converted. Offers do not depend on orders, so businesses without deliveries can use
  them.
- **Duplicate as new offer:** copies customer, texts, address and lines into a new draft with
  today's date and the default validity; no number, decision or invoice link.
- **PDF:** title "Angebot AN-…", "gültig bis" (valid until), intro, lines, totals, closing text,
  § 19 or § 13b note as for invoices, tax number in the footer, **no bank details and no payment
  request**. A draft prints as "Angebotsentwurf – kein gültiges Angebot" with the ENTWURF
  watermark. Actions: print, share (customer e-mail pre-filled), save to Downloads.
- **§ 19 status** is frozen when the offer is finished (0.9.3), like invoices.
- **Known limit of the reference app:** single page, at most 30 lines; finishing a longer offer is
  refused (see §9.4).

### 2.11 Orders and deliveries (Aufträge & Lieferungen) [BUILT]

- **Stages:** three independent stage dates — confirmed, on the way, delivered — plus cancelled.
  Any subset can be set at once (an order entered after delivery sets all three). The displayed
  status (Offen / Bestätigt / Unterwegs / Geliefert / Storniert) is **derived** from the dates,
  never stored.
- **Invoice link:** the first time an order is confirmed, a **draft invoice is created
  automatically** (customer, delivery address, notes, lines) and linked to the order. From then
  on it is an ordinary draft. The invoice amount is never updated from the order afterwards.
  - **The order is fixed** ("festgeschrieben", 0.9.4) once confirmed, once a delivery note was
    produced, or once cancelled: its content can no longer change, so invoice and delivery note always
    match what the business sees. Confirming asks first. The only way to change a fixed order is
    "cancel and copy": the order is cancelled and kept, its draft invoice is deleted (an issued invoice
    stays and must be cancelled with a Storno), and an editable copy opens.
- **Numbering:** orders have **no** number series (decided). An order is identified by customer
  and date.
- **Delivery note (Lieferschein), customer version:**
  - Created from an order; the order is saved first.
  - Lines with quantities and units, notes and the delivery address; **no prices**.
  - A signature block for the recipient.
  - Number `LS-YYYY-NNN` (with the device series letter like invoices), gap-free per year, assigned
    when the first delivery note of an order is produced and kept on reprint (0.9.3).
  - Actions: print or share.
- **[TARGET]** internal variant (driver/tour list), see §8.1.

### 2.12 Dunning (Mahnwesen) [BUILT, basic]

- **Stages:** Zahlungserinnerung (payment reminder) → 1. Mahnung → 2. Mahnung. At most three
  letters per invoice.
- **Available** only for issued invoices that are not fully paid, not retroactively imported and
  not Stornorechnungen. Creating a letter before the due date is allowed, but the screen says it
  is unusual.
- **Per letter:**
  - a new payment deadline (default 10 days);
  - an optional fee (default 0 €, hint: "only actual costs, e.g. postage; usually none for the
    first reminder");
  - the open amount on that day, stored with the letter as printed.
- **No default-interest calculation and no § 288 Abs. 5 BGB 40 € flat fee** (decided; flagged for
  legal review).
- **Letter:** own A4 layout using the invoice's **frozen** customer and issuer data. The wording
  escalates by stage, and later letters quote the dates of earlier ones. A letter can be shared
  again at any time. Letters are deleted together with their invoice (which only happens to
  drafts or practice data).
- **Home** shows the due or running stage next to each overdue invoice; no separate to-do group
  (no duplicate lines).
- **[TARGET]** payment matching from bank statements, interest calculation (optional), see §8.

### 2.13 Issuing e-invoices (ZUGFeRD / XRechnung) [BUILT]

**What leaves the device:** every issued invoice (not drafts, not imported old invoices) that is
shared, saved, e-mailed or put into the tax-advisor export is an e-invoice. Printing on paper is
unchanged. A business setting (default **on**) switches this off.

- **Container:** a **PDF/A-3b** file with the invoice's structured data embedded as an XML
  attachment, following **ZUGFeRD 2.x / Factur-X**. The requirements:
  - embedded file name `factur-x.xml` (or `xrechnung.xml` for the XRechnung profile);
  - attachment relationship "Alternative";
  - XMP metadata with the PDF/A identification and the Factur-X extension schema;
  - an sRGB output intent.
- **Data:** UN/CEFACT **CII** (D16B) following **EN 16931**.
  - Profile EN 16931 by default.
  - Profile **XRechnung 3.0** when the customer has a **Leitweg-ID**, a customer field shown for
    domestic business customers. The Leitweg-ID is written as BuyerReference.
- **Mapping rules (MUST):**
  - Kleinunternehmer → VAT category **E**, 0 %, with the exemption reason "Kleinunternehmer gemäß
    § 19 UStG". 19 % / 7 % → category **S**.
  - § 4 tax-free → **E**.
  - § 13b → **AE** with VATEX-EU-AE.
  - The whole-invoice discount → document-level allowances per tax category, computed exactly
    like the printed totals (§4.12), so XML and print agree to the cent.
  - Units → UN/ECE Recommendation 20 codes (Ster / Raummeter / m³ → MTQ, Stück → H87, Stunde →
    HUR, pauschal → LS, unknown → C62).
  - Cash on delivery → payment means 10 with the full amount prepaid.
  - Stornorechnung → document type 384 with negative quantities and a reference to the cancelled
    invoice.
  - **Rule BR-CO-26:** a seller without a VAT ID (typical for Kleinunternehmer) must still carry a
    seller identifier; write the tax number as seller ID. Otherwise the XML is invalid.
- **Pure XML on request:** the invoice preview menu offers "XRechnung (XML)" or "E-Rechnung
  (XML)" share and save. Public-authority portals accept XML, not PDF.
- **Missing-field check:** the preview lists, in plain German, everything the e-invoice needs but
  does not have:
  - own tax number or VAT ID, complete addresses, IBAN;
  - for § 13b, both VAT IDs;
  - for XRechnung additionally the customer's e-mail (BT-49) and the seller's contact name, phone
    and e-mail (BT-41 to BT-43).
  The check warns; it does not block, since the paper invoice is still valid.
- **Failure:** if the e-invoice cannot be produced, the plain PDF goes out and a message says so.
  Sharing must never break because of the e-invoice.
- **Validation (MUST, automated):**
  - every scenario (Kleinunternehmer, 19/7 % with discount, cash, Storno, XRechnung in PDF,
    XRechnung as pure XML) passes:
    - veraPDF (PDF/A-3b);
    - XML schema;
    - EN 16931 schematron;
    - the KoSIT XRechnung rules;
  - with **0 errors and 0 warnings**.
  - The reference app does this with the open-source Mustang validator in its test suite.
- **[TARGET]** an e-invoice produced on a real device validated once with the same tools (open
  in the reference app; §9.4).

### 2.14 Receiving and viewing e-invoices [BUILT]

Since 01.01.2025 every German business, Kleinunternehmer included, must be able to receive B2B
e-invoices. A plain e-mail inbox technically meets the duty, but a non-technical user cannot read
raw XML. This feature closes that gap without any network access.

- **Entry:** Optionen → App → "Empfangene E-Rechnungen": a list plus a "+" button that opens the
  system file picker for PDF and XML.
- **Reading:**
  - A PDF is searched for an embedded XML (`factur-x.xml`, `zugferd-invoice.xml`,
    `xrechnung.xml`, else any `.xml` attachment).
  - Otherwise the file is read as XML.
  - The syntax is detected by root element: **CII** (`CrossIndustryInvoice`) or **UBL**
    (`Invoice`, `CreditNote`).
  - Parsing is namespace-agnostic, and DOCTYPE declarations are refused (XXE protection).
- **Rejected with a clear German message, nothing stored:**
  - a plain PDF without data ("normale PDF-Rechnung");
  - ZUGFeRD 1.0 (`CrossIndustryDocument`, pre-2017; not supported, says so);
  - XML that is not an invoice;
  - broken XML;
  - a duplicate (same seller, number and date), which opens the stored invoice instead.
- **Storage:** the **original file unchanged** in app storage, so it is part of every backup (GoBD:
  the e-invoice itself is the original). The database holds only list data:
  - seller, number, dates, total, currency, syntax and source;
  - a credit-note flag and a "paid" flag.
  The detail view parses the file again each time.
- **Detail view in plain German:**
  - sender and recipient with tax IDs;
  - invoice data (number, dates, buyer reference, format);
  - lines (quantity with a readable unit, net price, VAT rate);
  - amounts (net, VAT per category including exemption text, total, prepaid, due);
  - payment details (IBAN in blocks of four, BIC, account holder, reference, terms) and notes;
  - "Original teilen" (share the original file).
- **Paid checkbox:** only a reminder for the user, no booking.
- **Delete:** warns while the retention period runs (31.12. of the invoice year + 8 years, §4.9).
- **Tax-advisor export:** received invoices whose issue date lies in the period are included
  (§2.7).
- **Known limits (decided for now):**
  - no "open with" from the mail app yet ([TARGET] §8.1);
  - no EN 16931 validation of received files;
  - no rendering of the official XRechnung stylesheet.

### 2.15 Export log [BUILT]

An emergency and forensic tool. It is **deliberately hidden** three levels deep (Optionen → App →
Datensicherung → small link at the very bottom "Export-Protokoll (für Notfälle)"), so it does not
confuse everyday users.

- **Append-only text file** in app storage. One line per event:
  - time, action and detail;
  - SHA-256 of the file content (or "–");
  - a **chain hash**: the first 16 hex digits of SHA-256 over the previous line's chain value plus
    this line.
- **What is logged:**
  - every file the app hands out: invoice, offer, delivery-note and reminder PDFs, e-invoice XML,
    print jobs, the tax-advisor ZIP, vCard, the support copy, readable JSON;
  - every backup run (with the hash of the backup file) and every restore;
  - every received e-invoice added or deleted;
  - deletion of practice data.
- **Wording is honest:** "zum Teilen" (handed to the share sheet) says the file was offered.
  Whether the user then really sent it cannot be known offline.
- **Verification:** the screen shows "Protokoll vollständig und unverändert (n Einträge)" in green,
  or in red the first line where the chain breaks (a line was edited or deleted).
- **Tamper-evident, not tamper-proof:** someone with root access could rewrite the whole file.
  Do not market it as tamper-proof or as a GoBD certification.
- **Backup:** the log is included in backups but **never replaced by a restore**. The restore skips
  it and appends a "Wiederherstellung" line, so history before the restore survives.
- **Share:** the log can be shared as a `.txt` file.
- Logging must never break an export: any logging error is swallowed.

### 2.16 Kleinunternehmer limit counter [BUILT]

- Net turnover per calendar year from all non-draft invoices, including retroactively imported
  ones, with Stornorechnungen offsetting their originals.
- Compared against **25,000 €** (prior-year limit for staying Kleinunternehmer next year) and
  **100,000 €** (current-year limit; exceeding it ends the status immediately), per § 19 UStG as
  amended from 2025. Treat both as named constants to recheck.
- Shown as a card on Home and in the tax settings. On the invoice list it appears only from 80 % of
  the limit, or if last year exceeded 25,000 €.
- The card says it **counts only what is in the app**.
- **Projection** (optional, off by default, remembered): turnover so far ÷ day of year × days in
  the year. Hidden in the first 14 days of the year and labelled as a rough estimate that ignores
  seasons.

### 2.17 Appearance and accessibility [BUILT]

- **Standing rule (MUST): ease of use and legibility override any style guide.** Every deviation
  from the brand guide for that reason is documented (guide rule, what the app does instead, why).
- **Design system "Nordlicht II":**
  - light ground Snow `#F5F6F8`, white cards, Midnight text `#101A33`;
  - accent `#C2412F` for active state and links;
  - primary buttons `#E85A4A` with **dark text** (never white);
  - status colours success `#2B7449`, warning `#8A5A12`, danger `#A8322A`, plus an info blue
    `#1F5F94`.
  - **A status is always colour + icon + word**, never colour alone.
  - Module colours are muted (navigation markers only).
  - Fonts DM Sans / DM Mono, bundled offline.
- **Dark mode follows the device setting.** Every token has a dark variant.
- **Font option** "Besonders gut lesbar": Atkinson Hyperlegible for the whole app. PDFs are not
  affected.
- **Android text size is followed fully**, with three exceptions so text does not break
  mid-word:
  - title bars cap the scale at 1.2×;
  - navigation labels cap at 1.0×;
  - labelled title-bar actions become icon-only (the word stays as the accessibility description)
    when the bar is too narrow.
- **Documents stay neutral:** invoice, offer, reminder and delivery-note PDFs do not use the app
  brand. [TARGET] user logo and accent colour on PDFs (§8.1).
- Contrast: text at least 4.5:1, large text and icons at least 3:1, in both themes.

### 2.18 Sample data and support copy [BUILT]

- **Sample data:** on an empty install that has not gone live yet, "Beispieldaten laden" adds three
  TEST customers and two draft invoices, so a new user can try every function. They count as
  practice data (§2.3.7).
- **Anonymised support copy** (Optionen → App → Datensicherung): a backup-format file,
  unencrypted, with personal data removed:
  - customer names → "Kunde <id>";
  - addresses, phone, e-mail, VAT IDs, notes, delivery addresses and payment notes cleared;
  - invoice snapshots and photos removed;
  - own business, bank and tax data replaced.
  Products, amounts, numbers and dates are kept. The database is vacuumed with secure delete, so
  old text does not survive in free pages (verified by inspecting raw bytes). The screen says that
  text typed into free line items stays.

### 2.19 First start and in-app legal texts [BUILT]

- On first start, a welcome text says the data stays on the device and the user is responsible
  for it. Three confirmations must be ticked before the app can be used:
  1. use only for business or self-employed work (Unternehmer, § 14 BGB);
  2. the terms of use, including the limitation of liability, have been read and accepted;
  3. the user is responsible for invoice content and tax correctness, legal retention, data
     protection towards their customers, device security and regular backups; the app does not
     replace tax or legal advice.
- The texts carry a **version number**. A new version asks every user to confirm again; the
  consent date and version are stored.
- Optionen → App → "Rechtliches & Über die App": terms of use, privacy notice, open-source
  licences (fonts included), keyboard shortcuts, version, support contact.
- The reference app's texts are **working drafts pending lawyer review** and are marked as such
  in the app ([TARGET] final texts, §8.1).

---

## 3. Data Model (conceptual)

This section describes the **concepts and their relationships**, not a specific database
schema or technology. Any relational or document store capable of enforcing the relationships
and constraints below is suitable; Android's built-in SQLite (via whatever persistence layer
the team prefers) is a reasonable default choice for a single-device, offline-first app of
this size, but is not mandated.

- **Customer** — see §2.1's fields. One customer has many invoices.
- **Product** — see §2.2's fields, plus its attribute-value assignments against the
  attribute-category system below. One product may appear as the source of many invoice line
  items (informationally only — see §2.3.2's note on never re-reading catalog price later).
- **AttributeCategory** — a user-defined axis of product variation (e.g. "wood type"), with a
  declared value type (single-choice from a list, free-form number, or free-form text) and a
  display order.
- **AttributeOption** — one selectable value within a single-choice AttributeCategory (e.g.
  "Buche" within "wood type").
- **Unit** — a user-manageable unit of measurement, usable by any product.
- **PriceMatrixConfiguration** (if the matrix UI from §2.2 is built) — which 1–3
  AttributeCategories form a given matrix, in what order, and which Unit applies; this is
  configuration data, not a duplicate of the underlying Products/attribute data.
- **InvoiceTemplate** — see §2.4's fields: layout mode, calibrated field positions, optional
  reference photo.
- **Invoice** — see §2.3's fields: customer reference, template reference, status, dates,
  number (once finalized), discount, delivery-address override, payment terms/installment
  plan, the frozen customer/business snapshot (once finalized, see §2.3.3), a flag and
  original-number/attachment fields for a retroactively-entered pre-app invoice (§2.3.6), and
  a self-reference marking which invoice a Stornorechnung cancels (§2.3.5).
- **InvoiceLineItem** — belongs to exactly one Invoice: description, quantity, unit, net
  price, tax rate, an attribute-value snapshot (so a later catalog change doesn't alter
  history), and an optional, purely informational reference to the Product it came from.
- **Payment** — belongs to exactly one Invoice: amount, date, optional note. Many payments may
  exist per invoice (partial/installment payments); none are ever edited after entry, only
  added or removed.

**Added in version 3:**

- **PriceTable** — replaces the single price-matrix configuration: name, unit, tax rate, 1–3
  AttributeCategories (each category in at most one table).
- **Offer / OfferLineItem** — like Invoice/InvoiceLineItem: customer, dates (offer date, valid
  until), own number (once finished), status decision (accepted/rejected), intro/closing texts,
  delivery address, notes, link to the invoice created from it.
- **Order / OrderLineItem** — customer, order date, delivery address, notes, three stage dates
  (confirmed, on the way, delivered) plus cancelled, link to the auto-created invoice, and a
  snapshot of the order at invoice creation (for the change note).
- **Reminder** — belongs to one Invoice: stage (1–3), date, new deadline, fee, open amount as
  printed. Deleted with its invoice.
- **ReceivedInvoice** — list data of a received e-invoice (seller, number, issue and due date,
  total, currency, syntax, source PDF/XML, credit-note flag, paid flag) plus the stored original
  file's name. The original file is the source of truth.
- **Customer.buyerReference** — the Leitweg-ID for public-authority customers.
- **Export log** — an append-only file, not a database table (§2.15).
- **UI preferences** — remembered sort/filter per list, start page, font, one-time tips; app
  settings, not business data.

**Integrity rules that matter beyond "the fields exist":**

- A finalized Invoice's core legal content (number, date, line items as issued, the frozen
  snapshot) must never change. Model this so that an accidental or buggy write genuinely
  cannot succeed, not merely so that the normal UI doesn't offer a way to try.
- Deleting a Customer that still has any Invoice (or similar) referencing it must be
  prevented at the data layer, not just by a UI guard, as outlined in §2.3.7's practice-data
  deletion requirement (which specifically re-checks this before deleting a customer).
- A product's or line item's attribute value points at an AttributeOption. If that link is not
  a real database relationship (e.g. it lives inside a serialized field), the data layer cannot
  protect it, so the usage check before deleting an option or category (§2.2) is the only
  safeguard and must not be skipped by any code path.
- Every write that must be all-or-nothing (saving an invoice with its line items; practice-data
  deletion's backup-then-delete sequence) should be implemented as an actual atomic transaction,
  not a sequence of independent writes that could leave inconsistent data if interrupted midway.

---

## 4. Business Rules & Legal/Compliance Requirements

Each rule below states what must happen and why. Treat the "why" as context for judgment on
edge cases this document doesn't explicitly anticipate, not as optional color.

### 4.1 Invoice numbering

**What:** Each finalized invoice gets a number of the form `YYYY-NNN` (year, then a
zero-padded running number, at least 3 digits), computed as one more than the highest number
already issued in that calendar year (never simply "last invoice's number + 1," so that
reissuing after a restore or on a second device cannot skip or collide — always derive it from
the actual maximum on record). The sequence restarts at 1 every January. A persisted floor
value prevents a restored backup from ever causing a previously-issued number to be reissued.
If the business runs more than one device concurrently, each additional device uses its own
letter suffix (e.g. `2027-B-001`) so two devices can never independently issue the same number
to two different invoices.

**Why:** § 14 Abs. 4 Nr. 4 UStG requires a unique, consecutive invoice number. In practice, tax
authorities also expect the sequence to be *gapless* within a given numbering scheme — an
auditor seeing a jump from 2027-014 to 2027-017 reasonably asks where 015/016 went. This is why
cancellation (§2.3.5) must issue a new document rather than ever deleting or skipping a number.

### 4.2 Finalized-invoice immutability

**What:** see §2.3.1 and §3's integrity rules.

**Why:** Same statutory basis as above — a legally issued invoice is a fixed historical
document; "editing" one after the fact isn't a correction, it's falsifying a legal record.
**GoBD** (the German principles for proper bookkeeping and record-keeping, "Grundsätze zur
ordnungsmäßigen Führung und Aufbewahrung von Büchern") specifically requires that issued
business documents remain reproducible exactly as issued — which is also why §2.3.3's
snapshot-at-finalization requirement exists: without it, a later address correction would
silently rewrite what an already-issued invoice displays on reprint, which fails this
requirement even though the invoice's own database row technically "didn't change."

### 4.3 Mandatory invoice content

**What:** see §2.3.3's pre-finalization checklist.

**Why:** § 14 Abs. 4 UStG lists the mandatory elements of a German invoice (issuer's full
name/address, recipient's full name/address, tax number or VAT ID, invoice number, date, etc.)
— an invoice missing any of these is not a valid tax invoice. Refusing to finalize rather than
allowing an invalid invoice to be issued is a deliberate choice: it's far better for the user
to be stopped with a clear "you're missing X" than to discover months later that a batch of
issued invoices don't legally qualify.

### 4.4 Kleinunternehmer (§ 19 UStG)

**What:** A business-wide setting. When enabled, invoices must show no VAT line and must
instead carry a footnote citing § 19 Abs. 1 UStG (no VAT is charged because of this
exemption); per-line tax-rate selection becomes moot (net equals gross) and should not be
presented as a meaningful choice to the user in that state. As established in §2.3.3, this
setting is snapshotted per-invoice at finalization time.

**Why:** § 19 UStG lets a sufficiently small business opt out of charging VAT at all, in
exchange for also not being able to reclaim input VAT. An invoice from such a business that
nonetheless shows a VAT breakdown is simply wrong, so the app must actively suppress it rather
than merely defaulting the rate to zero (which could still *look* like a VAT invoice format).

### 4.5 Customer numbering

**What:** see §2.1 and §2.3.3. A customer number is suggested automatically (a simple
incrementing scheme, e.g. starting at 10001, with a low reserved number such as 10000
available for an anonymous/walk-in "cash sale" customer is a reasonable convention) but only
strictly *required* at the point of finalizing an invoice to that customer, not at the point
of creating the customer record.

**Why:** Not itself a hard legal requirement in all cases, but customer numbers are
conventional German invoicing practice and commonly expected by accountants/bookkeeping
software on the receiving end; deferring the requirement to finalize-time (rather than
customer-creation-time) avoids forcing the user through an extra decision before they're ready
to commit to it, while still ensuring it's never missing on an actual invoice.

**Walk-in / cash sale — clarified in version 2.** Reserving 10000 is a numbering convention
only. It does not by itself make an invoice without a customer address valid: the address
check in §2.3.3 still applies. A business that sells to walk-in customers either keeps one
customer record "Barverkauf" with a placeholder address of its own, or the app supports the
**Kleinbetragsrechnung** (optional, recommended): under § 33 UStDV an invoice up to **250 €
gross** needs only the issuer's full name and address, the date of issue, quantity and type of
goods or service, the gross amount and the tax rate (or the § 19 note). Recipient name and
address, invoice number and tax number are not legally required — numbering it in the normal
series anyway is still advisable, so the sequence stays gapless. If built, the
app should offer it only below the threshold, cite § 33 UStDV on the document, and treat the
threshold as a named constant to recheck, like the retention period in §4.9.

### 4.6 Customer tax status and reverse charge

**What:** A customer's tax status (domestic private individual, domestic business, EU business
subject to the reverse-charge mechanism, EU private individual, non-EU) should drive which tax
treatment is offered/defaulted for invoices to them, including support for the § 13b UStG
reverse-charge case (zero German VAT shown, with the corresponding legal notation, because the
recipient business self-assesses VAT in their own country).

**Why:** Cross-border B2B VAT treatment within the EU follows the destination-country
reverse-charge principle; getting this wrong is a common and costly compliance mistake for a
small business that occasionally sells across a border without realizing the rules differ.

### 4.7 Tax-relevance override — removed in version 2

Version 1 described a per-customer/per-invoice flag marking an invoice as "not tax relevant".
No confirmed real-world need for it was found, and a flag that lets an issued invoice drop out
of tax reporting invites misuse and accountant confusion. **Do not build it.** (The matching
customer field has been removed from §2.1.)

### 4.8 Input validation

**What:** Hard-block saving on clearly structurally-invalid data: a postal code that is
**present but** doesn't match the selected country's known format, an IBAN that fails its
checksum (mod-97) check, a
VAT ID that doesn't match its country's known format, a duplicate customer number. Only
*warn*, without blocking, on data that's syntactically plausible but unverifiable from the
device alone: an email address, a phone number, a missing (but not malformed) postal code.
Phone numbers should be normalized to international format (e.g. a German national-format
number typed as "0123 456789" stored/displayed as "+49 123 456789").

**Why:** The hard-block cases are genuinely, structurally wrong data that would cause real
downstream problems (an invalid IBAN simply cannot be paid to); the soft-warn cases might be
correct even though the app can't verify them, so blocking would only frustrate a user who
typed something unusual but true.

### 4.9 Retention period for business records

**What:** see §2.3.6's deletion guard. Treat the retention period as roughly **8 years** as of
this document's writing, but note explicitly in the implementation (a comment, a constant with
a clear name) that this figure should be reconfirmed against current German tax code before
relying on it — it was shortened from 10 years to 8 by the "Vierte
Bürokratieentlastungsgesetz" (fourth bureaucracy-relief act), and is exactly the kind of figure
that can change again.

**Why:** § 147 Abs. 3 AO (Abgabenordnung, the German fiscal code) sets the statutory retention
period for business records including invoices; the clock technically starts at the end of the
calendar year of the last relevant entry, not the document's own date — a conservative
implementation can simply add one extra year to the raw figure when deciding whether to warn,
to stay safely inside the true legal window without needing to model that nuance precisely.

### 4.10 Security and privacy posture

**What**, beyond what's already covered under backup (§2.5):

- Request no device permission the app does not have an immediate, user-initiated need for at
  that exact moment (contacts only when importing a contact; no camera permission at all if
  photo capture is implemented via handing off to the system camera app rather than direct
  camera-hardware access — see §2.3.6).
- Keep any temporary file created solely to support sharing/exporting (e.g. a backup copy
  staged for the share sheet) in a cache location the app clears on every cold start, rather
  than letting such temporary copies of potentially sensitive data accumulate indefinitely.
- Exclude the app's backup-destination configuration and stored backup password specifically
  from whatever platform-level automatic app-data backup/device-transfer mechanism exists
  (distinct from this app's own backup feature in §2.5) — a folder permission and a password
  are both meaningless, or actively wrong, on a different physical device.
- Consider (as a product decision, not an absolute requirement, since it trades against the
  user's own ability to screenshot their own data for support purposes) marking the app's
  windows as excluded from the OS's recent-apps thumbnail and from screenshot/screen-recording
  capture, given customer names, addresses, and invoice amounts are visible on nearly every
  screen. If adopted, this should probably be confirmed as a deliberate choice at each stage of
  the product's life (a testing phase, where testers need to screenshot bugs, is a legitimate
  reason to leave it off temporarily) rather than assumed on from day one.
- Never place real customer data into anything checked into source control, used in automated
  tests, or appearing in any screenshot produced for documentation/marketing purposes — use
  obviously-fake placeholder data (a clearly fictitious name/address) throughout.

**Why:** The core product promise (§1.2) is specifically about *not* leaking this business's
customer data; every point above is a concrete way that promise could otherwise be quietly
broken even while the big-picture "no cloud, no account" claim remains technically true.

### 4.11 Fixed legal texts on the document (new in version 2)

**What:** These texts are generated by the app from the invoice's data. They are not
user-editable, so they cannot be accidentally reworded into something legally wrong.

| Situation | Exact text |
|---|---|
| Kleinunternehmer | Gemäß § 19 Abs. 1 UStG wird keine Umsatzsteuer berechnet. |
| Reverse charge (line rate label) | 0% – Steuerschuldnerschaft des Leistungsempfängers (§13b UStG) |
| Reverse charge (note on the document) | Steuerschuldnerschaft des Leistungsempfängers (§13b UStG). |
| Date of supply = invoice date | Rechnungsdatum entspricht dem Leistungsdatum. |
| Date of supply ≠ invoice date | Leistungsdatum: `<date>` |
| Transfer, due on or before invoice date | Zahlbar sofort per Überweisung ohne Abzug. |
| Transfer, due later | Zahlbar per Überweisung bis zum `<date>` ohne Abzug. |
| Cash | Rechnungsbetrag ist in bar zu entrichten. |
| Payment terms "immediately" (v3) | Zahlbar sofort ohne Abzug. |
| Payment terms "on receipt" (v3) | Zahlbar nach Erhalt der Rechnung ohne Abzug. |
| Payment terms "cash on delivery" (v3) | Betrag bar erhalten. |
| Offer draft (v3) | Angebotsentwurf – kein gültiges Angebot |
| Offer validity (v3) | Gültig bis `<date>` |
| Stornorechnung reference | Storno zur Rechnung Nr. `<number>` vom `<date>`. |
| Draft — title | Rechnungsentwurf |
| Draft — heading | Rechnungsentwurf – keine gültige Rechnung |
| Draft — watermark across the page | ENTWURF |

An optional, user-editable intro sentence above the table and a closing text below it are fine
as a business setting, as long as they can never replace or hide any text in this table.

**Why:** § 14 Abs. 4 UStG and § 19 / § 13b UStG require specific statements; letting a user
edit them freely is the easiest way to produce an invalid invoice without noticing.

### 4.12 Rounding (new in version 2)

**What:** Use exact decimal arithmetic (never binary floating point for money). Round each
line's net amount to 2 decimals, half-up. Sum the line nets **per tax rate**. Apply any
whole-invoice discount to each per-rate subtotal and round that again to 2 decimals. Compute
the tax on that rounded, discounted per-rate subtotal and round it to 2 decimals. Gross =
sum of per-rate nets plus sum of per-rate taxes. Never do one single global rounding at the end
instead.

**Why:** This matches how a German tax advisor checks an invoice (tax per rate, shown per
rate), and it guarantees the printed per-rate figures add up exactly to the printed total — a
cent difference between them is the most common complaint about invoicing software.

---

## 5. UI/UX Requirements

- **Language**: all user-facing text in German, using the formal "Sie" form of address, in
  plain, non-technical language (avoid jargon the target user wouldn't recognize from their
  own paper-based bookkeeping habits).
- **Navigation structure**: a small number of top-level sections (version 3: see the list of eight areas below; v2 scope was invoices,
  customers, products/prices, templates, settings). On a wide/tablet-sized screen, present a
  persistent navigation element (e.g. a side rail) alongside a list-and-detail two-pane layout
  so a selected item's detail shows beside its list rather than replacing it; on a narrow/phone
  screen, fall back to a bottom navigation bar and single-pane, full-screen navigation between
  screens.
- **Keyboard-first interaction** must be a genuinely supported input mode, not merely
  "possible": Tab/Enter moves focus to the next logical field, Shift+Tab/an up-arrow moves to
  the previous one, a clearly visible focus indicator (e.g. a distinct-colored outline) shows
  which control currently has keyboard focus, numeric fields should select their existing
  content on focus (so typing a digit replaces rather than appends to a placeholder/default
  value), dropdown/selection controls should open and navigate via the keyboard (not require a
  pointer/touch), and a small set of global keyboard shortcuts for the most common actions
  (save, new record, search, escape/back) should be available throughout.
- **Large touch targets** and forgiving tap areas, consistent with a non-technical user who
  may not have fine touch precision or familiarity with small UI conventions.
- **Clear, specific error messages** — per §4.3 and §4.8, an error should name exactly what's
  wrong and, where relevant, where to go fix it (e.g. "missing the business's own tax number —
  enter it under Settings"), not a generic "something went wrong."

**Added in version 3 [BUILT]:**

- **Navigation areas:** Home, Rechnungen, Angebote, Aufträge, Kunden, Artikel & Leistungen,
  Vordrucke, Optionen. The tablet rail shows all eight. The phone bottom bar shows at most five:
  Home, Rechnungen, Kunden, Aufträge, plus "Mehr" (a sheet with the rest; "Mehr" is highlighted
  while one of those is open).
- **Every dialog must work at phone width** (a dialog with a text field once froze below 600 dp;
  dialogs now size themselves to 92 % of the width, max 560 dp).
- **Sorting and filtering** on every list (§2.9); **visual design and accessibility** (§2.17).
- **Documents can be zoomed** (pinch and double-tap) in the invoice preview and on imported scans.

---

## 6. Non-Functional Requirements

- **Offline-first**: the app must be fully functional with the device in airplane mode,
  indefinitely — this is not "works offline as a fallback," it is the only mode the app has.
- **Data durability over time**: this app's data model will need to evolve (new fields, new
  entities) across versions while never losing or corrupting a user's existing data on
  upgrade. Whatever persistence approach is chosen must support versioned, tested migrations
  of the on-device data format, including automated tests that exercise every historical
  version-to-version migration path, not just the current schema in isolation.
- **Performance**: this is a small-business dataset (hundreds to low thousands of invoices/
  customers over years of use, not web-scale) — correctness and responsiveness for that scale
  matter far more than horizontal scalability.
- **Testability**: favor an architecture that allows the bulk of business-logic and even
  UI-flow testing to run fast, automatically, without requiring a physical device or emulator
  for every test run, so a large test suite stays practical to run on every change.
- **Build reproducibility and delivery hygiene**: every build handed to a stakeholder or
  tester should be unambiguously identifiable (an incrementing internal build number distinct
  from the human-readable version label, bumped on literally every build that goes to anyone,
  with no exceptions) — this sounds like process rather than a product requirement, but its
  absence has caused real confusion on this project before (two different builds mistakenly
  sharing one version label, with no way to tell which was which) and is worth stating
  explicitly as a delivery discipline from day one of the new project.
- **Real-device verification before any release** (new in version 2). Fast automated tests on
  a desktop JVM cannot prove everything: real PDF output (open it in at least two phone PDF
  viewers), printing on a real printer onto the real pre-printed form (measure the offset in
  millimetres), the platform's secure key storage, edge-to-edge/system-bar layout on the
  current Android version, a Bluetooth keyboard on a real tablet, and **every dialog at phone
  width** (a narrow screen can expose layout loops that never occur on a tablet). Treat this as
  a written checklist, run on at least one phone and one tablet, for every build that goes to a
  real user.

---

## 7. Explicitly Out of Scope (for this specification)

Stated explicitly so a reader doesn't wonder whether an omission is accidental. **Changed in
version 3:** e-invoicing (send and receive), dunning (basic), offers, orders and customer delivery
notes are now in scope (§2.10–§2.14).

- Point-of-sale / cash-register / till functionality and the German fiscal cash-register
  security requirement (**TSE / Kassensicherungsverordnung**). If a business sells over the
  counter, it uses a certified till; the app may import its totals later, but is not a till.
- Multi-user accounts, cloud sync, or any server-side component operated by the vendor. Sharing
  between devices of one business is a planned module that must work without a vendor cloud
  (§8.2).
- Payroll, full double-entry bookkeeping, VAT return filing (ELSTER). The app hands data to the
  tax advisor; it does not replace their software.
- Sending e-invoices over a network (Peppol, e-mail sending from inside the app). Files go out
  through the system share sheet. Peppol is an optional, separately consented future component
  at most (§8.3).
- Everything listed in §8 is target state, not part of the [BUILT] requirement set.

---

## 8. Target State of the Final App [TARGET]

Everything here is **not** in the reference app 0.9.2 but belongs to the final product. Status:
**decided** = agreed to build; **open** = wanted in principle, details or timing undecided;
**idea** = recorded strategy idea, not yet backlog. A rebuild may implement any of these and gets
credit for it in §9.

### 8.1 Before the first public release (core, MUST unless noted)

| # | Item | What it means | Status |
|---|---|---|---|
| T1 | **Release signing** | A dedicated release key kept outside the build machine. A documented one-time migration for test devices: backup → uninstall → install → restore. | decided, due before 15.12.2026 |
| T2 | **Screen privacy** | Exclude windows from screenshots and the recent-apps thumbnail (FLAG_SECURE equivalent), at the latest before the closed test. Kept off during testing so testers can screenshot bugs. | decided |
| T3 | **Final legal texts** | Lawyer-reviewed terms of use and privacy notice; draft marker removed; text version raised so everyone re-confirms; support-end date confirmed (proposal 31.12.2028). | decided |
| T4 | **E-invoice device check** | One e-invoice PDF and XML produced on a real device, validated with veraPDF / EN 16931 / KoSIT: 0 errors. | decided |
| T5 | **Completeness check before hand-over** | Before the tax-advisor export, list everything missing or suspicious for the period: drafts older than X days, invoices without a payment status after the due date, gaps or duplicates in the number sequence, missing e-invoice fields, received e-invoices not yet marked paid, no backup in the period. Each item opens its record. | decided |
| T6 | **Hand-over assistant** | A guided flow: choose the period → completeness check → choose the format (ZIP / DATEV) → send or save → entry in the export log. Explains in plain German what the advisor gets. | decided |
| T7 | **DATEV export** | DATEV booking batch (CSV "EXTF Buchungsstapel"). Revenue accounts per tax case (SKR03 or SKR04, chosen in settings), customer accounts (collective or one per customer), document link to the PDF. Marketing may say "im DATEV-Format", never "zertifiziert". Details wait for the pilot's tax office. | decided, details open |
| T8 | **Open e-invoices from other apps** | Register for "open with" / share of PDF and XML, so an attachment in the mail app opens directly in "Empfangene E-Rechnungen". | open |
| T9 | **Kleinbetragsrechnung** | § 33 UStDV invoice up to 250 € gross without recipient address, offered only below the threshold (v2 §4.5). | open |
| T10 | **Customer anonymisation** | One action that clears e-mail, phone and notes of a customer whose invoices must still be kept (GDPR Art. 17 (3) b with § 147 AO; v2 §2.1). | open |
| T11 | **Multi-page offers and delivery notes** | Same pagination rules as invoices (§2.4). Today: single page, max 30 lines. | decided |
| T12 | **Internal delivery note** | Driver / tour list over several orders of a day: address, phone, lines, notes, order of stops. | decided, content open |
| T13 | **User logo and accent colour on PDFs** | Optional business logo (image) and one accent colour on invoices, offers, letters; e-invoice PDF/A rules still met. | open |
| T14 | **CSV customer import** | Import a customer list with column mapping and duplicate detection, for businesses migrating from Excel. | open |
| T15 | **Bulk import of old invoices** | Import a year's paper or Excel invoices quickly (CSV or guided entry), as imported records (§2.3.6). | open (pilot need) |
| T16 | **Play Store readiness** | Data-safety form (no data collected), current target API, content rating, screenshots with TEST data only, store listing in German. | decided |
| T17 | **Verfahrensdokumentation template** | A GoBD process-documentation template the business can fill in, describing how it uses the app (numbering, backup, archive, export log). | open |
| T18 | **Product name** | The public name replaces the working name "Kontor"; it is shown in the app, documents' metadata and the store. | open |

### 8.2 Suite modules (after the first release)

Planned order as of 04.11. and 28.11.2026; the final cut and names are an open strategy decision.
Each module SHOULD be buildable as a separable unit, so it could later become its own app. It
SHOULD share the one on-device database. Cross-module needs go through explicit interfaces owned
by the module that holds the data.

| Module | Scope in one line | Status |
|---|---|---|
| Zeiten & Projekte | Time tracking per customer/project, turned into invoice lines; optional photo documentation of a job site. | planned |
| Termine & Einsatzplanung | Appointments and jobs on a calendar, linked to orders; who goes where when. | planned |
| Lager & Einkauf | Stock levels per article, goods in/out from orders and deliveries; suppliers and purchase orders. | planned |
| Belege & Ausgaben | Capture receipts (camera via the system app, PDF, received e-invoices) as expenses with category and VAT; part of the tax-advisor hand-over. | planned, placement open |
| Mahnwesen & Zahlungsabgleich | Import bank statements (CAMT.053, CSV) and match payments to open invoices; optional default interest. | planned |
| Wiederkehrende Rechnungen | Invoice templates that create a draft every month, quarter or year. | planned |
| Team & Abgleich | Several devices of one business share data without a cloud server (e.g. encrypted file exchange or local network), with per-device number series (§4.1). | planned |
| Auswertungen | Trends, comparisons, customer and product analysis, cross-device views. Home stays the current-state view (§2.8). | planned |
| Kontakte & CRM-light | Contact history, notes, follow-ups beyond the customer record. | idea |
| Branchenpakete | Loadable guides per business type (firewood, crafts, cleaning, market stall …): sample articles and services, typical workflow, suggested settings. | idea |
| Desktop companion | A desktop view or companion for the same data, still without a cloud. | idea |
| Archiv | Long-term archive with retention dates and audit export. | undecided |

### 8.3 File formats ("every file format is a group of customers")

Principle: supply every format a group of customers needs, cheaply and in tiers. Use formats that
need no paid certification. Maintaining formats is part of the job.

| Format | Direction | Status |
|---|---|---|
| ZUGFeRD / Factur-X EN 16931, XRechnung CII | out | built |
| XRechnung UBL and CII, ZUGFeRD PDF | in | built |
| CSV + PDF tax-advisor ZIP | out | built |
| DATEV booking batch (EXTF CSV) | out | decided (T7) |
| XRechnung **UBL** output | out | on demand |
| **Peppol** access | out / in | on demand; needs network access, so must be an optional, separately consented component that does not weaken the offline promise of the core |
| **GoBD audit export** (Datenträgerüberlassung, index.xml "Beschreibungsstandard") | out | open |
| **EPC QR code ("GiroCode")** on invoices for one-scan bank payment | out (on PDF) | open, cheap |
| CAMT.053 / CSV bank statements | in | with Zahlungsabgleich |
| EDIFACT INVOIC | out | only if a retail customer requires it |
| CSV customers / old invoices | in | T14, T15 |

### 8.4 Business model hooks

- Offline licensing for modules (e.g. a signed licence file or key entered once, checked without
  network); a free test period.
- Pricing model, the module cut and what is "core" are open strategy decisions. A rebuild should
  make module unlocking a configuration, not a code fork.

---

## 9. Rebuild Comparison Protocol

The goal is to compare independent rebuilds (and the reference app) fairly and find what works
best per area, not just to pick one winner.

### 9.1 What each team delivers

1. An installable **APK** (and source), with an incrementing build number distinct from the
   version label (§6), verifiably embedded in the APK.
2. A **feature checklist** against this document: each [BUILT] and [TARGET] item marked done /
   partial / not done, with a note where the team deliberately deviated and why.
3. The **automated test report** (count, pass/fail, run time) and the e-invoice validator reports
   (§2.13).
4. A **list of deviations** from this spec and from Appendix A, stated plainly.
5. The **real-device checklist** of §6, filled in for one phone and one tablet.

### 9.2 Shared test material

- **Appendix A** acceptance criteria 1–96.
- The reference test page's **test cases TF 00–TF 37** (step-by-step, German, written for a
  non-technical tester).
- **Test files** (`CHC-KON-Testdateien-Dateiformate-261202-v1.zip`, TEST data only):
  - XRechnung UBL invoice and credit note;
  - XRechnung CII;
  - ZUGFeRD PDF;
  - XRechnung inside a PDF;
  - a plain PDF, a ZUGFeRD 1.0 file, an XML that is not an invoice, and a broken XML file;
  - each with the expected result in its LIESMICH file.
- A **standard data set** to type in, so results are comparable: 3 TEST customers (private,
  domestic business with Leitweg-ID, EU business with VAT ID), one price table (2 attributes × 3
  options), 4 services (delivery zones), 10 invoices covering every tax case and payment-terms
  mode, 1 Storno, 1 imported old invoice, 1 offer converted to an invoice, 1 order with a delivery
  note, 1 reminder sequence.

### 9.3 Gates and scorecard

**Gates (pass/fail; a failed gate disqualifies the build until fixed):**

| Gate | Pass condition |
|---|---|
| G1 Legal output | All acceptance criteria on numbering, immutability, mandatory content, § 19 / § 13b texts and rounding pass (A.3, A.5, A.11) and the e-invoice totals agree (A.16, no. 75). |
| G2 Data safety | Backup → wipe → restore returns identical data. The number counter never goes back. An encrypted backup is unreadable without the password. |
| G3 Offline | No internet permission in the APK manifest (checked with `aapt`). Every function works in airplane mode. |
| G4 E-invoice validity | Every issued e-invoice scenario: veraPDF, EN 16931 and KoSIT with 0 errors. |
| G5 No real data | No real customer data in source, tests or screenshots. |

**Scorecard (after the gates; 100 points):**

| Area | Weight | How it is measured |
|---|---|---|
| Usability for the target user | 25 | 5 timed tasks with a non-technical tester on a tablet (first invoice, record a payment, cancel and correct, send to tax advisor, open a received e-invoice); time, errors, help needed; SUS questionnaire. |
| Functional coverage | 20 | Share of [BUILT] items done (15) plus [TARGET] items done (5). |
| Accessibility | 10 | 200 % font scale without broken words or cut text; screen-reader labels on every control; contrast 4.5:1 in light and dark; keyboard-only completion of the 5 tasks. |
| Data and document quality | 10 | PDF in two viewers and on a real printer (overlay offset ≤ 1 mm after calibration); CSV opens in Excel with German settings without an import dialog; received e-invoices shown correctly for all test files. |
| Robustness | 10 | Kill the app during save, restore a corrupted backup, a restore file that is a zip bomb, a 300-line invoice, 2,000 invoices in the list; no crash, no data loss. |
| Maintainability | 10 | Module separation (could one module become its own app?), migrations tested for every version step, size of the automated test suite and its run time. |
| Performance and size | 5 | Cold start, list scroll with 2,000 invoices, PDF generation time, APK size. |
| Security and privacy | 5 | Permissions requested only when needed, backup password protected at rest, temporary files cleaned, export log integrity check. |
| Delivery discipline | 5 | Build numbers increase on every build, the APK version matches the file name, deviations stated honestly. |

Report the score **per area**, not just the total: the aim is to take the best solution per area
into the final app.

### 9.4 Known deviations of the reference app (do not copy, do not penalise)

Updated for 0.9.4 (03.12.2026). A rebuild that follows the spec instead is correct.

1. Screen privacy (T2) is off and the app is debug-signed (T1), both deliberately for the test
   phase.
2. E-invoices are validated in automated tests on a reference PDF, not yet on a device (T4).
3. Legal texts are working drafts (T3).
4. On pre-printed (overlay) forms, rows have a fixed height; very long descriptions overlap.

Closed in 0.9.3/0.9.4: "only tax-relevant" export option removed; offers freeze the § 19 status;
gap-free delivery-note series `LS-YYYY-NNN`; multi-page invoices (all layouts), offers and delivery
notes; orders are fixed when confirmed ("cancel and copy" to change them); completeness check and
hand-over assistant (T5, T6 without DATEV); opening e-invoices from other apps (T8); customer erasure
request (T10); UI-test flakiness fixed.
---

## 10. Glossary

| Term | Meaning |
|---|---|
| Kleinunternehmer | A simplified small-business tax status under § 19 UStG; exempt from charging VAT, in exchange for not reclaiming input VAT. |
| USt-IdNr. | Umsatzsteuer-Identifikationsnummer — German VAT identification number. |
| Steuernummer | German tax number (distinct from the VAT ID), issued by the local tax office. |
| Rechnung | Invoice. |
| Stornorechnung | A cancellation invoice — a new, numbered document that reverses a previously issued invoice. |
| Entwurf | Draft. |
| Vordruck | A pre-printed paper form; here, a template for printing an invoice onto one. |
| GoBD | "Grundsätze zur ordnungsmäßigen Führung und Aufbewahrung von Büchern" — German principles for proper digital bookkeeping and record retention. |
| AO | Abgabenordnung — the German fiscal code (general tax law). |
| UStG | Umsatzsteuergesetz — the German VAT law. |
| Reverse Charge (§ 13b UStG) | A mechanism shifting VAT liability to a B2B recipient in another country, rather than the seller charging their own country's VAT. |
| XRechnung / ZUGFeRD | Standard formats for structured electronic invoices in Germany. |
| DATEV | A dominant German accounting-software ecosystem; "DATEV format" refers to its specific import/export file conventions. |
| EN 16931 | The European standard for the content of an electronic invoice; XRechnung and ZUGFeRD (EN 16931 profile) implement it. |
| CII / UBL | The two XML syntaxes allowed for EN 16931 invoices: UN/CEFACT Cross Industry Invoice and OASIS Universal Business Language. |
| Factur-X | The French name of the same standard as ZUGFeRD 2.x. |
| PDF/A-3 | An archival PDF standard that allows embedded files; the container for ZUGFeRD. |
| Leitweg-ID | Routing ID of a German public authority; written into an XRechnung as buyer reference. |
| Peppol | A European network for exchanging e-invoices between access points. |
| Angebot | Offer / quote. |
| Auftrag | Order. |
| Lieferschein | Delivery note. |
| Zahlungserinnerung / Mahnung | Payment reminder / dunning letter. |
| Eingangsrechnung | A received (incoming) invoice. |
| Export-Protokoll | The app's hidden log of every file it handed out (§2.15). |

---

## Appendix A — Acceptance Criteria

The following scenarios define "done" for each major feature area. Each is written as a
concrete scenario with an expected outcome; a development team should treat these as the
minimum automated or manual test coverage before considering a feature complete. These are
deliberately stack- and UI-agnostic — adapt the exact interaction (tap, click, keyboard
shortcut) to whatever UI is actually built.

### A.1 Customers

1. **Create a complete customer.** Given the customer list, when a new customer is created
   with a full valid address, then it appears in the list and is selectable for a new invoice.
2. **Hard validation blocks save.** Given a new customer with a postal code that is present
   but malformed for the selected country (e.g. "1234" for Germany), or with a structurally
   invalid IBAN, when save is attempted, then save is refused and the specific invalid field(s)
   are clearly indicated. *(Corrected in version 2: version 1 said "missing a postal code",
   which contradicted §4.8.)*
3. **Soft validation warns but allows save.** Given a new customer with a **blank** postal
   code, a malformed email or a malformed phone number, when save is attempted, then a warning
   is shown but the save succeeds.
4. **Phone normalization.** Given a German national-format phone number is entered, then it is
   displayed/stored in international format.
5. **Customer history is complete and correctly totaled.** Given a customer with several
   invoices in different payment states, their history view shows all of them with correct
   open/overdue totals.

### A.2 Product / price catalog

6. **Define a custom attribute category and values**, then create a product using them,
   without any code change.
7. **Edit a matrix price in place** and confirm the new price is immediately reflected when
   that product is next added to an invoice.
8. **Duplicate a matrix product** and confirm the duplicate is not still assigned to the
   original's matrix position (i.e. it doesn't silently collide with or shadow the original).
9. **Promote a free-typed invoice line to the catalog**, then confirm it's selectable from the
   catalog on a different invoice afterward, and that the original invoice is unaffected.

### A.3 Invoice draft and finalization

10. **Create and save a draft** with a customer and at least one catalog line item and one
    free-typed line item; confirm totals (net, tax, gross) are correct, including with a
    whole-invoice discount applied.
11. **Finalize a complete draft**: confirm it receives a number in the correct year/sequence
    format, becomes immutable (attempt to edit/delete it directly and confirm both are
    refused), and that this refusal holds even via a code path that bypasses the normal
    editor screen (simulating a stale client).
12. **Refuse finalization when a mandatory field is missing** — test each of: missing issuer
    name/address, missing issuer tax number/VAT ID, missing customer address — and confirm a
    specific, correct message names what's missing in each case, and that the invoice remains
    a draft afterward.
13. **Snapshot stability**: finalize an invoice, then change the customer's address and the
    business's own tax number, then reprint/re-preview the already-finalized invoice; confirm
    it still shows the original address and tax number, not the changed ones. Confirm a new
    invoice created afterward *does* reflect the changes.
14. **Kleinunternehmer snapshot**: finalize an invoice while the Kleinunternehmer setting is
    on, then turn it off, then reprint the same invoice; confirm it's still shown without VAT
    and with the original footnote.
15. **Invoice-number gaplessness across a year boundary**: finalize invoices spanning a
    simulated year change and confirm the sequence restarts at 1 for the new year while the
    previous year's last number is unaffected.
16. **Multi-device series**: configure a second device's series letter and confirm its
    invoice numbers never collide with the main series even when both devices have issued
    invoices "concurrently" (simulated, since there's no real sync).

### A.4 Payments

17. **Full payment** brings status to fully paid.
18. **Partial payment** brings status to partially paid, with the correct remaining amount
    shown and pre-filled as the suggested amount for a subsequent payment.
19. **Overpayment confirmation**: entering a payment larger than the open amount triggers an
    explicit confirmation step rather than silently saving or silently rejecting.
20. **Overdue detection**: an invoice past its due date with an open balance is shown as
    overdue, and reverts to a non-overdue open/partial state correctly if the due date is in
    the future.

### A.5 Cancellation (Storno)

21. **Cancel a finalized invoice**: confirm a new Stornorechnung is created with its own
    correct number, negated quantities matching the original, a correct reference to the
    original's number/date, and that both documents are excluded from open/overdue totals
    afterward while both remain permanently visible in history.
22. **Correct after cancellation**: duplicate a cancelled invoice into a new draft, confirm
    the duplicate has positive (not negated) quantities and no number yet, edit and finalize
    it, and confirm it receives a fresh, correct number.

### A.6 Retroactive (imported) invoices

23. **Enter a pre-app invoice** with its own original number, date, and amount; confirm it
    appears in history/totals with a distinguishable number that never collides with, or
    consumes a slot in, the app's own invoice sequence.
24. **Delete a recently-entered imported invoice** (within the retention window) and confirm
    the extra acknowledgement step is required before deletion proceeds.
25. **Delete a very old imported invoice** (clearly outside the retention window) and confirm
    the extra acknowledgement step is *not* required.

### A.7 PDF, printing, templates

26. **Render a complete, correctly laid-out invoice PDF** for both a full-layout template and
    an overlay-on-blank template, and separately for an invoice draft versus a finalized one,
    confirming the draft watermark and the omission of bank details specifically on a draft.
27. **Calibrate a new template** against a reference photo and confirm the calibrated field
    positions are used correctly on the next render.
28. **Share, print, and save-as-file** all three succeed from a finalized invoice's detail
    view.

### A.8 Backup and restore

29. **First-time target selection triggers the password prompt immediately**, and a password
    under the minimum length is rejected with a clear message.
30. **A manual backup round-trips correctly**: back up, wipe/reset the app's data (simulating
    a lost device), restore from the backup, and confirm all customers/invoices/payments and
    settings are present and correct, and that the next invoice number issued afterward is
    correctly higher than anything already in the restored data (never reissuing a number).
31. **Restoring warns when the device currently has more finalized invoices than the backup**,
    and takes an automatic local safety copy before proceeding regardless of the user's choice.
32. **A backup claiming an excessive key-derivation iteration count is rejected** without
    attempting the expensive derivation.
33. **A backup that would decompress to an implausible total size is rejected**, and this is
    verified to happen progressively (i.e. a test confirms the check triggers before the
    entire crafted payload is held in memory, not only after).
34. **An older-version backup is migrated forward and restores correctly; a newer-version
    backup is refused** with a message to update the app first.

### A.9 Practice data and the transition to real use

35. **Deleting practice data** removes every practice-data-marked invoice/customer/payment and
    nothing else, after a required confirmation and an automatic prior backup; if that backup
    fails, nothing is deleted.
36. **The one-way lock**: finalize a single invoice for a non-practice-data customer, then
    confirm the practice-data-deletion feature is now permanently refused, including for
    practice data created *after* that point, and that this cannot be re-enabled by any normal
    user action.

### A.10 Security/privacy posture

37. **No network permission is requested or used** — verify at the build/manifest level that
    no internet-access capability is declared at all.
38. **No camera permission is requested** if photo capture is implemented via hand-off to the
    system camera app, confirmed by inspecting the built app's declared permissions.
39. **Temporary export/share files do not persist across app restarts.**
40. **The platform's own automatic backup/device-transfer mechanism (distinct from this app's
    own backup feature) excludes the backup-destination configuration and stored password.**

### A.11 Added in version 2

41. **Delete an option still in use**: give an option to two products and one finalized
    invoice line; start deleting it and confirm the dialog states "2 products, 1 invoice line"
    before anything is deleted. After confirming, reprint the finalized invoice: its printed
    text is unchanged.
42. **Delete a category that is a price-matrix axis**: confirm the app refuses with a message
    naming the matrix, does not crash, and deletes nothing.
43. **Rename an option**: confirm every product and every *draft* line shows the new name at
    once, while a finalized invoice still prints the text it was issued with.
44. **Long invoice**: create an invoice with enough lines to need two pages, in full-layout and
    in overlay mode. Confirm page 1 ends with a continuation note, both pages carry "Seite x von
    2", no row is drawn past the page edge, and totals/tax note/payment details appear once, on
    the last page.
45. **Rounding**: an invoice with lines at 19 % and 7 % and a 3 % whole-invoice discount, using
    prices that produce half-cent values; confirm per-rate subtotals, per-rate tax and the gross
    total match a hand calculation following §4.12 to the cent, and that the printed per-rate
    figures add up to the printed total.
46. **Date of supply**: equal dates print "Rechnungsdatum entspricht dem Leistungsdatum."; an
    earlier date of supply prints "Leistungsdatum: <date>". Both survive finalization unchanged.
47. **Net/gross entry**: typing a gross price of 119,00 € at 19 % stores a net price of 100,00 €
    and shows both; the line total and tax match §4.12.
48. **Accountant export**: export a period containing a finalized invoice, a Storno pair, a
    retroactively entered invoice and a draft. Confirm the ZIP has the files listed in §2.7, the
    CSVs open in a German-locale spreadsheet without an import dialog, the Storno pair and the
    retroactive invoice are included (the latter with gross only), and the draft is not.

### A.12 Catalogue, payment terms, prices (added in version 3)

49. **Service as article.** Given a catalogue entry "Lieferung bis 25 km" (pauschal, 7 %), when
    it is picked into an invoice, then it appears as a normal line with its price and tax rate.
50. **Missing price hint.** Given a catalogue entry at 0,00 € not named "frei/kostenlos/gratis/
    inkl.", then the catalogue and every article picker show "Preis noch nicht eingetragen"; an
    entry named "… (frei)" shows no hint.
51. **Price table rule.** When a second price table tries to use an attribute already used by
    another table, it is refused with a message naming the other table.
52. **Gross entry.** Given gross entry is on and the rate is 19 %, when 3 × 10,00 € gross is
    entered, then the line gross is exactly 30,00 € (not 29,99 €).
53. **Payment terms "sofort".** Given payment terms "Sofort ohne Abzug", then no due-date picker
    and no installments are offered and the invoice prints "Zahlbar sofort ohne Abzug."
54. **Cash on delivery.** Given "Bar bei Lieferung", when the invoice is finalized, then a full
    payment dated on the invoice date is recorded and the invoice shows as paid.

### A.13 Home and lists

55. **Home to-dos.** Given one overdue invoice, one draft and an order confirmed but not delivered,
    then Home lists all three and each opens its record.
56. **Backup warning.** Given no backup destination is set, then Home's To Do shows the backup
    warning first.
57. **Start page.** When the start page is set to "Rechnungen", the next cold start opens the
    invoice list.
58. **Filter counts.** Given 2 open, 1 overdue, 3 paid invoices, the filter chips show those counts
    and each chip shows exactly those invoices.
59. **Sort remembered.** When the customer list is sorted by city and the app is restarted, it is
    still sorted by city.

### A.14 Offers

60. **Number on finishing.** Given two offer drafts, when the second is finished first, then it
    gets `AN-YYYY-001`; a deleted draft leaves no gap.
61. **Validity shift.** Given a draft dated 01.03. valid until 31.03., when it is finished on
    05.03., then it is valid until 04.04.
62. **Convert.** When a finished offer is converted, a draft invoice with the same lines exists, the
    offer is "Angenommen"; converting again opens the same invoice.
63. **Rejected cannot convert.** Given a rejected offer, conversion is not offered.
64. **Offer PDF.** A finished offer's PDF shows "gültig bis" and no bank details; a draft shows
    "Angebotsentwurf – kein gültiges Angebot" and the watermark.

### A.15 Orders, delivery notes, dunning

65. **Auto draft invoice.** When an order is confirmed for the first time, a linked draft invoice
    with the order's lines exists; confirming again does not create a second one.
66. **Change note.** Given the order's quantity is changed after the invoice was created, the order
    screen shows a note naming the change, the invoice amount is unchanged, and the note never
    appears on the invoice PDF.
67. **Delivery note without prices.** The delivery note shows lines, quantities, units, delivery
    address and a signature block, and no price anywhere.
68. **Reminder stages.** Given an overdue invoice, the stages are offered in order Zahlungserinnerung
    → 1. Mahnung → 2. Mahnung, and no fourth stage.
69. **Reminder amount frozen.** Given a reminder was created with 220,00 € open, when a part payment
    of 100,00 € is recorded later, then the stored reminder still shows 220,00 € and the next
    reminder shows 120,00 €.
70. **Reminder not for imports.** No reminder is offered for an imported old invoice or a
    Stornorechnung.
71. **Reminder letter content.** The 1. Mahnung names the date of the earlier payment reminder and
    the new deadline; it shows the fee only if one was entered.

### A.16 Issuing e-invoices

72. **Default on.** When a finalized invoice is shared, the PDF contains an embedded `factur-x.xml`
    and passes veraPDF as PDF/A-3b.
73. **Validators.** For each scenario (Kleinunternehmer; 19 % + 7 % with 10 % discount; cash on
    delivery; Storno; XRechnung in PDF; XRechnung as pure XML), the EN 16931 schematron and KoSIT
    rules report 0 errors and 0 warnings.
74. **Kleinunternehmer mapping.** The XML carries category E, rate 0 and the exemption reason with
    § 19 UStG, and the seller's tax number as seller identifier (BR-CO-26).
75. **Totals agree.** For an invoice with a 10 % discount, every total in the XML equals the printed
    total to the cent.
76. **XRechnung profile.** Given the customer has a Leitweg-ID, the guideline ID is the XRechnung 3.0
    one, the attachment is named `xrechnung.xml` and the BuyerReference is the Leitweg-ID.
77. **Pure XML export.** The preview offers XML share and save; the saved file is the same XML as
    embedded in the PDF.
78. **Missing-field hints.** Given an XRechnung customer without e-mail, the preview names "E-Mail-
    Adresse des Kunden" as missing, and finalizing is still possible.
79. **Switch off.** With e-invoicing switched off, the shared PDF has no attachment.
80. **Not for drafts and imports.** A draft PDF and an imported scan never carry e-invoice data.
81. **Fallback.** When producing the e-invoice fails, the plain PDF is shared and a message says so.

### A.17 Receiving e-invoices

82. **All formats open.** Each of the test files 01–05 opens and shows seller, number, lines, totals
    and IBAN as listed in its LIESMICH.
83. **Credit note.** A UBL CreditNote is titled "Gutschrift" and marked as such in the list.
84. **Rejections.** A plain PDF, a ZUGFeRD 1.0 file, a non-invoice XML and a broken XML each give their
    specific message and create no entry.
85. **Duplicate.** Opening the same file twice gives "schon gespeichert" and opens the existing
    entry.
86. **Original kept.** "Original teilen" hands out a file byte-identical to the one opened.
87. **Backup.** After backup and restore, received invoices and their original files are present.
88. **Export.** A received invoice dated in the export period is in `Eingangsrechnungen/` and listed
    in `Eingangsrechnungen.csv`.
89. **Retention warning.** Deleting a received invoice dated this year warns with the keep-until date
    (31.12. of the year + 8).
90. **XXE refused.** An XML with a DOCTYPE/external entity is rejected, and no external resource is
    read.

### A.18 Export log and appearance

91. **Logged.** After sharing an invoice PDF, the export log's newest entry names the file and holds
    the SHA-256 of exactly the shared bytes.
92. **Tamper evidence.** Editing any character of an earlier log line makes the log screen report
    that line as the first broken one.
93. **Survives restore.** After a restore, all log lines from before the restore are still present,
    followed by a "Wiederherstellung" line.
94. **Hidden.** The log is reachable only via Optionen → App → Datensicherung → bottom link; it
    appears nowhere else.
95. **Large text.** At the largest Android font size, no title, navigation label or button text
    breaks in the middle of a word on a 10" tablet or a 6" phone.
96. **Status not by colour alone.** Every status (paid, overdue, draft, cancelled, warning) shows an
    icon or word in addition to its colour, in light and dark mode.

---

## Appendix B — File-Format Reference

| Format | Direction | Standard / version | Where in the app | Notes |
|---|---|---|---|---|
| Invoice PDF with e-invoice data | out | PDF/A-3b, ZUGFeRD 2.x / Factur-X, profile EN 16931; CII D16B | Share, save, e-mail, tax export | Default for every issued invoice; switchable. |
| XRechnung in PDF | out | as above, guideline XRechnung 3.0, attachment `xrechnung.xml` | When customer has a Leitweg-ID | |
| XRechnung / e-invoice XML | out | CII D16B, EN 16931 / XRechnung 3.0 | Preview menu | For authority portals. |
| Offer, reminder, delivery-note PDF | out | PDF | Share, print, save | Deliberately not e-invoices. |
| Tax-advisor ZIP | out | ZIP with CSV (`;`, UTF-8 + BOM, decimal comma, dd.MM.yyyy), PDF, original e-invoices, `Liesmich.txt` | Optionen → App | §2.7. |
| vCard | out / in | vCard (`.vcf`) | Optionen → App → Kontakte | Contacts only, no invoice data; duplicates detected on import. |
| Backup | out / in | ZIP (`.zip`) or password-encrypted container (`.rabk`, AES-256-GCM, PBKDF2) | Datensicherung | Read back and checked after writing; §2.5. |
| Readable backup copy | out | JSON | Inside every backup | Plain-text key facts for checking without the password. |
| Anonymised support copy | out | backup format, unencrypted | Datensicherung | §2.18. |
| Export log | out | UTF-8 text, one line per event | Hidden, §2.15 | Chain-hashed. |
| Received e-invoice | in | XRechnung UBL 2.1 (Invoice, CreditNote), UN/CEFACT CII, ZUGFeRD 2.x / Factur-X PDF | Empfangene E-Rechnungen | ZUGFeRD 1.0 refused. |
| Scan of an old invoice | in | Image or PDF | Alte Rechnung importieren | Camera via the system camera app. |
| DATEV booking batch | out | EXTF CSV | [TARGET] T7 | |
| UBL out, Peppol, GoBD audit export, EPC QR, CAMT.053, EDIFACT | various | | [TARGET] §8.3 | |

## Appendix C — Legal References (as understood on 02.12.2026)

| Topic | Reference | Used in |
|---|---|---|
| Mandatory invoice content, invoice number, date of supply | § 14 Abs. 4 UStG | §2.3.3, §4.1, §4.3 |
| E-invoice definition and obligation (receive from 01.01.2025; issue > 800,000 € prior-year turnover from 01.01.2027; all from 01.01.2028; transition for paper/other formats) | § 14 Abs. 1, 2 UStG and § 27 Abs. 38 UStG as amended by the Wachstumschancengesetz | §2.13, §2.14 |
| XRechnung for suppliers of federal authorities | E-Rechnungsverordnung (ERechV), since 27.11.2020 | §2.13 |
| Kleinunternehmer (limits 25,000 € / 100,000 €, from 2025) | § 19 UStG | §2.16, §4.4 |
| Kleinunternehmer exempt from issuing e-invoices | § 34a UStDV | §2.13 |
| Reverse charge | § 13b UStG | §4.6 |
| Small-amount invoice up to 250 € | § 33 UStDV | T9 |
| Retention 8 years for invoices | § 147 Abs. 3 AO, § 14b UStG (as amended by the Viertes Bürokratieentlastungsgesetz) | §4.9 |
| Proper digital bookkeeping | GoBD (BMF letter) | §4.2, §2.15 |
| Default interest and 40 € flat fee | § 288 BGB | §2.12 (deliberately not used) |
| Business users only | § 14 BGB | §2.19 |
| Data protection, erasure | GDPR Art. 17 | §2.1, T10 |
| Comparative advertising | § 6 UWG | marketing only |

Check every reference with a tax advisor or lawyer before launch; several of these changed in
2024–2025 and may change again.
