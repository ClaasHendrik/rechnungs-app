# CHC-KON-M11-P1-Brennholz – package P1 „Brennholz & Heizmaterial“, complete

Status: 08.12.2026, v1 · Basis: CHC-KON-M11-IndustryPackages v3, CHC-KON-M11-UseCases v1, app code 0.6.2 (branch state 08.12.) · From: Claude · **Specs only, no screens.**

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
| F3 | **Delivery is counted twice.** The price table has „Lieferart: geliefert“ with its own price, and the items include „Lieferung bis 20 km (pauschal)“ | parts 3/4 | Rule: the „geliefert“ price includes delivery within the base radius; the separate items are only „Lieferung je weiterer km“ and „Anfahrt“ for services. **Decision for Claas** |
| F4 | **Terms differ between v3 and the app.** v3: frisch / luftgetrocknet / kammergetrocknet, Nadelholz, Mischholz, ab Hof / geliefert. App seed (Steven): ofenfertig (trocken) / lagernd (anhin) / frisch (grün), Fichte/Kiefer, Abholung / Lieferung, plus „Stücklänge“ | parts 3/4 | The package uses the neutral v3 terms; Steven keeps his own. The button „Beispielkategorien für Brennholz laden“ is replaced by the package (it still creates „Stücklänge“, which v3 decided against). **Decision for Claas** |
| F5 | **Mixed payment (part cash, rest transfer) has no proper payment type.** Zahlungsart is one value per invoice (Überweisung / Bar / Sonstiges) and is printed | guide P1-04 | Short term: the guide uses „Bar“ and records the transfer as a second payment. Later: payment type per payment, not per invoice |
| F6 | **Practice products are not removed** by „Übungsdaten löschen“ (only invoices, payments and TEST customers) | part 17 | Practice products get the prefix „TEST“ and PracticeData removes them too (small change) |
| F7 | **Part 8 is a questionnaire, not a list of defaults.** Whether VAT applies at all depends on the KU answer, and which items are offered depends on what the business sells | part 8 | Part 8 becomes „Einrichtungsfragen“: question → effect (see 8.1) |
| F8 | **No place in the structure for the „mandatory fields check“** (Steuernummer, Bank, address) – an invoice without a tax number is wrong whatever the package says | part 8 | Part of the questionnaire (8.3) |
| F9 | **No place for the invoice layout.** Firewood sellers often want the paper-form style (Formular-Layout), which the app has | part 6 | Part 6 also names the default layout |
| F10 | **No record of who verified what.** Trust depends on it, and packages will be updated when the law changes | part 1 | Identity carries a verification record and a „Rechtsstand“ date (see part 1) |
| F11 | **M8 Einkauf & Bezugsquellen is missing** from the P1 module suggestions, although ModuleProfiles v7 names G01 as a strong M8 group | part 10 | Added (provisional part 10) |
| F12 | **Bulk price change is missing** in the app. Guide P1-05 today means editing up to 36 entries one by one | guide P1-05 | Confirms bulk price change as a main-app gap before P1 is published |

**Overall answer to "is the package comprehensive?":** the 13 parts cover the content well. What was missing is (a) the setup logic (F7, F8), (b) maintenance data (F10), and (c) content beyond guides (story, glossary, FAQ, practice data → parts 14–17). Three findings are app gaps that block loading P1 completely: F2 (category field), F12 (bulk price change), F6 (practice products). F3 and F4 are content decisions.

---

## Part 8 · VAT and legal defaults – as setup questions

### 8.1 Setup questions (asked once when the package is loaded; answers can be changed later under Einstellungen)

