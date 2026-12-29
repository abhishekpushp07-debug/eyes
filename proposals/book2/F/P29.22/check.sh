#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-.}
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
# Campaign runs without the optional pack diagnostics in this isolated harness.
cat > "$out/Unused.kt" <<'KOTLIN'
package studio.sim
internal class Diagnosis(val lost: Int)
internal class RouteEvidence(val checked: Int, val diagnosis: Diagnosis?)
KOTLIN
sed -n -e '/^package /p' -e '/^public sealed interface Input {/p' \
    -e '/^    public data class Choose(/,/^    ) : Input$/p' \
    -e '/^    public data class Timeout(/,/^    ) : Input$/p' \
    "$root/engine/src/main/kotlin/studio/engine/vm/Input.kt" > "$out/Input.kt"
echo '}' >> "$out/Input.kt"
sed -n -e '/^package /p' -e '/^internal data class EvidenceMatch(/,/^)/p' \
    "$root/sim/src/main/kotlin/studio/sim/InteractionMoves.kt" > "$out/EvidenceMatch.kt"
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out/classes" \
    "$root"/kernel/src/main/kotlin/studio/kernel/{Rng,Hash,StoryTime,Ids,Outcome,Problem,SourceRef}.kt \
    "$root"/sim/src/main/kotlin/studio/sim/{SessionTypes,Moves,Policy,Bot,RunTrace,Campaign}.kt \
    "$out"/*.kt "$here/../P29.11/src/main" "$here/../P29.07/src/main" "$here/sim/src" "$here/check"
java -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.sim.WaitPolicyTest check.WaitBindingTest
