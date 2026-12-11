# CHC-KON-M11-P7-Unterricht – package P7 „Musik- & Nachhilfeunterricht“, complete

Status: 11.12.2026, v2 (v1 same day, checked against 0.9.13; v2 re-checked against **0.9.15, build 730 `f70b32f`**, which adds recurring invoices) · Basis: CHC-KON-M11-IndustryPackages v3, P1 spec v2 and wave-2 specs, branch `claude/eager-ride-0wcwep` · From: Claude · **Specs only, no screens.**

**Who it is for (Berufsgruppe G07):** private music teachers, tutors (Nachhilfe), small music schools and tutoring institutes, course teachers; mostly solo, many Kleinunternehmer, some with an exemption certificate. Customers: parents paying for children, adult pupils, public bodies paying tutoring for entitled children (Bildung und Teilhabe). Billing: monthly fee, annual fee in monthly instalments, per lesson, per course.

**Shared rules (as P1):** packages are free; no real prices; setup questions decide the defaults; every legal/tax point goes to the experts before publication and is recorded; all UI and package texts German. **Own content:** nothing taken over from other packages.

---

## 0. What writing P7 showed (findings, checked against 0.9.15 / build 730)

| # | Finding | Where | Proposal |
|---|---|---|---|
| U1 | **Recurring invoices are in 730** (monthly plans, season months, end date, a draft per pupil on the last day of the period, „Alle N abschließen“, Leistungszeitraum on PDF and XRechnung). **U1a missing:** billing at the *start* of the period – lesson fees are usually paid in advance; no proration of a shortened last period; review 730 R1: after restoring an older backup the app can create periods that were already billed | P7-02 | P7-02 works for fees billed after the month; **U1a** (option „zum Beginn des Zeitraums abrechnen“) and the double-billing guard onto the main-app list |
| U2 | **The annual fee in 12 monthly instalments works today.** Many music schools bill a yearly fee payable monthly. The app's instalments (`installmentCount` 12, monthly) do exactly that: one invoice, twelve due dates, open amount per instalment | P7-01 | — (works today; P7-01 becomes the main guide; also an answer for P8/P3 if the experts accept a yearly invoice, P8 L3) |
| U3 | **Payer ≠ participant works with a workaround:** customer = parent, pupil's name in the line text (one line per child). Missing: pupils as persons under a customer (names, instrument, start date), used by recurring invoices and texts | P7-03 | Main-app gap (v3), **not blocking** v1 thanks to the workaround |
| U4 | **Teaching exemption needs the exemption note** on the invoice (= X1); rate ZERO prints nothing. The legal basis was reformed recently (§ 4 Nr. 21 UStG) – who is exempt with or without a certificate must be checked | part 8, P7-01 | Shared gap X1 + expert item 1 |
| U5 | **Mixed lines: exempt lesson + 19 % instrument rental** on one invoice work today (rate per line); the exemption note is missing (X1) | P7-05 | X1 |
| U6 | **Bildung und Teilhabe (BuT):** public bodies (Jobcenter, Landkreis) pay tutoring for entitled children. Invoice goes to the body, names the child and the approval reference; often as XRechnung. XRechnung with Leitweg-ID exists; the approval reference needs a printed note per invoice (= P2 H2) | P7-04 | Shared gap H2; workaround: reference in the line text |
| U7 | **Units „Einheit“ (lesson of 45 min) and „Monat“ missing** (= P8 R3) | part 2 | Add (tiny) |
| U8 | **SEPA direct debit** is the norm for monthly fees (= P8 R8) | P7-01/02 | Shared gap |
| U9 | **Lessons cancelled at short notice** are charged under most teaching contracts; no feature needed (text), VAT follows the lesson (verify) | FAQ | Text only |
| U10 | **Gross prices** (K4, P4): non-exempt teachers with VAT show end prices to parents – same 1-cent issue | P7-05 | Shared gap K4 |
| U11 | **Minors' data:** pupils' names on invoices are fine; no other data about children in the package | part 9 | Content rule |

---

## Part 8 · VAT and legal defaults – setup questions

