"""Four interface samples per style for the seven style variations of Kontor (Acid Rave, Neon Nights, Werk 17,
Atomzeit, Klare Linie, Dorfschmiede, Flutlicht) — for choosing which styles the app could offer as a hidden
user setting. Same four screens in every style (Start, Rechnungen, Neue Rechnung, Zeiten & Projekte), so the styles
compare 1:1. Nordlicht II stays the binding brand; Drive-In samples live in mockups.py.

Tokens and fonts are taken from Claas' style guides (12.–14.12.2026). Fonts: Google Fonts, SIL OFL (fetched by
fetch_style_fonts.sh into brand/styles/fonts/). All data is sample data with the TEST prefix.

    python3 brand/tools/mockups_styles.py && node brand/tools/render_styles.js
"""
import os

import mockups as M

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "styles")
FONTDIR = os.path.join(OUT, "fonts")

FONT_FILES = [  # family, weight (or range), file
    ("Rubik Mono One", "400", "RubikMonoOne-Regular.ttf"), ("Space Mono", "400", "SpaceMono-Regular.ttf"),
    ("Space Mono", "700", "SpaceMono-Bold.ttf"),
    ("Monoton", "400", "Monoton-Regular.ttf"), ("Rajdhani", "500", "Rajdhani-Medium.ttf"),
    ("Rajdhani", "600", "Rajdhani-SemiBold.ttf"), ("Rajdhani", "700", "Rajdhani-Bold.ttf"),
    ("Saira Stencil One", "400", "SairaStencilOne-Regular.ttf"), ("Saira Condensed", "500", "SairaCondensed-Medium.ttf"),
    ("Saira Condensed", "700", "SairaCondensed-Bold.ttf"), ("Saira Condensed", "800", "SairaCondensed-ExtraBold.ttf"),
    ("Share Tech Mono", "400", "ShareTechMono-Regular.ttf"),
    ("Oswald", "200 700", "Oswald-VF.ttf"), ("VT323", "400", "VT323-Regular.ttf"), ("Bowlby One SC", "400", "BowlbyOneSC-Regular.ttf"),
    ("Fredoka", "300 700", "Fredoka-VF.ttf"), ("Comic Neue", "700", "ComicNeue-Bold.ttf"), ("Nunito", "200 1000", "Nunito-VF.ttf"),
    ("Bevan", "400", "Bevan-Regular.ttf"), ("Kalam", "400", "Kalam-Regular.ttf"), ("Kalam", "700", "Kalam-Bold.ttf"),
    ("Titillium Web", "400", "TitilliumWeb-Regular.ttf"), ("Titillium Web", "600", "TitilliumWeb-SemiBold.ttf"),
    ("Titillium Web", "700", "TitilliumWeb-Bold.ttf"), ("Titillium Web", "700", "TitilliumWeb-BoldItalic.ttf", "italic"),
    ("Teko", "300 700", "Teko-VF.ttf"),
]


def faces():
    out = ""
    for f in FONT_FILES:
        fam, w, fn = f[:3]
        style = f[3] if len(f) > 3 else "normal"
        out += (f"@font-face{{font-family:'{fam}';font-weight:{w};font-style:{style};font-display:block;"
                f"src:url(file://{os.path.abspath(os.path.join(FONTDIR, fn))})}}\n")
    return out


def tokens(**t):
    return ";".join(f"--{k.replace('_', '-')}:{v}" for k, v in t.items())


# Each style: key, name, one-line idea, primary theme, palette (name, hex), fonts (role, family), rules, css.
# CSS is scoped under .ph.<key> and overrides the shared phone CSS from mockups.py.
STYLES = []


def style(key, name, idea, theme, palette, fonts, rules, css):
    STYLES.append(dict(key=key, name=name, idea=idea, theme=theme, palette=palette, fonts=fonts, rules=rules,
                       css=css.replace("&", f".ph.{key}")))


