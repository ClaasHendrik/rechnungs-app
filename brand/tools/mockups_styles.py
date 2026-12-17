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
    # round 2
    ("Cinzel", "400 900", "Cinzel-VF.ttf"), ("Cinzel Decorative", "700", "CinzelDecorative-Bold.ttf"), ("Jost", "100 900", "Jost-VF.ttf"),
    ("Alfa Slab One", "400", "AlfaSlabOne-Regular.ttf"), ("Special Elite", "400", "SpecialElite-Regular.ttf"),
    ("Luckiest Guy", "400", "LuckiestGuy-Regular.ttf"), ("Lilita One", "400", "LilitaOne-Regular.ttf"),
    ("Patrick Hand", "400", "PatrickHand-Regular.ttf"), ("Passion One", "400", "PassionOne-Regular.ttf"),
    ("Passion One", "700", "PassionOne-Bold.ttf"), ("Exo 2", "100 900", "Exo2-Italic-VF.ttf", "italic"),
    ("Alegreya Sans", "400", "AlegreyaSans-Regular.ttf"), ("Alegreya Sans", "700", "AlegreyaSans-Bold.ttf"),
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


def style(key, name, idea, theme, palette, fonts, rules, css, rnd=1):
    STYLES.append(dict(key=key, name=name, idea=idea, theme=theme, palette=palette, fonts=fonts, rules=rules,
                       css=css.replace("&", f".ph.{key}"), rnd=rnd))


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

# ======================================================================================== ROUND 2 (16.12.2026)
# From Claas' seven poster sheets. Four of them were the sources of round-1 styles (Asterix → Dorfschmiede,
# Tintin → Klare Linie, Fallout → Atomzeit, FIFA → Flutlicht); their round-2 versions stay closer to the poster.
# Own names and own artwork only: no characters, logos or marks of the franchises the posters quote.

# ------------------------------------------------------------------------------------------------ Nordlicht Noir
style("noir", "Nordlicht Noir", "Nordlicht II in a dinner jacket: tuxedo black, bond gold, art-deco hairlines — the luxury spy-film mood.", "Dark (primary)",
      [("Tuxedo Black", "#0A0A0A"), ("Gold", "#D4AF37"), ("Midnight Navy", "#0B1D33"), ("Gunmetal", "#4A525A"), ("Bullion Bronze", "#8C7853"),
       ("Ice White", "#F9F9FB")],
      [("Headings and figures", "Cinzel (capitals)"), ("Text", "Jost")],
      ["Gold is for lines, labels and the one main action — never a large area.", "Double hairlines (gold + bronze) instead of shadows.",
       "Capitals with wide letter-spacing for headings; text stays sentence case.", "Midnight Navy for the running timer and the focus card."],
      f"""& {{{tokens(bg="#0A0A0A", raised="#121418", sunk="#1A1D22", ink="#F9F9FB", mut="#A9AEB4", sub="#A9AEB4", line="#262A30",
                 ls="#4A525A", acc="#D4AF37", link="#D4AF37", onacc="#0A0A0A", sh="transparent", ok="#8FC9A2", warn="#D4AF37", bar="#0A0A0A",
                 on="#D4AF37", onink="#0A0A0A", zeit="#6F93C7", greet="#D4AF37", odb="#D4AF37", tsub="#A9AEB4")};font-family:'Jost',sans-serif;font-weight:400;font-size:16px}}
& .bar{{border-bottom:1px solid #D4AF37;box-shadow:0 3px 0 #0A0A0A,0 4px 0 #8C7853;margin-bottom:10px}}
& .bar h1{{font-family:'Cinzel',serif;font-weight:700;letter-spacing:.14em;text-transform:uppercase;font-size:19px;color:#D4AF37}}
& .greet{{font-family:'Cinzel',serif!important;font-weight:600;font-size:15px!important;letter-spacing:.22em;text-transform:uppercase}}
& .h2{{font-family:'Cinzel',serif;font-weight:700;letter-spacing:.06em;font-size:21px!important}}
& .card{{border:1px solid #8C7853;border-radius:2px;box-shadow:0 0 0 3px #0A0A0A,0 0 0 4px #2E2A20!important;background:#121418}}
& .kpi .card:first-child{{background:#0B1D33;border-color:#D4AF37}}
& .odc{{background:#121418!important;color:#F9F9FB!important;border:1px solid #D4AF37!important;box-shadow:inset 0 0 0 3px #121418,inset 0 0 0 4px #D4AF37,0 0 0 3px #0A0A0A!important}}
& .odc .lbl{{color:#D4AF37!important}}
& .lbl{{font-family:'Jost';font-weight:500;letter-spacing:.24em;font-size:11px;color:#D4AF37}}
& .big{{font-family:'Cinzel',serif;font-weight:600;font-size:21px;letter-spacing:.02em}}
& .m,& .amt{{font-family:'Jost',sans-serif;font-weight:500;font-variant-numeric:tabular-nums}}
& .btn{{font-family:'Cinzel',serif;font-weight:700;letter-spacing:.1em;text-transform:uppercase;font-size:13px;border-radius:2px;border:1px solid #D4AF37;color:#D4AF37;background:transparent;box-shadow:none}}
& .btn.p{{background:linear-gradient(180deg,#EBCB66,#D4AF37 45%,#A8862A);color:#0A0A0A;border-color:#EBCB66;box-shadow:0 0 0 3px #0A0A0A,0 0 0 4px #8C7853}}
& .fab{{background:radial-gradient(circle at 35% 30%,#F0D474,#D4AF37 45%,#9A7A22);color:#0A0A0A;border:1px solid #F0D474;box-shadow:0 0 0 4px #0A0A0A,0 0 0 5px #8C7853!important}}
& .in{{border:0;border-bottom:1px solid #8C7853;border-radius:0;background:transparent;padding-left:2px}}
& .chip{{border:1px solid #4A525A;border-radius:2px;background:transparent;font-weight:500;letter-spacing:.06em}}
& .chip.on{{background:transparent;color:#D4AF37;border-color:#D4AF37}}
& .st{{border-radius:2px;border-width:1px;letter-spacing:.16em;font-weight:500}} & .st.od{{background:#D4AF37;color:#0A0A0A;border-color:#D4AF37}}
& .row{{border-bottom-color:#262A30}}
& .nav{{background:#0A0A0A;border-top:1px solid #8C7853}} & .nav a{{font-size:11px;letter-spacing:.12em;text-transform:uppercase;font-weight:500}}
& .nav a.on{{border-top-color:#D4AF37;color:#D4AF37}} & .nav a.on span.pill{{background:transparent;color:#D4AF37;box-shadow:inset 0 0 0 1px #D4AF37;border-radius:2px}}
& .note{{border:1px solid #262A30;border-left:2px solid #D4AF37;border-radius:0}}
& .timer{{background:#0B1D33;border:1px solid #D4AF37;border-radius:2px;box-shadow:0 0 0 3px #0A0A0A,0 0 0 4px #8C7853}}
& .timer .m{{font-family:'Cinzel',serif;font-weight:600;color:#D4AF37}}
& .hb{{height:6px;border:0;border-radius:0;background:#262A30}} & .hb i{{background:#D4AF37}}
""", rnd=2)

