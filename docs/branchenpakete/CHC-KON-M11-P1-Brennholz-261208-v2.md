# CHC-KON-M11-P1-Brennholz – package P1 „Brennholz & Heizmaterial“, complete

Status: 08.12.2026, v2 · Basis: CHC-KON-M11-IndustryPackages v3, CHC-KON-M11-UseCases v1, app code 0.6.2 (branch state 08.12.) · From: Claude · **Specs only, no screens.**

**Changes v1 → v2 (Claas, 08.12.):** delivery is a separate item with four flat-rate tiers, no km billing (F3); general terms (F4); default unit Ster; Stapeln as flat fee; app gaps F2, F6, F12 go on the main-app list; setup questions and verification record adopted for all packages (alternatives recorded in section 0a). New finding F13 (price table needs two dimensions).

**Correction (08.12., after reading the main-app branch `claude/eager-ride-0wcwep`, app 0.9.9):** v1/v2 were checked against an older code state (0.6.2). In 0.9.9: price tables have 1–3 dimensions (**F13 is already solved**); delivery is already a separate line with four zones (Lieferzonen, since 0.7.1: „Lieferung bis 10 km (frei)“, „bis 25 km“, „bis 50 km“, „über 50 km“, pauschal); e-invoice output (ZUGFeRD, XRechnung with buyer reference) exists; Angebote and Aufträge are in progress. Still missing in 0.9.9: F2 (product category field), F6 (practice products – PracticeData keeps prices), F12 (bulk price change). **New risk (F14):** 0.9.9 sets **7 % (REDUCED)** as the default rate of the Brennholz price table and of the four delivery zones. That is exactly expert item 1/3 and not yet verified. No effect for Kleinunternehmer (Steven), but a wrong default for every non-KU firewood seller.

**Update 09.12. (main app 0.9.10, build 723, branch `claude/eager-ride-0wcwep`):** F2 is done as **„Warengruppe“** (free text with suggestions; the term the app uses – read „category“ in part 5 as Warengruppe); F6 done (TEST products removed by „Übungsdaten löschen“); F12 done as **„Alle Preise ändern“** (all / price table / Warengruppe, + % or + €, preview) – guide P1-05 can now be recorded; **F14: Claas chose option b** – 7 % stays the preset for firewood and the delivery zones, and a non-KU user must confirm 7 % or switch to 19 % (card on „Artikel & Leistungen“, text points to the tax advisor). Expert items 1 and 3 stay open; the card is the safety net until they answer. **All P1 app gaps are closed.**

**Purpose:** P1 written out in all parts, as the test of whether the package structure is complete before P2 and P6 are written. Section 0 lists what this exercise found; the parts follow in Claas's priority order (08.12.):

1. VAT/legal defaults and legal text blocks (parts 8, 7) – input for the expert review (Dr. Henke, Jens and others).
2. Typical items, units, categories (parts 4, 2, 5).
3. Document settings (part 6).
4. Customer defaults and identity (parts 9, 1).
5. Guides and test cases (parts 11, 12), plus the proposed new parts 14–17.
6. **Provisional:** price-table structure (part 3), module suggestions (part 10), dashboard focus (part 13).

**Rules (from v3):** no real prices in the package; VAT defaults and legal texts are suggestions the user confirms; everything marked **verify** is checked by the experts before publication and **no verify item is written into a shipped text before that**; all UI and package texts are German.

