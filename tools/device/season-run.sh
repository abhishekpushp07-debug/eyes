#!/usr/bin/env bash
# A whole season on one phone, played by a robot. ANDROID_SERIAL names the test phone. What it writes and how it goes on: season_run.py.
# What the season takes from the phone: season_health.py. The battery needs adb over Wi-Fi.
#   tools/device/season-run.sh floor|middle|reference <title> [--live] [--kill] [--plain] [--new]
set -euo pipefail
cd "$(dirname "$0")/../.."
[[ $# -ge 2 && $1 =~ ^(floor|middle|reference)$ && $2 =~ ^[a-z0-9-]+$ ]] || { sed -n '4s/^#  *//p' "$0" >&2; exit 2; }
tier=$1 title=$2; shift 2
engine=$(python3 tools/book3/season_reports.py --engine)
# Only an app that holds this title alone goes on to the next episode when it is started again. Its robot is in the debug build.
# The computer plays the same seeds first: the phone has to come to the same worlds.
./gradlew :sim:robotSeason "-Pstudio.title=$title"
./gradlew :app:assembleDebug -Pstudio.applicationId=studio.app.seasonrun "-Pstudio.solo=$title"
exec python3 tools/device/season_health.py "$tier" app/build/outputs/apk/debug "$engine" "$@"
