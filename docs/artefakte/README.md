# Z's artifacts in Claas's claude.ai library – copies for M

Claas asked (20.12.) that every artifact is also in the repository, so M can use it without Z.

| Artifact | Link (Claas only) | Slug | Copy here | Rebuild with |
|---|---|---|---|---|
| Kontor Testprotokoll (read-only preview) | https://claude.ai/artifact/NSgnay4h4u14ftQzejM8wA | ada6066b-87a9-403a-866c-1f772ee3a8e1 | `testprotokoll-vorschau/` (index.html, faelle.json) | `tools/artefakte/testprotokoll-vorschau.py` |
| Kontor hand-over: merge note | https://claude.ai/artifact/2fQ6mEmDD5xfGxuxcdpm2L | 0d75a32c-f27e-481e-82fb-4b4b2d4121b5 | `uebergabe/index.html` | `tools/artefakte/uebergabe-seite.py` |

The test-protocol preview loads its screenshots from `img/` and `img/phone/`. They are not copied here (about 32 MB):
they are the same files as `tools/testprotokoll/img/`. To view the copy locally, run
`cp -r tools/testprotokoll/img docs/artefakte/testprotokoll-vorschau/` (don't commit that) and open index.html through a
small web server (`python3 -m http.server`), because the page fetches faelle.json.
Both copies are the state Z last put into the artifacts (20.12.2026, after the 20:00 pre-merge and test site v33).
