#!/bin/sh
# One zip per package with every file of that package in its latest version:
# the spec (.md) and all outputs in ../review. Usage: ./pack.sh <target folder>
set -e
out=${1:?target folder}; cd "$(dirname "$0")/.."
for id in ${IDS:-P1 P2 P3 P4 P5 P6 P7 P8}; do
  spec=$(ls CHC-KON-M11-$id-*.md | sort | tail -1)
  rev=$(ls review/CHC-KON-M11-$id-Review-*.html | grep -v -- -DE- | sort | tail -1)
  tag=${rev##*-Review-}; tag=${tag%.html}            # e.g. 261209-v2
  zip=$out/CHC-KON-M11-$id-Paket-$tag.zip
  rm -f "$zip"; zip -j -q "$zip" "$spec" review/CHC-KON-M11-$id-*-$tag.*
  echo "$zip"; unzip -Z1 "$zip" | sed 's/^/  /'
done
