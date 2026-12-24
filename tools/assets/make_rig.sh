#!/usr/bin/env bash
# Usage: make_rig.sh [name licensed-panorama.hdr]. No arguments rebuilds Studio's three lights.
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
out="$root/render/scene3d/src/main/assets/rigs"
mkdir -p "$out"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT

prefilter() {
    local id=$1 source=$2
    [[ $id =~ ^[a-z][a-z0-9_-]{0,63}$ ]] || exit 2
    cmgen --quiet --format=ktx --size=64 --deploy="$tmp/$id" "$source"
    local file="$tmp/$id/${id}_ibl.ktx"
    [[ -s $file && $(wc -c <"$file") -le 350000 ]]
    mv "$file" "$tmp/$id.ktx"
}

check_total() {
    local size
    size=$(cat "$@" | wc -c)
    [[ $size -le 1000000 ]]
}

if [[ $# == 2 ]]; then
    prefilter "$1" "$2"
    case "$1" in
        desk|office|night)
            maps=("$tmp/$1.ktx")
            for peer in "$out"/{desk,office,night}.ktx; do
                if [[ $peer != "$out/$1.ktx" && -f $peer ]]; then maps+=("$peer"); fi
            done
            check_total "${maps[@]}"
            ;;
    esac
    cp "$tmp/$1.ktx" "$out/"
    wc -c "$out/$1.ktx"
elif [[ $# == 0 ]]; then
    python3 - "$tmp" <<'PY'
import math
import pathlib
import sys

# Linear RGBE equirectangular skies with rectangular studio softboxes.
rigs = {
    "desk": ((1.0, .76, .53), [(.29, .36, .10, .15, 7), (.72, .47, .07, .10, 1)]),
    "office": ((.75, .86, 1.0), [(.41, .20, .16, .09, 4), (.86, .21, .16, .09, 4)]),
    "night": ((.51, .63, 1.0), [(.68, .39, .04, .07, 10)]),
}
for name, (colour, lights) in rigs.items():
    with (pathlib.Path(sys.argv[1]) / (name + ".hdr")).open("wb") as stream:
        stream.write(b"#?RADIANCE\nFORMAT=32-bit_rle_rgbe\n\n-Y 128 +X 256\n")
        for y in range(128):
            for x in range(256):
                u, v = (x + .5) / 256, (y + .5) / 128
                level = .08 + .52 * (1 - v)
                for cx, cy, w, h, brightness in lights:
                    if abs(u - cx) < w and abs(v - cy) < h:
                        level += brightness
                mantissa, exponent = math.frexp(level)
                rgb = [int(channel * mantissa * 256) for channel in colour]
                stream.write(bytes(rgb + [exponent + 128]))
PY
    for name in desk office night; do prefilter "$name" "$tmp/$name.hdr"; done
    check_total "$tmp"/{desk,office,night}.ktx
    cp "$tmp"/{desk,office,night}.ktx "$out/"
    wc -c "$out"/{desk,office,night}.ktx
else
    echo "usage: $0 [name licensed-panorama.hdr]" >&2
    exit 2
fi
