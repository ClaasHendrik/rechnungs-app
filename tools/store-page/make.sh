#!/bin/sh
# All Play Store pictures of Kontor from the real app, in one command:  tools/store-page/make.sh [output folder]
# Needs: the Android test set-up (docs/dev-environment-setup.md) and python3 with Pillow.
# The sample data is dated relative to today (never before 2027), so the pictures stay plausible later.
set -e
cd "$(dirname "$0")/../.."
out="${1:-build/store-page}"
rm -f build/guide-shots/store__*.png
./gradlew --max-workers=2 -q :app:testGeneralDebugUnitTest --tests 'de.chc.rechnung.guide.Store*Test'
python3 tools/store-page/compose.py build/guide-shots "$out"
echo "Pictures in $out"
