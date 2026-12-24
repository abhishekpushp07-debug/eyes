#!/bin/bash
# Run in a fresh detached checkout after restoring the synthetic mini-media and private comparison inputs.
set -euo pipefail
source /workspace/tooling/env
d=$(cd "$(dirname "$0")" && pwd)
test "$(git rev-parse HEAD)" = 0897faba7bca9eeddd2cedf0ea7df3d28e42ef13
test -d "$d/shots/apps/files"
test -f "$d/mini/img/e1/corners-44.webp"
exec 8>/workspace/tooling/build.lock
flock 8
for folder in "$d/overlay" "$d/shots"; do
    cp -r "$folder/." .
done
mkdir -p titles/_fixtures/mini/assets/img/e1
for image in corners-44.webp corners-52.webp; do
    source="$d/mini/img/e1/$image"
    target="titles/_fixtures/mini/assets/img/e1/$image"
    if test -f "$target"; then cmp "$source" "$target"; else cp "$source" "$target"; fi
done
args=()
if test "${1:-}" != "ui"; then
    args+=( :media:testDebugUnitTest --tests '*NativeImageBudgetTest' --tests '*ImageMemoryTest'
        --tests '*PackImageRetentionTest' --tests '*PackImageDecodeTest' --tests '*PackSourceImageTest'
        --tests '*SizingTest' --tests '*PackFetcherTest' --tests '*WebpBoundsTest' )
fi
args+=( :apps:files:testDebugUnitTest --tests '*TypedPageReplacementTest' --tests '*TypedPageSemanticsTest'
    --tests '*TypedPageTest' --tests '*TypedPageShotsTest' )
args+=( :apps:chat:testDebugUnitTest --tests '*DocumentReplacementTest' --tests '*ForwardReplacementTest'
    --tests '*LoopRuntimeReplacementTest' --tests '*LoopClipTest' --tests '*LoopMetadataTest'
    --tests '*ForwardCardTest' --tests '*DocCardTest' --tests '*MediaReplacementTest' )
for test in "$d"/shots/apps/chat/src/test/kotlin/studio/apps/chat/*Test.kt; do
    name=$(basename "$test" .kt)
    args+=( --tests "*.$name" )
done
./gradlew --offline --continue "${args[@]}"
