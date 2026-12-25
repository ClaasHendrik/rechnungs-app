#!/usr/bin/env bash
# Move outdated versions in the Ablage to "00 Archiv". Usage: tools/ablage/ablage-sweep.sh [--dry] [base-url]
set -euo pipefail
Q=""; [ "${1:-}" = "--dry" ] && { Q="?dry=1"; shift; }
BASE="${1:-${ABLAGE_URL:-https://www.chc-advisory.com/storage}}"
KEY="${ABLAGE_KEY:-placeholder_replaced_by_proxy_000000}"
curl -sS --max-time 60 --fail-with-body -X POST -H "Authorization: Bearer $KEY" "$BASE/archive.php$Q"
echo
