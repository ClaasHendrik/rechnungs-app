#!/usr/bin/env python3
"""Lean source packages for an external review (legal, safety, robustness, future, reuse, licences).

Usage: python3 tools/review/make_review_package.py --name 261225-v1 [--rev HEAD] [--notes notes.md] [--prompts prompts.md] [--roles roles.txt]
Writes to out/review/: CHC-KON-Review-Quellcode-<name>.zip   original folder structure, for people and as "code folder"
                       CHC-KON-Review-Gemini-<name>.zip      the same main code as at most ten text files
Only files git knows at --rev are read, so keys, local.properties and customer data can never get in.
roles.txt (kept outside the repository) holds lines "Name=Role": names in comments are replaced in the review copy.
Libraries are resolved with Gradle (offline); licences come from their POM files.
"""
import argparse, hashlib, io, os, re, subprocess, sys, zipfile
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
APPS = ["app", "belege", "scanner", "zeiten", "einkauf", "termine"]
MODULES = APPS + ["ui-kit", "verbund"]
KEEP = {".kt", ".kts", ".xml", ".pro", ".txt", ".properties", ".md", ".html", ".java"}
SECRET = re.compile(r"BEGIN [A-Z ]*PRIVATE KEY|storePassword=|keyPassword=[^…]|AKIA[0-9A-Z]{16}")
LEGAL = ["impressum", "datenschutz", "datenschutz-app"]


def git(*a, binary=False):
    r = subprocess.run(["git", *a], cwd=ROOT, check=True, capture_output=True).stdout
    return r if binary else r.decode()


def libraries():
    """{coordinate: set(apps)} of everything that ships in the release builds."""
    used = {}
    for m in APPS:
        conf = "generalReleaseRuntimeClasspath" if m == "app" else "releaseRuntimeClasspath"
        out = subprocess.run(["./gradlew", "--offline", "-q", f":{m}:dependencies", "--configuration", conf],
                             cwd=ROOT, capture_output=True, text=True)
        if out.returncode or "FAILED" in out.stdout:
            sys.exit(f"Gradle could not resolve {m}: {out.stderr[-400:]}")
        for g, a, v in re.findall(r"--- ([\w.\-]+):([\w.\-]+)(?::([^\s]+(?: -> [^\s]+)?))?", out.stdout):
            v = v.split("->")[-1].strip() if v else ""
            m2 = re.search(rf"{re.escape(g)}:{re.escape(a)}(?::\S+)? -> (\S+)", out.stdout)
            v = m2.group(1) if m2 else v
            if v:
                used.setdefault((g, a, v), set()).add(m)
    return used


