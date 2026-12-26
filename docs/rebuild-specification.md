# Rechnungs-App — rebuild specification

> **Superseded for rebuild purposes (02.12.2026):** the current clean-room functional specification, including the target state and the rebuild comparison protocol, is `docs/spec/CHC-KON-Functional-Specification-261202-v3.md`. This file is the code-level description. It was brought to the state of 22.12.2026 (Kontor 0.9.52, versionCode 768, schema 43): **section 12 describes the app family as it is today**, and sections 2–4, 6–9 and 11 carry the changes. Sections 1 and 5 and the screenshot appendix still date from 05.11.2026 and may be incomplete.

> Written 05.11.2026 for a developer rebuilding this app from scratch. Describes the app as it currently stands in this repository: the shipped core (Rechnungen — invoicing, customers, products, payments, PDF, backup) plus two modules built on top of it (Aufträge & Lieferungen, Angebote). Where something is explicitly unfinished or undecided, it's marked as such rather than glossed over — this is a snapshot of a real, in-progress codebase, not a finished product spec.
>
> Companion docs in this repo, also worth reading: `docs/decisions-log.md` (the full decision history and reasoning behind choices below), `docs/business-process-map.md` (the business-process/module-scoping reasoning behind the module list), `CLAUDE.md` (project primer). This document is the machine-readable app description `CLAUDE.md` points other chats/AI to; an earlier `docs/system-description.md` this once superseded was never actually committed to the repo — that reference in `CLAUDE.md` is dangling and should be updated to point here.

## 1. Product overview

A native Android app for a one-person/micro business (first real user: a firewood dealer, Kleinunternehmer under German § 19 UStG) to write invoices, manage customers and products, and — as of this snapshot — also handle orders/deliveries and quotes. Core design commitments, all load-bearing, not incidental:

- **All data stays on the device.** No account, no login, no cloud dependency. No `INTERNET` permission in the manifest at all — this is enforced structurally, not just by convention.
- **Built for non-technical users on a tablet with a Bluetooth keyboard**, typically landscape. Large touch targets, plain German ("Sie" form throughout), a visible orange focus ring for keyboard navigation, Enter-moves-to-next-field behavior throughout.
- **Finalized invoices are immutable** and gap-free numbered, per German invoicing law — corrections go through a Storno (cancellation document), never edits or deletes.
- **A Vordruck (template) separates layout from data.** Printing works either by overlaying values onto a pre-printed paper form at calibrated mm positions, or by drawing a complete invoice on plain paper — same underlying renderer, different mode.

## 2. Technology stack