# ------------------------------------------------------------------------------------------------ Arkana
style("arka", "Arkana", "High-fantasy game menu: star-night blue, crystal light, violet magic in gilded frames.", "Dark (primary)",
      [("Sternennacht", "#0E1024"), ("Nachtblau", "#191C3A"), ("Kristallblau", "#6EC6FF"), ("Magieviolett", "#7B3FF2"), ("Blattgold", "#D9B25A"),
       ("Mondweiß", "#F3F0FF")],
      [("Headings", "Cinzel Decorative"), ("Text and figures", "Alegreya Sans")],
      ["Every panel has a gold frame with a crystal gem on top — the gem is the one ornament.", "Violet for actions, crystal blue for links and time.",
       "Gold gradient only on headings, never on body text.", "Faint stars in the background; no animation in the app."],
      f"""& {{{tokens(bg="#0E1024", raised="#191C3A", sunk="#12142C", ink="#F3F0FF", mut="#B9B4D9", sub="#B9B4D9", line="#34306A",
                 ls="#6B5A2E", acc="#7B3FF2", link="#6EC6FF", onacc="#FFFFFF", sh="transparent", ok="#7BE0A6", warn="#E8C46A", bar="#0E1024",
                 on="#7B3FF2", onink="#FFFFFF", zeit="#6EC6FF", greet="#6EC6FF", odb="#D9B25A", tsub="#B9B4D9")};font-family:'Alegreya Sans',sans-serif;font-size:17px;
   background:radial-gradient(1.2px 1.2px at 20% 30%,#fff8,transparent),radial-gradient(1px 1px at 70% 12%,#fff9,transparent),radial-gradient(1.4px 1.4px at 85% 60%,#cfe9ff99,transparent),radial-gradient(1px 1px at 35% 80%,#fff7,transparent),radial-gradient(1.2px 1.2px at 55% 45%,#e8d9ff88,transparent),#0E1024}}
& .bar{{background:linear-gradient(180deg,#221C52,#0E1024);border-bottom:2px solid #D9B25A;box-shadow:0 3px 0 #0E1024,0 4px 0 #6B5A2E;margin-bottom:12px}}
& .bar h1,& .h2{{font-family:'Cinzel Decorative',serif;font-weight:700;background:linear-gradient(180deg,#FFF1C4,#D9B25A 55%,#A87F2E);-webkit-background-clip:text;background-clip:text;color:transparent}}
& .bar h1{{font-size:20px}} & .h2{{font-size:20px!important}}
& .greet{{font-family:'Cinzel Decorative',serif!important;font-size:17px!important;text-shadow:0 0 10px #6EC6FF88}}
& .card{{position:relative;background:linear-gradient(180deg,#1E2148,#15183A);border:2px solid #C9A24D;border-radius:6px;box-shadow:inset 0 0 18px #7B3FF233,0 0 0 1px #0E1024,0 0 0 2px #5A4A20!important}}
& .card::before{{content:"";position:absolute;top:-6px;left:50%;width:9px;height:9px;transform:translateX(-50%) rotate(45deg);background:#6EC6FF;border:1.5px solid #E8CB7A;box-shadow:0 0 6px #6EC6FF}}
& .odc{{background:linear-gradient(180deg,#8D4BFF,#5A23C2)!important;color:#FFFFFF!important}}
& .odc::before{{background:#FF7FD0!important;box-shadow:0 0 6px #FF7FD0!important}}
& .lbl{{font-family:'Alegreya Sans';font-weight:700;letter-spacing:.16em;font-size:12px;color:#E8C46A}}
& .big{{font-family:'Alegreya Sans';font-weight:700;font-size:23px}}
& .m,& .amt{{font-family:'Alegreya Sans';font-weight:700;font-variant-numeric:tabular-nums}}
& .btn{{font-family:'Cinzel',serif;font-weight:700;letter-spacing:.06em;border-radius:6px;border:2px solid #C9A24D;color:#F3F0FF;background:#191C3A;box-shadow:none}}
& .btn.p{{background:linear-gradient(180deg,#9A5CFF,#6A2FD6);color:#FFFFFF;border-color:#E8CB7A;box-shadow:0 0 14px #7B3FF288}}
& .fab{{border-radius:0;width:64px;height:64px;background:linear-gradient(135deg,#B48CFF,#6A2FD6);color:#FFFFFF;border:0;box-shadow:none!important;clip-path:polygon(50% 0,100% 50%,50% 100%,0 50%)}}
& .in{{border:2px solid #4A3E7A;border-radius:6px;background:#12142C}}
& .chip{{border:1.5px solid #C9A24D;border-radius:6px;background:#191C3A;color:#F3F0FF}} & .chip.on{{background:#7B3FF2;border-color:#E8CB7A}}
& .st{{border-radius:6px}} & .st.od{{background:#FF7FD0;border-color:#FF7FD0;color:#2A0F3E}}
& .row{{border-bottom-color:#34306A}}
& .nav{{background:#12142C;border-top:2px solid #C9A24D}}
& .nav a.on{{border-top-color:#6EC6FF;color:#F3F0FF}} & .nav a.on span.pill{{background:#7B3FF2;color:#FFFFFF;box-shadow:0 0 0 1.5px #E8CB7A,0 0 10px #7B3FF2}}
& .note{{border:1.5px solid #4A3E7A;border-radius:6px}}
& .timer{{background:#12142C;border:2px solid #6EC6FF;border-radius:6px;box-shadow:0 0 16px #6EC6FF55}}
& .timer .m{{color:#6EC6FF;text-shadow:0 0 8px #6EC6FF88}}
& .hb{{border:1.5px solid #C9A24D;background:#12142C}} & .hb i{{background:linear-gradient(90deg,#6EC6FF,#B48CFF)}}
""", rnd=2)

