#!/usr/bin/env bash
# From a room to a place in a title: build, bake, plan, pictures, pack, check, and only then copy.
#   tools/place/place.sh storeroom titles/_fixtures/p68          a room made by tools/place/rooms/storeroom.py
#   PLACE_LICENCE="CC0" tools/place/place.sh path/to/attic.blend titles/mine      a room made by hand, and what one may do with it
# Needs Python with bpy, numpy and pillow (PLACE_PYTHON), and gltf-transform and ktx on the PATH.
set -euo pipefail
[[ $# == 2 && -d $2 ]] || { sed -n '2,5p' "$0" >&2; exit 2; }
here=$(cd "$(dirname "$0")" && pwd)
python=${PLACE_PYTHON:-python3} name=$(basename "$1" .blend) title=$(realpath "$2")
work=${PLACE_WORK:-$here/../../build/place}/$name
if ! [[ $name =~ ^[a-z0-9]+(-[a-z0-9]+)*$ ]]; then
    echo "'$name' is no name. Use small letters, digits and single dashes." >&2
    exit 2
fi
for tool in "$python" gltf-transform ktx; do
    command -v "$tool" >/dev/null || { echo "$tool is missing. docs/places.md says where it comes from." >&2; exit 2; }
done
export PYTHONPATH=$here PYTHONDONTWRITEBYTECODE=1
rm -rf "$work" && mkdir -p "$work/ship"

step() { # name, command: quiet while it works, talkative when it breaks
    local began=$SECONDS log=$work/$1.log
    "${@:2}" >"$log" 2>&1 || { echo "$1 failed:" >&2; tail -20 "$log" >&2; exit 1; }
    printf '%-9s %4d s\n' "$1" $((SECONDS - began))
}

pack() { # On Android gltfio always takes ETC2 for colour. ETC1S becomes that without loss, UASTC only with blotches.
    gltf-transform prune "$work/raw.glb" "$work/used.glb" --keep-leaves true &&
        gltf-transform etc1s "$work/used.glb" "$work/texture.glb" --quality 255 &&
        gltf-transform meshopt "$work/texture.glb" "$work/ship/$name.glb" --level high \
            --quantize-position 14 --quantize-texcoord 14
}

old() { # the files of an earlier run, by the names in its own JSON, so that no neighbour is touched
    [[ -f $1/$name.json ]] || return 0
    "$python" - "$1/$name.json" <<'PY'
import json, sys
place = json.load(open(sys.argv[1]))
shown = [picture["asset"] + ".webp" for stand in place["stands"] for picture in stand.get("pictures", {}).values()]
print(place["id"] + ".glb", *shown, *(file.split(".")[0] + ".asset.toml" for file in (place["id"], *shown)), sep="\n")
PY
}

if [[ $1 == *.blend ]]; then
    cp "$1" "$work/room.blend"
    tool="Blender, by hand" licence=${PLACE_LICENCE:-}
else
    tool="tools/place/rooms/$name.py" licence=${PLACE_LICENCE:-own work of the project, nothing in it from outside}
    step build "$python" "$here/rooms/$name.py" "$work/room.blend"
fi
step bake "$python" "$here/bake.py" "$work/room.blend" "$work" "${PLACE_SIDE:-2048}"
step plan "$python" "$here/plan.py" "$work/room.blend" "$work/ship/$name.json"
step pictures "$python" "$here/pictures.py" "$work/room.blend" "$work" "$work/ship/$name.json"
mv "$work/$name"-*.webp "$work/ship/"
step pack pack
step validate gltf-transform validate "$work/ship/$name.glb"
"$python" "$here/check_place.py" "$work/ship" "$name"
"$python" "$here/records.py" "$work/ship" "$name" "$tool" "$licence"
mkdir -p "$title/assets/place"
old "$title/assets/place" | while read -r file; do rm -f "$title/assets/place/$file"; done
cp "$work/ship/"* "$title/assets/place/"
du -cb "$work/ship/"* | tail -1 | awk '{print $1 " bytes in all"}'