# ------------------------------------------------------------------------------------------------ Acid Rave
style("acid", "Acid Rave", "Nordlicht II as a mid-90s hard-dance flyer: acid yellow on bunker black.", "Dark (primary)",
      [("bg", "#0A0A0A"), ("surface", "#161616"), ("acid", "#E5FF00"), ("glitch-magenta", "#FF00E5"), ("glitch-cyan", "#00E5FF"),
       ("uv", "#A866FF"), ("laser-green", "#00FF6A"), ("amber", "#FFB800")],
      [("Display", "Rubik Mono One (capitals only)"), ("Text, labels, figures", "Space Mono")],
      ["Square: no rounded corners except icon tiles.", "Acid is a fill, never text on light.",
       "Glitch ghosts (magenta left, cyan right) on display type in dark only.", "Hazard stripes replace solid bars."],
      f"""& {{{tokens(bg="#0A0A0A", raised="#161616", sunk="#242424", ink="#F2F2F2", mut="#B8B8B8", sub="#B8B8B8", line="#3A3A3A",
                 ls="#3A3A3A", acc="#E5FF00", link="#00E5FF", onacc="#0A0A0A", sh="#F2F2F2", ok="#00FF6A", warn="#FFB800", bar="#0A0A0A",
                 on="#E5FF00", onink="#0A0A0A", zeit="#A866FF", greet="#FF00E5", odb="#E5FF00", tsub="#B8B8B8")};font-family:'Space Mono',monospace;font-size:14px}}
& .bar{{border-bottom:0;box-shadow:none;margin-bottom:10px;position:relative}}
& .bar::after{{content:"";position:absolute;left:0;right:0;bottom:-8px;height:8px;background:repeating-linear-gradient(45deg,#E5FF00 0 6px,#0A0A0A 6px 12px)}}
& .bar h1,& .h2{{font-family:'Rubik Mono One',sans-serif;text-transform:uppercase;letter-spacing:.02em;text-shadow:-2px 0 #FF00E5,2px 0 #00E5FF}}
& .bar h1{{font-size:19px}} & .h2{{font-size:17px!important;line-height:1.25}}
& .greet{{font-family:'Rubik Mono One',sans-serif;font-size:15px!important;text-transform:uppercase;letter-spacing:.04em;color:#FF00E5!important}}
& .card,& .btn,& .in,& .chip,& .st,& .seg,& .opt,& .hb,& .av,& .timer{{border-radius:0}}
& .card{{border:2px solid #3A3A3A;box-shadow:none}}
& .kpi .card:first-child,& .timer{{box-shadow:4px 4px 0 #E5FF00}}
& .odc{{background:#FF00E5!important;color:#0A0A0A!important;border-color:#FF00E5!important}}
& .lbl{{font-family:'Space Mono',monospace;letter-spacing:.08em;font-size:11px}}
& .big{{font-family:'Space Mono',monospace;font-weight:700;font-size:18px}}
& .m,& .amt{{font-family:'Space Mono',monospace;font-weight:700}}
& .btn{{font-family:'Space Mono',monospace;font-weight:700;text-transform:uppercase;font-size:13px;letter-spacing:.06em;box-shadow:none;border-color:#00E5FF;color:#00E5FF;background:transparent}}
& .btn.p{{background:#E5FF00;color:#0A0A0A;border-color:#E5FF00;box-shadow:4px 4px 0 #F2F2F2}}
& .fab{{border-radius:0;background:#E5FF00;color:#0A0A0A;border-color:#E5FF00;box-shadow:4px 4px 0 #FF00E5!important}}
& .chip{{font-size:12px;font-family:'Space Mono',monospace}}
& .st.od{{background:#FF00E5;border-color:#FF00E5;color:#0A0A0A}}
& .nav{{border-top:2px solid #3A3A3A;background:#0A0A0A}} & .nav a{{font-size:10px;letter-spacing:.04em;text-transform:uppercase}}
& .nav a.on{{border-top-color:#E5FF00}} & .nav a.on span.pill{{background:#E5FF00;border-radius:0}}
& .av{{background:#242424;color:#E5FF00;border-color:#3A3A3A;font-family:'Rubik Mono One'}}
& .note{{border-color:#3A3A3A}} & .timer{{background:#161616;border-color:#3A3A3A}}
& .hb{{border-color:#3A3A3A}}
""")

# ------------------------------------------------------------------------------------------------ Neon Nights
style("neon", "Neon Nights", "Nordlicht II as a neon sign: Miami 1986, glass tubes on a violet night.", "Dark (primary)",
      [("bg", "#12002B"), ("surface", "#1E0645"), ("neon-pink", "#FF2E97"), ("neon-cyan", "#18E0FF"), ("neon-uv", "#B166FF"),
       ("neon-sunset", "#FF8A3D"), ("neon-lemon", "#FFD23D"), ("neon-mint", "#3DFFB4")],
      [("Display (32 px and up only)", "Monoton"), ("Headings, text, figures", "Rajdhani")],
      ["Everything is a tube: coloured stroke, round caps, soft glow.", "Glow in the dark theme only; one glow per element.",
       "Neon-pink for actions, neon-cyan for focus and labels.", "Monoton never below 32 px or for data."],
      f"""& {{{tokens(bg="#12002B", raised="#1E0645", sunk="#2C0B5E", ink="#FFF1F8", mut="#C9B6E8", sub="#C9B6E8", line="#3B1673",
                 ls="#3B1673", acc="#FF2E97", link="#18E0FF", onacc="#12002B", sh="transparent", ok="#3DFFB4", warn="#FFD23D", bar="#12002B",
                 on="#18E0FF", onink="#12002B", zeit="#B166FF", greet="#FF2E97", odb="#FF2E97", tsub="#C9B6E8")};font-family:'Rajdhani',sans-serif;font-weight:500;font-size:17px}}
& .bar{{border-bottom:2px solid #FF2E97;box-shadow:0 2px 14px rgba(255,46,151,.55);margin-bottom:10px}}
& .bar h1{{font-family:'Rajdhani',sans-serif;font-weight:700;text-transform:uppercase;letter-spacing:.12em;font-size:21px;color:#FFF1F8;text-shadow:0 0 8px rgba(24,224,255,.8)}}
& .greet{{font-family:'Monoton',sans-serif!important;font-size:34px!important;line-height:1.05!important;color:#FF2E97!important;text-shadow:0 0 12px rgba(255,46,151,.7)}}
& .h2{{font-family:'Rajdhani',sans-serif;font-weight:700;font-size:22px!important}}
& .card{{border:2px solid #3B1673;border-radius:14px;box-shadow:none;background:#1E0645}}
& .kpi .card:first-child,& .timer{{border-color:#18E0FF;box-shadow:0 0 14px rgba(24,224,255,.45)}}
& .odc{{background:#1E0645!important;color:#FFF1F8!important;border-color:#FF2E97!important;box-shadow:0 0 14px rgba(255,46,151,.5)!important}}
& .odc .big{{color:#FF2E97}}
& .lbl{{font-family:'Rajdhani',sans-serif;letter-spacing:.14em;font-size:12px}}
& .big,& .m,& .amt{{font-family:'Rajdhani',sans-serif;font-weight:700}} & .big{{font-size:24px}} & .amt{{font-size:17px}}
& .btn{{font-family:'Rajdhani',sans-serif;font-weight:700;text-transform:uppercase;letter-spacing:.1em;font-size:15px;border-radius:12px;box-shadow:none;border-color:#18E0FF;color:#18E0FF;background:transparent}}
& .btn.p{{background:#FF2E97;color:#12002B;border-color:#FF2E97;box-shadow:0 0 16px rgba(255,46,151,.6)}}
& .fab{{background:#FF2E97;color:#12002B;border-color:#FF2E97;box-shadow:0 0 18px rgba(255,46,151,.7)!important}}
& .in{{border-radius:12px;border-color:#3B1673;background:#1E0645}}
& .chip{{font-family:'Rajdhani';font-weight:700;border-color:#3B1673;background:transparent}}
& .chip.on{{border-color:#18E0FF;background:transparent;color:#18E0FF;box-shadow:0 0 10px rgba(24,224,255,.5)}}
& .st{{border-radius:999px;font-family:'Rajdhani';font-size:12px}}
& .st.od{{background:transparent;color:#FF2E97;border-color:#FF2E97}}
& .nav{{border-top:2px solid #3B1673;background:#12002B}}
& .nav a.on{{border-top-color:#FF2E97;color:#FFF1F8}} & .nav a.on span.pill{{background:transparent;color:#18E0FF;box-shadow:inset 0 0 0 2px #18E0FF,0 0 10px rgba(24,224,255,.5)}}
& .av{{background:#12002B;color:#18E0FF;border-color:#18E0FF;border-radius:50%;font-family:'Rajdhani';font-weight:700}}
& .row{{border-bottom-color:#3B1673}} & .note{{border-color:#3B1673}}
& .timer{{background:#12002B;border-radius:14px}} & .hb{{border-color:#3B1673;background:#12002B}}
& .hb i{{box-shadow:0 0 10px #B166FF}}
""")

