#!/usr/bin/env bash
# Isolated plan only. Never dispatch a device command.
set -euo pipefail
if [[ $# != 1 || $1 != --dry-run ]]; then
    printf '%s\n' 'usage: bench-clips.sh --dry-run' >&2
    exit 2
fi
cat <<'PLAN'
P48.24 dry run only. BUILD open. DEV pending-device.
Use separate Entry and Everyday traces on one build and fixture. Record the detected tier.
Count 50 seeded seeks by printed frame, then step once from the frame after a key frame.
Time limits in ms       firstFrameMs   seekMs   stepBackMs
Floor                   600            300      200
Reference               300            150      100
Lite and Mid            unsettled      unsettled unsettled
All tiers               droppedPerMin <= 3 over 60 s, wrongSeeksOf50 = 0
Record only             openDeltaKiB closedDeltaKiB coldToFilmMs skipToLockMs
Play and step for 600 s chargeDropPermille peakRiseDeciC
PLAN
