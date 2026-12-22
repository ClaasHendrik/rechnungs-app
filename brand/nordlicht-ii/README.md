# Nordlicht II – brand guide PDF (state 22.12.2026)

`CHC-KON-Nordlicht-II-Brand-System-261222-v1.pdf`: 12 pages, A4 landscape, DM Sans / DM Mono embedded.
Content: the Nordlicht II design system (claude.ai, version of 10.12.2026, package
`docs/investor/quellen/strat-pack-1/Branding/Nordlicht II_20261210.zip`) plus the app icon family
(`brand/icons/`, 17.–20.12.2026) and a status page with decisions and open points up to 22.12.2026.

Rebuild: unpack the package to `<scratch>/nl2/`, put `tools/` next to it as `<scratch>/nl2build/`, then
`python3 build.py && node render.js <abs>/guide.html <abs>/guide.pdf <abs>/prev` (Playwright/Chromium).
