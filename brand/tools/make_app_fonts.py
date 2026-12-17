"""Builds the style fonts in app/src/main/res/font/ (747 full style look).

Sources: Google Fonts repo (github.com/google/fonts, all SIL OFL 1.1). Downloads into a temp dir, instantiates the
variable fonts at the needed weights and subsets to Latin-1 + common punctuation. Fonts with a Reserved Font Name
(Saira, Titan One, Passion One) are copied unmodified, as the OFL requires for a modified copy otherwise.
Run from the repo root: python3 brand/tools/make_app_fonts.py   (needs fonttools; network to raw.githubusercontent.com)
"""
import os, shutil, tempfile, urllib.request
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont
from fontTools import subset

B = "https://raw.githubusercontent.com/google/fonts/main/ofl/"
R = "app/src/main/res/font/"
U = "U+0000-00FF,U+0131,U+0152-0153,U+02BB-02BC,U+02C6,U+02DA,U+02DC,U+2000-206F,U+20AC,U+2122,U+2190-2193,U+2212,U+2215,U+FEFF,U+FFFD"
W = {"regular": 400, "medium": 500, "semibold": 600, "bold": 700}

# (source path in the repo, out name, weight or None for a static file, subset?)
JOBS = [
    ("nunito/Nunito%5Bwght%5D.ttf", "nunito_{w}.ttf", ["regular", "medium", "bold"], True),
    ("jost/Jost%5Bwght%5D.ttf", "jost_{w}.ttf", ["regular", "medium", "bold"], True),
    ("robotocondensed/RobotoCondensed%5Bwght%5D.ttf", "roboto_condensed_{w}.ttf", ["regular", "medium", "bold"], True),
    ("exo2/Exo2-Italic%5Bwght%5D.ttf", "exo2_black_italic.ttf", [900], True),
    ("titilliumweb/TitilliumWeb-Regular.ttf", "titillium_web_regular.ttf", None, True),
    ("titilliumweb/TitilliumWeb-SemiBold.ttf", "titillium_web_semibold.ttf", None, True),
    ("rajdhani/Rajdhani-Regular.ttf", "rajdhani_regular.ttf", None, True),
    ("rajdhani/Rajdhani-Medium.ttf", "rajdhani_medium.ttf", None, True),
    ("rajdhani/Rajdhani-SemiBold.ttf", "rajdhani_semibold.ttf", None, True),
    ("sairacondensed/SairaCondensed-Regular.ttf", "saira_condensed_regular.ttf", None, False),  # RFN "Saira"
    ("sairacondensed/SairaCondensed-Medium.ttf", "saira_condensed_medium.ttf", None, False),
]

def save_subset(font, out):
    o = subset.Options(); o.layout_features = ["*"]; o.name_IDs = ["*"]; o.notdef_outline = True
    s = subset.Subsetter(o); s.populate(unicodes=subset.parse_unicodes(U)); s.subset(font)
    font.save(R + out); print(out, os.path.getsize(R + out))

tmp = tempfile.mkdtemp()
for src, out, weights, do_subset in JOBS:
    local = os.path.join(tmp, src.replace("/", "_").replace("%5B", "[").replace("%5D", "]"))
    if not os.path.exists(local): urllib.request.urlretrieve(B + src, local)
    if not do_subset: shutil.copy(local, R + out); print(out, "unmodified"); continue
    if weights is None: save_subset(TTFont(local), out); continue
    for w in weights:
        wv = W.get(w, w)
        save_subset(instantiateVariableFont(TTFont(local), {"wght": wv}, updateFontNames=True), out.format(w=w))
