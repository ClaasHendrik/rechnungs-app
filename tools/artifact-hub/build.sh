#!/usr/bin/env bash
# Rebuilds the "Kontor: S deliverables" artifact page (claude.ai artifact f9752d3c-d516-4ded-8cbc-9eff07890f1f)
# into the folder given as $1: renders the PDFs to JPG pages, copies icons and screenshots, writes index.html.
# Then publish the folder's index.html + img/* with the claude-artifacts publish_files tool (slug above).
set -euo pipefail
R=$(cd "$(dirname "$0")/../.." && pwd); O=${1:?output folder}; mkdir -p "$O/img"; cd "$O/img"
r(){ pdftoppm -r 130 -jpeg -jpegopt quality=78 "$1" "$2"; }
r $R/docs/sprint/shots/CHC-KON-Navigation-Kontor-Zusatzapps-261219-v2.pdf nav
r $R/docs/sprint/shots/CHC-KON-Mockup-Termine-in-Kontor-261220-v1.pdf mock
r $R/docs/sprint/shots/CHC-KON-Termine-Bildanleitung-261219-v1.pdf tba
r $R/brand/styles/CHC-KON-App-Stile-Volle-Ansicht-261217-v2.pdf stv
r $R/brand/styles/CHC-KON-App-Stile-Aenderungen-261217-v1.pdf sta
r $R/brand/styles/CHC-KON-App-Stile-Vergleich-261217-v1.pdf stc
cp $R/brand/icons/CHC-KON-App-Icons-Familie-261220-v1.png icons-family.png
cp $R/docs/sprint/shots/CHC-KON-Startscreens-Zusatzapps-261219-v1.png startscreens.png
cp $R/brand/styles/CHC-KON-App-Stile-Warnungen-261217-v1.png warnungen.png
for f in $R/tools/testprotokoll/img/phone/{TE_,SC_,N767}*.jpg; do cp "$f" "shot_$(basename "$f")"; done
cp $R/brand/icons/CHC-KON-App-Icons-261220-v1/*.svg .
cp "$R/tools/artifact-hub/gen.py" "$O/gen.py" && python3 "$O/gen.py" && rm "$O/gen.py"
echo "Built $O/index.html"
