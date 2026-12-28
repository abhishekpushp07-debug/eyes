#!/bin/sh
set -eu
cd "$(dirname "$0")"
node render.cjs --full
ffmpeg -n -framerate 24 -i frames/%04d.jpg -i score.flac -c:v libx264 -crf 19 -preset veryfast -pix_fmt yuv420p -movflags +faststart -af afade=t=out:st=73.5:d=1.5 -c:a aac -b:a 128k -t 75 opening-new.mp4