### 8.1 Setup questions

| # | Question (German) | Answer → effect | Default |
|---|---|---|---|
| Q1 | „Sind Sie Kleinunternehmer nach § 19 UStG?“ | Ja → § 19 on. Nein → Q2 | **none** (very frequent – must be answered) |
| Q2 | (if Nein) „Ist Ihr Unterricht von der Umsatzsteuer befreit (z. B. mit Bescheinigung der zuständigen Landesbehörde)?“ | Ja → lessons „steuerfrei“ + note (after X1 and expert item 1); Nein → 19 % | **none** – must be answered |
| Q3 | „Was unterrichten Sie?“ (several) – Instrument/Gesang · Nachhilfe · Kurse/Gruppen | items of part 4 | first ticked |
| Q4 | „Wie rechnen Sie meistens ab?“ – Jahresgebühr in Monatsraten · jeden Monat · je Stunde · je Kurs | default items, guides | Jahresgebühr in Monatsraten |
| Q5 | „Rechnen Sie Lernförderung mit dem Jobcenter oder Landkreis ab (Bildung und Teilhabe)?“ | Ja → guide P7-04, Leitweg-ID field stressed | Nein |
| Q6 | „Vermieten Sie Instrumente?“ | Ja → item Mietinstrument (19 %), guide P7-05 | Nein |

### 8.2 VAT per case (only if Q1 = Nein) – expert input

| Case | Proposal | Expert question | Pointer |
|---|---|---|---|
| V1 Unterricht (Instrument, Nachhilfe, Kurse) | **– bitte prüfen –** (steuerfrei with certificate / 19 % without) | Who is exempt after the reform – with a certificate only, or also private teachers for school education? Hobby music lessons? Required note | § 4 Nr. 21 UStG (version after JStG 2024) |
| V2 Material, Noten | follows the lesson? | ancillary to the exempt lesson or 19 %? | single supply |
| V3 Instrumentenmiete | 19 % | confirm (rental is not teaching) | § 12 Abs. 1 UStG |
| V4 Anmeldegebühr | follows the lesson? | confirm | — |
| V5 Lernförderung (BuT) an Behörden | as V1 | confirm; anything special when a public body pays? | § 4 Nr. 21 UStG |

### 8.3 Mandatory-fields check
As P1. **Plus P7:** pupil's name on every line when the payer is a parent (U3 workaround); exempt invoice: exemption note (X1); BuT invoice: approval reference (U6) and Leitweg-ID when required.

### 8.4 Other legal points (FAQ)

| # | Topic | Expert question | Pointer |
|---|---|---|---|
| L1 | Annual invoice with instalments | Is one annual invoice with 12 due dates a proper invoice for all 12 months (also for VAT payers)? | § 14 UStG, UStAE 14.5 |
| L2 | Leistungszeitraum | „Schuljahr 2026/27“ or „01.09.2026–31.08.2027“ enough as time of supply? | § 14 Abs. 4 Nr. 6 UStG |
| L3 | BuT | What must an invoice to the Jobcenter/Landkreis contain? XRechnung required? | SGB II § 28, E-Rechnungsverordnung, local rules |
| L4 | Cancelled lessons | Charged lesson not taken: still exempt/taxable like the lesson? | § 1 UStG |
| L5 | § 19 note | wording after the 2025 reform | § 19 UStG, § 34a UStDV |

---

## Part 7 · Text blocks

| ID | Where | Text (German) | Status |
|---|---|---|---|
| TB-01 | Einleitung (Jahresgebühr) | „Unterrichtsgebühr für {Teilnehmer}, Schuljahr {Jahr}, zahlbar in 12 Monatsraten.“ | free (pupil typed until U3) |
| TB-02 | Einleitung (Monat) | „Unterrichtsgebühr für {Teilnehmer}, {Monat}.“ | free; needs placeholders (D4) |
| TB-03 | Zahlung | „Zahlbar jeweils bis zum 5. des Monats.“ | free |
| TB-04 | Steuerbefreiung | „Steuerfrei nach § 4 Nr. 21 UStG.“ | **verify** (V1); needs X1 |
| TB-05 | Lernförderung | „Lernförderung für {Teilnehmer} gemäß Bewilligung {Aktenzeichen} vom {Datum}.“ | free; needs H2 (today in the line text) |
| TB-06 | Absage | „Kurzfristig abgesagte Stunden werden laut Unterrichtsvertrag berechnet.“ | free |
| TB-07 | § 19 note | as P1 | **verify** (L5) |
| TB-08 | Lastschrift | as P8 TB-05 | free; needs U8 |
| TB-09 | Schlusstext | „Vielen Dank – wir freuen uns auf die nächsten Stunden.“ | free |

