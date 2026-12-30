#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
# Run the same compiler harness with both registries without changing either checkout.
cp -R "$here/../P26.06/." "$out/"
cp -R "$here/script/compiler/src/main" "$out/script/compiler/src/"
compiler=script/compiler/src/main/kotlin/studio/script/compiler
src="$out/script/compiler/src"
model=script/model/src/main/kotlin/studio/script/model/ir
vm=engine/src/main/kotlin/studio/engine/vm
patch --batch --fuzz=0 -o "$src/Op.kt" "$model/Op.kt" < "$here/Op.patch"
patch --batch --fuzz=0 -o "$out/Execution.kt" "$vm/Execution.kt" < "$here/Execution.patch"
patch --batch --fuzz=0 -o "$src/IrVerifier.kt" "$model/IrVerifier.kt" < "$here/IrVerifier.patch"
patch --batch --fuzz=0 -o "$out/Timeline.kt" "$vm/Timeline.kt" < "$here/Timeline.patch"
# Use the actual outcome frame, including late optional replies that resume at the same pc.
world=engine/src/main/kotlin/studio/engine/world
cp "$world/Cursor.kt" "$src/"
{
    echo 'package studio.engine.world'
    echo @ConsistentCopyVisibility
    sed -n '/^public data class Cursor internal constructor(/,/^)/p; /^internal data class OutcomeFrame(/,/^)/p' \
        "$world/World.kt"
} > "$src/Frames.kt"
# Exercise the pinned item and bubble methods with a small world fixture.
{
    cat "$here/combined-check/Execution.fixture"
    sed -n '/^    fun item(/,/^    }/p; /^    fun bubble(/,/^    }/p' "$out/Execution.kt"
    echo '}'
    sed -n '/^internal fun Execution.waitsForSend(/,+1p' "$vm/OpsSend.kt"
    sed -n '/^internal fun Execution.historyLines(/,$p' "$out/Timeline.kt"
} > "$src/Dispatch.kt"
director=engine/src/main/kotlin/studio/engine/director
{
    cat "$here/combined-check/Director.fixture"
    sed -n '/^internal data class Attention(/,$p' "$director/Attention.kt"
    sed -n '/^private fun noticeKind(/,/^    }$/p' "$director/Notice.kt"
    sed -n '/^internal fun Playback.requireFocus(/,/^}$/p; /^internal fun Playback.attend(/,/^}$/p' "$director/Focus.kt"
    sed -n '/^private fun Playback.alreadyPlayed(/,/^}$/p' "$director/RestorePlayback.kt"
} > "$src/Director.kt"
cp "$here/combined-check/"*.kt "$compiler/lower/Outcomes.kt" "$src/"
patch --batch --fuzz=0 -o "$src/Beats.kt" "$compiler/sem/Beats.kt" < "$here/Beats.patch"
patch --batch --fuzz=0 -o "$out/Lowering.kt" "$compiler/lower/Lowering.kt" < "$here/Lowering.patch"
sed -i -e '/^patch --batch/a patch --batch --fuzz=0 "$out/BindingFile.kt" < "$DELIVERY/BindingFile.patch"' \
    -e 's/LogRowTarget,Op,Target/LogRowTarget,Target/' \
    -e 's/SourceRef,StoryTime/SourceRef,Split,StoryTime/' \
    -e 's/studio.script.compiler.ReadingBindingTest studio.script.compiler.ReadingDispatchTest/studio.script.compiler.DeliveryRoutesTest/' \
    "$out/check.sh"
DELIVERY="$here" bash "$out/check.sh"
