# CHC-KON-M11-Review-P1-P2-P6 – wave-1 packages against app 0.9.13 („729“)

Status: 10.12.2026, v1 · From: Claude · Reviewed: package ZIPs P1 v2 (261209), P2 v1, P6 v1 (specs byte-identical to branch `claude/sharp-ride-u4hvcl`) · App: branch `claude/eager-ride-0wcwep`, commit „729“ `b905f4a` (versionName 0.9.13, **versionCode still 728** – see 6.1) · Scope as asked: feasibility, gaps and inconsistencies in industry specifics, real-life fit of the use cases, and anything else that makes the app industry-specific. The term „Berufsgruppe“ is kept as is.

---

## Summary

1. **The content of P1, P2 and P6 is sound and honest.** The specs know their trade, flag every legal point for the experts and say plainly what the app cannot do. Nothing in them claims a feature the app does not have – with one exception inherited from IndustryPackages v3 (recurring invoices, 2.2).
2. **Since 723 nothing has changed for the packages.** Builds 724–729 were UI, GoBD and backup work. Every gap the specs list (H1–H9, I1–I8) is still open at 0.9.13; F2/F6/F12/F14 remain closed.
3. **No package can be loaded yet.** The package mechanism (file, setup questions, verification record) is not built. That is the first blocker for **all** packages, ahead of any content gap.
4. **Four base features unblock almost everything:** service period, printed note / text block per invoice, recurring invoices, deposit/partial invoices (matrix in 4). Built in that order, P6 ships first, then P8/P3, then P2/P5.
5. **New real-life gaps found** (not in the specs): self-billing credit notes for IT freelancers (P6), retention and acceptance in craft final invoices (P2), the EU deforestation regulation for firewood (P1), and a missing exemption note on exempt invoices (all packages with § 4 cases).
6. **Urgent:** P6 expert item 1 (who must issue e-invoices from 1.1.2027) takes effect in three weeks and touches an existing app text and the website.

---

## 1. Feasibility per package (at 0.9.13)

| Package | Ship set today | Blocked by | Recordable today |
|---|---|---|---|
| P1 Brennholz | **content complete**; F-gaps closed in 723 | package mechanism; expert items 1 and 3 (firewood VAT, delivery) | P1 guides (price table, phone order, delivery note with signature, cash, season price change) |
| P2 Handwerk | P2-01, P2-04 (with Reverse Charge), P2-05 | **H1 partial/final invoices** (release blocker); H2 note for § 35a | quote → invoice; § 13b invoice |
| P6 IT & Beratung | P6-02, P6-05, P6-08 | **I1 service period** (ship set); I2 recurring (P6-04); I5 customer VAT ID on the PDF | e-invoice, reminder, XRechnung |

Order P1 → P6 → P2 (v3, 2a) still holds. P6 needs only small base features (I1, I3, I5), P2 needs a large one (H1).

## 2. Inconsistencies

1. **„Gruppe“ vs „Berufsgruppe“.** P1/P2/P6 label the identity card „Gruppe, Version“; the English specs say „user group (G01–G13)“. Proposal: „Berufsgruppe“ in all German texts (done in P3/P5/P8). A one-word change in `p1/p2/p6(.de).js` – not made without your go.
2. **Recurring invoices.** IndustryPackages v3 says „M12 Wiederkehrende Rechnungen (now main app)“ for P3, P5, P6, P7, P8. At 0.9.13 they do not exist (only instalments on one invoice). P6 lists this correctly as I2; v3 should be corrected – it was the reason for P8 in wave 2.
3. **Older P1 copy on the main branches.** `docs/strategy/CHC-KON-M11-P1-Brennholz-261208-v2.md` has the same name and version as the branch copy but lacks the 09.12. update note. Two files, one version number, different content – against the naming rule. Proposal: remove the old copy or bump the branch copy to v3.
4. **Text blocks assume a per-invoice choice the app does not offer.** All specs define several intro and note texts per case (e.g. P2 TB-07 § 35a only for private customers). The app has **one** global `introText` and `closingText` and no printed per-invoice note. Until H2/I7 exists, a user can only pick one intro text for all invoices. The guides should say so where they rely on it.
5. **Price-table dimension in P2/P6 is provisional** while the decision „price matrix as entry vehicle“ (v3, decision 5) is open. In P3/P8 I propose hourly-rate tables instead of v3's matrices – the same question again; one decision for all packages would help.

## 3. Real-life applicability – gaps in the industry specifics

### P1 Brennholz
| # | Gap | Why it matters | Proposal |
|---|---|---|---|
| B1 | **EU deforestation regulation (EUDR)** covers firewood (HS 4401). Firewood sellers who place wood on the market need a due-diligence statement; micro and small operators got later dates and simplifications. **My knowledge ends mid-2026 – the dates and the simplified rules must be checked.** | Steven and every firewood seller; a seller who doesn't know is exposed | Expert/FAQ item: „Gilt die EU-Entwaldungsverordnung für mein Brennholz?“; no app feature unless the experts say a reference number must appear on invoices or delivery notes |
| B2 | Cash on delivery and payment type per payment (F5) still open | partial cash, rest by transfer is common | stays on the list (F5, later) |

P1 already covers moisture (Restfeuchte), 1. BImSchV, volume units and conversion, delivery zones and pellets – nothing else missing that I can see.

