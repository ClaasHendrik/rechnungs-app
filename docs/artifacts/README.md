# Artifacts in Claas's claude.ai library: what they are, and where their sources live

The artifacts belong to Claas's account, so any session of his can open them with the claude-artifacts tools
(read_artifact / get_artifact by slug). Every source is in this repository, so a page can be rebuilt and republished
without the session that made it. List as of 20.12.2026 (S).

| Artifact | Slug | Source in the repo | Rebuild |
|---|---|---|---|
| Kontor: S deliverables (icons, storyboard, Termine mock-up, start screens, Termine guide, test screenshots, app styles) | f9752d3c-d516-4ded-8cbc-9eff07890f1f | `tools/artifact-hub/` (`gen.py`, `build.sh`, last built `index.html`); images from `brand/`, `docs/sprint/shots/`, `tools/testprotokoll/img/phone/` | `tools/artifact-hub/build.sh <folder>`, then publish_files index.html + img/* (same slug) |
| Coors · CHC Brand System — Drive-In | a517d4a2-5193-4b63-b9f8-63da5259201a | `brand/drive-in/` (index.html, fonts/, img/, logos/) | publish_files of the folder (without the PDF) |
| Kontor app screens — Drive-In style test (Design type) | e788ab5e-1e83-47c3-82a6-61a0f92d8567 | `brand/drive-in/mockups/` (screens.html, png/) | content files of the Design artifact |
| Kontor Testprotokoll (P) | ada6066b-87a9-403a-866c-1f772ee3a8e1 | `tools/testprotokoll/` (`build.py`, `faelle-quelle.json`, img/) | P's process |
| Kontor documents library (P) | 89cad2b1-9594-46ad-b29c-764b447eab73 | P's branch | P's process |
| Kontor hand-over: merge note | 0d75a32c-f27e-481e-82fb-4b4b2d4121b5 | merge notes in `docs/sprint/` | the session that made it |

Other artifacts in the library (roll-out timeline, craft trades in figures, competitor price models, USP texts,
website) come from `docs/planung/*.html` and the website sessions. Their sources are named in those sessions' notes.
PDFs and APKs aren't artifacts. PDFs live in the repo, and APKs go to Claas directly.