# ------------------------------------------------------------------------------------------------ Expedition
style("expe", "Expedition", "1930s adventure films: field-journal paper, leather straps, brass, rubber stamps and a wax seal.", "Light (primary)",
      [("Abenteuergold", "#E5A224"), ("Gebranntes Orange", "#B85817"), ("Fedorabraun", "#4E3622"), ("Khaki", "#D2B48C"), ("Expeditionsrot", "#882516"),
       ("Messing", "#A4803E")],
      [("Headings", "Alfa Slab One, slanted, gold-to-orange"), ("Labels and stamps", "Special Elite (typewriter)"), ("Text", "Alegreya Sans")],
      ["Top bar and navigation are leather straps with stitching.", "Status chips look like rubber stamps; overdue sits slightly askew.",
       "The add button is a red wax seal.", "Gold title type only on the leather bar — on paper headings are dark brown."],
      f"""& {{{tokens(bg="#F1E6CF", raised="#FAF3E3", sunk="#E8D9B8", ink="#3B2A1A", mut="#6B5A45", sub="#6B5A45", line="#D6C29C",
                 ls="#5A3E22", acc="#B85817", link="#882516", onacc="#FFFFFF", sh="#5A3E2240", ok="#4F6B2A", warn="#9A5A12", bar="#6B4423",
                 on="#4E3622", onink="#F1E6CF", zeit="#A4803E", greet="#882516", odb="#5A3E22", tsub="#E8D9B8")};font-family:'Alegreya Sans',sans-serif;font-size:17px}}
& .bar{{background:linear-gradient(180deg,#7A4E2A,#5E3C1E);border-bottom:3px solid #3B2A1A;box-shadow:inset 0 0 0 5px #6B4423,inset 0 0 0 6.5px #E8C990;margin-bottom:10px}}
& .bar h1{{font-family:'Alfa Slab One',serif;font-size:22px;transform:skewX(-8deg);transform-origin:left;background:linear-gradient(180deg,#FFE27A,#E5A224 50%,#C7621A);-webkit-background-clip:text;background-clip:text;color:transparent;filter:drop-shadow(1.5px 1.5px 0 #2A1A0E)}}
& .greet{{font-family:'Special Elite',monospace!important;font-size:17px!important}}
& .h2{{font-family:'Alfa Slab One',serif;font-size:21px!important;color:#4E3622}}
& .card{{border:2px solid #5A3E22;border-radius:3px;box-shadow:3px 3px 0 #5A3E2240;background:#FAF3E3}}
& .kpi .card:first-child{{background:linear-gradient(160deg,#D8BD78,#B8954A);border-color:#6B4D1E;box-shadow:inset 0 0 0 3px #E9D49A,3px 3px 0 #5A3E2240}}
& .kpi .card:first-child .lbl{{color:#3B2A1A}}
& .odc{{background:#882516!important;color:#FBEEDC!important;border-color:#3B2A1A!important}}
& .lbl{{font-family:'Special Elite',monospace;letter-spacing:.06em;font-size:13px;color:#882516}}
& .big{{font-family:'Alfa Slab One',serif;font-size:21px;font-weight:400}}
& .m,& .amt{{font-family:'Special Elite',monospace;font-weight:400}}
& .btn{{font-family:'Alfa Slab One',serif;font-weight:400;font-size:15px;border-radius:3px;border:2px solid #5A3E22;box-shadow:3px 3px 0 #5A3E2240;background:#FAF3E3}}
& .btn.p{{background:linear-gradient(180deg,#D06A22,#A84C12);color:#FFFFFF;border-color:#3B2A1A}}
& .fab{{background:radial-gradient(circle at 40% 35%,#B23A22,#882516 60%,#5E180D);color:#F6D9B0;border:0;box-shadow:0 0 0 3px #6E1B10,2px 4px 0 3px #5A3E2240!important;border-radius:46% 54% 50% 50% / 52% 46% 54% 48%}}
& .in{{border:0;border-bottom:2px solid #5A3E22;border-radius:0;background:transparent;font-family:'Special Elite',monospace}}
& .chip{{border:2px solid #5A3E22;border-radius:3px;background:#FAF3E3;font-family:'Special Elite',monospace;font-weight:400}}
& .chip.on{{background:#4E3622;color:#F1E6CF}}
& .st{{font-family:'Special Elite',monospace;font-weight:400;border-style:double;border-width:3px;border-radius:3px;padding:1px 6px;letter-spacing:.1em}}
& .st.od{{background:transparent;color:#882516;border-color:#882516;transform:rotate(-4deg)}}
& .row{{border-bottom:1px dashed #B8A27A}}
& .nav{{background:linear-gradient(180deg,#6B4423,#4E3018);border-top:3px solid #3B2A1A;box-shadow:inset 0 5px 0 -0px #6B4423,inset 0 6.5px 0 0 #E8C990}}
& .nav a{{color:#E8D9B8}} & .nav a.on{{color:#FFE27A;border-top-color:transparent}} & .nav a.on span.pill{{background:#E5A224;color:#3B2A1A;box-shadow:inset 0 0 0 2px #3B2A1A}}
& .note{{border:2px dashed #A4803E;border-radius:3px;font-family:'Special Elite',monospace;color:#4E3622}}
& .timer{{background:#3B2A1A;border:3px solid #A4803E;border-radius:40px 12px 12px 40px;box-shadow:inset 0 0 0 2px #E9D49A,3px 3px 0 #5A3E2240}}
& .timer .m{{font-family:'Alfa Slab One',serif;color:#E5A224}}
& .hb{{border:2px solid #5A3E22;background:#E8D9B8}} & .hb i{{background:repeating-linear-gradient(90deg,#A4803E 0 10px,#8A6A30 10px 12px)}}
""", rnd=2)

