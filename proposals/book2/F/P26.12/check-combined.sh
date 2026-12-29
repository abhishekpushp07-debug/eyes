#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
# Run the same compiler harness with both registries without changing either checkout.
cp -R "$here/../P26.06/." "$out/"
cp -R "$here/script/compiler/src/main" "$out/script/compiler/src/"
cp "$here/combined-check/DeliveryRoutesTest.kt" "$out/script/compiler/src/"
sed -i -e '/^patch --batch/a patch --batch --fuzz=0 "$out/BindingFile.kt" < "$DELIVERY/BindingFile.patch"' \
    -e 's/SourceRef,StoryTime/SourceRef,Split,StoryTime/' \
    -e 's/studio.script.compiler.ReadingBindingTest studio.script.compiler.ReadingDispatchTest/studio.script.compiler.DeliveryRoutesTest/' \
    "$out/check.sh"
DELIVERY="$here" bash "$out/check.sh"
