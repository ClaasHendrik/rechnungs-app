#!/usr/bin/env python3
"""
Builds the upload folder of the web test protocol ("running protocol", Claas 15.12.2026).

  python3 tools/testprotokoll/build.py <out-dir>              -> update package: ONLY files changed since the last
                                                                 package (hochgeladen.json); never daten/ or codes
  --dry  -> build without recording the result in hochgeladen.json (for a look before handing over)
  python3 tools/testprotokoll/build.py <out-dir> --codes 50   -> first install: also codes.php + Tester-Links.txt

Rules enforced here so an update can never break earlier results:
  * Case ids and numbers are permanent. `nummern.txt` (committed, append-only) records every id/number ever
    published; the build fails if one disappears or changes its number. New cases are appended to it.
  * A case that no longer applies gets "active": false and "retired": "<build>" in faelle-quelle.json;
    it stays in the file (shown under "Nicht mehr aktiv").
  * The package never contains daten/ (api.php creates it), so uploading it cannot overwrite results.
  * codes.php is only written with --codes; Tester-Links.txt goes NEXT TO testing/, never inside it, and must
    never be committed or uploaded.
"""
import hashlib, json, os, re, secrets, shutil, sys

HERE = os.path.dirname(os.path.abspath(__file__))
SRC = os.path.join(HERE, "faelle-quelle.json")
LEDGER = os.path.join(HERE, "nummern.txt")
# sha256 of every file as it is on Claas's server (written after each package; committed). An update package
# contains only files whose content differs from this, so FileZilla "overwrite all" never touches anything else.
MANIFEST = os.path.join(HERE, "hochgeladen.json")
ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"  # no 0/O, 1/I


def fail(msg):
    sys.exit("FEHLER: " + msg)


def check_and_extend_ledger(cases):
    ids = [c["id"] for c in cases]
    if len(ids) != len(set(ids)):
        fail("doppelte id in faelle-quelle.json")
    nrs = [c["nr"] for c in cases if c.get("nr")]
    if len(nrs) != len(set(nrs)):
        fail("doppelte Nummer in faelle-quelle.json")
    for c in cases:
        if not re.fullmatch(r"[a-z0-9_-]{1,20}", c["id"]):
            fail(f"ungültige id {c['id']!r}")
        if c.get("active") is False and not c.get("retired"):
            fail(f"{c['id']}: inaktiv ohne 'retired' (Build)")
    ledger = {}
    if os.path.exists(LEDGER):
        for line in open(LEDGER, encoding="utf-8"):
            if line.strip() and not line.startswith("#"):
                i, n = line.rstrip("\n").split("\t")
                ledger[i] = n
    by_id = {c["id"]: c.get("nr", "") for c in cases}
    for i, n in ledger.items():
        if i not in by_id:
            fail(f"{i} ({n or 'Hinweis'}) wurde schon veröffentlicht und darf nicht entfernt werden - auf inaktiv setzen")
        if by_id[i] != n:
            fail(f"{i}: Nummer {n!r} wurde zu {by_id[i]!r} geändert - Nummern sind fest")
    used = set(ledger.values())
    new = [c for c in cases if c["id"] not in ledger]
    for c in new:
        if c.get("nr") and c["nr"] in used:
            fail(f"Nummer {c['nr']} gehörte schon zu einem anderen Testfall")
    def commit():  # called only after the package was built without errors
        if new:
            with open(LEDGER, "a", encoding="utf-8") as f:
                if not ledger:
                    f.write("# Every case id and number ever published. Append-only - never edit or delete lines.\n")
                for c in new:
                    f.write(f"{c['id']}\t{c.get('nr', '')}\n")
    return len(new), commit