# ------------------------------------------------------------------------------------------------ Menhir
style("menh", "Menhir", "Antique-village comic, closer to the poster than Dorfschmiede: carved stone plates, braided rope, speech bubbles, red shields.", "Light (primary)",
      [("Gallierrot", "#D62828"), ("Waldgrün", "#1E5128"), ("Römerocker", "#E89B24"), ("Menhirblau", "#4682B4"), ("Holzbraun", "#6B4423"),
       ("Pergament", "#F4ECD8"), ("Stein", "#B5B0A6")],
      [("Headings and buttons", "Luckiest Guy"), ("Text", "Comic Neue Bold"), ("Figures", "Roboto Condensed")],
      ["Headings sit on carved stone plates; text stays on parchment.", "A braided rope runs under the top bar.",
       "Hints are speech bubbles; the add button is a round shield.", "Red only for the main action and overdue."],
      f"""& {{{tokens(bg="#F4ECD8", raised="#FBF6EA", sunk="#EADFC6", ink="#2A1A0E", mut="#5E4A36", sub="#5E4A36", line="#D9C8A4",
                 ls="#6B4423", acc="#D62828", link="#1E5128", onacc="#FFFFFF", sh="#2A1A0E", ok="#1E5128", warn="#9A5E0E", bar="#A8A39A",
                 on="#1E5128", onink="#FFFFFF", zeit="#4682B4", greet="#1E5128", odb="#2A1A0E", tsub="#EADFC6")};font-family:'Comic Neue',sans-serif;font-weight:700;font-size:16px}}
& .bar{{background:linear-gradient(180deg,#D3CEC4,#A8A39A);color:#2A1A0E;border:3px solid #6B6760;border-radius:0 0 14px 14px;box-shadow:none;margin:0 6px 18px;position:relative}}
& .bar::after{{content:"";position:absolute;left:-6px;right:-6px;bottom:-15px;height:9px;background:repeating-linear-gradient(60deg,#8A6A3A 0 4px,#C9A46A 4px 8px,#6B4423 8px 9px);border-top:1.5px solid #6B4423;border-bottom:1.5px solid #6B4423}}
& .bar h1{{font-family:'Luckiest Guy',sans-serif;font-size:23px;letter-spacing:.04em;color:#45413A;text-shadow:-1px -1px 0 #6E6A62,1.5px 1.5px 0 #ECE9E2}}
& .greet{{font-family:'Luckiest Guy',sans-serif!important;font-size:20px!important;letter-spacing:.03em}}
& .h2{{font-family:'Luckiest Guy',sans-serif;font-size:21px!important;letter-spacing:.03em}}
& .card{{border:3px solid #6B4423;border-radius:14px 9px 13px 8px;box-shadow:3px 3px 0 #2A1A0E}}
& .kpi .card:first-child{{background:linear-gradient(180deg,#E3DFD6,#C4BFB5);border-color:#6B6760}}
& .odc{{background:#D62828!important;color:#FFFFFF!important}}
& .lbl{{font-family:'Luckiest Guy';letter-spacing:.08em;font-size:13px;font-weight:400}}
& .big,& .m,& .amt{{font-family:'Roboto Condensed',sans-serif;font-weight:700}} & .big{{font-size:23px}}
& .btn{{font-family:'Luckiest Guy',sans-serif;font-weight:400;letter-spacing:.05em;font-size:15px;border:3px solid #6B6760;border-radius:12px;background:linear-gradient(180deg,#E3DFD6,#C4BFB5);color:#2A1A0E;box-shadow:3px 3px 0 #2A1A0E}}
& .btn.p{{background:#D62828;color:#FFFFFF;border-color:#2A1A0E;font-size:19px}}
& .fab{{background:radial-gradient(circle,#D62828 0 38%,#E89B24 39% 45%,#8A5A2E 46%);color:#FFFFFF;border:3px solid #2A1A0E;box-shadow:3px 3px 0 #2A1A0E!important}}
& .in{{border:3px solid #6B4423;border-radius:10px 7px 10px 6px}}
& .chip{{font-family:'Luckiest Guy';font-weight:400;letter-spacing:.05em;border:2.5px solid #6B4423;background:#FBF6EA}}
& .chip.on{{background:#1E5128;color:#FFFFFF;border-color:#2A1A0E}}
& .st{{font-family:'Comic Neue';border-radius:8px;letter-spacing:.04em;text-transform:none;font-size:13px}}
& .st.od{{background:#D62828;border-color:#2A1A0E;color:#FFFFFF}}
& .row{{border-bottom:2px solid #E3D6B8;padding:8px 0}}
& .nav{{background:repeating-linear-gradient(90deg,#7A5030 0 76px,#6B4423 76px 78px);border-top:3px solid #2A1A0E}}
& .nav a{{color:#F4ECD8;font-family:'Comic Neue'}} & .nav a.on{{color:#FFFFFF;border-top-color:#D62828}} & .nav a.on span.pill{{background:#E89B24;color:#2A1A0E;box-shadow:inset 0 0 0 2px #2A1A0E}}
& .note{{background:#FFFFFF;color:#2A1A0E;border:3px solid #2A1A0E;border-radius:22px;position:relative;margin-bottom:12px}}
& .note::before{{content:"";position:absolute;left:30px;bottom:-16px;width:22px;height:16px;background:#2A1A0E;clip-path:polygon(0 0,100% 0,10% 100%)}}
& .note::after{{content:"";position:absolute;left:33px;bottom:-10px;width:15px;height:11px;background:#FFFFFF;clip-path:polygon(0 0,100% 0,10% 100%)}}
& .timer{{background:linear-gradient(180deg,#5E8FBF,#4682B4);border:3px solid #2A1A0E;border-radius:14px 9px 13px 8px;box-shadow:3px 3px 0 #2A1A0E}}
& .timer .m{{font-family:'Luckiest Guy';letter-spacing:.04em}}
& .hb{{border:2.5px solid #6B4423}}
""", rnd=2)