# ------------------------------------------------------------------------------------------------ Werk 17
RIVETS = ("radial-gradient(circle at 9px 9px,#6C727A 2px,transparent 2.6px),radial-gradient(circle at calc(100% - 9px) 9px,#6C727A 2px,transparent 2.6px),"
          "radial-gradient(circle at 9px calc(100% - 9px),#6C727A 2px,transparent 2.6px),radial-gradient(circle at calc(100% - 9px) calc(100% - 9px),#6C727A 2px,transparent 2.6px),"
          "linear-gradient(180deg,#24282D,#1C1F23)")
style("werk", "Werk 17", "Nordlicht II as an industrial workshop: riveted steel plates, signal orange, terminal status.", "Dark (primary)",
      [("bg", "#121417"), ("surface", "#1C1F23"), ("signal-orange", "#FF6B00"), ("hazard-yellow", "#E5A910"), ("terminal-green", "#23C55E"),
       ("concrete", "#6C727A"), ("rust", "#8A4B26"), ("steel", "#2A2E33")],
      [("Display (28 px and up only)", "Saira Stencil One"), ("Headings and text", "Saira Condensed"), ("Status and figures", "Share Tech Mono")],
      ["Everything is a plate: steel ground, dark rim, four rivets.", "Signal-orange for actions; hazard-yellow for warnings and modules.",
       "Terminal-green means OK.", "Hazard stripes as edges, never behind text. Wear, not damage."],
      f"""& {{{tokens(bg="#121417", raised="#1C1F23", sunk="#2A2E33", ink="#E8E4DC", mut="#A9AFB6", sub="#A9AFB6", line="#3A3F46",
                 ls="#3A3F46", acc="#FF6B00", link="#E5A910", onacc="#121417", sh="#000000", ok="#23C55E", warn="#E5A910", bar="#1C1F23",
                 on="#FF6B00", onink="#121417", zeit="#E5A910", greet="#FF6B00", odb="#FF6B00", tsub="#A9AFB6")};font-family:'Saira Condensed',sans-serif;font-weight:500;font-size:17px}}
& .bar{{border-bottom:0;box-shadow:none;margin-bottom:12px;position:relative;background:linear-gradient(180deg,#2A2E33,#1C1F23)}}
& .bar::after{{content:"";position:absolute;left:0;right:0;bottom:-8px;height:8px;background:repeating-linear-gradient(-45deg,#E5A910 0 8px,#121417 8px 16px)}}
& .bar h1{{font-family:'Saira Condensed',sans-serif;font-weight:800;text-transform:uppercase;letter-spacing:.06em;font-size:23px}}
& .greet{{font-family:'Saira Stencil One',sans-serif!important;font-size:30px!important;color:#FF6B00!important;text-transform:uppercase}}
& .h2{{font-family:'Saira Condensed',sans-serif;font-weight:800;text-transform:uppercase;font-size:21px!important;letter-spacing:.03em}}
& .card{{border:2px solid #3A3F46;border-radius:4px;box-shadow:inset 0 1px 0 rgba(255,255,255,.06),3px 3px 0 #000;background:{RIVETS};padding-left:18px;padding-right:18px}}
& .kpi .card:first-child{{border-color:#E5A910}}
& .odc{{background:#FF6B00!important;color:#121417!important;border-color:#FF6B00!important}}
& .lbl{{font-family:'Share Tech Mono',monospace;letter-spacing:.1em;font-size:12px;font-weight:400}}
& .big,& .m,& .amt{{font-family:'Share Tech Mono',monospace;font-weight:400}} & .big{{font-size:22px}}
& .btn{{font-family:'Saira Condensed';font-weight:800;text-transform:uppercase;letter-spacing:.08em;border-radius:2px;box-shadow:none;border-color:#E5A910;color:#E5A910;background:transparent}}
& .btn.p{{background:#FF6B00;color:#121417;border-color:#FF6B00;box-shadow:3px 3px 0 #000}}
& .fab{{border-radius:6px;background:#FF6B00;color:#121417;border-color:#121417;box-shadow:3px 3px 0 #E5A910!important}}
& .in{{border-radius:2px;border-color:#6C727A;background:#121417}}
& .chip{{border-radius:2px;font-family:'Saira Condensed';font-weight:700;text-transform:uppercase;letter-spacing:.05em;font-size:13px;background:#1C1F23}}
& .chip.on{{background:#FF6B00;color:#121417;border-color:#FF6B00}}
& .st{{border-radius:2px;font-family:'Share Tech Mono',monospace;font-weight:400;font-size:11px}}
& .st.od{{background:#FF6B00;border-color:#FF6B00;color:#121417}}
& .nav{{border-top:0;background:#1C1F23;box-shadow:0 -4px 0 #2A2E33}}
& .nav a{{font-family:'Saira Condensed';text-transform:uppercase;letter-spacing:.05em}}
& .nav a.on{{border-top-color:#FF6B00}} & .nav a.on span.pill{{background:#FF6B00;color:#121417;border-radius:3px}}
& .av{{background:#2A2E33;color:#FF6B00;border-color:#6C727A;border-radius:4px;font-family:'Saira Stencil One'}}
& .note{{border-color:#3A3F46;font-family:'Share Tech Mono';font-size:12px;color:#23C55E;background:#0D0F11}}
& .timer{{background:#0D0F11;border-color:#23C55E;border-radius:4px;color:#23C55E}}
& .timer .m{{color:#23C55E}}
& .hb{{border-radius:2px;border-color:#6C727A;background:#121417}}
& .row{{border-bottom-color:#2A2E33}}
""")

