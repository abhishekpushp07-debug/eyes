#!/usr/bin/env bash
set -euo pipefail
if [[ $# != 2 ]]; then
    echo "Unexpected argument count" >&2
    exit 64
fi
lib=$(realpath "$1")
base=$(realpath "$2")
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
while read -r blob path; do
    [[ $(git hash-object "$base/$path") == "$blob" ]] || { echo "Wrong input $path"; exit 1; }
done < actor/inputs
session="$base/engine/src/main/kotlin/studio/engine/session"
{
    echo 'package studio.engine.session'
    echo 'import studio.engine.director.*'
    echo 'import studio.engine.vm.*'
    echo 'import studio.engine.world.World'
    sed -n '41,66p' "$session/Navigation.kt"
    sed -n '205,206p' "$session/MountedControls.kt"
} > "$out/Admission.kt"
cp actor/*.kt "$out/"
bash playback.sh "$lib" "$base" "$out" studio.engine.session.StageAdmissionTest
