#!/bin/sh
# Scanner spike: handwriting-style fonts for TEST samples (SIL OFL 1.1, test-only, never shipped).
set -e
F="$(dirname "$0")/../../build/scanner-spike/fonts"; mkdir -p "$F"; cd "$F"
B=https://raw.githubusercontent.com/google/fonts/main/ofl
curl -sfL -o Caveat.ttf "$B/caveat/Caveat%5Bwght%5D.ttf"; curl -sfL -o OFL-Caveat.txt "$B/caveat/OFL.txt"
curl -sfLO "$B/kalam/Kalam-Regular.ttf"; curl -sfL -o OFL-Kalam.txt "$B/kalam/OFL.txt"
