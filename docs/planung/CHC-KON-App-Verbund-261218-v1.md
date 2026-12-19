# Kontor app family: how separate apps work together offline (design v1, S, 18.12.2026)

For M (#26; originally Z #14 point 2, #15, #16). **Design only, no code.** Applies to the main app „Kontor“ and the
module apps (Modul = separate app with its own Play entry): **Scanner** (first, separate from day one), **Belege &
Ausgaben** and **Zeiten & Projekte** (extracted later), and later Bank and the Fahrer-App.

Points marked *(verify)* are from my knowledge of Android/Play and must be checked on a device or in the Play Console
before building on them.

## Summary

- **Each app owns its data** in its own database. Other apps get it only through a **versioned contract** offered by
  the owner: a `ContentProvider` protected by a **`signature` permission**, so only apps signed with our key can call
  it. This is the same pattern as today's in-app interfaces (`OpenInvoiceList`, `BelegeExportSource`, …).
- **The Scanner owns no business data.** It hands results over to Kontor as a one-shot **intent with a FileProvider PDF
  and a versioned JSON**, sent to a signature-protected receiver. It builds on Z's 749 `eingang/` hand-over. Without
  Kontor, the Scanner shares PDF/CSV through the normal Android „Teilen“.
- **Critical, decide before the first module upload: all apps must be signed with the same app-signing key in Play.**
  With Play App Signing, each new app gets its *own* Google-generated key by default. The `signature` permission between
  our apps would then fail for good. The Play Console offers „use the same key as another app in this account“ at
  enrollment *(verify the exact option)*.
- **One purchase for several apps:** Play has no cross-app subscription. **The main app sells the subscriptions** (base;
  base + modules); module apps ask Kontor over the signature channel what is unlocked. A module used *without* Kontor
  (only the Scanner, by decision) sells its own small subscription.
- **INTERNET:** Play Billing itself talks to the Play Store app on the device, but a dependency of the library adds
  `INTERNET` (logged 17.12.). Removing it in the manifest is untested. This is the one point where the „no INTERNET“
  rule may bite; it needs a device test before Billing goes into any app.

## 1. Who owns which data

| App | Owns (its own database + files) | Reads from others | Writes to others |
|---|---|---|---|
| **Kontor (main)** | business settings, customers, products, invoices, offers, orders, payments, received e-invoices, issued-PDF archive, subscription state | Belege: export parts for the tax-advisor ZIP; Zeiten: billable hours | none (it only offers interfaces) |
| **Belege & Ausgaben** | receipts, splits, corrections, bank statements, bank lines, CSV mappings, receipt files (today `BelegeBackupPart.TABLES` + `filesDir/belege`) | Kontor: open invoices (bank matching), Kleinunternehmer flag | Kontor: book a payment (`PaymentBooking`) |
| **Zeiten & Projekte** | projects, time entries, own settings | Kontor: customers, orders | Kontor: create an invoice draft from hours (like `DraftInvoiceFromOrder`) |
| **Scanner** | **no business data.** Only its own: quota counter, the 7-day window state, the last scans until handed over or deleted | Kontor: installed? paid? Kleinunternehmer? (for the form) | Kontor: hand-over of a result (old invoice, receipt, customers, articles + scan PDF) |

Rule: **writes always go through the owner's interface** (the owner validates, numbers and stamps, e.g. level-B
corrections). No app opens another app's database file.

## 2. Channel

| | ContentProvider + `signature` permission | Intent + FileProvider hand-over |
|---|---|---|
| Good for | ongoing reads/queries (open invoices, customers), small calls (book a payment), export parts | one-shot hand-over of a finished result with a file (Scanner → Kontor) |
| User sees | nothing (background) | the target app opens, and the user confirms („Übernehmen“) |
| Works if the target app is not running | yes (the system starts the provider) | yes (starts the activity) |
| Security | only our key (signature permission), plus a per-call check of the caller package | exported activity protected by the same signature permission. The public „Teilen“ entry stays open but treats input as an untrusted file (as today) |
| Versioning | `call("contract")` returns the version; each method is versioned; unknown versions answer „please update“ | JSON with `"v": 1`; the receiver accepts ≤ its version and says so calmly otherwise |

**Decision proposal:**

- Providers for module ↔ Kontor data.
- Intents for Scanner → Kontor results.
- Not `sharedUserId`, which is deprecated and can't be added after release.
- Not a shared database file.

**Contract shape (sketch):** authority `<package>.verbund`, permission `de.chc.kontor.permission.VERBUND`
(protectionLevel `signature`). It is declared identically in **every** app, so it exists whatever is installed first
*(verify: Android rejects a second app that declares the same permission with a different signature – this is what we
want)*. Methods map 1:1 to today's Kotlin interfaces:

- Belege's: `BelegeExportSource.forPeriod` → `call("belege.export", period)` returns counts, missing months, bookings
  as JSON, and the ZIP parts as file descriptors (`openFile`).
