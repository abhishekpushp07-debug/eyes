#!/usr/bin/env bash
set -euo pipefail
if [[ $# != 2 && $# != 4 ]]; then
    echo "Unexpected argument count" >&2
    exit 64
fi
lib=$(realpath "$1")
base=$(realpath "$2")
extra=()
suite=studio.engine.vm.PlaybackTest
if [[ $# == 4 ]]; then
    [[ -d $3 && -n $4 ]] || exit 64
    extra=("$(realpath "$3")")
    suite=$4
fi
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
while read -r blob path; do
    [[ $(git hash-object "$base/$path") == "$blob" ]] || { echo "Wrong input $path"; exit 1; }
    mkdir -p "$out/src/$(dirname "$path")"
    cp "$base/$path" "$out/src/$path"
done < <(cat vm/inputs playback/inputs)
engine="$out/src/engine/src/main/kotlin/studio/engine"
# Exclude session-only answer validation and the seed preview formatter.
sed -i '4d;152,$d' "$engine/query/RevealedInfo.kt"
sed -i '7,9d;49,53d' "$engine/world/Seeds.kt"
patch -s --fuzz=0 -d "$engine/vm" -p1 < vm/Dispatch.patch
patch -s --fuzz=0 -d "$engine/director" -p1 < vm/Snapshot.patch
sed -i '7,10d;40,46d;75,80d;87d' "$engine/director/Revealed.kt"
patch -s --fuzz=0 -d "$engine/director" -p1 < playback/Director.patch
cp=$(printf '%s:' "$lib"/{kotlin-stdlib-2.5.0,kotlinx-coroutines-core-jvm-1.11.0,junit-4.13.2,hamcrest-core-1.3,kotlinx-serialization-{core,json}-jvm-1.13.0,kotlinx-collections-immutable-jvm-0.5.2}.jar)
java -Xmx1100m -XX:ActiveProcessorCount=3 -XX:TieredStopAtLevel=1 -cp "$lib/*" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    -Xplugin="$lib/kotlin-serialization-compiler-plugin-embeddable-2.5.0.jar" -classpath "${cp%:}" \
    "$out/src" linked/{OutcomePoint,OutcomeDelivery,QueueOutcomes}.kt engine/src vm/DispatchTest.kt vm/OutcomePlayback.kt playback/*.kt "${extra[@]}" -d "$out/vm.jar"
java -cp "$out/vm.jar:${cp%:}" org.junit.runner.JUnitCore "$suite"