def main():
    if len(sys.argv) < 2:
        fail(__doc__)
    out = os.path.abspath(sys.argv[1])
    ncodes = int(sys.argv[sys.argv.index("--codes") + 1]) if "--codes" in sys.argv else 0
    data = json.load(open(SRC, encoding="utf-8"))
    added, commit_ledger = check_and_extend_ledger(data["cases"])

    t = os.path.join(out, "testing")
    if os.path.exists(t):
        shutil.rmtree(t)
    os.makedirs(os.path.join(t, "img", "phone"))
    for f in ("index.html", "api.php", ".htaccess"):
        shutil.copy(os.path.join(HERE, "testing", f), t)
    shutil.copy(os.path.join(HERE, "Anleitung-Hochladen.txt"), out)

    img = os.path.join(HERE, "img")
    used, missing = set(), []

    def rewrite(m):
        name = m.group(1)
        phone = os.path.exists(os.path.join(img, "phone", name))
        if not os.path.exists(os.path.join(img, name)):
            if phone:  # phone-only screenshot
                used.add("phone/" + name)
                return f'<img loading="lazy" src="img/phone/{name}"'
            missing.append(name)
        used.add(name)
        if phone:
            used.add("phone/" + name)
        return f'<img loading="lazy" src="img/{name}"' + (f' data-phone="img/phone/{name}"' if phone else "")

    for c in data["cases"]:
        c["html"] = re.sub(r'<img src="img/(?:phone/)?([^"/]+\.jpg)"', rewrite, c["html"])
    if missing:
        fail("Bilder fehlen: " + ", ".join(sorted(set(missing))))
    for u in sorted(used):
        shutil.copy(os.path.join(img, u), os.path.join(t, "img", u))
    with open(os.path.join(t, "faelle.json"), "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, separators=(",", ":"))

    if ncodes:
        lines, php = [], ["<?php // sha256(code) => tester number. Generated; no plain codes on the server.", "return ["]
        def code(prefix):
            return prefix + "-" + "".join(secrets.choice(ALPHABET) for _ in range(10))
        for n in range(1, ncodes + 1):
            c = code(f"{n:02d}")
            php.append(f"  '{hashlib.sha256(c.encode()).hexdigest()}' => '{n:02d}',")
            lines.append(f"Tester {n:02d}\t/testing/?t={c}")
        a = code("ADMIN")
        php.append(f"  '{hashlib.sha256(a.encode()).hexdigest()}' => 'admin',")
        php.append("];")
        with open(os.path.join(t, "codes.php"), "w") as f:
            f.write("\n".join(php) + "\n")
        with open(os.path.join(out, "Tester-Links.txt"), "w", encoding="utf-8") as f:
            f.write("Kontor Testprotokoll - persönliche Links (NUR auf Ihrem Computer aufbewahren, NIE hochladen)\n")
            f.write("Vor jeden Link Ihre Internetadresse setzen, z. B. https://www.ihre-domain.de/testing/?t=...\n\n")
            f.write(f"ADMIN (nur für Sie)\t/testing/?t={a}\n\n")
            f.write("\n".join(lines) + "\n")
    # Changed-files-only package (Claas 17.12.2026): drop every file identical to what is already on the server.
    old = json.load(open(MANIFEST)) if os.path.exists(MANIFEST) else {}
    now, changed = {}, []
    for root, _, files in os.walk(t):
        for f in files:
            full = os.path.join(root, f)
            rel = os.path.relpath(full, t).replace(os.sep, "/")
            if rel.startswith("codes"):
                continue
            h = hashlib.sha256(open(full, "rb").read()).hexdigest()
            now[rel] = h
            if old.get(rel) == h and "--full" not in sys.argv:
                os.remove(full)
            else:
                changed.append(rel)
    for root, dirs, _ in os.walk(t, topdown=False):
        for d in dirs:
            if not os.listdir(os.path.join(root, d)):
                os.rmdir(os.path.join(root, d))
    with open(os.path.join(out, "Geaenderte-Dateien.txt"), "w", encoding="utf-8") as f:
        f.write("Dateien in diesem Paket (nur geänderte oder neue):\n" + "\n".join(sorted(changed)) + "\n")
    if "--dry" not in sys.argv:
        old.update(now)
        json.dump(old, open(MANIFEST, "w"), indent=0, sort_keys=True)
    commit_ledger()
    total = sum(1 for c in data["cases"] if c.get("nr"))
    print(f"OK: {total} Testfälle, {added} neu im Nummernbuch, {len(changed)} geänderte Dateien -> {t}" + (f", {ncodes} Codes" if ncodes else ""))


main()
