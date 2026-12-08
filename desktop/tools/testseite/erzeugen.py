#!/usr/bin/env python3
"""Builds the test-case page (D-W11) for the current Büro build into desktop/buero/build/testseite/:
index.html (template), testfaelle.json (cases + version + date) and bilder/*.jpg (screenshots at 1366x768).
Run after `./gradlew -p desktop :buero:test` (which renders the screenshots). Needs ImageMagick `convert`.
Usage: python3 desktop/tools/testseite/erzeugen.py"""
import json, re, shutil, subprocess, datetime, pathlib

root = pathlib.Path(__file__).resolve().parents[3]
here = pathlib.Path(__file__).resolve().parent
out = root / "desktop/buero/build/testseite"
shots = root / "desktop/buero/build/shots/1366x768"
cases = json.loads((root / "docs/desktop/tests/testfaelle-buero.json").read_text(encoding="utf-8"))
version = re.search(r'val bueroVersion = "([^"]+)"', (root / "desktop/buero/build.gradle.kts").read_text()).group(1)

if out.exists():
    shutil.rmtree(out)
(out / "bilder").mkdir(parents=True)
shutil.copy(here / "index.html", out / "index.html")
cases["version"] = version
cases["erstellt"] = datetime.date.today().strftime("%d.%m.%Y")
(out / "testfaelle.json").write_text(json.dumps(cases, ensure_ascii=False, indent=1), encoding="utf-8")
used = sorted({f["bild"] for f in cases["faelle"] if f.get("bild")})
for name in used:
    src = shots / f"{name}.png"
    if not src.exists():
        raise SystemExit(f"Screenshot fehlt: {src} – erst ./gradlew -p desktop :buero:test laufen lassen")
    subprocess.run(["convert", str(src), "-resize", "1366x", "-strip", "-quality", "82", str(out / "bilder" / f"{name}.jpg")], check=True)
print(f"{out}: {len(cases['faelle'])} Testfälle, {len(used)} Bilder, Version {version}")