**Note on sources:** Claude could not open the law texts from this session (gesetze-im-internet.de is not reachable on this session's network). Paragraphs named below are pointers for the experts, not quoted law.

---

## 0. What doing P1 in full showed (results of the completeness check)

| # | Finding | Where | Proposal |
|---|---|---|---|
| F1 | **Unit „Stunde“ is missing** from the v3 unit list, but the item „Sägen vor Ort“ is billed per hour | parts 2/4 | Add „Stunde“ (done in part 2 below) |
| F2 | **The app has no product category field.** Product = name, unit, price, VAT rate, attributes. The „Kategorien“ in the app are attribute categories (Holzart …), not catalogue categories | part 5 | Main-app gap: a category field on Product (small migration). Until then, part 5 cannot be loaded |
| F3 | **Delivery is counted twice.** The price table has „Lieferart: geliefert“ with its own price, and the items include „Lieferung bis 20 km (pauschal)“ | parts 3/4 | **Decided (Claas, 08.12.):** delivery is a separate item with four flat-rate tiers (Stufe 1–4), no km billing. The price table has no Lieferart dimension any more |
| F4 | **Terms differ between v3 and the app.** v3: frisch / luftgetrocknet / kammergetrocknet, Nadelholz, Mischholz, ab Hof / geliefert. App seed (Steven): ofenfertig (trocken) / lagernd (anhin) / frisch (grün), Fichte/Kiefer, Abholung / Lieferung, plus „Stücklänge“ | parts 3/4 | **Decided (Claas, 08.12.):** as general as possible – neutral terms; Steven keeps his own. The package replaces the button „Beispielkategorien für Brennholz laden“ |
| F5 | **Mixed payment (part cash, rest transfer) has no proper payment type.** Zahlungsart is one value per invoice (Überweisung / Bar / Sonstiges) and is printed | guide P1-04 | Short term: the guide uses „Bar“ and records the transfer as a second payment. Later: payment type per payment, not per invoice |
| F6 | **Practice products are not removed** by „Übungsdaten löschen“ (only invoices, payments and TEST customers) | part 17 | Practice products get the prefix „TEST“ and PracticeData removes them too (small change) |
| F7 | **Part 8 is a questionnaire, not a list of defaults.** Whether VAT applies at all depends on the KU answer, and which items are offered depends on what the business sells | part 8 | Part 8 becomes „Einrichtungsfragen“: question → effect (see 8.1) |
| F8 | **No place in the structure for the „mandatory fields check“** (Steuernummer, Bank, address) – an invoice without a tax number is wrong whatever the package says | part 8 | Part of the questionnaire (8.3) |
| F9 | **No place for the invoice layout.** Firewood sellers often want the paper-form style (Formular-Layout), which the app has | part 6 | Part 6 also names the default layout |
| F10 | **No record of who verified what.** Trust depends on it, and packages will be updated when the law changes | part 1 | Identity carries a verification record and a „Rechtsstand“ date (see part 1) |
| F11 | **M8 Einkauf & Bezugsquellen is missing** from the P1 module suggestions, although ModuleProfiles v7 names G01 as a strong M8 group | part 10 | Added (provisional part 10) |
| F12 | **Bulk price change is missing** in the app. Guide P1-05 today means editing every entry one by one | guide P1-05 | **Decided:** main-app gap, before P1 is published |
| F14 | **Unverified VAT default in the main app:** Brennholz price table and delivery zones default to 7 % (0.9.9) | part 8 | Until the experts answer: no rate preset for non-KU users, or ask at setup (Q2). Hand to the main-app instance |
| F13 | **Solved in 0.9.9** (finding was based on 0.6.2). ~~The app's price table needs exactly three dimensions~~ („Für die Preismatrix braucht jede der drei Listen mindestens einen Eintrag“). Without Lieferart, P1 has two (Holzart × Trocknungsgrad) | part 3 | Main-app gap: price table with 1–3 dimensions (fits the 0.7 spec „max. 3 properties“). **New** |

**Overall answer to "is the package comprehensive?":** the 13 parts cover the content well. What was missing is (a) the setup logic (F7, F8), (b) maintenance data (F10), and (c) content beyond guides (story, glossary, FAQ, practice data → parts 14–17). Three findings are app gaps that block loading P1 completely: F2 (category field), F6 (practice products), F12 (bulk price change) – on the main-app list (Claas, 08.12.); F13 was already solved in 0.9.9. F14 (unverified 7 % default) must be resolved before any non-KU user gets P1. F3 and F4 are decided.

## 0a. Alternatives to the two adopted rules (recorded for later review)

Adopted (Claas, 08.12.): **setup questions** for part 8 and a **verification record** in part 1, for all packages. The alternatives considered:

**Setup logic (how VAT/legal defaults reach the user):**

| Option | How | For | Against |
|---|---|---|---|
| **A. Setup questions** (adopted) | 3–5 questions when the package loads; answers set the defaults | User decides consciously; wrong VAT default impossible without a "yes" | One more screen at first start |
| B. Review page | All defaults on one page, pre-filled, „Übernehmen“ | Fastest start | Users tap „Übernehmen“ without reading – the risk Claas named |
| C. Just-in-time | No setup; the app asks when it first matters (KU at the first invoice, rate at the first non-KU line) | Nothing before the first use | Questions come in the middle of work (e.g. on the phone with a customer) |
| D. Package variants | Separate files, e.g. „Brennholz – Kleinunternehmer“ and „Brennholz – mit Umsatzsteuer“ | No logic in the package | Double maintenance; wrong file = wrong VAT for everything |

**Verification record (where the proof of the expert check lives):**

| Option | How | For | Against |
|---|---|---|---|
| **A. In the package file** (adopted) | Per verify item: checked by (role), date, source; plus „Rechtsstand“ shown to users | Travels with the package; updates are traceable | File gets longer; names of experts in a shipped file (consent needed) |
| B. Separate register | Internal list per package version (KB/Drive); package carries only „Rechtsstand“ | Expert names stay internal | Can drift from the file; not visible in the app |
| C. Public statement | Users see „Geprüft von Steuerberater … am …“ | Strongest trust signal | Needs the expert's consent; liability questions for the expert; must be renewed on every change |
| D. Nothing in the package | Only internal docs | Least effort | No way to tell in the app whether a package is current |

Recommendation inside A: record **roles** in the file („Steuerberater“, „Fachanwalt“), keep names in the internal register (B), and decide C only with the experts' consent.

---

## Part 8 · VAT and legal defaults – as setup questions

### 8.1 Setup questions (asked once when the package is loaded; answers can be changed later under Einstellungen)

| # | Question (German, as shown) | Answer → effect | Default |
|---|---|---|---|
| Q1 | „Sind Sie Kleinunternehmer nach § 19 UStG (keine Umsatzsteuer auf Ihren Rechnungen)?“ | Ja → switch „Kleinunternehmer (§19 UStG)“ on; VAT rates per item are ignored; § 19 note printed. Nein → Q2 | **No default** – the user must answer. Help text: „Wenn Sie unsicher sind: Ihre Steuerberatung weiß es. Sie können das später unter Optionen ändern.“ |
| Q2 | (only if Nein) „Bitte prüfen Sie die vorgeschlagenen Steuersätze.“ → list from 8.2 | User confirms or changes each rate | From 8.2, **only verified values** |
| Q3 | „Was verkaufen Sie außer Brennholz?“ (several) – Anzündholz · Holzbriketts · Holzpellets · Dienstleistungen vor Ort (Sägen, Stapeln) | Hides items of part 4 that are not ticked | Anzündholz and Dienstleistungen ticked |
| Q4 | „Liefern Sie aus?“ | Ja → show the four delivery tiers (Lieferung Stufe 1–4), names and prices set by the user. Nein → hide them | Ja |
| Q5 | „Wie bezahlen Ihre Kunden meistens?“ – bar bei Lieferung · Überweisung | Default Zahlungsart and payment term (part 9) | bar bei Lieferung |

### 8.2 VAT rate per item group (only relevant if Q1 = Nein) – **all verify, expert input**

The package proposes no rate until the experts answer. Until then, the field shows „– bitte prüfen –“ and the package cannot be published (v3 rule).

| Group | Items | Expert question | Pointer |
|---|---|---|---|
| V1 Brennholz | Scheitholz/Brennholz of all types | Reduced or regular rate **today**? Has the treatment of firewood changed in recent years (EU VAT directive 2022/542 allows phasing out reduced rates for wood)? From which date? | § 12 Abs. 2 Nr. 1 UStG, Anlage 2 (wood entry) |
| V2 Anzündholz | Sack Anzündholz | Same rate as V1? | as V1 |
| V3 Holzbriketts, Holzpellets | Paket, Palette, Sack | Same as V1 or different? (Claude's memory: the treatment of pellets/briquettes may differ from logs. **Not used without verification.**) | as V1 |
| V4 Lieferung | Lieferung Stufe 1–4 (flat rate) | Ancillary to the delivery of wood (shares its rate) or separate (regular rate)? Does it matter that it is a separate line on the invoice? | UStAE on ancillary services (Nebenleistung) |
| V5 Dienstleistungen | Sägen vor Ort, Stapeln | Separate service at the regular rate, or ancillary to the wood delivery when sold together? | as V4 |
| V6 Palettenpfand (optional, see part 4) | Pfand Europalette | Deposit: part of the price, or a separate non-taxable item? | UStAE on Pfand |

### 8.3 Mandatory-fields check (new, F8)

Before the first invoice is finalized, the package checks the business data and shows what is missing. The list follows the mandatory invoice contents; **verify** that it is complete for KU and non-KU.

| Field in the app (Optionen → Einstellungen) | Required because | Check |
|---|---|---|
| „Firmen-/Freiberuflername“, address | Name and address of the issuer | not empty |
| Steuernummer **or** USt-IdNr. | Tax number of the issuer | at least one filled |
| „Leistungsdatum“ on the invoice | Time of delivery | already in the editor; guides teach „Liefertag“ |
| Bank details | not legally required, but needed for transfer | warning only |

**Verify items for the experts:** (a) is the list complete (§ 14 Abs. 4 UStG); (b) which fields may be left out for invoices up to 250 € gross (§ 33 UStDV) – relevant for a sack of kindling sold at the yard; (c) the KU-specific rules after the reform 2025 (§ 34a UStDV).

### 8.4 Other legal points (information for the FAQ, part 16)

| # | Topic | Expert question | Pointer |
|---|---|---|---|
| L1 | Unit „Ster“ | May „Ster“ be used alone in trade, or must „Raummeter“ appear? | Einheiten- und Zeitgesetz; Mess- und Eichgesetz |
| L2 | Moisture | Any duty or recommendation to state the moisture on invoice or delivery note? Which limit applies to private stoves? | 1. BImSchV |
| L3 | Cash at the door | Does a seller who only takes cash on delivery need a cash book, and does § 146a AO (certified cash system) apply when no electronic cash register is used? | § 146a AO, GoBD |
| L4 | E-invoice for business customers (e.g. Gasthof) | From when must a non-KU firewood seller send e-invoices to business customers? The app's current text says KU is fine with PDF after 2027 – confirm | § 14 UStG, BMF letter on e-invoicing |

---

## Part 7 · Text blocks

**Status column:** *free* = wording is a business choice, no verify needed; **verify** = legally relevant, checked by experts before publication.

| ID | Where | Text (German) | Status | Note |
|---|---|---|---|---|
| TB-01 | Einleitung über der Tabelle (single seller) | „Für geliefertes Holz berechne ich Ihnen wie folgt:“ | free | = current app default |
| TB-02 | Einleitung (firm) | „Vielen Dank für Ihren Auftrag. Wir berechnen Ihnen wie folgt:“ | free | from v3; choice ich/wir at setup |
| TB-03 | Schlusstext | „Danke für Ihren Auftrag. Wir hoffen, Sie auch weiterhin als Kunden begrüßen zu dürfen.“ | free | = current app default |
| TB-04 | Zahlung, bar | „Zahlbar sofort bei Lieferung in bar.“ | free | Q5 = bar |
| TB-05 | Zahlung, Überweisung | „Zahlbar innerhalb von {Tage} Tagen ohne Abzug auf das unten genannte Konto.“ | free | needs placeholder {Tage} (base gap from use-case file) |
| TB-06 | Bestätigung (paper-form style) | „Betrag erhalten. / Lieferung erhalten.“ | free | = current app default; signature line |
| TB-07 | Lieferschein (with M1) | „Ware vollständig und in einwandfreiem Zustand erhalten.“ | free | M1 only |
| TB-08 | Steuerhinweis KU | „Gemäß § 19 Abs. 1 UStG wird keine Umsatzsteuer berechnet.“ | **verify** | printed today by the app; check wording after the KU reform 2025 |
| TB-09 | Hinweis Raummeter (optional) | „1 Raummeter (rm) = 1 m³ geschichtetes Holz einschließlich Zwischenräumen.“ | **verify** (L1) | only if the experts recommend it |
| TB-10 | Hinweis Feuchte (optional) | „Das Holz ist ofenfertig getrocknet (Restfeuchte unter {x} %).“ | **verify** (L2) | value {x} from the expert answer; the seller must be able to prove it → optional, default off |
| TB-11 | Hinweis Stapeln (optional) | „Stapeln beim Kunden ist nicht im Preis enthalten.“ | free | |

---

## Part 2 · Units

| Unit | Short form on invoice | In list | Note |
|---|---|---|---|
| Ster | Ster | yes | **default unit for firewood** (Claas, 08.12.); expert item 9 still checks whether „Ster“ may stand alone – if not, printed as „Ster (rm)“ |
| Raummeter | rm | yes | synonym of Ster |
| Schüttraummeter | srm | yes | loose wood |
| Festmeter | fm | yes | mainly when buying from forestry (M8) |
| Sack | Sack | yes | Anzündholz, pellets |
| Paket | Paket | yes | **new** – briquettes are sold per pack |
| Palette | Palette | yes | |
| Stunde | Std. | yes | **new (F1)** – Sägen vor Ort |
| pauschal | pauschal | yes | |
| Stück | Stück | yes | app standard |

Default unit: **Ster** (decided, Claas, 08.12.; matches the app). „km“ removed – no km billing in P1.

## Part 5 · Categories

| Category | Contains |
|---|---|
| Brennholz | all price-table entries |
| Anzünden & Briketts | Anzündholz, Holzbriketts, Holzpellets |
| Lieferung | Lieferung Stufe 1–4 |
| Dienstleistung | Sägen vor Ort, Stapeln |

v3 named „Zubehör“; „Anzünden & Briketts“ is clearer for the user (proposal). **Blocked by F2** (no category field on products yet).

## Part 4 · Typical items (no prices – all show „– fehlt –“)

| Item (Bezeichnung) | Unit | Category | VAT group | Shown if (Q) | Note |
|---|---|---|---|---|---|
| Brennholz (price table) | Ster | Brennholz | V1 | always | from part 3 |
| Anzündholz | Sack | Anzünden & Briketts | V2 | Q3 Anzündholz | Beschreibung: „ca. {x} l“ (user fills in) |
| Holzbriketts | Paket | Anzünden & Briketts | V3 | Q3 Briketts | |
| Holzbriketts | Palette | Anzünden & Briketts | V3 | Q3 Briketts | |
| Holzpellets | Sack | Anzünden & Briketts | V3 | Q3 Pellets | **new** – the package is called „Heizmaterial“ |
| Lieferung Stufe 1 | pauschal | Lieferung | V4 | Q4 Ja | four flat-rate tiers (F3, decided); suggested names as in the app: „Lieferung bis 10 km (frei)“, „bis 25 km“, „bis 50 km“, „über 50 km“; Beschreibung suggests „Ort/Gebiet“ |
| Lieferung Stufe 2 | pauschal | Lieferung | V4 | Q4 Ja | |
| Lieferung Stufe 3 | pauschal | Lieferung | V4 | Q4 Ja | |
| Lieferung Stufe 4 | pauschal | Lieferung | V4 | Q4 Ja | |
| Sägen vor Ort | Stunde | Dienstleistung | V5 | Q3 Dienstleistungen | |
| Stapeln beim Kunden | pauschal | Dienstleistung | V5 | Q3 Dienstleistungen | flat fee (decided, Claas, 08.12.) |
| Palettenpfand (optional) | Stück | Lieferung | V6 | off by default | only after V6 is answered |

Changed compared with v3 (F3): „Lieferung bis 20 km“ and „Lieferung je weiterer km“ are replaced by four flat-rate tiers; no km billing.

---

## Part 6 · Document settings

| Setting | P1 value | Note |
|---|---|---|
| Documents shown | **Rechnung**, Stornorechnung | always |
| Angebot | hidden, can be switched on | „Angebote eher selten“ (v3); B2 not in the app yet |
| Auftrag, Lieferschein | shown **only with M1** | |
| Abschlag/Schlussrechnung, wiederkehrende Rechnung | hidden | not needed in this trade |
| Default layout (F9) | „Formular-Layout (wie Papiervorlage, auf Normalpapier)“ | exists in the app; Vollständiges Layout as an alternative |
| Leistungsdatum | default = date of the invoice; guides teach „= Liefertag“ | |
| Confirmation line (TB-06) | on | signature on paper at the door |

---

## Part 9 · Customer defaults

| Setting | P1 value | Note |
|---|---|---|
| Steuerstatus of a new customer | „Privatperson (Inland)“ | businesses (Gasthof, Hofgut) are changed by hand |
| Zahlungsart of a new invoice | from Q5: „Bar“ or „Überweisung“ | |
| Standard-Zahlungsziel (Tage) | Q5 bar → 0 („sofort“); Überweisung → 14 | |
| Customer fields stressed | **Telefon** (orders come by phone), delivery address on the invoice | contact import from the phone exists |
| Customer number | app standard (next free number) | |

## Part 1 · Identity

| Field | Value |
|---|---|
| Package ID | `de.coors.kontor.paket.brennholz` (proposal) |
| Name | Brennholz & Heizmaterial |
| Short description | „Für den Verkauf von Brennholz, Anzündholz und Briketts – mit Preistabelle nach Holzart, Trocknung und Lieferung.“ |
| User group | G01 |
| Package version | 1.0.0 |
| Minimum app version | the version with the package mechanism (open) |
| **Rechtsstand** (F10, new) | date of the last expert check, shown in the package info |
| **Verification record** (F10, new) | per verify item: who checked it (name or role), date, primary source; kept in the file, not shown in full to users |
| Language | de |

---

## Part 11 · Guides

Format as in the T-series (one action per step, screenshot with the target circled, TEST data). Labels below are taken from the app code 0.6.2. **Each step is checked when the guide is recorded as a test**; where the app differs, the step is corrected, not the app. Prices refer to the practice data (part 17).

### P1-01 „Preistabelle einrichten“ – provisional (part 3 not decided)

Recordable today with the current price table („Preismatrix“).

1. Leiste links: **Optionen** antippen.
2. **Basisdaten ändern** antippen.
3. Unter „Preismatrix“: **Holzarten** antippen. Die Liste zeigt die Holzarten des Pakets.
4. Eine Holzart, die Sie nicht verkaufen, löschen; eine fehlende über **Neuer Eintrag** → **Hinzufügen** ergänzen.
5. Mit **Zurück** zur Übersicht. Die Karte zeigt jetzt z. B. „6 × 3 = 18 Kombinationen“ und rot „Noch ohne Preis: 18“. (Needs F13; today the app still asks for a third list.)
6. **Preise unter Produkte eintragen** antippen.
7. Einen Eintrag ohne Preis antippen, z. B. „Buche, luftgetrocknet“.
8. Als Kleinunternehmer **Netto** lassen (es gibt keine Steuer). Sonst wählen: **Brutto** = Endpreis für den Kunden.
9. Preis eintragen und **Speichern**.
10. Wiederholen, bis „Noch ohne Preis“ verschwindet.
11. Die vier Lieferstufen: unter **Produkte** „Lieferung Stufe 1“ antippen, Namen anpassen (z. B. „Lieferung bis 5 km“), Preis eintragen, **Speichern**. Für Stufe 2–4 wiederholen.

Tip at the end: „Preise, die Sie hier ändern, gelten nur für neue Rechnungen. Fertige Rechnungen bleiben, wie sie sind.“

### P1-02 „Bestellung am Telefon aufnehmen“

Without M1, the order is a **draft invoice**. With M1, the same guide continues as an order (later version).

1. Leiste links: **Rechnungen**, dann **Neue Rechnung** (Plus).
2. Feld **Kunde** antippen. Bekannte Anrufer wählen Sie aus der Liste. Neue Anrufer legen Sie direkt hier an (Name und **Telefon** genügen fürs Erste).
3. **Aus Katalog** antippen → „Buche, luftgetrocknet“ wählen.
4. **Menge**: „2“ eingeben (Ster).
4a. Noch einmal **Aus Katalog** → die passende Lieferstufe wählen, z. B. „Lieferung Stufe 2“. Und **Aus Katalog** → „Anzündholz“, Menge 1.
5. Liefert die Kundin an eine andere Adresse (z. B. Ferienhaus): **Abweichende Lieferadresse** einschalten und ausfüllen.
6. **Leistungsdatum**: den vereinbarten Liefertag wählen.
7. **Notizen (intern, nicht gedruckt)**: z. B. „Sa. vormittags, Einfahrt hinten“.
8. **Entwurf speichern (noch keine Nummer)**.
9. Ergebnis: In der Liste steht „Entwurf · TEST Maria Beispiel“. Sie hat noch keine Rechnungsnummer – das ist richtig so.

### P1-03 „Barzahlung bei Lieferung erfassen“

1. **Rechnungen**: den Entwurf „TEST Maria Beispiel“ antippen.
2. Menge prüfen. Hat die Kundin vor Ort mehr genommen, die Menge jetzt ändern.
3. **Leistungsdatum** = heute (der Liefertag).
4. Unter „Zahlung“, **Zahlungsart**: **Bar** antippen.
5. **Rechnung abschließen (Nummer vergeben)**, dann im Dialog **Abschließen**.
6. Die fertige Rechnung öffnet sich. **+ Zahlung erfassen** antippen.
7. Der offene Betrag (211,00 €) ist schon eingetragen. Bei **Notiz** „bar“ eintragen, **Speichern**.
8. Ergebnis: „Vollständig bezahlt“.
9. Rechnung übergeben: **Drucken**, oder über **Weitere Aktionen** (⋮) **Als PDF speichern** bzw. **Per E-Mail senden**.

Boundary note at the end (from L3, after verify): „Die App ersetzt keine Kasse und kein Kassenbuch.“

### P1-04 „Teilzahlung: Rest per Überweisung“

Starting point: the delivery from P1-03, but the customer only pays 100 € in cash.

1. Rechnung abschließen wie in P1-03, Schritte 1–5 (**Zahlungsart: Bar**, see F5).
2. **+ Zahlung erfassen**: den vorgeschlagenen Betrag mit „100“ überschreiben, **Notiz** „bar“, **Speichern**.
3. In der Liste **Rechnungen** zeigt die Rechnung jetzt den offenen Rest (111,00 €).
4. Eine Woche später kommt die Überweisung: Rechnung öffnen, **+ Zahlung erfassen**.
5. Der Rest (111,00 €) ist schon eingetragen. **Datum** auf den Tag des Zahlungseingangs setzen, **Notiz** „Überweisung“, **Speichern**.
6. Ergebnis: „Vollständig bezahlt“.

### P1-05 „Preise zum Saisonstart erhöhen“ – needs bulk price change (F12)

**Today (one by one):**

1. Leiste links: **Produkte**.
2. „Buche, luftgetrocknet“ antippen.
3. Preis von 90 auf 95 ändern, **Speichern**.
4. Für jeden Eintrag wiederholen.
5. Kontrolle: Eine alte Rechnung öffnen – dort steht weiter der alte Preis. Fertige Rechnungen ändern sich nie.

**With the bulk feature (target):** Produkte → „Alle Preise ändern“ → „+ 5 %“ or „+ 5 €“ per Ster → choose groups (e.g. only Buche) → preview old/new → Übernehmen. Steps are written when the feature exists. **P1 is not published with the one-by-one version** (18 wood entries + 4 delivery tiers + items; decided as main-app gap).

### Checklists (guides without screenshots)

- **„Vor dem Saisonstart“:** Preise prüfen (P1-05) · Lieferstufen und ihre Preise prüfen · Kleinunternehmer-Status prüfen (Optionen) · Datensicherung machen.
- **„Nach jedem Liefertag“:** alle Entwürfe des Tages abschließen · Barzahlungen eintragen · offene Rechnungen ansehen.
- **„Zum Jahresende“:** Export für den Steuerberater · Umsatz des Jahres ansehen (Kleinunternehmer-Grenze) · Datensicherung.

## Part 12 · Test cases (expected values with practice data, KU on)

| TC | Covers | Steps | Expected |
|---|---|---|---|
| P1-TC1 | P1-02 + P1-03 | Draft: 2 Ster Buche luftgetrocknet (90,00) + Lieferung Stufe 2 (25,00) + 1 Sack Anzündholz (6,00); finalize with Bar; payment = suggestion | Total 211,00 €; note „Gemäß § 19 Abs. 1 UStG …“; number YYYY-001; „Vollständig bezahlt“ |
| P1-TC2 | P1-04 | Same invoice; payment 100,00 „bar“; then 111,00 „Überweisung“ | After 1st payment: open 111,00 €; after 2nd: „Vollständig bezahlt“; 3rd payment of 10 € → overpayment warning |
| P1-TC3 | P1-05 | Invoice from TC1 finalized; change Buche luftgetrocknet to 95,00; new draft with 2 Ster | Old invoice still 180,00 € for the wood line; new draft 190,00 € |

Variant to add after 8.2 is verified: **P1-TC4** with KU off and two VAT groups on one invoice (wood + briquettes, if their rates differ).

---

## Part 14 · Use-case story (new)

**„So arbeitet ein Brennholzhandel mit der App“** (German, for package selection and the website):

> Im September klingelt das Telefon: Frau Beispiel möchte zwei Ster Buche, geliefert. Noch während des Gesprächs legen Sie in der App einen Entwurf an – Kunde, Holz, Menge, Lieferstufe, Liefertag. Am Samstag laden Sie auf, liefern, und Frau Beispiel zahlt die Hälfte bar. Sie schließen die Rechnung direkt im Hof ab und tragen die Barzahlung ein. Den Rest überweist sie in der Woche darauf; ein Tipp, und die Rechnung ist bezahlt. Vor der nächsten Saison passen Sie Ihre Preise an – alte Rechnungen bleiben dabei unverändert.

## Part 15 · Glossary (new)

| Begriff | Erklärung (German, as shown) | Status |
|---|---|---|
| Ster | 1 m³ geschichtetes Holz einschließlich Zwischenräumen; gleichbedeutend mit Raummeter (rm). | **verify** (L1) |
| gesetzter / geschütteter Ster | Gesetzt = von Hand geschichtet, geschüttet = lose abgekippt. Ein geschütteter Ster braucht für dieselbe Holzmenge etwas mehr Platz. | free; **open:** whether to ship a number, see below |
| Schüttraummeter (srm) | 1 m³ lose geschüttetes Holz. | free |
| Festmeter (fm) | 1 m³ feste Holzmasse ohne Zwischenräume – so wird im Wald gemessen. | free |
| frisch / luftgetrocknet / kammergetrocknet | Trocknungsgrad des Holzes; bestimmt den Preis. | free |
| ofenfertig | Trocken genug zum Verbrennen. Ob und wie Sie das angeben, siehe FAQ. | **verify** (L2) |
| Leistungsdatum | Der Tag der Lieferung. Muss auf der Rechnung stehen. | free |
| Entwurf | Rechnung ohne Nummer. Lässt sich noch ändern oder löschen. | free (app term) |
| Kleinunternehmer | Wer unter den Umsatzgrenzen des § 19 UStG bleibt, berechnet keine Umsatzsteuer. | **verify** (thresholds after 2025) |

**Open (conversion numbers):** Claas/Steven's practice: a „gesetzter“ Ster holds the same amount of wood as a „geschütteter“ one and is filled about 10 % less. Commonly published conversion tables give a larger difference between Raummeter and Schüttraummeter (and v1 of this file used such a table: 1 fm ≈ 1.4 rm ≈ 2–2.5 srm). The difference probably depends on piece length and how the wood is poured. Proposal: **ship no conversion number** in the general package, only the two definitions; each seller adds their own rule as a text block if they want one. **Decision for Claas.**

## Part 16 · FAQ and limits (new)

Answers are written **after** the expert check; until then each entry says „Fragen Sie Ihre Steuerberatung.“

| Frage (German) | Answer source |
|---|---|
| Welchen Steuersatz hat Brennholz? | 8.2 V1 |
| Darf ich „Ster“ auf die Rechnung schreiben? | L1 |
| Muss ich die Restfeuchte angeben? | L2 |
| Brauche ich für Barzahlungen eine Kasse oder ein Kassenbuch? | L3 |
| Ein Gasthof will eine E-Rechnung – muss ich das? | L4 |
| Reicht für einen Sack Anzündholz eine kurze Quittung? | 8.3 (b) |

**Limits („Was die App nicht ist“):** keine Kasse; keine Lagerverwaltung (kommt mit M7); keine Tourenplanung (kommt mit M1); keine Buchhaltung – der Export geht an die Steuerberatung.

## Part 17 · Practice data (new)

Loaded only on request („Übungsdaten laden“), removed completely by „Übungsdaten löschen“ (after F6).

**Customers** (prefix TEST, invented):
- TEST Maria Beispiel, Hauptstraße 1, 67471 Elmstein – private, delivery (exists in the guide tests)
- TEST Familie Schneider – private, pickup
- TEST Gasthof Zur Linde GmbH – business customer (for L4)

**Practice prices** per Ster (net = gross under KU; invented, only for guides and tests; adapted from the existing guide seed):

| Holzart | frisch | luftgetrocknet | kammergetrocknet |
|---|---|---|---|
| Buche | 75 | 90 | 110 |
| Eiche | 70 | 85 | 105 |
| Esche | 73 | 88 | 108 |
| Birke | 80 | 95 | 115 |
| Nadelholz | 60 | 70 | 85 |
| Mischholz | 65 | 80 | 95 |

Other items: Lieferung Stufe 1–4: 15,00 / 25,00 / 35,00 / 45,00 · Anzündholz 6,00/Sack · Holzbriketts 4,50/Paket, 290,00/Palette · Holzpellets 7,00/Sack · Sägen vor Ort 45,00/Std. · Stapeln beim Kunden 30,00 pauschal.

**Practice business** (exists in the guide tests): Brennholz Mustermann, KU on.

---

## Part 3 · Price-table structure – provisional

Waits for open decision 5 (price table as the entry vehicle). Content as of today:

- Group „Brennholz“: **Holzart** (Buche, Eiche, Esche, Birke, Nadelholz, Mischholz) × **Trocknungsgrad** (frisch, luftgetrocknet, kammergetrocknet) = 18 entries. **No Lieferart dimension** – delivery is a separate item (F3, decided). Needs F13.
- No piece length (decided 08.12.); a different piece length with a different price is a separate product.
- Steven: already done in 0.7.1 (Lieferzonen migration removed the Lieferart dimension and kept the pickup prices).
- Delivery zones in the package: use the app's four zone names as the suggestion (editable).
- If decision 5 goes for single entry as default: the same three properties become a generator („Preistabelle erzeugen“) the user can skip; guide P1-01 is rewritten.

## Part 10 · Module suggestions – provisional

M1 Aufträge & Lieferscheine (signature at the door) · **M8 Einkauf & Bezugsquellen** (buying wood from forestry and sawmills; added, F11) · M7 Lager & Bestand (stock of dried wood) · M2 Mahnwesen. Shown only once the modules exist; tone soft (v3 rule).

## Part 13 · Dashboard focus – provisional

Waits for the dashboard decision (A/B/C). Candidates: Umsatz diesen Monat · Ster verkauft diesen Monat (new, trade figure) · offene Zahlungen · Kleinunternehmer-Zähler (Umsatz des Jahres gegen die Grenze) · **Entwürfe noch nicht abgeschlossen** (new: phone orders waiting for delivery).

---

## Expert sheet P1 (for Dr. Henke, Jens and the other experts)

One list, all P1 questions, in priority order (VAT first):

| # | Question | Pointer | Used in |
|---|---|---|---|
| 1 | VAT rate today for firewood (logs, split), and since when | § 12 Abs. 2 Nr. 1, Anlage 2 UStG | 8.2 V1 |
| 2 | Same for kindling, wood briquettes, wood pellets | as 1 | V2, V3 |
| 3 | Delivery charge (four flat-rate tiers, separate line): ancillary or separate | UStAE, Nebenleistung | V4 |
| 4 | Sawing on site, stacking: separate service or ancillary | as 3 | V5 |
| 5 | Pallet deposit | UStAE, Pfand | V6 |
| 6 | § 19 note wording after the KU reform 2025; KU thresholds | § 19 UStG, § 34a UStDV | TB-08, glossary |
| 7 | Mandatory-fields list complete? | § 14 Abs. 4 UStG | 8.3 |
| 8 | Small-amount invoices ≤ 250 € | § 33 UStDV | 8.3, FAQ |
| 9 | „Ster“ vs. „Raummeter“ in trade | Einheiten- und Zeitgesetz, Mess- und Eichgesetz | part 2, TB-09 |
| 10 | Moisture statement: duty, recommendation, limit | 1. BImSchV | TB-10, FAQ |
| 11 | Cash book / § 146a AO for cash on delivery without a cash register | § 146a AO, GoBD | limits, FAQ |
| 12 | E-invoice duty towards business customers for non-KU sellers, from when | § 14 UStG, BMF letter | FAQ |

---

## Decisions for Claas (P1)

Decided 08.12. (Claas): F3 delivery as four flat-rate tiers · F4 general terms · default unit Ster · Stapeln flat fee · F2, F6, F12 (+ F13) on the main-app list · setup questions and verification record for all packages (alternatives in 0a).

Still open:
1. Conversion numbers in the glossary: ship none (proposal) or Steven's practice rule (part 15)?
2. ~~Steven's own price table~~ – already done in 0.7.1.
3. Verification record: roles in the file, names in an internal register (recommendation in 0a)?
