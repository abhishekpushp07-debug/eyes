#!/bin/sh
set -eu
cd "$(dirname "$0")"
mkdir -p lite
for j in 1 2 3 4
do
  ffmpeg -y -hide_banner -loglevel error -i "art/$j.mp4" -map 0:v -map "0:a?" -vf scale=540:960:flags=lanczos -c:v libx264 -crf 25 -threads 3 -preset medium -c:a copy -movflags +faststart -pix_fmt yuv420p "lite/$j.mp4"
done
ffmpeg -y -loglevel error -i art/1.png -c:v libwebp -quality 92 lite/cover.webp
