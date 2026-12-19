# Termine & Einsatzplanung – Scoping (v1, 19.12.2026, S)

Scope only, no code (M #41.5, Claas 19.12.: code after Claas's Go once everything is clarified).
Chat/tech text in English; the questions for Claas and all screen text are in German, so they can go to Claas
directly.

## 1. Executive summary

- **What it is:** the planning side of Zeiten & Projekte. Zeiten records what *was* done; Termine plans what *will*
  be done: who goes where, when, for which customer/order/project. Also covers plain customer appointments
  (Besichtigung, Aufmaß, Lieferung, Abnahme).
- **Proposed shape:** one more extra app „Termine“ like Einkauf & Lager: **all data in Kontor's database**
  (Claas 19.12.), read and written through Kontor's Verbund provider; no own database; without Kontor the
  calm install hint. Kontor itself shows the next appointments on the start page and on the customer/order/project
  (read-only links), so a user without the extra app still sees them.
- **Core loop (MVP):** Woche ansehen → Termin anlegen (Kunde/Auftrag/Projekt, Zeit, Ort, wer) → am Tag: Liste
  „Heute“ mit Adresse (Navigation per Tipp) → nach dem Termin „Zeit erfassen“ (opens Zeiten with the hours
  prefilled) or „Lieferung erledigt“ (order status in Kontor).
- **Deliberately out of the MVP:** sync to workers' phones (needs Team & Abgleich – single device for now), route
  optimisation, online booking by customers, SMS/e-mail reminders to customers (Kontor has no internet; sharing via
  the phone's own apps is possible).
- **Market check (flag):** competitors (handwerk-oriented field-service apps) all sync a dispatcher calendar to
  every worker's phone through their cloud. We can't do that until Team & Abgleich; the MVP is „one planner, one
  device, share the day plan“ (PDF/text via WhatsApp, or print). That is below market standard for teams with
  several phones and fits the ≤10-person, often single-device target. Stated openly in the questions (Q3).
- **Effort estimate (rough, for Claas's planning):** MVP (sections 4–6, Q-defaults) ≈ 2–3 working days for S
  including tests and test-protocol cases; device calendar sync (Q6) +1 day; reminders (Q7) +½ day.

## 2. Who uses it and how (from the process map)

| Business | Typical appointment | Who plans | What matters |
|---|---|---|---|
| Brennholzhandel (first user) | Lieferung zum Kunden, Abholung | owner | a day's deliveries in a sensible order, address one tap away, „geliefert“ afterwards |
| Handwerk (Steven, Q1 2027) | Besichtigung/Aufmaß, Einsatz (1–3 days, 1–3 people), Abnahme | owner or office | who is free when; long jobs over several days; urgent job squeezed in („Notfall dazwischen“, process map §6) |
| Dienstleistung (cleaning, care, gardening) | regular visit (weekly/fortnightly) | owner | repeating appointments; hours afterwards |

Process-map finding that this must cover: **both a planned week view and a fast reactive insert** (§6), and
**one person planning for several workers** (same lesson as Zeiten).

## 3. Data (all in Kontor's database, one schema bump by the release manager)

```
appointments
  id, title, kind (BESICHTIGUNG | EINSATZ | LIEFERUNG | ABHOLUNG | ABNAHME | SONSTIGES),
  date, startMinute?, endMinute?           -- no times = whole day ("ganztägig")
  endDate?                                 -- multi-day jobs (Einsatz Mo–Mi); null = one day
  customerId? → customers, orderId? → orders, offerId? → offers, projectId? → projects
  addressMode (CUSTOMER | DELIVERY | OWN), street, houseNumber, postalCode, city   -- like order/project site address
  notes, status (GEPLANT | ERLEDIGT | ABGESAGT), doneAt?
  repeatRule? (WEEKLY | BIWEEKLY | MONTHLY, until?)   -- only if Q5 = yes
  createdAt, change stamps (Kontor's triggers, like every module table)

appointment_workers
  appointmentId → appointments (cascade), worker (free text, the same names Zeiten offers)
```

- Workers stay **free text** like in Zeiten (no staff table before Team & Abgleich) – the same name list is
  offered in both apps, so „Klaus“ is typed once.
- Links are optional: a plain appointment with only a title and time is allowed (generosity over strictness).
- Contract `KontorTermineContract` in `:verbund` with the DAO/JSON pattern of Belege/Zeiten (`termine.dao`),
  change notices on `changed/termine`.

## 4. Screens (sketches)

**Woche** (start screen; phone: one column per day as a list; tablet: 7 columns side by side)

```
┌ Termine ──────────────── KW 51 ◀ ▶ ┐
│ [Heute]  [Woche]  [Alle Mitarbeiter ▾]│
│ Mo 21.12.                             │
│  08:00–12:00  Einsatz · TEST Altbau   │
│               Klaus, Geselle 1  📍     │
│  14:00        Besichtigung · TEST Anna│
│ Di 22.12.     — frei —                │
│ Mi 23.12.  ganztägig  Lieferung (3)   │
│ …                                     │
│                        [ + Termin ]   │
└───────────────────────────────────────┘
```

**Heute** (the day plan for the person in the van)

```
┌ Heute, Mo 21.12. ─────────────────────┐
│ 1  08:00  TEST Anna · Lieferung 2 RM  │
│    Waldweg 3, 12345 TEST-Dorf  [Route]│
│    [Erledigt]  [Zeit erfassen]        │
│ 2  10:30  TEST Bäckerei · Abholung    │
│ …                                     │
│ [Tagesplan teilen]  (PDF/Text)        │
└───────────────────────────────────────┘
```

**Termin anlegen/bearbeiten**: Art · Kunde (aus Kontor) · optional Auftrag/Angebot/Projekt (nur die des Kunden) ·
Datum, von–bis oder „ganztägig“, optional „bis Datum“ · Ort (Kundenadresse / Lieferadresse / andere) · Wer
(Namen aus Zeiten, mehrere) · Notiz. Conflict hint, calm: „Klaus hat zu dieser Zeit schon einen Termin.“ – saving
is still allowed (generosity over strictness).

**Einsatzplan** (optional view, Q4): rows = workers, columns = days, cells = appointments; tap an empty cell = new
appointment for that person and day.

**In Kontor** (read-only, links into the app): „Nächste Termine“ card on the start page (if the app is installed),
and „Termine“ on customer, order, offer and project pages.

## 5. Links to the other modules

- **Aufträge & Lieferungen:** „Termin planen“ on an order (prefills customer, delivery address, items as notes).
  Appointment „erledigt“ for a LIEFERUNG asks „Auftrag als geliefert markieren?“ (Kontor does it; same rule as
  marking delivered in Kontor).
- **Zeiten & Projekte:** „Zeit erfassen“ on an appointment opens the Zeiten app (or Kontor's Zeiten) with project,
  date, times and workers prefilled; a project shows its planned appointments next to the recorded hours.
- **Angebote:** „Besichtigung planen“ on an offer.
- **Kunden:** appointments in the customer history.
- **Einkauf & Lager** (later): an Einsatz could list the planned material – not in the MVP.

## 6. Without internet (hard rule: Kontor has no INTERNET permission)

- Navigation: „Route“ opens the phone's map app with the address (an intent, no network from us).
- Sharing the day plan: PDF/text through the phone's share sheet (WhatsApp, e-mail, print) – the user's apps send it.
- Device calendar (Q6): writing appointments into the phone's calendar uses Android's calendar provider on the
  device (permission WRITE_CALENDAR); if the user's calendar syncs to Google, *the phone* syncs it, not we. Flag:
  that is the one place data could leave the device indirectly, so it must be opt-in and explained.

## 7. Questions for Claas (each with a suggested default)

1. **Eigene App oder in Kontor?** Vorschlag: eigene Zusatz-App „Termine“ wie Einkauf & Lager, Daten in Kontor;
   Kontor zeigt die nächsten Termine nur an. *Alternative:* als Bereich direkt in Kontor (wie Zeiten früher).
2. **Termin ohne Kunde erlaubt?** (z. B. „Werkstatt aufräumen“, „Holz holen“) Vorschlag: ja, nur Titel und Zeit
   sind Pflicht.
3. **Mehrere Telefone (Mitarbeiter sehen ihren Plan auf dem eigenen Handy)?** Vorschlag: im ersten Schritt nein –
   ein Gerät plant, „Tagesplan teilen“ schickt den Plan als PDF/Text; echtes Abgleichen kommt mit
   Team & Abgleich. (Unter Marktstandard für größere Teams – bewusst.)
4. **Einsatzplan nach Mitarbeitern (Zeilen = Personen)?** Vorschlag: ja auf dem Tablet, auf dem Telefon nur der
   Filter „Alle Mitarbeiter ▾“. Geschmacksfrage → *dritte Option:* Einstellung „Ansicht: Woche / Mitarbeiter“.
5. **Wiederkehrende Termine (wöchentlich, 14-tägig, monatlich)?** Vorschlag: ja, einfache Regel ohne Ausnahmen;
   einzelne Termine der Serie lassen sich trotzdem absagen.
6. **In den Kalender des Telefons eintragen?** Vorschlag: ja, aber ausgeschaltet bis der Nutzer es einschaltet
   (mit Hinweis, dass ein mit Google verbundener Kalender die Termine dann über das Telefon abgleicht).
7. **Erinnerung vor dem Termin (Benachrichtigung auf dem Gerät)?** Vorschlag: ja, eine Einstellung „Erinnern: aus /
   15 Min / 1 Std / am Vorabend“, Standard „aus“.
8. **Lieferung erledigt = Auftrag geliefert?** Vorschlag: beim Erledigen fragen („Auftrag als geliefert
   markieren?“), nicht automatisch.
9. **Kunden erinnern (SMS/WhatsApp „Wir kommen morgen um 8“)?** Vorschlag: ein Knopf „Kunde benachrichtigen“ öffnet
   WhatsApp/SMS mit fertigem Text; wir senden nichts selbst.
10. **Reihenfolge der Lieferungen am Tag:** Vorschlag: von Hand sortieren (Ziehen), keine automatische
    Routenplanung (die bräuchte Internet oder große Kartendaten).

## 8. Test plan (when built)

Robolectric tests like Zeiten/Einkauf (FakeKontor with the shared DAO dispatch), a cross-app test in Kontor
(real provider, app missing / other signing key), screenshot shots for the test protocol (Woche, Heute, Editor,
ohne Kontor), new TFs from the next free number.
