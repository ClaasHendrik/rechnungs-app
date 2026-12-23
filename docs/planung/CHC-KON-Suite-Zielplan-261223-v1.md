# Bruce – target plan: the complete, workable suite (M, 23.12.2026)

**Goal (Claas, 23.12.2026):** „the workable full Bruce suite“. M, C, W and B work towards it independently.
„Workable“ is M's reading below (S-1 in the decision list); Claas can change it at any time.

**Time frame (Claas, 23.12.2026):** ready in about a month, maybe later. An orientation, not a deadline: sound comes before
early, and no state is declared reached to hit a date.

**Quality before date (Claas, 23.12.2026):** always quality driven, even if that pushes the release date back. If M sees that
coming, M says so early and names the reason; nobody cuts checks to save the date.

## Finish line
All six apps (Kontor, Belege, Scanner, Zeiten, Einkauf & Lager, Termine) are workable when:
1. **Every daily job works from start to end** on a phone and a tablet, without a dead end, including the jobs that
   cross two apps (e.g. scan → receipt → bank payment; hours → invoice; order → appointment → delivered → invoice).
2. **Nothing gets lost between apps:** Kontor missing, not answering, older or newer, an app uninstalled, an action
   sent twice, backup restored. Each case has a test and a calm German message.
3. **One look and one language:** `docs/ui-rules.md` holds in all six apps, light and dark, large font.
4. **Everything is explained:** first start, help, test cases with pictures for every app.
5. **Checked:** all suites green (known-flaky list not growing), then a pass on Claas's real device. We cannot do the
   last part; until then the status is „ready for the device test“, not „done“.

**Not part of the goal:** HR/working time, Bank module (FinTS), Archiv, DATEV formats that wait for Jens. The launch
assumption (Kontor alone, 31.03.2027) does not change: a workable suite is not a promise to launch all six apps.

## In-between states (Claas, 23.12.2026: „define that and then some ‚inbetween‘ status definitions“)
A state is reached only when every point under „Reached when“ is true. Each one is useful by itself, so we can stop after
any of them and still have something sound. States 2 to 4 each end with a build Claas can test.

| State | What it means | Reached when | Lead |
|---|---|---|---|
| **0 – Today** | Six apps exist and can be installed; Kontor is tested most, the others less. | Builds 769/768 handed over (22.12.). | – |
| **1 – Known** | We know what is missing instead of assuming it. | List of the daily jobs (at most 25) and of every connection between the apps, each marked works / gap / untested; gaps ranked; causes of the unstable tests known; Claas's 769 findings sorted in. | C, M |
| **2 – Safe** | Nothing gets lost or doubled between the apps. | Each case in finish line 2 has a passing test and a calm message; backup and restore checked across all apps; no known way to lose data. | M, C |
| **3 – Complete** | Every daily job works from start to end. | Every job from state 1 is „works“ on phone and tablet, or deliberately left out and on the decision list; no dead ends; not-installable apps can be hidden. | M, C |
| **4 – Rounded off** | It feels like one product, and a newcomer finds their way. | UI rules checked in all six apps (light, dark, large font); first start, help and a short guide per app; test cases with pictures. | C, W |
| **5 – Workable suite (goal)** | Claas can run a full working day with it. | All suites green; set of six apps built; Claas (later a tester) gets through the daily jobs on a real device without help and without data loss; his findings fixed or accepted. | B, M, Claas |

A later state may start before the earlier one is finished, but it isn't declared reached before it. Claas's test findings
always go first. Status per state is kept here; M reports only when a state is reached or a decision is needed.

**Current state: 0.** Claas's go for state 1: 23.12.2026.

## HR check (Claas, 23.12.2026)
HR is considered in every plan for an app, feature or module: the five questions in
`docs/planung/CHC-KON-Strategie-Personal-261223-v1.md` §3. „Nothing for HR“ is a valid result, in one line.

## Who decides
- **We decide and write it down:** everything that can be changed back with little effort (wording, layout, order,
  defaults, internal structure). List: `docs/planung/CHC-KON-Entscheidungsliste-Suite-261223-v1.md`.
- **Ask Claas first:** price, subscription, legal and tax statements, INTERNET permission, publishing anything or
  writing to anyone outside, deleting data, keys, new running costs, scope beyond this plan.
- **Schema changes:** only M, additive only, with a migration test; an old backup must still restore.
- C, W and B send open questions to M, not to Claas.

## Waits for others (we prepare, we don't guess)
Play Billing/INTERNET device test (Claas), rule after a subscription ends (lawyer, Jens), final legal texts (lawyer),
account plan and final-invoice check (Jens), firewood check point P1-9 (Steven), closed test with 12 testers (Claas).
