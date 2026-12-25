#!/usr/bin/env bash
# Upload one file to the Ablage (Strato). Used by Claude sessions.
# Usage: tools/ablage/ablage-upload.sh "<folder>" <file> [base-url]
# The real key is added by the session's network proxy (network secret for the host);
# the value below is only a placeholder in the expected format.
set -euo pipefail
FOLDER="$1"; FILE="$2"; BASE="${3:-${ABLAGE_URL:-https://www.chc-advisory.com/storage}}"
KEY="${ABLAGE_KEY:-placeholder_replaced_by_proxy_000000}"
CHUNK=$((8*1024*1024))
NAME="$(basename "$FILE")"
SIZE=$(stat -c %s "$FILE")
PARTS=$(( (SIZE + CHUNK - 1) / CHUNK )); [ "$PARTS" -lt 1 ] && PARTS=1
SHA=$(sha256sum "$FILE" | cut -d' ' -f1)
ENC() { python3 -c 'import sys,urllib.parse;print(urllib.parse.quote(sys.argv[1]))' "$1"; }
F=$(ENC "$FOLDER"); N=$(ENC "$NAME")
TMP=$(mktemp -d); trap 'rm -rf "$TMP"' EXIT
for ((i=0;i<PARTS;i++)); do
  dd if="$FILE" of="$TMP/p" bs=$CHUNK skip=$i count=1 status=none
  Q="folder=$F&name=$N&part=$i&parts=$PARTS"; [ $i -eq $((PARTS-1)) ] && Q="$Q&sha256=$SHA"
  for try in 1 2 3 4; do
    RC=0; OUT=$(curl -sS --fail-with-body -X POST -H "Authorization: Bearer $KEY" \
        -H "Content-Type: application/octet-stream" --data-binary "@$TMP/p" "$BASE/upload.php?$Q") || RC=$?
    [ $RC -eq 0 ] && break
    echo "part $i try $try failed: $OUT" >&2
    # 22 = HTTP error from the server (wrong key, bad name, file exists): retrying won't help.
    { [ $RC -eq 22 ] || [ $try -eq 4 ]; } && exit 1; sleep $((try*2))
  done
done
echo "$OUT"
# Tidy every folder, also after files that were copied there by hand (Claas, 25.12.2026). The upload itself is done:
# a failure here is only reported.
SWEPT=$(ABLAGE_KEY="$KEY" bash "$(dirname "$0")/ablage-sweep.sh" "$BASE" 2>&1) && echo "archive: $SWEPT" \
  || echo "upload done, but older versions could not be moved: $SWEPT" >&2
