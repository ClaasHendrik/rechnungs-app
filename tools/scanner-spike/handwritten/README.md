# Handwriting test photos (TEST data only)

Template: `CHC-KON-Handschrift-Vorlagen-261218-v2.pdf` (expected values under each page). Photos by Claas, phone,
A5 notebook (proportions differ from the A4 template), EXIF/metadata stripped before commit. **Written on purpose in everyday handwriting, not neatly** (Claas,
18.12.) – realistic for users; report results as „everyday handwriting“, not best case.

| File | Page | Style | Conditions | Differences from the template (score against what is written) |
|---|---|---|---|---|
| `A-block-tilted-roomlight.jpg` | A | block letters | room light, slightly tilted, lined paper, template visible on a screen at the top | no „Leistungsdatum“ line; St.-Nr. written „000/000“; „Usr“ for „USt“; „Datum: 02.12.2026“ above the line; 7 % / 19 % in the margin |
| `A-cursive-roomlight.jpg` | A | cursive | room light, finger at the left edge, template visible on a screen at the top | date „2.12.2026“ (no leading zero, wraps); „Hauptstr. 3“ abbreviated; St.-Nr. „000/0001“; line totals wrap under the line |

**Cropped copies** (`*-cropped.jpg`, Claas 18.12.): only the written notebook page, no screen – score the
handwriting on these; use the originals to test page-edge detection with background noise. In the cursive photo the
„19 %“ at the right edge is cut by the photo itself.

Real-world noise on purpose: printed template text on the screen behind the notebook (OCR must not mix it in),
notebook lines, tilt. Page B (lists) still to come.