# ------------------------------------------------------------------------------------------------ Atomzeit
style("atom", "Atomzeit", "Retro-futurism of the 1950s: bunker blue, atom yellow, gear badges and a green terminal.", "Light (primary)",
      [("Bunkerblau", "#1E4B8F"), ("Atomgelb", "#F2C230"), ("Rostrot", "#B5452B"), ("Bernstein", "#F29B30"), ("Phosphorgrün", "#3DDC84"),
       ("Stahlgrau", "#5E6670"), ("Creme", "#F3E9D2")],
      [("Display", "Bowlby One SC"), ("Headings and labels", "Oswald"), ("Figures (terminal)", "VT323")],
      ["Bunkerblau is the action colour; Atomgelb frames and highlights.", "Figures sit on small phosphor-green terminal screens.",
       "Rounded, friendly panels with a yellow offset edge.", "Rays and atoms only on splash and empty states."],
      f"""& {{{tokens(bg="#F3E9D2", raised="#FBF6EA", sunk="#EADCBD", ink="#1C2433", mut="#4F5764", sub="#5E6670", line="#D8C8A3",
                 ls="#1E4B8F", acc="#1E4B8F", link="#B5452B", onacc="#FBF6EA", sh="#F2C230", ok="#1F7A47", warn="#8A5A0E", bar="#1E4B8F",
                 on="#1E4B8F", onink="#FBF6EA", zeit="#F29B30", greet="#B5452B", odb="#1C2433", tsub="#C9D6EA")};font-family:'Oswald',sans-serif;font-weight:400;font-size:16px}}
& .bar{{border-bottom:4px solid #F2C230;box-shadow:0 4px 0 #1C2433;margin-bottom:8px}}
& .bar h1{{font-family:'Bowlby One SC',sans-serif;font-size:21px;color:#F2C230;letter-spacing:.02em}}
& .greet{{font-family:'Oswald',sans-serif!important;font-weight:600;font-size:22px!important;text-transform:uppercase;letter-spacing:.06em}}
& .h2{{font-family:'Bowlby One SC',sans-serif;font-size:20px!important;color:#1E4B8F}}
& .card{{border:2px solid #1E4B8F;border-radius:16px;box-shadow:4px 4px 0 #F2C230}}
& .kpi .card{{background:#FBF6EA}}
& .kpi .big{{background:#14251C;color:#3DDC84;border-radius:8px;padding:2px 8px;margin:3px 0;font-family:'VT323',monospace;font-size:27px;line-height:1.1;text-shadow:0 0 6px rgba(61,220,132,.6)}}
& .odc{{background:#B5452B!important;color:#FBF6EA!important;border-color:#1C2433!important}}
& .odc .big{{color:#FFB3A0!important;background:#3A140C!important;text-shadow:none!important}}
& .lbl{{font-family:'Oswald';font-weight:600;letter-spacing:.12em;font-size:12px}}
& .m,& .amt{{font-family:'VT323',monospace;font-weight:400;font-size:21px;line-height:1}}
& .btn{{font-family:'Oswald';font-weight:600;text-transform:uppercase;letter-spacing:.08em;font-size:15px;border-radius:24px;border-color:#1E4B8F;color:#1E4B8F;box-shadow:3px 3px 0 #F2C230}}
& .btn.p{{background:#1E4B8F;color:#FBF6EA;border-color:#1C2433;box-shadow:4px 4px 0 #F2C230}}
& .fab{{background:#B5452B;color:#FBF6EA;border-color:#1C2433;box-shadow:0 0 0 5px #F2C230,4px 4px 0 6px #1C2433!important}}
& .in{{border-radius:12px;border-color:#1E4B8F}}
& .chip{{font-family:'Oswald';font-weight:500;letter-spacing:.04em;border-color:#1E4B8F}}
& .chip.on{{background:#1E4B8F;color:#F2C230}}
& .st{{border-radius:999px;font-family:'Oswald';font-weight:600}}
& .st.od{{background:#B5452B;border-color:#B5452B;color:#FBF6EA}}
& .nav{{border-top:3px solid #1E4B8F;background:#FBF6EA}}
& .nav a{{font-family:'Oswald';font-weight:500;text-transform:uppercase;letter-spacing:.06em;font-size:11px}}
& .nav a.on{{border-top-color:#F2C230;color:#1E4B8F}} & .nav a.on span.pill{{background:#1E4B8F;color:#F2C230}}
& .av{{background:#1E4B8F;color:#F2C230;border-color:#1C2433;border-radius:50%;font-family:'Bowlby One SC';box-shadow:0 0 0 3px #F2C230}}
& .timer{{background:#14251C;color:#3DDC84;border-color:#1C2433;border-radius:16px;box-shadow:4px 4px 0 #F2C230}}
& .timer .m{{font-size:38px;text-shadow:0 0 8px rgba(61,220,132,.7)}}
& .hb{{border-color:#1E4B8F;border-radius:999px}}
& .note{{border-color:#1E4B8F;border-style:dotted}}
""")