def licence(g, a, v, depth=0):
    base = Path.home() / ".gradle/caches/modules-2/files-2.1" / g / a / v
    for pom in base.glob("*/*.pom"):
        x = re.sub(r"""xmlns(:\w+)?=("[^"]+"|'[^']+')""", "", pom.read_text(errors="replace"))
        x = re.sub(r"\bxsi:", "", x)
        try:
            r = ET.fromstring(x)
        except ET.ParseError:
            continue
        names = [n.text.strip() for n in r.findall("licenses/license/name") if n.text]
        if names:
            return " / ".join(names)
        p = r.find("parent")
        if p is not None and depth < 4:
            return licence(p.findtext("groupId"), p.findtext("artifactId"), p.findtext("version"), depth + 1)
    return "NICHT GEFUNDEN – bitte prüfen"


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--name", required=True); ap.add_argument("--rev", default="HEAD")
    ap.add_argument("--notes"); ap.add_argument("--prompts"); ap.add_argument("--roles")
    o = ap.parse_args()
    rev = git("rev-parse", o.rev).strip()
    roles = dict(l.split("=", 1) for l in Path(o.roles).read_text().split()) if o.roles else {}
    tree = {}
    for line in git("ls-tree", "-r", "-l", rev).splitlines():
        meta, path = line.split("\t", 1)
        tree[path] = int(meta.split()[3])
    schemas = sorted((p for p in tree if p.startswith("app/schemas/")), key=lambda p: int(Path(p).stem))

    def wanted(p):
        top = p.split("/")[0]
        if p in ("settings.gradle.kts", "build.gradle.kts", "gradle.properties", "gradle/wrapper/gradle-wrapper.properties"):
            return True
        if p == schemas[-1]:
            return True
        return top in MODULES and "/schemas/" not in p and "pc-fixture" not in p and Path(p).suffix in KEEP

    files, left = {}, []
    for p, size in tree.items():
        if wanted(p):
            t = git("show", f"{rev}:{p}", binary=True).decode("utf-8", errors="replace")
            if SECRET.search(t):
                if not p.endswith("app/build.gradle.kts") and not re.fullmatch(r"[\w-]+/build\.gradle\.kts", p):
                    sys.exit(f"Looks like a secret, stopped: {p}")
            if Path(p).suffix in (".kt", ".kts", ".xml", ".pro", ".md"):
                for n, role in roles.items():
                    t = re.sub(rf"\b{re.escape(n)}\b(?!@)", role, t)
            files[p] = t
        elif p.split("/")[0] in MODULES and "/src/test/" not in p and "/schemas/" not in p:
            left.append((p, size))
    site = sorted(p for p in tree if re.match(r"website/coors-software-v\d+/impressum\.html", p))
    vdir = max(site, key=lambda p: int(re.search(r"-v(\d+)/", p).group(1))).rsplit("/", 1)[0]
    for n in LEGAL:
        files[f"rechtstexte-website/{n}.html"] = git("show", f"{rev}:{vdir}/{n}.html")

    libs = libraries()
    rows = ["| Bibliothek | Version | Lizenz (aus der POM-Datei) | Enthalten in |", "|---|---|---|---|"]
    kinds = {}
    for (g, a, v), apps in sorted(libs.items()):
        l = licence(g, a, v); kinds[l] = kinds.get(l, 0) + 1
        rows.append(f"| {g}:{a} | {v} | {l} | {', '.join(sorted(apps, key=APPS.index))} |")
    bundled = ["| Datei | Größe | SHA-256 |", "|---|---|---|"]
    for p, size in sorted(left):
        s = Path(p).suffix
        if s in (".aar", ".jar", ".traineddata", ".tsv", ".icc", ".ttf", ".otf"):
            h = hashlib.sha256(git("show", f"{rev}:{p}", binary=True)).hexdigest()
            bundled.append(f"| {p} | {size:,} Byte |".replace(",", ".") + f" {h} |")
    lic = "# Fremde Bestandteile\n\nAutomatisch erstellt aus den Release-Konfigurationen und den POM-Dateien.\n\n"
    lic += "**Lizenzen im Überblick:** " + "; ".join(f"{k}: {n}" for k, n in sorted(kinds.items(), key=lambda x: -x[1])) + "\n\n"
    lic += f"## Mitgelieferte Bibliotheken ({len(libs)})\n\n" + "\n".join(rows)
    lic += "\n\n## Weitere mitgelieferte Dateien (hier nicht enthalten, nur aufgeführt)\n\nNachweise und Lizenzen dazu: `LegalScreens.kt` (Abschnitt „Open-Source-Lizenzen“) und `*/src/main/assets/licenses/`.\n\n" + "\n".join(bundled) + "\n"
    files["FREMDE-BESTANDTEILE.md"] = lic

    main_kt = [p for p in files if p.endswith(".kt") and "/src/main/" in p]
    test_kt = [p for p in files if p.endswith(".kt") and "/src/test/" in p]
    lines = lambda ps: sum(files[p].count("\n") for p in ps)
    vn = re.search(r'versionName = "([^"]+)"', files["app/build.gradle.kts"]).group(1)
    vc = re.search(r"versionCode = (\d+)", files["app/build.gradle.kts"]).group(1)
    head = (Path(o.notes).read_text() if o.notes else "# Quellcode zur Prüfung\n")
    head = head.format(rev=rev[:8], vn=vn, vc=vc, nmain=len(main_kt), lmain=f"{lines(main_kt):,}".replace(",", "."),
                       ntest=len(test_kt), ltest=f"{lines(test_kt):,}".replace(",", "."), libs=len(libs), schema=Path(schemas[-1]).stem)
    files["LIESMICH.md"] = head

    if "NICHT GEFUNDEN" in lic: print("!! licence missing for at least one library, see FREMDE-BESTANDTEILE.md")
    out = ROOT / "out/review"; out.mkdir(parents=True, exist_ok=True)
    def write(name, items):
        with zipfile.ZipFile(out / name, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as z:
            for p in sorted(items):
                i = zipfile.ZipInfo(p, (2026, 1, 1, 0, 0, 0)); i.compress_type = zipfile.ZIP_DEFLATED
                z.writestr(i, items[p])
        print(name, len(items), "files", (out / name).stat().st_size // 1024, "KB")
    top = f"CHC-KON-Review-Quellcode-{o.name}/"
    write(top[:-1] + ".zip", {top + p: t for p, t in files.items()})

    K = "app/src/main/java/de/chc/rechnung/"
    def pick(*pre, ext=(".kt",)):
        return [p for p in sorted(files) if p.startswith(pre) and "/src/test/" not in p and p.endswith(ext)]
    b = {
        "1-Grundlagen-Recht-Lizenzen.txt": ["LIESMICH.md", "FREMDE-BESTANDTEILE.md"] + pick(K + "ui/legal/") + [p for p in files if p.endswith("/LegalScreens.kt")]
            + sorted(p for p in files if p.startswith("rechtstexte-website/") or p.endswith((".kts", "gradle.properties", ".pro")) or p.endswith("AndroidManifest.xml") or "/res/xml/" in p or ("/assets/licenses/" in p and "OFL-" not in p)),
        "2-Daten-Sicherung-Umstieg.txt": pick(K + "data/", K + "umstieg/", K + "onboarding/") + [schemas[-1]],
        "3-Rechnungen-Regeln-ERechnung.txt": pick(K + "domain/", K + "einvoice/", K + "eingang/", K + "ausgang/"),
        "4-Druck-Pakete.txt": pick(K + "print/", K + "pakete/"),
        "5-Kontor-Zusatzbereiche.txt": pick(K + "belege/", K + "einkauf/", K + "termine/", K + "zeiten/"),
        "6-Verbindung-der-Apps.txt": pick(K + "verbund/", "verbund/"),
        "7-Kontor-Oberflaeche.txt": [],
        "8-Zusatz-Apps.txt": pick("belege/", "zeiten/", "einkauf/", "termine/"),
        "9-Scanner-Oberflaechen-Baukasten.txt": pick("scanner/", "ui-kit/"),
    }
    seen = {p for ps in b.values() for p in ps}
    b["7-Kontor-Oberflaeche.txt"] = [p for p in pick("app/") if p not in seen]
    missing = set(main_kt) - {p for ps in b.values() for p in ps}
    if missing: sys.exit(f"not in any bundle: {sorted(missing)[:5]}")
    texts = {n: "\n".join(f"\n===== DATEI: {p} =====\n{files[p]}" for p in dict.fromkeys(ps)) for n, ps in b.items()}
    for n, t in texts.items(): print(f"  {n}: {len(t) // 1024} KB, about {len(t) // 3500}k tokens")
    if o.prompts: texts["0-Prompts.md"] = Path(o.prompts).read_text()
    write(f"CHC-KON-Review-Gemini-{o.name}.zip", texts)


main()