- Kontor's: `OpenInvoiceList` → `query("invoices/open")`; `PaymentBooking.book` → `call("payments.book", …)`.
- Kontor's: `entitlements` → `call("entitlements")` (see 6).

Every app keeps an in-process implementation of the same interface for tests, as `BelegeBoundaryTest` guards today.

**Scanner entry into Kontor:** Z's 749 `eingang/` receiver stays the public „Teilen“ door (any app, any file: guess
type → user picks target). Next to it comes a **second, signature-protected activity `eingang/scanner`**. It takes
`{v, art: RECHNUNG_ALT|BELEG|KUNDEN|ARTIKEL, fields…, pages: n}` plus the PDF via `FLAG_GRANT_READ_URI_PERMISSION`, and
opens the right editor pre-filled as a suggestion („Übernehmen“). Note Z's change today: the FileProvider authority is
`${applicationId}.fileprovider`, so the Scanner must take the authority from the intent's Uri, never hard-code it.

## 3. Install detection

- Android 11+ hides other apps unless declared. Every app lists its siblings in `<queries>` (`<package
  android:name="…"/>` per app, including the `.unterwegs` test variants) *(verify: `<queries>` with `<provider
  android:authorities>` is an alternative)*.
- **„Installed“ = package present and signed by us** (compare the signing certificate, not only the name), **and**
  `call("contract")` answers.
- Kontor shows modules under „Mehr“: installed → open; not installed → Play page. The Play link is the only
  „online“ action, and it is the Play Store app's, not ours.

## 4. One app missing or uninstalled

| Situation | Behaviour (calm, no alarms) |
|---|---|
| Scanner without Kontor | Works standalone: scan, read, „Teilen“ as PDF with a text layer or as CSV. No 7-day window (needs paid Kontor). |
| Kontor without modules | As today minus the extracted areas. A short hint card with the Play link where the area used to be. |
| Module without Kontor (Belege, Zeiten) | **Proposal:** they open, show a calm „Belege & Ausgaben arbeitet zusammen mit Kontor – bitte Kontor installieren“ with the Play link, and keep the existing data readable and exportable. No new entries that need Kontor data. |
| Module uninstalled | **Android deletes its data with it.** We can't intercept this. Protection: Kontor's backup includes module data (section 5), and the tax-advisor export reads Belege live, so recent data is also in past exports. Kontor shows „Belege & Ausgaben ist nicht installiert – Ihre letzte Sicherung vom … enthält die Belege“. |
| Kontor uninstalled | All main data is gone (as today); modules fall back to the row above. The backup reminder already covers this. |
| Version mismatch | The older side says „Bitte aktualisieren Sie <App>“, with the Play link; reading stays possible. Never block reading of the user's own data. |

## 5. Backup and export across apps

- **One backup for the user, run by Kontor** („Gesamtsicherung“): Kontor's backup asks each installed module through
  `call("backup.export")` for a sealed part (its tables + files as one ZIP stream via `openFile`). It stores the parts
  inside its own backup file (`module/belege.zip`, …). Restore runs the other way: Kontor hands each part to the module
  (`call("backup.import")`).
  - If a module is not installed at restore time, the part is kept and offered when it is installed.
  - Each module can also back itself up alone (same part format), for users without Kontor (Scanner: nothing to back
    up).
- **Tax-advisor export** stays in Kontor and pulls Belege through the provider. Today's `BelegeExportSource.zipParts()`
  is exactly that content.
- **Support copy:** each app anonymises its own part (`BelegeBackupPart.anonymiseForSupport` today).

## 6. One purchase covering several apps

- **Facts *(verify in the Play Console)*:**
  - Play subscriptions belong to one app (package); a purchase made in app A is not visible to app B's
    `BillingClient`.
  - The same developer account may offer several subscriptions in one app (base, base + Scanner, „Komplett“).
- **Proposal: Kontor is the shop.** Every bundle is a subscription product **in Kontor**. Kontor checks it with
  `queryPurchasesAsync` (answered by the Play Store app on the device). It stores `{product, validUntil, checkedAt}`
  and answers modules via `call("entitlements")` → `{scanner: true, belege: true, until: …}`.
- **Scanner alone** (by decision useful without Kontor): its own small subscription in the Scanner app, for users
  without Kontor. If both exist, the Scanner uses whichever is active; we never charge twice knowingly, and the Scanner
  points Kontor users to the bundle.
- **Offline and generous:** the Play Store answers from its local cache. If it can't answer (no network for weeks), the
  last known paid state stays valid for a grace period (**proposal: 30 days after `validUntil`**) before anything is
  limited. When limited: read-only, never data loss (as logged 17.12. for the end of a subscription).
- **Play policy *(verify, lawyer)*:** unlocking features in a module that were bought via Play Billing in our other
  app. My reading: allowed, because it is the same developer and was paid through Play. Needs a check against the
  current Payments policy before we promise bundles.