# ------------------------------------------------------------------------------------------------ Klare Linie
style("klar", "Klare Linie", "Franco-Belgian clear-line comics: even black outlines, flat colours, speech bubbles.", "Light (primary)",
      [("Signalorange", "#E2662A"), ("Hafenblau", "#2A5D9A"), ("Papiercreme", "#F6F1E4"), ("Khaki", "#D3A877"), ("Signalrot", "#C8362E"),
       ("Salbeigrün", "#5E8A4A")],
      [("Headings", "Fredoka (rounded)"), ("Hints and speech bubbles", "Comic Neue"), ("Text and figures", "Nunito")],
      ["One even black line (2 px) around everything; no shadows, no gradients.", "Flat colour fills; Signalorange for actions with black text.",
       "Hints appear as speech bubbles.", "Panels like comic frames, small corner radius."],
      f"""& {{{tokens(bg="#F6F1E4", raised="#FFFFFF", sunk="#EFE6CF", ink="#1E1E1E", mut="#4A4A4A", sub="#555555", line="#D9CFB8",
                 ls="#1E1E1E", acc="#E2662A", link="#2A5D9A", onacc="#1E1E1E", sh="transparent", ok="#3F6B2F", warn="#8A5A0E", bar="#F6F1E4",
                 on="#2A5D9A", onink="#FFFFFF", zeit="#2A5D9A", greet="#2A5D9A", odb="#1E1E1E", tsub="#C9D6EA")};font-family:'Nunito',sans-serif;font-weight:500;font-size:16px}}
& .bar{{color:#1E1E1E;border-bottom:2px solid #1E1E1E;box-shadow:none;margin-bottom:0}}
& .bar h1{{font-family:'Fredoka',sans-serif;font-weight:700;font-size:24px;color:#E2662A;-webkit-text-stroke:0}}
& .greet{{font-family:'Comic Neue',sans-serif!important;font-weight:700;font-size:20px!important}}
& .h2{{font-family:'Fredoka',sans-serif;font-weight:600;font-size:22px!important}}
& .card{{border:2px solid #1E1E1E;border-radius:6px;box-shadow:none}}
& .odc{{background:#C8362E!important;color:#FFFFFF!important;border-color:#1E1E1E!important}}
& .lbl{{font-family:'Fredoka';font-weight:600;letter-spacing:.06em;font-size:12px}}
& .big{{font-family:'Nunito';font-weight:800;font-size:22px}} & .m,& .amt{{font-family:'Nunito';font-weight:800;font-variant-numeric:tabular-nums}}
& .btn{{font-family:'Fredoka';font-weight:600;font-size:16px;border-radius:8px;box-shadow:none;border-color:#1E1E1E;background:#FFFFFF}}
& .btn.p{{background:#E2662A;color:#1E1E1E;border-color:#1E1E1E}}
& .fab{{background:#E2662A;color:#1E1E1E;border-color:#1E1E1E;box-shadow:none!important}}
& .in{{border-radius:6px;background:#FFFFFF}}
& .chip{{font-family:'Fredoka';font-weight:500;background:#FFFFFF}} & .chip.on{{background:#2A5D9A;color:#FFFFFF}}
& .st{{border-radius:999px;font-family:'Fredoka';font-weight:600;letter-spacing:.04em}}
& .st.od{{background:#C8362E;border-color:#1E1E1E;color:#FFFFFF}}
& .nav{{border-top:2px solid #1E1E1E;background:#FFFFFF}} & .nav a{{font-family:'Fredoka';font-weight:500}}
& .nav a.on{{border-top-color:#E2662A}} & .nav a.on span.pill{{background:#E2662A;color:#1E1E1E;box-shadow:inset 0 0 0 2px #1E1E1E}}
& .av{{background:#2A5D9A;color:#FFFFFF;border-color:#1E1E1E;border-radius:50%;font-family:'Fredoka';font-weight:700}}
& .note{{font-family:'Comic Neue';font-weight:700;color:#1E1E1E;background:#FFFFFF;border:2px solid #1E1E1E;border-radius:18px;position:relative;margin-bottom:10px}}
& .note::before{{content:"";position:absolute;left:26px;bottom:-14px;width:20px;height:14px;background:#1E1E1E;clip-path:polygon(0 0,100% 0,0 100%)}}
& .note::after{{content:"";position:absolute;left:28px;bottom:-9px;width:14px;height:10px;background:#FFFFFF;clip-path:polygon(0 0,100% 0,0 100%)}}
& .timer{{background:#2A5D9A;color:#FFFFFF;border-color:#1E1E1E;border-radius:6px;box-shadow:none}}
& .timer .m{{font-family:'Nunito';font-weight:800}}
& .hb{{border-radius:999px}}
""")

