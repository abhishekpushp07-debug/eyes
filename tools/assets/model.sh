#!/usr/bin/env bash
set -euo pipefail
if [[ $# != 2 || $1 != *.glb || $2 != *.glb ]]; then
    echo "usage: $0 export.glb shippable.glb" >&2
    exit 2
fi
root=$(cd "$(dirname "$0")/../.." && pwd)
input=$(realpath "$1")
output=$(realpath -m "$2")
[[ $input != "$output" ]] || { echo "Keep the artist's source separate." >&2; exit 2; }
mkdir -p "$(dirname "$output")"
tmp=$(mktemp -d "$(dirname "$output")/.model.XXXXXXXX")
trap 'rm -rf "$tmp"' EXIT

inspect() {
    "$root/gradlew" -p "$root" -q :script:compiler:inspectGlb "-PmodelFile=$1"
}

inspect "$input"
gltf-transform prune "$input" "$tmp/used.glb" --keep-leaves true
gltf-transform resize "$tmp/used.glb" "$tmp/small.glb" --width 1024 --height 1024
gltf-transform uastc "$tmp/small.glb" "$tmp/linear.glb" --mipmaps true --level 3 --resize 256 \
    --slots '{normalTexture,occlusionTexture,metallicRoughnessTexture}'
gltf-transform uastc "$tmp/linear.glb" "$tmp/texture.glb" --mipmaps true --level 3
gltf-transform meshopt "$tmp/texture.glb" "$tmp/packed.glb" --level high
inspect "$tmp/packed.glb"
[[ $(wc -c <"$tmp/packed.glb") -le 700000 ]] || { echo "Model exceeds 700 KB." >&2; exit 1; }
mv "$tmp/packed.glb" "$output"
