# Kontor v1.0 – launch checklist (working assumption: 31.03.2027, Kontor alone)

Z, 20.12.2026 (M #64). Lists only what we know today (underpromise). Effort is a rough guess for one session; „?“ means
we can't estimate it yet. Owner = who acts; „waits for“ = what must happen first.

## Must be done before release

| # | Item | Owner | Effort | Waits for | Where |
|---|---|---|---|---|---|
| 1 | **Subscription: Play Billing + decision D-8 (no INTERNET).** The billing library's dependency adds INTERNET; removing it again (`tools:node="remove"`) is untested. Test it on a real device with a test subscription, then decide. | Claas (device test, decision), M (code) | 2–3 days code once decided; device test ? | Play Console with a test subscription | decisions log 17.12. item 4; `domain/Entitlement.kt` (`source`) |
| 2 | **After a subscription ends:** issued invoices stay readable and exportable (GoBD, 8 years). Today: free tier with 3 customers × 3 invoices, no read-only mode. Confirm the rule. | Claas with lawyer and Jens | small once decided | lawyer, Jens | `domain/Entitlement.kt`, `ui/screens/AboScreens.kt` |
| 3 | **Privacy text and data-safety form.** Draft answers exist for all six apps („no data collected / shared“). Final wording depends on #1. | P (texts), lawyer | ? | #1, lawyer | `docs/investor/CHC-KON-PlayStore-Texte-261220-v1.md` §6a |
| 4 | **Store listing** (name, short and long text, screenshots). Draft by P; numbers rule applies to the store text. | P, Claas | 1 day | Claas's go on the texts | same file; screenshots from `build/guide-shots/` |
| 5 | **Signing and upload.** One key for all apps, kept only on Claas's computer; signing tool exists. Decide Play App Signing (Google-held key vs. own upload key). | Claas | ½ day | – | `tools/apk-signer/`; decisions log (PEPK note) |
| 6 | **Closed test:** new developer accounts need 12 testers for 14 days in a row before production. Unclear whether per app (only Kontor matters for 31.03.). | Claas | 14 days calendar time | testers | decisions log ~line 2500 |
| 7 | **Open test findings.** Everything from the test week (21.–24.12.) and later rounds fixed or listed as a known gap. | M | ? | Claas's results | test site; `docs/sprint/CHC-KON-Testwoche-261221-v1.md` |
| 8 | **Final-invoice e-invoice check** (partial payments in the final invoice). | Jens | – | Jens | `einvoice/ZugferdXml.kt`; legal memo B3 |

## To decide before release

| # | Question | Default if nobody decides | Owner |
|---|---|---|---|
| 9 | **Extra-app entry points in Kontor at launch.** Kontor shows the installed extra apps (Start buttons, „Mehr“ top) and lists the others under „Zusatzbereiche“. With Kontor alone in the store, the not-installed ones can't be installed. | Show only installed apps; hide the „Zusatzbereiche“ list of apps that aren't in the store yet. | Claas |
| 10 | **Branchenpakete in v1.0:** which packages ship (Brennholz has an open check point P1-9, Ster/Raummeter). | Ship them as suggestions; keep P1-9 text marked „bitte prüfen“. | Claas, Steven |
| 11 | **Website and store claims** match the app (website: apps outside Kontor are „In Entwicklung“). | As in the website rules (decisions log 20.12.). | P |

## Not needed for 31.03.2027 (from today's notes)

Zeiten v1.1 and the HR data logger (legal memo §A4), EUDR features for firewood, removing the old take-over code
(only after all test phones have handed back), Lager stocktake (F4).