## Part 2 · Units
Einheit (default, 45 min, **new U7**) · Stunde (60 min) · **Monat (new, U7)** · Kurs (= pauschal) · Stück (material, rental).

## Part 5 · Warengruppen
Unterricht · Kurse · Lernförderung (BuT) · Material & Miete. (Material & Miete separate because of V2/V3.)

## Part 4 · Typical items (no prices)

| Item | Unit | Warengruppe | Case | Shown if |
|---|---|---|---|---|
| Unterricht (price table, part 3) | Einheit | Unterricht | V1 | always |
| Jahresgebühr Einzelunterricht | pauschal | Unterricht | V1 | Q4 Jahresgebühr |
| Monatsgebühr Einzelunterricht | Monat | Unterricht | V1 | Q4 jeden Monat |
| Nachhilfe Einzel | Einheit | Unterricht | V1 | Q3 Nachhilfe |
| Probestunde | Einheit | Unterricht | V1 | always |
| Kursgebühr | pauschal | Kurse | V1 | Q3 Kurse |
| Lernförderung (BuT) | Einheit | Lernförderung (BuT) | V5 | Q5 Ja |
| Anmeldegebühr | pauschal | Unterricht | V4 | always |
| Material / Noten | pauschal | Material & Miete | V2 | always |
| Mietinstrument | Monat | Material & Miete | V3 | Q6 Ja |

## Part 6 · Document settings
Rechnung, Storno on · **Ratenzahlung (12 Monatsraten) on – works today (U2)** · Wiederkehrende Rechnung on (730; draft at month end, in advance after U1a) · Angebot off (on for courses later) · Auftrag/Lieferschein hidden · E-Rechnung/XRechnung on for public bodies (BuT) · Layout Vollständiges Layout.

## Part 9 · Customer defaults
Steuerstatus „Privatperson (Inland)“ · customer = **the payer** (parent); pupils' names in the line text until U3 · Zahlungsart Überweisung (Lastschrift after U8) · Zahlungsziel: 5th of the month · fields stressed: Name of the payer, E-Mail, Telefon; for public bodies Leitweg-ID and Aktenzeichen. No other data about children (U11).

## Part 1 · Identity
ID `de.coors.kontor.paket.unterricht` · „Musik- & Nachhilfeunterricht“ · short: „Für Musik- und Nachhilfelehrer: Jahresgebühr in Monatsraten, Eltern zahlen für Kinder, Lernförderung mit dem Jobcenter.“ · Berufsgruppe G07 · 1.0.0 · Rechtsstand + verification record.

---

## Part 11 · Guides

**P7-01 „Jahresgebühr in 12 Monatsraten“** – works today (U2); exemption note waits for X1
1. Neue Rechnung, Kunde TEST Familie Muster (zahlt). 2. Position „Jahresgebühr Einzelunterricht – Lena Muster, Klavier, 45 min“. 3. Zahlung in 12 Raten, monatlich, erste Rate 05.09. 4. Abschließen, senden. 5. Jeden Monat Zahlung erfassen – die App zeigt die offene Rate.

**P7-02 „Monatsgebühren für alle Schüler auf einmal“** – works with 730 for fees billed after the month; in advance needs U1a (ship set: P7-01 to P7-05)
1. Je Schüler einmal eine wiederkehrende Rechnung (monatlich). 2. Am Monatsende liegen die Entwürfe für alle Schüler bereit. 3. Durchsehen, „Alle abschließen“ und senden.

