# Branchenpakete (M11) – industry packages

Working folder of the industry-package session. Branch: `claude/sharp-ride-u4hvcl` (merges `claude/eager-ride-0wcwep` regularly, like the desktop branch; never pushes to it).

| File | What it is |
|---|---|
| `CHC-KON-M11-P1-Brennholz-<date>-v<n>.md` | **Master spec** of package P1 (all 17 parts, findings, decisions, expert sheet) |
| `CHC-KON-M11-P2-Handwerk-…md`, `CHC-KON-M11-P6-IT-Beratung-…md` | Master specs of P2 and P6 (wave 1) |
| `CHC-KON-M11-P5-Fotografie-Design-…md`, `CHC-KON-M11-P8-Reinigung-…md`, `CHC-KON-M11-P3-Garten-Hausmeister-…md` | Master specs of P5, P8 (wave 2) and P3 (moved ahead of P4, 10.12.) – checked against 0.9.13 |
| `CHC-KON-M11-P4-Massage-Kosmetik-…md`, `CHC-KON-M11-P7-Unterricht-…md` | Master specs of P4 (checked against 0.9.13) and P7 (v2, re-checked against 0.9.15 / build 730); P4 raises the cash-register question (K1) for the whole app |
| `CHC-KON-M11-UseCases-261208-v1.md` | First use-case overview for P1/P2/P6 – **superseded** by the package specs; checked against app 0.6.2 |
| `review/…-Review-….html`, `…-Review-DE-….html` | Review page per package, English and German (English one also published privately on claude.ai) |
| `review/…-Pruefliste-….pdf` | Checklist for the experts (German), printed from the review page |
| `review/…-UseCases-….html/.pdf`, `…-UseCases-DE-…` | Use cases with process-flow diagrams, one page each, English and German |
| `build/` | **Generator** for everything in `review/`: `p1.js` … `p8.js` = package data (English review texts), `p1.de.js` … = German texts, `i18n.de.js` = German template texts, two templates. `node build/build.js` rebuilds all; `build/pack.sh <folder>` writes one zip per package (spec + all outputs, latest versions) |

**Editing rule:** the `.md` spec is the source of truth for content; change the matching `build/pN.js` (and `pN.de.js`) in the same commit, then run the build. Never edit files in `review/` by hand – they are overwritten.

Requests for the main app go into `docs/handover-branchenpakete.md` (in this branch; the dev session reads it after merging or fetching this branch).

Rules for all packages (Claas, 06.–08.12.2026): packages are free; no prices in packages; VAT defaults and legal texts are suggestions the user confirms (setup questions); every legal/tax point is checked by the experts before publication and recorded (verification record, Rechtsstand); all UI and package texts German.
