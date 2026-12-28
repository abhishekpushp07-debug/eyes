#!/bin/sh
set -eu
cd "$(dirname "$0")"
node recap.cjs
ffmpeg -y -loglevel error -framerate 24 -i frames/%04d.jpg -c:v libx264 -threads 4 -crf 19 -preset fast -pix_fmt yuv420p -movflags +faststart -an -t 30 ../assets/opening.mp4
