#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
node render/open.cjs --window
ffmpeg -loglevel error -y -i render/train-temp.mp4 -ss 2.2 -i render/sound/train.flac -af "volume=12dB,afade=t=in:st=0:d=0.4,afade=t=out:st=6:d=2" -t 8 -c:v copy -c:a aac -b:a 112k -movflags +faststart movies/local.mp4
rm render/train-temp.mp4