# ------------------------------------------------------------------------------------------------ Dorfschmiede
WOOD = "repeating-linear-gradient(90deg,#6B4423 0 22px,#5E3B1E 22px 24px,#74502C 24px 46px,#5E3B1E 46px 48px)"
style("dorf", "Dorfschmiede", "Antique-village comics: parchment, carved stone letters, wood and rope, a smithy's warmth.", "Light (primary)",
      [("Ziegelrot", "#C8402E"), ("Waldgrün", "#2F5A2E"), ("Ocker", "#E0A030"), ("Steinblau", "#5A84B0"), ("Eichenbraun", "#6B4423"),
       ("Pergament", "#F4ECD8")],
      [("Headings", "Bevan (carved slab)"), ("Subtitles and hand notes", "Kalam"), ("Text and figures", "Kalam / system sans for tables")],
      ["Parchment ground, wooden header, rope dividers.", "Ziegelrot for actions; Waldgrün for OK and labels.",
       "Slab capitals for titles, handwriting for notes — not for figures.", "Panels with a brown frame and a soft shadow."],
      f"""& {{{tokens(bg="#F4ECD8", raised="#FBF6EA", sunk="#EBDDBA", ink="#3A2614", mut="#5C4630", sub="#6B5238", line="#D9C8A4",
                 ls="#6B4423", acc="#C8402E", link="#2F5A2E", onacc="#FBF6EA", sh="rgba(58,38,20,.35)", ok="#2F5A2E", warn="#8A5F10", bar="#6B4423",
                 on="#2F5A2E", onink="#FBF6EA", zeit="#5A84B0", greet="#2F5A2E", odb="#3A2614", tsub="#E9DCC0")};font-family:'Kalam',cursive;font-weight:400;font-size:17px;line-height:1.3}}
& .bar{{background:{WOOD};border-bottom:0;box-shadow:none;margin-bottom:12px;position:relative}}
& .bar::after{{content:"";position:absolute;left:0;right:0;bottom:-8px;height:8px;background:repeating-linear-gradient(60deg,#C9A46A 0 5px,#8A6A3A 5px 8px)}}
& .bar h1{{font-family:'Bevan',serif;font-size:21px;color:#F4ECD8;text-shadow:2px 2px 0 #3A2614}}
& .greet{{font-family:'Kalam',cursive!important;font-weight:700;font-size:24px!important}}
& .h2{{font-family:'Bevan',serif;font-size:20px!important}}
& .card{{border:3px solid #6B4423;border-radius:10px;box-shadow:3px 4px 0 rgba(58,38,20,.35)}}
& .odc{{background:#C8402E!important;color:#FBF6EA!important;border-color:#3A2614!important}}
& .lbl{{font-family:'Bevan',serif;font-weight:400;letter-spacing:.06em;font-size:11px}}
& .big{{font-family:'Bevan',serif;font-weight:400;font-size:20px}}
& .m,& .amt{{font-family:'Roboto Condensed',sans-serif;font-weight:700}}
& .btn{{font-family:'Kalam';font-weight:700;font-size:18px;border-radius:10px;border:3px solid #6B4423;box-shadow:2px 3px 0 rgba(58,38,20,.35)}}
& .btn.p{{background:#C8402E;color:#FBF6EA;border-color:#3A2614}}
& .fab{{background:#C8402E;color:#FBF6EA;border:3px solid #3A2614;box-shadow:0 0 0 4px #E0A030!important}}
& .in{{border:2px solid #6B4423;border-radius:8px;font-family:'Kalam'}}
& .chip{{font-family:'Kalam';font-weight:700;border-color:#6B4423}} & .chip.on{{background:#2F5A2E;color:#FBF6EA}}
& .st{{border-radius:6px;font-family:'Kalam';font-weight:700;letter-spacing:.02em;text-transform:none;font-size:13px}}
& .st.od{{background:#C8402E;border-color:#3A2614;color:#FBF6EA}}
& .nav{{border-top:3px solid #6B4423;background:#FBF6EA}} & .nav a{{font-family:'Kalam';font-weight:700;font-size:13px}}
& .nav a.on{{border-top-color:#C8402E}} & .nav a.on span.pill{{background:#E0A030;color:#3A2614}}
& .av{{background:#2F5A2E;color:#F4ECD8;border-color:#3A2614;border-radius:50%;font-family:'Bevan'}}
& .row{{border-bottom:2px dashed #D9C8A4;padding:8px 0}}
& .note{{border:2px dashed #6B4423;font-family:'Kalam'}}
& .timer{{background:#3A2614;border-color:#3A2614;border-radius:10px}}
& .hb{{border:2px solid #6B4423}}
""")