**P7-03 „Eltern zahlen für zwei Kinder“** – works today (U3 workaround)
1. Kunde TEST Familie Muster. 2. Position 1: „Klavier – Lena Muster“, Position 2: „Nachhilfe Mathe – Tim Muster, 8 Einheiten“. 3. Abschließen.

**P7-04 „Lernförderung mit dem Jobcenter abrechnen“** – works today (reference in the line text; H2 later)
1. Kunde TEST Landkreis Beispielkreis, Leitweg-ID. 2. Position „Lernförderung Mathe – Tim Muster, Bewilligung AZ 123/26“, 10 Einheiten. 3. Abschließen → XRechnung. 4. Über das Portal einreichen.

**P7-05 „Unterricht und Mietinstrument auf einer Rechnung“** – works today technically; note waits for X1
1. Position Unterricht (steuerfrei, if V1). 2. Position „Mietinstrument Geige ¾“ (19 %). 3. Vorschau: zwei Steuersätze, Hinweis zur Befreiung (X1).

**Later:** P7-06 Kurs mit Enddatum (end date exists in 730) · P7-07 Lastschrift (U8) · P7-08 Schüler als Personen beim Kunden (U3) · P7-09 Probestunde und Anmeldung (today).

**Checklists:** „Neuer Schüler“ (wer zahlt, Name des Kindes, Unterrichtsart, Beginn, Zahlungsweg) · „Schuljahresbeginn“ (Jahresrechnungen, Preise prüfen) · „Monatsanfang“ (Raten-Zahlungseingänge geprüft, Erinnerungen) · „Lernförderung“ (Bewilligung mit Aktenzeichen, Zeitraum, bewilligte Stunden).

## Part 12 · Test cases (practice prices; Kleinunternehmer or exempt unless stated)

| TC | Covers | Data | Expected |
|---|---|---|---|
| P7-TC1 | P7-01 | TEST Familie Muster: Jahresgebühr Klavier Lena 1.440,00, 12 Raten monthly from 05.09. | One invoice 1.440,00 €, 12 instalments of 120,00, no VAT (§ 19 note or exemption note after X1) |
| P7-TC2 | P7-02 | 15 pupils × 120,00 + 5 pupils × 95,00 per month | 20 drafts on the last day of the month, total 2.275,00 € (730) |
| P7-TC3 | P7-03 | Klavier Lena 120,00 + Nachhilfe Tim 8 × 25,00 | 320,00 € on one invoice, both names on the lines |
| P7-TC4 | P7-04 | TEST Landkreis Beispielkreis: Lernförderung 10 × 25,00 | 250,00 €, XRechnung with Leitweg-ID, reference in the line text |
| P7-TC5 | P7-05 | not KU, lessons exempt: Unterricht 120,00 (0 %) + Mietinstrument 25,00 (19 %) | Netto 145,00 · USt. 4,75 · Brutto 149,75; exemption note (X1) |

## Part 14 · Story
> Zum Schuljahresbeginn schreiben Sie jeder Familie eine Jahresrechnung mit zwölf Monatsraten – die App zeigt Ihnen jeden Monat, wer seine Rate bezahlt hat. Familie Muster bekommt eine Rechnung für beide Kinder, mit den Namen auf den Positionen. Die Lernförderung für Tim rechnen Sie als XRechnung mit dem Landkreis ab. Und wer eine Geige mietet, sieht Miete und Unterricht getrennt auf einer Rechnung.

## Part 15 · Glossary
Einheit („eine Unterrichtsstunde, meist 45 Minuten“) · Jahresgebühr / Monatsrate · Teilnehmer und Zahler · Bescheinigung der Landesbehörde (**verify**) · Bildung und Teilhabe / Lernförderung (**verify**) · Bewilligung, Aktenzeichen · Leitweg-ID · Lastschrift.

