# Brand system — Drive-In

Retro diner edition of the Coors · CHC brand system (CHC Solutions, Coors Software, Coors Advisory, Kontor).
Same structure as "Nordlicht II"; new look based on the Kontor style sample.

- `drive-in/index.html` — the guide (open in a browser; click colour values to copy)
- `drive-in/Coors-CHC-Brand-System-Drive-In.pdf` — the same guide as A4 landscape PDF
- `drive-in/logos/*.svg` — outlined artwork (no fonts needed); `logos/png/` — 1024 px PNGs
- `drive-in/fonts/` — Titan One, Yellowtail, Roboto Condensed, Roboto Mono (SIL OFL)
- `drive-in/img/` — style sample and mascot reference (not final artwork)

Rebuild after editing `tools/marks.py`, `tools/build_guide.py` or `tools/guide.css`:

```bash
pip install fonttools
python3 brand/tools/build_guide.py
node brand/tools/render.js
```