# ------------------------------------------------------------------------------------------------ Flutlicht
CUT = "clip-path:polygon(0 0,calc(100% - 14px) 0,100% 14px,100% 100%,14px 100%,0 calc(100% - 14px))"
style("flut", "Flutlicht", "Football video games under floodlights: stadium navy, cyan light, trophy gold, score figures.", "Dark (primary)",
      [("Flutlicht-Cyan", "#00D9F0"), ("Pokalgold", "#F3B61F"), ("Neon-Pink", "#FF2E88"), ("Stadion-Navy", "#0A1128"), ("Rasengrün", "#10B981"),
       ("Weiß", "#FFFFFF")],
      [("Headings", "Titillium Web Bold Italic"), ("Figures and tables", "Teko"), ("Text", "Titillium Web")],
      ["Panels with cut corners, like player cards.", "Cyan for actions; gold for highlights and labels; pink for overdue.",
       "Big figures in Teko like a scoreboard.", "Diagonal light streaks only in the top bar and on splash."],
      f"""& {{{tokens(bg="#0A1128", raised="#131D3B", sunk="#0E1630", ink="#FFFFFF", mut="#A9B6D6", sub="#A9B6D6", line="#24345E",
                 ls="#24345E", acc="#00D9F0", link="#F3B61F", onacc="#0A1128", sh="transparent", ok="#10B981", warn="#F3B61F", bar="#0A1128",
                 on="#00D9F0", onink="#0A1128", zeit="#10B981", greet="#F3B61F", odb="#FF2E88", tsub="#A9B6D6")};font-family:'Titillium Web',sans-serif;font-weight:400;font-size:16px}}
& .bar{{border-bottom:3px solid #00D9F0;box-shadow:none;margin-bottom:8px;background:linear-gradient(115deg,#0A1128 62%,#00D9F0 62.4%,#00D9F0 64%,#0A1128 64.4%,#0A1128 67%,#FF2E88 67.4%,#FF2E88 68.4%,#0A1128 68.8%)}}
& .bar h1{{font-family:'Titillium Web',sans-serif;font-weight:700;font-style:italic;text-transform:uppercase;font-size:22px;letter-spacing:.02em}}
& .greet{{font-family:'Titillium Web',sans-serif!important;font-weight:700;font-style:italic;font-size:20px!important;text-transform:uppercase}}
& .h2{{font-family:'Titillium Web',sans-serif;font-weight:700;font-style:italic;text-transform:uppercase;font-size:21px!important}}
& .card{{border:0;border-radius:0;box-shadow:none;background:linear-gradient(160deg,#18264D,#0E1630);{CUT};outline:0}}
& .kpi .card:first-child{{background:linear-gradient(160deg,#1C3566,#0E1630);box-shadow:inset 0 0 0 2px #00D9F0}}
& .odc{{background:linear-gradient(160deg,#FF2E88,#B0145C)!important;color:#FFFFFF!important}}
& .lbl{{font-family:'Titillium Web';font-weight:700;font-style:italic;letter-spacing:.1em;font-size:12px}}
& .big{{font-family:'Teko',sans-serif;font-weight:500;font-size:36px;line-height:.95}}
& .m,& .amt{{font-family:'Teko',sans-serif;font-weight:500;font-size:22px;line-height:1}}
& .btn{{font-family:'Titillium Web';font-weight:700;font-style:italic;text-transform:uppercase;letter-spacing:.04em;border-radius:0;border:2px solid #00D9F0;color:#00D9F0;background:transparent;box-shadow:none;{CUT.replace('14px', '10px')}}}
& .btn.p{{background:#00D9F0;color:#0A1128}}
& .fab{{border-radius:0;background:#F3B61F;color:#0A1128;border:0;box-shadow:none!important;clip-path:polygon(50% 0,100% 25%,100% 75%,50% 100%,0 75%,0 25%)}}
& .in{{border-radius:0;border:2px solid #24345E;background:#0E1630}}
& .chip{{border-radius:0;font-weight:700;font-style:italic;text-transform:uppercase;font-size:12px;background:transparent;transform:skewX(-10deg)}}
& .chip.on{{background:#F3B61F;color:#0A1128;border-color:#F3B61F}}
& .st{{border-radius:0;font-style:italic}} & .st.od{{background:#FF2E88;border-color:#FF2E88;color:#FFFFFF}}
& .nav{{border-top:2px solid #24345E;background:#0E1630}}
& .nav a{{font-weight:700;font-style:italic;text-transform:uppercase;font-size:11px}}
& .nav a.on{{border-top-color:#00D9F0;color:#FFFFFF}} & .nav a.on span.pill{{background:#00D9F0;color:#0A1128;border-radius:0;transform:skewX(-12deg)}}
& .av{{background:#0A1128;color:#F3B61F;border:2px solid #F3B61F;border-radius:0;font-family:'Titillium Web';font-weight:700;font-style:italic;clip-path:polygon(50% 0,100% 18%,100% 70%,50% 100%,0 70%,0 18%)}}
& .row{{border-bottom-color:#24345E}}
& .note{{border-color:#24345E}}
& .timer{{background:#0E1630;border:2px solid #10B981;border-radius:0}}
& .timer .m{{font-size:46px;color:#10B981}}
& .hb{{border-radius:0;border-color:#24345E;background:#0E1630;transform:skewX(-12deg)}}
""")

SCREENS = [("Start", M.s_start), ("Rechnungen", M.s_rechnungen), ("Neue Rechnung", M.s_neu), ("Zeiten & Projekte", M.s_zeiten)]

DOC_CSS = M.DOC_CSS + """
.sw2{display:flex;gap:6px;flex-wrap:wrap}.sw2 span{display:inline-flex;flex-direction:column;justify-content:flex-end;width:74px;height:46px;border:1.5px solid #22282B;border-radius:6px;padding:3px 5px;font-size:9px;line-height:1.15}
.sw2 b{font-size:9.5px}
"""


def phone(key, fnc, scale):
    w, h = (390 + 20) * scale, (844 + 20) * scale
    return (f'<div style="width:{w:.1f}px;height:{h:.1f}px;flex:none"><div class="sc" style="transform:scale({scale})">'
            f'<div class="shell" style="box-shadow:5px 5px 0 #22282B"><div class="ph {key}">{fnc()}</div></div></div></div>')


def lum(h):
    h = h.lstrip("#")
    c = [int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)]
    c = [x / 12.92 if x <= 0.03928 else ((x + 0.055) / 1.055) ** 2.4 for x in c]
    return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2]


