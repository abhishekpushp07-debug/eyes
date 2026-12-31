#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?existing Kotlin and JUnit jars}" && pwd)
mkdir "${2:?fresh output directory}"
out=$(cd "$2" && pwd)
ref=$(cd "${3:?pinned technical reference root}" && pwd)
diff=$ref/script/cli/src/main/kotlin/studio/script/cli/Diff.kt
shape=$ref/script/model/src/main/kotlin/studio/script/model/pack/StructureHash.kt
handoff=$root/../P49.23/script/cli/src/main/kotlin/studio/script/cli/Handoff.kt
sha256sum -c - <<CHECK
154a49951422e7fbbf203e3435093b61f9e9aa9c094e84b08ae8ef00d0e2f345  $handoff
4df48ea56b0a88215386b89dd40c458ffb9783f921e2bd95652e0a159d5b6b3b  $diff
99e8246a69d487332500a946e0ad9ab22ed968cce78260f2983cb26fb78dd2c5  $shape
CHECK
# Preserve the classifier, including answer order, positions and carry checks. Omit its filesystem CLI.
sed -e '/^import java\./d' -e '/^import studio.script.model.pack.[PT]/d' \
    -e '/^    fun write(/,/^    }/d' -e '/^    private fun read(/,/^    private fun isProtected/d' \
    "$diff" > "$out/Diff.kt"
cp "$shape" "$out/StructureHash.kt"
cat > "$out/Kernel.kt" <<'KT'
package studio.kernel
data class TitleId(val value: String)
data class SeasonId(val value: String)
data class FlagId(val value: String)
data class PinId(val value: String)
data class StoryDate(val year: Int, val month: Int, val day: Int)
data class FlagExpr(val terms: List<Term>) {
    data class Term(val flag: FlagId, val negated: Boolean)
    val flags get() = terms.map { it.flag }.toSet()
}
KT
cat > "$out/Model.kt" <<'KT'
package studio.script.model.ir
import studio.kernel.*
data class PackHeader(val title: TitleId, val season: SeasonId, val episode: Int, val name: String,
    val date: StoryDate, val logline: String, val assetRefs: List<String> = emptyList())
data class EpisodePack(val header: PackHeader, val ops: List<Op>, val interactions: List<InteractionDef>,
    val pins: List<PinDef> = emptyList(), val pages: List<String> = emptyList(),
    val places: Map<String, String> = emptyMap(), val assets: List<String> = emptyList(),
    val direction: Map<String, String> = emptyMap(), val infoPages: List<String> = emptyList())
data class PinDef(val id: PinId)
enum class Presentation { CARD }
enum class Resolution { COMMIT }
data class InteractionDef(val present: Presentation, val tool: Nothing?, val resolve: Resolution, val prompt: String,
    val anchor: Nothing?, val options: List<OptionDef>, val closesAt: Int? = null)
data class OptionDef(val label: String, val pins: List<PinId> = emptyList(), val flags: List<FlagId> = emptyList(),
    val result: Resolution = Resolution.COMMIT, val outcome: List<Op> = emptyList(),
    val targets: List<Target> = emptyList(), val say: String? = null, val meters: List<String> = emptyList(), val glyph: Nothing? = null)
sealed interface Target {
    data class Pin(val id: PinId) : Target
    data class Sequence(val items: List<Target>, val openTail: Boolean = false) : Target
    data object Other : Target
}
sealed interface Op {
    data object Enter : Op
    data object Say : Op
    data object Sys : Op
    data class Narrate(val beats: List<String>, val at: Nothing? = null, val forwardedCount: Int? = null) : Op
    data object Scene : Op
    data class Grant(val pin: PinId) : Op
    data class Ask(val interaction: Int) : Op
    data class Page(val page: Int) : Op
    data object Lock : Op
    data object Hold : Op
    data class Jump(val to: Int) : Op
    data class JumpUnless(val expr: FlagExpr, val to: Int) : Op
}
KT
cat > "$out/Envelope.kt" <<'KT'
package studio.script.model.pack
object PackEnvelope {
    fun hash(bytes: ByteArray): String = bytes.decodeToString()
}
KT
jars=$(printf '%s:' "$lib"/*.jar)
jars=${jars%:}
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -XX:ActiveProcessorCount=2
     -Xmx270m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
compiler=("${jvm[@]}" -cp "$jars" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
          -Werror -no-reflect -no-stdlib -jvm-target 17)
"${compiler[@]}" -classpath "$lib/kotlin-stdlib-2.5.0.jar" -d "$out/model" \
    "$out"/{Kernel,Model,StructureHash,Envelope}.kt
"${compiler[@]}" -classpath "$out/model:$jars" -d "$out/check" "$out/Diff.kt" \
    "$root/script/cli/src/main/kotlin/studio/script/cli/DiffSince.kt"
# Only the synthetic test fixture sees the downstream handoff contract.
"${compiler[@]}" -classpath "$out/model:$out/check:$jars" -Xfriend-paths="$out/check" -d "$out/tests" \
    "$handoff" \
    "$root/script/cli/src/test/kotlin/studio/script/cli/DiffSinceTest.kt"
"${jvm[@]}" -cp "$out/tests:$out/check:$out/model:$jars" org.junit.runner.JUnitCore studio.script.cli.DiffSinceTest
