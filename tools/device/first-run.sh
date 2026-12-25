#!/usr/bin/env bash
# Use an unlocked dedicated test phone and a signed APK, never a personal save.
set -euo pipefail
umask 077
cd "$(dirname "$0")/../.."
if [[ ${1:-} == --dry-run ]]; then
    echo "Install APK, record ten cold first frames, follow the opening to a notification, check logs."
    exit 0
fi
: "${ANDROID_SERIAL:?Choose one test phone}"
: "${APP_ID:?Specify the release application ID}"
: "${OPENING_ROUTE:?Supply a private newline-separated selector file}"
[[ $# == 1 && -s "$1" && -s "$OPENING_ROUTE" ]]
python3 -B tools/device/first_run.py "$1"
