#!/usr/bin/env python3
"""
Scanner spike: scores OCR text of list pages (row = all fields on one OCR line) and handwriting samples (exact lines,
character similarity), and measures a text-layer PDF per page (Tesseract's PDF renderer on a JPEG of the scan –
Tesseract4Android exposes the same renderer). Writes build/scanner-spike/lists-<dir>.md, hand-<dir>.md, pdf-<dir>.md.
Usage: python3 tools/scanner-spike/score.py <docs-dir> <tessdata-dir>
"""
import difflib
import json
import re
import subprocess
import sys
from pathlib import Path

from PIL import Image


def norm(s):
    return re.sub(r"\s+", " ", s).strip().lower()


def main(docs, tessdata):
    docs = Path(docs); out = docs.parent
    truth = json.loads((docs / "truth.json").read_text())
    lists, hand = ["| Seite | Zeilen ganz richtig | Felder richtig |", "|---|---|---|"], ["| Notiz | Zeilen exakt | Zeichen-Ähnlichkeit |", "|---|---|---|"]
    tot = {"rows": [0, 0], "fields": [0, 0], "hand_lines": [0, 0]}
    for txt in sorted(docs.glob("*.txt")):
        key = txt.stem.split("__")[0]; t = truth.get(key)
        if not t: continue
        ocr_lines = [norm(l) for l in txt.read_text().splitlines() if l.strip()]
        whole = " ".join(ocr_lines)
        if t["kind"] == "list":
            rows = t["rows"]
            row_ok = sum(any(all(norm(f) in l for f in r) for l in ocr_lines) for r in rows)
            fields = [f for r in rows for f in r]; f_ok = sum(norm(f) in whole for f in fields)
            lists.append(f"| {txt.stem} | {row_ok}/{len(rows)} | {f_ok}/{len(fields)} |")
            tot["rows"][0] += row_ok; tot["rows"][1] += len(rows); tot["fields"][0] += f_ok; tot["fields"][1] += len(fields)
        elif t["kind"] == "hand":
            exp = [norm(l) for l in t["lines"]]
            ok = sum(e in ocr_lines for e in exp)
            sim = difflib.SequenceMatcher(None, " ".join(exp), whole).ratio()
            hand.append(f"| {txt.stem} | {ok}/{len(exp)} | {sim:.0%} |")
            tot["hand_lines"][0] += ok; tot["hand_lines"][1] += len(exp)
    lists.append(f"| **Summe** | {tot['rows'][0]}/{tot['rows'][1]} | {tot['fields'][0]}/{tot['fields'][1]} |")
    hand.append(f"| **Summe** | {tot['hand_lines'][0]}/{tot['hand_lines'][1]} | |")
    tag = docs.name
    (out / f"lists-{tag}.md").write_text("\n".join(lists) + "\n"); (out / f"hand-{tag}.md").write_text("\n".join(hand) + "\n")

    # Text-layer PDF per page: JPEG (grey, quality 60, ~150 dpi for A4) + invisible OCR text.
    pdf = ["| Seite | JPEG | PDF mit Textebene |", "|---|---|---|"]
    tmp = out / "pdf"; tmp.mkdir(exist_ok=True)
    for key in ("I1_holzhandel__photo", "R1_baumarkt__photo", "L1_kundenliste__clean", "I2_gartenmarkt__clean"):
        if not (docs / f"{key}.png").exists(): continue
        im = Image.open(docs / f"{key}.png").convert("L")
        scale = 1240 / max(im.size) if max(im.size) > 1754 else 1.0  # ≈150 dpi on A4
        if scale < 1: im = im.resize((int(im.width * scale), int(im.height * scale)), Image.LANCZOS)
        jpg = tmp / f"{key}.jpg"; im.save(jpg, quality=60, optimize=True)
        subprocess.run(["tesseract", str(jpg), str(tmp / key), "-l", "deu+eng", "--tessdata-dir", tessdata, "pdf"],
                       capture_output=True, env={"OMP_THREAD_LIMIT": "1"})
        pdf.append(f"| {key} | {jpg.stat().st_size // 1024} KB | {(tmp / (key + '.pdf')).stat().st_size // 1024} KB |")
    (out / f"pdf-{tag}.md").write_text("\n".join(pdf) + "\n")
    for f in (f"lists-{tag}.md", f"hand-{tag}.md", f"pdf-{tag}.md"):
        print((out / f).read_text())


if __name__ == "__main__":
    main(*sys.argv[1:3])
