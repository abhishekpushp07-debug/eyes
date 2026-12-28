#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
node render/open.cjs
ffmpeg -v error -y -i /tmp/tq-picture.mp4 -i render/sound/voice.flac -i audio/theme.mp3 -i render/sound/hall.flac -i render/sound/train.flac -filter_complex "[1:a]volume=11dB[vo];[2:a]atrim=0:56,volume=3dB,afade=t=out:st=49:d=7[bed];[3:a]asplit=2[ha][hb];[ha]atrim=start=6:end=14,asetpts=PTS-STARTPTS,afade=t=out:st=4.4:d=1.7,volume=17dB[open];[hb]atrim=start=3:end=19,asetpts=PTS-STARTPTS,volume=17dB,afade=t=in:d=3,afade=t=out:st=11:d=4,adelay=40000:all=1[close];[4:a]volume=15dB,afade=t=in:d=3,afade=t=out:st=14:d=6,adelay=11100:all=1[local];[vo][bed][open][close][local]amix=inputs=5:duration=first:normalize=0,alimiter=limit=0.9:level=off:latency=1,aresample=44100,apad=whole_len=2469600,atrim=end_sample=2469600[a]" -map 0:v -map "[a]" -c:v copy -c:a aac -b:a 160k -movflags +faststart movies/prologue.mp4
rm /tmp/tq-picture.mp4
