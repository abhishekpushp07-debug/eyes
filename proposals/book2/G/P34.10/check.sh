#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "$1")
base=$(realpath "$2")
core=$(realpath "$3")
papers=$(realpath "${4:-$(dirname "$0")/../P31.17}")
ref=$(realpath "${5:-$base}")
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
model="$base/script/model/src/main/kotlin/studio/script/model"
engine="$base/engine/src/main/kotlin/studio/engine"
session="$engine/session"
input="$engine/vm/Input.kt"
save="$ref/engine/src/main/kotlin/studio/engine"
clock="$ref/kernel/src/main/kotlin/studio/kernel/WallClock.kt"
reading=../P26.05/script/model/src/main/kotlin/studio/script/model/ir/ReadingTargets.kt
echo "d069aed6aafe3ccee1bdeddd3adefd5ee5a10ff1 $input
3303a51229f44df81170d29a07ef1b9596715f35 $session/TitleSession.kt
88ff6fdb2d6566eed217d04d302644a537939419 $session/SessionActor.kt
d4e320d42b3f499e74a3f3be12f9adcdfd67ceb7 $save/session/SessionSave.kt
48c4475b696c763a9852e41ad6bb949e0f8d8ccd $save/session/Autosave.kt
c63f153715c625fe8018506b8640b95eeb4b40b9 $save/save/SaveCodec.kt
4a8ee1d33a4f11a1c89fb74fcefff1347de59f9b $clock
3af7d19afb870c4d4485a1fa46e3e60b2f5197aa $session/SessionState.kt" |
while read -r hash file; do
    [[ $(git hash-object "$file") == "$hash" ]] || { echo "Wrong revision: $file" >&2; exit 1; }
done
# Keep Choose and Submit's primary declarations, the mounted decision gate and the actor forwarding method.
{
    echo 'package studio.engine.vm'
    echo 'import studio.script.model.ir.Target'
    sed -n '/^public sealed interface Input {/p; /^    public data class Choose(/,/^    ) : Input$/p; /^    public data class Submit(/,/^    ) : Input {/{ /@/!p; }' \
        "$input" | sed 's/) : Input {$/) : Input/'
    echo '}'
} > "$out/Input.kt"
{
    echo 'package studio.engine.session'
    echo 'import studio.script.model.ir.OpContext'
    echo 'import studio.engine.vm.Input'
    sed -n '/^public enum class SessionStatus/p' "$session/SessionState.kt"
    echo 'data class SessionState(val view: View, val director: DirectorState, val status: SessionStatus) {'
    sed -n '/^    public val interaction:/p; /^    public val decisionContext:/,/^        }/p' "$session/SessionState.kt"
    echo '}'
    echo 'class TitleSession(private val actor: Actor) {'
    sed -n '/^    public fun playFrom(/,/^    }/p; /^    public val state:/p' "$session/TitleSession.kt"
    echo '}'
} > "$out/Shell.kt"

# Count the first receipt as input even on an identical frame. Attach its ticket at offer time.
{
    cat fixture/Checkpoint.kt.in
    sed -n '/^    private fun save(replacement:/,/^    }/p' "$session/SessionActor.kt"
    sed -n '/^    fun capture(/,/^    }/p' "$save/session/SessionSave.kt" |
        sed '/^        if (!replacement && previous == current/i\        val receipt = operation.needsCheckpoint(run, state.journal.inputs)
            s/if (!replacement && previous == current/if (!receipt \&\& !replacement \&\& previous == current/
            s/val input = previous?/val input = receipt || previous?/
            s/Revision(latest, run, state.journal.inputs.size, frame)/revision(state, run, replacement)/g'
    echo '}'
} > "$out/Checkpoint.kt"
# Exercise the pinned compressed envelope and checked decoder with a synthetic checkpoint payload.
sed '/import studio.script.model.CanonicalJson/d; /^    public fun encode(/,/^$/d;
    /^    public fun decode(/,/^    \/\*\* Validate the same envelope/d' "$save/save/SaveCodec.kt" > "$out/SaveCodec.kt"

jvm=(java -Xmx420m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Djava.io.tmpdir="$out")
compile=("${jvm[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror)
cp="$core:$lib/kotlin-stdlib-2.5.0.jar"
"${compile[@]}" -classpath "$cp" "$base/kernel/src/main/kotlin/studio/kernel"/{FlagExpr,Fold,Ids,Outcome,Problem,SourceRef,StoryTime,Versions}.kt \
    "$model"/{FrozenCollections,IdSerializers}.kt "$model"/ir/{ArgumentTargets,Body,Interaction,IrSerializers,LogRowTarget,Op,Target}.kt \
    "$reading" "$out/Input.kt" "$out/Shell.kt" fixture -d "$out/session.jar"
cp="$out/session.jar:$cp:$lib/kotlinx-coroutines-core-jvm-1.11.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
"${compile[@]}" -classpath "$cp" "$papers/src/main/kotlin" ../P26.08/src/main/kotlin src host/src \
    "$out/Checkpoint.kt" "$out/SaveCodec.kt" "$save/session/Autosave.kt" "$clock" -d "$out/tests.jar"
"${jvm[@]}" -cp "$out/tests.jar:$cp" org.junit.runner.JUnitCore studio.apps.evidence.StackPinTest \
    studio.apps.evidence.StackPinShotsTest studio.surfaces.StackBoardTest studio.surfaces.SessionStackTest