# ------------------------------------------------------------------------------------------------ Ligne Claire
style("lign", "Ligne Claire", "Clear-line comic album, closer to the poster than Klare Linie: square panels, ribbon banners, narration boxes.", "Light (primary)",
      [("Abenteuerorange", "#E65C00"), ("Albumblau", "#1E6091"), ("Albumcreme", "#F5F2EB"), ("Khaki", "#D4A373"), ("Altrot", "#C1121F"),
       ("Salbeigrün", "#4F772D")],
      [("Headings", "Lilita One"), ("Narration boxes", "Patrick Hand"), ("Text and figures", "Nunito")],
      ["Square panels with a 2 px black line and a white gutter — like a comic page.", "Section labels as khaki ribbon banners.",
       "Hints in yellow narration boxes (not speech bubbles).", "Orange only for headings; actions are album blue."],
      f"""& {{{tokens(bg="#F5F2EB", raised="#FFFFFF", sunk="#ECE6D8", ink="#1A1A1A", mut="#4E4A42", sub="#4E4A42", line="#D9D2C2",
                 ls="#1A1A1A", acc="#1E6091", link="#1E6091", onacc="#FFFFFF", sh="transparent", ok="#4F772D", warn="#A04A00", bar="#F5F2EB",
                 on="#1E6091", onink="#FFFFFF", zeit="#4F772D", greet="#1E6091", odb="#1A1A1A", tsub="#D9E6D0")};font-family:'Nunito',sans-serif;font-weight:600;font-size:16px}}
& .bar{{color:#1A1A1A;border-bottom:2px solid #1A1A1A;box-shadow:0 4px 0 #F5F2EB,0 5px 0 #1A1A1A;margin-bottom:10px}}
& .bar h1{{font-family:'Lilita One',sans-serif;font-size:25px;color:#E65C00;letter-spacing:.01em}}
& .greet{{font-family:'Patrick Hand',cursive!important;font-size:21px!important}}
& .h2{{font-family:'Lilita One',sans-serif;font-size:22px!important;color:#1A1A1A}}
& .card{{border:2px solid #1A1A1A;border-radius:0;box-shadow:0 0 0 4px #FFFFFF,0 0 0 5px #1A1A1A00}}
& .kpi{{gap:8px}} & .kpi .card:first-child{{background:#FFF7E6}}
& .odc{{background:#C1121F!important;color:#FFFFFF!important}}
& .lbl{{display:inline-block;align-self:flex-start;background:#D4A373;color:#1A1A1A;border:1.5px solid #1A1A1A;padding:1px 12px;letter-spacing:.08em;font-size:11px;clip-path:polygon(0 0,100% 0,94% 50%,100% 100%,0 100%,6% 50%)}}
& .odc .lbl{{background:#FFFFFF;color:#C1121F!important}}
& .big{{font-family:'Nunito';font-weight:900;font-size:22px}}
& .m,& .amt{{font-family:'Nunito';font-weight:800;font-variant-numeric:tabular-nums}}
& .btn{{font-family:'Lilita One';font-weight:400;font-size:16px;letter-spacing:.02em;border-radius:0;border:2px solid #1A1A1A;box-shadow:none;background:#FFFFFF}}
& .btn.p{{background:#1E6091;color:#FFFFFF}}
& .fab{{border-radius:0;background:#1E6091;color:#FFFFFF;border:2px solid #1A1A1A;box-shadow:4px 4px 0 #E65C00!important}}
& .in{{border:2px solid #1A1A1A;border-radius:0;background:#FFFFFF}}
& .chip{{border-radius:0;border-width:2px;font-weight:800;background:#FFFFFF}} & .chip.on{{background:#1E6091;color:#FFFFFF}}
& .st{{border-radius:0;font-weight:800}} & .st.od{{background:#C1121F;border-color:#1A1A1A;color:#FFFFFF}}
& .row{{border-bottom:1.5px solid #1A1A1A22}}
& .nav{{background:#F5F2EB;border-top:2px solid #1A1A1A}} & .nav a{{font-weight:800}}
& .nav a.on{{border-top-color:#E65C00;color:#1A1A1A}} & .nav a.on span.pill{{background:transparent;color:#E65C00}}
& .note{{background:#FFF3C4;color:#1A1A1A;border:2px solid #1A1A1A;border-radius:0;font-family:'Patrick Hand',cursive;font-size:16px;line-height:1.25}}
& .timer{{background:#4F772D;color:#FFFFFF;border:2px solid #1A1A1A;border-radius:0;box-shadow:none}}
& .timer .m{{font-family:'Lilita One';font-weight:400}}
& .hb{{border-radius:0;border:2px solid #1A1A1A;background:#FFFFFF}}
""", rnd=2)

