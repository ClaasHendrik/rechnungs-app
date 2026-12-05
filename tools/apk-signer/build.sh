#!/usr/bin/env bash
# Builds the one-file signing tool: KontorSigner + Google's apksig (from the Android build-tools) in one JAR.
# Usage: ./build.sh /path/to/build-tools/36.0.0/lib/apksigner.jar  → out/Kontor-Signierwerkzeug.jar
set -euo pipefail
APKSIG="${1:?path to apksigner.jar}"
cd "$(dirname "$0")"
rm -rf out && mkdir -p out/classes
javac --release 17 -cp "$APKSIG" -d out/classes src/KontorSigner.java
(cd out/classes && unzip -q -o "$APKSIG" 'com/android/apksig/*' && rm -rf META-INF)
cp NOTICE out/classes/NOTICE
printf 'Main-Class: KontorSigner\n' > out/manifest.txt
jar cfm out/Kontor-Signierwerkzeug.jar out/manifest.txt -C out/classes .
echo "built out/Kontor-Signierwerkzeug.jar"