## Part 16 · FAQ and limits
FAQ: Ist mein Unterricht von der Umsatzsteuer befreit? · Wie bekomme ich die Bescheinigung? · Darf ich abgesagte Stunden berechnen? · Was braucht das Jobcenter auf der Rechnung? · Jahresrechnung oder jeden Monat eine Rechnung? · Darf ich den Namen des Kindes auf die Rechnung schreiben?
**Limits:** kein Stundenplan und keine Anwesenheitsliste (Modul Termine, geplant), keine Schülerverwaltung mit Noten oder Fortschritt, kein Lastschrifteinzug bei der Bank (keine SEPA-Datei), keine Elternkommunikation.

## Part 17 · Practice data
Customers: TEST Familie Muster (zahlt für TEST Lena Muster und TEST Tim Muster) · TEST Herr Beispiel (erwachsener Schüler) · TEST Landkreis Beispielkreis (Behörde, Test-Leitweg-ID, BuT) · TEST Musikverein Harmonie e. V. (Gruppenkurs).
Practice prices: Einzel 22 / 30 / 38 · Zweiergruppe 15 / 20 / 26 · Gruppe 10 / 14 / 18 (30 / 45 / 60 min, per lesson) · Jahresgebühr Einzel 45 min 1.440,00 · Monatsgebühr 120,00 / 95,00 · Nachhilfe Einzel 25,00 · Probestunde 15,00 · Kursgebühr 180,00 · Anmeldegebühr 20,00 · Mietinstrument 25,00 / Monat.

---

## Part 3 · Price table – provisional
Group „Unterricht“: **Art** (Einzel, Zweiergruppe, Gruppe) × **Dauer** (30, 45, 60 min), unit Einheit, 9 entries. Monthly and annual fees are single items. Waits for the price-table decision.

## Part 10 · Module suggestions – provisional
Termine & Einsatzplanung (timetable, attendance) · Kontakte (M9) · Belege (sheet music, instrument repairs – main app).

## Part 13 · Dashboard – provisional
Offene Monatsraten · aktive Schüler / Verträge (needs U1/U3) · Umsatz · § 19-Zähler (KU).

---

## Prüfliste für die Fachleute (P7, German)

| Nr. | Frage | Fundstelle (Hinweis) |
|---|---|---|
| 1 | **Kernfrage:** Steuerbefreiung von Unterricht nach der Neufassung von § 4 Nr. 21 UStG – wer ist befreit (mit Bescheinigung, Privatlehrer für Schulunterricht, Musikunterricht als Hobby)? Wortlaut des Hinweises | § 4 Nr. 21 UStG (Fassung JStG 2024) |
| 2 | Material, Noten, Anmeldegebühr: teilen sie die Befreiung des Unterrichts? | Einheitlichkeit der Leistung |
| 3 | Instrumentenmiete neben befreitem Unterricht: 19 %? | § 12 Abs. 1 UStG |
| 4 | Jahresrechnung mit 12 Fälligkeiten: ordnungsgemäße Rechnung für alle Monate? Leistungszeitraum „Schuljahr 2026/27“ ausreichend? | § 14 UStG, UStAE 14.5, § 14 Abs. 4 Nr. 6 UStG |
| 5 | Lernförderung (Bildung und Teilhabe): Rechnungsinhalt, XRechnung-Pflicht gegenüber Jobcenter/Landkreis | SGB II § 28, E-Rechnungsverordnung |
| 6 | Kurzfristig abgesagte, berechnete Stunden: gleiche umsatzsteuerliche Behandlung wie der Unterricht? | § 1 UStG |
| 7 | Hinweis bei Kleinunternehmern nach der Reform 2025 | § 19 UStG, § 34a UStDV |

---

## Decisions for Claas (P7)

1. **P7-01 „Jahresgebühr in 12 Monatsraten“ as the main guide** – it works today (U2), so P7 does not wait for recurring invoices. Agree?
2. Payer ≠ participant: workaround (pupil in the line text) for v1; pupils as persons (U3) later. Agree?
3. Q2 (exemption) without a default – the user must answer, like Q1. Agree?
4. BuT (P7-04) in the ship set – it is common for tutors and works today. Agree?
5. **U1a** „zum Beginn des Zeitraums abrechnen“ as an option per recurring plan (lessons are paid in advance) – onto the main-app list, together with the double-billing guard from the 730 review (R1)?