| # | Question (German, as shown) | Answer → effect | Default |
|---|---|---|---|
| Q1 | „Sind Sie Kleinunternehmer nach § 19 UStG (keine Umsatzsteuer auf Ihren Rechnungen)?“ | Ja → switch „Kleinunternehmer (§19 UStG)“ on; VAT rates per item are ignored; § 19 note printed. Nein → Q2 | **No default** – the user must answer. Help text: „Wenn Sie unsicher sind: Ihre Steuerberatung weiß es. Sie können das später unter Optionen ändern.“ |
| Q2 | (only if Nein) „Bitte prüfen Sie die vorgeschlagenen Steuersätze.“ → list from 8.2 | User confirms or changes each rate | From 8.2, **only verified values** |
| Q3 | „Was verkaufen Sie außer Brennholz?“ (several) – Anzündholz · Holzbriketts · Holzpellets · Dienstleistungen vor Ort (Sägen, Stapeln) | Hides items of part 4 that are not ticked | Anzündholz and Dienstleistungen ticked |
| Q4 | „Liefern Sie aus?“ | Nein → hide Lieferart „geliefert“ and the km item | Ja |
| Q5 | „Wie bezahlen Ihre Kunden meistens?“ – bar bei Lieferung · Überweisung | Default Zahlungsart and payment term (part 9) | bar bei Lieferung |

### 8.2 VAT rate per item group (only relevant if Q1 = Nein) – **all verify, expert input**

The package proposes no rate until the experts answer. Until then, the field shows „– bitte prüfen –“ and the package cannot be published (v3 rule).

