#!/usr/bin/env bash
# Run with the phone ready at the episode's Play button. Keep the output private.
set -euo pipefail
umask 077
command -v adb >/dev/null || { echo "Install Android platform-tools first." >&2; exit 1; }
adb get-state >/dev/null
output_dir="${1:-$HOME/.studio-private}"
mkdir -p -- "$output_dir"
destination=$(mktemp "$output_dir/opening-XXXXXXXX.mp4")
remote=""
saved=false
cleanup() {
    if [[ "$remote" =~ ^/data/local/tmp/studio-opening-[a-zA-Z0-9]+$ ]]; then
        adb shell rm -f "$remote" >/dev/null 2>&1 || true
    fi
    if [[ "$saved" != true ]]; then
        rm -f -- "$destination"
    fi
}
trap cleanup EXIT
remote=$(adb shell mktemp /data/local/tmp/studio-opening-XXXXXXXX | tr -d '\r')
[[ "$remote" =~ ^/data/local/tmp/studio-opening-[a-zA-Z0-9]+$ ]] || exit 1
printf '%s\n' "Recording for 30 seconds. Tap Play now."
adb shell screenrecord --time-limit 30 "$remote"
adb pull "$remote" "$destination"
[[ -s "$destination" ]]
saved=true
printf 'Private recording saved to %s\n' "$destination"
