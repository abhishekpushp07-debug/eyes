#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
lib="$(realpath "${LIB:?Set LIB to the compiler and test jars}")"
base="${BASE:-../../../..}"
k="$base/kernel/src/main/kotlin/studio"
e="$base/engine/src/main/kotlin/studio/engine"
ir="$base/script/model/src/main/kotlin/studio/script/model/ir"
p="$base/proposals/book2/A"
out="$(mktemp -d)"
trap 'rm -rf -- "$out"' EXIT
cat > "$out/List.kt" <<'KT'
package kotlinx.collections.immutable
typealias PersistentList<T> = List<T>
fun <T> persistentListOf(vararg items: T): List<T> = items.toList()
fun <T> List<T>.toPersistentList(): List<T> = toList()
KT
{
  echo 'package studio.engine.world'
  echo 'import kotlinx.collections.immutable.*'
  echo 'import studio.kernel.*'
  echo 'import studio.script.model.ir.Presentation'
  echo 'class Carry'
  echo 'class Stats'
  echo 'class World(val episode: EpisodeKey)'
  awk '/^public enum class AttemptState /' "$e/world/Pending.kt"
  awk '/^public data class (Replay|InteractionRecord|EpisodeResult|EpisodeKey)\(/,/^\)/ {
    if ($0 ~ /^\)/) print ")"; else if ($0 !~ /@Serializable/) print
  }' "$e"/world/{Replay,Attempts,World}.kt
} > "$out/World.kt"
{
  echo 'package studio.engine.vm'
  echo 'import kotlinx.collections.immutable.*'
  echo 'import studio.kernel.PinId'
  echo 'sealed interface Input {'
  awk '/data object Send /; /data class (Timeout|Choose|PinIt)\(/,/^    \)/' "$e/vm/Input.kt"
  echo '}'
  awk '/^public data class Journal\(/,/^\)/ {
    if ($0 ~ /^\)/) print ")"; else if ($0 !~ /@Serializable/) print
  }' "$e/vm/Journal.kt"
} > "$out/VM.kt"
{
  echo 'package studio.script.model.ir'
  sed -nE '/enum class (Presentation|Resolution|ChoiceResult) /s/@Serializable //p' "$ir/Interaction.kt"
  echo 'class InteractionDef(val present: Presentation, val tool: String?, val resolve: Resolution,'
  echo '    val prompt: String, val anchor: Nothing?, val options: List<OptionDef>)'
  echo 'class OptionDef(val label: String, val say: String? = null, val result: ChoiceResult = ChoiceResult.RIGHT)'
} > "$out/IR.kt"
compiler=(java -Xmx300m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData -Djava.io.tmpdir="$out")
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
sources=("$k"/kernel/{Ids,Outcome,Problem,SourceRef,StoryTime,Lexicon,Log}.kt "$k"/logging/{MissingKeyLog,Log}.kt
         "$p"/P35.03/src/main/kotlin/studio/engine/world/SeasonFacts.kt
         "$p"/P35.07/src/main/kotlin/studio/engine/session/SeasonFlow.kt "$out"/*.kt
         src/main/kotlin/studio/engine/query/Decisions.kt src/test/kotlin/studio/engine/DecisionsTest.kt)
date -u
sha256sum README.md check.sh "${sources[@]}" "$e"/world/{Replay,Attempts,World,Pending}.kt "$e"/vm/{Input,Journal}.kt "$ir"/Interaction.kt
(cd "$lib" && sha256sum *.jar)
"${compiler[@]}" -version
"${compiler[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
    -jvm-target 17 -Werror -classpath "$cp" "${sources[@]}" -d "$out/test.jar"
"${compiler[@]}" -cp "$out/test.jar:$cp" org.junit.runner.JUnitCore studio.engine.DecisionsTest
date -u
