#!/usr/bin/env python3
"""Builds the test-case page (D-W11) for the current build of one app into desktop/<app>/build/testseite/:
index.html (template), testfaelle.json (cases + version + date) and bilder/*.jpg (screenshots at 1366x768).
Run after `./gradlew -p desktop :<app>:test` (which renders the screenshots). Needs ImageMagick `convert`.
Usage: python3 desktop/tools/testseite/erzeugen.py [buero|verwaltung]   (default buero)"""
import json, re, shutil, subprocess, datetime, pathlib, sys

app = sys.argv[1] if len(sys.argv) > 1 else "buero"
root = pathlib.Path(__file__).resolve().parents[3]
here = pathlib.Path(__file__).resolve().parent
out = root / f"desktop/{app}/build/testseite"
shots = root / f"desktop/{app}/build/shots/1366x768"
cases = json.loads((root / f"docs/desktop/tests/testfaelle-{app}.json").read_text(encoding="utf-8"))
version = re.search(r'val (?:bueroVersion|appVersion) = "([^"]+)"', (root / f"desktop/{app}/build.gradle.kts").read_text()).group(1)

if out.exists():
    shutil.rmtree(out)
(out / "bilder").mkdir(parents=True)
(out / "index.html").write_text((here / "index.html").read_text(encoding="utf-8").replace("Kontor Büro", cases["app"]), encoding="utf-8")
cases["version"] = version
cases["erstellt"] = datetime.date.today().strftime("%d.%m.%Y")
(out / "testfaelle.json").write_text(json.dumps(cases, ensure_ascii=False, indent=1), encoding="utf-8")
used = sorted({f["bild"] for f in cases["faelle"] if f.get("bild")})
for name in used:
    src = shots / f"{name}.png"
    if not src.exists():
        raise SystemExit(f"Screenshot fehlt: {src} – erst ./gradlew -p desktop :{app}:test laufen lassen")
    subprocess.run(["convert", str(src), "-resize", "1366x", "-strip", "-quality", "82", str(out / "bilder" / f"{name}.jpg")], check=True)
print(f"{out}: {len(cases['faelle'])} Testfälle, {len(used)} Bilder, Version {version}")
