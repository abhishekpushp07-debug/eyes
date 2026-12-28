#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
node render/open.cjs --portrait
ffmpeg -v error -y -i movies/portrait-temp.mp4 -i movies/prologue.mp4 -map 0:v -map 1:a -c copy -movflags +faststart movies/portrait.mp4
rm movies/portrait-temp.mp4
