#!/usr/bin/env bash
set -euo pipefail
here="$(realpath "$(dirname "$0")")"
lib="$(realpath "${1:-$here/../../lib}")"
out="${OUT:-$here/build}"
mkdir -p "$out"
out="$(realpath "$out")"
sources=(src/main/kotlin src/test/kotlin)
tests=(studio.surfaces.{GatherBoardTest,PickerJournalTest,GatherTrayTest})
if [[ $# -ge 2 ]]; then
    drafts="$(realpath "$2")"
    (cd "$drafts" && sha256sum --check "$here/host/sources.sha256")
    while read -r hash path; do
        sources+=("$drafts/$path")
    done < "$here/host/sources.sha256"
    sources+=(host/src/test/kotlin)
    tests+=(studio.surfaces.PickerReplacementTest)
    sha256sum "$here/host/src/test/kotlin/studio/surfaces/PickerReplacementTest.kt"
fi
if [[ $# -ge 3 ]]; then
    base="$(realpath "$3")"
    (cd "$drafts" && sha256sum --check "$here/host/session/drafts.sha256")
    (cd "$base" && sha256sum --check "$here/host/session/base.sha256")
    engine="$base/engine/src/main/kotlin/studio/engine"
    model="$base/script/model/src/main/kotlin/studio/script/model"
    reading="$drafts/P26.05/script/model/src/main/kotlin/studio/script/model/ir/ReadingTargets.kt"
    # Keep the production gate and forwarding method, with P34.10's recording actor and view.
    {
        echo 'package studio.engine.session'
        echo 'import studio.script.model.ir.OpContext'
        echo 'import studio.engine.vm.Input'
        sed -n '/^public enum class SessionStatus/p' "$engine/session/SessionState.kt"
        echo 'data class SessionState(val view: View, val director: DirectorState, val status: SessionStatus) {'
        sed -n '/^    public val interaction:/p; /^    public val decisionContext:/,/^        }/p' \
            "$engine/session/SessionState.kt"
        echo '}'
        echo 'class TitleSession(private val actor: Actor) {'
        sed -n '/^    public fun playFrom(/,/^    }/p; /^    public val state:/p' "$engine/session/TitleSession.kt"
        echo '}'
    } > "$out/Session.kt"
    # Only declarations used by the mounted stack. No serializer or pack codec participates.
    {
        echo 'package studio.engine.vm'
        echo 'import studio.script.model.ir.Target'
        sed -n '/^public sealed interface Input {/p; /^    public data class Choose(/,/^    ) : Input$/p
            /^    public data class Submit(/,/^    ) : Input {/{ /@/!p; }' "$engine/vm/Input.kt" |
            sed 's/) : Input {$/) : Input/'
        echo '}'
    } > "$out/Input.kt"
    {
        echo 'package studio.script.model.ir'
        echo 'import studio.kernel.*'
        echo 'import studio.script.model.frozenSet'
        sed -n 's/^@Serializable \(public enum class Presentation .*\)/\1/p' "$model/ir/Interaction.kt"
        sed -n '/^public sealed interface OpContext {/,/^}/{ /@/!p; }' "$model/ir/Op.kt"
        sed -n '/^public sealed interface Target {/p; /^    public data class \(File\|Pin\)(/,/^    ) : Target$/p' \
            "$model/ir/Target.kt"
        echo '}'
        sed -n '/^@ConsistentCopyVisibility/,/^public data object Nothing : Target/{ /@Serial/!p; }' "$reading"
    } > "$out/StackTargets.kt"
    grep -E '^(package |internal fun .*\.frozenSet)' "$model/FrozenCollections.kt" > "$out/FrozenSet.kt"
    sources+=("$base/kernel/src/main/kotlin/studio/kernel"/{Ids,Outcome,Problem,SourceRef}.kt
        "$out"/{Input,Session,StackTargets,FrozenSet}.kt "$drafts/P34.10/fixture/Actor.kt"
        "$drafts/P34.10/host/src/main/kotlin/studio/surfaces"/{SessionStack,StackSave}.kt host/session)
    tests+=(studio.surfaces.{SessionPickerTest,CancelledInventoryTest})
    sha256sum "$here"/host/session/*Test.kt "$out"/{Input,Session,StackTargets,FrozenSet}.kt
fi
cd "$here"
java=(java -Xmx300m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData -Djava.io.tmpdir="$out")
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
sha256sum src/main/kotlin/studio/surfaces/{cross/*,ReadingA11y}.kt src/test/kotlin/studio/surfaces/*Test.kt
"${java[@]}" -version
"${java[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    -classpath "$cp" "${sources[@]}" -d "$out/test.jar"
"${java[@]}" -cp "$out/test.jar:$cp" org.junit.runner.JUnitCore "${tests[@]}"