| Concern | Choice |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose, Material 3 (`androidx.compose.material3`), BOM `2024.09.02` |
| Navigation | Navigation-Compose `2.7.7`, one `NavHost`, string routes with a sealed `Screen` class |
| Persistence | Room `2.6.1` (SQLite). All app data lives in Kontor's one database (`rechnungen.db`), hand-written migrations (no destructive fallback except on downgrade). Belege and Zeiten keep their former own database only to hand old data back (§12.3) |
| Settings | DataStore Preferences `1.1.1` (`BusinessSettings` — company data, counters, feature flags) |
| Background work | WorkManager `2.9.1` (daily backup, Kontor). Termine uses inexact `AlarmManager` alarms for reminders (§12.5) |
| File access for backup target | Storage Access Framework (`androidx.documentfile`) |
| Async | Kotlin Coroutines `1.8.1`, Room's `Flow`-returning DAOs drive UI state directly (`collectAsState`) |
| PDF | `android.graphics.pdf.PdfDocument` + `Canvas`, hand-rolled layout math in mm→pt. `pdfbox-android` `2.0.27.0` is also a dependency of `:app` |
| Printing | Android `PrintManager` |
| Sharing | `FileProvider` + `Intent.ACTION_SEND` |
| Dependency injection | **None.** A single `Application` subclass (`RechnungApp`) exposes `database`, `settingsRepository`, and one repository per module as plain `val`/`get()` properties. Deliberate — the object graph is small enough that Hilt/Dagger would add ceremony without benefit. Don't introduce one without a real reason. |
| Build | AGP (`com.android.application`) `8.13.2`, Gradle `8.13`, KSP (Room's annotation processor), Java/Kotlin target `17` |
| SDK levels | `compileSdk`/`targetSdk` 36, `minSdk` 26 |
| Package/app id | `de.chc.rechnung` |
| Testing | JUnit4 + Robolectric `4.13` + Roborazzi `1.26.0` (screenshot testing) — **no instrumented/on-device tests**, everything runs on the JVM via `./gradlew testDebugUnitTest` |

Full dependency list: `app/build.gradle.kts`.

**Permissions** (all optional/contextual, never requested at launch): `READ_CONTACTS` (importing a customer from the phone's contacts, only up to Android 16; from Android 17 on the system's contact picker, no permission), `WRITE_EXTERNAL_STORAGE` (API ≤28 only, saving a PDF to Downloads; API 29+ uses scoped-storage MediaStore and needs nothing). No `CAMERA` — photo capture (Vordruck calibration, Beleg-Import) hands off to the system camera app via an implicit intent, which needs no permission from the calling app. No `INTERNET`. These are Kontor's; the Termine app additionally declares `READ_CALENDAR`, `WRITE_CALENDAR`, `POST_NOTIFICATIONS` and `RECEIVE_BOOT_COMPLETED` (§12.5). Kontor also exports the signature-protected Verbund provider and activities (§12.2).

## 3. Project structure

```
app/src/main/java/de/chc/rechnung/
  MainActivity.kt          — single Activity, NavHost, tablet two-pane wiring
  RechnungApp.kt           — the hand-rolled "DI container"
  data/                    — Room entities, DAOs, migrations, DataStore settings, enums
  domain/                  — business rules, repositories, number schemes, tax calc, backup
  domain/backup/           — backup service/worker/archive format
  print/                   — PDF renderers + render-data loaders per document type
  ui/
    screens/               — one file per screen (list + editor, usually paired)
    components/            — AppScaffold (nav rail/bottom bar), SelectField, TwoPane layout, wrapped Material controls
    input/                 — keyboard shortcut registry
    navigation/            — the sealed Screen/route definitions
    theme/, legal/          — theming, first-run consent text
```

The tree above is the core of `:app`. Further packages there: `belege/`, `zeiten/`, `einkauf/` (purchasing and stock), `termine/` (tables and mapping), `verbund/` (answers to the other apps), `pakete/` (Branchenpakete), `einvoice/`, `eingang/` (files shared into Kontor), `onboarding/`, `umstieg/` (migration from Excel/paper). The Gradle modules are listed in §12.1; `ui/theme`, `ui/components` shared parts and `ui/input` live in `:ui-kit`.

## 4. Data model (Room, current schema version 43)

All tables are in Kontor's database; migrations are in `data/Migrations.kt`, `data/Migration38.kt` and next to the newer packages, schema snapshots in `app/schemas/`. The entity list is in `data/AppDatabase.kt`. The descriptions below cover the core as of 05.11.2026; the later additions are summarised at the end of this section.

**Core (Rechnungen):**
- `Customer` — name, street + house number (separate fields), PLZ/city/country, email, phone (always stored international, `+49 …`), VAT id, `CustomerTaxStatus` (domestic private/business, EU reverse-charge, EU private, non-EU), `taxRelevant` flag, notes, unique optional `customerNumber`.
- `Product` — doubles as a price-list entry: name, unit, net price, tax rate, and a JSON-encoded map of configurable attribute values (e.g. Holzart/quality/length — see `AttributeCategory`/`AttributeOption`, a small EAV side-system for a configurable catalog).
- `InvoiceTemplate` (Vordruck) — `OVERLAY_ON_BLANK` / `FULL_LAYOUT` / `FORM_LAYOUT` modes; field positions and line-item table geometry stored as JSON maps (deliberately denormalized — few fields, always read/written together).
- `Invoice` — status `DRAFT`/`FINALIZED`/`CANCELLED`; number assigned only at finalize in `"YYYY-NNN"` form (year + running number stored as separate int columns for numeric sorting); `kleinunternehmerAtIssue` and `customerNumber` are snapshotted at finalize so later setting changes don't retroactively alter issued invoices; discount percent (0/5/.../50); optional delivery address (own fields, not a link); payment type + installment count/interval; `cancelsInvoiceId` marks a Stornorechnung and its target, both become `CANCELLED`; `isImported` + `importedGrossTotal` + `attachmentPath` for pre-app paper invoices entered retroactively (outside the number series, prefixed `"Alt "`).
- `InvoiceLineItem` — description, quantity, unit, net price, tax rate, attribute snapshot, optional `sourceProductId` (informational only, never re-read for price).
- `Payment` — a plain running log (one row per payment received), amount/date/note. Paid/open/overdue status is always *derived* from this against the invoice total, never stored.
- `AttributeCategory` / `AttributeOption` — the configurable-catalog side system (e.g. "Holzart" category with options "Buche"/"Eiche"/…).

**Aufträge & Lieferungen (built 04.11.–05.11.):**
- `Order` — customer, date, notes, delivery address (same shape as `Invoice`'s), three independent nullable stage dates `bestaetigtAt`/`unterwegsAt`/`geliefertAt` (any subset settable at once — not a single linear enum), `cancelledAt`, and `invoiceId` (set once, the first time `bestaetigtAt` becomes non-null — see §5). No number of its own.
- `OrderLineItem` — identical shape to `InvoiceLineItem`.

**Angebote (built 05.11.):**
- `Offer` — customer, offer date, `validUntil` ("gültig bis", default +30 days), `introText`/`closingText`, delivery address, own number (`offerNumber`/`offerYear`/`offerSeq`/`numberSeries`, format `"AN-YYYY-NNN"`, follows the device series letter like invoices), `acceptedAt`/`rejectedAt`, `invoiceId` (set by "In Rechnung umwandeln"). Status is derived (`ENTWURF` while no number; else `OFFEN`/`ANGENOMMEN`/`ABGELEHNT`/`ABGELAUFEN` from the stored facts, never stored itself).
- `OfferLineItem` — identical shape to `InvoiceLineItem`.

**Added later (schema 37–43):**
- 37: `expense_lines`, `bank_lines`, `bank_csv_mappings` (Belege).
- 38: `customers.contactRole` (default `KUNDE`), `products.productUse`, `products.purchasePriceNet`, `received_invoices.sellerTaxId`.
- 39 (Einkauf & Lager): `supplier_details`, `product_sources`, `purchase_orders`, `purchase_order_lines`, `received_invoice_splits`, `stock_items`, `stock_movements`, `received_invoices.purchaseOrderId`.
- 40: `handback_batches` (§12.3). 41: `appointments`, `appointment_workers`, `appointment_skips`. 42: `appointment_dones` (done marks per date of a series).
- 43: `customer_addresses` (any number of further addresses, each can be a delivery address; the Rechnungsadresse stays in the `customers` columns), `customer_address_log` (not shown in the UI), optional IBAN, the confirmed supplier of a received invoice.

**Cross-entity pattern worth preserving:** `Order`/`Offer` both carry a nullable `invoiceId` FK (`ON DELETE SET NULL`) to `Invoice`, and the invoice-creation logic lives behind a small interface (`DraftInvoiceFromOrder`, `DraftInvoiceFromOfferCreator`'s counterpart `InvoiceFromOfferCreator`) implemented using `InvoiceRepository` — so the orders/offers domain code never reaches into invoicing internals directly, only this contract. Repeat this shape for any future module that needs to hand off into another module's document type.

## 5. Business rules (domain layer)

- **Invoice numbering** (`domain/InvoiceNumbers.kt`): `"YYYY-NNN"`, restarts at 1 every January, minimum 3 digits, assigned only at finalize (never on save), computed as `max(already issued this year in this device's series) + 1`, floor-protected by a persisted counter (`BusinessSettings`) so a restored backup can't reissue a number. Device series: empty = main device, a letter `B`–`Z` for additional devices (`"2027-B-001"`) so offline devices never collide.
- **Offer numbering** (`domain/OfferRepository`, parallel `OfferNumbers`): same shape, own prefix `"AN-"`, own counter, assigned on *finalize* not creation (abandoned drafts leave no gap).
- **Storno**: cancelling a finalized invoice creates a new Stornorechnung — same series, next number, same lines negated, a reference line "Storno zur Rechnung Nr. … vom …"; both original and storno become `CANCELLED` (net zero, excluded from totals/open items). Correction = duplicate the original as a new draft, fix it, finalize again. Finalized invoices are **never** edited or deleted directly — a draft can be deleted, a finalized one only cancelled; enforced against the *stored* row inside the save/delete transaction (`InvoiceRepository.saveDraft`/`.deleteDraft`), not just the status on whatever object a caller happens to hold, so a stale in-memory copy can't be used to overwrite or delete one (pre-launch audit, H2).
- **§ 14 Abs. 4 UStG mandatory content**: `finalize()` refuses to issue an invoice missing the issuer's name/address, Steuernummer/USt-IdNr., or the customer's address (pre-launch audit, M3) — surfaced inline as a toast rather than a silent failure.
- **Finalized-invoice reprint stability**: `finalize()` freezes the customer's and the business's printable details onto the invoice itself (`customerSnapshotJson`/`issuerSnapshotJson`); re-rendering a non-draft invoice reads from that snapshot, not a live lookup, so a later address correction or changed business settings can't silently change how an already-issued invoice prints (pre-launch audit, H1). Drafts and invoices finalized before this existed still fall back to a live read.
- **Kleinunternehmer (§19 UStG)**: when on, invoices show no VAT, a footnote "Gemäß § 19 Abs. 1 UStG wird keine Umsatzsteuer berechnet," and per-line tax-rate selection is hidden (moot — net equals gross). The setting is snapshotted onto each invoice at finalize (`kleinunternehmerAtIssue`) so a later change doesn't retroactively rewrite old invoices' printed text.
- **Tax calculation** (`domain/TaxCalculator.kt`): standard 19%/reduced 7%/zero/§13b reverse-charge; whole-invoice discount applied to each line's net before tax; totals grouped by rate.
- **Payments** (`domain/PaymentEvaluator.kt`): status (open/partially paid/fully paid/overdue) always derived by summing `Payment` rows against the invoice total — never stored. Installments: equal shares, remainder cent(s) on the last one.
- **Order lifecycle** (`domain/OrderRepository.kt`): `markStages()` can set any subset of the three stage dates in one call (so "already delivered" can be entered as a single action, not forced through three steps). The **first** time `bestaetigtAt` is set, a linked draft invoice is auto-created from the order's current customer/address/lines; this link is one-time and one-directional — editing the order afterward does **not** propagate to the already-created invoice (known, explicitly flagged gap, not a bug).
- **Offer lifecycle** (`domain/OfferRepository.kt`): only a draft (no number) is editable or deletable. `finalize()` assigns the number and locks it. `convertToInvoice()` creates a linked draft invoice, marks the offer accepted, and is idempotent — converting twice returns the same invoice rather than creating a second one. A rejected offer cannot be converted. `duplicateAsDraft()` copies customer/texts/address/lines into a fresh, unnumbered draft (for re-quoting a rejected/expired offer), working from any finalized offer.
- **Customer numbers** (`domain/CustomerNumbers.kt`): suggests the next free number (≥10001; 10000 reserved for "Barverkauf"/anonymous cash sale); required before an invoice to that customer can be finalized (asked for inline in the finalize dialog if missing).
- **Input parsing/validation** (`domain/Amounts.kt`, `domain/Validation.kt`): German number entry (comma = decimal; a dot followed by exactly 3 digits = thousands separator, otherwise a dot is also read as decimal) with a live "= 1.250,00 €"-style hint; hard validation blocks save (PLZ format per country, IBAN mod-97 check digit, BIC length, Steuernummer/USt-IdNr. format, unique customer number); soft validation only warns (email, phone, missing PLZ).
- **Phone numbers**: always normalized and stored as international (`"0123 456789"` → `"+49 123 456789"`), country-aware prefix.
- **Practice-data deletion** ("Übungsdaten löschen," pre-go-live only): backs up first (aborts on backup failure), then deletes every non-imported invoice/order/offer (+ their payments and saved PDFs) belonging to a customer whose name starts with `"TEST"`, plus those customers themselves — but only when no *other* invoice/order still references that customer (`FOREIGN KEY ... RESTRICT` is checked explicitly first so the operation can't fail halfway through). **Permanently refuses from the moment the first real (non-TEST) invoice is finalized** — a one-way `ECHTSTART_FLAG` (`PracticeData`/`BusinessSettingsRepository`), not just a pre-go-live convention; before this (pre-launch audit, B3) it could silently wipe real invoices and reset the number sequence if a customer happened not to be TEST-prefixed by mistake.
- **Deleting an imported (pre-app) invoice** within Germany's ~8-year statutory retention period (`ImportedInvoices.isWithinRetentionPeriod`) requires an explicit acknowledgement checkbox in the delete dialog rather than a single tap — it would otherwise discard the only digital record (scan + payment status) kept of it. Not a hard block like the Echtstart flag above: correcting a wrongly-entered import must stay possible (pre-launch audit, M4).

## 6. Navigation & screens

Single `NavHost`, routes defined as a sealed `Screen` class (`ui/navigation/NavGraph.kt`). Five fixed areas, the same on the phone (bottom bar) and the tablet (rail), defined in `ui/components/AppScaffold.kt`: **Start** (Home), **Rechnungen** (page title „Angebote & Rechnungen“: Angebote, Aufträge & Lieferungen, Rechnungen, Wiederkehrende Rechnungen, Zeiten & Projekte), **Kunden**, **Geld** (Offene Posten, Belege & Ausgaben, Empfangene E-Rechnungen, Export für Steuerberater) and **Mehr** (route `betrieb`: company data, catalogue, templates, Branchenpaket, Zusatzbereiche, Datensicherung, DATEV, Umstieg, contacts, „Kontor am PC“, first steps, legal, test area). Entries of switched-off modules are hidden; where an extra app is installed, its entry opens that app. On the tablet the sections use a list/detail two-pane (`ui/components/TwoPane.kt`); on the phone each screen is a full-screen push. The table below shows the main screens.

**Top-level sections and their screens:**

| Section | List screen | Editor/detail screen(s) |
|---|---|---|
| Rechnungen | `InvoicesScreen` | `InvoiceEditorScreen` (draft), `InvoicePreviewScreen` (finalized — shows the page itself + payments), `ImportedInvoiceScreens` (old paper invoices entered retroactively) |
| Angebote | `OffersScreen` | `OfferEditorScreen` (handles both draft and finalized states in one screen) |
| Aufträge | `OrdersScreen` | `OrderEditorScreen` |
| Kunden | `CustomersScreen` | `CustomerHistoryScreen` (billing history + open/overdue totals per customer); the editor is inline in the list screen's detail pane |
| Produkte | `ProductsScreen` (the price matrix, one card per Holzart/category, prices editable in place, no explicit save) | `CategoriesScreen` for managing the attribute catalog itself |
| Vordrucke | `TemplatesScreen` | `TemplateEditorScreen` (calibrate field positions in mm, optional background photo of the real paper form, test print) |
| Optionen | `SettingsScreen` | `BasisdatenScreen` (company data, catalogs), `BackupScreen`, `TaxAdvisorExportScreen`, `ContactsTransferScreen`, `LegalScreens` |

**Keyboard-first interaction** (`ui/input/Keyboard.kt`, important given the target device is a tablet + Bluetooth keyboard, not touch-first): Enter/↓ moves to the next field, ↑ to the previous; number fields select their whole content on focus (typing a digit replaces the default rather than appending); a visible thick orange focus ring on every focusable control; drop-downs (`SelectField`) open on Enter, navigate with ↑/↓, a typed letter jumps to the matching option, Esc closes; global shortcuts Ctrl+S save, Ctrl+N new, Ctrl+P preview/print, Ctrl+F search, Esc back (registered per-screen via a `ShortcutRegistry`, see `ui/input/Keyboard.kt` and the `OnShortcut` composable used throughout the screens above).

A shared `CustomerPicker`, `DatePickerField`, and a line-item editor pattern (originally `LineItemEditor` in `InvoiceEditorScreen.kt`; `OrderEditorScreen.kt`'s `EditableOrderLine`/`OrderLineItemEditor` made `internal` and reused by the Offer editor too) are deliberately shared across the three document-editing screens rather than re-implemented per module.

## 7. PDF generation (`print/`)

One `Canvas`-based renderer per document type (`InvoicePdfRenderer`, `OfferPdfRenderer`), fed by a loader that assembles a plain render-data object from the Room entities (`InvoiceRenderDataLoader`, `OfferRenderDataLoader`) so the renderer itself has no database dependency. Drawing is in millimetres converted to PDF points; shared low-level drawing helpers (table rows, wrapped text, the header block) are `internal` in `InvoicePdfRenderer` so `OfferPdfRenderer` reuses them rather than re-implementing table layout.

Three invoice template modes affect only `InvoicePdfRenderer`'s behavior: overlay-on-blank (print only values at calibrated positions, for pre-printed paper), full layout, and form layout (styled like the paper original but on plain paper). Offers always use a complete plain-paper layout (no overlay mode — there's no pre-printed "Angebot" form).

A **draft** of either document type prints with a large diagonal light-grey "ENTWURF"/"Angebotsentwurf" watermark, a title changed to "Rechnungsentwurf"/"Angebotsentwurf – kein gültiges Angebot", and — for invoices — no bank details or payment request (so it can't be mistaken for a real invoice and paid prematurely). File names: `Rechnung_<Nr>.pdf`, `Stornorechnung_<Nr>.pdf`, `Entwurf_<Kunde>_<Datum>.pdf`, `Angebot_<Nr>.pdf`, `Angebotsentwurf_<Kunde>_<Datum>.pdf`.

Output goes to the Downloads folder via `MediaStore` (API 29+) or direct file write (API ≤28), and/or the Android print framework (`PrintManager`), and/or the share sheet via `FileProvider`.

Further renderers: `DeliveryNotePdfRenderer` (Lieferschein), `ReminderPdfRenderer`, `ReceivedInvoicePdfRenderer` and `PurchaseOrderPdfRenderer` (Bestellung: supplier article numbers, expected delivery date, net total „zuzüglich Umsatzsteuer“; the Einkauf app gets the file from Kontor). E-invoices (ZUGFeRD/XRechnung) are in `einvoice/`.

## 8. Backup & data safety (`domain/backup/`)

A daily `WorkManager` job (`BackupWorker`) writes an encrypted ZIP of the whole SQLite database file plus any saved PDFs/photos to a Storage-Access-Framework-picked folder (commonly Google Drive's local sync folder — the app itself never talks to any cloud API). Encryption (AES-256-GCM, PBKDF2-HMAC-SHA256 key derivation, 600,000 iterations) is the default the moment a target is picked — the password-setup dialog opens right away rather than needing a separate opt-in step — though it can still be turned off. The password itself is stored encrypted at rest under an Android Keystore-backed AES key, not as plain text in SharedPreferences (`BackupConfig`/`BackupPasswordCrypto`). A readable `daten_lesbar.json` copy is included alongside the encrypted archive for a human to sanity-check. Restoring rejects a backup file claiming an absurd PBKDF2 iteration count or decompressing past 500 MB, guarding against a maliciously crafted file (`BackupArchive.read`/`.decrypt`). Restore itself replaces the database file and restarts the app (`ui/RestartActivity.kt`, its own short-lived process) because Room needs a cold instance against the new file. A list screen shows a warning banner if no backup has succeeded in 3 days, and if a chosen target has no password set.

Before it collects the data, the backup refreshes Kontor's copy of areas that were handed to an extra app under the earlier take-over (`BelegeMirror`, `ZeitenMirror`). The backup copies the whole database, so all tables of §4 are included; `daten_lesbar.json` is only the readable extract.

## 9. Testing

Everything runs on the JVM, no emulator/device needed: `./gradlew testDebugUnitTest`. Robolectric provides the Android framework classes; Roborazzi renders real Compose UI to PNG screenshots (`app/build/guide-shots/`) as a side effect of the same tests that assert behavior — the screenshots embedded below came from this run, not separate manual capture.

**One test class per `@Test` method is a hard rule here**, not a style preference: `AppDatabase`/`BusinessSettingsRepository` are process-wide singletons, and Gradle's `forkEvery = 1` forks a fresh JVM per test *class*, not per method — two `@Test` methods in one class share a stale cached database across Robolectric's per-method `Application` reset and fail with spurious foreign-key errors. Every test file in this repo either has exactly one `@Test` per class, or multiple small classes in one file (see `InvoiceRules061Test.kt`, several one-test classes in a single `.kt` file).

Test methods on 22.12.2026 (counted `@Test`, not run for this update): `:app` 524, `:scanner` 46, `:einkauf` 39, `:termine` 35, `:verbund` 32, `:zeiten` 17, `:belege` 15. They cover rules, Room migrations, repositories, the Verbund calls, backup safety and screenshot tests of user flows.

**Caveat, stated plainly**: Robolectric has no real `PdfDocument` implementation, so PDF rendering is tested by drawing to a plain bitmap canvas instead, and the actual print/share/save *buttons* are only checked for presence, never actually tapped through to a real PDF. Real-device verification: device tests by Claas are running in the test week since 21.12.2026, and the results are kept in the test protocol. Print, share and PDF save are not yet confirmed as passed.

## 10. Build & signing

- First-time setup in a clean environment: Android SDK (platform 36, build-tools 36.0.0), `ANDROID_HOME` set; if Maven Central rate-limits (`429`), add a Gradle init script pointing at Google's mirror (`https://maven-central.storage-download.googleapts.com/maven2/` — see `app/build.gradle.kts`'s `robolectric.dependency.repo.url` for the exact URL already used for Robolectric's own downloads).
- One Gradle product flavor, `general` (`app/build.gradle.kts`). The former `loechner` flavor with the pilot user's preloaded customer list was removed on 13.12.2026; everyone gets the same build. Task names stay flavor-qualified (`assembleGeneralRelease`, `testGeneralDebugUnitTest`).
- Debug build: `./gradlew assembleGeneralDebug` → auto-signed with the default Android debug keystore, installs fine for sideload testing, cannot overwrite a differently-signed install of the same app on the same device.
- Release build for hand-over: built unsigned; Claas signs.
- Local signing setup: needs `keystore.properties` in the project root (gitignored, never committed) pointing at a `.p12` file — format documented at the top of `app/build.gradle.kts`. No signing key is in this repository.

## 11. Explicitly out of scope / known gaps (don't infer these are missing by accident)

- **No POS/cash-register/TSE functionality**, and none is planned as a capability of this app — see `docs/business-process-map.md` and `docs/decisions-log.md` (05.11.2026 entry) for the reasoning. A future feature may *import* a cash register's own standard export (DSFinV-K) for reporting, but will never record a sale itself.
- **No cloud sync, no accounts, no multi-user support yet** — "Team & Abgleich" is a planned future module, not built.
- No order numbering, and no ongoing order/invoice sync beyond the initial link (Aufträge & Lieferungen).
- Print, share and PDF save are not yet confirmed on a real device: device tests by Claas are running in the test week since 21.12.2026, results are kept in the test protocol (§9).
- No GoBD certification. No online banking (bank statements are read from files). Recurring invoices and basic dunning (Mahnwesen) exist since. DATEV-Format (EXTF) files are part of the tax-advisor export since 0.9.6 (preview; see decisions log 05.12.2026). Since 0.9.6 there is also a "Belege & Ausgaben" package (`belege/`: expense receipts with photo/PDF, monthly bank statement files; tables `expenses`, `bank_statements`, DB v24) whose data goes into the tax-advisor ZIP (`Belege/`, `Belege.csv`, `Kontoauszuege/`) and the DATEV "Ausgaben" batches. (ZUGFeRD/XRechnung exist since 0.9.x.)


## 12. The app family (as of 22.12.2026)

Six Android apps are built from this repository. **All app data is in Kontor's database** (decision 19.12.2026); the other
apps read and write it on the device through a signature-protected contract. No `INTERNET` in any of them, no server, no account.

### 12.1 Gradle modules

| Module | Kind | App id (release; test builds add `.unterwegs`) | versionCode | What it is |
|---|---|---|---|---|
| `:app` | application | `de.chc.rechnung` | 768 (0.9.52) | **Kontor** – everything else, the database, backup. |
| `:belege` | application | `de.chc.belege` | 12 | **Belege & Ausgaben** – receipts, bank statements, payment booking. |
| `:zeiten` | application | `de.chc.zeiten` | 6 | **Zeiten & Projekte**. |
| `:scanner` | application | `de.chc.scanner` | 11 | **Scanner** – multi-page scans, on-device text recognition, searchable PDF, table → CSV, hand-over to Kontor. |
| `:einkauf` | application | `de.chc.einkauf` | 8 | **Einkauf & Lager** – suppliers, purchase orders, goods received, stock. No own database. |
| `:termine` | application | `de.chc.termine` | 5 | **Termine & Einsatz** – appointments, series, reminders, phone calendar. No own database. |
| `:verbund` | library | – | – | The contracts: constants, payload formats, client helpers. No UI, no database, no third-party dependency. |
| `:ui-kit` | library | – | – | Shared look: themes, fonts, UI components, keyboard handling (packages stay `de.chc.rechnung.ui.*`). |

Belege and Zeiten compile some Kontor sources by copying them at build time (`syncKontorShared` in their
`build.gradle.kts`) and have a small `de.chc.rechnung.RechnungApp` of their own.

### 12.2 The Verbund contract (`:verbund`)

- Permission `de.chc.kontor.permission.VERBUND` (`protectionLevel="signature"`): only apps signed with the same key can
  call each other. Test builds use a separate name (`-PverbundTag=TEST`).
- Kontor exports a ContentProvider (`KontorVerbundProvider`) answering `call(method, …)` with JSON. One contract per
  module: `KontorBelegeContract`, `KontorZeitenContract`, `KontorEinkaufContract`, `KontorLagerContract`,
  `KontorTermineContract`, `KontorKontakteContract`, plus `contract`, `entitlements`, `business.taxStatus` and the look.
  Kontor assigns ids and numbers; the apps never invent them.
- `VerbundChanges`: Kontor notifies the module apps when their tables change, and they reload.
- Activities: `SCANNER_HANDOVER` (scanned receipt into Kontor) and `OPEN_RECORD` (open an invoice, offer, order or
  received invoice in Kontor).

### 12.3 Old module data

Belege and Zeiten used to keep their own database. They now use remote DAOs (`belege.dao`, `zeiten.dao`) that run on
Kontor's tables. Data still in an old database goes to Kontor with „Daten an Kontor zurückgeben“: one call with a batch
id, one transaction, the id stored in `handback_batches`, so a retry cannot import twice. The app empties its old
database only after comparing Kontor's result with its own. The request also says which records these are and a
fingerprint of all their values (`verbund/HandbackContent`); Kontor keeps both with its answer. So the same data from a second
phone are not imported again, and another version of them is refused: the app then deletes nothing and says why. If data had been taken over from Kontor earlier
(`BelegeMoved`/`ZeitenMoved`), Kontor refreshes its copy from the app once and makes the area normal again.

### 12.4 Contacts, Einkauf and Lager

- Contact recognition (`domain/ContactMatcher`): a scanned or e-invoice sender is compared with stored tax id, IBAN,
  e-mail, phone, name with postcode and street. It only suggests; the user confirms.
- Purchase orders are numbered `B-YYYY-NNN`. For an incoming supplier invoice, `einkauf/OrderMatching` suggests the open
  order (supplier article numbers, else same line texts, else the supplier's only open order).
- Stock (`einkauf/Lager`) is the sum of append-only movements. Before every stock read, Kontor compares what documents
  should have booked with what they have booked and adds the difference: received purchase quantities in, delivered orders
  out, finalized invoices out (not imported, storno or made from an order). Pack units of a source are converted to the
  article's unit. Booking starts on the day stock keeping is switched on for an article.

### 12.5 Termine: phone calendar and reminders

Both are settings with „aus / bei jedem Termin fragen / immer“. Calendar „fragen“ hands the appointment to the calendar
app (no permission); „immer“ writes and updates it (calendar permission). Reminders are inexact (they can come a few
minutes late), with a lead time of 15 minutes, one hour or one day, one alarm at a time, set again after a restart.

### 12.6 Building and testing

- Test builds: `./gradlew -Punterwegs -PverbundTag=TEST :app:assembleGeneralRelease :belege:assembleRelease :zeiten:assembleRelease :scanner:assembleRelease :einkauf:assembleRelease :termine:assembleRelease`;
  signing: see `docs/dev-environment-setup.md` and `docs/working-guidelines.md`.
- Unit and screenshot tests: `testGeneralDebugUnitTest` for `:app` (long: about 30 minutes; own JVM per class),
  `testDebugUnitTest` for every other module.
- Every release check: no `INTERNET` permission (`aapt dump permissions`), `allowBackup` off.
- Files for Claas can be put on a password-protected web folder with `tools/ablage/` (build tooling, not part of any app).

## Appendix: current screens (screenshots)

Captured from the actual running UI via the Roborazzi test harness (tablet, 2000×1200 landscape unless noted `_hq` = 2666×1600, the marketing-screenshot qualifier) — not mockups, not hand-drawn, genuine renders of this codebase's Compose UI as of 05.11.2026. Delivered as a `screenshots/` folder alongside this document.

| File | Shows |
|---|---|
| `01_app_start_navrail.png` | App opened, tablet nav rail (5 entries shown here — pre-dates the Aufträge/Angebote additions; current rail has 7, see §6) |
| `02_kunde_angelegt.png` | A customer saved and selected in the Kunden list |
| `03_rechnung_entwurf_editor.png` | Invoice editor: a draft with line items and the running total |
| `04_rechnung_vorschau.png` | Invoice preview (finalized), page + ⋮ menu |
| `05_zahlung_bezahlt.png` | Payments card, fully paid |
| `06_stornorechnung.png` | A Stornorechnung's preview, referencing the invoice it cancels |
| `07_backup_einstellungen.png` | Backup settings screen |
| `08_auftraege_liste.png` | Aufträge list (empty-state + new-order action) |
| `09_auftrag_editor.png` | Order editor: a draft with line items |
| `10_auftrag_bestaetigt.png` | Order confirmed — "Rechnung öffnen" tap-through now visible |
| `11_angebote_liste.png` | Angebote list |
| `12_angebot_editor.png` | Offer editor: a draft with line items |
| `13_angebot_abgeschlossen.png` | A finalized offer — "In Rechnung umwandeln", Angenommen/Abgelehnt |
| `14_telefon_mehr_sheet.png` | Phone layout: the "Mehr" bottom sheet |
| `15_pdf_rechnung.png` | Rendered invoice PDF page |
| `16_pdf_stornorechnung.png` | Rendered Stornorechnung PDF page |
| `17_pdf_angebot.png` | Rendered Angebot PDF page |
| `18_marketing_start_hq.png`, `19_marketing_kunden_hq.png` | Higher-resolution marketing renders of the invoice list and customer screens, invented business data |

**Not screenshotted — no existing test currently captures these, don't read anything into the omission beyond that:** the Produkte price matrix, the Vordruck/template calibration editor, Optionen/Basisdaten, and the Kunden-Historie (customer billing history) screen. All exist and work; a developer rebuilding this should expect to find them in `ui/screens/ProductsScreen.kt`, `TemplateEditorScreen.kt`, `BasisdatenScreen.kt`/`SettingsScreen.kt`, `CustomerHistoryScreen.kt`.
