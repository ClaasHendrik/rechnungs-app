#!/usr/bin/env python3
"""
Scanner spike: runs Tesseract (the same 5.x engine Tesseract4Android wraps) with the tessdata_fast models deu+eng on
every image from make_docs.py, writes <name>.txt next to it and timings.json. Test-only tool, never shipped.
Usage: python3 tools/scanner-spike/run_ocr.py <docs-dir> <tessdata-dir> [raw|flat]
"""
import json
import subprocess
import sys
import time
from pathlib import Path

import numpy as np
from PIL import Image, ImageFilter, ImageOps


def flatten(src, dst):
    """Even out uneven lighting (divide by a blurred background), then stretch contrast. Cheap on a phone as well."""
    im = Image.open(src).convert("L").filter(ImageFilter.MedianFilter(3))
    bg = im.filter(ImageFilter.GaussianBlur(25))
    a = np.asarray(im, dtype=np.float32); b = np.asarray(bg, dtype=np.float32) + 1
    out = np.clip(a / b * 235, 0, 255).astype("uint8")
    ImageOps.autocontrast(Image.fromarray(out), cutoff=1).save(dst)


def main(docs, tessdata, mode="raw"):
    """mode raw: image as captured; mode flat: after flatten(). Lists (L*) use page mode 6 (one text block: rows stay
    rows), everything else mode 3 (automatic layout)."""
    docs = Path(docs); timings = {}
    for img in sorted(docs.glob("*.png")):
        if "__flat" in img.stem: continue
        src = img
        if mode == "flat":
            src = docs / f"{img.stem}__flat.tmp.png"; flatten(img, src)
        psm = "6" if img.stem.startswith("L") else "3"
        t0 = time.perf_counter()
        txt = subprocess.run(["tesseract", str(src), "stdout", "-l", "deu+eng", "--tessdata-dir", tessdata, "--psm", psm],
                             capture_output=True, text=True, env={"OMP_THREAD_LIMIT": "1"}).stdout
        timings[img.stem] = round(time.perf_counter() - t0, 2)
        (docs / f"{img.stem}.txt").write_text(txt)
        if src != img: src.unlink()
    (docs / "timings.json").write_text(json.dumps(timings, indent=1))
    for k, v in timings.items():
        print(f"{k:34} {v:5.2f} s")


if __name__ == "__main__":
    main(*sys.argv[1:4])
