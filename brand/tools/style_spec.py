"""Element values of the 7 optional styles, read from the rendered mock-ups (exact computed CSS), for the main session
to implement: writes docs/styles/style-elements.json. The tables in docs/styles/style-elements-spec.md were made from
that JSON (section 4).   python3 brand/tools/style_spec.py   (needs node + playwright)"""
import json, os, re, subprocess

import mockups as M
import mockups_full as F
import mockups_styles as S

HERE = os.path.dirname(os.path.abspath(__file__))
STY = os.path.join(HERE, "..", "styles")


def probe_html():
    ff = M.font_faces(lambda nm: "file://" + os.path.abspath(os.path.join(HERE, "..", "..", "website", "coors-software-drive-in", "assets", "fonts", nm + ".woff2")))
    body = ""
    for k in ["klar", "noir", "drive", "schu", "werk", "anst", "neon"]:
        if k == "drive":
            looks = [("hell", "ph"), ("dunkel", "ph dark")]
        else:
            base = F.LOOKS[k]["base"]
            looks = [("hell", f"ph {k}" + (" alt" if base == "dunkel" else "")), ("dunkel", f"ph {k}" + (" alt" if base == "hell" else ""))]
        for lk, cls in looks:
            for sn, f in (("start", M.s_start), ("rech", M.s_rechnungen), ("neu", M.s_neu), ("zahl", M.s_zahlungen), ("kunde", M.s_kunde)):
                body += f'<div class="{cls}" data-k="{k}" data-l="{lk}" data-s="{sn}">{f()}</div>'
    open(os.path.join(STY, "_probe.html"), "w").write(
        f'<!doctype html><html><head><meta charset="utf-8"><style>{ff}{S.faces()}{M.PHONE_CSS}{F.all_css()}</style></head><body>{body}</body></html>')


def hx(s):
    s = re.sub(r'rgb\((\d+), (\d+), (\d+)\)', lambda m: '#%02X%02X%02X' % tuple(int(x) for x in m.groups()), s)
    return re.sub(r'rgba\((\d+), (\d+), (\d+), ([\d.]+)\)', lambda m: '#%02X%02X%02X' % tuple(int(x) for x in m.groups()[:3]) + '@' + m.group(4), s)


def clean(d):
    out = {}
    for k, v in d.items():
        out[k] = {}
        for l, els in v.items():
            out[k][l] = {}
            for e, props in els.items():
                tw, bw = props.get('borderTopWidth'), props.get('borderBottomWidth')
                o = {}
                for p, val in props.items():
                    if p == 'outline' or (p == 'borderTopColor' and tw is None) or (p == 'borderBottomColor' and bw is None):
                        continue
                    if p in ('borderBottomWidth', 'borderBottomColor') and tw is not None and bw == tw and props.get('borderBottomColor') == props.get('borderTopColor'):
                        continue
                    o[p] = hx(val)
                out[k][l][e] = o
    return out


if __name__ == "__main__":
    probe_html()
    subprocess.run(["node", os.path.join(HERE, "style_probe.js")], check=True)
    d = clean(json.load(open(os.path.join(STY, "_probe.json"))))
    json.dump(d, open(os.path.join(HERE, "..", "..", "docs", "styles", "style-elements.json"), "w"), indent=1, ensure_ascii=False)
    os.remove(os.path.join(STY, "_probe.html")); os.remove(os.path.join(STY, "_probe.json"))
    print("docs/styles/style-elements.json written")
