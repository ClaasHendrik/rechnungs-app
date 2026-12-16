#!/usr/bin/env python3
"""
Builds the bundled PLZ directory (app/src/main/assets/plz/{DE,AT,CH}.tsv) – build 722, Claas 07.12.2026.

Union of two open sources (a PLZ–Ort pair counts as correct if EITHER source lists it):
  * GeoNames postal codes (CC BY 4.0): https://download.geonames.org/export/zip/{DE,AT,CH}.zip
  * OpenPLZ API localities (DE: OpenStreetMap, ODbL; AT: Statistik Austria; CH: swisstopo),
    fetched page by page from https://openplzapi.org/{de,at,ch}/.../Localities into one JSON
    file {"de": [...], "at": [...], "ch": [...]} (see fetch_openplz.py next to this file).

Usage: build_plz.py <geonames-dir with DE.txt/AT.txt/CH.txt> <openplz all.json> <out-dir>
Output per country, one line per PLZ, sorted:  PLZ<TAB>Ort1|Ort2|...  (empty place list = PLZ known,
no usable place name; the app then accepts any Ort for it).
"""
import collections, json, os, re, sys

def clean(name):
    name = name.strip()
    # "Flensburg, Stadt" / "Grünheide (Mark), Gemeinde" -> "Flensburg" / "Grünheide (Mark)"
    name = re.sub(r",\s*(Stadt|Gemeinde|Hansestadt|Markt|Flecken|Kurort|Universitätsstadt|Landeshauptstadt|Große Kreisstadt|Klingenstadt|Kreisstadt|Wissenschaftsstadt|Hochschulstadt)\b.*$", "", name)
    return re.sub(r"\s+", " ", name)

ORG = re.compile(r"(GmbH|\bAG\b|\bKG\b|\bSE\b|e\.\s?V\.|mbH|Steuerberater|Rechtsanw|Krankenhaus|Klinik|Bank|Sparkasse|Versicherung|Universit|Hochschule|Postfach|\bAmt\b|Verlag|Ministerium|Finanzamt|Gericht|Agentur|Verwaltung|Werke?\b|Behörde|Bundes|Landes|Stiftung|Gesellschaft|Verband|Kasse|Zentrale|Service|Versand|Telekom|Post\b|\b& )", re.I)
ENGLISH = {"Nuremberg": "Nürnberg", "Munich": "München", "Cologne": "Köln", "Hanover": "Hannover", "Brunswick": "Braunschweig"}

def city_from_admin(a3):
    """GeoNames admin3 of a city district: "Berlin, Stadt", "Kreisfreie Stadt München", "Stadtkreis Karlsruhe" -> city."""
    a3 = a3.strip()
    if re.match(r"^(Kreisfreie Stadt|Stadtkreis|Stadt)\s+", a3) or re.search(r",\s*(Stadt|Freie und Hansestadt|Freie Hansestadt)", a3) or a3 in ENGLISH or a3 == "Frankfurt am Main":
        a3 = re.sub(r"^(Kreisfreie Stadt|Stadtkreis|Stadt)\s+", "", a3)
        a3 = re.sub(r",.*$", "", a3)
        return ENGLISH.get(a3, a3)
    return None

def main(gn_dir, op_json, out_dir):
    places = collections.defaultdict(lambda: collections.defaultdict(list))
    def add(cc, plz, name):
        name = clean(name)
        if name and name not in places[cc][plz]:
            places[cc][plz].append(name)
    data = json.load(open(op_json, encoding="utf-8"))
    op_plz = {(cc.upper(), r["postalCode"].strip()) for cc, rows in data.items() for r in rows}
    for cc in ("DE", "AT", "CH"):
        with open(os.path.join(gn_dir, f"{cc}.txt"), encoding="utf-8") as f:
            for line in f:
                cols = line.rstrip("\n").split("\t")
                if len(cols) < 8: continue
                plz, name = cols[1].strip(), cols[2]
                places[cc].setdefault(plz, [])  # the PLZ itself is known even when no usable place name follows
                # GeoNames lists large-customer / PO-box PLZ (not in OpenPLZ) under the organisation's name
                # ("12345 Krankenhaus Neukölln"). Those are no places: use the city from admin3 instead.
                if (cc, plz) not in op_plz:
                    city = city_from_admin(cols[7])
                    if city: add(cc, plz, city)
                    if ORG.search(name) or city: continue
                add(cc, plz, ENGLISH.get(name.strip(), name))
    for cc, rows in data.items():
        CC = cc.upper()
        for r in rows:
            plz = r["postalCode"].strip()
            add(CC, plz, r["name"])
            muni = r.get("municipality") or r.get("commune") or {}
            if muni.get("name"): add(CC, plz, muni["name"])
    os.makedirs(out_dir, exist_ok=True)
    for cc in ("DE", "AT", "CH"):
        rule = re.compile(r"\d{5}" if cc == "DE" else r"\d{4}")
        with open(os.path.join(out_dir, f"{cc}.tsv"), "w", encoding="utf-8", newline="\n") as f:
            n = 0
            for plz in sorted(places[cc]):
                if not rule.fullmatch(plz): continue
                f.write(plz + "\t" + "|".join(places[cc][plz]) + "\n"); n += 1
        print(cc, n, "PLZ", file=sys.stderr)

if __name__ == "__main__":
    main(*sys.argv[1:4])