| Group | Items | Expert question | Pointer |
|---|---|---|---|
| V1 Brennholz | Scheitholz/Brennholz of all types, ab Hof and geliefert | Reduced or regular rate **today**? Has the treatment of firewood changed in recent years (EU VAT directive 2022/542 allows phasing out reduced rates for wood)? From which date? | § 12 Abs. 2 Nr. 1 UStG, Anlage 2 (wood entry) |
| V2 Anzündholz | Sack Anzündholz | Same rate as V1? | as V1 |
| V3 Holzbriketts, Holzpellets | Paket, Palette, Sack | Same as V1 or different? (Claude's memory: the treatment of pellets/briquettes may differ from logs. **Not used without verification.**) | as V1 |
| V4 Lieferung | km beyond the base radius | Ancillary to the delivery of wood (shares its rate) or separate (regular rate)? | UStAE on ancillary services (Nebenleistung) |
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
| Raummeter | rm | yes | **default unit for firewood** pending L1 |
| Ster | Ster | yes | traditional synonym of Raummeter; kept because customers say it; if L1 says "not alone" → hidden |
| Schüttraummeter | srm | yes | loose wood |
| Festmeter | fm | yes | mainly when buying from forestry (M8) |
| Sack | Sack | yes | Anzündholz, pellets |
| Paket | Paket | yes | **new** – briquettes are sold per pack |
| Palette | Palette | yes | |
| Stunde | Std. | yes | **new (F1)** – Sägen vor Ort |
| km | km | yes | |
| pauschal | pauschal | yes | |
| Stück | Stück | yes | app standard |

Decision for Claas: Raummeter or Ster as the default unit (the app currently uses „Ster“).

## Part 5 · Categories

| Category | Contains |
|---|---|
| Brennholz | all price-table entries |
| Anzünden & Briketts | Anzündholz, Holzbriketts, Holzpellets |
| Lieferung | km beyond the base radius, Anfahrt |
| Dienstleistung | Sägen vor Ort, Stapeln |

v3 named „Zubehör“; „Anzünden & Briketts“ is clearer for the user (proposal). **Blocked by F2** (no category field on products yet).

## Part 4 · Typical items (no prices – all show „– fehlt –“)

| Item (Bezeichnung) | Unit | Category | VAT group | Shown if (Q) | Note |
|---|---|---|---|---|---|
| Brennholz (price table) | rm | Brennholz | V1 | always | from part 3 |
| Anzündholz | Sack | Anzünden & Briketts | V2 | Q3 Anzündholz | Beschreibung: „ca. {x} l“ (user fills in) |
| Holzbriketts | Paket | Anzünden & Briketts | V3 | Q3 Briketts | |
| Holzbriketts | Palette | Anzünden & Briketts | V3 | Q3 Briketts | |
| Holzpellets | Sack | Anzünden & Briketts | V3 | Q3 Pellets | **new** – the package is called „Heizmaterial“ |
| Lieferung je weiterer km | km | Lieferung | V4 | Q4 Ja | beyond the radius included in „geliefert“ (F3) |
| Sägen vor Ort | Stunde | Dienstleistung | V5 | Q3 Dienstleistungen | |
| Stapeln beim Kunden | rm | Dienstleistung | V5 | Q3 Dienstleistungen | **changed** from „pauschal“ to „rm“: the effort grows with the quantity. Both possible; decision for Claas |
| Palettenpfand (optional) | Stück | Lieferung | V6 | off by default | only after V6 is answered |

Removed compared with v3 (F3): „Lieferung bis 20 km (pauschal)“ – it is part of the „geliefert“ price.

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
5. Mit **Zurück** zur Übersicht. Die Karte zeigt jetzt z. B. „6 × 3 × 2 = 36 Kombinationen“ und rot „Noch ohne Preis: 36“.
6. **Preise unter Produkte eintragen** antippen.
7. Einen Eintrag ohne Preis antippen, z. B. „Buche, luftgetrocknet, geliefert“.
8. Als Kleinunternehmer **Netto** lassen (es gibt keine Steuer). Sonst wählen: **Brutto** = Endpreis für den Kunden.
9. Preis eintragen und **Speichern**.
10. Wiederholen, bis „Noch ohne Preis“ verschwindet.

Tip at the end: „Preise, die Sie hier ändern, gelten nur für neue Rechnungen. Fertige Rechnungen bleiben, wie sie sind.“

### P1-02 „Bestellung am Telefon aufnehmen“

Without M1, the order is a **draft invoice**. With M1, the same guide continues as an order (later version).

1. Leiste links: **Rechnungen**, dann **Neue Rechnung** (Plus).
2. Feld **Kunde** antippen. Bekannte Anrufer wählen Sie aus der Liste. Neue Anrufer legen Sie direkt hier an (Name und **Telefon** genügen fürs Erste).
3. **Aus Katalog** antippen → „Buche, luftgetrocknet, geliefert“ wählen.
4. **Menge**: „2“ eingeben (Raummeter).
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
7. Der offene Betrag (216,00 €) ist schon eingetragen. Bei **Notiz** „bar“ eintragen, **Speichern**.
8. Ergebnis: „Vollständig bezahlt“.
9. Rechnung übergeben: **Drucken**, oder über **Weitere Aktionen** (⋮) **Als PDF speichern** bzw. **Per E-Mail senden**.

Boundary note at the end (from L3, after verify): „Die App ersetzt keine Kasse und kein Kassenbuch.“

### P1-04 „Teilzahlung: Rest per Überweisung“

Starting point: the delivery from P1-03, but the customer only pays 100 € in cash.

1. Rechnung abschließen wie in P1-03, Schritte 1–5 (**Zahlungsart: Bar**, see F5).
2. **+ Zahlung erfassen**: den vorgeschlagenen Betrag mit „100“ überschreiben, **Notiz** „bar“, **Speichern**.
3. In der Liste **Rechnungen** zeigt die Rechnung jetzt den offenen Rest (116,00 €).
4. Eine Woche später kommt die Überweisung: Rechnung öffnen, **+ Zahlung erfassen**.
5. Der Rest (116,00 €) ist schon eingetragen. **Datum** auf den Tag des Zahlungseingangs setzen, **Notiz** „Überweisung“, **Speichern**.
6. Ergebnis: „Vollständig bezahlt“.

### P1-05 „Preise zum Saisonstart erhöhen“ – needs bulk price change (F12)

**Today (one by one):**

1. Leiste links: **Produkte**.
2. „Buche, luftgetrocknet, geliefert“ antippen.
3. Preis von 105 auf 110 ändern, **Speichern**.
4. Für jeden Eintrag wiederholen.
5. Kontrolle: Eine alte Rechnung öffnen – dort steht weiter der alte Preis. Fertige Rechnungen ändern sich nie.

**With the bulk feature (target):** Produkte → „Alle Preise ändern“ → „+ 5 %“ or „+ 5 €“ per rm → choose groups (e.g. only Buche) → preview old/new → Übernehmen. Steps are written when the feature exists. **P1 should not be published with the one-by-one version** (36 entries).

### Checklists (guides without screenshots)

- **„Vor dem Saisonstart“:** Preise prüfen (P1-05) · Lieferradius und km-Preis prüfen · Kleinunternehmer-Status prüfen (Optionen) · Datensicherung machen.
- **„Nach jedem Liefertag“:** alle Entwürfe des Tages abschließen · Barzahlungen eintragen · offene Rechnungen ansehen.
- **„Zum Jahresende“:** Export für den Steuerberater · Umsatz des Jahres ansehen (Kleinunternehmer-Grenze) · Datensicherung.

## Part 12 · Test cases (expected values with practice data, KU on)

| TC | Covers | Steps | Expected |
|---|---|---|---|
| P1-TC1 | P1-02 + P1-03 | Draft: 2 rm Buche luftgetrocknet geliefert (105,00) + 1 Sack Anzündholz (6,00); finalize with Bar; payment = suggestion | Total 216,00 €; note „Gemäß § 19 Abs. 1 UStG …“; number YYYY-001; „Vollständig bezahlt“ |
| P1-TC2 | P1-04 | Same invoice; payment 100,00 „bar“; then 116,00 „Überweisung“ | After 1st payment: open 116,00 €; after 2nd: „Vollständig bezahlt“; 3rd payment of 10 € → overpayment warning |
| P1-TC3 | P1-05 | Invoice from TC1 finalized; change Buche luftgetrocknet geliefert to 110,00; new draft with 2 rm | Old invoice still 210,00 € for the wood line; new draft 220,00 € |

Variant to add after 8.2 is verified: **P1-TC4** with KU off and two VAT groups on one invoice (wood + briquettes, if their rates differ).

---

## Part 14 · Use-case story (new)

**„So arbeitet ein Brennholzhandel mit der App“** (German, for package selection and the website):

> Im September klingelt das Telefon: Frau Beispiel möchte zwei Raummeter Buche, geliefert. Noch während des Gesprächs legen Sie in der App einen Entwurf an – Kunde, Holz, Menge, Liefertag. Am Samstag laden Sie auf, liefern, und Frau Beispiel zahlt die Hälfte bar. Sie schließen die Rechnung direkt im Hof ab und tragen die Barzahlung ein. Den Rest überweist sie in der Woche darauf; ein Tipp, und die Rechnung ist bezahlt. Vor der nächsten Saison passen Sie Ihre Preise an – alte Rechnungen bleiben dabei unverändert.

## Part 15 · Glossary (new)

| Begriff | Erklärung (German, as shown) | Status |
|---|---|---|
| Raummeter (rm) | 1 m³ geschichtetes Holz einschließlich Zwischenräumen. | free (unit name: L1) |
| Ster | Alte Bezeichnung für Raummeter. | **verify** (L1) |
| Schüttraummeter (srm) | 1 m³ lose geschüttetes Holz. | free |
| Festmeter (fm) | 1 m³ feste Holzmasse ohne Zwischenräume – so wird im Wald gemessen. | free |
| Umrechnung (Richtwert) | 1 fm ≈ 1,4 rm ≈ 2 bis 2,5 srm (je nach Scheitlänge). Nur zur Orientierung, die App rechnet nicht um. | free (Richtwert, clearly labelled) |
| frisch / luftgetrocknet / kammergetrocknet | Trocknungsgrad des Holzes; bestimmt den Preis. | free |
| ofenfertig | Trocken genug zum Verbrennen. Ob und wie Sie das angeben, siehe FAQ. | **verify** (L2) |
| Leistungsdatum | Der Tag der Lieferung. Muss auf der Rechnung stehen. | free |
| Entwurf | Rechnung ohne Nummer. Lässt sich noch ändern oder löschen. | free (app term) |
| Kleinunternehmer | Wer unter den Umsatzgrenzen des § 19 UStG bleibt, berechnet keine Umsatzsteuer. | **verify** (thresholds after 2025) |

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

**Practice prices** (net = gross under KU; invented, only for guides and tests; adapted from the existing guide seed):

| Holzart | frisch ab Hof / geliefert | luftgetrocknet ab Hof / geliefert | kammergetrocknet ab Hof / geliefert |
|---|---|---|---|
| Buche | 75 / 90 | 90 / 105 | 110 / 125 |
| Eiche | 70 / 85 | 85 / 100 | 105 / 120 |
| Esche | 73 / 88 | 88 / 103 | 108 / 123 |
| Birke | 80 / 95 | 95 / 110 | 115 / 130 |
| Nadelholz | 60 / 75 | 70 / 85 | 85 / 100 |
| Mischholz | 65 / 80 | 80 / 95 | 95 / 110 |

Other items: Anzündholz 6,00/Sack · Holzbriketts 4,50/Paket, 290,00/Palette · Holzpellets 7,00/Sack · Lieferung je weiterer km 1,50 · Sägen vor Ort 45,00/Std. · Stapeln 15,00/rm.

**Practice business** (exists in the guide tests): Brennholz Mustermann, KU on.

---

## Part 3 · Price-table structure – provisional

Waits for open decision 5 (price table as the entry vehicle). Content as of today:

- Group „Brennholz“: **Holzart** (Buche, Eiche, Esche, Birke, Nadelholz, Mischholz) × **Trocknungsgrad** (frisch, luftgetrocknet, kammergetrocknet) × **Lieferart** (ab Hof, geliefert) = 36 entries.
- No piece length (decided 08.12.); a different piece length with a different price is a separate product.
- „geliefert“ includes delivery within the base radius (F3, to be decided).
- If decision 5 goes for single entry as default: the same three properties become a generator („Preistabelle erzeugen“) the user can skip; guide P1-01 is rewritten.

## Part 10 · Module suggestions – provisional

M1 Aufträge & Lieferscheine (signature at the door) · **M8 Einkauf & Bezugsquellen** (buying wood from forestry and sawmills; added, F11) · M7 Lager & Bestand (stock of dried wood) · M2 Mahnwesen. Shown only once the modules exist; tone soft (v3 rule).

## Part 13 · Dashboard focus – provisional

Waits for the dashboard decision (A/B/C). Candidates: Umsatz diesen Monat · offene Zahlungen · Kleinunternehmer-Zähler (Umsatz des Jahres gegen die Grenze) · **Entwürfe noch nicht abgeschlossen** (new: phone orders waiting for delivery).

---

## Expert sheet P1 (for Dr. Henke, Jens and the other experts)

One list, all P1 questions, in priority order (VAT first):

| # | Question | Pointer | Used in |
|---|---|---|---|
| 1 | VAT rate today for firewood (logs, split), and since when | § 12 Abs. 2 Nr. 1, Anlage 2 UStG | 8.2 V1 |
| 2 | Same for kindling, wood briquettes, wood pellets | as 1 | V2, V3 |
| 3 | Delivery charge (km beyond the radius): ancillary or separate | UStAE, Nebenleistung | V4 |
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

1. **F3:** „geliefert“ price includes delivery within the base radius; only km beyond it is a separate item?
2. **F4:** package uses the neutral terms (frisch/luftgetrocknet/kammergetrocknet, Nadelholz, Mischholz, ab Hof/geliefert); the old „Beispielkategorien für Brennholz laden“ button is replaced by the package?
3. Default unit **Raummeter** or **Ster** (pending expert item 9)?
4. „Stapeln“ per **rm** or **pauschal**?
5. App gaps before P1 can be published: **category field on products (F2)**, **bulk price change (F12)**, **practice products removable (F6)**. Agree to put them on the main-app list?
6. Part 8 as setup questions (F7, F8) and verification record in part 1 (F10) – adopt for all packages?