def build():
    style_css = "\n".join(s["css"] for s in STYLES)
    pages, n = [], [0]

    def add(html, label):
        n[0] += 1
        pages.append(f'<section class="pg">{html}{M.footer(label, n[0]).replace("Drive-In screens", "style samples")}</section>')

    # cover: the Start screen in every style, small
    row = "".join(f'<div style="display:flex;flex-direction:column;align-items:center;gap:5px">{phone(s["key"], M.s_start, 0.3)}<b style="font-size:11px">{s["name"]}</b></div>' for s in STYLES)
    add(f"""<span class="no" style="font-size:26px">Style samples</span><h1 class="t" style="font-size:40px">Seven looks for Kontor</h1><div class="rs"></div>
<p class="lead">Four interface samples per style — the same four screens each time (Start, Rechnungen, Neue Rechnung, Zeiten &amp; Projekte), so the styles compare 1:1.
For the decision which looks the app offers as a hidden setting. <b>Nordlicht II stays the standard</b>; Drive-In is in its own document.</p>
<div style="display:flex;justify-content:space-between;margin-top:9mm">{row}</div>""", "Cover")

    for s in STYLES:
        sw = "".join(f'<span style="background:{h};color:{"#22282B" if lum(h) > 0.3 else "#FFFFFF"}"><b>{nm}</b>{h}</span>' for nm, h in s["palette"])
        fonts = " · ".join(f"<b>{f}</b> ({r})" for r, f in s["fonts"])
        rules = "".join(f"<li>{r}</li>" for r in s["rules"])
        phones = "".join(f'<div style="display:flex;flex-direction:column;align-items:center;gap:4px">{phone(s["key"], f, 0.555)}<b style="font-size:11px">{t}</b></div>' for t, f in SCREENS)
        add(f"""<div style="display:flex;gap:10mm;align-items:flex-start">
<div style="flex:1.05"><span class="kd">{s["theme"]}</span><h1 class="t" style="font-size:30px">{s["name"]}</h1><p class="lead" style="font-size:13px;color:#22282B;margin-top:3px">{s["idea"]}</p>
<p style="font-size:11.5px;margin:5px 0 0;color:#5E605C">{fonts}</p></div>
<div style="flex:1"><div class="sw2">{sw}</div></div>
<div style="flex:1"><ul style="margin:0;padding-left:16px;font-size:11.5px;line-height:1.35;display:flex;flex-direction:column;gap:2px">{rules}</ul></div></div>
<div style="display:flex;justify-content:space-between;margin-top:5mm">{phones}</div>""", s["name"])

    # assessment
    rows = [("Acid Rave", "Loud, very distinctive; monospace everywhere is tiring in long lists and widens German words.", "Space Mono 14 px is the floor; long customer names truncate sooner."),
            ("Neon Nights", "Atmospheric at night; the glow needs care in light mode (guide: flat there).", "Monoton only for the greeting; Rajdhani has small lowercase — keep body at 17 px."),
            ("Werk 17", "Fits trades (Handwerk) well; plates and terminal status read clearly.", "Rivets and stripes are decoration only — easy to build in Compose."),
            ("Atomzeit", "Friendly and warm; terminal figures are a nice signature.", "VT323 is a bitmap-style face: fine for figures at 20 px+, never for text."),
            ("Klare Linie", "The calmest of the seven; closest to Nordlicht in legibility.", "Speech-bubble hints are charming; keep them for hints only."),
            ("Dorfschmiede", "Most playful; strong theme for traditional trades.", "Handwriting (Kalam) as body text is the weakest point for legibility; figures stay in a plain face."),
            ("Flutlicht", "Dynamic and modern; score-style figures work well for totals.", "Cut corners and skewed chips cost a little more in Compose (custom shapes), still small.")]
    tr = "".join(f"<tr><td><b>{a}</b></td><td>{b}</td><td>{c}</td></tr>" for a, b, c in rows)
    add(f"""<h1 class="t">First read for the app</h1><div class="rs"></div>
<div class="box" style="padding:4px"><table class="tk" style="font-size:12.5px"><tr><th style="width:16%">Style</th><th>How it feels in use</th><th>Watch out</th></tr>{tr}</table></div>
<p style="font-size:12px;color:#5E605C;margin-top:8px">All seven reuse the same screens and components; only colours, fonts, corners, outlines and decoration change — the scope a hidden style setting would have.
Fonts of all seven together: about 3 MB as TTF, about 1 MB subset to Latin; Atomzeit, Werk 17 and Flutlicht share nothing with Nordlicht II.</p>""", "Assessment")

    html = (f'<!doctype html><html lang="de"><head><meta charset="utf-8"><title>Kontor style samples</title><style>{M.font_faces(lambda nm: "file://" + os.path.abspath(os.path.join(HERE, "..", "..", "website", "coors-software-drive-in", "assets", "fonts", nm + ".woff2")))}'
            f'{faces()}{DOC_CSS}{M.PHONE_CSS}{style_css}</style></head><body>{"".join(pages)}</body></html>')
    os.makedirs(OUT, exist_ok=True)
    open(os.path.join(OUT, "styles.html"), "w").write(html)
    for s in STYLES:
        for i, (t, f) in enumerate(SCREENS):
            open(os.path.join(OUT, f"_{s['key']}-{i}.html"), "w").write(
                f'<!doctype html><html><head><meta charset="utf-8"><style>{M.font_faces(lambda nm: "file://" + os.path.abspath(os.path.join(HERE, "..", "..", "website", "coors-software-drive-in", "assets", "fonts", nm + ".woff2")))}{faces()}body{{margin:0}}{M.PHONE_CSS}{style_css}</style></head><body><div class="ph {s["key"]}">{f()}</div></body></html>')
    return len(pages)


if __name__ == "__main__":
    print(build(), "pages")
