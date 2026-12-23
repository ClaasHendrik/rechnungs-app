# Bruce – target plan: the complete, workable suite (M, 23.12.2026)

**Goal (Claas, 23.12.2026):** „the workable full Bruce suite“. M, C, W and B work towards it independently.
„Workable“ is M's reading below (S-1 in the decision list); Claas can change it at any time.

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

## Stages (each one ends with a build Claas can test)
| Stage | Content | Lead |
|---|---|---|
| 1 – Map and gaps | Suite map: every daily job, which app, tested or not, what is missing (C). Unstable tests (B). Claas's findings from 769. | M |
| 2 – Safe connections | Close the gaps of finish line 2; cross-app tests. | M, C |
| 3 – Complete daily jobs | Close the gaps of finish line 1; start actions in one style; hide apps that can't be installed. | M, C |
| 4 – Same look, explained | Finish lines 3 and 4; short guides per app. | C, W |
| 5 – Suite build | Full checks, set of six apps, test cases, hand-over. | B, M |

Stage 1 stays small: the weekly limit resets on 24.12., 09:00. Claas's test findings always go first.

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