# ------------------------------------------------------------------------------------------------ Schutzraum
style("schu", "Schutzraum", "1950s shelter optimism, closer to the poster than Atomzeit: steel-framed green plates, jumpsuit blue and yellow, cog badges, a phosphor terminal.", "Light (primary)",
      [("Schutzraumblau", "#004B87"), ("Atomgelb", "#FFD100"), ("Rostrot", "#BE3A14"), ("Bernstein", "#FF8000"), ("Phosphorgrün", "#4AF626"),
       ("Korrodierter Stahl", "#4A525A"), ("Tafelgrün", "#1F4A3A")],
      [("Headings", "Passion One, slanted"), ("Text", "Saira Condensed"), ("Terminal and figures", "Share Tech Mono")],
      ["The top bar is a green plate in a riveted steel frame.", "Section labels are small steel plates.",
       "Main actions: jumpsuit blue with a yellow stripe.", "Running time on a phosphor terminal; the add button is a cog."],
      f"""& {{{tokens(bg="#EDE6D3", raised="#F8F3E6", sunk="#E2D9C2", ink="#1B2430", mut="#4A525A", sub="#4A525A", line="#CFC5AC",
                 ls="#4A525A", acc="#004B87", link="#004B87", onacc="#FFD100", sh="#1B243033", ok="#2E7A2E", warn="#9A4A00", bar="#1F4A3A",
                 on="#004B87", onink="#FFD100", zeit="#004B87", greet="#BE3A14", odb="#1B2430", tsub="#9FE7A0")};font-family:'Saira Condensed',sans-serif;font-weight:500;font-size:17px}}
& .bar{{background:radial-gradient(ellipse at 50% 30%,#2A5E4A,#1F4A3A 70%);border:5px solid #8A9098;border-top-width:0;box-shadow:inset 0 0 0 1px #3A6A56,0 3px 0 #4A525A;margin-bottom:12px;
   background-image:radial-gradient(circle at 6px 50%,#C9CED4 0 2px,transparent 2.6px),radial-gradient(circle at calc(100% - 6px) 50%,#C9CED4 0 2px,transparent 2.6px),radial-gradient(ellipse at 50% 30%,#2A5E4A,#1F4A3A 70%)}}
& .bar h1{{font-family:'Passion One',sans-serif;font-weight:700;font-size:27px;letter-spacing:.02em;color:#FFD100;transform:skewX(-10deg);transform-origin:left;text-shadow:2px 2px 0 #0E2A20}}
& .greet{{font-family:'Passion One',sans-serif!important;font-weight:700;font-size:21px!important}}
& .h2{{font-family:'Passion One',sans-serif;font-weight:700;font-size:23px!important;color:#004B87}}
& .card{{border:3px solid #4A525A;border-radius:8px;box-shadow:inset 0 0 0 1px #FFFFFF,3px 3px 0 #1B243033}}
& .kpi .card:first-child{{border-color:#004B87;box-shadow:inset 0 -5px 0 #FFD100,3px 3px 0 #1B243033}}
& .odc{{background:#BE3A14!important;color:#FFFFFF!important}}
& .lbl{{display:inline-block;align-self:flex-start;background:linear-gradient(180deg,#6A737C,#4A525A);color:#FFFFFF;padding:1px 8px;border-radius:3px;letter-spacing:.1em;font-size:11px}}
& .odc .lbl{{background:#FFD100;color:#1B2430!important}}
& .big{{font-family:'Share Tech Mono',monospace;font-size:22px}}
& .m,& .amt{{font-family:'Share Tech Mono',monospace}}
& .btn{{font-family:'Passion One';font-weight:400;font-size:18px;letter-spacing:.03em;border:3px solid #4A525A;border-radius:8px;box-shadow:3px 3px 0 #1B243033}}
& .btn.p{{background:#004B87;color:#FFD100;border-color:#002E54;box-shadow:inset 0 -5px 0 #FFD100,3px 3px 0 #1B243033}}
& .fab{{background:#004B87;color:#FFD100;border:3px solid #FFD100;outline:7px dotted #004B87;outline-offset:-1px;box-shadow:none!important}}
& .in{{border:3px solid #4A525A;border-radius:6px;background:#F8F3E6}}
& .chip{{font-family:'Saira Condensed';font-weight:700;text-transform:uppercase;letter-spacing:.06em;border:2.5px solid #4A525A;border-radius:6px;font-size:13px}}
& .chip.on{{background:#004B87;color:#FFD100;border-color:#002E54}}
& .st{{border-radius:4px;font-family:'Saira Condensed';font-weight:700}} & .st.od{{background:#BE3A14;border-color:#BE3A14;color:#FFFFFF}}
& .row{{border-bottom:2px solid #E2D9C2;padding:8px 0}}
& .nav{{background:#004B87;border-top:4px solid #FFD100}} & .nav a{{color:#BFD4EA;font-weight:700;text-transform:uppercase;font-size:11px;letter-spacing:.06em}}
& .nav a.on{{color:#FFD100;border-top-color:transparent}} & .nav a.on span.pill{{background:#FFD100;color:#004B87}}
& .note{{border:2px dashed #4A525A;border-radius:6px}}
& .timer{{background:#0E2A1A;color:#9FE7A0;border:5px solid #8A9098;border-radius:14px;box-shadow:inset 0 0 18px #4AF62633,3px 3px 0 #1B243033;background-image:repeating-linear-gradient(0deg,#ffffff08 0 2px,transparent 2px 4px)}}
& .timer .m{{font-family:'Share Tech Mono',monospace;color:#4AF626;text-shadow:0 0 8px #4AF62699}}
& .timer .ib{{background:#1F4A3A!important;border-color:#4AF626!important;color:#4AF626!important}}
& .hb{{border:2.5px solid #4A525A}} & .hb i{{background:repeating-linear-gradient(-45deg,#FFD100 0 8px,#E5BB00 8px 16px)}}
""", rnd=2)

