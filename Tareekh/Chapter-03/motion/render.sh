#!/bin/sh
set -eu
cd "$(dirname "$0")"
python3 sound.py
node recap.cjs
ffmpeg -y -loglevel error -framerate 24 -i frames/%04d.jpg -i morning.wav -c:v libx264 -threads 4 -crf 20 -preset fast -pix_fmt yuv420p -movflags +faststart -c:a aac -b:a 96k -t 30 ../assets/opening.mp4
