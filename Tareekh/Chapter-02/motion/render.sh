#!/bin/sh
set -eu
cd "$(dirname "$0")"
node recap.cjs
ffmpeg -n -loglevel error -framerate 24 -i frames/%04d.jpg -i score.flac -c:v libx264 -threads 4 -crf 19 -preset veryfast -pix_fmt yuv420p -movflags +faststart -c:a aac -b:a 128k -t 30 opening-new.mp4
