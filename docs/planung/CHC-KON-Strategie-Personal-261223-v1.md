# Strategy for the HR app „Personal“

23.12.2026 · working title · draft for review

## In short

- **Idea:** the app collects what happened in the month: who worked when, who was away. At the end of the month, one button makes a tidy hand-over for the payroll office.
- **Clear line:** it records events, never the agreement. No wage, no benefits, no tax or social insurance data. The payroll office has those already.
- **Why it's attractive:** employers have to write these things down anyway. Today it's slips of paper, chat messages and typing it all up at the end of the month.
- **Approach:** lay the foundation in all apps now, ask payroll offices what they need, then build the app once the suite is workable.
- **From today:** every plan for an app, feature or module includes a short HR check.

## 1. What goes in and what stays out

| The app records (events) | The payroll office keeps (agreement) |
|---|---|
| Working time: start, end, break, day | Hourly wage, salary, benefits |
| Absence: holiday, sick, child sick, other | Contract hours, holiday entitlement |
| Work at night, on Sundays or holidays (follows from the times) | Surcharge rates and their calculation |
| Site or project, if wages are split by it | Tax class, health insurance, bank account |
| Later: travel days, bad-weather days | Calculation, payment, payslip, reports to authorities |

**About the person** we need only a name, optionally the staff number used by the payroll office, and whether start and end times are mandatory (mini-jobs and certain sectors).

**Price of this line:** the app can't show remaining holiday, overtime balance or how close someone is to the mini-job limit, because these need the agreement. Many time-recording apps show them. In return the app holds far less sensitive data, never goes out of date when wages or limits change, and stays simple.

## 2. Why this fits Kontor

- **Same promise:** the data stays on the device. That counts even more for staff data than for invoices.
- **No typing twice:** hours recorded in Zeiten for a customer become the suggestion for the working day.
- **A reason for the tax advisor to recommend it:** complete, readable monthly data instead of questions by phone.
- **What we don't claim:** no „gesetzeskonform“, no fear marketing. We sell a calm end of the month.

**Below market standard, on purpose at first:** other apps let every worker clock in on their own phone. We start with one person recording for everyone on one device. That fits teams of up to about ten people; phones for the workers come with Team & Abgleich.

## 3. HR in all other apps

| App | What it contributes | What to prepare now |
|---|---|---|
| Kontor | One staff list for all apps | Build the list; today names are free text |
| Zeiten | Hours per person and day | Pick the person from the staff list |
| Termine | Who is planned, who is away | Same list; show „Klaus ist abwesend“ when planning |
| Belege | Later: expenses paid by staff | Optional field „ausgelegt von“ |
| Scanner | Paper time sheets as a picture | Nothing; no sick notes, because they are health data |
| Einkauf & Lager | Nothing for payroll | Nothing |

**The HR check, five questions for every new plan:**

1. Does it record who did something? Then it uses the staff list.
2. Does it create something payroll needs: time, absence, travel, expense?
3. Can that be handed over without typing it twice?
4. Does it show something about a person that not everyone should see?
5. Does it touch the agreement? Then it stays out.

„Nothing for HR“ is a valid result; it's written down in one line.

## 4. The steps

| Step | Content | Done when |
|---|---|---|
| **A – Foundation** | One staff list in Kontor, used by Zeiten and Termine. HR check in every plan. | A person is spelled the same everywhere; old entries stay as they are |
| **B – Ask first** | Sample hand-over with invented data for Jens and, if possible, two more payroll offices. Short talk with three businesses that have staff. | We know which details they need and in which form, and at least two of the three businesses would use it |
| **C – First version** | Times, absences, monthly hand-over as PDF and table | A business records one full month and the payroll office has no questions |
| **D – Extras** | Only what step B or real users ask for: travel days, bad weather, file format for payroll software | Decided one by one |
| **E – Workers' phones** | Everyone records for themselves | Together with Team & Abgleich |

Step B is a real gate. If payroll offices say a plain list is enough for them, the app gets smaller. If the businesses don't want it, we stop after step A, and the staff list is still useful for Zeiten and Termine.

**An app of its own** (as you call it), with its data in Kontor like the other apps. This replaces the proposal of 20.12. to build it into Kontor. Staff data then sits behind its own icon and can get its own lock.

## 5. Risks

| Risk | How we deal with it |
|---|---|
| Sick days are health data | Only „krank“ and the dates, never a reason; own lock; not visible in other apps, which only show „abwesend“ |
| Legal duties change or are misunderstood | Neutral wording; lawyer checks data protection and retention before release; planned reform is watched |
| Users expect full payroll | Say it in the first sentence: „Kontor sammelt, Ihr Lohnbüro rechnet.“ |
| It delays the suite | Only step A runs alongside; the rest waits for state 5 |
| Every payroll office wants something else | One clear PDF and one simple table for all; special formats only on request |

## 6. For your review

Without an answer the default applies.

| No. | Question | Default |
|---|---|---|
| 8 | Only name, staff number and „start and end mandatory“ per person, nothing else? | Yes, even though remaining holiday can't be shown then |
| 9 | Single amounts such as an advance, a bonus or an expense? | Not in the first version; Jens is asked first |
| 10 | When to build it? | Step A with state 3 of the suite, the app itself after state 5 |
| 11 | Who asks Jens and the payroll offices? | You; I prepare the questions and the sample hand-over |

**Sources:** scoping „Personal“ and legal memo, both 20.12.2026. Legal points there marked „verify“ are still open. The market comparison is general knowledge, not a new study.