# ------------------------------------------------------------------------------------------------ Anstoß
style("anst", "Anstoß", "Football game menus, closer to the poster than Flutlicht: gold trophy type, neon-edged glass panels, a gold player card.", "Dark (primary)",
      [("Pitch-Cyan", "#00E5FF"), ("Pokalgold", "#F3B61F"), ("Neon-Pink", "#FF007A"), ("Stadion-Navy", "#0A1126"), ("Rasengrün", "#10B981"),
       ("Flutlichtweiß", "#FFFFFF")],
      [("Headings", "Exo 2 Black Italic, gold"), ("Figures", "Teko"), ("Text", "Titillium Web")],
      ["Panels are glass with a cyan-to-pink edge.", "The most important figure sits on a gold player card.",
       "Gold metallic only for headings and the one highlight.", "Floodlight glow at the top; diagonal light streaks in the bar."],
      f"""& {{{tokens(bg="#0A1126", raised="#111B3A", sunk="#0D1530", ink="#FFFFFF", mut="#A9B6D6", sub="#A9B6D6", line="#22305A",
                 ls="#22305A", acc="#00E5FF", link="#00E5FF", onacc="#0A1126", sh="transparent", ok="#10B981", warn="#F3B61F", bar="#0A1126",
                 on="#F3B61F", onink="#0A1126", zeit="#10B981", greet="#00E5FF", odb="#FF007A", tsub="#A9B6D6")};font-family:'Titillium Web',sans-serif;font-size:16px;
   background:radial-gradient(ellipse 80% 30% at 50% 0,#1E3A7A88,transparent),#0A1126}}
& .bar{{background:linear-gradient(105deg,transparent 80%,#00E5FF 80.3%,#00E5FF 81.3%,transparent 81.6%,transparent 83.5%,#10B981 83.8%,#10B981 84.5%,transparent 84.8%,transparent 86.6%,#FF007A 86.9%,#FF007A 87.5%,transparent 87.8%),linear-gradient(180deg,#14224A,#0A1126);border-bottom:2px solid #00E5FF;box-shadow:0 0 14px #00E5FF66;margin-bottom:10px}}
& .bar h1,& .h2{{font-family:'Exo 2',sans-serif;font-style:italic;font-weight:900;text-transform:uppercase;background:linear-gradient(180deg,#FFF4C2,#F3B61F 50%,#B07A0A);-webkit-background-clip:text;background-clip:text;color:transparent}}
& .bar h1{{font-size:22px;letter-spacing:.01em}} & .h2{{font-size:22px!important}}
& .greet{{font-family:'Exo 2',sans-serif!important;font-style:italic;font-weight:800;font-size:17px!important;text-transform:uppercase;letter-spacing:.06em}}
& .card{{border:2px solid transparent;border-radius:12px;box-shadow:none;background:linear-gradient(160deg,#16244C,#0D1530) padding-box,linear-gradient(120deg,#00E5FF,#22305A 40%,#22305A 60%,#FF007A) border-box}}
& .kpi .card:first-child{{background:linear-gradient(160deg,#FFE58A,#F3B61F 45%,#B07A0A) padding-box,linear-gradient(120deg,#FFF4C2,#8A5E08) border-box;color:#0A1126}}
& .kpi .card:first-child .lbl,& .kpi .card:first-child .sub{{color:#3A2A00}}
& .odc{{background:linear-gradient(160deg,#FF2E95,#B00056) padding-box,linear-gradient(120deg,#FF8AC4,#FF007A) border-box!important;color:#FFFFFF!important}}
& .lbl{{font-family:'Exo 2';font-style:italic;font-weight:800;letter-spacing:.08em;font-size:12px;color:#00E5FF}}
& .big{{font-family:'Teko',sans-serif;font-weight:600;font-size:36px;line-height:.95}}
& .m,& .amt{{font-family:'Teko',sans-serif;font-weight:500;font-size:22px;line-height:1}}
& .btn{{font-family:'Exo 2';font-style:italic;font-weight:800;text-transform:uppercase;letter-spacing:.03em;font-size:15px;border-radius:10px;border:2px solid #00E5FF;color:#00E5FF;background:#0D1530;box-shadow:0 0 10px #00E5FF44}}
& .btn.p{{background:linear-gradient(180deg,#FFE58A,#F3B61F 50%,#C98A0A);color:#0A1126;border-color:#FFF4C2;box-shadow:0 0 16px #F3B61F77}}
& .fab{{background:linear-gradient(180deg,#5FF2FF,#00B8D4);color:#0A1126;border:2px solid #FFFFFF;box-shadow:0 0 18px #00E5FFAA!important;border-radius:16px;transform:rotate(45deg)}}
& .fab svg{{transform:rotate(-45deg)}}
& .in{{border:2px solid #22305A;border-radius:10px;background:#0D1530}}
& .chip{{border-radius:8px;border:2px solid #22305A;background:#0D1530;color:#FFFFFF;font-family:'Exo 2';font-style:italic;font-weight:700;text-transform:uppercase;font-size:12px}}
& .chip.on{{background:linear-gradient(180deg,#FFE58A,#F3B61F);color:#0A1126;border-color:#FFF4C2}}
& .st{{border-radius:6px;font-family:'Exo 2';font-style:italic;font-weight:800}} & .st.od{{background:#FF007A;border-color:#FF007A;color:#FFFFFF}}
& .row{{border-bottom-color:#22305A}}
& .nav{{background:#0D1530;border-top:2px solid #22305A}} & .nav a{{font-family:'Exo 2';font-style:italic;font-weight:700;font-size:11px;text-transform:uppercase}}
& .nav a.on{{border-top-color:#F3B61F;color:#FFFFFF}} & .nav a.on span.pill{{background:linear-gradient(180deg,#FFE58A,#F3B61F);color:#0A1126}}
& .note{{border:1.5px solid #22305A;border-radius:10px}}
& .timer{{background:#0D1530;border:2px solid #10B981;border-radius:12px;box-shadow:0 0 16px #10B98155}}
& .timer .m{{font-family:'Teko';font-weight:600;font-size:46px;color:#10B981}}
& .hb{{border:0;height:8px;background:#22305A}} & .hb i{{background:linear-gradient(90deg,#10B981,#00E5FF)}}
""", rnd=2)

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


ROUNDS = {
    1: dict(file="styles.html", title="Seven looks for Kontor",
            intro="For the decision which looks the app offers as a hidden setting. <b>Nordlicht II stays the standard</b>; Drive-In is in its own document.",
            foot="Fonts of all seven together: about 3 MB as TTF, about 1 MB subset to Latin; Atomzeit, Werk 17 and Flutlicht share nothing with Nordlicht II."),
    2: dict(file="styles-2.html", title="Seven more looks for Kontor",
            intro="Round 2, from the seven poster sheets of 16.12. Nordlicht Noir, Arkana and Expedition are new; Menhir, Ligne Claire, Schutzraum and Anstoß "
                  "follow posters that round 1 already drew on (Dorfschmiede, Klare Linie, Atomzeit, Flutlicht) and stay closer to the poster this time. "
                  "Own names and own artwork only — no characters, logos or marks of the films and games the posters quote.",
            foot="All fonts are free (SIL OFL; Special Elite and Luckiest Guy Apache 2.0). Subset to Latin, each round-2 style adds about 0.1–0.3 MB. "
                 "Recommendation for the shortlist: from each near-twin pair (Menhir/Dorfschmiede, Ligne Claire/Klare Linie, Schutzraum/Atomzeit, Anstoß/Flutlicht) keep one."),
}

