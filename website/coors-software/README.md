# coors-software.com — Kontor product website

> **22.12.2026 (M): this `src/` is outdated (last change 17.12.) – do not build from it.** Since v23 the source is the
> newest built folder, now `website/coors-software-v28/`: copy it to the next version number and edit the pages there.

Static site, no server code, no cookies, no tracking, no external requests (fonts and images
are served from the site itself). Brand: Coors · CHC Brand System Nordlicht II (v3.0).

- `src/pages/*.html` — page content only. The first line is a `<!-- meta {...} -->` comment
  with the page title and description.
- `src/assets/` — stylesheet, fonts (DM Sans / DM Mono, SIL OFL), logos from the official
  Nordlicht II logo package, screenshots (WebP, invented sample data from the app's
  `MarketingShotsTest` / `MarketingShotsPhoneTest`).
- `build.py` — wraps every page in the shared header and footer.
  `python3 build.py` writes `dist/` (upload this) and `preview/` (claude.ai preview).
  `DRAFT = True` adds "INTERN · ENTWURF · NICHT ZUR WEITERGABE" and `noindex` to every page.

Texts are maintained in the Word document `CHC-KON-Website-Texte-<date>-v<n>.docx`; the
pages follow it. Source markers there: Deck / Angepasst / Neu / Rechtstext.

Upload: copy the contents of `dist/` to the web root at STRATO via SFTP (FileZilla,
protocol "SFTP – SSH File Transfer Protocol", port 22).
