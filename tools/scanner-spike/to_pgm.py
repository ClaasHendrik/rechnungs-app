#!/usr/bin/env python3
"""Scanner spike: writes the phone-photo TEST pages as PGM (plain grey bytes) for the JVM corner test, and turns the
straightened PGMs (build/scanner-spike/warped) back into PNG for OCR. Usage: to_pgm.py <spike-dir> [back]"""
import sys
from pathlib import Path
from PIL import Image

d = Path(sys.argv[1])
if len(sys.argv) > 2 and sys.argv[2] == "back":
    for f in sorted((d / "warped").glob("*.pgm")):
        Image.open(f).save(f.with_suffix(".png"))
else:
    (d / "pgm").mkdir(exist_ok=True)
    for f in sorted((d / "docs").glob("*__photo.png")):
        Image.open(f).convert("L").save(d / "pgm" / (f.stem + ".pgm"))