ASSESS = {
    1: [("Acid Rave", "Loud, very distinctive; monospace everywhere is tiring in long lists and widens German words.", "Space Mono 14 px is the floor; long customer names truncate sooner."),
        ("Neon Nights", "Atmospheric at night; the glow needs care in light mode (guide: flat there).", "Monoton only for the greeting; Rajdhani has small lowercase — keep body at 17 px."),
        ("Werk 17", "Fits trades (Handwerk) well; plates and terminal status read clearly.", "Rivets and stripes are decoration only — easy to build in Compose."),
        ("Atomzeit", "Friendly and warm; terminal figures are a nice signature.", "VT323 is a bitmap-style face: fine for figures at 20 px+, never for text."),
        ("Klare Linie", "The calmest of the seven; closest to Nordlicht in legibility.", "Speech-bubble hints are charming; keep them for hints only."),
        ("Dorfschmiede", "Most playful; strong theme for traditional trades.", "Handwriting (Kalam) as body text is the weakest point for legibility; figures stay in a plain face."),
        ("Flutlicht", "Dynamic and modern; score-style figures work well for totals.", "Cut corners and skewed chips cost a little more in Compose (custom shapes), still small.")],
    2: [("Nordlicht Noir", "Premium and calm; the natural 'dark edition' of the standard brand.", "Gold on black is low-key — keep gold to lines and the main action, or everything looks the same."),
        ("Arkana", "The most immersive; strong for younger users and as a 'fun' option.", "Gradient-filled headings and gems are more custom drawing in Compose; Cinzel Decorative only for headings."),
        ("Expedition", "Warm and characterful; stamps and the wax seal are memorable.", "Typewriter figures (Special Elite) are rough — fine in a mock-up, consider a plain face for amounts."),
        ("Menhir", "Livelier than Dorfschmiede thanks to stone plates and bubbles.", "Very close to Dorfschmiede in palette and mood — offer one of the two, not both."),
        ("Ligne Claire", "Crisp and very legible; the ribbon labels give it identity.", "Close to Klare Linie — again pick one. This one is the more distinctive."),
        ("Schutzraum", "Strong character; the green plate and terminal are instantly recognisable.", "Close to Atomzeit; the jumpsuit blue/yellow pairing quotes its source loudly — keep it generic."),
        ("Anstoß", "Flashiest of all; the gold player card makes the key figure pop.", "Close to Flutlicht; gradient borders and glow cost a little performance on old phones.")],
}


def build(rnd=1):
    R = ROUNDS[rnd]
    STY = [s for s in STYLES if s["rnd"] == rnd]
    style_css = "\n".join(s["css"] for s in STY)
    pages, n = [], [0]

    def add(html, label):
        n[0] += 1
        pages.append(f'<section class="pg">{html}{M.footer(label, n[0]).replace("Drive-In screens", "style samples")}</section>')

    # cover: the Start screen in every style, small
    row = "".join(f'<div style="display:flex;flex-direction:column;align-items:center;gap:5px">{phone(s["key"], M.s_start, 0.3)}<b style="font-size:11px">{s["name"]}</b></div>' for s in STY)
    add(f"""<span class="no" style="font-size:26px">Style samples</span><h1 class="t" style="font-size:40px">{R["title"]}</h1><div class="rs"></div>
<p class="lead">Four interface samples per style — the same four screens each time (Start, Rechnungen, Neue Rechnung, Zeiten &amp; Projekte), so the styles compare 1:1.
{R["intro"]}</p>
<div style="display:flex;justify-content:space-between;margin-top:9mm">{row}</div>""", "Cover")

    for s in STY:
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
    rows = ASSESS[rnd]
    tr = "".join(f"<tr><td><b>{a}</b></td><td>{b}</td><td>{c}</td></tr>" for a, b, c in rows)
    add(f"""<h1 class="t">First read for the app</h1><div class="rs"></div>
<div class="box" style="padding:4px"><table class="tk" style="font-size:12.5px"><tr><th style="width:16%">Style</th><th>How it feels in use</th><th>Watch out</th></tr>{tr}</table></div>
<p style="font-size:12px;color:#5E605C;margin-top:8px">All seven reuse the same screens and components; only colours, fonts, corners, outlines and decoration change — the scope a hidden style setting would have.
{R.get('foot', '')}</p>""", "Assessment")

    html = (f'<!doctype html><html lang="de"><head><meta charset="utf-8"><title>Kontor style samples</title><style>{M.font_faces(lambda nm: "file://" + os.path.abspath(os.path.join(HERE, "..", "..", "website", "coors-software-drive-in", "assets", "fonts", nm + ".woff2")))}'
            f'{faces()}{DOC_CSS}{M.PHONE_CSS}{style_css}</style></head><body>{"".join(pages)}</body></html>')
    os.makedirs(OUT, exist_ok=True)
    open(os.path.join(OUT, R["file"]), "w").write(html)
    for s in STY:
        for i, (t, f) in enumerate(SCREENS):
            open(os.path.join(OUT, f"_{s['key']}-{i}.html"), "w").write(
                f'<!doctype html><html><head><meta charset="utf-8"><style>{M.font_faces(lambda nm: "file://" + os.path.abspath(os.path.join(HERE, "..", "..", "website", "coors-software-drive-in", "assets", "fonts", nm + ".woff2")))}{faces()}body{{margin:0}}{M.PHONE_CSS}{style_css}</style></head><body><div class="ph {s["key"]}">{f()}</div></body></html>')
    return len(pages)


if __name__ == "__main__":
    import sys
    for r in ([int(a) for a in sys.argv[1:]] or [1, 2]):
        print(f"round {r}:", build(r), "pages")