- **INTERNET (the rule bites here):**
  - The billing library's dependency `transport-backend-cct` adds `INTERNET` + `ACCESS_NETWORK_STATE` (logged 17.12.).
  - Option a: remove both in the manifest (`tools:node="remove"`) and test purchase, renewal and restore on a real
    device with a test account.
  - Option b, if a fails: only Kontor (the shop) carries Billing. Modules never need Billing except the standalone
    Scanner subscription, so at most two apps are affected.
  - The privacy texts follow the result.

## 7. The Scanner's questions to Kontor

| Question | How | Fallback |
|---|---|---|
| Is Kontor installed (and ours)? | `<queries>` + signature check + `call("contract")` | treat as not installed → standalone |
| Is Kontor paid? (7-day window) | `call("entitlements")` → `base: true, until` | not paid → normal free quota (5/month, carry-over 1 month, max 10) |
| Kleinunternehmer? | `call("business.taxStatus")` | ask in the form |
| Where does a receipt go? | Belege installed? → Belege's hand-over; else Kontor's in-app Belege area (as long as it exists) | Kontor decides (it knows whether Belege is extracted) |

The 7-day window state (start day, end) lives in the Scanner. Starting it asks Kontor once for `entitlements`. Within
the 7 days, a later failed check never ends it early (generosity).

## 8. Moving today's in-app data out (Belege, Zeiten)

1. **Kontor release N** gets the provider endpoint `call("handover.belege")`. It streams `BelegeBackupPart.TABLES` +
   `filesDir/belege` as one part, and it can hand over **repeatedly**.
2. **Belege app v1** on first start: „Ihre Belege aus Kontor übernehmen?“ → pulls the part → imports → verifies counts
   and sums → `call("handover.belege.confirm")`.
3. Kontor keeps its copy **read-only** after the confirm (the area shows „Belege liegen jetzt in der App Belege &
   Ausgaben“ + open button). It deletes only after a later release and a user confirmation, never automatically on the
   same day. If the module is uninstalled before that, the data is still in Kontor.
4. Ids stay stable (same primary keys), so links in correction logs and exports keep working. Zeiten follows the same
   recipe (Z's preparation).
5. Tested with the backup round-trip test that exists today, extended to two apps (Robolectric can run two providers
   in one test process *(verify)*).

## 9. Signing (why it matters, after today's temp-key episode)

- Android only updates an app with the **same signature**. A different key means uninstall, and with it all offline
  data is lost. That is why today's temp builds are a separate app (`.unterwegs`).
- For the family, the key is also the **security boundary**: the `signature` permission works only if all apps share
  one signing certificate.
- Therefore:
  1. One **upload key** for all apps, kept safe and backed up in two places. Claas only; never in a session.
  2. In Play App Signing, enrol every module app with **the same app-signing key as Kontor** *(verify the console
     option; it must be chosen at the first upload of each app and cannot be changed later for existing installs)*.
  3. Debug/test builds use one shared debug key; test variants keep a suffix so they never collide with the real ones.
  4. Key rotation (`v3` signing lineage) is possible later but must then be done for **all** apps together.

## 10. Decision points for Claas (with my recommendation)

1. **Channel:** provider with signature permission for data, intents for Scanner hand-overs. → **Yes**
   (recommended).
2. **One app-signing key for all Kontor apps in Play** (decide before the first module goes to Play). → **Yes,
   mandatory**. Without it, the apps can't trust each other.
3. **Where purchases happen:** Kontor sells all bundles; modules ask Kontor; only the Scanner has its own small
   subscription for users without Kontor. → **Yes**.
4. **Offline grace for subscription checks:** 30 days after the last known end date before limiting, and then
   read-only, never deletion. → **30 days** (preference question; could be a fixed company rule, not a user setting).
5. **INTERNET and Billing:** device test of removing `INTERNET` from the billing library first. If it fails, Billing
   only in Kontor and the Scanner, and the privacy text says why. → **Test first, then decide** (needs a real device and
   a Play test account; blocks Billing work).
6. **Module without Kontor (Belege, Zeiten):** shows existing data read-only + „Kontor installieren“, no new entries.
   → **Yes**. Alternative: fully standalone like the Scanner, which is more work and duplicates customers.
7. **Backup:** one „Gesamtsicherung“ run by Kontor that includes module parts; modules can also back up alone. →
   **Yes**.
8. **Data move on extraction:** Kontor keeps a read-only copy after the hand-over, deleted only later with the user's
   OK. → **Yes** (generosity: no data loss path).
9. **Scanner → Kontor entry:** a signature-protected `eingang/scanner` activity next to the public „Teilen“ door. →
   **Yes**, built on Z's 749 code.
10. **Play policy check** (cross-app unlock of Play-bought subscriptions) and a lawyer look at the privacy texts before
    promising bundles on the website. → **Yes**, before the bundle prices go public.

## Open technical checks (for the build phase)

- `<queries>` + signature check on Android 11–15; permission declared in every app (install order A→B and B→A).
- Billing without `INTERNET` (decision 5).
- The Play Console option for a shared app-signing key across apps in one account (decision 2).
- Two-app Robolectric test for provider contracts, or an instrumented test on a device.