### P2 Handwerk
| # | Gap | Why it matters | Proposal |
|---|---|---|---|
| H11 | **Retention (Sicherheitseinbehalt)** – business customers often keep 5 % of the final invoice as a warranty security | the open amount differs from the invoice total; payments look „incomplete“ forever | FAQ + text block; later: „Einbehalt“ as a payment state (partial payment that is expected) |
| H12 | **Acceptance (Abnahme)** triggers the final invoice; for construction contracts the final invoice must be verifiable (prüffähig) | P2-03 starts „bei Auftragsende“ – real trigger is the Abnahme | Checklist item „Abnahme erfolgt (Datum)“; expert question on § 650g BGB / VOB/B |
| H13 | **VOB/B vs. BGB contract** changes the rules for partial invoices (§ 632a BGB / § 16 VOB/B) | P2-03 rules differ | One setup question or FAQ; expert item |
| H14 | Skonto: the app does **not** compute it on outgoing invoices (only in Belege/DATEV) – answers H9 | many craft invoices offer 2 % Skonto | text block only, as the spec already proposes |

### P6 IT & Beratung
| # | Gap | Why it matters | Proposal |
|---|---|---|---|
| I9 | **Self-billing credit notes (Gutschriftsverfahren).** Many IT freelancers work through agencies that **issue a credit note** instead of receiving an invoice (§ 14 Abs. 2 S. 2 UStG). The freelancer writes no invoice – but the income must appear in turnover, the § 19 counter and the tax-advisor export | without it the app's turnover and KU counter are wrong for these users | Main-app gap: „Gutschrift erhalten“ as an income entry (like imported invoices, but counted as revenue); guide + FAQ; expert item |
| I10 | Exempt training (§ 4 Nr. 21, V5) – the app prints **no exemption note** for rate ZERO (see 5, X1) | an exempt invoice without the note is incomplete | X1 |
| I11 | Contract work with a fixed monthly cap or hour budget („Kontingent“) | common with retainers | later, with recurring invoices |

## 4. What makes the app industry-specific – base features × packages

| Base feature (IDs) | P1 | P2 | P6 | P5 | P8 | P3 | P4 | P7 |
|---|---|---|---|---|---|---|---|---|
| **Package mechanism** (file, setup questions, verification record) | ● | ● | ● | ● | ● | ● | ● | ● |
| **Leistungszeitraum** (I1 = H3 = R2 = G3 = D5) | | ○ | ● | ○ | ○ | ○ | | ○ |
| **Note / text block per invoice + placeholders** (H2 = I7 = D3/D4) | ○ | ○ | ○ | ○ | ○ | ○ | ○ | ○ |
| **Recurring invoices, with season months** (I2 = R1 = G1) | | | ○ | | ● | ● | | ● |
| **Deposit / partial + final invoice** (H1 = D1) | | ● | ○ | ● | | | | |
| § 35a labour-cost line (H4 = R5 = G4) | | ○ | | | ○ | ○ | | |
| Customer flag → rate (I4 = H5 = R4) | | ○ | ○ | ○ | ○ | | | |
| Units „Monat“, „Einsatz“ (I3 = R3 = G2) | | | ○ | | ○ | ○ | | ○ |
| Payment type Lastschrift + mandate (R8 = G9) | | | | | ○ | ○ | | ○ |
| Exemption note on the PDF (X1) | | | ○ | | | | ● | ● |
| Vouchers / multi-visit cards | | | | ○ | | | ● | |
| Payer ≠ participant | | | | | | | | ● |

● blocks the package's ship set · ○ needed by at least one guide or text.

**Proposed main-app order** (for your decision): 1. package mechanism → 2. Leistungszeitraum + per-invoice note with placeholders (small/medium; P6 ships) → 3. recurring invoices with season months (P8, P3 ship; P6-04) → 4. deposit/partial invoices (P2, P5 ship). Small items alongside: units, X1, I5, customer flags.

Besides features, „industry-specific“ also means **the app speaks the trade's language**. Cheap wins: package labels for existing fields („Objektadresse“ for the delivery address, „Leistungsnachweis“ for the delivery note, „Baustelle“ for P2), per-package dashboard tiles (part 13) and hiding documents a trade never uses (part 6). All three need only the package mechanism.

## 5. Cross-cutting app findings (code, 0.9.13)

| # | Finding | Where | Effect |
|---|---|---|---|
| X1 | **No exemption note for rate ZERO on the PDF.** `taxNote()` prints only the § 19 and § 13b notes; ZERO („0 % steuerfrei (§4 UStG)“) prints nothing (the XML says „Steuerfrei gemäß § 4 UStG“ without the number). An exempt invoice must refer to the exemption (verify § 14 Abs. 4 Nr. 8 UStG) | `InvoicePdfRenderer.taxNote()`, `ZugferdXml.kt:75` | affects P6 V5, P4, P7; also the generic label „§4 UStG“ is too vague (H8, I6 already note this) |
| X2 | Skonto not computed on outgoing invoices | — | answers P2 H9 |
| X3 | Intro/closing text global only | `BusinessSettings.introText/closingText` | see 2.4 |

## 6. Other points

1. **versionCode not bumped for „729“.** Commit `b905f4a` is labelled 729, but `app/build.gradle.kts` still says `versionCode = 728` (from 728). If 729 was or will be handed over as an APK, two different builds would share 728 – the exact slip CLAUDE.md warns about. Not changed here (dev branch).
2. **E-invoice deadline (P6 item 1).** 1.1.2027 is three weeks away. The app text „Für Kleinunternehmer … genügt das auch nach 2027“ and the website depend on the answer. Send this item to the experts ahead of the rest.
3. **Practice data.** All practice customers use the TEST prefix and invented data – fine. The new packages reuse „TEST Hausverwaltung Ost GmbH“ in P3 and P8 on purpose (same customer type).
