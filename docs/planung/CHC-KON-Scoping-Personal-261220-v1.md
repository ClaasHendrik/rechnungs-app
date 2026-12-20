# Personal (HR-Datenlogger) – Scoping (v1, 20.12.2026, S)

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
  in some form (see §8, P's research). The value for the user is „Ende des Monats: ein Knopf, fertig“.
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
- **Effort (rough):** MVP (sections 3–6 with the defaults) ≈ 2½–3 working days for S, including tests and test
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
  createdAt, change stamps

work_days                                -- one row per person per day
  id, staffId → staff, date
  startMinute?, endMinute?, breakMinutes, minutes          -- minutes = end − start − break, or typed directly
  source (MANUAL | FROM_ZEITEN)                            -- shows "aus Zeiten übernommen"
  note, createdAt, change stamps
  unique (staffId, date)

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
4. **Von–bis mit Pause, oder nur Stunden?** Vorschlag: beides erlaubt. Von–bis ist der Standard, weil der Nachweis
   meist Beginn und Ende verlangt (§8).
5. **Urlaubskonto (Anspruch, Rest, Übertrag ins nächste Jahr)?** Vorschlag: im ersten Schritt nur genommene Tage
   zählen; der Anspruch kann eingetragen werden, die Rechnung „Resturlaub“ kommt danach (+½ Tag).
   Geschmacksfrage → *dritte Option:* Einstellung „Urlaubskonto führen: ja/nein“.
6. **Betriebsferien und Feiertage für alle auf einmal eintragen?** Vorschlag: ja, „Abwesenheit für mehrere“.
   Gesetzliche Feiertage je Bundesland als Liste im Gerät, abschaltbar.
7. **Minijob-Grenze anzeigen?** Vorschlag: ja, ruhig: „Noch etwa 12 Stunden bis zur Minijob-Grenze in diesem Monat“
   (aus Stundenlohn und Grenze). Kein Sperren.
8. **Export-Format:** Vorschlag: PDF (Stundennachweis zum Unterschreiben) und CSV. Ein DATEV-Format (LODAS/ASCII)
   erst, wenn ein Lohnbüro es konkret verlangt (+1 Tag).
9. **Datenschutz:** Vorschlag: „Mitarbeiter löschen“ wie beim Kunden – Arbeitszeiten werden anonymisiert, solange
   sie aufbewahrt werden müssen (Frist laut §8), danach gelöscht. Krankmeldung nur als „krank“, ohne Grund.
10. **Name des Bereichs:** Vorschlag „Personal“. *Alternativen:* „Mitarbeiter“, „Arbeitszeiten“.

## 8. Rechtliche Anforderungen → P's research

Placeholder: P researches these and fills them in. S's code then follows P's results. The items below are open
questions, **not** statements of the law.

- Duty to record working time in Germany: scope, form (start, end, duration?), who records, since when.
- Special rules for minijobs and certain sectors (e.g. recording within a deadline).
- Retention period for working-time records, and how that fits the deletion request (Q9).
- Breaks and maximum working time: does the app only *show* hints, or must it do more? (Default: hints only.)
- Sick days and health data: what may be stored, how it must be protected.
- Holiday entitlement rules (minimum leave, carry-over), only relevant if Q5 includes the holiday account.
- Austria and Switzerland (DACH): differences that matter for the same screens.

## 9. Test plan (when built)

Robolectric tests on the DAOs (unique person and day, absence over a month boundary, half days), the Zeiten prefill
(several projects on one day → one day row), CSV/PDF export (TEST names only), the privacy request, backup and
restore with the new tables, guide screenshots for the test protocol (Personal, Monat, Tag, Abwesenheit, Export),
and new TFs from the next free number.
