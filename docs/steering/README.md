# Steering committee material (programme status)

Status reporting for the Bruce programme, as of 09.12.2026. Branch: `claude/sharp-ride-u4hvcl`.

| File | What it is |
|---|---|
| `CHC-KON-ProgrammeStatus-261209-v1.pdf` (+ `.html` source) | One-page status overview of all components (% complete, RAG, flagged reviews, USPs) + raw-data appendix. Source: Claas's handwritten status notes, 09.12.2026 |
| `CHC-KON-ComponentStatusPage-Wireframe-261209-v1.pdf` (+ `.html`) | Wireframe of the per-component detail page + field list (what each block shows, what input is needed) |
| `CHC-KON-ComponentStatusInput-261209-v2.html` | **Input form** for the per-component information. Same page is published privately on claude.ai (with storage Claude can read). Opened as a local file it saves in the browser; „Export file“ writes a JSON |
| `data/` | Exported component status data (`CHC-KON-ComponentStatus-<yymmdd>.json`, schema `bruce-component-status/1`). The detail pages are built from the latest file here |

Workflow: Claas fills in the form (claude.ai or local file) → Claude reads the stored entries (or the exported JSON), commits them to `data/` → builds the extended status deck (overview + one page per component).

The % and RAG values are self-assessments, not effort-weighted; components differ in size, so no overall % is computed.

## For the dev session: reading and editing the entries

The entries Claas types into the claude.ai page are stored in that artifact's database, not in this repo. A Claude session on the same account can read and change them with the claude-artifacts tools (`db_list`, `db_get`, `db_write`), without opening the page:

- Artifact slug: `c8c2d671-0be6-4f4e-9024-d40165b9edb6` (private, owned by Claas; write access = Contributor level and up: Claas, sessions on his account, and people he shares it with as Contributor or Editor)
- Collection `components`, one document per component: `components/<id>`
- IDs: `main-android`, `modules`, `industry`, `desktop`, `ios`, `website`, `android-store`, `apple-store`, `support`, `collabs`, `legal-review`, `code-review`
- A component has no document until someone first edits it; the page then shows the base values from its code (% and RAG of 09.12.2026).
- Document fields (all optional; missing ones fall back to empty / base values):
  `name, area, pct (0–100|null), rag ('G'|'A'|'R'|''), ragTentative (bool), owner, phase ('Idea'|'Planning'|'Build'|'Test'|'Live'|'On hold'), version, status,`
  `dims {scope|schedule|effort|quality|resources: 'G'|'A'|'R'|'na'}, milestones [{name, plan 'YYYY-MM-DD', forecast, done bool}], done (one point per line), next (one point per line),`
  `decisions [{text, options, by}], risks [{text, impact 'H'|'M'|'L', likelihood, mitigation, owner}], noRisks bool, kpis [{name, value, target}],`
  `needs [ids], blocks [ids], updatedBy (opaque user id, set by the page), usps ['Data control'|'Ease of use'|'Mobile focus'|'Conforming'], note, updatedAt (ISO)`

Rules for editing: a write replaces the whole document, so **read it first (`db_get`), change only your fields, write the whole object back**, and set `updatedAt`. Don't edit a component Claas is working on at the same moment. Real customer data never goes in (TEST prefix only). Suggested use: fill in what the code knows best (version/build, milestones, risks and KPIs of the main app, modules and desktop app) and say in `note` what was added by the dev session.

Without the artifact tools: open `CHC-KON-ComponentStatusInput-261209-v2.html` from this branch in a browser, edit, „Export file“, and put the JSON into `data/`; Claude imports it into the claude.ai page.
