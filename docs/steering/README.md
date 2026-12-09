# Steering committee material (programme status)

Status reporting for the Bruce programme, as of 09.12.2026. Branch: `claude/sharp-ride-u4hvcl`.

| File | What it is |
|---|---|
| `CHC-KON-ProgrammeStatus-261209-v1.pdf` (+ `.html` source) | One-page status overview of all components (% complete, RAG, flagged reviews, USPs) + raw-data appendix. Source: Claas's handwritten status notes, 09.12.2026 |
| `CHC-KON-ComponentStatusPage-Wireframe-261209-v1.pdf` (+ `.html`) | Wireframe of the per-component detail page + field list (what each block shows, what input is needed) |
| `CHC-KON-ComponentStatusInput-261209-v1.html` | **Input form** for the per-component information. Same page is published privately on claude.ai (with storage Claude can read). Opened as a local file it saves in the browser; „Export file“ writes a JSON |
| `data/` | Exported component status data (`CHC-KON-ComponentStatus-<yymmdd>.json`, schema `bruce-component-status/1`). The detail pages are built from the latest file here |

Workflow: Claas fills in the form (claude.ai or local file) → Claude reads the stored entries (or the exported JSON), commits them to `data/` → builds the extended status deck (overview + one page per component).

The % and RAG values are self-assessments, not effort-weighted; components differ in size, so no overall % is computed.
