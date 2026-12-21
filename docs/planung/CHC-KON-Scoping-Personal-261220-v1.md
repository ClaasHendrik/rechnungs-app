# Personal (HR-Datenlogger) – Scoping (v1, 20.12.2026, S; §8 filled from P's research, M #52)

Scope only, no code (M #51.1). The structure follows the Termine scoping (`CHC-KON-Scoping-Termine-261219-v1.md`).
Chat and tech text are in English. The questions for Claas and all screen text are in German, so they can go to Claas
directly. The German prose follows the writing rule from 20.12.: numbers below twelve as words, „und“ instead of „&“
except in names. Screen texts keep digits.

## 1. Executive summary

- **What it is:** a simple record of who worked when, and who was away, for small teams. It holds working time per
  person per day (start, end, break), absences (Urlaub, krank, other), and a monthly export for the payroll office or
  tax advisor. **No payroll:** Kontor calculates no wages, taxes or social insurance. The payroll office keeps doing
  that.
- **Why:** the process map shows the same paper habit everywhere. Hours go on a slip or into WhatsApp, and at the
  end of the month someone types them into an email to the tax advisor. A legal duty to record working time exists
  for every employer, and in some sectors and for every mini-job it is detailed (see §8). The value for the user is „Ende des Monats: ein Knopf, fertig“.
- **Proposed shape:** a section „Personal“ **inside Kontor** (not an extra app). Reasons: it needs a real staff list,
  which Zeiten, Termine and later Team & Abgleich will all use. The data is small. It's an office task, done on the
  same device as invoicing. The alternative (an extra app like Termine) is question Q1.
- **Reuse, not double entry:** where Zeiten already holds a person's hours for a day, the day is **prefilled from
  Zeiten** (earliest start, latest end, breaks). The user only confirms. Termine can prefill planned days off later.
- **Deliberately out:** payroll, payslips, time clock or terminal hardware, GPS tracking, holiday approval
  workflows between phones (needs Team & Abgleich), shift planning (that is Termine).
- **Market check (flag):** time-recording apps for craft businesses usually offer a stamp clock on each worker's
  phone with cloud sync, plus DATEV-ready export. Without internet we can do a one-device record and a CSV/PDF
  export. That is below market standard for teams where each worker records on their own phone, and fits the
  single-device office. The DATEV format is question Q8.
- **Effort (rough):** MVP (sections 3–6 with the defaults, incl. §8) ≈ 3–3½ working days for S, including tests and test
  protocol cases. DATEV-LODAS/ASCII export +1 day. Per-person holiday account (entitlement, remaining days) +½ day.

## 2. Who uses it and how

| Business | Staff | Today | What matters |
|---|---|---|---|
| Brennholzhandel (first user) | owner + 1–2 helpers, some minijob | paper slip, owner adds up | minijob hours per month, quick |
| Handwerk (Steven, Q1 2027) | 3–8 people, apprentice | Stundenzettel per week, office types up | per-person month view, sick days, export to the tax advisor |
| Dienstleistung (cleaning, care) | part-time staff, minijob | WhatsApp messages | many short days, minijob limit in view |

One person records for everybody, on one device (the same lesson as Zeiten and Termine).

## 3. Data (all in Kontor's database, one schema bump by the release manager)

```
staff                                   -- the first real staff list in Kontor
  id, name, active, kind (VOLLZEIT | TEILZEIT | MINIJOB | AZUBI | AUSHILFE)
  weeklyHours?, workDays (Mo–Fr default, bit mask)        -- for "Soll" and holiday counting
  holidayDaysPerYear?                                      -- only if Q5 = yes
  startDate?, endDate?, note
  needsStartEnd (bool)                                     -- §8: § 17 MiLoG person (minijob, or the business is in a § 2a sector)
  createdAt, change stamps

work_days                                -- one row per person per day
  id, staffId → staff, date
  startMinute?, endMinute?, breakMinutes, minutes          -- minutes = end − start − break, or typed directly
  source (MANUAL | FROM_ZEITEN)                            -- shows "aus Zeiten übernommen"
  note, createdAt, change stamps
  unique (staffId, date)

work_day_log                            -- §8: who changed which day when (trust in the records)
  id, workDayId, at, device, field, oldValue, newValue

absences
  id, staffId → staff, fromDate, toDate, kind (URLAUB | KRANK | KIND_KRANK | FEIERTAG_FREI | SONSTIGES)
  halfDay (bool), note                                     -- note never asks for a reason for KRANK
  createdAt, change stamps
```

- **Zeiten and Termine** today use free-text worker names. Migration: the staff list is built from the names
  already used („Diese Namen kommen in Zeiten vor – als Mitarbeiter übernehmen?“). Afterwards both apps offer the
  staff list, and free text stays allowed (generosity over strictness).
- **Sick days are health data.** We store only „krank“ and the dates, never a reason or a diagnosis. Wording is calm
  (Leitlinie #15): „Diese Angaben bleiben auf diesem Gerät.“
- **Backup** includes the three tables like every module. The GDPR request for a staff member is analogous to the
  customer privacy request (Q9).

## 4. Screens (sketches)

**Personal** (entry under „Mehr“ in Kontor; a list of people)

```
┌ Personal ─────────────────── Dez 2026 ◀ ▶ ┐
│ TEST Klaus     Vollzeit   152 h · 2 Tage Urlaub │
│ TEST Jana      Minijob     38 h  (Grenze ok)    │
│ TEST Azubi     Azubi      120 h · 1 Tag krank   │
│                                                 │
│ [ Monat exportieren ]          [ + Mitarbeiter ] │
└─────────────────────────────────────────────────┘
```

**Monat einer Person** (one line per day, quick entry)

```
┌ TEST Klaus · Dezember 2026 ─────────────┐
│ Mo 14.12.  07:00–16:00  P 45  8:15  ✎   │
│ Di 15.12.  07:00–15:30  P 30  8:00  Zeiten│
│ Mi 16.12.  Urlaub                        │
│ Do 17.12.  — fehlt —  [aus Zeiten: 7:30] │
│ …                                        │
│ Summe 152:30 h · Soll 160 h · Urlaub 2   │
│ [ + Abwesenheit ]                        │
└──────────────────────────────────────────┘
```

- „— fehlt —“ is a neutral hint, not an error (no alarms). If Zeiten has hours for that day, one tap takes them over.
- §8: for a person with `needsStartEnd`, a worked day still without an entry after five days gets a calm note on the
  Personal page („Für Jana fehlen noch zwei Tage. Bitte bis zum 7. Tag nachtragen.“). A day total above 8 h is shown
  in the normal colour with a small „über 8 h“ label, no warning colour.
- **Tag bearbeiten:** von – bis – Pause, or just hours. The minimum break is a calm hint only, never a block (§8).

**Abwesenheit**: Art, von–bis, halber Tag, Notiz. Several people at once (e.g. „Betriebsferien“) is question Q6.

**Monat exportieren**: choose month and people → PDF „Stundennachweis“ (one page per person, with a signature line)
and CSV (one row per person per day). Shared through the phone's share sheet (email to the tax advisor) like every
other export. No sending of our own.

**In other places:** in Zeiten, the worker field offers the staff list. In Termine, „Klaus hat Urlaub“ is shown as a
calm hint when planning.

## 5. Links to the other modules

- **Zeiten & Projekte:** source for prefilled days (sum per person per day across projects). Zeiten stays the
  record of *what for* (customer and project), Personal the record of *how long that person worked*. One entry can
  feed both, so nobody types twice.
- **Termine:** absences shown while planning; planned days off could create an absence (later).
- **Belege & Ausgaben:** none in the MVP (expense claims of staff are a later topic).
- **Team & Abgleich (later):** each worker records on their own phone and the office device collects. The tables
  above are designed for that already (change stamps).

## 6. Without internet

Everything stays on the device. The export goes through the share sheet, and the user's own email app sends it.
No time server, no GPS.

## 7. Fragen an Claas (jeweils mit Vorschlag)

1. **In Kontor oder eigene Zusatz-App?** Vorschlag: als Bereich „Personal“ in Kontor, weil die Mitarbeiterliste
   auch von Zeiten und Termine gebraucht wird. *Alternative:* eigene App wie Termine, Daten in Kontor.
2. **Wer erfasst?** Vorschlag: eine Person im Büro für alle, auf einem Gerät. Erfassen auf dem Handy jedes
   Mitarbeiters kommt mit Team & Abgleich. (Unter Marktstandard für größere Teams – bewusst.)
3. **Arbeitszeit aus Zeiten übernehmen?** Vorschlag: ja, als Vorschlag zum Bestätigen („aus Zeiten: 7:30“), nie
   automatisch.
4. **Von–bis mit Pause, oder nur Stunden?** Vorschlag (nach §8 angepasst): von–bis ist der Standard. Für Minijobber
   und für Betriebe in Bau, Forst und ähnlichen Branchen verlangt das Gesetz Beginn, Ende und Dauer – dort fragt das
   Formular immer nach von–bis. „Nur Stunden“ bleibt möglich, mit einem ruhigen Hinweis, dass dann Beginn und Ende
   fehlen.
5. **Urlaubskonto (Anspruch, Rest, Übertrag ins nächste Jahr)?** Vorschlag: im ersten Schritt nur genommene Tage
   zählen; der Anspruch kann eingetragen werden, die Rechnung „Resturlaub“ kommt danach (+½ Tag).
   Geschmacksfrage → *dritte Option:* Einstellung „Urlaubskonto führen: ja/nein“.
6. **Betriebsferien und Feiertage für alle auf einmal eintragen?** Vorschlag: ja, „Abwesenheit für mehrere“.
   Gesetzliche Feiertage je Bundesland als Liste im Gerät, abschaltbar.
7. **Minijob-Grenze und Mindestlohn anzeigen?** Vorschlag: ja, ruhig: „Noch etwa 12 Stunden bis zur Minijob-Grenze
   in diesem Monat“ (aus Stundenlohn und Grenze) und ein leiser Hinweis, wenn ein eingetragener Stundenlohn unter dem
   Mindestlohn liegt. Beide Werte als Einstellung mit Stand-Datum, weil sie sich jedes Jahr ändern. Kein Sperren.
8. **Export-Format:** Vorschlag: PDF (Stundennachweis zum Unterschreiben) und CSV. Ein DATEV-Format (LODAS/ASCII)
   erst, wenn ein Lohnbüro es konkret verlangt (+1 Tag).
9. **Datenschutz:** Vorschlag (nach §8 angepasst): „Mitarbeiter löschen“ entfernt sofort alles, was nicht
   aufbewahrt werden muss (Abwesenheiten, Notizen). Die Arbeitszeiten bleiben mit Namen zwei Jahre ab dem jeweiligen
   Tag erhalten, weil sie als Nachweis gegenüber dem Zoll dienen, und werden danach von selbst gelöscht. Krankmeldung
   nur als „krank“, ohne Grund.
10. **Branche:** Gehört der Betrieb zu Bau, Forst, Transport, Gastronomie, Reinigung oder einer anderen Branche aus
    § 2a SchwarzArbG? Vorschlag: eine Frage in den Firmendaten („Für meine Branche gelten strengere
    Aufzeichnungspflichten“), Standard „weiß nicht“ = wie „ja“ behandeln, weil das für den Nutzer nur ein Feld mehr
    bedeutet und ihn sicherer macht. (Der Name des Bereichs bleibt „Personal“, *Alternativen:* „Mitarbeiter“,
    „Arbeitszeiten“.)

## 8. Rechtliche Anforderungen (from P's research, `docs/investor/CHC-KON-Rechtliche-Anforderungen-261220-v1.md`, Part A)

Source: P's research of 20.12.2026 (IHK sheets, BAG ruling, draft law). Items P marked „verify“ stay marked here.
**No „gesetzeskonform“ claim** in the product or marketing (P's A3).

### What applies, and what the data logger covers

| Rule (P, Part A1) | Who | Duty | Covered by the logger? |
|---|---|---|---|
| § 3 ArbSchG + BAG 13.09.2022 | every employer | a system to record working time; form free | ✔ Personal *is* such a system (all working time per person, not only project time – the gap P found in Zeiten) |
| § 16 Abs. 2 ArbZG | every employer | record time beyond 8 h per day, keep 2 years | ✔ all time is recorded; day totals above 8 h are labelled quietly (§4) |
| § 17 MiLoG | mini-jobbers, and all staff in § 2a SchwarzArbG sectors (Bau, Forst, transport, gastronomy, cleaning …) below the wage threshold | start, end and duration, recorded by the end of the 7th day, kept 2 years, in German, available in Germany | ✔ von–bis per day for these people (`needsStartEnd`, Q4, Q10); calm note after five days (§4); German PDF per person and month; ✔ kept on the device in Germany |
| MiLoDokV exemption | above a monthly gross threshold (figure **verify**), family members of the owner | no § 17 duty | nothing to build: the user simply records less, or the staff kind is set without `needsStartEnd` |
| MiLoAufzV | purely mobile work | duration only | ✔ „Nur Stunden“ stays possible |
| ArbZG reform (draft, not adopted; **verify**) | all | electronic, same-day recording; ≤10 staff may keep paper | ✔ electronic already; „same day“ would only change the note in §4 from five days to the same evening |

### What it does not cover (said openly)

- **Proof of when an entry was made:** the device clock and `work_day_log` show when a day was entered or changed; that
  is evidence, not a tamper-proof record. No certification.
- **Records made on the worker's own phone** – only with Team & Abgleich.
- **Wage thresholds, minimum wage and mini-job limit** change every year: the app shows them as settings with a date,
  and the user (or a later app update) keeps them current. We give no legal advice.
- **Employment contracts** (NachwG, signed paper in § 2a sectors) – not part of Kontor.
- **Austria and Switzerland:** not researched yet (P's research covers Germany).

### Defaults changed because of the law

- Q4: von–bis is required in the form for § 17 people (calm, „Nur Stunden“ still possible with a note).
- Q7: minimum-wage note added; limits are dated settings.
- Q9: on deletion, working times stay two years for the Zoll, then go by themselves; everything else goes at once.
- Q10 (new): the sector question, „weiß nicht“ treated like „ja“.
- Data: `staff.needsStartEnd` and `work_day_log` added (§3); retention two years from each day.
- Effort: +½ day for the log, the five-day note and the sector setting (MVP now ≈ 3–3½ days).

## 9. Test plan (when built)

Robolectric tests on the DAOs (unique person and day, absence over a month boundary, half days), the Zeiten prefill
(several projects on one day → one day row), CSV/PDF export (TEST names only), the privacy request, backup and
restore with the new tables, guide screenshots for the test protocol (Personal, Monat, Tag, Abwesenheit, Export),
and new TFs from the next free number.
